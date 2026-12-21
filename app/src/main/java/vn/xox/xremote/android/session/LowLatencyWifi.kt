package vn.xox.xremote.android.session

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build

/**
 * Keeps the Wi-Fi radio awake while a session is open. Left to itself it dozes between packets, which shows up
 * as 100-300 ms of jitter on a mostly still screen; WebRTC then drops the late frames and the picture stutters.
 */
internal class LowLatencyWifi(context: Context) {
    private val lock = context.applicationContext.getSystemService(Context.WIFI_SERVICE).let { service ->
        val mode = if (Build.VERSION.SDK_INT >= 29) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else @Suppress("DEPRECATION") WifiManager.WIFI_MODE_FULL_HIGH_PERF
        (service as? WifiManager)?.createWifiLock(mode, "xremote-session")?.apply { setReferenceCounted(false) }
    }

    fun acquire() {
        if (lock?.isHeld == false) lock.acquire()
    }

    fun release() {
        if (lock?.isHeld == true) lock.release()
    }
}
