package vn.xox.xremote.android.hosts

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.IosTextField
import vn.xox.xremote.android.ui.PrimaryButton
import vn.xox.xremote.android.ui.SubScreen
import vn.xox.xremote.android.ui.cardStyle
import vn.xox.xremote.android.ui.pressable
import vn.xox.xremote.android.ui.scenes.QRScene
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.core.AccessToken
import vn.xox.xremote.core.ConnectionMode
import vn.xox.xremote.core.HostLink
import vn.xox.xremote.core.LinkParseError

/** Adds a computer by QR code or by typed address, with an optional LAN access code. */
@Composable
fun AddHostScreen(onScan: () -> Unit, onAdd: (HostLink) -> Unit, onBack: () -> Unit) {
    var address by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf<Int?>(null) }
    val parsed = remember(address) { runCatching { HostLink.parse(address) }.getOrNull() }
    val asksForCode = parsed != null && parsed.address.mode == ConnectionMode.DIRECT && parsed.token == null

    fun submit() {
        try {
            val link = HostLink.parse(address)
            val typedCode = code.trim()
            onAdd(if (link.token == null && typedCode.isNotEmpty() && link.address.mode == ConnectionMode.DIRECT) link.copy(token = AccessToken.normalize(typedCode)) else link)
        } catch (_: LinkParseError.InsecurePublicHost) {
            problem = R.string.err_insecure_host
        } catch (_: LinkParseError) {
            problem = R.string.err_invalid_address
        }
    }

    SubScreen(title = stringResource(R.string.add_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                ScanCard(onScan)
                AddressCard(
                    address = address,
                    onAddress = { address = it; problem = null },
                    code = code,
                    onCode = { code = it },
                    asksForCode = asksForCode,
                    problem = problem,
                    onSubmit = ::submit,
                )
                HelpCard()
            }
        }
    }
}

@Composable
private fun ScanCard(onScan: () -> Unit) {
    Column(Modifier.cardStyle(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        QRScene(Modifier.fillMaxWidth().height(124.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.add_scan_title), style = IosType.Title3, textAlign = TextAlign.Center)
            Text(
                stringResource(R.string.add_scan_body),
                style = IosType.Subheadline,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        PrimaryButton(stringResource(R.string.welcome_scan), onScan, icon = Icons.Default.QrCodeScanner)
    }
}

@Composable
private fun AddressCard(
    address: String,
    onAddress: (String) -> Unit,
    code: String,
    onCode: (String) -> Unit,
    asksForCode: Boolean,
    problem: Int?,
    onSubmit: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.cardStyle(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.add_or_type), style = IosType.Headline)
        IosTextField(
            value = address,
            onValueChange = onAddress,
            placeholder = stringResource(R.string.add_address_hint),
            isError = problem != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            trailing = {
                if (address.isEmpty()) {
                    Text(
                        stringResource(R.string.add_paste),
                        style = IosType.Subheadline.copy(fontWeight = FontWeight.Medium),
                        color = colors.primary,
                        modifier = Modifier.padding(end = 6.dp).pressable({ onAddress(pasted(context)) })
                            .background(colors.primary.copy(alpha = 0.15f), CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                } else {
                    IconButton(onClick = { onAddress("") }) {
                        Icon(Icons.Default.Cancel, contentDescription = stringResource(R.string.add_clear), tint = colors.onSurfaceVariant)
                    }
                }
            },
        )
        if (problem != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Error, contentDescription = null, tint = colors.error, modifier = Modifier.size(16.dp))
                Text(stringResource(problem), style = IosType.Subheadline, color = colors.error)
            }
        }
        if (asksForCode) {
            IosTextField(
                value = code,
                onValueChange = onCode,
                placeholder = stringResource(R.string.add_code_label),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            )
            Text(stringResource(R.string.add_code_hint), style = IosType.Footnote, color = colors.onSurfaceVariant)
        }
        if (address.isNotBlank()) PrimaryButton(stringResource(R.string.host_connect), onSubmit)
    }
}

@Composable
private fun HelpCard() {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val turn by animateFloatAsState(if (open) 90f else 0f, label = "disclosure")
    Column(Modifier.cardStyle(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.add_help_title), style = IosType.Headline, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.primary, modifier = Modifier.rotate(turn))
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HelpLine(Icons.Default.Hub, R.string.help_tailscale_title, R.string.help_tailscale_body)
                HelpLine(Icons.Default.Wifi, R.string.help_lan_title, R.string.help_lan_body)
            }
        }
    }
}

@Composable
private fun HelpLine(icon: ImageVector, title: Int, body: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.width(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(title), style = IosType.Subheadline.copy(fontWeight = FontWeight.SemiBold))
            Text(stringResource(body), style = IosType.Subheadline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun pasted(context: Context): String {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    return manager?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString().orEmpty().trim()
}
