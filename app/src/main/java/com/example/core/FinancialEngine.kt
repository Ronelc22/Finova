package com.example.core

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow

object CurrencyHelper {
    val supportedCurrencies = listOf("DOP", "USD", "EUR", "MXN", "COP", "GBP")

    // Editable reference FX rates anchored to DOP
    val defaultDopRates = mapOf(
        "DOP" to 1.0,
        "USD" to 60.50,
        "EUR" to 65.80,
        "MXN" to 3.05,
        "COP" to 0.0145,
        "GBP" to 76.90
    )

    fun symbolFor(currency: String): String = when (currency.uppercase()) {
        "DOP" -> "RD$"
        "USD" -> "US$"
        "EUR" -> "€"
        "MXN" -> "MX$"
        "COP" -> "COL$"
        "GBP" -> "£"
        else -> "$currency "
    }

    fun convert(amount: Double, from: String, to: String, ratesToDop: Map<String, Double> = defaultDopRates): Double {
        if (from.equals(to, ignoreCase = true)) return amount
        val fromRate = ratesToDop[from.uppercase()] ?: 1.0
        val toRate = ratesToDop[to.uppercase()] ?: 1.0
        if (toRate == 0.0) return amount
        val inDop = amount * fromRate
        return inDop / toRate
    }

    fun format(amount: Double, currency: String = "DOP", masked: Boolean = false, decimals: Int = 2): String {
        if (masked) return "${symbolFor(currency)} •••••"
        val pattern = if (decimals == 0) "#,##0" else "#,##0.00"
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat(pattern, symbols)
        val sign = if (amount < 0) "-" else ""
        return "$sign${symbolFor(currency)}${df.format(kotlin.math.abs(amount))}"
    }

    fun formatCompact(amount: Double, currency: String = "DOP", masked: Boolean = false): String {
        if (masked) return "••••"
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        val sym = symbolFor(currency)
        return when {
            abs >= 1_000_000 -> "$sign$sym${String.format(Locale.US, "%.2fM", abs / 1_000_000)}"
            abs >= 10_000 -> "$sign$sym${String.format(Locale.US, "%.1fK", abs / 1_000)}"
            else -> format(amount, currency, false, 0)
        }
    }
}

object DateUtils {
    fun monthKey(millis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date(millis))
    }

    fun previousMonthKey(monthKey: String, offset: Int = -1): String {
        val parts = monthKey.split("-")
        val cal = Calendar.getInstance()
        cal.set(parts.getOrNull(0)?.toIntOrNull() ?: 2026, (parts.getOrNull(1)?.toIntOrNull() ?: 12) - 1, 1)
        cal.add(Calendar.MONTH, offset)
        return monthKey(cal.timeInMillis)
    }

    fun formatShortDate(millis: Long, lang: String = "es"): String {
        val locale = if (lang == "en") Locale.ENGLISH else Locale("es", "DO")
        return SimpleDateFormat("d MMM yyyy", locale).format(Date(millis))
    }

    fun formatDayMonth(millis: Long, lang: String = "es"): String {
        val locale = if (lang == "en") Locale.ENGLISH else Locale("es", "DO")
        return SimpleDateFormat("d MMM", locale).format(Date(millis))
    }

    fun formatMonthYear(monthKey: String, lang: String = "es"): String {
        val parts = monthKey.split("-")
        val cal = Calendar.getInstance()
        cal.set(parts.getOrNull(0)?.toIntOrNull() ?: 2026, (parts.getOrNull(1)?.toIntOrNull() ?: 12) - 1, 1)
        val locale = if (lang == "en") Locale.ENGLISH else Locale("es", "DO")
        return SimpleDateFormat("MMMM yyyy", locale).format(cal.time).replaceFirstChar { it.uppercase() }
    }

    fun periodStartMillis(period: TimePeriod, now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        when (period) {
            TimePeriod.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, -6)
            TimePeriod.MONTHLY -> cal.set(Calendar.DAY_OF_MONTH, 1)
            TimePeriod.QUARTERLY -> cal.add(Calendar.MONTH, -2).also { cal.set(Calendar.DAY_OF_MONTH, 1) }
            TimePeriod.YEARLY -> cal.set(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun advanceDate(millis: Long, frequency: RecurrenceFrequency): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        when (frequency) {
            RecurrenceFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurrenceFrequency.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7)
            RecurrenceFrequency.BIWEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 14)
            RecurrenceFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurrenceFrequency.QUARTERLY -> cal.add(Calendar.MONTH, 3)
            RecurrenceFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }

    fun daysUntil(targetMillis: Long, now: Long = System.currentTimeMillis()): Int {
        val diff = targetMillis - now
        return ceil(diff / 86_400_000.0).toInt()
    }
}

