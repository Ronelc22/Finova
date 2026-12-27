package com.example.data

import com.example.core.*
import com.example.sync.DetectedTransaction
import com.example.sync.DetectionStatus
import java.text.Normalizer

data class LocalAiAnswer(
    val text: String,
    val toolsUsed: List<String>,
    val contentKind: String = "INFO",
    val elapsedMs: Long
)

/**
 * Deterministic, ultra-fast (<5 ms) local solver for straightforward financial queries.
 * Reserves Gemini for natural-language interpretation, multi-step operations, and complex analysis.
 */
object FinovaLocalAiRouter {

    private fun norm(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .trim()

    fun tryAnswerLocally(
        query: String,
        snapshot: FinovaDataSnapshot,
        report: FinancialHealthReport,
        pendingDetections: List<DetectedTransaction>
    ): LocalAiAnswer? {
        val startNs = System.nanoTime()
        val q = norm(query)
        val isEn = snapshot.profile.language == "en"
        val cur = snapshot.profile.primaryCurrency.ifBlank { "DOP" }
        val masked = snapshot.profile.hideBalances

        // Never hijack write/action intents or complex analytical requests
        val writeHints = listOf(
            "registra", "agrega", "crea", "anota", "guarda", "elimina", "borra",
            "modifica", "cambia", "actualiza", "transfiere", "transferir", "paga ",
            "abona", "presupuesto", "recordatorio", "plan", "estrategia", "avalancha",
            "bola de nieve", "recomienda", "puedo comprar", "register", "add ", "create",
            "delete", "update", "transfer", "strategy", "recommend"
        )
        if (writeHints.any { it in q }) return null

        val result: Pair<String, List<String>>? = when {
            // 1. Pending bank detections
            listOf("pendientes por confirmar", "movimientos pendientes", "detecciones", "sincronizacion", "por revisar", "pending detections").any { it in q } -> {
                val pend = pendingDetections.filter { it.status == DetectionStatus.PENDING }
                val text = if (pend.isEmpty()) {
                    if (isEn) "You have no pending bank movements to review right now."
                    else "No tienes movimientos bancarios pendientes de revisión en este momento."
                } else {
                    val lines = pend.take(5).joinToString("\n") { d ->
                        val amt = d.amount?.let { CurrencyHelper.format(it, d.currency, masked) } ?: "Incompleto"
                        "• ${d.bankId.shortName}: ${d.merchantOrBeneficiary.ifBlank { d.operationType.labelEs }} ($amt)"
                    }
                    if (isEn) "Pending review (${pend.size}):\n$lines"
                    else "Tienes ${pend.size} movimiento(s) pendiente(s) de confirmar:\n$lines\n(No afectan tus saldos hasta que confirmes.)"
                }
                text to listOf("get_pending_detections")
            }

            // 2. Simple balance / net worth query
            listOf("mi balance", "balance total", "cuanto dinero tengo", "mi saldo", "saldo total", "patrimonio", "my balance", "net worth").any { it in q } -> {
                val text = if (isEn) {
                    "Current real balances ($cur):\n" +
                        "• Liquid balance: ${CurrencyHelper.format(report.liquidBalance, cur, masked)}\n" +
                        "• Net worth: ${CurrencyHelper.format(report.totalNetWorth, cur, masked)}\n" +
                        "• Total debt: ${CurrencyHelper.format(report.totalDebt, cur, masked)}\n" +
                        "• Savings goals: ${CurrencyHelper.format(report.totalSavingsGoals, cur, masked)}"
                } else {
                    "Resumen real actual ($cur):\n" +
                        "• Balance líquido: ${CurrencyHelper.format(report.liquidBalance, cur, masked)}\n" +
                        "• Patrimonio neto: ${CurrencyHelper.format(report.totalNetWorth, cur, masked)}\n" +
                        "• Deuda total: ${CurrencyHelper.format(report.totalDebt, cur, masked)}\n" +
                        "• Ahorro en metas: ${CurrencyHelper.format(report.totalSavingsGoals, cur, masked)}"
                }
                text to listOf("get_balance")
            }

            // 3. Monthly spending / income / cashflow sum
            listOf("cuanto gaste", "total de gastos", "mis gastos del mes", "cuanto he gastado", "cuanto gane", "mis ingresos", "flujo disponible", "resumen del mes", "how much did i spend").any { it in q } -> {
                val topCats = report.topExpenseCategories.take(3).joinToString(", ") { (c, a) ->
                    "$c (${CurrencyHelper.formatCompact(a, cur, masked)})"
                }
                val text = if (isEn) {
                    "Current period summary ($cur):\n" +
                        "• Income: ${CurrencyHelper.format(report.periodIncome, cur, masked)}\n" +
                        "• Expenses: ${CurrencyHelper.format(report.periodExpenses, cur, masked)}\n" +
                        "• Cashflow: ${CurrencyHelper.format(report.availableCashflow, cur, masked)}\n" +
                        "• Savings rate: ${String.format("%.1f%%", report.savingsRatePercent)}" +
                        if (topCats.isNotBlank()) "\n• Top categories: $topCats" else ""
                } else {
                    "Resumen real del período ($cur):\n" +
                        "• Ingresos: ${CurrencyHelper.format(report.periodIncome, cur, masked)}\n" +
                        "• Gastos: ${CurrencyHelper.format(report.periodExpenses, cur, masked)}\n" +
                        "• Flujo disponible: ${CurrencyHelper.format(report.availableCashflow, cur, masked)}\n" +
                        "• Tasa de ahorro: ${String.format("%.1f%%", report.savingsRatePercent)}" +
                        if (topCats.isNotBlank()) "\n• Mayores gastos: $topCats" else ""
                }
                text to listOf("get_financial_summary")
            }

            // 4. Debt analysis & overview (instant deterministic Avalanche vs Snowball math!)
            listOf("analiza mis deudas", "analisis de deudas", "analyze my debts", "cuanto debo", "total de deudas", "mis deudas", "mis prestamos", "my debts", "how much do i owe").any { it in q } -> {
                val activeLoans = snapshot.loans.filter { it.loanStatus() == LoanStatus.ACTIVE && it.remainingBalance > 0.01 }
                val text = if (activeLoans.isEmpty()) {
                    if (isEn) "You have no active loans or debts registered."
                    else "No tienes préstamos ni deudas activas registradas."
                } else {
                    val lines = activeLoans.take(4).joinToString("\n") { l ->
                        "• ${l.name}: ${CurrencyHelper.format(l.remainingBalance, l.currency, masked)} (${l.annualInterestRate}%)"
                    }
                    val av = report.avalancheResult
                    val sb = report.snowballResult
                    val topLoan = report.highestInterestLoan
                    if (isEn) {
                        buildString {
                            append("Active debts (${CurrencyHelper.format(report.totalDebt, cur, masked)} · DTI ${String.format("%.1f%%", report.debtToIncomePercent)}):\n$lines")
                            if (av.totalMonths > 0) {
                                append("\n\nPayoff comparison (real data):")
                                append("\n• Avalanche: ${av.totalMonths} mo · Est. interest ${CurrencyHelper.formatCompact(av.totalInterest, cur, masked)}")
                                append("\n• Snowball: ${sb.totalMonths} mo · Est. interest ${CurrencyHelper.formatCompact(sb.totalInterest, cur, masked)}")
                            }
                            if (topLoan != null) append("\n• Highest rate: ${topLoan.name} (${topLoan.annualInterestRate}%)")
                        }
                    } else {
                        buildString {
                            append("Análisis real de tus deudas (${CurrencyHelper.format(report.totalDebt, cur, masked)} · DTI ${String.format("%.1f%%", report.debtToIncomePercent)}):\n$lines")
                            if (av.totalMonths > 0) {
                                append("\n\nComparación de estrategias (estimación):")
                                append("\n• Avalancha: ${av.totalMonths} meses · Interés ${CurrencyHelper.formatCompact(av.totalInterest, cur, masked)}")
                                append("\n• Bola de nieve: ${sb.totalMonths} meses · Interés ${CurrencyHelper.formatCompact(sb.totalInterest, cur, masked)}")
                            }
                            if (topLoan != null) append("\n• Prioridad por tasa: ${topLoan.name} (${topLoan.annualInterestRate}%)")
                        }
                    }
                }
                text to listOf("get_debts", "simulate_payoff")
            }

            // 4b. Instant financial health diagnostic
            listOf("diagnostico", "salud financiera", "como voy", "mi situacion", "financial health").any { it in q } -> {
                val topAlert = report.budgetAlerts.firstOrNull()?.let {
                    if (isEn) "${it.category} (${it.percentage}%)" else "${it.category} (${it.percentage}%)"
                }
                val text = if (isEn) {
                    "Financial diagnostic ($cur · real data):\n" +
                        "• Net worth: ${CurrencyHelper.format(report.totalNetWorth, cur, masked)}\n" +
                        "• Monthly cashflow: ${CurrencyHelper.format(report.availableCashflow, cur, masked)}\n" +
                        "• Savings rate: ${String.format("%.1f%%", report.savingsRatePercent)}\n" +
                        "• Liquidity runway: ${String.format("%.1f", report.liquidityRunwayMonths)} mo\n" +
                        "• Debt/Income: ${String.format("%.1f%%", report.debtToIncomePercent)}" +
                        (if (topAlert != null) "\n• Budget alert: $topAlert" else "")
                } else {
                    "Diagnóstico rápido ($cur · datos reales):\n" +
                        "• Patrimonio neto: ${CurrencyHelper.format(report.totalNetWorth, cur, masked)}\n" +
                        "• Flujo disponible: ${CurrencyHelper.format(report.availableCashflow, cur, masked)}\n" +
                        "• Tasa de ahorro: ${String.format("%.1f%%", report.savingsRatePercent)}\n" +
                        "• Respaldo de liquidez: ${String.format("%.1f", report.liquidityRunwayMonths)} meses\n" +
                        "• Deuda/Ingreso: ${String.format("%.1f%%", report.debtToIncomePercent)}" +
                        (if (topAlert != null) "\n• Alerta presupuesto: $topAlert" else "")
                }
                text to listOf("get_financial_summary")
            }

            // 5. Upcoming recurring payments & subscriptions
            listOf("pagos pendientes", "proximos pagos", "recurrentes", "mis suscripciones", "upcoming bills", "my subscriptions").any { it in q } -> {
                val pendingBills = snapshot.recurringPayments.filter { it.active && it.recurringStatus() != RecurringStatus.PAID }
                    .sortedBy { it.dueDateMillis }
                val activeSubs = snapshot.subscriptions.filter { it.subStatus() == SubscriptionStatus.ACTIVE }
                val billLines = pendingBills.take(4).joinToString("\n") { r ->
                    "• ${r.name}: ${CurrencyHelper.format(r.amount, r.currency, masked)} (${DateUtils.formatDayMonth(r.dueDateMillis, snapshot.profile.language)})"
                }
                val text = if (pendingBills.isEmpty() && activeSubs.isEmpty()) {
                    if (isEn) "No upcoming bills or active subscriptions registered."
                    else "No tienes pagos recurrentes pendientes ni suscripciones activas."
                } else {
                    buildString {
                        if (pendingBills.isNotEmpty()) {
                            append(if (isEn) "Upcoming bills (${pendingBills.size}):\n$billLines" else "Pagos próximos (${pendingBills.size}):\n$billLines")
                        }
                        if (activeSubs.isNotEmpty()) {
                            if (isNotEmpty()) append("\n")
                            append(
                                if (isEn) "Active subscriptions: ${activeSubs.size} (${CurrencyHelper.format(report.monthlySubscriptionEquivalent, cur, masked)}/mo)"
                                else "Suscripciones activas: ${activeSubs.size} (${CurrencyHelper.format(report.monthlySubscriptionEquivalent, cur, masked)}/mes)"
                            )
                        }
                    }
                }
                text to listOf("get_recurring_payments")
            }

            // 6. Recent transactions list
            listOf("ultimos movimientos", "mis movimientos", "ultimas transacciones", "recent transactions").any { it in q } -> {
                val recent = snapshot.transactions.sortedByDescending { it.dateMillis }.take(5)
                val text = if (recent.isEmpty()) {
                    if (isEn) "No transactions registered yet."
                    else "Aún no tienes movimientos registrados."
                } else {
                    val lines = recent.joinToString("\n") { tx ->
                        val sign = if (tx.transactionType() == TransactionType.INCOME) "+" else if (tx.transactionType() == TransactionType.EXPENSE) "-" else "⇄"
                        "• $sign${CurrencyHelper.format(tx.amount, tx.currency, masked)} · ${tx.description}"
                    }
                    if (isEn) "Latest transactions:\n$lines" else "Últimos movimientos:\n$lines"
                }
                text to listOf("get_transactions")
            }

            else -> null
        }
        val matched = result ?: return null

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return LocalAiAnswer(
            text = matched.first,
            toolsUsed = matched.second,
            contentKind = "INFO",
            elapsedMs = elapsedMs
        )
    }
}
