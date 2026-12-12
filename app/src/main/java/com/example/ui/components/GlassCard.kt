package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PompColors

/**
 * Heavy Deep-Matte Obsidian Panel with Restrained Dual-Neon Bevel Refraction:
 * High matte density (less washed-out transparency), crisp purple-to-electric-blue structural edges,
 * micro-matte surface texture, and architectural specular finish.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    borderColor: Color? = null,
    borderWidth: Dp = 1.4.dp,
    frostAlpha: Float = 0.97f,
    animatedShimmer: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = PompColors.current
    val isLight = palette.isLight
    val resolvedBorder = borderColor ?: palette.secondaryAccent

    val shimmerOffsetState = if (animatedShimmer) {
        val inf = rememberInfiniteTransition(label = "glass_shimmer")
        inf.animateFloat(
            initialValue = -0.45f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "glass_shimmer_offset"
        )
    } else {
        null
    }

    // Classic heavy matte cosmic dark glass when frostAlpha >= 0.85f; crisp obsidian crystal tint only when caller explicitly requests < 0.85f
    val containerColor = remember(palette, isLight, frostAlpha) {
        if (isLight) {
            palette.glassSurfaceTint.copy(alpha = frostAlpha.coerceIn(0.84f, 0.99f))
        } else if (frostAlpha >= 0.85f) {
            palette.bgCard.copy(alpha = frostAlpha.coerceIn(0.92f, 0.98f))
        } else {
            palette.bgDark.copy(alpha = frostAlpha.coerceIn(0.18f, 0.82f))
        }
    }

    val borderBrush = remember(palette, isLight, resolvedBorder) {
        if (isLight) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White,
                    resolvedBorder.copy(alpha = 0.72f),
                    palette.primaryAccent.copy(alpha = 0.55f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    resolvedBorder.copy(alpha = 0.88f),
                    palette.violetAccent.copy(alpha = 0.68f),
                    palette.primaryAccent.copy(alpha = 0.74f)
                )
            )
        }
    }

    val matteSurfaceBrush = remember(palette, isLight, frostAlpha) {
        if (isLight) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.96f),
                    palette.glassFrostOverlay.copy(alpha = (0.34f * frostAlpha).coerceIn(0.16f, 0.55f)),
                    palette.bgCardElevated.copy(alpha = 0.84f)
                )
            )
        } else if (frostAlpha >= 0.85f) {
            Brush.verticalGradient(
                colors = listOf(
                    palette.bgCardElevated.copy(alpha = 0.90f),
                    palette.bgCard.copy(alpha = frostAlpha.coerceIn(0.94f, 0.98f)),
                    palette.bgDark.copy(alpha = 0.98f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    palette.bgCard.copy(alpha = (frostAlpha * 0.85f).coerceIn(0.16f, 0.65f)),
                    palette.bgDark.copy(alpha = (frostAlpha * 0.95f).coerceIn(0.22f, 0.78f))
                )
            )
        }
    }

    val topBevelBrush = remember(palette, isLight) {
        Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                palette.violetAccent.copy(alpha = if (isLight) 0.42f else 0.52f),
                palette.primaryAccent.copy(alpha = if (isLight) 0.40f else 0.44f),
                Color.Transparent
            )
        )
    }

    Surface(
        modifier = modifier.clip(shape),
        shape = shape,
        color = containerColor,
        tonalElevation = if (isLight) 2.dp else 0.dp,
        shadowElevation = if (isLight) 3.dp else 2.dp,
        border = BorderStroke(width = borderWidth, brush = borderBrush)
    ) {
        Box(
            modifier = Modifier
                .background(brush = matteSurfaceBrush)
                .drawBehind {
                    // Crisp neon amethyst-to-cyan top bevel highlight
                    drawLine(
                        brush = topBevelBrush,
                        start = Offset(0f, 1.dp.toPx()),
                        end = Offset(size.width, 1.dp.toPx()),
                        strokeWidth = 1.2.dp.toPx()
                    )

                    // Precision machined corner brackets (subtle senior-engineered instrument detailing)
                    val tick = 7.dp.toPx()
                    val pad = 4.5.dp.toPx()
                    val bracketColor = (if (isLight) resolvedBorder else palette.cyberGlow).copy(alpha = if (isLight) 0.35f else 0.44f)
                    val strokeW = 1.05.dp.toPx()
                    // Top-Left
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad + tick, pad), strokeWidth = strokeW)
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + tick), strokeWidth = strokeW)
                    // Top-Right
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad - tick, pad), strokeWidth = strokeW)
                    drawLine(bracketColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + tick), strokeWidth = strokeW)
                    // Bottom-Left
                    drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad + tick, size.height - pad), strokeWidth = strokeW)
                    drawLine(bracketColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - tick), strokeWidth = strokeW)
                    // Bottom-Right
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - tick, size.height - pad), strokeWidth = strokeW)
                    drawLine(bracketColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - tick), strokeWidth = strokeW)

                    val shimmerOffset = shimmerOffsetState?.value ?: -1f
                    if (animatedShimmer && shimmerOffset > -0.6f) {
                        val cx = size.width * shimmerOffset
                        val bw = size.width * 0.22f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (isLight) 0.22f else 0.05f),
                                    resolvedBorder.copy(alpha = 0.07f),
                                    Color.Transparent
                                ),
                                start = Offset(cx - bw, 0f),
                                end = Offset(cx + bw, size.height)
                            )
                        )
                    }
                }
        ) {
            content()
        }
    }
}
