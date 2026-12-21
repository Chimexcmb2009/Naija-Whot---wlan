package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NaijaWhotColorScheme = darkColorScheme(
    primary = AntiqueGold,
    onPrimary = ObsidianEmerald,
    primaryContainer = SurfaceEmeraldHigh,
    onPrimaryContainer = BrightGold,
    secondary = CrimsonAccent,
    onSecondary = PureIvory,
    secondaryContainer = MaroonDark,
    onSecondaryContainer = WarmCream,
    tertiary = SuccessJade,
    onTertiary = ObsidianEmerald,
    background = ObsidianEmerald,
    onBackground = WarmCream,
    surface = DeepEmerald,
    onSurface = WarmCream,
    surfaceVariant = SurfaceEmerald,
    onSurfaceVariant = MutedCream,
    outline = AntiqueGold.copy(alpha = 0.55f),
    outlineVariant = AntiqueGold.copy(alpha = 0.2f),
    error = AlertRed,
    onError = PureIvory
)

val WhotShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun NaijaWhotTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NaijaWhotColorScheme,
        typography = Typography,
        shapes = WhotShapes,
        content = content
    )
}
