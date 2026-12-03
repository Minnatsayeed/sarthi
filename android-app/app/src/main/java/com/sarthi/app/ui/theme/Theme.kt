package com.sarthi.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = SagePrimary,
    onPrimary = Color.White,

    primaryContainer = SageUserBubble,
    onPrimaryContainer = SageForest,

    secondary = SageSecondary,
    onSecondary = Color.White,

    secondaryContainer = Color(0xFFECEFE6),
    onSecondaryContainer = SageForest,

    tertiary = Color(0xFF8B7567),
    onTertiary = Color.White,

    background = SageBackground,
    onBackground = SageText,

    surface = SageSurface,
    onSurface = SageText,

    surfaceVariant = Color(0xFFECEAE2),
    onSurfaceVariant = SageMuted,

    outline = SageBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    onPrimary = SageForest,

    secondary = SageSecondary,
    onSecondary = Color(0xFF172019),

    tertiary = Pink80,
    onTertiary = Color(0xFF241D18),

    background = Color(0xFF202720),
    onBackground = Color(0xFFF1F0E9),

    surface = Color(0xFF283129),
    onSurface = Color(0xFFF1F0E9),

    surfaceVariant = Color(0xFF39443A),
    onSurfaceVariant = Color(0xFFD0D7CC),

    outline = Color(0xFF687768)
)

@Composable
fun SarthiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}