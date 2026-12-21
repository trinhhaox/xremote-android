package vn.xox.xremote.android.transfer

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowCircleDown
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.pressable
import vn.xox.xremote.android.ui.theme.IosType

/** Offers files copied on the computer, and shows the transfer in progress. */
@Composable
internal fun TransferBanner(transfers: FileTransfers, onShowList: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val offered = transfers.offered
    val active = transfers.active
    if (offered.isEmpty() && active == null) return
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.padding(horizontal = 16.dp).background(Color.Black.copy(alpha = 0.7f), shape)) {
        if (offered.isNotEmpty()) {
            Row(
                Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Default.ContentPaste, contentDescription = null, tint = colors.primary)
                Column(Modifier.weight(1f, fill = false)) {
                    Text(
                        if (offered.size == 1) offered.first().safeName
                        else pluralStringResource(R.plurals.session_transfer_copied, offered.size, offered.size),
                        style = IosType.Subheadline, color = Color.White, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
                    )
                    val total = offered.sumOf { it.size.coerceAtLeast(0) }
                    Text(Formatter.formatShortFileSize(context, total), style = IosType.Caption, color = Color.White.copy(alpha = 0.6f))
                }
                Text(
                    stringResource(R.string.session_transfer_download),
                    style = IosType.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.Black,
                    modifier = Modifier.pressable(transfers::fetchOffered).background(colors.primary, CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
                )
                IconButton(onClick = transfers::dismissOffer) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.session_transfer_dismiss), tint = Color.White.copy(alpha = 0.6f))
                }
            }
        } else if (active != null) {
            Row(
                Modifier.pressable(onShowList).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(if (active.isUpload) Icons.Default.ArrowCircleUp else Icons.Default.ArrowCircleDown, contentDescription = null, tint = colors.primary)
                Text(active.name, style = IosType.Subheadline, color = Color.White, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, modifier = Modifier.weight(1f, fill = false))
                (active.state as? TransferState.Running)?.let {
                    LinearProgressIndicator(progress = { it.fraction.toFloat() }, modifier = Modifier.width(80.dp), color = colors.primary, trackColor = Color.White.copy(alpha = 0.2f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TransferListSheet(transfers: FileTransfers, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var toSave by remember { mutableStateOf<File?>(null) }
    var saveFailed by remember { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val file = toSave
        toSave = null
        if (uri == null || file == null) return@rememberLauncherForActivityResult
        scope.launch {
            saveFailed = try {
                withContext(Dispatchers.IO) {
                    val sink = context.contentResolver.openOutputStream(uri) ?: throw IOException("Cannot write $uri")
                    sink.use { out -> file.inputStream().use { it.copyTo(out) } }
                }
                false
            } catch (_: IOException) {
                true
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = transfers::clearFinished, enabled = transfers.items.any { it.state.isFinished }) {
                Text(stringResource(R.string.session_transfer_clear), style = IosType.Subheadline)
            }
            Text(stringResource(R.string.session_transfer_title), style = IosType.Headline, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done), style = IosType.Body.copy(fontWeight = FontWeight.SemiBold)) }
        }
        if (saveFailed) {
            Text(stringResource(R.string.session_transfer_save_failed), color = MaterialTheme.colorScheme.error, style = IosType.Subheadline, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (transfers.items.isEmpty()) EmptyTransfers()
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            items(transfers.items, key = { it.id }) { item ->
                TransferRow(item) { file ->
                    toSave = file
                    saver.launch(file.name)
                }
            }
        }
    }
}

@Composable
private fun EmptyTransfers() {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Default.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
        Text(stringResource(R.string.session_transfer_empty_title), style = IosType.Title2, textAlign = TextAlign.Center)
        Text(stringResource(R.string.session_transfer_empty), style = IosType.Subheadline, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun TransferIcon(item: TransferItem) {
    val colors = MaterialTheme.colorScheme
    val (icon, tint) = when (item.state) {
        TransferState.Waiting -> Icons.Default.Schedule to colors.onSurfaceVariant
        is TransferState.Running -> (if (item.isUpload) Icons.Default.ArrowCircleUp else Icons.Default.ArrowCircleDown) to colors.primary
        is TransferState.Done -> Icons.Default.CheckCircle to colors.primary
        TransferState.Failed -> Icons.Default.Error to colors.error
    }
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(32.dp))
}

@Composable
private fun TransferRow(item: TransferItem, onSave: (File) -> Unit) {
    val state = item.state
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TransferIcon(item)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.name, style = IosType.Body, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            when (state) {
                TransferState.Waiting -> Text(stringResource(R.string.session_transfer_waiting), style = IosType.Caption, color = secondary)
                is TransferState.Running -> LinearProgressIndicator(progress = { state.fraction.toFloat() }, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
                is TransferState.Done -> Text(
                    stringResource(if (item.isUpload) R.string.session_transfer_sent else R.string.session_transfer_received),
                    style = IosType.Caption, color = secondary,
                )
                TransferState.Failed -> Text(stringResource(R.string.session_transfer_failed), style = IosType.Caption, color = MaterialTheme.colorScheme.error)
            }
        }
        if (state is TransferState.Done && state.file != null) {
            IconButton(onClick = { onSave(state.file) }) {
                Icon(Icons.Default.SaveAlt, contentDescription = stringResource(R.string.session_transfer_save), tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
