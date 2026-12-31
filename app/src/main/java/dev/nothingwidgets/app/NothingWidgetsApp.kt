package dev.nothingwidgets.app

import android.app.Application
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import dev.nothingwidgets.app.data.WeatherWorker
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.widget.ClockScheduler
import dev.nothingwidgets.app.widget.WidgetKind
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NothingWidgetsApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        WeatherWorker.schedule(this)
        ClockScheduler.scheduleNext(this)
        registerTorchCallback()
    }

    /** Keeps the stored torch state truthful when the flashlight is switched from somewhere else. */
    private fun registerTorchCallback() {
        val manager = getSystemService(CameraManager::class.java) ?: return
        try {
            manager.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    scope.launch {
                        Prefs.put(this@NothingWidgetsApp, "toggles.torch_on", enabled)
                        WidgetKind.TOGGLES.widget.updateAll(this@NothingWidgetsApp)
                    }
                }
            }, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            // No camera or callback registration refused; the widget simply relies on its own toggle state.
        }
    }
}
