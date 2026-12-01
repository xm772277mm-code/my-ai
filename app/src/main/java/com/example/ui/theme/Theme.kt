package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NawatDarkColorScheme = darkColorScheme(
    primary = CyanPulse,
    onPrimary = DeepVoid,
    primaryContainer = CyanContainer,
    onPrimaryContainer = OnCyanContainer,
    secondary = AmberSeed,
    onSecondary = DeepVoid,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = EmeraldSync,
    onTertiary = DeepVoid,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    background = DeepVoid,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHigh = MidnightCard,
    outline = MidnightOutline,
    error = CoralAlert,
    onError = DeepVoid,
    errorContainer = CoralContainer,
    onErrorContainer = Color(0xFFFEE2E2),
)

private val NawatLightColorScheme = lightColorScheme(
    primary = DeepCyanLight,
    onPrimary = Color.White,
    primaryContainer = DeepCyanContainerLight,
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = DeepAmberLight,
    onSecondary = Color.White,
    secondaryContainer = DeepAmberContainerLight,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = DeepEmeraldLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = CrispIvory,
    onBackground = TextPrimaryLight,
    surface = PureWhiteSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = SoftSlateVariant,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerHigh = PureWhiteSurface,
    outline = OutlineLight,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

private val NawatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun NawatAiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) NawatDarkColorScheme else NawatLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NawatTypography,
        shapes = NawatShapes,
        content = content,
    )
}
