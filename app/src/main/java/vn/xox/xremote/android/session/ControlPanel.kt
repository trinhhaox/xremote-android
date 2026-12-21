package vn.xox.xremote.android.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.settings.PointerMode
import vn.xox.xremote.android.ui.SecondaryButton
import vn.xox.xremote.android.ui.SegmentedPicker
import vn.xox.xremote.android.ui.pressable
import vn.xox.xremote.android.ui.theme.IosType

internal enum class PanelAction { PASTE, FILES, PHOTOS, TRANSFERS, GUIDE, DISCONNECT }

private val PanelColor = Color(0xFF1C1C1E).copy(alpha = 0.94f)
private val Yellow = Color(0xFFFFD60A)
private val Orange = Color(0xFFFF9F0A)

/**
 * Stands in for iOS's dark blur material: translucent grey, so controls stay visible over a black screen and
 * still let a bright picture show through (plain translucent black vanishes on black).
 */
internal val SessionGlass = Color(0xFF4A4A4E).copy(alpha = 0.6f)

/** The two buttons that stay on the remote screen; everything else is in the panel. */
@Composable
internal fun ControlBar(onKeyboard: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.background(SessionGlass, CircleShape).border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BarButton(Icons.Default.Keyboard, stringResource(R.string.session_keyboard), onKeyboard)
        BarButton(Icons.Default.Apps, stringResource(R.string.session_more), onMore)
    }
}

@Composable
private fun BarButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).pressable(onClick).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

/** Every session control, each with its name, growing out of the control bar. */
@Composable
internal fun ControlPanel(
    session: RemoteSession,
    showsMouse: Boolean,
    onShowsMouse: (Boolean) -> Unit,
    pointerMode: PointerMode,
    onPointerMode: (PointerMode) -> Unit,
    showsStatistics: Boolean,
    onShowsStatistics: (Boolean) -> Unit,
    perform: (PanelAction) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(28.dp)
    Box(modifier.background(PanelColor, shape).border(1.dp, Color.White.copy(alpha = 0.12f), shape)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Header(session, onClose)
            val tiles = listOf(
                Tile(Icons.Default.ContentPaste, R.string.session_panel_paste, null) { perform(PanelAction.PASTE) },
                Tile(Icons.Default.Folder, R.string.session_panel_files, null) { perform(PanelAction.FILES) },
                Tile(Icons.Default.Photo, R.string.session_panel_photos, null) { perform(PanelAction.PHOTOS) },
                Tile(Icons.Default.Inbox, R.string.session_panel_transfers, null) { perform(PanelAction.TRANSFERS) },
                Tile(Icons.Default.Mouse, R.string.session_panel_mouse, showsMouse) { onShowsMouse(!showsMouse) },
                Tile(if (session.isSoundOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, R.string.session_panel_sound, session.isSoundOn) { session.toggleSound() },
                Tile(Icons.Default.MonitorHeart, R.string.session_panel_stats, showsStatistics) { onShowsStatistics(!showsStatistics) },
                Tile(Icons.Default.PanTool, R.string.session_panel_guide, null) { perform(PanelAction.GUIDE) },
            )
            for (row in tiles.chunked(TILES_PER_ROW)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (tile in row) TileButton(tile, Modifier.weight(1f))
                    repeat(TILES_PER_ROW - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            SegmentedPicker(
                options = listOf(PointerMode.TRACKPAD to stringResource(R.string.mode_trackpad), PointerMode.TOUCH to stringResource(R.string.mode_touch)),
                selected = pointerMode,
                onSelect = onPointerMode,
            )
            session.status?.displays?.takeIf { it.size > 1 }?.let { displays ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.DesktopWindows, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.session_panel_display), style = IosType.Subheadline, color = Color.White)
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
                        for (display in displays) DisplayChip(display.name, display.id == session.displayId) { session.show(display) }
                    }
                }
            }
            SecondaryButton(
                stringResource(R.string.session_panel_disconnect), { perform(PanelAction.DISCONNECT) },
                icon = Icons.Default.Cancel, destructive = true, onDark = true,
            )
        }
    }
}

@Composable
private fun DisplayChip(name: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        name,
        style = IosType.Footnote,
        color = if (selected) Color.Black else Color.White,
        maxLines = 1,
        modifier = Modifier.pressable(onClick).background(if (selected) colors.primary else Color.White.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 7.dp).semantics { this.selected = selected },
    )
}

@Composable
private fun Header(session: RemoteSession, onClose: () -> Unit) {
    Row(Modifier.padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(session.hostName, style = IosType.Headline, color = Color.White, maxLines = 1)
            Quality(session.statistics.roundTripMilliseconds)
        }
        Box(Modifier.size(44.dp).pressable(onClick = onClose), contentAlignment = Alignment.Center) {
            Box(Modifier.size(32.dp).background(Color.White.copy(alpha = 0.12f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.Close, contentDescription = stringResource(R.string.session_panel_collapse),
                    tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun Quality(delay: Int?) {
    val secondary = Color.White.copy(alpha = 0.6f)
    if (delay == null) {
        Text(stringResource(R.string.session_quality_measuring), style = IosType.Caption, color = secondary)
        return
    }
    val (text, color) = when {
        delay < GOOD_MILLIS -> R.string.session_quality_good to MaterialTheme.colorScheme.primary
        delay < MEDIUM_MILLIS -> R.string.session_quality_medium to Yellow
        else -> R.string.session_quality_slow to Orange
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text("${stringResource(text)} · $delay ms", style = IosType.Caption, color = secondary)
    }
}

private class Tile(val icon: ImageVector, val label: Int, val isOn: Boolean?, val onClick: () -> Unit)

@Composable
private fun TileButton(tile: Tile, modifier: Modifier) {
    val on = tile.isOn == true
    Column(
        modifier.pressable(tile.onClick).semantics { selected = on },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(52.dp)
                .background(if (on) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(tile.icon, contentDescription = null, tint = if (on) Color.Black else Color.White, modifier = Modifier.size(24.dp)) }
        Text(stringResource(tile.label), style = IosType.Caption, color = Color.White, textAlign = TextAlign.Center, maxLines = 2)
    }
}

private const val TILES_PER_ROW = 4
private const val GOOD_MILLIS = 80
private const val MEDIUM_MILLIS = 200
