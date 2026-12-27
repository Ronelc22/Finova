package com.example.data

import com.example.core.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class FinovaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) : FinovaDataSource {
    private fun requireUserId(expected: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para acceder a tus datos.")
        if (expected != null && uid != expected) {
            throw IllegalStateException("La sesión activa cambió; operación cancelada.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> safeSnapshotFlow(
        uid: String,
        path: String,
        rawFlow: Flow<T>
    ): Flow<T> = rawFlow.catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val logEx = fsError ?: (error as? Exception)
        if (logEx != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(logEx, OperationType.LIST, path)
        }
        throw error
    }

    override fun observeProfile(userId: String): Flow<UserProfile> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).snapshots().map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: UserProfile(userId = uid)
                    } else {
                        UserProfile(
                            userId = uid,
                            displayName = auth.currentUser?.displayName.orEmpty(),
                            primaryCurrency = "DOP",
                            language = "es",
                            themeMode = "DARK"
                        )
                    }
                }
            )
        )
    }

    override fun observeAccounts(userId: String): Flow<List<FinancialAccount>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/accounts"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("accounts").snapshots().map { snap ->
                    snap.toObjects(FinancialAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
            )
        )
    }

    override fun observeTransactions(userId: String): Flow<List<FinancialTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("transactions").snapshots().map { snap ->
                    snap.toObjects(FinancialTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateMillis }
                }
            )
        )
    }

    override fun observeBudgets(userId: String): Flow<List<BudgetItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/budgets"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("budgets").snapshots().map { snap ->
                    snap.toObjects(BudgetItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            )
        )
    }

    override fun observeLoans(userId: String): Flow<List<LoanItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/loans"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("loans").snapshots().map { snap ->
                    snap.toObjects(LoanItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.annualInterestRate }
                }
            )
        )
    }

    override fun observeLoanPayments(userId: String): Flow<List<LoanPayment>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/loanPayments"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("loanPayments").snapshots().map { snap ->
                    snap.toObjects(LoanPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateMillis }
                }
            )
        )
    }

    override fun observeRecurring(userId: String): Flow<List<RecurringPayment>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/recurringPayments"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("recurringPayments").snapshots().map { snap ->
                    snap.toObjects(RecurringPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.dueDateMillis }
                }
            )
        )
    }

    override fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/subscriptions"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("subscriptions").snapshots().map { snap ->
                    snap.toObjects(SubscriptionItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.nextBillingDateMillis }
                }
            )
        )
    }

    override fun observeGoals(userId: String): Flow<List<SavingsGoal>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/goals"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("goals").snapshots().map { snap ->
                    snap.toObjects(SavingsGoal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.deadlineDateMillis }
                }
            )
        )
    }

    override fun observeCustomCategories(userId: String): Flow<List<CustomCategory>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/customCategories"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("customCategories").snapshots().map { snap ->
                    snap.toObjects(CustomCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            )
        )
    }

    override fun observeAiMessages(userId: String): Flow<List<AiMessageRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/aiMessages"
        emitAll(
            safeSnapshotFlow(
                uid, path,
                userDoc(uid).collection("aiMessages").snapshots().map { snap ->
                    snap.toObjects(AiMessageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAtMillis }
                }
            )
        )
    }

    private suspend fun executeWrite(
        op: OperationType,
        path: String,
        block: suspend () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }

    override suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit> {
        val path = "users/$userId"
        return executeWrite(OperationType.WRITE, path) {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(120),
                    "primaryCurrency" to "DOP",
                    "language" to "es",
                    "themeMode" to "DARK",
                    "biometricsEnabled" to false,
                    "hideBalances" to false,
                    "notificationsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
        }
    }

    override suspend fun updateProfile(userId: String, updates: Map<String, Any?>): Result<Unit> {
        val path = "users/$userId"
        return executeWrite(OperationType.UPDATE, path) {
            val uid = requireUserId(userId)
            val allowed = setOf(
                "displayName", "primaryCurrency", "language", "themeMode",
                "biometricsEnabled", "hideBalances", "notificationsEnabled",
                "pinHash", "pinSalt",
                "visualStyle", "accentColorHex", "customAccentColors",
                "glassIntensity", "surfaceTransparency", "blurRadiusDp",
                "cardCornerRadiusDp", "buttonStyle", "chartStyle", "visualDensity"
            )
            val clean = mutableMapOf<String, Any>()
            updates.forEach { (k, v) -> if (k in allowed && v != null) clean[k] = v }
            clean["updatedAt"] = FieldValue.serverTimestamp()
            val ref = userDoc(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                clean["userId"] = uid
                clean.putIfAbsent("displayName", auth.currentUser?.displayName.orEmpty().take(120))
                clean.putIfAbsent("primaryCurrency", "DOP")
                clean.putIfAbsent("language", "es")
                clean.putIfAbsent("themeMode", "DARK")
                clean["createdAt"] = FieldValue.serverTimestamp()
                ref.set(clean).await()
            } else {
                ref.update(clean).await()
            }
        }
    }

    // --- ACCOUNTS ---
    override suspend fun saveAccount(userId: String, account: FinancialAccount, isNew: Boolean): Result<Unit> {
        val path = "users/$userId/accounts/${account.id.ifBlank { "new" }}"
        return executeWrite(if (isNew) OperationType.CREATE else OperationType.UPDATE, path) {
            val uid = requireUserId(userId)
            val col = userDoc(uid).collection("accounts")
            val ref = if (isNew || account.id.isBlank()) col.document() else col.document(account.id)
            if (isNew || account.id.isBlank()) {
                ref.set(
                    mapOf(
                        "name" to account.name.trim().take(80),
                        "type" to account.type,
                        "initialBalance" to account.initialBalance,
                        "currentBalance" to account.currentBalance,
                        "currency" to account.currency.uppercase().take(5),
                        "colorHex" to account.colorHex.take(16),
                        "iconName" to account.iconName.take(40),
                        "archived" to account.archived,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "name" to account.name.trim().take(80),
                        "type" to account.type,
                        "initialBalance" to account.initialBalance,
                        "currentBalance" to account.currentBalance,
                        "currency" to account.currency.uppercase().take(5),
                        "colorHex" to account.colorHex.take(16),
                        "iconName" to account.iconName.take(40),
                        "archived" to account.archived,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    override suspend fun toggleArchiveAccount(userId: String, account: FinancialAccount): Result<Unit> =
        saveAccount(userId, account.copy(archived = !account.archived), isNew = false)

    override suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> {
        val path = "users/$userId/accounts/$accountId"
        return executeWrite(OperationType.DELETE, path) {
            val uid = requireUserId(userId)
            userDoc(uid).collection("accounts").document(accountId).delete().await()
        }
    }

    // --- ATOMIC TRANSACTIONS & TRANSFERS ---
    override suspend fun addTransaction(
        userId: String,
        tx: FinancialTransaction,
        accounts: List<FinancialAccount>
    ): Result<Unit> {
        val path = "users/$userId/transactions"
        return executeWrite(OperationType.CREATE, path) {
            val uid = requireUserId(userId)
            require(tx.amount > 0.0) { "El monto debe ser mayor que cero." }
            val sourceAcc = accounts.firstOrNull { it.id == tx.accountId }
                ?: error("Cuenta de origen no encontrada.")
            val txCol = userDoc(uid).collection("transactions")
            val safeIdem = tx.idempotencyKey?.replace(Regex("[^a-zA-Z0-9_\\-]"), "")?.take(100)
            val txRef = if (!safeIdem.isNullOrBlank()) txCol.document(safeIdem) else txCol.document()
            if (!safeIdem.isNullOrBlank() && txRef.get().await().exists()) {
                return@executeWrite // Idempotent no-op to prevent duplicate operations
            }
            val batch = db.batch()
            val txMap = buildTxCreateMap(tx)
            batch.set(txRef, txMap)

            val sourceRef = userDoc(uid).collection("accounts").document(sourceAcc.id)
            val txType = tx.transactionType()
            val convertedForSource = CurrencyHelper.convert(tx.amount, tx.currency, sourceAcc.currency)

            when (txType) {
                TransactionType.INCOME -> {
                    batch.update(sourceRef, mapOf(
                        "currentBalance" to sourceAcc.currentBalance + convertedForSource,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                }
                TransactionType.EXPENSE -> {
                    batch.update(sourceRef, mapOf(
                        "currentBalance" to sourceAcc.currentBalance - convertedForSource,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                }
                TransactionType.TRANSFER -> {
                    val destId = tx.toAccountId ?: error("Selecciona una cuenta destino.")
                    require(destId != sourceAcc.id) { "La cuenta origen y destino no pueden ser iguales." }
                    val destAcc = accounts.firstOrNull { it.id == destId }
                        ?: error("Cuenta destino no encontrada.")
                    val convertedForDest = CurrencyHelper.convert(tx.amount, tx.currency, destAcc.currency)
                    val destRef = userDoc(uid).collection("accounts").document(destAcc.id)
                    batch.update(sourceRef, mapOf(
                        "currentBalance" to sourceAcc.currentBalance - convertedForSource,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                    batch.update(destRef, mapOf(
                        "currentBalance" to destAcc.currentBalance + convertedForDest,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                }
            }
            batch.commit().await()
        }
    }

    override suspend fun updateTransaction(
        userId: String,
        oldTx: FinancialTransaction,
        newTx: FinancialTransaction,
        accounts: List<FinancialAccount>
    ): Result<Unit> {
        val path = "users/$userId/transactions/${oldTx.id}"
        return executeWrite(OperationType.UPDATE, path) {
            val uid = requireUserId(userId)
            require(oldTx.id.isNotBlank()) { "Identificador de movimiento inválido." }
            require(newTx.amount > 0.0) { "El monto debe ser mayor que cero." }
            val batch = db.batch()
            val txRef = userDoc(uid).collection("transactions").document(oldTx.id)
            val updateMap = mutableMapOf<String, Any>(
                "type" to newTx.type,
                "amount" to newTx.amount,
                "currency" to newTx.currency.uppercase().take(5),
                "dateMillis" to newTx.dateMillis,
                "accountId" to newTx.accountId.take(128),
                "category" to newTx.category.trim().ifBlank { "Otros" }.take(60),
                "description" to newTx.description.trim().take(200),
                "tags" to newTx.tags.filter { it.isNotBlank() }.take(10).map { it.trim().take(40) },
                "recurring" to newTx.recurring,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            newTx.notes?.takeIf { it.isNotBlank() }?.let { updateMap["notes"] = it.take(1000) }
            newTx.toAccountId?.takeIf { it.isNotBlank() }?.let { updateMap["toAccountId"] = it.take(128) }
            batch.update(txRef, updateMap)

            // Calculate net balance delta per affected account
            val deltas = mutableMapOf<String, Double>()
            fun addDelta(accId: String?, delta: Double) {
                if (accId.isNullOrBlank()) return
                deltas[accId] = (deltas[accId] ?: 0.0) + delta
            }
            val oldSrc = accounts.firstOrNull { it.id == oldTx.accountId }
            if (oldSrc != null) {
                val oldConv = CurrencyHelper.convert(oldTx.amount, oldTx.currency, oldSrc.currency)
                when (oldTx.transactionType()) {
                    TransactionType.INCOME -> addDelta(oldSrc.id, -oldConv)
                    TransactionType.EXPENSE -> addDelta(oldSrc.id, +oldConv)
                    TransactionType.TRANSFER -> {
                        addDelta(oldSrc.id, +oldConv)
                        accounts.firstOrNull { it.id == oldTx.toAccountId }?.let { dest ->
                            addDelta(dest.id, -CurrencyHelper.convert(oldTx.amount, oldTx.currency, dest.currency))
                        }
                    }
                }
            }
            val newSrc = accounts.firstOrNull { it.id == newTx.accountId }
                ?: error("Cuenta no encontrada.")
            val newConv = CurrencyHelper.convert(newTx.amount, newTx.currency, newSrc.currency)
            when (newTx.transactionType()) {
                TransactionType.INCOME -> addDelta(newSrc.id, +newConv)
                TransactionType.EXPENSE -> addDelta(newSrc.id, -newConv)
                TransactionType.TRANSFER -> {
                    val dest = accounts.firstOrNull { it.id == newTx.toAccountId }
                        ?: error("Cuenta destino no encontrada.")
                    addDelta(newSrc.id, -newConv)
                    addDelta(dest.id, +CurrencyHelper.convert(newTx.amount, newTx.currency, dest.currency))
                }
            }
            deltas.forEach { (accId, delta) ->
                if (kotlin.math.abs(delta) > 0.0001) {
                    val acc = accounts.firstOrNull { it.id == accId } ?: return@forEach
                    batch.update(
                        userDoc(uid).collection("accounts").document(accId),
                        mapOf(
                            "currentBalance" to acc.currentBalance + delta,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
        }
    }

    override suspend fun deleteTransaction(
        userId: String,
        tx: FinancialTransaction,
        accounts: List<FinancialAccount>
    ): Result<Unit> {
        val path = "users/$userId/transactions/${tx.id}"
        return executeWrite(OperationType.DELETE, path) {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val txRef = userDoc(uid).collection("transactions").document(tx.id)
            batch.delete(txRef)

            val sourceAcc = accounts.firstOrNull { it.id == tx.accountId }
            if (sourceAcc != null) {
                val srcRef = userDoc(uid).collection("accounts").document(sourceAcc.id)
                val converted = CurrencyHelper.convert(tx.amount, tx.currency, sourceAcc.currency)
                when (tx.transactionType()) {
                    TransactionType.INCOME -> batch.update(srcRef, mapOf(
                        "currentBalance" to sourceAcc.currentBalance - converted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                    TransactionType.EXPENSE -> batch.update(srcRef, mapOf(
                        "currentBalance" to sourceAcc.currentBalance + converted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ))
                    TransactionType.TRANSFER -> {
                        batch.update(srcRef, mapOf(
                            "currentBalance" to sourceAcc.currentBalance + converted,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ))
                        val destAcc = accounts.firstOrNull { it.id == tx.toAccountId }
                        if (destAcc != null) {
                            val destRef = userDoc(uid).collection("accounts").document(destAcc.id)
                            val destAmt = CurrencyHelper.convert(tx.amount, tx.currency, destAcc.currency)
                            batch.update(destRef, mapOf(
                                "currentBalance" to destAcc.currentBalance - destAmt,
                                "updatedAt" to FieldValue.serverTimestamp()
                            ))
                        }
                    }
                }
            }
            batch.commit().await()
        }
    }

    private fun buildTxCreateMap(tx: FinancialTransaction): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "type" to tx.type,
            "amount" to tx.amount,
            "currency" to tx.currency.uppercase().take(5),
            "dateMillis" to tx.dateMillis,
            "accountId" to tx.accountId.take(128),
            "category" to tx.category.trim().ifBlank { "Otros" }.take(60),
            "description" to tx.description.trim().take(200),
            "tags" to tx.tags.filter { it.isNotBlank() }.take(10).map { it.trim().take(40) },
            "recurring" to tx.recurring,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        tx.toAccountId?.takeIf { it.isNotBlank() }?.let { map["toAccountId"] = it.take(128) }
        tx.notes?.takeIf { it.isNotBlank() }?.let { map["notes"] = it.take(1000) }
        tx.receiptUri?.takeIf { it.isNotBlank() }?.let { map["receiptUri"] = it.take(500) }
        tx.frequency?.takeIf { it.isNotBlank() }?.let { map["frequency"] = it.take(20) }
        tx.loanId?.takeIf { it.isNotBlank() }?.let { map["loanId"] = it.take(128) }
        tx.goalId?.takeIf { it.isNotBlank() }?.let { map["goalId"] = it.take(128) }
        tx.idempotencyKey?.takeIf { it.isNotBlank() }?.let { map["idempotencyKey"] = it.take(128) }
        return map
    }

    // --- BUDGETS ---
    override suspend fun saveBudget(userId: String, budget: BudgetItem, existingId: String?): Result<Unit> {
        val path = "users/$userId/budgets"
        return executeWrite(OperationType.WRITE, path) {
            val uid = requireUserId(userId)
            require(budget.monthlyLimit > 0) { "El límite debe ser mayor que cero." }
            val col = userDoc(uid).collection("budgets")
            if (existingId.isNullOrBlank()) {
                col.document().set(
                    mapOf(
                        "category" to budget.category.trim().take(60),
                        "monthlyLimit" to budget.monthlyLimit,
                        "monthKey" to budget.monthKey.take(7),
                        "currency" to budget.currency.uppercase().take(5),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                col.document(existingId).update(
                    mapOf(
                        "category" to budget.category.trim().take(60),
                        "monthlyLimit" to budget.monthlyLimit,
                        "monthKey" to budget.monthKey.take(7),
                        "currency" to budget.currency.uppercase().take(5),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    override suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "users/$userId/budgets/$budgetId") {
            val uid = requireUserId(userId)
            userDoc(uid).collection("budgets").document(budgetId).delete().await()
        }

    // --- LOANS & ATOMIC LOAN PAYMENTS ---
    override suspend fun saveLoan(userId: String, loan: LoanItem): Result<Unit> {
        val path = "users/$userId/loans"
        return executeWrite(OperationType.CREATE, path) {
            val uid = requireUserId(userId)
            require(loan.initialPrincipal > 0.0) { "El capital inicial debe ser mayor que cero." }
            val monthly = if (loan.monthlyPayment > 0.0) loan.monthlyPayment
            else FinancialEngine.calculateMonthlyPayment(
                loan.initialPrincipal, loan.annualInterestRate, loan.totalInstallments.toInt(), loan.method()
            )
            val data = mutableMapOf<String, Any>(
                "name" to loan.name.trim().take(100),
                "lender" to loan.lender.trim().take(100),
                "initialPrincipal" to loan.initialPrincipal,
                "remainingBalance" to loan.remainingBalance.coerceAtLeast(0.0),
                "annualInterestRate" to loan.annualInterestRate.coerceIn(0.0, 200.0),
                "monthlyPayment" to monthly,
                "startDateMillis" to loan.startDateMillis,
                "dueDateMillis" to loan.dueDateMillis,
                "paymentFrequency" to loan.paymentFrequency.take(20),
                "totalInstallments" to loan.totalInstallments.coerceIn(1L, 600L),
                "paidInstallments" to loan.paidInstallments.coerceAtLeast(0L),
                "amortizationMethod" to loan.amortizationMethod,
                "extraFees" to loan.extraFees.coerceAtLeast(0.0),
                "interestPaid" to loan.interestPaid.coerceAtLeast(0.0),
                "totalPaid" to loan.totalPaid.coerceAtLeast(0.0),
                "nextPaymentDateMillis" to loan.nextPaymentDateMillis,
                "currency" to loan.currency.uppercase().take(5),
                "status" to if (loan.remainingBalance <= 0.01) LoanStatus.PAID_OFF.name else LoanStatus.ACTIVE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            loan.accountId?.takeIf { it.isNotBlank() }?.let { data["accountId"] = it.take(128) }
            userDoc(uid).collection("loans").document().set(data).await()
        }
    }

    /**
     * Atomically updates ALL 5 related modules when recording a loan payment:
     * 1. Deducts payment amount from selected bank/cash account.
     * 2. Creates LoanPayment history entry.
     * 3. Updates loan remaining balance, interestPaid, totalPaid, installments, next due date & status.
     * 4. Creates a SINGLE linked EXPENSE transaction tagged with loanId (no duplication).
     */
    override suspend fun registerLoanPaymentAtomic(
        userId: String,
        loan: LoanItem,
        account: FinancialAccount,
        amount: Double,
        extraordinary: Boolean,
        notes: String?
    ): Result<Unit> {
        val path = "users/$userId/loans/${loan.id}"
        return executeWrite(OperationType.WRITE, path) {
            val uid = requireUserId(userId)
            require(amount > 0.0) { "El pago debe ser mayor que cero." }
            val split = FinancialEngine.calculatePaymentSplit(loan, amount, extraordinary)
            val fees = if (extraordinary) 0.0 else loan.extraFees
            val batch = db.batch()

            // 1. Account deduction
            val accRef = userDoc(uid).collection("accounts").document(account.id)
            val accDeduction = CurrencyHelper.convert(amount, loan.currency, account.currency)
            batch.update(accRef, mapOf(
                "currentBalance" to account.currentBalance - accDeduction,
                "updatedAt" to FieldValue.serverTimestamp()
            ))

            // 2. Single linked Transaction (no duplicate expense)
            val txRef = userDoc(uid).collection("transactions").document()
            val txLabel = if (extraordinary) "Abono extraordinario: ${loan.name}" else "Cuota préstamo: ${loan.name}"
            batch.set(txRef, buildTxCreateMap(
                FinancialTransaction(
                    type = TransactionType.EXPENSE.name,
                    amount = amount,
                    currency = loan.currency,
                    dateMillis = System.currentTimeMillis(),
                    accountId = account.id,
                    category = "Préstamos",
                    description = txLabel.take(200),
                    notes = notes,
                    tags = listOf(if (extraordinary) "abono-extra" else "cuota-prestamo"),
                    loanId = loan.id
                )
            ))

            // 3. LoanPayment amortization history doc
            val lpRef = userDoc(uid).collection("loanPayments").document()
            val lpMap = mutableMapOf<String, Any>(
                "loanId" to loan.id,
                "accountId" to account.id,
                "amount" to amount,
                "principalPortion" to split.principalPortion,
                "interestPortion" to split.interestPortion,
                "feesPortion" to fees,
                "extraordinary" to extraordinary,
                "dateMillis" to System.currentTimeMillis(),
                "transactionId" to txRef.id,
                "createdAt" to FieldValue.serverTimestamp()
            )
            notes?.takeIf { it.isNotBlank() }?.let { lpMap["notes"] = it.take(500) }
            batch.set(lpRef, lpMap)

            // 4. Update Loan state
            val loanRef = userDoc(uid).collection("loans").document(loan.id)
            val newPaidCount = if (extraordinary) loan.paidInstallments else loan.paidInstallments + 1L
            val nextDate = if (extraordinary) loan.nextPaymentDateMillis
            else DateUtils.advanceDate(loan.nextPaymentDateMillis, RecurrenceFrequency.safeParse(loan.paymentFrequency))
            val newStatus = if (split.newRemainingBalance <= 0.01) LoanStatus.PAID_OFF.name else LoanStatus.ACTIVE.name
            batch.update(loanRef, mapOf(
                "remainingBalance" to split.newRemainingBalance,
                "interestPaid" to loan.interestPaid + split.interestPortion,
                "totalPaid" to loan.totalPaid + amount,
                "paidInstallments" to newPaidCount,
                "nextPaymentDateMillis" to nextDate,
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            ))

            batch.commit().await()
        }
    }

    override suspend fun deleteLoan(userId: String, loanId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "users/$userId/loans/$loanId") {
            val uid = requireUserId(userId)
            userDoc(uid).collection("loans").document(loanId).delete().await()
        }

    // --- RECURRING PAYMENTS ---
    override suspend fun saveRecurring(userId: String, item: RecurringPayment): Result<Unit> =
        executeWrite(OperationType.CREATE, "users/$userId/recurringPayments") {
            val uid = requireUserId(userId)
            val map = mutableMapOf<String, Any>(
                "name" to item.name.trim().take(100),
                "category" to item.category.trim().take(60),
                "amount" to item.amount,
                "currency" to item.currency.uppercase().take(5),
                "dueDateMillis" to item.dueDateMillis,
                "frequency" to item.frequency,
                "accountId" to item.accountId.take(128),
                "status" to item.status,
                "reminderDaysBefore" to item.reminderDaysBefore.coerceIn(0L, 60L),
                "active" to item.active,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            item.notes?.takeIf { it.isNotBlank() }?.let { map["notes"] = it.take(500) }
            item.startDateMillis?.takeIf { it > 0L }?.let { map["startDateMillis"] = it }
            item.endDateMillis?.takeIf { it > 0L }?.let { map["endDateMillis"] = it }
            userDoc(uid).collection("recurringPayments").document().set(map).await()
        }

    override suspend fun updateRecurring(userId: String, item: RecurringPayment): Result<Unit> =
        executeWrite(OperationType.UPDATE, "users/$userId/recurringPayments/${item.id}") {
            val uid = requireUserId(userId)
            require(item.id.isNotBlank()) { "Pago recurrente inválido." }
            val map = mutableMapOf<String, Any>(
                "name" to item.name.trim().take(100),
                "category" to item.category.trim().take(60),
                "amount" to item.amount,
                "currency" to item.currency.uppercase().take(5),
                "dueDateMillis" to item.dueDateMillis,
                "frequency" to item.frequency,
                "accountId" to item.accountId.take(128),
                "status" to item.status,
                "reminderDaysBefore" to item.reminderDaysBefore.coerceIn(0L, 60L),
                "active" to item.active,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            item.notes?.takeIf { it.isNotBlank() }?.let { map["notes"] = it.take(500) }
            item.startDateMillis?.takeIf { it > 0L }?.let { map["startDateMillis"] = it }
            item.endDateMillis?.takeIf { it > 0L }?.let { map["endDateMillis"] = it }
            userDoc(uid).collection("recurringPayments").document(item.id).update(map).await()
        }

    override suspend fun payRecurringAtomic(
        userId: String,
        item: RecurringPayment,
        account: FinancialAccount
    ): Result<Unit> = executeWrite(OperationType.UPDATE, "users/$userId/recurringPayments/${item.id}") {
        val uid = requireUserId(userId)
        val batch = db.batch()
        val ded = CurrencyHelper.convert(item.amount, item.currency, account.currency)
        batch.update(userDoc(uid).collection("accounts").document(account.id), mapOf(
            "currentBalance" to account.currentBalance - ded,
            "updatedAt" to FieldValue.serverTimestamp()
        ))
        val txRef = userDoc(uid).collection("transactions").document()
        batch.set(txRef, buildTxCreateMap(
            FinancialTransaction(
                type = TransactionType.EXPENSE.name,
                amount = item.amount,
                currency = item.currency,
                dateMillis = System.currentTimeMillis(),
                accountId = account.id,
                category = item.category,
                description = "Pago recurrente: ${item.name}".take(200),
                tags = listOf("recurrente"),
                recurring = true,
                frequency = item.frequency
            )
        ))
        val nextDue = DateUtils.advanceDate(item.dueDateMillis, item.freq())
        batch.update(userDoc(uid).collection("recurringPayments").document(item.id), mapOf(
            "status" to RecurringStatus.PAID.name,
            "dueDateMillis" to nextDue,
            "updatedAt" to FieldValue.serverTimestamp()
        ))
        batch.commit().await()
    }

    override suspend fun deleteRecurring(userId: String, id: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "users/$userId/recurringPayments/$id") {
            val uid = requireUserId(userId)
            userDoc(uid).collection("recurringPayments").document(id).delete().await()
        }

    // --- SUBSCRIPTIONS ---
    override suspend fun saveSubscription(userId: String, sub: SubscriptionItem): Result<Unit> =
        executeWrite(OperationType.CREATE, "users/$userId/subscriptions") {
            val uid = requireUserId(userId)
            userDoc(uid).collection("subscriptions").document().set(
                mapOf(
                    "name" to sub.name.trim().take(100),
                    "price" to sub.price,
                    "currency" to sub.currency.uppercase().take(5),
                    "frequency" to sub.frequency,
                    "nextBillingDateMillis" to sub.nextBillingDateMillis,
                    "accountId" to sub.accountId.take(128),
                    "status" to sub.status,
                    "reminderEnabled" to sub.reminderEnabled,
                    "reminderDaysBefore" to sub.reminderDaysBefore.coerceIn(0L, 60L),
                    "totalSpent" to sub.totalSpent.coerceAtLeast(0.0),
                    "category" to sub.category.trim().take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun updateSubscriptionStatus(userId: String, subId: String, status: SubscriptionStatus): Result<Unit> =
        executeWrite(OperationType.UPDATE, "users/$userId/subscriptions/$subId") {
            val uid = requireUserId(userId)
            userDoc(uid).collection("subscriptions").document(subId).update(
                mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    override suspend fun deleteSubscription(userId: String, subId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "users/$userId/subscriptions/$subId") {
            val uid = requireUserId(userId)
            userDoc(uid).collection("subscriptions").document(subId).delete().await()
        }

    // --- SAVINGS GOALS ---
    override suspend fun saveGoal(userId: String, goal: SavingsGoal): Result<Unit> =
        executeWrite(OperationType.CREATE, "users/$userId/goals") {
            val uid = requireUserId(userId)
            val map = mutableMapOf<String, Any>(
                "name" to goal.name.trim().take(100),
                "targetAmount" to goal.targetAmount,
                "savedAmount" to goal.savedAmount.coerceAtLeast(0.0),
                "currency" to goal.currency.uppercase().take(5),
                "deadlineDateMillis" to goal.deadlineDateMillis,
                "monthlyContribution" to goal.monthlyContribution.coerceAtLeast(0.0),
                "iconName" to goal.iconName.take(40),
                "colorHex" to goal.colorHex.take(16),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            goal.accountId?.takeIf { it.isNotBlank() }?.let { map["accountId"] = it.take(128) }
            userDoc(uid).collection("goals").document().set(map).await()
        }

    override suspend fun contributeToGoalAtomic(
        userId: String,
        goal: SavingsGoal,
        account: FinancialAccount?,
        amount: Double
    ): Result<Unit> = executeWrite(OperationType.UPDATE, "users/$userId/goals/${goal.id}") {
        val uid = requireUserId(userId)
        require(amount > 0.0) { "El aporte debe ser mayor que cero." }
        val batch = db.batch()
        batch.update(userDoc(uid).collection("goals").document(goal.id), mapOf(
            "savedAmount" to goal.savedAmount + amount,
            "updatedAt" to FieldValue.serverTimestamp()
        ))
        if (account != null) {
            val ded = CurrencyHelper.convert(amount, goal.currency, account.currency)
            batch.update(userDoc(uid).collection("accounts").document(account.id), mapOf(
                "currentBalance" to account.currentBalance - ded,
                "updatedAt" to FieldValue.serverTimestamp()
            ))
            val txRef = userDoc(uid).collection("transactions").document()
            batch.set(txRef, buildTxCreateMap(
                FinancialTransaction(
                    type = TransactionType.EXPENSE.name,
                    amount = amount,
                    currency = goal.currency,
                    dateMillis = System.currentTimeMillis(),
                    accountId = account.id,
                    category = "Ahorro",
                    description = "Aporte a meta: ${goal.name}".take(200),
                    tags = listOf("meta-ahorro"),
                    goalId = goal.id
                )
            ))
        }
        batch.commit().await()
    }

    override suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "users/$userId/goals/$goalId") {
            val uid = requireUserId(userId)
            userDoc(uid).collection("goals").document(goalId).delete().await()
        }

    // --- CUSTOM CATEGORIES ---
    override suspend fun addCustomCategory(userId: String, cat: CustomCategory): Result<Unit> =
        executeWrite(OperationType.CREATE, "users/$userId/customCategories") {
            val uid = requireUserId(userId)
            userDoc(uid).collection("customCategories").document().set(
                mapOf(
                    "name" to cat.name.trim().take(60),
                    "type" to cat.type,
                    "iconName" to cat.iconName.take(40),
                    "colorHex" to cat.colorHex.take(16),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    // --- FINOVA AI CONVERSATION HISTORY ---
    override suspend fun saveAiMessage(userId: String, message: AiMessageRecord): Result<Unit> =
        executeWrite(OperationType.CREATE, "users/$userId/aiMessages") {
            val uid = requireUserId(userId)
            val safeId = message.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(100)
                .ifBlank { java.util.UUID.randomUUID().toString() }
            userDoc(uid).collection("aiMessages").document(safeId).set(
                mapOf(
                    "role" to if (message.role == "user") "user" else "assistant",
                    "text" to message.text.trim().ifBlank { "…" }.take(8000),
                    "toolsUsed" to message.toolsUsed.take(16).map { it.take(60) },
                    "contentKind" to message.contentKind.take(24).ifBlank { "INFO" },
                    "createdAtMillis" to message.createdAtMillis.coerceAtLeast(1L),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    override suspend fun clearAiMessages(userId: String): Result<Unit> =
        executeWrite(OperationType.DELETE, "users/$userId/aiMessages") {
            val uid = requireUserId(userId)
            val docs = userDoc(uid).collection("aiMessages").get().await().documents
            val batch = db.batch()
            docs.forEach { batch.delete(it.reference) }
            if (docs.isNotEmpty()) batch.commit().await()
        }

    // --- USER-TRIGGERED DEMO DATA SEED (Dominican Republic DOP/USD realistic portfolio) ---
    override suspend fun loadSamplePortfolio(userId: String): Result<Unit> =
        executeWrite(OperationType.WRITE, "users/$userId") {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            val cal = Calendar.getInstance()
            val thisMonth = DateUtils.monthKey(now)

            // 4 Accounts
            val accBank = userDoc(uid).collection("accounts").document()
            val accSavings = userDoc(uid).collection("accounts").document()
            val accCash = userDoc(uid).collection("accounts").document()
            val accUsd = userDoc(uid).collection("accounts").document()

            batch.set(accBank, mapOf(
                "name" to "Banco Popular Nómina", "type" to "BANK",
                "initialBalance" to 125000.0, "currentBalance" to 148500.0,
                "currency" to "DOP", "colorHex" to "#10B981", "iconName" to "AccountBalance",
                "archived" to false, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(accSavings, mapOf(
                "name" to "Ahorro Banreservas", "type" to "SAVINGS",
                "initialBalance" to 280000.0, "currentBalance" to 315000.0,
                "currency" to "DOP", "colorHex" to "#3B82F6", "iconName" to "Savings",
                "archived" to false, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(accCash, mapOf(
                "name" to "Efectivo DOP", "type" to "CASH",
                "initialBalance" to 12000.0, "currentBalance" to 8500.0,
                "currency" to "DOP", "colorHex" to "#F59E0B", "iconName" to "Payments",
                "archived" to false, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            batch.set(accUsd, mapOf(
                "name" to "Tarjeta Crédito USD", "type" to "CREDIT",
                "initialBalance" to 0.0, "currentBalance" to -640.0,
                "currency" to "USD", "colorHex" to "#EF4444", "iconName" to "CreditCard",
                "archived" to false, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))

            // Transactions across current and recent months
            val sampleTx = listOf(
                FinancialTransaction(type = "INCOME", amount = 115000.0, currency = "DOP", dateMillis = now - 2 * day, accountId = accBank.id, category = "Salario", description = "Salario Mensual"),
                FinancialTransaction(type = "INCOME", amount = 24000.0, currency = "DOP", dateMillis = now - 8 * day, accountId = accBank.id, category = "Negocios", description = "Consultoría Finanzas"),
                FinancialTransaction(type = "EXPENSE", amount = 22000.0, currency = "DOP", dateMillis = now - 3 * day, accountId = accBank.id, category = "Vivienda", description = "Alquiler Apartamento"),
                FinancialTransaction(type = "EXPENSE", amount = 11400.0, currency = "DOP", dateMillis = now - 1 * day, accountId = accBank.id, category = "Alimentación", description = "Supermercado Nacional"),
                FinancialTransaction(type = "EXPENSE", amount = 4600.0, currency = "DOP", dateMillis = now - 4 * day, accountId = accBank.id, category = "Servicios", description = "Edeeste + Claro Internet"),
                FinancialTransaction(type = "EXPENSE", amount = 5800.0, currency = "DOP", dateMillis = now - 5 * day, accountId = accCash.id, category = "Transporte", description = "Combustible"),
                FinancialTransaction(type = "EXPENSE", amount = 16500.0, currency = "DOP", dateMillis = now - 6 * day, accountId = accBank.id, category = "Préstamos", description = "Cuota Vehículo"),
                FinancialTransaction(type = "EXPENSE", amount = 6900.0, currency = "DOP", dateMillis = now - 7 * day, accountId = accBank.id, category = "Entretenimiento", description = "Cena y salidas fin de semana"),
                FinancialTransaction(type = "EXPENSE", amount = 3200.0, currency = "DOP", dateMillis = now - 9 * day, accountId = accBank.id, category = "Salud", description = "Farmacia Carol"),
                // Previous month history
                FinancialTransaction(type = "INCOME", amount = 115000.0, currency = "DOP", dateMillis = now - 34 * day, accountId = accBank.id, category = "Salario", description = "Salario Mes Anterior"),
                FinancialTransaction(type = "EXPENSE", amount = 68000.0, currency = "DOP", dateMillis = now - 36 * day, accountId = accBank.id, category = "Vivienda", description = "Gastos Mensuales Consolidados"),
                FinancialTransaction(type = "INCOME", amount = 108000.0, currency = "DOP", dateMillis = now - 65 * day, accountId = accBank.id, category = "Salario", description = "Salario"),
                FinancialTransaction(type = "EXPENSE", amount = 72000.0, currency = "DOP", dateMillis = now - 67 * day, accountId = accBank.id, category = "Otros", description = "Gastos del mes"),
                FinancialTransaction(type = "INCOME", amount = 110000.0, currency = "DOP", dateMillis = now - 96 * day, accountId = accBank.id, category = "Salario", description = "Salario"),
                FinancialTransaction(type = "EXPENSE", amount = 61000.0, currency = "DOP", dateMillis = now - 98 * day, accountId = accBank.id, category = "Otros", description = "Gastos del mes")
            )
            sampleTx.forEach { tx ->
                val ref = userDoc(uid).collection("transactions").document()
                batch.set(ref, buildTxCreateMap(tx))
            }

            // Budgets
            listOf(
                BudgetItem(category = DefaultCategories.GENERAL_BUDGET, monthlyLimit = 85000.0, monthKey = thisMonth, currency = "DOP"),
                BudgetItem(category = "Alimentación", monthlyLimit = 18000.0, monthKey = thisMonth, currency = "DOP"),
                BudgetItem(category = "Entretenimiento", monthlyLimit = 7500.0, monthKey = thisMonth, currency = "DOP"),
                BudgetItem(category = "Transporte", monthlyLimit = 9000.0, monthKey = thisMonth, currency = "DOP")
            ).forEach { b ->
                val ref = userDoc(uid).collection("budgets").document()
                batch.set(ref, mapOf(
                    "category" to b.category, "monthlyLimit" to b.monthlyLimit,
                    "monthKey" to b.monthKey, "currency" to b.currency,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            // Loans (2 loans to showcase Avalanche vs Snowball immediately!)
            val loan1 = userDoc(uid).collection("loans").document()
            batch.set(loan1, mapOf(
                "name" to "Préstamo Vehículo SUV", "lender" to "Banreservas",
                "initialPrincipal" to 720000.0, "remainingBalance" to 495000.0,
                "annualInterestRate" to 13.5, "monthlyPayment" to 16500.0,
                "startDateMillis" to (now - 360 * day), "dueDateMillis" to (now + 1100 * day),
                "paymentFrequency" to "MONTHLY", "totalInstallments" to 60L, "paidInstallments" to 14L,
                "amortizationMethod" to "FRENCH", "extraFees" to 0.0,
                "interestPaid" to 78000.0, "totalPaid" to 303000.0,
                "nextPaymentDateMillis" to (now + 11 * day), "accountId" to accBank.id,
                "currency" to "DOP", "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))
            val loan2 = userDoc(uid).collection("loans").document()
            batch.set(loan2, mapOf(
                "name" to "Préstamo Personal Rápido", "lender" to "Banco BHD",
                "initialPrincipal" to 140000.0, "remainingBalance" to 88000.0,
                "annualInterestRate" to 22.9, "monthlyPayment" to 6800.0,
                "startDateMillis" to (now - 210 * day), "dueDateMillis" to (now + 520 * day),
                "paymentFrequency" to "MONTHLY", "totalInstallments" to 24L, "paidInstallments" to 7L,
                "amortizationMethod" to "FRENCH", "extraFees" to 0.0,
                "interestPaid" to 19400.0, "totalPaid" to 71400.0,
                "nextPaymentDateMillis" to (now + 5 * day), "accountId" to accBank.id,
                "currency" to "DOP", "status" to "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
            ))

            // Recurring bills
            listOf(
                mapOf("name" to "Alquiler Apartamento", "category" to "Vivienda", "amount" to 22000.0, "due" to (now + 3 * day), "status" to "PENDING"),
                mapOf("name" to "Edeeste Electricidad", "category" to "Servicios", "amount" to 3800.0, "due" to (now + 6 * day), "status" to "PENDING"),
                mapOf("name" to "Claro Fibra Óptica", "category" to "Servicios", "amount" to 2450.0, "due" to (now - 2 * day), "status" to "OVERDUE")
            ).forEach { r ->
                val ref = userDoc(uid).collection("recurringPayments").document()
                batch.set(ref, mapOf(
                    "name" to r["name"]!!, "category" to r["category"]!!, "amount" to r["amount"]!!,
                    "currency" to "DOP", "dueDateMillis" to r["due"]!!, "frequency" to "MONTHLY",
                    "accountId" to accBank.id, "status" to r["status"]!!, "reminderDaysBefore" to 3L,
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            // Subscriptions
            listOf(
                Triple("Netflix Estándar", 9.99, "USD"),
                Triple("Spotify Duo", 7.49, "USD"),
                Triple("YouTube Premium", 8.99, "USD"),
                Triple("iCloud+ 200GB", 2.99, "USD")
            ).forEachIndexed { idx, (name, price, cur) ->
                val ref = userDoc(uid).collection("subscriptions").document()
                batch.set(ref, mapOf(
                    "name" to name, "price" to price, "currency" to cur,
                    "frequency" to "MONTHLY", "nextBillingDateMillis" to (now + (4 + idx * 5) * day),
                    "accountId" to accUsd.id, "status" to "ACTIVE", "reminderEnabled" to true,
                    "reminderDaysBefore" to 2L, "totalSpent" to price * 10, "category" to "Entretenimiento",
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            // Savings Goals
            listOf(
                Triple("Fondo de emergencia", 350000.0, 215000.0),
                Triple("Inicial vivienda", 1200000.0, 315000.0),
                Triple("Viaje a Madrid", 180000.0, 62000.0)
            ).forEachIndexed { i, (name, target, saved) ->
                val ref = userDoc(uid).collection("goals").document()
                batch.set(ref, mapOf(
                    "name" to name, "targetAmount" to target, "savedAmount" to saved,
                    "currency" to "DOP", "deadlineDateMillis" to (now + (180L + i * 210L) * day),
                    "monthlyContribution" to (12000.0 + i * 8000.0), "accountId" to accSavings.id,
                    "iconName" to listOf("Shield", "Home", "Flight")[i],
                    "colorHex" to listOf("#10B981", "#3B82F6", "#F59E0B")[i],
                    "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            batch.commit().await()
        }
}
