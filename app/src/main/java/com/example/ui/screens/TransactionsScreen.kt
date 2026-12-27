package com.example.ui.screens

import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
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
fun TransactionsScreen(
    data: FinovaDataSnapshot,
    onAddTransaction: () -> Unit,
    onDeleteTransaction: (FinancialTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    var query by remember { mutableStateOf("") }
    var filterIndex by remember { mutableStateOf(0) }
    var selectedAccountId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(data.transactions, query, filterIndex, selectedAccountId) {
        data.transactions.filter { tx ->
            val typeOk = when (filterIndex) {
                1 -> tx.transactionType() == TransactionType.INCOME
                2 -> tx.transactionType() == TransactionType.EXPENSE
                3 -> tx.transactionType() == TransactionType.TRANSFER
                else -> true
            }
            val accOk = selectedAccountId == null || tx.accountId == selectedAccountId || tx.toAccountId == selectedAccountId
            val q = query.trim().lowercase()
            val qOk = q.isEmpty() || tx.description.lowercase().contains(q) ||
                tx.category.lowercase().contains(q) ||
                tx.notes.orEmpty().lowercase().contains(q) ||
                tx.tags.any { it.lowercase().contains(q) }
            typeOk && accOk && qOk
        }
    }

    val totalIn = remember(filtered, cur) {
        filtered.filter { it.transactionType() == TransactionType.INCOME }
            .sumOf { CurrencyHelper.convert(it.amount, it.currency, cur) }
    }
    val totalOut = remember(filtered, cur) {
        filtered.filter { it.transactionType() == TransactionType.EXPENSE }
            .sumOf { CurrencyHelper.convert(it.amount, it.currency, cur) }
    }

    var toDelete by remember { mutableStateOf<FinancialTransaction?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    s.navTransactions,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                FinovaPrimaryButton(
                    text = s.add,
                    icon = Icons.Rounded.Add,
                    useInkStyle = true,
                    onClick = onAddTransaction,
                    modifier = Modifier.testTag("tx_header_add_btn")
                )
            }

            // Summary Split Pills
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (design.isDark) colors.positiveContainer else FinovaSage,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(s.income.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.positive)
                        MoneyText(CurrencyHelper.formatCompact(totalIn, cur, masked), color = colors.positive, fontSize = 15.sp)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (design.isDark) colors.negativeContainer else FinovaTerracottaWash,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(s.expenses.uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.negative)
                        MoneyText(CurrencyHelper.formatCompact(totalOut, cur, masked), color = colors.negative, fontSize = 15.sp)
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(s.t("Buscar descripción, categoría o etiqueta...", "Search description, category, or tag...")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = s.t("Limpiar", "Clear"))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(50.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = design.cardSurfaceColor,
                    unfocusedContainerColor = design.cardSurfaceColor
                ),
                modifier = Modifier.fillMaxWidth().testTag("transactions_search_input")
            )

            ScrollablePillTabs(
                tabs = listOf(s.all, s.income, s.expenses, s.transfers),
                selectedIndex = filterIndex,
                onSelect = { filterIndex = it }
            )
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                EmptyFinovaState(
                    icon = Icons.Rounded.ReceiptLong,
                    title = s.t("Sin movimientos encontrados", "No matching transactions"),
                    subtitle = s.t("Registra ingresos, gastos o transferencias entre cuentas.", "Record income, expenses, or account transfers."),
                    primaryLabel = s.t("Registrar movimiento", "Add transaction"),
                    onPrimary = onAddTransaction
                )
            }
        } else {
            val grouped = remember(filtered, data.profile.language) {
                filtered.groupBy { DateUtils.formatShortDate(it.dateMillis, data.profile.language) }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                grouped.forEach { (dateLabel, txs) ->
                    item(key = "hdr_$dateLabel") {
                        Text(
                            text = dateLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(txs, key = { it.id }) { tx ->
                        val accName = data.accounts.firstOrNull { it.id == tx.accountId }?.name ?: "Cuenta"
                        val toName = data.accounts.firstOrNull { it.id == tx.toAccountId }?.name
                        TransactionRowCard(
                            tx = tx,
                            accountName = if (toName != null) "$accName → $toName" else accName,
                            masked = masked,
                            lang = data.profile.language,
                            onDelete = { toDelete = tx }
                        )
                    }
                }
            }
        }
    }

    toDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(s.t("Eliminar movimiento", "Delete transaction")) },
            text = { Text(s.t("Se revertirá automáticamente el impacto en el saldo de la cuenta.", "The account balance impact will be automatically reversed.")) },
            confirmButton = {
                TextButton(onClick = { onDeleteTransaction(tx); toDelete = null }) {
                    Text(s.delete, color = FinovaColors.current.negative)
                }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(s.cancel) } }
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: FinancialTransaction,
    accountName: String,
    masked: Boolean,
    lang: String,
    onDelete: (() -> Unit)? = null
) {
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    val (tint, prefix) = when (tx.transactionType()) {
        TransactionType.INCOME -> colors.positive to "+"
        TransactionType.EXPENSE -> colors.negative to "-"
        TransactionType.TRANSFER -> colors.info to ""
    }

    FinovaCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(42.dp).background(tint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (tx.transactionType() == TransactionType.TRANSFER) Icons.Rounded.SwapHoriz
                    else resolveCategoryIcon(tx.category),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.description.ifBlank { tx.category },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tx.category} · $accountName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.tags.isNotEmpty() || tx.receiptUri != null || tx.recurring) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (tx.recurring) StatusBadge("Recurrente", colors.info, colors.infoContainer)
                        if (tx.receiptUri != null) StatusBadge("Recibo", colors.positive, colors.positiveContainer)
                        tx.tags.take(2).forEach { tag ->
                            StatusBadge("#$tag", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh)
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                FinovaValuePill(
                    text = "$prefix${CurrencyHelper.formatCompact(tx.amount, tx.currency, masked)}",
                    textColor = tint,
                    backgroundColor = if (design.isDark) DarkSurfaceHigh else FinovaCream,
                    fontSize = 13.sp,
                    horizontalPadding = 10.dp,
                    verticalPadding = 5.dp
                )
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionDialog(
    initialType: TransactionType,
    data: FinovaDataSnapshot,
    receiptScanResult: String?,
    onScanReceipt: (android.graphics.Bitmap) -> Unit,
    onClearReceiptScan: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (FinancialTransaction) -> Unit
) {
    val context = LocalContext.current
    val s = LocalFinovaStrings.current
    val activeAccounts = remember(data.accounts) { data.accounts.filter { !it.archived } }
    var type by remember { mutableStateOf(initialType) }
    var amountText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    var selectedAccount by remember { mutableStateOf(activeAccounts.firstOrNull()) }
    var destinationAccount by remember { mutableStateOf(activeAccounts.drop(1).firstOrNull()) }
    var recurring by remember { mutableStateOf(false) }
    var frequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
    var receiptUri by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val availableCategories = remember(type, data.customCategories) {
        val defaults = if (type == TransactionType.INCOME) DefaultCategories.incomeEs else DefaultCategories.expenseEs
        val custom = data.customCategories.filter { it.type == type.name }.map { it.name }
        (defaults + custom).distinct()
    }
    var category by remember(type) {
        mutableStateOf(if (type == TransactionType.TRANSFER) "Transferencia" else availableCategories.first())
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            receiptUri = uri.toString()
            try {
                val bmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                onScanReceipt(bmp)
            } catch (_: Exception) { }
        }
    }

    ModalBottomSheet(onDismissRequest = { onClearReceiptScan(); onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s.t("Registrar movimiento", "New transaction"), style = MaterialTheme.typography.headlineLarge)

            ScrollablePillTabs(
                tabs = listOf(s.quickIncome, s.quickExpense, s.transfers),
                selectedIndex = TransactionType.entries.indexOf(type),
                onSelect = { type = TransactionType.entries[it] }
            )

            if (activeAccounts.isEmpty()) {
                Text(
                    s.t("Primero crea una cuenta financiera para registrar movimientos.", "Create a financial account first to record transactions."),
                    color = FinovaColors.current.negative,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("${s.t("Monto", "Amount")} (${selectedAccount?.currency ?: "DOP"})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(s.t("Descripción", "Description")) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().testTag("tx_description_input")
                )

                Text(s.t("Cuenta origen", "Source account"), style = MaterialTheme.typography.labelLarge)
                ScrollablePillTabs(
                    tabs = activeAccounts.map { it.name },
                    selectedIndex = activeAccounts.indexOfFirst { it.id == selectedAccount?.id }.coerceAtLeast(0),
                    onSelect = { selectedAccount = activeAccounts[it] }
                )

                if (type == TransactionType.TRANSFER) {
                    Text(s.t("Cuenta destino", "Destination account"), style = MaterialTheme.typography.labelLarge)
                    val destOptions = activeAccounts.filter { it.id != selectedAccount?.id }
                    if (destOptions.isEmpty()) {
                        Text(s.t("Necesitas al menos 2 cuentas para transferir.", "You need at least 2 accounts to transfer."), color = FinovaColors.current.warning)
                    } else {
                        val destIdx = destOptions.indexOfFirst { it.id == destinationAccount?.id }.coerceAtLeast(0)
                        LaunchedEffect(destOptions) {
                            if (destinationAccount?.id == selectedAccount?.id || destinationAccount == null) {
                                destinationAccount = destOptions.firstOrNull()
                            }
                        }
                        ScrollablePillTabs(
                            tabs = destOptions.map { it.name },
                            selectedIndex = destIdx,
                            onSelect = { destinationAccount = destOptions[it] }
                        )
                    }
                } else {
                    Text(s.t("Categoría", "Category"), style = MaterialTheme.typography.labelLarge)
                    ScrollablePillTabs(
                        tabs = availableCategories,
                        selectedIndex = availableCategories.indexOf(category).coerceAtLeast(0),
                        onSelect = { category = availableCategories[it] }
                    )
                }

                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text(s.t("Etiquetas (separadas por coma)", "Tags (comma separated)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.t("Notas opcionales", "Optional notes")) },
                    maxLines = 2,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(s.t("Movimiento recurrente", "Recurring transaction"), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }

                if (recurring) {
                    ScrollablePillTabs(
                        tabs = RecurrenceFrequency.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                        selectedIndex = RecurrenceFrequency.entries.indexOf(frequency),
                        onSelect = { frequency = RecurrenceFrequency.entries[it] }
                    )
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (receiptUri == null) s.t("Adjuntar recibo / factura", "Attach receipt photo")
                        else s.t("Recibo adjuntado · Cambiar", "Receipt attached · Change")
                    )
                }

                if (!receiptScanResult.isNullOrBlank()) {
                    Surface(
                        color = FinovaColors.current.infoContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "IA Recibo: $receiptScanResult",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (errorText != null) {
                    Text(errorText.orEmpty(), color = FinovaColors.current.negative, style = MaterialTheme.typography.bodySmall)
                }

                FinovaPrimaryButton(
                    text = s.save,
                    useInkStyle = true,
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        val src = selectedAccount
                        when {
                            amt <= 0.0 -> errorText = s.t("Ingresa un monto válido mayor que cero.", "Enter a valid positive amount.")
                            src == null -> errorText = s.t("Selecciona una cuenta.", "Select an account.")
                            type == TransactionType.TRANSFER && (destinationAccount == null || destinationAccount?.id == src.id) ->
                                errorText = s.t("Selecciona una cuenta destino diferente.", "Select a different destination account.")
                            else -> {
                                val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(10)
                                onSave(
                                    FinancialTransaction(
                                        type = type.name,
                                        amount = amt,
                                        currency = src.currency,
                                        dateMillis = System.currentTimeMillis(),
                                        accountId = src.id,
                                        toAccountId = if (type == TransactionType.TRANSFER) destinationAccount?.id else null,
                                        category = if (type == TransactionType.TRANSFER) "Transferencia" else category,
                                        description = description.ifBlank { category },
                                        notes = notes.takeIf { it.isNotBlank() },
                                        tags = tags,
                                        receiptUri = receiptUri,
                                        recurring = recurring,
                                        frequency = if (recurring) frequency.name else null
                                    )
                                )
                                onClearReceiptScan()
                                onDismiss()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_tx_button")
                )
            }
        }
    }
}
