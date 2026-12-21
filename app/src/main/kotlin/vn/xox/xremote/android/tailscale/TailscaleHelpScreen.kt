package vn.xox.xremote.android.tailscale

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.PrimaryButton
import vn.xox.xremote.android.ui.SubScreen
import vn.xox.xremote.android.ui.cardStyle
import vn.xox.xremote.android.ui.scenes.LinkScene
import vn.xox.xremote.android.ui.scenes.LinkStyle
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.warning

/** Opens Tailscale (or the store page to install it) and explains the quick settings tile. */
@Composable
fun TailscaleHelpScreen(tailscale: TailscaleControl, onBack: () -> Unit) {
    SubScreen(title = stringResource(R.string.tailscale_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val state = tailscale.state
            val colors = MaterialTheme.colorScheme
            Column(Modifier.widthIn(max = 520.dp).cardStyle(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                LinkScene(
                    when (state) {
                        TailscaleState.ON -> LinkStyle.Flowing(colors.primary)
                        TailscaleState.OFF -> LinkStyle.Stopped(Icons.Default.PowerSettingsNew, colors.warning)
                        TailscaleState.MISSING -> LinkStyle.Stopped(Icons.Default.Download, colors.warning)
                    },
                    platform = "macos",
                    backdrop = colors.surfaceContainerHigh,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val title = when (state) {
                        TailscaleState.ON -> R.string.tailscale_state_on
                        TailscaleState.OFF -> R.string.tailscale_state_off
                        TailscaleState.MISSING -> R.string.tailscale_state_missing
                    }
                    Text(stringResource(title), style = IosType.Title3, textAlign = TextAlign.Center)
                    Text(
                        stringResource(R.string.tailscale_help_hint),
                        style = IosType.Subheadline,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                if (state == TailscaleState.MISSING) {
                    PrimaryButton(stringResource(R.string.tailscale_install), tailscale::openOrInstall, icon = Icons.Default.Download)
                } else {
                    PrimaryButton(stringResource(R.string.tailscale_open), tailscale::openOrInstall, icon = Icons.AutoMirrored.Filled.OpenInNew)
                }
            }
            Column(Modifier.widthIn(max = 520.dp).cardStyle(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.tailscale_tile_title), style = IosType.Headline)
                Text(stringResource(R.string.tailscale_tile_body), style = IosType.Subheadline, color = colors.onSurfaceVariant)
            }
        }
    }
}
