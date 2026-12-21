package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FinovaColors
import com.example.ui.theme.FinovaDesign
import com.example.ui.theme.MoneyTextStyle

fun parseHexColor(hex: String, fallback: Color = Color(0xFF10B981)): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    fallback
}

fun resolveAccountIcon(name: String): ImageVector = when (name) {
    "AccountBalance" -> Icons.Rounded.AccountBalance
    "Savings" -> Icons.Rounded.Savings
    "Payments" -> Icons.Rounded.Payments
    "CreditCard" -> Icons.Rounded.CreditCard
    "Wallet" -> Icons.Rounded.AccountBalanceWallet
    "Shield" -> Icons.Rounded.Shield
    "Home" -> Icons.Rounded.Home
    "Flight" -> Icons.Rounded.Flight
    "DirectionsCar" -> Icons.Rounded.DirectionsCar
    "Laptop" -> Icons.Rounded.Laptop
    else -> Icons.Rounded.AccountBalanceWallet
}

fun resolveCategoryIcon(category: String): ImageVector = when {
    category.contains("Aliment", true) || category.contains("Food", true) -> Icons.Rounded.Restaurant
    category.contains("Transp", true) -> Icons.Rounded.DirectionsCar
    category.contains("Vivienda", true) || category.contains("Alquiler", true) || category.contains("Rent", true) -> Icons.Rounded.Home
    category.contains("Servic", true) -> Icons.Rounded.Bolt
    category.contains("Entreten", true) -> Icons.Rounded.Movie
    category.contains("Compr", true) || category.contains("Shop", true) -> Icons.Rounded.ShoppingBag
    category.contains("Salud", true) || category.contains("Health", true) -> Icons.Rounded.LocalHospital
    category.contains("Educ", true) -> Icons.Rounded.School
    category.contains("Préstamo", true) || category.contains("Prestamo", true) || category.contains("Loan", true) -> Icons.Rounded.AccountBalance
    category.contains("Ahorr", true) || category.contains("Sav", true) -> Icons.Rounded.Savings
    category.contains("Salario", true) || category.contains("Salary", true) -> Icons.Rounded.Work
    category.contains("Negocio", true) || category.contains("Business", true) -> Icons.Rounded.Storefront
    category.contains("Invers", true) -> Icons.AutoMirrored.Rounded.TrendingUp
    category.contains("Suscrip", true) -> Icons.Rounded.Subscriptions
    else -> Icons.Rounded.Category
}

@Composable
fun FinovaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color? = null,
    contentPadding: PaddingValues? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val design = FinovaDesign.current
    val shape = design.cardShape
    val resolvedBg = containerColor ?: design.cardSurfaceColor
    val resolvedPadding = contentPadding ?: design.cardPadding
    val borderStroke = BorderStroke(
        width = if (design.isGlass) 1.dp else 1.dp,
        brush = design.cardBorderBrush
    )

    val cardModifier = modifier
        .fillMaxWidth()
        .then(
            if (design.cardElevation > 0.dp) {
                Modifier.shadow(
                    elevation = design.cardElevation,
                    shape = shape,
                    ambientColor = design.accent.copy(alpha = if (design.isDark) 0.16f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (design.isDark) 0.45f else 0.14f)
                )
            } else Modifier
        )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            color = resolvedBg,
            border = borderStroke
        ) {
            Box(modifier = Modifier.background(design.glassHighlightBrush)) {
                Column(modifier = Modifier.fillMaxWidth().padding(resolvedPadding), content = content)
            }
        }
    } else {
        Surface(
            modifier = cardModifier,
            shape = shape,
            color = resolvedBg,
            border = borderStroke
        ) {
            Box(modifier = Modifier.background(design.glassHighlightBrush)) {
                Column(modifier = Modifier.fillMaxWidth().padding(resolvedPadding), content = content)
            }
        }
    }
}

