package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MayaDarkColorScheme = darkColorScheme(
    primary = MayaCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = MayaCyanContainer,
    onPrimaryContainer = MayaCyanGlow,
    secondary = MayaViolet,
    onSecondary = ObsidianVoid,
    secondaryContainer = MayaVioletContainer,
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = MayaAmber,
    onTertiary = ObsidianVoid,
    tertiaryContainer = MayaAmberContainer,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = ObsidianVoid,
    onBackground = StarlightWhite,
    surface = DeepSpaceSurface,
    onSurface = StarlightWhite,
    surfaceVariant = ElevatedPanel,
    onSurfaceVariant = NebulaSilver,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = DeepSpaceSurface,
    surfaceContainer = ElevatedPanel,
    surfaceContainerHigh = PanelHighest,
    surfaceContainerHighest = Color(0xFF223054),
    outline = LuminousBorder,
    outlineVariant = Color(0xFF1A2542),
    error = MayaCoral,
    onError = ObsidianVoid,
    errorContainer = MayaCoralContainer,
    onErrorContainer = Color(0xFFFECACA)
)

val MayaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MayaAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MayaDarkColorScheme,
        typography = Typography,
        shapes = MayaShapes,
        content = content
    )
}
