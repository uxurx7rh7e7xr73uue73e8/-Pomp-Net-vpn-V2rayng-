package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ExitIpInfo
import com.example.core.NetworkDiagnosticsUtil
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts
import java.util.Locale

data class SpeedSample(
    val downloadBps: Long,
    val uploadBps: Long
)

/**
 * Dual-curve real-time Xray traffic waveform monitor plotting Download & Upload speeds (B/s)
 * sampled directly from XrayVpnService session stats.
 */
@Composable
fun LiveSpeedGraphCard(
    samples: List<SpeedSample>,
    currentDownloadBps: Long,
    currentUploadBps: Long,
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    val peakBps = remember(samples, currentDownloadBps, currentUploadBps) {
        val maxSample = samples.maxOfOrNull { maxOf(it.downloadBps, it.uploadBps) } ?: 0L
        maxOf(maxSample, currentDownloadBps, currentUploadBps, 1024L)
    }

    GlassCard(
        modifier = modifier.fillMaxWidth().testTag("live_speed_graph_card"),
        shape = RoundedCornerShape(18.dp),
        borderColor = if (isConnected) palette.accentSuccess.copy(alpha = 0.55f) else palette.borderSubtle,
        frostAlpha = 0.72f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryAccent.copy(alpha = 0.16f))
                            .border(1.dp, palette.primaryAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isEn) "POMP NET Core • Live Traffic" else "نوسان‌نگار زنده هسته پمپ‌نت",
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = if (isConnected) {
                                if (isEn) "Peak scale: ${formatSpeedCompact(peakBps)}" else "سقف مقیاس فعلی: ${formatSpeedCompact(peakBps)}"
                            } else {
                                if (isEn) "Connect to visualize live download & upload throughput" else "با برقراری اتصال، نمودار واقعی سرعت ترسیم می‌شود"
                            },
                            color = palette.textSecondary,
                            fontSize = 10.sp
                        )
                    }
                }

                // Live Rx / Tx pills
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeedBadgePill(
                        icon = Icons.Default.ArrowDownward,
                        text = formatSpeedCompact(currentDownloadBps),
                        color = palette.accentSuccess
                    )
                    SpeedBadgePill(
                        icon = Icons.Default.ArrowUpward,
                        text = formatSpeedCompact(currentUploadBps),
                        color = palette.secondaryAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val downloadColor = palette.accentSuccess
            val uploadColor = palette.secondaryAccent
            val gridColor = palette.borderSubtle.copy(alpha = 0.45f)

            val dlLine = remember { Path() }
            val dlFill = remember { Path() }
            val ulLine = remember { Path() }
            val ulFill = remember { Path() }
            val dlFillBrush = remember(downloadColor) {
                Brush.verticalGradient(colors = listOf(downloadColor.copy(alpha = 0.28f), Color.Transparent))
            }
            val ulFillBrush = remember(uploadColor) {
                Brush.verticalGradient(colors = listOf(uploadColor.copy(alpha = 0.20f), Color.Transparent))
            }

            val pts = samples.takeLast(30)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (palette.isLight) palette.bgCardElevated.copy(alpha = 0.6f)
                            else Color.Black.copy(alpha = 0.34f)
                        )
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height
                        val totalSlots = 30
                        val stepX = w / (totalSlots - 1).coerceAtLeast(1)

                        // Horizontal grid lines
                        for (step in 1..3) {
                            val y = h * (step / 4f)
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        // Vertical numbered slot markers (1, 5, 10, 15, 20, 25, 30)
                        listOf(0, 4, 9, 14, 19, 24, 29).forEach { slot ->
                            val x = slot * stepX
                            drawLine(
                                color = gridColor.copy(alpha = 0.45f),
                                start = Offset(x, 0f),
                                end = Offset(x, h),
                                strokeWidth = 0.8.dp.toPx()
                            )
                        }

                        if (pts.isEmpty()) return@Canvas
                        val count = pts.size
                        val maxF = peakBps.toFloat().coerceAtLeast(1024f)

                        if (count == 1) {
                            val dlY = h - ((pts[0].downloadBps.toFloat() / maxF).coerceIn(0f, 1f) * (h - 6.dp.toPx())) - 3.dp.toPx()
                            val ulY = h - ((pts[0].uploadBps.toFloat() / maxF).coerceIn(0f, 1f) * (h - 6.dp.toPx())) - 3.dp.toPx()
                            drawCircle(color = downloadColor, radius = 3.dp.toPx(), center = Offset(0f, dlY))
                            drawCircle(color = uploadColor, radius = 2.5.dp.toPx(), center = Offset(0f, ulY))
                            return@Canvas
                        }

                        fun fillPaths(linePath: Path, fillPath: Path, extractor: (SpeedSample) -> Long) {
                            linePath.reset()
                            fillPath.reset()
                            pts.forEachIndexed { idx, s ->
                                val x = idx * stepX
                                val norm = (extractor(s).toFloat() / maxF).coerceIn(0f, 1f)
                                val y = h - (norm * (h - 6.dp.toPx())) - 3.dp.toPx()
                                if (idx == 0) {
                                    linePath.moveTo(x, y)
                                    fillPath.moveTo(x, h)
                                    fillPath.lineTo(x, y)
                                } else {
                                    val prevX = (idx - 1) * stepX
                                    val prevNorm = (extractor(pts[idx - 1]).toFloat() / maxF).coerceIn(0f, 1f)
                                    val prevY = h - (prevNorm * (h - 6.dp.toPx())) - 3.dp.toPx()
                                    val midX = (prevX + x) * 0.5f
                                    linePath.cubicTo(midX, prevY, midX, y, x, y)
                                    fillPath.cubicTo(midX, prevY, midX, y, x, y)
                                }
                                if (idx == count - 1) {
                                    fillPath.lineTo(x, h)
                                    fillPath.close()
                                }
                            }
                        }

                        fillPaths(dlLine, dlFill) { it.downloadBps }
                        fillPaths(ulLine, ulFill) { it.uploadBps }

                        drawPath(path = dlFill, brush = dlFillBrush)
                        drawPath(path = ulFill, brush = ulFillBrush)
                        drawPath(
                            path = ulLine,
                            color = uploadColor.copy(alpha = 0.90f),
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = dlLine,
                            color = downloadColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        val lastPt = pts.last()
                        val lastX = (count - 1) * stepX
                        val dlTipY = h - ((lastPt.downloadBps.toFloat() / maxF).coerceIn(0f, 1f) * (h - 6.dp.toPx())) - 3.dp.toPx()
                        val ulTipY = h - ((lastPt.uploadBps.toFloat() / maxF).coerceIn(0f, 1f) * (h - 6.dp.toPx())) - 3.dp.toPx()
                        drawCircle(color = downloadColor.copy(alpha = 0.35f), radius = 6.dp.toPx(), center = Offset(lastX, dlTipY))
                        drawCircle(color = Color.White, radius = 2.2.dp.toPx(), center = Offset(lastX, dlTipY))
                        drawCircle(color = uploadColor.copy(alpha = 0.35f), radius = 4.5.dp.toPx(), center = Offset(lastX, ulTipY))
                        drawCircle(color = uploadColor, radius = 1.8.dp.toPx(), center = Offset(lastX, ulTipY))
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val step = pts.size.coerceIn(0, 30)
                    listOf(1, 5, 10, 15, 20, 25, 30).forEach { tick ->
                        Text(
                            text = "$tick",
                            color = if (step >= tick) downloadColor else palette.textMuted,
                            fontSize = 8.sp,
                            fontWeight = if (step >= tick) FontWeight.Black else FontWeight.SemiBold,
                            fontFamily = PompFonts.displayCyber
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedBadgePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(11.dp))
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = text,
            color = color,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}

/**
 * Real Exit IP & Geo-Location Inspector Strip (queries ipwho.is / ipinfo.io directly
 * or through Xray local SOCKS5 when tunnel is active).
 */
@Composable
fun ExitIpVerifierCard(
    exitIpInfo: ExitIpInfo?,
    isChecking: Boolean,
    isVpnConnected: Boolean,
    hideAddresses: Boolean,
    onCheckExitIp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isChecking) { onCheckExitIp() }
            .testTag("exit_ip_verifier_card"),
        shape = RoundedCornerShape(16.dp),
        borderColor = if (exitIpInfo?.routedViaTunnel == true) palette.accentSuccess else palette.primaryAccent.copy(alpha = 0.45f),
        frostAlpha = 0.70f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(palette.primaryAccent.copy(alpha = 0.16f))
                        .border(1.dp, palette.primaryAccent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (exitIpInfo != null && exitIpInfo.countryCode.length == 2) {
                        Text(
                            text = NetworkDiagnosticsUtil.countryFlagEmoji(exitIpInfo.countryCode),
                            fontSize = 18.sp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    val headline = when {
                        isChecking -> if (isEn) "Checking public exit IP…" else "در حال بررسی IP و کشور خروجی…"
                        exitIpInfo?.errorMessage != null -> exitIpInfo.errorMessage
                        exitIpInfo != null && exitIpInfo.ip.isNotBlank() -> {
                            val ipDisplay = if (hideAddresses) "•••.•••.•••.•••" else exitIpInfo.ip
                            "$ipDisplay • ${exitIpInfo.countryName.ifBlank { exitIpInfo.countryCode }}"
                        }
                        else -> if (isEn) "Verify Public Exit IP & Route" else "بررسی IP و مسیر خروجی واقعی"
                    }
                    Text(
                        text = headline,
                        color = palette.textPrimary,
                        fontFamily = if (exitIpInfo?.ip?.isNotBlank() == true) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        exitIpInfo != null && exitIpInfo.ip.isNotBlank() -> {
                            val routeLabel = if (exitIpInfo.routedViaTunnel) {
                                if (isEn) "Routed via Xray Tunnel" else "عبور واقعی از تونل Xray"
                            } else {
                                if (isEn) "Direct ISP Route" else "اتصال مستقیم بدون تونل"
                            }
                            listOf(exitIpInfo.city, exitIpInfo.isp, routeLabel)
                                .filter { it.isNotBlank() }
                                .joinToString(" • ")
                        }
                        else -> if (isVpnConnected) {
                            if (isEn) "Tests through active Xray SOCKS tunnel" else "بررسی لوکیشن سرور متصل از داخل تونل Xray"
                        } else {
                            if (isEn) "Check your current ISP IP & country" else "نمایش IP، کشور و ارائه‌دهنده اینترنت فعلی"
                        }
                    }
                    Text(
                        text = subtitle,
                        color = if (exitIpInfo?.routedViaTunnel == true) palette.accentSuccess else palette.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.primaryAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = palette.primaryAccent,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = if (isEn) "Refresh IP" else "بررسی مجدد IP",
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun formatSpeedCompact(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0 B/s"
    val kb = bytesPerSec / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB/s", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB/s", kb)
        else -> "$bytesPerSec B/s"
    }
}
