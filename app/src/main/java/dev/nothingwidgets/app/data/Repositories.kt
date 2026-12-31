package dev.nothingwidgets.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import dev.nothingwidgets.app.settings.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import kotlin.math.roundToInt

data class Quote(val text: String, val author: String)

object Quotes {
    val all: List<Quote> = listOf(
        Quote("Don't count the days; make the days count.", "Muhammad Ali"),
        Quote("Less is more.", "Mies van der Rohe"),
        Quote("The details are not the details. They make the design.", "Charles Eames"),
        Quote("Good design is as little design as possible.", "Dieter Rams"),
        Quote("Form follows function.", "Louis Sullivan"),
        Quote("Simplicity is the ultimate sophistication.", "Attributed to Leonardo da Vinci"),
        Quote("Nothing is worth more than this day.", "Johann Wolfgang von Goethe"),
        Quote("Well done is better than well said.", "Benjamin Franklin"),
        Quote("The best way to predict the future is to invent it.", "Alan Kay"),
        Quote("Everything should be made as simple as possible, but not simpler.", "Attributed to Albert Einstein"),
    )

    fun at(index: Int): Quote = all[index.mod(all.size)]
}

/** Static sample values for the in-app previews. */
object Placeholder {
    fun weather(): Weather {
        val today = LocalDate.now()
        return Weather(
            place = "London", tempC = 18.0, feelsC = 16.0, code = 1, humidity = 55, windKmh = 14.0, precipMm = 0.0, precipProb = 10,
            highC = 21.0, lowC = 12.0,
            daily = listOf(
                DayForecast(today, 1, 21.0, 12.0, 10),
                DayForecast(today.plusDays(1), 2, 19.0, 11.0, 20),
                DayForecast(today.plusDays(2), 61, 16.0, 10.0, 70),
                DayForecast(today.plusDays(3), 0, 22.0, 13.0, 5),
            ),
            updatedAt = System.currentTimeMillis(),
        )
    }
}

data class TodoItem(val text: String, val done: Boolean)

object TodoList {
    val DEFAULT: List<TodoItem> = listOf(
        TodoItem("Wake up early", false),
        TodoItem("Check phone for updates", true),
        TodoItem("Go for a short walk", false),
    )

    fun decode(json: String): List<TodoItem> {
        if (json.isBlank()) return emptyList()
        return try {
            val array = org.json.JSONArray(json)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                TodoItem(o.optString("text"), o.optBoolean("done"))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun encode(items: List<TodoItem>): String = org.json.JSONArray().apply {
        items.forEach { put(org.json.JSONObject().put("text", it.text).put("done", it.done)) }
    }.toString()
}

/** Daily step count from the hardware step-counter sensor (cumulative since boot). */
object StepRepository {
    private const val KEY_BASE_DATE = "steps.base_date"
    private const val KEY_BASE_VALUE = "steps.base_value"

    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    /** Steps taken today, or null when the permission is missing or the device has no step sensor. */
    suspend fun stepsToday(context: Context): Int? {
        if (!hasPermission(context)) return null
        val counter = withTimeoutOrNull(2_500L) { readCounter(context) } ?: return null
        val today = LocalDate.now().toString()
        val snapshot = Prefs.read(context)
        val baseDate = snapshot.str(KEY_BASE_DATE, "")
        val baseValue = snapshot.double(KEY_BASE_VALUE, 0.0)
        if (today != baseDate || counter < baseValue) {
            Prefs.put(context, KEY_BASE_DATE, today)
            Prefs.put(context, KEY_BASE_VALUE, counter.toDouble())
            return 0
        }
        return (counter - baseValue).roundToInt()
    }

    private suspend fun readCounter(context: Context): Float? = withContext(Dispatchers.Main) {
        val manager = context.getSystemService(SensorManager::class.java) ?: return@withContext null
        val sensor = manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return@withContext null
        suspendCancellableCoroutine { cont ->
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    manager.unregisterListener(this)
                    if (cont.isActive) event.values.firstOrNull()?.let { cont.resume(it) { } }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            cont.invokeOnCancellation { manager.unregisterListener(listener) }
        }
    }
}
