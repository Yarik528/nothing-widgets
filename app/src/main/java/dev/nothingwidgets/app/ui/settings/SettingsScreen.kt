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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.settings.AppSettings
import dev.nothingwidgets.app.settings.DarkModeMode
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.settings.Snapshot
import dev.nothingwidgets.app.ui.editor.SectionTitle
import dev.nothingwidgets.app.ui.editor.Segmented
import kotlinx.coroutines.launch

fun DarkModeMode.labelRes(): Int = when (this) {
    DarkModeMode.SYSTEM -> R.string.theme_auto
    DarkModeMode.LIGHT -> R.string.theme_light
    DarkModeMode.DARK -> R.string.theme_dark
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
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back)) }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            SectionTitle(stringResource(R.string.settings_app_theme))
            Spacer(Modifier.height(8.dp))
            val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_dynamic_color), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(if (dynamicSupported) R.string.settings_dynamic_color_hint else R.string.settings_dynamic_color_unavailable),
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
            Text(stringResource(R.string.settings_dark_mode), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Segmented(DarkModeMode.entries, settings.darkMode, { stringResource(it.labelRes()) }) { mode ->
                scope.launch { Prefs.put(context, AppSettings.KEY_DARK_MODE, mode.name); onChanged() }
            }

            Spacer(Modifier.height(28.dp))
            SectionTitle(stringResource(R.string.settings_widgets))
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_widgets_text1),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_widgets_text2),
                style = MaterialTheme.typography.bodyMedium,
            )

            Spacer(Modifier.height(28.dp))
            SectionTitle(stringResource(R.string.settings_about))
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_about_text),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
