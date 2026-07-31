package com.scholar.learning.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.scholar.learning.ui.theme.ScholarThemeTokens

/**
 * Scholar mascot — the golden pigeon (§7).
 * Pure Canvas drawing, no external assets. Original silhouette: round body,
 * small head, warm golden feathers, violet scholar badge, orange beak.
 *
 * States: IDLE (breathing + blinking), CELEBRATE (bounce + sparkles),
 * THINKING (question mark + head tilt), WAVE (wing wave), SLEEP.
 * Reduced motion collapses animations to static frames.
 */

enum class PigeonState { IDLE, CELEBRATE, THINKING, WAVE, SLEEP }

// Golden pigeon palette — soft, warm, kawaii
private val FeatherMain = Color(0xFFF7CE5B)
private val FeatherLight = Color(0xFFFFEBA6)
private val FeatherShade = Color(0xFFE0AE43)
private val WingShade = Color(0xFFD3A03A)
private val BeakOrange = Color(0xFFF58F3B)
private val EyeDark = Color(0xFF2B2333)
private val EyeWhite = Color(0xFFFFFFFF)
private val BadgeViolet = Color(0xFF7C5CF6)
private val SparkleGold = Color(0xFFFFD966)
private val FootOrange = Color(0xFFE08A3C)
private val BlushPink = Color(0xFFFFA3B8)
private val BellyCream = Color(0xFFFFF3D6)

@Composable
fun PigeonMascot(
    state: PigeonState = PigeonState.IDLE,
    modifier: Modifier = Modifier,
    sizeDp: Int = 120,
    reducedMotion: Boolean? = null
) {
    // Default comes from the theme's reduced-motion local so every call site
    // honors the setting without threading a parameter through every screen.
    val effectiveReducedMotion = reducedMotion ?: ScholarThemeTokens.reducedMotion
    val transition = rememberInfiniteTransition(label = "pigeon")

    // Idle breathing: 1.00 → 1.035 → 1.00, ~2.8s cycle.
    // Reduced motion: NO perpetual animation at all — static frame.
    val breathe by if (effectiveReducedMotion) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(1f) }
    } else {
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.035f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe"
        )
    }

    // Blink: mostly 1.0 (open), dips to 0.1 (closed) every ~3.6s
    val blink by if (effectiveReducedMotion) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(1f) }
    } else {
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "blinkPhase"
        )
    }
    val eyeOpen = if (effectiveReducedMotion) 1f
    else if (blink > 0.92f) 1f
    else if (blink > 0.88f) 0.1f
    else 1f

    // Thinking bob: gentle vertical drift
    val bob by if (effectiveReducedMotion) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0.5f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bob"
        )
    }

    val celebrateScale by animateFloatAsState(
        targetValue = if (state == PigeonState.CELEBRATE) 1.08f else 1f,
        animationSpec = tween(220), label = "celebrateScale"
    )

    val wave by if (effectiveReducedMotion) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0f) }
    } else {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(500, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wave"
        )
    }

    Canvas(modifier = modifier.size(sizeDp.dp)) {
        drawPigeon(
            w = size.width,
            h = size.height,
            state = state,
            breathe = breathe,
            bob = bob,
            wave = wave,
            eyeOpen = eyeOpen,
            celebrateScale = celebrateScale,
            reducedMotion = effectiveReducedMotion
        )
    }
}

/**
 * The complete pigeon drawing, exposed for rendering tests via CanvasDrawScope
 * (Robolectric window capture cannot complete frame draws headlessly).
 */
internal fun DrawScope.drawPigeon(
    w: Float,
    h: Float,
    state: PigeonState,
    breathe: Float,
    bob: Float,
    wave: Float,
    eyeOpen: Float,
    celebrateScale: Float = 1f,
    reducedMotion: Boolean = false
) {
    val bodyScale = if (state == PigeonState.SLEEP) 1f else breathe
    val yBob = when (state) {
        PigeonState.THINKING -> (bob - 0.5f) * w * 0.04f
        PigeonState.CELEBRATE -> -((bob - 0.5f).let { kotlin.math.abs(it) }) * w * 0.10f
        else -> 0f
    }

    translate(left = w * 0.5f, top = h * 0.55f + yBob) {
        scale(scale = bodyScale * celebrateScale, pivot = Offset(w * 0.0f, h * 0.15f)) {
            // Tail feathers (behind body)
            tail(w, h)
            // Body
            body(w, h)
            // Wing (waves in WAVE state)
            wing(w, h, wave = if (state == PigeonState.WAVE) wave else 0f)
            // Head (slightly tilts when thinking)
            rotate(
                degrees = when (state) {
                    PigeonState.THINKING -> -6f
                    PigeonState.SLEEP -> 14f
                    else -> 0f
                },
                pivot = Offset(w * 0.04f, -h * 0.18f)
            ) {
                head(w, h)
                // Eyes
                eyes(w, h, open = eyeOpen, state = state)
                // Rosy cheeks
                blush(w, h)
                // Beak
                beak(w, h, open = if (state == PigeonState.CELEBRATE) 0.6f else 0f)
            }
            // Scholar badge
            badge(w, h)
            // Feet
            feet(w, h)
        }
    }

    // Sparkles when celebrating / question mark when thinking
    if (state == PigeonState.CELEBRATE && !reducedMotion) {
        sparkle(w * 0.72f, -h * 0.18f, r = w * 0.045f, alpha = 0.9f)
        sparkle(w * 0.86f, -h * 0.05f, r = w * 0.03f, alpha = 0.7f)
    }
    if (state == PigeonState.THINKING) {
        questionMark(w * 0.82f, -h * 0.30f, w)
    }
    // Sleep "z"
    if (state == PigeonState.SLEEP) {
        drawZZ(w * 0.78f, -h * 0.22f, w, alpha = 0.85f)
    }
}

