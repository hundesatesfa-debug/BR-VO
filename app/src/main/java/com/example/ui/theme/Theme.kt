package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class ExamFeedbackPalette(
    val correct: Color,
    val correctBg: Color,
    val correctBorder: Color,
    val wrong: Color,
    val wrongBg: Color,
    val wrongBorder: Color,
    val skipped: Color,
    val skippedBg: Color,
)

private val LightExamFeedbackPalette = ExamFeedbackPalette(
    correct = CorrectGreen,
    correctBg = CorrectGreenBg,
    correctBorder = CorrectGreenBorder,
    wrong = WrongCrimson,
    wrongBg = WrongCrimsonBg,
    wrongBorder = WrongCrimsonBorder,
    skipped = SkippedSlate,
    skippedBg = SkippedSlateBg,
)

private val DarkExamFeedbackPalette = ExamFeedbackPalette(
    correct = DarkCorrectGreen,
    correctBg = DarkCorrectGreenBg,
    correctBorder = DarkCorrectGreenBorder,
    wrong = DarkWrongCrimson,
    wrongBg = DarkWrongCrimsonBg,
    wrongBorder = DarkWrongCrimsonBorder,
    skipped = DarkSkippedSlate,
    skippedBg = DarkSkippedSlateBg,
)

val LocalIsDarkTheme = staticCompositionLocalOf { false }
val LocalExamColors = staticCompositionLocalOf { LightExamFeedbackPalette }

private val ApexLightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoContainer,
    onPrimaryContainer = OnIndigoContainer,
    secondary = TealNatural,
    onSecondary = Color.White,
    secondaryContainer = TealNaturalContainer,
    onSecondaryContainer = OnTealNaturalContainer,
    tertiary = AmberSocial,
    onTertiary = Color.White,
    tertiaryContainer = AmberSocialContainer,
    onTertiaryContainer = OnAmberSocialContainer,
    error = WrongCrimson,
    onError = Color.White,
    errorContainer = WrongCrimsonBg,
    onErrorContainer = OnErrorLightContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
)

private val ApexDarkColorScheme = darkColorScheme(
    primary = DarkIndigoPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkIndigoContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = TealNaturalLight,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkTealContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = AmberSocialLight,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkWrongCrimson,
    onError = DarkOnError,
    errorContainer = DarkWrongCrimsonBg,
    onErrorContainer = OnErrorDarkContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
)

val ApexShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun ApexExamTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) ApexDarkColorScheme else ApexLightColorScheme
    val examColors = if (darkTheme) DarkExamFeedbackPalette else LightExamFeedbackPalette
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalExamColors provides examColors,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ApexTypography,
            shapes = ApexShapes,
            content = content,
        )
    }
}
