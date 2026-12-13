package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.CachedAppearance
import com.example.model.ACCENT_PRESETS
import com.example.model.CardDensity
import com.example.model.FontScaleOption
import com.example.model.ThemeMode

val LocalAppearance = staticCompositionLocalOf { CachedAppearance() }
val LocalCardDensityDp = staticCompositionLocalOf { 16.dp }

private val UltronShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun UltronTheme(
    appearance: CachedAppearance = CachedAppearance(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (ThemeMode.safeValueOf(appearance.themeMode)) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val preset = ACCENT_PRESETS.firstOrNull { it.id == appearance.accentPreset }
    val primaryColor = if (appearance.accentPreset == "custom") {
        parseHexColor(appearance.customAccentHex, SkyBlue)
    } else {
        parseHexColor(preset?.primaryHex ?: "#38BDF8", SkyBlue)
    }
    val secondaryColor = if (appearance.accentPreset == "custom") {
        Emerald
    } else {
        parseHexColor(preset?.secondaryHex ?: "#22C55E", Emerald)
    }

    val onPrimary = if (primaryColor.luminance() > 0.45f) Color(0xFF04101B) else Color.White
    val onSecondary = if (secondaryColor.luminance() > 0.45f) Color(0xFF04140B) else Color.White

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = onPrimary,
            primaryContainer = primaryColor.copy(alpha = 0.18f),
            onPrimaryContainer = primaryColor,
            secondary = secondaryColor,
            onSecondary = onSecondary,
            secondaryContainer = secondaryColor.copy(alpha = 0.16f),
            onSecondaryContainer = secondaryColor,
            background = AmoledBlack,
            onBackground = Color(0xFFF8FAFC),
            surface = MidnightObsidian,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = GlassCardDark,
            onSurfaceVariant = Color(0xFF94A3B8),
            outline = HairlineDark,
            error = CoralError,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primaryColor,
            onPrimary = onPrimary,
            primaryContainer = primaryColor.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF0C4A6E),
            secondary = secondaryColor,
            onSecondary = onSecondary,
            secondaryContainer = secondaryColor.copy(alpha = 0.14f),
            onSecondaryContainer = Color(0xFF14532D),
            background = LightCanvas,
            onBackground = LightInk,
            surface = LightCard,
            onSurface = LightInk,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightMutedInk,
            outline = Color(0x1F0F172A),
            error = CoralError,
            onError = Color.White
        )
    }

    val fontScale = FontScaleOption.safeValueOf(appearance.fontScale).multiplier
    val densityDp = CardDensity.safeValueOf(appearance.cardDensity).paddingDp.dp

    CompositionLocalProvider(
        LocalAppearance provides appearance,
        LocalCardDensityDp provides densityDp
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildUltronTypography(fontScale),
            shapes = UltronShapes,
            content = content
        )
    }
}

@Composable
fun UltronBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val appearance = LocalAppearance.current
    val useDark = MaterialTheme.colorScheme.background.luminance() < 0.25f
    val blurRadius: Dp = (appearance.bgBlur * 24f).dp
    val dimAlpha = appearance.bgDim.coerceIn(0.15f, 0.88f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (useDark) {
                        listOf(AmoledBlack, MidnightObsidian)
                    } else {
                        listOf(LightCanvas, Color(0xFFEFF6FF))
                    }
                )
            )
    ) {
        val wallpaperRes = when (appearance.wallpaperId) {
            "aurora" -> R.drawable.img_wall_aurora_1796998601036
            "orbit" -> R.drawable.img_wall_orbit_1796998600754
            "prism" -> R.drawable.img_wall_prism_1796998601770
            "botanical" -> R.drawable.img_wall_botanical_1796998600227
            else -> null
        }

        if (appearance.wallpaperId == "custom" && appearance.customBgUri.isNotBlank()) {
            AsyncImage(
                model = appearance.customBgUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
            )
        } else if (wallpaperRes != null) {
            Image(
                painter = painterResource(id = wallpaperRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
            )
        } else if (appearance.wallpaperId == "gradient_sky") {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                MaterialTheme.colorScheme.background,
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.20f)
                            )
                        )
                    )
            )
        }

        // Auto-contrast readable overlay
        if (appearance.wallpaperId != "none") {
            val scrimColor = if (useDark) Color.Black else Color.White
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor.copy(alpha = dimAlpha))
            )
        }

        content()
    }
}

@Composable
fun ultronCardColors() = CardDefaults.cardColors(
    containerColor = if (MaterialTheme.colorScheme.background.luminance() < 0.25f) {
        Color(0xD9141B2D)
    } else {
        Color(0xEBFFFFFF)
    }
)

@Composable
fun ultronCardBorder(): BorderStroke = BorderStroke(
    width = 1.dp,
    color = MaterialTheme.colorScheme.outline
)