data class DebtStrategyResult(
    val strategyName: String,
    val totalMonths: Int,
    val totalInterest: Double,
    val interestSavedVsBaseline: Double,
    val monthsSavedVsBaseline: Int,
    val payoffOrder: List<String>,
    val balanceCurve: List<Double>
)

data class BudgetAlert(
    val category: String,
    val limit: Double,
    val spent: Double,
    val percentage: Int,
    val thresholdReached: Int // 50, 75, 90, 100
)

data class AmortizationSplit(
    val principalPortion: Double,
    val interestPortion: Double,
    val newRemainingBalance: Double
)

data class FinancialHealthReport(
    val totalNetWorth: Double,
    val liquidBalance: Double,
    val totalDebt: Double,
    val totalSavingsGoals: Double,
    val periodIncome: Double,
    val periodExpenses: Double,
    val availableCashflow: Double,
    val savingsRatePercent: Double,
    val debtToIncomePercent: Double,
    val committedIncomePercent: Double,
    val monthlySubscriptionEquivalent: Double,
    val annualSubscriptionProjection: Double,
    val liquidityRunwayMonths: Double,
    val recommendedMonthlySavings: Double,
    val topExpenseCategories: List<Pair<String, Double>>,
    val unusualExpenses: List<FinancialTransaction>,
    val budgetAlerts: List<BudgetAlert>,
    val upcomingPaymentsCount: Int,
    val overduePaymentsCount: Int,
    val highestInterestLoan: LoanItem?,
    val avalancheResult: DebtStrategyResult,
    val snowballResult: DebtStrategyResult,
    val monthlyCashflowSeries: List<Triple<String, Double, Double>>, // label, income, expense
    val netWorthEvolution: List<Pair<String, Double>>,
    val savingsEvolution: List<Pair<String, Double>>
)

object FinancialEngine {

    fun calculateMonthlyPayment(
        principal: Double,
        annualRatePercent: Double,
        installments: Int,
        method: AmortizationMethod = AmortizationMethod.FRENCH
    ): Double {
        if (principal <= 0.0 || installments <= 0) return 0.0
        val r = (annualRatePercent / 100.0) / 12.0
        if (r == 0.0) return principal / installments
        return if (method == AmortizationMethod.FRENCH) {
            principal * (r * (1.0 + r).pow(installments)) / ((1.0 + r).pow(installments) - 1.0)
        } else {
            // First month payment for German method (constant principal + interest on balance)
            (principal / installments) + (principal * r)
        }
    }

    fun calculatePaymentSplit(loan: LoanItem, amount: Double, extraordinary: Boolean): AmortizationSplit {
        if (amount <= 0.0 || loan.remainingBalance <= 0.0) {
            return AmortizationSplit(0.0, 0.0, loan.remainingBalance.coerceAtLeast(0.0))
        }
        val fees = if (extraordinary) 0.0 else loan.extraFees
        val usable = (amount - fees).coerceAtLeast(0.0)
        if (extraordinary) {
            val principalPaid = usable.coerceAtMost(loan.remainingBalance)
            return AmortizationSplit(principalPaid, 0.0, (loan.remainingBalance - principalPaid).coerceAtLeast(0.0))
        }
        val monthlyRate = (loan.annualInterestRate / 100.0) / 12.0
        val interestDue = (loan.remainingBalance * monthlyRate).coerceAtMost(usable)
        val principalPaid = (usable - interestDue).coerceAtMost(loan.remainingBalance)
        val newBal = (loan.remainingBalance - principalPaid).coerceAtLeast(0.0)
        return AmortizationSplit(principalPaid, interestDue, newBal)
    }