@Composable
fun FinovaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val design = FinovaDesign.current
    val style = design.config.buttonStyle
    val shape = design.buttonShape

    when (style) {
        "OUTLINED" -> {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = shape,
                border = BorderStroke(1.5.dp, if (enabled) design.accent else MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = design.accent),
                modifier = modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        "GRADIENT" -> {
            val endColor = lerp(design.accent, if (design.isDark) Color(0xFF0EA5E9) else Color(0xFF0284C7), 0.35f)
            val grad = Brush.horizontalGradient(
                colors = if (enabled) listOf(design.accent, endColor)
                else listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
            )
            Surface(
                onClick = onClick,
                enabled = enabled,
                shape = shape,
                color = Color.Transparent,
                modifier = modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(grad, shape)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        if (icon != null) {
                            Icon(icon, contentDescription = null, tint = if (enabled) design.onAccent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = text,
                            color = if (enabled) design.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        else -> {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = shape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = design.accent,
                    contentColor = design.onAccent
                ),
                modifier = modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun FinovaBottomNavBar(
    navItems: List<Triple<Int, ImageVector, String>>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    useTestTags: Boolean = true,
    includeSystemInsets: Boolean = true
) {
    val design = FinovaDesign.current
    val insetsMod = if (includeSystemInsets) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier

    if (design.isGlass) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .then(insetsMod)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            val pillShape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = pillShape,
                        ambientColor = design.accent.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = if (design.isDark) 0.55f else 0.16f)
                    )
                    .clip(pillShape)
                    .background(design.navSurfaceColor)
                    .background(design.glassHighlightBrush)
                    .border(BorderStroke(1.dp, design.cardBorderBrush), pillShape)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    navItems.forEach { (idx, icon, label) ->
                        val selected = selectedIndex == idx
                        val bg by animateColorAsState(
                            targetValue = if (selected) design.accent.copy(alpha = if (design.isDark) 0.24f else 0.16f) else Color.Transparent,
                            animationSpec = tween(220),
                            label = "navBg"
                        )
                        val contentTint by animateColorAsState(
                            targetValue = if (selected) design.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(220),
                            label = "navTint"
                        )
                        val padH by animateDpAsState(
                            targetValue = if (selected) 12.dp else 6.dp,
                            animationSpec = tween(220),
                            label = "navPad"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(bg)
                                .clickable { onSelect(idx) }
                                .then(if (useTestTags) Modifier.testTag("nav_tab_$idx") else Modifier)
                                .padding(horizontal = padH, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(icon, contentDescription = label, tint = contentTint, modifier = Modifier.size(21.dp))
                                Text(
                                    text = label,
                                    color = contentTint,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = design.navSurfaceColor,
            tonalElevation = if (design.isPremium) 4.dp else 0.dp,
            shadowElevation = if (design.isPremium) 8.dp else 0.dp
        ) {
            Column(modifier = insetsMod) {
                if (design.isMinimal) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    navItems.forEach { (idx, icon, label) ->
                        val selected = selectedIndex == idx
                        val tint = if (selected) design.accent else MaterialTheme.colorScheme.onSurfaceVariant
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelect(idx) }
                                .then(if (useTestTags) Modifier.testTag("nav_tab_$idx") else Modifier)
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            if (selected) design.accentContainer else Color.Transparent,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .padding(horizontal = 14.dp, vertical = 3.dp)
                                ) {
                                    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
                                }
                                Text(
                                    text = label,
                                    color = tint,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MoneyText(
    text: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = color,
        style = MoneyTextStyle.copy(fontSize = fontSize, fontWeight = fontWeight),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = FinovaDesign.current.accent
                )
            }
        }
    }
}

@Composable
fun EmptyFinovaState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    FinovaCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = FinovaDesign.current.accent, modifier = Modifier.size(28.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (primaryLabel != null && onPrimary != null) {
                Spacer(Modifier.height(4.dp))
                FinovaPrimaryButton(text = primaryLabel, onClick = onPrimary)
            }
            if (secondaryLabel != null && onSecondary != null) {
                OutlinedButton(
                    onClick = onSecondary,
                    shape = FinovaDesign.current.buttonShape,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}

@Composable
fun QuickActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val design = FinovaDesign.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(container, RoundedCornerShape((design.config.cardCornerRadiusDp * 0.7f).dp))
                .then(
                    if (design.isGlass) Modifier.border(
                        1.dp,
                        tint.copy(alpha = 0.25f),
                        RoundedCornerShape((design.config.cardCornerRadiusDp * 0.7f).dp)
                    ) else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ScrollablePillTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val design = FinovaDesign.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            FilterChip(
                selected = selected,
                onClick = { onSelect(idx) },
                label = {
                    Text(
                        label,
                        maxLines = 1,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                },
                shape = design.buttonShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = design.accentContainer,
                    selectedLabelColor = design.onAccentContainer
                ),
                border = if (design.isGlass && !selected) {
                    FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = false,
                        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    )
                } else FilterChipDefaults.filterChipBorder(enabled = true, selected = selected),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
        }
    }
}

@Composable
fun StatusBadge(text: String, textColor: Color, containerColor: Color) {
    Box(
        modifier = Modifier
            .background(containerColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}
