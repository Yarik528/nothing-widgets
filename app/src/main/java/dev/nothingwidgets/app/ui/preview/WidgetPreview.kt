package dev.nothingwidgets.app.ui.preview

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.data.Placeholder
import dev.nothingwidgets.app.data.Quote
import dev.nothingwidgets.app.data.Quotes
import dev.nothingwidgets.app.data.Toggles
import dev.nothingwidgets.app.data.TodoList
import dev.nothingwidgets.app.data.Weather
import dev.nothingwidgets.app.dot.AnalogClockRenderer
import dev.nothingwidgets.app.dot.BatteryArt
import dev.nothingwidgets.app.dot.DotMatrix
import dev.nothingwidgets.app.dot.DotMatrixText
import dev.nothingwidgets.app.dot.DotProgressBar
import dev.nothingwidgets.app.settings.TempUnit
import dev.nothingwidgets.app.settings.WidgetColors
import dev.nothingwidgets.app.settings.WidgetPrefs
import dev.nothingwidgets.app.widget.BatteryStatus
import dev.nothingwidgets.app.widget.WidgetKind
import dev.nothingwidgets.app.widget.clockParts
import java.util.Locale

/** Sample values so previews look alive before a widget has any real data. */
data class PreviewData(
    val weather: Weather? = Placeholder.weather(),
    val steps: Int? = 3200,
    val battery: BatteryStatus = BatteryStatus(75, false),
    val photo: Bitmap? = null,
    val quote: Quote? = null,
)

/** Largest cell (dot + gap) that lets a block of [cols] x [rows] fit into [maxWidth] x [maxHeight]. */
private fun fitCell(cols: Int, rows: Int, maxWidth: Dp, maxHeight: Dp): Dp =
    minOf(maxWidth / cols, maxHeight / rows).coerceAtLeast(2.dp)

