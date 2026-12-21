package vn.xox.xremote.android.session

import android.content.Context
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.EglBase
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnectionFactory
import org.webrtc.VideoCodecInfo
import org.webrtc.VideoDecoder
import org.webrtc.VideoDecoderFactory
import org.webrtc.audio.JavaAudioDeviceModule

/**
 * One factory and one GL context for the whole process; WebRTC is expensive to start.
 *
 * Decoders hand their pictures over as memory, not as a GL texture: with a shared GL context the hardware decoder
 * gives up every frame that arrives while the renderer still holds the previous one. On the test phone (Unisoc,
 * 1470x918 at 60 fps) that was 40% of the frames with no packet lost; as memory it is under 2% and the picture
 * runs at the full 60 fps, at about the same CPU cost.
 */
internal object WebRtcRuntime {
    val eglBase: EglBase by lazy { EglBase.create() }
    private var factory: PeerConnectionFactory? = null

    @Synchronized
    fun factory(context: Context): PeerConnectionFactory {
        factory?.let { return it }
        val app = context.applicationContext
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(app).createInitializationOptions())
        // Receive only: the audio module plays sound and never opens the microphone, so no permission is asked.
        val created = PeerConnectionFactory.builder()
            // The default options would hide VPN networks; Tailscale is one.
            .setOptions(PeerConnectionFactory.Options().apply { networkIgnoreMask = 0 })
            .setVideoDecoderFactory(LoggingDecoderFactory(DefaultVideoDecoderFactory(null)))
            .setAudioDeviceModule(JavaAudioDeviceModule.builder(app).createAudioDeviceModule())
            .createPeerConnectionFactory()
        factory = created
        return created
    }

    /** True when this build of WebRTC lists H.265 among the video codecs it can receive. */
    fun canDecodeH265(context: Context): Boolean =
        factory(context).getRtpReceiverCapabilities(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO)
            .codecs.any { it.name.equals("H265", ignoreCase = true) }
}

/** Names the decoder WebRTC picks, which is what tells hardware from software decoding. */
private class LoggingDecoderFactory(private val inner: VideoDecoderFactory) : VideoDecoderFactory {
    override fun createDecoder(info: VideoCodecInfo): VideoDecoder? {
        val decoder = inner.createDecoder(info)
        SessionLog.mark("decoder for ${info.name}: ${decoder?.javaClass?.simpleName}")
        return decoder
    }

    override fun getSupportedCodecs(): Array<VideoCodecInfo> = inner.supportedCodecs
}
