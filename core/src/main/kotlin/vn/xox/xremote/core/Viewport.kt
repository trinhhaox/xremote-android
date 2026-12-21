package vn.xox.xremote.core

import kotlin.math.abs
import kotlin.math.min

public data class PxSize(val width: Double, val height: Double) {
    public companion object {
        public val ZERO: PxSize = PxSize(0.0, 0.0)
    }
}

public data class PxPoint(val x: Double, val y: Double) {
    public companion object {
        public val ZERO: PxPoint = PxPoint(0.0, 0.0)
    }
}

public data class PxRect(val x: Double, val y: Double, val width: Double, val height: Double) {
    public val minX: Double get() = x
    public val minY: Double get() = y
    public val maxX: Double get() = x + width
    public val maxY: Double get() = y + height
    public val midX: Double get() = x + width / 2
    public val midY: Double get() = y + height / 2

    public fun contains(point: PxPoint): Boolean = point.x in minX..maxX && point.y in minY..maxY
}

/**
 * Where the video sits inside the view, and how it is zoomed. Pure geometry, so it can be tested without a screen.
 * Mutable; use it from one thread (the UI thread).
 */
public class Viewport(public var container: PxSize = PxSize.ZERO, public var video: PxSize = PxSize.ZERO) {
    public var zoom: Double = 1.0
        private set
    public var offset: PxPoint = PxPoint.ZERO
        private set

    private val scaledSize: PxSize
        get() {
            if (video.width <= 0 || video.height <= 0) return PxSize.ZERO
            val fit = min(container.width / video.width, container.height / video.height) * zoom
            return PxSize(video.width * fit, video.height * fit)
        }

    /** Video frame in view coordinates. */
    public val contentFrame: PxRect
        get() {
            val size = scaledSize
            return PxRect(
                (container.width - size.width) / 2 + offset.x,
                (container.height - size.height) / 2 + offset.y,
                size.width,
                size.height,
            )
        }

    /** Null in the black bars around the video. */
    public fun screenPoint(location: PxPoint): ScreenPoint? {
        val frame = contentFrame
        if (frame.width <= 0 || frame.height <= 0 || !frame.contains(location)) return null
        return ScreenPoint((location.x - frame.minX) / frame.width, (location.y - frame.minY) / frame.height).clamped
    }

    public fun location(point: ScreenPoint): PxPoint {
        val frame = contentFrame
        return PxPoint(frame.minX + point.x * frame.width, frame.minY + point.y * frame.height)
    }

    public fun moving(point: ScreenPoint, translation: PxPoint): ScreenPoint {
        val size = contentFrame
        if (size.width <= 0 || size.height <= 0) return point
        return ScreenPoint(point.x + translation.x / size.width, point.y + translation.y / size.height).clamped
    }

    /** Scales around [anchor], so what is under the fingers stays there. */
    public fun scale(factor: Double, anchor: PxPoint) {
        if (!factor.isFinite() || factor <= 0) return
        val before = contentFrame
        val newZoom = (zoom * factor).coerceIn(ZOOM_RANGE.start, ZOOM_RANGE.endInclusive)
        val ratio = newZoom / zoom
        zoom = newZoom
        offset = PxPoint(offset.x + (before.midX - anchor.x) * (ratio - 1), offset.y + (before.midY - anchor.y) * (ratio - 1))
        clampOffset()
    }

    public fun pan(translation: PxPoint) {
        offset = PxPoint(offset.x + translation.x, offset.y + translation.y)
        clampOffset()
    }

    /** Pans just enough to keep [point] at least [margin] inside the view, on the sides where the picture is cut off. */
    public fun reveal(point: ScreenPoint, margin: Double) {
        val target = location(point)
        val size = scaledSize
        var shiftX = 0.0
        var shiftY = 0.0
        if (target.x < margin) shiftX = margin - target.x
        if (target.x > container.width - margin) shiftX = container.width - margin - target.x
        if (target.y < margin) shiftY = margin - target.y
        if (target.y > container.height - margin) shiftY = container.height - margin - target.y
        if (size.width <= container.width) shiftX = 0.0
        if (size.height <= container.height) shiftY = 0.0
        pan(PxPoint(shiftX, shiftY))
    }

    /** A picture larger than the view covers it; a smaller one can be moved around but stays fully visible. */
    public fun clampOffset() {
        val size = scaledSize
        val limitX = abs(size.width - container.width) / 2
        val limitY = abs(size.height - container.height) / 2
        // Adding 0.0 turns a negative zero into a plain zero so offsets compare equal.
        offset = PxPoint(offset.x.coerceIn(-limitX, limitX) + 0.0, offset.y.coerceIn(-limitY, limitY) + 0.0)
    }

    public companion object {
        public val ZOOM_RANGE: ClosedFloatingPointRange<Double> = 1.0..6.0
    }
}
