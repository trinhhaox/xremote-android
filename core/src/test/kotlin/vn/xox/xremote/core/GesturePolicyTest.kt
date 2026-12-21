package vn.xox.xremote.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GesturePolicyTest {
    private val trackpadWithMouse = GesturePolicy(isDirect = false, hasMouseWheel = true)
    private val trackpadWithoutMouse = GesturePolicy(isDirect = false, hasMouseWheel = false)
    private val direct = GesturePolicy(isDirect = true, hasMouseWheel = false)

    @Test
    fun fingersMeanWhatTheModeSays() {
        assertTrue(trackpadWithMouse.movesPicture)
        assertFalse(trackpadWithoutMouse.movesPicture)
        assertFalse(trackpadWithMouse.oneFingerScrolls)
        // Touch mode moves the picture with two fingers whether or not the mouse is shown, and one finger scrolls.
        assertTrue(direct.movesPicture)
        assertTrue(GesturePolicy(isDirect = true, hasMouseWheel = true).movesPicture)
        assertTrue(direct.oneFingerScrolls)
    }

    @Test
    fun directTouchLandsUnderTheFinger() {
        val view = Viewport(PxSize(400.0, 800.0), PxSize(1600.0, 1000.0))
        assertEquals(ScreenPoint(0.25, 0.5), direct.target(view, PxPoint(100.0, 400.0)))
        assertEquals(ScreenPoint(0.0, 0.0), direct.target(view, PxPoint(0.0, 275.0)))
    }

    @Test
    fun directTouchOutsideThePictureDoesNothing() {
        val view = Viewport(PxSize(400.0, 800.0), PxSize(1600.0, 1000.0))
        // The picture is a 400x250 band in the middle; above and below are black bars.
        assertNull(direct.target(view, PxPoint(200.0, 100.0)))
        assertFalse(direct.accepts(view, PxPoint(200.0, 100.0)))
        assertNull(direct.target(view, PxPoint(200.0, 700.0)))
        assertNull(direct.target(Viewport(), PxPoint(1.0, 1.0)))
    }

    @Test
    fun directTouchFollowsZoomAndPan() {
        val view = Viewport(PxSize(400.0, 800.0), PxSize(1600.0, 1000.0))
        val anchor = PxPoint(100.0, 400.0)
        view.scale(2.0, anchor)
        // Zooming around a point keeps that point under the finger.
        val held = assertNotNull(direct.target(view, anchor))
        assertTrue(abs(held.x - 0.25) < 1e-9 && abs(held.y - 0.5) < 1e-9)
        // Panning the picture right by 50 px shifts what is under a fixed place by 50 / frame width.
        val before = assertNotNull(direct.target(view, PxPoint(200.0, 400.0)))
        view.pan(PxPoint(50.0, 0.0))
        val after = assertNotNull(direct.target(view, PxPoint(200.0, 400.0)))
        assertTrue(after.x < before.x)
        assertTrue(abs((before.x - after.x) * view.contentFrame.width - 50.0) < 1e-6)
    }

    @Test
    fun trackpadNeverJumpsAndAcceptsEverything() {
        val view = Viewport(PxSize(400.0, 800.0), PxSize(1600.0, 1000.0))
        assertNull(trackpadWithMouse.target(view, PxPoint(100.0, 400.0)))
        assertTrue(trackpadWithMouse.accepts(view, PxPoint(200.0, 100.0)))
    }
}
