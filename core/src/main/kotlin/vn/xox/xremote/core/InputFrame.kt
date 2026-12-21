package vn.xox.xremote.core

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.floor

/** Keyboard modifier bit set carried in every input frame (section 8). */
@JvmInline
public value class KeyModifiers(public val bits: Int) {
    public operator fun plus(other: KeyModifiers): KeyModifiers = KeyModifiers(bits or other.bits)

    public operator fun minus(other: KeyModifiers): KeyModifiers = KeyModifiers(bits and other.bits.inv())

    public operator fun contains(other: KeyModifiers): Boolean = other.bits != 0 && bits and other.bits == other.bits

    public val isEmpty: Boolean get() = bits == 0

    public companion object {
        public val NONE: KeyModifiers = KeyModifiers(0)
        public val SHIFT: KeyModifiers = KeyModifiers(1)
        public val CONTROL: KeyModifiers = KeyModifiers(2)
        public val OPTION: KeyModifiers = KeyModifiers(4)
        public val COMMAND: KeyModifiers = KeyModifiers(8)
        public val CAPS_LOCK: KeyModifiers = KeyModifiers(16)
    }
}

public enum class MouseButton(public val code: Int) { LEFT(0), MIDDLE(1), RIGHT(2), BACK(3), FORWARD(4) }

/** A position within the captured display, 0..1 on both axes, origin at the top left. */
public data class ScreenPoint(val x: Double, val y: Double) {
    public val clamped: ScreenPoint get() = ScreenPoint(x.coerceIn(0.0, 1.0), y.coerceIn(0.0, 1.0))

    public companion object {
        public val CENTER: ScreenPoint = ScreenPoint(0.5, 0.5)
    }
}

/** Binary input frames, section 8 of the protocol document. All numbers are little-endian. */
public object InputFrame {
    private const val MOVE: Int = 0x01
    private const val DOWN: Int = 0x02
    private const val UP: Int = 0x03
    private const val WHEEL: Int = 0x04
    private const val KEY_DOWN: Int = 0x05
    private const val KEY_UP: Int = 0x06

    /** [sequence] is an unsigned 32-bit value held in a Long (see [SequenceCounter]). */
    public fun move(to: ScreenPoint, modifiers: KeyModifiers, sequence: Long): ByteArray =
        buffer(10).put(MOVE.toByte()).put(modifiers.bits.toByte()).putPoint(to).putSequence(sequence).array()

    public fun button(
        button: MouseButton,
        isDown: Boolean,
        at: ScreenPoint,
        modifiers: KeyModifiers,
        sequence: Long,
    ): ByteArray =
        buffer(11)
            .put((if (isDown) DOWN else UP).toByte())
            .put(modifiers.bits.toByte())
            .put(button.code.toByte())
            .putPoint(at)
            .putSequence(sequence)
            .array()

    /** Positive values scroll right and down. Returns null when a delta is not finite. */
    public fun wheel(
        deltaX: Double,
        deltaY: Double,
        at: ScreenPoint?,
        modifiers: KeyModifiers,
        isPixel: Boolean = true,
    ): ByteArray? {
        val x = deltaX.toFloat()
        val y = deltaY.toFloat()
        if (!x.isFinite() || !y.isFinite()) return null
        val flags = (if (isPixel) 1 else 0) or (if (at == null) 0 else 2)
        return buffer(15)
            .put(WHEEL.toByte())
            .put(modifiers.bits.toByte())
            .put(flags.toByte())
            .putPoint(at ?: ScreenPoint(0.0, 0.0))
            .putInt(x.toRawBits())
            .putInt(y.toRawBits())
            .array()
    }

    /** [code] is a W3C `KeyboardEvent.code` name. Returns null when its length cannot be encoded. */
    public fun key(code: String, isDown: Boolean, modifiers: KeyModifiers, isRepeat: Boolean = false): ByteArray? {
        val name = code.toByteArray(Charsets.UTF_8)
        if (name.isEmpty() || name.size > 255) return null
        return buffer(4 + name.size)
            .put((if (isDown) KEY_DOWN else KEY_UP).toByte())
            .put(modifiers.bits.toByte())
            .put((if (isRepeat) 1 else 0).toByte())
            .put(name.size.toByte())
            .put(name)
            .array()
    }

    /** True when [frame] has the exact length and content the host accepts; the host silently drops anything else. */
    public fun isWellFormed(frame: ByteArray): Boolean {
        if (frame.isEmpty()) return false
        return when (frame[0].toInt()) {
            MOVE -> frame.size == 10
            DOWN, UP -> frame.size == 11
            WHEEL -> frame.size == 15 && wheelIsFinite(frame)
            KEY_DOWN, KEY_UP -> frame.size >= 5 && (frame[3].toInt() and 0xFF).let { it > 0 && frame.size == 4 + it }
            else -> false
        }
    }

    private fun wheelIsFinite(frame: ByteArray): Boolean {
        val bytes = ByteBuffer.wrap(frame).order(ByteOrder.LITTLE_ENDIAN)
        return Float.fromBits(bytes.getInt(7)).isFinite() && Float.fromBits(bytes.getInt(11)).isFinite()
    }

    private fun buffer(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private fun ByteBuffer.putPoint(point: ScreenPoint): ByteBuffer {
        val p = point.clamped
        return putShort(toU16(p.x).toShort()).putShort(toU16(p.y).toShort())
    }

    /** Rounds half up, which equals away from zero for the non-negative values used here. */
    private fun toU16(value: Double): Int = floor(value * 65535.0 + 0.5).toInt()

    private fun ByteBuffer.putSequence(sequence: Long): ByteBuffer = putInt(sequence.toInt())
}

/** One counter shared by move and button frames: starts at 1, and wraps to 1 because 0 means "unsequenced". */
public class SequenceCounter(last: Long = 0) {
    public var last: Long = last
        private set

    public fun next(): Long {
        last = if (last == MAX) 1 else last + 1
        return last
    }

    private companion object {
        const val MAX: Long = 0xFFFF_FFFFL
    }
}
