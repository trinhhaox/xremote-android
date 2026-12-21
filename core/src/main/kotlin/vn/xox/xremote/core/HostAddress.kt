package vn.xox.xremote.core

import java.net.URLDecoder

public enum class ConnectionMode {
    /** HTTPS inside the tailnet; the tailnet identifies the caller. */
    TAILSCALE,

    /** Plain HTTP on a private network, protected by an access code. */
    DIRECT,
}

public data class HostAddress(val mode: ConnectionMode, val host: String, val port: Int) {
    /** The host name is stored lower-case, as the host compares it. */
    public val normalizedHost: String get() = host.lowercase()

    /** The exact value the host expects in the `Origin` header. */
    public val origin: String
        get() = "${if (mode == ConnectionMode.TAILSCALE) "https" else "http"}://$normalizedHost:$port"

    public fun url(path: String): String = origin + path

    public companion object {
        public const val TAILSCALE_PORT: Int = 7443
        public const val DIRECT_PORT: Int = 7444
    }
}

public sealed class LinkParseError(message: String) : Exception(message) {
    public data object Invalid : LinkParseError("Invalid host address")

    /** Plain HTTP would expose the access code outside a private network. */
    public data object InsecurePublicHost : LinkParseError("Plain HTTP is only allowed on a private network")
}

/** An address typed by the user, pasted, or read from a QR code, with the access code when the link carries one. */
public data class HostLink(val address: HostAddress, val token: String?) {
    public companion object {
        private val hostChars = Regex("^[a-z0-9._-]+$")

        /** Throws [LinkParseError] when [text] is not an acceptable host address. */
        public fun parse(text: String): HostLink {
            val trimmed = text.trim()
            if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) throw LinkParseError.Invalid

            val schemeEnd = trimmed.indexOf("://")
            val explicitScheme = if (schemeEnd >= 0) trimmed.substring(0, schemeEnd).lowercase() else null
            val rest = if (schemeEnd >= 0) trimmed.substring(schemeEnd + 3) else trimmed

            val pathStart = rest.indexOfFirst { it == '/' || it == '?' || it == '#' }
            val authority = if (pathStart >= 0) rest.substring(0, pathStart) else rest
            val tail = if (pathStart >= 0) rest.substring(pathStart) else ""
            if (authority.contains('@')) throw LinkParseError.Invalid

            val colons = authority.count { it == ':' }
            if (colons > 1) throw LinkParseError.Invalid
            val host = (if (colons == 1) authority.substringBefore(':') else authority).lowercase()
            if (host.isEmpty() || !hostChars.matches(host)) throw LinkParseError.Invalid
            val explicitPort = if (colons == 1) parsePort(authority.substringAfter(':')) else null

            val mode = when (explicitScheme) {
                "https" -> ConnectionMode.TAILSCALE
                "http" -> ConnectionMode.DIRECT
                null -> if (host.endsWith(".ts.net")) ConnectionMode.TAILSCALE else ConnectionMode.DIRECT
                else -> throw LinkParseError.Invalid
            }
            if (mode == ConnectionMode.DIRECT && !PrivateNetwork.contains(host)) throw LinkParseError.InsecurePublicHost

            val port = explicitPort ?: if (mode == ConnectionMode.TAILSCALE) HostAddress.TAILSCALE_PORT else HostAddress.DIRECT_PORT
            return HostLink(HostAddress(mode, host, port), if (mode == ConnectionMode.DIRECT) token(tail) else null)
        }

        private fun parsePort(text: String): Int {
            val value = text.toIntOrNull()
            if (text.isEmpty() || !text.all { it.isDigit() } || value == null || value !in 1..65535) throw LinkParseError.Invalid
            return value
        }

        private fun token(tail: String): String? {
            val withoutFragment = tail.substringBefore('#')
            val path = withoutFragment.substringBefore('?')
            val query = if (withoutFragment.contains('?')) withoutFragment.substringAfter('?') else ""
            val fromQuery = query.split('&').firstNotNullOfOrNull { pair ->
                if (pair.substringBefore('=') == "token") percentDecode(pair.substringAfter('=', "")) else null
            }
            if (!fromQuery.isNullOrEmpty()) return AccessToken.normalize(fromQuery)
            val segments = path.split('/').filter { it.isNotEmpty() }
            if (segments.size != 2 || segments[0].lowercase() != "t") return null
            return AccessToken.normalize(percentDecode(segments[1]))
        }

        private fun percentDecode(value: String): String =
            try {
                URLDecoder.decode(value.replace("+", "%2B"), Charsets.UTF_8)
            } catch (_: IllegalArgumentException) {
                value
            }
    }
}

public object AccessToken {
    private val alphabet: Set<Char> = "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toSet()

    /** Short codes are cleaned up the way people misread them. Longer legacy codes are returned unchanged. */
    public fun normalize(input: String): String {
        val short = buildString {
            for (c in input.uppercase()) {
                when (c) {
                    ' ', '\t', '\r', '\n', '-' -> Unit
                    'O' -> append('0')
                    'I', 'L' -> append('1')
                    else -> append(c)
                }
            }
        }
        val isShort = short.length == 6 && short.all { it in alphabet }
        return if (isShort) short else input.trim()
    }
}

internal object PrivateNetwork {
    fun contains(host: String): Boolean {
        if (host.endsWith(".local")) return true
        val parts = host.split('.')
        if (parts.size != 4) return false
        val octets = parts.map { part -> part.takeIf { p -> p.isNotEmpty() && p.all(Char::isDigit) }?.toIntOrNull()?.takeIf { it in 0..255 } }
        if (octets.any { it == null }) return false
        val (a, b) = octets[0]!! to octets[1]!!
        return when {
            a == 10 -> true
            a == 192 && b == 168 -> true
            a == 169 && b == 254 -> true
            a == 172 && b in 16..31 -> true
            a == 100 && b in 64..127 -> true
            else -> false
        }
    }
}
