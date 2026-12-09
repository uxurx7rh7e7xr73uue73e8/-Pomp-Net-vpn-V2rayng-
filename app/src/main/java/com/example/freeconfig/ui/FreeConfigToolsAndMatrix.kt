package com.example.freeconfig.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.freeconfig.FreeConfigItem
import com.example.freeconfig.NetworkToolsState
import com.example.freeconfig.ProtocolSupportInfo
import com.example.freeconfig.SingleDiagnosticResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object FreeConfigNeonPalette {
    val DeepBlack = Color(0xFF06060B)
    val CardDark = Color(0xFF100C1D)
    val CardElevated = Color(0xFF19122E)
    val NeonPurple = Color(0xFFA855F7)
    val NeonViolet = Color(0xFF7C3AED)
    val NeonMagenta = Color(0xFFD946EF)
    val CyberCyan = Color(0xFF22D3EE)
    val NeonGreen = Color(0xFF10B981)
    val NeonAmber = Color(0xFFF59E0B)
    val NeonRed = Color(0xFFEF4444)
    val TextPrimary = Color(0xFFF8F7FF)
    val TextSecondary = Color(0xFFC4B5FD)
    val TextMuted = Color(0xFF94A3B8)
    val GlassBorder = Color(0xFF6D28D9)
}

@Composable
internal fun NeonGlassCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val borderBrush = Brush.linearGradient(
        if (highlighted) {
            listOf(
                FreeConfigNeonPalette.NeonMagenta.copy(alpha = 0.90f),
                FreeConfigNeonPalette.NeonPurple.copy(alpha = 0.85f),
                FreeConfigNeonPalette.CyberCyan.copy(alpha = 0.70f)
            )
        } else {
            listOf(
                FreeConfigNeonPalette.NeonPurple.copy(alpha = 0.42f),
                FreeConfigNeonPalette.NeonViolet.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.10f)
            )
        }
    )
    val bgBrush = Brush.verticalGradient(
        listOf(
            FreeConfigNeonPalette.CardElevated.copy(alpha = if (highlighted) 0.90f else 0.76f),
            FreeConfigNeonPalette.CardDark.copy(alpha = 0.92f)
        )
    )
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush)
            .border(if (highlighted) 1.4.dp else 1.dp, borderBrush, shape)
            .then(clickMod)
            .padding(14.dp),
        content = content
    )
}

