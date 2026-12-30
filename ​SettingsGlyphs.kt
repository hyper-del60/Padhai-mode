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
 * Custom Canvas glyphs for Padhai-mode Spatial Settings UI.
 *
 * IMPORTANT: Uses `quadraticBezierTo()` (NOT `quadraticTo()`) for full compatibility
 * with older Jetpack Compose versions used in CI builds.
 */

@Composable
fun GlyphBack(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(w * 0.62f, h * 0.22f)
            lineTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.62f, h * 0.78f)
        }
        drawPath(p, color = tint, style = stroke)
    }
}

@Composable
fun GlyphClose(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.width * 0.12f
        val pad = size.width * 0.24f
        drawLine(tint, Offset(pad, pad), Offset(size.width - pad, size.height - pad), s, StrokeCap.Round)
        drawLine(tint, Offset(size.width - pad, pad), Offset(pad, size.height - pad), s, StrokeCap.Round)
    }
}

@Composable
fun GlyphFocus(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(tint, radius = w * 0.30f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.5f, h * 0.5f))
    }
}

@Composable
fun GlyphShield(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val shield = Path().apply {
            moveTo(w * 0.50f, h * 0.12f)
            lineTo(w * 0.82f, h * 0.24f)
            quadraticBezierTo(w * 0.82f, h * 0.62f, w * 0.50f, h * 0.88f)
            quadraticBezierTo(w * 0.18f, h * 0.62f, w * 0.18f, h * 0.24f)
            close()
        }
        drawPath(shield, color = tint, style = stroke)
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
        val r = w * 0.34f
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

@Composable
fun GlyphBell(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.09f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val bell = Path().apply {
            moveTo(w * 0.26f, h * 0.68f)
            lineTo(w * 0.26f, h * 0.44f)
            quadraticBezierTo(w * 0.26f, h * 0.18f, w * 0.50f, h * 0.18f)
            quadraticBezierTo(w * 0.74f, h * 0.18f, w * 0.74f, h * 0.44f)
            lineTo(w * 0.74f, h * 0.68f)
        }
        drawPath(bell, color = tint, style = stroke)
        drawLine(
            color = tint,
            start = Offset(w * 0.18f, h * 0.68f),
            end = Offset(w * 0.82f, h * 0.68f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        val clapper = Path().apply {
            moveTo(w * 0.41f, h * 0.76f)
            quadraticBezierTo(w * 0.50f, h * 0.88f, w * 0.59f, h * 0.76f)
        }
        drawPath(clapper, color = tint, style = stroke)
    }
}

@Composable
fun GlyphClock(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.30f), w * 0.09f, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.66f, h * 0.58f), w * 0.09f, StrokeCap.Round)
    }
}

@Composable
fun GlyphBattery(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.14f, h * 0.30f),
            size = Size(w * 0.64f, h * 0.40f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = stroke
        )
        drawLine(tint, Offset(w * 0.84f, h * 0.42f), Offset(w * 0.84f, h * 0.58f), w * 0.08f, StrokeCap.Round)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.24f, h * 0.40f),
            size = Size(w * 0.36f, h * 0.20f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
    }
}

@Composable
fun GlyphCheck(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(w * 0.22f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.72f)
            lineTo(w * 0.78f, h * 0.30f)
        }
        drawPath(p, color = tint, style = stroke)
    }
}
