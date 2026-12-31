package dev.nothingwidgets.app.dot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import java.time.LocalTime
import kotlin.math.cos
import kotlin.math.sin

private const val TAU = (Math.PI * 2).toFloat()

/** Analog clock face made of dots, with a thin accent second hand. */
object AnalogClockRenderer {
    fun render(sizePx: Int, fg: Int, accent: Int, bg: Int, time: LocalTime = LocalTime.now()): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val radius = sizePx * 0.43f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
        canvas.drawCircle(cx, cy, radius * 1.1f, bgPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun dot(angle: Float, dist: Float, r: Float, color: Int) {
            dotPaint.color = color
            canvas.drawCircle(cx + cos(angle) * dist, cy + sin(angle) * dist, r, dotPaint)
        }

        // 60 ticks: every 5th is a larger dot, the quarters use the accent colour.
        for (i in 0 until 60) {
            val angle = i / 60f * TAU - (Math.PI / 2).toFloat()
            val major = i % 5 == 0
            dot(
                angle,
                radius,
                if (major) sizePx * 0.021f else sizePx * 0.009f,
                if (i % 15 == 0) accent else fg,
            )
        }
        // Inner decorative ring of small dots.
        for (i in 0 until 12) {
            dot(i / 12f * TAU - (Math.PI / 2).toFloat(), radius * 0.66f, sizePx * 0.0065f, fg)
        }

        val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        fun hand(angle: Float, length: Float, width: Float, color: Int) {
            handPaint.color = color
            handPaint.strokeWidth = width
            canvas.drawLine(
                cx - cos(angle) * radius * 0.1f, cy - sin(angle) * radius * 0.1f,
                cx + cos(angle) * radius * length, cy + sin(angle) * radius * length,
                handPaint,
            )
        }
        val hour = (time.hour % 12) + time.minute / 60f
        val minute = time.minute + time.second / 60f
        hand(hour / 12f * TAU - (Math.PI / 2).toFloat(), 0.5f, sizePx * 0.024f, fg)
        hand(minute / 60f * TAU - (Math.PI / 2).toFloat(), 0.78f, sizePx * 0.016f, fg)
        hand(time.second / 60f * TAU - (Math.PI / 2).toFloat(), 0.88f, sizePx * 0.006f, accent)

        dotPaint.color = accent
        canvas.drawCircle(cx, cy, sizePx * 0.014f, dotPaint)
        return bitmap
    }
}

/** Vertical battery with a smiley face, filled from the bottom in the accent colour. */
object BatteryArt {
    fun render(heightPx: Int, level: Int, charging: Boolean, fg: Int, accent: Int): Bitmap {
        val width = (heightPx * 0.52f).toInt().coerceAtLeast(8)
        val bitmap = Bitmap.createBitmap(width, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = heightPx * 0.035f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            this.color = fg
        }

        val cap = RectF(width * 0.36f, 0f, width * 0.64f, heightPx * 0.12f)
        fill.color = fg
        canvas.drawRoundRect(cap, stroke, stroke, fill)

        val bodyLeft = stroke / 2
        val bodyRight = width - stroke / 2
        val bodyTop = heightPx * 0.1f + stroke / 2
        val bodyBottom = heightPx - stroke / 2
        val radius = width * 0.22f
        canvas.drawRoundRect(RectF(bodyLeft, bodyTop, bodyRight, bodyBottom), radius, radius, outline)

        val innerBottom = bodyBottom - stroke * 1.2f
        val innerTop = bodyTop + stroke * 1.2f
        if (level > 0) {
            val h = (innerBottom - innerTop) * (level / 100f)
            fill.color = accent
            canvas.drawRoundRect(RectF(bodyLeft + stroke, innerBottom - h, bodyRight - stroke, innerBottom), radius * 0.6f, radius * 0.6f, fill)
        }

        // Face sits in the middle of the body.
        val eyeY = (innerTop + innerBottom) / 2f - heightPx * 0.02f
        val eyeR = heightPx * 0.018f
        fill.color = fg
        canvas.drawCircle(width * 0.36f, eyeY, eyeR, fill)
        canvas.drawCircle(width * 0.64f, eyeY, eyeR, fill)
        outline.strokeWidth = heightPx * 0.016f
        canvas.drawArc(
            RectF(width * 0.36f, eyeY - heightPx * 0.01f, width * 0.64f, eyeY + heightPx * 0.06f),
            20f, 140f, false, outline,
        )

        if (charging) {
            // Lightning bolt to the side of the cap.
            val bolt = Path()
            val s = heightPx * 0.16f
            val ox = width * 0.5f
            val oy = heightPx * 0.1f
            bolt.moveTo(ox + s * 0.2f, oy)
            bolt.lineTo(ox - s * 0.35f, oy + s * 0.6f)
            bolt.lineTo(ox - s * 0.02f, oy + s * 0.6f)
            bolt.lineTo(ox - s * 0.2f, oy + s * 1.1f)
            bolt.lineTo(ox + s * 0.35f, oy + s * 0.45f)
            bolt.lineTo(ox + s * 0.02f, oy + s * 0.45f)
            bolt.close()
            fill.color = accent
            canvas.drawPath(bolt, fill)
        }
        return bitmap
    }
}

