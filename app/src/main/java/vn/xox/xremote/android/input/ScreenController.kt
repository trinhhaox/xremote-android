package vn.xox.xremote.android.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import vn.xox.xremote.android.session.RemoteSession
import vn.xox.xremote.core.GesturePolicy
import vn.xox.xremote.core.InputSender
import vn.xox.xremote.core.PxPoint
import vn.xox.xremote.core.PxSize
import vn.xox.xremote.core.ScreenPoint
import vn.xox.xremote.core.Viewport

/** Where the picture and the pointer are, and everything the touch controls do to them. */
internal class ScreenController(val session: RemoteSession) {
    val viewport = Viewport()

    /** Changes whenever the picture or the pointer moved, so drawing code has something to observe. */
    var revision: Int by mutableIntStateOf(0)
        private set
    var density = 1f
    var pointerSpeed = 1.4

    /** What fingers mean: trackpad or direct touch, and whether the virtual mouse (which has a wheel) is shown. */
    var policy = GesturePolicy(isDirect = false, hasMouseWheel = true)
    var onInteraction: (() -> Unit)? = null

    /** Returns true when the double tap is used up and must not click. */
    var onDoubleTap: (() -> Boolean)? = null
    private var glide = PxPoint.ZERO
    private var lastStep = now()

    val input: InputSender? get() = session.input
    val pointer: ScreenPoint get() = input?.position ?: session.pointer

    fun layout(width: Int, height: Int) {
        val size = PxSize(width.toDouble(), height.toDouble())
        if (viewport.container == size) return
        viewport.container = size
        viewport.clampOffset()
        // The keyboard takes part of the view away; keep the place being typed into visible.
        viewport.reveal(pointer, REVEAL_MARGIN * density)
        changed()
    }

    fun updateVideo(size: PxSize) {
        if (viewport.video == size) return
        viewport.video = size
        viewport.clampOffset()
        changed()
    }

    /** Call once per screen refresh. */
    fun step() {
        val time = now()
        val elapsed = min(time - lastStep, MAX_STEP)
        lastStep = time
        input?.tick(time)
        if (glide == PxPoint.ZERO) return
        scroll(PxPoint(glide.x * elapsed, glide.y * elapsed))
        val decay = GLIDE_DECAY.pow(elapsed)
        glide = PxPoint(glide.x * decay, glide.y * decay)
        if (hypot(glide.x, glide.y) < MIN_GLIDE * density) glide = PxPoint.ZERO
    }

    // Used by the gestures and the virtual mouse

    /** A touch starts: stop any glide, and let the text composer start over. */
    fun begin() {
        glide = PxPoint.ZERO
        onInteraction?.invoke()
    }

    fun movePointer(to: ScreenPoint) {
        val target = to.clamped
        input?.move(target, now())
        viewport.reveal(target, REVEAL_MARGIN * density)
        changed()
    }

    /**
     * Direct mode: puts the pointer under the finger at [location] before a click, drag or scroll.
     * Returns false when that is outside the picture and the touch must do nothing; the trackpad keeps its pointer.
     */
    fun aim(location: PxPoint): Boolean {
        if (!policy.isDirect) return true
        val target = policy.target(viewport, location) ?: return false
        movePointer(target)
        return true
    }

    fun movePointer(by: PxPoint) {
        movePointer(viewport.moving(pointer, PxPoint(by.x * pointerSpeed, by.y * pointerSpeed)))
    }

    /** A drag after hold: direct mode puts the pointer under the finger, the trackpad moves it by [delta]. */
    fun drag(location: PxPoint, delta: PxPoint) {
        if (!policy.isDirect) return movePointer(delta)
        policy.target(viewport, location)?.let(::movePointer)
    }

    /** Content follows the finger, so the wheel turns the other way. Sent in dp, which is what the host expects. */
    fun scroll(by: PxPoint) {
        input?.scroll(-by.x / density, -by.y / density, now())
    }

    fun glide(velocity: PxPoint) {
        glide = velocity
    }

    fun stopGliding() {
        glide = PxPoint.ZERO
    }

    fun zoom(factor: Double, anchor: PxPoint) {
        viewport.scale(factor, anchor)
        changed()
    }

    fun panViewport(by: PxPoint) {
        viewport.pan(by)
        changed()
    }

    // Hardware keyboard

    fun onKey(event: KeyEvent): Boolean {
        val code = KeyMapper.code(event.nativeKeyEvent.keyCode) ?: return false
        when (event.type) {
            KeyEventType.KeyDown -> input?.keyDown(code, isRepeat = event.nativeKeyEvent.repeatCount > 0)
            KeyEventType.KeyUp -> input?.keyUp(code)
            else -> return false
        }
        return true
    }

    private fun changed() {
        revision += 1
    }

    companion object {
        private const val REVEAL_MARGIN = 48.0
        private const val MAX_STEP = 0.05
        private const val GLIDE_DECAY = 0.04
        private const val MIN_GLIDE = 20.0

        fun now(): Double = System.nanoTime() / 1_000_000_000.0
    }
}
