package vn.xox.xremote.android.tailscale

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import vn.xox.xremote.core.TailnetInterface

enum class TailscaleState { MISSING, OFF, ON }

/** Android only lets an app open Tailscale, not switch it, so this detects the app and the tunnel and hands over. */
class TailscaleControl(context: Context) {
    private val context = context.applicationContext

    var state: TailscaleState by mutableStateOf(detect())
        private set

    /** Call when the app returns to the foreground: the user may have switched Tailscale meanwhile. */
    fun refresh() {
        state = detect()
    }

    /** Opens the Tailscale app; returns false when it is not installed or cannot be started. */
    fun openApp(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(PACKAGE) ?: return false
        return start(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Opens the Play Store page of Tailscale, or its web page when no store app exists. */
    fun install() {
        val store = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PACKAGE")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (start(store)) return
        start(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$PACKAGE")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Opens Tailscale when it is installed, otherwise the store. */
    fun openOrInstall() {
        if (state == TailscaleState.MISSING || !openApp()) install()
    }

    private fun detect(): TailscaleState = when {
        !isInstalled() -> TailscaleState.MISSING
        TailnetInterface.isUp() -> TailscaleState.ON
        else -> TailscaleState.OFF
    }

    private fun isInstalled(): Boolean =
        try {
            context.packageManager.getPackageInfo(PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

    private fun start(intent: Intent): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }

    companion object {
        const val PACKAGE = "com.tailscale.ipn"
    }
}
