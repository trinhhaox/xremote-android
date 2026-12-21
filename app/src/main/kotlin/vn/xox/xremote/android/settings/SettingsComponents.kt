package vn.xox.xremote.android.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.ui.IconTile
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.OnBrand
import vn.xox.xremote.android.ui.theme.Radius
import vn.xox.xremote.android.ui.theme.card

private val ROW_PADDING = 16.dp
private val ICON_INSET = 30.dp + 12.dp

/** An inset-grouped list section: small caps header, rows on one rounded card with hairlines, footer note. */
@Composable
fun SettingsSection(header: String?, footer: String?, vararg rows: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 22.dp)) {
        if (header != null) {
            Text(header.uppercase(), style = IosType.Footnote, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
        }
        Column(Modifier.fillMaxWidth().background(colors.card, RoundedCornerShape(Radius.Card))) {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = ROW_PADDING + ICON_INSET), thickness = 0.5.dp, color = colors.outline.copy(alpha = 0.5f))
                row()
            }
        }
        if (footer != null) {
            Text(footer, style = IosType.Footnote, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp))
        }
    }
}

/** A row title with its symbol on a small brand tile. */
@Composable
fun IconLabel(title: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconTile(icon, size = 30.dp, corner = Radius.SmallTile, iconSize = 16.dp)
        Text(title, style = IosType.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RowShell(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = ROW_PADDING, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
fun SwitchRow(title: String, icon: ImageVector, checked: Boolean, onChange: (Boolean) -> Unit) {
    RowShell(Modifier.clickable { onChange(!checked) }) {
        IconLabel(title, icon, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary, checkedThumbColor = OnBrand),
        )
    }
}

/** A row that opens another screen ([chevron]) or an outside link, with an optional value on the right. */
@Composable
fun LinkRow(title: String, icon: ImageVector, detail: String? = null, chevron: Boolean = false, onClick: (() -> Unit)? = null) {
    RowShell(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) {
        IconLabel(title, icon, Modifier.weight(1f))
        if (detail != null) Text(detail, style = IosType.Body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A menu picker: the chosen value on the right with up/down arrows, as an iOS Form picker. */
@Composable
fun <T> PickerRow(title: String, icon: ImageVector, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    RowShell(Modifier.clickable { open = true }) {
        IconLabel(title, icon, Modifier.weight(1f))
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(options.firstOrNull { it.first == selected }?.second.orEmpty(), style = IosType.Body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(Icons.Default.UnfoldMore, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                for ((value, text) in options) {
                    DropdownMenuItem(text = { Text(text, style = IosType.Body) }, onClick = { open = false; onSelect(value) })
                }
            }
        }
    }
}

/** A row holding its own content, such as the control picker and the pointer speed slider. */
@Composable
fun ContentRow(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = ROW_PADDING, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}
