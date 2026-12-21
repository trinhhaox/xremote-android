package vn.xox.xremote.android.tailscale

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.IconTile
import vn.xox.xremote.android.ui.pressable
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.OnBrand
import vn.xox.xremote.android.ui.theme.Radius
import vn.xox.xremote.android.ui.theme.card
import vn.xox.xremote.android.ui.theme.warning

/**
 * Tailscale's state with its switch, or the way to install it. The card opens the help screen; the switch and the
 * install button open Tailscale itself ([onToggle]), because Android only lets Xremote open that app.
 */
@Composable
fun TailscaleCard(state: TailscaleState, onHelp: () -> Unit, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val tint = if (state == TailscaleState.OFF) colors.warning else colors.primary
    val (title, detail) = when (state) {
        TailscaleState.MISSING -> R.string.tailscale_state_missing to R.string.tailscale_detail_missing
        TailscaleState.OFF -> R.string.tailscale_state_off to R.string.tailscale_detail_off
        TailscaleState.ON -> R.string.tailscale_state_on to R.string.tailscale_detail_on
    }
    Row(
        modifier.fillMaxWidth().pressable(onHelp).background(colors.card, RoundedCornerShape(Radius.Card)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(
            when (state) {
                TailscaleState.MISSING -> Icons.Default.Download
                TailscaleState.OFF -> Icons.Default.CloudOff
                TailscaleState.ON -> Icons.Default.Hub
            },
            tint = tint,
        )
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = IosType.Headline)
            Text(stringResource(detail), style = IosType.Subheadline, color = colors.onSurfaceVariant)
        }
        if (state == TailscaleState.MISSING) {
            Text(
                stringResource(R.string.tailscale_install),
                style = IosType.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = OnBrand,
                modifier = Modifier.pressable(onToggle).background(colors.primary, CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
            )
        } else {
            // The switch shows the real state, which only changes when Tailscale itself does.
            Switch(
                checked = state == TailscaleState.ON,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(checkedTrackColor = colors.primary, checkedThumbColor = OnBrand),
            )
        }
    }
}
