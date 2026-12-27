package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.*
import com.example.data.AiAdvisorRepository
import com.example.data.FinovaRepository
import com.example.data.GuestModePrefs
import com.example.data.LocalFinovaRepository
import com.example.ui.components.FinovaBottomNavBar
import com.example.ui.screens.*
import com.example.ui.theme.FinovaAmbientBackdrop
import com.example.ui.theme.FinovaDesign
import com.example.ui.theme.FinovaTheme
import com.example.viewmodel.DataUiState
import com.example.viewmodel.FinovaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            FinovaRoot()
        }
    }
}

@Composable
fun FinovaRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    val context = LocalContext.current
    var isGuestMode by remember { mutableStateOf(GuestModePrefs.isGuestMode(context)) }
    var isPinUnlocked by remember { mutableStateOf(!SecurityUtils.isLockEnabled(context)) }
    val cachedAppearance = remember { AppearancePrefs.load(context) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val u = auth.currentUser
            currentUser = u
            if (u != null) {
                GuestModePrefs.setGuestMode(context, false)
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && !isGuestMode) {
        FinovaTheme(appearance = cachedAppearance) {
            FinovaAmbientBackdrop {
                CompositionLocalProvider(LocalFinovaStrings provides FinovaStrings(isEnglish = false)) {
                    AuthScreen(
                        onAuthSuccess = {
                            GuestModePrefs.setGuestMode(context, false)
                            isGuestMode = false
                            currentUser = Firebase.auth.currentUser
                        },
                        onContinueAsGuest = {
                            GuestModePrefs.setGuestMode(context, true)
                            isGuestMode = true
                        }
                    )
                }
            }
        }
    } else if (!isPinUnlocked) {
        FinovaTheme(appearance = cachedAppearance) {
            FinovaAmbientBackdrop {
                PinLockScreen(onUnlocked = { isPinUnlocked = true })
            }
        }
    } else if (user != null) {
        key(user.uid) {
            FinovaAuthenticatedApp(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
                isGuestMode = false,
                initialAppearance = cachedAppearance,
                onSignedOut = { currentUser = null }
            )
        }
    } else {
        key("local_guest") {
            FinovaAuthenticatedApp(
                currentUserId = "local_guest",
                displayName = "Invitado",
                isGuestMode = true,
                initialAppearance = cachedAppearance,
                onSignedOut = {
                    GuestModePrefs.setGuestMode(context, false)
                    isGuestMode = false
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinovaAuthenticatedApp(
    currentUserId: String,
    displayName: String,
    isGuestMode: Boolean,
    initialAppearance: AppearanceConfig,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: FinovaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val repo = if (isGuestMode) {
                    LocalFinovaRepository(app)
                } else {
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    FinovaRepository(db, Firebase.auth)
                }
                FinovaViewModel(
                    appContext = app.applicationContext,
                    repository = repo,
                    aiRepository = AiAdvisorRepository(),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName
                )
            }
        }
    )

    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val period by vm.selectedPeriod.collectAsStateWithLifecycle()
    val extraDebt by vm.extraDebtMonthly.collectAsStateWithLifecycle()
    val budgetMonth by vm.selectedBudgetMonth.collectAsStateWithLifecycle()
    val aiState by vm.aiState.collectAsStateWithLifecycle()
    val aiToolStatus by vm.aiToolStatus.collectAsStateWithLifecycle()
    val aiConfig by vm.aiConfig.collectAsStateWithLifecycle()
    val aiChatMessages by vm.aiChatMessages.collectAsStateWithLifecycle()
    val receiptScan by vm.receiptScanState.collectAsStateWithLifecycle()
    val bankSyncState by vm.bankSyncState.collectAsStateWithLifecycle()
    val pendingSyncCount = bankSyncState.pendingDetections.size

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.snackbarMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    var selectedTab by remember { mutableStateOf(0) }
    var statsSubTab by remember { mutableStateOf(0) }
    var addTxType by remember { mutableStateOf<TransactionType?>(null) }
    var showAccountEditor by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var showReports by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var showFinovaAiOverlay by remember { mutableStateOf(false) }
    var isAiMinimized by remember { mutableStateOf(false) }
    var showAiSettings by remember { mutableStateOf(false) }
    var showBankSync by remember { mutableStateOf(false) }

    // Local fast-path appearance state kept in sync with Firestore UserProfile
    var localAppearance by remember { mutableStateOf(initialAppearance) }
    val readyState = uiState as? DataUiState.Ready
    val profile = readyState?.snapshot?.profile

    LaunchedEffect(
        profile?.themeMode,
        profile?.visualStyle,
        profile?.accentColorHex,
        profile?.customAccentColors,
        profile?.glassIntensity,
        profile?.surfaceTransparency,
        profile?.blurRadiusDp,
        profile?.cardCornerRadiusDp,
        profile?.buttonStyle,
        profile?.chartStyle,
        profile?.visualDensity
    ) {
        if (profile != null) {
            val synced = AppearanceConfig.fromProfile(profile)
            localAppearance = synced
            AppearancePrefs.save(context, synced)
        }
    }

    // Return to Dashboard on Back press from secondary tabs
    if (selectedTab != 0 && !showAppearance && !showFinovaAiOverlay && !showBankSync) {
        BackHandler { selectedTab = 0 }
    }

    val isEn = profile?.language == "en"
    val strings = remember(isEn) { FinovaStrings(isEnglish = isEn) }

    val handleUpdateProfile: (Map<String, Any?>, String) -> Unit = { updates, msg ->
        val mode = updates["themeMode"] as? String
        if (mode != null) {
            val next = localAppearance.copy(themeMode = mode)
            localAppearance = next
            AppearancePrefs.save(context, next)
        }
        vm.updateProfileSetting(updates, msg)
    }

    val handleSignOut: () -> Unit = {
        if (isGuestMode) {
            onSignedOut()
        } else {
            signOutFinova(credentialManager, scope, onSignedOut)
        }
    }

    FinovaTheme(appearance = localAppearance) {
        CompositionLocalProvider(LocalFinovaStrings provides strings) {
            if (showAppearance) {
                AppearanceScreen(
                    currentConfig = localAppearance,
                    onApply = { cfg ->
                        localAppearance = cfg
                        AppearancePrefs.save(context, cfg)
                        vm.updateProfileSetting(
                            cfg.toFirestoreMap(),
                            strings.t("Apariencia aplicada y sincronizada", "Appearance applied & synced")
                        )
                        showAppearance = false
                    },
                    onDismiss = { showAppearance = false }
                )
            } else {
                FinovaAmbientBackdrop {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 640.dp
                        val navItems = listOf(
                            Triple(0, Icons.Rounded.Home, strings.navDashboard),
                            Triple(1, Icons.Rounded.ReceiptLong, strings.navTransactions),
                            Triple(2, Icons.Rounded.AccountBalanceWallet, strings.navAccounts),
                            Triple(3, Icons.Rounded.BarChart, strings.navStats),
                            Triple(4, Icons.Rounded.Person, strings.navProfile)
                        )

                        val mainContent: @Composable (Modifier) -> Unit = { contentMod ->
                            when (val state = uiState) {
                                is DataUiState.Loading -> Box(contentMod.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = FinovaDesign.current.accent)
                                }
                                is DataUiState.Error -> Box(contentMod.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(40.dp))
                                        Text(state.message, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                is DataUiState.Ready -> {
                                    val data = state.snapshot
                                    val report = state.report
                                    when (selectedTab) {
                                        0 -> DashboardScreen(
                                            data = data,
                                            report = report,
                                            period = period,
                                            onSelectPeriod = vm::setPeriod,
                                            onToggleHideBalances = { vm.toggleHideBalances(data.profile.hideBalances) },
                                            onQuickAdd = { addTxType = it },
                                            onQuickPayDebt = { statsSubTab = 2; selectedTab = 3 },
                                            onOpenTransactions = { selectedTab = 1 },
                                            onOpenAccounts = { selectedTab = 2 },
                                            onOpenPlanTab = { sub -> statsSubTab = sub + 1; selectedTab = 3 },
                                            onOpenAi = { statsSubTab = 7; selectedTab = 3 },
                                            onOpenBankSync = { showBankSync = true },
                                            pendingSyncCount = pendingSyncCount,
                                            onOpenAppearance = { showAppearance = true },
                                            onLoadDemo = vm::loadDemoPortfolio,
                                            onOpenCreateAccount = { editingAccount = null; showAccountEditor = true },
                                            modifier = contentMod
                                        )
                                        1 -> TransactionsScreen(
                                            data = data,
                                            onAddTransaction = { addTxType = TransactionType.EXPENSE },
                                            onDeleteTransaction = { vm.deleteTransaction(it, data.accounts) },
                                            modifier = contentMod
                                        )
                                        2 -> AccountsScreen(
                                            data = data,
                                            onCreateAccount = { editingAccount = null; showAccountEditor = true },
                                            onEditAccount = { editingAccount = it; showAccountEditor = true },
                                            onArchiveAccount = vm::toggleArchiveAccount,
                                            onDeleteAccount = vm::deleteAccount,
                                            onTransfer = { addTxType = TransactionType.TRANSFER },
                                            modifier = contentMod
                                        )
                                        3 -> StatsAndPlanScreen(
                                            selectedSubTab = statsSubTab,
                                            onSelectSubTab = { statsSubTab = it },
                                            data = data,
                                            report = report,
                                            period = period,
                                            onSelectPeriod = vm::setPeriod,
                                            selectedBudgetMonth = budgetMonth,
                                            onChangeBudgetMonth = vm::setBudgetMonth,
                                            onSaveBudget = vm::saveBudget,
                                            onDeleteBudget = vm::deleteBudget,
                                            onSaveLoan = vm::saveLoan,
                                            onRegisterLoanPayment = vm::registerLoanPayment,
                                            onDeleteLoan = vm::deleteLoan,
                                            onSaveGoal = vm::saveGoal,
                                            onContributeGoal = vm::contributeToGoal,
                                            onDeleteGoal = vm::deleteGoal,
                                            onSaveRecurring = vm::saveRecurring,
                                            onPayRecurring = vm::payRecurring,
                                            onDeleteRecurring = vm::deleteRecurring,
                                            onSaveSubscription = vm::saveSubscription,
                                            onUpdateSubStatus = vm::updateSubscriptionStatus,
                                            onDeleteSubscription = vm::deleteSubscription,
                                            extraDebtMonthly = extraDebt,
                                            onExtraDebtChange = vm::setExtraDebtMonthly,
                                            aiState = aiState,
                                            aiToolStatus = aiToolStatus,
                                            aiConfig = aiConfig,
                                            chatMessages = aiChatMessages,
                                            onAskAdvisor = { q -> vm.sendFinovaAiMessage(q, data, report) },
                                            onConfirmAction = { msgId, actId -> vm.confirmPendingAction(msgId, actId, data) },
                                            onCancelAction = { msgId, actId -> vm.cancelPendingAction(msgId, actId, data.profile.language == "en") },
                                            onOpenAiSettings = { showAiSettings = true },
                                            onOpenReports = { showReports = true },
                                            onOpenCalculator = { showCalculator = true },
                                            modifier = contentMod
                                        )
                                        else -> ProfileScreen(
                                            data = data,
                                            isGuestMode = isGuestMode,
                                            onUpdateProfile = handleUpdateProfile,
                                            onAddCustomCategory = vm::addCustomCategory,
                                            onLoadDemo = vm::loadDemoPortfolio,
                                            onOpenAppearance = { showAppearance = true },
                                            onOpenAiSettings = { showAiSettings = true },
                                            onOpenBankSync = { showBankSync = true },
                                            pendingSyncCount = pendingSyncCount,
                                            onOpenReports = { showReports = true },
                                            onOpenCalculator = { showCalculator = true },
                                            onSignOut = handleSignOut,
                                            modifier = contentMod
                                        )
                                    }

                                    // Modal Sheets
                                    addTxType?.let { initialType ->
                                        AddTransactionDialog(
                                            initialType = initialType,
                                            data = data,
                                            receiptScanResult = receiptScan,
                                            onScanReceipt = { bmp -> vm.scanReceiptImage(bmp, data.profile.language) },
                                            onClearReceiptScan = vm::clearReceiptScan,
                                            onDismiss = { addTxType = null },
                                            onSave = { tx -> vm.addTransaction(tx, data.accounts) }
                                        )
                                    }
                                    if (showAccountEditor) {
                                        AccountEditorSheet(
                                            editing = editingAccount,
                                            defaultCurrency = data.profile.primaryCurrency.ifBlank { "DOP" },
                                            onDismiss = { showAccountEditor = false; editingAccount = null },
                                            onSave = vm::saveAccount
                                        )
                                    }
                                    if (showReports) {
                                        ReportsExportSheet(data, report, onDismiss = { showReports = false })
                                    }
                                    if (showCalculator) {
                                        FinancialCalculatorSheet(data.profile.primaryCurrency.ifBlank { "DOP" }, onDismiss = { showCalculator = false })
                                    }
                                }
                            }
                        }

                        Scaffold(
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets.statusBars,
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.padding(bottom = if (useRail) 0.dp else 88.dp)
                                )
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = innerPadding.calculateTopPadding())
                            ) {
                                if (useRail) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        NavigationRail(
                                            containerColor = FinovaDesign.current.navSurfaceColor
                                        ) {
                                            navItems.forEach { (idx, icon, label) ->
                                                NavigationRailItem(
                                                    selected = selectedTab == idx,
                                                    onClick = { selectedTab = idx },
                                                    icon = { Icon(icon, contentDescription = label) },
                                                    label = { Text(label) },
                                                    colors = NavigationRailItemDefaults.colors(
                                                        selectedIconColor = FinovaDesign.current.accent,
                                                        selectedTextColor = FinovaDesign.current.accent,
                                                        indicatorColor = FinovaDesign.current.accentContainer
                                                    )
                                                )
                                            }
                                        }
                                        mainContent(Modifier.weight(1f).widthIn(max = 900.dp))
                                    }
                                } else {
                                    mainContent(Modifier.fillMaxSize())
                                    FinovaBottomNavBar(
                                        navItems = navItems,
                                        selectedIndex = selectedTab,
                                        onSelect = { selectedTab = it },
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }

                                // Minimalist icon-only glassmorphic global FINOVA AI FAB
                                val onAiTab = selectedTab == 3 && statsSubTab == 7
                                if (readyState != null && !showBankSync && !showFinovaAiOverlay && !onAiTab) {
                                    val interactionSource = remember { MutableInteractionSource() }
                                    val pressed by interactionSource.collectIsPressedAsState()
                                    val scale by animateFloatAsState(
                                        targetValue = if (pressed) 0.92f else 1f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "aiFabScale"
                                    )
                                    val design = FinovaDesign.current
                                    val fabBg = design.accent.copy(alpha = if (design.isDark) 0.88f else 0.92f)
                                    val fabBorder = if (design.isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.45f)
                                    Surface(
                                        onClick = {
                                            if (showFinovaAiOverlay && isAiMinimized) {
                                                isAiMinimized = false
                                            } else {
                                                showFinovaAiOverlay = !showFinovaAiOverlay
                                                isAiMinimized = false
                                            }
                                        },
                                        interactionSource = interactionSource,
                                        shape = CircleShape,
                                        color = fabBg,
                                        contentColor = design.onAccent,
                                        border = BorderStroke(1.dp, fabBorder),
                                        shadowElevation = 6.dp,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(
                                                end = 18.dp,
                                                bottom = if (useRail) 20.dp else 94.dp
                                            )
                                            .size(52.dp)
                                            .scale(scale)
                                            .semantics { contentDescription = "FINOVA AI" }
                                            .testTag("global_finova_ai_fab")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = "FINOVA AI",
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Compact glassmorphic FINOVA AI floating chat window
                        if (showFinovaAiOverlay && readyState != null && !showBankSync) {
                            FinovaAiOverlayScreen(
                                data = readyState.snapshot,
                                report = readyState.report,
                                extraDebtMonthly = extraDebt,
                                onExtraDebtChange = vm::setExtraDebtMonthly,
                                aiState = aiState,
                                aiToolStatus = aiToolStatus,
                                aiConfig = aiConfig,
                                chatMessages = aiChatMessages,
                                isMinimized = isAiMinimized,
                                onToggleMinimize = { isAiMinimized = !isAiMinimized },
                                onSendMessage = { q -> vm.sendFinovaAiMessage(q, readyState.snapshot, readyState.report) },
                                onConfirmAction = { msgId, actId -> vm.confirmPendingAction(msgId, actId, readyState.snapshot) },
                                onCancelAction = { msgId, actId -> vm.cancelPendingAction(msgId, actId, readyState.snapshot.profile.language == "en") },
                                onOpenSettings = { showAiSettings = true },
                                onClearHistory = vm::clearAiConversation,
                                onClose = {
                                    isAiMinimized = false
                                    showFinovaAiOverlay = false
                                },
                                pendingSyncCount = pendingSyncCount
                            )
                        }

                        // FINOVA Bank Sync & Email Sync Mandatory Review Center
                        if (showBankSync && readyState != null) {
                            BankSyncCenterScreen(
                                syncState = bankSyncState,
                                data = readyState.snapshot,
                                onRefreshPermissions = vm::refreshBankSyncPermissions,
                                onUpdateBankConfig = vm::updateBankConfig,
                                onUpdateEmailConfig = vm::updateEmailConfig,
                                onConnectEmailToken = vm::connectEmailOAuthToken,
                                onDisconnectEmail = vm::disconnectEmailProvider,
                                onSyncEmailsNow = vm::syncEmailsNow,
                                onConfirmDetection = { d -> vm.confirmPendingDetection(d, readyState.snapshot) },
                                onEditDetection = vm::editPendingDetection,
                                onRejectDetection = vm::rejectPendingDetection,
                                onTestLocalParser = vm::testLocalBankParser,
                                onClearErrors = vm::clearSyncErrors,
                                onClose = { showBankSync = false }
                            )
                        }

                        if (showAiSettings) {
                            FinovaAiSettingsSheet(
                                config = aiConfig,
                                language = profile?.language ?: "es",
                                onSelectModel = vm::setAiModel,
                                onSelectDailyLimit = vm::setAiDailyLimit,
                                onTestConnection = { vm.testAiConnection(profile?.language ?: "es") },
                                onClearErrors = vm::clearAiErrorLog,
                                onClearHistory = vm::clearAiConversation,
                                onDismiss = { showAiSettings = false }
                            )
                        }
                    }
                }
            }
        }
    }
}
