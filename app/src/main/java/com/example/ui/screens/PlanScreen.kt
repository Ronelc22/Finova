package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.ui.components.*
import com.example.ui.theme.FinovaColors
import java.util.Calendar

@Composable
fun PlanScreen(
    initialTab: Int,
    data: FinovaDataSnapshot,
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
    hideTopTabs: Boolean = false,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    val tabs = listOf(
        s.t("Presupuestos", "Budgets"),
        s.t("Deudas", "Loans"),
        s.t("Metas", "Goals"),
        s.t("Recurrentes", "Bills"),
        s.t("Suscripciones", "Subs"),
        s.t("Calendario", "Calendar")
    )

    Column(modifier = modifier.fillMaxSize()) {
        if (!hideTopTabs) {
            ScrollablePillTabs(
                tabs = tabs,
                selectedIndex = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        when (tab) {
            0 -> BudgetsTab(data, selectedBudgetMonth, onChangeBudgetMonth, onSaveBudget, onDeleteBudget)
            1 -> LoansTab(data, onSaveLoan, onRegisterLoanPayment, onDeleteLoan)
            2 -> GoalsTab(data, onSaveGoal, onContributeGoal, onDeleteGoal)
            3 -> RecurringTab(data, onSaveRecurring, onPayRecurring, onDeleteRecurring)
            4 -> SubscriptionsTab(data, onSaveSubscription, onUpdateSubStatus, onDeleteSubscription)
            else -> CalendarTab(data)
        }
    }
}

// ---------- 1. BUDGETS ----------
@Composable
private fun BudgetsTab(
    data: FinovaDataSnapshot,
    monthKey: String,
    onChangeMonth: (String) -> Unit,
    onSave: (BudgetItem, String?) -> Unit,
    onDelete: (String) -> Unit
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    var showAdd by remember { mutableStateOf(false) }

    val monthBudgets = remember(data.budgets, monthKey) { data.budgets.filter { it.monthKey == monthKey } }
    val prevMonthKey = remember(monthKey) { DateUtils.previousMonthKey(monthKey, -1) }
    val monthTx = remember(data.transactions, monthKey) {
        data.transactions.filter { DateUtils.monthKey(it.dateMillis) == monthKey && it.transactionType() == TransactionType.EXPENSE }
    }
    val prevMonthSpent = remember(data.transactions, prevMonthKey, cur) {
        data.transactions.filter { DateUtils.monthKey(it.dateMillis) == prevMonthKey && it.transactionType() == TransactionType.EXPENSE }
            .sumOf { CurrencyHelper.convert(it.amount, it.currency, cur) }
    }
    val totalMonthSpent = remember(monthTx, cur) {
        monthTx.sumOf { CurrencyHelper.convert(it.amount, it.currency, cur) }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinovaCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onChangeMonth(DateUtils.previousMonthKey(monthKey, -1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Mes anterior")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(DateUtils.formatMonthYear(monthKey, data.profile.language), style = MaterialTheme.typography.titleMedium)
                        Text(
                            s.t("Gastado: ${CurrencyHelper.formatCompact(totalMonthSpent, cur, masked)} (mes ant.: ${CurrencyHelper.formatCompact(prevMonthSpent, cur, masked)})",
                                "Spent: ${CurrencyHelper.formatCompact(totalMonthSpent, cur, masked)} (prev: ${CurrencyHelper.formatCompact(prevMonthSpent, cur, masked)})"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onChangeMonth(DateUtils.previousMonthKey(monthKey, 1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Mes siguiente")
                    }
                }
                Spacer(Modifier.height(10.dp))
                FinovaPrimaryButton(
                    text = s.t("Nuevo presupuesto", "New budget"),
                    icon = Icons.Rounded.Add,
                    onClick = { showAdd = true },
                    useInkStyle = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (monthBudgets.isEmpty()) {
            item {
                EmptyFinovaState(
                    icon = Icons.Rounded.PieChart,
                    title = s.t("Sin presupuestos para este mes", "No budgets for this month"),
                    subtitle = s.t("Crea un límite general o por categoría y recibe alertas al 50%, 75%, 90% y 100%.", "Set monthly limits and receive 50%, 75%, 90%, and 100% alerts.")
                )
            }
        } else {
            items(monthBudgets, key = { it.id }) { b ->
                val limit = CurrencyHelper.convert(b.monthlyLimit, b.currency, cur)
                val spent = if (b.category == DefaultCategories.GENERAL_BUDGET) totalMonthSpent
                else monthTx.filter { it.category.equals(b.category, ignoreCase = true) }
                    .sumOf { CurrencyHelper.convert(it.amount, it.currency, cur) }
                val ratio = if (limit > 0) (spent / limit).toFloat().coerceAtLeast(0f) else 0f
                val pct = (ratio * 100).toInt()
                val barColor = when {
                    pct >= 100 -> colors.negative
                    pct >= 90 -> colors.negative
                    pct >= 75 -> colors.warning
                    pct >= 50 -> colors.info
                    else -> colors.positive
                }
                val label = if (b.category == DefaultCategories.GENERAL_BUDGET) s.t("Presupuesto General", "General Budget") else b.category

                FinovaCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${CurrencyHelper.format(spent, cur, masked)} / ${CurrencyHelper.format(limit, cur, masked)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (pct >= 50) {
                            val badgeText = when {
                                pct >= 100 -> "100%+"
                                pct >= 90 -> "90%"
                                pct >= 75 -> "75%"
                                else -> "50%"
                            }
                            StatusBadge(badgeText, barColor, barColor.copy(alpha = 0.16f))
                        }
                        IconButton(onClick = { onDelete(b.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                    val avail = limit - spent
                    Text(
                        if (avail >= 0) s.t("Disponible: ${CurrencyHelper.format(avail, cur, masked)} ($pct%)", "Remaining: ${CurrencyHelper.format(avail, cur, masked)} ($pct%)")
                        else s.t("Excedido por ${CurrencyHelper.format(-avail, cur, masked)} ($pct%)", "Exceeded by ${CurrencyHelper.format(-avail, cur, masked)} ($pct%)"),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (avail >= 0) colors.positive else colors.negative
                    )
                }
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }

    if (showAdd) {
        val options = listOf(DefaultCategories.GENERAL_BUDGET) + DefaultCategories.expenseEs
        var selectedCat by remember { mutableStateOf(options.first()) }
        var limitText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.t("Nuevo presupuesto", "New budget")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ScrollablePillTabs(
                        tabs = options.map { if (it == DefaultCategories.GENERAL_BUDGET) "General" else it },
                        selectedIndex = options.indexOf(selectedCat).coerceAtLeast(0),
                        onSelect = { selectedCat = options[it] }
                    )
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(s.t("Límite mensual ($cur)", "Monthly limit ($cur)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val lim = limitText.toDoubleOrNull() ?: 0.0
                    if (lim > 0) {
                        val existing = monthBudgets.firstOrNull { it.category == selectedCat }
                        onSave(BudgetItem(category = selectedCat, monthlyLimit = lim, monthKey = monthKey, currency = cur), existing?.id)
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }
}

// ---------- 2. LOANS & DEBT PAYMENTS ----------
@Composable
private fun LoansTab(
    data: FinovaDataSnapshot,
    onSaveLoan: (LoanItem) -> Unit,
    onRegisterPayment: (LoanItem, FinancialAccount, Double, Boolean, String?) -> Unit,
    onDeleteLoan: (String) -> Unit
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    var showAdd by remember { mutableStateOf(false) }
    var payTarget by remember { mutableStateOf<LoanItem?>(null) }
    var historyTarget by remember { mutableStateOf<LoanItem?>(null) }

    val totalDebt = remember(data.loans, cur) {
        data.loans.filter { it.loanStatus() == LoanStatus.ACTIVE }
            .sumOf { CurrencyHelper.convert(it.remainingBalance, it.currency, cur) }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinovaHeroSurface(
                baseColor = com.example.ui.theme.FinovaDesign.current.heroSecondarySurface,
                highlightColor = colors.warmOrange,
                cornerRadius = 28.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Text(
                    s.t("Deuda total pendiente", "Total remaining debt"),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(8.dp))
                FinovaValuePill(
                    text = CurrencyHelper.format(totalDebt, cur, masked),
                    textColor = colors.negative,
                    fontSize = 22.sp,
                    horizontalPadding = 18.dp,
                    verticalPadding = 9.dp
                )
                Spacer(Modifier.height(14.dp))
                Surface(
                    onClick = { showAdd = true },
                    color = com.example.ui.theme.FinovaWhite,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = com.example.ui.theme.FinovaInk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.t("Registrar préstamo", "Add loan"), color = com.example.ui.theme.FinovaInk, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (data.loans.isEmpty()) {
            item {
                EmptyFinovaState(
                    icon = Icons.Rounded.AccountBalance,
                    title = s.t("Sin préstamos registrados", "No loans tracked"),
                    subtitle = s.t("Controla capital pendiente, intereses, cuotas, abonos extraordinarios y estrategias de pago.", "Track principal, interest, installments, extra payments, and payoff strategies.")
                )
            }
        } else {
            items(data.loans, key = { it.id }) { loan ->
                FinovaCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(loan.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${loan.lender} · ${loan.annualInterestRate}% anual · ${if (loan.method() == AmortizationMethod.FRENCH) "Francés" else "Alemán"}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(
                            text = if (loan.loanStatus() == LoanStatus.PAID_OFF) s.t("Saldado", "Paid off") else s.t("Activo", "Active"),
                            textColor = if (loan.loanStatus() == LoanStatus.PAID_OFF) colors.positive else colors.negative,
                            containerColor = if (loan.loanStatus() == LoanStatus.PAID_OFF) colors.positiveContainer else colors.negativeContainer
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(s.t("Saldo pendiente", "Remaining"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(CurrencyHelper.format(loan.remainingBalance, loan.currency, masked), color = colors.negative, fontSize = 18.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(s.t("Cuota mensual", "Monthly"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            MoneyText(CurrencyHelper.format(loan.monthlyPayment, loan.currency, masked), fontSize = 16.sp)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { loan.completionProgress },
                        color = colors.positive,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(5.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${(loan.completionProgress * 100).toInt()}% pagado · Intereses pagados: ${CurrencyHelper.formatCompact(loan.interestPaid, loan.currency, masked)} · Próx. pago: ${DateUtils.formatDayMonth(loan.nextPaymentDateMillis, data.profile.language)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (loan.loanStatus() == LoanStatus.ACTIVE) {
                            FinovaPrimaryButton(
                                text = s.t("Pagar / Abonar", "Pay / Extra"),
                                onClick = { payTarget = loan },
                                useInkStyle = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedButton(
                            onClick = { historyTarget = loan },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(s.t("Historial", "History"))
                        }
                        IconButton(onClick = { onDeleteLoan(loan.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = colors.negative)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }

    if (showAdd) {
        AddLoanDialog(cur, onDismiss = { showAdd = false }) { loan ->
            onSaveLoan(loan)
            showAdd = false
        }
    }

    payTarget?.let { loan ->
        PayLoanDialog(
            loan = loan,
            accounts = data.accounts.filter { !it.archived },
            onDismiss = { payTarget = null },
            onConfirm = { acc, amt, extra, notes ->
                onRegisterPayment(loan, acc, amt, extra, notes)
                payTarget = null
            }
        )
    }

    historyTarget?.let { loan ->
        val payments = data.loanPayments.filter { it.loanId == loan.id }
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("${s.t("Amortización", "History")} · ${loan.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (payments.isEmpty()) {
                        Text(s.t("Sin pagos registrados todavía.", "No payments recorded yet."), style = MaterialTheme.typography.bodySmall)
                    } else {
                        payments.take(8).forEach { p ->
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "${DateUtils.formatDayMonth(p.dateMillis)} ${if (p.extraordinary) "(Extra)" else ""}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    MoneyText(CurrencyHelper.format(p.amount, loan.currency, masked), fontSize = 13.sp)
                                }
                                Text(
                                    "Capital: ${CurrencyHelper.formatCompact(p.principalPortion, loan.currency, masked)} · Interés: ${CurrencyHelper.formatCompact(p.interestPortion, loan.currency, masked)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyTarget = null }) { Text(s.close) } }
        )
    }
}

@Composable
private fun AddLoanDialog(defaultCurrency: String, onDismiss: () -> Unit, onSave: (LoanItem) -> Unit) {
    val s = LocalFinovaStrings.current
    var name by remember { mutableStateOf("") }
    var lender by remember { mutableStateOf("") }
    var principal by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var installments by remember { mutableStateOf("24") }
    var method by remember { mutableStateOf(AmortizationMethod.FRENCH) }
    var currency by remember { mutableStateOf(defaultCurrency) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.t("Nuevo préstamo", "New loan")) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.t("Nombre del préstamo", "Loan name")) }, singleLine = true)
                OutlinedTextField(value = lender, onValueChange = { lender = it }, label = { Text(s.t("Banco o acreedor", "Lender")) }, singleLine = true)
                OutlinedTextField(value = principal, onValueChange = { principal = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(s.t("Capital inicial ($currency)", "Principal ($currency)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = rate, onValueChange = { rate = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(s.t("Tasa anual (%)", "Annual rate (%)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = installments, onValueChange = { installments = it.filter { c -> c.isDigit() } }, label = { Text(s.t("Cantidad de cuotas (meses)", "Installments (months)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                ScrollablePillTabs(
                    tabs = AmortizationMethod.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                    selectedIndex = AmortizationMethod.entries.indexOf(method),
                    onSelect = { method = AmortizationMethod.entries[it] }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = principal.toDoubleOrNull() ?: 0.0
                val r = rate.toDoubleOrNull() ?: 0.0
                val n = installments.toLongOrNull() ?: 12L
                if (name.isNotBlank() && p > 0) {
                    val now = System.currentTimeMillis()
                    val monthly = FinancialEngine.calculateMonthlyPayment(p, r, n.toInt(), method)
                    onSave(
                        LoanItem(
                            name = name.trim(),
                            lender = lender.ifBlank { "Entidad" },
                            initialPrincipal = p,
                            remainingBalance = p,
                            annualInterestRate = r,
                            monthlyPayment = monthly,
                            startDateMillis = now,
                            dueDateMillis = now + n * 30L * 86_400_000L,
                            totalInstallments = n,
                            paidInstallments = 0L,
                            amortizationMethod = method.name,
                            nextPaymentDateMillis = now + 30L * 86_400_000L,
                            currency = currency,
                            status = LoanStatus.ACTIVE.name
                        )
                    )
                }
            }) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
private fun PayLoanDialog(
    loan: LoanItem,
    accounts: List<FinancialAccount>,
    onDismiss: () -> Unit,
    onConfirm: (FinancialAccount, Double, Boolean, String?) -> Unit
) {
    val s = LocalFinovaStrings.current
    var extraordinary by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf(String.format("%.2f", loan.monthlyPayment)) }
    var selectedAcc by remember { mutableStateOf(accounts.firstOrNull { it.id == loan.accountId } ?: accounts.firstOrNull()) }
    var notes by remember { mutableStateOf("") }

    val amt = amountText.toDoubleOrNull() ?: 0.0
    val preview = remember(amt, extraordinary, loan) { FinancialEngine.calculatePaymentSplit(loan, amt, extraordinary) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.t("Pagar", "Pay")}: ${loan.name}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !extraordinary, onClick = { extraordinary = false; amountText = String.format("%.2f", loan.monthlyPayment) }, label = { Text(s.t("Cuota", "Regular")) })
                    FilterChip(selected = extraordinary, onClick = { extraordinary = true }, label = { Text(s.t("Abono capital", "Extra principal")) })
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("${s.t("Monto", "Amount")} (${loan.currency})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                if (accounts.isEmpty()) {
                    Text(s.t("Crea una cuenta bancaria para realizar el pago.", "Create a bank account to pay."), color = FinovaColors.current.negative)
                } else {
                    Text(s.t("Descontar de cuenta:", "From account:"), style = MaterialTheme.typography.labelLarge)
                    ScrollablePillTabs(
                        tabs = accounts.map { it.name },
                        selectedIndex = accounts.indexOfFirst { it.id == selectedAcc?.id }.coerceAtLeast(0),
                        onSelect = { selectedAcc = accounts[it] }
                    )
                }
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(s.t("Desglose automático:", "Automatic split:"), style = MaterialTheme.typography.labelSmall)
                        Text("Capital: ${CurrencyHelper.format(preview.principalPortion, loan.currency)}", style = MaterialTheme.typography.bodySmall)
                        Text("Interés: ${CurrencyHelper.format(preview.interestPortion, loan.currency)}", style = MaterialTheme.typography.bodySmall)
                        Text("Nuevo saldo: ${CurrencyHelper.format(preview.newRemainingBalance, loan.currency)}", style = MaterialTheme.typography.labelMedium, color = FinovaColors.current.positive)
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.t("Notas", "Notes")) }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedAcc != null && amt > 0.0,
                onClick = { onConfirm(selectedAcc!!, amt, extraordinary, notes.takeIf { it.isNotBlank() }) }
            ) { Text(s.t("Confirmar pago", "Confirm payment")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

// ---------- 3. SAVINGS GOALS ----------
@Composable
private fun GoalsTab(
    data: FinovaDataSnapshot,
    onSaveGoal: (SavingsGoal) -> Unit,
    onContribute: (SavingsGoal, FinancialAccount?, Double) -> Unit,
    onDeleteGoal: (String) -> Unit
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    var showAdd by remember { mutableStateOf(false) }
    var contributeTarget by remember { mutableStateOf<SavingsGoal?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinovaPrimaryButton(
                text = s.t("Nueva meta de ahorro", "New savings goal"),
                icon = Icons.Rounded.Add,
                onClick = { showAdd = true },
                useInkStyle = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (data.goals.isEmpty()) {
            item {
                EmptyFinovaState(
                    icon = Icons.Rounded.Savings,
                    title = s.t("Sin metas todavía", "No savings goals yet"),
                    subtitle = s.t("Define objetivos como fondo de emergencia, vehículo, vivienda o viajes.", "Set targets like emergency fund, car, home, or travel.")
                )
            }
        } else {
            items(data.goals, key = { it.id }) { goal ->
                val accent = parseHexColor(goal.colorHex)
                val (weeklyNeed, monthlyNeed) = remember(goal) { FinancialEngine.calculateGoalPace(goal) }
                FinovaCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(modifier = Modifier.size(44.dp).background(accent.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(resolveAccountIcon(goal.iconName), contentDescription = null, tint = accent)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(goal.name, style = MaterialTheme.typography.titleMedium)
                            Text("${s.t("Meta", "Target")}: ${DateUtils.formatShortDate(goal.deadlineDateMillis, data.profile.language)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${(goal.progress * 100).toInt()}%", style = MaterialTheme.typography.titleSmall, color = accent, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { goal.progress },
                        color = accent,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MoneyText(CurrencyHelper.format(goal.savedAmount, goal.currency, masked), color = accent, fontSize = 14.sp)
                        MoneyText(CurrencyHelper.format(goal.targetAmount, goal.currency, masked), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        s.t("Ritmo sugerido: ${CurrencyHelper.formatCompact(weeklyNeed, goal.currency, masked)}/sem · ${CurrencyHelper.formatCompact(monthlyNeed, goal.currency, masked)}/mes",
                            "Needed pace: ${CurrencyHelper.formatCompact(weeklyNeed, goal.currency, masked)}/wk · ${CurrencyHelper.formatCompact(monthlyNeed, goal.currency, masked)}/mo"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FinovaPrimaryButton(
                            text = s.t("Aportar", "Contribute"),
                            onClick = { contributeTarget = goal },
                            useInkStyle = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteGoal(goal.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = FinovaColors.current.negative)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var saved by remember { mutableStateOf("0") }
        var months by remember { mutableStateOf("12") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.t("Nueva meta de ahorro", "New savings goal")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.t("Nombre", "Goal name")) }, singleLine = true)
                    OutlinedTextField(value = target, onValueChange = { target = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(s.t("Objetivo ($cur)", "Target ($cur)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = saved, onValueChange = { saved = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(s.t("Ahorrado actualmente", "Already saved")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = months, onValueChange = { months = it.filter { c -> c.isDigit() } }, label = { Text(s.t("Plazo (meses)", "Months to target")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = target.toDoubleOrNull() ?: 0.0
                    val sv = saved.toDoubleOrNull() ?: 0.0
                    val m = (months.toLongOrNull() ?: 12L).coerceAtLeast(1L)
                    if (name.isNotBlank() && t > 0) {
                        onSaveGoal(
                            SavingsGoal(
                                name = name.trim(), targetAmount = t, savedAmount = sv, currency = cur,
                                deadlineDateMillis = System.currentTimeMillis() + m * 30L * 86_400_000L,
                                monthlyContribution = (t - sv).coerceAtLeast(0.0) / m,
                                iconName = "Shield", colorHex = "#10B981"
                            )
                        )
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }

    contributeTarget?.let { goal ->
        val activeAcc = data.accounts.filter { !it.archived }
        var amt by remember { mutableStateOf("") }
        var selectedAcc by remember { mutableStateOf<FinancialAccount?>(activeAcc.firstOrNull()) }
        AlertDialog(
            onDismissRequest = { contributeTarget = null },
            title = { Text("${s.t("Aportar a", "Contribute to")} ${goal.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amt, onValueChange = { amt = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("${s.t("Monto", "Amount")} (${goal.currency})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    if (activeAcc.isNotEmpty()) {
                        Text(s.t("Descontar de cuenta (opcional):", "Deduct from account:"), style = MaterialTheme.typography.labelSmall)
                        ScrollablePillTabs(
                            tabs = activeAcc.map { it.name },
                            selectedIndex = activeAcc.indexOfFirst { it.id == selectedAcc?.id }.coerceAtLeast(0),
                            onSelect = { selectedAcc = activeAcc[it] }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = amt.toDoubleOrNull() ?: 0.0
                    if (v > 0) { onContribute(goal, selectedAcc, v); contributeTarget = null }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { contributeTarget = null }) { Text(s.cancel) } }
        )
    }
}

// ---------- 4. RECURRING PAYMENTS ----------
@Composable
private fun RecurringTab(
    data: FinovaDataSnapshot,
    onSave: (RecurringPayment) -> Unit,
    onPay: (RecurringPayment, FinancialAccount) -> Unit,
    onDelete: (String) -> Unit
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinovaPrimaryButton(
                text = s.t("Agregar pago recurrente", "Add recurring bill"),
                icon = Icons.Rounded.Add,
                onClick = { showAdd = true },
                useInkStyle = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (data.recurringPayments.isEmpty()) {
            item {
                EmptyFinovaState(
                    icon = Icons.Rounded.EventRepeat,
                    title = s.t("Sin obligaciones recurrentes", "No recurring bills"),
                    subtitle = s.t("Registra alquiler, luz, agua, internet, seguros o colegios.", "Track rent, power, water, internet, insurance, or tuition.")
                )
            }
        } else {
            items(data.recurringPayments, key = { it.id }) { item ->
                val overdue = item.recurringStatus() == RecurringStatus.OVERDUE ||
                    (item.recurringStatus() == RecurringStatus.PENDING && item.dueDateMillis < System.currentTimeMillis())
                val statusColor = when {
                    item.recurringStatus() == RecurringStatus.PAID -> colors.positive
                    overdue -> colors.negative
                    else -> colors.warning
                }
                FinovaCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall)
                            Text("${item.category} · ${DateUtils.formatShortDate(item.dueDateMillis, data.profile.language)} · ${if (s.isEnglish) item.freq().labelEn else item.freq().labelEs}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(
                            if (item.recurringStatus() == RecurringStatus.PAID) s.t("Pagado", "Paid")
                            else if (overdue) s.t("Vencido", "Overdue") else s.t("Pendiente", "Pending"),
                            statusColor, statusColor.copy(alpha = 0.16f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        MoneyText(CurrencyHelper.format(item.amount, item.currency, masked), fontSize = 16.sp, modifier = Modifier.weight(1f))
                        if (item.recurringStatus() != RecurringStatus.PAID && data.accounts.any { !it.archived }) {
                            TextButton(onClick = {
                                val acc = data.accounts.firstOrNull { it.id == item.accountId && !it.archived }
                                    ?: data.accounts.first { !it.archived }
                                onPay(item, acc)
                            }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                Text(s.t("Marcar pagado", "Mark paid"))
                            }
                        }
                        IconButton(onClick = { onDelete(item.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf("Servicios") }
        var freq by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
        var days by remember { mutableStateOf("5") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.t("Nuevo pago recurrente", "New recurring bill")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.t("Nombre (ej. Alquiler)", "Name")) }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("${s.t("Importe", "Amount")} ($cur)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = days, onValueChange = { days = it.filter { c -> c.isDigit() } }, label = { Text(s.t("Vence en (días)", "Due in (days)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    ScrollablePillTabs(
                        tabs = RecurrenceFrequency.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                        selectedIndex = RecurrenceFrequency.entries.indexOf(freq),
                        onSelect = { freq = RecurrenceFrequency.entries[it] }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    val accId = data.accounts.firstOrNull { !it.archived }?.id ?: "default"
                    if (name.isNotBlank() && amt > 0) {
                        onSave(
                            RecurringPayment(
                                name = name.trim(), category = cat, amount = amt, currency = cur,
                                dueDateMillis = System.currentTimeMillis() + (days.toLongOrNull() ?: 5L) * 86_400_000L,
                                frequency = freq.name, accountId = accId, status = RecurringStatus.PENDING.name
                            )
                        )
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }
}

// ---------- 5. SUBSCRIPTIONS ----------
@Composable
private fun SubscriptionsTab(
    data: FinovaDataSnapshot,
    onSave: (SubscriptionItem) -> Unit,
    onUpdateStatus: (String, SubscriptionStatus) -> Unit,
    onDelete: (String) -> Unit
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    var showAdd by remember { mutableStateOf(false) }

    val monthlyEq = remember(data.subscriptions, cur) {
        data.subscriptions.sumOf { FinancialEngine.calculateSubscriptionMonthlyEquivalent(it, cur) }
    }
    val annualProj = monthlyEq * 12.0

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinovaHeroSurface(
                baseColor = com.example.ui.theme.FinovaDesign.current.heroPrimarySurface,
                highlightColor = com.example.ui.theme.FinovaEmeraldBrand,
                cornerRadius = 28.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(s.t("Eq. mensual", "Monthly eq."), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                        Spacer(Modifier.height(4.dp))
                        FinovaValuePill(
                            text = CurrencyHelper.format(monthlyEq, cur, masked),
                            textColor = com.example.ui.theme.FinovaForest,
                            fontSize = 18.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(s.t("Proyección anual", "Annual projection"), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
                        Spacer(Modifier.height(4.dp))
                        MoneyText(CurrencyHelper.format(annualProj, cur, masked), fontSize = 16.sp, color = Color.White)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Surface(
                    onClick = { showAdd = true },
                    color = com.example.ui.theme.FinovaWhite,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = com.example.ui.theme.FinovaInk, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.t("Nueva suscripción", "New subscription"), color = com.example.ui.theme.FinovaInk, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (data.subscriptions.isEmpty()) {
            item {
                EmptyFinovaState(
                    icon = Icons.Rounded.Subscriptions,
                    title = s.t("Sin suscripciones", "No subscriptions"),
                    subtitle = s.t("Controla Netflix, Spotify, YouTube Premium, apps y membresías.", "Track Netflix, Spotify, apps, and memberships.")
                )
            }
        } else {
            items(data.subscriptions, key = { it.id }) { sub ->
                FinovaCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sub.name, style = MaterialTheme.typography.titleSmall)
                            Text("${if (s.isEnglish) sub.freq().labelEn else sub.freq().labelEs} · Próx.: ${DateUtils.formatDayMonth(sub.nextBillingDateMillis, data.profile.language)}",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        MoneyText(CurrencyHelper.format(sub.price, sub.currency, masked), fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SubscriptionStatus.entries.forEach { st ->
                            FilterChip(
                                selected = sub.subStatus() == st,
                                onClick = { onUpdateStatus(sub.id, st) },
                                label = { Text(if (s.isEnglish) st.labelEn else st.labelEs, fontSize = 11.sp) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { onDelete(sub.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("") }
        var subCur by remember { mutableStateOf("USD") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.t("Nueva suscripción", "New subscription")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.t("Servicio (ej. Netflix)", "Service")) }, singleLine = true)
                    OutlinedTextField(value = price, onValueChange = { price = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(s.t("Precio ($subCur)", "Price ($subCur)")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    ScrollablePillTabs(
                        tabs = listOf("USD", "DOP", "EUR"),
                        selectedIndex = listOf("USD", "DOP", "EUR").indexOf(subCur).coerceAtLeast(0),
                        onSelect = { subCur = listOf("USD", "DOP", "EUR")[it] }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = price.toDoubleOrNull() ?: 0.0
                    val accId = data.accounts.firstOrNull { !it.archived }?.id ?: "default"
                    if (name.isNotBlank() && p > 0) {
                        onSave(
                            SubscriptionItem(
                                name = name.trim(), price = p, currency = subCur,
                                frequency = RecurrenceFrequency.MONTHLY.name,
                                nextBillingDateMillis = System.currentTimeMillis() + 15L * 86_400_000L,
                                accountId = accId, status = SubscriptionStatus.ACTIVE.name
                            )
                        )
                        showAdd = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }
}

// ---------- 6. UNIFIED FINANCIAL CALENDAR ----------
@Composable
private fun CalendarTab(data: FinovaDataSnapshot) {
    val s = LocalFinovaStrings.current
    val colors = FinovaColors.current
    val nowCal = remember { Calendar.getInstance() }
    val year = nowCal.get(Calendar.YEAR)
    val month = nowCal.get(Calendar.MONTH)
    val daysInMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH)
    var selectedDay by remember { mutableStateOf(nowCal.get(Calendar.DAY_OF_MONTH)) }

    data class CalEvent(val day: Int, val label: String, val amount: String, val color: Color)

    val events = remember(data, year, month) {
        val list = mutableListOf<CalEvent>()
        val c = Calendar.getInstance()
        fun addIfThisMonth(millis: Long, label: String, amount: String, color: Color) {
            c.timeInMillis = millis
            if (c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month) {
                list.add(CalEvent(c.get(Calendar.DAY_OF_MONTH), label, amount, color))
            }
        }
        data.transactions.forEach {
            addIfThisMonth(
                it.dateMillis, it.description.ifBlank { it.category },
                CurrencyHelper.formatCompact(it.amount, it.currency, data.profile.hideBalances),
                if (it.transactionType() == TransactionType.INCOME) colors.positive else colors.negative
            )
        }
        data.recurringPayments.forEach {
            addIfThisMonth(it.dueDateMillis, "${it.name} (Pago)", CurrencyHelper.formatCompact(it.amount, it.currency, data.profile.hideBalances), colors.warning)
        }
        data.loans.forEach {
            addIfThisMonth(it.nextPaymentDateMillis, "${it.name} (Cuota)", CurrencyHelper.formatCompact(it.monthlyPayment, it.currency, data.profile.hideBalances), colors.negative)
        }
        data.subscriptions.filter { it.subStatus() == SubscriptionStatus.ACTIVE }.forEach {
            addIfThisMonth(it.nextBillingDateMillis, "${it.name} (Susc.)", CurrencyHelper.formatCompact(it.price, it.currency, data.profile.hideBalances), colors.info)
        }
        data.goals.forEach {
            addIfThisMonth(it.deadlineDateMillis, "${it.name} (Meta)", CurrencyHelper.formatCompact(it.targetAmount, it.currency, data.profile.hideBalances), colors.info)
        }
        list
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinovaCard {
                Text(DateUtils.formatMonthYear(DateUtils.monthKey(), data.profile.language), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                val weeks = (1..daysInMonth).chunked(7)
                weeks.forEach { week ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        week.forEach { day ->
                            val dayEvents = events.filter { it.day == day }
                            val isSel = day == selectedDay
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .border(
                                        if (isSel) 1.dp else 0.dp,
                                        if (isSel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { selectedDay = day },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("$day", style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                                    if (dayEvents.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            dayEvents.take(3).forEach { ev ->
                                                Box(modifier = Modifier.size(5.dp).background(ev.color, CircleShape))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        val dayItems = events.filter { it.day == selectedDay }
        item {
            Text(s.t("Eventos del día $selectedDay", "Events on day $selectedDay"), style = MaterialTheme.typography.titleSmall)
        }
        if (dayItems.isEmpty()) {
            item {
                FinovaCard {
                    Text(s.t("Sin eventos programados este día.", "No events scheduled for this day."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(dayItems) { ev ->
                FinovaCard(contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.size(10.dp).background(ev.color, CircleShape))
                        Text(ev.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        MoneyText(ev.amount, color = ev.color, fontSize = 13.sp)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(104.dp)) }
    }
}
