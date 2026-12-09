package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PompColors
import kotlin.math.cos
import kotlin.math.sin

// Exclusive Apple-grade Imperial Rose & Champagne Gold (Zero generic green)
private val IosRosePrimary = Color(0xFFFF2A85)
private val IosChampagneGold = Color(0xFFFFD166)
private val IosCosmicViolet = Color(0xFFC026D3)
private val IosTitaniumWhite = Color(0xFFF8FAFC)

/**
 * iPhone-grade Frosted Glass "M" Power Emblem for POMP NET MOHAMMAD.
 * Engineered with Apple-style continuous rounded squircle, multi-layer liquid glass specular refraction,
 * titanium-brushed bezel, and a sculpted fluid luxury "M" insignia with glowing apex jewel.
 */
@Composable
fun PompConnectSymbol(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    isConnected: Boolean = false,
    isConnecting: Boolean = false
) {
    val palette = PompColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "ios_m_power_anim")

    val breathingScaleState = infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isConnecting) 750 else if (isConnected) 1600 else 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ios_m_breath"
    )

    val spinAngleState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isConnecting) 1100 else if (isConnected) 3600 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ios_m_spin"
    )

    val auraGlowState = infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ios_m_glow"
    )

    val springScale = animateFloatAsState(
        targetValue = if (isConnected) 1.05f else if (isConnecting) 0.95f else 1.0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 380f),
        label = "ios_m_press_spring"
    )

    // Dynamic Apple-inspired chromatic palette (Strictly zero green)
    val accentPrimary = when {
        isConnected -> IosRosePrimary
        isConnecting -> palette.cyberGlow
        else -> palette.secondaryAccent
    }
    val accentSecondary = when {
        isConnected -> IosChampagneGold
        isConnecting -> palette.primaryAccent
        else -> palette.violetAccent
    }
    val accentTertiary = when {
        isConnected -> IosCosmicViolet
        isConnecting -> palette.cyberGlow
        else -> palette.primaryGlow
    }

    val glassBorderBrush = remember(accentPrimary, accentSecondary, accentTertiary) {
        Brush.sweepGradient(listOf(accentSecondary, IosTitaniumWhite, accentPrimary, accentTertiary, accentSecondary))
    }
    val orbitRingBrush = remember(accentPrimary, accentSecondary, accentTertiary) {
        Brush.sweepGradient(
            listOf(
                accentPrimary.copy(alpha = 0.88f),
                accentSecondary.copy(alpha = 0.92f),
                Color.Transparent,
                accentTertiary.copy(alpha = 0.72f),
                accentPrimary.copy(alpha = 0.88f)
            )
        )
    }
    val lensBackdropBrush = remember(isConnected, palette) {
        Brush.verticalGradient(
            colors = if (isConnected) {
                listOf(
                    Color(0xFF330A2B),
                    Color(0xFF19041B),
                    Color(0xFF08010D)
                )
            } else {
                listOf(
                    palette.bgCardElevated.copy(alpha = 0.96f),
                    palette.bgDarkSurface.copy(alpha = 0.98f),
                    palette.bgDark
                )
            }
        )
    }
    val specularTopBrush = remember(isConnected) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isConnected) 0.48f else 0.28f),
                Color.Transparent
            )
        )
    }
    val mBrush = remember(accentPrimary, accentSecondary, accentTertiary) {
        Brush.linearGradient(
            colors = listOf(
                accentSecondary,
                Color.White,
                accentPrimary,
                accentTertiary
            )
        )
    }
    val mSpineBrush = remember(accentSecondary) {
        Brush.verticalGradient(listOf(Color.White, accentSecondary))
    }
    val ribbonBrush = remember(accentPrimary, accentSecondary) {
        Brush.horizontalGradient(listOf(accentPrimary, accentSecondary, accentPrimary))
    }

    val squirclePath = remember { Path() }
    val mPath = remember { Path() }
    val mSpinePath = remember { Path() }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)

            val spinAngle = spinAngleState.value
            val auraGlow = auraGlowState.value
            val scale = springScale.value * breathingScaleState.value

            // 1. External Liquid Glass Specular Orbit Ring
            drawArc(
                brush = orbitRingBrush,
                startAngle = spinAngle,
                sweepAngle = 264f,
                useCenter = false,
                topLeft = Offset(w * 0.035f, h * 0.035f),
                size = Size(w * 0.93f, h * 0.93f),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
            )

            // 2. Twin Orbiting Photons on the Lens Rim
            val orbitRadius = w * 0.465f
            for (index in 0..1) {
                val angleOffset = if (index == 0) 0f else 180f
                val rad = Math.toRadians((spinAngle + angleOffset).toDouble())
                val ox = center.x + (orbitRadius * cos(rad)).toFloat()
                val oy = center.y + (orbitRadius * sin(rad)).toFloat()
                val dotColor = if (index == 0) accentSecondary else accentPrimary
                drawCircle(
                    color = dotColor.copy(alpha = 0.45f * auraGlow),
                    radius = 4.2.dp.toPx(),
                    center = Offset(ox, oy)
                )
                drawCircle(
                    color = Color.White,
                    radius = 1.6.dp.toPx(),
                    center = Offset(ox, oy)
                )
            }

            // 3. Apple-style Frosted Liquid Glass Squircle Core Lens
            val lensW = w * 0.77f * scale
            val lensH = h * 0.77f * scale
            val squircleCorner = (w * 0.25f) * scale

            squirclePath.reset()
            squirclePath.addRoundRect(
                RoundRect(
                    left = center.x - lensW / 2f,
                    top = center.y - lensH / 2f,
                    right = center.x + lensW / 2f,
                    bottom = center.y + lensH / 2f,
                    cornerRadius = CornerRadius(squircleCorner, squircleCorner)
                )
            )

            drawPath(path = squirclePath, brush = lensBackdropBrush)

            // Frosted Titanium/Liquid Glass Bezel Stroke
            drawPath(
                path = squirclePath,
                brush = glassBorderBrush,
                style = Stroke(width = 2.0.dp.toPx())
            )

            // Inner Hairline Specular Frame (iOS Liquid Glass Signature Rim)
            drawRoundRect(
                color = Color.White.copy(alpha = if (isConnected) 0.22f else 0.14f),
                topLeft = Offset(center.x - lensW / 2f + 2.dp.toPx(), center.y - lensH / 2f + 2.dp.toPx()),
                size = Size(lensW - 4.dp.toPx(), lensH - 4.dp.toPx()),
                cornerRadius = CornerRadius((squircleCorner - 2.dp.toPx()).coerceAtLeast(4f)),
                style = Stroke(width = 0.9.dp.toPx())
            )

            // Apple Glass Top-Edge Specular Reflection Arc
            val specH = lensH * 0.42f
            drawArc(
                brush = specularTopBrush,
                startAngle = 185f,
                sweepAngle = 170f,
                useCenter = false,
                topLeft = Offset(center.x - lensW / 2f + 2.5.dp.toPx(), center.y - lensH / 2f + 1.5.dp.toPx()),
                size = Size(lensW - 5.dp.toPx(), specH),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )

            // 4. Sculpted Luxury Fluid Apple-Style "M" Insignia
            val strokeWidth = (w * 0.084f).coerceAtLeast(2.4.dp.toPx())
            val leftStemX = center.x - lensW * 0.305f
            val rightStemX = center.x + lensW * 0.305f
            val topVertexY = center.y - lensH * 0.23f
            val bottomFootY = center.y + lensH * 0.25f
            val centerPeakY = center.y + lensH * 0.055f
            val apexX = center.x

            mPath.reset()
            mPath.moveTo(leftStemX, bottomFootY)
            mPath.lineTo(leftStemX, topVertexY + 3.dp.toPx())
            mPath.quadraticTo(leftStemX + 1.dp.toPx(), topVertexY, leftStemX + 5.dp.toPx(), topVertexY + 2.dp.toPx())
            mPath.lineTo(apexX, centerPeakY)
            mPath.lineTo(rightStemX - 5.dp.toPx(), topVertexY + 2.dp.toPx())
            mPath.quadraticTo(rightStemX - 1.dp.toPx(), topVertexY, rightStemX, topVertexY + 3.dp.toPx())
            mPath.lineTo(rightStemX, bottomFootY)

            // Soft Neon Bloom Aura
            drawPath(
                path = mPath,
                color = accentPrimary.copy(alpha = 0.54f * auraGlow),
                style = Stroke(width = strokeWidth * 2.25f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Main Sculpted Prismatic "M"
            drawPath(
                path = mPath,
                brush = mBrush,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Inner Specular Edge inside "M" V-Crest
            mSpinePath.reset()
            mSpinePath.moveTo(leftStemX + 2.dp.toPx(), topVertexY + 3.dp.toPx())
            mSpinePath.lineTo(apexX, centerPeakY)
            mSpinePath.lineTo(rightStemX - 2.dp.toPx(), topVertexY + 3.dp.toPx())
            drawPath(
                path = mSpinePath,
                brush = mSpineBrush,
                style = Stroke(width = strokeWidth * 0.32f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // 5. Crown Jewel Apex Crystal above the Center V-Notch
            val jewelDotRadius = (w * 0.040f).coerceAtLeast(1.8.dp.toPx())
            val jewelCenterY = topVertexY - 4.dp.toPx()

            drawCircle(
                color = accentSecondary.copy(alpha = 0.42f * auraGlow),
                radius = jewelDotRadius * 1.9f,
                center = Offset(apexX, jewelCenterY)
            )
            drawCircle(
                color = Color.White,
                radius = jewelDotRadius,
                center = Offset(apexX, jewelCenterY)
            )
            drawCircle(
                color = accentPrimary,
                radius = jewelDotRadius * 0.52f,
                center = Offset(apexX, jewelCenterY)
            )

            // 6. Lower Liquid Glass Status Reflection Arc inside Squircle
            if (isConnected) {
                drawArc(
                    brush = ribbonBrush,
                    startAngle = 20f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(center.x - lensW * 0.34f, center.y - lensH * 0.34f),
                    size = Size(lensW * 0.68f, lensH * 0.68f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            } else {
                drawArc(
                    color = Color.White.copy(alpha = 0.24f),
                    startAngle = 30f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(center.x - lensW * 0.34f, center.y - lensH * 0.34f),
                    size = Size(lensW * 0.68f, lensH * 0.68f),
                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }
}
