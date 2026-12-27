package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.AppearanceConfig
import com.example.core.AppearancePresets
import com.example.core.VisualDensityOption

@Immutable
data class FinovaSemanticColors(
    val positive: Color,
    val positiveContainer: Color,
    val negative: Color,
    val negativeContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cardBorder: Color,
    val cardElevated: Color,
    val terracotta: Color,
    val warmOrange: Color,
    val sage: Color,
    val ink: Color,
    val isDark: Boolean
)

@Immutable
data class FinovaDesignTokens(
    val config: AppearanceConfig,
    val isDark: Boolean,
    val isGlass: Boolean,
    val isPremium: Boolean,
    val isMinimal: Boolean,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val heroPrimarySurface: Color,
    val heroSecondarySurface: Color,
    val cardRadius: Dp,
    val cardShape: RoundedCornerShape,
    val buttonShape: RoundedCornerShape,
    val cardPadding: PaddingValues,
    val sectionSpacing: Dp,
    val cardSurfaceColor: Color,
    val cardSubtleSurface: Color,
    val navSurfaceColor: Color,
    val cardBorderBrush: Brush,
    val glassHighlightBrush: Brush,
    val cardElevation: Dp
)

val LocalFinovaColors = staticCompositionLocalOf {
    FinovaSemanticColors(
        positive = FinovaForest,
        positiveContainer = FinovaSage,
        negative = FinovaTerracotta,
        negativeContainer = FinovaTerracottaWash,
        info = FinovaBlue,
        infoContainer = FinovaBlueContainerLight,
        warning = FinovaWarmOrange,
        warningContainer = FinovaAmberContainerLight,
        cardBorder = LightOutlineSubtle,
        cardElevated = FinovaWhite,
        terracotta = FinovaTerracotta,
        warmOrange = FinovaWarmOrange,
        sage = FinovaSage,
        ink = FinovaInk,
        isDark = false
    )
}

val LocalFinovaDesign = staticCompositionLocalOf {
    val cfg = AppearanceConfig.Default
    FinovaDesignTokens(
        config = cfg,
        isDark = false,
        isGlass = false,
        isPremium = true,
        isMinimal = false,
        accent = FinovaForest,
        accentSecondary = FinovaTerracotta,
        onAccent = FinovaWhite,
        accentContainer = FinovaSage,
        onAccentContainer = FinovaForest,
        heroPrimarySurface = FinovaForest,
        heroSecondarySurface = FinovaTerracotta,
        cardRadius = 24.dp,
        cardShape = RoundedCornerShape(24.dp),
        buttonShape = RoundedCornerShape(50.dp),
        cardPadding = PaddingValues(16.dp),
        sectionSpacing = 14.dp,
        cardSurfaceColor = FinovaWhite,
        cardSubtleSurface = FinovaCream,
        navSurfaceColor = FinovaWhite,
        cardBorderBrush = Brush.linearGradient(listOf(FinovaNeutral, FinovaNeutral)),
        glassHighlightBrush = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent)),
        cardElevation = 4.dp
    )
}

