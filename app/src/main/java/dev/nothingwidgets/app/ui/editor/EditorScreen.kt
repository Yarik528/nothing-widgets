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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.nothingwidgets.app.data.StepRepository
import dev.nothingwidgets.app.data.TodoItem
import dev.nothingwidgets.app.data.TodoList
import dev.nothingwidgets.app.data.Toggles
import dev.nothingwidgets.app.data.WeatherRepository
import dev.nothingwidgets.app.data.WeatherWorker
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

fun ThemeMode.label(): String = when (this) {
    ThemeMode.AUTO -> "Auto"
    ThemeMode.DARK -> "Dark"
    ThemeMode.LIGHT -> "Light"
}

fun AccentMode.label(): String = when (this) {
    AccentMode.MATERIAL_YOU -> "Material You"
    AccentMode.NOTHING_RED -> "Red"
    AccentMode.MONO -> "Mono"
}

fun ClockStyle.label(): String = when (this) {
    ClockStyle.AUTO -> "Auto"
    ClockStyle.STACKED -> "Stacked"
    ClockStyle.INLINE -> "Inline"
}

fun ClockFormat.label(): String = when (this) {
    ClockFormat.SYSTEM -> "System"
    ClockFormat.H24 -> "24 h"
    ClockFormat.H12 -> "12 h"
}

fun TempUnit.label(): String = when (this) {
    TempUnit.CELSIUS -> "°C"
    TempUnit.FAHRENHEIT -> "°F"
}

