package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.core.AiModelOption
import com.example.core.FinancialHealthReport
import com.example.core.FinovaDataSnapshot
import com.example.core.PendingAiAction
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FinovaAiRepo"
private const val PRIMARY_TIMEOUT_MS = 14_000L
private const val FALLBACK_TIMEOUT_MS = 22_000L
private const val MAX_TOOL_ROUNDS = 4
private const val CACHE_TTL_MS = 90_000L
private const val AGENT_MAX_OUTPUT_TOKENS = 512

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AdvisorMessage(
    val id: String = System.nanoTime().toString(),
    val isUser: Boolean,
    val text: String
)

data class AiAgentTurnResult(
    val text: String,
    val toolsUsed: List<String>,
    val pendingActions: List<PendingAiAction>,
    val contentKind: String, // INFO, ESTIMATE, RECOMMENDATION
    val firstTokenMs: Long = 0L,
    val totalMs: Long = 0L,
    val fromCache: Boolean = false
)

sealed interface AgentStreamEvent {
    data class ToolStatus(val label: String) : AgentStreamEvent
    data class PartialText(val text: String) : AgentStreamEvent
    data class Completed(val result: AiAgentTurnResult) : AgentStreamEvent
}

private data class CachedAiReply(
    val timestampMs: Long,
    val result: AiAgentTurnResult
)

class AiAdvisorRepository {

    private val queryCache = LinkedHashMap<String, CachedAiReply>(24, 0.75f, true)

    private fun thinkingLevelFor(modelOption: AiModelOption): ThinkingLevel =
        if (modelOption == AiModelOption.FLASH_LITE) ThinkingLevel.MINIMAL else ThinkingLevel.LOW

    private fun buildSystemPrompt(language: String) = content {
        text(
            if (language == "en") {
                "You are FINOVA's personal financial advisor. Use ONLY real numbers from context. Never invent balances or guarantee returns. Be concise with short bullets."
            } else {
                "Eres el asesor financiero de FINOVA. Usa SOLO números reales del contexto. No inventes saldos ni garantices resultados. Sé breve y directo."
            }
        )
    }

    private fun buildAgentSystemPrompt(language: String, primaryCurrency: String) = content {
        text(
            if (language == "en") {
                "You are FINOVA AI inside FINOVA ($primaryCurrency). " +
                    "Rules: 1) Answer directly from [LIVE CONTEXT] for analysis/summaries to avoid extra tool calls; use tools only for writes or detailed history. " +
                    "2) Distinguish real data, estimates, and recommendations. " +
                    "3) Write tools only prepare confirmation cards—never claim already saved. " +
                    "4) Be very concise and direct."
            } else {
                "Eres FINOVA AI en FINOVA ($primaryCurrency). Responde en español breve, claro y directo. " +
                    "Reglas: 1) Usa [CONTEXTO EN VIVO] para responder análisis y resúmenes de inmediato sin llamadas extra; usa herramientas solo para escritura o historial detallado. " +
                    "2) Distingue datos reales, estimaciones y recomendaciones. " +
                    "3) Herramientas de escritura solo preparan tarjeta de confirmación; nunca digas que ya se guardó. " +
                    "4) Recurrentes son solo recordatorios."
            }
        )
    }

