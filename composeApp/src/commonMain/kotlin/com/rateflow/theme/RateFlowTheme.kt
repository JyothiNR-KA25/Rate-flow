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

val DeepTeal = Color(0xFF0B5D52)
val TealContainer = Color(0xFFD6ECE7)
val InformationBlue = Color(0xFF315D7D)
val PremiumGold = Color(0xFF9A6A1C)
val BurgundyAccent = Color(0xFF874052)
val SuccessGreen = Color(0xFF2F724D)
val WarningAmber = Color(0xFF946A16)
val ErrorRed = Color(0xFFB3261E)
val Slate900 = Color(0xFF1B211F)
val Slate700 = Color(0xFF46504D)
val Slate100 = Color(0xFFE9EFEC)
val CanvasLight = Color(0xFFF6F8F7)
val CanvasDark = Color(0xFF111614)

private val LightColors = lightColorScheme(
    primary = DeepTeal,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = Color(0xFF00201B),
    secondary = InformationBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE9F2),
    onSecondaryContainer = Color(0xFF102E42),
    tertiary = PremiumGold,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF3E5C5),
    onTertiaryContainer = Color(0xFF342400),
    error = ErrorRed,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = CanvasLight,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate700,
    surfaceTint = DeepTeal,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF2F5F3),
    surfaceContainer = Color(0xFFEDF2EF),
    surfaceContainerHigh = Color(0xFFE7ECE9),
    surfaceContainerHighest = Color(0xFFDDE5E1),
    inverseSurface = Slate900,
    inverseOnSurface = Color(0xFFF0F5F2),
    inversePrimary = Color(0xFF8FD4C5),
    outline = Color(0xFF6F7976),
    outlineVariant = Color(0xFFBEC9C5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF82D5C3),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005046),
    onPrimaryContainer = TealContainer,
    secondary = Color(0xFFAAC7E0),
    onSecondary = Color(0xFF163349),
    secondaryContainer = Color(0xFF29485F),
    onSecondaryContainer = Color(0xFFD5E9F8),
    tertiary = Color(0xFFE5C176),
    onTertiary = Color(0xFF3C2D00),
    tertiaryContainer = Color(0xFF574515),
    onTertiaryContainer = Color(0xFFFFE9A9),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF6D292C),
    onErrorContainer = Color(0xFFFFDAD6),
    background = CanvasDark,
    onBackground = Color(0xFFDFE5E2),
    surface = Color(0xFF171D1B),
    onSurface = Color(0xFFDFE5E2),
    surfaceVariant = Color(0xFF3F4946),
    onSurfaceVariant = Color(0xFFBEC9C5),
    surfaceTint = Color(0xFF8FD4C5),
    surfaceContainerLowest = Color(0xFF0C110F),
    surfaceContainerLow = Color(0xFF151B18),
    surfaceContainer = Color(0xFF1A211E),
    surfaceContainerHigh = Color(0xFF252C29),
    surfaceContainerHighest = Color(0xFF303835),
    inverseSurface = Color(0xFFDFE5E2),
    inverseOnSurface = Color(0xFF27302D),
    inversePrimary = DeepTeal,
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
fun RateFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = RateFlowTypography,
        shapes = RateFlowShapes,
        content = content,
    )
}