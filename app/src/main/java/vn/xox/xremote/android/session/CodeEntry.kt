package vn.xox.xremote.android.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.PrimaryButton
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.fill

/**
 * Six boxes filled by one invisible text field. Sends the code by itself when the last box is filled. Older hosts
 * may use a longer code, so a switch turns the boxes into a plain field with a Connect button.
 */
@Composable
internal fun CodeEntry(wasWrong: Boolean, onSubmit: (String) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    var isLong by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val trimmed = code.trim()
    fun submit() {
        if (trimmed.isEmpty()) return
        onSubmit(trimmed)
        code = ""
    }
    LaunchedEffect(isLong) { focus.requestFocus() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (isLong) {
            LongField(code, { code = it.take(MAX_LONG_LENGTH) }, ::submit, focus)
        } else {
            Boxes(code, wasWrong, isFocused, focus, { isFocused = it }) { text ->
                val clean = text.uppercase().filter { it.isAscii() && it.isLetterOrDigit() }.take(CODE_LENGTH)
                code = clean
                if (clean.length == CODE_LENGTH) {
                    onSubmit(clean)
                    code = ""
                }
            }
        }
        if (wasWrong && code.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Error, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.session_code_wrong), style = IosType.Subheadline, color = MaterialTheme.colorScheme.error)
            }
        }
        if (isLong) PrimaryButton(stringResource(R.string.session_code_submit), ::submit, enabled = trimmed.isNotEmpty())
        TextButton(onClick = { code = ""; isLong = !isLong }, modifier = Modifier.heightIn(min = 44.dp)) {
            Text(stringResource(if (isLong) R.string.session_code_short else R.string.session_code_long), style = IosType.Subheadline)
        }
    }
}

@Composable
private fun Boxes(
    code: String,
    wasWrong: Boolean,
    isFocused: Boolean,
    focus: FocusRequester,
    onFocus: (Boolean) -> Unit,
    onChange: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.session_code_hint)
    Box(Modifier.widthIn(max = 328.dp).fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (index in 0 until CODE_LENGTH) {
                val border = when {
                    index == code.length && isFocused -> colors.primary
                    wasWrong && code.isEmpty() -> colors.error.copy(alpha = 0.7f)
                    else -> Color.Transparent
                }
                Box(
                    Modifier.weight(1f).height(58.dp).background(colors.fill, RoundedCornerShape(13.dp)).border(2.dp, border, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(code.getOrNull(index)?.toString().orEmpty(), style = IosType.Title2.copy(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace))
                }
            }
        }
        BasicTextField(
            value = code,
            onValueChange = onChange,
            modifier = Modifier.matchParentSize().focusRequester(focus).onFocusChanged { onFocus(it.isFocused) }.semantics { contentDescription = label },
            textStyle = IosType.Body.copy(color = Color.Transparent),
            cursorBrush = SolidColor(Color.Transparent),
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done, autoCorrectEnabled = false),
        )
    }
}

@Composable
private fun LongField(code: String, onChange: (String) -> Unit, onSubmit: () -> Unit, focus: FocusRequester) {
    BasicTextField(
        value = code,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).focusRequester(focus),
        textStyle = IosType.Title3.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        decorationBox = { field ->
            Box(Modifier.fillMaxWidth().heightIn(min = 54.dp).background(MaterialTheme.colorScheme.fill, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                if (code.isEmpty()) Text(stringResource(R.string.session_code_hint), style = IosType.Body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                field()
            }
        },
    )
}

private fun Char.isAscii() = code < ASCII_LIMIT

private fun Modifier.matchParentSize(): Modifier = fillMaxWidth().height(58.dp).padding(0.dp)

private const val ASCII_LIMIT = 128
private const val CODE_LENGTH = 6

/** Older hosts may use a longer code; the host normalizes the short form only. */
private const val MAX_LONG_LENGTH = 64