@Composable
internal fun NeonGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = FreeConfigNeonPalette.NeonPurple
) {
    val shape = RoundedCornerShape(14.dp)
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.02f else 1f,
        animationSpec = spring(),
        label = "chipScale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .background(
                if (selected) {
                    Brush.horizontalGradient(
                        listOf(accentColor.copy(alpha = 0.38f), FreeConfigNeonPalette.NeonMagenta.copy(alpha = 0.28f))
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(
                            FreeConfigNeonPalette.CardElevated.copy(alpha = 0.65f),
                            FreeConfigNeonPalette.CardDark.copy(alpha = 0.75f)
                        )
                    )
                }
            )
            .border(
                width = if (selected) 1.3.dp else 0.9.dp,
                color = if (selected) accentColor else FreeConfigNeonPalette.GlassBorder.copy(alpha = 0.45f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) FreeConfigNeonPalette.TextPrimary else FreeConfigNeonPalette.TextSecondary,
            fontSize = if (scale > 1.01f) 12.sp else 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun formatTimeLabel(timeMs: Long, isFa: Boolean): String {
    if (timeMs <= 0L) return if (isFa) "هرگز" else "Never"
    val fmt = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    return fmt.format(Date(timeMs))
}

@Composable
internal fun NetworkToolsTabSection(
    toolsState: NetworkToolsState,
    selectedItem: FreeConfigItem?,
    isFa: Boolean,
    onUpdateHostPort: (String, String) -> Unit,
    onRunPing: () -> Unit,
    onRunTcp: () -> Unit,
    onRunDns: () -> Unit,
    onRunHttp: () -> Unit,
    onRunIpLookup: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onCheckSelectedHealth: (FreeConfigItem) -> Unit,
    onScanCleanIps: () -> Unit = {},
    onApplyCleanIp: (String) -> Unit = {},
    onProbeServices: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Target Host / Port card
        NeonGlassCard(highlighted = false) {
            Text(
                text = if (isFa) "تنظیم هدف تست شبکه (Host / Port)" else "Network Diagnostic Target",
                color = FreeConfigNeonPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isFa) {
                    "تمام تست‌ها به‌صورت واقعی روی سوکت، DNS، HTTPS و هسته Xray اجرا می‌شوند."
                } else {
                    "All tests run real socket, DNS, HTTPS, and Xray measurements."
                },
                color = FreeConfigNeonPalette.TextMuted,
                fontSize = 11.5.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = toolsState.targetHostInput,
                    onValueChange = { onUpdateHostPort(it, toolsState.targetPortInput) },
                    label = { Text(if (isFa) "هاست / IP" else "Host / IP", fontSize = 11.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FreeConfigNeonPalette.NeonPurple,
                        unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder.copy(alpha = 0.6f),
                        focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                        unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                    ),
                    modifier = Modifier
                        .weight(2f)
                        .testTag("tools_target_host_input")
                )
                OutlinedTextField(
                    value = toolsState.targetPortInput,
                    onValueChange = { onUpdateHostPort(toolsState.targetHostInput, it.filter { ch -> ch.isDigit() }) },
                    label = { Text(if (isFa) "پورت" else "Port", fontSize = 11.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FreeConfigNeonPalette.NeonPurple,
                        unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder.copy(alpha = 0.6f),
                        focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                        unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tools_target_port_input")
                )
            }
        }

        // Selected Config Health Report
        NeonGlassCard(highlighted = selectedItem != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.HealthAndSafety,
                            contentDescription = "Health Check",
                            tint = FreeConfigNeonPalette.NeonMagenta,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFa) "بررسی سلامت واقعی کانفیگ" else "Real Config Health Check",
                            color = FreeConfigNeonPalette.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (selectedItem != null) {
                            "${selectedItem.flagEmoji} ${selectedItem.name} (${selectedItem.protocol})"
                        } else if (isFa) {
                            "هیچ کانفیگی انتخاب نشده است"
                        } else {
                            "No config selected"
                        },
                        color = FreeConfigNeonPalette.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Button(
                    onClick = { if (selectedItem != null) onCheckSelectedHealth(selectedItem) },
                    enabled = selectedItem != null && toolsState.configHealth?.isRunning != true,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FreeConfigNeonPalette.NeonViolet,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tool_health_check_btn")
                ) {
                    Text(if (isFa) "بررسی" else "Check", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            AnimatedVisibility(visible = toolsState.configHealth != null) {
                toolsState.configHealth?.let { report ->
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        val statusColor = when {
                            report.isRunning -> FreeConfigNeonPalette.NeonPurple
                            report.isHealthy -> FreeConfigNeonPalette.NeonGreen
                            else -> FreeConfigNeonPalette.NeonRed
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(statusColor.copy(alpha = 0.14f))
                                .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = report.diagnosticMessage,
                                    color = FreeConfigNeonPalette.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "TCP: ${if (report.tcpReachableMs > 0) "${report.tcpReachableMs} ms" else "Fail"}  •  Xray Delay: ${if (report.xrayRealDelayMs > 0) "${report.xrayRealDelayMs} ms" else "Fail"}",
                                    color = FreeConfigNeonPalette.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Real Speed Test (Download & Upload)
        NeonGlassCard(highlighted = toolsState.speedTest.isRunning) {
            val st = toolsState.speedTest
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = "Speed Test",
                        tint = FreeConfigNeonPalette.CyberCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isFa) "تست سرعت واقعی دانلود و آپلود" else "Real Download & Upload Speed Test",
                            color = FreeConfigNeonPalette.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (st.stageLabel.isNotBlank()) st.stageLabel else if (isFa) "انتقال واقعی داده با سرور Cloudflare Edge" else "Real data transfer via Cloudflare Edge",
                            color = FreeConfigNeonPalette.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                Button(
                    onClick = onRunSpeedTest,
                    enabled = !st.isRunning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FreeConfigNeonPalette.NeonPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tool_speed_test_btn")
                ) {
                    if (st.isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(if (isFa) "شروع تست" else "Run", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (st.downloadMbps >= 0.0 || st.uploadMbps >= 0.0 || !st.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeedMetricPill(
                        label = if (isFa) "دانلود واقعی" else "Download",
                        value = if (st.downloadMbps >= 0.0) String.format(Locale.US, "%.2f Mbps", st.downloadMbps) else "--",
                        accent = FreeConfigNeonPalette.NeonGreen,
                        modifier = Modifier.weight(1f)
                    )
                    SpeedMetricPill(
                        label = if (isFa) "آپلود واقعی" else "Upload",
                        value = if (st.uploadMbps >= 0.0) String.format(Locale.US, "%.2f Mbps", st.uploadMbps) else "--",
                        accent = FreeConfigNeonPalette.CyberCyan,
                        modifier = Modifier.weight(1f)
                    )
                }
                st.errorMessage?.let { err ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = err, color = FreeConfigNeonPalette.NeonRed, fontSize = 11.sp)
                }
            }
        }

        // Independent Tools Grid (Ping, TCP, DNS, HTTPS)
        DiagnosticToolRowCard(
            icon = Icons.Default.NetworkPing,
            result = toolsState.pingTest,
            buttonText = if (isFa) "تست پینگ" else "Ping Test",
            tag = "tool_ping_btn",
            onRun = onRunPing
        )
        DiagnosticToolRowCard(
            icon = Icons.Default.Lan,
            result = toolsState.tcpTest,
            buttonText = if (isFa) "تست TCP" else "TCP Test",
            tag = "tool_tcp_btn",
            onRun = onRunTcp
        )
        DiagnosticToolRowCard(
            icon = Icons.Default.Dns,
            result = toolsState.dnsTest,
            buttonText = if (isFa) "تست DNS" else "DNS Test",
            tag = "tool_dns_btn",
            onRun = onRunDns
        )
        DiagnosticToolRowCard(
            icon = Icons.Default.Http,
            result = toolsState.httpTest,
            buttonText = if (isFa) "تست HTTP" else "HTTP Test",
            tag = "tool_http_btn",
            onRun = onRunHttp
        )

        // Exit IP Lookup
        NeonGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = "IP Lookup",
                        tint = FreeConfigNeonPalette.NeonPurple,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isFa) "بررسی IP خروجی (IP Lookup)" else "Exit IP Lookup",
                            color = FreeConfigNeonPalette.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        val ip = toolsState.ipLookup
                        Text(
                            text = if (ip != null && ip.ip.isNotBlank() && ip.ip != "نامشخص") {
                                val cc = ip.countryCode.trim().uppercase(Locale.US)
                                val flag = if (cc.length == 2 && cc.all { it in 'A'..'Z' }) {
                                    val f1 = Character.codePointAt(cc, 0) - 0x41 + 0x1F1E6
                                    val f2 = Character.codePointAt(cc, 1) - 0x41 + 0x1F1E6
                                    String(Character.toChars(f1)) + String(Character.toChars(f2))
                                } else "🌐"
                                "$flag ${ip.ip} • ${ip.countryName} (${ip.city}) • ${ip.isp}"
                            } else {
                                ip?.errorMessage ?: ip?.isp?.ifBlank { null } ?: if (isFa) "نمایش IP واقعی و موقعیت جغرافیایی" else "Query real exit IP & GeoIP"
                            },
                            color = FreeConfigNeonPalette.TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRunIpLookup,
                    enabled = !toolsState.isIpLookupRunning,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tool_ip_lookup_btn")
                ) {
                    if (toolsState.isIpLookupRunning) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(if (isFa) "استعلام IP" else "Lookup", color = FreeConfigNeonPalette.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        // Clean Cloudflare Anycast IP Scanner
        NeonGlassCard(highlighted = toolsState.cleanIpResults.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFa) "اسکنر آی‌پی تمیز کلودفلر (Clean IP)" else "Cloudflare Clean IP Scanner",
                        color = FreeConfigNeonPalette.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isFa) "تست پینگ واقعی نودهای Anycast و اعمال روی کانفیگ‌ها" else "Benchmark real Anycast IPs & apply to WS/WARP configs",
                        color = FreeConfigNeonPalette.TextMuted,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = onScanCleanIps,
                    enabled = !toolsState.isScanningCleanIps,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FreeConfigNeonPalette.NeonViolet,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tool_clean_ip_scan_btn")
                ) {
                    if (toolsState.isScanningCleanIps) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(if (isFa) "اسکن Clean IP" else "Scan", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (toolsState.cleanIpResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                toolsState.cleanIpResults.take(4).forEach { clean ->
                    val ok = clean.latencyMs > 0L
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(FreeConfigNeonPalette.CardDark.copy(alpha = 0.7f))
                            .border(0.8.dp, FreeConfigNeonPalette.GlassBorder.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${clean.ip}  •  ${if (ok) "${clean.latencyMs} ms" else "Fail"}",
                            color = if (ok) FreeConfigNeonPalette.NeonGreen else FreeConfigNeonPalette.NeonRed,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (ok) {
                            OutlinedButton(
                                onClick = { onApplyCleanIp(clean.ip) },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            ) {
                                Text(if (isFa) "اعمال" else "Apply", color = FreeConfigNeonPalette.CyberCyan, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Global Services Reachability Probe (YouTube / Telegram / Google / Cloudflare / GitHub)
        NeonGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isFa) "تست دسترسی سرویس‌های جهانی (YouTube • Telegram)" else "Global Service Reachability",
                        color = FreeConfigNeonPalette.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isFa) "بررسی واقعی باز بودن سرویس‌ها از طریق اتصال فعلی" else "Measure real HTTP/TLS reachability of global services",
                        color = FreeConfigNeonPalette.TextMuted,
                        fontSize = 11.sp
                    )
                }
                OutlinedButton(
                    onClick = onProbeServices,
                    enabled = !toolsState.isProbingServices,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("tool_probe_services_btn")
                ) {
                    if (toolsState.isProbingServices) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text(if (isFa) "تست سرویس‌ها" else "Probe", color = FreeConfigNeonPalette.TextPrimary, fontSize = 11.5.sp)
                    }
                }
            }
            if (toolsState.serviceProbeResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    toolsState.serviceProbeResults.forEach { svc ->
                        val ok = svc.latencyMs > 0L
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(svc.label, color = FreeConfigNeonPalette.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (ok) "${svc.latencyMs} ms ✓" else "مسدود / تایم‌اوت",
                                color = if (ok) FreeConfigNeonPalette.NeonGreen else FreeConfigNeonPalette.NeonRed,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Column {
            Text(text = label, color = FreeConfigNeonPalette.TextMuted, fontSize = 10.5.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = value, color = accent, fontSize = 15.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun DiagnosticToolRowCard(
    icon: ImageVector,
    result: SingleDiagnosticResult,
    buttonText: String,
    tag: String,
    onRun: () -> Unit
) {
    NeonGlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                val badgeColor = when (result.success) {
                    true -> FreeConfigNeonPalette.NeonGreen
                    false -> FreeConfigNeonPalette.NeonRed
                    null -> FreeConfigNeonPalette.NeonPurple
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeColor.copy(alpha = 0.16f))
                        .border(1.dp, badgeColor.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(imageVector = icon, contentDescription = result.title, tint = badgeColor, modifier = Modifier.size(19.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = result.title,
                        color = FreeConfigNeonPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = result.summary,
                        color = badgeColor,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (result.details.isNotBlank()) {
                        Text(
                            text = result.details,
                            color = FreeConfigNeonPalette.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = onRun,
                enabled = !result.isRunning,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag(tag)
            ) {
                if (result.isRunning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(buttonText, color = FreeConfigNeonPalette.TextPrimary, fontSize = 11.5.sp)
                }
            }
        }
    }
}

@Composable
internal fun ProtocolMatrixTabSection(
    protocolMatrix: List<ProtocolSupportInfo>,
    isFa: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NeonGlassCard(highlighted = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "Core Compatibility",
                    tint = FreeConfigNeonPalette.CyberCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isFa) "جدول سازگاری واقعی پروتکل‌ها با هسته Xray-core v26" else "Real Xray-core v26 Protocol Compatibility",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isFa) {
                    "فقط پروتکل‌هایی که واقعاً در هسته Xray-core v26 پیاده‌سازی شده‌اند فعال نمایش داده می‌شوند. پروتکل‌های نیازمند هسته مجزا (مانند TUIC) صادقانه غیرفعال هستند."
                } else {
                    "Only protocols genuinely supported in Xray-core v26 are enabled. Protocols requiring external cores (like TUIC) are honestly marked unsupported."
                },
                color = FreeConfigNeonPalette.TextMuted,
                fontSize = 11.5.sp
            )
        }

        protocolMatrix.forEach { proto ->
            val accent = if (proto.supportedByCore) FreeConfigNeonPalette.NeonGreen else FreeConfigNeonPalette.NeonRed
            NeonGlassCard(
                highlighted = false,
                modifier = Modifier.testTag("proto_card_${proto.protocolId}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = if (proto.supportedByCore) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                            contentDescription = proto.displayName,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = proto.displayName,
                                color = FreeConfigNeonPalette.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = proto.transportDetails,
                                color = FreeConfigNeonPalette.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (proto.supportedByCore) {
                                    if (isFa) "پشتیبانی واقعی" else "Supported"
                                } else {
                                    if (isFa) "غیرفعال (هسته دیگر)" else "Unsupported"
                                },
                                color = accent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isFa) proto.statusNoteFa else proto.statusNoteEn,
                    color = FreeConfigNeonPalette.TextMuted,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}
