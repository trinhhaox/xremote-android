package vn.xox.xremote.android.session

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.RTCStats
import org.webrtc.RTCStatsReport
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.VideoTrack
import vn.xox.xremote.core.InputTransport
import vn.xox.xremote.core.SessionDescriptionTuning

internal sealed interface PeerEvent {
    data object Connected : PeerEvent
    data object Interrupted : PeerEvent
    data object Failed : PeerEvent
    data object InputReady : PeerEvent
    class Message(val data: ByteArray) : PeerEvent
    class Video(val track: VideoTrack) : PeerEvent
    class Audio(val track: AudioTrack) : PeerEvent
}

private abstract class SdpResult : SdpObserver {
    override fun onCreateSuccess(description: SessionDescription) {}
    override fun onCreateFailure(error: String?) {}
    override fun onSetSuccess() {}
    override fun onSetFailure(error: String?) {}
}

/** One WebRTC connection: receives video and sound, and carries input on two data channels. */
internal class PeerLink(
    context: Context,
    wantsAudio: Boolean,
    private val onEvent: (PeerEvent) -> Unit,
) : InputTransport {
    private val main = Handler(Looper.getMainLooper())
    private val gathered = CompletableDeferred<Unit>()

    @Volatile
    private var isClosed = false

    private val connection: PeerConnection
    private val reliable: DataChannel
    private val fast: DataChannel

    private val observer = object : PeerConnection.Observer {
        override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
            SessionLog.mark("peer connection $newState")
            when (newState) {
                PeerConnection.PeerConnectionState.CONNECTED -> report(PeerEvent.Connected)
                PeerConnection.PeerConnectionState.DISCONNECTED -> report(PeerEvent.Interrupted)
                PeerConnection.PeerConnectionState.FAILED, PeerConnection.PeerConnectionState.CLOSED -> report(PeerEvent.Failed)
                else -> Unit
            }
        }

        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {
            SessionLog.mark("ice gathering $state")
            if (state == PeerConnection.IceGatheringState.COMPLETE) gathered.complete(Unit)
        }

        override fun onTrack(transceiver: RtpTransceiver) {
            when (val track = transceiver.receiver.track()) {
                is VideoTrack -> report(PeerEvent.Video(track))
                is AudioTrack -> report(PeerEvent.Audio(track))
                else -> Unit
            }
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) = SessionLog.mark("ice connection $state")
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceCandidate(candidate: IceCandidate) = SessionLog.mark("local candidate ${candidate.sdp.substringAfter("candidate:").split(' ').drop(4).take(2).joinToString(":")}")
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
        override fun onAddStream(stream: MediaStream) = Unit
        override fun onRemoveStream(stream: MediaStream) = Unit
        override fun onDataChannel(channel: DataChannel) = Unit
        override fun onRenegotiationNeeded() = Unit
    }

    private val channelObserver = object : DataChannel.Observer {
        override fun onBufferedAmountChange(previousAmount: Long) = Unit

        override fun onStateChange() {
            SessionLog.mark("input channel ${reliable.state()}")
            if (reliable.state() == DataChannel.State.OPEN) report(PeerEvent.InputReady)
        }

        override fun onMessage(buffer: DataChannel.Buffer) {
            val bytes = ByteArray(buffer.data.remaining())
            buffer.data.get(bytes)
            report(PeerEvent.Message(bytes))
        }
    }

    init {
        val factory = WebRtcRuntime.factory(context)
        val configuration = PeerConnection.RTCConfiguration(emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
            rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
            tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.DISABLED
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_ONCE
        }
        connection = checkNotNull(factory.createPeerConnection(configuration, observer)) { "No peer connection" }
        reliable = checkNotNull(connection.createDataChannel("input", DataChannel.Init())) { "No input channel" }
        fast = checkNotNull(
            connection.createDataChannel("mouse", DataChannel.Init().apply { ordered = false; maxRetransmits = 0 }),
        ) { "No mouse channel" }
        reliable.registerObserver(channelObserver)
        val receiveOnly = RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY)
        checkNotNull(connection.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO, receiveOnly)) { "No video" }
        if (wantsAudio) connection.addTransceiver(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO, receiveOnly)
    }

    // Negotiation

    /** A complete offer: the host has no endpoint for later ICE candidates. */
    suspend fun makeOffer(): String {
        val plain = suspendCancellableCoroutine { continuation ->
            connection.createOffer(
                object : SdpResult() {
                    override fun onCreateSuccess(description: SessionDescription) = continuation.resume(description)
                    override fun onCreateFailure(error: String?) =
                        continuation.resumeWithException(IllegalStateException(error ?: "createOffer"))
                },
                MediaConstraints(),
            )
        }
        val tuned = SessionDescription(SessionDescription.Type.OFFER, SessionDescriptionTuning.tuned(plain.description))
        SessionLog.mark("offer created")
        setDescription { connection.setLocalDescription(it, tuned) }
        var reason = "already complete"
        if (connection.iceGatheringState() != PeerConnection.IceGatheringState.COMPLETE) {
            reason = if (withTimeoutOrNull(GATHER_LIMIT_MILLIS) { gathered.await() } != null) "complete" else "timeout"
        }
        val offer = connection.localDescription?.description ?: throw IllegalStateException("No local description")
        SessionLog.mark("gathering done ($reason), ${offer.lines().count { it.startsWith("a=candidate:") }} candidates")
        return offer
    }

    suspend fun accept(answer: String) {
        val description = SessionDescription(SessionDescription.Type.ANSWER, answer)
        setDescription { connection.setRemoteDescription(it, description) }
        SessionLog.mark("remote description set")
    }

    private suspend fun setDescription(apply: (SdpObserver) -> Unit) = suspendCancellableCoroutine { continuation ->
        apply(
            object : SdpResult() {
                override fun onSetSuccess() = continuation.resume(Unit)
                override fun onSetFailure(error: String?) =
                    continuation.resumeWithException(IllegalStateException(error ?: "setDescription"))
            },
        )
    }

    fun close() {
        if (isClosed) return
        isClosed = true
        gathered.complete(Unit)
        reliable.unregisterObserver()
        connection.close()
        // Freeing the native objects can block for a moment, so it stays off the main thread.
        Thread {
            reliable.dispose()
            fast.dispose()
            connection.dispose()
        }.start()
    }

    // InputTransport

    override val isReliableOpen: Boolean get() = !isClosed && reliable.state() == DataChannel.State.OPEN
    override val isFastOpen: Boolean get() = !isClosed && fast.state() == DataChannel.State.OPEN
    override val bufferedBytes: Long get() = if (isClosed) 0 else reliable.bufferedAmount() + fast.bufferedAmount()

    override fun sendReliable(data: ByteArray, isText: Boolean) {
        if (isReliableOpen) reliable.send(DataChannel.Buffer(ByteBuffer.wrap(data), !isText))
    }

    override fun sendFast(data: ByteArray) {
        if (isFastOpen) fast.send(DataChannel.Buffer(ByteBuffer.wrap(data), true))
    }

    /** Plain-text commands such as `video-ready`. */
    fun sendCommand(name: String) = sendReliable(name.toByteArray(Charsets.UTF_8), isText = true)

    // Statistics

    suspend fun statistics(): LinkStatistics {
        if (isClosed) return LinkStatistics()
        return suspendCancellableCoroutine { continuation ->
            connection.getStats { report -> continuation.resume(summary(report)) }
        }
    }

    private fun summary(report: RTCStatsReport): LinkStatistics {
        var result = LinkStatistics()
        for (item in report.statsMap.values) {
            if (item.type == "inbound-rtp" && item.members["kind"] == "video") {
                val codec = (item.members["codecId"] as? String)?.let { report.statsMap[it] }
                result = result.copy(
                    packetsReceived = item.number("packetsReceived")?.toLong() ?: 0,
                    bytesReceived = item.number("bytesReceived")?.toLong() ?: 0,
                    framesDecoded = item.number("framesDecoded")?.toLong() ?: 0,
                    codec = (codec?.members?.get("mimeType") as? String)?.substringAfter('/'),
                    detail = decodeDetail(item),
                )
            } else if (item.type == "candidate-pair" && item.members["nominated"] == true) {
                result = result.copy(roundTripMilliseconds = item.number("currentRoundTripTime")?.let { (it * 1000).toInt() })
            }
        }
        return result
    }

    private fun decodeDetail(item: RTCStats): String {
        val decoded = item.number("framesDecoded") ?: 0.0
        val decodeMs = if (decoded > 0) (item.number("totalDecodeTime") ?: 0.0) / decoded * 1000 else 0.0
        val emitted = item.number("jitterBufferEmittedCount") ?: 0.0
        val bufferMs = if (emitted > 0) (item.number("jitterBufferDelay") ?: 0.0) / emitted * 1000 else 0.0
        return "impl=${item.members["decoderImplementation"]} hw=${item.members["powerEfficientDecoder"]} " +
            "received=${item.number("framesReceived")?.toInt()} keys=${item.number("keyFramesDecoded")?.toInt()} dropped=${item.number("framesDropped")?.toInt()} lost=${item.number("packetsLost")?.toInt()} " +
            "freezes=${item.number("freezeCount")?.toInt()} decodeMs=${"%.1f".format(decodeMs)} bufferMs=${"%.0f".format(bufferMs)} " +
            "plis=${item.number("pliCount")?.toInt()} nacks=${item.number("nackCount")?.toInt()} fps=${item.number("framesPerSecond")}"
    }

    private fun RTCStats.number(key: String): Double? = (members[key] as? Number)?.toDouble()

    // Events come on WebRTC's own threads; the main thread keeps them in order.
    private fun report(event: PeerEvent) {
        main.post { if (!isClosed) onEvent(event) }
    }

    private companion object {
        const val GATHER_LIMIT_MILLIS = 2_000L
    }
}
