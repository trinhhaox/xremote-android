package vn.xox.xremote.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VideoSurfaceSizingTest {
    private val video = PxSize(1470.0, 918.0)

    @Test
    fun fitToScreenKeepsTheSurfaceFollowingTheView() {
        assertFalse(VideoSurfaceSizing.needsFixedSize(PxRect(0.0, 275.0, 720.0, 450.0), video))
        assertFalse(VideoSurfaceSizing.needsFixedSize(PxRect(0.0, 0.0, 1470.0, 918.0), video))
    }

    @Test
    fun zoomingPastTheVideoResolutionFixesTheBuffer() {
        assertTrue(VideoSurfaceSizing.needsFixedSize(PxRect(-500.0, -300.0, 2880.0, 1799.0), video))
        assertTrue(VideoSurfaceSizing.needsFixedSize(PxRect(0.0, 0.0, 1471.0, 500.0), video))
    }

    @Test
    fun unknownVideoSizeNeverFixesTheBuffer() {
        assertFalse(VideoSurfaceSizing.needsFixedSize(PxRect(0.0, 0.0, 1.0, 1.0), PxSize.ZERO))
        assertFalse(VideoSurfaceSizing.needsFixedSize(PxRect(0.0, 0.0, 5000.0, 5000.0), PxSize.ZERO))
    }
}
