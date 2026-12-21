package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.ui.components.*
import com.example.ui.theme.FinovaColors

@Composable
fun AccountsScreen(
    data: FinovaDataSnapshot,
    onCreateAccount: () -> Unit,
    onEditAccount: (FinancialAccount) -> Unit,
    onArchiveAccount: (FinancialAccount) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onTransfer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    var showArchived by remember { mutableStateOf(false) }
    var detailAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var deleteCandidate by remember { mutableStateOf<FinancialAccount?>(null) }

    val list = remember(data.accounts, showArchived) {
        data.accounts.filter { it.archived == showArchived }
    }
    val totalActive = remember(data.accounts, cur) {
        data.accounts.filter { !it.archived }.sumOf { CurrencyHelper.convert(it.currentBalance, it.currency, cur) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            FinovaCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)) {
                Text(s.t("Saldo consolidado", "Consolidated balance"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                MoneyText(CurrencyHelper.format(totalActive, cur, masked), fontSize = 26.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCreateAccount,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("add_account_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.t("Nueva cuenta", "New account"))
                    }
                    OutlinedButton(
                        onClick = onTransfer,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("transfer_button")
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.quickTransfer)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (showArchived) s.t("Cuentas archivadas", "Archived accounts") else s.t("Mis cuentas (${list.size})", "My accounts (${list.size})"),
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = { showArchived = !showArchived }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                    Text(if (showArchived) s.t("Ver activas", "Show active") else s.t("Ver archivadas", "Show archived"))
                }
            }
        }

        if (list.isEmpty()) {
            item {
                EmptyFinovaState(
                    icon = Icons.Rounded.AccountBalance,
                    title = s.t("Sin cuentas en esta vista", "No accounts here"),
                    subtitle = s.t("Agrega cuentas de banco, efectivo, tarjetas o billeteras electrónicas.", "Add bank, cash, card, or digital wallet accounts."),
                    primaryLabel = s.t("Crear cuenta", "Create account"),
                    onPrimary = onCreateAccount
                )
            }
        } else {
            items(list, key = { it.id }) { acc ->
                val accent = parseHexColor(acc.colorHex)
                val txCount = data.transactions.count { it.accountId == acc.id || it.toAccountId == acc.id }
                FinovaCard(onClick = { detailAccount = acc }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(46.dp).background(accent.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(resolveAccountIcon(acc.iconName), contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(acc.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${if (s.isEnglish) acc.accountType().labelEn else acc.accountType().labelEs} · ${acc.currency} · $txCount mov.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MoneyText(
                            text = CurrencyHelper.format(acc.currentBalance, acc.currency, masked),
                            color = if (acc.currentBalance < 0) FinovaColors.current.negative else MaterialTheme.colorScheme.onSurface,
                            fontSize = 15.sp
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onEditAccount(acc) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                            Text(s.edit)
                        }
                        TextButton(onClick = { onArchiveAccount(acc) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                            Text(if (acc.archived) s.t("Restaurar", "Restore") else s.archive)
                        }
                        TextButton(onClick = { deleteCandidate = acc }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                            Text(s.delete, color = FinovaColors.current.negative)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }

    detailAccount?.let { acc ->
        val accTx = data.transactions.filter { it.accountId == acc.id || it.toAccountId == acc.id }
        AlertDialog(
            onDismissRequest = { detailAccount = null },
            title = { Text(acc.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${s.t("Saldo actual", "Current balance")}: ${CurrencyHelper.format(acc.currentBalance, acc.currency, masked)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text("${s.t("Saldo inicial", "Initial balance")}: ${CurrencyHelper.format(acc.initialBalance, acc.currency, masked)}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    if (accTx.isEmpty()) {
                        Text(s.t("Sin movimientos registrados en esta cuenta.", "No transactions on this account yet."), style = MaterialTheme.typography.bodySmall)
                    } else {
                        accTx.take(6).forEach { tx ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(tx.description.take(20), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                MoneyText(
                                    CurrencyHelper.format(tx.amount, tx.currency, masked),
                                    color = if (tx.transactionType() == TransactionType.INCOME) FinovaColors.current.positive else FinovaColors.current.negative,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { detailAccount = null }) { Text(s.close) } }
        )
    }

    deleteCandidate?.let { acc ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text(s.t("Eliminar cuenta", "Delete account")) },
            text = { Text(s.t("¿Seguro que deseas eliminar ${acc.name}?", "Delete ${acc.name}?")) },
            confirmButton = {
                TextButton(onClick = { onDeleteAccount(acc.id); deleteCandidate = null }) {
                    Text(s.delete, color = FinovaColors.current.negative)
                }
            },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text(s.cancel) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountEditorSheet(
    editing: FinancialAccount?,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onSave: (FinancialAccount, Boolean) -> Unit
) {
    val s = LocalFinovaStrings.current
    var name by remember { mutableStateOf(editing?.name.orEmpty()) }
    var type by remember { mutableStateOf(editing?.accountType() ?: AccountType.BANK) }
    var currency by remember { mutableStateOf(editing?.currency ?: defaultCurrency) }
    var balanceText by remember { mutableStateOf(editing?.currentBalance?.toString() ?: "") }
    var colorHex by remember { mutableStateOf(editing?.colorHex ?: "#10B981") }
    var iconName by remember { mutableStateOf(editing?.iconName ?: "AccountBalance") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val colorOptions = listOf("#10B981", "#3B82F6", "#F59E0B", "#EF4444", "#8B5CF6", "#06B6D4")
    val iconOptions = listOf("AccountBalance", "Savings", "Payments", "CreditCard", "Wallet", "Shield")

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (editing == null) s.t("Nueva cuenta", "New account") else s.t("Editar cuenta", "Edit account"),
                style = MaterialTheme.typography.headlineMedium
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(s.t("Nombre de la cuenta", "Account name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_name_input")
            )

            Text(s.t("Tipo", "Type"), style = MaterialTheme.typography.labelLarge)
            ScrollablePillTabs(
                tabs = AccountType.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                selectedIndex = AccountType.entries.indexOf(type),
                onSelect = { type = AccountType.entries[it] }
            )

            Text(s.t("Moneda", "Currency"), style = MaterialTheme.typography.labelLarge)
            ScrollablePillTabs(
                tabs = CurrencyHelper.supportedCurrencies,
                selectedIndex = CurrencyHelper.supportedCurrencies.indexOf(currency).coerceAtLeast(0),
                onSelect = { currency = CurrencyHelper.supportedCurrencies[it] }
            )

            OutlinedTextField(
                value = balanceText,
                onValueChange = { balanceText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                label = { Text(s.t("Balance actual ($currency)", "Current balance ($currency)")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("account_balance_input")
            )

            Text(s.t("Color", "Color"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                colorOptions.forEach { hex ->
                    val c = parseHexColor(hex)
                    Surface(
                        onClick = { colorHex = hex },
                        shape = CircleShape,
                        color = c,
                        border = if (colorHex == hex) androidx.compose.foundation.BorderStroke(3.dp, Color.White) else null,
                        modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)
                    ) {}
                }
            }

            Text(s.t("Icono", "Icon"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                iconOptions.forEach { ic ->
                    val selected = iconName == ic
                    Surface(
                        onClick = { iconName = ic },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(resolveAccountIcon(ic), contentDescription = ic, tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (errorText != null) Text(errorText.orEmpty(), color = FinovaColors.current.negative)

            Button(
                onClick = {
                    val bal = balanceText.toDoubleOrNull() ?: 0.0
                    if (name.isBlank()) {
                        errorText = s.t("Ingresa un nombre para la cuenta.", "Enter an account name.")
                    } else {
                        val acc = FinancialAccount(
                            id = editing?.id.orEmpty(),
                            name = name.trim(),
                            type = type.name,
                            initialBalance = editing?.initialBalance ?: bal,
                            currentBalance = bal,
                            currency = currency,
                            colorHex = colorHex,
                            iconName = iconName,
                            archived = editing?.archived ?: false
                        )
                        onSave(acc, editing == null)
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_account_button")
            ) {
                Text(s.save)
            }
        }
    }
}
