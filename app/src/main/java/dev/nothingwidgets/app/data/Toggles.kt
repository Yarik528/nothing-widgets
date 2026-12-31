package dev.nothingwidgets.app.data

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import dev.nothingwidgets.app.settings.Prefs
import kotlinx.coroutines.runBlocking

/** Hardware shortcuts used by the Quick Toggles widget. */
object Toggles {
    private const val KEY_TORCH = "toggles.torch_on"

    enum class Kind(val key: String) { FLASHLIGHT("flashlight"), BLUETOOTH("bluetooth"), WIFI("wifi") }

    // --- Flashlight ---------------------------------------------------------------------------

    fun torchOn(context: Context): Boolean = Prefs.readBlocking(context).bool(KEY_TORCH, false)

    fun setTorch(context: Context, on: Boolean): Boolean = try {
        val manager = context.getSystemService(CameraManager::class.java) ?: return false
        val cameraId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return false
        manager.setTorchMode(cameraId, on)
        runBlocking { Prefs.put(context, KEY_TORCH, on) }
        true
    } catch (e: Exception) {
        false
    }

    fun toggleTorch(context: Context): Boolean = setTorch(context, !torchOn(context))

    // --- Bluetooth ----------------------------------------------------------------------------

    fun bluetoothGranted(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /** null when the permission is missing or the device has no Bluetooth. */
    fun bluetoothEnabled(context: Context): Boolean? {
        if (!bluetoothGranted(context)) return null
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return null
        return try {
            adapter.isEnabled
        } catch (e: SecurityException) {
            null
        }
    }

    fun toggleBluetooth(context: Context): Boolean {
        if (!bluetoothGranted(context)) return false
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return false
        return try {
            if (adapter.isEnabled) adapter.disable() else adapter.enable()
            true
        } catch (e: SecurityException) {
            false
        }
    }

    // --- Wi-Fi ---------------------------------------------------------------------------------

    /** Opening the system panel is the only option on Android 10+; older versions can toggle directly. */
    fun wifiPanelIntent(): Intent = Intent(Settings.Panel.ACTION_WIFI)

    fun wifiEnabled(context: Context): Boolean? = try {
        context.applicationContext.getSystemService(WifiManager::class.java)?.isWifiEnabled
    } catch (e: Exception) {
        null
    }

    fun toggleWifiLegacy(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return false
        val manager = context.applicationContext.getSystemService(WifiManager::class.java) ?: return false
        return manager.setWifiEnabled(!(manager.isWifiEnabled))
    }
}
