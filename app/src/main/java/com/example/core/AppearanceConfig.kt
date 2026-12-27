package com.example.core

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class ThemeModeOption(val id: String, val labelEs: String, val labelEn: String) {
    LIGHT("LIGHT", "Claro", "Light"),
    DARK("DARK", "Oscuro", "Dark"),
    SYSTEM("SYSTEM", "Automático", "System")
}

enum class VisualStyleOption(val id: String, val labelEs: String, val labelEn: String, val descEs: String, val descEn: String) {
    PREMIUM("PREMIUM", "Premium", "Premium", "Editorial cálido y sólido", "Warm editorial & solid"),
    LIQUID_GLASS("LIQUID_GLASS", "Liquid Glass", "Liquid Glass", "Cristal translúcido", "Frosted crystal"),
    MINIMAL("MINIMAL", "Minimalista", "Minimalist", "Limpio y directo", "Clean & crisp")
}

enum class ButtonStyleOption(val id: String, val labelEs: String, val labelEn: String) {
    PILL("PILL", "Píldora", "Pill"),
    FILLED("FILLED", "Sólido", "Filled"),
    GRADIENT("GRADIENT", "Degradado", "Gradient"),
    OUTLINED("OUTLINED", "Contorno", "Outlined")
}

enum class ChartStyleOption(val id: String, val labelEs: String, val labelEn: String) {
    GRADIENT("GRADIENT", "Degradado", "Gradient"),
    SOLID("SOLID", "Sólido", "Solid"),
    MINIMAL("MINIMAL", "Minimalista", "Minimal")
}

enum class VisualDensityOption(val id: String, val labelEs: String, val labelEn: String, val scale: Float) {
    COMPACT("COMPACT", "Compacta", "Compact", 0.80f),
    COMFORTABLE("COMFORTABLE", "Cómoda", "Comfortable", 1.0f),
    SPACIOUS("SPACIOUS", "Amplia", "Spacious", 1.22f)
}

@Immutable
data class AccentPreset(
    val nameEs: String,
    val nameEn: String,
    val hex: String
)

object AppearancePresets {
    const val DEFAULT_ACCENT_HEX = "#124B38"

    val accents = listOf(
        AccentPreset("Verde bosque", "Forest Green", "#124B38"),
        AccentPreset("Esmeralda", "Emerald", "#1B7552"),
        AccentPreset("Terracota", "Terracotta", "#AD4526"),
        AccentPreset("Naranja cálido", "Warm Orange", "#E77A38"),
        AccentPreset("Negro suave", "Soft Ink", "#171717"),
        AccentPreset("Azul océano", "Ocean Blue", "#0284C7"),
        AccentPreset("Azul eléctrico", "Electric Blue", "#2563EB"),
        AccentPreset("Morado", "Purple", "#7C3AED"),
        AccentPreset("Dorado", "Gold", "#C89B2B"),
        AccentPreset("Rosa", "Pink", "#D6457A"),
        AccentPreset("Turquesa", "Turquoise", "#148F86")
    )

    fun parseColor(hex: String, fallback: Color = Color(0xFF124B38)): Color = try {
        val clean = if (hex.startsWith("#")) hex else "#$hex"
        Color(android.graphics.Color.parseColor(clean))
    } catch (_: Exception) {
        fallback
    }

    fun isValidHex(hex: String): Boolean =
        Regex("^#?[0-9A-Fa-f]{6}$").matches(hex.trim())

    fun normalizeHex(hex: String): String {
        val clean = hex.trim().removePrefix("#").uppercase()
        return if (clean.length == 6 && clean.all { it in "0123456789ABCDEF" }) "#$clean" else DEFAULT_ACCENT_HEX
    }

    fun contrastOn(color: Color): Color {
        val lum = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
        return if (lum > 0.62f) Color(0xFF171717) else Color(0xFFFFFFFF)
    }

    fun toHsl(color: Color): FloatArray {
        val out = FloatArray(3)
        android.graphics.Color.colorToHSV(
            android.graphics.Color.rgb(
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt()
            ),
            out
        )
        return out
    }

    fun fromHsv(hue: Float, sat: Float, value: Float): String {
        val argb = android.graphics.Color.HSVToColor(
            floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
        )
        return String.format("#%06X", 0xFFFFFF and argb)
    }
}

