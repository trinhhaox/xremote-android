package vn.xox.xremote.android.input

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.xox.xremote.android.R
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.fill
import vn.xox.xremote.core.KeyModifiers

/** Keys the soft keyboard lacks. Modifiers stay on until the next key. */
@Composable
internal fun KeyBar(composer: TextComposer, platform: String, modifier: Modifier = Modifier) {
    val isMac = platform == "macos"
    Row(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Key("esc", description = "Escape") { composer.tap("Escape") }
            Key("tab", description = "Tab") { composer.tap("Tab") }
            ModifierKey(composer, if (isMac) "⌃" else "Ctrl", KeyModifiers.CONTROL, "Control")
            ModifierKey(composer, if (isMac) "⌥" else "Alt", KeyModifiers.OPTION, if (isMac) "Option" else "Alt")
            ModifierKey(composer, "⇧", KeyModifiers.SHIFT, "Shift")
            ModifierKey(composer, if (isMac) "⌘" else "Win", KeyModifiers.COMMAND, if (isMac) "Command" else "Windows")
            Key("←", stringResource(R.string.session_key_left), repeats = true) { composer.tap("ArrowLeft") }
            Key("↑", stringResource(R.string.session_key_up), repeats = true) { composer.tap("ArrowUp") }
            Key("↓", stringResource(R.string.session_key_down), repeats = true) { composer.tap("ArrowDown") }
            Key("→", stringResource(R.string.session_key_right), repeats = true) { composer.tap("ArrowRight") }
            Key("⌦", stringResource(R.string.session_key_delete), repeats = true) { composer.tap("Delete") }
            MoreKeys(composer)
        }
        Key("", stringResource(R.string.session_hide_keyboard), modifier = Modifier.padding(end = 8.dp), icon = Icons.Default.KeyboardHide) { composer.hide() }
    }
}

@Composable
private fun MoreKeys(composer: TextComposer) {
    var open by remember { mutableStateOf(false) }
    Box {
        Key("Fn", description = "Function keys") { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (code in listOf("Home", "End", "PageUp", "PageDown") + (1..12).map { "F$it" }) {
                DropdownMenuItem(text = { Text(code) }, onClick = { open = false; composer.tap(code) })
            }
        }
    }
}

@Composable
private fun ModifierKey(composer: TextComposer, title: String, modifier: KeyModifiers, description: String) {
    val isOn = modifier in composer.sticky
    Key(title, description, isOn = isOn) { composer.toggle(modifier) }
}

@Composable
private fun Key(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    isOn: Boolean = false,
    repeats: Boolean = false,
    icon: ImageVector? = null,
    onTap: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val current by rememberUpdatedState(onTap)
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(9.dp)
    val look = modifier
        .defaultMinSize(minWidth = 44.dp, minHeight = 40.dp)
        .background(if (isOn) colors.primary else colors.fill, shape)
        .semantics { contentDescription = description; selected = isOn }
    Box(
        if (repeats) {
            // Holding an arrow key repeats it, as on a keyboard.
            look.pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    current()
                    val repeater = scope.launch {
                        delay(400)
                        while (true) {
                            current()
                            delay(60)
                        }
                    }
                    waitForUpOrCancellation()
                    repeater.cancel()
                }
            }
        } else {
            look.clickable(onClick = onTap)
        },
        contentAlignment = Alignment.Center,
    ) {
        val content = if (isOn) Color.Black else colors.onSurface
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.padding(horizontal = 10.dp))
        } else {
            Text(title, color = content, style = IosType.Body.copy(fontWeight = FontWeight.Medium), modifier = Modifier.padding(horizontal = 10.dp))
        }
    }
}
