package vn.xox.xremote.android.session

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import vn.xox.xremote.core.PxSize
import vn.xox.xremote.core.VideoCodec
import kotlin.math.roundToInt

/**
 * The largest picture the phone's hardware decoder keeps up with. A Retina Mac streams about 2940x1836, which
 * many phone decoders only manage at 45 frames a second: the surplus queues up as delay and then as dropped frames.
 */
internal object DecoderLimit {
    private val steps = doubleArrayOf(1.0, 0.875, 0.75, 0.625, 0.5, 0.375)

    /** Share of the reported speed that is relied on; decoders do not reach their datasheet numbers while the GPU is busy. */
    private const val HEADROOM = 1.25

    /** Null when the whole display can be decoded (or nothing is known); otherwise the size to ask the host for. */
    fun fit(codec: VideoCodec, display: PxSize, fps: Int): PxSize? {
        if (display.width < 1 || display.height < 1) return null
        val capabilities = hardwareDecoder(mime(codec))?.getCapabilitiesForType(mime(codec))?.videoCapabilities ?: return null
        val rate = fps * HEADROOM
        for (step in steps) {
            val width = even(display.width * step)
            val height = even(display.height * step)
            if (width !in capabilities.supportedWidths || height !in capabilities.supportedHeights) continue
            if (capabilities.areSizeAndRateSupported(width, height, rate)) {
                return if (step == 1.0) null else PxSize(width.toDouble(), height.toDouble())
            }
        }
        return null
    }

    fun mime(codec: VideoCodec): String = if (codec == VideoCodec.H265) "video/hevc" else "video/avc"

    private fun hardwareDecoder(mime: String): MediaCodecInfo? = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull { info ->
        !info.isEncoder && info.supportedTypes.any { it.equals(mime, ignoreCase = true) } && isHardware(info)
    }

    private fun isHardware(info: MediaCodecInfo): Boolean =
        if (Build.VERSION.SDK_INT >= 29) info.isHardwareAccelerated && !info.isSoftwareOnly else !info.name.startsWith("OMX.google.") && !info.name.startsWith("c2.android.")

    private fun even(value: Double): Int = (value.roundToInt() / 2) * 2
}
