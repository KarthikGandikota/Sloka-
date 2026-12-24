package com.example.sloka.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = Saffron,
    onPrimary = Ink,
    primaryContainer = SaffronDark,
    onPrimaryContainer = Ink,
    secondary = SaffronDark,
    onSecondary = Ink,
    background = Cream,
    onBackground = Ink,
    surface = CardWhite,
    onSurface = Ink,
    surfaceVariant = Cream,
    onSurfaceVariant = MutedInk,
    error = Danger,
    onError = CardWhite,
)

@Composable
fun SlokaTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        content = content,
    )
}
