package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.*
import com.example.data.AdvisorMessage
import com.example.data.AgentStreamEvent
import com.example.data.AiAdvisorRepository
import com.example.data.FinovaDataSource
import com.example.data.FinovaLocalAiRouter
import com.example.sync.*
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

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
    private val appContext: Context,
    private val repository: FinovaDataSource,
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

    private val _aiToolStatus = MutableStateFlow<String?>(null)
    val aiToolStatus: StateFlow<String?> = _aiToolStatus.asStateFlow()

    private val _advisorChat = MutableStateFlow<List<AdvisorMessage>>(emptyList())
    val advisorChat: StateFlow<List<AdvisorMessage>> = _advisorChat.asStateFlow()

    private val _aiConfig = MutableStateFlow(AiConfigStore.load(appContext))
    val aiConfig: StateFlow<AiConfigState> = _aiConfig.asStateFlow()

    private val _pendingActionsByMsgId = MutableStateFlow<Map<String, List<PendingAiAction>>>(emptyMap())
    private val executedIdempotencyKeys = mutableSetOf<String>()

    private val _receiptScanState = MutableStateFlow<String?>(null)
    val receiptScanState: StateFlow<String?> = _receiptScanState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val aiChatMessages: StateFlow<List<AiChatUiMessage>> = combine(
        repository.observeAiMessages(currentUserId).catch { emit(emptyList()) },
        _pendingActionsByMsgId
    ) { records, pendingMap ->
        records.sortedBy { it.createdAtMillis }.map { rec ->
            AiChatUiMessage(
                id = rec.id,
                isUser = rec.role == "user",
                text = rec.text,
                toolsUsed = rec.toolsUsed,
                contentKind = rec.contentKind,
                createdAtMillis = rec.createdAtMillis,
                pendingActions = pendingMap[rec.id].orEmpty()
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val bankSyncState: StateFlow<BankSyncState> = BankSyncHub.state

    init {
        BankSyncHub.ensureLoaded(appContext)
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

    fun sendFinovaAiMessage(question: String, data: FinovaDataSnapshot, report: FinancialHealthReport) {
        val trimmed = question.trim()
        if (trimmed.isBlank()) return
        val lang = data.profile.language.ifBlank { "es" }
        val isEn = lang == "en"

        val currentCfg = AiConfigStore.load(appContext)
        _aiConfig.value = currentCfg

        val now = System.currentTimeMillis()
        val userMsgId = "u_${UUID.randomUUID().toString().replace("-", "").take(12)}"

        // 1. FAST PATH: resolve straightforward queries locally in <5ms (zero network/tokens!)
        val localHit = FinovaLocalAiRouter.tryAnswerLocally(
            query = trimmed,
            snapshot = data,
            report = report,
            pendingDetections = bankSyncState.value.pendingDetections
        )
        if (localHit != null) {
            _aiConfig.value = AiConfigStore.recordLocalHit(appContext, localHit.elapsedMs)
            viewModelScope.launch {
                repository.saveAiMessage(
                    currentUserId,
                    AiMessageRecord(
                        id = userMsgId,
                        role = "user",
                        text = trimmed,
                        toolsUsed = emptyList(),
                        contentKind = "INFO",
                        createdAtMillis = now
                    )
                )
                repository.saveAiMessage(
                    currentUserId,
                    AiMessageRecord(
                        id = "l_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                        role = "assistant",
                        text = localHit.text,
                        toolsUsed = localHit.toolsUsed,
                        contentKind = localHit.contentKind,
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
                _aiState.value = AiAdvisorState.Idle
                _aiToolStatus.value = null
            }
            return
        }

        if (currentCfg.isLimitReached) {
            val msg = if (isEn) {
                "Daily AI limit reached (${currentCfg.dailyUsed}/${currentCfg.dailyLimit}). Adjust it in AI Settings."
            } else {
                "Alcanzaste tu límite diario de consultas IA (${currentCfg.dailyUsed}/${currentCfg.dailyLimit}). Puedes ajustarlo en Ajustes IA."
            }
            _aiState.value = AiAdvisorState.Error(msg)
            viewModelScope.launch { _snackbarMessage.emit(msg) }
            return
        }

        val normalizedTurns = mutableListOf<Pair<String, String>>()
        aiChatMessages.value
            .filter { it.contentKind != "ERROR" && it.text.isNotBlank() }
            .takeLast(8)
            .forEach { msg ->
                val role = if (msg.isUser) "user" else "model"
                if (normalizedTurns.isNotEmpty() && normalizedTurns.last().first == role) {
                    normalizedTurns.removeAt(normalizedTurns.lastIndex)
                }
                normalizedTurns.add(role to msg.text)
            }
        while (normalizedTurns.isNotEmpty() && normalizedTurns.first().first != "user") {
            normalizedTurns.removeAt(0)
        }
        while (normalizedTurns.isNotEmpty() && normalizedTurns.last().first == "user") {
            normalizedTurns.removeAt(normalizedTurns.lastIndex)
        }
        val historySnapshot = normalizedTurns.map { (role, text) ->
            content(role = role) { text(text) }
        }

        _aiState.value = AiAdvisorState.Loading
        _aiToolStatus.value = if (isEn) "Thinking..." else "Analizando..."

        viewModelScope.launch {
            launch {
                repository.saveAiMessage(
                    currentUserId,
                    AiMessageRecord(
                        id = userMsgId,
                        role = "user",
                        text = trimmed,
                        toolsUsed = emptyList(),
                        contentKind = "INFO",
                        createdAtMillis = now
                    )
                )
            }
            _aiConfig.value = AiConfigStore.recordRequest(appContext)

            try {
                var completedResult: com.example.data.AiAgentTurnResult? = null
                aiRepository.runAgentTurnStream(
                    modelOption = currentCfg.selectedModel,
                    history = historySnapshot,
                    userMessage = trimmed,
                    snapshot = data,
                    report = report
                ).collect { event ->
                    when (event) {
                        is AgentStreamEvent.ToolStatus -> _aiToolStatus.value = event.label
                        is AgentStreamEvent.PartialText -> _aiState.value = AiAdvisorState.Streaming(event.text)
                        is AgentStreamEvent.Completed -> completedResult = event.result
                    }
                }
                val result = completedResult ?: throw IllegalStateException(
                    if (isEn) "Empty response." else "No se recibió respuesta."
                )

                _aiConfig.value = AiConfigStore.recordGeminiLatency(
                    appContext,
                    result.firstTokenMs,
                    result.totalMs
                )

                val assistantMsgId = "a_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                if (result.pendingActions.isNotEmpty()) {
                    _pendingActionsByMsgId.update { map ->
                        map + (assistantMsgId to result.pendingActions)
                    }
                }
                repository.saveAiMessage(
                    currentUserId,
                    AiMessageRecord(
                        id = assistantMsgId,
                        role = "assistant",
                        text = result.text,
                        toolsUsed = result.toolsUsed.take(16),
                        contentKind = result.contentKind,
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
                _aiState.value = AiAdvisorState.Idle
                _aiToolStatus.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("FinovaVM", "FINOVA AI turn failed", e)
                val errText = e.localizedMessage ?: if (isEn) "AI request failed." else "Error al consultar FINOVA AI."
                _aiConfig.value = AiConfigStore.logError(appContext, currentCfg.selectedModel.modelId, errText)
                _aiState.value = AiAdvisorState.Error(errText)
                _aiToolStatus.value = null
                val errMsgId = "e_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                repository.saveAiMessage(
                    currentUserId,
                    AiMessageRecord(
                        id = errMsgId,
                        role = "assistant",
                        text = if (isEn) "I couldn't process that request: $errText" else "No pude procesar esa solicitud: $errText",
                        toolsUsed = emptyList(),
                        contentKind = "ERROR",
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun confirmPendingAction(messageId: String, actionId: String, data: FinovaDataSnapshot) {
        val currentList = _pendingActionsByMsgId.value[messageId] ?: return
        val action = currentList.firstOrNull { it.id == actionId } ?: return
        val isEn = data.profile.language == "en"

        if (action.status == PendingActionStatus.EXECUTED || action.status == PendingActionStatus.CANCELLED) return

        // Two-step confirmation for sensitive/destructive actions
        if (action.riskLevel == AiRiskLevel.CONFIRM_TWICE && action.status == PendingActionStatus.PENDING) {
            updateActionState(messageId, actionId) {
                it.copy(status = PendingActionStatus.AWAITING_SECOND_CONFIRM)
            }
            return
        }

        // Idempotency check
        if (!executedIdempotencyKeys.add(action.idempotencyKey)) {
            updateActionState(messageId, actionId) {
                it.copy(
                    status = PendingActionStatus.EXECUTED,
                    resultMessage = if (isEn) "Already applied." else "Operación ya aplicada."
                )
            }
            return
        }

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res: Result<Unit> = when (action.type) {
                    AiActionType.CREATE_TRANSACTION -> {
                        val tx = action.txPayload?.copy(idempotencyKey = action.idempotencyKey)
                            ?: return@launch
                        repository.addTransaction(currentUserId, tx, data.accounts)
                    }
                    AiActionType.INTERNAL_TRANSFER -> {
                        val tx = action.txPayload?.copy(idempotencyKey = action.idempotencyKey)
                            ?: return@launch
                        repository.addTransaction(currentUserId, tx, data.accounts)
                    }
                    AiActionType.UPDATE_TRANSACTION -> {
                        val oldTx = action.oldTxPayload ?: return@launch
                        val newTx = action.txPayload ?: return@launch
                        repository.updateTransaction(currentUserId, oldTx, newTx, data.accounts)
                    }
                    AiActionType.DELETE_TRANSACTION -> {
                        val target = action.oldTxPayload ?: return@launch
                        repository.deleteTransaction(currentUserId, target, data.accounts)
                    }
                    AiActionType.CREATE_BUDGET -> {
                        val budget = action.budgetPayload ?: return@launch
                        repository.saveBudget(currentUserId, budget, action.existingBudgetId)
                    }
                    AiActionType.CREATE_RECURRING -> {
                        val rec = action.recurringPayload ?: return@launch
                        repository.saveRecurring(currentUserId, rec)
                    }
                    AiActionType.UPDATE_RECURRING -> {
                        val rec = action.recurringPayload ?: return@launch
                        repository.updateRecurring(currentUserId, rec)
                    }
                    AiActionType.DEACTIVATE_SUBSCRIPTION -> {
                        val subId = action.subscriptionId ?: return@launch
                        val st = action.subscriptionNewStatus ?: return@launch
                        repository.updateSubscriptionStatus(currentUserId, subId, st)
                    }
                    AiActionType.REGISTER_DEBT_PAYMENT -> {
                        val loan = action.loanPayload ?: return@launch
                        val acc = action.loanAccountPayload ?: return@launch
                        repository.registerLoanPaymentAtomic(
                            currentUserId,
                            loan,
                            acc,
                            action.loanPaymentAmount,
                            action.loanExtraordinary,
                            action.loanNotes
                        )
                    }
                }

                if (res.isSuccess) {
                    val okMsg = if (isEn) "Applied successfully." else "Operación ejecutada y guardada."
                    updateActionState(messageId, actionId) {
                        it.copy(status = PendingActionStatus.EXECUTED, resultMessage = okMsg)
                    }
                    _snackbarMessage.emit(okMsg)
                } else {
                    executedIdempotencyKeys.remove(action.idempotencyKey)
                    val err = res.exceptionOrNull()?.localizedMessage
                        ?: if (isEn) "Could not apply action." else "No se pudo aplicar la operación."
                    _aiConfig.value = AiConfigStore.logError(appContext, _aiConfig.value.selectedModel.modelId, err)
                    updateActionState(messageId, actionId) {
                        it.copy(status = PendingActionStatus.FAILED, resultMessage = err)
                    }
                    _snackbarMessage.emit(err)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun cancelPendingAction(messageId: String, actionId: String, isEn: Boolean = false) {
        updateActionState(messageId, actionId) {
            it.copy(
                status = PendingActionStatus.CANCELLED,
                resultMessage = if (isEn) "Cancelled by user." else "Cancelada sin cambios."
            )
        }
    }

    private fun updateActionState(
        messageId: String,
        actionId: String,
        transform: (PendingAiAction) -> PendingAiAction
    ) {
        _pendingActionsByMsgId.update { map ->
            val list = map[messageId] ?: return@update map
            map + (messageId to list.map { if (it.id == actionId) transform(it) else it })
        }
    }

    fun setAiModel(model: AiModelOption) {
        _aiConfig.value = AiConfigStore.setModel(appContext, model)
    }

    fun setAiDailyLimit(limit: Int) {
        _aiConfig.value = AiConfigStore.setDailyLimit(appContext, limit)
    }

    fun testAiConnection(language: String) {
        val selected = _aiConfig.value.selectedModel
        _aiConfig.value = _aiConfig.value.copy(
            connectionStatus = AiConnectionStatus.CHECKING,
            lastTestMessage = if (language == "en") "Testing connection..." else "Probando conexión..."
        )
        viewModelScope.launch {
            val result = aiRepository.testConnection(selected, language)
            result.onSuccess { latencyMs ->
                val updated = AiConfigStore.recordConnectionTest(appContext, ok = true, latencyMs = latencyMs)
                _aiConfig.value = updated.copy(
                    connectionStatus = AiConnectionStatus.CONNECTED,
                    lastTestLatencyMs = latencyMs,
                    lastTestMessage = if (language == "en") "Connected (${latencyMs} ms)" else "Conectado (${latencyMs} ms)"
                )
            }.onFailure { err ->
                val msg = err.localizedMessage ?: if (language == "en") "Connection failed" else "Error de conexión"
                AiConfigStore.logError(appContext, selected.modelId, msg)
                val updated = AiConfigStore.recordConnectionTest(appContext, ok = false, latencyMs = null)
                _aiConfig.value = updated.copy(
                    connectionStatus = AiConnectionStatus.ERROR,
                    lastTestMessage = msg
                )
            }
        }
    }

    fun clearAiErrorLog() {
        _aiConfig.value = AiConfigStore.clearErrors(appContext)
    }

    fun clearAiConversation() {
        viewModelScope.launch {
            _pendingActionsByMsgId.value = emptyMap()
            _advisorChat.value = emptyList()
            _aiState.value = AiAdvisorState.Idle
            repository.clearAiMessages(currentUserId)
            _snackbarMessage.emit("Historial de FINOVA AI limpiado")
        }
    }

    // -------------------------------------------------------------------------
    // FINOVA BANK SYNC & EMAIL SYNC — MANDATORY USER CONFIRMATION PIPELINE
    // -------------------------------------------------------------------------
    fun refreshBankSyncPermissions() {
        BankSyncHub.refreshPermissionState(appContext)
    }

    fun updateBankConfig(bankId: BankId, transform: (BankSyncConfig) -> BankSyncConfig) {
        BankSyncHub.updateBankConfig(appContext, bankId, transform)
    }

    fun updateEmailConfig(provider: EmailProviderType, transform: (EmailProviderConfig) -> EmailProviderConfig) {
        BankSyncHub.updateEmailConfig(appContext, provider, transform)
    }

    fun clearSyncErrors() {
        BankSyncHub.clearErrors(appContext)
    }

    fun connectEmailOAuthToken(provider: EmailProviderType, accountEmail: String, token: String) {
        val saved = SecureTokenStore.saveToken(appContext, provider, token)
        if (saved.isSuccess) {
            BankSyncHub.updateEmailConfig(appContext, provider) {
                it.copy(
                    enabled = true,
                    connectedAccountEmail = accountEmail.trim().ifBlank { null },
                    hasSecureToken = true,
                    lastError = null
                )
            }
            viewModelScope.launch { _snackbarMessage.emit("${provider.shortLabel} conectado de forma segura") }
        } else {
            val err = saved.exceptionOrNull()?.localizedMessage ?: "No se pudo cifrar el token OAuth."
            BankSyncHub.logError(appContext, provider.name, err)
            viewModelScope.launch { _snackbarMessage.emit(err) }
        }
    }

    fun disconnectEmailProvider(provider: EmailProviderType) {
        SecureTokenStore.clearToken(appContext, provider)
        BankSyncHub.updateEmailConfig(appContext, provider) {
            it.copy(
                enabled = false,
                connectedAccountEmail = null,
                hasSecureToken = false,
                lastError = null
            )
        }
        viewModelScope.launch { _snackbarMessage.emit("${provider.shortLabel} desconectado") }
    }

    fun syncEmailsNow() {
        viewModelScope.launch {
            val summary = EmailSyncEngine.syncAllEnabled(appContext)
            val msg = when {
                summary.detectionsAdded > 0 -> "Se detectaron ${summary.detectionsAdded} movimiento(s) pendientes de revisión."
                summary.errors.isNotEmpty() -> summary.errors.first()
                else -> "Correos revisados (${summary.messagesChecked}). Sin movimientos nuevos."
            }
            _snackbarMessage.emit(msg)
        }
    }

    fun testLocalBankParser(bankId: BankId, title: String, body: String, fromEmail: Boolean) {
        val adapter = BankAdapterRegistry.forBank(bankId)
        val parsed = if (fromEmail) {
            adapter.parseEmail(title, body, "prueba-local@verificacion", DetectionSource.EMAIL_GMAIL, System.currentTimeMillis())
        } else {
            adapter.parseNotification(title, body, "prueba.local.parser", System.currentTimeMillis())
        }
        viewModelScope.launch {
            if (parsed == null) {
                _snackbarMessage.emit("Texto ignorado (promoción o sin datos de movimiento).")
            } else {
                val added = BankSyncHub.enqueueDetection(
                    context = appContext,
                    candidate = parsed,
                    markRealNotification = false,
                    markRealEmail = false
                )
                if (added) {
                    _snackbarMessage.emit("Movimiento añadido a Pendientes de confirmación.")
                } else {
                    _snackbarMessage.emit("Ignorado por duplicado o rechazado previamente.")
                }
            }
        }
    }

    fun editPendingDetection(edited: DetectedTransaction) {
        BankSyncHub.updatePendingDetection(appContext, edited)
    }

    fun rejectPendingDetection(detectionId: String) {
        BankSyncHub.markRejected(appContext, detectionId)
        viewModelScope.launch { _snackbarMessage.emit("Detección rechazada (no volverá a aparecer).") }
    }

    fun confirmPendingDetection(detection: DetectedTransaction, data: FinovaDataSnapshot) {
        val amount = detection.amount
        if (amount == null || amount <= 0.0) {
            viewModelScope.launch { _snackbarMessage.emit("Completa un monto válido antes de confirmar.") }
            return
        }
        val activeAccounts = data.accounts.filter { !it.archived }
        val accountId = detection.relatedAccountId
            ?: activeAccounts.firstOrNull()?.id
            ?: run {
                viewModelScope.launch { _snackbarMessage.emit("Crea una cuenta antes de contabilizar este movimiento.") }
                return
            }

        val txType = when (detection.operationType) {
            DetectedOperationType.INCOME -> TransactionType.INCOME
            DetectedOperationType.TRANSFER -> {
                if (!detection.toAccountId.isNullOrBlank() && detection.toAccountId != accountId) {
                    TransactionType.TRANSFER
                } else {
                    TransactionType.EXPENSE
                }
            }
            DetectedOperationType.EXPENSE,
            DetectedOperationType.WITHDRAWAL,
            DetectedOperationType.UNKNOWN -> TransactionType.EXPENSE
        }

        val idempKey = "sync_${detection.id}"
        val tx = FinancialTransaction(
            id = "",
            type = txType.name,
            amount = amount,
            currency = detection.currency.ifBlank { data.profile.primaryCurrency.ifBlank { "DOP" } },
            dateMillis = detection.dateMillis,
            accountId = accountId,
            toAccountId = if (txType == TransactionType.TRANSFER) detection.toAccountId else null,
            category = if (txType == TransactionType.TRANSFER) "Transferencia" else detection.category.ifBlank { "Otros" },
            description = detection.merchantOrBeneficiary.ifBlank { "${detection.bankId.shortName} · ${detection.operationType.labelEs}" },
            notes = listOfNotNull(
                "Fuente: ${detection.source.labelEs}",
                detection.bankReference?.let { "Ref: $it" },
                detection.notes
            ).joinToString(" · "),
            idempotencyKey = idempKey
        )

        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = repository.addTransaction(currentUserId, tx, data.accounts)
                if (res.isSuccess) {
                    BankSyncHub.markConfirmed(appContext, detection.id, idempKey, detection)
                    _snackbarMessage.emit("Movimiento contabilizado tras tu confirmación.")
                } else {
                    val err = res.exceptionOrNull()?.localizedMessage ?: "No se pudo contabilizar."
                    BankSyncHub.logError(appContext, detection.bankId.shortName, err)
                    _snackbarMessage.emit(err)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun askAiAdvisor(question: String, data: FinovaDataSnapshot, report: FinancialHealthReport) {
        sendFinovaAiMessage(question, data, report)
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
