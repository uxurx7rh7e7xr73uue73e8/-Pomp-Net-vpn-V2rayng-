package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Composable
fun PompNetTheme(
    colorTheme: AppColorTheme = AppColorTheme.POMP_DEFAULT,
    content: @Composable () -> Unit
) {
    val target = paletteForTheme(colorTheme)
    val animSpec = tween<Color>(durationMillis = 360)

    val bgDark by animateColorAsState(target.bgDark, animSpec, label = "bgDark")
    val bgDarkSurface by animateColorAsState(target.bgDarkSurface, animSpec, label = "bgDarkSurface")
    val bgCard by animateColorAsState(target.bgCard, animSpec, label = "bgCard")
    val bgCardElevated by animateColorAsState(target.bgCardElevated, animSpec, label = "bgCardElevated")
    val primaryAccent by animateColorAsState(target.primaryAccent, animSpec, label = "primaryAccent")
    val primaryGlow by animateColorAsState(target.primaryGlow, animSpec, label = "primaryGlow")
    val secondaryAccent by animateColorAsState(target.secondaryAccent, animSpec, label = "secondaryAccent")
    val deepAccent by animateColorAsState(target.deepAccent, animSpec, label = "deepAccent")
    val violetAccent by animateColorAsState(target.violetAccent, animSpec, label = "violetAccent")
    val cyberGlow by animateColorAsState(target.cyberGlow, animSpec, label = "cyberGlow")
    val borderSubtle by animateColorAsState(target.borderSubtle, animSpec, label = "borderSubtle")
    val borderHighlight by animateColorAsState(target.borderHighlight, animSpec, label = "borderHighlight")
    val glassSurfaceTint by animateColorAsState(target.glassSurfaceTint, animSpec, label = "glassSurfaceTint")
    val glassFrostOverlay by animateColorAsState(target.glassFrostOverlay, animSpec, label = "glassFrostOverlay")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "textPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "textSecondary")
    val textMuted by animateColorAsState(target.textMuted, animSpec, label = "textMuted")
    val accentSuccess by animateColorAsState(target.accentSuccess, animSpec, label = "accentSuccess")
    val accentError by animateColorAsState(target.accentError, animSpec, label = "accentError")
    val accentWarning by animateColorAsState(target.accentWarning, animSpec, label = "accentWarning")
    val onPrimaryAccent by animateColorAsState(target.onPrimaryAccent, animSpec, label = "onPrimaryAccent")

    val animatedPalette = target.copy(
        bgDark = bgDark,
        bgDarkSurface = bgDarkSurface,
        bgCard = bgCard,
        bgCardElevated = bgCardElevated,
        primaryAccent = primaryAccent,
        primaryGlow = primaryGlow,
        secondaryAccent = secondaryAccent,
        deepAccent = deepAccent,
        violetAccent = violetAccent,
        cyberGlow = cyberGlow,
        borderSubtle = borderSubtle,
        borderHighlight = borderHighlight,
        glassSurfaceTint = glassSurfaceTint,
        glassFrostOverlay = glassFrostOverlay,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textMuted = textMuted,
        accentSuccess = accentSuccess,
        accentError = accentError,
        accentWarning = accentWarning,
        onPrimaryAccent = onPrimaryAccent
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = target.isLight
                controller.isAppearanceLightNavigationBars = target.isLight
            }
        }
    }

    val colorScheme = if (target.isLight) {
        lightColorScheme(
            primary = animatedPalette.primaryAccent,
            onPrimary = animatedPalette.onPrimaryAccent,
            primaryContainer = animatedPalette.glassFrostOverlay,
            onPrimaryContainer = animatedPalette.textPrimary,
            secondary = animatedPalette.secondaryAccent,
            onSecondary = Color.White,
            secondaryContainer = animatedPalette.bgCardElevated,
            onSecondaryContainer = animatedPalette.textPrimary,
            tertiary = animatedPalette.cyberGlow,
            background = animatedPalette.bgDark,
            onBackground = animatedPalette.textPrimary,
            surface = animatedPalette.bgDarkSurface,
            onSurface = animatedPalette.textPrimary,
            surfaceVariant = animatedPalette.bgCard,
            onSurfaceVariant = animatedPalette.textSecondary,
            outline = animatedPalette.borderSubtle,
            outlineVariant = animatedPalette.borderHighlight,
            error = animatedPalette.accentError,
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = animatedPalette.primaryAccent,
            onPrimary = animatedPalette.onPrimaryAccent,
            primaryContainer = animatedPalette.deepAccent,
            onPrimaryContainer = Color.White,
            secondary = animatedPalette.violetAccent,
            onSecondary = Color.White,
            secondaryContainer = animatedPalette.bgCardElevated,
            onSecondaryContainer = animatedPalette.textPrimary,
            tertiary = animatedPalette.primaryGlow,
            background = animatedPalette.bgDark,
            onBackground = animatedPalette.textPrimary,
            surface = animatedPalette.bgDarkSurface,
            onSurface = animatedPalette.textPrimary,
            surfaceVariant = animatedPalette.bgCard,
            onSurfaceVariant = animatedPalette.textSecondary,
            outline = animatedPalette.borderSubtle,
            outlineVariant = animatedPalette.borderHighlight,
            error = animatedPalette.accentError,
            onError = Color.White
        )
    }

    CompositionLocalProvider(
        LocalPompPalette provides animatedPalette,
        LocalAppColorTheme provides colorTheme
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    PompNetTheme(
        colorTheme = if (darkTheme) AppColorTheme.POMP_DEFAULT else AppColorTheme.LIGHT_DAY,
        content = content
    )
}
