package cn.b4qaq.simplefetchdroid.ui.compose

import android.content.Context
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.PaletteStyle

/** SF Next 主题偏好（独立 SharedPreferences，与主线 View 主题互不影响）。
 *  按 Mochi ThemeController 指南保存完整参数，而不只是当前明暗值。 */
object NextTheme {
    private const val SP = "sfnext_prefs"
    private const val KEY_SCHEME = "scheme"
    private const val KEY_KEY_COLOR = "key_color"
    private const val KEY_CUSTOM_COLOR = "custom_key_color"
    private const val KEY_CUSTOM_CHROMA = "custom_chroma"
    private const val KEY_PALETTE = "palette"
    private const val KEY_CONTRAST = "contrast"
    private const val KEY_PURE_BLACK = "pure_black"

    const val DEFAULT_KEY_COLOR = 0xFF3D7DFEL

    /** 主题色预设：保留默认蓝，并提供常用种子色。 */
    val PRESET_COLORS: List<Pair<String, Long>> = listOf(
        "默认蓝" to DEFAULT_KEY_COLOR,
        "系统蓝" to 0xFF0A84FFL,
        "靛紫" to 0xFF8B6BFFL,
        "玫红" to 0xFFFF5E8AL,
        "暖橙" to 0xFFFF9500L,
        "青绿" to 0xFF2B6A5AL,
        "薄荷" to 0xFF30D158L,
        "珊瑚" to 0xFFFF453AL,
    )

    /** 兼容旧版保存的 "system" / "light" / "dark"，缺失时回退到系统跟随。 */
    fun schemeMode(ctx: Context): ColorSchemeMode =
        ColorSchemeMode.entries.firstOrNull { it.name == ctx.getSharedPreferences(SP, 0).getString(KEY_SCHEME, "System") }
            ?: when (ctx.getSharedPreferences(SP, 0).getString(KEY_SCHEME, "system")) {
                "light" -> ColorSchemeMode.Light
                "dark" -> ColorSchemeMode.Dark
                else -> ColorSchemeMode.System
            }

    fun setSchemeMode(ctx: Context, v: ColorSchemeMode) {
        ctx.getSharedPreferences(SP, 0).edit().putString(KEY_SCHEME, v.name).apply()
    }

    fun keyColor(ctx: Context): Long =
        ctx.getSharedPreferences(SP, 0).getLong(KEY_KEY_COLOR, DEFAULT_KEY_COLOR)

    fun setKeyColor(ctx: Context, argb: Long) {
        ctx.getSharedPreferences(SP, 0).edit().putLong(KEY_KEY_COLOR, argb).apply()
    }

    /** 自定义主题色调色板记住的颜色与彩度（0..1），再次打开自定义时沿用。 */
    fun customColor(ctx: Context): Long =
        ctx.getSharedPreferences(SP, 0).getLong(KEY_CUSTOM_COLOR, DEFAULT_KEY_COLOR)

    fun setCustomColor(ctx: Context, argb: Long) {
        ctx.getSharedPreferences(SP, 0).edit().putLong(KEY_CUSTOM_COLOR, argb).apply()
    }

    fun customChroma(ctx: Context): Float =
        ctx.getSharedPreferences(SP, 0).getFloat(KEY_CUSTOM_CHROMA, 0.75f).coerceIn(0f, 1f)

    fun setCustomChroma(ctx: Context, v: Float) {
        ctx.getSharedPreferences(SP, 0).edit().putFloat(KEY_CUSTOM_CHROMA, v.coerceIn(0f, 1f)).apply()
    }

    fun paletteStyle(ctx: Context): PaletteStyle =
        PaletteStyle.entries.firstOrNull { it.name == ctx.getSharedPreferences(SP, 0).getString(KEY_PALETTE, "") }
            ?: PaletteStyle.TonalSpot

    fun setPaletteStyle(ctx: Context, v: PaletteStyle) {
        ctx.getSharedPreferences(SP, 0).edit().putString(KEY_PALETTE, v.name).apply()
    }

    fun contrastLevel(ctx: Context): Double =
        ctx.getSharedPreferences(SP, 0).getString(KEY_CONTRAST, "0.0")?.toDoubleOrNull()?.coerceIn(-1.0, 1.0)
            ?: 0.0

    fun setContrastLevel(ctx: Context, v: Double) {
        ctx.getSharedPreferences(SP, 0).edit().putString(KEY_CONTRAST, v.coerceIn(-1.0, 1.0).toString()).apply()
    }

    fun pureBlackDark(ctx: Context): Boolean =
        ctx.getSharedPreferences(SP, 0).getBoolean(KEY_PURE_BLACK, false)

    fun setPureBlackDark(ctx: Context, v: Boolean) {
        ctx.getSharedPreferences(SP, 0).edit().putBoolean(KEY_PURE_BLACK, v).apply()
    }
}
