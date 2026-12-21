package vn.xox.xremote.android

import android.app.Application
import vn.xox.xremote.android.hosts.HostMonitor
import vn.xox.xremote.android.hosts.HostStore
import vn.xox.xremote.android.settings.AppSettings
import vn.xox.xremote.android.tailscale.TailscaleControl

/** Application entry point; owns the objects shared by the screens and the session. */
class XremoteApp : Application() {
    val hostStore: HostStore by lazy { HostStore.from(this) }
    val hostMonitor: HostMonitor by lazy { HostMonitor(hostStore) }
    val settings: AppSettings by lazy { AppSettings.from(this) }
    val tailscale: TailscaleControl by lazy { TailscaleControl(this) }
}
