package vn.xox.xremote.android.hosts

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import vn.xox.xremote.android.ui.IosAlert
import vn.xox.xremote.android.ui.theme.IosType

/** The questions and answers the computer list can show. */
sealed interface HostDialog {
    val host: SavedHost

    data class Rename(override val host: SavedHost) : HostDialog
    data class Remove(override val host: SavedHost) : HostDialog
    data class Waking(override val host: SavedHost) : HostDialog
}

@Composable
fun HostDialogs(dialog: HostDialog?, actions: HostListActions, onDismiss: () -> Unit) {
    when (dialog) {
        null -> Unit
        is HostDialog.Rename -> RenameDialog(dialog.host, onSave = { actions.onRename(dialog.host, it) }, onDismiss = onDismiss)
        is HostDialog.Remove -> IosAlert(
            onDismiss = onDismiss,
            title = stringResource(R.string.remove_title),
            message = stringResource(R.string.remove_message, dialog.host.name),
            confirmButton = {
                TextButton(onClick = { actions.onRemove(dialog.host); onDismiss() }) {
                    Text(stringResource(R.string.host_remove), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
        )
        is HostDialog.Waking -> WakeDialog(dialog.host, actions, onDismiss)
    }
}

@Composable
private fun RenameDialog(host: SavedHost, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember(host.id) { mutableStateOf(host.name) }
    IosAlert(
        onDismiss = onDismiss,
        title = stringResource(R.string.host_rename),
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name); onDismiss() }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.rename_label)) },
            singleLine = true,
        )
    }
}

@Composable
private fun WakeDialog(host: SavedHost, actions: HostListActions, onDismiss: () -> Unit) {
    var result by remember(host.id) { mutableStateOf<WakeResult?>(null) }
    LaunchedEffect(host.id) { result = actions.onWake(host) }
    val message = when (result) {
        null -> null
        WakeResult.NO_HELPER -> R.string.wake_no_helper
        WakeResult.SENT -> R.string.wake_sent
        WakeResult.FAILED -> R.string.wake_failed
    }
    IosAlert(
        onDismiss = onDismiss,
        title = stringResource(R.string.wake_title),
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) } },
    ) {
        if (message == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.wake_sending), style = IosType.Footnote)
            }
        } else {
            Text(stringResource(message), style = IosType.Footnote)
        }
    }
}
