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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Spatial UI layer aligned 1:1 with Padhai-mode's real purple/violet Silk aesthetic.
 * UI-only layer — changes no app logic, services, or preferences.
 */
data class SpatialPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val nestedSurface: Color,
    val text: Color,
    val subText: Color,
    val accent: Color,
    val accentFill: Color,
    val secondaryGlow: Color,
    val good: Color = Color(0xFF34D399),
    val bad: Color = Color(0xFFF87171)
)

@Composable
fun rememberSpatialPalette(
    isDark: Boolean = true,
    bg: Color = if (isDark) Color(0xFF05040A) else Color(0xFFF4F6FB),
    text: Color = if (isDark) Ds.Ink else Color(0xFF11131A),
    subText: Color = if (isDark) Ds.Muted else Color(0xFF5A6072),
    accent: Color = Ds.Primary
): SpatialPalette {
    val isGreen = greenOn
    val isMonochrome = isMonochromeColor(accent)
    val glowPrimary = when {
        isGreen -> Color(0xFF10B981)
        isMonochrome -> Color(0xFF14B8A6) // Teal fallback on monochrome themes
        else -> accent // #8B5CF6 violet/purple Silk accent
    }
    val glowSecondary = when {
        isGreen -> Color(0xFF14B8A6)
        isMonochrome -> Color(0xFF8B5CF6) // Lavender fallback on monochrome themes
        else -> Ds.Fill // #A78BFA soft lavender glow
    }

    return remember(isDark, bg, text, subText, accent, isGreen) {
        SpatialPalette(
            isDark = isDark,
            bg = bg,
            surface = if (isDark) Color(0xCC110D1D) else Color(0xF0FFFFFF),
            nestedSurface = if (isDark) Color(0xB8181329) else Color(0xE8F3F5FC),
            text = text,
            subText = subText,
            accent = glowPrimary,
            accentFill = if (isGreen) Color(0xFF34D399) else Ds.Fill,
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
 * Light/Dark-safe spatial glass gradient fill.
 * NEVER blends `theme.text` and `theme.field` — prevents silver/grey banding on cards.
 */
fun spatialGlassFill(palette: SpatialPalette, nested: Boolean = false): Brush {
    return if (palette.isDark) {
        if (nested) {
            Brush.verticalGradient(
                listOf(Color(0xC21A1530), Color(0xB6141025), Color(0xB0110D1F))
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xD8151026), Color(0xCE100C1E), Color(0xC80D0A18))
            )
        }
    } else {
        if (nested) {
            Brush.verticalGradient(
                listOf(Color(0xF0F8F9FE), Color(0xE6F2F4FC))
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xF5FFFFFF), Color(0xEAF5F7FD))
            )
        }
    }
}

/** Subtle purple-tinted specular glass rim tuned separately for dark OLED and light surfaces. */
fun spatialGlassBorder(palette: SpatialPalette, highlight: Boolean = false): Brush {
    return if (palette.isDark) {
        val top = if (highlight) palette.accentFill.copy(alpha = 0.55f) else palette.accent.copy(alpha = 0.28f)
        val bottom = if (highlight) palette.accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f)
        Brush.verticalGradient(listOf(top, bottom))
    } else {
        val top = if (highlight) palette.accent.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.08f)
        val bottom = Color.Black.copy(alpha = 0.03f)
        Brush.verticalGradient(listOf(top, bottom))
    }
}

fun Modifier.spatialCard(
    palette: SpatialPalette,
    radius: Dp = 24.dp,
    nested: Boolean = false,
    highlight: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(spatialGlassFill(palette, nested = nested))
        .border(1.dp, spatialGlassBorder(palette, highlight = highlight), shape)
}

/**
 * OLED backdrop with purple Silk ambient waves (or Teal + Lavender fallback on monochrome accents).
 */
