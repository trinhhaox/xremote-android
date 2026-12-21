package vn.xox.xremote.android.ui.scenes

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import vn.xox.xremote.android.ui.rememberReduceMotion

/**
 * A drawing that repeats every [periodSeconds]. [draw] works in dp (the unit the iOS drawings use in points) and
 * receives the size in dp and the loop position 0..1. With animations off it stays at the moment [still].
 */
@Composable
fun LoopingScene(
    periodSeconds: Double,
    still: Double,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    draw: DrawScope.(size: Size, time: Double) -> Unit,
) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { mutableDoubleStateOf(still) }
    LaunchedEffect(reduceMotion, paused, periodSeconds, still) {
        if (reduceMotion) {
            progress.doubleValue = still
        } else if (!paused) {
            val start = withFrameNanos { it }
            while (true) {
                withFrameNanos { now ->
                    progress.doubleValue = ((now - start) / NANOS_PER_SECOND / periodSeconds) % 1.0
                }
            }
        }
    }
    val density = LocalDensity.current.density
    Canvas(modifier) {
        val time = progress.doubleValue
        scale(density, density, Offset.Zero) { draw(Size(size.width / density, size.height / density), time) }
    }
}

private const val NANOS_PER_SECOND = 1_000_000_000.0
