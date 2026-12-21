package vn.xox.xremote.android.input

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
import vn.xox.xremote.android.R
import vn.xox.xremote.android.session.SessionGlass
import vn.xox.xremote.core.MouseButton
import vn.xox.xremote.core.PxPoint

private enum class Part { LEFT, RIGHT, WHEEL }

private val MouseWidth = 104.dp
private val MouseHeight = 150.dp

/** The wheel answers touches this far beside its drawn edge (dp), so a thumb that lands a little off still scrolls. */
private const val WHEEL_SLACK = 14f

/** Right after a scroll the thumb comes back less precisely, so the wheel claims a wider strip for a moment. */
private const val RESCROLL_SLACK = 24f
private const val RESCROLL_MILLIS = 600L
private const val WHEEL_WIDTH = 40f
private const val WHEEL_GAIN = 3.0
private const val NOTCH = 9f
private const val DRAG_DISTANCE = 10f
private const val SHADOW_STEPS = 5
private const val SHADOW_ALPHA = 0.07f
private const val SHADOW_OFFSET = 4f
private const val FLING_WINDOW_SECONDS = 0.08
private const val FLING_MIN_SPEED = 150f

/**
 * Mouse buttons and a wheel, shaped like a mouse seen from above: two buttons with the wheel between them and a
 * palm rest below. A button stays down as long as its finger does, so dragging works with that finger or another one.
 * Only one part is used at a time, so a thumb resting on a button cannot disturb a scroll.
 */
@Composable
internal fun VirtualMouse(controller: ScreenController, modifier: Modifier = Modifier) {
    var active by remember { mutableStateOf<Part?>(null) }
    var turn by remember { mutableFloatStateOf(0f) }
    val haptic = LocalHapticFeedback.current
    val left = stringResource(R.string.session_mouse_left)
    val right = stringResource(R.string.session_mouse_right)
    val wheel = stringResource(R.string.session_mouse_wheel)
    val scrollUp = stringResource(R.string.session_mouse_scroll_up)
    val scrollDown = stringResource(R.string.session_mouse_scroll_down)
    var wheelLiftedAt by remember { mutableLongStateOf(0L) }

    Canvas(
        modifier
            .size(MouseWidth, MouseHeight)
            .semantics {
                contentDescription = wheel
                customActions = listOf(
                    CustomAccessibilityAction(left) { controller.input?.click(MouseButton.LEFT); true },
                    CustomAccessibilityAction(right) { controller.input?.click(MouseButton.RIGHT); true },
                    CustomAccessibilityAction(scrollUp) { controller.scroll(PxPoint(0.0, 120.0 * controller.density)); true },
                    CustomAccessibilityAction(scrollDown) { controller.scroll(PxPoint(0.0, -120.0 * controller.density)); true },
                )
            }
            .pointerInput(controller) {
                awaitEachGesture {
                    val d = controller.density
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val recent = SystemClock.uptimeMillis() - wheelLiftedAt < RESCROLL_MILLIS
                    val part = partAt(down.position, size.width.toFloat(), size.height.toFloat(), d, recent) ?: return@awaitEachGesture
                    down.consume()
                    active = part
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    controller.begin()
                    val button = if (part == Part.RIGHT) MouseButton.RIGHT else MouseButton.LEFT
                    if (part != Part.WHEEL) controller.input?.press(button)
                    var travel = Offset.Zero
                    var dragging = false
                    var velocity = 0f
                    var lastMove = 0L
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            val delta = change.position - change.previousPosition
                            change.consume()
                            if (part == Part.WHEEL) {
                                val before = floor(turn / (NOTCH * d))
                                turn += delta.y
                                if (floor(turn / (NOTCH * d)) != before) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val time = change.uptimeMillis
                                if (lastMove > 0 && time > lastMove) velocity = velocity * 0.6f + delta.y / ((time - lastMove) / 1000f) * 0.4f
                                lastMove = time
                                controller.scroll(PxPoint(0.0, delta.y * WHEEL_GAIN))
                            } else {
                                travel += delta
                                // A resting thumb always shifts a little; without this a click would become a tiny drag.
                                if (!dragging && travel.getDistance() > DRAG_DISTANCE * d) dragging = true
                                if (dragging) controller.movePointer(PxPoint(delta.x.toDouble(), delta.y.toDouble()))
                            }
                        }
                    } finally {
                        // Hiding the mouse while a finger is down must not leave a button pressed on the computer.
                        if (part != Part.WHEEL) controller.input?.release(button)
                        active = null
                    }
                    if (part == Part.WHEEL) {
                        wheelLiftedAt = SystemClock.uptimeMillis()
                        val sinceMove = (SystemClock.uptimeMillis() - lastMove) / 1000.0
                        if (sinceMove < FLING_WINDOW_SECONDS && abs(velocity) > FLING_MIN_SPEED * d) {
                            controller.glide(PxPoint(0.0, velocity * WHEEL_GAIN))
                        }
                    }
                }
            },
    ) {
        val d = density
        val path = bodyPath(size.width, size.height)
        val split = size.height / 2
        drawShadow(path, d)
        drawPath(path, SessionGlass)
        clipPath(path) {
            if (active == Part.LEFT) drawRect(Color.White.copy(alpha = 0.3f), Offset.Zero, Size(size.width / 2, split))
            if (active == Part.RIGHT) drawRect(Color.White.copy(alpha = 0.3f), Offset(size.width / 2, 0f), Size(size.width / 2, split))
        }
        val seam = Color.White.copy(alpha = 0.28f)
        clipPath(path) {
            drawLine(seam, Offset(size.width / 2, 4 * d), Offset(size.width / 2, split), 1.5f * d)
            drawLine(seam, Offset(2 * d, split), Offset(size.width - 2 * d, split), 1.5f * d)
        }
        drawPath(path, Color.White.copy(alpha = 0.35f), style = Stroke(1.5f * d))
        drawWheel(d, turn, active == Part.WHEEL, split)
    }
}

