package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.AiAdvisorState

@Composable
fun StatsAndPlanScreen(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    data: FinovaDataSnapshot,
    report: FinancialHealthReport,
    period: TimePeriod,
    onSelectPeriod: (TimePeriod) -> Unit,
    selectedBudgetMonth: String,
    onChangeBudgetMonth: (String) -> Unit,
    onSaveBudget: (BudgetItem, String?) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onSaveLoan: (LoanItem) -> Unit,
    onRegisterLoanPayment: (LoanItem, FinancialAccount, Double, Boolean, String?) -> Unit,
    onDeleteLoan: (String) -> Unit,
    onSaveGoal: (SavingsGoal) -> Unit,
    onContributeGoal: (SavingsGoal, FinancialAccount?, Double) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onSaveRecurring: (RecurringPayment) -> Unit,
    onPayRecurring: (RecurringPayment, FinancialAccount) -> Unit,
    onDeleteRecurring: (String) -> Unit,
    onSaveSubscription: (SubscriptionItem) -> Unit,
    onUpdateSubStatus: (String, SubscriptionStatus) -> Unit,
    onDeleteSubscription: (String) -> Unit,
    extraDebtMonthly: Double,
    onExtraDebtChange: (Double) -> Unit,
    aiState: AiAdvisorState,
    aiToolStatus: String?,
    aiConfig: AiConfigState,
    chatMessages: List<AiChatUiMessage>,
    onAskAdvisor: (String) -> Unit,
    onConfirmAction: (String, String) -> Unit,
    onCancelAction: (String, String) -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenCalculator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    val tabs = listOf(
        s.t("Resumen", "Overview"),
        s.t("Presupuestos", "Budgets"),
        s.t("Deudas", "Loans"),
        s.t("Metas", "Goals"),
        s.t("Recurrentes", "Bills"),
        s.t("Suscripciones", "Subs"),
        s.t("Calendario", "Calendar"),
        s.t("IA", "AI")
    )

    Column(modifier = modifier.fillMaxSize()) {
        // Editorial header row with quick Reports & Calculator circles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.navStats,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = s.t(
                        "Gráficos, presupuestos, metas e IA",
                        "Charts, budgets, goals & AI"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onOpenCalculator,
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                        .testTag("stats_calc_btn")
                ) {
                    Icon(
                        Icons.Rounded.Calculate,
                        contentDescription = s.t("Calculadora financiera", "Financial calculator"),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onOpenReports,
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                        .testTag("stats_reports_btn")
                ) {
                    Icon(
                        Icons.Rounded.Assessment,
                        contentDescription = s.t("Informes", "Reports"),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        ScrollablePillTabs(
            tabs = tabs,
            selectedIndex = selectedSubTab.coerceIn(0, tabs.lastIndex),
            onSelect = onSelectSubTab,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        when (selectedSubTab) {
            0 -> AnalyticsOverviewTab(
                data = data,
                report = report,
                period = period,
                onSelectPeriod = onSelectPeriod,
                onOpenSubTab = onSelectSubTab
            )
            in 1..6 -> PlanScreen(
                initialTab = selectedSubTab - 1,
                data = data,
                selectedBudgetMonth = selectedBudgetMonth,
                onChangeBudgetMonth = onChangeBudgetMonth,
                onSaveBudget = onSaveBudget,
                onDeleteBudget = onDeleteBudget,
                onSaveLoan = onSaveLoan,
                onRegisterLoanPayment = onRegisterLoanPayment,
                onDeleteLoan = onDeleteLoan,
                onSaveGoal = onSaveGoal,
                onContributeGoal = onContributeGoal,
                onDeleteGoal = onDeleteGoal,
                onSaveRecurring = onSaveRecurring,
                onPayRecurring = onPayRecurring,
                onDeleteRecurring = onDeleteRecurring,
                onSaveSubscription = onSaveSubscription,
                onUpdateSubStatus = onUpdateSubStatus,
                onDeleteSubscription = onDeleteSubscription,
                hideTopTabs = true
            )
            else -> AiAdvisorScreen(
                data = data,
                report = report,
                extraDebtMonthly = extraDebtMonthly,
                onExtraDebtChange = onExtraDebtChange,
                aiState = aiState,
                aiToolStatus = aiToolStatus,
                aiConfig = aiConfig,
                chatMessages = chatMessages,
                onAskAdvisor = onAskAdvisor,
                onConfirmAction = onConfirmAction,
                onCancelAction = onCancelAction,
                onOpenSettings = onOpenAiSettings
            )
        }
    }
}

@Composable
private fun AnalyticsOverviewTab(
    data: FinovaDataSnapshot,
    report: FinancialHealthReport,
    period: TimePeriod,
    onSelectPeriod: (TimePeriod) -> Unit,
    onOpenSubTab: (Int) -> Unit
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    var showExpenses by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Period Selector Pills
        item {
            ScrollablePillTabs(
                tabs = TimePeriod.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                selectedIndex = TimePeriod.entries.indexOf(period).coerceAtLeast(0),
                onSelect = { onSelectPeriod(TimePeriod.entries[it]) }
            )
        }

        // Signature Terracotta Performance Card (mirrors Video Screen 2)
        item {
            FinovaHeroSurface(
                baseColor = design.heroSecondarySurface,
                highlightColor = colors.warmOrange,
                cornerRadius = 28.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = s.t("RENDIMIENTO", "PERFORMANCE"),
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp),
                            color = Color.White
                        )
                        Text(
                            text = if (showExpenses) s.t("Gastos por período", "Expenses by period")
                            else s.t("Ingresos por período", "Income by period"),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    Surface(
                        onClick = { showExpenses = !showExpenses },
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("stats_toggle_perf_metric")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (showExpenses) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (showExpenses) s.t("Gastos", "Expenses") else s.t("Ingresos", "Income"),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                InteractivePerformanceBarChart(
                    series = report.monthlyCashflowSeries,
                    currency = cur,
                    hideBalances = masked,
                    showExpenses = showExpenses
                )
            }
        }

        // KPI Row: Savings Rate & Available Cashflow
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (design.isDark) colors.positiveContainer else FinovaSage,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = s.t("Tasa de ahorro", "Savings rate"),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (design.isDark) Color.White.copy(alpha = 0.85f) else FinovaForest
                        )
                        Text(
                            text = "${report.savingsRatePercent.toInt()}%",
                            style = MoneyTextStyle.copy(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold),
                            color = if (design.isDark) colors.positive else FinovaForest
                        )
                        Text(
                            text = s.t(
                                "Meta sugerida: 20%",
                                "Suggested: 20%"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (design.isDark) Color.White.copy(alpha = 0.65f) else FinovaForest.copy(alpha = 0.72f)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (design.isDark) colors.negativeContainer else FinovaTerracottaWash,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = s.t("Suscripciones", "Subscriptions"),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (design.isDark) Color.White.copy(alpha = 0.85f) else FinovaTerracottaDeep
                        )
                        MoneyText(
                            text = CurrencyHelper.formatCompact(report.monthlySubscriptionEquivalent, cur, masked),
                            fontSize = 22.sp,
                            color = if (design.isDark) colors.negative else FinovaTerracotta
                        )
                        Text(
                            text = s.t(
                                "${CurrencyHelper.formatCompact(report.annualSubscriptionProjection, cur, masked)}/año",
                                "${CurrencyHelper.formatCompact(report.annualSubscriptionProjection, cur, masked)}/yr"
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (design.isDark) Color.White.copy(alpha = 0.65f) else FinovaTerracottaDeep.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }

        // Income vs Expense Comparison
        item {
            FinovaCard {
                SectionHeader(title = s.t("Ingresos vs Gastos", "Income vs Expenses"))
                Spacer(Modifier.height(10.dp))
                IncomeExpenseBarChart(
                    series = report.monthlyCashflowSeries,
                    currency = cur,
                    hideBalances = masked
                )
            }
        }

        // Category Distribution Donut
        item {
            FinovaCard {
                SectionHeader(
                    title = s.t("Gastos por categoría", "Expenses by category"),
                    actionLabel = s.t("Presupuestos", "Budgets"),
                    onAction = { onOpenSubTab(1) }
                )
                Spacer(Modifier.height(10.dp))
                CategoryDonutChart(
                    categories = report.topExpenseCategories,
                    currency = cur,
                    hideBalances = masked,
                    centerLabel = s.expenses
                )
            }
        }

        // Net Worth Evolution
        item {
            FinovaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(
                        title = s.t("Evolución del patrimonio", "Net worth trend"),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = colors.positive,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                TrendLineChart(
                    points = report.netWorthEvolution,
                    lineColor = if (design.isDark) colors.positive else FinovaForest
                )
            }
        }

        // Savings Evolution
        item {
            FinovaCard {
                SectionHeader(
                    title = s.t("Evolución del ahorro", "Savings growth"),
                    actionLabel = s.t("Metas", "Goals"),
                    onAction = { onOpenSubTab(3) }
                )
                Spacer(Modifier.height(10.dp))
                TrendLineChart(
                    points = report.savingsEvolution,
                    lineColor = colors.info
                )
            }
        }

        // Debt Allocation Rings
        item {
            FinovaCard {
                SectionHeader(
                    title = s.t("Salud y endeudamiento", "Health & debt load"),
                    actionLabel = s.t("Deudas", "Loans"),
                    onAction = { onOpenSubTab(2) }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    DebtAllocationRing(
                        percentage = report.debtToIncomePercent,
                        label = s.t("Deuda / Ingreso", "Debt / Income")
                    )
                    DebtAllocationRing(
                        percentage = report.committedIncomePercent,
                        label = s.t("Comprometido", "Committed")
                    )
                }
                Spacer(Modifier.height(12.dp))
                FinovaTicketCard(
                    eyebrow = s.t("Asesor IA Finova", "Finova AI Advisor"),
                    subtitle = s.t(
                        "Estrategia Avalancha, Bola de Nieve y diagnóstico real",
                        "Avalanche, Snowball & real-data diagnosis"
                    ),
                    amountText = "${String.format("%.1f", report.liquidityRunwayMonths)} m",
                    ctaLabel = s.t("Abrir Inteligencia Financiera", "Open AI Intelligence"),
                    ctaIcon = Icons.Rounded.AutoAwesome,
                    onCtaClick = { onOpenSubTab(7) },
                    baseColor = design.heroPrimarySurface
                )
            }
        }

        item { Spacer(Modifier.height(104.dp)) }
    }
}
