package vn.xox.xremote.android.hosts

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.tailscale.TailscaleState
import vn.xox.xremote.android.ui.PrimaryButton
import vn.xox.xremote.android.ui.SecondaryButton
import vn.xox.xremote.android.ui.cardStyle
import vn.xox.xremote.android.ui.scenes.ComputerScene
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.core.ConnectionMode

enum class HostAction { CONNECT, TURN_ON_TAILSCALE, WAKE, RENAME, REMOVE }

/** From this font scale up the illustration makes way for the text, as at iOS accessibility sizes. */
internal const val ACCESSIBILITY_FONT_SCALE = 1.5f

/** One computer: its state at a glance and the one action that makes sense now. */
@Composable
fun HostCard(
    host: SavedHost,
    presence: Presence,
    tailscale: TailscaleState,
    onAction: (HostAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val needsTailscale = host.mode == ConnectionMode.TAILSCALE && tailscale != TailscaleState.ON
    val canWake = presence == Presence.MISSING && !host.lan.isNullOrEmpty()
    val showsScene = LocalDensity.current.fontScale < ACCESSIBILITY_FONT_SCALE
    Column(modifier.cardStyle(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (showsScene) ComputerScene(host.platform, isOn = presence == Presence.READY)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(host.name, style = IosType.Title3, maxLines = 2)
                PresenceLabel(presence)
                Details(host)
            }
            HostMenu(host.host, canWake, onAction)
        }
        MainButtons(presence, needsTailscale, tailscale, canWake, onAction)
    }
}

@Composable
private fun Details(host: SavedHost) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val mode = if (host.mode == ConnectionMode.TAILSCALE) R.string.host_mode_tailscale else R.string.host_mode_lan
        DetailLine(if (host.mode == ConnectionMode.TAILSCALE) Icons.Default.Hub else Icons.Default.Wifi, stringResource(mode))
        host.lastConnectedMillis?.let { last ->
            val now = System.currentTimeMillis()
            val relative = if (now - last < DateUtils.MINUTE_IN_MILLIS) {
                stringResource(R.string.time_just_now)
            } else {
                DateUtils.getRelativeTimeSpanString(last, now, DateUtils.MINUTE_IN_MILLIS).toString()
            }
            DetailLine(Icons.Default.Schedule, stringResource(R.string.host_last_used, relative))
        }
    }
}

@Composable
private fun DetailLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Text(text, style = IosType.Footnote, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HostMenu(address: String, canWake: Boolean, onAction: (HostAction) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    // The button is 44 dp for the thumb but its dots sit at the corner of the card, as on iOS.
    Box(Modifier.offset(x = 12.dp, y = (-10).dp)) {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Default.MoreHoriz, contentDescription = stringResource(R.string.host_options), tint = colors.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(address, style = IosType.Caption, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            MenuItem(R.string.host_rename, Icons.Default.Edit) { open = false; onAction(HostAction.RENAME) }
            if (canWake) MenuItem(R.string.host_wake, Icons.Default.PowerSettingsNew) { open = false; onAction(HostAction.WAKE) }
            MenuItem(R.string.host_remove, Icons.Default.Delete, destructive = true) { open = false; onAction(HostAction.REMOVE) }
        }
    }
}

@Composable
private fun MenuItem(text: Int, icon: ImageVector, destructive: Boolean = false, onClick: () -> Unit) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    DropdownMenuItem(
        text = { Text(stringResource(text), style = IosType.Body, color = color) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = color) },
        onClick = onClick,
    )
}

@Composable
private fun MainButtons(
    presence: Presence,
    needsTailscale: Boolean,
    tailscale: TailscaleState,
    canWake: Boolean,
    onAction: (HostAction) -> Unit,
) {
    when {
        presence == Presence.MISSING && needsTailscale -> {
            val missing = tailscale == TailscaleState.MISSING
            PrimaryButton(
                stringResource(if (missing) R.string.tailscale_install else R.string.tailscale_open),
                onClick = { onAction(HostAction.TURN_ON_TAILSCALE) },
                icon = if (missing) Icons.Default.Download else Icons.Default.PowerSettingsNew,
            )
        }
        presence == Presence.READY -> PrimaryButton(stringResource(R.string.host_connect), { onAction(HostAction.CONNECT) }, icon = Icons.Default.AdsClick)
        presence == Presence.CHECKING -> SecondaryButton(stringResource(R.string.host_connect), { onAction(HostAction.CONNECT) })
        else -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (canWake) {
                SecondaryButton(stringResource(R.string.host_wake), { onAction(HostAction.WAKE) }, Modifier.weight(1f), Icons.Default.PowerSettingsNew)
            }
            SecondaryButton(stringResource(R.string.host_retry), { onAction(HostAction.CONNECT) }, Modifier.weight(1f), Icons.Default.Refresh)
        }
    }
}