// ─── Body parts (all coordinates relative to center at (0,0), size w×h) ─────

private fun DrawScope.tail(w: Float, h: Float) {
    val p = Path().apply {
        moveTo(-w * 0.22f, h * 0.06f)
        cubicTo(-w * 0.42f, h * 0.02f, -w * 0.50f, -h * 0.06f, -w * 0.56f, -h * 0.12f)
        cubicTo(-w * 0.50f, -h * 0.02f, -w * 0.46f, h * 0.10f, -w * 0.34f, h * 0.16f)
        cubicTo(-w * 0.28f, h * 0.18f, -w * 0.24f, h * 0.14f, -w * 0.22f, h * 0.06f)
    }
    drawPath(p, color = WingShade)
}

private fun DrawScope.body(w: Float, h: Float) {
    // Plump rounded body
    drawOval(
        color = FeatherMain,
        topLeft = Offset(-w * 0.34f, -h * 0.08f),
        size = Size(w * 0.68f, h * 0.46f)
    )
    // Cream belly patch (kawaii)
    drawOval(
        color = BellyCream.copy(alpha = 0.9f),
        topLeft = Offset(-w * 0.24f, h * 0.00f),
        size = Size(w * 0.46f, h * 0.24f)
    )
    // Chest highlight
    drawOval(
        color = FeatherLight.copy(alpha = 0.85f),
        topLeft = Offset(-w * 0.16f, -h * 0.04f),
        size = Size(w * 0.26f, h * 0.16f)
    )
}

