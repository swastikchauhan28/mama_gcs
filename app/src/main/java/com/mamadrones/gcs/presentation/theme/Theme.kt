package com.mamadrones.gcs.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mamadrones.gcs.domain.model.ThemeMode

object MamaColors {
    // Lime marks actions; teal marks observed health. Keep caution and faults separate.
    val Dark = darkColorScheme(
        primary = Color(0xFFC8F26A), onPrimary = Color(0xFF1B2B09),
        primaryContainer = Color(0xFF334A18), onPrimaryContainer = Color(0xFFE7F9C2),
        secondary = Color(0xFF7FD6A9), onSecondary = Color(0xFF103B2A),
        secondaryContainer = Color(0xFF1A4833), onSecondaryContainer = Color(0xFFD7F5E2),
        tertiary = Color(0xFFF0C77C), onTertiary = Color(0xFF3A2A0E),
        tertiaryContainer = Color(0xFF554019), onTertiaryContainer = Color(0xFFFFE7B8),
        background = Color(0xFF0A100C), onBackground = Color(0xFFECF3E9),
        surface = Color(0xFF141D17), onSurface = Color(0xFFECF3E9),
        surfaceTint = Color(0xFFC8F26A), surfaceContainer = Color(0xFF1B281E),
        surfaceContainerLow = Color(0xFF141D17), surfaceContainerHigh = Color(0xFF27362A),
        surfaceContainerHighest = Color(0xFF314335), surfaceContainerLowest = Color(0xFF080D09),
        surfaceBright = Color(0xFF374A3B), surfaceDim = Color(0xFF0A100C),
        surfaceVariant = Color(0xFF27362A), onSurfaceVariant = Color(0xFFB8C9BB),
        outline = Color(0xFF899D8C), outlineVariant = Color(0xFF3D5141),
        error = Color(0xFFF9B8B7), onError = Color(0xFF5A111A),
        errorContainer = Color(0xFF512528), onErrorContainer = Color(0xFFFFDBD9),
        inverseSurface = Color(0xFFECF3E9), inverseOnSurface = Color(0xFF1A271D),
        inversePrimary = Color(0xFF416A15)
    )
    val Light = lightColorScheme(
        primary = Color(0xFF416A15), onPrimary = Color.White,
        primaryContainer = Color(0xFFDDF3B7), onPrimaryContainer = Color(0xFF213A0A),
        secondary = Color(0xFF126B49), onSecondary = Color.White,
        secondaryContainer = Color(0xFFD8F2E2), onSecondaryContainer = Color(0xFF10442F),
        tertiary = Color(0xFF805000), onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFE8BD), onTertiaryContainer = Color(0xFF4D3100),
        background = Color(0xFFF4F7EF), onBackground = Color(0xFF1B2B1E),
        surface = Color.White, onSurface = Color(0xFF1B2B1E),
        surfaceTint = Color(0xFF416A15), surfaceContainer = Color(0xFFECF2E9),
        surfaceContainerLow = Color(0xFFF8FBF5), surfaceContainerHigh = Color(0xFFE3ECE0),
        surfaceContainerHighest = Color(0xFFD8E5D5), surfaceContainerLowest = Color.White,
        surfaceBright = Color.White, surfaceDim = Color(0xFFD8E5D5),
        surfaceVariant = Color(0xFFE3ECE0), onSurfaceVariant = Color(0xFF4C6250),
        outline = Color(0xFF687D6A), outlineVariant = Color(0xFFB9C9B6),
        error = Color(0xFFB32632), onError = Color.White,
        errorContainer = Color(0xFFFDE7E7), onErrorContainer = Color(0xFF781B26),
        inverseSurface = Color(0xFF243328), inverseOnSurface = Color(0xFFF2F7EF),
        inversePrimary = Color(0xFFC8F26A)
    )
}

object MamaSpacing {
    val small = 8.dp
    val medium = 16.dp
    val large = 24.dp
    val touchTarget = 48.dp
}
val MamaShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

// Installed Android sans serif remains legible offline and respects the user's font scale.
// Display is for short rover readings; titles, body and labels retain distinct hierarchy.
val MamaTypography = Typography(
    displayLarge = fieldTextStyle(42, 50, FontWeight.SemiBold, -0.8f),
    displayMedium = fieldTextStyle(34, 42, FontWeight.SemiBold, -0.6f),
    displaySmall = fieldTextStyle(30, 38, FontWeight.SemiBold, -0.4f),
    headlineLarge = fieldTextStyle(28, 36, FontWeight.SemiBold, -0.4f),
    headlineMedium = fieldTextStyle(24, 32, FontWeight.SemiBold, -0.3f),
    headlineSmall = fieldTextStyle(21, 28, FontWeight.SemiBold, -0.2f),
    titleLarge = fieldTextStyle(20, 26, FontWeight.SemiBold, -0.2f),
    titleMedium = fieldTextStyle(16, 22, FontWeight.SemiBold),
    titleSmall = fieldTextStyle(14, 20, FontWeight.SemiBold, 0.1f),
    bodyLarge = fieldTextStyle(16, 24, FontWeight.Normal),
    bodyMedium = fieldTextStyle(14, 20, FontWeight.Normal, 0.1f),
    bodySmall = fieldTextStyle(13, 19, FontWeight.Normal, 0.1f),
    labelLarge = fieldTextStyle(14, 20, FontWeight.SemiBold, 0.1f),
    labelMedium = fieldTextStyle(13, 18, FontWeight.Medium, 0.2f),
    labelSmall = fieldTextStyle(12, 16, FontWeight.Medium, 0.3f)
)

private fun fieldTextStyle(size: Int, lineHeight: Int, weight: FontWeight, tracking: Float = 0f) = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp
)

@Composable
fun MamaGcsTheme(theme: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    val dark = theme == ThemeMode.DARK || (theme == ThemeMode.SYSTEM && isSystemInDarkTheme())
    MaterialTheme(colorScheme = if (dark) MamaColors.Dark else MamaColors.Light, typography = MamaTypography, shapes = MamaShapes, content = content)
}
