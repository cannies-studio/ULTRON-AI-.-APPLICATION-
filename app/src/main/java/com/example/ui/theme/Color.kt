package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Default AMOLED Dark palette
val AmoledBlack = Color(0xFF000000)
val MidnightObsidian = Color(0xFF0B0F19)
val GlassCardDark = Color(0xFF141B2D)
val ElevatedCardDark = Color(0xFF1E293B)
val HairlineDark = Color(0x14FFFFFF) // rgba(255,255,255,0.08)

// Light palette
val LightCanvas = Color(0xFFF8FAFC)
val LightCard = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE2E8F0)
val LightInk = Color(0xFF0F172A)
val LightMutedInk = Color(0xFF475569)

// Default accents: Sky Blue & Emerald (no neon purple / neon green)
val SkyBlue = Color(0xFF38BDF8)
val Emerald = Color(0xFF22C55E)
val AmberWarning = Color(0xFFF59E0B)
val CoralError = Color(0xFFEF4444)

fun parseHexColor(hex: String, fallback: Color = SkyBlue): Color {
    return try {
        val clean = hex.removePrefix("#").trim()
        val parsed = when (clean.length) {
            6 -> 0xFF000000L or clean.toLong(16)
            8 -> clean.toLong(16)
            else -> return fallback
        }
        Color(parsed)
    } catch (_: Exception) {
        fallback
    }
}
