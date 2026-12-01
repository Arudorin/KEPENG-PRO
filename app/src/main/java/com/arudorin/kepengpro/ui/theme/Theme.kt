package com.arudorin.kepengpro.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val KepengDarkColorScheme = darkColorScheme(
    primary = PrimaryAccent,
    onPrimary = OnPrimaryAccent,
    primaryContainer = PrimaryAccentContainer,
    onPrimaryContainer = PrimaryAccent,
    secondary = SecondaryAccent,
    onSecondary = OnSecondaryAccent,
    secondaryContainer = SecondaryAccentContainer,
    onSecondaryContainer = SecondaryAccentLight,
    tertiary = HighlightTeal,
    onTertiary = OnAccent,
    tertiaryContainer = SecondaryAccentContainer,
    onTertiaryContainer = HighlightTeal,
    background = BackgroundRoot,
    onBackground = TextPrimary,
    surface = SurfaceBase,
    onSurface = TextPrimary,
    surfaceContainer = SurfaceContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerHigh = SurfaceContainerHigh,
    outline = OutlineHairline,
    outlineVariant = OutlineBorder,
    error = ErrorRed,
    onError = OnAccent,
    surfaceTint = PrimaryAccent,
    inverseSurface = BackgroundRoot,
    inverseOnSurface = TextPrimary,
    inversePrimary = PrimaryAccentHover
)

@Composable
fun KepengTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = BackgroundRoot.toArgb()
                window.navigationBarColor = BackgroundRoot.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = KepengDarkColorScheme,
        typography = KepengTypography,
        shapes = KepengShapes,
        content = content
    )
}
