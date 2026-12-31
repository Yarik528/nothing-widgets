package dev.nothingwidgets.app.ui.preview

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nothingwidgets.app.data.Placeholder
import dev.nothingwidgets.app.data.Quote
import dev.nothingwidgets.app.data.Quotes
import dev.nothingwidgets.app.data.Toggles
import dev.nothingwidgets.app.data.Weather
import dev.nothingwidgets.app.data.TodoList
import dev.nothingwidgets.app.dot.AnalogClockRenderer
import dev.nothingwidgets.app.dot.BatteryArt
import dev.nothingwidgets.app.dot.DotMatrixText
import dev.nothingwidgets.app.dot.DotProgressBar
import dev.nothingwidgets.app.dot.TintedIcon
import dev.nothingwidgets.app.settings.TempUnit
import dev.nothingwidgets.app.settings.WidgetColors
import dev.nothingwidgets.app.settings.WidgetPrefs
import dev.nothingwidgets.app.widget.BatteryStatus
import dev.nothingwidgets.app.widget.WidgetKind
import dev.nothingwidgets.app.widget.clockParts
import androidx.compose.ui.platform.LocalContext

/** Sample values so previews look alive before a widget has any real data. */
data class PreviewData(
    val weather: Weather? = Placeholder.weather(),
    val steps: Int? = 3200,
    val battery: BatteryStatus = BatteryStatus(75, false),
    val photo: Bitmap? = null,
    val quote: Quote? = null,
)

/**
 * Compose rendering of a widget for the in-app gallery and editor. Real widgets are drawn by
 * Glance, but both share the same dot renderer and palette, so previews match closely.
 */
@Composable
fun WidgetPreview(
    kind: WidgetKind,
    prefs: WidgetPrefs,
    modifier: Modifier = Modifier,
    data: PreviewData = PreviewData(),
) {
    val context = LocalContext.current
    val colors = prefs.colors(context)
    Tile(colors, modifier) {
        when (kind) {
            WidgetKind.CLOCK -> ClockPreview(prefs, colors)
            WidgetKind.ANALOG -> AnalogPreview(prefs, colors)
            WidgetKind.WEATHER -> WeatherPreview(prefs, colors, data.weather)
            WidgetKind.BATTERY -> BatteryPreview(prefs, colors, data.battery)
            WidgetKind.LIST -> ListPreview(prefs, colors)
            WidgetKind.QUOTE -> QuotePreview(prefs, colors, data.quote)
            WidgetKind.STEPS -> StepsPreview(prefs, colors, data.steps)
            WidgetKind.PHOTO -> PhotoPreview(prefs, colors, data.photo)
            WidgetKind.TOGGLES -> TogglesPreview(prefs, colors)
        }
    }
}

@Composable
private fun Tile(colors: WidgetColors, modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(colors.background)
            .padding(14.dp),
    ) {
        content()
    }
}

@Composable
private fun Mono(text: String, color: Color, sizeSp: Int = 11, bold: Boolean = true, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = sizeSp.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 0.8.sp,
        textAlign = align,
    )
}

@Composable
private fun Body(text: String, color: Color, sizeSp: Int = 13, modifier: Modifier = Modifier) {
    Text(text = text, modifier = modifier, color = color, fontSize = sizeSp.sp, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ClockPreview(prefs: WidgetPrefs, colors: WidgetColors) {
    val (hh, mm, date) = clockParts(prefs, LocalContext.current)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DotMatrixText(listOf(hh, mm), cell = 8.dp, color = colors.foreground)
        Spacer(Modifier.height(6.dp))
        if (prefs.bool("showDate", true)) Mono(date, colors.secondary)
    }
}

@Composable
private fun AnalogPreview(prefs: WidgetPrefs, colors: WidgetColors) {
    val bitmap = remember(colors) {
        AnalogClockRenderer.render(420, colors.foreground.toArgb(), colors.accent.toArgb(), colors.background.toArgb()).asImageBitmap()
    }
    Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
}

@Composable
private fun WeatherPreview(prefs: WidgetPrefs, colors: WidgetColors, weather: Weather?) {
    val unit = prefs.enum("weather.unit", TempUnit.CELSIUS)
    if (weather == null) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Mono("WEATHER", colors.foreground, 12); Spacer(Modifier.height(4.dp)); Body("Waiting for a network connection…", colors.secondary, 11)
        }
        return
    }
    val place = prefs.str("weather.name", "").ifBlank { weather.place }.uppercase()
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                DotMatrixText("${weather.temp(unit)}°", cell = 8.dp, color = colors.foreground)
                Spacer(Modifier.height(4.dp))
                Mono(place.take(16), colors.accent, 10)
                Spacer(Modifier.height(2.dp))
                Body(weather.description, colors.secondary, 12)
            }
            Column {
                Detail("FEELS LIKE", "${weather.feels(unit)}°", colors)
                Detail("HIGH / LOW", "${weather.high(unit)}° / ${weather.low(unit)}°", colors)
                Detail("HUMIDITY", "${weather.humidity}%", colors)
                Detail("WIND", weather.wind(unit), colors)
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String, colors: WidgetColors) {
    Row(Modifier.width(150.dp)) {
        Body(label, colors.secondary, 10, Modifier.width(86.dp))
        Spacer(Modifier.weight(1f))
        Body(value, colors.foreground, 10)
    }
    Spacer(Modifier.height(2.dp))
}