enum class WeatherIcon { SUN, PARTLY, CLOUD, RAIN, SNOW }

/** Weather glyphs drawn on an 8x8 dot grid. */
object DotWeatherIcon {
    fun forCode(code: Int): WeatherIcon = when (code) {
        0, 1 -> WeatherIcon.SUN
        2 -> WeatherIcon.PARTLY
        3, 45, 48 -> WeatherIcon.CLOUD
        in 51..67, in 80..82, in 95..99 -> WeatherIcon.RAIN
        in 71..77, 85, 86 -> WeatherIcon.SNOW
        else -> WeatherIcon.CLOUD
    }

    private val patterns: Map<WeatherIcon, List<String>> = mapOf(
        WeatherIcon.SUN to listOf(
            "00011000", "00100100", "01000010", "10011001",
            "10011001", "01000010", "00100100", "00011000",
        ),
        WeatherIcon.PARTLY to listOf(
            "00110000", "01001000", "10010110", "00011111",
            "00111111", "01111110", "00111100", "00000000",
        ),
        WeatherIcon.CLOUD to listOf(
            "00000000", "00011100", "00111110", "01111110",
            "11111111", "11111111", "00000000", "00000000",
        ),
        WeatherIcon.RAIN to listOf(
            "00000000", "00111100", "01111110", "11111111",
            "11111111", "00000000", "01001010", "00100101",
        ),
        WeatherIcon.SNOW to listOf(
            "00000000", "00111100", "01111110", "11111111",
            "11111111", "00000000", "01010010", "10001001",
        ),
    )

    fun render(sizePx: Int, icon: WeatherIcon, fg: Int, accent: Int): Bitmap {
        val pattern = patterns.getValue(icon)
        val cell = sizePx / 8f
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = cell * 0.36f
        pattern.forEachIndexed { row, bits ->
            bits.forEachIndexed { col, c ->
                if (c == '1') {
                    val centre = icon == WeatherIcon.SUN && row in 3..4 && col in 3..4
                    paint.color = if (centre) accent else fg
                    canvas.drawCircle((col + 0.5f) * cell, (row + 0.5f) * cell, r, paint)
                }
            }
        }
        return bitmap
    }
}

/** Draws a vector drawable tinted with a single colour (Glance images cannot be tinted directly). */
object TintedIcon {
    fun render(context: android.content.Context, resId: Int, color: Int, sizePx: Int): Bitmap {
        val drawable: Drawable? = ContextCompat.getDrawable(context, resId)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        if (drawable == null) return bitmap
        val wrapped = DrawableCompat.wrap(drawable.mutate())
        DrawableCompat.setTint(wrapped, color)
        wrapped.setBounds(0, 0, sizePx, sizePx)
        wrapped.draw(Canvas(bitmap))
        return bitmap
    }
}

/** Square checkbox: an outlined box, or a filled accent box with a check mark. */
object CheckboxArt {
    fun render(sizePx: Int, done: Boolean, fg: Int, accent: Int, bg: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = sizePx * 0.25f
        val stroke = sizePx * 0.11f
        if (done) {
            paint.color = accent
            canvas.drawRoundRect(RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()), radius, radius, paint)
            paint.color = bg
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.strokeCap = Paint.Cap.ROUND
            val path = Path()
            path.moveTo(sizePx * 0.26f, sizePx * 0.52f)
            path.lineTo(sizePx * 0.44f, sizePx * 0.7f)
            path.lineTo(sizePx * 0.76f, sizePx * 0.32f)
            canvas.drawPath(path, paint)
        } else {
            paint.color = fg
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            canvas.drawRoundRect(RectF(stroke / 2, stroke / 2, sizePx - stroke / 2, sizePx - stroke / 2), radius, radius, paint)
        }
        return bitmap
    }
}
