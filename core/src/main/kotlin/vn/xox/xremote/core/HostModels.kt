package vn.xox.xremote.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Wake-on-LAN target; also one entry of the `lan` array in `/api/device` (extra fields are ignored). */
@Serializable
public data class WakeTarget(val mac: String, val broadcast: String? = null)

@Serializable
public data class HostDevice(
    val service: String,
    val name: String,
    val deviceType: String? = null,
    /** Network cards of the computer, needed to wake it later. Only sent over Tailscale. */
    val lan: List<WakeTarget>? = null,
) {
    /** Kept for compatibility: every supported host reports this service name. */
    public val isSupported: Boolean get() = service == "tailremote"
}

/** A file copied on the computer. The name comes from the other side, so only its last path component is used. */
@Serializable
public data class RemoteFile(val name: String, val size: Long, val token: String) {
    public val safeName: String
        get() {
            val last = name.split('/', '\\', ':', '\u0000').lastOrNull { it.isNotEmpty() }.orEmpty()
            return if (last.isEmpty() || last.all { it == '.' }) "file" else last.take(120)
        }
}

@Serializable
public data class UploadedFile(val name: String, val size: Long, val path: String? = null, val destination: String? = null)

@Serializable
public data class HostDisplay(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val primary: Boolean? = null,
    /** The real pixels; [width] and [height] are points. */
    val pixelWidth: Int? = null,
    val pixelHeight: Int? = null,
)

@Serializable
public enum class VideoCodec {
    @SerialName("H264")
    H264,

    @SerialName("H265")
    H265,
}

@Serializable
public data class HostStatus(
    val name: String,
    val platform: String? = null,
    val displays: List<HostDisplay> = emptyList(),
    val codecs: List<String>? = null,
    val sameDevice: Boolean? = null,
    val screenRecording: Boolean? = null,
    val accessibility: Boolean? = null,
    val displayError: String? = null,
) {
    public val supportsH265: Boolean get() = codecs?.contains("H265") ?: false

    /** Last used display if it still exists, then the primary one, then the first. */
    public fun preferredDisplay(lastUsed: String?): HostDisplay? =
        displays.firstOrNull { it.id == lastUsed } ?: displays.firstOrNull { it.primary == true } ?: displays.firstOrNull()
}

/** Body of `POST /api/offer`. Field names and types are exact (`displayID`, integers, null fields omitted). */
@Serializable
public data class OfferRequest(
    val sdp: String,
    val displayID: String,
    val fps: Int,
    val audio: Boolean,
    val clientId: String,
    val showCursor: Boolean = false,
    val maxBitrateMbps: Int? = null,
    val codec: VideoCodec? = null,
    val preferredCodec: VideoCodec? = null,
    val hevcLevel: Int? = null,
    /** Both or neither: the largest picture this device can decode at [fps]. */
    val maxWidth: Int? = null,
    val maxHeight: Int? = null,
    val switchDirection: Boolean? = null,
)

@Serializable
public data class OfferAnswer(val sessionID: String, val sdp: String)

/** Body of `POST /api/sessions/{id}/display` (note the lower-case `d` in `displayId`). */
@Serializable
internal data class DisplayChange(val displayId: String)

/** Body of `POST /api/sessions/{id}/stream`; a null bitrate returns to the default. */
@Serializable
internal data class StreamChange(val fps: Int, val updateBitrate: Boolean = true, val maxBitrateMbps: Int? = null)

@Serializable
internal data class ClipboardBody(val text: String? = null)

@Serializable
internal data class AuthBody(val token: String)

/** Errors the HTTP side reports. Branch on the type, never on the host's English message. */
public sealed class HostError(message: String) : Exception(message) {
    /** Any answer from the host other than "busy" is final: repeating the request would not change it. */
    public open val isRetryable: Boolean get() = false

    public data object AuthRequired : HostError("Access code required")

    public data class TooManyAttempts(val retryAfter: Int?) : HostError("Too many attempts")

    public data class Busy(val retryAfter: Int?) : HostError("Host busy") {
        override val isRetryable: Boolean get() = true
    }

    public data object ReverseControl : HostError("Host is controlling this device")

    public data object NotFound : HostError("Not found")

    public data object UnsupportedHost : HostError("Not a supported host")

    public data object Unreachable : HostError("Host unreachable") {
        override val isRetryable: Boolean get() = true
    }

    public data class Rejected(val status: Int, val reason: String?) : HostError(reason ?: "Rejected with status $status") {
        override val isRetryable: Boolean get() = status >= 500
    }
}
