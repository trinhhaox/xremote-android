package vn.xox.xremote.android.input

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import vn.xox.xremote.core.MouseButton
import vn.xox.xremote.core.PxPoint

private enum class Hold { NONE, ARMED, DRAGGING }

private class Tap(val time: Long, val position: Offset)

private const val HOLD_MILLIS = 350L
private const val TAP_MILLIS = 300L
private const val DOUBLE_TAP_MILLIS = 400L

/**
 * Turns touches into pointer actions; [GesturePolicy] says which mode applies.
 * Trackpad: one finger moves the pointer, a tap clicks where the pointer is, and two fingers zoom the picture and
 * move it (or scroll, when the virtual mouse is hidden).
 * Direct touch: a tap clicks under the finger, one finger scrolls, and two fingers zoom and move the picture.
 * Both: a two-finger tap right-clicks, hold then drag drags, hold then lift right-clicks.
 * A double tap on a text field shows the keyboard, and the next double tap hides it.
 */
internal fun Modifier.screenGestures(controller: ScreenController, onHaptic: () -> Unit): Modifier =
    pointerInput(controller) {
        val slop = viewConfiguration.touchSlop
        var lastTap: Tap? = null
        awaitEachGesture {
            val density = controller.density
            val down = awaitFirstDown(requireUnconsumed = false)
            controller.begin()
            val start = SystemClock.uptimeMillis()
            var maxFingers = 1
            var moved = false
            var travel = Offset.Zero
            var hold = Hold.NONE
            var holdRefused = false
            var holdOrigin = down.position
            var position = down.position
            var twoMoved = false
            var twoTravel = 0f
            var pinches = false
            var lastCentroid = down.position
            var lastSpan = 0f
            val tracker = VelocityTracker()

            while (true) {
                val canHold = hold == Hold.NONE && !holdRefused && !moved && maxFingers == 1
                val event = if (canHold) {
                    withTimeoutOrNull((HOLD_MILLIS - (SystemClock.uptimeMillis() - start)).coerceAtLeast(1)) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }
                if (event == null) {
                    // Direct mode holds only on the picture; on the black bars nothing is armed.
                    if (controller.aim(position.toPx())) {
                        hold = Hold.ARMED
                        holdOrigin = position
                        onHaptic()
                    } else {
                        holdRefused = true
                    }
                    continue
                }
                val pressed = event.changes.filter { it.pressed }
                if (pressed.isEmpty()) {
                    val duration = SystemClock.uptimeMillis() - start
                    when {
                        maxFingers >= 2 -> finishTwoFingers(controller, twoMoved, duration, tracker, density, lastCentroid)
                        hold == Hold.ARMED -> controller.input?.click(MouseButton.RIGHT)
                        hold == Hold.DRAGGING -> controller.input?.release(MouseButton.LEFT)
                        moved && controller.policy.oneFingerScrolls -> {
                            val velocity = tracker.calculateVelocity()
                            if (hypot(velocity.x, velocity.y) > 250 * density) controller.glide(PxPoint(velocity.x.toDouble(), velocity.y.toDouble()))
                        }
                        !moved && duration < TAP_MILLIS -> {
                            val now = SystemClock.uptimeMillis()
                            val previous = lastTap
                            val isSecond = previous != null && now - previous.time < DOUBLE_TAP_MILLIS &&
                                (position - previous.position).getDistance() < 40 * density
                            lastTap = if (isSecond) null else Tap(now, position)
                            // The first tap already put the caret in place. Another click would select a word.
                            if (!(isSecond && controller.onDoubleTap?.invoke() == true) && controller.aim(position.toPx())) controller.input?.click(MouseButton.LEFT)
                        }
                    }
                    break
                }
                position = pressed.first().position
                if (pressed.size >= 2) {
                    if (maxFingers == 1) {
                        if (hold == Hold.DRAGGING) controller.input?.release(MouseButton.LEFT)
                        hold = Hold.NONE
                        maxFingers = 2
                        tracker.resetTracking()
                        lastCentroid = centroid(pressed)
                        lastSpan = span(pressed)
                    }
                    val centre = centroid(pressed)
                    val spread = span(pressed)
                    val pan = centre - lastCentroid
                    twoTravel += pan.getDistance() + abs(spread - lastSpan)
                    if (!twoMoved && twoTravel > slop) {
                        twoMoved = true
                        // Without the mouse's wheel, fingers apart or together zoom and fingers sliding together scroll.
                        pinches = controller.policy.movesPicture || abs(spread - lastSpan) > pan.getDistance()
                    }
                    if (twoMoved) {
                        if (pinches && lastSpan > 0 && spread > 0) controller.zoom((spread / lastSpan).toDouble(), PxPoint(centre.x.toDouble(), centre.y.toDouble()))
                        val step = PxPoint(pan.x.toDouble(), pan.y.toDouble())
                        if (controller.policy.movesPicture) controller.panViewport(step) else if (!pinches) controller.scroll(step)
                        tracker.addPosition(SystemClock.uptimeMillis(), centre)
                    }
                    lastCentroid = centre
                    lastSpan = spread
                } else if (maxFingers == 1) {
                    val change = pressed.first()
                    val delta = change.position - change.previousPosition
                    if (hold != Hold.NONE) {
                        if (hold == Hold.ARMED && (change.position - holdOrigin).getDistance() > 6 * density) {
                            hold = Hold.DRAGGING
                            controller.input?.press(MouseButton.LEFT)
                        }
                        if (hold == Hold.DRAGGING) controller.drag(position.toPx(), delta.toPx())
                    } else {
                        tracker.addPointerInputChange(change)
                        travel += delta
                        val justStarted = !moved && travel.getDistance() > slop
                        if (justStarted) moved = true
                        if (moved) {
                            val step = if (justStarted) travel else delta
                            if (!controller.policy.oneFingerScrolls) {
                                controller.movePointer(accelerated(step, tracker.calculateVelocity(), density))
                            } else {
                                // Direct mode scrolls where the finger is, so the pointer goes there first.
                                if (justStarted) controller.aim(change.position.toPx())
                                controller.scroll(step.toPx())
                            }
                        }
                    }
                }
                event.changes.forEach(PointerInputChange::consume)
            }
        }
    }

private fun centroid(pressed: List<PointerInputChange>): Offset = (pressed[0].position + pressed[1].position) / 2f

private fun span(pressed: List<PointerInputChange>): Float = (pressed[0].position - pressed[1].position).getDistance()

/** Slow movements stay precise, fast ones cross the screen. */
private fun accelerated(translation: Offset, velocity: androidx.compose.ui.unit.Velocity, density: Float): PxPoint {
    val boost = 1 + min(hypot(velocity.x, velocity.y) / density / 900f, 1.6f)
    return PxPoint((translation.x * boost).toDouble(), (translation.y * boost).toDouble())
}

private fun Offset.toPx(): PxPoint = PxPoint(x.toDouble(), y.toDouble())

private fun finishTwoFingers(
    controller: ScreenController, moved: Boolean, duration: Long, tracker: VelocityTracker, density: Float, at: Offset,
) {
    if (!moved) {
        if (duration < TAP_MILLIS) {
            controller.begin()
            if (controller.aim(at.toPx())) controller.input?.click(MouseButton.RIGHT)
        }
        return
    }
    if (controller.policy.movesPicture) return
    val velocity = tracker.calculateVelocity()
    if (hypot(velocity.x, velocity.y) > 250 * density) controller.glide(PxPoint(velocity.x.toDouble(), velocity.y.toDouble()))
}