/** A soft shadow below the body, drawn only outside it so the translucent body stays clear. */
private fun DrawScope.drawShadow(body: Path, d: Float) {
    clipPath(body, ClipOp.Difference) {
        translate(0f, SHADOW_OFFSET * d) {
            for (step in 1..SHADOW_STEPS) drawPath(body, Color.Black.copy(alpha = SHADOW_ALPHA), style = Stroke(step * 2f * d))
        }
    }
}

private fun DrawScope.drawWheel(d: Float, turn: Float, isDown: Boolean, split: Float) {
    val rect = Rect(Offset(size.width / 2 - WHEEL_WIDTH * d / 2, 10 * d), Size(WHEEL_WIDTH * d, split - 20 * d))
    val shape = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(WHEEL_WIDTH * d / 2))) }
    drawPath(shape, Color.White.copy(alpha = if (isDown) 0.3f else 0.16f))
    clipPath(shape) {
        val spacing = NOTCH * d
        var y = rect.top + ((turn % spacing) + spacing) % spacing - spacing
        while (y < rect.bottom) {
            drawLine(Color.White.copy(alpha = 0.45f), Offset(rect.left + 10 * d, y), Offset(rect.right - 10 * d, y), 2f * d)
            y += spacing
        }
    }
    drawPath(shape, Color.White.copy(alpha = 0.3f), style = Stroke(1f * d))
}

private fun partAt(point: Offset, width: Float, height: Float, d: Float, recent: Boolean): Part? {
    val slack = (if (recent) RESCROLL_SLACK else WHEEL_SLACK) * d
    val split = height / 2
    val wheel = Rect(
        width / 2 - WHEEL_WIDTH * d / 2 - slack, 10 * d - 8 * d,
        width / 2 + WHEEL_WIDTH * d / 2 + slack, split - 10 * d + 8 * d,
    )
    return when {
        wheel.contains(point) -> Part.WHEEL
        point.y < split -> if (point.x < width / 2) Part.LEFT else Part.RIGHT
        else -> null
    }
}

/** A rounded body, slightly narrower at the front like a real mouse. */
private fun bodyPath(w: Float, h: Float): Path {
    val inset = w * 0.06f
    val mid = w / 2
    return Path().apply {
        moveTo(mid, 0f)
        cubicTo(mid + w * 0.42f - inset, 0f, w, h * 0.16f, w, h * 0.42f)
        cubicTo(w, h * 0.8f, mid + w * 0.4f, h, mid, h)
        cubicTo(mid - w * 0.4f, h, 0f, h * 0.8f, 0f, h * 0.42f)
        cubicTo(0f, h * 0.16f, mid - w * 0.42f + inset, 0f, mid, 0f)
        close()
    }
}
