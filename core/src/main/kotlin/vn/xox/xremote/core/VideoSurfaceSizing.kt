package vn.xox.xremote.core

public object VideoSurfaceSizing {
    /**
     * A surface the size of the view is right until the picture is zoomed past its own resolution; only then is it
     * worth fixing the buffer at the video size and letting the compositor scale it. Fixing it from the start raced
     * with the first layout: the buffer stayed 1x1 and the screen showed one grey pixel stretched over the picture.
     */
    public fun needsFixedSize(frame: PxRect, video: PxSize): Boolean =
        video.width > 0 && video.height > 0 && (frame.width > video.width || frame.height > video.height)
}
