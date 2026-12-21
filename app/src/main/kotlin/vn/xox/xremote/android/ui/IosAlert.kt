package vn.xox.xremote.android.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import vn.xox.xremote.android.ui.theme.IosType

/** An alert dialog set in the iOS text styles: a headline title over footnote-sized message text. */
@Composable
fun IosAlert(
    onDismiss: () -> Unit,
    confirmButton: @Composable () -> Unit,
    title: String? = null,
    message: String? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    content: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it, style = IosType.Headline) } },
        text = when {
            content != null -> content
            message != null -> { { Text(message, style = IosType.Footnote, color = MaterialTheme.colorScheme.onSurface) } }
            else -> null
        },
        confirmButton = confirmButton,
        dismissButton = dismissButton,
    )
}
