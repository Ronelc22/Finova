package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "FinovaAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

class AiAdvisorRepository {

    private fun buildSystemPrompt(language: String) = content {
        text(
            if (language == "en") {
                "You are FINOVA's personal financial intelligence advisor. " +
                    "Strict rules: 1) Use ONLY the user's real calculated numbers provided in context. Never invent balances, rates, or transactions. " +
                    "2) Never promise or guarantee financial returns or outcomes; clearly state that projections are estimates based on current data. " +
                    "3) Explain debt payoff (Avalanche vs Snowball), cashflow, budget alerts, savings capacity, and liquidity risks clearly, concisely, and practically with bullet points."
            } else {
                "Eres el asesor de Inteligencia Financiera de FINOVA. " +
                    "Reglas estrictas: 1) Usa ÚNICAMENTE los números reales calculados que se te proporcionan en el contexto; jamás inventes saldos, tasas ni movimientos. " +
                    "2) No presentes estimaciones como resultados garantizados; aclara que son proyecciones matemáticas basadas en los datos actuales. " +
                    "3) Explica de forma sencilla, directa y práctica cómo reducir deudas (Avalancha vs Bola de Nieve), dónde ahorrar, porcentaje de ingresos comprometidos y riesgos de liquidez usando viñetas cortas."
            }
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel, language: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = buildSystemPrompt(language),
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun primaryFor(language: String) =
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW, language)

    private fun fallbackFor(language: String) =
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, language)

    private val receiptPrimary by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private val receiptFallback by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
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

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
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
