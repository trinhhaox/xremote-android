package vn.xox.xremote.core

import java.net.NetworkInterface

/** Tells from this device's network interfaces whether Tailscale is on. Android has no direct way to ask. */
public object TailnetInterface {
    /** True when an up tunnel interface carries a Tailscale address. Returns false if interfaces cannot be listed. */
    public fun isUp(): Boolean =
        try {
            NetworkInterface.getNetworkInterfaces()?.asSequence().orEmpty().any { nic ->
                nic.isUp && nic.inetAddresses.asSequence().any { isTailnet(nic.name, it.hostAddress.orEmpty()) }
            }
        } catch (_: java.net.SocketException) {
            false
        }

    /**
     * Mobile networks also hand out 100.64.0.0/10, so only a tunnel interface counts. Tailscale on Android uses
     * `tun*`; the `utun*` form covers desktop JVMs and tests.
     */
    public fun isTailnet(interfaceName: String, address: String): Boolean {
        if (!(interfaceName.startsWith("tun") || interfaceName.startsWith("utun"))) return false
        val bare = address.substringBefore('%')
        if (bare.lowercase().startsWith("fd7a:115c:a1e0:")) return true
        val parts = bare.split('.').mapNotNull { it.toIntOrNull() }
        return parts.size == 4 && bare.split('.').size == 4 && parts[0] == 100 && parts[1] in 64..127
    }
}
