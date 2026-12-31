package dev.nothingwidgets.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.dot.AnalogClockRenderer
import dev.nothingwidgets.app.settings.ClockFormat
import dev.nothingwidgets.app.settings.ClockStyle
import dev.nothingwidgets.app.settings.WidgetColors
import dev.nothingwidgets.app.settings.WidgetPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale

/**
 * Minute-precise updates: Android never delivers time-tick broadcasts to manifest receivers,
 * so every clock update arms a one-shot alarm for the next minute boundary.
 */
object ClockScheduler {
    private const val REQUEST_CODE = 7101

    @android.annotation.SuppressLint("MissingPermission") // guarded by canScheduleExactAlarms() and try/catch
    fun scheduleNext(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val now = System.currentTimeMillis()
        val nextMinute = now - now % 60_000L + 60_000L + 1_000L
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, TickReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarms.canScheduleExactAlarms()) {
                alarms.setExact(AlarmManager.RTC, nextMinute, pending)
            } else {
                alarms.set(AlarmManager.RTC, nextMinute, pending)
            }
        } catch (e: SecurityException) {
            alarms.set(AlarmManager.RTC, nextMinute, pending)
        }
    }

    suspend fun updateClocks(context: Context) {
        WidgetKind.CLOCK.widget.updateAll(context)
        WidgetKind.ANALOG.widget.updateAll(context)
    }
}

class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ClockScheduler.updateClocks(context)
            } finally {
                ClockScheduler.scheduleNext(context)
                pending.finish()
            }
        }
    }
}

/** Re-publishes widgets after system events that change what they display. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED ->
                        WidgetKind.BATTERY.widget.updateAll(context)
                    else -> {
                        ClockScheduler.updateClocks(context)
                        WidgetKind.BATTERY.widget.updateAll(context)
                        WidgetKind.WEATHER.widget.updateAll(context)
                        ClockScheduler.scheduleNext(context)
                    }
                }
            } catch (e: Exception) {
                // Ignore: the next scheduled update will retry.
            } finally {
                pending.finish()
            }
        }
    }
}

internal fun clockParts(prefs: WidgetPrefs, context: Context): Triple<String, String, String> {
    val now = LocalTime.now()
    val today = LocalDate.now()
    val locale = Locale.getDefault()
    val format = prefs.enum("format", ClockFormat.SYSTEM)
    val h24 = when (format) {
        ClockFormat.H24 -> true
        ClockFormat.H12 -> false
        ClockFormat.SYSTEM -> DateFormat.is24HourFormat(context)
    }
    val hour = if (h24) now.hour else now.hour.mod(12).let { if (it == 0) 12 else it }
    val hh = String.format(Locale.ROOT, "%02d", hour)
    val mm = String.format(Locale.ROOT, "%02d", now.minute)
    val day = today.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).uppercase(locale)
    val date = today.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", locale)).uppercase(locale)
    return Triple(hh, mm, "$day $date")
}

class ClockWidget : BaseWidget() {
    override val kind get() = WidgetKind.CLOCK

    override suspend fun loadState(context: Context, prefs: WidgetPrefs, glanceId: GlanceId): Any? {
        ClockScheduler.scheduleNext(context)
        return null
    }

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val context = LocalContext.current
        val size = LocalSize.current
        val (hh, mm, dateLabel) = clockParts(prefs, context)
        val showDate = prefs.bool("showDate", true)
        val stacked = when (prefs.enum("style", ClockStyle.AUTO)) {
            ClockStyle.STACKED -> true
            ClockStyle.INLINE -> false
            ClockStyle.AUTO -> size.width < size.height * 1.25f
        }
        if (stacked) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                DotImage(listOf(hh, mm), colors.foreground, size.width - padding * 2, size.height * 0.62f)
                if (showDate) {
                    Spacer(GlanceModifier.height(6.dp))
                    MonoLabel(dateLabel, colors.secondary, 11, align = TextAlign.Center)
                }
            }
        } else {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                DotImage(listOf("$hh:$mm"), colors.foreground, size.width * 0.58f, size.height * 0.72f)
                Spacer(GlanceModifier.width(12.dp))
                Column(verticalAlignment = Alignment.Vertical.CenterVertically) {
                    MonoLabel(dateLabel.substringBefore(' '), colors.accent, 14)
                    if (showDate) {
                        Spacer(GlanceModifier.height(2.dp))
                        MonoLabel(dateLabel.substringAfter(' '), colors.secondary, 11)
                    }
                }
            }
        }
    }
}

class ClockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ClockWidget()
}

class AnalogClockWidget : BaseWidget() {
    override val kind get() = WidgetKind.ANALOG

    /** The round face reads best inside a circular tile. */
    override val cornerRadius = 100.dp

    override suspend fun loadState(context: Context, prefs: WidgetPrefs, glanceId: GlanceId): Any? {
        ClockScheduler.scheduleNext(context)
        return null
    }

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val context = LocalContext.current
        val size = LocalSize.current
        val (hh, mm, dateLabel) = clockParts(prefs, context)
        val wide = size.width > size.height * 1.5f
        val face = minOf(size.width, size.height) - padding * 2
        val facePx = (face.value * context.density()).toInt().coerceAtLeast(32)
        val bitmap = AnalogClockRenderer.render(
            sizePx = facePx,
            fg = colors.foreground.toArgb(),
            accent = colors.accent.toArgb(),
            bg = colors.background.toArgb(),
        )
        if (wide) {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Image(
                    provider = ImageProvider(bitmap),
                    contentDescription = context.getString(R.string.analog_cd),
                    modifier = GlanceModifier.size(face),
                    contentScale = ContentScale.Fit,
                )
                Spacer(GlanceModifier.width(10.dp))
                Column(verticalAlignment = Alignment.Vertical.CenterVertically) {
                    DotImage(listOf("$hh:$mm"), colors.foreground, size.width - face - 40.dp, size.height * 0.3f)
                    Spacer(GlanceModifier.height(6.dp))
                    MonoLabel(dateLabel, colors.secondary, 11)
                }
            }
        } else {
            Box(
                modifier = GlanceModifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(bitmap),
                    contentDescription = context.getString(R.string.analog_cd),
                    modifier = GlanceModifier.size(face),
                    contentScale = ContentScale.Fit,
                )
            }
        }
    }
}

class AnalogClockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = AnalogClockWidget()
}