@Composable
fun SpatialBackdrop(
    palette: SpatialPalette,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glowA = if (isMonochromeColor(palette.accent)) Color(0xFF14B8A6) else palette.accent
    val glowB = palette.secondaryGlow

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowA.copy(alpha = 0.26f), Color.Transparent),
                    center = Offset(w * 0.20f, h * 0.08f),
                    radius = w * 0.85f
                ),
                radius = w * 0.85f,
                center = Offset(w * 0.20f, h * 0.08f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowB.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(w * 0.85f, h * 0.24f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.85f, h * 0.24f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowA.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(w * 0.12f, h * 0.56f),
                    radius = w * 0.70f
                ),
                radius = w * 0.70f,
                center = Offset(w * 0.12f, h * 0.56f)
            )
        }
        content()
    }
}

/**
 * Clean centered header (`←   Blocking & Rules`) matching the real app screenshot,
 * with solid-fade backing covering the status bar area so cards never bleed behind text.
 */
@Composable
fun SpatialTopBar(
    title: String,
    palette: SpatialPalette,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fadeBacking = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to palette.bg.copy(alpha = 0.99f),
            0.70f to palette.bg.copy(alpha = 0.94f),
            1.00f to Color.Transparent
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(fadeBacking)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .padding(bottom = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .align(Alignment.CenterStart)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            GlyphBack(tint = palette.text, modifier = Modifier.size(20.dp))
        }
        Text(
            text = title,
            color = palette.text,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 52.dp)
        )
    }
}

/**
 * Clean Spatial pill switch matching the real app's thick purple pill toggle look.
 */
@Composable
fun SpatialPillSwitch(
    checked: Boolean,
    palette: SpatialPalette,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val trackBg = when {
        checked && enabled -> palette.accentFill
        checked && !enabled -> palette.accentFill.copy(alpha = 0.45f)
        else -> Color(0xFF282438)
    }
    val thumbColor = if (checked) Color(0xFF141024) else Color(0xFFABA6BE)
    val trackBorder = if (checked) Color.Transparent else Color.White.copy(alpha = 0.14f)

    Box(
        modifier = Modifier
            .width(54.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(trackBg)
            .border(1.dp, trackBorder, RoundedCornerShape(99.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(if (checked) 22.dp else 16.dp)
                .clip(CircleShape)
                .background(thumbColor)
        )
    }
}

/**
 * Clean BarButton with genuinely distinct active vs inactive tints.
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
    val activeTint = Color(0xFF0A0F14)
    val inactiveTint = palette.subText
    val tint = if (active) activeTint else inactiveTint
    val bgColor = if (active) palette.accentFill else Color.Transparent

    Column(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (leading != null) {
            leading(tint)
            Spacer(Modifier.height(2.dp))
        }
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * High-opacity 5-tab floating bottom bar (`Focus | Rules | Timers | Stats | Setup`)
 * matching the real app screenshot with solid dark fade scrim backing.
 */
@Composable
fun SpatialFiveTabBar(
    selectedTab: Int,
    palette: SpatialPalette,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrim = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.30f to palette.bg.copy(alpha = 0.88f),
            1.00f to palette.bg.copy(alpha = 0.99f)
        )
    )
    val barFill = if (palette.isDark) Color(0xF6130F21) else Color(0xFAFFFFFF)
    val barShape = RoundedCornerShape(32.dp)
    val tabs = listOf("Focus", "Rules", "Timers", "Stats", "Setup")

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(scrim)
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(barShape)
                .background(barFill)
                .border(1.dp, spatialGlassBorder(palette, highlight = false), barShape)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, label ->
                BarButton(
                    label = label,
                    active = index == selectedTab,
                    palette = palette,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f),
                    leading = { tint ->
                        when (index) {
                            0 -> GlyphFocus(tint, Modifier.size(18.dp))
                            1 -> GlyphSliders(tint, Modifier.size(18.dp))
                            2 -> GlyphClock(tint, Modifier.size(18.dp))
                            3 -> GlyphBars(tint, Modifier.size(18.dp))
                            else -> GlyphGear(tint, Modifier.size(18.dp))
                        }
                    }
                )
            }
        }
    }
}

fun Color.isDarkSurface(): Boolean = this.luminance() < 0.45f
