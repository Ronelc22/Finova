package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

fun parseHexColor(hex: String, fallback: Color = Color(0xFF124B38)): Color = try {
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
    val borderStroke = if (design.isGlass) {
        BorderStroke(1.dp, design.cardBorderBrush)
    } else if (design.isMinimal) {
        BorderStroke(1.dp, FinovaColors.current.cardBorder)
    } else {
        BorderStroke(1.dp, design.cardBorderBrush)
    }

    val cardModifier = modifier
        .fillMaxWidth()
        .then(
            if (design.cardElevation > 0.dp) {
                Modifier.shadow(
                    elevation = design.cardElevation,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = if (design.isDark) 0.30f else 0.06f),
                    spotColor = Color.Black.copy(alpha = if (design.isDark) 0.38f else 0.09f)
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

/**
 * Rich solid-color editorial hero container (Forest Green or Terracotta) with subtle radial depth.
 */
@Composable
fun FinovaHeroSurface(
    baseColor: Color,
    highlightColor: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 30.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = baseColor.copy(alpha = 0.25f),
                spotColor = baseColor.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(baseColor)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(highlightColor.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.12f),
                    radius = size.maxDimension * 0.72f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.12f),
                radius = size.maxDimension * 0.72f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(highlightColor.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.10f, size.height * 0.90f),
                    radius = size.maxDimension * 0.55f
                ),
                center = Offset(size.width * 0.10f, size.height * 0.90f),
                radius = size.maxDimension * 0.55f
            )
        }
        Column(modifier = Modifier.fillMaxWidth().padding(contentPadding), content = content)
    }
}

/**
 * Crisp white pill framing monetary amounts inside colored hero or bento cards.
 */
@Composable
fun FinovaValuePill(
    text: String,
    textColor: Color = FinovaInk,
    backgroundColor: Color = FinovaWhite,
    fontSize: TextUnit = 15.sp,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(50.dp),
        modifier = modifier
    ) {
        MoneyText(
            text = text,
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding)
        )
    }
}

/**
 * Signature perforated coupon-style summary card inspired by Screen 3 of the reference video.
 */
