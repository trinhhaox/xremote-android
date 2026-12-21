package vn.xox.xremote.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.ui.theme.IosType

/** The iOS segmented control: a grey track with a raised pill under the selected option. */
@Composable
fun <T> SegmentedPicker(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    // Follows the theme, not the system: the session is always dark whatever the system appearance.
    val pill = if (colors.surface.luminance() < 0.5f) Color(0xFF636366) else Color.White
    Row(
        modifier.fillMaxWidth().background(colors.onSurface.copy(alpha = 0.1f), RoundedCornerShape(9.dp)).padding(2.dp),
    ) {
        for ((value, text) in options) {
            val isSelected = value == selected
            Box(
                Modifier.weight(1f).height(32.dp)
                    .background(if (isSelected) pill else Color.Transparent, RoundedCornerShape(7.dp))
                    .clickable(role = Role.RadioButton) { onSelect(value) }
                    .semantics { this.selected = isSelected },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text,
                    style = IosType.Footnote.copy(fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                    color = colors.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}