@Composable
private fun BatteryPreview(prefs: WidgetPrefs, colors: WidgetColors, status: BatteryStatus) {
    val label = if (status.charging) "PLUGGED IN, CHARGING" else "STILL GOING STRONG"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            DotMatrixText("${status.level}%", cell = 8.dp, color = colors.foreground)
            Spacer(Modifier.height(4.dp))
            Mono(label, colors.accent, 9)
            Spacer(Modifier.height(8.dp))
            DotProgressBar(10, status.level / 10, 5.dp, colors.foreground, colors.secondary)
        }
        if (prefs.bool("showArt", true)) {
            val art = remember(colors, status) {
                BatteryArt.render(110, status.level, status.charging, colors.foreground.toArgb(), colors.accent.toArgb()).asImageBitmap()
            }
            Image(bitmap = art, contentDescription = null, modifier = Modifier.size(width = 54.dp, height = 104.dp))
        }
    }
}

@Composable
private fun ListPreview(prefs: WidgetPrefs, colors: WidgetColors) {
    val items = TodoList.decode(prefs.str("items", TodoList.encode(TodoList.DEFAULT)))
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Mono("LIST", colors.foreground, 12)
            Spacer(Modifier.weight(1f))
            Mono("${items.count { it.done }}/${items.size}", colors.secondary, 11)
        }
        Spacer(Modifier.height(8.dp))
        items.take(4).forEach { item ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                val box = Modifier.size(12.dp)
                Box(
                    modifier = if (item.done) {
                        box.background(colors.accent, RoundedCornerShape(3.dp))
                    } else {
                        box.border(1.5.dp, colors.foreground, RoundedCornerShape(3.dp))
                    },
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = item.text,
                    color = if (item.done) colors.secondary else colors.foreground,
                    fontSize = 13.sp,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

@Composable
private fun QuotePreview(prefs: WidgetPrefs, colors: WidgetColors, quote: Quote?) {
    val custom = prefs.str("quote.text", "")
    val shown = if (custom.isNotBlank()) Quote(custom, prefs.str("quote.author", "")) else (quote ?: Quotes.at(prefs.int("index", 0)))
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Body("\u201C${shown.text}\u201D", colors.foreground, 13)
        Spacer(Modifier.height(8.dp))
        Mono("\u2014 ${shown.author}".uppercase(), colors.accent, 10)
    }
}

@Composable
private fun StepsPreview(prefs: WidgetPrefs, colors: WidgetColors, steps: Int?) {
    val goal = prefs.int("goal", 8000)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (steps == null) {
            Mono("STEPS", colors.foreground, 12); Spacer(Modifier.height(4.dp)); Body("Tap to allow activity tracking", colors.secondary, 11)
        } else {
            DotMatrixText(String.format(java.util.Locale.ROOT, "%,d", steps), cell = 8.dp, color = colors.foreground)
            Spacer(Modifier.height(4.dp))
            Mono("STEPS TODAY", colors.accent, 10)
            Spacer(Modifier.height(10.dp))
            DotProgressBar(10, (steps * 10 / goal.coerceAtLeast(1)).coerceIn(0, 10), 5.dp, colors.foreground, colors.secondary)
            Spacer(Modifier.height(6.dp))
            Mono("$goal GOAL", colors.secondary, 10)
        }
    }
}

@Composable
private fun PhotoPreview(prefs: WidgetPrefs, colors: WidgetColors, photo: Bitmap?) {
    val caption = prefs.str("photo.caption", "")
    if (photo == null) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Default.Image, contentDescription = null, tint = colors.secondary)
            Spacer(Modifier.height(8.dp))
            Mono("PHOTO", colors.foreground, 12)
            Spacer(Modifier.height(2.dp))
            Body("Tap to choose a picture", colors.secondary, 11)
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            Image(photo.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (caption.isNotBlank()) {
                Text(caption, color = Color.White, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0x99000000)).padding(8.dp))
            }
        }
    }
}

@Composable
private fun TogglesPreview(prefs: WidgetPrefs, colors: WidgetColors) {
    val enabled = prefs.str("items", "flashlight,bluetooth,wifi").split(',').map { it.trim() }.toSet()
    val kinds = Toggles.Kind.entries.filter { it.key in enabled }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        kinds.forEach { kind ->
            val active = when (kind) {
                Toggles.Kind.FLASHLIGHT -> false
                Toggles.Kind.BLUETOOTH -> true
                Toggles.Kind.WIFI -> true
            }
            val bg = if (active) colors.accent else colors.foreground
            val tint = if (active) colors.background else colors.background
            Box(Modifier.size(46.dp).background(bg, CircleShape), contentAlignment = Alignment.Center) {
                val icon = when (kind) {
                    Toggles.Kind.FLASHLIGHT -> Icons.Default.FlashlightOn
                    Toggles.Kind.BLUETOOTH -> Icons.Default.Bluetooth
                    Toggles.Kind.WIFI -> Icons.Default.Wifi
                }
                Icon(icon, contentDescription = kind.name, tint = tint)
            }
        }
    }
}
