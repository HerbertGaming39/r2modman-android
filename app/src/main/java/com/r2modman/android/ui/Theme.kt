package com.r2modman.android.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * r2modman's dark theme, taken from `src/css/scheme/dark.scss` and the v2 component
 * styles: night-1 background, night-c text, night-9 secondary text, #5596ff links and
 * the #3f8ecf hero banner.
 */
object ModmanColors {
    val Background = Color(0xFF1F2D3B)
    val Text = Color(0xFFCEDEF1)
    val TextStrong = Color(0xFFE6EFF8)
    val TextSecondary = Color(0xFF90A5BD)
    val Link = Color(0xFF5596FF)
    val LinkActive = Color(0xFFFFFFFF)
    val Border = Color(0xFF3A4958)
    val BorderSecondary = Color(0xFF354A6E)
    val NavHr = Color(0xFF2E3A4C)
    val CardHeader = Color(0xFFD9E3EE)
    val CardText = Color(0xFFBDCBDB)
    val Hero = Color(0xFF3F8ECF)
    val HeroSubtitle = Color(0xFFE4F4FA)
    val Warning = Color(0xFFFFE08A)
    val WarningText = Color(0xFF272727)
    val Danger = Color(0xFFF14668)
    val Success = Color(0xFF29A052)
    val TagBackground = Color(0xFFF5F5F5)
    val TagText = Color(0xFF4A4A4A)
    val InactiveTag = Color(0xFF485FC7)
    val NavActive = Color(0x57000919)
    val MenuItem = Color(0xFFBDCBDB)
    val Notification = Color(0xFF354A6E)
    val Code = Color(0xFFFFB583)
}

private val ModmanDark = darkColorScheme(
    primary = Color(0xFF2B5CB6),
    onPrimary = Color.White,
    primaryContainer = ModmanColors.BorderSecondary,
    onPrimaryContainer = ModmanColors.TextStrong,
    secondary = ModmanColors.Link,
    onSecondary = Color(0xFF0A1B33),
    tertiary = ModmanColors.Warning,
    onTertiary = ModmanColors.WarningText,
    background = ModmanColors.Background,
    onBackground = ModmanColors.Text,
    surface = ModmanColors.Background,
    onSurface = ModmanColors.Text,
    surfaceVariant = ModmanColors.Notification,
    onSurfaceVariant = ModmanColors.TextSecondary,
    surfaceTint = ModmanColors.Hero,
    outline = ModmanColors.Border,
    outlineVariant = ModmanColors.NavHr,
    error = ModmanColors.Danger,
    onError = Color.White,
)

/** Quasar's body text is 14px Roboto; titles follow the 2rem/600 and 1.25rem scale. */
private val ModmanTypography = Typography(
    titleLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp),
    titleMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
)

private val ModmanShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(3.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
)

@Composable
fun ModmanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ModmanDark,
        typography = ModmanTypography,
        shapes = ModmanShapes,
        content = content,
    )
}
