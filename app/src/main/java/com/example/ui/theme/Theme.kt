package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = ZestCyan,
    onPrimary = ZestNavyDark,
    primaryContainer = ZestBluePrimary,
    onPrimaryContainer = ZestWhite,
    secondary = ZestAmber,
    onSecondary = ZestNavyDark,
    background = ZestNavyDark,
    onBackground = ZestTextPrimary,
    surface = ZestNavySurface,
    onSurface = ZestTextPrimary,
    surfaceVariant = ZestNavySurfaceElevated,
    onSurfaceVariant = ZestTextSecondary,
    outline = ZestBorderGlass
)

private val LightColorScheme = lightColorScheme(
    primary = ZestBluePrimary,
    onPrimary = ZestWhite,
    primaryContainer = ZestCyan.copy(alpha = 0.2f),
    onPrimaryContainer = ZestBluePrimary,
    secondary = ZestAmber,
    onSecondary = ZestWhite,
    background = ZestLightBackground,
    onBackground = ZestLightTextPrimary,
    surface = ZestLightSurface,
    onSurface = ZestLightTextPrimary,
    surfaceVariant = ZestLightSurfaceElevated,
    onSurfaceVariant = ZestLightTextSecondary,
    outline = ZestLightBorder
)

@Composable
fun ZestMediaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.background.toArgb()
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
