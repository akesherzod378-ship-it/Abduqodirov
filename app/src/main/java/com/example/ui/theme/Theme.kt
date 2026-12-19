package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ToshkentColorScheme = darkColorScheme(
    primary = SunsetAmber,
    onPrimary = AsphaltDark,
    secondary = TashkentTeal,
    onSecondary = AsphaltDark,
    tertiary = SunsetCoral,
    onTertiary = TextPrimary,
    background = AsphaltDark,
    onBackground = TextPrimary,
    surface = MidnightNavy,
    onSurface = TextPrimary,
    surfaceVariant = HudGlass,
    onSurfaceVariant = TextMuted,
    error = DangerRed,
    onError = TextPrimary,
)

@Composable
fun ToshkentVTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = ToshkentColorScheme,
        typography = Typography,
        content = content,
    )
}
