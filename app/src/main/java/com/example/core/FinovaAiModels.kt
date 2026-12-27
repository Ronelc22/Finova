package com.example.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class AiModelOption(
    val modelId: String,
    val labelEs: String,
    val labelEn: String,
    val descEs: String,
    val descEn: String
) {
    HYDROGEN(
        modelId = "gemini-4-hydrogen",
        labelEs = "Gemini 4 Hydrogen",
        labelEn = "Gemini 4 Hydrogen",
        descEs = "Equilibrio ideal de inteligencia, herramientas y velocidad.",
        descEn = "Balanced intelligence, tool use, and speed."
    ),
    FLASH(
        modelId = "gemini-3.8-flash",
        labelEs = "Gemini 3.8 Flash",
        labelEn = "Gemini 3.8 Flash",
        descEs = "Respuestas rápidas para consultas y registros diarios.",
        descEn = "Fast responses for daily queries and logging."
    ),
    FLASH_LITE(
        modelId = "gemini-3.5-flash-lite",
        labelEs = "Gemini 3.5 Flash-Lite",
        labelEn = "Gemini 3.5 Flash-Lite",
        descEs = "Ultra ligero y eficiente; respaldo automático.",
        descEn = "Ultra lightweight and efficient; automatic fallback."
    );

    companion object {
        fun fromId(id: String): AiModelOption =
            entries.firstOrNull { it.modelId == id } ?: HYDROGEN
    }
}

enum class AiRiskLevel {
    CONFIRM_ONCE,
    CONFIRM_TWICE
}

enum class PendingActionStatus {
    PENDING,
    AWAITING_SECOND_CONFIRM,
    EXECUTED,
    CANCELLED,
    FAILED
}

enum class AiActionType {
    CREATE_TRANSACTION,
    UPDATE_TRANSACTION,
    DELETE_TRANSACTION,
    CREATE_BUDGET,
    CREATE_RECURRING,
    UPDATE_RECURRING,
    DEACTIVATE_SUBSCRIPTION,
    REGISTER_DEBT_PAYMENT,
    INTERNAL_TRANSFER
}

data class PendingAiAction(
    val id: String = UUID.randomUUID().toString(),
    val idempotencyKey: String = "ai_${UUID.randomUUID().toString().replace("-", "").take(20)}",
    val type: AiActionType,
    val riskLevel: AiRiskLevel,
    val title: String,
    val subtitle: String = "",
    val summaryRows: List<Pair<String, String>> = emptyList(),
    val warningText: String? = null,
    val status: PendingActionStatus = PendingActionStatus.PENDING,
    val resultMessage: String? = null,
    // Typed payloads for deterministic, validated execution
    val txPayload: FinancialTransaction? = null,
    val oldTxPayload: FinancialTransaction? = null,
    val budgetPayload: BudgetItem? = null,
    val existingBudgetId: String? = null,
    val recurringPayload: RecurringPayment? = null,
    val subscriptionId: String? = null,
    val subscriptionNewStatus: SubscriptionStatus? = null,
    val loanPayload: LoanItem? = null,
    val loanAccountPayload: FinancialAccount? = null,
    val loanPaymentAmount: Double = 0.0,
    val loanExtraordinary: Boolean = false,
    val loanNotes: String? = null
)

data class AiChatUiMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val toolsUsed: List<String> = emptyList(),
    val contentKind: String = "INFO",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val pendingActions: List<PendingAiAction> = emptyList()
)

data class AiErrorLogEntry(
    val id: String = UUID.randomUUID().toString().take(8),
    val timestampMillis: Long = System.currentTimeMillis(),
    val modelId: String,
    val message: String
)

enum class AiConnectionStatus {
    UNKNOWN,
    CHECKING,
    CONNECTED,
    ERROR
}

data class AiConfigState(
    val providerName: String = "Google Gemini (Firebase AI Logic)",
    val selectedModel: AiModelOption = AiModelOption.HYDROGEN,
    val dailyLimit: Int = 50,
    val dailyUsed: Int = 0,
    val monthlyUsed: Int = 0,
    val connectionStatus: AiConnectionStatus = AiConnectionStatus.UNKNOWN,
    val lastTestLatencyMs: Long? = null,
    val lastTestMessage: String? = null,
    val errorLog: List<AiErrorLogEntry> = emptyList(),
    val localHitsCount: Int = 0,
    val geminiHitsCount: Int = 0,
    val lastLocalLatencyMs: Long? = null,
    val lastFirstTokenMs: Long? = null,
    val lastTotalLatencyMs: Long? = null
) {
    val isLimitReached: Boolean get() = dailyLimit > 0 && dailyUsed >= dailyLimit
    val remainingToday: Int get() = (dailyLimit - dailyUsed).coerceAtLeast(0)
}

