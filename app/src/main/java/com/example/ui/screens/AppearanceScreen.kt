package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.*
import com.example.ui.components.*
import com.example.ui.theme.FinovaAmbientBackdrop
import com.example.ui.theme.FinovaColors
import com.example.ui.theme.FinovaDesign
import com.example.ui.theme.FinovaTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    currentConfig: AppearanceConfig,
    onApply: (AppearanceConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalFinovaStrings.current
    var draft by remember(currentConfig) { mutableStateOf(currentConfig) }
    var showColorPicker by remember { mutableStateOf(false) }

    BackHandler { onDismiss() }

    val hasChanges = draft != currentConfig

    // Wrap the entire studio in the live draft theme so the user feels changes immediately while previewing
    FinovaTheme(appearance = draft) {
        FinovaAmbientBackdrop {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                s.t("Apariencia y personalización", "Appearance & personalization"),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("appearance_back_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.t("Volver", "Back"))
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )
                },
                bottomBar = {
                    val design = FinovaDesign.current
                    Surface(
                        color = design.navSurfaceColor,
                        shadowElevation = if (design.isMinimal) 0.dp else 10.dp,
                        border = BorderStroke(1.dp, design.cardBorderBrush)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { draft = AppearanceConfig.Default },
                                shape = design.buttonShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("appearance_reset_btn")
                            ) {
                                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    s.t("Restablecer", "Reset"),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FinovaPrimaryButton(
                                text = s.t("Aplicar cambios", "Apply changes"),
                                icon = Icons.Rounded.Check,
                                onClick = { onApply(draft) },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("appearance_apply_btn")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // E. REAL-TIME LIVE PREVIEW
                    LiveAppearancePreview(draft = draft, isEn = s.isEnglish)

                    // A. APPEARANCE MODE
                    FinovaCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Contrast, contentDescription = null, tint = FinovaDesign.current.accent, modifier = Modifier.size(20.dp))
                            Text(s.t("Modo de apariencia", "Appearance mode"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeModeOption.entries.forEach { opt ->
                                val selected = draft.themeMode == opt.id
                                val icon = when (opt) {
                                    ThemeModeOption.LIGHT -> Icons.Rounded.LightMode
                                    ThemeModeOption.DARK -> Icons.Rounded.DarkMode
                                    ThemeModeOption.SYSTEM -> Icons.Rounded.BrightnessAuto
                                }
                                SelectableTile(
                                    label = if (s.isEnglish) opt.labelEn else opt.labelEs,
                                    icon = icon,
                                    selected = selected,
                                    onClick = { draft = draft.copy(themeMode = opt.id) },
                                    modifier = Modifier.weight(1f).testTag("theme_mode_${opt.id}")
                                )
                            }
                        }
                    }

                    // B. VISUAL STYLE
                    FinovaCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = FinovaDesign.current.accent, modifier = Modifier.size(20.dp))
                            Text(s.t("Estilo visual", "Visual style"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            VisualStyleOption.entries.forEach { opt ->
                                val selected = draft.visualStyle == opt.id
                                val icon = when (opt) {
                                    VisualStyleOption.MINIMAL -> Icons.Rounded.CropSquare
                                    VisualStyleOption.LIQUID_GLASS -> Icons.Rounded.BlurOn
                                    VisualStyleOption.PREMIUM -> Icons.Rounded.Layers
                                }
                                val design = FinovaDesign.current
                                Surface(
                                    onClick = { draft = draft.copy(visualStyle = opt.id) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) design.accentContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (design.isGlass) 0.35f else 0.6f),
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) design.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 60.dp)
                                        .testTag("visual_style_${opt.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .background(
                                                    if (selected) design.accent else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    RoundedCornerShape(12.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                icon,
                                                contentDescription = null,
                                                tint = if (selected) design.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                if (s.isEnglish) opt.labelEn else opt.labelEs,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) design.onAccentContainer else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                if (s.isEnglish) opt.descEn else opt.descEs,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (selected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = design.accent)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // C. CUSTOMIZABLE ACCENT COLORS
                    FinovaCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = FinovaDesign.current.accent, modifier = Modifier.size(20.dp))
                                Text(s.t("Color de acento", "Accent color"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            TextButton(
                                onClick = { draft = draft.copy(accentColorHex = AppearancePresets.DEFAULT_ACCENT_HEX) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(s.t("Por defecto", "Default"), color = FinovaDesign.current.accent)
                            }
                        }
                        Text(
                            s.t(
                                "Los colores de ingresos, gastos y alertas conservan su significado financiero.",
                                "Income, expense and alert colors keep their financial meaning."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))

                        // 11 Presets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AppearancePresets.accents.forEach { preset ->
                                val selected = draft.accentColorHex.equals(preset.hex, ignoreCase = true)
                                AccentSwatchButton(
                                    hex = preset.hex,
                                    label = if (s.isEnglish) preset.nameEn else preset.nameEs,
                                    selected = selected,
                                    onClick = { draft = draft.copy(accentColorHex = preset.hex) }
                                )
                            }
                        }

                        // Saved custom colors
                        if (draft.customAccentColors.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                s.t("Colores guardados", "Saved colors"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                draft.customAccentColors.forEach { hex ->
                                    val selected = draft.accentColorHex.equals(hex, ignoreCase = true)
                                    AccentSwatchButton(
                                        hex = hex,
                                        label = hex,
                                        selected = selected,
                                        onClick = { draft = draft.copy(accentColorHex = hex) }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showColorPicker = !showColorPicker },
                            shape = FinovaDesign.current.buttonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("toggle_color_picker_btn")
                        ) {
                            Icon(Icons.Rounded.Colorize, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (showColorPicker) s.t("Ocultar selector avanzado", "Hide color picker")
                                else s.t("Selector de color avanzado (HEX / HSL)", "Advanced color picker (HEX / HSL)")
                            )
                        }

                        AnimatedVisibility(visible = showColorPicker) {
                            AdvancedColorPicker(
                                currentHex = draft.accentColorHex,
                                isEn = s.isEnglish,
                                onColorChange = { hex -> draft = draft.copy(accentColorHex = hex) },
                                onSaveCustom = { hex ->
                                    val normalized = AppearancePresets.normalizeHex(hex)
                                    val updated = (listOf(normalized) + draft.customAccentColors.filterNot { it.equals(normalized, true) }).take(8)
                                    draft = draft.copy(accentColorHex = normalized, customAccentColors = updated)
                                }
                            )
                        }
                    }

                    // D. COMPONENT CUSTOMIZATION
                    FinovaCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = FinovaDesign.current.accent, modifier = Modifier.size(20.dp))
                            Text(s.t("Personalización de componentes", "Component customization"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(12.dp))

                        AppearanceSliderRow(
                            label = s.t("Intensidad Liquid Glass", "Liquid Glass intensity"),
                            valueText = "${(draft.glassIntensity * 100).roundToInt()}%",
                            value = draft.glassIntensity,
                            range = 0f..1f,
                            enabled = draft.visualStyle == "LIQUID_GLASS",
                            onValueChange = { draft = draft.copy(glassIntensity = it) }
                        )
                        AppearanceSliderRow(
                            label = s.t("Nivel de transparencia", "Surface transparency"),
                            valueText = "${(draft.surfaceTransparency * 100).roundToInt()}%",
                            value = draft.surfaceTransparency,
                            range = 0f..1f,
                            enabled = draft.visualStyle == "LIQUID_GLASS",
                            onValueChange = { draft = draft.copy(surfaceTransparency = it) }
                        )
                        AppearanceSliderRow(
                            label = s.t("Intensidad del desenfoque (Blur)", "Background blur radius"),
                            valueText = "${draft.blurRadiusDp.roundToInt()} dp",
                            value = draft.blurRadiusDp,
                            range = 0f..28f,
                            enabled = draft.visualStyle == "LIQUID_GLASS",
                            onValueChange = { draft = draft.copy(blurRadiusDp = it) }
                        )
                        AppearanceSliderRow(
                            label = s.t("Redondeo de tarjetas", "Card corner radius"),
                            valueText = "${draft.cardCornerRadiusDp.roundToInt()} dp",
                            value = draft.cardCornerRadiusDp,
                            range = 8f..32f,
                            enabled = true,
                            onValueChange = { draft = draft.copy(cardCornerRadiusDp = it) }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )

                        Text(s.t("Estilo de botones", "Button style"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        ScrollablePillTabs(
                            tabs = ButtonStyleOption.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                            selectedIndex = ButtonStyleOption.entries.indexOfFirst { it.id == draft.buttonStyle }.coerceAtLeast(0),
                            onSelect = { draft = draft.copy(buttonStyle = ButtonStyleOption.entries[it].id) }
                        )

                        Spacer(Modifier.height(10.dp))
                        Text(s.t("Apariencia de gráficos", "Chart appearance"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        ScrollablePillTabs(
                            tabs = ChartStyleOption.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                            selectedIndex = ChartStyleOption.entries.indexOfFirst { it.id == draft.chartStyle }.coerceAtLeast(0),
                            onSelect = { draft = draft.copy(chartStyle = ChartStyleOption.entries[it].id) }
                        )

                        Spacer(Modifier.height(10.dp))
                        Text(s.t("Densidad visual", "Visual density"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        ScrollablePillTabs(
                            tabs = VisualDensityOption.entries.map { if (s.isEnglish) it.labelEn else it.labelEs },
                            selectedIndex = VisualDensityOption.entries.indexOfFirst { it.id == draft.visualDensity }.coerceAtLeast(0),
                            onSelect = { draft = draft.copy(visualDensity = VisualDensityOption.entries[it].id) }
                        )
                    }

                    if (hasChanges) {
                        Text(
                            s.t(
                                "Vista previa activa · Pulsa «Aplicar cambios» para guardar y sincronizar.",
                                "Live preview active · Tap «Apply changes» to save and sync."
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = FinovaDesign.current.accent,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAppearancePreview(draft: AppearanceConfig, isEn: Boolean) {
    val design = FinovaDesign.current
    val semantic = FinovaColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = design.accent, modifier = Modifier.size(16.dp))
                Text(
                    if (isEn) "LIVE PREVIEW" else "VISTA PREVIA EN TIEMPO REAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = design.accent,
                    fontWeight = FontWeight.Bold
                )
            }
            StatusBadge(
                text = draft.visualStyle.replace("_", " "),
                textColor = design.accent,
                containerColor = design.accentContainer
            )
        }

        // Editorial Mini Forest Green Hero + Terracotta Mini Bars
        FinovaHeroSurface(
            baseColor = design.heroPrimarySurface,
            highlightColor = com.example.ui.theme.FinovaEmeraldBrand,
            cornerRadius = 24.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (isEn) "Total Net Worth" else "Balance total",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    FinovaValuePill(
                        text = "RD$ 248,500",
                        textColor = design.heroPrimarySurface,
                        fontSize = 18.sp,
                        horizontalPadding = 14.dp,
                        verticalPadding = 6.dp
                    )
                }
                Switch(
                    checked = true,
                    onCheckedChange = {},
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = design.heroPrimarySurface,
                        checkedTrackColor = Color.White
                    )
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusBadge(
                    text = "+ RD$ 62,400",
                    textColor = com.example.ui.theme.FinovaForest,
                    containerColor = com.example.ui.theme.FinovaSage
                )
                StatusBadge(
                    text = "- RD$ 28,900",
                    textColor = com.example.ui.theme.FinovaTerracottaDeep,
                    containerColor = com.example.ui.theme.FinovaTerracottaWash
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FinovaPrimaryButton(
                    text = if (isEn) "Add" else "Registrar",
                    onClick = {},
                    icon = Icons.Rounded.Add,
                    useInkStyle = true,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    onClick = {},
                    shape = RoundedCornerShape(50.dp),
                    color = Color.White,
                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            if (isEn) "Transfer" else "Transferir",
                            style = MaterialTheme.typography.labelLarge,
                            color = com.example.ui.theme.FinovaInk,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Mini Terracotta Performance Preview
        FinovaHeroSurface(
            baseColor = design.heroSecondarySurface,
            highlightColor = semantic.warmOrange,
            cornerRadius = 22.dp,
            contentPadding = PaddingValues(14.dp)
        ) {
            Text(
                if (isEn) "PERFORMANCE" else "RENDIMIENTO",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                color = Color.White.copy(alpha = 0.85f)
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                listOf(0.45f, 0.7f, 0.55f, 1.0f, 0.65f, 0.8f).forEachIndexed { idx, h ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(h)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (idx == 3) Color.White else Color.White.copy(alpha = 0.25f))
                    )
                }
            }
        }

        // 5-Tab Bottom Navigation Live Preview
        FinovaBottomNavBar(
            navItems = listOf(
                Triple(0, Icons.Rounded.Home, if (isEn) "Home" else "Inicio"),
                Triple(1, Icons.Rounded.ReceiptLong, if (isEn) "Moves" else "Movs"),
                Triple(2, Icons.Rounded.AccountBalanceWallet, if (isEn) "Banks" else "Cuentas"),
                Triple(3, Icons.Rounded.BarChart, if (isEn) "Stats" else "Stats"),
                Triple(4, Icons.Rounded.Person, if (isEn) "Profile" else "Perfil")
            ),
            selectedIndex = 0,
            onSelect = {},
            useTestTags = false,
            includeSystemInsets = false
        )
    }
}

@Composable
private fun SelectableTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val design = FinovaDesign.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) design.accentContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (design.isGlass) 0.35f else 0.55f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) design.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = modifier.defaultMinSize(minHeight = 64.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) design.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) design.onAccentContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccentSwatchButton(
    hex: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val color = AppearancePresets.parseColor(hex)
    val checkColor = AppearancePresets.contrastOn(color)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (selected) 40.dp else 34.dp)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.35f),
                    shape = CircleShape
                )
                .padding(3.dp)
                .background(color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = label, tint = checkColor, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun AdvancedColorPicker(
    currentHex: String,
    isEn: Boolean,
    onColorChange: (String) -> Unit,
    onSaveCustom: (String) -> Unit
) {
    val initialHsv = remember(currentHex) {
        AppearancePresets.toHsl(AppearancePresets.parseColor(currentHex))
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember(currentHex) { mutableStateOf(AppearancePresets.normalizeHex(currentHex)) }

    val previewHex = AppearancePresets.fromHsv(hue, sat, value)
    val previewColor = AppearancePresets.parseColor(previewHex)

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 2D Saturation/Value Palette Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(14.dp))
                .pointerInput(hue) {
                    detectTapGestures { offset ->
                        sat = (offset.x / size.width).coerceIn(0f, 1f)
                        value = (1f - (offset.y / size.height)).coerceIn(0f, 1f)
                        val hex = AppearancePresets.fromHsv(hue, sat, value)
                        hexInput = hex
                        onColorChange(hex)
                    }
                }
                .pointerInput(hue) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        sat = (change.position.x / size.width).coerceIn(0f, 1f)
                        value = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                        val hex = AppearancePresets.fromHsv(hue, sat, value)
                        hexInput = hex
                        onColorChange(hex)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val hueColor = AppearancePresets.parseColor(AppearancePresets.fromHsv(hue, 1f, 1f))
                drawRect(brush = Brush.horizontalGradient(listOf(Color.White, hueColor)))
                drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val cx = sat * size.width
                val cy = (1f - value) * size.height
                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.5.dp.toPx()))
                drawCircle(color = Color.Black.copy(alpha = 0.5f), radius = 11.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
            }
        }

        // Hue rainbow slider
        Text(if (isEn) "Hue (${hue.roundToInt()}°)" else "Tonalidad (${hue.roundToInt()}°)", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = hue,
            onValueChange = {
                hue = it
                val hex = AppearancePresets.fromHsv(hue, sat, value)
                hexInput = hex
                onColorChange(hex)
            },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(
                thumbColor = AppearancePresets.parseColor(AppearancePresets.fromHsv(hue, 1f, 1f)),
                activeTrackColor = AppearancePresets.parseColor(AppearancePresets.fromHsv(hue, 1f, 1f))
            )
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isEn) "Saturation ${(sat * 100).roundToInt()}%" else "Saturación ${(sat * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = sat,
                    onValueChange = {
                        sat = it
                        val hex = AppearancePresets.fromHsv(hue, sat, value)
                        hexInput = hex
                        onColorChange(hex)
                    },
                    valueRange = 0f..1f
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isEn) "Brightness ${(value * 100).roundToInt()}%" else "Luminosidad ${(value * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = value,
                    onValueChange = {
                        value = it
                        val hex = AppearancePresets.fromHsv(hue, sat, value)
                        hexInput = hex
                        onColorChange(hex)
                    },
                    valueRange = 0.2f..1f
                )
            }
        }

        // HEX Input + Save Custom
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(previewColor, RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            )
            OutlinedTextField(
                value = hexInput,
                onValueChange = { input ->
                    val filtered = input.uppercase().filter { it == '#' || it in "0123456789ABCDEF" }.take(7)
                    hexInput = filtered
                    if (AppearancePresets.isValidHex(filtered)) {
                        val norm = AppearancePresets.normalizeHex(filtered)
                        val hsv = AppearancePresets.toHsl(AppearancePresets.parseColor(norm))
                        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                        onColorChange(norm)
                    }
                },
                label = { Text("HEX") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("hex_color_input")
            )
            FinovaPrimaryButton(
                text = if (isEn) "Save" else "Guardar",
                onClick = { onSaveCustom(previewHex) },
                modifier = Modifier.testTag("save_custom_color_btn")
            )
        }
    }
}

@Composable
private fun AppearanceSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (enabled) FinovaDesign.current.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = FinovaDesign.current.accent,
                activeTrackColor = FinovaDesign.current.accent
            )
        )
    }
}
