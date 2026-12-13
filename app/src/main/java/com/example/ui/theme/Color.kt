package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Luminous Aurora-Glass Dark Palette (Matches User Reference UI)
val DarkBg = Color(0xFF071124)
val DarkSurface = Color(0xCC0E1E3A)
val DarkSurfaceVariant = Color(0xCC132748)
val DarkSurfaceElevated = Color(0xE618325B)
val DarkOutline = Color(0xFF284C7E)
val DarkTextPrimary = Color(0xFFF5F9FF)
val DarkTextSecondary = Color(0xFF9BB4D8)

// Crisp Light Terminal Palette
val LightBg = Color(0xFFF2F6FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE8EFF9)
val LightSurfaceElevated = Color(0xFFDDE7F5)
val LightOutline = Color(0xFFC5D4E8)
val LightTextPrimary = Color(0xFF0A1426)
val LightTextSecondary = Color(0xFF475B7A)

// Brand & Luminous Neon Semantic Accents
val EmeraldPulse = Color(0xFF00E59B)
val EmeraldDeep = Color(0xFF059669)
val CyanObv = Color(0xFF22D3EE)
val RoseBear = Color(0xFFFF4B6E)
val RoseDeep = Color(0xFFE11D48)
val AmberBrand = Color(0xFFF5B841)
val ElectricBlue = Color(0xFF2CC5FF)
val VioletRsi = Color(0xFFA78BFA)
val MagentaSignal = Color(0xFFEC4899)

@Immutable
data class TradingColors(
    val bullish: Color,
    val bullishContainer: Color,
    val bearish: Color,
    val bearishContainer: Color,
    val fvgBullish: Color,
    val fvgBearish: Color,
    val liquiditySweep: Color,
    val structureBos: Color,
    val structureChoch: Color,
    val rsiLine: Color,
    val obvLine: Color,
    val brandGold: Color,
    val activeBlue: Color,
    val magentaAccent: Color,
    val premiumZone: Color,
    val premiumBorder: Color,
    val discountZone: Color,
    val discountBorder: Color,
    val equilibriumLine: Color,
    val neutralBadge: Color,
    val chartGrid: Color,
    val cardBorder: Color,
    val chartBg: Color,
    val auroraTopLeft: Color,
    val auroraTopRight: Color,
    val auroraMidRight: Color,
    val auroraBottom: Color,
    val glassSurface: Color,
    val glassBorder: Color,
)

val DarkTradingColors = TradingColors(
    bullish = Color(0xFF00E59B),
    bullishContainer = Color(0x4D065F46),
    bearish = Color(0xFFFF4D6D),
    bearishContainer = Color(0x4D881337),
    fvgBullish = Color(0xFF22B8FF),
    fvgBearish = Color(0xFFFB923C),
    liquiditySweep = Color(0xFFE2E8F0),
    structureBos = Color(0xFF22D3EE),
    structureChoch = Color(0xFF00E59B),
    rsiLine = Color(0xFFA78BFA),
    obvLine = Color(0xFF22D3EE),
    brandGold = AmberBrand,
    activeBlue = ElectricBlue,
    magentaAccent = MagentaSignal,
    premiumZone = Color(0x38FF4B6E),
    premiumBorder = Color(0xCCFF4B6E),
    discountZone = Color(0x3600E59B),
    discountBorder = Color(0xCC00E59B),
    equilibriumLine = Color(0xFF6B85AD),
    neutralBadge = Color(0xFF1E3256),
    chartGrid = Color(0x333A5A8C),
    cardBorder = Color(0x663B679E),
    chartBg = Color(0xAA07162E),
    auroraTopLeft = Color(0xFF331B54),
    auroraTopRight = Color(0xFF172C57),
    auroraMidRight = Color(0xFF0B3A54),
    auroraBottom = Color(0xFF050E20),
    glassSurface = Color(0x990D1E3B),
    glassBorder = Color(0x664178A8),
)

val LightTradingColors = TradingColors(
    bullish = Color(0xFF059669),
    bullishContainer = Color(0xFFD1FAE5),
    bearish = Color(0xFFE11D48),
    bearishContainer = Color(0xFFFFE4E6),
    fvgBullish = Color(0xFF0284C7),
    fvgBearish = Color(0xFFEA580C),
    liquiditySweep = Color(0xFF1E293B),
    structureBos = Color(0xFF0284C7),
    structureChoch = Color(0xFF059669),
    rsiLine = Color(0xFF7C3AED),
    obvLine = Color(0xFF0891B2),
    brandGold = Color(0xFFD97706),
    activeBlue = Color(0xFF0284C7),
    magentaAccent = Color(0xFFDB2777),
    premiumZone = Color(0x28E11D48),
    premiumBorder = Color(0xAAE11D48),
    discountZone = Color(0x28059669),
    discountBorder = Color(0xAA059669),
    equilibriumLine = Color(0xFF64748B),
    neutralBadge = Color(0xFFE2E8F0),
    chartGrid = Color(0xFFE2E8F0),
    cardBorder = Color(0xFFD0DCEB),
    chartBg = Color(0xFFF7FAFE),
    auroraTopLeft = Color(0xFFEAE6F8),
    auroraTopRight = Color(0xFFE4EEFA),
    auroraMidRight = Color(0xFFE1F2F7),
    auroraBottom = Color(0xFFF2F6FC),
    glassSurface = Color(0xEEFFFFFF),
    glassBorder = Color(0xFFBBD0EB),
)

val LocalTradingColors = staticCompositionLocalOf { DarkTradingColors }
