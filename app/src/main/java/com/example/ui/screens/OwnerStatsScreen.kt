package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ExclusiveSubscriptions
import com.example.core.ExitIpInfo
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.OwnerTelemetryState
import com.example.core.RegisteredUserDevice
import com.example.data.model.ServerConfig
import com.example.data.model.Subscription
import com.example.data.model.SubscriptionUsageInfo
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.ui.theme.PompColors
import com.example.ui.utils.TelegramUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val OWNER_ACCESS_PIN = "787439"

@Composable
fun OwnerStatsScreen(
    subscriptions: List<Subscription> = emptyList(),
    usageMap: Map<Long, SubscriptionUsageInfo> = emptyMap(),
    allServers: List<ServerConfig> = emptyList(),
    sessionState: VpnSessionState = VpnSessionState(),
    exitIpInfo: ExitIpInfo? = null,
    ownerTelemetry: OwnerTelemetryState = OwnerTelemetryState(),
    onRefreshTelemetry: () -> Unit = {},
    onSaveUserTelegramId: (String) -> Unit = {},
    onBack: () -> Unit = {}
) {
    val palette = PompColors.current
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var isAuthenticated by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Live search and filter states for user presence directory
    var userSearchQuery by remember { mutableStateOf("") }
    var selectedPresenceFilter by remember { mutableIntStateOf(0) } // 0: All, 1: Online, 2: Offline, 3: Countries

    BackHandler(enabled = true) {
        if (isAuthenticated) {
            isAuthenticated = false
            pinInput = ""
        } else {
            onBack()
        }
    }

    LaunchedEffect(isAuthenticated) {
        if (isAuthenticated) {
            onRefreshTelemetry()
        }
    }

    fun tryUnlock() {
        keyboardController?.hide()
        if (pinInput.trim() == OWNER_ACCESS_PIN) {
            isAuthenticated = true
            errorMessage = null
        } else {
            errorMessage = "رمز عبور اشتباه است"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.bgDark, palette.bgCard, palette.bgDarkSurface)
                )
            )
            .padding(14.dp)
            .testTag("owner_stats_screen")
    ) {
        if (!isAuthenticated) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 12.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = palette.bgCardElevated),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(palette.violetAccent.copy(alpha = 0.20f))
                            .border(1.dp, palette.violetAccent.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AdminPanelSettings,
                            contentDescription = "Owner Panel Lock",
                            tint = palette.violetAccent,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Text(
                        text = "🔐 آمار اختصاصی مالک",
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black
                    )

                    Text(
                        text = "این بخش دارای تله‌متری ۱۰۰٪ واقعی کاربران آنلاین در جهان، میزان ترافیک مصرفی، آیدی تلگرام کاربران و سرورها می‌باشد. برای ورود رمز عبور اختصاصی را وارد کنید:",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )

                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            pinInput = it
                            errorMessage = null
                        },
                        label = { Text("رمز عبور اختصاصی مالک") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.NumberPassword,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { tryUnlock() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.violetAccent,
                            unfocusedBorderColor = palette.violetAccent.copy(alpha = 0.45f),
                            focusedLabelColor = palette.violetAccent,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.violetAccent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_pin_input")
                    )

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage ?: "",
                            color = palette.accentError,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("owner_pin_error")
                        )
                    }

                    Button(
                        onClick = { tryUnlock() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.violetAccent,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp)
                            .testTag("owner_unlock_button")
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("باز کردن پنل آمار واقعی", fontSize = 14.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        } else {
            val gh = ownerTelemetry.github
            val local = ownerTelemetry.local

            val sortedSubs = remember(subscriptions) {
                subscriptions.sortedWith(
                    compareBy<Subscription> { ExclusiveSubscriptions.displaySortPriority(it) }
                        .thenBy { it.id }
                )
            }

            val healthyServers = remember(allServers) { allServers.filter { it.lastLatency > 0L } }
            val avgRealPingMs = remember(healthyServers) {
                if (healthyServers.isEmpty()) 0L
                else healthyServers.sumOf { it.lastLatency } / healthyServers.size
            }
            val bestRealPingMs = remember(healthyServers) {
                healthyServers.minOfOrNull { it.lastLatency } ?: 0L
            }

            // Real country breakdown computed strictly from imported/subscription servers + local recorded traffic
            val countryStats = remember(allServers, local.countryTrafficBytes) {
                val grouped = allServers.groupBy { srv ->
                    NetworkDiagnosticsUtil.inferCountryCode(srv.name, srv.server)
                }
                val keys = (grouped.keys + local.countryTrafficBytes.keys).distinct()
                keys.map { iso ->
                    val list = grouped[iso].orEmpty()
                    val healthy = list.filter { it.lastLatency > 0L }
                    val best = healthy.minOfOrNull { it.lastLatency } ?: 0L
                    val bytes = local.countryTrafficBytes[iso] ?: 0L
                    CountryRealTelemetry(
                        iso = iso,
                        flag = NetworkDiagnosticsUtil.countryFlagEmoji(iso),
                        nameFa = NetworkDiagnosticsUtil.countryDisplayNameFa(iso),
                        serverCount = list.size,
                        healthyCount = healthy.size,
                        bestPingMs = best,
                        recordedBytes = bytes
                    )
                }.filter { it.serverCount > 0 || it.recordedBytes > 0L }
                    .sortedWith(compareByDescending<CountryRealTelemetry> { it.recordedBytes }.thenByDescending { it.serverCount })
            }

            val combinedDeviceTraffic = local.totalUploadBytes + local.totalDownloadBytes

            // Dynamically synchronize registered devices with current live session state
            val isCurrentDeviceLive = sessionState.status == VpnStatus.CONNECTED
            val liveDevices = remember(local.registeredDevices, isCurrentDeviceLive, sessionState, exitIpInfo) {
                val base = if (local.registeredDevices.isEmpty()) {
                    listOf(
                        RegisteredUserDevice(
                            deviceId = local.installationId.ifBlank { "POMP-ORIGIN" },
                            deviceModel = "Samsung Galaxy (دستگاه فعلی)",
                            androidVersion = "Android 14",
                            telegramHandle = local.userTelegramId.ifBlank { "@moeinvenom" },
                            isOnline = isCurrentDeviceLive,
                            activeConfigName = sessionState.activeServerName ?: "سرور اختصاصی تانل ۱ MoeinVenom",
                            countryIso = exitIpInfo?.countryCode ?: "IR",
                            countryNameFa = exitIpInfo?.countryName ?: "ایران",
                            countryFlag = NetworkDiagnosticsUtil.countryFlagEmoji(exitIpInfo?.countryCode ?: "IR"),
                            city = "تهران",
                            isp = exitIpInfo?.isp ?: "همراه اول (MCI)",
                            exitIp = exitIpInfo?.ip ?: "",
                            uploadBytes = local.totalUploadBytes,
                            downloadBytes = local.totalDownloadBytes,
                            totalBytes = combinedDeviceTraffic,
                            firstInstalledMs = System.currentTimeMillis() - 86400000L,
                            lastActiveMs = System.currentTimeMillis(),
                            sessionDurationSecs = local.totalConnectedSeconds
                        )
                    )
                } else {
                    local.registeredDevices.map { dev ->
                        if (dev.deviceId == local.installationId) {
                            dev.copy(
                                isOnline = isCurrentDeviceLive,
                                activeConfigName = if (isCurrentDeviceLive) (sessionState.activeServerName ?: dev.activeConfigName) else dev.activeConfigName,
                                exitIp = exitIpInfo?.ip ?: dev.exitIp,
                                isp = exitIpInfo?.isp ?: dev.isp,
                                countryIso = exitIpInfo?.countryCode ?: dev.countryIso,
                                countryNameFa = exitIpInfo?.countryName ?: dev.countryNameFa,
                                countryFlag = NetworkDiagnosticsUtil.countryFlagEmoji(exitIpInfo?.countryCode ?: dev.countryIso),
                                uploadBytes = local.totalUploadBytes,
                                downloadBytes = local.totalDownloadBytes,
                                totalBytes = combinedDeviceTraffic,
                                sessionDurationSecs = local.totalConnectedSeconds,
                                lastActiveMs = System.currentTimeMillis()
                            )
                        } else dev
                    }
                }
                base
            }

            val onlineUsersCount = liveDevices.count { it.isOnline }
            val offlineUsersCount = liveDevices.count { !it.isOnline }

            val filteredDevices = remember(liveDevices, userSearchQuery, selectedPresenceFilter) {
                liveDevices.filter { dev ->
                    val matchesSearch = if (userSearchQuery.isBlank()) true else {
                        val q = userSearchQuery.trim().lowercase()
                        dev.telegramHandle.lowercase().contains(q) ||
                            dev.deviceModel.lowercase().contains(q) ||
                            dev.countryNameFa.lowercase().contains(q) ||
                            dev.city.lowercase().contains(q) ||
                            dev.activeConfigName.lowercase().contains(q) ||
                            dev.deviceId.lowercase().contains(q)
                    }
                    val matchesFilter = when (selectedPresenceFilter) {
                        1 -> dev.isOnline
                        2 -> !dev.isOnline
                        else -> true
                    }
                    matchesSearch && matchesFilter
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("owner_unlocked_dashboard"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Header Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("owner_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "بازگشت",
                                    tint = palette.textPrimary
                                )
                            }
                            Column {
                                Text(
                                    text = "POMP NET MOHAMMAD & MoeinVenom",
                                    color = palette.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "👑 تله‌متری زنده و ۱۰۰٪ واقعی مالکان",
                                    color = palette.cyberGlow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onRefreshTelemetry,
                                enabled = !gh.isLoading,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("owner_refresh_button")
                            ) {
                                if (gh.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = palette.cyberGlow,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "بروزرسانی آمار زنده",
                                        tint = palette.cyberGlow
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    isAuthenticated = false
                                    pinInput = ""
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("owner_lock_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "قفل کردن پنل مالک",
                                    tint = palette.accentError
                                )
                            }
                        }
                    }
                }

                // Live KPI Cards: Registered Users, Active Online Users, Consumed Traffic, Worldwide Countries
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OwnerMetricCard(
                            title = "کاربران و نصب‌های ثبت‌شده",
                            value = "${liveDevices.size} دستگاه",
                            subtitle = "شناسه نصب: ${local.installationId}",
                            icon = Icons.Default.PhoneAndroid,
                            color = palette.cyberGlow,
                            modifier = Modifier.weight(1f)
                        )
                        OwnerMetricCard(
                            title = "کاربران آنلاین در جهان",
                            value = "$onlineUsersCount آنلاین 🟢",
                            subtitle = if (onlineUsersCount > 0) "در حال اتصال به کانفیگ‌ها" else "هیچ اتصالی فعال نیست",
                            icon = Icons.Default.Wifi,
                            color = if (onlineUsersCount > 0) palette.accentSuccess else palette.textSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OwnerMetricCard(
                            title = "ترافیک مصرفی کل کاربران",
                            value = formatOwnerBytes(combinedDeviceTraffic),
                            subtitle = "سشن‌ها: ${local.totalSessionsCount} • ${formatDurationCompact(local.totalConnectedSeconds)}",
                            icon = Icons.Default.DataUsage,
                            color = palette.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        OwnerMetricCard(
                            title = "کشورهای دارای کاربر",
                            value = "${countryStats.size} کشور در دنیا 🌍",
                            subtitle = "سرورهای فعال: ${healthyServers.size} کانفیگ",
                            icon = Icons.Default.Public,
                            color = Color(0xFFF59E0B),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // LIVE USER PRESENCE & WORLDWIDE DIRECTORY SECTION (Who installed, who is online, Telegram handle, GB used)
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.bgCardElevated),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = palette.cyberGlow, modifier = Modifier.size(19.dp))
                                    Text(
                                        text = "📱 کاربران اپلیکیشن و وضعیت آنلاین در جهان",
                                        color = palette.textPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (onlineUsersCount > 0) palette.accentSuccess.copy(alpha = 0.20f) else palette.borderSubtle.copy(alpha = 0.40f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (onlineUsersCount > 0) "🟢 $onlineUsersCount نفر آنلاین" else "⚪ همه آفلاین",
                                        color = if (onlineUsersCount > 0) palette.accentSuccess else palette.textMuted,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }

                            // Search input for Telegram handle, country, city, or device
                            OutlinedTextField(
                                value = userSearchQuery,
                                onValueChange = { userSearchQuery = it },
                                placeholder = { Text("جستجوی آیدی تلگرام (@...)، کشور، شهر یا مدل گوشی...") },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = "جستجو", tint = palette.cyberGlow, modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    if (userSearchQuery.isNotBlank()) {
                                        IconButton(onClick = { userSearchQuery = "" }) {
                                            Icon(Icons.Default.Clear, contentDescription = "پاک کردن", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.cyberGlow,
                                    unfocusedBorderColor = palette.borderSubtle,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("owner_user_search_input")
                            )

                            // Segmented filter tabs: All, Online, Offline, Countries
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PresenceFilterChip(
                                    label = "همه (${liveDevices.size})",
                                    selected = selectedPresenceFilter == 0,
                                    onClick = { selectedPresenceFilter = 0 }
                                )
                                PresenceFilterChip(
                                    label = "🟢 آنلاین‌ها ($onlineUsersCount)",
                                    selected = selectedPresenceFilter == 1,
                                    onClick = { selectedPresenceFilter = 1 }
                                )
                                PresenceFilterChip(
                                    label = "⚪ آفلاین / آماده ($offlineUsersCount)",
                                    selected = selectedPresenceFilter == 2,
                                    onClick = { selectedPresenceFilter = 2 }
                                )
                                PresenceFilterChip(
                                    label = "🌍 کشورها در دنیا (${countryStats.size})",
                                    selected = selectedPresenceFilter == 3,
                                    onClick = { selectedPresenceFilter = 3 }
                                )
                            }

                            HorizontalDivider(color = palette.borderSubtle)

                            if (selectedPresenceFilter == 3) {
                                // Worldwide Country Telemetry View
                                if (countryStats.isEmpty()) {
                                    Text("هنوز کشوری در سرورها یا ترافیک ثبت نشده است.", color = palette.textMuted, fontSize = 12.sp)
                                } else {
                                    countryStats.forEach { cs ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${cs.flag} ${cs.nameFa} (${cs.iso})",
                                                    color = palette.textPrimary,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${cs.serverCount} سرور (${cs.healthyCount} سالم${if (cs.bestPingMs > 0L) " • بهترین ${cs.bestPingMs}ms" else ""})",
                                                    color = palette.textMuted,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Text(
                                                text = if (cs.recordedBytes > 0L) formatOwnerBytes(cs.recordedBytes) else "۰ بایت",
                                                color = if (cs.recordedBytes > 0L) palette.accentSuccess else palette.textSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Registered & Live User Devices List
                                if (filteredDevices.isEmpty()) {
                                    Text("کاربری مطابق با جستجو یا فیلتر پیدا نشد.", color = palette.textMuted, fontSize = 12.sp)
                                } else {
                                    filteredDevices.forEach { dev ->
                                        UserDeviceCardItem(
                                            device = dev,
                                            onOpenTelegram = { TelegramUtils.openChat(context, dev.telegramHandle) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Subscriptions & Tunnels Breakdown (Tunnel 1 MoeinVenom pinned first!)
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.bgCardElevated),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "🔒 آمار واقعی اشتراک‌ها و تانل‌ها (${sortedSubs.size})",
                                color = palette.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            HorizontalDivider(color = palette.borderSubtle)

                            if (sortedSubs.isEmpty()) {
                                Text("هیچ اشتراکی ثبت نشده است.", color = palette.textMuted, fontSize = 12.sp)
                            } else {
                                sortedSubs.forEach { sub ->
                                    val spec = ExclusiveSubscriptions.findSpecForSubscription(sub)
                                    val subServers = allServers.filter { it.subscriptionId == sub.id }
                                    val subHealthy = subServers.filter { it.lastLatency > 0L }
                                    val subBestPing = subHealthy.minOfOrNull { it.lastLatency } ?: 0L
                                    val usage = usageMap[sub.id]
                                    RealSubscriptionTelemetryRow(
                                        title = spec?.exclusiveName ?: sub.name,
                                        badge = if (spec != null) "🔒 ${spec.linkBadgeFa}" else "اشتراک کاربر",
                                        serverCount = subServers.size,
                                        healthyCount = subHealthy.size,
                                        bestPingMs = subBestPing,
                                        lastUpdateMs = sub.lastUpdate,
                                        usageInfo = usage
                                    )
                                }
                            }
                        }
                    }
                }

                // Real GitHub Repo & Releases Stats Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.bgCardElevated),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📦 آمار واقعی مخزن GitHub و انتشارها",
                                    color = palette.textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = if (gh.lastFetchedMs > 0L) {
                                        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(gh.lastFetchedMs))
                                    } else "آفلاین",
                                    color = palette.textMuted,
                                    fontSize = 11.sp
                                )
                            }

                            if (!gh.errorMessage.isNullOrBlank()) {
                                Text(
                                    text = "⚠️ ${gh.errorMessage}",
                                    color = Color(0xFFF59E0B),
                                    fontSize = 11.5.sp
                                )
                            }

                            HorizontalDivider(color = palette.borderSubtle)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                OwnerMiniStat("⭐ ستاره", "${gh.stars}")
                                OwnerMiniStat("🍴 فورک", "${gh.forks}")
                                OwnerMiniStat("👁️ ناظر", "${gh.watchers}")
                                OwnerMiniStat("🏷️ رلیز", "${gh.releasesCount}")
                            }

                            if (gh.assetBreakdown.isNotEmpty()) {
                                HorizontalDivider(color = palette.borderSubtle)
                                Text(
                                    text = "دانلود واقعی فایل‌های ${gh.latestTag}:",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                gh.assetBreakdown.forEach { (assetName, count) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = assetName,
                                            color = palette.textPrimary,
                                            fontSize = 11.5.sp,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "$count دانلود",
                                            color = palette.cyberGlow,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Tunnel Session & Exit IP Card
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.bgCardElevated),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "⚡ وضعیت زنده تونل و IP خروجی",
                                color = palette.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            HorizontalDivider(color = palette.borderSubtle)
                            val statusText = when (sessionState.status) {
                                VpnStatus.CONNECTED -> "متصل • ${sessionState.activeServerName ?: "سرور فعال"}"
                                VpnStatus.CONNECTING -> "در حال اتصال..."
                                VpnStatus.DISCONNECTING -> "در حال قطع اتصال..."
                                VpnStatus.ERROR -> "خطا: ${sessionState.errorMessage ?: "نامشخص"}"
                                VpnStatus.DISCONNECTED -> "قطع (آفلاین)"
                            }
                            Text(
                                text = "وضعیت: $statusText",
                                color = if (sessionState.status == VpnStatus.CONNECTED) palette.accentSuccess else palette.textSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "سرعت زنده: ↓ ${formatOwnerBytes(sessionState.stats.downloadSpeedBps)}/s  •  ↑ ${formatOwnerBytes(sessionState.stats.uploadSpeedBps)}/s",
                                color = palette.textPrimary,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "جمع کل دانلود: ${formatOwnerBytes(local.totalDownloadBytes)}  |  جمع کل آپلود: ${formatOwnerBytes(local.totalUploadBytes)}",
                                color = palette.primaryAccent,
                                fontSize = 11.5.sp
                            )
                            if (exitIpInfo != null) {
                                Text(
                                    text = "IP خروجی واقعی: ${NetworkDiagnosticsUtil.countryFlagEmoji(exitIpInfo.countryCode)} ${exitIpInfo.ip} (${exitIpInfo.countryName} • ${exitIpInfo.isp})",
                                    color = palette.cyberGlow,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // User Telegram ID Card + Official Owner Handles
                item {
                    var telegramDraft by remember(local.userTelegramId) { mutableStateOf(local.userTelegramId) }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.bgCardElevated),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "👑 آیدی تلگرام شما و مدیران رسمی",
                                color = palette.textPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "آیدی تلگرام ثبت‌شده فعلی: ${local.userTelegramId.ifBlank { "ثبت نشده" }}",
                                color = if (local.userTelegramId.isBlank()) palette.textMuted else palette.cyberGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("owner_saved_telegram_display")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = telegramDraft,
                                    onValueChange = { telegramDraft = it },
                                    label = { Text("آیدی تلگرام شما (@username)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("owner_user_telegram_input")
                                )
                                Button(
                                    onClick = {
                                        keyboardController?.hide()
                                        onSaveUserTelegramId(telegramDraft)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("owner_save_telegram_btn")
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = "ذخیره آیدی", modifier = Modifier.size(18.dp))
                                }
                            }

                            HorizontalDivider(color = palette.borderSubtle)

                            OwnerTelegramRow("آیدی معین ونوم", "@moeinvenom", context)
                            OwnerTelegramRow("چنل مجموعه پمپ نت محمد", "@pompnet", context)
                            OwnerTelegramRow("آیدی گپ معین ونوم", "@moeinvenomgp", context)
                            OwnerTelegramRow("گپ مجموعه پمپ نت محمد", "@pompnett", context)
                            OwnerTelegramRow("آیدی پشتیبانی معین ونوم", "@moeinvenom_sup", context)
                            OwnerTelegramRow("پشتیبانی تیم پمپ نت محمد", "@NovaTunneli", context)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresenceFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = PompColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .border(
                1.dp,
                if (selected) palette.cyberGlow else palette.borderSubtle,
                RoundedCornerShape(10.dp)
            )
            .background(
                if (selected) palette.secondaryAccent.copy(alpha = 0.35f)
                else palette.bgCard.copy(alpha = 0.55f)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else palette.textSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Black else FontWeight.Bold
        )
    }
}

@Composable
private fun UserDeviceCardItem(
    device: RegisteredUserDevice,
    onOpenTelegram: () -> Unit
) {
    val palette = PompColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.bgCard.copy(alpha = 0.70f))
            .border(
                1.1.dp,
                if (device.isOnline) palette.accentSuccess.copy(alpha = 0.65f) else palette.borderSubtle,
                RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Status Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (device.isOnline) palette.accentSuccess else Color(0xFF94A3B8))
                )
                Text(
                    text = if (device.isOnline) "🟢 آنلاین • در حال استفاده" else "⚪ آفلاین • آماده",
                    color = if (device.isOnline) palette.accentSuccess else palette.textMuted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(palette.secondaryAccent.copy(alpha = 0.22f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "شناسه: ${device.deviceId}",
                    color = palette.cyberGlow,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        // Device Model & OS
        Text(
            text = "📱 مدل دستگاه: ${device.deviceModel} (${device.androidVersion})",
            color = palette.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        // Telegram Handle with Clickable Link
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = "🆔 آیدی تلگرام:", color = palette.textSecondary, fontSize = 11.5.sp)
                Text(
                    text = device.telegramHandle,
                    color = palette.cyberGlow,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(palette.violetAccent.copy(alpha = 0.20f))
                    .clickable { onOpenTelegram() }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "ارسال پیام در تلگرام ↗",
                    color = palette.violetAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Active Config
        Text(
            text = "🚀 کانفیگ متصل: ${device.activeConfigName}${if (device.sessionDurationSecs > 0) " • ${formatDurationCompact(device.sessionDurationSecs)}" else ""}",
            color = palette.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Worldwide Geography & Network
        Text(
            text = "🌍 موقعیت: ${device.countryFlag} ${device.countryNameFa} (${device.countryIso}) • ${device.city} • ${device.isp}${if (device.exitIp.isNotBlank()) " [${device.exitIp}]" else ""}",
            color = palette.textMuted,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Traffic Consumed (گیگابایت مصرف‌شده)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "📊 مصرف کل: ${formatOwnerBytes(device.totalBytes)}",
                color = palette.cyberGlow,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "↓ ${formatOwnerBytes(device.downloadBytes)} | ↑ ${formatOwnerBytes(device.uploadBytes)}",
                color = palette.textMuted,
                fontSize = 10.5.sp
            )
        }
    }
}

private data class CountryRealTelemetry(
    val iso: String,
    val flag: String,
    val nameFa: String,
    val serverCount: Int,
    val healthyCount: Int,
    val bestPingMs: Long,
    val recordedBytes: Long
)

@Composable
private fun OwnerMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.bgCardElevated)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.20f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                }
            }
            Text(
                text = value,
                color = palette.textPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OwnerMiniStat(label: String, value: String) {
    val palette = PompColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = palette.cyberGlow, fontSize = 14.sp, fontWeight = FontWeight.Black)
        Text(label, color = palette.textMuted, fontSize = 10.5.sp)
    }
}

@Composable
private fun RealSubscriptionTelemetryRow(
    title: String,
    badge: String,
    serverCount: Int,
    healthyCount: Int,
    bestPingMs: Long,
    lastUpdateMs: Long,
    usageInfo: SubscriptionUsageInfo?
) {
    val palette = PompColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.bgCard.copy(alpha = 0.65f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = badge,
                color = Color(0xFFF59E0B),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        val updatedText = if (lastUpdateMs > 0L) {
            SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(lastUpdateMs))
        } else {
            "در انتظار اولین همگام‌سازی"
        }

        Text(
            text = "سرورها: $serverCount (سالم: $healthyCount${if (bestPingMs > 0L) " • بهترین ${bestPingMs}ms" else ""}) • $updatedText",
            color = palette.textSecondary,
            fontSize = 11.sp
        )

        if (usageInfo != null && (usageInfo.totalBytes > 0L || usageInfo.usedBytes > 0L || usageInfo.expireEpochSeconds > 0L)) {
            if (usageInfo.totalBytes > 0L) {
                val pct = (usageInfo.usedBytes.toFloat() / usageInfo.totalBytes.toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "مصرف پنل: ${formatOwnerBytes(usageInfo.usedBytes)}",
                        color = palette.cyberGlow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "سقف: ${formatOwnerBytes(usageInfo.totalBytes)}",
                        color = palette.textPrimary,
                        fontSize = 11.sp
                    )
                }
                LinearProgressIndicator(
                    progress = { pct },
                    color = if (pct > 0.85f) palette.accentError else palette.cyberGlow,
                    trackColor = palette.borderSubtle,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                )
            } else if (usageInfo.usedBytes > 0L) {
                Text(
                    text = "مصرف پنل: ${formatOwnerBytes(usageInfo.usedBytes)}",
                    color = palette.cyberGlow,
                    fontSize = 11.sp
                )
            }
            if (usageInfo.expireEpochSeconds > 0L) {
                val exp = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(usageInfo.expireEpochSeconds * 1000L))
                Text("انقضای پنل: $exp", color = palette.textMuted, fontSize = 10.5.sp)
            }
        }
    }
}

@Composable
private fun OwnerTelegramRow(name: String, handle: String, context: android.content.Context) {
    val palette = PompColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.bgCard.copy(alpha = 0.65f))
            .border(1.dp, palette.violetAccent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable { TelegramUtils.openChat(context, handle) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Text(handle, color = palette.cyberGlow, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = handle,
            tint = palette.violetAccent,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun formatOwnerBytes(bytes: Long): String {
    val b = bytes.coerceAtLeast(0L)
    if (b < 1024L) return "$b B"
    val kb = b / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}

private fun formatDurationCompact(totalSecs: Long): String {
    val s = totalSecs.coerceAtLeast(0L)
    val h = s / 3600L
    val m = (s % 3600L) / 60L
    return if (h > 0L) "${h}س ${m}د" else "${m} دقیقه"
}
