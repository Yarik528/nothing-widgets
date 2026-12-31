package dev.nothingwidgets.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.text.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.unit.ColorProvider
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.background
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontFamily
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import dev.nothingwidgets.app.dot.DotMatrix
import dev.nothingwidgets.app.settings.WidgetColors

/** Rounded tile every widget is drawn in. */
@Composable
fun WidgetFrame(
    colors: WidgetColors,
    cornerRadius: Dp = 22.dp,
    padding: Dp = 14.dp,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(colors.background))
            .cornerRadius(cornerRadius)
            .padding(padding),
    ) { content() }
}

fun Color.provider(): ColorProvider = ColorProvider(this)

/** Small monospaced, letter-spaced label — the "technical" Nothing caption style. */
@Composable
fun MonoLabel(
    text: String,
    color: Color,
    sizeSp: Int = 11,
    modifier: GlanceModifier = GlanceModifier,
    bold: Boolean = true,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = 1,
) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        style = TextStyle(
            color = color.provider(),
            fontSize = sizeSp.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            fontFamily = FontFamily.Monospace,
            textAlign = align,
        ),
    )
}

/** Regular sans-serif body text. */
@Composable
fun BodyText(
    text: String,
    color: Color,
    sizeSp: Int = 13,
    modifier: GlanceModifier = GlanceModifier,
    align: TextAlign = TextAlign.Start,
    decoration: TextDecoration? = null,
    bold: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(
        text = text,
        modifier = modifier,
        maxLines = maxLines,
        style = TextStyle(
            color = color.provider(),
            fontSize = sizeSp.sp,
            fontWeight = if (bold) FontWeight.Medium else FontWeight.Normal,
            textAlign = align,
            textDecoration = decoration,
        ),
    )
}

/**
 * Dot-matrix text as an image, fitted inside [maxWidth] x [maxHeight] while keeping its aspect ratio.
 * The bitmap is rendered at the exact pixel size so it stays crisp.
 */
@Composable
fun DotImage(
    lines: List<String>,
    color: Color,
    maxWidth: Dp,
    maxHeight: Dp,
    modifier: GlanceModifier = GlanceModifier,
) {
    val (cols, _) = DotMatrix.grid(lines)
    if (cols == 0) return
    val context = LocalContext.current
    val aspect = DotMatrix.aspect(lines)
    var width = maxWidth
    var height = width / aspect
    if (height > maxHeight) {
        height = maxHeight
        width = height * aspect
    }
    val density = context.resources.displayMetrics.density
    val cellPx = (width.value * density) / cols
    val bitmap = DotMatrix.renderBitmap(lines, cellPx, color.toArgb())
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = lines.joinToString(" "),
        modifier = modifier.size(width, height),
        contentScale = ContentScale.FillBounds,
    )
}

fun Context.density(): Float = resources.displayMetrics.density

/** Row of [count] dots — [filled] of them in [color], the rest in [trackColor]. */
@Composable
fun DotBar(
    count: Int,
    filled: Int,
    color: Color,
    trackColor: Color,
    cell: Dp,
    modifier: GlanceModifier = GlanceModifier,
) {
    val context = LocalContext.current
    val cellPx = cell.value * context.density()
    val gap = cellPx * DotMatrix.GAP_FRACTION
    val radius = (cellPx - gap) / 2f
    val width = (count * cellPx).toInt().coerceAtLeast(1)
    val height = cellPx.toInt().coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    repeat(count) { i ->
        paint.color = (if (i < filled) color else trackColor).toArgb()
        canvas.drawCircle(radius + i * cellPx + gap / 2f, radius + gap / 2f, radius, paint)
    }
    val gapDp = cell * DotMatrix.GAP_FRACTION
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = null,
        modifier = modifier.size(width = cell * count - gapDp, height = cell - gapDp),
        contentScale = ContentScale.FillBounds,
    )
}
