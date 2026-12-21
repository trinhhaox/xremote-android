package vn.xox.xremote.core

/** Bounded, growing delays between attempts (seconds). */
public class ReconnectPolicy {
    public var attempt: Int = 0
        private set

    /** Delay in seconds before the next attempt, or null when it is time to stop and tell the user. */
    public fun nextDelay(): Double? {
        if (attempt >= DELAYS.size) return null
        return DELAYS[attempt++]
    }

    public fun reset() {
        attempt = 0
    }

    public companion object {
        public val DELAYS: List<Double> = listOf(0.3, 1.0, 2.0, 4.0, 6.0, 8.0, 8.0, 8.0)

        /** Section 10: wait this long in `disconnected` before reconnecting; `failed` reconnects at once. */
        public const val DISCONNECTED_GRACE_SECONDS: Double = 1.5

        /** Section 10: no picture this long after connecting, ask for a keyframe. */
        public const val KEYFRAME_REQUEST_SECONDS: Double = 1.5

        /** Section 10: still no picture this long after the keyframe request, open a new session (at most twice). */
        public const val NO_PICTURE_RETRY_SECONDS: Double = 2.5

        public const val MAX_NO_PICTURE_RETRIES: Int = 2
    }
}