private fun DrawScope.wing(w: Float, h: Float, wave: Float) {
    val lift = wave * w * 0.07f
    val p = Path().apply {
        moveTo(-w * 0.24f, -h * 0.02f)
        cubicTo(-w * 0.12f, -h * 0.10f - lift, w * 0.06f, -h * 0.08f - lift, w * 0.14f, -h * 0.02f)
        cubicTo(w * 0.08f, h * 0.06f, -w * 0.10f, h * 0.08f, -w * 0.24f, -h * 0.02f)
    }
    drawPath(p, color = WingShade)
    // Wing feather lines
    drawLine(
        color = FeatherShade,
        start = Offset(-w * 0.12f, -h * 0.01f),
        end = Offset(w * 0.02f, h * 0.03f),
        strokeWidth = w * 0.014f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = FeatherShade,
        start = Offset(-w * 0.05f, -h * 0.05f),
        end = Offset(w * 0.08f, -h * 0.01f),
        strokeWidth = w * 0.014f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.head(w: Float, h: Float) {
    // BIG round head (kawaii proportions — head ≈ body width)
    drawCircle(
        color = FeatherMain,
        radius = w * 0.235f,
        center = Offset(w * 0.05f, -h * 0.24f)
    )
    // Head top highlight
    drawCircle(
        color = FeatherLight.copy(alpha = 0.8f),
        radius = w * 0.13f,
        center = Offset(w * 0.01f, -h * 0.31f)
    )
}

private fun DrawScope.eyes(w: Float, h: Float, open: Float, state: PigeonState) {
    val eyeL = Offset(-w * 0.03f, -h * 0.235f)
    val eyeR = Offset(w * 0.11f, -h * 0.235f)
    listOf(eyeL, eyeR).forEach { c ->
        if (open > 0.5f) {
            // BIG kawaii eye: white + large pupil + double sparkle
            drawCircle(EyeWhite, radius = w * 0.068f, center = c)
            drawCircle(EyeDark, radius = w * 0.040f, center = c + Offset(w * 0.005f, h * 0.004f))
            drawCircle(Color.White, radius = w * 0.014f, center = c + Offset(-w * 0.012f, -h * 0.012f))
            drawCircle(Color.White, radius = w * 0.007f, center = c + Offset(w * 0.014f, h * 0.012f))
        } else {
            // Closed: gentle happy arc
            drawLine(
                color = EyeDark,
                start = c + Offset(-w * 0.034f, 0f),
                end = c + Offset(w * 0.034f, h * 0.004f),
                strokeWidth = w * 0.016f,
                cap = StrokeCap.Round
            )
        }
    }
    // Sleep: eyes closed regardless
    if (state == PigeonState.SLEEP) {
        listOf(eyeL, eyeR).forEach { c ->
            drawLine(
                color = EyeDark,
                start = c + Offset(-w * 0.034f, 0f),
                end = c + Offset(w * 0.034f, h * 0.004f),
                strokeWidth = w * 0.016f,
                cap = StrokeCap.Round
            )
        }
    }
}

/** Rosy cheeks — the kawaii signature. */
private fun DrawScope.blush(w: Float, h: Float) {
    drawCircle(
        color = BlushPink.copy(alpha = 0.5f),
        radius = w * 0.032f,
        center = Offset(-w * 0.115f, -h * 0.195f)
    )
    drawCircle(
        color = BlushPink.copy(alpha = 0.5f),
        radius = w * 0.032f,
        center = Offset(w * 0.195f, -h * 0.195f)
    )
}

private fun DrawScope.beak(w: Float, h: Float, open: Float) {
    // Tiny rounded beak, centered low on the face
    val beakPath = Path().apply {
        moveTo(w * 0.10f, -h * 0.185f)
        cubicTo(w * 0.155f, -h * 0.19f + open * h * 0.012f, w * 0.175f, -h * 0.17f + open * h * 0.012f, w * 0.10f, -h * 0.15f + open * h * 0.012f)
        close()
    }
    drawPath(beakPath, color = BeakOrange)
    // Beak nostril line
    drawLine(
        color = FeatherShade,
        start = Offset(w * 0.115f, -h * 0.178f),
        end = Offset(w * 0.15f, -h * 0.174f),
        strokeWidth = w * 0.010f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.badge(w: Float, h: Float) {
    // Small violet scholar badge on the chest
    val c = Offset(-w * 0.10f, h * 0.08f)
    drawCircle(BadgeViolet, radius = w * 0.055f, center = c)
    drawCircle(Color.White.copy(alpha = 0.25f), radius = w * 0.02f, center = c + Offset(-w * 0.015f, -h * 0.012f))
    // Tiny star on badge
    val star = Path().apply {
        val rOut = w * 0.030f
        val rIn = w * 0.014f
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) rOut else rIn
            val a = Math.toRadians((i * 36.0 - 90.0)).toFloat()
            val x = c.x + kotlin.math.cos(a) * r
            val y = c.y + kotlin.math.sin(a) * r
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(star, color = Color(0xFFFFE9A8))
}

private fun DrawScope.feet(w: Float, h: Float) {
    listOf(-w * 0.10f, w * 0.06f).forEach { x ->
        val footY = h * 0.365f
        drawLine(
            color = FootOrange,
            start = Offset(x, h * 0.28f),
            end = Offset(x, footY),
            strokeWidth = w * 0.022f,
            cap = StrokeCap.Round
        )
        // Three toes
        drawLine(
            color = FootOrange,
            start = Offset(x, footY),
            end = Offset(x - w * 0.035f, footY + h * 0.025f),
            strokeWidth = w * 0.016f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = FootOrange,
            start = Offset(x, footY),
            end = Offset(x + w * 0.035f, footY + h * 0.025f),
            strokeWidth = w * 0.016f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = FootOrange,
            start = Offset(x, footY),
            end = Offset(x, footY + h * 0.028f),
            strokeWidth = w * 0.016f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.sparkle(x: Float, y: Float, r: Float, alpha: Float) {
    val p = Path().apply {
        for (i in 0 until 8) {
            val a = Math.toRadians((i * 45.0)).toFloat()
            val rr = if (i % 2 == 0) r else r * 0.38f
            val px = x + kotlin.math.cos(a) * rr
            val py = y + kotlin.math.sin(a) * rr
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }
    drawPath(p, color = SparkleGold.copy(alpha = alpha))
}

private fun DrawScope.questionMark(x: Float, y: Float, w: Float) {
    drawArc(
        color = BadgeViolet,
        startAngle = 0f,
        sweepAngle = 300f,
        useCenter = false,
        topLeft = Offset(x - w * 0.035f, y - w * 0.05f),
        size = Size(w * 0.07f, w * 0.07f),
        style = Stroke(width = w * 0.012f, cap = StrokeCap.Round)
    )
    drawLine(
        color = BadgeViolet,
        start = Offset(x, y + w * 0.005f),
        end = Offset(x, y + w * 0.035f),
        strokeWidth = w * 0.012f,
        cap = StrokeCap.Round
    )
    drawCircle(BadgeViolet, radius = w * 0.008f, center = Offset(x, y + w * 0.05f))
}

private fun DrawScope.drawZZ(x: Float, y: Float, w: Float, alpha: Float) {
    val zColor = BadgeViolet.copy(alpha = alpha)
    listOf(0f to 1f, 0.35f to 0.8f, 0.7f to 0.6f).forEach { (off, a) ->
        val zx = x + w * 0.07f * off
        val zy = y - w * 0.06f * off
        val s = w * (0.028f + 0.014f * off)
        val path = Path().apply {
            moveTo(zx - s / 2, zy - s / 2)
            lineTo(zx + s / 2, zy - s / 2)
            lineTo(zx - s / 2, zy + s / 2)
            lineTo(zx + s / 2, zy + s / 2)
        }
        drawPath(path, color = zColor.copy(alpha = alpha * a))
    }
}
