package vn.xox.xremote.android.settings

import android.content.Context
import android.content.SharedPreferences
import vn.xox.xremote.core.VideoCodec

enum class QualityChoice { AUTOMATIC, HIGH, DATA_SAVER;

    /** Upper bitrate sent with the offer; null lets the host decide. */
    val maxBitrateMbps: Int? get() = when (this) { AUTOMATIC -> null; HIGH -> 50; DATA_SAVER -> 3 }
}

enum class CodecChoice { AUTOMATIC, H264, H265;

    /** The codec to force in the offer; null lets the session pick. */
    val forced: VideoCodec? get() = when (this) { AUTOMATIC -> null; H264 -> VideoCodec.H264; H265 -> VideoCodec.H265 }
}

enum class PointerMode { TRACKPAD, TOUCH }

/**
 * User settings, mirroring the iOS app. Values are read when a session starts, so the session code can call the
 * getters directly (`AppSettings.from(context)`). Stored in the "xremote_settings" preferences file.
 */
class AppSettings private constructor(private val prefs: SharedPreferences) {
    var fps: Int
        get() = prefs.getInt(FPS, 60).takeIf { it in FPS_CHOICES } ?: 60
        set(value) = prefs.edit().putInt(FPS, value).apply()

    var quality: QualityChoice
        get() = enumValue(QUALITY, QualityChoice.AUTOMATIC)
        set(value) = prefs.edit().putString(QUALITY, value.name).apply()

    var codec: CodecChoice
        get() = enumValue(CODEC, CodecChoice.AUTOMATIC)
        set(value) = prefs.edit().putString(CODEC, value.name).apply()

    var isSoundOn: Boolean
        get() = prefs.getBoolean(SOUND, true)
        set(value) = prefs.edit().putBoolean(SOUND, value).apply()

    var copiesClipboard: Boolean
        get() = prefs.getBoolean(COPIES_CLIPBOARD, true)
        set(value) = prefs.edit().putBoolean(COPIES_CLIPBOARD, value).apply()

    var pointerMode: PointerMode
        get() = enumValue(POINTER_MODE, PointerMode.TRACKPAD)
        set(value) = prefs.edit().putString(POINTER_MODE, value.name).apply()

    var showsMouse: Boolean
        get() = prefs.getBoolean(SHOWS_MOUSE, true)
        set(value) = prefs.edit().putBoolean(SHOWS_MOUSE, value).apply()

    var pointerSpeed: Float
        get() = prefs.getFloat(POINTER_SPEED, DEFAULT_SPEED).coerceIn(SPEED_RANGE)
        set(value) = prefs.edit().putFloat(POINTER_SPEED, value.coerceIn(SPEED_RANGE)).apply()

    /** The user has accepted that a LAN (plain HTTP) connection exposes the access code to the local network. */
    var acceptedPlainNetwork: Boolean
        get() = prefs.getBoolean(ACCEPTED_PLAIN_NETWORK, false)
        set(value) = prefs.edit().putBoolean(ACCEPTED_PLAIN_NETWORK, value).apply()

    var hasSeenGuide: Boolean
        get() = prefs.getBoolean(HAS_SEEN_GUIDE, false)
        set(value) = prefs.edit().putBoolean(HAS_SEEN_GUIDE, value).apply()

    private inline fun <reified E : Enum<E>> enumValue(key: String, default: E): E =
        prefs.getString(key, null)?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default

    companion object {
        val FPS_CHOICES: List<Int> = listOf(30, 60, 120)
        val SPEED_RANGE: ClosedFloatingPointRange<Float> = 0.6f..3f
        const val DEFAULT_SPEED: Float = 1.4f

        private const val FPS = "stream.fps"
        private const val QUALITY = "stream.quality"
        private const val CODEC = "stream.codec"
        private const val SOUND = "stream.sound"
        private const val POINTER_MODE = "pointer.mode"
        private const val POINTER_SPEED = "pointer.speed"
        private const val SHOWS_MOUSE = "pointer.virtualMouse"
        private const val COPIES_CLIPBOARD = "clipboard.fromComputer"
        private const val ACCEPTED_PLAIN_NETWORK = "direct.acceptedWarning"
        private const val HAS_SEEN_GUIDE = "guide.seen"

        fun from(context: Context): AppSettings =
            AppSettings(context.applicationContext.getSharedPreferences("xremote_settings", Context.MODE_PRIVATE))
    }
}
