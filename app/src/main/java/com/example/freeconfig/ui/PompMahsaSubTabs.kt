package com.example.freeconfig.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.VpnRoutingSettings
import com.example.freeconfig.FreeConfigItem
import com.example.freeconfig.NetworkToolsState
import java.util.Locale

@Composable
internal fun MahsaConfigNodeCard(
    item: FreeConfigItem,
    isSelected: Boolean,
    isActiveTunnel: Boolean,
    isTestingPing: Boolean,
    isTestingSpeed: Boolean,
    batchMode: Boolean,
    isCheckedForBatch: Boolean,
    isFa: Boolean,
    onSelect: () -> Unit,
    onToggleBatchCheck: () -> Unit,
    onConnectOrDisconnect: () -> Unit,
    onTestPing: () -> Unit,
    onSpeedTest: () -> Unit,
    onCopyOutboundJson: () -> Unit,
    onDelete: () -> Unit
) {
    NeonGlassCard(
        highlighted = isActiveTunnel || isSelected,
        onClick = { if (batchMode) onToggleBatchCheck() else onSelect() },
        modifier = Modifier.testTag("mahsa_config_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (batchMode) {
                    Checkbox(
                        checked = isCheckedForBatch,
                        onCheckedChange = { onToggleBatchCheck() },
                        colors = CheckboxDefaults.colors(checkedColor = FreeConfigNeonPalette.CyberCyan),
                        modifier = Modifier.testTag("mahsa_batch_check_${item.id}")
                    )
                }
                Text(text = item.flagEmoji, fontSize = 20.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        color = FreeConfigNeonPalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.protocol} • ${item.server}:${item.port} • ${item.sourceLabel}",
                        color = FreeConfigNeonPalette.TextSecondary,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            val pingText = when {
                isTestingPing -> "…"
                item.pingMs > 0L -> "${item.pingMs} ms"
                item.pingMs == 0L -> if (isFa) "تایم‌اوت" else "Timeout"
                else -> "--"
            }
            val pingColor = when {
                isTestingPing -> FreeConfigNeonPalette.CyberCyan
                item.pingMs in 1..450 -> FreeConfigNeonPalette.NeonGreen
                item.pingMs > 450 -> FreeConfigNeonPalette.NeonAmber
                item.pingMs == 0L -> FreeConfigNeonPalette.NeonRed
                else -> FreeConfigNeonPalette.TextMuted
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(pingColor.copy(alpha = 0.16f))
                    .border(0.9.dp, pingColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(text = pingText, color = pingColor, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (item.downloadMbps >= 0.0 || item.uploadMbps >= 0.0) {
            Spacer(modifier = Modifier.height(6.dp))
            val dl = if (item.downloadMbps >= 0.0) String.format(Locale.US, "%.1f", item.downloadMbps) else "--"
            val ul = if (item.uploadMbps >= 0.0) String.format(Locale.US, "%.1f", item.uploadMbps) else "--"
            Text(
                text = "↓ $dl Mbps  •  ↑ $ul Mbps",
                color = FreeConfigNeonPalette.CyberCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Button(
                onClick = onConnectOrDisconnect,
                enabled = item.isSupportedByCore && item.isEnabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActiveTunnel) FreeConfigNeonPalette.NeonRed else FreeConfigNeonPalette.NeonGreen,
                    contentColor = if (isActiveTunnel) Color.White else Color.Black
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1.2f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("mahsa_connect_${item.id}")
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isActiveTunnel) (if (isFa) "قطع" else "Stop") else (if (isFa) "اتصال" else "Connect"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            IconButton(
                onClick = onTestPing,
                enabled = item.isSupportedByCore && !isTestingPing,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("mahsa_ping_${item.id}")
            ) {
                if (isTestingPing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FreeConfigNeonPalette.CyberCyan)
                } else {
                    Icon(Icons.Default.NetworkPing, contentDescription = "Real Ping", tint = FreeConfigNeonPalette.CyberCyan)
                }
            }

            IconButton(
                onClick = onSpeedTest,
                enabled = item.isSupportedByCore && !isTestingSpeed,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("mahsa_speed_${item.id}")
            ) {
                if (isTestingSpeed) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FreeConfigNeonPalette.NeonGreen)
                } else {
                    Icon(Icons.Default.Speed, contentDescription = "UL DL Speed Test", tint = FreeConfigNeonPalette.NeonGreen)
                }
            }

            IconButton(
                onClick = onCopyOutboundJson,
                enabled = item.isSupportedByCore,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("mahsa_json_${item.id}")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy Outbound JSON", tint = FreeConfigNeonPalette.NeonPurple)
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("mahsa_delete_${item.id}")
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Config", tint = FreeConfigNeonPalette.NeonRed)
            }
        }
    }
}

@Composable
internal fun MahsaIpAndWarpTabSection(
    toolsState: NetworkToolsState,
    selectedItem: FreeConfigItem?,
    routingSettings: VpnRoutingSettings,
    isRefreshing: Boolean,
    isFa: Boolean,
    onScanConfigIps: (String) -> Unit,
    onApplyScannedIp: (String) -> Unit,
    onRefreshWarpKeys: () -> Unit,
    onGenerateWarpInWarp: () -> Unit,
    onActivateMasqueWarp: () -> Unit = {}
) {
    var customIpText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Real IP Scanner using Selected Config
        NeonGlassCard(highlighted = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Radar, contentDescription = null, tint = FreeConfigNeonPalette.CyberCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "اسکنر واقعی IP تمیز با کانفیگ (Mahsa v19)" else "Real IP Scanner With Config",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (selectedItem != null) {
                    if (isFa) "کانفیگ الگو: ${selectedItem.name} (${selectedItem.protocol})" else "Template: ${selectedItem.name}"
                } else {
                    if (isFa) "ابتدا کانفیگ‌های مهسا را دریافت کنید تا اسکن با هسته Xray اجرا شود" else "Fetch configs first to run config-backed IP scan"
                },
                color = FreeConfigNeonPalette.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = customIpText,
                onValueChange = { customIpText = it },
                singleLine = true,
                label = { Text(if (isFa) "IP دلخواه (اختیاری، با کاما جدا کنید)" else "Optional Custom IPs", fontSize = 11.sp) },
                placeholder = { Text("162.159.192.1, 188.114.96.1", fontSize = 11.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = FreeConfigNeonPalette.CyberCyan,
                    unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder.copy(alpha = 0.55f),
                    focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                    unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mahsa_custom_ip_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onScanConfigIps(customIpText) },
                enabled = !toolsState.isScanningConfigIps,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FreeConfigNeonPalette.CyberCyan,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("mahsa_scan_config_ip_btn")
            ) {
                if (toolsState.isScanningConfigIps) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isFa) "در حال تست واقعی IPها روی هسته Xray…" else "Scanning IPs with Xray…", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                } else {
                    Icon(Icons.Default.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isFa) "شروع اسکن واقعی IP با کانفیگ ⚡" else "Scan Clean IPs via Config ⚡", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
            }

            if (toolsState.configIpScanResults.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    toolsState.configIpScanResults.forEach { res ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(FreeConfigNeonPalette.CardDark.copy(alpha = 0.7f))
                                .border(0.8.dp, FreeConfigNeonPalette.GlassBorder.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = res.ip, color = FreeConfigNeonPalette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (res.success) "Xray Real Delay: ${res.realDelayMs} ms" else if (isFa) "بدون پاسخ" else "Failed",
                                    color = if (res.success) FreeConfigNeonPalette.NeonGreen else FreeConfigNeonPalette.NeonRed,
                                    fontSize = 10.5.sp
                                )
                            }
                            if (res.success) {
                                OutlinedButton(
                                    onClick = { onApplyScannedIp(res.ip) },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("mahsa_apply_scan_ip_${res.ip}")
                                ) {
                                    Text(if (isFa) "اعمال و پینگ" else "Apply", color = FreeConfigNeonPalette.NeonGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. WARP / MASQUE Internal Key Updater & WARP-in-WARP (WoW)
        NeonGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Key, contentDescription = null, tint = FreeConfigNeonPalette.NeonAmber, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "مدیریت کلید WARP / MASQUE و WARP در WARP" else "WARP / MASQUE Keys & WoW",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            val chainActive = routingSettings.chainOverWarp && routingSettings.warpChainPrivateKey.isNotBlank()
            Text(
                text = if (chainActive) {
                    if (isFa) "کلید فعال: ${routingSettings.warpChainEndpoint}:${routingSettings.warpChainPort} (زنجیره روشن ✓)" else "Active Key: ${routingSettings.warpChainEndpoint}:${routingSettings.warpChainPort}"
                } else {
                    if (isFa) "کلید داخلی WARP ثبت نشده — با دکمه زیر کلید رسمی بسازید" else "No WARP key saved — tap below to register official key"
                },
                color = if (chainActive) FreeConfigNeonPalette.NeonGreen else FreeConfigNeonPalette.TextMuted,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onRefreshWarpKeys,
                enabled = !isRefreshing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FreeConfigNeonPalette.NeonAmber.copy(alpha = 0.22f),
                    contentColor = FreeConfigNeonPalette.NeonAmber
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .border(1.dp, FreeConfigNeonPalette.NeonAmber.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .testTag("mahsa_refresh_warp_key_btn")
            ) {
                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "بروزرسانی واقعی کلید WARP / MASQUE ⚡" else "Update Internal WARP / MASQUE Keys ⚡",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onGenerateWarpInWarp,
                enabled = !isRefreshing,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("mahsa_wow_gen_btn")
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = FreeConfigNeonPalette.NeonPurple, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "ساخت تونل دو لایه واقعی WARP-in-WARP (WoW) 🛡️" else "Generate Dual-Hop WARP-in-WARP (WoW) 🛡️",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onActivateMasqueWarp,
                enabled = !isRefreshing,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("mahsa_masque_stealth_btn")
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = FreeConfigNeonPalette.CyberCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "تست و فعال‌سازی MASQUE / Multi-Port WARP (443/500/894) 🛡️" else "Probe & Enable MASQUE / Multi-Port WARP 🛡️",
                    color = FreeConfigNeonPalette.CyberCyan,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
        }
    }
}

@Composable
internal fun MahsaAntiDpiAndChainTabSection(
    routingSettings: VpnRoutingSettings,
    selectedItem: FreeConfigItem?,
    isFa: Boolean,
    onUpdateRoutingSettings: (VpnRoutingSettings) -> Unit,
    onApplyFragmentPreset: (String, String, String) -> Unit = { _, _, _ -> },
    onCreateServerless: () -> Unit,
    onCreateChainedConfig: (String, Int, String) -> Unit,
    onSaveFullJsonFile: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var hopHost by remember { mutableStateOf("127.0.0.1") }
    var hopPortText by remember { mutableStateOf("1080") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Fragment + Anti-DPI + Hysteria2 AllowInsecure Controls
        NeonGlassCard(highlighted = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = FreeConfigNeonPalette.NeonGreen, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "تنظیمات ضدفیلتر هسته Xray (مهسا v19)" else "Mahsa v19 Anti-DPI Controls",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NeonGlassChip(
                    label = if (isFa) (if (routingSettings.enableFragment) "✓ Fragment (${routingSettings.fragmentPackets})" else "Fragment خاموش") else "Fragment",
                    selected = routingSettings.enableFragment,
                    onClick = { onUpdateRoutingSettings(routingSettings.copy(enableFragment = !routingSettings.enableFragment)) },
                    accentColor = FreeConfigNeonPalette.CyberCyan,
                    modifier = Modifier.testTag("mahsa_v19_toggle_fragment")
                )
                NeonGlassChip(
                    label = if (isFa) (if (routingSettings.blockQuic) "✓ مسدودسازی QUIC" else "QUIC آزاد") else "Block QUIC",
                    selected = routingSettings.blockQuic,
                    onClick = { onUpdateRoutingSettings(routingSettings.copy(blockQuic = !routingSettings.blockQuic)) },
                    accentColor = FreeConfigNeonPalette.NeonPurple,
                    modifier = Modifier.testTag("mahsa_v19_toggle_quic")
                )
                NeonGlassChip(
                    label = if (isFa) (if (routingSettings.bypassIran) "✓ مسیر مستقیم ایران" else "عبور کل ترافیک") else "Direct Iran",
                    selected = routingSettings.bypassIran,
                    onClick = { onUpdateRoutingSettings(routingSettings.copy(bypassIran = !routingSettings.bypassIran)) },
                    accentColor = FreeConfigNeonPalette.NeonMagenta,
                    modifier = Modifier.testTag("mahsa_v19_toggle_iran")
                )
                NeonGlassChip(
                    label = if (isFa) (if (routingSettings.enableFakeDns) "✓ FakeDNS + DoH" else "FakeDNS خاموش") else "FakeDNS",
                    selected = routingSettings.enableFakeDns,
                    onClick = { onUpdateRoutingSettings(routingSettings.copy(enableFakeDns = !routingSettings.enableFakeDns)) },
                    accentColor = FreeConfigNeonPalette.NeonAmber,
                    modifier = Modifier.testTag("mahsa_v19_toggle_fakedns")
                )
                NeonGlassChip(
                    label = if (isFa) (if (routingSettings.allowInsecureGlobal) "✓ Hy2 / TLS نامعتبر مجاز" else "گواهی سخت‌گیرانه TLS") else "Allow Insecure TLS",
                    selected = routingSettings.allowInsecureGlobal,
                    onClick = { onUpdateRoutingSettings(routingSettings.copy(allowInsecureGlobal = !routingSettings.allowInsecureGlobal)) },
                    accentColor = FreeConfigNeonPalette.NeonGreen,
                    modifier = Modifier.testTag("mahsa_v19_toggle_insecure")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("1-3 • 20-60", "1-3", "20-60") to "5-15",
                    Triple("tlshello • 10-20", "tlshello", "10-20") to "10-20",
                    Triple("1-1 • 10-25", "1-1", "10-25") to "5-10"
                ).forEach { (cfg, interval) ->
                    val (label, packets, length) = cfg
                    NeonGlassChip(
                        label = label,
                        selected = routingSettings.enableFragment &&
                            routingSettings.fragmentPackets == packets &&
                            routingSettings.fragmentLength == length,
                        onClick = { onApplyFragmentPreset(packets, length, interval) },
                        accentColor = FreeConfigNeonPalette.CyberCyan
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onCreateServerless,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FreeConfigNeonPalette.NeonGreen,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("mahsa_v19_create_serverless_btn")
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "ساخت سرورلس مهسا (TLS Fragment مستقیم بدون سرور) ⚡" else "Create Serverless TLS Fragment Config ⚡",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
        }

        // 2. Chained Config & Psiphon / Tor Bridge Builder
        NeonGlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Link, contentDescription = null, tint = FreeConfigNeonPalette.NeonMagenta, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "ساخت زنجیره (Chain روی Psiphon / Tor / WARP)" else "Chained Config & Psiphon/Tor Hop",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (selectedItem != null) {
                    if (isFa) "کانفیگ دوم (خروجی نهایی): ${selectedItem.name}" else "Exit Config: ${selectedItem.name}"
                } else {
                    if (isFa) "یک کانفیگ VLESS / VMess / Trojan از لیست مهسا انتخاب کنید" else "Select a base VLESS/VMess/Trojan config"
                },
                color = FreeConfigNeonPalette.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = hopHost,
                    onValueChange = { hopHost = it },
                    singleLine = true,
                    label = { Text("Bridge Host", fontSize = 10.5.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FreeConfigNeonPalette.NeonMagenta,
                        unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder,
                        focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                        unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                    ),
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = hopPortText,
                    onValueChange = { hopPortText = it },
                    singleLine = true,
                    label = { Text("Port", fontSize = 10.5.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FreeConfigNeonPalette.NeonMagenta,
                        unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder,
                        focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                        unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                    ),
                    modifier = Modifier.weight(0.8f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NeonGlassChip(
                    label = "Psiphon :1080",
                    selected = hopPortText == "1080",
                    onClick = {
                        hopHost = "127.0.0.1"
                        hopPortText = "1080"
                        val launch = context.packageManager.getLaunchIntentForPackage("com.psiphon3")
                            ?: context.packageManager.getLaunchIntentForPackage("com.psiphon3.subscription")
                        if (launch != null) {
                            launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(launch) }
                        }
                    },
                    accentColor = FreeConfigNeonPalette.CyberCyan,
                    modifier = Modifier.weight(1f).testTag("mahsa_launch_psiphon_btn")
                )
                NeonGlassChip(
                    label = "Tor Orbot :9050",
                    selected = hopPortText == "9050",
                    onClick = {
                        hopHost = "127.0.0.1"
                        hopPortText = "9050"
                        val launch = context.packageManager.getLaunchIntentForPackage("org.torproject.android")
                        if (launch != null) {
                            launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(launch) }
                        }
                    },
                    accentColor = FreeConfigNeonPalette.NeonPurple,
                    modifier = Modifier.weight(1f).testTag("mahsa_launch_tor_btn")
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    val p = hopPortText.toIntOrNull()?.coerceIn(1, 65535) ?: 1080
                    val lbl = if (p == 9050 || p == 9150) "Tor" else "Psiphon"
                    onCreateChainedConfig(hopHost.trim().ifBlank { "127.0.0.1" }, p, lbl)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = FreeConfigNeonPalette.NeonMagenta,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("mahsa_v19_create_chain_btn")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "ساخت کانفیگ زنجیره‌ای واقعی (dialerProxy) ⛓️" else "Build Real Chained Config ⛓️",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSaveFullJsonFile,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("mahsa_v19_save_json_btn")
            ) {
                Icon(Icons.Default.SaveAlt, contentDescription = null, tint = FreeConfigNeonPalette.CyberCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isFa) "ذخیره فایل کامل Xray JSON (بدون دسترسی Storage)" else "Save Full Xray JSON File",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
