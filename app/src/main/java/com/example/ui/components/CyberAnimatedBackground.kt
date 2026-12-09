package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PompColors
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class CyberParticle(
    val relX: Float,
    val relY: Float,
    val radius: Float,
    val speed: Float,
    val colorType: Int
)

private val StaticCyberParticles = listOf(
    CyberParticle(0.10f, 0.16f, 3.0f, 1.0f, 0),
    CyberParticle(0.86f, 0.13f, 3.5f, 0.8f, 1),
    CyberParticle(0.76f, 0.30f, 2.4f, 1.2f, 2),
    CyberParticle(0.20f, 0.44f, 2.8f, 0.9f, 2),
    CyberParticle(0.90f, 0.60f, 3.2f, 1.1f, 1),
    CyberParticle(0.14f, 0.72f, 2.3f, 1.4f, 0),
    CyberParticle(0.68f, 0.85f, 3.6f, 0.7f, 1),
    CyberParticle(0.35f, 0.90f, 2.6f, 1.0f, 0),
    CyberParticle(0.50f, 0.25f, 2.4f, 1.3f, 1),
    CyberParticle(0.42f, 0.64f, 2.8f, 0.9f, 2),
    CyberParticle(0.62f, 0.50f, 2.2f, 1.15f, 0),
    CyberParticle(0.28f, 0.28f, 2.5f, 0.85f, 1)
)

/**
 * High-60fps silky-smooth frosted cyber mesh & constellation backdrop with cached geometry (zero per-frame allocations).
 */
