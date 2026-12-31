package dev.anupam.g1axscan.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

object G1Theme {
    val colors: G1ColorScheme
        @Composable
        @ReadOnlyComposable
        get() = LocalG1Colors.current
}

@Composable
fun G1axScanTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val g1Colors = if (useDark) DarkG1Colors else LightG1Colors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }
    val materialScheme = if (useDark) {
        darkColorScheme(
            primary = g1Colors.onCardPrimary,
            onPrimary = g1Colors.cardPrimary,
            background = g1Colors.canvasBottom,
            onBackground = g1Colors.textPrimary,
            surface = g1Colors.cardPrimary,
            onSurface = g1Colors.onCardPrimary,
            surfaceVariant = g1Colors.cardSubtle,
            onSurfaceVariant = g1Colors.onCardPrimaryMuted,
            error = AccentRed
        )
    } else {
        lightColorScheme(
            primary = g1Colors.cardInverted,
            onPrimary = g1Colors.onCardInverted,
            background = g1Colors.canvasBottom,
            onBackground = g1Colors.textPrimary,
            surface = g1Colors.cardPrimary,
            onSurface = g1Colors.onCardPrimary,
            surfaceVariant = g1Colors.cardSubtle,
            onSurfaceVariant = g1Colors.onCardPrimaryMuted,
            error = AccentRed
        )
    }
    CompositionLocalProvider(LocalG1Colors provides g1Colors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = G1MaterialTypography,
            content = content
        )
    }
}
