package vn.xox.xremote.android.hosts

import kotlinx.serialization.Serializable
import vn.xox.xremote.core.ConnectionMode
import vn.xox.xremote.core.HostAddress
import vn.xox.xremote.core.WakeTarget

/** A computer the user added. The access code is never stored here; see [TokenVault]. */
@Serializable
data class SavedHost(
    val id: String,
    val name: String,
    val hasCustomName: Boolean = false,
    val mode: ConnectionMode,
    val host: String,
    val port: Int,
    val platform: String? = null,
    /** Network cards remembered while the computer was on, so another computer can wake it. */
    val lan: List<WakeTarget>? = null,
    val lastDisplayId: String? = null,
    val lastConnectedMillis: Long? = null,
) {
    val address: HostAddress get() = HostAddress(mode, host, port)
}
