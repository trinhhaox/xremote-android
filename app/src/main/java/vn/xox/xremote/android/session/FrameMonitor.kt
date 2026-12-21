package vn.xox.xremote.android.session

import android.os.Handler
import android.os.Looper
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import vn.xox.xremote.core.PxSize

/** Sees every decoded frame, on WebRTC's thread, to report the first one and each change of size. */
internal class FrameMonitor(
    private val onFirstFrame: () -> Unit,
    private val onSize: (PxSize) -> Unit,
) : VideoSink {
    private val main = Handler(Looper.getMainLooper())
    private var hasFrame = false
    private var width = 0
    private var height = 0

    override fun onFrame(frame: VideoFrame) {
        val newWidth = frame.rotatedWidth
        val newHeight = frame.rotatedHeight
        val isFirst = !hasFrame
        val isResized = newWidth != width || newHeight != height
        hasFrame = true
        width = newWidth
        height = newHeight
        if (!isFirst && !isResized) return
        main.post {
            if (isResized) onSize(PxSize(newWidth.toDouble(), newHeight.toDouble()))
            if (isFirst) onFirstFrame()
        }
    }
}
