package vn.xox.xremote.android.ui.scenes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

private fun isLaptop(platform: String?) = platform == "macos"

/** The small computer on a card: lit with a moving pointer when it is ready. */
@Composable
fun ComputerScene(platform: String?, isOn: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val brand = colors.primary
    val secondary = colors.onSurfaceVariant
    LoopingScene(5.0, 0.3, modifier.size(84.dp, 62.dp).alpha(if (isOn) 1f else 0.55f), paused = !isOn) { size, time ->
        val area = Rect(1f, 1f, size.width - 1, size.height - 1)
        val screen = computer(area, isLaptop(platform), if (isOn) brand else secondary, (if (isOn) brand else secondary).copy(alpha = if (isOn) 0.16f else 0.12f))
        if (!isOn) return@LoopingScene
        fillRound(Rect(screen.left, screen.top, screen.left + screen.width * 0.62f, screen.top + screen.height * 0.7f), 3f, brand.copy(alpha = 0.35f))
        val path = listOf(Offset(0.3f, 0.35f), Offset(0.7f, 0.5f), Offset(0.48f, 0.15f))
            .map { Offset(screen.left + it.x * screen.width, screen.top + it.y * screen.height) }
        var tip = Motion.mix(path[0], path[1], Motion.ease(time, 0.1, 0.3))
        tip = Motion.mix(tip, path[2], Motion.ease(time, 0.42, 0.62))
        tip = Motion.mix(tip, path[0], Motion.ease(time, 0.75, 0.95))
        pointer(tip, size.height * 0.34f)
    }
}

/** What the link between the device and the computer is doing. */
sealed interface LinkStyle {
    val color: Color

    /** Dots travel from the device to the computer. */
    data class Flowing(override val color: Color) : LinkStyle

    /** Nothing passes; [icon] says why. */
    data class Stopped(val icon: ImageVector, override val color: Color) : LinkStyle
}

/** This device and the computer, with what happens between them. */
@Composable
fun LinkScene(style: LinkStyle, platform: String?, modifier: Modifier = Modifier, backdrop: Color = MaterialTheme.colorScheme.background) {
    Box(modifier.size(270.dp, 120.dp), contentAlignment = Alignment.Center) {
        val color = style.color
        val flowing = style is LinkStyle.Flowing
        LoopingScene(1.8, 0.4, Modifier.fillMaxSize()) { size, time ->
            val phone = Rect(2f, 18f, 48f, 102f)
            fillRound(phone, 11f, color.copy(alpha = 0.14f))
            outlineRound(phone.deflate(1.5f), 10f, color, 3f)
            fillRound(Rect(phone.center.x - 7, phone.top + 7, phone.center.x + 7, phone.top + 10.5f), 2f, color)
            val box = Rect(size.width - 108, 20f, size.width - 2, 100f)
            val screen = computer(box, isLaptop(platform), color, color.copy(alpha = 0.14f))
            val from = phone.right + 14
            val to = box.left - if (isLaptop(platform)) 2 else 14
            val count = 6
            for (index in 0 until count) {
                val place = index.toDouble() / (count - 1)
                val glow = if (flowing) max(0.0, 1 - abs(time * 1.5 - 0.25 - place) * 3) else 0.0
                disc(Offset(from + (to - from) * place.toFloat(), phone.center.y), (2.5 + 2 * glow).toFloat(), color.copy(alpha = (0.25 + 0.75 * glow).toFloat()))
            }
            if (flowing) fillRound(screen, 4f, color.copy(alpha = (0.12 + 0.3 * Motion.hold(time, 0.72, 1.0, 0.1)).toFloat()))
        }
        if (style is LinkStyle.Stopped) {
            Box(
                Modifier.offset(x = if (isLaptop(platform)) (-24).dp else (-30).dp).size(58.dp).background(color.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(48.dp).background(backdrop, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(style.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}

private val QR_CELLS = listOf("1110111", "1010101", "1110111", "0101010", "1110110", "1010011", "1110101")

/** A QR code being read. */
@Composable
fun QRScene(modifier: Modifier = Modifier) {
    val brand = MaterialTheme.colorScheme.primary
    val label = MaterialTheme.colorScheme.onSurface
    LoopingScene(2.8, 0.25, modifier) { size, time ->
        val side = min(size.width, size.height)
        val frame = Rect((size.width - side) / 2, (size.height - side) / 2, (size.width + side) / 2, (size.height + side) / 2).deflate(3f)
        val sweep = 0.5 - 0.5 * cos(time * 2 * PI)
        val code = frame.deflate(side * 0.17f)
        val cell = code.width / 7
        val lineY = (code.top - 4 + (code.height + 8) * sweep).toFloat()
        for ((row, text) in QR_CELLS.withIndex()) {
            for ((column, character) in text.withIndex()) {
                if (character != '1') continue
                val rect = Rect(code.left + column * cell, code.top + row * cell, code.left + (column + 1) * cell, code.top + (row + 1) * cell).deflate(1f)
                val lit = max(0f, 1 - abs(rect.center.y - lineY) / (cell * 1.8f))
                fillRound(rect, 2.5f, label.copy(alpha = 0.35f + 0.1f * lit))
                fillRound(rect, 2.5f, brand.copy(alpha = lit))
            }
        }
        drawPath(scanCornersPath(frame, side * 0.2f, side * 0.1f), brand, style = Stroke(4f, cap = StrokeCap.Round))
        fillRound(Rect(code.left - 8, lineY - 1.5f, code.right + 8, lineY + 1.5f), 1.5f, brand)
    }
}
