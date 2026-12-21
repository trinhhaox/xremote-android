package vn.xox.xremote.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private class Recorder : InputTransport {
    override var isReliableOpen: Boolean = true
    override var isFastOpen: Boolean = true
    override var bufferedBytes: Long = 0
    val log = ArrayList<String>()
    val sequences = ArrayList<Long>()

    private fun describe(data: ByteArray): String {
        if (data[0].toInt() in 1..3) {
            sequences.add(ByteBuffer.wrap(data, data.size - 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFF_FFFFL)
        }
        return when (data[0].toInt()) {
            1 -> "move"
            2 -> "down"
            3 -> "up"
            4 -> "wheel"
            5 -> "+" + String(data, 4, data.size - 4) + "/" + data[1]
            6 -> "-" + String(data, 4, data.size - 4) + "/" + data[1]
            else -> "?"
        }
    }

    override fun sendReliable(data: ByteArray, isText: Boolean) {
        log.add(if (isText) "text:" + String(data, Charsets.UTF_8) else describe(data))
    }

    override fun sendFast(data: ByteArray) {
        log.add("fast " + describe(data))
    }
}

class InputSenderTest {
    private val channel = Recorder()
    private val sender = InputSender(channel)

    @Test
    fun hoverUsesFastChannelThenSettlesBeforeClick() {
        sender.move(ScreenPoint(0.1, 0.1), now = 0.0)
        sender.click(MouseButton.LEFT)
        assertEquals(listOf("fast move", "move", "down", "up"), channel.log)
        assertEquals(listOf(1L, 2L, 3L, 4L), channel.sequences)
    }

    @Test
    fun dragStaysReliable() {
        sender.press(MouseButton.LEFT)
        sender.move(ScreenPoint.CENTER, now = 0.0)
        sender.release(MouseButton.LEFT)
        assertEquals(listOf("down", "move", "up"), channel.log)
    }

    @Test
    fun lastHoverIsRepeatedThenStops() {
        sender.move(ScreenPoint.CENTER, now = 0.0)
        for (step in 1..40) sender.tick(now = step * 0.01)
        assertEquals(1 + InputSender.REPEAT_DELAYS.size, channel.log.size)
    }

    @Test
    fun congestionMergesMovesAndScrolls() {
        channel.bufferedBytes = 100
        sender.move(ScreenPoint.CENTER, now = 0.0)
        sender.move(ScreenPoint(1.0, 1.0), now = 0.0)
        sender.scroll(0.0, 5.0, now = 0.0)
        sender.scroll(0.0, 5.0, now = 0.0)
        assertTrue(channel.log.isEmpty())
        channel.bufferedBytes = 0
        sender.tick(now = 1.0)
        assertEquals(listOf("move", "wheel"), channel.log)
    }

    @Test
    fun shortcutSendsModifierFrames() {
        sender.tap("KeyC", KeyModifiers.COMMAND)
        assertEquals(listOf("+MetaLeft/8", "+KeyC/8", "-KeyC/8", "-MetaLeft/0"), channel.log)
    }

    @Test
    fun releaseAllLetsGoOfEverything() {
        sender.keyDown("ShiftLeft")
        sender.press(MouseButton.LEFT)
        channel.log.clear()
        sender.releaseAll()
        sender.releaseAll()
        assertEquals(listOf("up", "-ShiftLeft/0"), channel.log)
    }

    @Test
    fun nothingIsSentOrHeldWhileClosed() {
        channel.isReliableOpen = false
        sender.press(MouseButton.LEFT)
        sender.keyDown("KeyA")
        sender.move(ScreenPoint.CENTER, now = 0.0)
        channel.isReliableOpen = true
        sender.releaseAll()
        assertTrue(channel.log.isEmpty())
    }

    @Test
    fun textGoesOutAsJsonChunks() {
        sender.type("Ti\u1EBFng Vi\u1EC7t \uD83D\uDC4B")
        assertEquals(listOf("text:{\"type\":\"text\",\"text\":\"Ti\u1EBFng Vi\u1EC7t \uD83D\uDC4B\"}"), channel.log)
        channel.log.clear()
        sender.type("x".repeat(2500))
        assertEquals(3, channel.log.size)
    }

    @Test
    fun repeatedKeyNeedsHeldKey() {
        sender.keyDown("ArrowLeft", isRepeat = true)
        sender.keyDown("ArrowLeft")
        sender.keyDown("ArrowLeft", isRepeat = true)
        sender.keyDown("ArrowLeft")
        // A repeat before the first press and a plain press while held are dropped; the press and the real repeat go out.
        assertEquals(listOf("+ArrowLeft/0", "+ArrowLeft/0"), channel.log)
    }
}