@Immutable
data class AppearanceConfig(
    val themeMode: String = "LIGHT",
    val visualStyle: String = "PREMIUM",
    val accentColorHex: String = AppearancePresets.DEFAULT_ACCENT_HEX,
    val customAccentColors: List<String> = emptyList(),
    val glassIntensity: Float = 0.68f,
    val surfaceTransparency: Float = 0.58f,
    val blurRadiusDp: Float = 14f,
    val cardCornerRadiusDp: Float = 24f,
    val buttonStyle: String = "PILL",
    val chartStyle: String = "SOLID",
    val visualDensity: String = "COMFORTABLE"
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "themeMode" to themeMode,
        "visualStyle" to visualStyle,
        "accentColorHex" to AppearancePresets.normalizeHex(accentColorHex),
        "customAccentColors" to customAccentColors.distinct().take(8),
        "glassIntensity" to glassIntensity.toDouble().coerceIn(0.0, 1.0),
        "surfaceTransparency" to surfaceTransparency.toDouble().coerceIn(0.0, 1.0),
        "blurRadiusDp" to blurRadiusDp.toDouble().coerceIn(0.0, 28.0),
        "cardCornerRadiusDp" to cardCornerRadiusDp.toDouble().coerceIn(8.0, 32.0),
        "buttonStyle" to buttonStyle,
        "chartStyle" to chartStyle,
        "visualDensity" to visualDensity
    )

    companion object {
        val Default = AppearanceConfig()

        fun fromProfile(p: UserProfile): AppearanceConfig = AppearanceConfig(
            themeMode = p.themeMode.ifBlank { "LIGHT" },
            visualStyle = p.visualStyle.ifBlank { "PREMIUM" },
            accentColorHex = AppearancePresets.normalizeHex(p.accentColorHex.ifBlank { AppearancePresets.DEFAULT_ACCENT_HEX }),
            customAccentColors = p.customAccentColors.filter { AppearancePresets.isValidHex(it) }.map { AppearancePresets.normalizeHex(it) }.distinct().take(8),
            glassIntensity = p.glassIntensity.toFloat().coerceIn(0f, 1f),
            surfaceTransparency = p.surfaceTransparency.toFloat().coerceIn(0f, 1f),
            blurRadiusDp = p.blurRadiusDp.toFloat().coerceIn(0f, 28f),
            cardCornerRadiusDp = p.cardCornerRadiusDp.toFloat().coerceIn(8f, 32f),
            buttonStyle = p.buttonStyle.ifBlank { "PILL" },
            chartStyle = p.chartStyle.ifBlank { "SOLID" },
            visualDensity = p.visualDensity.ifBlank { "COMFORTABLE" }
        )
    }
}

object AppearancePrefs {
    private const val PREFS = "finova_appearance_prefs_v2"
    private const val KEY_JSON = "config_json"

    fun save(context: Context, config: AppearanceConfig) {
        val json = JSONObject().apply {
            put("themeMode", config.themeMode)
            put("visualStyle", config.visualStyle)
            put("accentColorHex", config.accentColorHex)
            put("customAccentColors", JSONArray(config.customAccentColors))
            put("glassIntensity", config.glassIntensity.toDouble())
            put("surfaceTransparency", config.surfaceTransparency.toDouble())
            put("blurRadiusDp", config.blurRadiusDp.toDouble())
            put("cardCornerRadiusDp", config.cardCornerRadiusDp.toDouble())
            put("buttonStyle", config.buttonStyle)
            put("chartStyle", config.chartStyle)
            put("visualDensity", config.visualDensity)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_JSON, json.toString())
            .apply()
    }

    fun load(context: Context): AppearanceConfig {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JSON, null)
            ?: return AppearanceConfig.Default
        return try {
            val j = JSONObject(raw)
            val customArr = j.optJSONArray("customAccentColors")
            val customList = if (customArr != null) {
                (0 until customArr.length()).mapNotNull { customArr.optString(it).takeIf { s -> AppearancePresets.isValidHex(s) } }
            } else emptyList()
            AppearanceConfig(
                themeMode = j.optString("themeMode", "LIGHT"),
                visualStyle = j.optString("visualStyle", "PREMIUM"),
                accentColorHex = AppearancePresets.normalizeHex(j.optString("accentColorHex", AppearancePresets.DEFAULT_ACCENT_HEX)),
                customAccentColors = customList.take(8),
                glassIntensity = j.optDouble("glassIntensity", 0.68).toFloat().coerceIn(0f, 1f),
                surfaceTransparency = j.optDouble("surfaceTransparency", 0.58).toFloat().coerceIn(0f, 1f),
                blurRadiusDp = j.optDouble("blurRadiusDp", 14.0).toFloat().coerceIn(0f, 28f),
                cardCornerRadiusDp = j.optDouble("cardCornerRadiusDp", 24.0).toFloat().coerceIn(8f, 32f),
                buttonStyle = j.optString("buttonStyle", "PILL"),
                chartStyle = j.optString("chartStyle", "SOLID"),
                visualDensity = j.optString("visualDensity", "COMFORTABLE")
            )
        } catch (_: Exception) {
            AppearanceConfig.Default
        }
    }
}