@Composable
fun FinovaTheme(
    appearance: AppearanceConfig = AppearanceConfig.Default,
    content: @Composable () -> Unit
) {
    val darkTheme = when (appearance.themeMode.uppercase()) {
        "DARK" -> true
        "SYSTEM" -> isSystemInDarkTheme()
        else -> false
    }

    val rawAccent = AppearancePresets.parseColor(appearance.accentColorHex, FinovaForest)
    val accent = when {
        darkTheme && rawAccent == FinovaForest -> FinovaEmeraldBrand
        darkTheme && rawAccent == FinovaInk -> FinovaCream
        !darkTheme && rawAccent.red > 0.92f && rawAccent.green > 0.92f && rawAccent.blue > 0.92f -> FinovaInk
        else -> rawAccent
    }
    val onAccent = AppearancePresets.contrastOn(accent)
    val accentContainer = if (darkTheme) lerp(DarkSurface, accent, 0.28f) else lerp(FinovaWhite, accent, 0.14f)
    val onAccentContainer = if (darkTheme) lerp(accent, FinovaWhite, 0.52f) else lerp(accent, Color.Black, 0.28f)

    // Hero surfaces adapt directly to user accent while keeping the iconic Forest + Terracotta pairing
    val heroPrimarySurface = if (appearance.accentColorHex.equals("#124B38", ignoreCase = true)) {
        if (darkTheme) Color(0xFF0E3C2D) else FinovaForest
    } else {
        if (darkTheme) lerp(rawAccent, Color.Black, 0.25f) else rawAccent
    }
    val heroSecondarySurface = if (darkTheme) FinovaTerracottaDeep else FinovaTerracotta

    val semanticColors = if (darkTheme) {
        FinovaSemanticColors(
            positive = FinovaEmeraldLight,
            positiveContainer = FinovaEmeraldContainerDark,
            negative = FinovaRedLight,
            negativeContainer = FinovaRedContainerDark,
            info = FinovaBlueLight,
            infoContainer = FinovaBlueContainerDark,
            warning = FinovaWarmOrange,
            warningContainer = FinovaAmberContainerDark,
            cardBorder = DarkOutline,
            cardElevated = DarkSurfaceVariant,
            terracotta = FinovaTerracotta,
            warmOrange = FinovaWarmOrange,
            sage = Color(0xFF1A3A2E),
            ink = FinovaCream,
            isDark = true
        )
    } else {
        FinovaSemanticColors(
            positive = FinovaEmeraldBrand,
            positiveContainer = FinovaSage,
            negative = FinovaTerracotta,
            negativeContainer = FinovaTerracottaWash,
            info = FinovaBlue,
            infoContainer = FinovaBlueContainerLight,
            warning = FinovaWarmOrange,
            warningContainer = FinovaAmberContainerLight,
            cardBorder = FinovaNeutral,
            cardElevated = FinovaWhite,
            terracotta = FinovaTerracotta,
            warmOrange = FinovaWarmOrange,
            sage = FinovaSage,
            ink = FinovaInk,
            isDark = false
        )
    }

    val isGlass = appearance.visualStyle == "LIQUID_GLASS"
    val isPremium = appearance.visualStyle == "PREMIUM"
    val isMinimal = !isGlass && !isPremium

    val densityOpt = VisualDensityOption.entries.firstOrNull { it.id == appearance.visualDensity } ?: VisualDensityOption.COMFORTABLE
    val radius = appearance.cardCornerRadiusDp.dp
    val cardShape = RoundedCornerShape(radius)
    val buttonShape = when (appearance.buttonStyle) {
        "PILL" -> RoundedCornerShape(50.dp)
        "OUTLINED" -> RoundedCornerShape((appearance.cardCornerRadiusDp * 0.65f).dp)
        else -> RoundedCornerShape((appearance.cardCornerRadiusDp * 0.62f).dp)
    }

    val baseBg = if (darkTheme) DarkBackground else FinovaCream
    val baseCard = if (darkTheme) DarkSurfaceVariant else FinovaWhite
    val cardSurfaceColor = when {
        isGlass -> {
            val minA = if (darkTheme) 0.42f else 0.58f
            val maxA = if (darkTheme) 0.90f else 0.94f
            val alpha = maxA - (appearance.surfaceTransparency.coerceIn(0f, 1f) * (maxA - minA))
            baseCard.copy(alpha = alpha)
        }
        isPremium -> if (darkTheme) DarkSurfaceVariant else FinovaWhite
        else -> if (darkTheme) DarkSurface else FinovaWhite
    }
    val cardSubtleSurface = if (darkTheme) DarkSurfaceHigh else Color(0xFFFAF7F4)

    val navSurfaceColor = when {
        isGlass -> (if (darkTheme) Color(0xFF141E1A) else FinovaWhite).copy(
            alpha = (0.88f - appearance.surfaceTransparency * 0.28f).coerceIn(0.55f, 0.95f)
        )
        isPremium -> if (darkTheme) Color(0xFF16201C) else FinovaWhite
        else -> if (darkTheme) DarkSurface else FinovaWhite
    }

    val cardBorderBrush = when {
        isGlass -> {
            val sheenAlpha = (0.16f + 0.30f * appearance.glassIntensity).coerceIn(0.12f, 0.52f)
            if (darkTheme) {
                Brush.linearGradient(
                    colors = listOf(
                        FinovaWhite.copy(alpha = sheenAlpha),
                        accent.copy(alpha = sheenAlpha * 0.45f),
                        FinovaWhite.copy(alpha = sheenAlpha * 0.14f)
                    )
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        FinovaWhite.copy(alpha = 0.95f),
                        accent.copy(alpha = sheenAlpha * 0.38f),
                        FinovaNeutral.copy(alpha = 0.8f)
                    )
                )
            }
        }
        isPremium -> Brush.linearGradient(
            colors = if (darkTheme) listOf(DarkOutline, DarkOutlineSubtle)
            else listOf(FinovaNeutral.copy(alpha = 0.85f), FinovaNeutral.copy(alpha = 0.45f))
        )
        else -> Brush.linearGradient(
            colors = listOf(semanticColors.cardBorder, semanticColors.cardBorder)
        )
    }

    val glassHighlightBrush = when {
        isGlass -> {
            val gAlpha = (0.04f + 0.12f * appearance.glassIntensity).coerceIn(0.02f, 0.18f)
            Brush.linearGradient(
                colors = listOf(
                    FinovaWhite.copy(alpha = gAlpha),
                    accent.copy(alpha = gAlpha * 0.28f),
                    Color.Transparent
                )
            )
        }
        isPremium -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
        else -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val tokens = FinovaDesignTokens(
        config = appearance,
        isDark = darkTheme,
        isGlass = isGlass,
        isPremium = isPremium,
        isMinimal = isMinimal,
        accent = accent,
        accentSecondary = FinovaTerracotta,
        onAccent = onAccent,
        accentContainer = accentContainer,
        onAccentContainer = onAccentContainer,
        heroPrimarySurface = heroPrimarySurface,
        heroSecondarySurface = heroSecondarySurface,
        cardRadius = radius,
        cardShape = cardShape,
        buttonShape = buttonShape,
        cardPadding = PaddingValues((16f * densityOpt.scale).dp),
        sectionSpacing = (14f * densityOpt.scale).dp,
        cardSurfaceColor = cardSurfaceColor,
        cardSubtleSurface = cardSubtleSurface,
        navSurfaceColor = navSurfaceColor,
        cardBorderBrush = cardBorderBrush,
        glassHighlightBrush = glassHighlightBrush,
        cardElevation = when {
            isPremium -> if (darkTheme) 4.dp else 6.dp
            isGlass -> if (darkTheme) 2.dp else 4.dp
            else -> 0.dp
        }
    )

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = onAccentContainer,
            secondary = FinovaTerracotta,
            onSecondary = FinovaWhite,
            secondaryContainer = FinovaRedContainerDark,
            onSecondaryContainer = FinovaRedLight,
            tertiary = FinovaWarmOrange,
            onTertiary = FinovaInk,
            tertiaryContainer = FinovaAmberContainerDark,
            onTertiaryContainer = Color(0xFFFED7AA),
            error = FinovaRedLight,
            onError = FinovaInk,
            errorContainer = FinovaRedContainerDark,
            onErrorContainer = FinovaRedLight,
            background = baseBg,
            onBackground = DarkTextPrimary,
            surface = if (isGlass) Color.Transparent else DarkSurface,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkTextSecondary,
            surfaceContainerLowest = DarkBackground,
            surfaceContainerLow = DarkSurface,
            surfaceContainer = cardSurfaceColor,
            surfaceContainerHigh = DarkSurfaceHigh,
            surfaceContainerHighest = Color(0xFF2B3A33),
            outline = DarkOutline,
            outlineVariant = DarkOutlineSubtle
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = onAccentContainer,
            secondary = FinovaTerracotta,
            onSecondary = FinovaWhite,
            secondaryContainer = FinovaTerracottaWash,
            onSecondaryContainer = FinovaTerracottaDeep,
            tertiary = FinovaWarmOrange,
            onTertiary = FinovaWhite,
            tertiaryContainer = FinovaAmberContainerLight,
            onTertiaryContainer = Color(0xFF7C2D12),
            error = FinovaTerracotta,
            onError = FinovaWhite,
            errorContainer = FinovaTerracottaWash,
            onErrorContainer = FinovaTerracottaDeep,
            background = baseBg,
            onBackground = FinovaInk,
            surface = if (isGlass) Color.Transparent else FinovaWhite,
            onSurface = FinovaInk,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = FinovaInkMuted,
            surfaceContainerLowest = FinovaWhite,
            surfaceContainerLow = Color(0xFFFAF7F4),
            surfaceContainer = cardSurfaceColor,
            surfaceContainerHigh = FinovaNeutral,
            surfaceContainerHighest = Color(0xFFDAD5D0),
            outline = LightOutline,
            outlineVariant = FinovaNeutral
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape((appearance.cardCornerRadiusDp * 0.4f).dp),
        small = RoundedCornerShape((appearance.cardCornerRadiusDp * 0.6f).dp),
        medium = cardShape,
        large = RoundedCornerShape((appearance.cardCornerRadiusDp * 1.15f).dp),
        extraLarge = RoundedCornerShape((appearance.cardCornerRadiusDp * 1.35f).dp)
    )

    CompositionLocalProvider(
        LocalFinovaColors provides semanticColors,
        LocalFinovaDesign provides tokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = shapes,
            content = content
        )
    }
}