    fun simulateDebtStrategy(
        loans: List<LoanItem>,
        extraMonthlyPayment: Double,
        avalanche: Boolean,
        targetCurrency: String
    ): DebtStrategyResult {
        val activeLoans = loans.filter { it.remainingBalance > 0.01 && it.loanStatus() == LoanStatus.ACTIVE }
        if (activeLoans.isEmpty()) {
            return DebtStrategyResult(
                strategyName = if (avalanche) "Avalanche" else "Snowball",
                totalMonths = 0,
                totalInterest = 0.0,
                interestSavedVsBaseline = 0.0,
                monthsSavedVsBaseline = 0,
                payoffOrder = emptyList(),
                balanceCurve = listOf(0.0)
            )
        }

        val baseline = runDebtSimulation(activeLoans, 0.0, avalanche = false, targetCurrency)
        val simulated = runDebtSimulation(activeLoans, extraMonthlyPayment.coerceAtLeast(0.0), avalanche, targetCurrency)

        return DebtStrategyResult(
            strategyName = if (avalanche) "Avalanche" else "Snowball",
            totalMonths = simulated.months,
            totalInterest = simulated.interest,
            interestSavedVsBaseline = (baseline.interest - simulated.interest).coerceAtLeast(0.0),
            monthsSavedVsBaseline = (baseline.months - simulated.months).coerceAtLeast(0),
            payoffOrder = simulated.payoffOrder,
            balanceCurve = simulated.curve
        )
    }

    private data class SimOutput(val months: Int, val interest: Double, val payoffOrder: List<String>, val curve: List<Double>)

    private fun runDebtSimulation(
        loans: List<LoanItem>,
        extraMonthly: Double,
        avalanche: Boolean,
        targetCurrency: String
    ): SimOutput {
        data class MutableLoan(
            val name: String,
            var balance: Double,
            val monthlyRate: Double,
            val minPayment: Double
        )

        val state = loans.map {
            val bal = CurrencyHelper.convert(it.remainingBalance, it.currency, targetCurrency)
            val minPay = max(
                CurrencyHelper.convert(it.monthlyPayment, it.currency, targetCurrency),
                bal * ((it.annualInterestRate / 100.0) / 12.0) + 1.0
            )
            MutableLoan(it.name, bal, (it.annualInterestRate / 100.0) / 12.0, minPay)
        }.toMutableList()

        val initialTotal = state.sumOf { it.balance }
        val curve = mutableListOf(initialTotal)
        val payoffOrder = mutableListOf<String>()
        var totalInterest = 0.0
        var month = 0
        val maxMonths = 360

        while (state.any { it.balance > 0.01 } && month < maxMonths) {
            month++
            var freedBudget = extraMonthly

            // Accrue interest and pay minimums
            for (loan in state) {
                if (loan.balance <= 0.01) {
                    freedBudget += loan.minPayment
                    continue
                }
                val interest = loan.balance * loan.monthlyRate
                totalInterest += interest
                loan.balance += interest
                val pay = loan.minPayment.coerceAtMost(loan.balance)
                loan.balance -= pay
                if (loan.balance <= 0.01) {
                    freedBudget += (loan.minPayment - pay)
                    loan.balance = 0.0
                    if (loan.name !in payoffOrder) payoffOrder.add(loan.name)
                }
            }

            // Apply extra / snowball / avalanche budget to priority loan
            var remainingExtra = freedBudget
            while (remainingExtra > 0.01) {
                val target = state.filter { it.balance > 0.01 }.let { list ->
                    if (avalanche) list.maxByOrNull { it.monthlyRate }
                    else list.minByOrNull { it.balance }
                } ?: break

                val extraPay = remainingExtra.coerceAtMost(target.balance)
                target.balance -= extraPay
                remainingExtra -= extraPay
                if (target.balance <= 0.01) {
                    target.balance = 0.0
                    if (target.name !in payoffOrder) payoffOrder.add(target.name)
                }
            }

            if (month % 1 == 0) {
                curve.add(state.sumOf { it.balance })
            }
        }

        // Downsample curve if > 24 points for crisp chart rendering
        val compactCurve = if (curve.size > 24) {
            val step = (curve.size - 1) / 23.0
            (0..23).map { i -> curve[(i * step).toInt().coerceAtMost(curve.lastIndex)] }
        } else curve

        return SimOutput(month, totalInterest, payoffOrder, compactCurve)
    }

