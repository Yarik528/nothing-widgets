package dev.nothingwidgets.app.ui.editor

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nothingwidgets.app.data.StepRepository
import dev.nothingwidgets.app.data.TodoItem
import dev.nothingwidgets.app.data.TodoList
import dev.nothingwidgets.app.data.Toggles
import dev.nothingwidgets.app.data.Quotes
import dev.nothingwidgets.app.data.WeatherRepository
import dev.nothingwidgets.app.data.WeatherWorker
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.settings.AccentMode
import dev.nothingwidgets.app.settings.ClockFormat
import dev.nothingwidgets.app.settings.ClockStyle
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.settings.Snapshot
import dev.nothingwidgets.app.settings.TempUnit
import dev.nothingwidgets.app.settings.ThemeMode
import dev.nothingwidgets.app.settings.WidgetPalette
import dev.nothingwidgets.app.settings.WidgetPrefs
import dev.nothingwidgets.app.ui.preview.PreviewData
import dev.nothingwidgets.app.ui.preview.WidgetPreview
import dev.nothingwidgets.app.widget.PhotoLoader
import dev.nothingwidgets.app.widget.WidgetKind
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.launch

fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.AUTO -> R.string.theme_auto
    ThemeMode.DARK -> R.string.theme_dark
    ThemeMode.LIGHT -> R.string.theme_light
}

fun AccentMode.labelRes(): Int = when (this) {
    AccentMode.MATERIAL_YOU -> R.string.accent_material
    AccentMode.NOTHING_RED -> R.string.accent_red
    AccentMode.MONO -> R.string.accent_mono
}

fun ClockStyle.labelRes(): Int = when (this) {
    ClockStyle.AUTO -> R.string.clock_auto
    ClockStyle.STACKED -> R.string.clock_stacked
    ClockStyle.INLINE -> R.string.clock_inline
}

fun ClockFormat.labelRes(): Int = when (this) {
    ClockFormat.SYSTEM -> R.string.format_system
    ClockFormat.H24 -> R.string.format_24
    ClockFormat.H12 -> R.string.format_12
}

fun TempUnit.labelRes(): Int = when (this) {
    TempUnit.CELSIUS -> R.string.unit_c
    TempUnit.FAHRENHEIT -> R.string.unit_f
}

fun Toggles.Kind.labelRes(): Int = when (this) {
    Toggles.Kind.FLASHLIGHT -> R.string.toggle_flashlight
    Toggles.Kind.BLUETOOTH -> R.string.toggle_bluetooth
    Toggles.Kind.WIFI -> R.string.toggle_wifi
}

/** Editable copy of one widget's settings; every change is written straight to DataStore. */
class EditorState(val kind: WidgetKind, val widgetId: Int, snapshot: Snapshot, context: Context) {
    private val initial = WidgetPrefs(snapshot, kind, widgetId)

    var themeMode by mutableStateOf(initial.themeMode)
    var accentMode by mutableStateOf(initial.accentMode)

    var clockStyle by mutableStateOf(initial.enum("style", ClockStyle.AUTO))
    var clockFormat by mutableStateOf(initial.enum("format", ClockFormat.SYSTEM))
    var showDate by mutableStateOf(initial.bool("showDate", true))

    var latitude by mutableStateOf(initial.double("weather.lat", WeatherRepository.DEFAULT_LAT))
    var longitude by mutableStateOf(initial.double("weather.lon", WeatherRepository.DEFAULT_LON))
    var place by mutableStateOf(initial.str("weather.name", WeatherRepository.DEFAULT_NAME))
    var unit by mutableStateOf(initial.enum("weather.unit", TempUnit.CELSIUS))

    var showArt by mutableStateOf(initial.bool("showArt", true))
    var items by mutableStateOf(TodoList.decode(initial.str("items", TodoList.encode(TodoList.defaults(context)))))

    var customQuote by mutableStateOf(initial.bool("quote.custom", false))
    var quoteText by mutableStateOf(initial.str("quote.text", ""))
    var quoteAuthor by mutableStateOf(initial.str("quote.author", ""))
    var quoteIndex by mutableStateOf(initial.int("index", 0))

    var goal by mutableStateOf(initial.int("goal", 8000))

