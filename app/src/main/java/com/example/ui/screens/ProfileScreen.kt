package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun ProfileScreen(
    data: FinovaDataSnapshot,
    isGuestMode: Boolean,
    onUpdateProfile: (Map<String, Any?>, String) -> Unit,
    onAddCustomCategory: (CustomCategory) -> Unit,
    onLoadDemo: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenAiSettings: () -> Unit = {},
    onOpenBankSync: () -> Unit = {},
    pendingSyncCount: Int = 0,
    onOpenReports: () -> Unit,
    onOpenCalculator: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val s = LocalFinovaStrings.current
    val profile = data.profile
    val design = FinovaDesign.current
    val colors = FinovaColors.current

    var pinEnabled by remember { mutableStateOf(SecurityUtils.isLockEnabled(context)) }
    var bioEnabled by remember { mutableStateOf(SecurityUtils.isBiometricEnabled(context)) }
    var pinInput by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var newCatName by remember { mutableStateOf("") }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            FinovaNotifier.sendAlert(
                context,
                1001,
                "Finova",
                s.t("Alertas inteligentes activadas correctamente.", "Smart alerts enabled.")
            )
        }
    }

    val displayName = profile.displayName.ifBlank {
        if (isGuestMode) s.t("Invitado", "Guest") else "Finova User"
    }
    val initial = displayName.firstOrNull()?.uppercase() ?: "F"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = s.navProfile,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Signature Forest Green Identity Hero
        item {
            FinovaHeroSurface(
                baseColor = design.heroPrimarySurface,
                highlightColor = FinovaEmeraldBrand,
                cornerRadius = 30.dp,
                contentPadding = PaddingValues(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(FinovaWhite),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.headlineMedium,
                            color = FinovaForest,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isGuestMode) s.t("Modo local sin cuenta", "Local guest mode")
                            else s.t("Sincronización segura en la nube", "Secure cloud sync"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FinovaValuePill(
                        text = profile.primaryCurrency.ifBlank { "DOP" },
                        textColor = FinovaForest,
                        fontSize = 12.sp,
                        horizontalPadding = 12.dp,
                        verticalPadding = 6.dp
                    )
                }
                Spacer(Modifier.height(16.dp))
                Surface(
                    onClick = onOpenAppearance,
                    color = FinovaWhite,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("profile_open_appearance_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = FinovaInk,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = s.t("Apariencia y personalización", "Appearance & personalization"),
                            style = MaterialTheme.typography.labelLarge,
                            color = FinovaInk,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Quick Financial Tools Bento
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ProfileToolTile(
                    icon = Icons.Rounded.PictureAsPdf,
                    title = s.t("Informes", "Reports"),
                    subtitle = "PDF / CSV",
                    iconBg = FinovaSage,
                    iconTint = FinovaForest,
                    onClick = onOpenReports,
                    modifier = Modifier.weight(1f).testTag("profile_reports_btn")
                )
                ProfileToolTile(
                    icon = Icons.Rounded.Calculate,
                    title = s.t("Calculadora", "Calculator"),
                    subtitle = s.t("Cuotas y FX", "Loans & FX"),
                    iconBg = FinovaTerracottaWash,
                    iconTint = FinovaTerracotta,
                    onClick = onOpenCalculator,
                    modifier = Modifier.weight(1f).testTag("profile_calc_btn")
                )
            }
        }

        // FINOVA AI Settings Shortcut
        item {
            FinovaCard(
                onClick = onOpenAiSettings,
                modifier = Modifier.testTag("profile_ai_settings_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(FinovaSage, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = FinovaForest,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FINOVA AI",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = s.t(
                                "Modelo Gemini, límites, diagnóstico y errores",
                                "Gemini model, limits, diagnostics & error log"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // FINOVA Bank Sync & Email Sync Shortcut
        item {
            FinovaCard(
                onClick = onOpenBankSync,
                modifier = Modifier.testTag("profile_bank_sync_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(FinovaTerracottaWash, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = FinovaTerracotta,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.t("Sincronización bancaria", "Bank sync"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = s.t(
                                "Notificaciones, correo y revisión obligatoria",
                                "Notifications, email & mandatory review"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (pendingSyncCount > 0) {
                        Surface(
                            color = colors.terracotta,
                            shape = RoundedCornerShape(50.dp)
                        ) {
                            Text(
                                text = "$pendingSyncCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick Appearance Mode Switcher
        item {
            FinovaCard {
                SectionHeader(title = s.t("Modo visual", "Theme mode"))
                Spacer(Modifier.height(10.dp))
                val modes = listOf(
                    "LIGHT" to s.t("Claro", "Light"),
                    "DARK" to s.t("Oscuro", "Dark"),
                    "SYSTEM" to s.t("Sistema", "System")
                )
                ScrollablePillTabs(
                    tabs = modes.map { it.second },
                    selectedIndex = modes.indexOfFirst { it.first == profile.themeMode }.coerceAtLeast(0),
                    onSelect = {
                        onUpdateProfile(
                            mapOf("themeMode" to modes[it].first),
                            s.t("Tema actualizado", "Theme updated")
                        )
                    }
                )
            }
        }

        // Currency & Language
        item {
            FinovaCard {
                SectionHeader(title = s.t("Moneda e idioma", "Currency & language"))
                Spacer(Modifier.height(10.dp))
                Text(
                    s.t("Moneda principal", "Primary currency"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                ScrollablePillTabs(
                    tabs = CurrencyHelper.supportedCurrencies,
                    selectedIndex = CurrencyHelper.supportedCurrencies.indexOf(profile.primaryCurrency).coerceAtLeast(0),
                    onSelect = {
                        onUpdateProfile(
                            mapOf("primaryCurrency" to CurrencyHelper.supportedCurrencies[it]),
                            s.t("Moneda actualizada", "Currency updated")
                        )
                    }
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    s.t("Idioma", "Language"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                val langs = listOf("es" to "Español", "en" to "English")
                ScrollablePillTabs(
                    tabs = langs.map { it.second },
                    selectedIndex = langs.indexOfFirst { it.first == profile.language }.coerceAtLeast(0),
                    onSelect = { onUpdateProfile(mapOf("language" to langs[it].first), "") }
                )
            }
        }

        // Security & Notifications
        item {
            FinovaCard {
                SectionHeader(title = s.t("Seguridad y alertas", "Security & alerts"))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = design.accent)
                        Text(s.t("Bloqueo con PIN", "PIN Lock"), style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(
                        checked = pinEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                showPinDialog = true
                            } else {
                                SecurityUtils.clearPinLocally(context)
                                pinEnabled = false
                                bioEnabled = false
                            }
                        }
                    )
                }
                if (pinEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = design.accent)
                            Text(s.t("Desbloqueo biométrico", "Biometric unlock"), style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = bioEnabled,
                            onCheckedChange = {
                                bioEnabled = it
                                SecurityUtils.setBiometricEnabled(context, it)
                                onUpdateProfile(mapOf("biometricsEnabled" to it), "")
                            }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= 33) {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            FinovaNotifier.sendAlert(
                                context,
                                1001,
                                "Finova",
                                s.t("Alertas inteligentes listas.", "Smart alerts ready.")
                            )
                        }
                    },
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.t("Activar notificaciones inteligentes", "Enable smart notifications"))
                }
            }
        }

        // Custom Category
        item {
            FinovaCard {
                SectionHeader(title = s.t("Categoría personalizada", "Custom category"))
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newCatName,
                        onValueChange = { newCatName = it },
                        placeholder = { Text(s.t("Ej. Mascotas, Gym", "e.g. Pets, Gym")) },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.weight(1f)
                    )
                    FinovaPrimaryButton(
                        text = s.add,
                        onClick = {
                            if (newCatName.isNotBlank()) {
                                onAddCustomCategory(CustomCategory(name = newCatName.trim(), type = "EXPENSE"))
                                newCatName = ""
                            }
                        },
                        useInkStyle = true
                    )
                }
            }
        }

        // Backup & Demo
        item {
            FinovaCard {
                SectionHeader(title = s.t("Datos y respaldo", "Data & backup"))
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val file = ReportExporter.exportBackupJson(context, data)
                            ReportExporter.shareFile(
                                context,
                                file,
                                "application/json",
                                s.t("Respaldo JSON Finova", "Finova JSON backup")
                            )
                        },
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.t("Respaldo JSON", "JSON backup"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            onLoadDemo()
                            Toast.makeText(
                                context,
                                s.t("Cargando ejemplo DOP...", "Loading DOP sample..."),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.t("Datos demo", "Demo data"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Sign In / Sign Out Action
        item {
            if (isGuestMode) {
                FinovaPrimaryButton(
                    text = s.signInGoogle,
                    icon = Icons.Rounded.AccountCircle,
                    onClick = onSignOut,
                    useInkStyle = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_signin_btn")
                )
            } else {
                Button(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.negativeContainer,
                        contentColor = colors.negative
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("profile_signout_btn")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(s.t("Cerrar sesión", "Sign out"), fontWeight = FontWeight.Bold)
                }
            }
        }

        item { Spacer(Modifier.height(104.dp)) }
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
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("PIN") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pinInput.length == 4) {
                        val (hash, salt) = SecurityUtils.savePinLocally(context, pinInput)
                        pinEnabled = true
                        onUpdateProfile(
                            mapOf("pinHash" to hash, "pinSalt" to salt),
                            s.t("PIN activado", "PIN enabled")
                        )
                        pinInput = ""
                        showPinDialog = false
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(s.cancel) } }
        )
    }
}

@Composable
private fun ProfileToolTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FinovaCard(onClick = onClick, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
