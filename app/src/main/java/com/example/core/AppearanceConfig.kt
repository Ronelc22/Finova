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
    MINIMAL("MINIMAL", "Minimalista", "Minimalist", "Limpio y directo", "Clean & crisp"),
    LIQUID_GLASS("LIQUID_GLASS", "Liquid Glass", "Liquid Glass", "Cristal translúcido", "Frosted crystal"),
    PREMIUM("PREMIUM", "Premium", "Premium", "Sólido con profundidad", "Solid depth & shadow")
}

enum class ButtonStyleOption(val id: String, val labelEs: String, val labelEn: String) {
    FILLED("FILLED", "Sólido", "Filled"),
    GRADIENT("GRADIENT", "Degradado", "Gradient"),
    OUTLINED("OUTLINED", "Contorno", "Outlined"),
    PILL("PILL", "Píldora", "Pill")
}

enum class ChartStyleOption(val id: String, val labelEs: String, val labelEn: String) {
    GRADIENT("GRADIENT", "Degradado", "Gradient"),
    SOLID("SOLID", "Sólido", "Solid"),
    MINIMAL("MINIMAL", "Minimalista", "Minimal")
}

enum class VisualDensityOption(val id: String, val labelEs: String, val labelEn: String, val scale: Float) {
    COMPACT("COMPACT", "Compacta", "Compact", 0.78f),
    COMFORTABLE("COMFORTABLE", "Cómoda", "Comfortable", 1.0f),
    SPACIOUS("SPACIOUS", "Amplia", "Spacious", 1.24f)
}

@Immutable
data class AccentPreset(
    val nameEs: String,
    val nameEn: String,
    val hex: String
)

object AppearancePresets {
    const val DEFAULT_ACCENT_HEX = "#10B981"

    val accents = listOf(
        AccentPreset("Esmeralda", "Emerald", "#10B981"),
        AccentPreset("Azul eléctrico", "Electric Blue", "#2563EB"),
        AccentPreset("Azul océano", "Ocean Blue", "#0284C7"),
        AccentPreset("Morado", "Purple", "#7C3AED"),
        AccentPreset("Violeta", "Violet", "#A855F7"),
        AccentPreset("Rojo", "Red", "#EF4444"),
        AccentPreset("Naranja", "Orange", "#F97316"),
        AccentPreset("Dorado", "Gold", "#EAB308"),
        AccentPreset("Rosa", "Pink", "#EC4899"),
        AccentPreset("Turquesa", "Turquoise", "#14B8A6"),
        AccentPreset("Blanco", "White", "#F8FAFC")
    )

    fun parseColor(hex: String, fallback: Color = Color(0xFF10B981)): Color = try {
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
        return if (lum > 0.60f) Color(0xFF0B1115) else Color(0xFFFFFFFF)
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
        return out // [Hue 0..360, Sat 0..1, Val 0..1]
    }

    fun fromHsv(hue: Float, sat: Float, value: Float): String {
        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), sat.coerceIn(0f, 1f), value.coerceIn(0f, 1f)))
        return String.format("#%06X", 0xFFFFFF and argb)
    }
}

@Immutable
data class AppearanceConfig(
    val themeMode: String = "DARK",
    val visualStyle: String = "LIQUID_GLASS",
    val accentColorHex: String = AppearancePresets.DEFAULT_ACCENT_HEX,
    val customAccentColors: List<String> = emptyList(),
    val glassIntensity: Float = 0.72f,
    val surfaceTransparency: Float = 0.65f,
    val blurRadiusDp: Float = 14f,
    val cardCornerRadiusDp: Float = 20f,
    val buttonStyle: String = "FILLED",
    val chartStyle: String = "GRADIENT",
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
            themeMode = p.themeMode.ifBlank { "DARK" },
            visualStyle = p.visualStyle.ifBlank { "LIQUID_GLASS" },
            accentColorHex = AppearancePresets.normalizeHex(p.accentColorHex.ifBlank { AppearancePresets.DEFAULT_ACCENT_HEX }),
            customAccentColors = p.customAccentColors.filter { AppearancePresets.isValidHex(it) }.map { AppearancePresets.normalizeHex(it) }.distinct().take(8),
            glassIntensity = p.glassIntensity.toFloat().coerceIn(0f, 1f),
            surfaceTransparency = p.surfaceTransparency.toFloat().coerceIn(0f, 1f),
            blurRadiusDp = p.blurRadiusDp.toFloat().coerceIn(0f, 28f),
            cardCornerRadiusDp = p.cardCornerRadiusDp.toFloat().coerceIn(8f, 32f),
            buttonStyle = p.buttonStyle.ifBlank { "FILLED" },
            chartStyle = p.chartStyle.ifBlank { "GRADIENT" },
            visualDensity = p.visualDensity.ifBlank { "COMFORTABLE" }
        )
    }
}

object AppearancePrefs {
    private const val PREFS = "finova_appearance_prefs"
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
                themeMode = j.optString("themeMode", "DARK"),
                visualStyle = j.optString("visualStyle", "LIQUID_GLASS"),
                accentColorHex = AppearancePresets.normalizeHex(j.optString("accentColorHex", AppearancePresets.DEFAULT_ACCENT_HEX)),
                customAccentColors = customList.take(8),
                glassIntensity = j.optDouble("glassIntensity", 0.72).toFloat().coerceIn(0f, 1f),
                surfaceTransparency = j.optDouble("surfaceTransparency", 0.65).toFloat().coerceIn(0f, 1f),
                blurRadiusDp = j.optDouble("blurRadiusDp", 14.0).toFloat().coerceIn(0f, 28f),
                cardCornerRadiusDp = j.optDouble("cardCornerRadiusDp", 20.0).toFloat().coerceIn(8f, 32f),
                buttonStyle = j.optString("buttonStyle", "FILLED"),
                chartStyle = j.optString("chartStyle", "GRADIENT"),
                visualDensity = j.optString("visualDensity", "COMFORTABLE")
            )
        } catch (_: Exception) {
            AppearanceConfig.Default
        }
    }
}
