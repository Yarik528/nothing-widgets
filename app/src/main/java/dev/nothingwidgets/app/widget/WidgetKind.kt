package dev.nothingwidgets.app.widget

import androidx.annotation.StringRes
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.provideContent
import android.content.Context
import android.appwidget.AppWidgetManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.runtime.Composable
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.settings.WidgetColors
import dev.nothingwidgets.app.settings.WidgetPrefs
import kotlin.reflect.KClass

enum class WidgetKind(
    val key: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    /** Human-readable suggested sizes. */
    val cells: String,
    val receiver: KClass<out GlanceAppWidgetReceiver>,
    create: () -> BaseWidget,
) {
    CLOCK("clock", R.string.widget_clock_name, R.string.widget_clock_desc, "2×2 · 4×2", ClockWidgetReceiver::class, { ClockWidget() }),
    ANALOG("analog", R.string.widget_analog_name, R.string.widget_analog_desc, "2×2 · 4×2", AnalogClockWidgetReceiver::class, { AnalogClockWidget() }),
    WEATHER("weather", R.string.widget_weather_name, R.string.widget_weather_desc, "4×2", WeatherWidgetReceiver::class, { WeatherWidget() }),
    BATTERY("battery", R.string.widget_battery_name, R.string.widget_battery_desc, "2×2 · 4×2", BatteryWidgetReceiver::class, { BatteryWidget() }),
    LIST("list", R.string.widget_list_name, R.string.widget_list_desc, "4×2 · 4×3", ListWidgetReceiver::class, { ListWidget() }),
    QUOTE("quote", R.string.widget_quote_name, R.string.widget_quote_desc, "2×2 · 4×2", QuoteWidgetReceiver::class, { QuoteWidget() }),
    STEPS("steps", R.string.widget_steps_name, R.string.widget_steps_desc, "2×2 · 4×2", StepsWidgetReceiver::class, { StepsWidget() }),
    PHOTO("photo", R.string.widget_photo_name, R.string.widget_photo_desc, "2×2 · 4×2+", PhotoWidgetReceiver::class, { PhotoWidget() }),
    TOGGLES("toggles", R.string.widget_toggles_name, R.string.widget_toggles_desc, "4×1 · 2×2", TogglesWidgetReceiver::class, { TogglesWidget() });

    /** Shared widget instance used to drive updates. Glance widgets hold no per-instance state. */
    val widget: BaseWidget by lazy { create() }

    val receiverClassName: String get() = receiver.java.name

    companion object {
        fun fromReceiver(className: String?): WidgetKind? = entries.firstOrNull { it.receiverClassName == className }

        /** Kind of the widget instance that launched the configuration activity, if any. */
        fun fromWidgetId(context: Context, appWidgetId: Int): WidgetKind? {
            if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return null
            val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId) ?: return null
            return fromReceiver(info.provider?.className)
        }
    }
}

/** Sizes (in dp) Glance pre-composes layouts for; the closest match drives responsive layouts. */
object WidgetSizes {
    val ALL: Set<DpSize> = setOf(
        DpSize(110.dp, 110.dp), // 2x2
        DpSize(110.dp, 180.dp), // 2x3
        DpSize(250.dp, 110.dp), // 4x2
        DpSize(250.dp, 180.dp), // 4x3
        DpSize(110.dp, 40.dp), // 2x1
        DpSize(180.dp, 40.dp), // 3x1
        DpSize(250.dp, 40.dp), // 4x1
    )
}

abstract class BaseWidget : GlanceAppWidget() {
    abstract val kind: WidgetKind

    final override val sizeMode: SizeMode = SizeMode.Responsive(WidgetSizes.ALL)

    open val cornerRadius: Dp = 22.dp
    open val padding: Dp = 14.dp

    /** Optional suspend work (sensor reads, cache checks) whose result is passed to [Content]. */
    protected open suspend fun loadState(context: Context, prefs: WidgetPrefs, glanceId: GlanceId): Any? = null

    final override suspend fun provideGlance(context: Context, glanceId: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val prefs = WidgetPrefs.load(context, kind, appWidgetId)
        val colors = prefs.colors(context)
        val state = loadState(context, prefs, glanceId)
        provideContent {
            WidgetFrame(colors, cornerRadius = cornerRadius, padding = padding) {
                Content(prefs, colors, state)
            }
        }
    }

    @Composable
    abstract fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?)

    override suspend fun onDelete(context: Context, glanceId: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            Prefs.clearPrefix(context, "w$appWidgetId.")
        }
    }
}