    fun calculateSubscriptionMonthlyEquivalent(sub: SubscriptionItem, targetCurrency: String): Double {
        if (sub.subStatus() != SubscriptionStatus.ACTIVE) return 0.0
        val converted = CurrencyHelper.convert(sub.price, sub.currency, targetCurrency)
        return when (sub.freq()) {
            RecurrenceFrequency.DAILY -> converted * 30.0
            RecurrenceFrequency.WEEKLY -> converted * 52.0 / 12.0
            RecurrenceFrequency.BIWEEKLY -> converted * 26.0 / 12.0
            RecurrenceFrequency.MONTHLY -> converted
            RecurrenceFrequency.QUARTERLY -> converted / 3.0
            RecurrenceFrequency.YEARLY -> converted / 12.0
        }
    }

    fun calculateGoalPace(goal: SavingsGoal): Pair<Double, Double> {
        val remaining = (goal.targetAmount - goal.savedAmount).coerceAtLeast(0.0)
        if (remaining <= 0.0) return 0.0 to 0.0
        val daysLeft = DateUtils.daysUntil(goal.deadlineDateMillis).coerceAtLeast(7)
        val weeksLeft = (daysLeft / 7.0).coerceAtLeast(1.0)
        val monthsLeft = (daysLeft / 30.44).coerceAtLeast(1.0)
        return (remaining / weeksLeft) to (remaining / monthsLeft)
    }

    fun computeCompoundSavings(monthlyDeposit: Double, annualRatePercent: Double, years: Int): Pair<Double, Double> {
        val months = (years * 12).coerceAtLeast(1)
        val r = (annualRatePercent / 100.0) / 12.0
        val contributed = monthlyDeposit * months
        val futureValue = if (r == 0.0) contributed
        else monthlyDeposit * (((1.0 + r).pow(months) - 1.0) / r)
        return contributed to futureValue
    }

