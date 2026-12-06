
package com.sarthi.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = SagePrimary,
    onPrimary = SageForest,

    primaryContainer = SageUserBubble,
    onPrimaryContainer = SageForest,

    secondary = SageSecondary,
    onSecondary = SageForest,

    secondaryContainer = SarathiMint,
    onSecondaryContainer = SageForest,

    tertiary = Pink40,
    onTertiary = Color.White,

    background = SageBackground,
    onBackground = SageText,

    surface = SageSurface,
    onSurface = SageText,

    surfaceVariant = SarathiLavender,
    onSurfaceVariant = SageMuted,

    outline = SageBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    onPrimary = SageForest,

    secondary = SageSecondary,
    onSecondary = SageForest,

    tertiary = Pink80,
    onTertiary = SageForest,

    background = Color(0xFF211B29),
    onBackground = Color(0xFFF8F2FC),

    surface = Color(0xFF2C2436),
    onSurface = Color(0xFFF8F2FC),

    surfaceVariant = Color(0xFF40364C),
    onSurfaceVariant = Color(0xFFD9CDE5),

    outline = Color(0xFF756783)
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
