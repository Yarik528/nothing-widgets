package dev.nothingwidgets.app.dot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Renders [DotFont] text as grids of round dots.
 *
 * The same geometry drives both targets used in the app:
 *  - [renderBitmap] for Glance widgets (drawn into a Bitmap and shown through an Image),
 *  - [DotMatrixText] / [DotProgressBar] for the in-app Compose previews.
 */
object DotMatrix {
    const val ROWS = DotFont.ROWS

    /** Fraction of a cell that is the gap between dots. */
    const val GAP_FRACTION = 0.3f

    /** Number of dot columns occupied by [text] (one blank column between glyphs). */
    fun columns(text: String): Int =
        if (text.isEmpty()) 0 else text.length * (DotFont.COLS + 1) - 1

    /** Grid size in cells (columns to rows) for a block of [lines]; one blank row between lines. */
    fun grid(lines: List<String>): Pair<Int, Int> {
        val cols = lines.maxOfOrNull { columns(it) } ?: 0
        val rows = if (lines.isEmpty()) 0 else lines.size * ROWS + (lines.size - 1)
        return cols to rows
    }

    /** Width/height ratio of the block for [lines]. */
    fun aspect(lines: List<String>): Float {
        val (cols, rows) = grid(lines)
        return if (rows == 0 || cols == 0) 1f else cols.toFloat() / rows
    }

    /**
     * Invokes [onDot] for every dot. Coordinates are in the same unit as [cell];
     * each line is centred horizontally within the block.
     */
    inline fun forEachDot(
        lines: List<String>,
        cell: Float,
        onDot: (x: Float, y: Float, radius: Float) -> Unit,
    ) {
        if (lines.isEmpty() || cell <= 0f) return
        val gap = cell * GAP_FRACTION
        val radius = (cell - gap) / 2f
        val (cols, _) = grid(lines)
        lines.forEachIndexed { lineIndex, text ->
            val offsetX = ((cols - columns(text)) / 2f) * cell
            val offsetY = lineIndex * (ROWS + 1) * cell
            text.forEachIndexed { i, ch ->
                val rows = DotFont.rows(ch)
                for (row in 0 until ROWS) {
                    val bits = rows[row]
                    for (col in 0 until DotFont.COLS) {
                        if (bits[col] == '1') {
                            val x = offsetX + (i * (DotFont.COLS + 1) + col) * cell + radius + gap / 2f
                            val y = offsetY + row * cell + radius + gap / 2f
                            onDot(x, y, radius)
                        }
                    }
                }
            }
        }
    }

    /** Renders [lines] into a new ARGB bitmap; [cellPx] is the size of one grid cell in pixels. */
    fun renderBitmap(lines: List<String>, cellPx: Float, color: Int): Bitmap {
        val (cols, rows) = grid(lines)
        if (cols == 0 || rows == 0) return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val width = ceil(cols * cellPx).toInt().coerceAtLeast(1)
        val height = ceil(rows * cellPx).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        forEachDot(lines, cellPx) { x, y, r -> canvas.drawCircle(x, y, r, paint) }
        return bitmap
    }
}

/** Draws dot-matrix [lines] with Compose. [cell] is the size of one grid cell (dot + gap). */
@Composable
fun DotMatrixText(
    lines: List<String>,
    cell: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val (cols, rows) = DotMatrix.grid(lines)
    if (cols == 0) return
    Canvas(modifier = modifier.size(width = cell * cols, height = cell * rows)) {
        DotMatrix.forEachDot(lines, cell.toPx()) { x, y, r ->
            drawCircle(color, r, Offset(x, y))
        }
    }
}

/** Convenience single-line overload. */
@Composable
fun DotMatrixText(
    text: String,
    cell: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) = DotMatrixText(listOf(text), cell, color, modifier)

/** Draws a horizontal row of [count] dots, [filled] of them in [color], the rest in [trackColor]. */
@Composable
fun DotProgressBar(
    count: Int,
    filled: Int,
    cell: Dp = 5.dp,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val gapFraction = DotMatrix.GAP_FRACTION
    Canvas(
        modifier = modifier.size(
            width = cell * count - cell * gapFraction,
            height = cell - cell * gapFraction,
        ),
    ) {
        val cellPx = cell.toPx()
        val gap = cellPx * gapFraction
        val r = (cellPx - gap) / 2f
        repeat(count) { i ->
            val c = Offset(r + i * cellPx + gap / 2f, r + gap / 2f)
            drawCircle(if (i < filled) color else trackColor, r, c)
        }
    }
}
