package vn.xox.xremote.android.ui.scenes

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.max

/** Shapes shared by the illustrations. All lengths are dp. */
internal fun DrawScope.fillRound(rect: Rect, radius: Float, color: Color) =
    drawRoundRect(color, rect.topLeft, rect.size, CornerRadius(radius))

internal fun DrawScope.outlineRound(rect: Rect, radius: Float, color: Color, width: Float) =
    drawRoundRect(color, rect.topLeft, rect.size, CornerRadius(radius), Stroke(width))

internal fun DrawScope.disc(center: Offset, radius: Float, color: Color) = drawCircle(color, radius, center)

internal fun DrawScope.ring(center: Offset, radius: Float, color: Color, width: Float) =
    drawCircle(color, radius, center, style = Stroke(width))

internal fun DrawScope.pointer(tip: Offset, height: Float) {
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        for ((x, y) in POINTER_SHAPE) lineTo(tip.x + x * height, tip.y + y * height)
        close()
    }
    drawPath(path, Color.Black.copy(alpha = 0.55f), style = Stroke(height * 0.13f, join = StrokeJoin.Round))
    drawPath(path, Color.White)
}

private val POINTER_SHAPE = listOf(0f to 0.86f, 0.22f to 0.67f, 0.37f to 1f, 0.52f to 0.93f, 0.38f to 0.61f, 0.66f to 0.59f)

/** A fingertip: [press] 0 hovers, 1 touches. */
internal fun DrawScope.finger(point: Offset, press: Double, opacity: Double = 1.0) {
    if (opacity <= 0) return
    val radius = (13 - 2.5 * press).toFloat()
    disc(point, radius, Color.White.copy(alpha = ((0.16 + 0.5 * press) * opacity).toFloat()))
    ring(point, radius, Color.White.copy(alpha = (0.85 * opacity).toFloat()), 1.5f)
}

internal fun DrawScope.ripple(point: Offset, progress: Double, color: Color = Color.White) {
    if (progress <= 0 || progress >= 1) return
    ring(point, (6 + 22 * progress).toFloat(), color.copy(alpha = (0.8 * (1 - progress)).toFloat()), 2f)
}

/** The four corners of a viewfinder, each a rounded L of arm [length] and corner [radius]. */
internal fun scanCornersPath(rect: Rect, length: Float, radius: Float): Path {
    val path = Path()
    val origins = listOf(rect.topLeft, rect.topRight, rect.bottomRight, rect.bottomLeft)
    for (turn in origins.indices) {
        val origin = origins[turn]
        // The corner is drawn for the top left, then turned a quarter at a time around its own origin.
        fun at(x: Float, y: Float): Offset {
            var px = x
            var py = y
            repeat(turn) {
                val turnedX = -py
                py = px
                px = turnedX
            }
            return Offset(origin.x + px, origin.y + py)
        }
        path.moveTo(at(0f, length).x, at(0f, length).y)
        path.lineTo(at(0f, radius).x, at(0f, radius).y)
        path.quadraticTo(at(0f, 0f).x, at(0f, 0f).y, at(radius, 0f).x, at(radius, 0f).y)
        path.lineTo(at(length, 0f).x, at(length, 0f).y)
    }
    return path
}

/** A laptop or a desktop screen; returns the area inside the frame. */
internal fun DrawScope.computer(rect: Rect, isLaptop: Boolean, frame: Color, screen: Color): Rect {
    val display = Rect(
        rect.left + if (isLaptop) rect.width * 0.1f else 0f, rect.top,
        rect.left + if (isLaptop) rect.width * 0.9f else rect.width,
        rect.top + rect.height * if (isLaptop) 0.86f else 0.78f,
    )
    val line = max(2f, rect.width * 0.028f)
    if (isLaptop) {
        val base = Rect(Offset(rect.left, display.bottom + line * 0.4f), Size(rect.width, rect.height * 0.09f))
        fillRound(base, base.height / 2, frame)
    } else {
        drawRect(frame, Offset(rect.center.x - rect.width * 0.06f, display.bottom), Size(rect.width * 0.12f, rect.height * 0.15f))
        fillRound(Rect(Offset(rect.center.x - rect.width * 0.2f, rect.bottom - line * 1.2f), Size(rect.width * 0.4f, line * 1.2f)), line * 0.6f, frame)
    }
    fillRound(display, rect.width * 0.06f, screen)
    outlineRound(display.deflate(line / 2), rect.width * 0.05f, frame, line)
    return display.deflate(line * 1.8f)
}