    fun buildHealthReport(
        data: FinovaDataSnapshot,
        period: TimePeriod,
        extraDebtPayment: Double = 0.0
    ): FinancialHealthReport {
        val target = data.profile.primaryCurrency.ifBlank { "DOP" }
        val activeAccounts = data.accounts.filter { !it.archived }

        val totalAssets = activeAccounts
            .filter { it.accountType() != AccountType.CREDIT }
            .sumOf { CurrencyHelper.convert(it.currentBalance, it.currency, target) }

        val creditCardDebt = activeAccounts
            .filter { it.accountType() == AccountType.CREDIT && it.currentBalance < 0 }
            .sumOf { CurrencyHelper.convert(-it.currentBalance, it.currency, target) }

        val loansDebt = data.loans
            .filter { it.loanStatus() == LoanStatus.ACTIVE }
            .sumOf { CurrencyHelper.convert(it.remainingBalance, it.currency, target) }

        val totalDebt = loansDebt + creditCardDebt
        val liquidBalance = activeAccounts
            .filter { it.accountType() in listOf(AccountType.CASH, AccountType.BANK, AccountType.DEBIT, AccountType.WALLET) }
            .sumOf { CurrencyHelper.convert(it.currentBalance, it.currency, target) }
        val netWorth = totalAssets - totalDebt

        val totalSavingsGoals = data.goals.sumOf { CurrencyHelper.convert(it.savedAmount, it.currency, target) }

        val startMillis = DateUtils.periodStartMillis(period)
        val periodTx = data.transactions.filter { it.dateMillis >= startMillis }
        val periodIncome = periodTx
            .filter { it.transactionType() == TransactionType.INCOME }
            .sumOf { CurrencyHelper.convert(it.amount, it.currency, target) }
        val periodExpenses = periodTx
            .filter { it.transactionType() == TransactionType.EXPENSE }
            .sumOf { CurrencyHelper.convert(it.amount, it.currency, target) }

        val availableCashflow = periodIncome - periodExpenses
        val savingsRate = if (periodIncome > 0) ((availableCashflow / periodIncome) * 100.0).coerceIn(-100.0, 100.0) else 0.0

        val currentMonthKey = DateUtils.monthKey()
        val monthTx = data.transactions.filter { DateUtils.monthKey(it.dateMillis) == currentMonthKey }
        val monthIncome = monthTx.filter { it.transactionType() == TransactionType.INCOME }
            .sumOf { CurrencyHelper.convert(it.amount, it.currency, target) }
        val monthExpenses = monthTx.filter { it.transactionType() == TransactionType.EXPENSE }
            .sumOf { CurrencyHelper.convert(it.amount, it.currency, target) }

        val monthlyLoanPayments = data.loans
            .filter { it.loanStatus() == LoanStatus.ACTIVE }
            .sumOf { CurrencyHelper.convert(it.monthlyPayment, it.currency, target) }

        val monthlySubEq = data.subscriptions.sumOf { calculateSubscriptionMonthlyEquivalent(it, target) }
        val annualSubProj = monthlySubEq * 12.0

        val monthlyRecurring = data.recurringPayments
            .filter { it.recurringStatus() != RecurringStatus.PAID }
            .sumOf {
                val c = CurrencyHelper.convert(it.amount, it.currency, target)
                c / it.freq().monthsEquivalent
            }

        val dti = if (monthIncome > 0) ((monthlyLoanPayments / monthIncome) * 100.0).coerceIn(0.0, 200.0) else 0.0
        val committed = if (monthIncome > 0) (((monthlyLoanPayments + monthlySubEq + monthlyRecurring) / monthIncome) * 100.0).coerceIn(0.0, 200.0) else 0.0
        val runway = if (monthExpenses > 0) (liquidBalance / monthExpenses).coerceAtLeast(0.0) else 0.0
        val recommendedSavings = (monthIncome * 0.20).coerceAtLeast(0.0)

        val topCategories = periodTx
            .filter { it.transactionType() == TransactionType.EXPENSE }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { CurrencyHelper.convert(it.amount, it.currency, target) } }
            .toList()
            .sortedByDescending { it.second }

        // Unusual expense detection: > 1.6x category average (when >= 2 tx in category)
        val unusual = monthTx.filter { it.transactionType() == TransactionType.EXPENSE }
            .groupBy { it.category }
            .flatMap { (_, list) ->
                if (list.size < 2) emptyList()
                else {
                    val avg = list.map { CurrencyHelper.convert(it.amount, it.currency, target) }.average()
                    list.filter { CurrencyHelper.convert(it.amount, it.currency, target) > avg * 1.6 && CurrencyHelper.convert(it.amount, it.currency, target) > 500.0 }
                }
            }