/**
 * Compose rendering of a widget for the in-app gallery and editor. Real widgets are drawn by
 * Glance, but both share the same dot renderer and palette, so previews match closely.
 * The layout adapts to the available width: narrow tiles drop the secondary column.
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
    BoxWithConstraints(modifier) {
        val innerW = maxWidth - TILE_PADDING * 2
        val innerH = maxHeight - TILE_PADDING * 2
        val compact = innerW < 220.dp
        Tile(colors, Modifier.fillMaxSize()) {
            when (kind) {
                WidgetKind.CLOCK -> ClockPreview(prefs, colors, innerW, innerH)
                WidgetKind.ANALOG -> AnalogPreview(prefs, colors)
                WidgetKind.WEATHER -> WeatherPreview(prefs, colors, data.weather, compact, innerW, innerH)
                WidgetKind.BATTERY -> BatteryPreview(prefs, colors, data.battery, compact, innerW, innerH)
                WidgetKind.LIST -> ListPreview(prefs, colors, innerH)
                WidgetKind.QUOTE -> QuotePreview(prefs, colors, data.quote, innerH)
                WidgetKind.STEPS -> StepsPreview(prefs, colors, data.steps, innerW, innerH)
                WidgetKind.PHOTO -> PhotoPreview(prefs, colors, data.photo, innerW)
                WidgetKind.TOGGLES -> TogglesPreview(prefs, colors, innerW)
            }
        }
    }
}

private val TILE_PADDING = 14.dp

@Composable
private fun Tile(colors: WidgetColors, modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(colors.background)
            .padding(TILE_PADDING),
    ) {
        content()
    }
}

@Composable
private fun Mono(text: String, color: Color, sizeSp: Int = 11, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = sizeSp.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 0.8.sp,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Body(text: String, color: Color, sizeSp: Int = 13, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, maxLines: Int = Int.MAX_VALUE) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = sizeSp.sp,
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun ClockPreview(prefs: WidgetPrefs, colors: WidgetColors, innerW: Dp, innerH: Dp) {
    val (hh, mm, date) = clockParts(prefs, LocalContext.current)
    val showDate = prefs.bool("showDate", true)
    val dateSpace = if (showDate) 24.dp else 0.dp
    val cell = fitCell(11, 15, innerW * 0.9f, (innerH - dateSpace) * 0.95f)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        DotMatrixText(listOf(hh, mm), cell = cell, color = colors.foreground)
        if (showDate) {
            Spacer(Modifier.height(4.dp))
            Mono(date, colors.secondary, 11, Modifier.fillMaxWidth(), TextAlign.Center)
        }
    }
}

@Composable
private fun AnalogPreview(prefs: WidgetPrefs, colors: WidgetColors) {
    val bitmap = remember(colors) {
        AnalogClockRenderer.render(420, colors.foreground.toArgb(), colors.accent.toArgb(), colors.background.toArgb()).asImageBitmap()
    }
    Image(bitmap = bitmap, contentDescription = stringResource(R.string.analog_cd), modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
}

@Composable
private fun WeatherPreview(prefs: WidgetPrefs, colors: WidgetColors, weather: Weather?, compact: Boolean, innerW: Dp, innerH: Dp) {
    val context = LocalContext.current
    if (weather == null) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Mono(stringResource(R.string.weather_title), colors.foreground, 12)
            Spacer(Modifier.height(4.dp))
            Body(stringResource(R.string.weather_waiting), colors.secondary, 11, align = TextAlign.Center)
        }
        return
    }
    val unit = prefs.enum("weather.unit", TempUnit.CELSIUS)
    val place = prefs.str("weather.name", "").ifBlank { weather.place }.uppercase(Locale.getDefault())
    val temp = "${weather.temp(unit)}°"
    val main: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            DotMatrixText(temp, cell = fitCell(DotMatrix.columns(temp), DotMatrix.ROWS, innerW * (if (compact) 0.8f else 0.5f), innerH * 0.38f), color = colors.foreground)
            Spacer(Modifier.height(6.dp))
            Mono(place, colors.accent, 10, Modifier.fillMaxWidth())
            Spacer(Modifier.height(2.dp))
            Body(weather.description(context), colors.secondary, 12, Modifier.fillMaxWidth(), maxLines = 1)
        }
    }
    if (compact) {
        main(Modifier.fillMaxWidth())
    } else {
        Row(Modifier.fillMaxWidth()) {
            main(Modifier.weight(0.5f))
            Column(Modifier.weight(0.5f)) {
                Detail(stringResource(R.string.weather_feels), "${weather.feels(unit)}°", colors)
                Detail(stringResource(R.string.weather_high_low), "${weather.high(unit)}° / ${weather.low(unit)}°", colors)
                Detail(stringResource(R.string.weather_humidity), "${weather.humidity}%", colors)
                Detail(stringResource(R.string.weather_wind), weather.wind(context, unit), colors)
                Detail(stringResource(R.string.weather_precip), "${weather.precipProb}%", colors)
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String, colors: WidgetColors) {
    Row(Modifier.fillMaxWidth()) {
        Body(label, colors.secondary, 10, Modifier.weight(1f), maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Body(value, colors.foreground, 10, maxLines = 1)
    }
    Spacer(Modifier.height(3.dp))
}

@Composable
private fun BatteryPreview(prefs: WidgetPrefs, colors: WidgetColors, status: BatteryStatus, compact: Boolean, innerW: Dp, innerH: Dp) {
    val context = LocalContext.current
    val label = context.getString(
        when {
            status.charging -> R.string.battery_charging
            status.level < 35 -> R.string.battery_low
            status.level < 70 -> R.string.battery_ok
            else -> R.string.battery_strong
        },
    )
    val text = "${status.level}%"
    val showArt = prefs.bool("showArt", true) && !compact
    val readout: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            DotMatrixText(text, cell = fitCell(DotMatrix.columns(text), DotMatrix.ROWS, innerW * (if (showArt) 0.52f else 0.85f), innerH * 0.38f), color = colors.foreground)
            Spacer(Modifier.height(6.dp))
            Mono(label, colors.accent, 10, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            DotProgressBar(10, status.level / 10, 5.dp, colors.foreground, colors.secondary)
        }
    }
    if (showArt) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            readout(Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            BatteryImage(innerH * 0.8f, status, colors)
        }
    } else {
        readout(Modifier.fillMaxWidth())
    }
}

@Composable
private fun BatteryImage(height: Dp, status: BatteryStatus, colors: WidgetColors) {
    val bitmap = remember(colors, status) {
        BatteryArt.render(120, status.level.coerceIn(0, 100), status.charging, colors.foreground.toArgb(), colors.accent.toArgb()).asImageBitmap()
    }
    Image(bitmap = bitmap, contentDescription = null, modifier = Modifier.size(width = height * 0.52f, height = height), contentScale = ContentScale.Fit)
}

@Composable
private fun ListPreview(prefs: WidgetPrefs, colors: WidgetColors, innerH: Dp) {
    val context = LocalContext.current
    val items = TodoList.decode(prefs.str("items", TodoList.encode(TodoList.defaults(context))))
    val visible = ((innerH - 30.dp) / 22.dp).toInt().coerceIn(1, 6)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Mono(stringResource(R.string.widget_list_title), colors.foreground, 12)
            Spacer(Modifier.weight(1f))
            Mono("${items.count { it.done }}/${items.size}", colors.secondary, 11)
        }
        Spacer(Modifier.height(8.dp))
        if (items.isEmpty()) {
            Body(stringResource(R.string.widget_list_empty), colors.secondary, 12)
        }
        items.take(visible).forEach { item ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    modifier = Modifier.weight(1f),
                    color = if (item.done) colors.secondary else colors.foreground,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (item.done) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

@Composable
private fun QuotePreview(prefs: WidgetPrefs, colors: WidgetColors, quote: Quote?, innerH: Dp) {
    val context = LocalContext.current
    val custom = prefs.str("quote.text", "")
    val shown = if (custom.isNotBlank()) Quote(custom, prefs.str("quote.author", "")) else (quote ?: Quotes.at(context, prefs.int("index", 0)))
    val textSize = (innerH.value / 8.5f).toInt().coerceIn(11, 18)
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "\u201C${shown.text}\u201D",
            color = colors.foreground,
            fontSize = textSize.sp,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        Mono(stringResource(R.string.quote_attribution, shown.author).uppercase(Locale.getDefault()), colors.accent, 10)
    }
}

@Composable
private fun StepsPreview(prefs: WidgetPrefs, colors: WidgetColors, steps: Int?, innerW: Dp, innerH: Dp) {
    val context = LocalContext.current
    val goal = prefs.int("goal", 8000)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (steps == null) {
            Mono(stringResource(R.string.steps_title), colors.foreground, 12)
            Spacer(Modifier.height(4.dp))
            Body(stringResource(R.string.steps_permission), colors.secondary, 11, align = TextAlign.Center, maxLines = 2)
        } else {
            val text = String.format(Locale.ROOT, "%,d", steps)
            DotMatrixText(text, cell = fitCell(DotMatrix.columns(text), DotMatrix.ROWS, innerW * 0.85f, innerH * 0.3f), color = colors.foreground)
            Spacer(Modifier.height(4.dp))
            Mono(stringResource(R.string.steps_today), colors.accent, 10)
            Spacer(Modifier.height(10.dp))
            DotProgressBar(10, (steps * 10 / goal.coerceAtLeast(1)).coerceIn(0, 10), 5.dp, colors.foreground, colors.secondary)
            Spacer(Modifier.height(6.dp))
            Mono(stringResource(R.string.steps_goal, goal), colors.secondary, 10)
        }
    }
}

@Composable
private fun PhotoPreview(prefs: WidgetPrefs, colors: WidgetColors, photo: Bitmap?, innerW: Dp) {
    val caption = prefs.str("photo.caption", "")
    if (photo == null) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Default.Image, contentDescription = null, tint = colors.secondary)
            Spacer(Modifier.height(8.dp))
            Mono(stringResource(R.string.photo_title), colors.foreground, 12)
            Spacer(Modifier.height(4.dp))
            Body(stringResource(R.string.photo_pick), colors.secondary, 11, Modifier.width(innerW), TextAlign.Center, maxLines = 2)
        }
    } else {
        Box(Modifier.fillMaxSize()) {
            Image(photo.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    color = Color.White,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0x99000000)).padding(8.dp),
                )
            }
        }
    }
}

@Composable
private fun TogglesPreview(prefs: WidgetPrefs, colors: WidgetColors, innerW: Dp) {
    val enabled = prefs.str("items", "flashlight,bluetooth,wifi").split(',').map { it.trim() }.toSet()
    val kinds = Toggles.Kind.entries.filter { it.key in enabled }.ifEmpty { listOf(Toggles.Kind.FLASHLIGHT) }
    val gap = 12.dp
    val button = minOf(46.dp, (innerW - gap * (kinds.size - 1)) / kinds.size)
    val active = mapOf(Toggles.Kind.FLASHLIGHT to false, Toggles.Kind.BLUETOOTH to true, Toggles.Kind.WIFI to true)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        kinds.forEach { kind ->
            val isOn = active[kind] == true
            Box(Modifier.size(button).background(if (isOn) colors.accent else colors.foreground, CircleShape), contentAlignment = Alignment.Center) {
                val icon = when (kind) {
                    Toggles.Kind.FLASHLIGHT -> Icons.Default.FlashlightOn
                    Toggles.Kind.BLUETOOTH -> Icons.Default.Bluetooth
                    Toggles.Kind.WIFI -> Icons.Default.Wifi
                }
                Icon(icon, contentDescription = kind.name, tint = colors.background, modifier = Modifier.size(22.dp))
            }
        }
    }
}
