package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalIsDarkTheme = staticCompositionLocalOf { true }

private val ZestDarkColorScheme = darkColorScheme(
    primary = ZestBluePrimary,
    onPrimary = ZestWhite,
    primaryContainer = ZestBlueDark,
    onPrimaryContainer = ZestWhite,
    secondary = ZestBlueLighter,
    onSecondary = ZestNavyDark,
    secondaryContainer = ZestNavySurfaceElevated,
    onSecondaryContainer = ZestBlueLighter,
    tertiary = ZestCyan,
    onTertiary = ZestNavyDark,
    background = ZestNavyDark,
    onBackground = ZestTextPrimary,
    surface = ZestNavySurface,
    onSurface = ZestTextPrimary,
    surfaceVariant = ZestNavySurfaceCard,
    onSurfaceVariant = ZestTextSecondary,
    outline = ZestBorderGlass,
    error = ZestError,
    onError = ZestWhite
)

private val ZestLightColorScheme = lightColorScheme(
    primary = ZestBluePrimary,
    onPrimary = ZestWhite,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E40AF),
    secondary = ZestBlueElectric,
    onSecondary = ZestWhite,
    secondaryContainer = ZestLightSurfaceElevated,
    onSecondaryContainer = ZestLightTextPrimary,
    tertiary = Color(0xFF0284C7),
    onTertiary = ZestWhite,
    background = ZestLightBackground,
    onBackground = ZestLightTextPrimary,
    surface = ZestLightSurface,
    onSurface = ZestLightTextPrimary,
    surfaceVariant = ZestLightSurfaceCard,
    onSurfaceVariant = ZestLightTextSecondary,
    outline = ZestLightBorderGlass,
    error = ZestError,
    onError = ZestWhite
)

@Composable
fun ZestMediaTheme(
    isDarkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (isDarkTheme) ZestDarkColorScheme else ZestLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = (if (isDarkTheme) ZestNavySurfaceCard else ZestLightSurface).toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !isDarkTheme
                insetsController.isAppearanceLightNavigationBars = !isDarkTheme
            }
        }
    }

    CompositionLocalProvider(LocalIsDarkTheme provides isDarkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
