package dev.nothingwidgets.app.data

import android.content.Context
import dev.nothingwidgets.app.R
import dev.nothingwidgets.app.settings.Prefs
import dev.nothingwidgets.app.settings.Snapshot
import dev.nothingwidgets.app.settings.TempUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlin.math.roundToInt

data class DayForecast(
    val date: LocalDate,
    val code: Int,
    val highC: Double,
    val lowC: Double,
    val precipProb: Int,
)

data class Weather(
    val place: String,
    val tempC: Double,
    val feelsC: Double,
    val code: Int,
    val humidity: Int,
    val windKmh: Double,
    val precipMm: Double,
    val precipProb: Int,
    val highC: Double,
    val lowC: Double,
    val daily: List<DayForecast>,
    val updatedAt: Long,
) {
    fun temp(unit: TempUnit): Int = convert(tempC, unit)
    fun feels(unit: TempUnit): Int = convert(feelsC, unit)
    fun high(unit: TempUnit): Int = convert(highC, unit)
    fun low(unit: TempUnit): Int = convert(lowC, unit)

    fun wind(context: Context, unit: TempUnit): String {
        val kmh = windKmh.roundToInt()
        return if (unit == TempUnit.CELSIUS) {
            context.getString(R.string.weather_wind_kmh, kmh)
        } else {
            context.getString(R.string.weather_wind_mph, (windKmh * 0.621371).roundToInt())
        }
    }

    fun description(context: Context): String = codeLabel(context, code)

    fun toJson(): String = JSONObject().apply {
        put("place", place)
        put("tempC", tempC)
        put("feelsC", feelsC)
        put("code", code)
        put("humidity", humidity)
        put("windKmh", windKmh)
        put("precipMm", precipMm)
        put("precipProb", precipProb)
        put("highC", highC)
        put("lowC", lowC)
        put("updatedAt", updatedAt)
        put(
            "daily",
            JSONArray().apply {
                daily.forEach { d ->
                    put(
                        JSONObject()
                            .put("date", d.date.toString())
                            .put("code", d.code)
                            .put("highC", d.highC)
                            .put("lowC", d.lowC)
                            .put("prob", d.precipProb),
                    )
                }
            },
        )
    }.toString()

    companion object {
        private fun convert(celsius: Double, unit: TempUnit): Int =
            if (unit == TempUnit.CELSIUS) celsius.roundToInt() else (celsius * 9 / 5 + 32).roundToInt()

        fun fromJson(json: String): Weather? = try {
            val o = JSONObject(json)
            val dailyArr = o.optJSONArray("daily") ?: JSONArray()
            Weather(
                place = o.optString("place", ""),
                tempC = o.optDouble("tempC", 0.0),
                feelsC = o.optDouble("feelsC", 0.0),
                code = o.optInt("code", 3),
                humidity = o.optInt("humidity", 0),
                windKmh = o.optDouble("windKmh", 0.0),
                precipMm = o.optDouble("precipMm", 0.0),
                precipProb = o.optInt("precipProb", 0),
                highC = o.optDouble("highC", 0.0),
                lowC = o.optDouble("lowC", 0.0),
                daily = (0 until dailyArr.length()).mapNotNull { i ->
                    val d = dailyArr.optJSONObject(i) ?: return@mapNotNull null
                    DayForecast(LocalDate.parse(d.optString("date")), d.optInt("code", 3), d.optDouble("highC", 0.0), d.optDouble("lowC", 0.0), d.optInt("prob", 0))
                },
                updatedAt = o.optLong("updatedAt", 0L),
            )
        } catch (e: Exception) {
            null
        }

        fun codeLabel(context: Context, code: Int): String = context.getString(
            when (code) {
                0 -> R.string.wmo_0
                1 -> R.string.wmo_1
                2 -> R.string.wmo_2
                3 -> R.string.wmo_3
                45, 48 -> R.string.wmo_45
                51, 53, 55 -> R.string.wmo_51
                56, 57 -> R.string.wmo_56
                61 -> R.string.wmo_61
                63 -> R.string.wmo_63
                65 -> R.string.wmo_65
                66, 67 -> R.string.wmo_66
                71, 73, 75 -> R.string.wmo_71
                77 -> R.string.wmo_77
                80, 81, 82 -> R.string.wmo_80
                85, 86 -> R.string.wmo_85
                95 -> R.string.wmo_95
                96, 99 -> R.string.wmo_96
                else -> R.string.wmo_unknown
            },
        )
    }
}