object FinovaColors {
    val current: FinovaSemanticColors
        @Composable get() = LocalFinovaColors.current
}

object FinovaDesign {
    val current: FinovaDesignTokens
        @Composable get() = LocalFinovaDesign.current
}

/**
 * Clean warm cream backdrop in Premium/Minimal, and organic subtle aurora orbs strictly behind Liquid Glass.
 */
@Composable
fun FinovaAmbientBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val design = FinovaDesign.current
    val baseBg = if (design.isDark) DarkBackground else FinovaCream

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = baseBg)
        }
        if (design.isGlass) {
            val intensity = design.config.glassIntensity
            val blurMod = if (design.config.blurRadiusDp > 1f) {
                Modifier.blur((design.config.blurRadiusDp * 1.35f).dp)
            } else Modifier

            Canvas(modifier = Modifier.fillMaxSize().then(blurMod)) {
                val orbAlpha = if (design.isDark) 0.16f + 0.22f * intensity else 0.14f + 0.18f * intensity
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(design.accent.copy(alpha = orbAlpha), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.12f),
                        radius = size.maxDimension * 0.46f
                    ),
                    center = Offset(size.width * 0.15f, size.height * 0.12f),
                    radius = size.maxDimension * 0.46f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(FinovaTerracotta.copy(alpha = orbAlpha * 0.65f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.36f),
                        radius = size.maxDimension * 0.42f
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.36f),
                    radius = size.maxDimension * 0.42f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(FinovaWarmOrange.copy(alpha = orbAlpha * 0.45f), Color.Transparent),
                        center = Offset(size.width * 0.32f, size.height * 0.84f),
                        radius = size.maxDimension * 0.40f
                    ),
                    center = Offset(size.width * 0.32f, size.height * 0.84f),
                    radius = size.maxDimension * 0.40f
                )
            }
        }
        content()
    }
}
