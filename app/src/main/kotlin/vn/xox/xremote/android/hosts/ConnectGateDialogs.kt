package vn.xox.xremote.android.hosts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.session.CodeEntry
import vn.xox.xremote.android.ui.IosAlert
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.settings.AppSettings
import vn.xox.xremote.core.ConnectionMode

/**
 * The dialogs that stand between "Connect" and a session. Calls [onReady] once the host accepts this device and
 * [onCancel] when the user backs out.
 */
@Composable
fun ConnectGate(host: SavedHost, store: HostStore, settings: AppSettings, onReady: () -> Unit, onCancel: () -> Unit) {
    val checks = remember(host.id) { ConnectChecks(store, host) }
    var step by remember(host.id) {
        mutableStateOf<GateStep>(
            when {
                host.mode == ConnectionMode.TAILSCALE -> GateStep.Ready
                settings.acceptedPlainNetwork -> GateStep.Checking
                else -> GateStep.Consent
            },
        )
    }
    LaunchedEffect(host.id, step) {
        when (val current = step) {
            GateStep.Checking -> step = checks.preflight()
            is GateStep.Submitting -> step = checks.signIn(current.code)
            GateStep.Ready -> onReady()
            else -> Unit
        }
    }
    when (val current = step) {
        GateStep.Consent -> ConsentDialog(
            onContinue = { settings.acceptedPlainNetwork = true; step = GateStep.Checking },
            onCancel = onCancel,
        )
        GateStep.Checking, is GateStep.Submitting -> ProgressDialog(onCancel)
        is GateStep.Code -> CodeDialog(current.wasWrong, onSubmit = { step = GateStep.Submitting(it) }, onCancel = onCancel)
        is GateStep.Failed -> FailedDialog(current, onRetry = { step = GateStep.Checking }, onCancel = onCancel)
        GateStep.Ready -> Unit
    }
}

@Composable
private fun ConsentDialog(onContinue: () -> Unit, onCancel: () -> Unit) {
    IosAlert(
        onDismiss = onCancel,
        title = stringResource(R.string.gate_lan_title),
        message = stringResource(R.string.gate_lan_body),
        confirmButton = { TextButton(onClick = onContinue) { Text(stringResource(R.string.gate_continue)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun ProgressDialog(onCancel: () -> Unit) {
    IosAlert(
        onDismiss = onCancel,
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.common_cancel)) } },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.gate_checking), style = IosType.Body)
        }
    }
}

@Composable
private fun CodeDialog(wasWrong: Boolean, onSubmit: (String) -> Unit, onCancel: () -> Unit) {
    IosAlert(
        onDismiss = onCancel,
        title = stringResource(R.string.session_code_title),
        confirmButton = {},
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.common_cancel)) } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.session_code_detail), style = IosType.Footnote, color = MaterialTheme.colorScheme.onSurfaceVariant)
            CodeEntry(wasWrong, onSubmit)
        }
    }
}

@Composable
private fun FailedDialog(failed: GateStep.Failed, onRetry: () -> Unit, onCancel: () -> Unit) {
    IosAlert(
        onDismiss = onCancel,
        title = stringResource(R.string.gate_failed_title),
        message = failed.seconds?.let { stringResource(failed.message, it) } ?: stringResource(failed.message),
        confirmButton = { TextButton(onClick = onRetry) { Text(stringResource(R.string.host_retry)) } },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.common_close)) } },
    )
}
