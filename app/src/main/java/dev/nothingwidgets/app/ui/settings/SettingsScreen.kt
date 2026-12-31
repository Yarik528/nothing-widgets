package dev.nothingwidgets.app.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.nothingwidgets.app.settings.AppSettings
import dev.nothingwidgets.app.settings.DarkModeMode
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.settings.Snapshot
import dev.nothingwidgets.app.ui.editor.SectionTitle
import dev.nothingwidgets.app.ui.editor.Segmented
import kotlinx.coroutines.launch

fun DarkModeMode.label(): String = when (this) {
    DarkModeMode.SYSTEM -> "System"
    DarkModeMode.LIGHT -> "Light"
    DarkModeMode.DARK -> "Dark"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(snapshot: Snapshot, onBack: () -> Unit, onChanged: suspend () -> Unit) {
    val settings = AppSettings(snapshot)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            SectionTitle("App theme")
            Spacer(Modifier.height(8.dp))
            val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Material You colours", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (dynamicSupported) "Take the palette from your wallpaper" else "Needs Android 12 or newer; the Nothing red palette is used instead",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.dynamicColor && dynamicSupported,
                    enabled = dynamicSupported,
                    onCheckedChange = { value -> scope.launch { Prefs.put(context, AppSettings.KEY_DYNAMIC_COLOR, value); onChanged() } },
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("Dark mode", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Segmented(DarkModeMode.entries, settings.darkMode, { it.label() }) { mode ->
                scope.launch { Prefs.put(context, AppSettings.KEY_DARK_MODE, mode.name); onChanged() }
            }

            Spacer(Modifier.height(28.dp))
            SectionTitle("Widgets")
            Spacer(Modifier.height(8.dp))
            Text(
                "Every widget has its own theme and accent. Open one in the gallery to set its defaults, or long-press a widget on the home screen and choose \u201CReconfigure\u201D to style that instance only.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "With the accent set to Material You, widgets pick the wallpaper colour of the system, so they match your phone's theme. Light and dark tiles can be forced per widget or left on Auto.",
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(28.dp))
            SectionTitle("About")
            Spacer(Modifier.height(8.dp))
            Text(
                "Nothing Widgets is an unofficial fan project and is not affiliated with Nothing Technology. The dot typeface is drawn from scratch and is not Nothing's proprietary font. Weather data by Open-Meteo (open-meteo.com).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
