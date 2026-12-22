package com.rateflow.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rateflow.presentation.ThemePreference

val DeepTeal = Color(0xFF00685B)
val TealContainer = Color(0xFFCDEBE3)
val InformationBlue = Color(0xFF365F91)
val SuccessGreen = Color(0xFF247346)
val WarningAmber = Color(0xFF8A5A00)
val ErrorRed = Color(0xFFBA1A1A)
val Slate900 = Color(0xFF18201E)
val Slate700 = Color(0xFF3F4946)
val Slate100 = Color(0xFFE8EFEC)
val CanvasLight = Color(0xFFF4F8F6)
val CanvasDark = Color(0xFF101513)

private val LightColors = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = Color(0xFF00201B),
    secondary = InformationBlue,
    onSecondary = Color.White,
    tertiary = WarningAmber,
    error = ErrorRed,
    background = CanvasLight,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate700,
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFBEC9C5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF82D5C3),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005046),
    onPrimaryContainer = TealContainer,
    secondary = Color(0xFFAAC7FF),
    onSecondary = Color(0xFF00315E),
    tertiary = Color(0xFFFFBA46),
    error = Color(0xFFFFB4AB),
    background = CanvasDark,
    onBackground = Color(0xFFDFE5E2),
    surface = Color(0xFF171D1B),
    onSurface = Color(0xFFDFE5E2),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    outline = Color(0xFF89938F),
    outlineVariant = Color(0xFF3F4946),
)

private val RateFlowTypography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

private val RateFlowShapes = Shapes(
    extraSmall = RoundedCornerShape(3.dp),
    small = RoundedCornerShape(5.dp),
    medium = RoundedCornerShape(7.dp),
    large = RoundedCornerShape(8.dp),
    extraLarge = RoundedCornerShape(8.dp),
)

object RateFlowSpacing {
    val xSmall = 4.dp
    val small = 8.dp
    val medium = 14.dp
    val large = 20.dp
    val xLarge = 28.dp
}

object RateFlowBreakpoints {
    val compact = 480.dp
    val medium = 600.dp
    val navigation = 840.dp
    val splitPane = 980.dp
    val wide = 1_200.dp
}

fun rateFlowPagePadding(maxWidth: Dp): Dp = when {
    maxWidth < RateFlowBreakpoints.compact -> 16.dp
    maxWidth < RateFlowBreakpoints.navigation -> 20.dp
    else -> 24.dp
}

@Composable
fun RateFlowTheme(
    preference: ThemePreference,
    content: @Composable () -> Unit,
) {
    val dark = when (preference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = RateFlowTypography,
        shapes = RateFlowShapes,
        content = content,
    )
}