    /**
     * Ultra-compact real snapshot injected into Round 1 so Gemini analyzes in 1 round-trip
     * instead of wasting 2-4s calling read tools first.
     */
    private fun buildCompactContext(
        snapshot: FinovaDataSnapshot,
        report: FinancialHealthReport,
        isEn: Boolean
    ): String {
        val cur = snapshot.profile.primaryCurrency.ifBlank { "DOP" }
        val activeAccs = snapshot.accounts.filter { !it.archived }.take(6)
            .joinToString("; ") { "${it.name}=${"%.0f".format(it.currentBalance)}${it.currency}(id:${it.id.take(8)})" }
            .ifBlank { if (isEn) "none" else "ninguna" }
        val topCats = report.topExpenseCategories.take(3)
            .joinToString(", ") { "${it.first}:${"%.0f".format(it.second)}" }
            .ifBlank { if (isEn) "none" else "ninguna" }
        val activeLoans = snapshot.loans.filter { it.remainingBalance > 0.01 }
        val loansLine = if (activeLoans.isEmpty()) "0" else {
            "${activeLoans.size} total=${"%.0f".format(report.totalDebt)} DTI=${"%.0f".format(report.debtToIncomePercent)}% " +
                "high=${report.highestInterestLoan?.let { "${it.name}(${it.annualInterestRate}%)" } ?: "-"}"
        }
        val alerts = report.budgetAlerts.take(2).joinToString(",") { "${it.category}:${it.percentage}%" }.ifBlank { "0" }
        return "[${if (isEn) "LIVE CONTEXT" else "CONTEXTO EN VIVO"} $cur] " +
            "liq=${"%.0f".format(report.liquidBalance)} nw=${"%.0f".format(report.totalNetWorth)} " +
            "inc=${"%.0f".format(report.periodIncome)} exp=${"%.0f".format(report.periodExpenses)} " +
            "flow=${"%.0f".format(report.availableCashflow)} savRate=${"%.0f".format(report.savingsRatePercent)}% " +
            "runway=${"%.1f".format(report.liquidityRunwayMonths)}m " +
            "accs=[$activeAccs] topExp=[$topCats] loans=[$loansLine] " +
            "billsUp=${report.upcomingPaymentsCount} overdue=${report.overduePaymentsCount} " +
            "subsMo=${"%.0f".format(report.monthlySubscriptionEquivalent)} alerts=[$alerts]"
    }

    /**
     * Compresses older turns into a single compact summary while keeping the latest pair intact.
     * Drastically reduces input tokens and speeds up Gemini TTFT.
     */
    private fun compressHistory(history: List<Content>, isEn: Boolean): List<Content> {
        if (history.size <= 4) return history
        val older = history.dropLast(2)
        val recent = history.takeLast(2)
        val summaryBits = older.takeLast(4).mapNotNull { c ->
            val raw = c.parts.joinToString(" ") { p ->
                (p as? com.google.firebase.ai.type.TextPart)?.text.orEmpty()
            }.trim().replace("\n", " ")
            if (raw.isBlank()) null else raw.take(60)
        }
        if (summaryBits.isEmpty()) return recent
        val prefix = if (isEn) "Earlier: " else "Previo: "
        val compacted = listOf(
            content(role = "user") { text(prefix + summaryBits.joinToString(" | ").take(260)) },
            content(role = "model") { text(if (isEn) "Ok." else "Ok.") }
        )
        return compacted + recent
    }

    private fun createModel(modelName: String, level: ThinkingLevel, language: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = buildSystemPrompt(language),
            generationConfig = generationConfig {
                maxOutputTokens = AGENT_MAX_OUTPUT_TOKENS
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createAgentModel(
        modelOption: AiModelOption,
        language: String,
        primaryCurrency: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelOption.modelId,
        systemInstruction = buildAgentSystemPrompt(language, primaryCurrency),
        generationConfig = generationConfig {
            maxOutputTokens = AGENT_MAX_OUTPUT_TOKENS
            thinkingConfig = thinkingConfig {
                thinkingLevel = thinkingLevelFor(modelOption)
            }
        },
        tools = listOf(Tool.functionDeclarations(FinovaAiTools.allDeclarations))
    )

    private fun primaryFor(language: String) =
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, language)

    private fun fallbackFor(language: String) =
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, language)

