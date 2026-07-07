package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4796FF),              // Slightly lighter blue for dark mode AAA contrast
    secondary = HDSecondary,
    tertiary = Color(0xFF00E5FF),
    background = Color(0xFF0B0F19),           // Midnight high-density BG
    surface = Color(0xFF161E2E),              // Elevated dark slate surfaces
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.Black,
    onBackground = Color(0xFFF3F4F9),
    onSurface = Color(0xFFF3F4F9),
    outline = Color(0xFF2E3B4E)
)

private val LightColorScheme = lightColorScheme(
    primary = HDPrimary,
    secondary = HDSecondary,
    tertiary = HDPrimaryContainer,
    background = HDBackground,
    surface = HDSurface,
    onPrimary = HDOnPrimary,
    onSecondary = HDOnPrimaryContainer,
    onTertiary = HDOnPrimaryContainer,
    onBackground = HDOnSecondaryContainer,
    onSurface = HDOnSecondaryContainer,
    outline = HDOutline
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = false, // Set default to false (light mode) as requested by the High Density HTML layout
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}


