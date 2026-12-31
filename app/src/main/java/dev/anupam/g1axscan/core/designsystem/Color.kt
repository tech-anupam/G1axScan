package dev.anupam.g1axscan.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val AccentRed = Color(0xFFD71921)

@Immutable
data class G1ColorScheme(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasBottom: Color,
    val cardPrimary: Color,
    val onCardPrimary: Color,
    val onCardPrimaryMuted: Color,
    val cardInverted: Color,
    val onCardInverted: Color,
    val onCardInvertedMuted: Color,
    val cardSubtle: Color,
    val onCardSubtle: Color,
    val hairline: Color,
    val hairlineOnPrimary: Color,
    val hairlineOnInverted: Color,
    val dockSurface: Color,
    val dockBorder: Color,
    val dockItemInactive: Color,
    val dockIconInactive: Color,
    val dockItemActive: Color,
    val dockIconActive: Color,
    val toggleOffTrack: Color,
    val toggleOffThumb: Color,
    val toggleOnTrack: Color,
    val toggleOnThumb: Color,
    val barInactive: Color,
    val barActive: Color,
    val accent: Color,
    val textPrimary: Color,
    val textMuted: Color
)

val DarkG1Colors = G1ColorScheme(
    isDark = true,
    canvasTop = Color(0xFF343436),
    canvasBottom = Color(0xFF212123),
    cardPrimary = Color(0xFF0E0E0F),
    onCardPrimary = Color(0xFFF2F2EF),
    onCardPrimaryMuted = Color(0xFFA2A29E),
    cardInverted = Color(0xFFECECE8),
    onCardInverted = Color(0xFF101011),
    onCardInvertedMuted = Color(0xFF555552),
    cardSubtle = Color(0xFF1B1B1D),
    onCardSubtle = Color(0xFFEAEAE6),
    hairline = Color(0x33FFFFFF),
    hairlineOnPrimary = Color(0x2EFFFFFF),
    hairlineOnInverted = Color(0x29000000),
    dockSurface = Color(0xE03E3E41),
    dockBorder = Color(0x33FFFFFF),
    dockItemInactive = Color(0xFF121213),
    dockIconInactive = Color(0xFFEFEFED),
    dockItemActive = Color(0xFFF2F2EF),
    dockIconActive = Color(0xFF101011),
    toggleOffTrack = Color(0xFF2B2B2E),
    toggleOffThumb = Color(0xFFEFEFED),
    toggleOnTrack = Color(0xFFF2F2EF),
    toggleOnThumb = Color(0xFF101011),
    barInactive = Color(0xFF3A3A3D),
    barActive = Color(0xFFF2F2EF),
    accent = AccentRed,
    textPrimary = Color(0xFFF2F2EF),
    textMuted = Color(0xFFB3B3AE)
)

val LightG1Colors = G1ColorScheme(
    isDark = false,
    canvasTop = Color(0xFFEBEBE8),
    canvasBottom = Color(0xFFDFDFDB),
    cardPrimary = Color(0xFFFFFFFF),
    onCardPrimary = Color(0xFF111112),
    onCardPrimaryMuted = Color(0xFF5C5C58),
    cardInverted = Color(0xFF111112),
    onCardInverted = Color(0xFFF4F4F1),
    onCardInvertedMuted = Color(0xFFA6A6A0),
    cardSubtle = Color(0xFFF5F5F2),
    onCardSubtle = Color(0xFF141415),
    hairline = Color(0x22000000),
    hairlineOnPrimary = Color(0x22000000),
    hairlineOnInverted = Color(0x33FFFFFF),
    dockSurface = Color(0xEBFFFFFF),
    dockBorder = Color(0x1F000000),
    dockItemInactive = Color(0xFFECECE8),
    dockIconInactive = Color(0xFF181819),
    dockItemActive = Color(0xFF111112),
    dockIconActive = Color(0xFFF4F4F1),
    toggleOffTrack = Color(0xFFD5D5D0),
    toggleOffThumb = Color(0xFF111112),
    toggleOnTrack = Color(0xFF111112),
    toggleOnThumb = Color(0xFFF4F4F1),
    barInactive = Color(0xFFD2D2CD),
    barActive = Color(0xFF111112),
    accent = AccentRed,
    textPrimary = Color(0xFF111112),
    textMuted = Color(0xFF545450)
)

val LocalG1Colors = staticCompositionLocalOf { DarkG1Colors }
