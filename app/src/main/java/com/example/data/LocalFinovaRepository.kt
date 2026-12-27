package com.example.data

import android.content.Context
import com.example.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object GuestModePrefs {
    private const val PREFS = "finova_guest_prefs"
    private const val KEY_GUEST = "guest_mode_enabled"

    fun isGuestMode(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_GUEST, false)

    fun setGuestMode(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_GUEST, enabled)
            .apply()
    }
}

class LocalFinovaRepository(context: Context) : FinovaDataSource {
    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, "finova_guest_data.json")
    private val mutex = Mutex()
    private val state = MutableStateFlow(loadSnapshot())

    private fun newId(): String = UUID.randomUUID().toString()

    override fun observeProfile(userId: String): Flow<UserProfile> = state.map { it.profile }
    override fun observeAccounts(userId: String): Flow<List<FinancialAccount>> =
        state.map { s -> s.accounts.sortedBy { it.name.lowercase() } }
    override fun observeTransactions(userId: String): Flow<List<FinancialTransaction>> =
        state.map { s -> s.transactions.sortedByDescending { it.dateMillis } }
    override fun observeBudgets(userId: String): Flow<List<BudgetItem>> = state.map { it.budgets }
    override fun observeLoans(userId: String): Flow<List<LoanItem>> =
        state.map { s -> s.loans.sortedByDescending { it.annualInterestRate } }
    override fun observeLoanPayments(userId: String): Flow<List<LoanPayment>> =
        state.map { s -> s.loanPayments.sortedByDescending { it.dateMillis } }
    override fun observeRecurring(userId: String): Flow<List<RecurringPayment>> =
        state.map { s -> s.recurringPayments.sortedBy { it.dueDateMillis } }
    override fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>> =
        state.map { s -> s.subscriptions.sortedBy { it.nextBillingDateMillis } }
    override fun observeGoals(userId: String): Flow<List<SavingsGoal>> =
        state.map { s -> s.goals.sortedBy { it.deadlineDateMillis } }
    override fun observeCustomCategories(userId: String): Flow<List<CustomCategory>> =
        state.map { it.customCategories }

    private val aiMessagesFile = File(appContext.filesDir, "finova_guest_ai_messages.json")
    private val aiMessagesState = MutableStateFlow(loadAiMessages())

    override fun observeAiMessages(userId: String): Flow<List<AiMessageRecord>> =
        aiMessagesState.map { list -> list.sortedBy { it.createdAtMillis } }

    private suspend fun mutate(block: (FinovaDataSnapshot) -> FinovaDataSnapshot): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val updated = block(state.value)
                    state.value = updated
                    saveSnapshot(updated)
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    override suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> = mutate { snap ->
        val appearance = AppearancePrefs.load(appContext)
        if (snap.profile.userId.isBlank()) {
            snap.copy(
                profile = snap.profile.copy(
                    id = "local_guest",
                    userId = "local_guest",
                    displayName = displayName.ifBlank { "Invitado" },
                    themeMode = appearance.themeMode,
                    visualStyle = appearance.visualStyle,
                    accentColorHex = appearance.accentColorHex,
                    customAccentColors = appearance.customAccentColors,
                    glassIntensity = appearance.glassIntensity.toDouble(),
                    surfaceTransparency = appearance.surfaceTransparency.toDouble(),
                    blurRadiusDp = appearance.blurRadiusDp.toDouble(),
                    cardCornerRadiusDp = appearance.cardCornerRadiusDp.toDouble(),
                    buttonStyle = appearance.buttonStyle,
                    chartStyle = appearance.chartStyle,
                    visualDensity = appearance.visualDensity
                )
            )
        } else {
            snap
        }
    }

    override suspend fun updateProfile(userId: String, updates: Map<String, Any?>): Result<Unit> = mutate { snap ->
        var p = snap.profile
        (updates["displayName"] as? String)?.let { p = p.copy(displayName = it.take(120)) }
        (updates["primaryCurrency"] as? String)?.let { p = p.copy(primaryCurrency = it.uppercase().take(5)) }
        (updates["language"] as? String)?.let { p = p.copy(language = it) }
        (updates["themeMode"] as? String)?.let { p = p.copy(themeMode = it) }
        (updates["biometricsEnabled"] as? Boolean)?.let { p = p.copy(biometricsEnabled = it) }
        (updates["hideBalances"] as? Boolean)?.let { p = p.copy(hideBalances = it) }
        (updates["notificationsEnabled"] as? Boolean)?.let { p = p.copy(notificationsEnabled = it) }
        (updates["pinHash"] as? String)?.let { p = p.copy(pinHash = it) }
        (updates["pinSalt"] as? String)?.let { p = p.copy(pinSalt = it) }
        (updates["visualStyle"] as? String)?.let { p = p.copy(visualStyle = it) }
        (updates["accentColorHex"] as? String)?.let { p = p.copy(accentColorHex = it) }
        @Suppress("UNCHECKED_CAST")
        (updates["customAccentColors"] as? List<*>)?.let { list ->
            p = p.copy(customAccentColors = list.filterIsInstance<String>().take(8))
        }
        (updates["glassIntensity"] as? Number)?.let { p = p.copy(glassIntensity = it.toDouble()) }
        (updates["surfaceTransparency"] as? Number)?.let { p = p.copy(surfaceTransparency = it.toDouble()) }
        (updates["blurRadiusDp"] as? Number)?.let { p = p.copy(blurRadiusDp = it.toDouble()) }
        (updates["cardCornerRadiusDp"] as? Number)?.let { p = p.copy(cardCornerRadiusDp = it.toDouble()) }
        (updates["buttonStyle"] as? String)?.let { p = p.copy(buttonStyle = it) }
        (updates["chartStyle"] as? String)?.let { p = p.copy(chartStyle = it) }
        (updates["visualDensity"] as? String)?.let { p = p.copy(visualDensity = it) }
        snap.copy(profile = p)
    }

    override suspend fun saveAccount(userId: String, account: FinancialAccount, isNew: Boolean): Result<Unit> =
        mutate { snap ->
            if (isNew || account.id.isBlank()) {
                snap.copy(accounts = snap.accounts + account.copy(id = newId(), name = account.name.trim().take(80)))
            } else {
                snap.copy(accounts = snap.accounts.map {
                    if (it.id == account.id) account.copy(name = account.name.trim().take(80)) else it
                })
            }
        }

    override suspend fun toggleArchiveAccount(userId: String, account: FinancialAccount): Result<Unit> =
        saveAccount(userId, account.copy(archived = !account.archived), isNew = false)

    override suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> = mutate { snap ->
        snap.copy(accounts = snap.accounts.filterNot { it.id == accountId })
    }

    override suspend fun addTransaction(
        userId: String,
        tx: FinancialTransaction,
        accounts: List<FinancialAccount>
    ): Result<Unit> = mutate { snap ->
        require(tx.amount > 0.0) { "El monto debe ser mayor que cero." }
        if (!tx.idempotencyKey.isNullOrBlank() && snap.transactions.any { it.idempotencyKey == tx.idempotencyKey }) {
            return@mutate snap
        }
        val src = snap.accounts.firstOrNull { it.id == tx.accountId }
            ?: error("Cuenta de origen no encontrada.")
        val convSrc = CurrencyHelper.convert(tx.amount, tx.currency, src.currency)
        val newTx = tx.copy(id = newId(), category = tx.category.trim().ifBlank { "Otros" }.take(60))

        val updatedAccounts = when (tx.transactionType()) {
            TransactionType.INCOME -> snap.accounts.map {
                if (it.id == src.id) it.copy(currentBalance = it.currentBalance + convSrc) else it
            }
            TransactionType.EXPENSE -> snap.accounts.map {
                if (it.id == src.id) it.copy(currentBalance = it.currentBalance - convSrc) else it
            }
            TransactionType.TRANSFER -> {
                val destId = tx.toAccountId ?: error("Selecciona una cuenta destino.")
                require(destId != src.id) { "La cuenta origen y destino no pueden ser iguales." }
                val dest = snap.accounts.firstOrNull { it.id == destId }
                    ?: error("Cuenta destino no encontrada.")
                val convDest = CurrencyHelper.convert(tx.amount, tx.currency, dest.currency)
                snap.accounts.map {
                    when (it.id) {
                        src.id -> it.copy(currentBalance = it.currentBalance - convSrc)
                        dest.id -> it.copy(currentBalance = it.currentBalance + convDest)
                        else -> it
                    }
                }
            }
        }
        snap.copy(accounts = updatedAccounts, transactions = snap.transactions + newTx)
    }

    override suspend fun updateTransaction(
        userId: String,
        oldTx: FinancialTransaction,
        newTx: FinancialTransaction,
        accounts: List<FinancialAccount>
    ): Result<Unit> = mutate { snap ->
        require(newTx.amount > 0.0) { "El monto debe ser mayor que cero." }
        val deltas = mutableMapOf<String, Double>()
        fun addDelta(id: String?, d: Double) {
            if (!id.isNullOrBlank()) deltas[id] = (deltas[id] ?: 0.0) + d
        }
        val oldSrc = snap.accounts.firstOrNull { it.id == oldTx.accountId }
        if (oldSrc != null) {
            val c = CurrencyHelper.convert(oldTx.amount, oldTx.currency, oldSrc.currency)
            when (oldTx.transactionType()) {
                TransactionType.INCOME -> addDelta(oldSrc.id, -c)
                TransactionType.EXPENSE -> addDelta(oldSrc.id, +c)
                TransactionType.TRANSFER -> {
                    addDelta(oldSrc.id, +c)
                    snap.accounts.firstOrNull { it.id == oldTx.toAccountId }?.let { dest ->
                        addDelta(dest.id, -CurrencyHelper.convert(oldTx.amount, oldTx.currency, dest.currency))
                    }
                }
            }
        }
        val newSrc = snap.accounts.firstOrNull { it.id == newTx.accountId } ?: error("Cuenta no encontrada.")
        val nc = CurrencyHelper.convert(newTx.amount, newTx.currency, newSrc.currency)
        when (newTx.transactionType()) {
            TransactionType.INCOME -> addDelta(newSrc.id, +nc)
            TransactionType.EXPENSE -> addDelta(newSrc.id, -nc)
            TransactionType.TRANSFER -> {
                val dest = snap.accounts.firstOrNull { it.id == newTx.toAccountId } ?: error("Cuenta destino no encontrada.")
                addDelta(newSrc.id, -nc)
                addDelta(dest.id, +CurrencyHelper.convert(newTx.amount, newTx.currency, dest.currency))
            }
        }
        val updatedAccounts = snap.accounts.map { acc ->
            val d = deltas[acc.id] ?: 0.0
            if (kotlin.math.abs(d) > 0.0001) acc.copy(currentBalance = acc.currentBalance + d) else acc
        }
        snap.copy(
            accounts = updatedAccounts,
            transactions = snap.transactions.map { if (it.id == oldTx.id) newTx.copy(id = oldTx.id) else it }
        )
    }

    override suspend fun deleteTransaction(
        userId: String,
        tx: FinancialTransaction,
        accounts: List<FinancialAccount>
    ): Result<Unit> = mutate { snap ->
        val src = snap.accounts.firstOrNull { it.id == tx.accountId }
        val updatedAccounts = if (src != null) {
            val conv = CurrencyHelper.convert(tx.amount, tx.currency, src.currency)
            when (tx.transactionType()) {
                TransactionType.INCOME -> snap.accounts.map {
                    if (it.id == src.id) it.copy(currentBalance = it.currentBalance - conv) else it
                }
                TransactionType.EXPENSE -> snap.accounts.map {
                    if (it.id == src.id) it.copy(currentBalance = it.currentBalance + conv) else it
                }
                TransactionType.TRANSFER -> {
                    val dest = snap.accounts.firstOrNull { it.id == tx.toAccountId }
                    val convDest = if (dest != null) CurrencyHelper.convert(tx.amount, tx.currency, dest.currency) else 0.0
                    snap.accounts.map {
                        when (it.id) {
                            src.id -> it.copy(currentBalance = it.currentBalance + conv)
                            dest?.id -> it.copy(currentBalance = it.currentBalance - convDest)
                            else -> it
                        }
                    }
                }
            }
        } else snap.accounts
        snap.copy(accounts = updatedAccounts, transactions = snap.transactions.filterNot { it.id == tx.id })
    }

    override suspend fun saveBudget(userId: String, budget: BudgetItem, existingId: String?): Result<Unit> =
        mutate { snap ->
            require(budget.monthlyLimit > 0.0) { "El límite debe ser mayor que cero." }
            if (existingId.isNullOrBlank()) {
                snap.copy(budgets = snap.budgets + budget.copy(id = newId()))
            } else {
                snap.copy(budgets = snap.budgets.map { if (it.id == existingId) budget.copy(id = existingId) else it })
            }
        }

    override suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> = mutate { snap ->
        snap.copy(budgets = snap.budgets.filterNot { it.id == budgetId })
    }

    override suspend fun saveLoan(userId: String, loan: LoanItem): Result<Unit> = mutate { snap ->
        require(loan.initialPrincipal > 0.0) { "El capital inicial debe ser mayor que cero." }
        val monthly = if (loan.monthlyPayment > 0.0) loan.monthlyPayment
        else FinancialEngine.calculateMonthlyPayment(
            loan.initialPrincipal, loan.annualInterestRate, loan.totalInstallments.toInt(), loan.method()
        )
        val created = loan.copy(
            id = newId(),
            monthlyPayment = monthly,
            remainingBalance = loan.remainingBalance.coerceAtLeast(0.0),
            status = if (loan.remainingBalance <= 0.01) LoanStatus.PAID_OFF.name else LoanStatus.ACTIVE.name
        )
        snap.copy(loans = snap.loans + created)
    }

    override suspend fun registerLoanPaymentAtomic(
        userId: String,
        loan: LoanItem,
        account: FinancialAccount,
        amount: Double,
        extraordinary: Boolean,
        notes: String?
    ): Result<Unit> = mutate { snap ->
        require(amount > 0.0) { "El pago debe ser mayor que cero." }
        val split = FinancialEngine.calculatePaymentSplit(loan, amount, extraordinary)
        val fees = if (extraordinary) 0.0 else loan.extraFees
        val ded = CurrencyHelper.convert(amount, loan.currency, account.currency)
        val txId = newId()
        val tx = FinancialTransaction(
            id = txId,
            type = TransactionType.EXPENSE.name,
            amount = amount,
            currency = loan.currency,
            dateMillis = System.currentTimeMillis(),
            accountId = account.id,
            category = "Préstamos",
            description = if (extraordinary) "Abono extraordinario: ${loan.name}" else "Cuota préstamo: ${loan.name}",
            notes = notes,
            tags = listOf(if (extraordinary) "abono-extra" else "cuota-prestamo"),
            loanId = loan.id
        )
        val lp = LoanPayment(
            id = newId(),
            loanId = loan.id,
            accountId = account.id,
            amount = amount,
            principalPortion = split.principalPortion,
            interestPortion = split.interestPortion,
            feesPortion = fees,
            extraordinary = extraordinary,
            dateMillis = System.currentTimeMillis(),
            notes = notes,
            transactionId = txId
        )
        val updatedLoan = loan.copy(
            remainingBalance = split.newRemainingBalance,
            interestPaid = loan.interestPaid + split.interestPortion,
            totalPaid = loan.totalPaid + amount,
            paidInstallments = if (extraordinary) loan.paidInstallments else loan.paidInstallments + 1L,
            nextPaymentDateMillis = if (extraordinary) loan.nextPaymentDateMillis
            else DateUtils.advanceDate(loan.nextPaymentDateMillis, RecurrenceFrequency.safeParse(loan.paymentFrequency)),
            status = if (split.newRemainingBalance <= 0.01) LoanStatus.PAID_OFF.name else LoanStatus.ACTIVE.name
        )
        snap.copy(
            accounts = snap.accounts.map { if (it.id == account.id) it.copy(currentBalance = it.currentBalance - ded) else it },
            transactions = snap.transactions + tx,
            loanPayments = snap.loanPayments + lp,
            loans = snap.loans.map { if (it.id == loan.id) updatedLoan else it }
        )
    }

    override suspend fun deleteLoan(userId: String, loanId: String): Result<Unit> = mutate { snap ->
        snap.copy(loans = snap.loans.filterNot { it.id == loanId })
    }

    override suspend fun saveRecurring(userId: String, item: RecurringPayment): Result<Unit> = mutate { snap ->
        snap.copy(recurringPayments = snap.recurringPayments + item.copy(id = newId()))
    }

    override suspend fun updateRecurring(userId: String, item: RecurringPayment): Result<Unit> = mutate { snap ->
        snap.copy(recurringPayments = snap.recurringPayments.map { if (it.id == item.id) item else it })
    }

    override suspend fun payRecurringAtomic(
        userId: String,
        item: RecurringPayment,
        account: FinancialAccount
    ): Result<Unit> = mutate { snap ->
        val ded = CurrencyHelper.convert(item.amount, item.currency, account.currency)
        val tx = FinancialTransaction(
            id = newId(),
            type = TransactionType.EXPENSE.name,
            amount = item.amount,
            currency = item.currency,
            dateMillis = System.currentTimeMillis(),
            accountId = account.id,
            category = item.category,
            description = "Pago recurrente: ${item.name}",
            tags = listOf("recurrente"),
            recurring = true,
            frequency = item.frequency
        )
        val nextDue = DateUtils.advanceDate(item.dueDateMillis, item.freq())
        snap.copy(
            accounts = snap.accounts.map { if (it.id == account.id) it.copy(currentBalance = it.currentBalance - ded) else it },
            transactions = snap.transactions + tx,
            recurringPayments = snap.recurringPayments.map {
                if (it.id == item.id) it.copy(status = RecurringStatus.PAID.name, dueDateMillis = nextDue) else it
            }
        )
    }

    override suspend fun deleteRecurring(userId: String, id: String): Result<Unit> = mutate { snap ->
        snap.copy(recurringPayments = snap.recurringPayments.filterNot { it.id == id })
    }

    override suspend fun saveSubscription(userId: String, sub: SubscriptionItem): Result<Unit> = mutate { snap ->
        snap.copy(subscriptions = snap.subscriptions + sub.copy(id = newId()))
    }

    override suspend fun updateSubscriptionStatus(userId: String, subId: String, status: SubscriptionStatus): Result<Unit> =
        mutate { snap ->
            snap.copy(subscriptions = snap.subscriptions.map {
                if (it.id == subId) it.copy(status = status.name) else it
            })
        }

    override suspend fun deleteSubscription(userId: String, subId: String): Result<Unit> = mutate { snap ->
        snap.copy(subscriptions = snap.subscriptions.filterNot { it.id == subId })
    }

    override suspend fun saveGoal(userId: String, goal: SavingsGoal): Result<Unit> = mutate { snap ->
        snap.copy(goals = snap.goals + goal.copy(id = newId()))
    }

    override suspend fun contributeToGoalAtomic(
        userId: String,
        goal: SavingsGoal,
        account: FinancialAccount?,
        amount: Double
    ): Result<Unit> = mutate { snap ->
        require(amount > 0.0) { "El aporte debe ser mayor que cero." }
        val updatedGoals = snap.goals.map { if (it.id == goal.id) it.copy(savedAmount = it.savedAmount + amount) else it }
        if (account != null) {
            val ded = CurrencyHelper.convert(amount, goal.currency, account.currency)
            val tx = FinancialTransaction(
                id = newId(),
                type = TransactionType.EXPENSE.name,
                amount = amount,
                currency = goal.currency,
                dateMillis = System.currentTimeMillis(),
                accountId = account.id,
                category = "Ahorro",
                description = "Aporte a meta: ${goal.name}",
                tags = listOf("meta-ahorro"),
                goalId = goal.id
            )
            snap.copy(
                goals = updatedGoals,
                accounts = snap.accounts.map { if (it.id == account.id) it.copy(currentBalance = it.currentBalance - ded) else it },
                transactions = snap.transactions + tx
            )
        } else {
            snap.copy(goals = updatedGoals)
        }
    }

    override suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> = mutate { snap ->
        snap.copy(goals = snap.goals.filterNot { it.id == goalId })
    }

    override suspend fun addCustomCategory(userId: String, cat: CustomCategory): Result<Unit> = mutate { snap ->
        snap.copy(customCategories = snap.customCategories + cat.copy(id = newId()))
    }

    override suspend fun loadSamplePortfolio(userId: String): Result<Unit> = mutate { snap ->
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val thisMonth = DateUtils.monthKey(now)

        val accBank = FinancialAccount(newId(), "Banco Popular Nómina", "BANK", 125000.0, 148500.0, "DOP", "#10B981", "AccountBalance")
        val accSavings = FinancialAccount(newId(), "Ahorro Banreservas", "SAVINGS", 280000.0, 315000.0, "DOP", "#3B82F6", "Savings")
        val accCash = FinancialAccount(newId(), "Efectivo DOP", "CASH", 12000.0, 8500.0, "DOP", "#F59E0B", "Payments")
        val accUsd = FinancialAccount(newId(), "Tarjeta Crédito USD", "CREDIT", 0.0, -640.0, "USD", "#EF4444", "CreditCard")

        val sampleTx = listOf(
            FinancialTransaction(newId(), "INCOME", 115000.0, "DOP", now - 2 * day, accBank.id, null, "Salario", "Salario Mensual"),
            FinancialTransaction(newId(), "INCOME", 24000.0, "DOP", now - 8 * day, accBank.id, null, "Negocios", "Consultoría Finanzas"),
            FinancialTransaction(newId(), "EXPENSE", 22000.0, "DOP", now - 3 * day, accBank.id, null, "Vivienda", "Alquiler Apartamento"),
            FinancialTransaction(newId(), "EXPENSE", 11400.0, "DOP", now - 1 * day, accBank.id, null, "Alimentación", "Supermercado Nacional"),
            FinancialTransaction(newId(), "EXPENSE", 4600.0, "DOP", now - 4 * day, accBank.id, null, "Servicios", "Edeeste + Claro Internet"),
            FinancialTransaction(newId(), "EXPENSE", 5800.0, "DOP", now - 5 * day, accCash.id, null, "Transporte", "Combustible"),
            FinancialTransaction(newId(), "EXPENSE", 16500.0, "DOP", now - 6 * day, accBank.id, null, "Préstamos", "Cuota Vehículo"),
            FinancialTransaction(newId(), "EXPENSE", 6900.0, "DOP", now - 7 * day, accBank.id, null, "Entretenimiento", "Cena y salidas fin de semana"),
            FinancialTransaction(newId(), "EXPENSE", 3200.0, "DOP", now - 9 * day, accBank.id, null, "Salud", "Farmacia Carol"),
            FinancialTransaction(newId(), "INCOME", 115000.0, "DOP", now - 34 * day, accBank.id, null, "Salario", "Salario Mes Anterior"),
            FinancialTransaction(newId(), "EXPENSE", 68000.0, "DOP", now - 36 * day, accBank.id, null, "Vivienda", "Gastos Mensuales Consolidados"),
            FinancialTransaction(newId(), "INCOME", 108000.0, "DOP", now - 65 * day, accBank.id, null, "Salario", "Salario"),
            FinancialTransaction(newId(), "EXPENSE", 72000.0, "DOP", now - 67 * day, accBank.id, null, "Otros", "Gastos del mes"),
            FinancialTransaction(newId(), "INCOME", 110000.0, "DOP", now - 96 * day, accBank.id, null, "Salario", "Salario"),
            FinancialTransaction(newId(), "EXPENSE", 61000.0, "DOP", now - 98 * day, accBank.id, null, "Otros", "Gastos del mes")
        )

        val sampleBudgets = listOf(
            BudgetItem(newId(), DefaultCategories.GENERAL_BUDGET, 85000.0, thisMonth, "DOP"),
            BudgetItem(newId(), "Alimentación", 18000.0, thisMonth, "DOP"),
            BudgetItem(newId(), "Entretenimiento", 7500.0, thisMonth, "DOP"),
            BudgetItem(newId(), "Transporte", 9000.0, thisMonth, "DOP")
        )

        val sampleLoans = listOf(
            LoanItem(
                id = newId(), name = "Préstamo Vehículo SUV", lender = "Banreservas",
                initialPrincipal = 720000.0, remainingBalance = 495000.0, annualInterestRate = 13.5,
                monthlyPayment = 16500.0, startDateMillis = now - 360 * day, dueDateMillis = now + 1100 * day,
                paymentFrequency = "MONTHLY", totalInstallments = 60L, paidInstallments = 14L,
                amortizationMethod = "FRENCH", interestPaid = 78000.0, totalPaid = 303000.0,
                nextPaymentDateMillis = now + 11 * day, accountId = accBank.id, currency = "DOP", status = "ACTIVE"
            ),
            LoanItem(
                id = newId(), name = "Préstamo Personal Rápido", lender = "Banco BHD",
                initialPrincipal = 140000.0, remainingBalance = 88000.0, annualInterestRate = 22.9,
                monthlyPayment = 6800.0, startDateMillis = now - 210 * day, dueDateMillis = now + 520 * day,
                paymentFrequency = "MONTHLY", totalInstallments = 24L, paidInstallments = 7L,
                amortizationMethod = "FRENCH", interestPaid = 19400.0, totalPaid = 71400.0,
                nextPaymentDateMillis = now + 5 * day, accountId = accBank.id, currency = "DOP", status = "ACTIVE"
            )
        )

        val sampleRecurring = listOf(
            RecurringPayment(newId(), "Alquiler Apartamento", "Vivienda", 22000.0, "DOP", now + 3 * day, "MONTHLY", accBank.id, "PENDING", 3L),
            RecurringPayment(newId(), "Edeeste Electricidad", "Servicios", 3800.0, "DOP", now + 6 * day, "MONTHLY", accBank.id, "PENDING", 3L),
            RecurringPayment(newId(), "Claro Fibra Óptica", "Servicios", 2450.0, "DOP", now - 2 * day, "MONTHLY", accBank.id, "OVERDUE", 3L)
        )

        val sampleSubs = listOf(
            SubscriptionItem(newId(), "Netflix Estándar", 9.99, "USD", "MONTHLY", now + 4 * day, accUsd.id, "ACTIVE", true, 2L, 99.90, "Entretenimiento"),
            SubscriptionItem(newId(), "Spotify Duo", 7.49, "USD", "MONTHLY", now + 9 * day, accUsd.id, "ACTIVE", true, 2L, 74.90, "Entretenimiento"),
            SubscriptionItem(newId(), "YouTube Premium", 8.99, "USD", "MONTHLY", now + 14 * day, accUsd.id, "ACTIVE", true, 2L, 89.90, "Entretenimiento"),
            SubscriptionItem(newId(), "iCloud+ 200GB", 2.99, "USD", "MONTHLY", now + 19 * day, accUsd.id, "ACTIVE", true, 2L, 29.90, "Entretenimiento")
        )

        val sampleGoals = listOf(
            SavingsGoal(newId(), "Fondo de emergencia", 350000.0, 215000.0, "DOP", now + 180 * day, 12000.0, accSavings.id, "Shield", "#10B981"),
            SavingsGoal(newId(), "Inicial vivienda", 1200000.0, 315000.0, "DOP", now + 390 * day, 20000.0, accSavings.id, "Home", "#3B82F6"),
            SavingsGoal(newId(), "Viaje a Madrid", 180000.0, 62000.0, "DOP", now + 600 * day, 28000.0, accSavings.id, "Flight", "#F59E0B")
        )

        snap.copy(
            accounts = snap.accounts + listOf(accBank, accSavings, accCash, accUsd),
            transactions = snap.transactions + sampleTx,
            budgets = snap.budgets + sampleBudgets,
            loans = snap.loans + sampleLoans,
            recurringPayments = snap.recurringPayments + sampleRecurring,
            subscriptions = snap.subscriptions + sampleSubs,
            goals = snap.goals + sampleGoals
        )
    }

    // --- JSON SERIALIZATION ---
    private fun saveSnapshot(snap: FinovaDataSnapshot) {
        val root = JSONObject()
        val p = snap.profile
        root.put("profile", JSONObject().apply {
            put("userId", p.userId)
            put("displayName", p.displayName)
            put("primaryCurrency", p.primaryCurrency)
            put("language", p.language)
            put("themeMode", p.themeMode)
            put("biometricsEnabled", p.biometricsEnabled)
            put("hideBalances", p.hideBalances)
            put("notificationsEnabled", p.notificationsEnabled)
            put("visualStyle", p.visualStyle)
            put("accentColorHex", p.accentColorHex)
            put("customAccentColors", JSONArray(p.customAccentColors))
            put("glassIntensity", p.glassIntensity)
            put("surfaceTransparency", p.surfaceTransparency)
            put("blurRadiusDp", p.blurRadiusDp)
            put("cardCornerRadiusDp", p.cardCornerRadiusDp)
            put("buttonStyle", p.buttonStyle)
            put("chartStyle", p.chartStyle)
            put("visualDensity", p.visualDensity)
        })
        root.put("accounts", JSONArray().apply {
            snap.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("name", a.name); put("type", a.type)
                    put("initialBalance", a.initialBalance); put("currentBalance", a.currentBalance)
                    put("currency", a.currency); put("colorHex", a.colorHex); put("iconName", a.iconName)
                    put("archived", a.archived)
                })
            }
        })
        root.put("transactions", JSONArray().apply {
            snap.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("type", t.type); put("amount", t.amount)
                    put("currency", t.currency); put("dateMillis", t.dateMillis)
                    put("accountId", t.accountId); put("toAccountId", t.toAccountId ?: "")
                    put("category", t.category); put("description", t.description)
                    put("notes", t.notes ?: ""); put("tags", JSONArray(t.tags))
                    put("receiptUri", t.receiptUri ?: ""); put("recurring", t.recurring)
                    put("frequency", t.frequency ?: ""); put("loanId", t.loanId ?: ""); put("goalId", t.goalId ?: "")
                    put("idempotencyKey", t.idempotencyKey ?: "")
                })
            }
        })
        root.put("budgets", JSONArray().apply {
            snap.budgets.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("category", b.category); put("monthlyLimit", b.monthlyLimit)
                    put("monthKey", b.monthKey); put("currency", b.currency)
                })
            }
        })
        root.put("loans", JSONArray().apply {
            snap.loans.forEach { l ->
                put(JSONObject().apply {
                    put("id", l.id); put("name", l.name); put("lender", l.lender)
                    put("initialPrincipal", l.initialPrincipal); put("remainingBalance", l.remainingBalance)
                    put("annualInterestRate", l.annualInterestRate); put("monthlyPayment", l.monthlyPayment)
                    put("startDateMillis", l.startDateMillis); put("dueDateMillis", l.dueDateMillis)
                    put("paymentFrequency", l.paymentFrequency); put("totalInstallments", l.totalInstallments)
                    put("paidInstallments", l.paidInstallments); put("amortizationMethod", l.amortizationMethod)
                    put("extraFees", l.extraFees); put("interestPaid", l.interestPaid); put("totalPaid", l.totalPaid)
                    put("nextPaymentDateMillis", l.nextPaymentDateMillis); put("accountId", l.accountId ?: "")
                    put("currency", l.currency); put("status", l.status)
                })
            }
        })
        root.put("loanPayments", JSONArray().apply {
            snap.loanPayments.forEach { lp ->
                put(JSONObject().apply {
                    put("id", lp.id); put("loanId", lp.loanId); put("accountId", lp.accountId)
                    put("amount", lp.amount); put("principalPortion", lp.principalPortion)
                    put("interestPortion", lp.interestPortion); put("feesPortion", lp.feesPortion)
                    put("extraordinary", lp.extraordinary); put("dateMillis", lp.dateMillis)
                    put("notes", lp.notes ?: ""); put("transactionId", lp.transactionId ?: "")
                })
            }
        })
        root.put("recurringPayments", JSONArray().apply {
            snap.recurringPayments.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("name", r.name); put("category", r.category)
                    put("amount", r.amount); put("currency", r.currency); put("dueDateMillis", r.dueDateMillis)
                    put("frequency", r.frequency); put("accountId", r.accountId); put("status", r.status)
                    put("reminderDaysBefore", r.reminderDaysBefore); put("notes", r.notes ?: "")
                    put("active", r.active)
                    put("startDateMillis", r.startDateMillis ?: 0L)
                    put("endDateMillis", r.endDateMillis ?: 0L)
                })
            }
        })
        root.put("subscriptions", JSONArray().apply {
            snap.subscriptions.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("name", s.name); put("price", s.price)
                    put("currency", s.currency); put("frequency", s.frequency)
                    put("nextBillingDateMillis", s.nextBillingDateMillis); put("accountId", s.accountId)
                    put("status", s.status); put("reminderEnabled", s.reminderEnabled)
                    put("reminderDaysBefore", s.reminderDaysBefore); put("totalSpent", s.totalSpent)
                    put("category", s.category)
                })
            }
        })
        root.put("goals", JSONArray().apply {
            snap.goals.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id); put("name", g.name); put("targetAmount", g.targetAmount)
                    put("savedAmount", g.savedAmount); put("currency", g.currency)
                    put("deadlineDateMillis", g.deadlineDateMillis); put("monthlyContribution", g.monthlyContribution)
                    put("accountId", g.accountId ?: ""); put("iconName", g.iconName); put("colorHex", g.colorHex)
                })
            }
        })
        root.put("customCategories", JSONArray().apply {
            snap.customCategories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("type", c.type)
                    put("iconName", c.iconName); put("colorHex", c.colorHex)
                })
            }
        })
        file.writeText(root.toString())
    }

    private fun loadSnapshot(): FinovaDataSnapshot {
        val appearance = AppearancePrefs.load(appContext)
        val defaultProfile = UserProfile(
            id = "local_guest",
            userId = "local_guest",
            displayName = "Invitado",
            primaryCurrency = "DOP",
            language = "es",
            themeMode = appearance.themeMode,
            visualStyle = appearance.visualStyle,
            accentColorHex = appearance.accentColorHex,
            customAccentColors = appearance.customAccentColors,
            glassIntensity = appearance.glassIntensity.toDouble(),
            surfaceTransparency = appearance.surfaceTransparency.toDouble(),
            blurRadiusDp = appearance.blurRadiusDp.toDouble(),
            cardCornerRadiusDp = appearance.cardCornerRadiusDp.toDouble(),
            buttonStyle = appearance.buttonStyle,
            chartStyle = appearance.chartStyle,
            visualDensity = appearance.visualDensity
        )
        if (!file.exists()) return FinovaDataSnapshot(profile = defaultProfile)
        return try {
            val root = JSONObject(file.readText())
            val pObj = root.optJSONObject("profile")
            val customArr = pObj?.optJSONArray("customAccentColors")
            val customAccents = if (customArr != null) {
                (0 until customArr.length()).mapNotNull { customArr.optString(it).takeIf(String::isNotBlank) }
            } else emptyList()
            val profile = if (pObj != null) {
                UserProfile(
                    id = "local_guest",
                    userId = pObj.optString("userId", "local_guest"),
                    displayName = pObj.optString("displayName", "Invitado"),
                    primaryCurrency = pObj.optString("primaryCurrency", "DOP"),
                    language = pObj.optString("language", "es"),
                    themeMode = pObj.optString("themeMode", appearance.themeMode),
                    biometricsEnabled = pObj.optBoolean("biometricsEnabled", false),
                    hideBalances = pObj.optBoolean("hideBalances", false),
                    notificationsEnabled = pObj.optBoolean("notificationsEnabled", true),
                    visualStyle = pObj.optString("visualStyle", appearance.visualStyle),
                    accentColorHex = pObj.optString("accentColorHex", appearance.accentColorHex),
                    customAccentColors = customAccents,
                    glassIntensity = pObj.optDouble("glassIntensity", appearance.glassIntensity.toDouble()),
                    surfaceTransparency = pObj.optDouble("surfaceTransparency", appearance.surfaceTransparency.toDouble()),
                    blurRadiusDp = pObj.optDouble("blurRadiusDp", appearance.blurRadiusDp.toDouble()),
                    cardCornerRadiusDp = pObj.optDouble("cardCornerRadiusDp", appearance.cardCornerRadiusDp.toDouble()),
                    buttonStyle = pObj.optString("buttonStyle", appearance.buttonStyle),
                    chartStyle = pObj.optString("chartStyle", appearance.chartStyle),
                    visualDensity = pObj.optString("visualDensity", appearance.visualDensity)
                )
            } else defaultProfile

            fun JSONArray?.toObjects(): List<JSONObject> =
                if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

            val accounts = root.optJSONArray("accounts").toObjects().map {
                FinancialAccount(
                    id = it.optString("id"), name = it.optString("name"), type = it.optString("type", "BANK"),
                    initialBalance = it.optDouble("initialBalance"), currentBalance = it.optDouble("currentBalance"),
                    currency = it.optString("currency", "DOP"), colorHex = it.optString("colorHex", "#10B981"),
                    iconName = it.optString("iconName", "AccountBalance"), archived = it.optBoolean("archived", false)
                )
            }
            val transactions = root.optJSONArray("transactions").toObjects().map {
                val tagsArr = it.optJSONArray("tags")
                val tags = if (tagsArr != null) (0 until tagsArr.length()).mapNotNull { i -> tagsArr.optString(i).takeIf(String::isNotBlank) } else emptyList()
                FinancialTransaction(
                    id = it.optString("id"), type = it.optString("type", "EXPENSE"), amount = it.optDouble("amount"),
                    currency = it.optString("currency", "DOP"), dateMillis = it.optLong("dateMillis"),
                    accountId = it.optString("accountId"), toAccountId = it.optString("toAccountId").ifBlank { null },
                    category = it.optString("category", "Otros"), description = it.optString("description"),
                    notes = it.optString("notes").ifBlank { null }, tags = tags,
                    receiptUri = it.optString("receiptUri").ifBlank { null }, recurring = it.optBoolean("recurring", false),
                    frequency = it.optString("frequency").ifBlank { null }, loanId = it.optString("loanId").ifBlank { null },
                    goalId = it.optString("goalId").ifBlank { null },
                    idempotencyKey = it.optString("idempotencyKey").ifBlank { null }
                )
            }
            val budgets = root.optJSONArray("budgets").toObjects().map {
                BudgetItem(
                    id = it.optString("id"), category = it.optString("category", DefaultCategories.GENERAL_BUDGET),
                    monthlyLimit = it.optDouble("monthlyLimit"), monthKey = it.optString("monthKey"),
                    currency = it.optString("currency", "DOP")
                )
            }
            val loans = root.optJSONArray("loans").toObjects().map {
                LoanItem(
                    id = it.optString("id"), name = it.optString("name"), lender = it.optString("lender"),
                    initialPrincipal = it.optDouble("initialPrincipal"), remainingBalance = it.optDouble("remainingBalance"),
                    annualInterestRate = it.optDouble("annualInterestRate"), monthlyPayment = it.optDouble("monthlyPayment"),
                    startDateMillis = it.optLong("startDateMillis"), dueDateMillis = it.optLong("dueDateMillis"),
                    paymentFrequency = it.optString("paymentFrequency", "MONTHLY"), totalInstallments = it.optLong("totalInstallments", 12L),
                    paidInstallments = it.optLong("paidInstallments", 0L), amortizationMethod = it.optString("amortizationMethod", "FRENCH"),
                    extraFees = it.optDouble("extraFees"), interestPaid = it.optDouble("interestPaid"),
                    totalPaid = it.optDouble("totalPaid"), nextPaymentDateMillis = it.optLong("nextPaymentDateMillis"),
                    accountId = it.optString("accountId").ifBlank { null }, currency = it.optString("currency", "DOP"),
                    status = it.optString("status", "ACTIVE")
                )
            }
            val loanPayments = root.optJSONArray("loanPayments").toObjects().map {
                LoanPayment(
                    id = it.optString("id"), loanId = it.optString("loanId"), accountId = it.optString("accountId"),
                    amount = it.optDouble("amount"), principalPortion = it.optDouble("principalPortion"),
                    interestPortion = it.optDouble("interestPortion"), feesPortion = it.optDouble("feesPortion"),
                    extraordinary = it.optBoolean("extraordinary", false), dateMillis = it.optLong("dateMillis"),
                    notes = it.optString("notes").ifBlank { null }, transactionId = it.optString("transactionId").ifBlank { null }
                )
            }
            val recurring = root.optJSONArray("recurringPayments").toObjects().map {
                RecurringPayment(
                    id = it.optString("id"), name = it.optString("name"), category = it.optString("category", "Servicios"),
                    amount = it.optDouble("amount"), currency = it.optString("currency", "DOP"),
                    dueDateMillis = it.optLong("dueDateMillis"), frequency = it.optString("frequency", "MONTHLY"),
                    accountId = it.optString("accountId"), status = it.optString("status", "PENDING"),
                    reminderDaysBefore = it.optLong("reminderDaysBefore", 3L), notes = it.optString("notes").ifBlank { null },
                    active = it.optBoolean("active", true),
                    startDateMillis = it.optLong("startDateMillis", 0L).takeIf { v -> v > 0L },
                    endDateMillis = it.optLong("endDateMillis", 0L).takeIf { v -> v > 0L }
                )
            }
            val subs = root.optJSONArray("subscriptions").toObjects().map {
                SubscriptionItem(
                    id = it.optString("id"), name = it.optString("name"), price = it.optDouble("price"),
                    currency = it.optString("currency", "USD"), frequency = it.optString("frequency", "MONTHLY"),
                    nextBillingDateMillis = it.optLong("nextBillingDateMillis"), accountId = it.optString("accountId"),
                    status = it.optString("status", "ACTIVE"), reminderEnabled = it.optBoolean("reminderEnabled", true),
                    reminderDaysBefore = it.optLong("reminderDaysBefore", 2L), totalSpent = it.optDouble("totalSpent"),
                    category = it.optString("category", "Entretenimiento")
                )
            }
            val goals = root.optJSONArray("goals").toObjects().map {
                SavingsGoal(
                    id = it.optString("id"), name = it.optString("name"), targetAmount = it.optDouble("targetAmount"),
                    savedAmount = it.optDouble("savedAmount"), currency = it.optString("currency", "DOP"),
                    deadlineDateMillis = it.optLong("deadlineDateMillis"), monthlyContribution = it.optDouble("monthlyContribution"),
                    accountId = it.optString("accountId").ifBlank { null }, iconName = it.optString("iconName", "Savings"),
                    colorHex = it.optString("colorHex", "#10B981")
                )
            }
            val cats = root.optJSONArray("customCategories").toObjects().map {
                CustomCategory(
                    id = it.optString("id"), name = it.optString("name"), type = it.optString("type", "EXPENSE"),
                    iconName = it.optString("iconName", "Category"), colorHex = it.optString("colorHex", "#3B82F6")
                )
            }
            FinovaDataSnapshot(profile, accounts, transactions, budgets, loans, loanPayments, recurring, subs, goals, cats)
        } catch (_: Exception) {
            FinovaDataSnapshot(profile = defaultProfile)
        }
    }

    override suspend fun saveAiMessage(userId: String, message: AiMessageRecord): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val safeMsg = message.copy(id = message.id.ifBlank { newId() })
                    val updated = (aiMessagesState.value + safeMsg).takeLast(120)
                    aiMessagesState.value = updated
                    saveAiMessages(updated)
                    Result.success(Unit)
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }

    override suspend fun clearAiMessages(userId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                aiMessagesState.value = emptyList()
                runCatching { if (aiMessagesFile.exists()) aiMessagesFile.delete() }
                Result.success(Unit)
            }
        }

    private fun saveAiMessages(list: List<AiMessageRecord>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("role", m.role)
                put("text", m.text)
                put("toolsUsed", JSONArray(m.toolsUsed))
                put("contentKind", m.contentKind)
                put("createdAtMillis", m.createdAtMillis)
            })
        }
        aiMessagesFile.writeText(arr.toString())
    }

    private fun loadAiMessages(): List<AiMessageRecord> = try {
        if (!aiMessagesFile.exists()) emptyList()
        else {
            val arr = JSONArray(aiMessagesFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val toolsArr = o.optJSONArray("toolsUsed")
                val tools = if (toolsArr != null) (0 until toolsArr.length()).mapNotNull { j -> toolsArr.optString(j).takeIf(String::isNotBlank) } else emptyList()
                AiMessageRecord(
                    id = o.optString("id"),
                    role = o.optString("role", "user"),
                    text = o.optString("text"),
                    toolsUsed = tools,
                    contentKind = o.optString("contentKind", "INFO"),
                    createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
        }
    } catch (_: Exception) {
        emptyList()
    }
}
