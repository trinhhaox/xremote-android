package vn.xox.xremote.android.ui.scenes

import androidx.compose.ui.geometry.Offset

/** Easing helpers of the iOS illustrations. */
object Motion {
    /** 0 before [start], 1 after [end], eased in between. */
    fun ease(progress: Double, start: Double, end: Double): Double {
        val x = ((progress - start) / (end - start)).coerceIn(0.0, 1.0)
        return x * x * (3 - 2 * x)
    }

    /** Rises over `start..<start + ramp`, stays, then falls over the last [ramp] before [end]. */
    fun hold(progress: Double, start: Double, end: Double, ramp: Double = 0.05): Double =
        ease(progress, start, start + ramp) * (1 - ease(progress, end - ramp, end))

    fun mix(a: Offset, b: Offset, amount: Double): Offset =
        Offset(a.x + (b.x - a.x) * amount.toFloat(), a.y + (b.y - a.y) * amount.toFloat())
}
