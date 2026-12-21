package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.*
import com.example.data.AdvisorMessage
import com.example.data.AiAdvisorRepository
import com.example.data.FinovaRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface DataUiState {
    data object Loading : DataUiState
    data class Ready(val snapshot: FinovaDataSnapshot, val report: FinancialHealthReport) : DataUiState
    data class Error(val message: String) : DataUiState
}

sealed interface AiAdvisorState {
    data object Idle : AiAdvisorState
    data object Loading : AiAdvisorState
    data class Streaming(val partial: String) : AiAdvisorState
    data class Error(val message: String) : AiAdvisorState
}

class FinovaViewModel(
    private val repository: FinovaRepository,
    private val aiRepository: AiAdvisorRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(TimePeriod.MONTHLY)
    val selectedPeriod: StateFlow<TimePeriod> = _selectedPeriod.asStateFlow()

    private val _extraDebtMonthly = MutableStateFlow(5000.0)
    val extraDebtMonthly: StateFlow<Double> = _extraDebtMonthly.asStateFlow()

    private val _selectedBudgetMonth = MutableStateFlow(DateUtils.monthKey())
    val selectedBudgetMonth: StateFlow<String> = _selectedBudgetMonth.asStateFlow()

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _aiState = MutableStateFlow<AiAdvisorState>(AiAdvisorState.Idle)
    val aiState: StateFlow<AiAdvisorState> = _aiState.asStateFlow()

    private val _advisorChat = MutableStateFlow<List<AdvisorMessage>>(emptyList())
    val advisorChat: StateFlow<List<AdvisorMessage>> = _advisorChat.asStateFlow()

    private val _receiptScanState = MutableStateFlow<String?>(null)
    val receiptScanState: StateFlow<String?> = _receiptScanState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName)
        }
    }

    private val snapshotFlow: Flow<FinovaDataSnapshot> = combine(
        repository.observeProfile(currentUserId),
        repository.observeAccounts(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeBudgets(currentUserId),
        repository.observeLoans(currentUserId)
    ) { profile, accounts, tx, budgets, loans ->
        FinovaDataSnapshot(profile = profile, accounts = accounts, transactions = tx, budgets = budgets, loans = loans)
    }.combine(
        combine(
            repository.observeLoanPayments(currentUserId),
            repository.observeRecurring(currentUserId),
            repository.observeSubscriptions(currentUserId),
            repository.observeGoals(currentUserId),
            repository.observeCustomCategories(currentUserId)
        ) { lp, rec, subs, goals, cats ->
            Quintuple(lp, rec, subs, goals, cats)
        }
    ) { partial, rest ->
        partial.copy(
            loanPayments = rest.first,
            recurringPayments = rest.second,
            subscriptions = rest.third,
            goals = rest.fourth,
            customCategories = rest.fifth
        )
    }

    private data class Quintuple<A, B, C, D, E>(
        val first: A, val second: B, val third: C, val fourth: D, val fifth: E
    )

    val uiState: StateFlow<DataUiState> = combine(
        snapshotFlow,
        _selectedPeriod,
        _extraDebtMonthly
    ) { snap, period, extra ->
        val report = FinancialEngine.buildHealthReport(snap, period, extra)
        DataUiState.Ready(snap, report) as DataUiState
    }.catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w("FinovaVM", "Error observing financial data", root)
        emit(DataUiState.Error(root.localizedMessage ?: "Error al sincronizar datos financieros."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DataUiState.Loading
    )

    fun setPeriod(period: TimePeriod) { _selectedPeriod.value = period }
    fun setExtraDebtMonthly(amount: Double) { _extraDebtMonthly.value = amount.coerceAtLeast(0.0) }
    fun setBudgetMonth(monthKey: String) { _selectedBudgetMonth.value = monthKey }
    fun clearReceiptScan() { _receiptScanState.value = null }

    private fun runMutation(successMsg: String, action: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = action()
                if (res.isSuccess) {
                    if (successMsg.isNotBlank()) _snackbarMessage.emit(successMsg)
                } else {
                    val err = res.exceptionOrNull()?.localizedMessage ?: "No se pudo completar la operación."
                    _snackbarMessage.emit(err)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateProfileSetting(updates: Map<String, Any?>, msg: String = "") =
        runMutation(msg) { repository.updateProfile(currentUserId, updates) }

    fun toggleHideBalances(current: Boolean) =
        updateProfileSetting(mapOf("hideBalances" to !current))

    fun saveAccount(account: FinancialAccount, isNew: Boolean) =
        runMutation(if (isNew) "Cuenta creada" else "Cuenta actualizada") {
            repository.saveAccount(currentUserId, account, isNew)
        }

    fun toggleArchiveAccount(account: FinancialAccount) =
        runMutation(if (account.archived) "Cuenta restaurada" else "Cuenta archivada") {
            repository.toggleArchiveAccount(currentUserId, account)
        }

    fun deleteAccount(accountId: String) =
        runMutation("Cuenta eliminada") { repository.deleteAccount(currentUserId, accountId) }

    fun addTransaction(tx: FinancialTransaction, accounts: List<FinancialAccount>) =
        runMutation("Movimiento registrado") { repository.addTransaction(currentUserId, tx, accounts) }

    fun deleteTransaction(tx: FinancialTransaction, accounts: List<FinancialAccount>) =
        runMutation("Movimiento eliminado y saldo ajustado") {
            repository.deleteTransaction(currentUserId, tx, accounts)
        }

    fun saveBudget(budget: BudgetItem, existingId: String? = null) =
        runMutation("Presupuesto guardado") { repository.saveBudget(currentUserId, budget, existingId) }

    fun deleteBudget(id: String) =
        runMutation("Presupuesto eliminado") { repository.deleteBudget(currentUserId, id) }

    fun saveLoan(loan: LoanItem) =
        runMutation("Préstamo registrado") { repository.saveLoan(currentUserId, loan) }

    fun registerLoanPayment(
        loan: LoanItem,
        account: FinancialAccount,
        amount: Double,
        extraordinary: Boolean,
        notes: String?
    ) = runMutation(if (extraordinary) "Abono extraordinario aplicado al capital" else "Pago de préstamo registrado") {
        repository.registerLoanPaymentAtomic(currentUserId, loan, account, amount, extraordinary, notes)
    }

    fun deleteLoan(id: String) =
        runMutation("Préstamo eliminado") { repository.deleteLoan(currentUserId, id) }

    fun saveRecurring(item: RecurringPayment) =
        runMutation("Pago recurrente guardado") { repository.saveRecurring(currentUserId, item) }

    fun payRecurring(item: RecurringPayment, account: FinancialAccount) =
        runMutation("Obligación marcada como pagada") { repository.payRecurringAtomic(currentUserId, item, account) }

    fun deleteRecurring(id: String) =
        runMutation("Pago recurrente eliminado") { repository.deleteRecurring(currentUserId, id) }

    fun saveSubscription(sub: SubscriptionItem) =
        runMutation("Suscripción agregada") { repository.saveSubscription(currentUserId, sub) }

    fun updateSubscriptionStatus(id: String, status: SubscriptionStatus) =
        runMutation("Estado actualizado") { repository.updateSubscriptionStatus(currentUserId, id, status) }

    fun deleteSubscription(id: String) =
        runMutation("Suscripción eliminada") { repository.deleteSubscription(currentUserId, id) }

    fun saveGoal(goal: SavingsGoal) =
        runMutation("Meta de ahorro creada") { repository.saveGoal(currentUserId, goal) }

    fun contributeToGoal(goal: SavingsGoal, account: FinancialAccount?, amount: Double) =
        runMutation("Aporte sumado a ${goal.name}") { repository.contributeToGoalAtomic(currentUserId, goal, account, amount) }

    fun deleteGoal(id: String) =
        runMutation("Meta eliminada") { repository.deleteGoal(currentUserId, id) }

    fun addCustomCategory(cat: CustomCategory) =
        runMutation("Categoría creada") { repository.addCustomCategory(currentUserId, cat) }

    fun loadDemoPortfolio() =
        runMutation("Portafolio de ejemplo cargado en DOP") { repository.loadSamplePortfolio(currentUserId) }

    fun askAiAdvisor(question: String, data: FinovaDataSnapshot, report: FinancialHealthReport) {
        if (question.isBlank()) return
        val lang = data.profile.language
        val contextSummary = FinancialEngine.buildAdvisorSummaryContext(data, report)
        _advisorChat.update { it + AdvisorMessage(isUser = true, text = question.trim()) }
        _aiState.value = AiAdvisorState.Loading

        viewModelScope.launch {
            try {
                var finalResponse = ""
                aiRepository.streamAdvice(contextSummary, question.trim(), lang).collect { partial ->
                    finalResponse = partial
                    _aiState.value = AiAdvisorState.Streaming(partial)
                }
                if (finalResponse.isNotBlank()) {
                    _advisorChat.update { it + AdvisorMessage(isUser = false, text = finalResponse) }
                    _aiState.value = AiAdvisorState.Idle
                } else {
                    _aiState.value = AiAdvisorState.Error(
                        if (lang == "en") "No response generated." else "No se recibió respuesta del asesor."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FinovaVM", "AI Advisor failed", e)
                _aiState.value = AiAdvisorState.Error(
                    e.localizedMessage ?: "Error al consultar Inteligencia Financiera."
                )
            }
        }
    }

    fun scanReceiptImage(bitmap: Bitmap, language: String) {
        viewModelScope.launch {
            _receiptScanState.value = if (language == "en") "Reading receipt..." else "Analizando recibo..."
            val result = aiRepository.analyzeReceiptSummary(bitmap, language)
            _receiptScanState.value = result.getOrElse {
                it.localizedMessage ?: "No se pudo leer el recibo."
            }
        }
    }
}
