package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.ui.theme.*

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
    val design = FinovaDesign.current
    val colors = FinovaColors.current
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                s.navAccounts,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Hero Consolidated Balance Card
        item {
            FinovaHeroSurface(
                baseColor = design.heroPrimarySurface,
                highlightColor = FinovaEmeraldBrand,
                cornerRadius = 30.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Text(
                    s.t("SALDO CONSOLIDADO", "CONSOLIDATED BALANCE"),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                    color = FinovaSage
                )
                Spacer(Modifier.height(10.dp))
                FinovaValuePill(
                    text = CurrencyHelper.format(totalActive, cur, masked),
                    textColor = FinovaInk,
                    backgroundColor = FinovaWhite,
                    fontSize = 24.sp,
                    horizontalPadding = 20.dp,
                    verticalPadding = 10.dp
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = onCreateAccount,
                        shape = RoundedCornerShape(50.dp),
                        color = FinovaInk,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("add_account_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.t("Nueva cuenta", "New account"), style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                        }
                    }
                    Surface(
                        onClick = onTransfer,
                        shape = RoundedCornerShape(50.dp),
                        color = FinovaWhite,
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp).testTag("transfer_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = FinovaInk, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.quickTransfer, style = MaterialTheme.typography.labelLarge, color = FinovaInk, maxLines = 1)
                        }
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
                    (if (showArchived) s.t("Cuentas archivadas", "Archived accounts") else s.t("Mis cuentas (${list.size})", "My accounts (${list.size})")).uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp)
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
            itemsIndexed(list, key = { _, it -> it.id }) { _, acc ->
                val accent = parseHexColor(acc.colorHex, FinovaForest)
                val txCount = data.transactions.count { it.accountId == acc.id || it.toAccountId == acc.id }
                FinovaCard(onClick = { detailAccount = acc }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(48.dp).background(accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(resolveAccountIcon(acc.iconName), contentDescription = null, tint = Color.White, modifier = Modifier.size(23.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(acc.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${if (s.isEnglish) acc.accountType().labelEn else acc.accountType().labelEs} · ${acc.currency} · $txCount mov.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FinovaValuePill(
                            text = CurrencyHelper.formatCompact(acc.currentBalance, acc.currency, masked),
                            textColor = if (acc.currentBalance < 0) colors.negative else FinovaInk,
                            backgroundColor = if (design.isDark) DarkSurfaceHigh else FinovaCream,
                            fontSize = 14.sp,
                            horizontalPadding = 12.dp,
                            verticalPadding = 6.dp
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onEditAccount(acc) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                            Text(s.edit)
                        }
                        TextButton(onClick = { onArchiveAccount(acc) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                            Text(if (acc.archived) s.t("Restaurar", "Restore") else s.archive)
                        }
                        TextButton(onClick = { deleteCandidate = acc }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                            Text(s.delete, color = colors.negative)
                        }
                    }
                }
            }
        }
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
                                    color = if (tx.transactionType() == TransactionType.INCOME) colors.positive else colors.negative,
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
                    Text(s.delete, color = colors.negative)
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
    var colorHex by remember { mutableStateOf(editing?.colorHex ?: "#124B38") }
    var iconName by remember { mutableStateOf(editing?.iconName ?: "AccountBalance") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val colorOptions = listOf("#124B38", "#1B7552", "#AD4526", "#E77A38", "#171717", "#2B6CB0")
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
                style = MaterialTheme.typography.headlineLarge
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(s.t("Nombre de la cuenta", "Account name")) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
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
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().testTag("account_balance_input")
            )

            Text(s.t("Color", "Color"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                colorOptions.forEach { hex ->
                    val c = parseHexColor(hex)
                    Surface(
                        onClick = { colorHex = hex },
                        shape = CircleShape,
                        color = c,
                        border = if (colorHex == hex) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                        modifier = Modifier.minimumInteractiveComponentSize().size(38.dp)
                    ) {}
                }
            }

            Text(s.t("Icono", "Icon"), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                iconOptions.forEach { ic ->
                    val selected = iconName == ic
                    Surface(
                        onClick = { iconName = ic },
                        shape = CircleShape,
                        color = if (selected) FinovaInk else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(resolveAccountIcon(ic), contentDescription = ic, tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (errorText != null) Text(errorText.orEmpty(), color = FinovaColors.current.negative)

            FinovaPrimaryButton(
                text = s.save,
                useInkStyle = true,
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
                modifier = Modifier.fillMaxWidth().testTag("save_account_button")
            )
        }
    }
}
