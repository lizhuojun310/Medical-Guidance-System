package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ClinicSemanticColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
)

val LocalClinicColors = staticCompositionLocalOf {
    ClinicSemanticColors(
        success = EmeraldSuccessLight,
        successContainer = EmeraldSuccessContainerLight,
        onSuccessContainer = OnEmeraldSuccessContainerLight,
        warning = AmberTertiary,
        warningContainer = AmberContainer,
        onWarningContainer = OnAmberContainer,
        info = InfoBlueLight,
        infoContainer = InfoBlueContainerLight,
        onInfoContainer = OnInfoBlueContainerLight,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = OnTealPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = OnTealPrimaryContainer,
    secondary = HarborBlueSecondary,
    onSecondary = OnHarborBlueSecondary,
    secondaryContainer = HarborBlueContainer,
    onSecondaryContainer = OnHarborBlueContainer,
    tertiary = AmberTertiary,
    onTertiary = OnAmberTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    error = CrimsonError,
    onError = OnCrimsonError,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = OnCrimsonErrorContainer,
    background = AlabasterBackground,
    onBackground = InkOnBackground,
    surface = PureSurface,
    onSurface = InkOnSurface,
    surfaceVariant = MistSurfaceVariant,
    onSurfaceVariant = SlateOnSurfaceVariant,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = OnTealPrimaryDark,
    primaryContainer = TealPrimaryContainerDark,
    onPrimaryContainer = OnTealPrimaryContainerDark,
    secondary = HarborBlueSecondaryDark,
    onSecondary = OnHarborBlueSecondaryDark,
    secondaryContainer = HarborBlueContainerDark,
    onSecondaryContainer = OnHarborBlueContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = OnAmberTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    error = CrimsonErrorDark,
    onError = OnCrimsonErrorDark,
    errorContainer = CrimsonErrorContainerDark,
    onErrorContainer = OnCrimsonErrorContainerDark,
    background = DeepSlateBackgroundDark,
    onBackground = MistOnBackgroundDark,
    surface = SurfaceDark,
    onSurface = MistOnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
)

private val LightSemanticColors = ClinicSemanticColors(
    success = EmeraldSuccessLight,
    successContainer = EmeraldSuccessContainerLight,
    onSuccessContainer = OnEmeraldSuccessContainerLight,
    warning = AmberTertiary,
    warningContainer = AmberContainer,
    onWarningContainer = OnAmberContainer,
    info = InfoBlueLight,
    infoContainer = InfoBlueContainerLight,
    onInfoContainer = OnInfoBlueContainerLight,
)

private val DarkSemanticColors = ClinicSemanticColors(
    success = EmeraldSuccessDark,
    successContainer = EmeraldSuccessContainerDark,
    onSuccessContainer = OnEmeraldSuccessContainerDark,
    warning = AmberTertiaryDark,
    warningContainer = AmberContainerDark,
    onWarningContainer = OnAmberContainerDark,
    info = InfoBlueDark,
    infoContainer = InfoBlueContainerDark,
    onInfoContainer = OnInfoBlueContainerDark,
)

private val ClinicShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SmartClinicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalClinicColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = ClinicShapes,
            content = content,
        )
    }
}
