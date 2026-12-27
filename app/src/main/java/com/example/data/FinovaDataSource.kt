package com.example.data

import com.example.core.*
import kotlinx.coroutines.flow.Flow

interface FinovaDataSource {
    fun observeProfile(userId: String): Flow<UserProfile>
    fun observeAccounts(userId: String): Flow<List<FinancialAccount>>
    fun observeTransactions(userId: String): Flow<List<FinancialTransaction>>
    fun observeBudgets(userId: String): Flow<List<BudgetItem>>
    fun observeLoans(userId: String): Flow<List<LoanItem>>
    fun observeLoanPayments(userId: String): Flow<List<LoanPayment>>
    fun observeRecurring(userId: String): Flow<List<RecurringPayment>>
    fun observeSubscriptions(userId: String): Flow<List<SubscriptionItem>>
    fun observeGoals(userId: String): Flow<List<SavingsGoal>>
    fun observeCustomCategories(userId: String): Flow<List<CustomCategory>>
    fun observeAiMessages(userId: String): Flow<List<AiMessageRecord>>

    suspend fun ensureUserProfile(userId: String, displayName: String): Result<Unit>
    suspend fun updateProfile(userId: String, updates: Map<String, Any?>): Result<Unit>

    suspend fun saveAccount(userId: String, account: FinancialAccount, isNew: Boolean): Result<Unit>
    suspend fun toggleArchiveAccount(userId: String, account: FinancialAccount): Result<Unit>
    suspend fun deleteAccount(userId: String, accountId: String): Result<Unit>

    suspend fun addTransaction(userId: String, tx: FinancialTransaction, accounts: List<FinancialAccount>): Result<Unit>
    suspend fun updateTransaction(
        userId: String,
        oldTx: FinancialTransaction,
        newTx: FinancialTransaction,
        accounts: List<FinancialAccount>
    ): Result<Unit>
    suspend fun deleteTransaction(userId: String, tx: FinancialTransaction, accounts: List<FinancialAccount>): Result<Unit>

    suspend fun saveBudget(userId: String, budget: BudgetItem, existingId: String? = null): Result<Unit>
    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit>

    suspend fun saveLoan(userId: String, loan: LoanItem): Result<Unit>
    suspend fun registerLoanPaymentAtomic(
        userId: String,
        loan: LoanItem,
        account: FinancialAccount,
        amount: Double,
        extraordinary: Boolean,
        notes: String? = null
    ): Result<Unit>
    suspend fun deleteLoan(userId: String, loanId: String): Result<Unit>

    suspend fun saveRecurring(userId: String, item: RecurringPayment): Result<Unit>
    suspend fun updateRecurring(userId: String, item: RecurringPayment): Result<Unit>
    suspend fun payRecurringAtomic(userId: String, item: RecurringPayment, account: FinancialAccount): Result<Unit>
    suspend fun deleteRecurring(userId: String, id: String): Result<Unit>

    suspend fun saveSubscription(userId: String, sub: SubscriptionItem): Result<Unit>
    suspend fun updateSubscriptionStatus(userId: String, subId: String, status: SubscriptionStatus): Result<Unit>
    suspend fun deleteSubscription(userId: String, subId: String): Result<Unit>

    suspend fun saveGoal(userId: String, goal: SavingsGoal): Result<Unit>
    suspend fun contributeToGoalAtomic(
        userId: String,
        goal: SavingsGoal,
        account: FinancialAccount?,
        amount: Double
    ): Result<Unit>
    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit>

    suspend fun addCustomCategory(userId: String, cat: CustomCategory): Result<Unit>
    suspend fun loadSamplePortfolio(userId: String): Result<Unit>

    suspend fun saveAiMessage(userId: String, message: AiMessageRecord): Result<Unit>
    suspend fun clearAiMessages(userId: String): Result<Unit>
}
