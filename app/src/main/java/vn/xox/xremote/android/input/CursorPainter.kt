package vn.xox.xremote.android.input

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate

/**
 * The host sends the shape of its pointer but not a picture of it, so the app draws one: black with a white edge,
 * so it stays visible on any background. [at] is the point the pointer aims at; [unit] is one dp in pixels.
 */
internal fun DrawScope.drawCursor(shape: String, at: Offset, unit: Float) {
    when (shape) {
        "text" -> outlined(unit) { color, width ->
            drawLine(color, at + Offset(0f, -7 * unit), at + Offset(0f, 7 * unit), width, StrokeCap.Butt)
            drawLine(color, at + Offset(-3 * unit, -7 * unit), at + Offset(3 * unit, -7 * unit), width, StrokeCap.Butt)
            drawLine(color, at + Offset(-3 * unit, 7 * unit), at + Offset(3 * unit, 7 * unit), width, StrokeCap.Butt)
        }
        "ew-resize" -> doubleArrow(at, unit, 0f)
        "ns-resize" -> doubleArrow(at, unit, 90f)
        "nwse-resize" -> doubleArrow(at, unit, 45f)
        "nesw-resize" -> doubleArrow(at, unit, -45f)
        "move" -> {
            doubleArrow(at, unit, 0f)
            doubleArrow(at, unit, 90f)
        }
        "crosshair" -> outlined(unit) { color, width ->
            drawLine(color, at + Offset(-7 * unit, 0f), at + Offset(7 * unit, 0f), width)
            drawLine(color, at + Offset(0f, -7 * unit), at + Offset(0f, 7 * unit), width)
        }
        "wait", "progress" -> circle(at, unit, slash = false)
        "not-allowed" -> circle(at, unit, slash = true)
        "grab", "grabbing" -> circle(at, unit, slash = false)
        "pointer" -> drawArrow(at, unit, scale = 1.15f)
        else -> drawArrow(at, unit, scale = 1f)
    }
}

private inline fun DrawScope.outlined(unit: Float, draw: (Color, Float) -> Unit) {
    draw(Color.White, 3.2f * unit)
    draw(Color.Black, 1.4f * unit)
}

private fun DrawScope.drawArrow(at: Offset, unit: Float, scale: Float) {
    val u = unit * scale
    val arrow = Path().apply {
        moveTo(at.x, at.y)
        lineTo(at.x, at.y + 15 * u)
        lineTo(at.x + 4 * u, at.y + 11.5f * u)
        lineTo(at.x + 7 * u, at.y + 17.5f * u)
        lineTo(at.x + 9.5f * u, at.y + 16.3f * u)
        lineTo(at.x + 6.7f * u, at.y + 10.5f * u)
        lineTo(at.x + 11.5f * u, at.y + 10.5f * u)
        close()
    }
    drawPath(arrow, Color.White, style = Stroke(2.4f * u))
    drawPath(arrow, Color.Black)
}

private fun DrawScope.doubleArrow(at: Offset, unit: Float, degrees: Float) {
    rotate(degrees, at) {
        outlined(unit) { color, width ->
            drawLine(color, at + Offset(-8 * unit, 0f), at + Offset(8 * unit, 0f), width)
            for (side in listOf(-1f, 1f)) {
                drawLine(color, at + Offset(side * 8 * unit, 0f), at + Offset(side * 4 * unit, -4 * unit), width)
                drawLine(color, at + Offset(side * 8 * unit, 0f), at + Offset(side * 4 * unit, 4 * unit), width)
            }
        }
    }
}

private fun DrawScope.circle(at: Offset, unit: Float, slash: Boolean) {
    outlined(unit) { color, width ->
        drawCircle(color, 7 * unit, at, style = Stroke(width))
        if (slash) drawLine(color, at + Offset(-5 * unit, 5 * unit), at + Offset(5 * unit, -5 * unit), width)
    }
}

