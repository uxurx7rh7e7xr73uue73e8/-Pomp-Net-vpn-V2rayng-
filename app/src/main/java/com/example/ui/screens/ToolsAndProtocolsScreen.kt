package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.ui.components.GlassCard
import com.example.ui.theme.PompColors
import com.example.vpn.LatencyTester
import kotlinx.coroutines.launch

data class DnsPreset(
    val title: String,
    val description: String,
    val primary: String,
    val secondary: String,
    val tag: String
)

@Composable
fun ToolsAndProtocolsScreen(
    routingSettings: VpnRoutingSettings,
    isFetchingFreeConfigs: Boolean = false,
    onSaveSettings: (VpnRoutingSettings) -> Unit,
    onAddServer: (ServerConfig) -> Unit,
    onGenerateWarpConfig: () -> Unit = {},
    onGenerateWarpInWarpConfig: () -> Unit = {},
    onConnectTorBridge: (String, Int) -> Unit = { _, _ -> },
    onConnectPsiphonBridge: (String, Int) -> Unit = { _, _ -> },
    onOpenUpdater: () -> Unit
) {
    val context = LocalContext.current
    val palette = PompColors.current
    val scope = rememberCoroutineScope()

    var settings by remember(routingSettings) { mutableStateOf(routingSettings) }

    var wgEndpoint by remember { mutableStateOf("engage.cloudflareclient.com") }
    var wgPort by remember { mutableStateOf("2408") }
    var wgPrivateKey by remember { mutableStateOf("") }
    var wgPublicKey by remember { mutableStateOf("bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=") }
    var isWireguardExpanded by remember { mutableStateOf(false) }

    var torHost by remember { mutableStateOf("127.0.0.1") }
    var torPort by remember { mutableStateOf("9050") }
    var psiphonHost by remember { mutableStateOf("127.0.0.1") }
    var psiphonPort by remember { mutableStateOf("1080") }

    var isScanningIps by remember { mutableStateOf(false) }
    var cleanIpsWithPing by remember {
        mutableStateOf(
            listOf(
                Pair("162.159.192.1", -1L),
                Pair("188.114.96.1", -1L),
                Pair("104.16.12.18", -1L),
                Pair("172.67.74.2", -1L),
                Pair("104.21.55.229", -1L)
            )
        )
    }

    val dnsPresets = listOf(
        DnsPreset("شکن (Shecan)", "دور زدن تحریم‌های اینترنتی علیه ایران", "178.22.122.100", "185.51.200.2", "تحریم‌شکن"),
        DnsPreset("رادار بازی (Radar)", "کاهش چشمگیر پینگ بازی‌های آنلاین", "10.202.10.10", "10.202.10.11", "گیمینگ"),
        DnsPreset("الکترو (Electro)", "عبور از تحریم و پایداری بالا", "78.157.42.101", "78.157.42.100", "آنتی‌تحریم"),
        DnsPreset("کلودفلر (Cloudflare)", "سریع‌ترین و امن‌ترین DNS جهان (1.1.1.1)", "1.1.1.1", "1.0.0.1", "جهانی"),
        DnsPreset("گوگل (Google)", "دی‌ان‌اس پایدار و معتبر گوگل (8.8.8.8)", "8.8.8.8", "8.8.4.4", "عمومی"),
        DnsPreset("ادگارد (AdGuard)", "مسدودسازی هوشمند تبلیغات و ردیاب‌ها", "94.140.14.14", "94.140.15.15", "ضدتبلیغ")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ابزارها و پروتکل‌های پیشرفته",
                    color = palette.textPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "WireGuard • DNS گیمینگ و تحریم‌شکن • آنتی‌فیلتر DPI",
                    color = palette.primaryAccent,
                    fontSize = 11.sp
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.deepAccent.copy(alpha = 0.25f))
                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.5f), CircleShape)
                    .clickable { onOpenUpdater() }
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDownload,
                    contentDescription = "بروزرسانی از سایت",
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // 1. WIREGUARD & WARP SECTION
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.violetAccent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.Bolt, contentDescription = null, tint = palette.violetAccent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = "پروتکل WireGuard", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(text = "پیکربندی واقعی WireGuard با کلید خصوصی و عمومی", color = palette.textMuted, fontSize = 11.sp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.bgCardElevated.copy(alpha = 0.85f))
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(8.dp))
                            .clickable { isWireguardExpanded = !isWireguardExpanded }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(text = if (isWireguardExpanded) "بستن" else "تنظیمات", color = palette.primaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onGenerateWarpConfig,
                    enabled = !isFetchingFreeConfigs,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.CloudDownload, contentDescription = null, tint = palette.onPrimaryAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isFetchingFreeConfigs) "در حال ساخت اکانت Cloudflare WARP..." else "☁️ دریافت خودکار اکانت رایگان Cloudflare WARP",
                        color = palette.onPrimaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = onGenerateWarpInWarpConfig,
                    enabled = !isFetchingFreeConfigs,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("engine_warp_in_warp_tools_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.violetAccent),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Security, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isFetchingFreeConfigs) "در حال ساخت تونل دو لایه..." else "⚡ ساخت تونل دو لایه WARP در WARP (WARP-in-WARP)",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { isWireguardExpanded = !isWireguardExpanded },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.Bolt, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "تنظیم دستی سرور WireGuard", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                AnimatedVisibility(visible = isWireguardExpanded) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        OutlinedTextField(
                            value = wgEndpoint,
                            onValueChange = { wgEndpoint = it },
                            label = { Text("آدرس سرور یا Endpoint") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.primaryAccent, unfocusedBorderColor = palette.borderSubtle)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = wgPort,
                            onValueChange = { wgPort = it.filter { ch -> ch.isDigit() } },
                            label = { Text("پورت (پیش‌فرض 2408 یا 51820)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.primaryAccent, unfocusedBorderColor = palette.borderSubtle)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = wgPrivateKey,
                            onValueChange = { wgPrivateKey = it },
                            label = { Text("کلید خصوصی (Private Key - الزامی)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.primaryAccent, unfocusedBorderColor = palette.borderSubtle)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = wgPublicKey,
                            onValueChange = { wgPublicKey = it },
                            label = { Text("کلید عمومی همتا (Peer Public Key - الزامی)") },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.primaryAccent, unfocusedBorderColor = palette.borderSubtle)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val bytes = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
                                bytes[0] = (bytes[0].toInt() and 248).toByte()
                                bytes[31] = ((bytes[31].toInt() and 127) or 64).toByte()
                                wgPrivateKey = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.bgCardElevated),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("تولید کلید خصوصی Curve25519 تصادفی", color = palette.primaryAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val portInt = wgPort.toIntOrNull() ?: -1
                                val candidate = ServerConfig(
                                    name = "WireGuard ${wgEndpoint.trim()}:$portInt",
                                    protocol = "WIREGUARD",
                                    server = wgEndpoint.trim(),
                                    port = portInt,
                                    passwordOrUuid = wgPrivateKey.trim(),
                                    publicKey = wgPublicKey.trim(),
                                    transport = "udp",
                                    wsPath = "172.16.0.2/32"
                                )
                                val err = com.example.core.V2rayConfigGenerator.validateServerConfig(candidate)
                                if (err != null) {
                                    Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                } else {
                                    onAddServer(candidate)
                                    Toast.makeText(context, "سرور معتبر WireGuard ذخیره شد", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("ذخیره سرور WireGuard", color = palette.onPrimaryAccent, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 2. XRAY CORE SUPPORTED PROTOCOLS INFO CARD
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.primaryAccent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Security, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(text = "پروتکل‌های فعال هسته Xray-core v26", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(text = "VLESS • Reality • VMess • Trojan • Hysteria2 • SS • WireGuard", color = palette.accentSuccess, fontSize = 11.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "تمامی کانفیگ‌های VLESS / Reality / VMess / Trojan / Hysteria2 / Shadowsocks / WireGuard / WARP-in-WARP / SOCKS5 Tor & Psiphon مستقیماً از طریق هسته بومی libgojni و تونل hev-socks5 اجرا می‌شوند.",
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp
                )
            }
        }

        // 2B. TOR ONION & PSIPHON PRO REAL SOCKS5 BRIDGE ENGINES
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "🧅 موتور پل تور (Tor Onion) و سایفون (Psiphon Pro)",
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "اتصال واقعی Xray-core از طریق پورت محلی Orbot / Psiphon یا سرور ریموت SOCKS5",
                    color = palette.textMuted,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Tor Onion Bridge Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = torHost,
                        onValueChange = { torHost = it },
                        label = { Text("میزبان Tor SOCKS5") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.violetAccent,
                            unfocusedBorderColor = palette.borderSubtle
                        )
                    )
                    OutlinedTextField(
                        value = torPort,
                        onValueChange = { torPort = it.filter { ch -> ch.isDigit() } },
                        label = { Text("پورت (9050)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.violetAccent,
                            unfocusedBorderColor = palette.borderSubtle
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val p = torPort.toIntOrNull()?.takeIf { it in 1..65535 } ?: 9050
                            onConnectTorBridge(torHost, p)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tools_tor_connect_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.violetAccent),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("🧅 ساخت و اتصال پل Tor", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val intent = context.packageManager.getLaunchIntentForPackage("org.torproject.android")
                            if (intent != null) {
                                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            } else {
                                Toast.makeText(context, "اپ Orbot نصب نیست؛ از پورت ریموت یا نصب Orbot استفاده کنید", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.bgCardElevated),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("اجرای Orbot", color = palette.primaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Psiphon Pro Bridge Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = psiphonHost,
                        onValueChange = { psiphonHost = it },
                        label = { Text("میزبان Psiphon SOCKS5") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryAccent,
                            unfocusedBorderColor = palette.borderSubtle
                        )
                    )
                    OutlinedTextField(
                        value = psiphonPort,
                        onValueChange = { psiphonPort = it.filter { ch -> ch.isDigit() } },
                        label = { Text("پورت (1080)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryAccent,
                            unfocusedBorderColor = palette.borderSubtle
                        )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val p = psiphonPort.toIntOrNull()?.takeIf { it in 1..65535 } ?: 1080
                            onConnectPsiphonBridge(psiphonHost, p)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tools_psiphon_connect_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("🌀 ساخت و اتصال پل Psiphon", color = palette.onPrimaryAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val intent = context.packageManager.getLaunchIntentForPackage("com.psiphon3")
                                ?: context.packageManager.getLaunchIntentForPackage("com.psiphon3.subscription")
                            if (intent != null) {
                                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            } else {
                                Toast.makeText(context, "اپ Psiphon نصب نیست؛ پورت ریموت SOCKS5 وارد کنید", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.bgCardElevated),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("اجرای Psiphon", color = palette.primaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. GAMING & ANTI-SANCTION DNS SUITE
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.accentSuccess.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Gamepad, contentDescription = null, tint = palette.accentSuccess, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(text = "موتور DNS تحریم‌شکن و گیمینگ", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(text = "دی‌ان‌اس فعال: ${settings.selectedDnsPreset} (${settings.primaryDns})", color = palette.accentSuccess, fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                dnsPresets.forEach { preset ->
                    val isSelected = settings.selectedDnsPreset == preset.title
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) palette.primaryAccent.copy(alpha = 0.15f) else palette.bgCardElevated.copy(alpha = 0.65f)
                            )
                            .border(
                                1.dp,
                                if (isSelected) palette.primaryAccent else palette.borderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                val updated = settings.copy(
                                    primaryDns = preset.primary,
                                    secondaryDns = preset.secondary,
                                    selectedDnsPreset = preset.title
                                )
                                settings = updated
                                onSaveSettings(updated)
                                Toast.makeText(context, "${preset.title} روی تونل اعمال شد", Toast.LENGTH_SHORT).show()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = preset.title, color = if (isSelected) palette.primaryAccent else palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) palette.primaryAccent.copy(alpha = 0.2f) else palette.bgCard)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(text = preset.tag, color = if (isSelected) palette.primaryAccent else palette.textMuted, fontSize = 9.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(text = preset.description, color = palette.textMuted, fontSize = 10.sp)
                            Text(text = "${preset.primary} | ${preset.secondary}", color = palette.textSecondary, fontSize = 10.sp)
                        }

                        if (isSelected) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = "فعال", tint = palette.accentSuccess, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // 4. ANTI-FILTER FRAGMENT (DPI BYPASS)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.violetAccent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.FilterAlt, contentDescription = null, tint = palette.violetAccent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = "فرگمنت هوشمند (DPI Bypass)", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(text = "تکه‌تکه کردن بسته‌های TLS برای دور زدن فیلترینگ شدید", color = palette.textMuted, fontSize = 11.sp)
                        }
                    }
                    Switch(
                        checked = settings.enableFragment,
                        onCheckedChange = {
                            val updated = settings.copy(enableFragment = it)
                            settings = updated
                            onSaveSettings(updated)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onPrimaryAccent,
                            checkedTrackColor = palette.primaryAccent
                        )
                    )
                }

                if (settings.enableFragment) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "با فعال بودن فرگمنت، فایروال اپراتورها (همراه اول، ایرانسل، مخابرات) قادر به مسدودسازی SNI نیست.",
                        color = palette.accentSuccess,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = settings.fragmentLength,
                            onValueChange = {
                                val updated = settings.copy(fragmentLength = it)
                                settings = updated
                                onSaveSettings(updated)
                            },
                            label = { Text("طول فرگمنت") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.primaryAccent, unfocusedBorderColor = palette.borderSubtle)
                        )
                        OutlinedTextField(
                            value = settings.fragmentInterval,
                            onValueChange = {
                                val updated = settings.copy(fragmentInterval = it)
                                settings = updated
                                onSaveSettings(updated)
                            },
                            label = { Text("فاصله (میلی‌ثانیه)") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = palette.primaryAccent, unfocusedBorderColor = palette.borderSubtle)
                        )
                    }
                }
            }
        }

        // 5. CLOUDFLARE CLEAN IP SCANNER
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.primaryAccent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(imageVector = Icons.Default.Speed, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = "اسکنر آی‌پی تمیز کلودفلر", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(text = "تست پینگ آی‌پی‌های بدون فیلتر و پرسرعت", color = palette.textMuted, fontSize = 11.sp)
                        }
                    }
                    Button(
                        onClick = {
                            isScanningIps = true
                            scope.launch {
                                val tested = cleanIpsWithPing.map { pair ->
                                    val ping = LatencyTester.testLatency(pair.first, 443, 2000)
                                    Pair(pair.first, ping)
                                }
                                cleanIpsWithPing = tested
                                isScanningIps = false
                                Toast.makeText(context, "تست پینگ آی‌پی‌ها پایان یافت", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = !isScanningIps,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (isScanningIps) "در حال تست..." else "تست پینگ",
                            color = palette.onPrimaryAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                cleanIpsWithPing.forEach { (ip, ping) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.bgCardElevated.copy(alpha = 0.68f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = ip, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (ping > 0) "$ping ms" else if (ping == 0L) "تایم‌اوت" else "تست نشده",
                            color = if (ping in 1..250) palette.accentSuccess else if (ping > 250) palette.primaryAccent else palette.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 6. UPDATE & DOWNLOAD SITE HUB
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "سایت رسمی و مرکز دانلود پمپ‌نت", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(text = "دریافت نسخه جدید APK بدون نیاز به فیلترشکن", color = palette.textMuted, fontSize = 11.sp)
                }
                Button(
                    onClick = { onOpenUpdater() },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("دانلود و بروزرسانی", color = palette.onPrimaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 7. COMPACT OFFLINE MINI-GAME (Zero-bloat Warpi-style Offline Arcade)
        com.example.ui.components.OfflineSpaceGameCard()

        Spacer(modifier = Modifier.height(24.dp))
    }
}