    var photoUri by mutableStateOf(initial.str("photo.uri", ""))
    var photoCaption by mutableStateOf(initial.str("photo.caption", ""))

    var toggles by mutableStateOf(initial.str("items", "flashlight,bluetooth,wifi"))

    /** Settings as a previewable widget (defaults namespace, in-memory). */
    fun toPrefs(): WidgetPrefs {
        val map = mutableMapOf<String, Any>()
        fun put(name: String, value: Any) {
            map["default.${kind.key}.$name"] = value
        }
        put("theme", themeMode.name)
        put("accent", accentMode.name)
        when (kind) {
            WidgetKind.CLOCK -> {
                put("style", clockStyle.name)
                put("format", clockFormat.name)
                put("showDate", showDate)
            }
            WidgetKind.WEATHER -> {
                put("weather.lat", latitude)
                put("weather.lon", longitude)
                put("weather.name", place)
                put("weather.unit", unit.name)
            }
            WidgetKind.BATTERY -> put("showArt", showArt)
            WidgetKind.LIST -> put("items", TodoList.encode(items))
            WidgetKind.QUOTE -> {
                put("quote.text", if (customQuote) quoteText else "")
                put("quote.author", quoteAuthor)
                put("index", quoteIndex)
            }
            WidgetKind.STEPS -> put("goal", goal)
            WidgetKind.PHOTO -> {
                put("photo.uri", photoUri)
                put("photo.caption", photoCaption)
            }
            WidgetKind.TOGGLES -> put("items", toggles)
            WidgetKind.ANALOG -> Unit
        }
        return WidgetPrefs(Snapshot(map), kind, WidgetPrefs.INVALID_ID)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    kind: WidgetKind,
    widgetId: Int,
    configMode: Boolean,
    editOnly: Boolean,
    snapshot: Snapshot,
    onChanged: suspend () -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val state = remember(kind, widgetId) { EditorState(kind, widgetId, snapshot, context) }
    val snackbar = remember { SnackbarHostState() }
    fun save(name: String, value: Any) {
        scope.launch {
            Prefs.put(context, WidgetPrefs.key(kind, widgetId, name), value)
            onChanged()
        }
    }
    val title = stringResource(kind.titleRes)

    var previewPhoto by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(state.photoUri) {
        previewPhoto = if (state.photoUri.isBlank()) null else PhotoLoader.load(context, state.photoUri, 900, 600, 60f)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(
                            if (configMode && !editOnly) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (configMode) {
                        TextButton(onClick = onDone) { Text(stringResource(if (editOnly) R.string.action_done else R.string.action_save)) }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text(stringResource(kind.descriptionRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            item {
                WidgetPreview(
                    kind = kind,
                    prefs = state.toPrefs(),
                    modifier = Modifier.fillMaxWidth().height(170.dp),
                    data = PreviewData(photo = previewPhoto),
                )
            }
            if (!configMode) {
                item {
                    Button(
                        onClick = { addToHomeScreen(context, kind) { ok -> scope.launch { snackbar.showSnackbar(context.getString(if (ok) R.string.pin_success else R.string.pin_unsupported)) } } },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_add_to_home))
                    }
                }
            }
            item {
                Column {
                    SectionTitle(stringResource(R.string.section_appearance))
                    Segmented(listOf(ThemeMode.AUTO, ThemeMode.DARK, ThemeMode.LIGHT), state.themeMode, { stringResource(it.labelRes()) }) {
                        state.themeMode = it
                        save("theme", it.name)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.label_accent), style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    AccentPicker(context, state.accentMode, state.themeMode) {
                        state.accentMode = it
                        save("accent", it.name)
                    }
                }
            }
            item {
                KindEditor(kind, state, { name, value -> save(name, value) }, onChanged)
            }
        }
    }
}

fun addToHomeScreen(context: Context, kind: WidgetKind, onResult: (Boolean) -> Unit) {
    val manager = AppWidgetManager.getInstance(context)
    if (!manager.isRequestPinAppWidgetSupported) {
        onResult(false)
        return
    }
    onResult(manager.requestPinAppWidget(ComponentName(context, kind.receiver.java), null, null))
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <E> Segmented(options: List<E>, selected: E, label: @Composable (E) -> String, onSelect: (E) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(label(option)) }
        }
    }
}