    private val receiptPrimary by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 160
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val receiptFallback by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 160
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithLazyFallback(
        primary: GenerativeModel,
        fallbackFactory: () -> GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackFactory()) }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T = runWithLazyFallback(primary, { fallback }, block)

    fun runAgentTurnStream(
        modelOption: AiModelOption,
        history: List<Content>,
        userMessage: String,
        snapshot: FinovaDataSnapshot,
        report: FinancialHealthReport
    ): Flow<AgentStreamEvent> = flow {
        val startMs = System.currentTimeMillis()
        val lang = snapshot.profile.language.ifBlank { "es" }
        val isEn = lang == "en"
        val cur = snapshot.profile.primaryCurrency.ifBlank { "DOP" }

        val cacheKey = "${modelOption.modelId}|$lang|${userMessage.trim().lowercase()}|${snapshot.transactions.size}|${report.liquidBalance.toInt()}|${report.totalDebt.toInt()}"
        val now = System.currentTimeMillis()
        val cached = synchronized(queryCache) {
            queryCache[cacheKey]?.takeIf { now - it.timestampMs <= CACHE_TTL_MS }
        }
        if (cached != null) {
            val fast = cached.result.copy(
                firstTokenMs = 1L,
                totalMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                fromCache = true
            )
            emit(AgentStreamEvent.Completed(fast))
            return@flow
        }

        val compactHistory = compressHistory(history, isEn)
        val enrichedUserTurn = "${buildCompactContext(snapshot, report, isEn)}\n${if (isEn) "User" else "Usuario"}: $userMessage"
        val primary = createAgentModel(modelOption, lang, cur)

        val finalResult = runWithLazyFallback(
            primary = primary,
            fallbackFactory = { createAgentModel(AiModelOption.FLASH_LITE, lang, cur) }
        ) { model ->
            val chat = model.startChat(compactHistory)
            val toolsUsed = mutableListOf<String>()
            val pendingActions = mutableListOf<PendingAiAction>()
            var firstTokenMs = 0L

            // Stream from Round 1 so tokens appear immediately without waiting for full turn
            var pendingCalls: List<com.google.firebase.ai.type.FunctionCallPart>
            val firstBuffer = StringBuilder()
            val firstToolCalls = mutableListOf<com.google.firebase.ai.type.FunctionCallPart>()

            chat.sendMessageStream(enrichedUserTurn).collect { chunk ->
                if (chunk.functionCalls.isNotEmpty()) {
                    firstToolCalls += chunk.functionCalls
                } else {
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        if (firstTokenMs == 0L) firstTokenMs = System.currentTimeMillis() - startMs
                        firstBuffer.append(delta)
                        emit(AgentStreamEvent.PartialText(firstBuffer.toString()))
                    }
                }
            }
            pendingCalls = firstToolCalls
            var lastText = firstBuffer.toString()
            var rounds = 0

            while (pendingCalls.isNotEmpty() && rounds < MAX_TOOL_ROUNDS) {
                rounds++
                val calls = pendingCalls
                val readCalls = calls.filter { it.name in FinovaAiTools.readToolNames }
                val writeCalls = calls.filter { it.name !in FinovaAiTools.readToolNames }

                if (calls.isNotEmpty()) {
                    emit(AgentStreamEvent.ToolStatus(FinovaAiTools.toolDisplayLabel(calls.first().name, isEn)))
                }

                // Execute independent read tools in parallel
                val readParts = coroutineScope {
                    readCalls.map { call ->
                        async {
                            val json = FinovaAiTools.executeReadTool(call.name, call.args, snapshot, report)
                            call.name to FunctionResponsePart(name = call.name, response = json)
                        }
                    }.awaitAll()
                }
                val writeParts = writeCalls.map { call ->
                    val (resJson, pending) = FinovaAiTools.prepareActionTool(call.name, call.args, snapshot)
                    if (pending != null) pendingActions += pending
                    call.name to FunctionResponsePart(name = call.name, response = resJson)
                }

                val allParts = readParts + writeParts
                toolsUsed += allParts.map { it.first }

                val functionReply = content(role = "user") {
                    allParts.forEach { (_, p) -> part(p) }
                }

                // Stream text tokens immediately if no more tool calls are expected
                val buffer = StringBuilder()
                val nextToolCalls = mutableListOf<com.google.firebase.ai.type.FunctionCallPart>()
                chat.sendMessageStream(functionReply).collect { chunk ->
                    if (chunk.functionCalls.isNotEmpty()) {
                        nextToolCalls += chunk.functionCalls
                    } else {
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            if (firstTokenMs == 0L) firstTokenMs = System.currentTimeMillis() - startMs
                            buffer.append(delta)
                            emit(AgentStreamEvent.PartialText(buffer.toString()))
                        }
                    }
                }

                if (nextToolCalls.isNotEmpty()) {
                    pendingCalls = nextToolCalls
                } else {
                    lastText = buffer.toString()
                    pendingCalls = emptyList()
                }
            }

            val finalText = lastText.trim().ifBlank {
                if (pendingActions.isNotEmpty()) {
                    if (isEn) "I prepared the action below. Please review and confirm."
                    else "Preparé la operación en la tarjeta de abajo. Revísala y confirma para aplicarla."
                } else {
                    if (isEn) "I couldn't generate a complete answer. Please try rephrasing."
                    else "No pude generar una respuesta completa. Intenta reformular."
                }
            }
            val totalMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val lower = finalText.lowercase()
            val kind = when {
                "recomiend" in lower || "sugier" in lower || "recommend" in lower || "suggest" in lower -> "RECOMMENDATION"
                "estimaci" in lower || "proyecci" in lower || "estimate" in lower || "projection" in lower -> "ESTIMATE"
                else -> "INFO"
            }

            AiAgentTurnResult(
                text = finalText,
                toolsUsed = toolsUsed.distinct(),
                pendingActions = pendingActions,
                contentKind = kind,
                firstTokenMs = if (firstTokenMs > 0L) firstTokenMs else totalMs,
                totalMs = totalMs
            )
        }

        // Cache only pure read-only turns
        if (finalResult.pendingActions.isEmpty() && finalResult.text.isNotBlank()) {
            synchronized(queryCache) {
                queryCache[cacheKey] = CachedAiReply(System.currentTimeMillis(), finalResult)
                if (queryCache.size > 12) {
                    val eldest = queryCache.keys.firstOrNull()
                    if (eldest != null) queryCache.remove(eldest)
                }
            }
        }
        emit(AgentStreamEvent.Completed(finalResult))
    }

    suspend fun runAgentTurn(
        modelOption: AiModelOption,
        history: List<Content>,
        userMessage: String,
        snapshot: FinovaDataSnapshot,
        report: FinancialHealthReport,
        onToolStatus: (String) -> Unit
    ): AiAgentTurnResult {
        var finalRes: AiAgentTurnResult? = null
        runAgentTurnStream(modelOption, history, userMessage, snapshot, report).collect { event ->
            when (event) {
                is AgentStreamEvent.ToolStatus -> onToolStatus(event.label)
                is AgentStreamEvent.PartialText -> Unit
                is AgentStreamEvent.Completed -> finalRes = event.result
            }
        }
        return finalRes ?: throw IllegalStateException("Sin respuesta de FINOVA AI.")
    }

    suspend fun testConnection(modelOption: AiModelOption, language: String): Result<Long> = try {
        val start = System.currentTimeMillis()
        val model = createModel(modelOption.modelId, thinkingLevelFor(modelOption), language)
        val response = withTimeout(PRIMARY_TIMEOUT_MS) {
            model.generateContent(
                if (language == "en") "Reply strictly with OK." else "Responde únicamente con OK."
            )
        }
        val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        if (!response.text.isNullOrBlank()) {
            Result.success(elapsed)
        } else {
            Result.failure(IllegalStateException(if (language == "en") "Empty response" else "Respuesta vacía del modelo"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Connection test failed", e)
        Result.failure(e)
    }

    fun streamAdvice(
        financialContext: String,
        question: String,
        language: String
    ): Flow<String> = flow {
        val prompt = """
            CONTEXTO FINANCIERO REAL DEL USUARIO:
            $financialContext

            CONSULTA:
            $question
        """.trimIndent()

        val primary = primaryFor(language)
        val fallback = fallbackFor(language)
        val full = StringBuilder()

        runWithFallback(primary, fallback) { model ->
            full.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    full.append(delta)
                    emit(full.toString())
                }
            }
        }
        if (full.isBlank()) {
            throw IllegalStateException(
                if (language == "en") "The advisor returned an empty response."
                else "El asesor devolvió una respuesta vacía."
            )
        }
    }

    suspend fun analyzeReceiptSummary(bitmap: Bitmap, language: String): Result<String> = try {
        val prompt = content {
            image(bitmap)
            text(
                if (language == "en")
                    "Extract briefly in one line: merchant name, total amount, currency, and suggested expense category. Do not invent illegible data."
                else
                    "Extrae en una línea breve: comercio, monto total, moneda y categoría de gasto sugerida. No inventes datos ilegibles."
            )
        }
        val response = runWithFallback(receiptPrimary, receiptFallback) { it.generateContent(prompt) }
        val text = response.text.orEmpty().trim()
        if (text.isNotBlank()) Result.success(text) else Result.failure(IllegalStateException("Sin texto detectado"))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Receipt analysis failed", e)
        Result.failure(e)
    }
}
