package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.ui.components.FinovaCard
import com.example.ui.components.MoneyText
import com.example.ui.components.ScrollablePillTabs
import com.example.ui.theme.FinovaColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsExportSheet(
    data: FinovaDataSnapshot,
    report: FinancialHealthReport,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalFinovaStrings.current
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s.t("Informes y Exportación", "Reports & Export"), style = MaterialTheme.typography.headlineMedium)

            FinovaCard {
                Text(s.t("Resumen Ejecutivo ($cur)", "Executive Summary ($cur)"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text("${s.netWorth}: ${CurrencyHelper.format(report.totalNetWorth, cur, masked)}", style = MaterialTheme.typography.bodySmall)
                Text("${s.income}: ${CurrencyHelper.format(report.periodIncome, cur, masked)}", style = MaterialTheme.typography.bodySmall)
                Text("${s.expenses}: ${CurrencyHelper.format(report.periodExpenses, cur, masked)}", style = MaterialTheme.typography.bodySmall)
                Text("${s.debts}: ${CurrencyHelper.format(report.totalDebt, cur, masked)}", style = MaterialTheme.typography.bodySmall)
                Text("${s.savings}: ${CurrencyHelper.format(report.totalSavingsGoals, cur, masked)}", style = MaterialTheme.typography.bodySmall)
                Text("${s.t("Flujo de efectivo", "Cashflow")}: ${CurrencyHelper.format(report.availableCashflow, cur, masked)}", style = MaterialTheme.typography.bodySmall)
            }

            Button(
                onClick = {
                    val file = ReportExporter.exportPdf(context, data, report)
                    ReportExporter.shareFile(context, file, "application/pdf", s.t("Compartir informe PDF", "Share PDF report"))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.t("Exportar Informe a PDF", "Export PDF Report"))
            }

            OutlinedButton(
                onClick = {
                    val file = ReportExporter.exportCsv(context, data)
                    ReportExporter.shareFile(context, file, "text/csv", s.t("Compartir Excel / CSV", "Share Excel / CSV"))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.t("Exportar Movimientos a Excel (CSV)", "Export Transactions (CSV/Excel)"))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialCalculatorSheet(
    primaryCurrency: String,
    onDismiss: () -> Unit
) {
    val s = LocalFinovaStrings.current
    var mode by remember { mutableStateOf(0) } // 0=Loan, 1=Compound Savings, 2=Currency FX

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(s.t("Calculadora Financiera", "Financial Calculator"), style = MaterialTheme.typography.headlineMedium)
            ScrollablePillTabs(
                tabs = listOf(s.t("Préstamo", "Loan"), s.t("Interés compuesto", "Compound"), s.t("Conversor FX", "FX Converter")),
                selectedIndex = mode,
                onSelect = { mode = it }
            )

            when (mode) {
                0 -> {
                    var amount by remember { mutableStateOf("500000") }
                    var rate by remember { mutableStateOf("14.0") }
                    var months by remember { mutableStateOf("48") }
                    val p = amount.toDoubleOrNull() ?: 0.0
                    val r = rate.toDoubleOrNull() ?: 0.0
                    val n = (months.toIntOrNull() ?: 12).coerceAtLeast(1)
                    val monthly = FinancialEngine.calculateMonthlyPayment(p, r, n, AmortizationMethod.FRENCH)
                    val total = monthly * n
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Capital ($primaryCurrency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rate, onValueChange = { rate = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Tasa anual (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = months, onValueChange = { months = it.filter { c -> c.isDigit() } }, label = { Text("Plazo (meses)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    FinovaCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                        Text(s.t("Cuota mensual estimada", "Estimated monthly payment"), style = MaterialTheme.typography.labelSmall)
                        MoneyText(CurrencyHelper.format(monthly, primaryCurrency), fontSize = 22.sp, color = FinovaColors.current.positive)
                        Text("Intereses totales: ${CurrencyHelper.format((total - p).coerceAtLeast(0.0), primaryCurrency)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                1 -> {
                    var monthly by remember { mutableStateOf("10000") }
                    var rate by remember { mutableStateOf("8.5") }
                    var years by remember { mutableStateOf("5") }
                    val (contrib, fv) = FinancialEngine.computeCompoundSavings(monthly.toDoubleOrNull() ?: 0.0, rate.toDoubleOrNull() ?: 0.0, (years.toIntOrNull() ?: 1).coerceAtLeast(1))
                    OutlinedTextField(value = monthly, onValueChange = { monthly = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Aporte mensual ($primaryCurrency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rate, onValueChange = { rate = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Rendimiento anual est. (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = years, onValueChange = { years = it.filter { c -> c.isDigit() } }, label = { Text("Años") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
                    FinovaCard(containerColor = FinovaColors.current.infoContainer.copy(alpha = 0.45f)) {
                        Text(s.t("Proyección estimada (no garantizada)", "Estimated projection (not guaranteed)"), style = MaterialTheme.typography.labelSmall)
                        MoneyText(CurrencyHelper.format(fv, primaryCurrency), fontSize = 22.sp, color = FinovaColors.current.info)
                        Text("Aportado: ${CurrencyHelper.format(contrib, primaryCurrency)} · Interés est.: ${CurrencyHelper.format((fv - contrib).coerceAtLeast(0.0), primaryCurrency)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                else -> {
                    var amount by remember { mutableStateOf("100") }
                    var from by remember { mutableStateOf("USD") }
                    var to by remember { mutableStateOf("DOP") }
                    val converted = CurrencyHelper.convert(amount.toDoubleOrNull() ?: 0.0, from, to)
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(s.t("Monto", "Amount")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("De:", style = MaterialTheme.typography.labelSmall)
                    ScrollablePillTabs(CurrencyHelper.supportedCurrencies, CurrencyHelper.supportedCurrencies.indexOf(from).coerceAtLeast(0), { from = CurrencyHelper.supportedCurrencies[it] })
                    Text("A:", style = MaterialTheme.typography.labelSmall)
                    ScrollablePillTabs(CurrencyHelper.supportedCurrencies, CurrencyHelper.supportedCurrencies.indexOf(to).coerceAtLeast(0), { to = CurrencyHelper.supportedCurrencies[it] })
                    FinovaCard {
                        MoneyText(CurrencyHelper.format(converted, to), fontSize = 22.sp, color = FinovaColors.current.positive)
                        Text(s.t("Tasa de referencia local (1 USD = RD$60.50).", "Local reference rate (1 USD = RD$60.50)."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    data: FinovaDataSnapshot,
    onUpdateProfile: (Map<String, Any?>, String) -> Unit,
    onAddCustomCategory: (CustomCategory) -> Unit,
    onLoadDemo: () -> Unit,
    onOpenAppearance: () -> Unit,
    isGuestMode: Boolean = false,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val s = LocalFinovaStrings.current
    val profile = data.profile
    var pinEnabled by remember { mutableStateOf(SecurityUtils.isLockEnabled(context)) }
    var bioEnabled by remember { mutableStateOf(SecurityUtils.isBiometricEnabled(context)) }
    var pinInput by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var newCatName by remember { mutableStateOf("") }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            FinovaNotifier.sendAlert(context, 1001, "Finova", s.t("Alertas inteligentes activadas correctamente.", "Smart alerts enabled."))
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(s.t("Ajustes y Seguridad", "Settings & Security"), style = MaterialTheme.typography.headlineMedium)

            if (isGuestMode) {
                FinovaCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                s.t("Modo local sin cuenta", "Local guest mode"),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                s.t(
                                    "Tus datos se guardan solo en este dispositivo. Inicia sesión con Google para sincronizar en la nube.",
                                    "Your data is stored only on this device. Sign in with Google for cloud sync."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Theme Mode & Full Studio
            FinovaCard {
                Text(s.t("Apariencia y personalización", "Appearance & personalization"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                val modes = listOf("DARK" to s.t("Oscuro", "Dark"), "LIGHT" to s.t("Claro", "Light"), "SYSTEM" to s.t("Sistema", "System"))
                ScrollablePillTabs(
                    tabs = modes.map { it.second },
                    selectedIndex = modes.indexOfFirst { it.first == profile.themeMode }.coerceAtLeast(0),
                    onSelect = { onUpdateProfile(mapOf("themeMode" to modes[it].first), s.t("Tema actualizado", "Theme updated")) }
                )
                Spacer(Modifier.height(10.dp))
                com.example.ui.components.FinovaPrimaryButton(
                    text = s.t("Personalizar estilo, cristal y color", "Customize style, glass & color"),
                    icon = Icons.Rounded.Palette,
                    onClick = { onDismiss(); onOpenAppearance() },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Currency & Language
            FinovaCard {
                Text(s.t("Moneda principal", "Primary currency"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                ScrollablePillTabs(
                    tabs = CurrencyHelper.supportedCurrencies,
                    selectedIndex = CurrencyHelper.supportedCurrencies.indexOf(profile.primaryCurrency).coerceAtLeast(0),
                    onSelect = { onUpdateProfile(mapOf("primaryCurrency" to CurrencyHelper.supportedCurrencies[it]), s.t("Moneda actualizada", "Currency updated")) }
                )
                Spacer(Modifier.height(10.dp))
                Text(s.t("Idioma", "Language"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                val langs = listOf("es" to "Español", "en" to "English")
                ScrollablePillTabs(
                    tabs = langs.map { it.second },
                    selectedIndex = langs.indexOfFirst { it.first == profile.language }.coerceAtLeast(0),
                    onSelect = { onUpdateProfile(mapOf("language" to langs[it].first), "") }
                )
            }

            // Security & Privacy
            FinovaCard {
                Text(s.t("Seguridad y Privacidad", "Security & Privacy"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(s.t("Bloqueo con PIN", "PIN Lock"), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = pinEnabled, onCheckedChange = { enable ->
                        if (enable) {
                            showPinDialog = true
                        } else {
                            SecurityUtils.clearPinLocally(context)
                            pinEnabled = false
                            bioEnabled = false
                        }
                    })
                }
                if (pinEnabled) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.t("Desbloqueo biométrico", "Biometric unlock"), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = bioEnabled, onCheckedChange = {
                            bioEnabled = it
                            SecurityUtils.setBiometricEnabled(context, it)
                            onUpdateProfile(mapOf("biometricsEnabled" to it), "")
                        })
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        else FinovaNotifier.sendAlert(context, 1001, "Finova", s.t("Alertas inteligentes listas.", "Smart alerts ready."))
                    },
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.t("Activar notificaciones inteligentes", "Enable smart notifications"))
                }
            }

            // Custom category
            FinovaCard {
                Text(s.t("Categoría personalizada", "Custom category"), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newCatName,
                        onValueChange = { newCatName = it },
                        placeholder = { Text(s.t("Ej. Mascotas, Gym", "e.g. Pets, Gym")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (newCatName.isNotBlank()) {
                                onAddCustomCategory(CustomCategory(name = newCatName.trim(), type = "EXPENSE"))
                                newCatName = ""
                            }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) { Text(s.add) }
                }
            }

            // Backup & Demo & Sign Out
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val file = ReportExporter.exportBackupJson(context, data)
                        ReportExporter.shareFile(context, file, "application/json", s.t("Respaldo JSON Finova", "Finova JSON backup"))
                    },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(s.t("Respaldo", "Backup"))
                }
                OutlinedButton(
                    onClick = {
                        onLoadDemo()
                        Toast.makeText(context, s.t("Cargando ejemplo DOP...", "Loading DOP sample..."), Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(s.t("Datos demo", "Demo data"))
                }
            }

            if (isGuestMode) {
                Button(
                    onClick = { onDismiss(); onSignOut() },
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.signInGoogle)
                }
            } else {
                Button(
                    onClick = { onDismiss(); onSignOut() },
                    colors = ButtonDefaults.buttonColors(containerColor = FinovaColors.current.negativeContainer, contentColor = FinovaColors.current.negative),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.t("Cerrar sesión", "Sign out"))
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(s.t("Configurar PIN de 4 dígitos", "Set 4-digit PIN")) },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 4) pinInput = it.filter { c -> c.isDigit() } },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    label = { Text("PIN") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pinInput.length == 4) {
                        val (hash, salt) = SecurityUtils.savePinLocally(context, pinInput)
                        pinEnabled = true
                        onUpdateProfile(mapOf("pinHash" to hash, "pinSalt" to salt), s.t("PIN activado", "PIN enabled"))
                        pinInput = ""
                        showPinDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(s.cancel) } }
        )
    }
}
