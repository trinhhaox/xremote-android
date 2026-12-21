package vn.xox.xremote.core

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** The two data channels, as seen by [InputSender]. */
public interface InputTransport {
    public val isReliableOpen: Boolean
    public val isFastOpen: Boolean

    /** Bytes still waiting in either channel. */
    public val bufferedBytes: Long

    /** [isText] marks a UTF-8 JSON message that must go out as a text data-channel message, not binary. */
    public fun sendReliable(data: ByteArray, isText: Boolean)

    public fun sendFast(data: ByteArray)
}

@kotlinx.serialization.Serializable
private data class TextMessage(val type: String, val text: String)

/**
 * Orders, merges and repeats input so the host always ends up with the right pointer position and no stuck key.
 * Not thread-safe: call every method from one thread (the UI thread), including [tick].
 */
public class InputSender(private val transport: InputTransport, position: ScreenPoint = ScreenPoint.CENTER) {
    private val sequence = SequenceCounter()
    private val heldButtons = LinkedHashSet<MouseButton>()
    private val heldKeys = ArrayList<String>()
    private var waitingMove: ScreenPoint? = null
    private var waitingWheel: Pair<Double, Double>? = null
    private var unconfirmedHover: ScreenPoint? = null
    private var repeatsDue: List<Double> = emptyList()

    public var position: ScreenPoint = position
        private set

    public val modifiers: KeyModifiers
        get() = heldKeys.fold(KeyModifiers.NONE) { acc, code -> acc + KeyCode.modifier(code) }

    // Pointer

    /** [now] is any monotonic clock in seconds, the same one passed to [tick]. */
    public fun move(to: ScreenPoint, now: Double) {
        position = to.clamped
        waitingMove = position
        repeatsDue = emptyList()
        tick(now)
    }

    public fun press(button: MouseButton) {
        if (!isReady || !heldButtons.add(button)) return
        sendButton(button, isDown = true)
    }

    public fun release(button: MouseButton) {
        if (!heldButtons.remove(button)) return
        sendButton(button, isDown = false)
    }

    public fun click(button: MouseButton) {
        press(button)
        release(button)
    }

    public fun scroll(deltaX: Double, deltaY: Double, now: Double) {
        if (!deltaX.isFinite() || !deltaY.isFinite()) return
        val waiting = waitingWheel ?: (0.0 to 0.0)
        waitingWheel = (waiting.first + deltaX) to (waiting.second + deltaY)
        tick(now)
    }

    /** Call once per screen refresh: sends what was waiting for the network, and the repeats that are due. */
    public fun tick(now: Double) {
        if (!isReady || transport.bufferedBytes != 0L) return
        val point = waitingMove
        when {
            waitingWheel != null -> settle()
            point != null -> {
                waitingMove = null
                sendMove(point)
                if (heldButtons.isEmpty()) repeatsDue = REPEAT_DELAYS.map { now + it }
            }
            repeatsDue.isNotEmpty() && repeatsDue.first() <= now -> {
                repeatsDue = repeatsDue.filter { it > now }
                unconfirmedHover?.let(::sendMove)
            }
        }
    }

    // Keyboard

    public fun keyDown(code: String, isRepeat: Boolean = false) {
        if (!isReady) return
        val isHeld = heldKeys.contains(code)
        if (isHeld != isRepeat) return
        if (!isHeld) heldKeys.add(code)
        sendReliably(InputFrame.key(code, isDown = true, modifiers = modifiers, isRepeat = isRepeat))
    }

    public fun keyUp(code: String) {
        val index = heldKeys.indexOf(code)
        if (index < 0) return
        heldKeys.removeAt(index)
        sendReliably(InputFrame.key(code, isDown = false, modifiers = modifiers))
    }

    /** Presses and releases [code] with real modifier key frames around it, which Windows hosts need. */
    public fun tap(code: String, extra: KeyModifiers = KeyModifiers.NONE) {
        holding(extra) {
            keyDown(code)
            keyUp(code)
        }
    }

    public fun holding(extra: KeyModifiers, action: () -> Unit) {
        val added = KeyCode.codes(extra - modifiers)
        added.forEach { keyDown(it) }
        action()
        added.asReversed().forEach(::keyUp)
    }

    /** Sends finished text. Never pass text an input method is still composing. */
    public fun type(text: String) {
        for (chunk in TextChunks.split(text)) {
            val body = Json.encodeToString(TextMessage("text", chunk)).toByteArray(Charsets.UTF_8)
            sendReliably(body, isText = true)
        }
    }

    /** Lets go of everything; call before leaving the screen, going to the background or closing the session. */
    public fun releaseAll() {
        heldButtons.toList().forEach(::release)
        heldKeys.toList().asReversed().forEach(::keyUp)
        waitingMove = null
        waitingWheel = null
        repeatsDue = emptyList()
    }

    // Sending

    private val isReady: Boolean get() = transport.isReliableOpen

    private fun sendMove(point: ScreenPoint) {
        val frame = InputFrame.move(point, modifiers, sequence.next())
        if (heldButtons.isEmpty() && transport.isFastOpen) {
            transport.sendFast(frame)
            unconfirmedHover = point
        } else {
            transport.sendReliable(frame, isText = false)
            unconfirmedHover = null
        }
    }

    private fun sendButton(button: MouseButton, isDown: Boolean) {
        settle()
        transport.sendReliable(InputFrame.button(button, isDown, position, modifiers, sequence.next()), isText = false)
        repeatsDue = emptyList()
        unconfirmedHover = null
    }

    private fun sendReliably(data: ByteArray?, isText: Boolean = false) {
        if (data == null) return
        settle()
        transport.sendReliable(data, isText)
    }

    /** Puts the latest pointer position, then any waiting scroll, on the reliable channel ahead of the next event. */
    private fun settle() {
        (waitingMove ?: unconfirmedHover)?.let {
            transport.sendReliable(InputFrame.move(it, modifiers, sequence.next()), isText = false)
        }
        waitingMove = null
        unconfirmedHover = null
        repeatsDue = emptyList()
        val wheel = waitingWheel
        if (wheel != null) {
            waitingWheel = null
            InputFrame.wheel(wheel.first, wheel.second, position, modifiers)?.let { transport.sendReliable(it, isText = false) }
        }
    }

    public companion object {
        /** Hover moves travel on a channel that may drop packets, so the last position is repeated after these delays. */
        public val REPEAT_DELAYS: List<Double> = listOf(0.01, 0.025, 0.05, 0.1, 0.19)
    }
}
