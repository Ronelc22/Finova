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
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val cardRadius: Dp,
    val cardShape: RoundedCornerShape,
    val buttonShape: RoundedCornerShape,
    val cardPadding: PaddingValues,
    val sectionSpacing: Dp,
    val cardSurfaceColor: Color,
    val navSurfaceColor: Color,
    val cardBorderBrush: Brush,
    val glassHighlightBrush: Brush,
    val cardElevation: Dp
)

val LocalFinovaColors = staticCompositionLocalOf {
    FinovaSemanticColors(
        positive = FinovaEmerald,
        positiveContainer = FinovaEmeraldContainerDark,
        negative = FinovaRed,
        negativeContainer = FinovaRedContainerDark,
        info = FinovaBlue,
        infoContainer = FinovaBlueContainerDark,
        warning = FinovaAmber,
        warningContainer = FinovaAmberContainerDark,
        cardBorder = DarkOutline,
        cardElevated = DarkSurfaceVariant,
        isDark = true
    )
}

val LocalFinovaDesign = staticCompositionLocalOf {
    val cfg = AppearanceConfig.Default
    FinovaDesignTokens(
        config = cfg,
        isDark = true,
        isGlass = true,
        isPremium = false,
        isMinimal = false,
        accent = FinovaEmerald,
        onAccent = Color(0xFF022015),
        accentContainer = FinovaEmeraldContainerDark,
        onAccentContainer = FinovaEmeraldLight,
        cardRadius = 20.dp,
        cardShape = RoundedCornerShape(20.dp),
        buttonShape = RoundedCornerShape(14.dp),
        cardPadding = PaddingValues(16.dp),
        sectionSpacing = 14.dp,
        cardSurfaceColor = DarkSurfaceVariant,
        navSurfaceColor = DarkSurface,
        cardBorderBrush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), DarkOutline)),
        glassHighlightBrush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)),
        cardElevation = 0.dp
    )
}

