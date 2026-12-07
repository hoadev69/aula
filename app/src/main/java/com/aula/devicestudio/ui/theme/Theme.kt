package com.aula.devicestudio.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object StudioMotion {
    const val MicroMs = 120
    const val StandardMs = 200
    const val LayoutMs = 240
    val EaseOutExpo = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
}

object StudioColors {
    // Core desktop surfaces (Section 4 specification)
    val Background = Color(0xFF0B0D12)
    val SidebarBg = Color(0xFF0D1016)
    val InputBg = Color(0xFF10131A)
    val Panel = Color(0xFF151922)
    val PanelVariant = Color(0xFF1B202B)
    val Elevated = Color(0xFF1B202B)
    val PanelHover = Color(0xFF222836)
    val Border = Color(0xFF282F3B)
    val BorderLight = Color(0xFF364050)

    // Brand accent: AULA Orange (used strictly for active nav, selected state, primary CTA, focus, progress)
    val Primary = Color(0xFFFF5A1F)
    val PrimaryLight = Color(0xFFFF8A4C)
    val PrimaryGlow = Color(0x26FF5A1F)
    val Secondary = Color(0xFF9CA3AF)

    // Semantic status colors
    val AccentGreen = Color(0xFF22C55E)
    val AccentAmber = Color(0xFFF59E0B)
    val AccentRed = Color(0xFFEF4444)

    // Keyboard keycap tokens
    val KeycapBase = Color(0xFF171C26)
    val KeycapBorder = Color(0xFF2A3242)
    val KeycapHover = Color(0xFF252D3D)
    val KeycapSelected = Color(0xFFFF5A1F)

    // Typography hierarchy
    val TextPrimary = Color(0xFFE8EBF2)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)

    val ConsoleBg = Color(0xFF07090D)
}

val StudioColorScheme = darkColorScheme(
    primary = StudioColors.Primary,
    onPrimary = Color.White,
    primaryContainer = StudioColors.PrimaryGlow,
    onPrimaryContainer = StudioColors.PrimaryLight,
    secondary = StudioColors.PanelVariant,
    onSecondary = StudioColors.TextPrimary,
    background = StudioColors.Background,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.Panel,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.PanelVariant,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.Border,
    outlineVariant = StudioColors.BorderLight,
    error = StudioColors.AccentRed,
    onError = Color.White
)

val StudioTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun AulaStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioColorScheme,
        typography = StudioTypography,
        content = content
    )
}
