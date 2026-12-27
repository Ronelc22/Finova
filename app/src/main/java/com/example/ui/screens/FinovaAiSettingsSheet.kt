package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.ui.components.FinovaCard
import com.example.ui.theme.FinovaColors
import com.example.ui.theme.FinovaDesign
import com.example.ui.theme.MoneyTextStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinovaAiSettingsSheet(
    config: AiConfigState,
    language: String,
    onSelectModel: (AiModelOption) -> Unit,
    onSelectDailyLimit: (Int) -> Unit,
    onTestConnection: () -> Unit,
    onClearErrors: () -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val isEn = language == "en"
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    var showConfirmClearChat by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEn) "FINOVA AI Settings" else "Ajustes de FINOVA AI",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (isEn) "Provider, model, limits & diagnostics" else "Proveedor, modelo, límites y diagnóstico",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = if (isEn) "Close" else "Cerrar")
                    }
                }
            }

            // Provider & App Check badge
            item {
                FinovaCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(colors.positiveContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = colors.positive)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Google Gemini",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isEn)
                                    "Firebase AI Logic · App Check active · No API key stored on device"
                                else
                                    "Firebase AI Logic · App Check activo · Sin API Key en la app",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val (statusLabel, statusBg, statusFg) = when (config.connectionStatus) {
                        AiConnectionStatus.CONNECTED -> Triple(
                            config.lastTestLatencyMs?.let {
                                if (isEn) "Connected · ${it} ms" else "Conectado · ${it} ms"
                            } ?: if (isEn) "Connected" else "Conectado",
                            colors.positiveContainer,
                            colors.positive
                        )
                        AiConnectionStatus.CHECKING -> Triple(
                            if (isEn) "Checking..." else "Probando...",
                            colors.infoContainer,
                            colors.info
                        )
                        AiConnectionStatus.ERROR -> Triple(
                            if (isEn) "Connection error" else "Error de conexión",
                            colors.negativeContainer,
                            colors.negative
                        )
                        AiConnectionStatus.UNKNOWN -> Triple(
                            if (isEn) "Ready to test" else "Listo para probar",
                            MaterialTheme.colorScheme.surfaceVariant,
                            MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(color = statusBg, shape = RoundedCornerShape(50.dp)) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Button(
                            onClick = onTestConnection,
                            enabled = config.connectionStatus != AiConnectionStatus.CHECKING,
                            shape = RoundedCornerShape(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = design.accent,
                                contentColor = design.onAccent
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_test_connection_btn")
                        ) {
                            Icon(Icons.Rounded.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isEn) "Test" else "Probar conexión")
                        }
                    }
                    if (!config.lastTestMessage.isNullOrBlank() && config.connectionStatus == AiConnectionStatus.ERROR) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = config.lastTestMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.negative
                        )
                    }
                }
            }

            // Model selector
            item {
                FinovaCard {
                    Text(
                        text = if (isEn) "Active Gemini Model" else "Modelo Gemini activo",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AiModelOption.entries.forEach { model ->
                            val selected = model == config.selectedModel
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) design.accentContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = if (selected) BorderStroke(1.5.dp, design.accent) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 56.dp)
                                    .clickable { onSelectModel(model) }
                                    .testTag("ai_model_${model.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { onSelectModel(model) },
                                        colors = RadioButtonDefaults.colors(selectedColor = design.accent)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isEn) model.labelEn else model.labelEs,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (isEn) model.descEn else model.descEs,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Usage & daily limits
            item {
                FinovaCard {
                    Text(
                        text = if (isEn) "Usage & Daily Limit" else "Consumo y límite diario",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    val ratio = (config.dailyUsed.toFloat() / config.dailyLimit.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isEn) "Today" else "Hoy",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${config.dailyUsed} / ${config.dailyLimit}",
                            style = MoneyTextStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            color = if (config.isLimitReached) colors.negative else design.accent
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = if (config.isLimitReached) colors.negative else design.accent,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isEn) "This month: ${config.monthlyUsed} queries"
                        else "Este mes: ${config.monthlyUsed} consultas",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    val limitOptions = listOf(10, 25, 50, 100, 200)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        limitOptions.forEach { limit ->
                            val isSel = config.dailyLimit == limit
                            FilterChip(
                                selected = isSel,
                                onClick = { onSelectDailyLimit(limit) },
                                label = { Text("$limit", maxLines = 1) },
                                modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                            )
                        }
                    }
                }
            }

            // Speed & routing telemetry
            item {
                FinovaCard {
                    Text(
                        text = if (isEn) "Speed & Routing Telemetry" else "Velocidad y enrutamiento",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = colors.positiveContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (isEn) "Local fast path" else "Ruta local rápida",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.positive,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${config.localHitsCount}",
                                    style = MoneyTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = config.lastLocalLatencyMs?.let { "${it} ms" }
                                        ?: if (isEn) "No hits yet" else "Sin registros",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            color = colors.infoContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Gemini Stream",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.info,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${config.geminiHitsCount}",
                                    style = MoneyTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val ttft = config.lastFirstTokenMs?.let { "TTFT ${it} ms" }
                                val total = config.lastTotalLatencyMs?.let { "Total ${it} ms" }
                                Text(
                                    text = listOfNotNull(ttft, total).joinToString(" · ")
                                        .ifBlank { if (isEn) "No calls yet" else "Sin registros" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }

            // Error log
            item {
                FinovaCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEn) "Error Log (${config.errorLog.size})" else "Registro de errores (${config.errorLog.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (config.errorLog.isNotEmpty()) {
                            TextButton(
                                onClick = onClearErrors,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (isEn) "Clear" else "Limpiar")
                            }
                        }
                    }
                    if (config.errorLog.isEmpty()) {
                        Text(
                            text = if (isEn) "No recent errors recorded." else "Sin errores recientes registrados.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val fmt = remember { SimpleDateFormat("d MMM HH:mm", Locale.getDefault()) }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            config.errorLog.take(6).forEach { entry ->
                                Surface(
                                    color = colors.negativeContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = entry.modelId,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.negative,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = fmt.format(Date(entry.timestampMillis)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = entry.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Clear chat history
            item {
                OutlinedButton(
                    onClick = { showConfirmClearChat = true },
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.negative),
                    border = BorderStroke(1.dp, colors.negative.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("ai_clear_history_btn")
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isEn) "Clear conversation history" else "Limpiar historial de chat")
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showConfirmClearChat) {
        AlertDialog(
            onDismissRequest = { showConfirmClearChat = false },
            title = { Text(if (isEn) "Clear chat history?" else "¿Limpiar historial de FINOVA AI?") },
            text = {
                Text(
                    if (isEn) "All saved messages will be deleted. Your financial records stay intact."
                    else "Se eliminarán los mensajes guardados. Tus movimientos, cuentas y presupuestos no se verán afectados."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmClearChat = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.negative)
                ) {
                    Text(if (isEn) "Delete" else "Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmClearChat = false }) {
                    Text(if (isEn) "Cancel" else "Cancelar")
                }
            }
        )
    }
}
