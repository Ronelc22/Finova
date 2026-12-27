package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.ui.components.*
import com.example.ui.theme.*
import java.util.Calendar

@Composable
fun DashboardScreen(
    data: FinovaDataSnapshot,
    report: FinancialHealthReport,
    period: TimePeriod,
    onSelectPeriod: (TimePeriod) -> Unit,
    onToggleHideBalances: () -> Unit,
    onQuickAdd: (TransactionType) -> Unit,
    onQuickPayDebt: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenPlanTab: (Int) -> Unit,
    onOpenAi: () -> Unit,
    onOpenBankSync: () -> Unit = {},
    pendingSyncCount: Int = 0,
    onOpenAppearance: () -> Unit,
    onLoadDemo: () -> Unit,
    onOpenCreateAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    var showExpenseBars by remember { mutableStateOf(false) }

    val greeting = remember(data.profile.language) {
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hr < 12 -> s.t("Buenos días", "Good morning")
            hr < 19 -> s.t("Buenas tardes", "Good afternoon")
            else -> s.t("Buenas noches", "Good evening")
        }
    }
    val userName = data.profile.displayName.trim().substringBefore(" ").ifBlank { "Finova" }
    val activeAccounts = remember(data.accounts) { data.accounts.filter { !it.archived } }
    val activeLoans = remember(data.loans) { data.loans.filter { it.loanStatus() == LoanStatus.ACTIVE } }
    val upcomingBills = remember(data.recurringPayments) {
        data.recurringPayments.filter { it.recurringStatus() != RecurringStatus.PAID }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. SIGNATURE FOREST GREEN HERO CARD (Inspired by Screen 1 of the reference video)
        item {
            FinovaHeroSurface(
                baseColor = design.heroPrimarySurface,
                highlightColor = FinovaEmeraldBrand,
                cornerRadius = 32.dp,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp)
            ) {
                // Greeting & Quick Utility Circles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Text(
                            text = userName.uppercase(),
                            style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 0.8.sp),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = onOpenAppearance,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.minimumInteractiveComponentSize().size(40.dp).testTag("hero_palette_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Palette, contentDescription = s.t("Apariencia", "Appearance"), tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                        Surface(
                            onClick = onToggleHideBalances,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.minimumInteractiveComponentSize().size(40.dp).testTag("toggle_privacy_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (masked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = s.t("Ocultar saldos", "Hide balances"),
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Centered Editorial Hero Focal Stack + White Balance Pill
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = s.t("BALANCE TOTAL", "TOTAL BALANCE"),
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                        color = FinovaSage
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (activeAccounts.isEmpty()) s.t("Empieza creando tu cuenta", "Start by adding an account")
                        else s.t("${activeAccounts.size} cuentas activas · $cur", "${activeAccounts.size} active accounts · $cur"),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.70f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = FinovaWhite,
                        shape = RoundedCornerShape(50.dp),
                        shadowElevation = 6.dp
                    ) {
                        AnimatedContent(
                            targetState = CurrencyHelper.format(report.totalNetWorth, cur, masked),
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "balanceAnim"
                        ) { balText ->
                            MoneyText(
                                text = balText,
                                color = FinovaInk,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Mini Hero Footer Row (Available · Savings · Debts)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroPillStat(
                        label = s.availableCash,
                        value = CurrencyHelper.formatCompact(report.liquidBalance, cur, masked),
                        dotColor = FinovaEmeraldLight,
                        modifier = Modifier.weight(1f)
                    )
                    HeroPillStat(
                        label = s.savings,
                        value = CurrencyHelper.formatCompact(report.totalSavingsGoals, cur, masked),
                        dotColor = FinovaSage,
                        modifier = Modifier.weight(1f)
                    )
                    HeroPillStat(
                        label = s.debts,
                        value = CurrencyHelper.formatCompact(report.totalDebt, cur, masked),
                        dotColor = Color(0xFFFFA585),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Pending bank sync review banner (isolated until confirmed)
        if (pendingSyncCount > 0) {
            item {
                FinovaCard(
                    containerColor = if (design.isDark) colors.infoContainer else FinovaSage,
                    onClick = onOpenBankSync,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("dashboard_pending_sync_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(design.accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = design.onAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.t(
                                    "$pendingSyncCount movimiento(s) bancario(s) por confirmar",
                                    "$pendingSyncCount bank movement(s) to review"
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = s.t(
                                    "No afectan tus saldos hasta que apruebes.",
                                    "Isolated from balances until confirmed."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = s.t("Revisar", "Review"),
                            style = MaterialTheme.typography.labelLarge,
                            color = design.accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Empty-state onboarding card when brand new
        if (data.accounts.isEmpty() && data.transactions.isEmpty()) {
            item {
                EmptyFinovaState(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = s.t("Bienvenido a Finova", "Welcome to Finova"),
                    subtitle = s.t(
                        "Crea tu primera cuenta o carga un portafolio de ejemplo en DOP para explorar gráficos, presupuestos, préstamos y el asesor IA.",
                        "Create your first account or load a realistic sample portfolio in DOP to explore charts, budgets, loans, and AI insights."
                    ),
                    primaryLabel = s.t("Crear mi primera cuenta", "Create my first account"),
                    onPrimary = onOpenCreateAccount,
                    secondaryLabel = s.loadDemo,
                    onSecondary = onLoadDemo
                )
            }
        }

        // 2. SIGNATURE COMPACT PEEK STRIP (Upcoming bill or latest movement)
        val spotlightBill = upcomingBills.firstOrNull()
        val spotlightTx = data.transactions.firstOrNull()
        if (spotlightBill != null || spotlightTx != null) {
            item {
                Surface(
                    onClick = { if (spotlightBill != null) onOpenPlanTab(3) else onOpenTransactions() },
                    shape = RoundedCornerShape(50.dp),
                    color = design.cardSurfaceColor,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    shadowElevation = if (design.isMinimal) 0.dp else 4.dp,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 58.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    if (spotlightBill != null) colors.negativeContainer else colors.positiveContainer,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (spotlightBill != null) Icons.Rounded.EventRepeat else Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = if (spotlightBill != null) colors.negative else colors.positive,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spotlightBill?.name ?: spotlightTx?.description.orEmpty().ifBlank { spotlightTx?.category.orEmpty() },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (spotlightBill != null) {
                                    "${s.t("Próximo pago", "Upcoming")} · ${DateUtils.formatDayMonth(spotlightBill.dueDateMillis, data.profile.language)}"
                                } else {
                                    "${spotlightTx?.category.orEmpty()} · ${DateUtils.formatDayMonth(spotlightTx?.dateMillis ?: 0L, data.profile.language)}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        MoneyText(
                            text = if (spotlightBill != null) CurrencyHelper.formatCompact(spotlightBill.amount, spotlightBill.currency, masked)
                            else CurrencyHelper.formatCompact(spotlightTx?.amount ?: 0.0, spotlightTx?.currency ?: cur, masked),
                            fontSize = 14.sp
                        )
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(if (design.isDark) FinovaCream else FinovaInk, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = s.t("Ver", "View"),
                                tint = if (design.isDark) FinovaInk else FinovaWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // 3. DUAL SIGNATURE ACTION PILLS (Black primary + Crisp white secondary)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FinovaPrimaryButton(
                    text = s.t("Registrar", "Add move"),
                    icon = Icons.Rounded.Add,
                    useInkStyle = true,
                    onClick = { onQuickAdd(TransactionType.EXPENSE) },
                    modifier = Modifier.weight(1f).testTag("quick_expense_btn")
                )
                Surface(
                    onClick = { onQuickAdd(TransactionType.INCOME) },
                    shape = RoundedCornerShape(50.dp),
                    color = if (design.isDark) DarkSurfaceVariant else FinovaWhite,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    shadowElevation = if (design.isMinimal) 0.dp else 3.dp,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 50.dp).testTag("quick_income_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, tint = colors.positive, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.quickIncome, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    }
                }
            }
        }

        // Quick Transfer / Pay Debt micro-row
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    onClick = { onQuickAdd(TransactionType.TRANSFER) },
                    shape = RoundedCornerShape(50.dp),
                    color = design.cardSubtleSurface,
                    border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("quick_transfer_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.quickTransfer, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    }
                }
                Surface(
                    onClick = onQuickPayDebt,
                    shape = RoundedCornerShape(50.dp),
                    color = design.cardSubtleSurface,
                    border = BorderStroke(1.dp, colors.cardBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("quick_debt_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = colors.negative, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.quickPayDebt, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    }
                }
            }
        }

        // 4. INDEPENDENT BENTO CARDS: INCOME (Green) & EXPENSES (Terracotta)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorialMetricCard(
                    title = s.income,
                    periodLabel = if (s.isEnglish) period.labelEn else period.labelEs,
                    amount = CurrencyHelper.formatCompact(report.periodIncome, cur, masked),
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    badgeColor = colors.positive,
                    cardBg = if (design.isDark) colors.positiveContainer else FinovaSage,
                    valueBg = if (design.isDark) DarkSurfaceHigh else FinovaWhite,
                    onClick = onOpenTransactions,
                    modifier = Modifier.weight(1f)
                )
                EditorialMetricCard(
                    title = s.expenses,
                    periodLabel = if (s.isEnglish) period.labelEn else period.labelEs,
                    amount = CurrencyHelper.formatCompact(report.periodExpenses, cur, masked),
                    icon = Icons.AutoMirrored.Rounded.TrendingDown,
                    badgeColor = colors.negative,
                    cardBg = if (design.isDark) colors.negativeContainer else FinovaTerracottaWash,
                    valueBg = if (design.isDark) DarkSurfaceHigh else FinovaWhite,
                    onClick = onOpenTransactions,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. SIGNATURE TERRACOTTA PERFORMANCE CARD (Inspired directly by Screen 2 of the reference video!)
        item {
            FinovaHeroSurface(
                baseColor = design.heroSecondarySurface,
                highlightColor = FinovaWarmOrange,
                cornerRadius = 30.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = s.t("RENDIMIENTO", "PERFORMANCE"),
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                        color = Color.White
                    )
                    // Toggle Income vs Expense bars pill
                    Surface(
                        onClick = { showExpenseBars = !showExpenseBars },
                        shape = RoundedCornerShape(50.dp),
                        color = FinovaWhite,
                        modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (showExpenseBars) s.expenses else s.income,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = FinovaInk
                            )
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = FinovaInk, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // Period selector pills inside terracotta card
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimePeriod.entries.forEach { p ->
                        val active = p == period
                        Surface(
                            onClick = { onSelectPeriod(p) },
                            shape = RoundedCornerShape(50.dp),
                            color = if (active) FinovaWhite else Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                        ) {
                            Text(
                                text = if (s.isEnglish) p.labelEn else p.labelEs,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) FinovaTerracottaDeep else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Split White Metric Pills (matching Screen 2's dual rounded white badges!)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SplitWhitePill(
                        label = s.t("Flujo", "Flow"),
                        value = CurrencyHelper.formatCompact(report.availableCashflow, cur, masked),
                        modifier = Modifier.weight(1f)
                    )
                    SplitWhitePill(
                        label = s.t("Ahorro", "Saved"),
                        value = "${String.format("%.0f%%", report.savingsRatePercent)}",
                        modifier = Modifier.weight(0.85f)
                    )
                }
                Spacer(Modifier.height(16.dp))
                InteractivePerformanceBarChart(
                    series = report.monthlyCashflowSeries,
                    currency = cur,
                    hideBalances = masked,
                    showExpenses = showExpenseBars
                )
            }
        }

        // 6. ACCOUNTS HORIZONTAL SHOWCASE
        if (activeAccounts.isNotEmpty()) {
            item {
                SectionHeader(s.t("Cuentas disponibles", "Available accounts"), s.t("Ver todas", "See all"), onAction = onOpenAccounts)
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    activeAccounts.forEachIndexed { idx, acc ->
                        val isDarkTile = idx % 3 == 0
                        val isWarmTile = idx % 3 == 2
                        val bg = when {
                            isDarkTile -> design.heroPrimarySurface
                            isWarmTile -> FinovaTerracotta
                            design.isDark -> DarkSurfaceVariant
                            else -> FinovaWhite
                        }
                        val fg = if (isDarkTile || isWarmTile) Color.White else MaterialTheme.colorScheme.onSurface
                        Surface(
                            onClick = onOpenAccounts,
                            shape = RoundedCornerShape(24.dp),
                            color = bg,
                            border = if (!isDarkTile && !isWarmTile) BorderStroke(1.dp, colors.cardBorder) else null,
                            shadowElevation = if (design.isMinimal) 0.dp else 4.dp,
                            modifier = Modifier.width(172.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(
                                                if (isDarkTile || isWarmTile) Color.White.copy(alpha = 0.2f) else colors.positiveContainer,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            resolveAccountIcon(acc.iconName),
                                            contentDescription = null,
                                            tint = if (isDarkTile || isWarmTile) Color.White else colors.positive,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        acc.currency,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = fg.copy(alpha = 0.72f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    acc.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = fg.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                FinovaValuePill(
                                    text = CurrencyHelper.formatCompact(acc.currentBalance, acc.currency, masked),
                                    backgroundColor = if (isDarkTile || isWarmTile) FinovaWhite else if (design.isDark) DarkSurfaceHigh else FinovaCream,
                                    textColor = if (isDarkTile || isWarmTile) FinovaInk else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 13.sp,
                                    horizontalPadding = 12.dp,
                                    verticalPadding = 5.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. PERFORATED TICKET SUMMARY CARD (Savings Goals / Debt Payoff spotlight — Screen 3!)
        item {
            val topGoal = data.goals.firstOrNull()
            if (topGoal != null) {
                FinovaTicketCard(
                    eyebrow = topGoal.name,
                    subtitle = "${(topGoal.progress * 100).toInt()}% · ${s.t("Meta de ahorro", "Savings goal")}",
                    amountText = CurrencyHelper.formatCompact(report.totalSavingsGoals, cur, masked),
                    ctaLabel = s.t("Ver metas y presupuestos", "View goals & budgets"),
                    ctaIcon = Icons.Rounded.Savings,
                    onCtaClick = { onOpenPlanTab(2) },
                    baseColor = design.heroPrimarySurface,
                    notchColor = MaterialTheme.colorScheme.background
                )
            } else {
                FinovaTicketCard(
                    eyebrow = s.t("Inteligencia Financiera", "Financial Intelligence"),
                    subtitle = s.t("Análisis basado en tus datos reales", "Insights grounded in real data"),
                    amountText = "${String.format("%.0f%%", report.savingsRatePercent)}",
                    ctaLabel = s.t("Abrir asesor inteligente", "Open smart advisor"),
                    ctaIcon = Icons.Rounded.AutoAwesome,
                    onCtaClick = onOpenAi,
                    baseColor = design.heroPrimarySurface,
                    notchColor = MaterialTheme.colorScheme.background
                )
            }
        }

        // 8. LOANS SUMMARY BANNER (if user has active loans)
        if (activeLoans.isNotEmpty()) {
            item {
                FinovaCard(
                    containerColor = if (design.isDark) colors.negativeContainer else FinovaTerracottaWash,
                    onClick = { onOpenPlanTab(1) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(44.dp).background(colors.negative, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                s.t("${activeLoans.size} préstamo(s) activo(s)", "${activeLoans.size} active loan(s)"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                s.t("Deuda/Ingreso: ${String.format("%.0f%%", report.debtToIncomePercent)} · Ver Avalancha",
                                    "Debt/Income: ${String.format("%.0f%%", report.debtToIncomePercent)} · View Avalanche"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FinovaValuePill(
                            text = CurrencyHelper.formatCompact(report.totalDebt, cur, masked),
                            textColor = colors.negative,
                            backgroundColor = if (design.isDark) DarkSurfaceHigh else FinovaWhite,
                            fontSize = 13.sp,
                            horizontalPadding = 12.dp,
                            verticalPadding = 6.dp
                        )
                    }
                }
            }
        }

        // 9. SMART ALERTS BANNER
        if (report.budgetAlerts.isNotEmpty() || report.overduePaymentsCount > 0) {
            item {
                FinovaCard(
                    containerColor = colors.warningContainer,
                    onClick = { onOpenPlanTab(if (report.overduePaymentsCount > 0) 3 else 0) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = colors.terracotta)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.t("Alertas del mes", "Monthly alerts"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val notes = mutableListOf<String>()
                            if (report.overduePaymentsCount > 0) notes.add(s.t("${report.overduePaymentsCount} pago(s) vencido(s)", "${report.overduePaymentsCount} overdue"))
                            report.budgetAlerts.firstOrNull()?.let {
                                val catName = if (it.category == DefaultCategories.GENERAL_BUDGET) "General" else it.category
                                notes.add("$catName: ${it.percentage}%")
                            }
                            Text(notes.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 10. RECENT ACTIVITY (Editorial 2-column grid matching Screen 1 "LAST ACTIVITY"!)
        if (data.transactions.isNotEmpty()) {
            item {
                SectionHeader(s.t("Actividad reciente", "Last activity"), s.t("Ver todo", "See all"), onAction = onOpenTransactions)
            }
            val recent = data.transactions.take(4)
            items(recent.chunked(2)) { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { tx ->
                        val isInc = tx.transactionType() == TransactionType.INCOME
                        val badgeColor = when (tx.transactionType()) {
                            TransactionType.INCOME -> colors.positive
                            TransactionType.EXPENSE -> colors.negative
                            TransactionType.TRANSFER -> colors.info
                        }
                        val accName = data.accounts.firstOrNull { it.id == tx.accountId }?.name ?: "Cuenta"
                        FinovaCard(
                            onClick = onOpenTransactions,
                            contentPadding = PaddingValues(14.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(34.dp).background(badgeColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (tx.transactionType() == TransactionType.TRANSFER) Icons.Rounded.SwapHoriz
                                        else resolveCategoryIcon(tx.category),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Text(
                                    text = DateUtils.formatDayMonth(tx.dateMillis, data.profile.language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = tx.description.ifBlank { tx.category },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = accName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(10.dp))
                            FinovaValuePill(
                                text = "${if (isInc) "+" else "-"}${CurrencyHelper.formatCompact(tx.amount, tx.currency, masked)}",
                                backgroundColor = if (design.isDark) DarkSurfaceHigh else FinovaCream,
                                textColor = badgeColor,
                                fontSize = 12.sp,
                                horizontalPadding = 12.dp,
                                verticalPadding = 5.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroPillStat(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = Color.White.copy(alpha = 0.13f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(7.dp).background(dotColor, CircleShape))
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
            }
            Spacer(Modifier.height(3.dp))
            MoneyText(text = value, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SplitWhitePill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50.dp),
        color = FinovaWhite
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = FinovaInkMuted, maxLines = 1)
            MoneyText(text = value, color = FinovaInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EditorialMetricCard(
    title: String,
    periodLabel: String,
    amount: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    badgeColor: Color,
    cardBg: Color,
    valueBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FinovaCard(
        modifier = modifier,
        containerColor = cardBg,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(34.dp).background(badgeColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(periodLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Spacer(Modifier.height(8.dp))
        FinovaValuePill(
            text = amount,
            textColor = badgeColor,
            backgroundColor = valueBg,
            fontSize = 15.sp,
            horizontalPadding = 12.dp,
            verticalPadding = 6.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
