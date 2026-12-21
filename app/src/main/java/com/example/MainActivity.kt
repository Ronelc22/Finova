package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
    var isPinUnlocked by remember { mutableStateOf(!SecurityUtils.isLockEnabled(context)) }
    val cachedAppearance = remember { AppearancePrefs.load(context) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        FinovaTheme(appearance = cachedAppearance) {
            FinovaAmbientBackdrop {
                CompositionLocalProvider(LocalFinovaStrings provides FinovaStrings(isEnglish = false)) {
                    AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
                }
            }
        }
    } else if (!isPinUnlocked) {
        FinovaTheme(appearance = cachedAppearance) {
            FinovaAmbientBackdrop {
                PinLockScreen(onUnlocked = { isPinUnlocked = true })
            }
        }
    } else {
        key(user.uid) {
            FinovaAuthenticatedApp(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
                initialAppearance = cachedAppearance,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinovaAuthenticatedApp(
    currentUserId: String,
    displayName: String,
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
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                FinovaViewModel(
                    repository = FinovaRepository(db, Firebase.auth),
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
    val advisorChat by vm.advisorChat.collectAsStateWithLifecycle()
    val receiptScan by vm.receiptScanState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(vm) {
        vm.snackbarMessage.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    var selectedTab by remember { mutableStateOf(0) }
    var planSubTab by remember { mutableStateOf(0) }
    var addTxType by remember { mutableStateOf<TransactionType?>(null) }
    var showAccountEditor by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var showReports by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }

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
    if (selectedTab != 0 && !showAppearance) {
        BackHandler { selectedTab = 0 }
    }

    val isEn = profile?.language == "en"
    val strings = remember(isEn) { FinovaStrings(isEnglish = isEn) }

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
                            Triple(0, Icons.Rounded.Dashboard, strings.navDashboard),
                            Triple(1, Icons.Rounded.ReceiptLong, strings.navTransactions),
                            Triple(2, Icons.Rounded.AccountBalanceWallet, strings.navAccounts),
                            Triple(3, Icons.Rounded.CalendarMonth, strings.navPlan),
                            Triple(4, Icons.Rounded.AutoAwesome, strings.navAi)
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
                                            onQuickPayDebt = { planSubTab = 1; selectedTab = 3 },
                                            onOpenTransactions = { selectedTab = 1 },
                                            onOpenPlanTab = { sub -> planSubTab = sub; selectedTab = 3 },
                                            onOpenAi = { selectedTab = 4 },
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
                                        3 -> PlanScreen(
                                            initialTab = planSubTab,
                                            data = data,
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
                                            modifier = contentMod
                                        )
                                        else -> AiAdvisorScreen(
                                            data = data,
                                            report = report,
                                            extraDebtMonthly = extraDebt,
                                            onExtraDebtChange = vm::setExtraDebtMonthly,
                                            aiState = aiState,
                                            chatMessages = advisorChat,
                                            onAskAdvisor = { q -> vm.askAiAdvisor(q, data, report) },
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
                                    if (showSettings) {
                                        SettingsSheet(
                                            data = data,
                                            onUpdateProfile = { updates, msg ->
                                                val mode = updates["themeMode"] as? String
                                                if (mode != null) {
                                                    val next = localAppearance.copy(themeMode = mode)
                                                    localAppearance = next
                                                    AppearancePrefs.save(context, next)
                                                }
                                                vm.updateProfileSetting(updates, msg)
                                            },
                                            onAddCustomCategory = vm::addCustomCategory,
                                            onLoadDemo = vm::loadDemoPortfolio,
                                            onOpenAppearance = { showAppearance = true },
                                            onSignOut = {
                                                signOutFinova(credentialManager, scope, onSignedOut)
                                            },
                                            onDismiss = { showSettings = false }
                                        )
                                    }
                                }
                            }
                        }

                        Scaffold(
                            containerColor = Color.Transparent,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = if (selectedTab == 0) "FINOVA" else navItems[selectedTab].third,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    },
                                    actions = {
                                        IconButton(onClick = { showAppearance = true }, modifier = Modifier.testTag("open_appearance_btn")) {
                                            Icon(
                                                Icons.Rounded.Palette,
                                                contentDescription = strings.t("Apariencia", "Appearance"),
                                                tint = FinovaDesign.current.accent
                                            )
                                        }
                                        IconButton(onClick = { showReports = true }, modifier = Modifier.testTag("open_reports_btn")) {
                                            Icon(Icons.Rounded.Assessment, contentDescription = strings.t("Informes", "Reports"))
                                        }
                                        IconButton(onClick = { showCalculator = true }, modifier = Modifier.testTag("open_calc_btn")) {
                                            Icon(Icons.Rounded.Calculate, contentDescription = strings.t("Calculadora", "Calculator"))
                                        }
                                        IconButton(onClick = { showSettings = true }, modifier = Modifier.testTag("open_settings_btn")) {
                                            Icon(Icons.Rounded.Settings, contentDescription = strings.t("Ajustes", "Settings"))
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = if (FinovaDesign.current.isGlass) Color.Transparent else MaterialTheme.colorScheme.background
                                    )
                                )
                            },
                            floatingActionButton = {
                                if (selectedTab in listOf(0, 1)) {
                                    FloatingActionButton(
                                        onClick = { addTxType = TransactionType.EXPENSE },
                                        containerColor = FinovaDesign.current.accent,
                                        contentColor = FinovaDesign.current.onAccent,
                                        shape = FinovaDesign.current.buttonShape,
                                        modifier = Modifier.testTag("main_fab")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = strings.t("Registrar movimiento", "New transaction"))
                                    }
                                }
                            },
                            bottomBar = {
                                if (!useRail) {
                                    FinovaBottomNavBar(
                                        navItems = navItems,
                                        selectedIndex = selectedTab,
                                        onSelect = { selectedTab = it }
                                    )
                                }
                            }
                        ) { innerPadding ->
                            if (useRail) {
                                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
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
                                mainContent(Modifier.fillMaxSize().padding(innerPadding))
                            }
                        }
                    }
                }
            }
        }
    }
}
