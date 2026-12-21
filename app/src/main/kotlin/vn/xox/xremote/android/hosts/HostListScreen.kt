package vn.xox.xremote.android.hosts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import vn.xox.xremote.android.R
import vn.xox.xremote.android.guide.GestureScene
import vn.xox.xremote.android.guide.ScreenGesture
import vn.xox.xremote.android.tailscale.TailscaleCard
import vn.xox.xremote.android.tailscale.TailscaleState
import vn.xox.xremote.android.ui.pressable
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.Radius
import vn.xox.xremote.android.ui.theme.card
import vn.xox.xremote.core.ConnectionMode

/** What the list screen asks its owner to do. */
class HostListActions(
    val onConnect: (SavedHost) -> Unit,
    val onScan: () -> Unit,
    val onType: () -> Unit,
    val onSettings: () -> Unit,
    val onGuide: () -> Unit,
    val onTailscale: () -> Unit,
    val onTurnOnTailscale: () -> Unit,
    val onRename: (SavedHost, String) -> Unit,
    val onRemove: (SavedHost) -> Unit,
    val onWake: suspend (SavedHost) -> WakeResult,
    val onRefresh: suspend () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HostListScreen(
    hosts: List<SavedHost>,
    presence: Map<String, Presence>,
    tailscale: TailscaleState,
    actions: HostListActions,
) {
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<HostDialog?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Header(showsTitle = hosts.isNotEmpty(), onSettings = actions.onSettings)
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = {
                        scope.launch {
                            refreshing = true
                            try { actions.onRefresh() } finally { refreshing = false }
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    if (hosts.isEmpty()) {
                        EmptyState(tailscale, actions)
                    } else {
                        HostColumn(hosts, presence, tailscale, actions) { dialog = it }
                    }
                }
            }
            if (hosts.isNotEmpty()) AddButton(actions.onType, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
        }
    }
    HostDialogs(dialog, actions, onDismiss = { dialog = null })
}

/** The large "Computers" title (only once there is a computer) and the settings button. */
@Composable
private fun Header(showsTitle: Boolean, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (showsTitle) stringResource(R.string.hosts_title) else "",
            style = IosType.LargeTitle,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onSettings) {
            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings_title), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** A floating capsule at the bottom, as on iOS. */
@Composable
private fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.heightIn(min = 50.dp).shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.2f))
            .background(colors.card.copy(alpha = 0.96f), CircleShape)
            .border(1.dp, colors.onSurface.copy(alpha = 0.1f), CircleShape)
            .pressable(onClick).padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Default.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        Text(stringResource(R.string.hosts_add), style = IosType.Body.copy(fontWeight = FontWeight.SemiBold), color = colors.primary)
    }
}

@Composable
private fun EmptyState(tailscale: TailscaleState, actions: HostListActions) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            WelcomeContent(onScan = actions.onScan, onType = actions.onType)
            TailscaleCard(tailscale, actions.onTailscale, actions.onTurnOnTailscale)
        }
    }
}

@Composable
private fun HostColumn(
    hosts: List<SavedHost>,
    presence: Map<String, Presence>,
    tailscale: TailscaleState,
    actions: HostListActions,
    showDialog: (HostDialog) -> Unit,
) {
    val sorted = hosts.sortedByDescending { it.lastConnectedMillis ?: Long.MIN_VALUE }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (hosts.any { it.mode == ConnectionMode.TAILSCALE }) {
                item(key = "tailscale") { TailscaleCard(tailscale, actions.onTailscale, actions.onTurnOnTailscale) }
            }
            items(sorted, key = { it.id }) { host ->
                HostCard(host, presence[host.id] ?: Presence.CHECKING, tailscale, { action ->
                    when (action) {
                        HostAction.CONNECT -> actions.onConnect(host)
                        HostAction.TURN_ON_TAILSCALE -> actions.onTurnOnTailscale()
                        HostAction.WAKE -> showDialog(HostDialog.Waking(host))
                        HostAction.RENAME -> showDialog(HostDialog.Rename(host))
                        HostAction.REMOVE -> showDialog(HostDialog.Remove(host))
                    }
                })
            }
            item(key = "guide") { GuideCard(actions.onGuide) }
        }
    }
}

/** The way into the gesture guide: a zoom picture, the title and a chevron. */
@Composable
private fun GuideCard(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val showsScene = LocalDensity.current.fontScale < ACCESSIBILITY_FONT_SCALE
    Row(
        Modifier.fillMaxWidth().pressable(onClick).background(colors.card, RoundedCornerShape(Radius.Card)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (showsScene) GestureScene(ScreenGesture.ZOOM, Modifier.size(104.dp, 72.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(R.string.guide_title), style = IosType.Headline)
            Text(stringResource(R.string.guide_card_detail), style = IosType.Subheadline, color = colors.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
    }
}
