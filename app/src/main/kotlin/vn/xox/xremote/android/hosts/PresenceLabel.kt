package vn.xox.xremote.android.hosts

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.rememberReduceMotion
import vn.xox.xremote.android.ui.theme.IosType

/** "Ready" with a pulsing dot, a spinner while checking, or a moon when the computer is away. */
@Composable
internal fun PresenceLabel(presence: Presence) {
    val colors = MaterialTheme.colorScheme
    val color = if (presence == Presence.READY) colors.primary else colors.onSurfaceVariant
    val text = when (presence) {
        Presence.CHECKING -> R.string.presence_checking
        Presence.READY -> R.string.presence_ready
        Presence.MISSING -> R.string.presence_missing
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            when (presence) {
                Presence.CHECKING -> CircularProgressIndicator(Modifier.size(12.dp), color = color, strokeWidth = 1.5.dp)
                Presence.MISSING -> Icon(Icons.Default.Bedtime, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
                Presence.READY -> ReadyDot(color)
            }
        }
        Text(stringResource(text), style = IosType.Subheadline.copy(fontWeight = FontWeight.Medium), color = color)
    }
}

@Composable
private fun ReadyDot(color: Color) {
    if (!rememberReduceMotion()) {
        val pulse by rememberInfiniteTransition(label = "ready").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearOutSlowInEasing), RepeatMode.Restart),
            label = "pulse",
        )
        Box(Modifier.size(9.dp).scale(1f + 1.4f * pulse).alpha(0.5f * (1f - pulse)).background(color, CircleShape))
    }
    Box(Modifier.size(9.dp).background(color, CircleShape))
}