@Composable
private fun AccentPicker(context: Context, selected: AccentMode, themeMode: ThemeMode, onSelect: (AccentMode) -> Unit) {
    val dark = themeMode == ThemeMode.DARK || (themeMode == ThemeMode.AUTO && WidgetPalette.isNight(context))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccentMode.entries.forEach { mode ->
            val color = WidgetPalette.accentPreview(context, mode, dark)
            FilterChip(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                label = { Text(stringResource(mode.labelRes())) },
                leadingIcon = {
                    Box(Modifier.size(12.dp).background(color, CircleShape))
                },
            )
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun KindEditor(
    kind: WidgetKind,
    state: EditorState,
    save: (String, Any) -> Unit,
    onChanged: suspend () -> Unit,
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    when (kind) {
        WidgetKind.CLOCK -> Column {
            SectionTitle(stringResource(R.string.section_layout))
            Spacer(Modifier.height(8.dp))
            Segmented(ClockStyle.entries, state.clockStyle, { stringResource(it.labelRes()) }) {
                state.clockStyle = it
                save("style", it.name)
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.section_time_format), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Segmented(ClockFormat.entries, state.clockFormat, { stringResource(it.labelRes()) }) {
                state.clockFormat = it
                save("format", it.name)
            }
            Spacer(Modifier.height(8.dp))
            SwitchRow(stringResource(R.string.option_show_date), state.showDate) {
                state.showDate = it
                save("showDate", it)
            }
        }

        WidgetKind.ANALOG -> Column {
            SectionTitle(stringResource(R.string.section_clock_face))
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.clock_face_note), style = MaterialTheme.typography.bodyMedium)
        }

        WidgetKind.WEATHER -> Column {
            SectionTitle(stringResource(R.string.section_location))
            Spacer(Modifier.height(8.dp))
            var query by remember { mutableStateOf("") }
            var results by remember { mutableStateOf<List<WeatherRepository.Place>>(emptyList()) }
            var searching by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.hint_search_city)) },
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        enabled = query.isNotBlank() && !searching,
                        onClick = {
                            searching = true
                            scope.launch {
                                results = try {
                                    WeatherRepository.search(query)
                                } catch (e: Exception) {
                                    emptyList()
                                }
                                searching = false
                            }
                        },
                    ) { Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_search)) }
                },
            )
            if (searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            Text(stringResource(R.string.location_current, state.place), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            results.forEach { place ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        state.latitude = place.latitude
                        state.longitude = place.longitude
                        state.place = place.label
                        results = emptyList()
                        query = ""
                        save("weather.lat", place.latitude)
                        save("weather.lon", place.longitude)
                        save("weather.name", place.label)
                        WeatherWorker.refreshNow(context)
                    }.padding(vertical = 10.dp),
                ) { Text(place.label, style = MaterialTheme.typography.bodyMedium) }
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.section_units), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Segmented(TempUnit.entries, state.unit, { stringResource(it.labelRes()) }) {
                state.unit = it
                save("weather.unit", it.name)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { WeatherWorker.refreshNow(context) }) { Text(stringResource(R.string.action_refresh_forecast)) }
        }

        WidgetKind.BATTERY -> Column {
            SectionTitle(stringResource(R.string.section_illustration))
            Spacer(Modifier.height(8.dp))
            SwitchRow(stringResource(R.string.option_show_battery_character), state.showArt) {
                state.showArt = it
                save("showArt", it)
            }
        }

        WidgetKind.LIST -> Column {
            SectionTitle(stringResource(R.string.section_tasks))
            Spacer(Modifier.height(8.dp))
            state.items.forEachIndexed { index, item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        state.items = state.items.mapIndexed { i, t -> if (i == index) t.copy(done = !t.done) else t }
                        save("items", TodoList.encode(state.items))
                    }) {
                        Icon(if (item.done) Icons.Default.Check else Icons.Default.Close, contentDescription = stringResource(R.string.cd_toggle_done))
                    }
                    OutlinedTextField(
                        value = item.text,
                        onValueChange = { text ->
                            state.items = state.items.mapIndexed { i, t -> if (i == index) t.copy(text = text) else t }
                            save("items", TodoList.encode(state.items))
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    IconButton(onClick = {
                        state.items = state.items.filterIndexed { i, _ -> i != index }
                        save("items", TodoList.encode(state.items))
                    }) { Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.cd_delete)) }
                }
            }
            TextButton(onClick = {
                state.items = state.items + TodoItem("", false)
                save("items", TodoList.encode(state.items))
            }) { Text(stringResource(R.string.action_add_task)) }
        }

        WidgetKind.QUOTE -> Column {
            SectionTitle(stringResource(R.string.section_quote))
            Spacer(Modifier.height(8.dp))
            SwitchRow(stringResource(R.string.option_custom_quote), state.customQuote) {
                state.customQuote = it
                save("quote.custom", it)
            }
            if (state.customQuote) {
                OutlinedTextField(value = state.quoteText, onValueChange = { state.quoteText = it; save("quote.text", it) }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.hint_quote)) })
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = state.quoteAuthor, onValueChange = { state.quoteAuthor = it; save("quote.author", it) }, modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.hint_author)) }, singleLine = true)
            } else {
                Text(stringResource(R.string.quote_hint), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        state.quoteIndex = (state.quoteIndex - 1).mod(Quotes.all(context).size)
                        save("index", state.quoteIndex)
                    }) { Text(stringResource(R.string.action_previous)) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        state.quoteIndex = (state.quoteIndex + 1).mod(Quotes.all(context).size)
                        save("index", state.quoteIndex)
                    }) { Text(stringResource(R.string.action_next)) }
                }
            }
        }

        WidgetKind.STEPS -> Column {
            SectionTitle(stringResource(R.string.section_daily_goal))
            Spacer(Modifier.height(8.dp))
            Text(pluralStringResource(R.plurals.steps_count, state.goal, state.goal), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Slider(
                value = state.goal.toFloat(),
                onValueChange = { state.goal = (it / 500).toInt() * 500 },
                valueRange = 2000f..20000f,
                steps = 35,
                onValueChangeFinished = { save("goal", state.goal) },
            )
            val granted = remember { StepRepository.hasPermission(context) }
            if (!granted && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                Text(stringResource(R.string.steps_permission_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
                    scope.launch { dev.nothingwidgets.app.widget.WidgetKind.STEPS.widget.updateAll(context) }
                }
                Button(onClick = { launcher.launch(android.Manifest.permission.ACTIVITY_RECOGNITION) }) { Text(stringResource(R.string.action_allow_activity)) }
            } else {
                Text(stringResource(R.string.steps_granted_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        WidgetKind.PHOTO -> Column {
            SectionTitle(stringResource(R.string.section_photo))
            Spacer(Modifier.height(8.dp))
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
                if (uri != null) {
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    state.photoUri = uri.toString()
                    save("photo.uri", uri.toString())
                }
            }
            Button(onClick = { picker.launch(arrayOf("image/*")) }) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (state.photoUri.isBlank()) R.string.action_choose_photo else R.string.action_change_photo))
            }
            if (state.photoUri.isNotBlank()) {
                TextButton(onClick = {
                    state.photoUri = ""
                    save("photo.uri", "")
                }) { Text(stringResource(R.string.action_remove_photo)) }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.photoCaption,
                onValueChange = { state.photoCaption = it; save("photo.caption", it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.hint_caption)) },
                singleLine = true,
            )
        }

        WidgetKind.TOGGLES -> Column {
            SectionTitle(stringResource(R.string.section_buttons))
            Spacer(Modifier.height(8.dp))
            val enabled = state.toggles.split(',').map { it.trim() }.toSet()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Toggles.Kind.entries.forEach { toggle ->
                FilterChip(
                    selected = toggle.key in enabled,
                    onClick = {
                        val next = if (toggle.key in enabled) enabled - toggle.key else enabled + toggle.key
                        state.toggles = next.joinToString(",")
                        save("items", state.toggles)
                    },
                    label = { Text(stringResource(toggle.labelRes())) },
                )
            }
            }
            Spacer(Modifier.height(4.dp))
            val granted = remember { Toggles.bluetoothGranted(context) }
            if (!granted && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Text(stringResource(R.string.bluetooth_permission_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
                    scope.launch { onChanged() }
                }
                TextButton(onClick = { launcher.launch(android.Manifest.permission.BLUETOOTH_CONNECT) }) { Text(stringResource(R.string.action_allow)) }
            } else {
                Text(stringResource(R.string.wifi_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
