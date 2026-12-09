package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ServerConfig
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.PompStrings
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts

/**
 * Upgraded Visual Ping Indicator Card:
 * - Fixed 30-second (1 to 30) live timeline scale that fills steadily 1 second at a time
 * - Crisp numbered vertical guide lines (1, 5, 10, 15, 20, 25, 30) directly along the chart
 * - Real-time Min/Max latency markers with visual threshold guidelines
 * - RFC 3550 standard packet 'Jitter' metric display with stability badge
 * - Smooth Bezier spline sparkline curve with gradient area fill
 * - 4-metric tactile HUD strip: Min, Avg, Max, and Jitter
 */
@Composable
fun VisualPingIndicatorCard(
    pingMs: Long,
    selectedServer: ServerConfig?,
    pingHistory: List<Long>,
    isTestingPing: Boolean,
    onTapTestPing: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val strings = PompStrings.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    val activeBars = when {
        pingMs <= 0L -> 0
        pingMs < 95L -> 5
        pingMs < 185L -> 4
        pingMs < 320L -> 3
        pingMs < 550L -> 2
        else -> 1
    }

    // Strictly NO generic green: Champagne Gold for fast latency
    val targetColor = when {
        pingMs > 0L && pingMs < 185L -> Color(0xFFFFD166)
        pingMs in 185L..350L -> palette.primaryAccent
        pingMs > 350L -> Color(0xFFF59E0B)
        pingMs == 0L -> palette.accentError
        else -> palette.textMuted
    }
    val pingColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 320),
        label = "ping_color_anim"
    )

    val qualityBadge = when {
        pingMs <= 0L && pingMs == 0L -> strings.pingTimeout
        pingMs < 0L -> strings.pingUntested
        pingMs < 95L -> strings.pingQualityExcellent
        pingMs < 185L -> strings.pingQualityGood
        pingMs < 350L -> strings.pingQualityFair
        else -> strings.pingQualitySlow
    }

    val validSamples = remember(pingHistory, pingMs) {
        val filtered = pingHistory.filter { it > 0L }.takeLast(30)
        if (filtered.isEmpty() && pingMs > 0L) listOf(pingMs) else filtered
    }

    val minPing = remember(validSamples, pingMs) {
        validSamples.minOrNull() ?: if (pingMs > 0L) pingMs else 0L
    }
    val maxPing = remember(validSamples, pingMs) {
        validSamples.maxOrNull() ?: if (pingMs > 0L) pingMs else 0L
    }
    val avgPing = remember(validSamples, pingMs) {
        if (validSamples.isNotEmpty()) validSamples.average().toLong()
        else if (pingMs > 0L) pingMs else 0L
    }

    // RFC 3550 standard packet jitter computation: mean absolute deviation of consecutive delays
    val jitterMs = remember(validSamples) {
        if (validSamples.size < 2) 0L
        else {
            var sumDiff = 0L
            for (i in 1 until validSamples.size) {
                sumDiff += kotlin.math.abs(validSamples[i] - validSamples[i - 1])
            }
            sumDiff / (validSamples.size - 1)
        }
    }

    val jitterRating = when {
        validSamples.size < 2 -> if (isEn) "STABLE" else "پایدار"
        jitterMs <= 8L -> if (isEn) "ULTRA STABLE" else "فوق‌العاده پایدار"
        jitterMs <= 22L -> if (isEn) "GOOD STABILITY" else "پایداری خوب"
        jitterMs <= 45L -> if (isEn) "MODERATE" else "نوسان متغیر"
        else -> if (isEn) "HIGH JITTER" else "نوسان بالا"
    }

    val minColor = Color(0xFFFFD166) // Champagne Gold
    val maxColor = Color(0xFFFF2A85) // Imperial Rose
    val avgColor = Color(0xFF38BDF8) // Sky Blue
    val jitterColor = Color(0xFFC084FC) // Cosmic Orchid

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isTestingPing) { onTapTestPing() }
            .testTag("visual_ping_card"),
        shape = RoundedCornerShape(18.dp),
        borderColor = (if (pingMs < 0L) palette.secondaryAccent else pingColor).copy(alpha = 0.85f),
        borderWidth = 1.2.dp,
        frostAlpha = 0.93f,
        animatedShimmer = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp)
        ) {
            // Header Row: Icon + Title + Server Protocol + Signal Bars + Current Ping
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(pingColor.copy(alpha = 0.16f))
                            .border(1.dp, pingColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isTestingPing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = palette.secondaryAccent,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.NetworkPing,
                                contentDescription = strings.visualPingTitle,
                                tint = pingColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(9.dp))
                    Column {
                        Text(
                            text = strings.visualPingTitle,
                            color = palette.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (selectedServer != null) {
                                "${selectedServer.name} • ${selectedServer.protocol}"
                            } else {
                                strings.visualPingSubtitle
                            },
                            color = palette.textMuted,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Signal bars + numeric latency pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SignalStrengthBarsCanvas(
                        activeBars = activeBars,
                        activeColor = pingColor,
                        inactiveColor = palette.textMuted.copy(alpha = 0.25f)
                    )

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = when {
                                isTestingPing -> "…"
                                pingMs > 0L -> "$pingMs ms"
                                pingMs == 0L -> "✕"
                                else -> "—"
                            },
                            color = pingColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = PompFonts.displayCyber
                        )
                        Text(
                            text = if (isTestingPing) strings.pingTestingNow else qualityBadge,
                            color = pingColor,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Real-Time Min/Max Latency Markers Strip + Live 1..30s Counter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(minColor.copy(alpha = 0.15f))
                        .border(0.8.dp, minColor.copy(alpha = 0.60f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("ping_chart_min_marker")
                ) {
                    Box(modifier = Modifier.size(5.5.dp).clip(CircleShape).background(minColor))
                    Text(
                        text = if (minPing > 0L) "MIN • ${minPing}ms" else "MIN • —",
                        color = minColor,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.88f))
                        .border(0.8.dp, palette.secondaryAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${validSamples.size}/30s",
                        color = palette.cyberGlow,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = PompFonts.displayCyber
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(maxColor.copy(alpha = 0.15f))
                        .border(0.8.dp, maxColor.copy(alpha = 0.60f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("ping_chart_max_marker")
                ) {
                    Box(modifier = Modifier.size(5.5.dp).clip(CircleShape).background(maxColor))
                    Text(
                        text = if (maxPing > 0L) "MAX • ${maxPing}ms" else "MAX • —",
                        color = maxColor,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Fixed 1..30 second LTR Chart Canvas + Numbered Axis Marks (1, 5, 10, 15, 20, 25, 30)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PingSparklineCanvas(
                        samples = validSamples,
                        lineColor = pingColor,
                        minColor = minColor,
                        maxColor = maxColor,
                        gridColor = palette.borderSubtle.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(62.dp)
                            .testTag("ping_sparkline_canvas")
                    )

                    Spacer(modifier = Modifier.height(3.dp))

                    // Numbered scale directly beneath the vertical grid lines: 1, 5, 10, 15, 20, 25, 30
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val currentStep = validSamples.size.coerceIn(0, 30)
                        listOf(1, 5, 10, 15, 20, 25, 30).forEach { tick ->
                            val reached = currentStep >= tick
                            Text(
                                text = "$tick",
                                color = if (reached) pingColor else palette.textMuted,
                                fontSize = 8.2.sp,
                                fontWeight = if (reached) FontWeight.Black else FontWeight.SemiBold,
                                fontFamily = PompFonts.displayCyber
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(9.dp))

            // 4-Metric Telemetry HUD Strip: Min | Avg | Max | Jitter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ping_telemetry_hud_strip"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PingMetricTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.ArrowDownward,
                    label = if (isEn) "Min Latency" else "حداقل تأخیر",
                    value = if (minPing > 0L) "${minPing}ms" else "—",
                    subLabel = if (isEn) "Best RTT" else "بهترین رکورد",
                    accent = minColor,
                    testTag = "ping_min_tile"
                )
                PingMetricTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Speed,
                    label = if (isEn) "Avg Latency" else "میانگین پینگ",
                    value = if (avgPing > 0L) "${avgPing}ms" else "—",
                    subLabel = if (isEn) "30s Window" else "بازه ۳۰ ثانیه",
                    accent = avgColor,
                    testTag = "ping_avg_tile"
                )
                PingMetricTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.ArrowUpward,
                    label = if (isEn) "Max Latency" else "بیشترین تأخیر",
                    value = if (maxPing > 0L) "${maxPing}ms" else "—",
                    subLabel = if (isEn) "Peak Spike" else "اوج نوسان",
                    accent = maxColor,
                    testTag = "ping_max_tile"
                )
                PingMetricTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Sensors,
                    label = if (isEn) "Jitter" else "نوسان (Jitter)",
                    value = "±${jitterMs}ms",
                    subLabel = jitterRating,
                    accent = jitterColor,
                    testTag = "ping_jitter_tile"
                )
            }
        }
    }
}

@Composable
private fun PingMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    subLabel: String,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.bgCardElevated.copy(alpha = 0.94f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                color = palette.textMuted,
                fontSize = 7.8.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = accent,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Black,
            fontFamily = PompFonts.displayCyber,
            maxLines = 1
        )
        Text(
            text = subLabel,
            color = palette.textSecondary,
            fontSize = 7.4.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SignalStrengthBarsCanvas(
    activeBars: Int,
    activeColor: Color,
    inactiveColor: Color
) {
    Canvas(modifier = Modifier.size(width = 30.dp, height = 22.dp)) {
        val barCount = 5
        val gap = 2.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val heightRatio = 0.28f + (i.toFloat() / (barCount - 1)) * 0.72f
            val barHeight = size.height * heightRatio
            val left = i * (barWidth + gap)
            val top = size.height - barHeight
            drawRoundRect(
                color = if (i < activeBars) activeColor else inactiveColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun PingSparklineCanvas(
    samples: List<Long>,
    lineColor: Color,
    minColor: Color,
    maxColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    val path = remember { Path() }
    val fillPath = remember { Path() }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val totalSlots = 30
        val slotWidth = w / (totalSlots - 1).coerceAtLeast(1)

        // Draw 30 tick marks along the baseline + vertical guide lines at 1, 5, 10, 15, 20, 25, 30
        drawLine(
            color = gridColor,
            start = Offset(0f, h - 2f),
            end = Offset(w, h - 2f),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = gridColor.copy(alpha = 0.25f),
            start = Offset(0f, h / 2f),
            end = Offset(w, h / 2f),
            strokeWidth = 0.8.dp.toPx(),
            pathEffect = dashEffect
        )

        val majorTicks = setOf(0, 4, 9, 14, 19, 24, 29)
        for (slot in 0 until totalSlots) {
            val x = slot * slotWidth
            if (slot in majorTicks) {
                drawLine(
                    color = gridColor.copy(alpha = 0.35f),
                    start = Offset(x, 2f),
                    end = Offset(x, h - 2f),
                    strokeWidth = 0.8.dp.toPx(),
                    pathEffect = dashEffect
                )
            } else {
                drawLine(
                    color = gridColor.copy(alpha = 0.40f),
                    start = Offset(x, h - 5.dp.toPx()),
                    end = Offset(x, h - 2f),
                    strokeWidth = 0.8.dp.toPx()
                )
            }
        }

        val valid = samples.filter { it > 0L }.takeLast(totalSlots).map { it.toFloat() }
        if (valid.isEmpty()) {
            return@Canvas
        }

        val dataMin = valid.minOrNull() ?: 50f
        val dataMax = valid.maxOrNull() ?: 150f
        val yRange = (dataMax - dataMin).coerceAtLeast(15f)
        val padY = 9.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(10f)

        // Fixed 30-second slot coordinates: fills steadily from slot 0 (1s) up to slot 29 (30s)
        val points = valid.mapIndexed { idx, value ->
            val x = idx * slotWidth
            val norm = if (valid.size == 1) 0.5f else (value - dataMin) / yRange
            val y = (h - padY) - norm * usableH
            Offset(x, y)
        }

        if (points.size == 1) {
            val pt = points.first()
            drawCircle(color = lineColor.copy(alpha = 0.30f), radius = 6.dp.toPx(), center = pt)
            drawCircle(color = lineColor, radius = 3.6.dp.toPx(), center = pt)
            drawCircle(color = Color.White, radius = 1.6.dp.toPx(), center = pt)
            return@Canvas
        }

        val minIdx = valid.indexOfFirst { it == dataMin }
        val maxIdx = valid.indexOfFirst { it == dataMax }

        // Min & Max horizontal guide lines
        if (minIdx in points.indices) {
            val yMin = points[minIdx].y
            drawLine(
                color = minColor.copy(alpha = 0.42f),
                start = Offset(0f, yMin),
                end = Offset(w, yMin),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
        }
        if (maxIdx in points.indices && maxIdx != minIdx) {
            val yMax = points[maxIdx].y
            drawLine(
                color = maxColor.copy(alpha = 0.42f),
                start = Offset(0f, yMax),
                end = Offset(w, yMax),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
        }

        // Build smooth curved path (Bezier spline)
        path.reset()
        path.moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val cx = (prev.x + curr.x) / 2f
            path.cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
        }

        // Area Fill under the curve
        fillPath.reset()
        fillPath.addPath(path)
        fillPath.lineTo(points.last().x, h - 2f)
        fillPath.lineTo(points.first().x, h - 2f)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.28f),
                    lineColor.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = h
            )
        )

        // Main curve stroke
        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                listOf(lineColor, maxColor.copy(alpha = 0.85f), minColor.copy(alpha = 0.85f), lineColor)
            ),
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Draw numbered sample points cleanly
        points.forEachIndexed { idx, pt ->
            if (idx != minIdx && idx != maxIdx) {
                drawCircle(
                    color = lineColor.copy(alpha = 0.72f),
                    radius = 2.dp.toPx(),
                    center = pt
                )
            }
        }

        // Active leading tip beacon
        val lastPt = points.last()
        drawCircle(color = lineColor.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = lastPt)
        drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = lastPt)

        // Min Marker (Glowing halo + solid ring + white core)
        if (minIdx in points.indices) {
            val minPt = points[minIdx]
            drawCircle(color = minColor.copy(alpha = 0.35f), radius = 7.dp.toPx(), center = minPt)
            drawCircle(
                color = minColor,
                radius = 4.2.dp.toPx(),
                center = minPt,
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = minPt)
        }

        // Max Marker (Glowing halo + solid ring + white core)
        if (maxIdx in points.indices && maxIdx != minIdx) {
            val maxPt = points[maxIdx]
            drawCircle(color = maxColor.copy(alpha = 0.35f), radius = 7.dp.toPx(), center = maxPt)
            drawCircle(
                color = maxColor,
                radius = 4.2.dp.toPx(),
                center = maxPt,
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = maxPt)
        }
    }
}
