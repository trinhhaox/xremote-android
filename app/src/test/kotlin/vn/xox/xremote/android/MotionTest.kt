package vn.xox.xremote.android

import androidx.compose.ui.geometry.Offset
import vn.xox.xremote.android.ui.scenes.Motion
import kotlin.test.Test
import kotlin.test.assertEquals

class MotionTest {
    @Test
    fun easeClampsOutsideTheRangeAndIsHalfwayInTheMiddle() {
        assertEquals(0.0, Motion.ease(0.1, 0.2, 0.6), 1e-9)
        assertEquals(1.0, Motion.ease(0.9, 0.2, 0.6), 1e-9)
        assertEquals(0.5, Motion.ease(0.4, 0.2, 0.6), 1e-9)
    }

    @Test
    fun holdRisesStaysAndFalls() {
        assertEquals(0.0, Motion.hold(0.0, 0.2, 0.8), 1e-9)
        assertEquals(1.0, Motion.hold(0.5, 0.2, 0.8), 1e-9)
        assertEquals(0.0, Motion.hold(0.9, 0.2, 0.8), 1e-9)
    }

    @Test
    fun mixInterpolatesBetweenPoints() {
        assertEquals(Offset(5f, 10f), Motion.mix(Offset(0f, 0f), Offset(10f, 20f), 0.5))
    }
}
