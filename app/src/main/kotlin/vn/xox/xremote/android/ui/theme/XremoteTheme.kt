package vn.xox.xremote.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val BrandLight = Color(0xFF4F46E5)
val BrandDark = Color(0xFF7477F5)

/** Text on a brand surface. Indigo is dark enough in both appearances to carry white. */
val OnBrand = Color.White

// The iOS system palette the iPhone app is drawn with: grouped background, card, field and label colours.
private val LightColors = lightColorScheme(
    primary = BrandLight,
    onPrimary = OnBrand,
    primaryContainer = Color(0xFFE4E3FB),
    onPrimaryContainer = BrandLight,
    background = Color(0xFFF2F2F7),
    onBackground = Color.Black,
    surface = Color(0xFFF2F2F7),
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE8E8ED),
    onSurfaceVariant = Color(0xFF8A8A8E),
    surfaceContainer = Color(0xFFF2F2F7),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF2F2F7),
    outline = Color(0xFFC6C6C8),
    outlineVariant = Color(0xFFD8D8DC),
    error = Color(0xFFFF3B30),
    tertiary = Color(0xFFFF9500),
)

private val DarkColors = darkColorScheme(
    primary = BrandDark,
    onPrimary = OnBrand,
    primaryContainer = Color(0xFF2A2B5E),
    onPrimaryContainer = BrandDark,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF98989F),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF1C1C1E),
    surfaceContainerHighest = Color(0xFF2C2C2E),
    outline = Color(0xFF38383A),
    outlineVariant = Color(0xFF3A3A3C),
    error = Color(0xFFFF453A),
    tertiary = Color(0xFFFF9F0A),
)

/** iOS corner radii: cards 22, buttons 15, fields 14, icon tiles 12 and 8. */
object Radius {
    val Card = 22.dp
    val Button = 15.dp
    val Field = 14.dp
    val Tile = 12.dp
    val SmallTile = 8.dp
}

private val IosShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(Radius.Field),
    large = RoundedCornerShape(Radius.Button),
    extraLarge = RoundedCornerShape(Radius.Card),
)

/** The card background of the iOS grouped list. */
val ColorScheme.card: Color get() = surfaceContainerHigh

/** A field sitting on a card (iOS tertiary grouped background). */
val ColorScheme.field: Color get() = surfaceContainerHighest

/** Orange of iOS: warnings, Tailscale off, reconnecting. */
val ColorScheme.warning: Color get() = tertiary

/** The faint fill behind secondary buttons and unselected keys. */
val ColorScheme.fill: Color get() = onSurface.copy(alpha = 0.09f)

/** Brand indigo theme in the iOS grouped look, following the system light/dark setting. */
@Composable
fun XremoteTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = IosTypography,
        shapes = IosShapes,
        content = content,
    )
}
