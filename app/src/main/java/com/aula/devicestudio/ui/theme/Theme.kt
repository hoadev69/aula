package com.aula.devicestudio.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

object StudioColors {
    val Background = Color(0xFF090D16)
    val Panel = Color(0xFF111726)
    val PanelVariant = Color(0xFF182236)
    val PanelHover = Color(0xFF22304A)
    val Border = Color(0xFF1E2B42)
    val BorderLight = Color(0xFF2E3E5C)

    val Primary = Color(0xFF38BDF8)       // Cyan accent (AulaToolkit signature)
    val PrimaryGlow = Color(0x3338BDF8)
    val Secondary = Color(0xFF818CF8)     // Soft Indigo
    val AccentGreen = Color(0xFF4ADE80)   // Mint green (Connected / OK)
    val AccentAmber = Color(0xFFFBBF24)   // Warning / Dongle / Modified
    val AccentRed = Color(0xFFF87171)     // Error / Disconnected

    val KeycapBase = Color(0xFF182030)
    val KeycapBorder = Color(0xFF293750)
    val KeycapHover = Color(0xFF2C3E5E)
    val KeycapSelected = Color(0xFF38BDF8)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val ConsoleBg = Color(0xFF05070D)
}

val StudioColorScheme = darkColorScheme(
    primary = StudioColors.Primary,
    onPrimary = Color(0xFF082F49),
    secondary = StudioColors.Secondary,
    onSecondary = Color(0xFF1E1B4B),
    background = StudioColors.Background,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.Panel,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.PanelVariant,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.Border,
    error = StudioColors.AccentRed
)