        // Budget threshold alerts (50, 75, 90, 100%)
        val monthBudgets = data.budgets.filter { it.monthKey == currentMonthKey }
        val budgetAlerts = monthBudgets.mapNotNull { b ->
            val limit = CurrencyHelper.convert(b.monthlyLimit, b.currency, target)
            val spent = if (b.category == DefaultCategories.GENERAL_BUDGET) {
                monthExpenses
            } else {
                monthTx.filter { it.transactionType() == TransactionType.EXPENSE && it.category.equals(b.category, ignoreCase = true) }
                    .sumOf { CurrencyHelper.convert(it.amount, it.currency, target) }
            }
            if (limit <= 0) return@mapNotNull null
            val pct = ((spent / limit) * 100.0).toInt()
            val threshold = when {
                pct >= 100 -> 100
                pct >= 90 -> 90
                pct >= 75 -> 75
                pct >= 50 -> 50
                else -> 0
            }
            if (threshold >= 50) BudgetAlert(b.category, limit, spent, pct, threshold) else null
        }.sortedByDescending { it.percentage }

        val now = System.currentTimeMillis()
        val upcomingCount = data.recurringPayments.count {
            it.recurringStatus() == RecurringStatus.PENDING && DateUtils.daysUntil(it.dueDateMillis, now) in 0..7
        } + data.subscriptions.count {
            it.subStatus() == SubscriptionStatus.ACTIVE && DateUtils.daysUntil(it.nextBillingDateMillis, now) in 0..7
        }
        val overdueCount = data.recurringPayments.count {
            it.recurringStatus() == RecurringStatus.OVERDUE || (it.recurringStatus() == RecurringStatus.PENDING && it.dueDateMillis < now)
        }

        val highestInterest = data.loans
            .filter { it.loanStatus() == LoanStatus.ACTIVE && it.remainingBalance > 0 }
            .maxByOrNull { it.annualInterestRate }

        val avalanche = simulateDebtStrategy(data.loans, extraDebtPayment, avalanche = true, target)
        val snowball = simulateDebtStrategy(data.loans, extraDebtPayment, avalanche = false, target)

        // 6-month series for cashflow & net worth evolution
        val cal = Calendar.getInstance()
        val monthSeries = (5 downTo 0).map { offset ->
            val mCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            val key = DateUtils.monthKey(mCal.timeInMillis)
            val label = SimpleDateFormat("MMM", Locale("es", "DO")).format(mCal.time).replace(".", "").take(3).replaceFirstChar { it.uppercase() }
            val txM = data.transactions.filter { DateUtils.monthKey(it.dateMillis) == key }
            val inc = txM.filter { it.transactionType() == TransactionType.INCOME }.sumOf { CurrencyHelper.convert(it.amount, it.currency, target) }
            val exp = txM.filter { it.transactionType() == TransactionType.EXPENSE }.sumOf { CurrencyHelper.convert(it.amount, it.currency, target) }
            Triple(label, inc, exp)
        }

        // Reconstruct net worth backwards from current net worth using monthly net flows
        val nwPoints = mutableListOf<Pair<String, Double>>()
        var runningNw = netWorth
        for (item in monthSeries.reversed()) {
            nwPoints.add(item.first to runningNw)
            runningNw -= (item.second - item.third)
        }
        nwPoints.reverse()

        // Savings evolution
        val savPoints = mutableListOf<Pair<String, Double>>()
        var runningSav = totalSavingsGoals
        for (item in monthSeries.reversed()) {
            savPoints.add(item.first to runningSav.coerceAtLeast(0.0))
            val savedDelta = ((item.second - item.third).coerceAtLeast(0.0)) * 0.35
            runningSav -= savedDelta
        }
        savPoints.reverse()

