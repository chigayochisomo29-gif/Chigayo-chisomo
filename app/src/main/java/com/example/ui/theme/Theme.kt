package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = ZestBluePrimary,
    onPrimary = ZestWhite,
    primaryContainer = ZestBlueDeep,
    onPrimaryContainer = ZestCyan,
    secondary = ZestCyan,
    onSecondary = ZestBlack,
    secondaryContainer = ZestCharcoalElevated,
    onSecondaryContainer = ZestWhite,
    background = ZestBlack,
    onBackground = ZestTextPrimary,
    surface = ZestCharcoal,
    onSurface = ZestTextPrimary,
    surfaceVariant = ZestCharcoalCard,
    onSurfaceVariant = ZestTextSecondary,
    outline = ZestBorderSubtle,
    outlineVariant = ZestBorderGlass,
    error = ZestRed,
    onError = ZestWhite
)

private val LightColorScheme = lightColorScheme(
    primary = ZestBluePrimary,
    onPrimary = ZestWhite,
    primaryContainer = ZestBluePrimary.copy(alpha = 0.14f),
    onPrimaryContainer = ZestBluePrimary,
    secondary = ZestCyan,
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
                @Suppress("DEPRECATION")
                window.statusBarColor = colorScheme.background.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = (if (darkTheme) ZestCharcoalNav else colorScheme.surface).toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
