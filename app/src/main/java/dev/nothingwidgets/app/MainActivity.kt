package dev.nothingwidgets.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.glance.appwidget.GlanceAppWidgetManager
import dev.nothingwidgets.app.settings.AppSettings
import dev.nothingwidgets.app.settings.DarkModeMode
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.settings.Snapshot
import dev.nothingwidgets.app.ui.AppNav
import dev.nothingwidgets.app.ui.editor.EditorScreen
import dev.nothingwidgets.app.ui.theme.NothingWidgetsTheme
import dev.nothingwidgets.app.widget.WidgetKind
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * Single activity for the app. It doubles as the configuration activity of every widget:
 * when started with [AppWidgetManager.ACTION_APPWIDGET_CONFIGURE] it shows the editor for
 * that widget instance in "config mode" and reports the result back to the launcher.
 */
class MainActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var configKind: WidgetKind? = null
    private var editOnly = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val launched = intent
        val isConfig = launched?.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
        editOnly = launched?.getBooleanExtra(EXTRA_EDIT_ONLY, false) ?: false
        appWidgetId = launched?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (isConfig) {
            configKind = WidgetKind.fromWidgetId(this, appWidgetId)
            if (configKind == null) {
                Toast.makeText(this, R.string.widget_not_found, Toast.LENGTH_SHORT).show()
                setResult(Activity.RESULT_CANCELED)
                finish()
                return
            }
            // Backing out of the system configuration flow cancels the placement.
            if (!editOnly) setResult(Activity.RESULT_CANCELED)
        }
        val permissionRequest = launched?.getStringExtra(EXTRA_REQUEST)
        setContent { Root(permissionRequest) }
    }

    @Composable
    private fun Root(permissionRequest: String?) {
        val context = LocalContext.current
        var snapshot by remember { mutableStateOf<Snapshot?>(null) }
        LaunchedEffect(Unit) { snapshot = Prefs.read(context) }
        val settings = remember(snapshot) { snapshot?.let { AppSettings(it) } }
        val darkTheme = when (settings?.darkMode) {
            DarkModeMode.LIGHT -> false
            DarkModeMode.DARK -> true
            else -> androidx.compose.foundation.isSystemInDarkTheme()
        }
        NothingWidgetsTheme(darkTheme = darkTheme, dynamicColor = settings?.dynamicColor ?: true) {
            Surface(Modifier.fillMaxSize()) {
                val loaded = snapshot
                val kind = configKind
                when {
                    loaded == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    kind != null -> EditorScreen(
                        kind = kind,
                        widgetId = appWidgetId,
                        configMode = true,
                        editOnly = editOnly,
                        snapshot = loaded,
                        onChanged = { snapshot = Prefs.read(context) },
                        onCancel = { finishConfig(saved = false) },
                        onDone = { finishConfig(saved = true) },
                    )
                    else -> AppNav(
                        snapshot = loaded,
                        permissionRequest = permissionRequest,
                        onChanged = { snapshot = Prefs.read(context) },
                    )
                }
            }
        }
    }

    private fun finishConfig(saved: Boolean) {
        val kind = configKind ?: return finish()
        lifecycleScope.launch {
            if (!editOnly && !saved) Prefs.clearPrefix(this@MainActivity, "w$appWidgetId.")
            val manager = GlanceAppWidgetManager(this@MainActivity)
            runCatching { kind.widget.update(this@MainActivity, manager.getGlanceIdBy(appWidgetId)) }
            if (!editOnly) {
                setResult(
                    if (saved) Activity.RESULT_OK else Activity.RESULT_CANCELED,
                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                )
            }
            finish()
        }
    }

    companion object {
        const val EXTRA_EDIT_ONLY = "dev.nothingwidgets.app.extra.EDIT_ONLY"
        const val EXTRA_REQUEST = "dev.nothingwidgets.app.extra.REQUEST"
        const val REQUEST_BLUETOOTH = "bluetooth"
        const val REQUEST_STEPS = "steps"

        /** Opens the editor for an existing widget instance without cancelling it on back. */
        fun editIntent(context: Context, widgetId: Int): Intent =
            Intent(context, MainActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(EXTRA_EDIT_ONLY, true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        /** Opens the app asking for a runtime permission a widget needs. */
        fun requestPermissionIntent(context: Context, request: String): Intent =
            Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_REQUEST, request)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
    }
}