        return FinancialHealthReport(
            totalNetWorth = netWorth,
            liquidBalance = liquidBalance,
            totalDebt = totalDebt,
            totalSavingsGoals = totalSavingsGoals,
            periodIncome = periodIncome,
            periodExpenses = periodExpenses,
            availableCashflow = availableCashflow,
            savingsRatePercent = savingsRate,
            debtToIncomePercent = dti,
            committedIncomePercent = committed,
            monthlySubscriptionEquivalent = monthlySubEq,
            annualSubscriptionProjection = annualSubProj,
            liquidityRunwayMonths = runway,
            recommendedMonthlySavings = recommendedSavings,
            topExpenseCategories = topCategories,
            unusualExpenses = unusual,
            budgetAlerts = budgetAlerts,
            upcomingPaymentsCount = upcomingCount,
            overduePaymentsCount = overdueCount,
            highestInterestLoan = highestInterest,
            avalancheResult = avalanche,
            snowballResult = snowball,
            monthlyCashflowSeries = monthSeries,
            netWorthEvolution = nwPoints,
            savingsEvolution = savPoints
        )
    }

    fun buildAdvisorSummaryContext(data: FinovaDataSnapshot, report: FinancialHealthReport): String {
        val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
        val sb = StringBuilder()
        sb.appendLine("Moneda principal: $cur")
        sb.appendLine("Patrimonio neto: ${CurrencyHelper.format(report.totalNetWorth, cur)}")
        sb.appendLine("Liquidez disponible: ${CurrencyHelper.format(report.liquidBalance, cur)}")
        sb.appendLine("Ingresos período: ${CurrencyHelper.format(report.periodIncome, cur)}")
        sb.appendLine("Gastos período: ${CurrencyHelper.format(report.periodExpenses, cur)}")
        sb.appendLine("Flujo neto: ${CurrencyHelper.format(report.availableCashflow, cur)}")
        sb.appendLine("Tasa de ahorro: ${String.format(Locale.US, "%.1f", report.savingsRatePercent)}%")
        sb.appendLine("Deuda total: ${CurrencyHelper.format(report.totalDebt, cur)}")
        sb.appendLine("Deuda/Ingreso mensual (DTI): ${String.format(Locale.US, "%.1f", report.debtToIncomePercent)}%")
        sb.appendLine("Ingreso comprometido: ${String.format(Locale.US, "%.1f", report.committedIncomePercent)}%")
        sb.appendLine("Ahorros en metas: ${CurrencyHelper.format(report.totalSavingsGoals, cur)}")
        sb.appendLine("Suscripciones eq. mensual: ${CurrencyHelper.format(report.monthlySubscriptionEquivalent, cur)} (anual: ${CurrencyHelper.format(report.annualSubscriptionProjection, cur)})")
        sb.appendLine("Meses de cobertura liquidez: ${String.format(Locale.US, "%.1f", report.liquidityRunwayMonths)}")
        if (report.topExpenseCategories.isNotEmpty()) {
            sb.appendLine("Principales categorías de gasto:")
            report.topExpenseCategories.take(5).forEach { (cat, amt) ->
                sb.appendLine(" - $cat: ${CurrencyHelper.format(amt, cur)}")
            }
        }
        if (data.loans.isNotEmpty()) {
            sb.appendLine("Préstamos activos:")
            data.loans.filter { it.loanStatus() == LoanStatus.ACTIVE }.forEach {
                sb.appendLine(" - ${it.name} (${it.lender}): saldo ${CurrencyHelper.format(it.remainingBalance, it.currency)}, tasa ${it.annualInterestRate}%, cuota ${CurrencyHelper.format(it.monthlyPayment, it.currency)}")
            }
            sb.appendLine("Simulación Avalancha: ${report.avalancheResult.totalMonths} meses, interés ${CurrencyHelper.format(report.avalancheResult.totalInterest, cur)}, ahorro vs base ${CurrencyHelper.format(report.avalancheResult.interestSavedVsBaseline, cur)}")
            sb.appendLine("Simulación Bola de Nieve: ${report.snowballResult.totalMonths} meses, interés ${CurrencyHelper.format(report.snowballResult.totalInterest, cur)}, ahorro vs base ${CurrencyHelper.format(report.snowballResult.interestSavedVsBaseline, cur)}")
        }
        if (report.budgetAlerts.isNotEmpty()) {
            sb.appendLine("Alertas de presupuesto:")
            report.budgetAlerts.forEach {
                sb.appendLine(" - ${it.category}: ${it.percentage}% usado (${CurrencyHelper.format(it.spent, cur)} / ${CurrencyHelper.format(it.limit, cur)})")
            }
        }
        return sb.toString()
    }
}
