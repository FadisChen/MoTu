package tw.motu.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val MoTuLightColors = lightColorScheme(
    primary = MoTuAccent,
    onPrimary = MoTuSurface,
    primaryContainer = MoTuCard,
    onPrimaryContainer = MoTuInk,
    secondary = MoTuAccentDark,
    onSecondary = MoTuSurface,
    background = MoTuBackground,
    onBackground = MoTuInk,
    surface = MoTuSurface,
    onSurface = MoTuInk,
    surfaceVariant = MoTuCard,
    onSurfaceVariant = MoTuMuted,
    outline = MoTuBorder,
    error = MoTuDanger,
)

@Composable
fun MoTuTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MoTuLightColors,
        typography = MoTuTypography,
        content = content,
    )
}
