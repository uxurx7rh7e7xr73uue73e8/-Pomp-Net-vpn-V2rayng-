package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.AppSecurityManager
import com.example.core.CleanIpScanResult
import com.example.core.ConfigParser
import com.example.core.ExclusiveSubscriptions
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.ServiceProbeResult
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.data.model.VpnStatus
import com.example.qr.QrCodeGenerator
import com.example.ui.TacticalPreset
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crowned Crystal Power Toggle Orb inspired by user's Image 2:
 * Twin crystal side pylons, crowned PM zenith badge, counter-rotating royal-purple & electric-blue
 * energy rings, bold matte obsidian core, and integrated ON/OFF pill + live timer.
 */
@Composable
fun CrownedCrystalPowerOrb(
    isConnected: Boolean,
    isConnecting: Boolean,
    tapLabel: String,
    durationText: String?,
    pingMs: Long,
    isEn: Boolean,
    buttonScale: Float = 1.0f,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeButtonScale = buttonScale.coerceIn(0.80f, 1.24f)
    val palette = PompColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScaleState = animateFloatAsState(
        targetValue = (if (isPressed) 0.92f else 1f) * safeButtonScale,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 420f),
        label = "orb_press"
    )

    // Exclusive non-green signature colors when connected: Royal Imperial Rose (#FF2E93) + Molten Gold (#FFC857)
    val connectedRose = Color(0xFFFF2E93)
    val connectedGold = Color(0xFFFFC857)
    val connectedOrchid = Color(0xFFD946EF)

    val reactorStateAccent by animateColorAsState(
        targetValue = when {
            isConnected -> connectedRose
            isConnecting -> palette.cyberGlow
            else -> palette.violetAccent
        },
        animationSpec = tween(420),
        label = "orb_state_accent"
    )
    val reactorSecondaryColor by animateColorAsState(
        targetValue = when {
            isConnected -> connectedGold
            isConnecting -> palette.primaryAccent
            else -> palette.primaryAccent
        },
        animationSpec = tween(420),
        label = "orb_state_secondary"
    )

    val inf = rememberInfiniteTransition(label = "crystal_orb_inf")
    val pulseScaleState = inf.animateFloat(
        initialValue = 1f,
        targetValue = if (isConnecting) 1.16f else if (isConnected) 1.08f else 1.03f,
        animationSpec = infiniteRepeatable(tween(1280, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orb_pulse"
    )
    val radarWaveState = inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (isConnecting) 1250 else 2200, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "orb_radar_wave"
    )
    val spinAngleState = inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(if (isConnecting) 1700 else if (isConnected) 4200 else 9200, easing = LinearEasing),
            RepeatMode.Restart
        ),
        label = "orb_spin"
    )
    val counterSpinState = inf.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(if (isConnecting) 2500 else 7400, easing = LinearEasing), RepeatMode.Restart),
        label = "orb_counter"
    )

    val outerRimSweep = remember(isConnected, palette, connectedRose, connectedGold, connectedOrchid) {
        Brush.sweepGradient(
            if (isConnected) listOf(connectedRose, connectedGold, connectedOrchid, Color.White.copy(alpha = 0.7f), connectedRose)
            else listOf(palette.secondaryAccent, Color.White.copy(alpha = 0.65f), palette.primaryAccent, palette.violetAccent, palette.secondaryAccent)
        )
    }
    val sphereCoreFill = remember(isConnected, palette) {
        Brush.radialGradient(
            if (isConnected) {
                if (palette.isLight) listOf(Color(0xFFFFE4F2), Color(0xFFFBCFE8))
                else listOf(Color(0xFF360B2B), Color(0xFF16041D), Color(0xFF06020C))
            } else {
                listOf(palette.bgCardElevated, palette.bgDarkSurface, palette.bgDark)
            }
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height((228f * safeButtonScale).coerceIn(194f, 276f).dp)
                .graphicsLayer {
                    val s = pressScaleState.value
                    scaleX = s
                    scaleY = s
                }
        ) {
            // Left & Right Glowing Crystal Pylons flanking the Quantum Reactor Switch
            val crystalPath = remember { Path() }
            val crystalFillBrush = remember(reactorStateAccent, reactorSecondaryColor) {
                Brush.verticalGradient(listOf(reactorStateAccent.copy(alpha = 0.88f), reactorSecondaryColor.copy(alpha = 0.40f)))
            }
            val crystalStrokeBrush = remember(reactorSecondaryColor) {
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.78f), reactorSecondaryColor))
            }
            val chainLineBrush = remember(reactorStateAccent, palette) {
                Brush.horizontalGradient(listOf(reactorStateAccent.copy(alpha = 0.78f), palette.primaryAccent.copy(alpha = 0.85f)))
            }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val cx = size.width / 2f
                val pylonOffset = 108.dp.toPx()

                // Expanding Sonar Pulse Wave when connecting / connected
                if (isConnected || isConnecting) {
                    val waveT = radarWaveState.value
                    val baseR = 78.dp.toPx()
                    val expandR = baseR + waveT * 42.dp.toPx()
                    val alpha = (1f - waveT).coerceIn(0f, 1f) * 0.45f
                    drawCircle(
                        color = reactorStateAccent.copy(alpha = alpha),
                        radius = expandR,
                        center = Offset(cx, cy),
                        style = Stroke(width = (2.4f - waveT * 1.4f).dp.toPx())
                    )
                }

                listOf(-1f, 1f).forEach { dir ->
                    val px = cx + dir * pylonOffset
                    crystalPath.reset()
                    crystalPath.moveTo(px, cy - 26.dp.toPx())
                    crystalPath.lineTo(px + dir * 13.dp.toPx(), cy - 4.dp.toPx())
                    crystalPath.lineTo(px + dir * 8.dp.toPx(), cy + 22.dp.toPx())
                    crystalPath.lineTo(px - dir * 5.dp.toPx(), cy + 16.dp.toPx())
                    crystalPath.close()
                    drawPath(path = crystalPath, brush = crystalFillBrush)
                    drawPath(
                        path = crystalPath,
                        brush = crystalStrokeBrush,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    // Energy conduit chains linking pylons into reactor core
                    val startX = px - dir * 6.dp.toPx()
                    val endX = cx + dir * 82.dp.toPx()
                    drawLine(
                        brush = chainLineBrush,
                        start = Offset(startX, cy),
                        end = Offset(endX, cy),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    for (step in 0..4) {
                        val t = step / 4f
                        val lx = startX + (endX - startX) * t
                        val ly = cy - (1f - t) * 8.dp.toPx()
                        drawOval(
                            color = reactorStateAccent.copy(alpha = 0.78f),
                            topLeft = Offset(lx - 4.dp.toPx(), ly - 2.5.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(8.dp.toPx(), 5.dp.toPx()),
                            style = Stroke(width = 1.3.dp.toPx())
                        )
                    }
                }
            }

            // Ambient Eclipse Glow
            Box(
                modifier = Modifier
                    .size(208.dp)
                    .graphicsLayer {
                        val p = pulseScaleState.value
                        scaleX = p
                        scaleY = p
                    }
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                reactorStateAccent.copy(alpha = 0.44f),
                                palette.deepAccent.copy(alpha = 0.24f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // 60-Tick Precision Telemetry Compass Bezel
            Canvas(modifier = Modifier.size(204.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerR = size.minDimension / 2f
                val activeSpin = spinAngleState.value
                for (tick in 0 until 60) {
                    val deg = tick * 6f
                    val rad = Math.toRadians(deg.toDouble())
                    val isMajor = tick % 5 == 0
                    val innerR = outerR - (if (isMajor) 7.dp.toPx() else 3.5.dp.toPx())
                    val delta = ((deg - activeSpin + 360f) % 360f)
                    val isLit = (isConnected || isConnecting) && delta < 110f
                    val tickColor = when {
                        isLit -> reactorStateAccent.copy(alpha = 0.95f)
                        isMajor -> reactorSecondaryColor.copy(alpha = 0.65f)
                        else -> palette.textMuted.copy(alpha = 0.22f)
                    }
                    drawLine(
                        color = tickColor,
                        start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                        end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                        strokeWidth = if (isMajor) 1.6.dp.toPx() else 0.9.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Dual Crescent Neon Ring
            val arcBrush1 = remember(reactorStateAccent, reactorSecondaryColor) {
                Brush.sweepGradient(listOf(reactorStateAccent, reactorSecondaryColor, Color.Transparent, reactorStateAccent))
            }
            val arcBrush2 = remember(reactorSecondaryColor, reactorStateAccent) {
                Brush.sweepGradient(listOf(reactorSecondaryColor, reactorStateAccent, Color.Transparent, reactorSecondaryColor))
            }
            Canvas(
                modifier = Modifier
                    .size(182.dp)
                    .graphicsLayer { rotationZ = spinAngleState.value }
            ) {
                drawArc(
                    brush = arcBrush1,
                    startAngle = 0f,
                    sweepAngle = 155f,
                    useCenter = false,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = arcBrush2,
                    startAngle = 180f,
                    sweepAngle = 155f,
                    useCenter = false,
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(Color.White, radius = 3.dp.toPx(), center = Offset(c.x + r, c.y))
                drawCircle(reactorSecondaryColor, radius = 3.dp.toPx(), center = Offset(c.x - r, c.y))
            }

            // Dotted Outer Arc
            Canvas(
                modifier = Modifier
                    .size(196.dp)
                    .graphicsLayer { rotationZ = counterSpinState.value }
            ) {
                val ringAccent = if (isConnected) palette.cyberGlow else palette.primaryGlow
                val rDot = size.minDimension / 2f
                val cDot = Offset(size.width / 2f, size.height / 2f)
                for (i in 0 until 24) {
                    val angle = Math.toRadians(i * 15.0)
                    val dx = cDot.x + (rDot * cos(angle)).toFloat()
                    val dy = cDot.y + (rDot * sin(angle)).toFloat()
                    val major = i % 3 == 0
                    drawCircle(
                        color = if (major) reactorStateAccent.copy(alpha = 0.85f) else ringAccent.copy(alpha = 0.30f),
                        radius = if (major) 2.1.dp.toPx() else 1.0.dp.toPx(),
                        center = Offset(dx, dy)
                    )
                }
            }

            // Royal Faceted Crystal Crown perched atop the Power Sphere
            val crownPath = remember { Path() }
            val crownBrush = remember(reactorStateAccent, reactorSecondaryColor) {
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.94f), reactorStateAccent, reactorSecondaryColor))
            }
            Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 5.dp)
                    .size(width = 66.dp, height = 28.dp)
            ) {
                val w = size.width
                val h = size.height
                crownPath.reset()
                crownPath.moveTo(w * 0.14f, h * 0.92f)
                crownPath.lineTo(w * 0.04f, h * 0.34f)
                crownPath.lineTo(w * 0.30f, h * 0.62f)
                crownPath.lineTo(w * 0.50f, h * 0.06f)
                crownPath.lineTo(w * 0.70f, h * 0.62f)
                crownPath.lineTo(w * 0.96f, h * 0.34f)
                crownPath.lineTo(w * 0.86f, h * 0.92f)
                crownPath.close()
                drawPath(path = crownPath, brush = crownBrush)
                drawPath(
                    path = crownPath,
                    color = palette.cyberGlow,
                    style = Stroke(width = 1.4.dp.toPx())
                )
                drawCircle(Color.White, radius = 2.1.dp.toPx(), center = Offset(w * 0.50f, h * 0.09f))
                drawCircle(palette.cyberGlow, radius = 1.8.dp.toPx(), center = Offset(w * 0.06f, h * 0.35f))
                drawCircle(palette.cyberGlow, radius = 1.8.dp.toPx(), center = Offset(w * 0.94f, h * 0.35f))
            }

            // Central Beveled Crystal Quantum Switch Sphere (Apple Liquid Glass Titanium Rim)
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .clip(CircleShape)
                    .background(outerRimSweep)
                    .padding(3.5.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(sphereCoreFill)
                        .border(0.9.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggle()
                        }
                        .testTag("connect_disconnect_button")
                ) {
                    val innerSphereGlowBrush = remember(reactorStateAccent) {
                        Brush.radialGradient(
                            colors = listOf(
                                reactorStateAccent.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                val angleRad = Math.toRadians(spinAngleState.value.toDouble())
                                translationX = (size.width * 0.24f * cos(angleRad)).toFloat()
                                translationY = (size.height * 0.24f * sin(angleRad)).toFloat()
                            }
                            .background(brush = innerSphereGlowBrush, shape = CircleShape)
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        PompConnectSymbol(
                            size = 64.dp,
                            isConnected = isConnected,
                            isConnecting = isConnecting
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tapLabel,
                            color = palette.textPrimary,
                            fontFamily = PompFonts.fantasyPersian,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        // Tactile Power State Switch Pill (Unmistakable ON / OFF indicator)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(reactorStateAccent.copy(alpha = 0.22f))
                                .border(1.dp, reactorStateAccent.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 9.dp, vertical = 2.5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(reactorStateAccent)
                            )
                            Text(
                                text = when {
                                    isConnected -> if (isEn) "ON • ${durationText ?: "LIVE"}" else "روشن • ${durationText ?: "فعال"}"
                                    isConnecting -> if (isEn) "CONNECTING…" else "در حال اتصال…"
                                    pingMs > 0L -> if (isEn) "OFF • ${pingMs}ms" else "خاموش • ${pingMs}ms"
                                    else -> if (isEn) "OFF • TAP ON" else "خاموش • لمس روشن"
                                },
                                color = if (isConnected) connectedGold else palette.textPrimary,
                                fontSize = 8.4.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Image 2 Symmetrical Flanked HUD Row:
 * Left: Live Download Speed + Mini Sparkline
 * Center: Active Server Capsule (server_selector_card) + QR Share & Protocol
 * Right: Live Upload Speed + Live Ping (clean normal font)
 */
@Composable
fun FlankedSpeedTelemetryRow(
    downloadBps: Long,
    uploadBps: Long,
    pingMs: Long,
    selectedServer: ServerConfig?,
    hideServerAddresses: Boolean,
    isEn: Boolean,
    onSelectServerClicked: () -> Unit,
    onOpenQrShare: () -> Unit,
    onTapPing: () -> Unit,
    speedHistory: List<SpeedSample> = emptyList(),
    isProtectedServer: Boolean = false,
    protectedSpec: ExclusiveSubscriptions.SubSpec? = null,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Card: Download Speed + Live Sparkline
        GlassCard(
            modifier = Modifier.weight(0.98f),
            shape = RoundedCornerShape(15.dp),
            borderColor = palette.primaryAccent,
            borderWidth = 1.3.dp,
            frostAlpha = 0.97f,
            animatedShimmer = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = palette.cyberGlow,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isEn) "Download" else "سرعت دانلود",
                        color = palette.textSecondary,
                        fontSize = 8.8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = formatSpeedCompact(downloadBps),
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Text(
                    text = formatSpeedUnit(downloadBps),
                    color = palette.primaryGlow,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                MiniSpeedWave(
                    samples = speedHistory.map { it.downloadBps },
                    lineColor = palette.cyberGlow,
                    modifier = Modifier.fillMaxWidth().height(16.dp)
                )
            }
        }

        // Center Card: Active Server Selector + Quick QR Share + Real Country Flag
        val geoVersion by NetworkDiagnosticsUtil.geoCacheVersion.collectAsState()
        val (srvFlag, srvCountryFa) = remember(selectedServer?.name, selectedServer?.server, geoVersion) {
            if (selectedServer != null) {
                NetworkDiagnosticsUtil.resolveFlagAndCountryFa(selectedServer.name, selectedServer.server)
            } else {
                "🌐" to ""
            }
        }
        val srvDisplayName = remember(selectedServer?.name, selectedServer?.server, geoVersion, isEn) {
            if (selectedServer != null) {
                NetworkDiagnosticsUtil.formatServerNameWithFlag(selectedServer.name, selectedServer.server)
            } else {
                if (isEn) "Select Server" else "انتخاب سرور"
            }
        }
        GlassCard(
            modifier = Modifier
                .weight(1.42f)
                .clickable { onSelectServerClicked() }
                .testTag("server_selector_card"),
            shape = RoundedCornerShape(16.dp),
            borderColor = palette.secondaryAccent,
            borderWidth = 1.4.dp,
            frostAlpha = 0.97f,
            animatedShimmer = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            text = srvFlag,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (srvCountryFa.isNotBlank() && srvCountryFa != "بین‌الملل") {
                                "${selectedServer?.protocol ?: "XRAY"} • $srvCountryFa"
                            } else {
                                selectedServer?.protocol ?: "XRAY"
                            },
                            color = palette.primaryGlow,
                            fontSize = 8.8.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selectedServer != null && !isProtectedServer) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.primaryAccent.copy(alpha = 0.16f))
                                .clickable { onOpenQrShare() }
                                .padding(3.dp)
                                .testTag("main_active_qr_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = "QR",
                                tint = palette.cyberGlow,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    } else if (selectedServer != null && isProtectedServer) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.cyberGlow.copy(alpha = 0.16f))
                                .padding(3.dp)
                                .testTag("main_active_locked_badge")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "اختصاصی اپ",
                                tint = palette.cyberGlow,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = srvDisplayName,
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val hostLabel = when {
                    selectedServer == null -> if (isEn) "Tap to pick config" else "برای انتخاب لمس کنید"
                    protectedSpec != null -> "🔒 ${protectedSpec.linkBadgeFa} • محافظت‌شده"
                    isProtectedServer -> ExclusiveSubscriptions.PROTECTED_HOST_DISPLAY
                    else -> {
                        val h = if (hideServerAddresses) AppSecurityManager.maskAddress(selectedServer.server) else selectedServer.server
                        "$h:${selectedServer.port}"
                    }
                }
                Text(
                    text = hostLabel,
                    color = palette.textMuted,
                    fontSize = 8.3.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Right Card: Upload Speed + Live Sparkline
        GlassCard(
            modifier = Modifier
                .weight(0.98f)
                .clickable { onTapPing() },
            shape = RoundedCornerShape(15.dp),
            borderColor = palette.violetAccent,
            borderWidth = 1.3.dp,
            frostAlpha = 0.97f,
            animatedShimmer = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ArrowUpward,
                        contentDescription = null,
                        tint = palette.violetAccent,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isEn) "Upload" else "سرعت آپلود",
                        color = palette.textSecondary,
                        fontSize = 8.8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = formatSpeedCompact(uploadBps),
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Text(
                    text = formatSpeedUnit(uploadBps),
                    color = palette.violetAccent,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                MiniSpeedWave(
                    samples = speedHistory.map { it.uploadBps },
                    lineColor = palette.violetAccent,
                    modifier = Modifier.fillMaxWidth().height(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniSpeedWave(
    samples: List<Long>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val path = remember { Path() }
    val fill = remember { Path() }
    val fillBrush = remember(lineColor) {
        Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.36f), Color.Transparent))
    }
    Canvas(modifier = modifier) {
        val points = if (samples.size >= 2) samples.takeLast(14) else listOf(0L, 0L, 0L)
        val maxVal = (points.maxOrNull() ?: 1L).coerceAtLeast(1024L).toFloat()
        path.reset()
        fill.reset()
        val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width

        points.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = (v.toFloat() / maxVal).coerceIn(0f, 1f)
            val y = size.height - (norm * size.height * 0.85f) - 2f
            if (idx == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, size.height)
                fill.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(size.width, size.height)
        fill.close()

        drawPath(path = fill, brush = fillBrush)
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Tactical Routing Mode Selector + 2x2 Live Defense Matrix + Smart Auto-Heal & Clean IP Bar.
 */
@Composable
fun TacticalDefenseCockpitCard(
    activePreset: TacticalPreset,
    routingSettings: VpnRoutingSettings,
    autoFailoverEnabled: Boolean,
    isEn: Boolean,
    onSelectPreset: (TacticalPreset) -> Unit,
    onUpdateSettings: (VpnRoutingSettings) -> Unit,
    onToggleAutoFailover: (Boolean) -> Unit,
    onStabilizeConnection: () -> Unit,
    onOpenCleanIpScanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        borderColor = palette.secondaryAccent,
        borderWidth = 1.2.dp,
        frostAlpha = 0.97f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp)
                .testTag("tactical_defense_cockpit_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = palette.violetAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isEn) "Tactical Xray Shield" else "ماتریس تاکتیکی ضد فیلتر پمپ‌نت",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.primaryAccent.copy(alpha = 0.16f))
                            .border(1.dp, palette.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .clickable { onOpenCleanIpScanner() }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                            .testTag("main_clean_ip_button")
                    ) {
                        Text(
                            text = if (isEn) "Clean IP" else "آی‌پی تمیز",
                            color = palette.cyberGlow,
                            fontSize = 8.8.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentSuccess.copy(alpha = 0.16f))
                            .border(1.dp, palette.accentSuccess.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .clickable { onStabilizeConnection() }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                            .testTag("main_stabilize_button")
                    ) {
                        Text(
                            text = if (isEn) "Auto-Heal" else "تثبیت اتصال ⚡",
                            color = palette.accentSuccess,
                            fontSize = 8.8.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4-Preset Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TacticalPreset.entries.forEach { preset ->
                    val selected = activePreset == preset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) Brush.horizontalGradient(listOf(palette.secondaryAccent, palette.deepAccent))
                                else Brush.horizontalGradient(listOf(palette.bgCardElevated, palette.bgDarkSurface))
                            )
                            .border(
                                1.dp,
                                if (selected) palette.cyberGlow else palette.borderSubtle,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("tactical_preset_${preset.id}")
                    ) {
                        Text(
                            text = if (isEn) preset.labelEn else preset.labelFa,
                            color = if (selected) Color.White else palette.textSecondary,
                            fontSize = 9.5.sp,
                            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3x2 Live Defense Matrix
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DefenseToggleChip(
                    modifier = Modifier.weight(1f).testTag("defense_fragment_toggle"),
                    label = if (isEn) "TLS Fragment" else "فرگمنت ضد DPI",
                    active = routingSettings.enableFragment,
                    accent = palette.violetAccent,
                    onClick = { onUpdateSettings(routingSettings.copy(enableFragment = !routingSettings.enableFragment)) }
                )
                DefenseToggleChip(
                    modifier = Modifier.weight(1f).testTag("defense_failover_toggle"),
                    label = if (isEn) "Auto-Failover" else "سوییچ ضدقطعی",
                    active = autoFailoverEnabled,
                    accent = palette.cyberGlow,
                    onClick = { onToggleAutoFailover(!autoFailoverEnabled) }
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DefenseToggleChip(
                    modifier = Modifier.weight(1f).testTag("defense_bypass_iran_toggle"),
                    label = if (isEn) "Bypass IR" else "بایپس سایت ایرانی",
                    active = routingSettings.bypassIran,
                    accent = palette.accentSuccess,
                    onClick = { onUpdateSettings(routingSettings.copy(bypassIran = !routingSettings.bypassIran)) }
                )
                DefenseToggleChip(
                    modifier = Modifier.weight(1f).testTag("defense_adblock_toggle"),
                    label = if (isEn) "AdBlock Shield" else "مسدودساز تبلیغ",
                    active = routingSettings.blockAds,
                    accent = palette.primaryAccent,
                    onClick = { onUpdateSettings(routingSettings.copy(blockAds = !routingSettings.blockAds)) }
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DefenseToggleChip(
                    modifier = Modifier.weight(1f).testTag("defense_block_quic_toggle"),
                    label = if (isEn) "Anti-QUIC 443" else "بلاک QUIC ضد اختلال",
                    active = routingSettings.blockQuic,
                    accent = Color(0xFFF59E0B),
                    onClick = { onUpdateSettings(routingSettings.copy(blockQuic = !routingSettings.blockQuic)) }
                )
                DefenseToggleChip(
                    modifier = Modifier.weight(1f).testTag("defense_fakedns_toggle"),
                    label = if (isEn) "FakeDNS Turbo" else "FakeDNS توربو",
                    active = routingSettings.enableFakeDns,
                    accent = palette.secondaryAccent,
                    onClick = { onUpdateSettings(routingSettings.copy(enableFakeDns = !routingSettings.enableFakeDns)) }
                )
            }

            Spacer(modifier = Modifier.height(7.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val fpLabel = routingSettings.globalFingerprint.ifBlank { "Auto" }
                CoreTelemetryPill("uTLS: $fpLabel", palette.cyberGlow)
                CoreTelemetryPill("Frag: ${routingSettings.fragmentPackets}/${routingSettings.fragmentLength}", palette.violetAccent)
                CoreTelemetryPill("Matcher: ${routingSettings.domainMatcher}", palette.accentSuccess)
                CoreTelemetryPill("MTU: ${routingSettings.vpnMtu}", palette.primaryGlow)
            }
        }
    }
}

@Composable
private fun CoreTelemetryPill(text: String, accent: Color) {
    val palette = PompColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(accent.copy(alpha = 0.12f))
            .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            color = palette.textSecondary,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun DefenseToggleChip(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.20f) else palette.bgDarkSurface.copy(alpha = 0.90f))
            .border(1.dp, if (active) accent else palette.borderSubtle, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (active) palette.textPrimary else palette.textMuted,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (active) accent else palette.textMuted.copy(alpha = 0.35f))
        )
    }
}

/**
 * Live Real Global Service Latency Probe Strip (YouTube, Telegram, Google, Cloudflare, GitHub).
 */
@Composable
fun GlobalServiceProbeCard(
    results: List<ServiceProbeResult>,
    isProbing: Boolean,
    isEn: Boolean,
    onRunProbe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        borderColor = palette.primaryAccent,
        borderWidth = 1.1.dp,
        frostAlpha = 0.97f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isProbing) { onRunProbe() }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("global_service_probe_card")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = null,
                        tint = palette.cyberGlow,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isEn) "Real Service Probe (YT • TG • Google)" else "سنجش زنده سرویس‌ها (YouTube • Telegram • Google)",
                        color = palette.textPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                if (isProbing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = palette.cyberGlow,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = if (isEn) "Test Now ⚡" else "تست زنده ⚡",
                        color = palette.cyberGlow,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            if (results.isNotEmpty()) {
                Spacer(modifier = Modifier.height(7.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    results.forEach { probe ->
                        val ok = probe.latencyMs > 0L
                        val chipColor = if (ok) palette.accentSuccess else palette.accentError
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(chipColor.copy(alpha = 0.14f))
                                .border(0.9.dp, chipColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = probe.label,
                                color = palette.textPrimary,
                                fontSize = 8.8.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (ok) "${probe.latencyMs}ms" else "×",
                                color = chipColor,
                                fontSize = 8.8.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CleanIpScannerDialog(
    results: List<CleanIpScanResult>,
    isScanning: Boolean,
    selectedServer: ServerConfig?,
    isEn: Boolean,
    onStartScan: () -> Unit,
    onApplyIp: (String) -> Unit,
    onDismiss: () -> Unit,
    onApplyIpToAllCdn: ((String) -> Unit)? = null,
    isSelectedServerProtected: Boolean = false
) {
    val palette = PompColors.current
    LaunchedEffect(Unit) {
        if (results.isEmpty() && !isScanning) {
            onStartScan()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("clean_ip_scanner_dialog"),
            borderColor = palette.cyberGlow,
            frostAlpha = 0.98f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Radar, contentDescription = null, tint = palette.cyberGlow, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = if (isEn) "Cloudflare Clean IP Scanner" else "اسکنر آی‌پی تمیز کلودفلر",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    IconButton(onClick = onStartScan, enabled = !isScanning) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = palette.cyberGlow, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Rescan", tint = palette.cyberGlow)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when {
                        isSelectedServerProtected -> if (isEn) "Exclusive app configs are locked against manual IP edits"
                        else "سرور فعال اختصاصی اپ قفل است و قابل ویرایش نیست"
                        isEn -> "Real TLS:443 RTT across Cloudflare Anycast IPs"
                        else -> "تست واقعی پینگ روی سرورهای Anycast کلودفلر • لمس برای اعمال"
                    },
                    color = palette.textMuted,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    results.forEach { item ->
                        val ok = item.latencyMs > 0L
                        val c = if (ok) palette.accentSuccess else palette.accentError
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.bgDarkSurface)
                                .border(1.dp, c.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .clickable(enabled = ok && selectedServer != null && !isSelectedServerProtected) {
                                    onApplyIp(item.ip)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.ip,
                                color = palette.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (ok) "${item.latencyMs} ms ⚡" else "Timeout",
                                color = c,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                val bestClean = results.firstOrNull { it.latencyMs > 0L }
                if (bestClean != null && onApplyIpToAllCdn != null) {
                    Button(
                        onClick = {
                            onApplyIpToAllCdn(bestClean.ip)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accentSuccess),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isEn) "Apply #1 (${bestClean.ip}) to ALL CDN Configs"
                            else "اعمال سریع #۱ (${bestClean.ip}) به همه سرورهای CDN ⚡",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isEn) "Close" else "بستن", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun ActiveServerQrShareDialog(
    server: ServerConfig,
    isEn: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = PompColors.current
    var qrBitmap by remember(server) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(server) {
        val uri = ConfigParser.toUri(server)
        qrBitmap = QrCodeGenerator.generateQrBitmap(
            content = uri,
            size = 560,
            foregroundColor = android.graphics.Color.BLACK,
            backgroundColor = android.graphics.Color.WHITE
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            borderColor = palette.secondaryAccent,
            frostAlpha = 0.98f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = server.name,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${server.protocol} • ${server.server}:${server.port}",
                    color = palette.primaryGlow,
                    fontSize = 10.5.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (qrBitmap != null) {
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = qrBitmap!!.asImageBitmap(),
                            contentDescription = "Server QR",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                } else {
                    Box(modifier = Modifier.size(220.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.cyberGlow)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val uri = ConfigParser.toUri(server)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("V2Ray Config", uri))
                            Toast.makeText(context, if (isEn) "Copied" else "کپی شد ✓", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isEn) "Copy" else "کپی", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val uri = ConfigParser.toUri(server)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, uri)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share Config"))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isEn) "Share" else "ارسال", fontSize = 11.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isEn) "Done" else "بستن", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

private fun formatSpeedCompact(bps: Long): String {
    if (bps <= 0L) return "0.0"
    val kbps = bps / 1024.0
    val mbps = kbps / 1024.0
    return if (mbps >= 1.0) String.format(Locale.US, "%.1f", mbps)
    else String.format(Locale.US, "%.0f", kbps)
}

private fun formatSpeedUnit(bps: Long): String {
    if (bps <= 0L) return "KB/s"
    return if (bps >= 1024L * 1024L) "MB/s" else "KB/s"
}

/**
 * Compact Pro Micro-Button for Top Bar: opens the full interactive Community, Channel, Admin & Support Card Hub.
 */
@Composable
fun TopCommunitySupportStrip(
    isEn: Boolean,
    onOpenHubModal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(palette.bgCard.copy(alpha = 0.94f))
            .border(1.3.dp, palette.cyberGlow.copy(alpha = 0.85f), CircleShape)
            .clickable { onOpenHubModal() }
            .testTag("top_community_support_strip")
    ) {
        Icon(
            imageVector = Icons.Default.Forum,
            contentDescription = if (isEn) "Community & Support Hub" else "منوی گپ، کانال، ادمین و حمایت",
            tint = palette.cyberGlow,
            modifier = Modifier.size(16.dp)
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 5.dp, end = 5.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(palette.violetAccent)
        )
    }
}

@Composable
fun CreatorCommunityHubDialog(
    isEn: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = PompColors.current
    var cardCopied by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
                .testTag("creator_community_hub_dialog"),
            borderColor = palette.cyberGlow,
            frostAlpha = 0.98f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isEn) "POMP NET Official Community & Support" else "مرکز رسمی ارتباط، گپ، کانال و حمایت پمپ‌نت",
                    color = palette.textPrimary,
                    fontFamily = PompFonts.fantasyPersian,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isEn) "Engineered by Agha Mohammad (@NovaTunneli)" else "طراحی و کدنویسی شده توسط آقا محمد • تیم پمپ‌نت",
                    color = palette.cyberGlow,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Real Bank Donation Card Block
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.bgDarkSurface)
                        .border(1.2.dp, palette.violetAccent.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, tint = palette.violetAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEn) "Support Bank Card (Mr. Mohammadi)" else "شماره کارت حمایت از سرورها (به نام آقای محمدی):",
                            color = palette.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "6280 - 2313 - 1160 - 5819",
                        color = palette.textPrimary,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Support Card", "6280231311605819"))
                            cardCopied = true
                            Toast.makeText(
                                context,
                                if (isEn) "Card 6280231311605819 copied ✓" else "شماره کارت آقای محمدی کپی شد ✓",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (cardCopied) palette.accentSuccess else palette.violetAccent
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("hub_copy_card_btn")
                    ) {
                        Icon(
                            imageVector = if (cardCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (cardCopied) (if (isEn) "Copied ✓" else "شماره کارت کپی شد ✓") else (if (isEn) "Copy Card Number" else "کپی شماره کارت حمایت"),
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Real Telegram Links (Admin, Group)
                HubTelegramLinkRow(
                    title = if (isEn) "Official Telegram Group & Chat" else "گپ رسمی و گپ گفتگو پمپ‌نت",
                    handle = "@pompnett",
                    accent = palette.accentSuccess,
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/pompnett"))) } }
                )
                Spacer(modifier = Modifier.height(6.dp))
                HubTelegramLinkRow(
                    title = if (isEn) "Direct Admin & VIP Orders" else "آیدی مستقیم ادمین و سفارش VIP",
                    handle = "@NovaTunneli",
                    accent = palette.cyberGlow,
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/NovaTunneli"))) } }
                )

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isEn) "Close" else "بستن", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HubTelegramLinkRow(
    title: String,
    handle: String,
    accent: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = PompColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(palette.bgCardElevated)
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(11.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = palette.textSecondary, fontSize = 9.5.sp)
            Text(
                text = handle,
                color = accent,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .clickable {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Telegram Handle", handle))
                        Toast.makeText(context, "$handle کپی شد", Toast.LENGTH_SHORT).show()
                    }
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy $handle",
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = handle,
                tint = accent,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * 3-Column Live Telemetry Equalizer Sparkline Cards (Speed • Upload • Download) inspired by flagship core monitors.
 * Uses pure Canvas bars + monospace metrics with exclusive Cyber Cyan, Amethyst Violet, and Imperial Gold accents.
 */
@Composable
fun TripleMetricEqualizerRow(
    totalDownloadBytes: Long,
    totalUploadBytes: Long,
    downloadSpeedBps: Long,
    uploadSpeedBps: Long,
    speedHistory: List<SpeedSample>,
    isConnected: Boolean,
    isEn: Boolean,
    modifier: Modifier = Modifier
) {
    val combinedSpeedBps = (downloadSpeedBps + uploadSpeedBps).coerceAtLeast(0L)
    val downloadSamples = remember(speedHistory) {
        if (speedHistory.isEmpty()) List(10) { 0L } else speedHistory.takeLast(10).map { it.downloadBps }
    }
    val uploadSamples = remember(speedHistory) {
        if (speedHistory.isEmpty()) List(10) { 0L } else speedHistory.takeLast(10).map { it.uploadBps }
    }
    val speedSamples = remember(speedHistory) {
        if (speedHistory.isEmpty()) List(10) { 0L } else speedHistory.takeLast(10).map { it.downloadBps + it.uploadBps }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("triple_metric_equalizer_row"),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EqualizerMetricCard(
            modifier = Modifier.weight(1f),
            title = if (isEn) "Speed" else "سرعت",
            value = formatSpeedCompact(combinedSpeedBps),
            unit = formatSpeedUnit(combinedSpeedBps),
            samples = speedSamples,
            accent = Color(0xFFFFC857),
            isConnected = isConnected
        )
        EqualizerMetricCard(
            modifier = Modifier.weight(1f),
            title = if (isEn) "↑ Upload" else "↑ آپلود",
            value = formatBytesValue(totalUploadBytes),
            unit = formatBytesUnit(totalUploadBytes),
            samples = uploadSamples,
            accent = Color(0xFFC084FC),
            isConnected = isConnected
        )
        EqualizerMetricCard(
            modifier = Modifier.weight(1f),
            title = if (isEn) "↓ Download" else "↓ دانلود",
            value = formatBytesValue(totalDownloadBytes),
            unit = formatBytesUnit(totalDownloadBytes),
            samples = downloadSamples,
            accent = Color(0xFF00E5FF),
            isConnected = isConnected
        )
    }
}

@Composable
private fun EqualizerMetricCard(
    title: String,
    value: String,
    unit: String,
    samples: List<Long>,
    accent: Color,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val bars = remember(samples, isConnected) {
        val tail = samples.takeLast(10)
        val padded = List((10 - tail.size).coerceAtLeast(0)) { 0L } + tail
        val peak = (padded.maxOrNull() ?: 0L).coerceAtLeast(1L)
        padded.mapIndexed { idx, s ->
            if (s <= 0L) (if (isConnected) 0.14f + (idx % 3) * 0.05f else 0.08f)
            else (s.toFloat() / peak.toFloat()).coerceIn(0.16f, 1.0f)
        }
    }

    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        borderColor = accent.copy(alpha = 0.72f),
        borderWidth = 1.1.dp,
        frostAlpha = 0.97f,
        animatedShimmer = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = accent,
                fontSize = 8.8.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = value,
                    color = palette.textPrimary,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = unit,
                    color = palette.textMuted,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            ) {
                val count = bars.size.coerceAtLeast(1)
                val gap = 2.5.dp.toPx()
                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                bars.forEachIndexed { idx, norm ->
                    val bh = (size.height * norm).coerceAtLeast(2.dp.toPx())
                    val x = idx * (barW + gap)
                    val y = size.height - bh
                    val barAlpha = if (idx == count - 1) 0.95f else 0.45f + norm * 0.40f
                    drawRoundRect(
                        color = accent.copy(alpha = barAlpha),
                        topLeft = Offset(x, y),
                        size = androidx.compose.ui.geometry.Size(barW, bh),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }
        }
    }
}

private fun formatBytesValue(bytes: Long): String {
    if (bytes <= 0L) return "0.0"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f", mb)
        else -> String.format(Locale.US, "%.0f", kb)
    }
}

private fun formatBytesUnit(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "GB"
        mb >= 1.0 -> "MB"
        else -> "KB"
    }
}

/**
 * 2x4 Real Multi-Engine Protocol Matrix + Global Chained-Over-WARP Toggle Pill.
 */
@Composable
fun MultiEngineProtocolStrip(
    isEn: Boolean,
    isBusy: Boolean,
    activeProtocol: String? = null,
    isConnected: Boolean = false,
    chainOverWarp: Boolean = false,
    onWarpSingle: () -> Unit,
    onWarpInWarp: () -> Unit,
    onWireGuard: () -> Unit = onWarpSingle,
    onMasque: () -> Unit = onWarpSingle,
    onShard: () -> Unit = {},
    onFoxy: () -> Unit = {},
    onTorBridge: () -> Unit,
    onPsiphonBridge: () -> Unit,
    onToggleChainOverWarp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val roseGoldChain = Color(0xFFFF2E93)
    val goldAccent = Color(0xFFFFC857)
    val activeUpper = activeProtocol?.uppercase(Locale.US).orEmpty()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(15.dp),
            borderColor = palette.violetAccent.copy(alpha = 0.72f),
            borderWidth = 1.1.dp,
            frostAlpha = 0.97f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VpnKey, contentDescription = null, tint = palette.cyberGlow, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isEn) "Real Multi-Engine Matrix (8 Native Cores)"
                            else "ماتریس موتورهای واقعی هسته پمپ‌نت",
                            color = palette.textPrimary,
                            fontSize = 9.8.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (activeUpper.isNotBlank()) activeUpper else "XRAY v26",
                        color = if (isConnected) roseGoldChain else palette.cyberGlow,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 8.4.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                // Row 1: WARP+ | WoW | WireGuard | MASQUE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    EngineGridTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.CloudQueue,
                        label = "WARP+",
                        accent = palette.primaryAccent,
                        selected = activeUpper == "WIREGUARD" && !chainOverWarp,
                        enabled = !isBusy,
                        testTag = "engine_warp_single_btn",
                        onClick = onWarpSingle
                    )
                    EngineGridTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Layers,
                        label = "WoW",
                        accent = palette.violetAccent,
                        selected = false,
                        enabled = !isBusy,
                        testTag = "engine_warp_in_warp_btn",
                        onClick = onWarpInWarp
                    )
                    EngineGridTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.VpnKey,
                        label = "WireGuard",
                        accent = palette.cyberGlow,
                        selected = activeUpper == "WIREGUARD",
                        enabled = !isBusy,
                        testTag = "engine_wireguard_btn",
                        onClick = onWireGuard
                    )
                    EngineGridTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Shield,
                        label = "MASQUE",
                        accent = goldAccent,
                        selected = false,
                        enabled = !isBusy,
                        testTag = "engine_masque_btn",
                        onClick = onMasque
                    )
                }

                // Row 2: SHARD | Foxy | Tor | Psiphon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    EngineGridTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Diamond,
                        label = "SHARD",
                        accent = roseGoldChain,
                        selected = false,
                        enabled = !isBusy,
                        testTag = "engine_shard_btn",
                        onClick = onShard
                    )
                    EngineGridTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.RocketLaunch,
                        label = "Foxy",
                        accent = Color(0xFF38BDF8),
                        selected = false,
                        enabled = !isBusy,
                        testTag = "engine_foxy_btn",
                        onClick = onFoxy
                    )
                    EngineGridTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Security,
                        label = "Tor",
                        accent = Color(0xFFA855F7),
                        selected = false,
                        enabled = true,
                        testTag = "engine_tor_bridge_btn",
                        onClick = onTorBridge
                    )
                    EngineGridTile(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.VpnLock,
                        label = "Psiphon",
                        accent = Color(0xFFFB7185),
                        selected = activeUpper == "SOCKS",
                        enabled = true,
                        testTag = "engine_psiphon_bridge_btn",
                        onClick = onPsiphonBridge
                    )
                }
            }
        }

        // Chained-Over-WARP Cockpit Strip (e.g., "Psiphon روی WARP فعال است")
        val chainBorder = if (chainOverWarp) roseGoldChain else palette.secondaryAccent.copy(alpha = 0.65f)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isBusy) { onToggleChainOverWarp() }
                .testTag("chain_over_warp_toggle"),
            shape = RoundedCornerShape(15.dp),
            borderColor = chainBorder,
            borderWidth = if (chainOverWarp) 1.4.dp else 1.0.dp,
            frostAlpha = 0.97f
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (chainOverWarp) roseGoldChain.copy(alpha = 0.24f) else palette.bgDarkSurface)
                            .border(1.dp, chainBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (isEn) {
                                if (chainOverWarp) "CHAINED ON" else "Chained"
                            } else {
                                if (chainOverWarp) "زنجیره‌ای ✓" else "زنجیره‌ای"
                            },
                            color = if (chainOverWarp) goldAccent else palette.textSecondary,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                ) {
                    val protoName = activeProtocol?.ifBlank { "Xray" } ?: "Xray"
                    Text(
                        text = if (chainOverWarp) {
                            if (isEn) "$protoName over WARP Active" else "$protoName روی WARP فعال است"
                        } else {
                            if (isEn) "Chain Tunnel over Cloudflare WARP" else "تونل زنجیره‌ای روی هسته WARP"
                        },
                        color = if (chainOverWarp) roseGoldChain else palette.textPrimary,
                        fontSize = 10.4.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (chainOverWarp) {
                            if (isEn) "Tap to unlink dialerProxy=warp-entry" else "برای تغییر حالت لمس کنید"
                        } else {
                            if (isEn) "Tap to tunnel traffic through WARP WireGuard" else "عبور دو‌لایه از سانسور (Xray + WARP)"
                        },
                        color = palette.textMuted,
                        fontSize = 8.3.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = if (chainOverWarp) goldAccent else palette.cyberGlow,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun EngineGridTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    selected: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else palette.bgDarkSurface.copy(alpha = 0.92f))
            .border(
                width = if (selected) 1.3.dp else 0.9.dp,
                color = if (selected) accent else accent.copy(alpha = 0.36f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 4.dp, vertical = 7.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = if (selected) accent else palette.textPrimary,
            fontSize = 8.4.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Dynamic Status Indicator & Badge with subtle pulse animation reflecting the live VPN state:
 * - Connected (Imperial Rose #FF2A85 & Molten Gold #FFD166 - Strictly NO green)
 * - Connecting (Cyber Cyan pulse)
 * - Pinging... (Cosmic Purple pulse wave)
 * - Disconnecting (Soft coral pulse)
 * - Disconnected (Obsidian slate & violet breath)
 */
@Composable
fun DynamicVpnStatusBadge(
    vpnStatus: VpnStatus,
    isPinging: Boolean,
    pingMs: Long,
    isEn: Boolean,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val infiniteTransition = rememberInfiniteTransition(label = "dynamic_vpn_badge_pulse")

    // Subtle breathing pulse scale (very smooth, non-intrusive)
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPinging) 600 else 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "status_pulse_scale"
    )

    // Dynamic radar ring wave animation for the status orb dot
    val ringWave by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPinging) 900 else if (vpnStatus == VpnStatus.CONNECTING) 1200 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "status_dot_ring_wave"
    )

    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPinging) 900 else if (vpnStatus == VpnStatus.CONNECTING) 1200 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "status_dot_ring_alpha"
    )

    // Strictly NO generic green: Royal Imperial Rose & Molten Gold for Connected
    val connectedRose = Color(0xFFFF2A85)
    val connectedGold = Color(0xFFFFD166)

    val statusAccent = when {
        isPinging -> Color(0xFFC026D3) // Cosmic Violet / Orchid for Pinging...
        vpnStatus == VpnStatus.CONNECTED -> connectedRose
        vpnStatus == VpnStatus.CONNECTING -> palette.cyberGlow
        vpnStatus == VpnStatus.DISCONNECTING -> Color(0xFFFB7185)
        else -> palette.violetAccent.copy(alpha = 0.85f)
    }

    val statusSecondaryAccent = when {
        isPinging -> Color(0xFFA855F7)
        vpnStatus == VpnStatus.CONNECTED -> connectedGold
        vpnStatus == VpnStatus.CONNECTING -> palette.primaryAccent
        vpnStatus == VpnStatus.DISCONNECTING -> Color(0xFFF43F5E)
        else -> palette.primaryAccent.copy(alpha = 0.65f)
    }

    val primaryLabel = when {
        isPinging -> if (isEn) "Pinging..." else "در حال پینگ..."
        vpnStatus == VpnStatus.CONNECTED -> if (isEn) "Connected" else "متصل"
        vpnStatus == VpnStatus.CONNECTING -> if (isEn) "Connecting..." else "در حال اتصال..."
        vpnStatus == VpnStatus.DISCONNECTING -> if (isEn) "Disconnecting..." else "در حال قطع..."
        else -> if (isEn) "Disconnected" else "قطع"
    }

    val subtitleLabel = when {
        isPinging -> if (isEn) "Measuring Real Latency…" else "در حال سنجش پینگ واقعی…"
        vpnStatus == VpnStatus.CONNECTED -> {
            when {
                pingMs > 0L -> if (isEn) "Live Ping: ${pingMs}ms • Tap to Retest" else "پینگ واقعی: ${pingMs}ms • لمس برای تست مجدد"
                pingMs == 0L -> if (isEn) "Timeout • Tap to Probe Ping" else "تایم‌اوت • لمس برای پینگ واقعی"
                else -> if (isEn) "Tap to Probe Real Ping" else "متصل • لمس برای تست پینگ واقعی"
            }
        }
        vpnStatus == VpnStatus.CONNECTING -> if (isEn) "Establishing Route…" else "برقراری مسیر پایدار…"
        vpnStatus == VpnStatus.DISCONNECTING -> if (isEn) "Cleaning up…" else "پاک‌سازی تانل…"
        else -> {
            if (pingMs > 0L) if (isEn) "Server Ping: ${pingMs}ms • Tap to Test" else "پینگ سرور: ${pingMs}ms • لمس برای تست"
            else if (isEn) "Ready • Tap to Test Ping" else "آماده • لمس برای گرفتن پینگ واقعی"
        }
    }

    val statusIcon = when {
        isPinging -> Icons.Default.Speed
        vpnStatus == VpnStatus.CONNECTED -> Icons.Default.Shield
        vpnStatus == VpnStatus.CONNECTING -> Icons.Default.Refresh
        vpnStatus == VpnStatus.DISCONNECTING -> Icons.Default.SwapHoriz
        else -> Icons.Default.Bolt
    }

    val badgeBgBrush = remember(statusAccent, statusSecondaryAccent, palette) {
        Brush.horizontalGradient(
            colors = listOf(
                statusAccent.copy(alpha = if (palette.isLight) 0.16f else 0.24f),
                palette.bgCardElevated.copy(alpha = 0.94f),
                statusSecondaryAccent.copy(alpha = if (palette.isLight) 0.14f else 0.20f)
            )
        )
    }
    val badgeBorderBrush = remember(statusAccent, statusSecondaryAccent, palette) {
        Brush.horizontalGradient(
            colors = listOf(
                statusAccent.copy(alpha = 0.92f),
                palette.violetAccent.copy(alpha = 0.65f),
                statusSecondaryAccent.copy(alpha = 0.78f),
                statusAccent.copy(alpha = 0.92f)
            )
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(badgeBgBrush)
            .border(
                width = 1.4.dp,
                brush = badgeBorderBrush,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = statusAccent)
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("dynamic_vpn_status_badge")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Pulsing status radar beacon dot
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp)
            ) {
                // Expanding radar pulse wave
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = 4.5.dp.toPx()
                    drawCircle(
                        color = statusAccent.copy(alpha = ringAlpha),
                        radius = baseRadius * ringWave,
                        center = c
                    )
                }

                // Core glowing bead
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color.White,
                                    statusAccent,
                                    statusSecondaryAccent
                                )
                            )
                        )
                )
            }

            // Status label & subtitle
            Column(
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusAccent,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = primaryLabel,
                        color = if (vpnStatus == VpnStatus.CONNECTED) connectedGold else palette.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = PompFonts.fantasyPersian,
                        maxLines = 1
                    )
                }
                Text(
                    text = subtitleLabel,
                    color = palette.textSecondary,
                    fontSize = 8.8.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            // Quick live pulse tag
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusAccent.copy(alpha = 0.20f))
                    .border(0.8.dp, statusAccent.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 7.dp, vertical = 2.5.dp)
            ) {
                Text(
                    text = when {
                        isPinging -> "ICMP/TCP"
                        vpnStatus == VpnStatus.CONNECTED -> if (pingMs > 0L) "${pingMs}ms" else "ONLINE"
                        vpnStatus == VpnStatus.CONNECTING -> "SYNC"
                        else -> "IDLE"
                    },
                    color = statusAccent,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

/**
 * Automated 30-minute server sorting HUD chip:
 * Prioritizes servers by lowest latency using background ICMP/TCP ping checker.
 */
@Composable
fun AutoSortStatusChip(
    enabled: Boolean,
    remainingSeconds: Long,
    isTesting: Boolean,
    isEn: Boolean,
    onToggle: (Boolean) -> Unit,
    onTriggerNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val min = remainingSeconds / 60
    val sec = remainingSeconds % 60
    val timeFormatted = String.format("%02d:%02d", min, sec)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.bgCard.copy(alpha = 0.96f))
            .border(1.dp, palette.secondaryAccent.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("auto_sort_status_chip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Default.Speed,
                contentDescription = null,
                tint = palette.cyberGlow,
                modifier = Modifier.size(15.dp)
            )
            Column {
                Text(
                    text = if (isEn) "Auto-Sort (30m) • Lowest Latency" else "سورت خودکار ۳۰ دقیقه‌ای • کم‌ترین پینگ",
                    color = palette.textPrimary,
                    fontSize = 9.8.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isTesting) {
                        if (isEn) "Pinging & ranking servers (ICMP/TCP)…" else "در حال پینگ و رتبه‌بندی سرورها (ICMP/TCP)…"
                    } else if (enabled) {
                        if (isEn) "Next refresh in $timeFormatted (Background ICMP/TCP)" else "بروزرسانی بعدی در $timeFormatted (سنجش ICMP/TCP)"
                    } else {
                        if (isEn) "Auto-sort paused" else "سورت خودکار متوقف است"
                    },
                    color = if (isTesting) palette.cyberGlow else palette.textSecondary,
                    fontSize = 8.2.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(palette.violetAccent.copy(alpha = 0.25f))
                .border(0.8.dp, palette.cyberGlow.copy(alpha = 0.50f), RoundedCornerShape(8.dp))
                .clickable(enabled = !isTesting) { onTriggerNow() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("trigger_auto_sort_now_button")
        ) {
            Text(
                text = if (isTesting) (if (isEn) "Sorting…" else "در حال سورت…") else (if (isEn) "Sort Now" else "سورت فوری"),
                color = palette.cyberGlow,
                fontSize = 8.4.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

