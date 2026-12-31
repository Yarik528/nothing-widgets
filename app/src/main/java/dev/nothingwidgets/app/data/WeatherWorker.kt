package dev.nothingwidgets.app.data

import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.widget.WidgetKind
import androidx.glance.appwidget.updateAll
import android.content.Context
import java.util.concurrent.TimeUnit

/** Keeps the weather cache fresh for every configured location and republishes the widgets. */
class WeatherWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val snapshot = Prefs.read(context)
        var failed = false
        for ((lat, lon) in WeatherRepository.configuredLocations(snapshot)) {
            try {
                WeatherRepository.refresh(context, lat, lon, null)
            } catch (e: Exception) {
                failed = true
            }
        }
        try {
            WidgetKind.WEATHER.widget.updateAll(context)
        } catch (e: Exception) {
            // Widget updates can fail if the instance was just removed; ignore.
        }
        return if (failed) Result.retry() else Result.success()
    }

    companion object {
        private const val PERIODIC_NAME = "weather_periodic"
        private const val ONESHOT_NAME = "weather_now"

        private val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<WeatherWorker>(3, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .build(),
            )
        }

        fun refreshNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONESHOT_NAME,
                ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<WeatherWorker>().setConstraints(constraints).build(),
            )
        }
    }
}
