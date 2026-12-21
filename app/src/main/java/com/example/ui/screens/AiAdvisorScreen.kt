package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.data.AdvisorMessage
import com.example.ui.components.*
import com.example.ui.theme.FinovaColors
import com.example.viewmodel.AiAdvisorState

@Composable
fun AiAdvisorScreen(
    data: FinovaDataSnapshot,
    report: FinancialHealthReport,
    extraDebtMonthly: Double,
    onExtraDebtChange: (Double) -> Unit,
    aiState: AiAdvisorState,
    chatMessages: List<AdvisorMessage>,
    onAskAdvisor: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    var promptText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            FinovaCard(containerColor = colors.infoContainer.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(modifier = Modifier.size(44.dp).background(colors.info, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White)
                    }
                    Column {
                        Text(s.t("Inteligencia Financiera", "Financial Intelligence"), style = MaterialTheme.typography.titleMedium)
                        Text(
                            s.t("Análisis basado únicamente en tus datos reales. Las proyecciones son estimaciones, no garantías.",
                                "Analysis grounded strictly in your real numbers. Projections are estimates, not guarantees."),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 1. DETERMINISTIC HEALTH DIAGNOSTICS
        item {
            FinovaCard {
                Text(s.t("Diagnóstico calculado", "Calculated Diagnostics"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                DiagnosticRow(s.t("Ingresos comprometidos", "Committed income"), "${String.format("%.1f%%", report.committedIncomePercent)}",
                    if (report.committedIncomePercent > 60) colors.negative else colors.positive)
                DiagnosticRow(s.t("Deuda / Ingreso (DTI)", "Debt / Income (DTI)"), "${String.format("%.1f%%", report.debtToIncomePercent)}",
                    if (report.debtToIncomePercent > 35) colors.warning else colors.positive)
                DiagnosticRow(s.t("Cobertura de liquidez", "Liquidity runway"), "${String.format("%.1f meses", report.liquidityRunwayMonths)}",
                    if (report.liquidityRunwayMonths < 3) colors.warning else colors.positive)
                DiagnosticRow(s.t("Ahorro mensual sugerido (20%)", "Suggested monthly savings (20%)"),
                    CurrencyHelper.format(report.recommendedMonthlySavings, cur, masked), colors.info)

                if (report.unusualExpenses.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(color = colors.warningContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            s.t("Gasto inusual detectado: ${report.unusualExpenses.first().description} (${CurrencyHelper.format(report.unusualExpenses.first().amount, report.unusualExpenses.first().currency, masked)})",
                                "Unusual expense detected: ${report.unusualExpenses.first().description}"),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // 2. AVALANCHE VS SNOWBALL DEBT OPTIMIZER
        if (data.loans.any { it.loanStatus() == LoanStatus.ACTIVE }) {
            item {
                FinovaCard {
                    Text(s.t("Optimizador de Deudas: Avalancha vs Bola de Nieve", "Debt Optimizer: Avalanche vs Snowball"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        s.t("Aporte mensual adicional: ${CurrencyHelper.format(extraDebtMonthly, cur, masked)}",
                            "Extra monthly payment: ${CurrencyHelper.format(extraDebtMonthly, cur, masked)}"),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.positive
                    )
                    Slider(
                        value = extraDebtMonthly.toFloat().coerceIn(0f, 30000f),
                        onValueChange = { onExtraDebtChange((it / 500f).toInt() * 500.0) },
                        valueRange = 0f..30000f
                    )
                    Spacer(Modifier.height(6.dp))
                    MultiLineDebtChart(
                        avalancheCurve = report.avalancheResult.balanceCurve,
                        snowballCurve = report.snowballResult.balanceCurve
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StrategyMiniBox(
                            title = "Avalancha",
                            months = "${report.avalancheResult.totalMonths} meses",
                            saved = CurrencyHelper.formatCompact(report.avalancheResult.interestSavedVsBaseline, cur, masked),
                            accent = colors.positive,
                            modifier = Modifier.weight(1f)
                        )
                        StrategyMiniBox(
                            title = "Bola de Nieve",
                            months = "${report.snowballResult.totalMonths} meses",
                            saved = CurrencyHelper.formatCompact(report.snowballResult.interestSavedVsBaseline, cur, masked),
                            accent = colors.info,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (report.avalancheResult.payoffOrder.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${s.t("Orden sugerido (Avalancha)", "Suggested order (Avalanche)")}: ${report.avalancheResult.payoffOrder.joinToString(" → ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 3. AI ADVISOR QUICK PROMPTS & STREAMING CHAT
        item {
            SectionHeader(s.t("Consultar Asesor IA", "Ask AI Advisor"))
            Spacer(Modifier.height(6.dp))
            ScrollablePillTabs(
                tabs = listOf(
                    s.t("¿Cómo salgo de deudas?", "How to pay off debt?"),
                    s.t("¿Dónde puedo ahorrar?", "Where can I save?"),
                    s.t("Analiza mi liquidez", "Analyze my liquidity"),
                    s.t("Plan financiero 90 días", "90-day plan")
                ),
                selectedIndex = -1,
                onSelect = { idx ->
                    val q = listOf(
                        s.t("Analiza mis préstamos y explícame si me conviene Avalancha o Bola de Nieve con mis números actuales.", "Analyze my loans and explain whether Avalanche or Snowball fits better with my numbers."),
                        s.t("Identifica en qué categorías gasto más y recomienda una meta realista de ahorro mensual.", "Identify top spending categories and suggest a realistic monthly savings goal."),
                        s.t("Evalúa mi riesgo de liquidez, deudas e ingresos comprometidos.", "Evaluate my liquidity risk, debt load, and committed income."),
                        s.t("Dame un plan práctico paso a paso para los próximos 90 días usando solo mis datos reales.", "Give me a practical 90-day plan using only my real data.")
                    )[idx]
                    onAskAdvisor(q)
                }
            )
        }

        items(chatMessages, key = { it.id }) { msg ->
            FinovaCard(
                containerColor = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surfaceContainer,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    if (msg.isUser) s.t("Tú", "You") else "FINOVA IA",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (msg.isUser) MaterialTheme.colorScheme.primary else colors.info,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(msg.text, style = MaterialTheme.typography.bodyMedium)
            }
        }

        when (aiState) {
            is AiAdvisorState.Loading -> item {
                FinovaCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(s.t("Analizando tus finanzas reales...", "Analyzing your real finances..."), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            is AiAdvisorState.Streaming -> item {
                FinovaCard {
                    Text("FINOVA IA", style = MaterialTheme.typography.labelSmall, color = colors.info, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(aiState.partial, style = MaterialTheme.typography.bodyMedium)
                }
            }
            is AiAdvisorState.Error -> item {
                FinovaCard(containerColor = colors.negativeContainer) {
                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = colors.negative)
                }
            }
            AiAdvisorState.Idle -> {}
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = { Text(s.t("Pregunta sobre tus finanzas...", "Ask about your finances...")) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                )
                FilledIconButton(
                    onClick = {
                        if (promptText.isNotBlank()) {
                            onAskAdvisor(promptText)
                            promptText = ""
                        }
                    },
                    enabled = aiState !is AiAdvisorState.Loading && aiState !is AiAdvisorState.Streaming,
                    modifier = Modifier.size(48.dp).testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Enviar")
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyText(value, color = valueColor, fontSize = 13.sp)
    }
}

@Composable
private fun StrategyMiniBox(title: String, months: String, saved: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = accent)
            Text(months, style = MaterialTheme.typography.titleSmall)
            Text("Ahorro int.: $saved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
