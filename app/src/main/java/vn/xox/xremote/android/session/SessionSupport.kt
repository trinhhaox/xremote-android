package vn.xox.xremote.android.session

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import vn.xox.xremote.core.HostAddress

/** The display last shown for each host. */
internal class SessionPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("xremote_session", Context.MODE_PRIVATE)

    fun lastDisplay(address: HostAddress): String? = prefs.getString(displayKey(address), null)

    fun setLastDisplay(address: HostAddress, id: String) {
        prefs.edit().putString(displayKey(address), id).apply()
    }

    private fun displayKey(address: HostAddress) = "display:${address.origin}"

}

internal class DeviceClipboard(context: Context) {
    private val manager = context.applicationContext.getSystemService(ClipboardManager::class.java)

    fun read(): String? = manager.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(null)?.toString()

    fun write(text: String) = manager.setPrimaryClip(ClipData.newPlainText("Xremote", text))
}
