package com.padhai.mode

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Spatial UI token bundle mapped directly to Padhai-mode's theme.
 * Supports both light and dark surfaces and protects against monochrome accents.
 */
data class SpatialPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val cardBase: Color,
    val text: Color,
    val subText: Color,
    val accent: Color,
    val secondaryGlow: Color,
    val good: Color = Color(0xFF34D399),
    val bad: Color = Color(0xFFF87171)
)

/**
 * Default Spatial palette aligned with Padhai-mode's Ds & Wallpapers.
 * Pass `isDark = false` if a light wallpaper/theme is added later.
 */
@Composable
fun rememberSpatialPalette(
    isDark: Boolean = true,
    bg: Color = if (isDark) Color(0xFF05060B) else Color(0xFFF4F6FB),
    text: Color = if (isDark) Ds.Ink else Color(0xFF11131A),
    subText: Color = if (isDark) Ds.Muted else Color(0xFF5A6072),
    accent: Color = Ds.Primary
): SpatialPalette {
    val isGreen = greenOn
    val isMonochrome = isMonochromeColor(accent)
    val glowPrimary = when {
        isGreen -> Color(0xFF14B8A6) // Emerald/teal when green wallpaper active
        isMonochrome -> Color(0xFF14B8A6) // Fallback teal for OLED glow on monochrome themes
        else -> accent
    }
    val glowSecondary = when {
        isGreen -> Color(0xFF10B981)
        isMonochrome -> Color(0xFF8B5CF6) // Fallback lavender for OLED glow on monochrome themes
        else -> Color(0xFF8B5CF6)
    }

    return remember(isDark, bg, text, subText, accent, isGreen) {
        SpatialPalette(
            isDark = isDark,
            bg = bg,
            surface = if (isDark) Color(0xFF0C0D16) else Color(0xFFFFFFFF),
            cardBase = if (isDark) Color(0xFF131320) else Color(0xFFFFFFFF),
            text = text,
            subText = subText,
            accent = glowPrimary,
            secondaryGlow = glowSecondary
        )
    }
}

/** Detects low-saturation grey/white/black accents so OLED backdrop glow never washes out to grey. */
fun isMonochromeColor(color: Color): Boolean {
    val argb = color.toArgb()
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val saturation = if (max == 0f) 0f else (max - min) / max
    return saturation < 0.16f
}

/**
 * Light/Dark-safe glass gradient fill.
 * NEVER blends `theme.text` and `theme.field` directly — prevents silver/grey banding on cards.
 */
fun spatialGlassFill(palette: SpatialPalette, elevated: Boolean = false): Brush {
    return if (palette.isDark) {
        val top = if (elevated) Color(0xE01A1B2E) else Color(0xD6131422)
        val mid = if (elevated) Color(0xD4141524) else Color(0xCC0F101C)
        val bottom = if (elevated) Color(0xCE10111D) else Color(0xC60B0C16)
        Brush.verticalGradient(listOf(top, mid, bottom))
    } else {
        val top = if (elevated) Color(0xF5FFFFFF) else Color(0xEBFFFFFF)
        val mid = if (elevated) Color(0xEAF9FAFE) else Color(0xE0F5F7FC)
        val bottom = if (elevated) Color(0xE4F1F4FB) else Color(0xDAEEF1F8)
        Brush.verticalGradient(listOf(top, mid, bottom))
    }
}

/** Crisp specular edge border tuned separately for dark OLED and light surfaces. */
fun spatialGlassBorder(palette: SpatialPalette, highlight: Boolean = false): Brush {
    return if (palette.isDark) {
        val top = if (highlight) palette.accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f)
        val bottom = if (highlight) palette.secondaryGlow.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.04f)
        Brush.verticalGradient(listOf(top, bottom))
    } else {
        val top = if (highlight) palette.accent.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.08f)
        val bottom = Color.Black.copy(alpha = 0.03f)
        Brush.verticalGradient(listOf(top, bottom))
    }
}

/**
 * Spatial glass card modifier using light/dark-aware fill and edge highlight.
 */
fun Modifier.spatialCard(
    palette: SpatialPalette,
    radius: Dp = 22.dp,
    elevated: Boolean = false,
    highlight: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(spatialGlassFill(palette, elevated = elevated))
        .border(1.dp, spatialGlassBorder(palette, highlight = highlight), shape)
}

