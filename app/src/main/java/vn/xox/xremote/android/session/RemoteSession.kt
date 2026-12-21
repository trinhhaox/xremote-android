package vn.xox.xremote.android.session

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.webrtc.AudioTrack
import org.webrtc.VideoTrack
import vn.xox.xremote.android.transfer.FileTransfers
import vn.xox.xremote.core.HostAddress
import vn.xox.xremote.core.HostClient
import vn.xox.xremote.core.HostDisplay
import vn.xox.xremote.core.HostError
import vn.xox.xremote.core.HostMessage
import vn.xox.xremote.core.HostStatus
import vn.xox.xremote.core.InputSender
import vn.xox.xremote.core.OfferAnswer
import vn.xox.xremote.core.OfferRequest
import vn.xox.xremote.core.PxSize
import vn.xox.xremote.core.ReconnectPolicy
import vn.xox.xremote.core.ScreenPoint
import vn.xox.xremote.core.SessionDescriptionTuning
import vn.xox.xremote.core.VideoCodec

/** Keeps one host on screen: connects, watches the link, and reconnects when that can help. */
internal class RemoteSession(
    context: Context,
    val address: HostAddress,
    private val options: SessionOptions,
    private val clientId: String,
    token: String?,
    private val onToken: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val client = HostClient(address, token)
    private val prefs = SessionPrefs(appContext)
    private val wifi = LowLatencyWifi(appContext)

    var phase: SessionPhase by mutableStateOf(SessionPhase.Connecting)
        private set
    var status: HostStatus? by mutableStateOf(null)
        private set
    var displayId: String? by mutableStateOf(prefs.lastDisplay(address))
        private set
    var videoTrack: VideoTrack? by mutableStateOf(null)
        private set
    var videoSize: PxSize by mutableStateOf(PxSize.ZERO)
        private set
    var cursorShape: String by mutableStateOf("default")
        private set
    var isCursorInVideo: Boolean by mutableStateOf(false)
        private set
    var statistics: LinkStatistics by mutableStateOf(LinkStatistics())
        private set
    var framesPerSecond: Int by mutableIntStateOf(0)
        private set
    var megabitsPerSecond: Double by mutableStateOf(0.0)
        private set
    var isSoundOn: Boolean by mutableStateOf(options.isSoundOn)
        private set

    var input: InputSender? = null
        private set

    /** Where the pointer was drawn last; a new connection continues from there. */
    var pointer: ScreenPoint = ScreenPoint.CENTER
        private set

    val transfers = FileTransfers(appContext, scope, client)
    private val actions = ComputerActions(scope, client, DeviceClipboard(appContext), { input }, { platform })

    val pasteFailed: Boolean get() = actions.pasteFailed
    val platform: String get() = status?.platform ?: "macos"
    val canControl: Boolean get() = status?.accessibility ?: true
    val hostName: String get() = status?.name ?: address.host

    private var link: PeerLink? = null
    private var remoteId: String? = null
    private var audioTrack: AudioTrack? = null
    private var monitor: FrameMonitor? = null
    private var policy = ReconnectPolicy()
    private var work: Job? = null
    private var watch: Job? = null
    private var grace: Job? = null
    private var undecodedH265Sessions = 0
    private var recoveriesLeft = MAX_RECOVERIES

    // Lifecycle

    fun start() {
        policy.reset()
        recoveriesLeft = MAX_RECOVERIES
        connect(SessionPhase.Connecting)
    }

    fun takeOver() = connect(SessionPhase.Connecting, takesOver = true)

    fun submit(code: String) {
        phase = SessionPhase.Connecting
        work?.cancel()
        work = scope.launch {
            try {
                onToken(client.signIn(code))
                connect(SessionPhase.Connecting)
            } catch (_: HostError.AuthRequired) {
                phase = SessionPhase.NeedsCode(wasWrong = true)
            } catch (error: Exception) {
                handle(error)
            }
        }
    }

    /** Closes the session; the returned job ends when the host has been told. */
    fun stop(): Job {
        work?.cancel()
        wifi.release()
        return tearDown()
    }

    fun suspend(): Job? = when (phase) {
        SessionPhase.Connecting, SessionPhase.Live, SessionPhase.Reconnecting -> stop().also { phase = SessionPhase.Suspended }
        else -> null
    }

    fun resume() {
        if (phase == SessionPhase.Suspended) start()
    }

    /** Ends the session for good, together with everything that belongs to it. */
    fun release() {
        stop()
        transfers.cancel()
        scope.cancel()
    }

    private fun connect(newPhase: SessionPhase, takesOver: Boolean = false, delaySeconds: Double = 0.0) {
        work?.cancel()
        val closing = tearDown()
        wifi.acquire()
        phase = newPhase
        work = scope.launch {
            try {
                closing.join()
                if (delaySeconds > 0) delay((delaySeconds * 1000).toLong())
                open(takesOver)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                handle(error)
            }
        }
    }

    private suspend fun open(takesOver: Boolean) {
        SessionLog.begin("connect ${address.host}")
        // Both answer in one round trip each; asking together saves a whole trip over a slow link.
        val latest = coroutineScope {
            val identity = async { client.device() } // Fails unless the address belongs to a Xremote host.
            // Held back as a result so that, for an address that is no Xremote host, the identity error wins.
            val current = async { runCatching { client.status() } }
            identity.await()
            current.await().getOrThrow()
        }
        SessionLog.mark("device and status ok, h265 host=${latest.supportsH265}")
        status = latest
        if (latest.sameDevice == true) return finish(SessionEnd.SAME_DEVICE)
        if (latest.screenRecording == false) return finish(SessionEnd.SCREEN_RECORDING_OFF)
        val display = latest.preferredDisplay(displayId) ?: return finish(SessionEnd.NO_DISPLAY)
        displayId = display.id
        prefs.setLastDisplay(address, display.id)

        val peer = PeerLink(appContext, isSoundOn, ::receive)
        link = peer
        input = InputSender(peer, pointer)
        val sdp = peer.makeOffer()
        currentCoroutineContext().ensureActive()
        val request = offer(sdp, display, latest, takesOver)
        SessionLog.mark("POST /api/offer sent, codec=${request.codec ?: request.preferredCodec ?: "auto"}")
        val answer = openOnHost(request)
        SessionLog.mark("answer received")
        remoteId = answer.sessionID
        peer.accept(answer.sdp)
        currentCoroutineContext().ensureActive()
        startWatching()
    }

    private fun offer(sdp: String, display: HostDisplay, latest: HostStatus, takesOver: Boolean): OfferRequest {
        val usesH265 = options.forcedCodec == null && latest.supportsH265 &&
            WebRtcRuntime.canDecodeH265(appContext) && undecodedH265Sessions < 2
        val preferred = if (usesH265) VideoCodec.H265 else null
        val limit = display.pixelWidth?.let { width ->
            display.pixelHeight?.let { height ->
                DecoderLimit.fit(options.forcedCodec ?: preferred ?: VideoCodec.H264, PxSize(width.toDouble(), height.toDouble()), options.fps)
            }
        }
        SessionLog.mark("display ${display.pixelWidth}x${display.pixelHeight}, decoder limit ${limit?.let { "${it.width.toInt()}x${it.height.toInt()}" } ?: "none"}")
        return OfferRequest(
            sdp = sdp,
            displayID = display.id,
            fps = options.fps,
            audio = isSoundOn,
            clientId = clientId,
            maxBitrateMbps = options.maxBitrateMbps,
            codec = options.forcedCodec,
            preferredCodec = preferred,
            maxWidth = limit?.width?.toInt(),
            maxHeight = limit?.height?.toInt(),
            hevcLevel = if (options.forcedCodec == VideoCodec.H265 || preferred != null) SessionDescriptionTuning.MINIMUM_H265_LEVEL else null,
            switchDirection = if (takesOver) true else null,
        )
    }

    /** Not cancelled with the session: if the host did create one, it has to be closed again. */
    private suspend fun openOnHost(offer: OfferRequest): OfferAnswer {
        val request = CleanupScope.async { client.open(offer) }
        try {
            return request.await()
        } catch (error: CancellationException) {
            CleanupScope.launch { runCatching { client.close(request.await().sessionID) } }
            throw error
        }
    }

    private fun tearDown(): Job {
        input?.releaseAll()
        pointer = input?.position ?: pointer
        watch?.cancel()
        grace?.cancel()
        actions.reset()
        monitor?.let { videoTrack?.runCatching { removeSink(it) } }
        monitor = null
        videoTrack = null
        audioTrack = null
        input = null
        val oldLink = link
        val oldId = remoteId
        link = null
        remoteId = null
        return CleanupScope.launch {
            // Lets the final key and button releases leave before the connection closes.
            if (oldLink != null) delay(40)
            if (oldId != null) runCatching { client.close(oldId) }
            oldLink?.close()
        }
    }

    private fun finish(reason: SessionEnd, retryAfter: Int? = null, message: String? = null) {
        wifi.release()
        tearDown()
        phase = SessionPhase.Ended(reason, retryAfter, message)
    }

    // Failures

    private fun handle(error: Exception) {
        if (error is CancellationException) return
        when {
            error is HostError.AuthRequired -> {
                tearDown()
                phase = SessionPhase.NeedsCode(wasWrong = false)
            }
            error is HostError.ReverseControl -> {
                tearDown()
                phase = SessionPhase.ConfirmsTakeover
            }
            error is HostError.UnsupportedHost -> finish(SessionEnd.UNSUPPORTED_HOST)
            error is HostError.TooManyAttempts -> finish(SessionEnd.TOO_MANY_ATTEMPTS, retryAfter = error.retryAfter)
            error is HostError.Rejected && error.status < 500 -> finish(SessionEnd.REJECTED, message = error.reason)
            error is HostError.NotFound && recoveriesLeft > 0 -> {
                recoveriesLeft -= 1
                retry()
            }
            error is HostError.NotFound -> finish(SessionEnd.REJECTED)
            error is HostError.Busy -> retry(atLeast = (error.retryAfter ?: 5).toDouble())
            else -> retry()
        }
    }

    private fun retry(atLeast: Double = 0.0) {
        // A computer that never answered is probably off; one that just dropped out deserves more patience.
        if (phase == SessionPhase.Connecting && policy.attempt >= 3) return finish(SessionEnd.UNREACHABLE)
        val delaySeconds = policy.nextDelay() ?: return finish(SessionEnd.UNREACHABLE)
        connect(if (phase == SessionPhase.Connecting) SessionPhase.Connecting else SessionPhase.Reconnecting, delaySeconds = maxOf(delaySeconds, atLeast))
    }

    /** Asks for a picture when none arrives, then starts over; also measures the stream once a second. */
    private fun startWatching() {
        watch?.cancel()
        watch = scope.launch {
            var liveSeconds = 0
            var waiting = 0
            while (true) {
                delay(1_000)
                val peer = link ?: return@launch
                val latest = peer.statistics()
                if (phase != SessionPhase.Live || liveSeconds < 3 || liveSeconds % 5 == 0) {
                    SessionLog.mark("stats codec=${latest.codec} packets=${latest.packetsReceived} bytes=${latest.bytesReceived} decoded=${latest.framesDecoded} rtt=${latest.roundTripMilliseconds} ${latest.detail}")
                }
                framesPerSecond = maxOf(0, (latest.framesDecoded - statistics.framesDecoded).toInt())
                megabitsPerSecond = maxOf(0L, latest.bytesReceived - statistics.bytesReceived) * 8 / 1_000_000.0
                statistics = latest
                if (phase == SessionPhase.Live) {
                    liveSeconds += 1
                    if (liveSeconds == STABLE_SECONDS) {
                        policy.reset()
                        recoveriesLeft = MAX_RECOVERIES
                    }
                } else {
                    waiting += 1
                    if (waiting == 2) {
                        SessionLog.mark("request-keyframe (packets=${latest.packetsReceived} decoded=${latest.framesDecoded})")
                        peer.sendCommand("request-keyframe")
                    }
                    if (waiting >= GIVE_UP_SECONDS || (waiting >= RETRY_SECONDS && peer.isReliableOpen)) {
                        return@launch recoverMissingPicture(latest)
                    }
                }
            }
        }
    }

    private fun recoverMissingPicture(latest: LinkStatistics) {
        if (latest.codec.equals("H265", ignoreCase = true) && latest.packetsReceived > 0 && latest.framesDecoded == 0L) {
            undecodedH265Sessions += 1
        }
        if (recoveriesLeft <= 0) return finish(SessionEnd.UNREACHABLE)
        recoveriesLeft -= 1
        retry()
    }

    // Events

    private fun receive(event: PeerEvent) {
        when (event) {
            PeerEvent.Connected -> grace?.cancel()
            PeerEvent.Interrupted -> {
                grace?.cancel()
                grace = scope.launch {
                    delay((ReconnectPolicy.DISCONNECTED_GRACE_SECONDS * 1000).toLong())
                    reconnect()
                }
            }
            PeerEvent.Failed -> reconnect()
            PeerEvent.InputReady -> if (phase == SessionPhase.Live) {
                SessionLog.mark("video-ready sent (input ready)")
                link?.sendCommand("video-ready")
            }
            is PeerEvent.Message -> HostMessage.parse(event.data)?.let(::receive)
            is PeerEvent.Video -> attach(event.track)
            is PeerEvent.Audio -> {
                event.track.setEnabled(isSoundOn)
                audioTrack = event.track
            }
        }
    }

    private fun reconnect() {
        if (!phase.isWorking || phase == SessionPhase.Suspended) return
        phase = SessionPhase.Reconnecting
        retry()
    }

    private fun attach(track: VideoTrack) {
        SessionLog.mark("video track attached")
        statistics = LinkStatistics()
        val newMonitor = FrameMonitor(
            onFirstFrame = {
                if (videoTrack === track) {
                    SessionLog.mark("first frame rendered; video-ready sent")
                    phase = SessionPhase.Live
                    link?.sendCommand("video-ready")
                }
            },
            onSize = {
                SessionLog.mark("video size ${it.width.toInt()}x${it.height.toInt()}")
                videoSize = it
            },
        )
        monitor = newMonitor
        videoTrack = track
        track.addSink(newMonitor)
    }

    private fun receive(message: HostMessage) {
        when (message) {
            HostMessage.SessionReplaced -> finish(SessionEnd.REPLACED)
            HostMessage.DirectionSwitched -> finish(SessionEnd.DIRECTION_SWITCHED)
            is HostMessage.CursorShape -> cursorShape = message.name
            is HostMessage.CursorEmbedded -> isCursorInVideo = message.embedded
            HostMessage.DisplayConfigurationChanged -> reloadDisplays()
            is HostMessage.ClipboardText -> if (options.copiesHostClipboard) actions.receiveFromComputer(message.text)
            is HostMessage.ClipboardFiles -> transfers.offer(message.files)
        }
    }

    private fun reloadDisplays() {
        scope.launch {
            val latest = try {
                client.status()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                return@launch
            }
            status = latest
            if (latest.displays.none { it.id == displayId }) latest.preferredDisplay(null)?.let(::show)
        }
    }

    // User actions

    fun show(display: HostDisplay) {
        val id = remoteId ?: return
        if (display.id == displayId) return
        input?.releaseAll()
        val previous = displayId
        displayId = display.id
        scope.launch {
            try {
                client.changeDisplay(id, display.id)
                prefs.setLastDisplay(address, display.id)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                if (remoteId == id) displayId = previous
            }
        }
    }

    fun toggleSound() {
        isSoundOn = !isSoundOn
        val track = audioTrack
        when {
            track != null -> track.setEnabled(isSoundOn)
            isSoundOn && phase == SessionPhase.Live -> connect(SessionPhase.Reconnecting) // Sound has to be negotiated again.
        }
    }

    fun pasteToComputer() = actions.pasteToComputer()

    fun type(text: String) = actions.type(text)

    private companion object {
        const val MAX_RECOVERIES = 2
        const val STABLE_SECONDS = 10
        const val RETRY_SECONDS = 5
        const val GIVE_UP_SECONDS = 15
    }
}

/** Outlives a closed screen: the host must still be told the session ended. */
internal object CleanupScope : CoroutineScope by CoroutineScope(SupervisorJob() + Dispatchers.IO)
