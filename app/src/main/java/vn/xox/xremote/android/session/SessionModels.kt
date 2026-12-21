package vn.xox.xremote.android.session

import vn.xox.xremote.core.VideoCodec

/** Stream choices read from the app settings when a session starts. */
internal data class SessionOptions(
    val fps: Int = 60,
    val maxBitrateMbps: Int? = null,
    /** Null lets the app pick: H.265 when both sides can do it, H.264 otherwise. */
    val forcedCodec: VideoCodec? = null,
    val isSoundOn: Boolean = false,
    val copiesHostClipboard: Boolean = true,
)

internal enum class SessionEnd {
    REPLACED, DIRECTION_SWITCHED, SAME_DEVICE, NO_DISPLAY, SCREEN_RECORDING_OFF,
    UNSUPPORTED_HOST, UNREACHABLE, TOO_MANY_ATTEMPTS, REJECTED,
}

internal sealed interface SessionPhase {
    data object Connecting : SessionPhase
    data object Live : SessionPhase
    data object Reconnecting : SessionPhase

    /** The app is in the background; the session starts again when it returns. */
    data object Suspended : SessionPhase
    data class NeedsCode(val wasWrong: Boolean) : SessionPhase

    /** The host is controlling this device and will only let go if the user agrees. */
    data object ConfirmsTakeover : SessionPhase
    data class Ended(val reason: SessionEnd, val retryAfter: Int? = null, val message: String? = null) : SessionPhase

    val showsVideo: Boolean get() = this == Live
    val isWorking: Boolean get() = this == Connecting || this == Reconnecting || this == Live || this == Suspended
}

internal data class LinkStatistics(
    val packetsReceived: Long = 0,
    val bytesReceived: Long = 0,
    val framesDecoded: Long = 0,
    val roundTripMilliseconds: Int? = null,
    val codec: String? = null,
    /** Decoder name, losses, freezes and buffering, for the session log only. */
    val detail: String = "",
)
