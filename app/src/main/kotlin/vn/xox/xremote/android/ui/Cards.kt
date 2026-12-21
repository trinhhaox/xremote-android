package vn.xox.xremote.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.ui.theme.Radius
import vn.xox.xremote.android.ui.theme.card

/** The iOS card: 22 pt corners on the grouped-list card colour, 18 pt of padding. */
@Composable
fun Modifier.cardStyle(padding: Dp = 18.dp): Modifier =
    fillMaxWidth().background(MaterialTheme.colorScheme.card, RoundedCornerShape(Radius.Card)).padding(padding)

/** A symbol on a small rounded tile tinted with [tint], as on settings rows and welcome steps. */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 42.dp,
    corner: Dp = Radius.Tile,
    iconSize: Dp = 22.dp,
    tintAlpha: Float = 0.15f,
) {
    Box(
        modifier.size(size).background(tint.copy(alpha = tintAlpha), RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize)) }
}
