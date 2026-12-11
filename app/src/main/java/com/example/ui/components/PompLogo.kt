package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.PompColors

/**
 * Exclusive Brand Emblem for POMP NET MOHAMMAD featuring the custom-generated
 * holographic purple-blue prism crown logo framed inside a rotating matte neon bezel.
 */
@Composable
fun PompLogo(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    isGlowing: Boolean = true
) {
    val palette = PompColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "pomp_crown_emblem_anim")

    val pulseState = infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_anim"
    )

    val spinAngleState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_ring"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (isGlowing) {
            Box(
                modifier = Modifier
                    .size(size * 1.12f)
                    .graphicsLayer {
                        val p = pulseState.value
                        scaleX = p
                        scaleY = p
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                palette.secondaryAccent.copy(alpha = 0.42f),
                                palette.primaryAccent.copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        Box(
            modifier = Modifier
                .size(size * 1.03f)
                .graphicsLayer { rotationZ = spinAngleState.value }
                .border(
                    width = (size * 0.036f).coerceAtLeast(1.5.dp),
                    brush = Brush.sweepGradient(
                        listOf(
                            palette.secondaryAccent,
                            palette.primaryAccent,
                            Color.Transparent,
                            palette.violetAccent
                        )
                    ),
                    shape = RoundedCornerShape(size * 0.30f)
                )
        )

        Image(
            painter = painterResource(id = R.drawable.img_pomp_app_logo),
            contentDescription = "POMP NET MOHAMMAD & MoeinVenom Emblem",
            modifier = Modifier
                .size(size * 0.90f)
                .clip(RoundedCornerShape(size * 0.27f))
                .border(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(listOf(palette.secondaryAccent, palette.primaryAccent)),
                    shape = RoundedCornerShape(size * 0.27f)
                ),
            contentScale = ContentScale.Crop
        )
    }
}