/** Open-Meteo (free, no API key) plus a tiny JSON cache in DataStore. */
object WeatherRepository {
    const val DEFAULT_LAT = 51.5072
    const val DEFAULT_LON = -0.1276
    const val DEFAULT_NAME = "London"
    const val STALE_MS = 60L * 60L * 1000L

    private const val FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
    private const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"

    data class Place(val name: String, val admin1: String?, val country: String?, val latitude: Double, val longitude: Double) {
        val label: String get() = listOfNotNull(name, admin1, country).filter { it.isNotBlank() }.joinToString(", ")
    }

    suspend fun search(query: String): List<Place> = withContext(Dispatchers.IO) {
        val url = "$GEOCODING_URL?name=${encode(query)}&count=8&language=en&format=json"
        val root = JSONObject(get(url))
        val results = root.optJSONArray("results") ?: JSONArray()
        (0 until results.length()).mapNotNull { i ->
            val r = results.optJSONObject(i) ?: return@mapNotNull null
            Place(r.optString("name"), r.optString("admin1").takeIf { it.isNotBlank() && it != "null" }, r.optString("country").takeIf { it.isNotBlank() && it != "null" }, r.optDouble("latitude"), r.optDouble("longitude"))
        }
    }

    suspend fun fetch(latitude: Double, longitude: Double, place: String?): Weather = withContext(Dispatchers.IO) {
        val url = "$FORECAST_URL?latitude=$latitude&longitude=$longitude" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
            "&timezone=auto&forecast_days=4"
        val root = JSONObject(get(url))
        val current = root.getJSONObject("current")
        val daily = root.getJSONObject("daily")
        val times = daily.getJSONArray("time")
        val codes = daily.getJSONArray("weather_code")
        val highs = daily.getJSONArray("temperature_2m_max")
        val lows = daily.getJSONArray("temperature_2m_min")
        val probs = daily.optJSONArray("precipitation_probability_max")
        val days = (0 until times.length()).map { i ->
            DayForecast(LocalDate.parse(times.getString(i)), codes.getInt(i), highs.getDouble(i), lows.getDouble(i), probs?.optInt(i) ?: 0)
        }
        Weather(
            place = place ?: "",
            tempC = current.optDouble("temperature_2m", 0.0),
            feelsC = current.optDouble("apparent_temperature", 0.0),
            code = current.optInt("weather_code", 3),
            humidity = current.optInt("relative_humidity_2m", 0),
            windKmh = current.optDouble("wind_speed_10m", 0.0),
            precipMm = current.optDouble("precipitation", 0.0),
            precipProb = days.firstOrNull()?.precipProb ?: 0,
            highC = days.firstOrNull()?.highC ?: 0.0,
            lowC = days.firstOrNull()?.lowC ?: 0.0,
            daily = days,
            updatedAt = System.currentTimeMillis(),
        )
    }

    fun cacheKey(latitude: Double, longitude: Double): String = "cache.weather.$latitude,$longitude"

    suspend fun refresh(context: android.content.Context, latitude: Double, longitude: Double, place: String?): Weather {
        val weather = fetch(latitude, longitude, place)
        Prefs.put(context, cacheKey(latitude, longitude), weather.toJson())
        return weather
    }

    fun cached(snapshot: Snapshot, latitude: Double, longitude: Double): Weather? {
        val json = snapshot.str(cacheKey(latitude, longitude), "")
        return if (json.isBlank()) null else Weather.fromJson(json)
    }

    /** All distinct locations configured by any weather widget instance or the defaults. */
    fun configuredLocations(snapshot: Snapshot): List<Pair<Double, Double>> {
        val result = linkedSetOf<Pair<Double, Double>>()
        snapshot.keys().filter { it.endsWith("weather.lat") }.forEach { key ->
            val lat = snapshot.double(key, Double.NaN)
            val lon = snapshot.double(key.removeSuffix(".lat") + ".lon", Double.NaN)
            if (!lat.isNaN() && !lon.isNaN()) result.add(lat to lon)
        }
        if (result.isEmpty()) result.add(DEFAULT_LAT to DEFAULT_LON)
        return result.toList()
    }

    private fun encode(value: String): String = java.net.URLEncoder.encode(value.trim(), "UTF-8")

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 12_000
        connection.readTimeout = 12_000
        connection.setRequestProperty("User-Agent", "NothingWidgets/1.0 (Android)")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("HTTP ${connection.responseCode}")
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
