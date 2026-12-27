package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.sync.*
import com.example.ui.components.FinovaCard
import com.example.ui.components.ScrollablePillTabs
import com.example.ui.theme.FinovaColors
import com.example.ui.theme.FinovaDesign
import com.example.ui.theme.MoneyTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BankSyncCenterScreen(
    syncState: BankSyncState,
    data: FinovaDataSnapshot,
    onRefreshPermissions: () -> Unit,
    onUpdateBankConfig: (BankId, (BankSyncConfig) -> BankSyncConfig) -> Unit,
    onUpdateEmailConfig: (EmailProviderType, (EmailProviderConfig) -> EmailProviderConfig) -> Unit,
    onConnectEmailToken: (EmailProviderType, String, String) -> Unit,
    onDisconnectEmail: (EmailProviderType) -> Unit,
    onSyncEmailsNow: () -> Unit,
    onConfirmDetection: (DetectedTransaction) -> Unit,
    onEditDetection: (DetectedTransaction) -> Unit,
    onRejectDetection: (String) -> Unit,
    onTestLocalParser: (BankId, String, String, Boolean) -> Unit,
    onClearErrors: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isEn = data.profile.language == "en"
    val colors = FinovaColors.current
    val design = FinovaDesign.current

    var selectedSection by remember { mutableStateOf(0) }
    var editingDetection by remember { mutableStateOf<DetectedTransaction?>(null) }
    var appPickerForBank by remember { mutableStateOf<BankId?>(null) }
    var sendersDialogForBank by remember { mutableStateOf<BankSyncConfig?>(null) }
    var oauthDialogProvider by remember { mutableStateOf<EmailProviderType?>(null) }
    var showLocalParserDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onRefreshPermissions() }
    BackHandler { onClose() }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp).testTag("sync_center_back_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEn) "Bank Sync Center" else "Sincronización bancaria",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isEn) "Review before posting · Zero auto-writes" else "Revisión obligatoria · Cero registros automáticos",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshPermissions,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar estado")
                }
            }

            val tabs = listOf(
                if (isEn) "Review (${syncState.pendingDetections.size})" else "Pendientes (${syncState.pendingDetections.size})",
                if (isEn) "Banks" else "Bancos",
                if (isEn) "Email" else "Correos",
                if (isEn) "History" else "Historial"
            )
            ScrollablePillTabs(
                tabs = tabs,
                selectedIndex = selectedSection,
                onSelect = { selectedSection = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Global Status Summary Card
                item {
                    val fmt = remember { SimpleDateFormat("d MMM HH:mm", Locale.getDefault()) }
                    FinovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (syncState.notificationPermissionGranted) {
                                        if (isEn) "Notification Listener Active" else "Acceso a notificaciones activo"
                                    } else {
                                        if (isEn) "Notification Access Needed" else "Acceso a notificaciones desactivado"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (syncState.notificationPermissionGranted) colors.positive else colors.warning
                                )
                                Text(
                                    text = buildString {
                                        append(if (isEn) "Last sync: " else "Última sincronización: ")
                                        append(syncState.lastSyncMillis?.let { fmt.format(Date(it)) } ?: "—")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                syncState.lastDetected?.let { last ->
                                    Text(
                                        text = "${if (isEn) "Last detected: " else "Último detectado: "}${last.bankId.shortName} · ${last.merchantOrBeneficiary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (!syncState.notificationPermissionGranted) {
                                Button(
                                    onClick = { BankNotificationListenerService.openNotificationListenerSettings(context) },
                                    shape = RoundedCornerShape(50.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = design.accent),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(if (isEn) "Enable" else "Activar")
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SyncStatPill(
                                label = if (isEn) "Pending" else "Pendientes",
                                value = "${syncState.pendingDetections.size}",
                                color = colors.warning,
                                modifier = Modifier.weight(1f)
                            )
                            SyncStatPill(
                                label = if (isEn) "Banks" else "Bancos",
                                value = "${syncState.activeBanksCount}/4",
                                color = design.accent,
                                modifier = Modifier.weight(1f)
                            )
                            SyncStatPill(
                                label = if (isEn) "Errors" else "Errores",
                                value = "${syncState.errors.size}",
                                color = if (syncState.errors.isEmpty()) colors.positive else colors.negative,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                when (selectedSection) {
                    0 -> {
                        if (syncState.pendingDetections.isEmpty()) {
                            item {
                                FinovaCard {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = colors.positive,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Text(
                                            text = if (isEn) "No pending movements" else "No hay movimientos pendientes",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isEn)
                                                "Every detected bank alert stays here until you confirm, edit, or reject it. Balances are never modified automatically."
                                            else
                                                "Toda notificación o correo bancario aparece aquí para tu revisión. Ningún saldo cambia sin tu confirmación.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = { showLocalParserDialog = true },
                                            shape = RoundedCornerShape(50.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text(if (isEn) "Test parser locally" else "Probar extractor localmente")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(syncState.pendingDetections, key = { it.id }) { det ->
                                PendingDetectionCard(
                                    detection = det,
                                    accounts = data.accounts,
                                    isEn = isEn,
                                    onConfirm = { onConfirmDetection(det) },
                                    onEdit = { editingDetection = det },
                                    onReject = { onRejectDetection(det.id) }
                                )
                            }
                        }
                    }

                    1 -> {
                        items(syncState.bankConfigs, key = { it.bankId.name }) { cfg ->
                            FinovaCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cfg.bankId.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val verified = cfg.isVerified
                                            Surface(
                                                color = if (verified) colors.positiveContainer else colors.warningContainer,
                                                shape = RoundedCornerShape(50.dp)
                                            ) {
                                                Text(
                                                    text = if (verified) {
                                                        if (isEn) "Verified real" else "Verificado real"
                                                    } else {
                                                        if (isEn) "Unverified" else "Sin verificar en vivo"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (verified) colors.positive else colors.warning,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Switch(
                                        checked = cfg.enabled,
                                        onCheckedChange = { enabled ->
                                            onUpdateBankConfig(cfg.bankId) { it.copy(enabled = enabled) }
                                        }
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = if (cfg.packageName.isBlank()) {
                                        if (isEn) "Android app: Not selected" else "App Android: Sin seleccionar"
                                    } else {
                                        "App: ${cfg.packageName}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (cfg.allowedSenders.isEmpty()) {
                                        if (isEn) "Email senders: None configured" else "Remitentes autorizados: Sin configurar"
                                    } else {
                                        "${if (isEn) "Senders" else "Remitentes"}: ${cfg.allowedSenders.joinToString(", ")}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { appPickerForBank = cfg.bankId },
                                        shape = RoundedCornerShape(50.dp),
                                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(if (isEn) "Select app" else "Elegir app", maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { sendersDialogForBank = cfg },
                                        shape = RoundedCornerShape(50.dp),
                                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(if (isEn) "Senders" else "Remitentes", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onSyncEmailsNow,
                                    enabled = !syncState.isSyncing,
                                    shape = RoundedCornerShape(50.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = design.accent),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (syncState.isSyncing) "Sincronizando..." else "Sincronizar ahora")
                                }
                                OutlinedButton(
                                    onClick = { showLocalParserDialog = true },
                                    shape = RoundedCornerShape(50.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text("Probar texto")
                                }
                            }
                        }
                        items(syncState.emailConfigs, key = { it.provider.name }) { emailCfg ->
                            FinovaCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(emailCfg.provider.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (emailCfg.hasSecureToken) {
                                                emailCfg.connectedAccountEmail ?: "Token OAuth cifrado en Keystore"
                                            } else {
                                                emailCfg.provider.authModeLabelEs
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (emailCfg.hasSecureToken) colors.positive else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = emailCfg.enabled,
                                        onCheckedChange = { enabled ->
                                            onUpdateEmailConfig(emailCfg.provider) { it.copy(enabled = enabled) }
                                        }
                                    )
                                }
                                if (!emailCfg.lastError.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(emailCfg.lastError, style = MaterialTheme.typography.labelSmall, color = colors.negative)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (emailCfg.hasSecureToken) {
                                        OutlinedButton(
                                            onClick = { onDisconnectEmail(emailCfg.provider) },
                                            shape = RoundedCornerShape(50.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text("Desconectar")
                                        }
                                    } else if (emailCfg.provider != EmailProviderType.IMAP) {
                                        OutlinedButton(
                                            onClick = { oauthDialogProvider = emailCfg.provider },
                                            shape = RoundedCornerShape(50.dp),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text("Conectar OAuth")
                                        }
                                    } else {
                                        Text(
                                            text = "No se solicitan ni almacenan contraseñas de correo.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        if (syncState.errors.isNotEmpty()) {
                            item {
                                FinovaCard(containerColor = colors.negativeContainer.copy(alpha = 0.45f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Errores (${syncState.errors.size})", style = MaterialTheme.typography.titleSmall, color = colors.negative)
                                        TextButton(onClick = onClearErrors) { Text("Limpiar") }
                                    }
                                    syncState.errors.take(6).forEach { err ->
                                        Text(
                                            text = "• ${err.origin}: ${err.message}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.negative
                                        )
                                    }
                                }
                            }
                        }
                        if (syncState.historyDetections.isEmpty()) {
                            item {
                                Text(
                                    text = if (isEn) "No processed detections yet." else "Aún no hay detecciones procesadas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        } else {
                            items(syncState.historyDetections, key = { it.id }) { det ->
                                FinovaCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${det.bankId.shortName} · ${det.merchantOrBeneficiary}", style = MaterialTheme.typography.titleSmall)
                                            Text("${det.source.labelEs} · ${det.status.labelEs}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        val amt = det.amount?.let { CurrencyHelper.format(it, det.currency) } ?: "—"
                                        Text(amt, style = MoneyTextStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Installed Apps Picker (no invented bank package IDs!)
    appPickerForBank?.let { bankId ->
        val installedApps = remember(context) { BankSyncHub.listInstalledApps(context) }
        var search by remember { mutableStateOf("") }
        val filtered = remember(installedApps, search) {
            if (search.isBlank()) installedApps
            else installedApps.filter {
                it.appLabel.contains(search, ignoreCase = true) || it.packageName.contains(search, ignoreCase = true)
            }
        }
        AlertDialog(
            onDismissRequest = { appPickerForBank = null },
            title = { Text("Elegir app de ${bankId.shortName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Buscar app instalada...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(filtered.take(40), key = { it.packageName }) { app ->
                            ListItem(
                                headlineContent = { Text(app.appLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(app.packageName, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.clickable {
                                    onUpdateBankConfig(bankId) { it.copy(packageName = app.packageName, enabled = true) }
                                    appPickerForBank = null
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { appPickerForBank = null }) { Text("Cerrar") }
            }
        )
    }

    // Senders Configuration Dialog
    sendersDialogForBank?.let { cfg ->
        var text by remember(cfg.bankId) { mutableStateOf(cfg.allowedSenders.joinToString(", ")) }
        AlertDialog(
            onDismissRequest = { sendersDialogForBank = null },
            title = { Text("Remitentes de ${cfg.bankId.shortName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Escribe correos o dominios separados por coma (ej. notificaciones@banco.com).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val list = text.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    onUpdateBankConfig(cfg.bankId) { it.copy(allowedSenders = list) }
                    sendersDialogForBank = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { sendersDialogForBank = null }) { Text("Cancelar") }
            }
        )
    }

    // OAuth Token Connect Dialog (never asks for email password!)
    oauthDialogProvider?.let { provider ->
        var email by remember { mutableStateOf("") }
        var token by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { oauthDialogProvider = null },
            title = { Text("Conectar ${provider.shortLabel} (OAuth 2.0)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "El token OAuth se cifra con Android Keystore. Nunca ingreses tu contraseña de correo.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Correo autorizado") }, singleLine = true)
                    OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Token OAuth Bearer (solo lectura)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (token.isNotBlank()) {
                            onConnectEmailToken(provider, email, token)
                            oauthDialogProvider = null
                        }
                    }
                ) { Text("Conectar") }
            },
            dismissButton = { TextButton(onClick = { oauthDialogProvider = null }) { Text("Cancelar") } }
        )
    }

    // Local Parser Verification Dialog (honest testing without fake data)
    if (showLocalParserDialog) {
        var selBank by remember { mutableStateOf(BankId.POPULAR) }
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var isEmail by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showLocalParserDialog = false },
            title = { Text("Probar extractor local") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScrollablePillTabs(
                        tabs = BankId.entries.map { it.shortName },
                        selectedIndex = BankId.entries.indexOf(selBank),
                        onSelect = { selBank = BankId.entries[it] }
                    )
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título / Asunto") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Texto de la alerta bancaria") }, minLines = 2)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isEmail, onCheckedChange = { isEmail = it })
                        Text("Simular origen correo", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onTestLocalParser(selBank, title, body, isEmail)
                    showLocalParserDialog = false
                }) { Text("Analizar") }
            },
            dismissButton = { TextButton(onClick = { showLocalParserDialog = false }) { Text("Cancelar") } }
        )
    }

    // Edit Pending Detection Dialog before confirming
    editingDetection?.let { det ->
        var amountTxt by remember(det.id) { mutableStateOf(det.amount?.toString().orEmpty()) }
        var merchant by remember(det.id) { mutableStateOf(det.merchantOrBeneficiary) }
        var category by remember(det.id) { mutableStateOf(det.category) }
        var opType by remember(det.id) { mutableStateOf(det.operationType) }
        var accountId by remember(det.id) {
            mutableStateOf(det.relatedAccountId ?: data.accounts.firstOrNull { !it.archived }?.id.orEmpty())
        }
        var toAccountId by remember(det.id) { mutableStateOf(det.toAccountId.orEmpty()) }

        AlertDialog(
            onDismissRequest = { editingDetection = null },
            title = { Text("Editar movimiento detectado") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountTxt, onValueChange = { amountTxt = it }, label = { Text("Monto (${det.currency})") }, singleLine = true)
                    OutlinedTextField(value = merchant, onValueChange = { merchant = it }, label = { Text("Comercio / Beneficiario") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Categoría") }, singleLine = true)
                    ScrollablePillTabs(
                        tabs = listOf("Gasto", "Ingreso", "Transferencia"),
                        selectedIndex = when (opType) {
                            DetectedOperationType.INCOME -> 1
                            DetectedOperationType.TRANSFER -> 2
                            else -> 0
                        },
                        onSelect = { idx ->
                            opType = when (idx) {
                                1 -> DetectedOperationType.INCOME
                                2 -> DetectedOperationType.TRANSFER
                                else -> DetectedOperationType.EXPENSE
                            }
                        }
                    )
                    if (opType == DetectedOperationType.TRANSFER && data.accounts.size >= 2) {
                        val active = data.accounts.filter { !it.archived }
                        Text("Cuenta destino:", style = MaterialTheme.typography.labelSmall)
                        ScrollablePillTabs(
                            tabs = active.map { it.name },
                            selectedIndex = active.indexOfFirst { it.id == toAccountId }.coerceAtLeast(0),
                            onSelect = { toAccountId = active[it].id }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val parsedAmt = amountTxt.replace(",", "").toDoubleOrNull()
                    val updated = det.copy(
                        amount = parsedAmt,
                        merchantOrBeneficiary = merchant.trim(),
                        category = category.trim().ifBlank { "Otros" },
                        operationType = opType,
                        relatedAccountId = accountId.ifBlank { null },
                        toAccountId = toAccountId.ifBlank { null }
                    )
                    onEditDetection(updated)
                    editingDetection = null
                }) { Text("Guardar cambios") }
            },
            dismissButton = { TextButton(onClick = { editingDetection = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun PendingDetectionCard(
    detection: DetectedTransaction,
    accounts: List<FinancialAccount>,
    isEn: Boolean,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onReject: () -> Unit
) {
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    val accName = accounts.firstOrNull { it.id == detection.relatedAccountId }?.name
        ?: accounts.firstOrNull { !it.archived }?.name ?: "—"

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (detection.incomplete || detection.isReversal) colors.warning else design.accent.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth().testTag("pending_detection_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(detection.bankId.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${detection.source.labelEs} · ${DateUtils.formatShortDate(detection.dateMillis, if (isEn) "en" else "es")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val amtStr = detection.amount?.let { CurrencyHelper.format(it, detection.currency) } ?: "Incompleto"
                Text(
                    text = amtStr,
                    style = MoneyTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                    color = if (detection.amount == null) colors.warning else MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${detection.operationType.labelEs} · ${detection.merchantOrBeneficiary}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text("Cuenta relacionada: $accName", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    detection.bankReference?.let {
                        Text("Ref.: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (detection.incomplete) {
                        Text("Datos incompletos: pulsa Editar antes de confirmar.", style = MaterialTheme.typography.labelSmall, color = colors.warning)
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.negative),
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) { Text("Rechazar", maxLines = 1) }
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.weight(0.9f).defaultMinSize(minHeight = 48.dp)
                ) { Text("Editar", maxLines = 1) }
                Button(
                    onClick = onConfirm,
                    enabled = !detection.incomplete && detection.amount != null,
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = design.accent),
                    modifier = Modifier.weight(1.1f).defaultMinSize(minHeight = 48.dp)
                ) { Text("Confirmar", maxLines = 1, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun SyncStatPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MoneyTextStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold), color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}
