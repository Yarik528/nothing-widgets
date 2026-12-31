package dev.nothingwidgets.app.widget

import android.content.Context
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
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.TextAlign
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.data.Weather
import dev.nothingwidgets.app.data.WeatherRepository
import dev.nothingwidgets.app.data.WeatherWorker
import dev.nothingwidgets.app.dot.DotWeatherIcon
import dev.nothingwidgets.app.dot.WeatherIcon
import dev.nothingwidgets.app.settings.TempUnit
import dev.nothingwidgets.app.settings.WidgetColors
import dev.nothingwidgets.app.settings.WidgetPrefs
import java.time.format.TextStyle
import java.util.Locale

class WeatherWidget : BaseWidget() {
    override val kind get() = WidgetKind.WEATHER

    /** Serves the cached forecast immediately and asks WorkManager for a refresh when it is stale. */
    override suspend fun loadState(context: Context, prefs: WidgetPrefs, glanceId: GlanceId): Any? {
        val lat = prefs.double("weather.lat", WeatherRepository.DEFAULT_LAT)
        val lon = prefs.double("weather.lon", WeatherRepository.DEFAULT_LON)
        val cached = WeatherRepository.cached(prefs.snapshot, lat, lon)
        if (cached == null || System.currentTimeMillis() - cached.updatedAt > WeatherRepository.STALE_MS) {
            WeatherWorker.refreshNow(context)
        }
        return cached
    }

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val weather = state as? Weather
        val size = LocalSize.current
        val context = LocalContext.current
        if (weather == null) {
            Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                    MonoLabel(context.getString(R.string.weather_title), colors.foreground, 12, align = TextAlign.Center)
                    Spacer(GlanceModifier.height(4.dp))
                    BodyText(context.getString(R.string.weather_waiting), colors.secondary, 11, align = TextAlign.Center)
                }
            }
            return
        }
        val unit = prefs.enum("weather.unit", TempUnit.CELSIUS)
        val place = prefs.str("weather.name", WeatherRepository.DEFAULT_NAME).ifBlank { weather.place }.uppercase(Locale.getDefault())
        val wide = size.width > 180.dp
        val tall = size.height > 150.dp
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.Top) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    DotImage(listOf("${weather.temp(unit)}°"), colors.foreground, size.width * 0.4f, size.height * 0.28f)
                    Spacer(GlanceModifier.height(4.dp))
                    MonoLabel(truncate(place, 16), colors.accent, 10)
                    Spacer(GlanceModifier.height(2.dp))
                    BodyText(weather.description(context), colors.secondary, 12)
                }
                if (wide) {
                    Spacer(GlanceModifier.width(8.dp))
                    Column {
                        Detail(context.getString(R.string.weather_feels), "${weather.feels(unit)}°", colors)
                        Detail(context.getString(R.string.weather_high_low), "${weather.high(unit)}° / ${weather.low(unit)}°", colors)
                        Detail(context.getString(R.string.weather_humidity), "${weather.humidity}%", colors)
                        Detail(context.getString(R.string.weather_wind), weather.wind(context, unit), colors)
                        Detail(context.getString(R.string.weather_precip), "${weather.precipProb}%", colors)
                    }
                }
            }
            if (tall) {
                Spacer(GlanceModifier.height(10.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    weather.daily.drop(1).take(3).forEach { day ->
                        Column(
                            modifier = GlanceModifier.defaultWeight(),
                            horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                        ) {
                            MonoLabel(day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(Locale.getDefault()), colors.secondary, 10, align = TextAlign.Center)
                            Spacer(GlanceModifier.height(4.dp))
                            ForecastIcon(DotWeatherIcon.forCode(day.code), 22.dp, colors)
                            Spacer(GlanceModifier.height(4.dp))
                            BodyText("${day.highC.let { c -> if (unit == TempUnit.CELSIUS) c else c * 9 / 5 + 32 }.toInt()}° ${day.lowC.let { c -> if (unit == TempUnit.CELSIUS) c else c * 9 / 5 + 32 }.toInt()}°", colors.foreground, 11, align = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Detail(label: String, value: String, colors: WidgetColors) {
        Row(modifier = GlanceModifier.width(118.dp)) {
            BodyText(label, colors.secondary, 10, modifier = GlanceModifier.width(70.dp))
            Spacer(GlanceModifier.defaultWeight())
            BodyText(value, colors.foreground, 10, bold = true, align = TextAlign.End)
        }
        Spacer(GlanceModifier.height(3.dp))
    }

    @Composable
    private fun ForecastIcon(icon: WeatherIcon, size: androidx.compose.ui.unit.Dp, colors: WidgetColors) {
        val context = LocalContext.current
        val px = (size.value * context.density()).toInt().coerceAtLeast(16)
        val bitmap = DotWeatherIcon.render(px, icon, colors.foreground.toArgb(), colors.accent.toArgb())
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            modifier = GlanceModifier.size(size),
            contentScale = ContentScale.Fit,
        )
    }

    companion object {
        private fun truncate(text: String, max: Int): String = if (text.length <= max) text else text.take(max - 1) + "…"
    }
}

class WeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = WeatherWidget()
}
