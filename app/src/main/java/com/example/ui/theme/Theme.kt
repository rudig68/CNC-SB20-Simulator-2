package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val ColorMixElevated = androidx.compose.ui.graphics.Color(0xFF273C56)

private val StarSb20DarkColorScheme = darkColorScheme(
    primary = CncBluePrimary,
    onPrimary = CncBackground,
    primaryContainer = CncBlueContainer,
    onPrimaryContainer = CncTextPrimary,
    secondary = CncGreenNormal,
    onSecondary = CncBackground,
    secondaryContainer = CncGreenContainer,
    onSecondaryContainer = CncTextPrimary,
    tertiary = CncOrangeActive,
    onTertiary = CncBackground,
    tertiaryContainer = CncOrangeContainer,
    onTertiaryContainer = CncTextPrimary,
    background = CncBackground,
    onBackground = CncTextPrimary,
    surface = CncPanel,
    onSurface = CncTextPrimary,
    surfaceVariant = CncPanelElevated,
    onSurfaceVariant = CncTextSecondary,
    surfaceContainerLowest = CncBackground,
    surfaceContainerLow = CncPanelSubtle,
    surfaceContainer = CncPanel,
    surfaceContainerHigh = CncPanelElevated,
    surfaceContainerHighest = ColorMixElevated,
    outline = CncBorder,
    outlineVariant = CncGridMajor,
    error = CncRedAlarm,
    onError = CncTextPrimary,
    errorContainer = CncRedContainer,
    onErrorContainer = CncTextPrimary
)

private val StarSb20Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun StarSb20Theme(
    content: @Composable () -> Unit
) {
    // Always enforce the industrial dark control-console theme designed for CNC operators
    MaterialTheme(
        colorScheme = StarSb20DarkColorScheme,
        typography = Typography,
        shapes = StarSb20Shapes,
        content = content
    )
}
