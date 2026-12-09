package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ExitIpInfo
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.ui.components.ConnectionQualityCard
import com.example.ui.components.ExitIpVerifierCard
import com.example.ui.components.GlassCard
import com.example.ui.components.LiveSpeedGraphCard
import com.example.ui.components.SpeedSample
import com.example.ui.components.ThemeSelectorComponent
import com.example.ui.components.VisualPingIndicatorCard
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.PompStrings
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.PompColors
import com.example.vpn.ConnectionQualityResult
import java.util.Locale

/**
 * Dedicated Live Statistics, Telemetry, Diagnostics, Exit IP & Global Pro Features tab (آمار و گزارش زنده).
 */
@Composable
fun StatsScreen(
    sessionState: VpnSessionState,
    selectedServer: ServerConfig?,
    allServers: List<ServerConfig>,
    routingSettings: VpnRoutingSettings,
    qualityResult: ConnectionQualityResult,
    activeColorTheme: AppColorTheme,
    isTestingSelectedPing: Boolean,
    pingHistory: List<Long>,
    speedHistory: List<SpeedSample>,
    exitIpInfo: ExitIpInfo?,
    isCheckingExitIp: Boolean,
    hideServerAddresses: Boolean,
    autoFailoverEnabled: Boolean,
    onToggleAutoFailover: (Boolean) -> Unit,
    onExportHealthyConfigs: () -> String,
    onSelectColorTheme: (AppColorTheme) -> Unit,
    onRunQualityTest: () -> Unit,
    onTestSelectedPing: () -> Unit,
    onCheckExitIp: () -> Unit,
    onSwitchNextFastest: () -> Unit,
    onOpenThemePicker: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val palette = PompColors.current
    val strings = PompStrings.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    val isConnected = sessionState.status == VpnStatus.CONNECTED
    val displayedPing = when {
        isConnected && sessionState.stats.pingMs > 0L -> sessionState.stats.pingMs
        selectedServer != null -> selectedServer.lastLatency
        else -> -1L
    }

    val healthyCount = remember(allServers) { allServers.count { it.lastLatency > 0L } }
    var cardCopied by remember { mutableStateOf(false) }
    var communityExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("stats_screen_root"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. LIVE TELEMETRY & ENGINE HEADER
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                borderColor = if (isConnected) palette.accentSuccess else palette.primaryAccent,
                frostAlpha = 0.82f,
                animatedShimmer = true
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.primaryAccent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Speed,
                                    contentDescription = strings.liveTunnelStats,
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.liveTunnelStats,
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = if (isEn) {
                                        "Live Xray Engine • $healthyCount / ${allServers.size} Online Nodes"
                                    } else {
                                        "پایش زنده هسته Xray • $healthyCount از ${allServers.size} سرور آنلاین"
                                    },
                                    color = palette.primaryGlow,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isConnected) palette.accentSuccess.copy(alpha = 0.18f)
                                    else palette.bgCardElevated.copy(alpha = 0.7f)
                                )
                                .border(
                                    1.dp,
                                    if (isConnected) palette.accentSuccess else palette.borderSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (isConnected) "ONLINE" else "STANDBY",
                                color = if (isConnected) palette.accentSuccess else palette.textMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    if (selectedServer != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.bgCardElevated.copy(alpha = 0.65f))
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedServer.name,
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${selectedServer.protocol} • ${selectedServer.transport.uppercase()} • ${selectedServer.tlsSettings.uppercase()} • SOCKS5 :${routingSettings.localSocksPort}",
                                    color = palette.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.primaryAccent.copy(alpha = 0.18f))
                                    .clickable { onSwitchNextFastest() }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isEn) "Next Fast" else "سرور بعدی",
                                    color = palette.primaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. LIVE KPI STATS GRID (Ping, Duration, Download, Upload)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatBox(
                    modifier = Modifier.weight(1f),
                    title = strings.realPingLatency,
                    value = if (displayedPing > 0) "$displayedPing ms" else "—",
                    subValue = if (routingSettings.enableMux) "Mux ON" else "Direct",
                    icon = Icons.Default.Speed,
                    iconTint = palette.primaryAccent
                )
                StatBox(
                    modifier = Modifier.weight(1f),
                    title = strings.sessionDuration,
                    value = formatStatsDuration(sessionState.stats.sessionDurationSeconds),
                    subValue = if (routingSettings.enableFragment) "DPI Fragment ON" else "Standard",
                    icon = Icons.Default.Timer,
                    iconTint = palette.violetAccent
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatBox(
                    modifier = Modifier.weight(1f),
                    title = strings.downloadLabel,
                    value = formatStatsBytes(sessionState.stats.downloadBytes),
                    subValue = if (isConnected && sessionState.stats.downloadSpeedBps > 0) "${formatStatsBytes(sessionState.stats.downloadSpeedBps)}/s" else "0 B/s",
                    icon = Icons.Default.ArrowDownward,
                    iconTint = palette.accentSuccess
                )
                StatBox(
                    modifier = Modifier.weight(1f),
                    title = strings.uploadLabel,
                    value = formatStatsBytes(sessionState.stats.uploadBytes),
                    subValue = if (isConnected && sessionState.stats.uploadSpeedBps > 0) "${formatStatsBytes(sessionState.stats.uploadSpeedBps)}/s" else "0 B/s",
                    icon = Icons.Default.ArrowUpward,
                    iconTint = palette.primaryGlow
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3. LIVE SPEED GRAPH & REAL PING SPARKLINE
            LiveSpeedGraphCard(
                samples = speedHistory,
                currentDownloadBps = sessionState.stats.downloadSpeedBps,
                currentUploadBps = sessionState.stats.uploadSpeedBps,
                isConnected = isConnected
            )

            Spacer(modifier = Modifier.height(10.dp))

            VisualPingIndicatorCard(
                pingMs = displayedPing,
                selectedServer = selectedServer,
                pingHistory = pingHistory,
                isTestingPing = isTestingSelectedPing,
                onTapTestPing = onTestSelectedPing
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 4. WORLD-CLASS V2RAY PRO CONTROLS (Smart Failover + Healthy Node Export)
            GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("pro_watchdog_card"),
                shape = RoundedCornerShape(18.dp),
                borderColor = palette.secondaryAccent.copy(alpha = 0.65f),
                frostAlpha = 0.80f
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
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
                                    .background(palette.secondaryAccent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = palette.secondaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (isEn) "Smart Auto-Failover Watchdog" else "سوئیچ خودکار هوشمند هنگام قطعی",
                                    color = palette.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = if (isEn) "Auto-jumps to lowest-ping backup node on timeout" else "انتقال خودکار به سریع‌ترین سرور سالم هنگام تایم‌اوت پینگ",
                                    color = palette.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        Switch(
                            checked = autoFailoverEnabled,
                            onCheckedChange = onToggleAutoFailover,
                            modifier = Modifier.testTag("stats_failover_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimaryAccent,
                                checkedTrackColor = palette.primaryAccent
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.primaryAccent.copy(alpha = 0.18f))
                                .border(1.dp, palette.primaryAccent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .clickable {
                                    val exported = onExportHealthyConfigs()
                                    if (exported.isBlank()) {
                                        Toast.makeText(
                                            context,
                                            if (isEn) "No healthy configs to copy yet" else "ابتدا سرورها را پینگ بگیرید یا کانفیگ اضافه کنید",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        clipboardManager.setText(AnnotatedString(exported))
                                        val count = exported.lines().size
                                        Toast.makeText(
                                            context,
                                            if (isEn) "Copied $count healthy configs ✓" else "$count کانفیگ سالم در کلیپ‌بورد کپی شد ✓",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .testTag("export_healthy_configs_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isEn) "Copy Healthy Nodes" else "کپی سرورهای سالم",
                                    color = palette.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.accentSuccess.copy(alpha = 0.18f))
                                .border(1.dp, palette.accentSuccess.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .clickable { onCheckExitIp() }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = palette.accentSuccess,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isEn) "Verify Exit IP" else "تأیید آی‌پی خروجی",
                                    color = palette.textPrimary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 5. EXIT IP VERIFIER & THROUGHPUT QUALITY SUITE
            ExitIpVerifierCard(
                exitIpInfo = exitIpInfo,
                isChecking = isCheckingExitIp,
                isVpnConnected = isConnected,
                hideAddresses = hideServerAddresses,
                onCheckExitIp = onCheckExitIp
            )

            Spacer(modifier = Modifier.height(10.dp))

            ConnectionQualityCard(
                qualityResult = qualityResult,
                selectedServerName = selectedServer?.name,
                onRunQualityTest = onRunQualityTest
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 6. QUICK THEME ENGINE
            ThemeSelectorComponent(
                currentTheme = activeColorTheme,
                onSelectTheme = onSelectColorTheme,
                compact = true,
                onOpenFullGallery = onOpenThemePicker
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 7. DEDICATED VIP CONFIGS (@NovaTunneli)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                borderColor = palette.primaryAccent,
                borderWidth = 1.4.dp,
                frostAlpha = 0.78f
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(palette.primaryAccent, palette.deepAccent))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = strings.vipCardTitle,
                                    tint = palette.onPrimaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.vipCardTitle,
                                    color = palette.textPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = strings.vipCardSubtitle,
                                    color = palette.primaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.accentSuccess.copy(alpha = 0.2f))
                                .border(1.dp, palette.accentSuccess.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "VIP",
                                color = palette.accentSuccess,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = strings.vipCardDesc,
                        color = palette.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.horizontalGradient(listOf(palette.primaryAccent, palette.secondaryAccent)))
                                .clickable { openStatsTelegram(context, "NovaTunneli") }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("buy_private_config_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = strings.vipBuyCta,
                                    tint = palette.onPrimaryAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.vipBuyCta,
                                    color = palette.onPrimaryAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (palette.isLight) palette.bgCardElevated.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, palette.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                .clickable {
                                    clipboardManager.setText(AnnotatedString("@NovaTunneli"))
                                    Toast.makeText(
                                        context,
                                        if (isEn) "@NovaTunneli copied ✓" else "آیدی @NovaTunneli کپی شد ✓",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("copy_vip_id_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "@NovaTunneli",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 8. DONATION & OFFICIAL COMMUNITY HUB
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                borderColor = palette.secondaryAccent,
                frostAlpha = 0.76f
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { communityExpanded = !communityExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Brush.radialGradient(listOf(palette.secondaryAccent, palette.deepAccent))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.donationTitle,
                                    color = palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = if (isEn) "Official Telegram & Support Hub" else "حمایت مالی و کانال‌های رسمی تلگرام",
                                    color = palette.secondaryAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Icon(
                            imageVector = if (communityExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = palette.textSecondary
                        )
                    }

                    AnimatedVisibility(visible = communityExpanded) {
                        Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (palette.isLight) palette.bgCardElevated.copy(alpha = 0.78f) else Color.Black.copy(alpha = 0.42f))
                                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                    .padding(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.CreditCard,
                                                contentDescription = null,
                                                tint = palette.primaryAccent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(text = strings.donationCardLabel, color = palette.textMuted, fontSize = 10.sp)
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        androidx.compose.runtime.CompositionLocalProvider(
                                            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(text = "6280", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                                Text(text = " - ", color = palette.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                Text(text = "2313", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                                Text(text = " - ", color = palette.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                Text(text = "1160", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                                Text(text = " - ", color = palette.primaryAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                                Text(text = "5819", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
                                            }
                                        }
                                        Text(
                                            text = strings.donationOwner,
                                            color = palette.primaryAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (cardCopied) palette.accentSuccess else palette.primaryAccent)
                                            .clickable {
                                                clipboardManager.setText(AnnotatedString("6280231311605819"))
                                                cardCopied = true
                                                Toast.makeText(
                                                    context,
                                                    if (isEn) "Card number copied ✓" else "شماره کارت آقای محمدی کپی شد ✓",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (cardCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                                                contentDescription = null,
                                                tint = palette.onPrimaryAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (cardCopied) strings.copiedCardBtn else strings.copyCardBtn,
                                                color = palette.onPrimaryAccent,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatsTelegramButton(
                                    modifier = Modifier.weight(1f),
                                    title = if (isEn) "Group 1" else "گپ تلگرام ۱",
                                    handle = "@pompnett",
                                    color = palette.primaryAccent,
                                    onClick = { openStatsTelegram(context, "pompnett") }
                                )
                                StatsTelegramButton(
                                    modifier = Modifier.weight(1f),
                                    title = if (isEn) "Group 2" else "گپ تلگرام ۲",
                                    handle = "@pompnet2",
                                    color = palette.primaryAccent,
                                    onClick = { openStatsTelegram(context, "pompnet2") }
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatsTelegramButton(
                                    modifier = Modifier.weight(1f),
                                    title = if (isEn) "Channel 1" else "کانال رسمی ۱",
                                    handle = "@pompnet",
                                    color = palette.secondaryAccent,
                                    onClick = { openStatsTelegram(context, "pompnet") }
                                )
                                StatsTelegramButton(
                                    modifier = Modifier.weight(1f),
                                    title = if (isEn) "Channel 2" else "کانال رسمی ۲",
                                    handle = "@polpnet",
                                    color = palette.secondaryAccent,
                                    onClick = { openStatsTelegram(context, "polpnet") }
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            StatsTelegramButton(
                                modifier = Modifier.fillMaxWidth(),
                                title = if (isEn) "Direct Admin Support" else "پشتیبانی مستقیم ادمین و راهنما",
                                handle = "@NovaTunneli",
                                color = palette.accentSuccess,
                                isSupport = true,
                                onClick = { openStatsTelegram(context, "NovaTunneli") }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
private fun StatsTelegramButton(
    modifier: Modifier = Modifier,
    title: String,
    handle: String,
    color: Color,
    isSupport: Boolean = false,
    onClick: () -> Unit
) {
    val btnPalette = PompColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.1.dp, color.copy(alpha = 0.52f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isSupport) Icons.Default.HeadsetMic else Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Column {
                    Text(
                        text = title,
                        color = btnPalette.textPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = handle,
                        color = color,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = color.copy(alpha = 0.8f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private fun openStatsTelegram(context: Context, handle: String) {
    val cleanHandle = handle.removePrefix("@")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=$cleanHandle")))
    } catch (e: Exception) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$cleanHandle")))
        } catch (ignored: Exception) {
            Toast.makeText(context, "Telegram: @$cleanHandle", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun formatStatsBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

private fun formatStatsDuration(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