/** Editable copy of one widget's settings; every change is written straight to DataStore. */
class EditorState(val kind: WidgetKind, val widgetId: Int, snapshot: Snapshot) {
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
    var items by mutableStateOf(TodoList.decode(initial.str("items", TodoList.encode(TodoList.DEFAULT))))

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
    val state = remember(kind, widgetId) { EditorState(kind, widgetId, snapshot) }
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
                            contentDescription = "Back",
                        )
                    }
                },
                actions = {
                    if (configMode) {
                        TextButton(onClick = onDone) { Text(if (editOnly) "Done" else "Save") }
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
                        onClick = { addToHomeScreen(context, kind) { ok -> scope.launch { snackbar.showSnackbar(if (ok) "Widget ready — place it on your home screen." else "Your launcher does not support pinning; add the widget from the widget picker.") } } },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add to home screen")
                    }
                }
            }
            item {
                Column {
                    SectionTitle("Appearance")
                    Segmented(listOf(ThemeMode.AUTO, ThemeMode.DARK, ThemeMode.LIGHT), state.themeMode, { it.label() }) {
                        state.themeMode = it
                        save("theme", it.name)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Accent", style = MaterialTheme.typography.labelLarge)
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
fun <E> Segmented(options: List<E>, selected: E, label: (E) -> String, onSelect: (E) -> Unit) {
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
                label = { Text(mode.label()) },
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
            SectionTitle("Layout")
            Spacer(Modifier.height(8.dp))
            Segmented(ClockStyle.entries, state.clockStyle, { it.label() }) {
                state.clockStyle = it
                save("style", it.name)
            }
            Spacer(Modifier.height(12.dp))
            Text("Time format", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Segmented(ClockFormat.entries, state.clockFormat, { it.label() }) {
                state.clockFormat = it
                save("format", it.name)
            }
            Spacer(Modifier.height(8.dp))
            SwitchRow("Show the date", state.showDate) {
                state.showDate = it
                save("showDate", it)
            }
        }

        WidgetKind.ANALOG -> Column {
            SectionTitle("Clock face")
            Spacer(Modifier.height(8.dp))
            Text("The face is drawn from dots; the second hand and quarter marks use the accent colour.", style = MaterialTheme.typography.bodyMedium)
        }

        WidgetKind.WEATHER -> Column {
            SectionTitle("Location")
            Spacer(Modifier.height(8.dp))
            var query by remember { mutableStateOf("") }
            var results by remember { mutableStateOf<List<WeatherRepository.Place>>(emptyList()) }
            var searching by remember { mutableStateOf(false) }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search a city") },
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
                    ) { Icon(Icons.Default.Search, contentDescription = "Search") }
                },
            )
            if (searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
            Text("Now showing: ${state.place}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            Text("Units", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Segmented(TempUnit.entries, state.unit, { it.label() }) {
                state.unit = it
                save("weather.unit", it.name)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { WeatherWorker.refreshNow(context) }) { Text("Refresh forecast") }
        }

        WidgetKind.BATTERY -> Column {
            SectionTitle("Illustration")
            Spacer(Modifier.height(8.dp))
            SwitchRow("Show the battery character", state.showArt) {
                state.showArt = it
                save("showArt", it)
            }
        }

        WidgetKind.LIST -> Column {
            SectionTitle("Tasks")
            Spacer(Modifier.height(8.dp))
            state.items.forEachIndexed { index, item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        state.items = state.items.mapIndexed { i, t -> if (i == index) t.copy(done = !t.done) else t }
                        save("items", TodoList.encode(state.items))
                    }) {
                        Icon(if (item.done) Icons.Default.Check else Icons.Default.Close, contentDescription = "Toggle done")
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
                    }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                }
            }
            TextButton(onClick = {
                state.items = state.items + TodoItem("", false)
                save("items", TodoList.encode(state.items))
            }) { Text("Add task") }
        }

        WidgetKind.QUOTE -> Column {
            SectionTitle("Quote")
            Spacer(Modifier.height(8.dp))
            SwitchRow("Use my own quote", state.customQuote) {
                state.customQuote = it
                save("quote.custom", it)
            }
            if (state.customQuote) {
                OutlinedTextField(value = state.quoteText, onValueChange = { state.quoteText = it; save("quote.text", it) }, modifier = Modifier.fillMaxWidth(), label = { Text("Quote") })
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = state.quoteAuthor, onValueChange = { state.quoteAuthor = it; save("quote.author", it) }, modifier = Modifier.fillMaxWidth(), label = { Text("Author") }, singleLine = true)
            } else {
                Text("Tap the placed widget to see another quote.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        state.quoteIndex = (state.quoteIndex - 1).mod(dev.nothingwidgets.app.data.Quotes.all.size)
                        save("index", state.quoteIndex)
                    }) { Text("Previous") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        state.quoteIndex = (state.quoteIndex + 1).mod(dev.nothingwidgets.app.data.Quotes.all.size)
                        save("index", state.quoteIndex)
                    }) { Text("Next") }
                }
            }
        }

        WidgetKind.STEPS -> Column {
            SectionTitle("Daily goal")
            Spacer(Modifier.height(8.dp))
            Text("${state.goal} steps", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Slider(
                value = state.goal.toFloat(),
                onValueChange = { state.goal = (it / 500).toInt() * 500 },
                valueRange = 2000f..20000f,
                steps = 35,
                onValueChangeFinished = { save("goal", state.goal) },
            )
            val granted = remember { StepRepository.hasPermission(context) }
            if (!granted && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                Text("Physical activity permission is required to read the step counter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
                    scope.launch { dev.nothingwidgets.app.widget.WidgetKind.STEPS.widget.updateAll(context) }
                }
                Button(onClick = { launcher.launch(android.Manifest.permission.ACTIVITY_RECOGNITION) }) { Text("Allow activity access") }
            } else {
                Text("Activity access granted.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        WidgetKind.PHOTO -> Column {
            SectionTitle("Photo")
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
                Text(if (state.photoUri.isBlank()) "Choose photo" else "Change photo")
            }
            if (state.photoUri.isNotBlank()) {
                TextButton(onClick = {
                    state.photoUri = ""
                    save("photo.uri", "")
                }) { Text("Remove photo") }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.photoCaption,
                onValueChange = { state.photoCaption = it; save("photo.caption", it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Caption (optional)") },
                singleLine = true,
            )
        }

        WidgetKind.TOGGLES -> Column {
            SectionTitle("Buttons")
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
                    label = { Text(toggle.name.lowercase().replaceFirstChar { it.titlecase() }) },
                )
            }
            }
            Spacer(Modifier.height(4.dp))
            val granted = remember { Toggles.bluetoothGranted(context) }
            if (!granted && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Text("Bluetooth needs the “Nearby devices” permission before it can be switched.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
                    scope.launch { onChanged() }
                }
                TextButton(onClick = { launcher.launch(android.Manifest.permission.BLUETOOTH_CONNECT) }) { Text("Allow") }
            } else {
                Text("Wi-Fi opens the system panel (Android 10 and later).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
