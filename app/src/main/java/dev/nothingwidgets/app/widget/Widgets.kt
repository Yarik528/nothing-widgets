package dev.nothingwidgets.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import dev.nothingwidgets.app.dot.CheckboxArt
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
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
import androidx.glance.text.TextDecoration
import dev.nothingwidgets.app.MainActivity
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.data.TodoList
import dev.nothingwidgets.app.data.Quotes
import dev.nothingwidgets.app.data.Quote
import dev.nothingwidgets.app.data.StepRepository
import dev.nothingwidgets.app.data.Toggles
import dev.nothingwidgets.app.dot.BatteryArt
import dev.nothingwidgets.app.dot.TintedIcon
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.settings.WidgetColors
import dev.nothingwidgets.app.settings.WidgetPrefs
import dev.nothingwidgets.app.widget.WidgetKind

// =====================================================================================
// To-do list
// =====================================================================================

class ToggleItemAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val prefs = WidgetPrefs.load(context, WidgetKind.LIST, id)
        val index = parameters.get(KEY_INDEX) ?: return
        val items = TodoList.decode(prefs.str("items", TodoList.encode(TodoList.defaults(context)))).toMutableList()
        if (index !in items.indices) return
        items[index] = items[index].copy(done = !items[index].done)
        Prefs.put(context, WidgetPrefs.key(WidgetKind.LIST, id, "items"), TodoList.encode(items))
        WidgetKind.LIST.widget.update(context, glanceId)
    }

    companion object {
        val KEY_INDEX: ActionParameters.Key<Int> = ActionParameters.Key("index")
    }
}

class ListWidget : BaseWidget() {
    override val kind get() = WidgetKind.LIST

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val context = LocalContext.current
        val size = LocalSize.current
        val items = TodoList.decode(prefs.str("items", TodoList.encode(TodoList.defaults(context))))
        val visible = (((size.height - padding * 2 - 34.dp) / 26.dp).toInt()).coerceIn(1, 10)
        val doneCount = items.count { it.done }
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity(MainActivity.editIntent(context, prefs.widgetId))),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                MonoLabel(context.getString(R.string.widget_list_title), colors.foreground, 12)
                Spacer(GlanceModifier.defaultWeight())
                MonoLabel("$doneCount/${items.size}", colors.secondary, 11)
            }
            Spacer(GlanceModifier.height(8.dp))
            if (items.isEmpty()) {
                BodyText(context.getString(R.string.widget_list_empty), colors.secondary, 12)
            }
            items.take(visible).forEachIndexed { index, item ->
                if (index > 0) Spacer(GlanceModifier.height(4.dp))
                ItemRow(index, item.text, item.done, colors)
            }
        }
    }

    @Composable
    private fun ItemRow(index: Int, text: String, done: Boolean, colors: WidgetColors) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(
                    actionRunCallback<ToggleItemAction>(
                        parameters = actionParametersOf(ToggleItemAction.KEY_INDEX to index),
                    ),
                ),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            val context = LocalContext.current
            val px = (12 * context.density()).toInt()
            val checkbox = CheckboxArt.render(px, done, colors.foreground.toArgb(), colors.accent.toArgb(), colors.background.toArgb())
            Image(
                provider = ImageProvider(checkbox),
                contentDescription = null,
                modifier = GlanceModifier.size(12.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(GlanceModifier.width(10.dp))
            BodyText(
                text = text,
                color = if (done) colors.secondary else colors.foreground,
                sizeSp = 13,
                decoration = if (done) TextDecoration.LineThrough else null,
            )
        }
    }
}

class ListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = ListWidget()
}

// =====================================================================================
// Quote
// =====================================================================================

class QuoteNextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val prefs = WidgetPrefs.load(context, WidgetKind.QUOTE, id)
        val next = (prefs.int("index", 0) + 1).mod(Quotes.all(context).size)
        Prefs.put(context, WidgetPrefs.key(WidgetKind.QUOTE, id, "index"), next)
        WidgetKind.QUOTE.widget.update(context, glanceId)
    }
}

class QuoteWidget : BaseWidget() {
    override val kind get() = WidgetKind.QUOTE

