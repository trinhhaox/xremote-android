package vn.xox.xremote.android.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The iOS text styles at their default size. */
object IosType {
    val LargeTitle = TextStyle(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold)
    val Title = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold)
    val Title2 = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
    val Title3 = TextStyle(fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold)
    val Headline = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val Body = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal)
    val Callout = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal)
    val Subheadline = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
    val Footnote = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal)
    val Caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal)
}

/** Material slots mapped onto the iOS scale so stock components read like the iPhone app. */
val IosTypography = Typography(
    displayLarge = IosType.LargeTitle,
    displayMedium = IosType.LargeTitle,
    displaySmall = IosType.LargeTitle,
    headlineLarge = IosType.Title,
    headlineMedium = IosType.Title,
    headlineSmall = IosType.Title2,
    titleLarge = IosType.Title3,
    titleMedium = IosType.Headline,
    titleSmall = IosType.Subheadline.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = IosType.Body,
    bodyMedium = IosType.Subheadline,
    bodySmall = IosType.Footnote,
    labelLarge = IosType.Body.copy(fontWeight = FontWeight.Medium),
    labelMedium = IosType.Footnote,
    labelSmall = IosType.Caption,
)
