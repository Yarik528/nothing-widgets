package dev.nothingwidgets.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.glance.unit.ColorProvider
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.TextAlign
import dev.nothingwidgets.app.MainActivity
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.dot.TintedIcon
import dev.nothingwidgets.app.settings.WidgetColors
import dev.nothingwidgets.app.settings.WidgetPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decodes a user-picked image, centre-crops it to the widget aspect and rounds its corners. */
object PhotoLoader {
    suspend fun load(context: Context, uriString: String, widthPx: Int, heightPx: Int, radiusPx: Float): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriString)
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return@withContext null
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= widthPx && bounds.outHeight / (sample * 2) >= heightPx) sample *= 2
                val options = BitmapFactory.Options().apply { inSampleSize = sample }
                val raw = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return@withContext null

                val targetRatio = widthPx.toFloat() / heightPx
                val sourceRatio = raw.width.toFloat() / raw.height
                val cropped = if (sourceRatio > targetRatio) {
                    val w = (raw.height * targetRatio).toInt().coerceAtLeast(1)
                    Bitmap.createBitmap(raw, ((raw.width - w) / 2).coerceAtLeast(0), 0, w, raw.height)
                } else {
                    val h = (raw.width / targetRatio).toInt().coerceAtLeast(1)
                    Bitmap.createBitmap(raw, 0, ((raw.height - h) / 2).coerceAtLeast(0), raw.width, h)
                }
                val out = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                canvas.clipPath(
                    Path().apply { addRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), radiusPx, radiusPx, Path.Direction.CW) },
                )
                canvas.drawBitmap(cropped, null, Rect(0, 0, widthPx, heightPx), Paint(Paint.FILTER_BITMAP_FLAG))
                out
            } catch (e: Exception) {
                null
            }
        }
}

class PhotoWidget : BaseWidget() {
    override val kind get() = WidgetKind.PHOTO

    /** The photo itself fills the tile, so the frame draws no inner padding. */
    override val padding = 0.dp
    override val cornerRadius = 22.dp

    override suspend fun loadState(context: Context, prefs: WidgetPrefs, glanceId: GlanceId): Any? {
        val uri = prefs.str("photo.uri", "")
        if (uri.isBlank()) return null
        val width = (250 * context.density()).toInt()
        val height = (250 * context.density()).toInt()
        val radius = cornerRadius.value * context.density()
        return PhotoLoader.load(context, uri, width, height, radius)
    }

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val context = LocalContext.current
        val bitmap = state as? Bitmap
        val caption = prefs.str("photo.caption", "")
        if (bitmap == null) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .clickable(actionStartActivity(MainActivity.editIntent(context, prefs.widgetId))),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                    val px = (28 * context.density()).toInt()
                    val icon = TintedIcon.render(context, R.drawable.ic_photo, colors.secondary.toArgb(), px)
                    Image(
                        provider = ImageProvider(icon),
                        contentDescription = null,
                        modifier = GlanceModifier.size(28.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(GlanceModifier.height(8.dp))
                    MonoLabel(context.getString(R.string.photo_title), colors.foreground, 12, align = TextAlign.Center)
                    Spacer(GlanceModifier.height(2.dp))
                    BodyText(context.getString(R.string.photo_pick), colors.secondary, 11, align = TextAlign.Center)
                }
            }
            return
        }
        Box(modifier = GlanceModifier.fillMaxSize()) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = caption.ifBlank { context.getString(R.string.photo_default_desc) },
                modifier = GlanceModifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            if (caption.isNotBlank()) {
                Column(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.Vertical.Bottom) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(ColorProvider(Color(0x99000000)))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        BodyText(caption, Color.White, 12)
                    }
                }
            }
        }
    }
}

class PhotoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = PhotoWidget()
}
