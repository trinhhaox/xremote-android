package vn.xox.xremote.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.xox.xremote.android.ui.theme.IosType
import vn.xox.xremote.android.ui.theme.OnBrand
import vn.xox.xremote.android.ui.theme.Radius
import vn.xox.xremote.android.ui.theme.fill

/** The main action of a screen: brand fill, white semibold label. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true) {
    val colors = MaterialTheme.colorScheme
    ButtonBody(
        text, icon, if (enabled) OnBrand else colors.onSurfaceVariant, FontWeight.SemiBold,
        modifier.fillMaxWidth().pressable(onClick, enabled)
            .background(if (enabled) colors.primary else colors.fill, RoundedCornerShape(Radius.Button)),
    )
}

/** A quieter action next to or under the primary one. [destructive] draws it red. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onDark: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (destructive) colors.error else if (onDark) Color.White else colors.onSurface
    ButtonBody(
        text, icon, content, FontWeight.Medium,
        modifier.fillMaxWidth().pressable(onClick, enabled)
            .background(if (onDark) Color.White.copy(alpha = 0.12f) else colors.fill, RoundedCornerShape(Radius.Button)),
    )
}

@Composable
private fun ButtonBody(text: String, icon: ImageVector?, color: Color, weight: FontWeight, modifier: Modifier) {
    Row(
        modifier.heightIn(min = 50.dp).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(text, style = IosType.Body.copy(fontWeight = weight), color = color, textAlign = TextAlign.Center)
    }
}
