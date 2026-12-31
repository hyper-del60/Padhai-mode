package com.padhai.mode

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spatial UI: hawa me tairta panel, rangeen parchhai se gehraai. */
fun Modifier.lift(shape: Shape, height: Dp): Modifier =
    shadow(height, shape, clip = false, ambientColor = tc(0xFF6D3BF0), spotColor = tc(0xFF6D3BF0))

/** Ungli rakhte hi panel us taraf halka jhukta hai. Touch ko rokta nahi; drag/scroll shuru hote hi seedha. */
fun Modifier.tilt(): Modifier = composed {
    var x by remember { mutableStateOf(0f) }
    var y by remember { mutableStateOf(0f) }
    val ax by animateFloatAsState(x, spring())
    val ay by animateFloatAsState(y, spring())
    val press by animateFloatAsState(if (x != 0f || y != 0f) 0.985f else 1f, spring())
    graphicsLayer {
        rotationY = ax * 3f
        rotationX = -ay * 3f
        scaleX = press
        scaleY = press
        cameraDistance = 12f * density
    }.pointerInput(Unit) {
        awaitPointerEventScope {
            var start: Offset? = null
            while (true) {
                val p = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.pressed }
                if (p == null) start = null else if (start == null) start = p.position
                val held = p != null && (p.position - (start ?: p.position)).getDistance() < viewConfiguration.touchSlop
                x = if (p != null && held) (p.position.x / size.width * 2f - 1f).coerceIn(-1f, 1f) else 0f
                y = if (p != null && held) (p.position.y / size.height * 2f - 1f).coerceIn(-1f, 1f) else 0f
            }
        }
    }
}

/** Kaanch jaisa panel: jhukav, parchhai, upar se roshni aur chamakta kinara. */
fun Modifier.spatial(radius: Dp, height: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return tilt().lift(shape, height).clip(shape)
        .background(Brush.linearGradient(listOf(tc(0xE62A2250), tc(0xD9120E24))), shape)
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), tc(0x1F8B5CF6), tc(0x668B5CF6))), shape)
}

/** Peeche roshni ke gole, taaki panel aage tairte dikhein. Static hai, battery nahi khata. */
@Composable
fun SpatialGlow() {
    Canvas(Modifier.fillMaxSize()) {
        fun orb(c: Color, x: Float, y: Float, r: Float) =
            drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), Offset(x, y), r), r, Offset(x, y))
        orb(tc(0x558B5CF6), size.width * 0.1f, size.height * 0.18f, size.width * 0.7f)
        orb(Color(0x3322D3EE), size.width * 0.95f, size.height * 0.55f, size.width * 0.6f)
        orb(tc(0x446D3BF0), size.width * 0.3f, size.height * 0.95f, size.width * 0.8f)
    }
}