/**
 * OLED backdrop with guaranteed Teal + Lavender radial ambient glow
 * even when the active theme accent is monochrome (grey/white/black).
 */
@Composable
fun SpatialBackdrop(
    palette: SpatialPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val useOledTealLavender = palette.isDark
    val tealGlow = if (isMonochromeColor(palette.accent)) Color(0xFF14B8A6) else palette.accent
    val lavenderGlow = palette.secondaryGlow

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Top-left ambient glow (Teal on OLED / monochrome)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tealGlow.copy(alpha = if (useOledTealLavender) 0.22f else 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.14f, h * 0.10f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.14f, h * 0.10f)
            )

            // Mid-right ambient glow (Lavender on OLED / monochrome)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lavenderGlow.copy(alpha = if (useOledTealLavender) 0.20f else 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.90f, h * 0.42f),
                    radius = w * 0.80f
                ),
                radius = w * 0.80f,
                center = Offset(w * 0.90f, h * 0.42f)
            )

            // Bottom subtle depth lift
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tealGlow.copy(alpha = if (useOledTealLavender) 0.10f else 0.06f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.95f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.50f, h * 0.95f)
            )
        }
        content()
    }
}

/**
 * Sticky Settings header with solid-fade backing covering BOTH the status bar area
 * and behind the pill, so scrolling cards never bleed behind header text.
 */
@Composable
fun SpatialStickyHeader(
    title: String,
    subtitle: String,
    palette: SpatialPalette,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fadeBacking = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to palette.bg.copy(alpha = 0.99f),
            0.70f to palette.bg.copy(alpha = 0.95f),
            0.88f to palette.bg.copy(alpha = 0.72f),
            1.00f to Color.Transparent
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(fadeBacking)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .spatialCard(palette, radius = 26.dp, elevated = true)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (palette.isDark) Color.White.copy(alpha = 0.08f)
                        else Color.Black.copy(alpha = 0.06f)
                    )
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                GlyphBack(tint = palette.text, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = palette.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    color = palette.subText,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Clean BarButton with genuinely distinct active vs inactive tint values.
 * Fixes the redundant `if (active) theme.text else theme.text` bug.
 */
@Composable
fun BarButton(
    label: String,
    active: Boolean,
    palette: SpatialPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable (Color) -> Unit)? = null
) {
    val activeTint = if (palette.isDark) Color(0xFF0A0F14) else Color.White
    val inactiveTint = palette.text
    val tint = if (active) activeTint else inactiveTint
    val bgColor = if (active) palette.accent else Color.Transparent
    val shape = RoundedCornerShape(22.dp)

    Row(
        modifier = modifier
            .height(46.dp)
            .clip(shape)
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leading != null) {
            leading(tint)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = tint,
            fontSize = 14.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

/**
 * High-opacity bottom bar (`Close | Focus`) with solid scrim backing covering the
 * navigation bar area so scrolled cards and icons never collide with button text.
 */
@Composable
fun SpatialBottomBar(
    palette: SpatialPalette,
    focusActive: Boolean,
    onClose: () -> Unit,
    onFocus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrim = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.30f to palette.bg.copy(alpha = 0.88f),
            1.00f to palette.bg.copy(alpha = 0.99f)
        )
    )
    val barFill = if (palette.isDark) Color(0xF711121D) else Color(0xFAFFFFFF)
    val barShape = RoundedCornerShape(30.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(scrim)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(barShape)
                .background(barFill)
                .border(1.dp, spatialGlassBorder(palette, highlight = focusActive), barShape)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BarButton(
                label = "Close",
                active = false,
                palette = palette,
                onClick = onClose,
                modifier = Modifier.weight(1f),
                leading = { tint -> GlyphClose(tint = tint, modifier = Modifier.size(16.dp)) }
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(
                        if (palette.isDark) Color.White.copy(alpha = 0.14f)
                        else Color.Black.copy(alpha = 0.12f)
                    )
            )
            BarButton(
                label = "Focus",
                active = focusActive,
                palette = palette,
                onClick = onFocus,
                modifier = Modifier.weight(1f),
                leading = { tint -> GlyphFocus(tint = tint, modifier = Modifier.size(16.dp)) }
            )
        }
    }
}

/** Convenience helper so callers can check surface brightness reliably. */
fun Color.isDarkSurface(): Boolean = this.luminance() < 0.45f
