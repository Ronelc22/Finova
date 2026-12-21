package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.*
import com.example.ui.components.*
import com.example.ui.theme.FinovaColors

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
    onOpenPlanTab: (Int) -> Unit,
    onOpenAi: () -> Unit,
    onLoadDemo: () -> Unit,
    onOpenCreateAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. HERO NET WORTH CARD
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, colors.cardBorder, RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.finova_card_glow_1797783854550),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xEE080D11),
                                    Color(0xCC0A1116),
                                    Color(0x99081014)
                                )
                            )
                        )
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = s.netWorth,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = if (data.accounts.isEmpty()) s.t("Comienza registrando tus cuentas", "Start by adding an account")
                                else s.t("${data.accounts.count { !it.archived }} cuentas activas · $cur", "${data.accounts.count { !it.archived }} active accounts · $cur"),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        IconButton(
                            onClick = onToggleHideBalances,
                            modifier = Modifier.testTag("toggle_privacy_button")
                        ) {
                            Icon(
                                if (masked) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = s.t("Ocultar saldos", "Hide balances"),
                                tint = Color.White
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    MoneyText(
                        text = CurrencyHelper.format(report.totalNetWorth, cur, masked),
                        color = Color.White,
                        fontSize = 31.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMiniStat(
                            label = s.availableCash,
                            value = CurrencyHelper.formatCompact(report.liquidBalance, cur, masked),
                            accent = Color(0xFF34D399),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniStat(
                            label = s.debts,
                            value = CurrencyHelper.formatCompact(report.totalDebt, cur, masked),
                            accent = Color(0xFFF87171),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniStat(
                            label = s.savings,
                            value = CurrencyHelper.formatCompact(report.totalSavingsGoals, cur, masked),
                            accent = Color(0xFF60A5FA),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Empty-state onboarding card when user has no data yet
        if (data.accounts.isEmpty() && data.transactions.isEmpty()) {
            item {
                EmptyFinovaState(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = s.t("Bienvenido a Finova", "Welcome to Finova"),
                    subtitle = s.t(
                        "Crea tu primera cuenta bancaria o efectivo, o carga un portafolio de ejemplo realista en Pesos Dominicanos (DOP) para probar gráficos, presupuestos, préstamos y el asesor IA.",
                        "Create your first account, or load a realistic sample portfolio in DOP to explore charts, budgets, loans, and the AI advisor."
                    ),
                    primaryLabel = s.t("Crear mi primera cuenta", "Create my first account"),
                    onPrimary = onOpenCreateAccount,
                    secondaryLabel = s.loadDemo,
                    onSecondary = onLoadDemo
                )
            }
        }

        // 2. QUICK ACTIONS
        item {
            FinovaCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QuickActionButton(
                        icon = Icons.Rounded.ArrowDownward,
                        label = s.quickIncome,
                        tint = colors.positive,
                        container = colors.positiveContainer,
                        onClick = { onQuickAdd(TransactionType.INCOME) },
                        modifier = Modifier.weight(1f).testTag("quick_income_btn")
                    )
                    QuickActionButton(
                        icon = Icons.Rounded.ArrowUpward,
                        label = s.quickExpense,
                        tint = colors.negative,
                        container = colors.negativeContainer,
                        onClick = { onQuickAdd(TransactionType.EXPENSE) },
                        modifier = Modifier.weight(1f).testTag("quick_expense_btn")
                    )
                    QuickActionButton(
                        icon = Icons.Rounded.SwapHoriz,
                        label = s.quickTransfer,
                        tint = colors.info,
                        container = colors.infoContainer,
                        onClick = { onQuickAdd(TransactionType.TRANSFER) },
                        modifier = Modifier.weight(1f).testTag("quick_transfer_btn")
                    )
                    QuickActionButton(
                        icon = Icons.Rounded.AccountBalance,
                        label = s.quickPayDebt,
                        tint = colors.warning,
                        container = colors.warningContainer,
                        onClick = onQuickPayDebt,
                        modifier = Modifier.weight(1f).testTag("quick_debt_btn")
                    )
                }
            }
        }

        // 3. PERIOD SWITCHER
        item {
            ScrollablePillTabs(
                tabs = TimePeriod.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                selectedIndex = TimePeriod.entries.indexOf(period),
                onSelect = { onSelectPeriod(TimePeriod.entries[it]) }
            )
        }

        // 4. KPI METRIC CARDS
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiCard(
                    label = s.income,
                    amount = CurrencyHelper.formatCompact(report.periodIncome, cur, masked),
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    tint = colors.positive,
                    container = colors.positiveContainer,
                    sub = if (s.isEnglish) period.labelEn else period.labelEs,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = s.expenses,
                    amount = CurrencyHelper.formatCompact(report.periodExpenses, cur, masked),
                    icon = Icons.AutoMirrored.Rounded.TrendingDown,
                    tint = colors.negative,
                    container = colors.negativeContainer,
                    sub = if (s.isEnglish) period.labelEn else period.labelEs,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiCard(
                    label = s.t("Flujo neto", "Net cashflow"),
                    amount = CurrencyHelper.formatCompact(report.availableCashflow, cur, masked),
                    icon = Icons.Rounded.Savings,
                    tint = if (report.availableCashflow >= 0) colors.positive else colors.negative,
                    container = if (report.availableCashflow >= 0) colors.positiveContainer else colors.negativeContainer,
                    sub = "${s.t("Ahorro", "Savings")}: ${String.format("%.0f%%", report.savingsRatePercent)}",
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = s.t("Suscripciones", "Subscriptions"),
                    amount = CurrencyHelper.formatCompact(report.monthlySubscriptionEquivalent, cur, masked),
                    icon = Icons.Rounded.Subscriptions,
                    tint = colors.info,
                    container = colors.infoContainer,
                    sub = "${data.subscriptions.count { it.subStatus() == SubscriptionStatus.ACTIVE }} ${s.t("activas/mes", "active/mo")}",
                    onClick = { onOpenPlanTab(4) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. SMART ALERTS BANNER
        if (report.budgetAlerts.isNotEmpty() || report.overduePaymentsCount > 0 || report.upcomingPaymentsCount > 0) {
            item {
                FinovaCard(
                    containerColor = if (report.overduePaymentsCount > 0 || report.budgetAlerts.any { it.thresholdReached >= 90 })
                        colors.negativeContainer.copy(alpha = 0.7f) else colors.warningContainer.copy(alpha = 0.7f),
                    onClick = {
                        if (report.overduePaymentsCount > 0) onOpenPlanTab(3) else onOpenPlanTab(0)
                    }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (report.overduePaymentsCount > 0) colors.negative else colors.warning
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.t("Alertas Inteligentes", "Smart Alerts"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val notes = mutableListOf<String>()
                            if (report.overduePaymentsCount > 0) notes.add(s.t("${report.overduePaymentsCount} pago(s) vencido(s)", "${report.overduePaymentsCount} overdue bill(s)"))
                            if (report.upcomingPaymentsCount > 0) notes.add(s.t("${report.upcomingPaymentsCount} próximo(s) en 7 días", "${report.upcomingPaymentsCount} due in 7 days"))
                            report.budgetAlerts.firstOrNull()?.let {
                                val catName = if (it.category == DefaultCategories.GENERAL_BUDGET) s.t("Presupuesto general", "General budget") else it.category
                                notes.add("$catName: ${it.percentage}%")
                            }
                            Text(
                                text = notes.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 6. CHART: INCOME VS EXPENSES
        item {
            FinovaCard {
                Text(s.incomeVsExpenses, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                IncomeExpenseBarChart(
                    series = report.monthlyCashflowSeries,
                    currency = cur,
                    hideBalances = masked
                )
            }
        }

        // 7. CHART: EXPENSES BY CATEGORY
        item {
            FinovaCard {
                Text(s.expensesByCategory, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                CategoryDonutChart(
                    categories = report.topExpenseCategories,
                    currency = cur,
                    hideBalances = masked,
                    centerLabel = s.expenses
                )
            }
        }

        // 8. CHART: NET WORTH EVOLUTION
        item {
            FinovaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.balanceEvolution, style = MaterialTheme.typography.titleMedium)
                    StatusBadge(
                        text = s.t("6 meses", "6 months"),
                        textColor = colors.positive,
                        containerColor = colors.positiveContainer
                    )
                }
                Spacer(Modifier.height(12.dp))
                TrendLineChart(
                    points = report.netWorthEvolution,
                    lineColor = colors.positive
                )
            }
        }

        // 9. DEBT ALLOCATION & SAVINGS EVOLUTION
        item {
            FinovaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    DebtAllocationRing(
                        percentage = report.debtToIncomePercent,
                        label = s.t("Deuda/Ingreso", "Debt/Income")
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.savingsEvolution, style = MaterialTheme.typography.titleSmall)
                        TrendLineChart(
                            points = report.savingsEvolution,
                            lineColor = colors.info
                        )
                    }
                }
            }
        }

        // 10. AI FINANCIAL INSIGHT TEASER
        item {
            FinovaCard(
                onClick = onOpenAi,
                containerColor = colors.infoContainer.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier.size(44.dp).background(colors.info, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.t("Inteligencia Financiera", "Financial Intelligence"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val tip = when {
                            report.highestInterestLoan != null ->
                                s.t(
                                    "Tu deuda con mayor interés es ${report.highestInterestLoan.name} (${report.highestInterestLoan.annualInterestRate}%). Simula el método Avalancha.",
                                    "Highest APR loan: ${report.highestInterestLoan.name} (${report.highestInterestLoan.annualInterestRate}%). Simulate Avalanche payoff."
                                )
                            report.savingsRatePercent < 15 && report.periodIncome > 0 ->
                                s.t("Tu tasa de ahorro es ${String.format("%.1f%%", report.savingsRatePercent)}. Revisa oportunidades para llegar al 20%.", "Savings rate is ${String.format("%.1f%%", report.savingsRatePercent)}. Explore tips to reach 20%.")
                            else ->
                                s.t("Consulta recomendaciones personalizadas basadas en tus cálculos reales.", "Get tailored recommendations backed by your real numbers.")
                        }
                        Text(tip, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = colors.info)
                }
            }
        }

        // 11. UPCOMING PAYMENTS PREVIEW
        val upcomingBills = data.recurringPayments.filter { it.recurringStatus() != RecurringStatus.PAID }.take(3)
        if (upcomingBills.isNotEmpty()) {
            item {
                SectionHeader(s.upcomingPayments, s.t("Ver todo", "See all"), onAction = { onOpenPlanTab(3) })
            }
            items(upcomingBills, key = { "dash_rec_${it.id}" }) { bill ->
                val overdue = bill.recurringStatus() == RecurringStatus.OVERDUE || bill.dueDateMillis < System.currentTimeMillis()
                FinovaCard(contentPadding = PaddingValues(14.dp), onClick = { onOpenPlanTab(3) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(40.dp).background(
                                if (overdue) colors.negativeContainer else colors.warningContainer,
                                CircleShape
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                resolveCategoryIcon(bill.category),
                                contentDescription = null,
                                tint = if (overdue) colors.negative else colors.warning,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bill.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${DateUtils.formatDayMonth(bill.dueDateMillis, data.profile.language)} · ${if (overdue) s.t("Vencido", "Overdue") else s.t("Pendiente", "Pending")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (overdue) colors.negative else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MoneyText(CurrencyHelper.format(bill.amount, bill.currency, masked), fontSize = 14.sp)
                    }
                }
            }
        }

        // 12. RECENT TRANSACTIONS
        if (data.transactions.isNotEmpty()) {
            item {
                SectionHeader(s.t("Últimos movimientos", "Recent activity"), s.t("Ver todo", "See all"), onAction = onOpenTransactions)
            }
            items(data.transactions.take(5), key = { "dash_tx_${it.id}" }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    accountName = data.accounts.firstOrNull { it.id == tx.accountId }?.name ?: "Cuenta",
                    masked = masked,
                    lang = data.profile.language
                )
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun HeroMiniStat(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0x551E293B),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x33FFFFFF))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1), maxLines = 1)
            Spacer(Modifier.height(2.dp))
            MoneyText(text = value, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    amount: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    container: Color,
    sub: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    FinovaCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Box(
                modifier = Modifier.size(30.dp).background(container, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        MoneyText(text = amount, color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp)
        Spacer(Modifier.height(2.dp))
        Text(sub, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}