    override suspend fun loadState(context: Context, prefs: WidgetPrefs, glanceId: GlanceId): Any? {
        val custom = prefs.str("quote.text", "")
        if (custom.isNotBlank()) return Quote(custom, prefs.str("quote.author", ""))
        val defaultIndex = java.time.LocalDate.now().dayOfYear.mod(Quotes.all(context).size)
        return Quotes.at(context, prefs.int("index", defaultIndex))
    }

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val context = LocalContext.current
        val quote = state as? Quote ?: Quotes.all(context).first()
        val size = LocalSize.current
        val textSize = (size.height.value / 9f).toInt().coerceIn(11, 18)
        Box(
            modifier = GlanceModifier.fillMaxSize().clickable(actionRunCallback<QuoteNextAction>()),
        ) {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                BodyText("\u201C${quote.text}\u201D", colors.foreground, textSize)
                Spacer(GlanceModifier.height(8.dp))
                MonoLabel(context.getString(R.string.quote_attribution, quote.author).uppercase(), colors.accent, 10)
            }
        }
    }
}

class QuoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = QuoteWidget()
}

// =====================================================================================
// Battery
// =====================================================================================

data class BatteryStatus(val level: Int, val charging: Boolean)

object BatteryReader {
    fun read(context: Context): BatteryStatus {
        val manager = context.getSystemService(BatteryManager::class.java)
        val level = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it != Int.MIN_VALUE } ?: -1
        val sticky = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }
        val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryStatus(level, charging)
    }
}

class BatteryWidget : BaseWidget() {
    override val kind get() = WidgetKind.BATTERY

    override suspend fun loadState(context: Context, prefs: WidgetPrefs, glanceId: GlanceId): Any? = BatteryReader.read(context)

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val status = state as? BatteryStatus ?: BatteryStatus(-1, false)
        val size = LocalSize.current
        val wide = size.width > size.height * 1.4f
        val showArt = prefs.bool("showArt", true)
        val level = status.level
        val context = LocalContext.current
        val label = context.getString(
            when {
                level < 0 -> R.string.battery_unknown
                status.charging && level >= 100 -> R.string.battery_full
                status.charging -> R.string.battery_charging
                level < 15 -> R.string.battery_critical
                level < 35 -> R.string.battery_low
                level < 70 -> R.string.battery_ok
                else -> R.string.battery_strong
            },
        )
        val text = if (level < 0) "--" else "$level%"

        if (wide) {
            Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    DotImage(listOf(text), colors.foreground, size.width * 0.42f, size.height * 0.42f)
                    Spacer(GlanceModifier.height(4.dp))
                    MonoLabel(label, colors.accent, 10)
                    Spacer(GlanceModifier.height(8.dp))
                    DotBar(10, (level / 10).coerceIn(0, 10), colors.foreground, colors.secondary, 5.dp)
                }
                if (showArt) {
                    Spacer(GlanceModifier.defaultWeight())
                    BatteryImage(size.height - padding * 2, level, status.charging, colors)
                }
            }
        } else {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                    DotImage(listOf(text), colors.foreground, size.width * 0.55f, size.height * 0.3f)
                    if (showArt) {
                        Spacer(GlanceModifier.width(8.dp))
                        BatteryImage(size.height * 0.36f, level, status.charging, colors)
                    }
                }
                Spacer(GlanceModifier.height(6.dp))
                MonoLabel(label, colors.accent, 10, align = TextAlign.Center)
                Spacer(GlanceModifier.height(8.dp))
                DotBar(10, (level / 10).coerceIn(0, 10), colors.foreground, colors.secondary, 5.dp)
            }
        }    }

    @Composable
    private fun BatteryImage(height: Dp, level: Int, charging: Boolean, colors: WidgetColors) {
        val context = LocalContext.current
        val px = (height.value * context.density()).toInt().coerceAtLeast(24)
        val bitmap = BatteryArt.render(px, level.coerceIn(0, 100), charging, colors.foreground.toArgb(), colors.accent.toArgb())
        Image(
            provider = ImageProvider(bitmap),
            contentDescription = null,
            modifier = GlanceModifier.size(width = height * 0.52f, height = height),
            contentScale = ContentScale.Fit,
        )
    }
}

class BatteryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = BatteryWidget()
}

// =====================================================================================
// Quick toggles
// =====================================================================================

class ToggleAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        when (parameters.get(KEY_KIND)) {
            Toggles.Kind.FLASHLIGHT.key -> Toggles.toggleTorch(context)
            Toggles.Kind.BLUETOOTH.key -> Toggles.toggleBluetooth(context)
            Toggles.Kind.WIFI.key -> Toggles.toggleWifiLegacy(context)
        }
        WidgetKind.TOGGLES.widget.update(context, glanceId)
    }

    companion object {
        val KEY_KIND: ActionParameters.Key<String> = ActionParameters.Key("kind")
    }
}

