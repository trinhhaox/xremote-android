package vn.xox.xremote.android.hosts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdsClick
import androidx.compose.material.icons.filled.DesktopMac
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.IconTile
import vn.xox.xremote.android.ui.PrimaryButton
import vn.xox.xremote.android.ui.SecondaryButton
import vn.xox.xremote.android.ui.cardStyle
import vn.xox.xremote.android.ui.scenes.LinkScene
import vn.xox.xremote.android.ui.scenes.LinkStyle
import vn.xox.xremote.android.ui.theme.IosType

/** Shown until the first computer is added: what to do, in three steps. */
@Composable
fun WelcomeContent(onScan: () -> Unit, onType: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        LinkScene(LinkStyle.Flowing(MaterialTheme.colorScheme.primary), platform = "macos", modifier = Modifier.padding(top = 12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.welcome_title), style = IosType.Title, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.welcome_subtitle),
                style = IosType.Body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.cardStyle(), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Step(Icons.Default.DesktopMac, R.string.welcome_step1_title, R.string.welcome_step1_body)
            Step(Icons.Default.QrCodeScanner, R.string.welcome_step2_title, R.string.welcome_step2_body)
            Step(Icons.Default.AdsClick, R.string.welcome_step3_title, R.string.welcome_step3_body)
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(stringResource(R.string.welcome_scan), onScan, icon = Icons.Default.QrCodeScanner)
            SecondaryButton(stringResource(R.string.welcome_type), onType)
        }
    }
}

@Composable
private fun Step(icon: ImageVector, title: Int, body: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        IconTile(icon, tintAlpha = 0.14f)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = IosType.Headline)
            Text(stringResource(body), style = IosType.Subheadline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