@Composable
fun FinovaTheme(
    appearance: AppearanceConfig = AppearanceConfig.Default,
    content: @Composable () -> Unit
) {
    val darkTheme = when (appearance.themeMode.uppercase()) {
        "LIGHT" -> false
        "SYSTEM" -> isSystemInDarkTheme()
        else -> true
    }

    val rawAccent = AppearancePresets.parseColor(appearance.accentColorHex, FinovaEmerald)
    // Ensure white accent remains visible in light mode
    val accent = if (!darkTheme && rawAccent.red > 0.9f && rawAccent.green > 0.9f && rawAccent.blue > 0.9f) {
        Color(0xFF334155)
    } else rawAccent
    val onAccent = AppearancePresets.contrastOn(accent)
    val accentContainer = if (darkTheme) lerp(DarkSurface, accent, 0.24f) else lerp(Color.White, accent, 0.16f)
    val onAccentContainer = if (darkTheme) lerp(accent, Color.White, 0.55f) else lerp(accent, Color.Black, 0.40f)

    // Semantic financial colors ALWAYS keep their meaning regardless of user accent color
    val semanticColors = if (darkTheme) {
        FinovaSemanticColors(
            positive = FinovaEmerald,
            positiveContainer = FinovaEmeraldContainerDark,
            negative = FinovaRed,
            negativeContainer = FinovaRedContainerDark,
            info = FinovaBlue,
            infoContainer = FinovaBlueContainerDark,
            warning = FinovaAmber,
            warningContainer = FinovaAmberContainerDark,
            cardBorder = DarkOutline,
            cardElevated = DarkSurfaceVariant,
            isDark = true
        )
    } else {
        FinovaSemanticColors(
            positive = FinovaEmeraldDark,
            positiveContainer = FinovaEmeraldContainerLight,
            negative = Color(0xFFDC2626),
            negativeContainer = FinovaRedContainerLight,
            info = Color(0xFF2563EB),
            infoContainer = FinovaBlueContainerLight,
            warning = Color(0xFFD97706),
            warningContainer = FinovaAmberContainerLight,
            cardBorder = LightOutlineSubtle,
            cardElevated = LightSurface,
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
        else -> RoundedCornerShape((appearance.cardCornerRadiusDp * 0.72f).dp)
    }

    val baseBg = if (darkTheme) DarkBackground else LightBackground
    val baseCard = if (darkTheme) DarkSurfaceVariant else LightSurface
    val cardSurfaceColor = when {
        isGlass -> {
            // Dynamic translucency controlled by user slider (kept legible!)
            val minA = if (darkTheme) 0.38f else 0.56f
            val maxA = if (darkTheme) 0.90f else 0.95f
            val alpha = maxA - (appearance.surfaceTransparency.coerceIn(0f, 1f) * (maxA - minA))
            baseCard.copy(alpha = alpha)
        }
        isPremium -> if (darkTheme) Color(0xFF151E26) else Color(0xFFFFFFFF)
        else -> if (darkTheme) Color(0xFF10171D) else Color(0xFFFFFFFF)
    }

    val navSurfaceColor = when {
        isGlass -> (if (darkTheme) Color(0xFF101922) else Color(0xFFFFFFFF)).copy(
            alpha = (0.86f - appearance.surfaceTransparency * 0.30f).coerceIn(0.48f, 0.92f)
        )
        isPremium -> if (darkTheme) Color(0xFF121A22) else Color(0xFFFFFFFF)
        else -> if (darkTheme) DarkSurface else LightSurface
    }

    val cardBorderBrush = when {
        isGlass -> {
            val sheenAlpha = (0.14f + 0.32f * appearance.glassIntensity).coerceIn(0.10f, 0.52f)
            if (darkTheme) {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = sheenAlpha),
                        accent.copy(alpha = sheenAlpha * 0.45f),
                        Color.White.copy(alpha = sheenAlpha * 0.16f)
                    )
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        accent.copy(alpha = sheenAlpha * 0.55f),
                        Color(0xFFCBD5E1).copy(alpha = 0.55f)
                    )
                )
            }
        }
        isPremium -> Brush.linearGradient(
            colors = if (darkTheme) listOf(accent.copy(alpha = 0.32f), DarkOutline)
            else listOf(accent.copy(alpha = 0.25f), LightOutline)
        )
        else -> Brush.linearGradient(
            colors = listOf(semanticColors.cardBorder.copy(alpha = 0.65f), semanticColors.cardBorder.copy(alpha = 0.65f))
        )
    }

    val glassHighlightBrush = when {
        isGlass -> {
            val gAlpha = (0.04f + 0.14f * appearance.glassIntensity).coerceIn(0.02f, 0.20f)
            Brush.linearGradient(
                colors = listOf(
                    (if (darkTheme) Color.White else Color.White).copy(alpha = gAlpha),
                    accent.copy(alpha = gAlpha * 0.35f),
                    Color.Transparent
                )
            )
        }
        isPremium -> Brush.verticalGradient(
            colors = listOf(
                (if (darkTheme) Color.White else accent).copy(alpha = if (darkTheme) 0.04f else 0.03f),
                Color.Transparent
            )
        )
        else -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    val tokens = FinovaDesignTokens(
        config = appearance,
        isDark = darkTheme,
        isGlass = isGlass,
        isPremium = isPremium,
        isMinimal = isMinimal,
        accent = accent,
        onAccent = onAccent,
        accentContainer = accentContainer,
        onAccentContainer = onAccentContainer,
        cardRadius = radius,
        cardShape = cardShape,
        buttonShape = buttonShape,
        cardPadding = PaddingValues((15f * densityOpt.scale).dp),
        sectionSpacing = (13f * densityOpt.scale).dp,
        cardSurfaceColor = cardSurfaceColor,
        navSurfaceColor = navSurfaceColor,
        cardBorderBrush = cardBorderBrush,
        glassHighlightBrush = glassHighlightBrush,
        cardElevation = when {
            isPremium -> if (darkTheme) 6.dp else 8.dp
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
            secondary = FinovaBlue,
            onSecondary = Color.White,
            secondaryContainer = FinovaBlueContainerDark,
            onSecondaryContainer = FinovaBlueLight,
            tertiary = FinovaAmber,
            onTertiary = Color(0xFF281900),
            tertiaryContainer = FinovaAmberContainerDark,
            onTertiaryContainer = Color(0xFFFCD34D),
            error = FinovaRed,
            onError = Color.White,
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
            surfaceContainerHighest = Color(0xFF222E39),
            outline = DarkOutline,
            outlineVariant = DarkOutlineSubtle
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = accentContainer,
            onPrimaryContainer = onAccentContainer,
            secondary = Color(0xFF2563EB),
            onSecondary = Color.White,
            secondaryContainer = FinovaBlueContainerLight,
            onSecondaryContainer = Color(0xFF1E3A8A),
            tertiary = Color(0xFFD97706),
            onTertiary = Color.White,
            tertiaryContainer = FinovaAmberContainerLight,
            onTertiaryContainer = Color(0xFF78350F),
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = FinovaRedContainerLight,
            onErrorContainer = Color(0xFF7F1D1D),
            background = baseBg,
            onBackground = LightTextPrimary,
            surface = if (isGlass) Color.Transparent else LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightTextSecondary,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF8FAFC),
            surfaceContainer = cardSurfaceColor,
            surfaceContainerHigh = LightSurfaceHigh,
            surfaceContainerHighest = Color(0xFFCBD5E1),
            outline = LightOutline,
            outlineVariant = LightOutlineSubtle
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
 * Battery-friendly ambient aurora backdrop used strictly behind Liquid Glass & Premium surfaces.
 * Uses GPU-efficient radial gradients + optional gentle blur strictly on decorative backdrop orbs.
 */
@Composable
fun FinovaAmbientBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val design = FinovaDesign.current
    val baseBg = if (design.isDark) DarkBackground else LightBackground

    Box(modifier = modifier.fillMaxSize()) {
        // Base background
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = baseBg)
        }
        // Ambient frosted orbs behind Liquid Glass (or subtle glow in Premium)
        if (design.isGlass || design.isPremium) {
            val intensity = if (design.isGlass) design.config.glassIntensity else 0.25f
            val blurMod = if (design.isGlass && design.config.blurRadiusDp > 1f) {
                Modifier.blur((design.config.blurRadiusDp * 1.4f).dp)
            } else Modifier

            Canvas(modifier = Modifier.fillMaxSize().then(blurMod)) {
                val orbAlpha = if (design.isDark) 0.16f + 0.24f * intensity else 0.14f + 0.20f * intensity
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(design.accent.copy(alpha = orbAlpha), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.14f),
                        radius = size.maxDimension * 0.48f
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.maxDimension * 0.48f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(FinovaBlue.copy(alpha = orbAlpha * 0.78f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.36f),
                        radius = size.maxDimension * 0.44f
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.36f),
                    radius = size.maxDimension * 0.44f
                )
                if (design.isGlass) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(design.accent.copy(alpha = orbAlpha * 0.55f), Color.Transparent),
                            center = Offset(size.width * 0.35f, size.height * 0.84f),
                            radius = size.maxDimension * 0.42f
                        ),
                        center = Offset(size.width * 0.35f, size.height * 0.84f),
                        radius = size.maxDimension * 0.42f
                    )
                }
            }
        }
        content()
    }
}