@Composable
fun CyberAnimatedBackground(
    modifier: Modifier = Modifier,
    alpha: Float = 1.0f
) {
    val palette = PompColors.current
    val activeTheme = com.example.ui.theme.LocalAppColorTheme.current
    val isCombined = activeTheme.isCombined
    val isLight = palette.isLight
    val transition = rememberInfiniteTransition(label = "cyber_mesh_transition")

    val timePhaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(11000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "time_phase"
    )

    val pulseState = transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_phase"
    )

    val waveOffsetState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_offset"
    )

    val particles = StaticCyberParticles
    val colorPrimary = palette.primaryAccent
    val colorSecondary = palette.secondaryAccent
    val colorDeep = palette.deepAccent
    val colorTertiary = palette.cyberGlow
    val colorBase = palette.bgDarkSurface

    val wavePath1 = remember { Path() }
    val wavePath2 = remember { Path() }
    val matteBgBrush = remember(palette, isCombined, isLight, alpha) {
        Brush.verticalGradient(
            colors = if (isCombined) {
                listOf(
                    colorBase.copy(alpha = (0.64f * alpha).coerceIn(0f, 1f)),
                    palette.bgDark.copy(alpha = (0.52f * alpha).coerceIn(0f, 1f)),
                    palette.bgCard.copy(alpha = ((if (isLight) 0.55f else 0.58f) * alpha).coerceIn(0f, 1f)),
                    colorBase.copy(alpha = (0.68f * alpha).coerceIn(0f, 1f))
                )
            } else {
                listOf(
                    colorBase.copy(alpha = (0.66f * alpha).coerceIn(0f, 1f)),
                    palette.bgDark.copy(alpha = (0.56f * alpha).coerceIn(0f, 1f)),
                    colorBase.copy(alpha = (0.66f * alpha).coerceIn(0f, 1f))
                )
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val gridSpacing = 44.dp.toPx()
                val gridAlpha = (if (isLight) 0.055f else 0.05f) * alpha
                val gridColor = colorPrimary.copy(alpha = gridAlpha)
                val gridDotSize = 1.6.dp.toPx()
                val gridPoints = ArrayList<Offset>()
                var gx = gridSpacing * 0.5f
                while (gx < w) {
                    var gy = gridSpacing * 0.5f
                    while (gy < h) {
                        gridPoints.add(Offset(gx, gy))
                        gy += gridSpacing
                    }
                    gx += gridSpacing
                }

                onDrawBehind {
                    val timePhase = timePhaseState.value
                    val pulse = pulseState.value
                    val waveOffset = waveOffsetState.value

                    // 1. Velvet Matte Translucent Gradient
                    drawRect(brush = matteBgBrush)

                    // 1B. Single-batched coordinate grid draw call (zero loop allocations per frame)
                    if (gridPoints.isNotEmpty()) {
                        drawPoints(
                            points = gridPoints,
                            pointMode = PointMode.Points,
                            color = gridColor,
                            strokeWidth = gridDotSize,
                            cap = StrokeCap.Round
                        )
                    }

                    // 2. Lightweight Fantasy Neon Purple Aurora Halo
                    val orb1X = w * (0.82f + 0.13f * sin(timePhase))
                    val orb1Y = h * (0.18f + 0.09f * cos(timePhase))
                    val orb1Radius = (w * 0.72f) * pulse
                    val orb1Alpha = if (isLight) (if (isCombined) 0.10f else 0.07f) else (if (isCombined) 0.16f else 0.12f)

                    drawCircle(
                        color = colorSecondary.copy(alpha = orb1Alpha * alpha),
                        radius = orb1Radius * 0.52f,
                        center = Offset(orb1X, orb1Y)
                    )
                    drawCircle(
                        color = colorDeep.copy(alpha = (orb1Alpha * 0.55f) * alpha),
                        radius = orb1Radius,
                        center = Offset(orb1X, orb1Y)
                    )

                    // 3. Royal Amethyst-Electric Accent Aura Halo (Bottom-Left)
                    val orb2X = w * (0.18f + 0.16f * cos(timePhase * 0.8f))
                    val orb2Y = h * (0.76f + 0.10f * sin(timePhase * 0.8f))
                    val orb2Radius = (w * 0.72f) * (2.15f - pulse * 0.85f)
                    val orb2Alpha = if (isLight) (if (isCombined) 0.09f else 0.06f) else (if (isCombined) 0.14f else 0.10f)

                    drawCircle(
                        color = colorPrimary.copy(alpha = orb2Alpha * alpha),
                        radius = orb2Radius * 0.52f,
                        center = Offset(orb2X, orb2Y)
                    )
                    drawCircle(
                        color = (if (isCombined) colorSecondary else colorDeep).copy(alpha = (orb2Alpha * 0.50f) * alpha),
                        radius = orb2Radius,
                        center = Offset(orb2X, orb2Y)
                    )

                    // 4. Center Cyber Glow Diffusion Halo
                    val orb3X = w * (0.52f + 0.10f * sin(timePhase * 0.55f))
                    val orb3Y = h * (0.46f + 0.06f * cos(timePhase * 0.65f))
                    drawCircle(
                        color = (if (isLight) Color.White else colorTertiary).copy(alpha = 0.07f * alpha),
                        radius = w * 0.50f,
                        center = Offset(orb3X, orb3Y)
                    )

                    // Subtle Animated Concentric Telemetry Rings
                    drawCircle(
                        color = colorPrimary.copy(alpha = (if (isLight) 0.08f else 0.07f) * alpha),
                        radius = w * (0.36f + 0.04f * sin(timePhase)),
                        center = Offset(w * 0.5f, h * 0.34f),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    drawCircle(
                        color = colorSecondary.copy(alpha = (if (isLight) 0.07f else 0.06f) * alpha),
                        radius = w * (0.52f - 0.04f * cos(timePhase)),
                        center = Offset(w * 0.5f, h * 0.34f),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // 5. Dual-Frequency Animated Sine Waves
                    wavePath1.reset()
                    wavePath2.reset()
                    val wave1Y = h * 0.35f
                    val wave2Y = h * 0.70f
                    wavePath1.moveTo(0f, wave1Y)
                    wavePath2.moveTo(0f, wave2Y)

                    val steps = 32
                    for (i in 0..steps) {
                        val px = (w / steps) * i
                        val rad1 = ((px / w) * 360f + waveOffset) * (Math.PI / 180f)
                        val rad2 = ((px / w) * 290f - waveOffset * 0.85f) * (Math.PI / 180f)

                        val py1 = (wave1Y + sin(rad1) * 26f).toFloat()
                        val py2 = (wave2Y + cos(rad2) * 30f).toFloat()

                        wavePath1.lineTo(px, py1)
                        wavePath2.lineTo(px, py2)
                    }

                    drawPath(
                        path = wavePath1,
                        color = colorPrimary.copy(alpha = (if (isLight) 0.18f else 0.14f) * alpha),
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )

                    drawPath(
                        path = wavePath2,
                        color = colorSecondary.copy(alpha = (if (isLight) 0.16f else 0.15f) * alpha),
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // 6. Floating Cyber Nodes & Constellations
                    particles.forEachIndexed { index, p ->
                        val driftX = sin(timePhase * p.speed + index) * 20.dp.toPx()
                        val driftY = cos(timePhase * p.speed + index * 1.5f) * 18.dp.toPx()

                        val px = p.relX * w + driftX
                        val py = p.relY * h + driftY

                        val pColor = when (p.colorType) {
                            0 -> colorPrimary
                            1 -> colorSecondary
                            else -> colorTertiary
                        }

                        drawCircle(
                            color = pColor.copy(alpha = (if (isLight) 0.24f else 0.34f) * alpha),
                            radius = p.radius.dp.toPx() * 2.8f,
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = if (isLight) palette.textPrimary.copy(alpha = 0.50f * alpha) else Color.White.copy(alpha = 0.88f * alpha),
                            radius = p.radius.dp.toPx() * 0.65f,
                            center = Offset(px, py)
                        )

                        val nextIndex = (index + 1) % particles.size
                        val nextP = particles[nextIndex]
                        val npx = nextP.relX * w + sin(timePhase * nextP.speed + nextIndex) * 20.dp.toPx()
                        val npy = nextP.relY * h + cos(timePhase * nextP.speed + nextIndex * 1.5f) * 18.dp.toPx()

                        val dist = hypot(px - npx, py - npy)
                        if (dist < w * 0.36f) {
                            val lineAlpha = ((1f - dist / (w * 0.36f)) * (if (isLight) 0.18f else 0.22f) * alpha).coerceIn(0f, 1f)
                            drawLine(
                                color = colorPrimary.copy(alpha = lineAlpha),
                                start = Offset(px, py),
                                end = Offset(npx, npy),
                                strokeWidth = 1.1.dp.toPx()
                            )
                        }
                    }
                }
            }
    )
}
