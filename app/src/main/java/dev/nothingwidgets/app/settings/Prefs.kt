package dev.nothingwidgets.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nothing_widgets")

/** Immutable view of every stored preference value. */
class Snapshot(private val values: Map<String, Any>) {
    fun raw(key: String): Any? = values[key]
    fun keys(): Set<String> = values.keys

    fun str(key: String, default: String): String = values[key] as? String ?: default
    fun int(key: String, default: Int): Int = values[key] as? Int ?: default
    fun bool(key: String, default: Boolean): Boolean = values[key] as? Boolean ?: default
    fun double(key: String, default: Double): Double = values[key] as? Double ?: default
    fun long(key: String, default: Long): Long = values[key] as? Long ?: default

    companion object {
        val EMPTY = Snapshot(emptyMap())
    }
}

/** Thin typed wrapper over the single DataStore file used by the app and every widget. */
object Prefs {
    suspend fun read(context: Context): Snapshot =
        Snapshot(context.dataStore.data.catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }.first().asMap().mapKeys { it.key.name })

    /** Synchronous read for places that already run off the main thread or during one-off setup. */
    fun readBlocking(context: Context): Snapshot = runBlocking { read(context) }

    suspend fun put(context: Context, key: String, value: Any) {
        context.dataStore.edit { p ->
            when (value) {
                is String -> p[stringPreferencesKey(key)] = value
                is Int -> p[intPreferencesKey(key)] = value
                is Boolean -> p[booleanPreferencesKey(key)] = value
                is Long -> p[longPreferencesKey(key)] = value
                is Double -> p[doublePreferencesKey(key)] = value
                is Float -> p[androidx.datastore.preferences.core.floatPreferencesKey(key)] = value
                else -> throw IllegalArgumentException("Unsupported preference type: ${value::class.java}")
            }
        }
    }

    suspend fun remove(context: Context, key: String) {
        context.dataStore.edit { it.remove(stringPreferencesKey(key)) }
    }

    suspend fun clearPrefix(context: Context, prefix: String) {
        context.dataStore.edit { p ->
            p.asMap().keys.filter { it.name.startsWith(prefix) }.forEach { p.remove(it) }
        }
    }
}
