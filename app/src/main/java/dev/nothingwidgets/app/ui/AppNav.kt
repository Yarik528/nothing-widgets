package dev.nothingwidgets.app.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.nothingwidgets.app.MainActivity
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.settings.Snapshot
import dev.nothingwidgets.app.settings.WidgetPrefs
import dev.nothingwidgets.app.ui.preview.WidgetPreview
import dev.nothingwidgets.app.ui.settings.SettingsScreen
import dev.nothingwidgets.app.ui.editor.EditorScreen
import dev.nothingwidgets.app.widget.WidgetKind
import androidx.glance.appwidget.updateAll
import androidx.compose.material3.Surface
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data class Editor(val kind: WidgetKind) : Screen
}

@Composable
fun AppNav(snapshot: Snapshot, permissionRequest: String?, onChanged: suspend () -> Unit) {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var request by remember { mutableStateOf(permissionRequest) }
    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

    Surface(Modifier.fillMaxSize()) {
        when (val current = screen) {
            Screen.Home -> HomeScreen(
                snapshot = snapshot,
                onOpen = { screen = Screen.Editor(it) },
                onSettings = { screen = Screen.Settings },
            )
            Screen.Settings -> SettingsScreen(
                snapshot = snapshot,
                onBack = { screen = Screen.Home },
                onChanged = onChanged,
            )
            is Screen.Editor -> EditorScreen(
                kind = current.kind,
                widgetId = WidgetPrefs.INVALID_ID,
                configMode = false,
                editOnly = false,
                snapshot = snapshot,
                onChanged = onChanged,
                onCancel = { screen = Screen.Home },
                onDone = { screen = Screen.Home },
            )
        }
    }
    request?.let { PermissionDialog(it, onDismiss = { request = null }, onChanged = onChanged) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(snapshot: Snapshot, onOpen: (WidgetKind) -> Unit, onSettings: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.app_name), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        Text(
                            stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.cd_settings)) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(2) }) { HeroCard() }
            items(items = WidgetKind.entries, span = { GridItemSpan(it.gallerySpan) }) { kind ->
                WidgetCard(kind = kind, snapshot = snapshot, onClick = { onOpen(kind) })
            }
        }
    }
}

@Composable
private fun HeroCard() {
    val context = LocalContext.current
    val dark = dev.nothingwidgets.app.settings.WidgetPalette.resolve(context, dev.nothingwidgets.app.settings.ThemeMode.DARK, dev.nothingwidgets.app.settings.AccentMode.MATERIAL_YOU)
    Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = dark.background),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                stringResource(R.string.home_hero_title),
                color = dark.foreground,
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.home_hero_text, pluralStringResource(R.plurals.widgets_count, WidgetKind.entries.size, WidgetKind.entries.size)),
                color = dark.secondary,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                dev.nothingwidgets.app.dot.DotMatrixText("02:30", cell = 4.dp, color = dark.foreground)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.Add, contentDescription = null, tint = dark.accent)
            }
        }
    }
}

/** Widgets that are wide by default take the full gallery row so their preview has room. */
private val WidgetKind.gallerySpan: Int
    get() = when (this) {
        WidgetKind.WEATHER, WidgetKind.LIST, WidgetKind.TOGGLES -> 2
        else -> 1
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetCard(kind: WidgetKind, snapshot: Snapshot, onClick: () -> Unit) {
    val prefs = remember(snapshot) { WidgetPrefs(snapshot, kind, WidgetPrefs.INVALID_ID) }
    val title = stringResource(kind.titleRes)
    val previewHeight = if (kind.gallerySpan == 2) 150.dp else 132.dp
    Card(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
    ) {
        Column(Modifier.padding(10.dp)) {
            WidgetPreview(kind = kind, prefs = prefs, modifier = Modifier.fillMaxWidth().height(previewHeight))
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(kind.cells, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PermissionDialog(request: String, onDismiss: () -> Unit, onChanged: suspend () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val permission = when (request) {
        MainActivity.REQUEST_BLUETOOTH -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT else null
        else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Manifest.permission.ACTIVITY_RECOGNITION else null
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scope.launch {
            if (granted) {
                when (request) {
                    MainActivity.REQUEST_BLUETOOTH -> WidgetKind.TOGGLES.widget.updateAll(context)
                    else -> WidgetKind.STEPS.widget.updateAll(context)
                }
            }
            onChanged()
        }
        onDismiss()
    }
    LaunchedEffect(permission) { if (permission == null) onDismiss() }
    if (permission == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.permission_needed_title)) },
        text = {
            Text(
                stringResource(
                    when (request) {
                        MainActivity.REQUEST_BLUETOOTH -> R.string.permission_bluetooth_text
                        else -> R.string.permission_steps_text
                    },
                ),
            )
        },
        confirmButton = { TextButton(onClick = { launcher.launch(permission) }) { Text(stringResource(R.string.action_allow)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_not_now)) } },
    )
}