@Composable
fun FinovaTicketCard(
    eyebrow: String,
    subtitle: String,
    amountText: String,
    ctaLabel: String,
    ctaIcon: ImageVector,
    onCtaClick: () -> Unit,
    baseColor: Color = FinovaDesign.current.heroPrimarySurface,
    notchColor: Color = MaterialTheme.colorScheme.background,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = baseColor.copy(alpha = 0.25f),
                spotColor = baseColor.copy(alpha = 0.30f)
            )
            .clip(shape)
            .background(baseColor)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.18f),
                    radius = size.maxDimension * 0.52f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.18f),
                radius = size.maxDimension * 0.52f
            )
        }
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = eyebrow,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                MoneyText(
                    text = amountText,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(14.dp))
            // Perforated dashed divider with side notches
            Box(modifier = Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.28f),
                        start = Offset(20.dp.toPx(), size.height / 2f),
                        end = Offset(size.width - 20.dp.toPx(), size.height / 2f),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                    )
                    drawCircle(color = notchColor, radius = 10.dp.toPx(), center = Offset(0f, size.height / 2f))
                    drawCircle(color = notchColor, radius = 10.dp.toPx(), center = Offset(size.width, size.height / 2f))
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = onCtaClick,
                shape = RoundedCornerShape(50.dp),
                color = FinovaWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(ctaIcon, contentDescription = null, tint = FinovaInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = FinovaInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
    icon: ImageVector? = null,
    useInkStyle: Boolean = false
) {
    val design = FinovaDesign.current
    val style = design.config.buttonStyle
    val shape = design.buttonShape
    val bgColor = if (useInkStyle && !design.isDark) FinovaInk else design.accent
    val fgColor = if (useInkStyle && !design.isDark) FinovaWhite else design.onAccent

    when (style) {
        "OUTLINED" -> {
            OutlinedButton(
                onClick = onClick,
                enabled = enabled,
                shape = shape,
                border = BorderStroke(1.5.dp, if (enabled) bgColor else MaterialTheme.colorScheme.outline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = bgColor),
                modifier = modifier.defaultMinSize(minHeight = 50.dp)
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        "GRADIENT" -> {
            val endColor = lerp(bgColor, FinovaWarmOrange, if (useInkStyle) 0.1f else 0.35f)
            val grad = Brush.horizontalGradient(
                colors = if (enabled) listOf(bgColor, endColor)
                else listOf(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
            )
            Surface(
                onClick = onClick,
                enabled = enabled,
                shape = shape,
                color = Color.Transparent,
                modifier = modifier.defaultMinSize(minHeight = 50.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(grad, shape)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        if (icon != null) {
                            Icon(
                                icon, contentDescription = null,
                                tint = if (enabled) fgColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = text,
                            color = if (enabled) fgColor else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    containerColor = bgColor,
                    contentColor = fgColor
                ),
                modifier = modifier.defaultMinSize(minHeight = 50.dp)
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(text, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Video-inspired floating compact rounded navigation bar with bold active stadium pill.
 */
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
    val activePillColor = when {
        design.isGlass -> design.accent
        !design.isDark && design.config.accentColorHex.equals("#124B38", ignoreCase = true) -> FinovaInk
        else -> design.accent
    }
    val activeFgColor = when {
        activePillColor == FinovaInk -> FinovaWhite
        else -> design.onAccent
    }
    val inactiveFgColor = if (design.isDark) Color(0xFF9EA9A2) else Color(0xFF6B6560)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(insetsMod)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val barShape = RoundedCornerShape(34.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .shadow(
                    elevation = if (design.isMinimal) 0.dp else 14.dp,
                    shape = barShape,
                    ambientColor = Color.Black.copy(alpha = if (design.isDark) 0.45f else 0.12f),
                    spotColor = Color.Black.copy(alpha = if (design.isDark) 0.55f else 0.16f)
                )
                .clip(barShape)
                .background(design.navSurfaceColor)
                .then(if (design.isGlass) Modifier.background(design.glassHighlightBrush) else Modifier)
                .border(
                    BorderStroke(
                        width = 1.dp,
                        brush = if (design.isGlass) design.cardBorderBrush
                        else Brush.linearGradient(
                            listOf(
                                if (design.isDark) DarkOutline else FinovaNeutral.copy(alpha = 0.85f),
                                if (design.isDark) DarkOutline else FinovaNeutral.copy(alpha = 0.85f)
                            )
                        )
                    ),
                    barShape
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                navItems.forEach { (idx, icon, label) ->
                    val selected = selectedIndex == idx
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) activePillColor else Color.Transparent,
                        animationSpec = tween(220),
                        label = "navPillBg"
                    )
                    val tint by animateColorAsState(
                        targetValue = if (selected) activeFgColor else inactiveFgColor,
                        animationSpec = tween(220),
                        label = "navTint"
                    )
                    val horizPad by animateDpAsState(
                        targetValue = if (selected) 10.dp else 4.dp,
                        animationSpec = tween(220),
                        label = "navPad"
                    )
                    Box(
                        modifier = Modifier
                            .weight(if (selected) 1.25f else 1f)
                            .defaultMinSize(minHeight = 50.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(pillBg)
                            .clickable { onSelect(idx) }
                            .then(if (useTestTags) Modifier.testTag("nav_tab_$idx") else Modifier)
                            .padding(horizontal = horizPad, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
                            Text(
                                text = label,
                                color = tint,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 9.5.sp
                            )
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
            text = title.uppercase(),
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.8.sp),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = FinovaDesign.current.accent, modifier = Modifier.size(28.dp))
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            if (primaryLabel != null && onPrimary != null) {
                Spacer(Modifier.height(4.dp))
                FinovaPrimaryButton(text = primaryLabel, onClick = onPrimary, useInkStyle = true)
            }
            if (secondaryLabel != null && onSecondary != null) {
                OutlinedButton(
                    onClick = onSecondary,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(secondaryLabel)
                }
            }
        }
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
            val selBg = if (!design.isDark && design.isPremium) FinovaInk else design.accent
            val selFg = if (selBg == FinovaInk) FinovaWhite else design.onAccent
            Surface(
                onClick = { onSelect(idx) },
                shape = RoundedCornerShape(50.dp),
                color = if (selected) selBg else if (design.isDark) DarkSurfaceVariant else FinovaWhite,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) selBg else FinovaColors.current.cardBorder
                ),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) selFg else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun StatusBadge(text: String, textColor: Color, containerColor: Color) {
    Box(
        modifier = Modifier
            .background(containerColor, RoundedCornerShape(50.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Bold
        )
    }
}
