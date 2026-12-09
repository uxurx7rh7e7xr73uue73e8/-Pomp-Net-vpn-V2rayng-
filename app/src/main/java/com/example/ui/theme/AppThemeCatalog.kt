package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

enum class ThemeCategory(
    val id: String,
    val titleFa: String,
    val titleEn: String
) {
    ALL("all", "همه (۱۱۲)", "All (112)"),
    COMBINED_GRADIENT("combined", "ترکیبی و گرادیانت", "Combined"),
    SOLID_DARK("solid_dark", "ساده تیره", "Solid Dark"),
    SOLID_LIGHT("solid_light", "ساده روشن", "Solid Light"),
    NEON_CYBER("neon", "نئون و گیمینگ", "Neon & Cyber"),
    LUXURY_NATURE("luxury", "لوکس و پاستلی", "Luxury & Pastel")
}

internal data class ExtendedThemeSpec(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val bgTint: Color,
    val isLight: Boolean
)

internal fun buildPaletteFromSpec(spec: ExtendedThemeSpec): PompPalette {
    val primary = spec.primary
    val secondary = spec.secondary
    val tertiary = spec.tertiary

    return if (spec.isLight) {
        val baseWhite = Color(0xFFFFFFFF)
        val tint = spec.bgTint
        val bgDark = lerp(Color(0xFFEAEEF5), tint, 0.22f)
        val bgSurface = lerp(Color(0xFFF6F8FC), tint, 0.16f)
        val bgCard = lerp(baseWhite, tint, 0.05f)
        val bgElevated = lerp(Color(0xFFE2E8F2), tint, 0.25f)
        val borderSubtle = lerp(Color(0xFFCBD5E1), primary, 0.16f)
        val glassTint = lerp(baseWhite, tint, 0.08f)
        val glassFrost = lerp(Color(0xFFDCE6F7), tint, 0.35f)
        val deepAccent = lerp(primary, Color(0xFF090D16), 0.24f)
        val onPrimary = if (primary.luminance() > 0.45f) Color(0xFF090D16) else Color.White

        PompPalette(
            bgDark = bgDark,
            bgDarkSurface = bgSurface,
            bgCard = bgCard,
            bgCardElevated = bgElevated,
            primaryAccent = primary,
            primaryGlow = lerp(primary, Color.White, 0.22f),
            secondaryAccent = secondary,
            deepAccent = deepAccent,
            violetAccent = tertiary,
            cyberGlow = tertiary,
            borderSubtle = borderSubtle,
            borderHighlight = primary,
            glassSurfaceTint = glassTint,
            glassFrostOverlay = glassFrost,
            textPrimary = Color(0xFF090D16),
            textSecondary = Color(0xFF334155),
            textMuted = Color(0xFF526075),
            accentSuccess = Color(0xFF059669),
            accentError = Color(0xFFDC2626),
            accentWarning = Color(0xFFD97706),
            onPrimaryAccent = onPrimary,
            isLight = true
        )
    } else {
        val pureOled = Color(0xFF020306)
        val tint = spec.bgTint
        val bgDark = lerp(pureOled, tint, 0.22f)
        val bgSurface = lerp(Color(0xFF080A12), tint, 0.36f)
        val bgCard = lerp(Color(0xFF0E1220), tint, 0.42f)
        val bgElevated = lerp(Color(0xFF161C30), tint, 0.48f)
        val borderSubtle = lerp(Color(0xFF232C46), primary, 0.22f)
        val glassTint = lerp(Color(0xFF101526), tint, 0.45f)
        val glassFrost = lerp(Color(0xFF1E2944), tint, 0.55f)
        val deepAccent = lerp(primary, secondary, 0.42f)
        val onPrimary = if (primary.luminance() > 0.40f) Color(0xFF04060A) else Color.White

        PompPalette(
            bgDark = bgDark,
            bgDarkSurface = bgSurface,
            bgCard = bgCard,
            bgCardElevated = bgElevated,
            primaryAccent = primary,
            primaryGlow = lerp(primary, Color.White, 0.28f),
            secondaryAccent = secondary,
            deepAccent = lerp(deepAccent, pureOled, 0.20f),
            violetAccent = tertiary,
            cyberGlow = tertiary,
            borderSubtle = borderSubtle,
            borderHighlight = lerp(primary, secondary, 0.35f),
            glassSurfaceTint = glassTint,
            glassFrostOverlay = glassFrost,
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = lerp(Color(0xFFC2CEE0), primary, 0.08f),
            textMuted = lerp(Color(0xFF8394AB), primary, 0.06f),
            accentSuccess = Color(0xFF00E676),
            accentError = Color(0xFFFF3358),
            accentWarning = Color(0xFFFFB300),
            onPrimaryAccent = onPrimary,
            isLight = false
        )
    }
}
