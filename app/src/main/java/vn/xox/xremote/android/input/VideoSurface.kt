package vn.xox.xremote.android.input

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.roundToInt
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack
import vn.xox.xremote.android.session.WebRtcRuntime
import vn.xox.xremote.core.PxRect
import vn.xox.xremote.core.PxSize
import vn.xox.xremote.core.VideoSurfaceSizing

/** Shows [track] inside [frame], which is where the picture sits in the view after zooming and moving. */
@Composable
internal fun VideoSurface(track: VideoTrack?, frame: PxRect, videoSize: PxSize, modifier: Modifier = Modifier) {
    Box(
        modifier.layout { measurable, constraints ->
            val width = frame.width.roundToInt().coerceAtLeast(1)
            val height = frame.height.roundToInt().coerceAtLeast(1)
            val placeable = measurable.measure(Constraints.fixed(width, height))
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(frame.x.roundToInt(), frame.y.roundToInt()) }
        },
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                SurfaceViewRenderer(context).apply {
                    init(WebRtcRuntime.eglBase.eglBaseContext, null)
                    setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FIT)
                    setEnableHardwareScaler(false)
                }
            },
            update = { view ->
                view.setEnableHardwareScaler(VideoSurfaceSizing.needsFixedSize(frame, videoSize))
                show(view, track)
            },
            onRelease = { view ->
                show(view, null)
                view.release()
            },
        )
    }
}

/** The session disposes a track when it closes, and removing a sink from a disposed track throws. */
private fun show(view: SurfaceViewRenderer, track: VideoTrack?) {
    val shown = view.tag as? VideoTrack
    if (shown === track) return
    shown?.runCatching { removeSink(view) }
    if (track != null) track.runCatching { addSink(view) }
    view.tag = track
}
