package vn.xox.xremote.android.guide

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import vn.xox.xremote.android.ui.scenes.Motion
import vn.xox.xremote.android.ui.scenes.disc
import vn.xox.xremote.android.ui.scenes.fillRound
import vn.xox.xremote.android.ui.scenes.finger
import vn.xox.xremote.android.ui.scenes.outlineRound
import vn.xox.xremote.android.ui.scenes.pointer
import vn.xox.xremote.android.ui.scenes.ripple
import kotlin.math.max

private const val POINTER_HEIGHT = 22f
private val LINE_WIDTHS = listOf(0.8f, 0.62f, 0.72f, 0.5f, 0.78f, 0.66f, 0.4f, 0.74f, 0.58f)
private val white = Color.White

private fun Color.scaled(factor: Double): Color = copy(alpha = (alpha * factor).toFloat().coerceIn(0f, 1f))

/** A window with a title bar, text lines and a button; [scrolled] moves the lines, [button] lights the button. */
internal fun GesturePainter.drawWindow(scope: DrawScope, rect: Rect, scrolled: Double = 0.0, button: Double = 0.0) = with(scope) {
    val unit = rect.height / 10
    fillRound(rect, unit * 0.9f, white.copy(alpha = 0.13f))
    for (index in 0 until 3) {
        disc(Offset(rect.left + unit * (0.8f + 1.1f * index) + unit * 0.35f, rect.top + unit * 0.75f + unit * 0.35f), unit * 0.35f, white.copy(alpha = 0.4f))
    }
    clipRect(rect.left, rect.top + unit * 2.2f, rect.right, rect.top + unit * 9.6f) {
        for (index in 0 until 9) {
            val top = rect.top + unit * (2.6f + 1.7f * index - scrolled.toFloat() * 6.8f)
            if (scrolled > 0 || index < 3) {
                fillRound(Rect(rect.left + unit, top, rect.left + unit + rect.width * LINE_WIDTHS[index], top + unit * 0.8f), unit * 0.4f, white.copy(alpha = 0.28f))
            }
        }
        if (scrolled == 0.0) {
            val area = Rect(rect.right - unit * 5.2f, rect.bottom - unit * 2.4f, rect.right - unit, rect.bottom - unit * 0.8f)
            fillRound(area, unit * 0.5f, white.copy(alpha = 0.28f))
            fillRound(area, unit * 0.5f, accent.scaled(button))
        }
    }
}

internal fun GesturePainter.move() = with(scope) {
    drawWindow(this, window)
    val slide = Motion.ease(time, 0.15, 0.48) - Motion.ease(time, 0.55, 0.88)
    pointer(Motion.mix(at(0.2, 0.22), at(0.58, 0.46), slide), POINTER_HEIGHT)
    finger(Motion.mix(at(0.42, 0.62), at(0.8, 0.86), slide), 1.0, presence)
}

internal fun GesturePainter.click(under: Boolean) = with(scope) {
    val unit = window.height / 10
    val button = Offset(window.right - unit * 3.1f, window.bottom - unit * 1.6f)
    val press = Motion.hold(time, 0.35, 0.5)
    drawWindow(this, window, button = Motion.hold(time, 0.38, 0.85, 0.08))
    ripple(button, (time - 0.4) / 0.25, accent)
    if (under) {
        finger(Motion.mix(at(0.95, 0.95), button, Motion.ease(time, 0.08, 0.33)), press, presence)
    } else {
        pointer(button, POINTER_HEIGHT)
        finger(at(0.87, 0.62), press, presence)
        ripple(at(0.87, 0.62), (time - 0.4) / 0.25)
    }
}

internal fun GesturePainter.rightClick() = with(scope) {
    drawWindow(this, window)
    val tip = at(0.3, 0.36)
    val press = Motion.hold(time, 0.28, 0.42)
    val open = Motion.hold(time, 0.36, 0.9, 0.07)
    val rect = Rect(tip.x + 8, tip.y + 6, tip.x + 8 + area.width * 0.26f, tip.y + 6 + area.height * 0.42f * (0.7f + 0.3f * open.toFloat()))
    fillRound(rect, 6f, Color(0.22f, 0.22f, 0.46f).scaled(open))
    for (index in 0 until 3) {
        val top = rect.top + rect.height * (0.17f + 0.29f * index)
        val width = rect.width - if (index == 1) 28 else 16
        fillRound(Rect(rect.left + 8, top, rect.left + 8 + width, top + 5), 2.5f, (if (index == 0) accent else white.copy(alpha = 0.6f)).scaled(open))
    }
    pointer(tip, POINTER_HEIGHT)
    for (x in listOf(0.78, 0.9)) {
        val point = at(x, if (x == 0.78) 0.62 else 0.55)
        finger(point, press, presence)
        ripple(point, (time - 0.32) / 0.25)
    }
}

