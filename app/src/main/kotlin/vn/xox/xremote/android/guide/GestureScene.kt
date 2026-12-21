package vn.xox.xremote.android.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.ui.scenes.LoopingScene
import vn.xox.xremote.android.ui.scenes.Motion

private val SceneShape = RoundedCornerShape(14.dp)

/** A miniature remote screen with fingers showing one gesture. Colours are fixed because the screen is always dark. */
@Composable
fun GestureScene(gesture: ScreenGesture, modifier: Modifier = Modifier, height: Dp? = null) {
    val shape = if (height != null) modifier.fillMaxWidth().height(height) else modifier
    LoopingScene(
        periodSeconds = if (gesture == ScreenGesture.KEYBOARD) 4.2 else 3.2,
        still = 0.5,
        modifier = shape.clip(SceneShape).background(
            Brush.linearGradient(listOf(Color(0.16f, 0.15f, 0.38f), Color(0.06f, 0.06f, 0.16f))),
            SceneShape,
        ),
    ) { size, time -> GesturePainter(this, size, time).paint(gesture) }
}

/** The shared scene state: where things go on a [size] screen at loop position [time]. */
internal class GesturePainter(val scope: DrawScope, val area: Size, val time: Double) {
    val accent = Color(0.51f, 0.55f, 0.97f)

    fun at(x: Double, y: Double) = Offset((x * area.width).toFloat(), (y * area.height).toFloat())

    val window = Rect(area.width * 0.14f, area.height * 0.14f, area.width * 0.74f, area.height * 0.76f)

    /** Fingers appear and leave with the loop, so its end does not jump. */
    val presence = Motion.hold(time, 0.02, 0.98, 0.1)
}

private fun GesturePainter.paint(gesture: ScreenGesture) = with(scope) {
    when (gesture) {
        ScreenGesture.MOVE -> move()
        ScreenGesture.CLICK -> click(under = false)
        ScreenGesture.POINT_AND_CLICK -> click(under = true)
        ScreenGesture.RIGHT_CLICK -> rightClick()
        ScreenGesture.DRAG -> drag()
        ScreenGesture.ZOOM -> zoom()
        ScreenGesture.MOVE_PICTURE -> movePicture()
        ScreenGesture.SCROLL_TWO -> scroll(fingers = 2)
        ScreenGesture.SCROLL_ONE -> scroll(fingers = 1)
        ScreenGesture.KEYBOARD -> keyboard()
    }
}
