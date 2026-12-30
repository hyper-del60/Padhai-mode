package com.padhai.mode

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Custom Canvas glyphs for Padhai-mode Spatial UI.
 * Uses `quadraticBezierTo()` (NOT `quadraticTo()`) for older Compose compatibility.
 */

@Composable
fun GlyphBack(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.10f
        drawLine(tint, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.22f, h * 0.50f), sw, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.48f, h * 0.24f)
            lineTo(w * 0.20f, h * 0.50f)
            lineTo(w * 0.48f, h * 0.76f)
        }
        drawPath(head, color = tint, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun GlyphFocus(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawCircle(tint, radius = w * 0.18f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawCircle(tint, radius = w * 0.05f, center = Offset(w * 0.5f, h * 0.5f))
    }
}

@Composable
fun GlyphSliders(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.095f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.28f, h * 0.32f), style = stroke)
        drawLine(tint, Offset(w * 0.46f, h * 0.32f), Offset(w * 0.84f, h * 0.32f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.16f, h * 0.68f), Offset(w * 0.54f, h * 0.68f), sw, StrokeCap.Round)
        drawCircle(tint, radius = w * 0.12f, center = Offset(w * 0.72f, h * 0.68f), style = stroke)
    }
}

@Composable
fun GlyphClock(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.28f), w * 0.09f, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.66f, h * 0.58f), w * 0.09f, StrokeCap.Round)
    }
}

@Composable
fun GlyphBars(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.14f
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.44f), Size(sw, h * 0.40f), CornerRadius(w * 0.04f, w * 0.04f))
        drawRoundRect(tint, Offset(w * 0.43f, h * 0.20f), Size(sw, h * 0.64f), CornerRadius(w * 0.04f, w * 0.04f))
        drawRoundRect(tint, Offset(w * 0.68f, h * 0.54f), Size(sw, h * 0.30f), CornerRadius(w * 0.04f, w * 0.04f))
    }
}

@Composable
fun GlyphGear(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(tint, radius = w * 0.24f, center = Offset(cx, cy), style = stroke)
        val teeth = Path().apply {
            moveTo(cx, cy - w * 0.38f)
            lineTo(cx, cy - w * 0.28f)
            moveTo(cx, cy + w * 0.28f)
            lineTo(cx, cy + w * 0.38f)
            moveTo(cx - w * 0.38f, cy)
            lineTo(cx - w * 0.28f, cy)
            moveTo(cx + w * 0.28f, cy)
            lineTo(cx + w * 0.38f, cy)
        }
        drawPath(teeth, color = tint, style = stroke)
    }
}

@Composable
fun GlyphLock(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val shackle = Path().apply {
            moveTo(w * 0.32f, h * 0.46f)
            lineTo(w * 0.32f, h * 0.32f)
            quadraticBezierTo(w * 0.32f, h * 0.16f, w * 0.50f, h * 0.16f)
            quadraticBezierTo(w * 0.68f, h * 0.16f, w * 0.68f, h * 0.32f)
            lineTo(w * 0.68f, h * 0.46f)
        }
        drawPath(shackle, color = tint, style = stroke)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.22f, h * 0.46f),
            size = Size(w * 0.56f, h * 0.38f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = stroke
        )
    }
}

@Composable
fun GlyphGrid(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val s = w * 0.28f
        val r = CornerRadius(w * 0.06f, w * 0.06f)
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.18f), Size(s, s), r, style = stroke)
        drawRoundRect(tint, Offset(w * 0.54f, h * 0.18f), Size(s, s), r, style = stroke)
        drawRoundRect(tint, Offset(w * 0.18f, h * 0.54f), Size(s, s), r, style = stroke)
        drawRoundRect(tint, Offset(w * 0.54f, h * 0.54f), Size(s, s), r, style = stroke)
    }
}

@Composable
fun GlyphGlobe(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val r = w * 0.35f
        drawCircle(tint, radius = r, center = Offset(cx, cy), style = stroke)
        val meridian = Path().apply {
            moveTo(cx, cy - r)
            quadraticBezierTo(cx + r * 0.68f, cy, cx, cy + r)
            quadraticBezierTo(cx - r * 0.68f, cy, cx, cy - r)
        }
        drawPath(meridian, color = tint, style = stroke)
        drawLine(tint, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
    }
}