internal fun GesturePainter.drag() = with(scope) {
    val held = Motion.hold(time, 0.12, 0.85)
    val slide = (Motion.ease(time, 0.38, 0.68) * (1 - Motion.ease(time, 0.93, 1.0))).toFloat()
    val left = area.width * 0.1f + area.width * 0.22f * slide
    val top = area.height * 0.12f + area.height * 0.16f * slide
    val rect = Rect(left, top, left + area.width * 0.46f, top + area.height * 0.56f)
    drawWindow(this, rect)
    outlineRound(rect, rect.height * 0.09f, accent.scaled(Motion.hold(time, 0.3, 0.85)), 2f)
    val fingerPoint = Offset(rect.center.x + 10, rect.top + rect.height * 0.42f)
    finger(fingerPoint, held, presence)
    val wait = Motion.ease(time, 0.12, 0.32) * (1 - Motion.ease(time, 0.8, 0.86))
    drawArc(accent, -90f, (360 * wait).toFloat(), false, Offset(fingerPoint.x - 19, fingerPoint.y - 19), Size(38f, 38f), style = Stroke(3f, cap = StrokeCap.Round))
}

internal fun GesturePainter.zoom() = with(scope) {
    val open = Motion.ease(time, 0.12, 0.45) - Motion.ease(time, 0.55, 0.88)
    val center = at(0.5, 0.5)
    val spread = area.height * (0.13f + 0.23f * open.toFloat())
    val factor = (0.8 + 0.7 * open).toFloat()
    withTransform({ scale(factor, factor, center) }) {
        drawWindow(this, Rect(area.width * 0.2f, area.height * 0.19f, area.width * 0.8f, area.height * 0.81f))
    }
    finger(Offset(center.x + spread, center.y - spread * 0.6f), 1.0, presence)
    finger(Offset(center.x - spread, center.y + spread * 0.6f), 1.0, presence)
}

internal fun GesturePainter.movePicture() = with(scope) {
    val slide = (Motion.ease(time, 0.12, 0.45) - Motion.ease(time, 0.55, 0.88)).toFloat()
    val offset = Offset(area.width * (0.14f - 0.28f * slide), area.height * (0.08f - 0.16f * slide))
    drawWindow(this, Rect(-area.width * 0.02f, -area.height * 0.02f, area.width * 1.02f, area.height * 1.02f).translate(offset))
    for (shift in listOf(-0.06, 0.06)) {
        finger(at(0.5 + shift, 0.52 - shift * 0.6) + offset, 1.0, presence)
    }
}

internal fun GesturePainter.scroll(fingers: Int) = with(scope) {
    val slide = Motion.ease(time, 0.12, 0.45) - Motion.ease(time, 0.55, 0.88)
    drawWindow(this, window, scrolled = 0.001 + slide)
    for (index in 0 until fingers) {
        finger(at((if (fingers == 1) 0.62 else 0.8) + 0.11 * index, 0.74 - 0.42 * slide - 0.05 * index), 1.0, presence)
    }
}

internal fun GesturePainter.keyboard() = with(scope) {
    val shown = (Motion.ease(time, 0.24, 0.36) - Motion.ease(time, 0.78, 0.9)).toFloat()
    val field = Rect(area.width * 0.18f, area.height * 0.16f, area.width * 0.82f, area.height * 0.36f)
    fillRound(field, 7f, white.copy(alpha = 0.14f))
    outlineRound(field, 7f, if (shown > 0.5f) accent else white.copy(alpha = 0.4f), 2f)
    val typed = (Motion.ease(time, 0.42, 0.6) * (1 - Motion.ease(time, 0.94, 1.0))).toFloat()
    fillRound(Rect(field.left + 10, field.center.y - 3, field.left + 10 + field.width * 0.5f * typed, field.center.y + 3), 3f, white.copy(alpha = 0.75f))
    val top = area.height * (1.02f - 0.5f * shown)
    val board = Rect(0f, top, area.width, top + area.height * 0.55f)
    fillRound(board, 10f, Color(0.19f, 0.19f, 0.41f))
    val gap = 4f
    for (row in 0 until 3) {
        val keys = listOf(9, 8, 6)[row]
        val width = (area.width - 20 - gap * 8) / 9
        val height = (board.height - 24) / 3 - gap
        val indent = (area.width - keys * (width + gap) + gap) / 2
        for (key in 0 until keys) {
            val x = indent + key * (width + gap)
            val y = board.top + 8 + row * (height + gap)
            fillRound(Rect(x, y, x + width, y + height), 3f, white.copy(alpha = 0.3f))
        }
    }
    val point = Offset(field.right - 24, field.center.y)
    val taps = listOf(0.12, 0.2, 0.66, 0.74)
    val press = taps.maxOf { Motion.hold(time, it, it + 0.05, 0.02) }
    for (tap in taps) ripple(point, (time - tap) / 0.1)
    finger(point, press, max(Motion.hold(time, 0.03, 0.34), Motion.hold(time, 0.58, 0.88)))
}
