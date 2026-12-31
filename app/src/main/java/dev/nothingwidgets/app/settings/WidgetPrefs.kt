package dev.nothingwidgets.app.settings

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import dev.nothingwidgets.app.widget.WidgetKind

enum class ThemeMode { AUTO, DARK, LIGHT }

enum class AccentMode { MATERIAL_YOU, NOTHING_RED, MONO }

enum class ClockStyle { AUTO, STACKED, INLINE }

enum class ClockFormat { SYSTEM, H24, H12 }

enum class TempUnit { CELSIUS, FAHRENHEIT }

enum class DarkModeMode { SYSTEM, LIGHT, DARK }

/**
 * Settings of one widget instance. Values live under the `w<id>.` namespace; anything that is
 * not set for the instance falls back to `default.<kind>.` (what the user chose in the app) and
 * finally to hard-coded defaults. [widgetId] == INVALID means "the defaults" themselves.
 */
class WidgetPrefs(val snapshot: Snapshot, val kind: WidgetKind, val widgetId: Int) {
    private val own: String? =
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) null else "w$widgetId."
    private val defaults = "default.${kind.key}."

    fun raw(name: String): Any? = own?.let { snapshot.raw(it + name) } ?: snapshot.raw(defaults + name)

    fun str(name: String, default: String): String = raw(name) as? String ?: default
    fun int(name: String, default: Int): Int = raw(name) as? Int ?: default
    fun bool(name: String, default: Boolean): Boolean = raw(name) as? Boolean ?: default
    fun double(name: String, default: Double): Double = raw(name) as? Double ?: default

    inline fun <reified E : Enum<E>> enum(name: String, default: E): E {
        val stored = raw(name) as? String ?: return default
        return enumValues<E>().firstOrNull { it.name == stored } ?: default
    }

    val themeMode: ThemeMode get() = enum("theme", ThemeMode.AUTO)
    val accentMode: AccentMode get() = enum("accent", AccentMode.MATERIAL_YOU)

    fun colors(context: Context): WidgetColors = WidgetPalette.resolve(context, themeMode, accentMode)

    companion object {
        const val INVALID_ID = AppWidgetManager.INVALID_APPWIDGET_ID

        suspend fun load(context: Context, kind: WidgetKind, widgetId: Int): WidgetPrefs =
            WidgetPrefs(Prefs.read(context), kind, widgetId)

        /** Preference key for [name] of [kind]'s instance [widgetId] (or its defaults). */
        fun key(kind: WidgetKind, widgetId: Int, name: String): String =
            if (widgetId == INVALID_ID) "default.${kind.key}.$name" else "w$widgetId.$name"
    }
}

/** Resolved widget palette. */
data class WidgetColors(
    val background: Color,
    val foreground: Color,
    val secondary: Color,
    val accent: Color,
    val isDark: Boolean,
)

object WidgetPalette {
    val NothingRed = Color(0xFFD71921)
    val NothingRedOnDark = Color(0xFFE23B3B)

    private val DarkBg = Color(0xFF161616)
    private val DarkFg = Color(0xFFF2F2F2)
    private val DarkSecondary = Color(0xFF9A9A9A)
    private val LightBg = Color(0xFFF3F1EC)
    private val LightFg = Color(0xFF1B1B1B)
    private val LightSecondary = Color(0xFF6B6B6B)

    fun isNight(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    fun resolve(context: Context, themeMode: ThemeMode, accentMode: AccentMode): WidgetColors {
        val dark = when (themeMode) {
            ThemeMode.AUTO -> isNight(context)
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
        val fg = if (dark) DarkFg else LightFg
        val accent = when (accentMode) {
            AccentMode.MATERIAL_YOU -> materialYou(context, dark) ?: (if (dark) NothingRedOnDark else NothingRed)
            AccentMode.NOTHING_RED -> if (dark) NothingRedOnDark else NothingRed
            AccentMode.MONO -> fg
        }
        return WidgetColors(
            background = if (dark) DarkBg else LightBg,
            foreground = fg,
            secondary = if (dark) DarkSecondary else LightSecondary,
            accent = accent,
            isDark = dark,
        )
    }

    /** Wallpaper-derived accent from the system Material You palette (Android 12+). */
    fun materialYou(context: Context, dark: Boolean): Color? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val res = if (dark) android.R.color.system_accent1_400 else android.R.color.system_accent1_600
        return Color(ContextCompat.getColor(context, res))
    }

    /** Swatch colours for the accent picker. */
    fun accentPreview(context: Context, mode: AccentMode, dark: Boolean): Color = when (mode) {
        AccentMode.MATERIAL_YOU -> materialYou(context, dark) ?: (if (dark) NothingRedOnDark else NothingRed)
        AccentMode.NOTHING_RED -> if (dark) NothingRedOnDark else NothingRed
        AccentMode.MONO -> if (dark) DarkFg else LightFg
    }
}

/** App-level (non widget) settings stored under the `app.` namespace. */
class AppSettings(private val snapshot: Snapshot) {
    val dynamicColor: Boolean get() = snapshot.bool("app.dynamic_color", true)
    val darkMode: DarkModeMode get() = snapshot.str("app.dark_mode", DarkModeMode.SYSTEM.name)
        .let { v -> DarkModeMode.entries.firstOrNull { it.name == v } ?: DarkModeMode.SYSTEM }

    companion object {
        const val KEY_DYNAMIC_COLOR = "app.dynamic_color"
        const val KEY_DARK_MODE = "app.dark_mode"
    }
}