object AiConfigStore {
    private const val PREFS = "finova_ai_config_prefs"
    private const val KEY_MODEL = "selected_model"
    private const val KEY_DAILY_LIMIT = "daily_limit"
    private const val KEY_DAY_KEY = "usage_day_key"
    private const val KEY_MONTH_KEY = "usage_month_key"
    private const val KEY_DAILY_USED = "usage_daily"
    private const val KEY_MONTHLY_USED = "usage_monthly"
    private const val KEY_ERRORS = "error_log_json"
    private const val KEY_LAST_LATENCY = "last_latency_ms"
    private const val KEY_LAST_CONN_OK = "last_conn_ok"
    private const val KEY_LOCAL_HITS = "local_hits"
    private const val KEY_GEMINI_HITS = "gemini_hits"
    private const val KEY_LAST_LOCAL_MS = "last_local_ms"
    private const val KEY_LAST_TTFT_MS = "last_ttft_ms"
    private const val KEY_LAST_TOTAL_MS = "last_total_ms"

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun monthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun load(context: Context): AiConfigState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = todayKey()
        val month = monthKey()
        val storedDay = prefs.getString(KEY_DAY_KEY, today)
        val storedMonth = prefs.getString(KEY_MONTH_KEY, month)
        val dailyUsed = if (storedDay == today) prefs.getInt(KEY_DAILY_USED, 0) else 0
        val monthlyUsed = if (storedMonth == month) prefs.getInt(KEY_MONTHLY_USED, 0) else 0
        val lastLat = prefs.getLong(KEY_LAST_LATENCY, -1L).takeIf { it >= 0L }
        val connStatus = when {
            !prefs.contains(KEY_LAST_CONN_OK) -> AiConnectionStatus.UNKNOWN
            prefs.getBoolean(KEY_LAST_CONN_OK, false) -> AiConnectionStatus.CONNECTED
            else -> AiConnectionStatus.ERROR
        }
        return AiConfigState(
            selectedModel = AiModelOption.fromId(prefs.getString(KEY_MODEL, AiModelOption.HYDROGEN.modelId).orEmpty()),
            dailyLimit = prefs.getInt(KEY_DAILY_LIMIT, 50).coerceIn(5, 500),
            dailyUsed = dailyUsed,
            monthlyUsed = monthlyUsed,
            connectionStatus = connStatus,
            lastTestLatencyMs = lastLat,
            errorLog = parseErrors(prefs.getString(KEY_ERRORS, "[]").orEmpty()),
            localHitsCount = prefs.getInt(KEY_LOCAL_HITS, 0),
            geminiHitsCount = prefs.getInt(KEY_GEMINI_HITS, 0),
            lastLocalLatencyMs = prefs.getLong(KEY_LAST_LOCAL_MS, -1L).takeIf { it >= 0L },
            lastFirstTokenMs = prefs.getLong(KEY_LAST_TTFT_MS, -1L).takeIf { it >= 0L },
            lastTotalLatencyMs = prefs.getLong(KEY_LAST_TOTAL_MS, -1L).takeIf { it >= 0L }
        )
    }

    fun recordLocalHit(context: Context, elapsedMs: Long): AiConfigState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = prefs.getInt(KEY_LOCAL_HITS, 0) + 1
        prefs.edit().putInt(KEY_LOCAL_HITS, next).putLong(KEY_LAST_LOCAL_MS, elapsedMs).apply()
        return load(context)
    }

    fun recordGeminiLatency(context: Context, firstTokenMs: Long, totalMs: Long): AiConfigState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = prefs.getInt(KEY_GEMINI_HITS, 0) + 1
        prefs.edit()
            .putInt(KEY_GEMINI_HITS, next)
            .putLong(KEY_LAST_TTFT_MS, firstTokenMs)
            .putLong(KEY_LAST_TOTAL_MS, totalMs)
            .apply()
        return load(context)
    }

    fun setModel(context: Context, model: AiModelOption): AiConfigState {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_MODEL, model.modelId).apply()
        return load(context)
    }

    fun setDailyLimit(context: Context, limit: Int): AiConfigState {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_DAILY_LIMIT, limit.coerceIn(5, 500)).apply()
        return load(context)
    }

    fun recordRequest(context: Context): AiConfigState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = todayKey()
        val month = monthKey()
        val daily = (if (prefs.getString(KEY_DAY_KEY, "") == today) prefs.getInt(KEY_DAILY_USED, 0) else 0) + 1
        val monthly = (if (prefs.getString(KEY_MONTH_KEY, "") == month) prefs.getInt(KEY_MONTHLY_USED, 0) else 0) + 1
        prefs.edit()
            .putString(KEY_DAY_KEY, today)
            .putString(KEY_MONTH_KEY, month)
            .putInt(KEY_DAILY_USED, daily)
            .putInt(KEY_MONTHLY_USED, monthly)
            .apply()
        return load(context)
    }

    fun recordConnectionTest(context: Context, ok: Boolean, latencyMs: Long?): AiConfigState {
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_LAST_CONN_OK, ok)
        if (latencyMs != null) edit.putLong(KEY_LAST_LATENCY, latencyMs)
        edit.apply()
        return load(context)
    }

    fun logError(context: Context, modelId: String, message: String): AiConfigState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = parseErrors(prefs.getString(KEY_ERRORS, "[]").orEmpty())
        val updated = (listOf(AiErrorLogEntry(modelId = modelId, message = message.take(260))) + current).take(20)
        val arr = JSONArray()
        updated.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("ts", e.timestampMillis)
                put("model", e.modelId)
                put("msg", e.message)
            })
        }
        prefs.edit().putString(KEY_ERRORS, arr.toString()).apply()
        return load(context)
    }

    fun clearErrors(context: Context): AiConfigState {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ERRORS, "[]").apply()
        return load(context)
    }

    private fun parseErrors(raw: String): List<AiErrorLogEntry> = try {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            AiErrorLogEntry(
                id = o.optString("id"),
                timestampMillis = o.optLong("ts", System.currentTimeMillis()),
                modelId = o.optString("model", "gemini"),
                message = o.optString("msg")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}