class TogglesWidget : BaseWidget() {
    override val kind get() = WidgetKind.TOGGLES
    override val cornerRadius: Dp = 100.dp

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val size = LocalSize.current
        val enabled = prefs.str("items", "flashlight,bluetooth,wifi").split(',').map { it.trim() }.toSet()
        val kinds = Toggles.Kind.entries.filter { it.key in enabled }.ifEmpty { listOf(Toggles.Kind.FLASHLIGHT) }
        val button = minOf(52.dp, size.height - padding * 2)
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.Vertical.CenterVertically) {
            kinds.forEachIndexed { index, kind ->
                if (index > 0) Spacer(GlanceModifier.defaultWeight())
                ToggleButton(kind, button, colors)
            }
        }    }

    @Composable
    private fun ToggleButton(kind: Toggles.Kind, button: Dp, colors: WidgetColors) {
        val context = LocalContext.current
        val density = context.density()
        val (active, icon) = when (kind) {
            Toggles.Kind.FLASHLIGHT -> Toggles.torchOn(context) to R.drawable.ic_flashlight
            Toggles.Kind.BLUETOOTH -> Toggles.bluetoothEnabled(context) to R.drawable.ic_bluetooth
            Toggles.Kind.WIFI -> Toggles.wifiEnabled(context) to R.drawable.ic_wifi
        }
        val action = when (kind) {
            Toggles.Kind.FLASHLIGHT -> actionRunCallback<ToggleAction>(actionParametersOf(ToggleAction.KEY_KIND to kind.key))
            Toggles.Kind.BLUETOOTH ->
                if (Toggles.bluetoothGranted(context)) {
                    actionRunCallback<ToggleAction>(actionParametersOf(ToggleAction.KEY_KIND to kind.key))
                } else {
                    actionStartActivity(MainActivity.requestPermissionIntent(context, MainActivity.REQUEST_BLUETOOTH))
                }
            Toggles.Kind.WIFI ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    actionStartActivity(Toggles.wifiPanelIntent())
                } else {
                    actionRunCallback<ToggleAction>(actionParametersOf(ToggleAction.KEY_KIND to kind.key))
                }
        }
        val background = when {
            active == null -> colors.secondary
            active -> colors.accent
            else -> colors.foreground
        }
        val tint = if (active == true) {
            if (colors.isDark) colors.background else Color.White
        } else {
            colors.background
        }
        val iconPx = (26 * density).toInt()
        val bitmap = TintedIcon.render(context, icon, tint.toArgb(), iconPx)
        Box(
            modifier = GlanceModifier
                .size(button)
                .background(background.provider())
                .cornerRadius(button / 2)
                .clickable(action),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = null,
                modifier = GlanceModifier.size(26.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

class TogglesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = TogglesWidget()
}

// =====================================================================================
// Steps
// =====================================================================================

class StepsWidget : BaseWidget() {
    override val kind get() = WidgetKind.STEPS

    override suspend fun loadState(context: Context, prefs: WidgetPrefs, glanceId: GlanceId): Any? =
        StepRepository.stepsToday(context)

    @Composable
    override fun Content(prefs: WidgetPrefs, colors: WidgetColors, state: Any?) {
        val size = LocalSize.current
        val context = LocalContext.current
        val steps = state as? Int
        val goal = prefs.int("goal", 8000)
        if (steps == null) {
            Box(
                modifier = GlanceModifier.fillMaxSize().clickable(actionStartActivity(MainActivity.editIntent(context, prefs.widgetId))),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                    MonoLabel(context.getString(R.string.steps_title), colors.foreground, 12, align = TextAlign.Center)
                    Spacer(GlanceModifier.height(4.dp))
                    BodyText(context.getString(R.string.steps_permission), colors.secondary, 11, align = TextAlign.Center)
                }
            }
            return
        }
        val wide = size.width > size.height * 1.4f
        Column(
            modifier = GlanceModifier.fillMaxSize(),
            horizontalAlignment = if (wide) Alignment.Horizontal.Start else Alignment.Horizontal.CenterHorizontally,
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            DotImage(listOf(String.format(java.util.Locale.ROOT, "%,d", steps)), colors.foreground, size.width - padding * 2, size.height * 0.3f)
            Spacer(GlanceModifier.height(4.dp))
            MonoLabel(context.getString(if (wide) R.string.steps_total_today else R.string.steps_today), colors.accent, 10)
            Spacer(GlanceModifier.height(10.dp))
            DotBar(10, (steps * 10 / goal.coerceAtLeast(1)).coerceIn(0, 10), colors.foreground, colors.secondary, 5.dp)
            Spacer(GlanceModifier.height(6.dp))
            MonoLabel(context.getString(R.string.steps_goal, goal), colors.secondary, 10)
        }
    }
}

class StepsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = StepsWidget()
}
