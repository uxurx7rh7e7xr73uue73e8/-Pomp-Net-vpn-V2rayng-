package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.VpnService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.example.core.AppSecurityManager
import com.example.core.ConfigParser
import com.example.core.ExclusiveSubscriptions
import com.example.core.FreeConfigAutomationPrefs
import com.example.core.FreeConfigSource
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.ServerSortMode
import com.example.core.ServerSortUtil
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.data.model.Subscription
import com.example.data.model.VpnStatus
import com.example.qr.QrCodeGenerator
import com.example.ui.components.ConfigHealthSummaryBar
import com.example.ui.components.FreeConfigSourcesDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.XrayJsonInspectorDialog
import com.example.ui.components.rememberLazyColumnDragDropState
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts

@Composable
fun ConfigsScreen(
    servers: List<ServerConfig>,
    subscriptions: List<Subscription> = emptyList(),
    selectedServerId: Long?,
    vpnStatus: VpnStatus,
    isTestingAll: Boolean,
    testingServerIds: Set<Long> = emptySet(),
    routingSettings: VpnRoutingSettings = VpnRoutingSettings(),
    sortMode: ServerSortMode = ServerSortMode.LATENCY_ASC,
    customServerOrder: List<Long> = emptyList(),
    favoriteServerIds: Set<Long> = emptySet(),
    isUpdatingSubscriptions: Boolean = false,
    isFetchingFreeConfigs: Boolean = false,
    hideServerAddresses: Boolean = false,
    freeConfigSources: List<FreeConfigSource> = emptyList(),
    freeAutomationPrefs: FreeConfigAutomationPrefs = FreeConfigAutomationPrefs(),
    lastDailyFreeSyncMs: Long = 0L,
    onSelectServer: (ServerConfig) -> Unit,
    onConnectServer: (ServerConfig) -> Unit,
    onDisconnect: () -> Unit = {},
    onDeleteServer: (ServerConfig) -> Unit,
    onDuplicateServer: (ServerConfig) -> Unit,
    onTestLatency: (ServerConfig) -> Unit,
    onTestTcpPing: (ServerConfig) -> Unit = { onTestLatency(it) },
    onTestAll: (List<ServerConfig>?) -> Unit,
    onTestAllAndSort: (List<ServerConfig>?) -> Unit = { onTestAll(it) },
    onTestAllTcpPings: (List<ServerConfig>?) -> Unit = { onTestAll(it) },
    onUpdateAllSubscriptions: () -> Unit = {},
    onUpdateSingleSubscription: (Long) -> Unit = {},
    onFetchFreeConfigs: () -> Unit = {},
    onFetchAndAutoConnect: () -> Unit = onFetchFreeConfigs,
    onSortFastestNow: () -> Unit = {},
    onGenerateWarpConfig: () -> Unit = {},
    onToggleHideAddresses: (Boolean) -> Unit = {},
    onToggleTwoColumnServers: (Boolean) -> Unit = {},
    onAddFreeConfigSource: (String, String) -> Boolean = { _, _ -> false },
    onToggleFreeConfigSource: (String) -> Unit = {},
    onRemoveFreeConfigSource: (String) -> Unit = {},
    onResetFreeConfigSources: () -> Unit = {},
    onChangeSortMode: (ServerSortMode) -> Unit = {},
    onReorderServers: (List<Long>, Int, Int) -> Unit = { _, _, _ -> },
    onToggleFavorite: (Long) -> Unit = {},
    onClearLatencies: () -> Unit = {},
    onRemoveDuplicates: ((Int) -> Unit) -> Unit = { it(0) },
    onRemoveFailed: ((Int) -> Unit) -> Unit = { it(0) },
    onSaveServer: (ServerConfig) -> Unit,
    onImportFromClipboard: (String, Long?) -> Int,
    onImportFileContent: (String) -> Int = { 0 },
    onImportConfigFile: ((String) -> Int)? = null,
    onOpenScanner: () -> Unit,
    onConnectFastest: (() -> Unit)? = null,
    onAutoSelectFastest: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = PompColors.current
    val haptic = LocalHapticFeedback.current
    var editingServer by remember { mutableStateOf<ServerConfig?>(null) }
    var inspectingJsonServer by remember { mutableStateOf<ServerConfig?>(null) }
    var isAddingManual by remember { mutableStateOf(false) }
    var manualProtocol by remember { mutableStateOf("VLESS") }
    var showAddMenu by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }
    var qrDialogServer by remember { mutableStateOf<ServerConfig?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedGroupFilter by remember { mutableStateOf<Long?>(null) }
    var selectedProtocolFilter by remember { mutableStateOf("ALL") }
    var selectedCountryFilter by remember { mutableStateOf("ALL") }
    var showFavoritesOnly by remember { mutableStateOf(false) }
    var showFreeSourcesDialog by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var pendingServerToConnect by remember { mutableStateOf<ServerConfig?>(null) }
    var pendingFetchAndAutoConnect by remember { mutableStateOf(false) }
    val lazyListState = rememberLazyListState()
    val twoColMode = freeAutomationPrefs.twoColumnServers
    val geoVersion by NetworkDiagnosticsUtil.geoCacheVersion.collectAsState()
    val protectedSubIds = remember(subscriptions) {
        ExclusiveSubscriptions.protectedSubscriptionIds(subscriptions)
    }
    val protectedSubSpecById = remember(subscriptions) {
        subscriptions.mapNotNull { sub ->
            ExclusiveSubscriptions.findSpecForSubscription(sub)?.let { sub.id to it }
        }.toMap()
    }

    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingServerToConnect
        val shouldFetchAuto = pendingFetchAndAutoConnect
        pendingServerToConnect = null
        pendingFetchAndAutoConnect = false
        if (result.resultCode == Activity.RESULT_OK) {
            when {
                shouldFetchAuto -> onFetchAndAutoConnect()
                pending != null -> onConnectServer(pending)
                else -> onConnectFastest?.invoke() ?: onAutoSelectFastest()
            }
        }
    }

    fun launchWithVpnPermission(server: ServerConfig?) {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            pendingServerToConnect = server
            vpnPrepareLauncher.launch(prepareIntent)
        } else {
            if (server != null) {
                onConnectServer(server)
            } else {
                onConnectFastest?.invoke() ?: onAutoSelectFastest()
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val content = inputStream?.bufferedReader()?.use { it.readText() } ?: ""
                val count = onImportConfigFile?.invoke(content) ?: onImportFileContent(content)
                Toast.makeText(
                    context,
                    if (count > 0) "$count کانفیگ از فایل وارد شد" else "هیچ کانفیگ معتبری در فایل یافت نشد",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                Toast.makeText(context, "خطا در خواندن فایل: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val filteredAndSortedServers = remember(
        servers,
        protectedSubIds,
        selectedGroupFilter,
        selectedProtocolFilter,
        selectedCountryFilter,
        showFavoritesOnly,
        favoriteServerIds,
        searchQuery,
        sortMode,
        customServerOrder,
        geoVersion
    ) {
        var result = servers

        when (selectedGroupFilter) {
            -1L -> result = result.filter { it.subscriptionId == null || it.subscriptionId <= 0L }
            null -> {}
            else -> result = result.filter { it.subscriptionId == selectedGroupFilter }
        }

        if (showFavoritesOnly) {
            result = result.filter { favoriteServerIds.contains(it.id) }
        }

        if (selectedProtocolFilter != "ALL") {
            result = result.filter { it.protocol.equals(selectedProtocolFilter, ignoreCase = true) }
        }

        if (selectedCountryFilter != "ALL") {
            result = result.filter { NetworkDiagnosticsUtil.inferCountryCode(it.name, it.server) == selectedCountryFilter }
        }

        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            result = result.filter {
                val isProt = ExclusiveSubscriptions.isProtectedServer(it, protectedSubIds)
                it.name.lowercase().contains(q) ||
                    it.protocol.lowercase().contains(q) ||
                    (!isProt && (it.server.lowercase().contains(q) || it.port.toString().contains(q)))
            }
        }

        val sorted = ServerSortUtil.sortServers(result, sortMode, customServerOrder)
        val tunnel1Servers = sorted.filter {
            protectedSubSpecById[it.subscriptionId]?.index == 4 ||
                it.name.contains("تانل ۱", ignoreCase = true) ||
                it.name.contains("Tunnel 1", ignoreCase = true)
        }
        val tunnel1IdSet = tunnel1Servers.map { it.id }.toSet()
        val pompNetMohammadServers = sorted.filter {
            it.id !in tunnel1IdSet && (
                protectedSubSpecById[it.subscriptionId]?.index == 5 ||
                    it.name.contains("پمپ نت محمد")
                )
        }
        val pinnedIdSet = tunnel1IdSet + pompNetMohammadServers.map { it.id }
        val remainingServers = sorted.filterNot { it.id in pinnedIdSet }
        tunnel1Servers + pompNetMohammadServers + remainingServers
    }

    val detectedCountries = remember(servers, geoVersion) {
        servers.map { NetworkDiagnosticsUtil.inferCountryCode(it.name, it.server) }
            .filter { it != "INT" }
            .distinct()
            .sorted()
    }

    val top3FastestIds = remember(servers) {
        servers.filter { it.lastLatency > 0L }
            .sortedBy { it.lastLatency }
            .take(3)
            .mapIndexed { index, sc -> sc.id to (index + 1) }
            .toMap()
    }

    val visibleOrderedIds = remember(filteredAndSortedServers) {
        filteredAndSortedServers.map { it.id }
    }

    val dragDropState = rememberLazyColumnDragDropState(
        listState = lazyListState,
        orderedIds = visibleOrderedIds,
        onMove = { fromIdx, toIdx ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onReorderServers(visibleOrderedIds, fromIdx, toIdx)
        }
    )

    LaunchedEffect(qrDialogServer) {
        val server = qrDialogServer
        if (server != null) {
            val uri = ConfigParser.toUri(server)
            qrBitmap = QrCodeGenerator.generateQrBitmap(
                content = uri,
                size = 600,
                foregroundColor = android.graphics.Color.BLACK,
                backgroundColor = android.graphics.Color.WHITE
            )
        } else {
            qrBitmap = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Clean v2rayNG Header Row (Title + Sort + All Tools in ⋮ Three-Dots Menu)
            val activeSubObj = subscriptions.firstOrNull { it.id == selectedGroupFilter }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            activeSubObj != null -> "${activeSubObj.name} (${filteredAndSortedServers.size})"
                            selectedGroupFilter == -1L -> "رایگان و دستی (${filteredAndSortedServers.size})"
                            else -> "کانفیگ‌های پمپ‌نت (${filteredAndSortedServers.size})"
                        },
                        color = palette.textPrimary,
                        fontFamily = PompFonts.fantasyPersian,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val healthyCount = filteredAndSortedServers.count { it.lastLatency > 0L }
                    val bestPing = filteredAndSortedServers.filter { it.lastLatency > 0L }.minOfOrNull { it.lastLatency }
                    Text(
                        text = buildString {
                            append("سالم: $healthyCount")
                            if (bestPing != null) append(" • بهترین: ${bestPing}ms")
                            append(" • VLESS • Hysteria2 • Reality")
                        },
                        color = palette.primaryGlow,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (isTestingAll || isFetchingFreeConfigs || isUpdatingSubscriptions) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(end = 6.dp).size(18.dp),
                            color = palette.cyberGlow,
                            strokeWidth = 2.dp
                        )
                    }

                    // Two-column / Single-column server view switch
                    IconButton(
                        onClick = { onToggleTwoColumnServers(!twoColMode) },
                        modifier = Modifier.size(38.dp).testTag("header_two_column_toggle")
                    ) {
                        Icon(
                            imageVector = if (twoColMode) Icons.Default.ViewAgenda else Icons.Default.GridView,
                            contentDescription = "تغییر نمای ۱ یا ۲ ستونه سرورها",
                            tint = if (twoColMode) palette.primaryAccent else palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // v2rayNG Signature Quick Real-Delay Test Icon Button
                    IconButton(
                        onClick = { onTestAllAndSort(filteredAndSortedServers) },
                        enabled = !isTestingAll && filteredAndSortedServers.isNotEmpty(),
                        modifier = Modifier.size(40.dp).testTag("header_quick_ping_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = "تست پینگ واقعی همه",
                            tint = palette.accentSuccess,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    // v2rayNG Signature Quick Add Icon Button
                    IconButton(
                        onClick = { showAddMenu = true },
                        modifier = Modifier.size(40.dp).testTag("header_quick_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "افزودن کانفیگ",
                            tint = palette.cyberGlow,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Complete v2rayNG Three-Dots Menu (⋮): Fastest #1, Real Ping, Free Configs, WARP, Sort, Import & Group Tools
                    Box {
                        IconButton(
                            onClick = { showToolsMenu = true },
                            modifier = Modifier.size(40.dp).testTag("server_tools_menu_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "منوی سه‌نقطه ابزارها", tint = palette.primaryGlow, modifier = Modifier.size(22.dp))
                        }
                        DropdownMenu(
                            expanded = showToolsMenu,
                            onDismissRequest = {
                                showToolsMenu = false
                                showSortMenu = false
                            }
                        ) {
                            DropdownMenuItem(
                                text = { Text("🚀 اتصال به سریع‌ترین #۱ (همین بخش)", fontWeight = FontWeight.Black) },
                                modifier = Modifier.testTag("auto_fastest_server_button"),
                                onClick = {
                                    showToolsMenu = false
                                    launchWithVpnPermission(null)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🌐 دریافت کانفیگ رایگان (گیت‌هاب و کانال‌ها)") },
                                modifier = Modifier.testTag("configs_fetch_free_button"),
                                onClick = {
                                    showToolsMenu = false
                                    onFetchFreeConfigs()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("⚡ تست پینگ واقعی همین بخش (Real Delay)") },
                                modifier = Modifier.testTag("configs_instant_real_ping_button"),
                                onClick = {
                                    showToolsMenu = false
                                    onTestAllAndSort(filteredAndSortedServers)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("📡 تست پینگ TCP همین بخش (فوری)") },
                                modifier = Modifier.testTag("test_all_tcp_ping_button"),
                                onClick = {
                                    showToolsMenu = false
                                    onTestAllTcpPings(filteredAndSortedServers)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🏁 مرتب‌سازی سرعتی (کم‌ترین پینگ #۱)") },
                                modifier = Modifier.testTag("configs_sort_fastest_button"),
                                onClick = {
                                    showToolsMenu = false
                                    onChangeSortMode(ServerSortMode.LATENCY_ASC)
                                    onSortFastestNow()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("⏱️ سورت خودکار ۳۰ دقیقه‌ای (ICMP/TCP کم‌ترین پینگ)") },
                                modifier = Modifier.testTag("configs_auto_sort_30m_button"),
                                onClick = {
                                    showToolsMenu = false
                                    onChangeSortMode(ServerSortMode.LATENCY_ASC)
                                    onTestAllTcpPings(null)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (showSortMenu) "🔼 بستن حالت‌های مرتب‌سازی" else "↕️ مرتب‌سازی: ${sortMode.labelFa}",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                modifier = Modifier.testTag("sort_menu_button"),
                                onClick = { showSortMenu = !showSortMenu }
                            )
                            if (showSortMenu) {
                                ServerSortMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (mode == sortMode) "   ✓ ${mode.labelFa}" else "   • ${mode.labelFa}",
                                                fontSize = 12.sp,
                                                fontWeight = if (mode == sortMode) FontWeight.Bold else FontWeight.Normal,
                                                color = if (mode == sortMode) palette.primaryGlow else palette.textSecondary
                                            )
                                        },
                                        onClick = {
                                            onChangeSortMode(mode)
                                            showSortMenu = false
                                            showToolsMenu = false
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = palette.borderSubtle)
                            DropdownMenuItem(
                                text = { Text("📷 اسکن بارکد QR با دوربین") },
                                modifier = Modifier.testTag("qr_scanner_button"),
                                onClick = {
                                    showToolsMenu = false
                                    onOpenScanner()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("📋 وارد کردن از کلیپ‌بورد (کیبورد)") },
                                modifier = Modifier.testTag("import_clipboard_button"),
                                onClick = {
                                    showToolsMenu = false
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = clipboard.primaryClip
                                    if (clip != null && clip.itemCount > 0) {
                                        val text = clip.getItemAt(0).text?.toString() ?: ""
                                        val targetSubId = selectedGroupFilter?.takeIf { it > 0L }
                                        val count = onImportFromClipboard(text, targetSubId)
                                        Toast.makeText(
                                            context,
                                            if (count > 0) "$count کانفیگ در این بخش وارد شد" else "کانفیگ معتبری در کلیپ‌بورد یافت نشد",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(context, "کلیپ‌بورد خالی است", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("📁 وارد کردن از فایل کانفیگ") },
                                modifier = Modifier.testTag("import_file_button"),
                                onClick = {
                                    showToolsMenu = false
                                    filePickerLauncher.launch("*/*")
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("☁️ ساخت اکانت Cloudflare WARP واقعی") },
                                onClick = {
                                    showToolsMenu = false
                                    onGenerateWarpConfig()
                                }
                            )
                            if (activeSubObj != null) {
                                DropdownMenuItem(
                                    text = { Text("🔄 آپدیت اشتراک «${activeSubObj.name}»") },
                                    onClick = {
                                        showToolsMenu = false
                                        onUpdateSingleSubscription(activeSubObj.id)
                                    }
                                )
                            } else if (subscriptions.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("🔄 آپدیت همه اشتراک‌ها الان") },
                                    onClick = {
                                        showToolsMenu = false
                                        onUpdateAllSubscriptions()
                                    }
                                )
                            }
                            HorizontalDivider(color = palette.borderSubtle)
                            DropdownMenuItem(
                                text = {
                                    Text(if (hideServerAddresses) "👁️ نمایش آدرس واقعی سرورها" else "🔒 مخفی‌سازی آدرس IP سرورها")
                                },
                                onClick = {
                                    showToolsMenu = false
                                    onToggleHideAddresses(!hideServerAddresses)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("⚡ کپی فقط سرورهای سالم این بخش") },
                                onClick = {
                                    showToolsMenu = false
                                    val healthy = ServerSortUtil.sortServers(
                                        filteredAndSortedServers.filter {
                                            it.lastLatency > 0L && !ExclusiveSubscriptions.isProtectedServer(it, protectedSubIds)
                                        },
                                        ServerSortMode.LATENCY_ASC
                                    )
                                    if (healthy.isEmpty()) {
                                        Toast.makeText(context, "کانفیگ سالم قابل اشتراک‌گذاری یافت نشد", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val exported = healthy.joinToString("\n") { ConfigParser.toUri(it) }
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Healthy V2Ray Configs", exported))
                                        Toast.makeText(context, "${healthy.size} کانفیگ سالم کپی شد ✓", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🧹 حذف سرورهای تکراری") },
                                onClick = {
                                    showToolsMenu = false
                                    onRemoveDuplicates { count ->
                                        Toast.makeText(context, "$count سرور تکراری حذف شد", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("❌ حذف سرورهای تایم‌اوت (خراب)") },
                                onClick = {
                                    showToolsMenu = false
                                    onRemoveFailed { count ->
                                        Toast.makeText(context, "$count سرور ناموفق حذف شد", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🔄 پاک کردن نتایج پینگ") },
                                onClick = {
                                    showToolsMenu = false
                                    onClearLatencies()
                                    Toast.makeText(context, "نتایج پینگ پاک شدند", Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("📋 کپی همه لینک‌های لیست فعلی") },
                                onClick = {
                                    showToolsMenu = false
                                    val exportable = filteredAndSortedServers.filterNot {
                                        ExclusiveSubscriptions.isProtectedServer(it, protectedSubIds)
                                    }
                                    if (exportable.isEmpty()) {
                                        Toast.makeText(context, "کانفیگ‌های اختصاصی اپ قابل کپی نیستند 🔒", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val exported = exportable.joinToString("\n") { ConfigParser.toUri(it) }
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("V2Ray Export", exported))
                                        Toast.makeText(
                                            context,
                                            "${exportable.size} کانفیگ در کلیپ‌بورد کپی شد",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("📦 خروجی پشتیبان Base64 (ساب‌اسکریپشن)") },
                                modifier = Modifier.testTag("configs_export_base64_button"),
                                onClick = {
                                    showToolsMenu = false
                                    val exportable = filteredAndSortedServers.filterNot {
                                        ExclusiveSubscriptions.isProtectedServer(it, protectedSubIds)
                                    }
                                    val raw = exportable.mapNotNull {
                                        ConfigParser.toUri(it).takeIf { u -> u.isNotBlank() }
                                    }.joinToString("\n")
                                    if (raw.isBlank()) {
                                        Toast.makeText(context, "کانفیگ قابل خروجی یافت نشد 🔒", Toast.LENGTH_SHORT).show()
                                    } else {
                                        val b64 = android.util.Base64.encodeToString(
                                            raw.toByteArray(Charsets.UTF_8),
                                            android.util.Base64.NO_WRAP
                                        )
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("MoeinVenom & Pompnet Base64 Backup", b64))
                                        Toast.makeText(
                                            context,
                                            "پشتیبان Base64 (${exportable.size} کانفیگ) کپی شد ✓",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🎯 پاکسازی هوشمند (تکراری + خراب) + مرتب‌سازی") },
                                modifier = Modifier.testTag("configs_smart_cleanup_button"),
                                onClick = {
                                    showToolsMenu = false
                                    onRemoveDuplicates { dupCnt ->
                                        onRemoveFailed { failCnt ->
                                            onChangeSortMode(ServerSortMode.LATENCY_ASC)
                                            onSortFastestNow()
                                            Toast.makeText(
                                                context,
                                                "پاکسازی کامل شد ($dupCnt تکراری، $failCnt خراب حذف شد) ⚡",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // FREE CONFIGS | کانفیگ‌های رایگان Dashboard Card
            val freeHealthyTotal = servers.count { it.lastLatency > 0L }
            val freeInactiveTotal = (servers.size - freeHealthyTotal).coerceAtLeast(0)
            val enabledSourceCount = freeConfigSources.count { it.enabled }
            val syncTimeLabel = remember(lastDailyFreeSyncMs) {
                if (lastDailyFreeSyncMs <= 0L) {
                    "هنوز همگام‌سازی نشده"
                } else {
                    val mins = ((System.currentTimeMillis() - lastDailyFreeSyncMs) / 60_000L).coerceAtLeast(0L)
                    when {
                        mins < 1L -> "هم‌اکنون"
                        mins < 60L -> "$mins دقیقه پیش"
                        mins < 1440L -> "${mins / 60L} ساعت پیش"
                        else -> "${mins / 1440L} روز پیش"
                    }
                }
            }
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .testTag("free_configs_warpi_card"),
                borderColor = palette.primaryAccent.copy(alpha = 0.55f),
                frostAlpha = 0.90f
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FREE CONFIGS | کانفیگ‌های رایگان",
                                color = palette.primaryGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "فعال: $freeHealthyTotal • غیرفعال: $freeInactiveTotal • آخرین آپدیت: $syncTimeLabel",
                                color = palette.textSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(palette.bgCardElevated.copy(alpha = 0.85f))
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(9.dp))
                                .clickable { showFreeSourcesDialog = true }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("open_free_sources_dialog_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "منابع ($enabledSourceCount)",
                                    color = palette.textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(7.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onFetchFreeConfigs,
                            enabled = !isFetchingFreeConfigs,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier.weight(1f).height(36.dp).testTag("free_configs_sync_button")
                        ) {
                            if (isFetchingFreeConfigs) {
                                CircularProgressIndicator(modifier = Modifier.size(13.dp), color = palette.onPrimaryAccent, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(5.dp))
                            } else {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, tint = palette.onPrimaryAccent, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = if (isFetchingFreeConfigs) "در حال دریافت…" else "بروزرسانی رایگان",
                                color = palette.onPrimaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = {
                                val prepareIntent = VpnService.prepare(context)
                                if (prepareIntent != null) {
                                    pendingServerToConnect = null
                                    pendingFetchAndAutoConnect = true
                                    vpnPrepareLauncher.launch(prepareIntent)
                                } else {
                                    onFetchAndAutoConnect()
                                }
                            },
                            enabled = !isFetchingFreeConfigs,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentSuccess),
                            shape = RoundedCornerShape(11.dp),
                            modifier = Modifier.weight(1f).height(36.dp).testTag("free_configs_auto_connect_button")
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "اتصال خودکار #۱",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Clean Full-Width Search Input (Fastest #1 and all tools now cleanly reside inside ⋮ menu)
            if (servers.isNotEmpty()) {
                androidx.compose.foundation.text.BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = palette.textPrimary,
                        fontSize = 12.sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp)
                        .height(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bgCardElevated)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    decorationBox = { innerTextField ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = palette.cyberGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text("جستجوی نام سرور، آدرس یا پروتکل…", fontSize = 11.5.sp, color = palette.textMuted, maxLines = 1)
                                }
                                innerTextField()
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "پاک کردن",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(16.dp).clickable { searchQuery = "" }
                                )
                            }
                        }
                    }
                )
            }

            // Always-visible v2rayNG Segmented Subscription & Manual Tabs
            val manualCount = servers.count { it.subscriptionId == null || it.subscriptionId <= 0L }
            val orderedSubs = remember(subscriptions) {
                subscriptions.sortedWith(
                    compareBy<Subscription> { ExclusiveSubscriptions.displaySortPriority(it) }
                        .thenBy { it.id }
                )
            }
            val groupTabs = buildList<Pair<Long?, String>> {
                val tunnel1Sub = orderedSubs.firstOrNull { protectedSubSpecById[it.id]?.index == 4 }
                val pompNetMohammadSub = orderedSubs.firstOrNull { protectedSubSpecById[it.id]?.index == 5 }
                if (tunnel1Sub != null) {
                    val cnt = servers.count { it.subscriptionId == tunnel1Sub.id }
                    val tabTitle = "⭐ " + (protectedSubSpecById[tunnel1Sub.id]?.shortTabName ?: tunnel1Sub.name)
                    add(tunnel1Sub.id to "$tabTitle ($cnt)")
                }
                if (pompNetMohammadSub != null) {
                    val cnt = servers.count { it.subscriptionId == pompNetMohammadSub.id }
                    val tabTitle = "⭐ " + (protectedSubSpecById[pompNetMohammadSub.id]?.shortTabName ?: pompNetMohammadSub.name)
                    add(pompNetMohammadSub.id to "$tabTitle ($cnt)")
                }
                add(null to "همه (${servers.size})")
                add(-1L to "رایگان / دستی ($manualCount)")
                orderedSubs.filter { it.id != tunnel1Sub?.id && it.id != pompNetMohammadSub?.id }.forEach { sub ->
                    val cnt = servers.count { it.subscriptionId == sub.id }
                    val tabTitle = protectedSubSpecById[sub.id]?.shortTabName ?: sub.name
                    add(sub.id to "$tabTitle ($cnt)")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 7.dp)
                    .testTag("configs_subscription_tabs_row"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                groupTabs.forEach { (grpId, title) ->
                    val active = selectedGroupFilter == grpId
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                width = 1.2.dp,
                                color = if (active) palette.cyberGlow else palette.borderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .background(
                                if (active) Brush.horizontalGradient(listOf(palette.secondaryAccent, palette.deepAccent))
                                else Brush.horizontalGradient(listOf(palette.bgCardElevated, palette.bgCard))
                            )
                            .clickable { selectedGroupFilter = grpId }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("group_tab_${grpId ?: "all"}")
                    ) {
                        Text(
                            text = title,
                            color = if (active) Color.White else palette.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // Context Strip when isolated inside a specific Subscription Group (v2rayNG isolated group controls)
            if (activeSubObj != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 7.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bgCard)
                        .border(1.dp, palette.secondaryAccent.copy(alpha = 0.60f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "گروه مجزای «${activeSubObj.name}»",
                        color = palette.primaryGlow,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.secondaryAccent.copy(alpha = 0.25f))
                                .clickable(enabled = !isUpdatingSubscriptions) { onUpdateSingleSubscription(activeSubObj.id) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("group_update_single_sub_button")
                        ) {
                            Text(
                                text = "🔄 آپدیت بخش",
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.primaryAccent.copy(alpha = 0.20f))
                                .clickable(enabled = !isTestingAll) { onTestAllAndSort(filteredAndSortedServers) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("group_ping_single_sub_button")
                        ) {
                            Text(
                                text = "⚡ پینگ بخش",
                                color = palette.cyberGlow,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Favorites + Protocol Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            1.dp,
                            if (showFavoritesOnly) Color(0xFFFBBF24) else palette.borderSubtle,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { showFavoritesOnly = !showFavoritesOnly }
                        .background(
                            if (showFavoritesOnly) Color(0xFFFBBF24).copy(alpha = 0.22f)
                            else palette.bgCardElevated.copy(alpha = 0.75f)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("filter_favorites_chip")
                ) {
                    Text(
                        text = "⭐ برگزیده‌ها (${favoriteServerIds.size})",
                        color = if (showFavoritesOnly) Color(0xFFFBBF24) else palette.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                listOf(
                    "ALL" to "همه (${servers.size})",
                    "VLESS" to "VLESS",
                    "VMESS" to "VMess",
                    "TROJAN" to "Trojan",
                    "HYSTERIA2" to "Hysteria2",
                    "SHADOWSOCKS" to "Shadowsocks",
                    "WIREGUARD" to "WireGuard",
                    "CUSTOM" to "JSON",
                    "SOCKS" to "SOCKS",
                    "HTTP" to "HTTP"
                ).forEach { (protoKey, label) ->
                    val isSelected = selectedProtocolFilter == protoKey
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                1.dp,
                                if (isSelected) palette.primaryAccent else palette.borderSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedProtocolFilter = protoKey }
                            .background(if (isSelected) palette.primaryAccent else palette.bgCardElevated.copy(alpha = 0.75f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) palette.onPrimaryAccent else palette.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (detectedCountries.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp)
                        .testTag("configs_country_filter_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val allCountriesSelected = selectedCountryFilter == "ALL"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, if (allCountriesSelected) palette.primaryAccent else palette.borderSubtle, RoundedCornerShape(12.dp))
                            .clickable { selectedCountryFilter = "ALL" }
                            .background(if (allCountriesSelected) palette.primaryAccent.copy(alpha = 0.22f) else palette.bgCardElevated.copy(alpha = 0.7f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "🌍 همه کشورها",
                            color = if (allCountriesSelected) palette.primaryAccent else palette.textSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    detectedCountries.forEach { code ->
                        val active = selectedCountryFilter == code
                        val flag = NetworkDiagnosticsUtil.countryFlagEmoji(code)
                        val nameFa = NetworkDiagnosticsUtil.countryDisplayNameFa(code)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, if (active) palette.primaryAccent else palette.borderSubtle, RoundedCornerShape(12.dp))
                                .clickable { selectedCountryFilter = if (active) "ALL" else code }
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated.copy(alpha = 0.7f))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "$flag $nameFa",
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (filteredAndSortedServers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (searchQuery.isNotEmpty()) "هیچ سروری با این مشخصات یافت نشد" else "هیچ کانفیگی اضافه نشده است",
                            color = palette.textSecondary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "کانفیگ‌های VLESS Reality، VMess، Trojan، Hysteria2، Shadowsocks، WireGuard یا فایل Xray JSON خود را وارد کنید یا با یک کلیک کانفیگ واقعی دریافت کنید.",
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onFetchFreeConfigs,
                            enabled = !isFetchingFreeConfigs,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("empty_fetch_free_configs_button")
                        ) {
                            if (isFetchingFreeConfigs) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = palette.onPrimaryAccent,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (isFetchingFreeConfigs) "در حال دریافت و پینگ‌گیری..." else "🌐 دریافت کانفیگ رایگان واقعی + پینگ",
                                color = palette.onPrimaryAccent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onGenerateWarpConfig,
                            enabled = !isFetchingFreeConfigs,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("empty_generate_warp_button")
                        ) {
                            Text(
                                text = "☁️ ساخت اکانت Cloudflare WARP واقعی",
                                color = palette.primaryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("configs_lazy_list"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val uniqueServers = filteredAndSortedServers.distinctBy { it.id }
                    if (twoColMode) {
                        val pairedRows = uniqueServers.chunked(2)
                        itemsIndexed(
                            items = pairedRows,
                            key = { _, pair -> pair.joinToString("_") { it.id.toString() } },
                            contentType = { _, _ -> "server_grid_row" }
                        ) { _, pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { server ->
                                    val isSelected = selectedServerId == server.id
                                    val isLive = isSelected && vpnStatus == VpnStatus.CONNECTED
                                    val isProtected = ExclusiveSubscriptions.isProtectedServer(server, protectedSubIds)
                                    val spec = server.subscriptionId?.let { protectedSubSpecById[it] }
                                    Box(modifier = Modifier.weight(1f)) {
                                        CompactServerGridCard(
                                            server = server,
                                            isSelected = isSelected,
                                            isLive = isLive,
                                            isTestingPing = testingServerIds.contains(server.id),
                                            isProtected = isProtected,
                                            protectedSpec = spec,
                                            onSelect = { onSelectServer(server) },
                                            onConnect = { launchWithVpnPermission(server) },
                                            onTestPing = { onTestLatency(server) }
                                        )
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = uniqueServers,
                            key = { _, s -> s.id },
                            contentType = { _, _ -> "server_card" }
                        ) { _, server ->
                            val isSelected = selectedServerId == server.id
                            val isLive = isSelected && vpnStatus == VpnStatus.CONNECTED
                            val isDragging = dragDropState.draggedItemId == server.id
                            val translationY = if (isDragging) dragDropState.draggedOffsetY else 0f

                            val isProtected = ExclusiveSubscriptions.isProtectedServer(server, protectedSubIds)
                            val spec = server.subscriptionId?.let { protectedSubSpecById[it] }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem()
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .graphicsLayer {
                                        this.translationY = translationY
                                        val s = if (isDragging) 1.02f else 1f
                                        scaleX = s
                                        scaleY = s
                                    }
                            ) {
                                ServerCardItem(
                                    server = server,
                                    isSelected = isSelected,
                                    isLive = isLive,
                                    isFavorite = favoriteServerIds.contains(server.id),
                                    speedRank = top3FastestIds[server.id],
                                    isTestingPing = testingServerIds.contains(server.id),
                                    isDragging = isDragging,
                                    hideAddress = hideServerAddresses,
                                    isProtected = isProtected,
                                    protectedSpec = spec,
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        dragDropState.onDragStart(server.id)
                                    },
                                    onDragDelta = { dy -> dragDropState.onDragBy(dy) },
                                    onDragEnd = { dragDropState.onDragEnd() },
                                    onSelect = { onSelectServer(server) },
                                    onConnect = { launchWithVpnPermission(server) },
                                    onTestPing = { onTestLatency(server) },
                                    onTestTcpPing = { onTestTcpPing(server) },
                                    onToggleFavorite = { onToggleFavorite(server.id) },
                                    onInspectJson = { if (!isProtected) inspectingJsonServer = server },
                                    onEdit = { if (!isProtected) editingServer = server },
                                    onDelete = { if (!isProtected) onDeleteServer(server) },
                                    onDuplicate = { if (!isProtected) onDuplicateServer(server) },
                                    onShare = {
                                        if (!isProtected) {
                                            val uri = ConfigParser.toUri(server)
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, uri)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری کانفیگ"))
                                        }
                                    },
                                    onGenerateQr = { if (!isProtected) qrDialogServer = server }
                                )
                            }
                        }
                    }
                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }

        // Signature v2rayNG Floating Controls (Bottom-End)
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box {
                FloatingActionButton(
                    onClick = { showAddMenu = true },
                    containerColor = palette.bgCard,
                    contentColor = palette.primaryAccent,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(16.dp))
                        .testTag("add_menu_fab")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "افزودن کانفیگ", modifier = Modifier.size(24.dp))
                }

                DropdownMenu(
                    expanded = showAddMenu,
                    onDismissRequest = { showAddMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("📷 اسکن بارکد QR با دوربین") },
                        onClick = {
                            showAddMenu = false
                            onOpenScanner()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("📋 وارد کردن از کلیپ‌بورد") },
                        onClick = {
                            showAddMenu = false
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = clipboard.primaryClip
                            if (clip != null && clip.itemCount > 0) {
                                val text = clip.getItemAt(0).text?.toString() ?: ""
                                val targetSubId = selectedGroupFilter?.takeIf { it > 0L }
                                val count = onImportFromClipboard(text, targetSubId)
                                Toast.makeText(
                                    context,
                                    if (count > 0) "$count کانفیگ با موفقیت وارد شد" else "کانفیگ معتبری در کلیپ‌بورد یافت نشد",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(context, "کلیپ‌بورد خالی است", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("📁 انتخاب فایل کانفیگ (.json, .txt, .conf)") },
                        onClick = {
                            showAddMenu = false
                            filePickerLauncher.launch("*/*")
                        }
                    )
                    HorizontalDivider(color = palette.borderSubtle)
                    DropdownMenuItem(
                        text = { Text("⚡ افزودن دستی VLESS Reality") },
                        onClick = {
                            showAddMenu = false
                            manualProtocol = "VLESS"
                            isAddingManual = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("⚡ افزودن دستی VMess") },
                        onClick = {
                            showAddMenu = false
                            manualProtocol = "VMESS"
                            isAddingManual = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("⚡ افزودن دستی Trojan") },
                        onClick = {
                            showAddMenu = false
                            manualProtocol = "TROJAN"
                            isAddingManual = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("🚀 افزودن دستی Hysteria2") },
                        onClick = {
                            showAddMenu = false
                            manualProtocol = "HYSTERIA2"
                            isAddingManual = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("⚡ افزودن دستی Shadowsocks") },
                        onClick = {
                            showAddMenu = false
                            manualProtocol = "SHADOWSOCKS"
                            isAddingManual = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("⚡ افزودن دستی WireGuard") },
                        onClick = {
                            showAddMenu = false
                            manualProtocol = "WIREGUARD"
                            isAddingManual = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("🧩 افزودن کانفیگ خام Xray JSON") },
                        onClick = {
                            showAddMenu = false
                            manualProtocol = "CUSTOM"
                            isAddingManual = true
                        }
                    )
                }
            }

            val isConnected = vpnStatus == VpnStatus.CONNECTED
            val isConnecting = vpnStatus == VpnStatus.CONNECTING

            FloatingActionButton(
                onClick = {
                    if (isConnected || isConnecting) {
                        onDisconnect()
                    } else {
                        val active = servers.find { it.id == selectedServerId } ?: servers.firstOrNull()
                        launchWithVpnPermission(active)
                    }
                },
                containerColor = if (isConnected) palette.accentSuccess else palette.primaryAccent,
                contentColor = if (isConnected) Color.White else palette.onPrimaryAccent,
                shape = CircleShape,
                modifier = Modifier
                    .size(62.dp)
                    .border(
                        width = 2.dp,
                        color = if (isConnected) palette.accentSuccess else palette.secondaryAccent,
                        shape = CircleShape
                    )
                    .testTag("v2ray_main_connect_fab")
            ) {
                if (isConnecting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        color = palette.onPrimaryAccent,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        imageVector = if (isConnected) Icons.Default.PowerSettingsNew else Icons.Default.Bolt,
                        contentDescription = if (isConnected) "قطع اتصال" else "اتصال V2Ray",
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }

    // Live Xray-core JSON Structure Inspector Dialog (blocked for protected servers)
    if (inspectingJsonServer != null && !ExclusiveSubscriptions.isProtectedServer(inspectingJsonServer!!, protectedSubIds)) {
        XrayJsonInspectorDialog(
            server = inspectingJsonServer!!,
            routingSettings = routingSettings,
            onDismiss = { inspectingJsonServer = null }
        )
    }

    // QR Code Display Dialog (blocked for protected servers)
    if (qrDialogServer != null && !ExclusiveSubscriptions.isProtectedServer(qrDialogServer!!, protectedSubIds)) {
        Dialog(onDismissRequest = { qrDialogServer = null }) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("config_qr_dialog"),
                frostAlpha = 0.88f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = qrDialogServer!!.name,
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${qrDialogServer!!.protocol} - ${qrDialogServer!!.server}:${qrDialogServer!!.port}",
                        color = palette.primaryAccent,
                        fontSize = 12.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    if (qrBitmap != null) {
                        Box(
                            modifier = Modifier
                                .size(240.dp)
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = "QR Code",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.size(240.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.primaryAccent)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val uri = ConfigParser.toUri(qrDialogServer!!)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("V2Ray Config", uri))
                                Toast.makeText(context, "لینک کانفیگ کپی شد", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("کپی", color = palette.textPrimary, fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                val uri = ConfigParser.toUri(qrDialogServer!!)
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, uri)
                                }
                                context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری کانفیگ"))
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ارسال", color = palette.textPrimary, fontSize = 12.sp)
                        }

                        Button(
                            onClick = { qrDialogServer = null },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent)
                        ) {
                            Text("بستن", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    // Manual Add / Edit Dialog (never opens for protected exclusive servers)
    val safeEditingServer = editingServer?.takeUnless { ExclusiveSubscriptions.isProtectedServer(it, protectedSubIds) }
    if (isAddingManual || safeEditingServer != null) {
        val serverToEdit = safeEditingServer
        ConfigEditDialog(
            initialConfig = serverToEdit ?: ServerConfig(
                name = "سرور جدید $manualProtocol",
                protocol = manualProtocol,
                server = "",
                port = when (manualProtocol) {
                    "HYSTERIA2" -> 443
                    "WIREGUARD" -> 2408
                    "SOCKS" -> 1080
                    else -> 443
                },
                transport = when (manualProtocol) {
                    "VLESS" -> "tcp"
                    "HYSTERIA2" -> "hysteria"
                    "WIREGUARD" -> "udp"
                    "CUSTOM" -> "custom"
                    else -> "ws"
                },
                tlsSettings = when (manualProtocol) {
                    "VLESS" -> "reality"
                    "HYSTERIA2" -> "tls"
                    "TROJAN" -> "tls"
                    else -> "none"
                }
            ),
            isNew = serverToEdit == null,
            onDismiss = {
                isAddingManual = false
                editingServer = null
            },
            onSave = { saved ->
                onSaveServer(saved)
                isAddingManual = false
                editingServer = null
            }
        )
    }

    if (showFreeSourcesDialog) {
        FreeConfigSourcesDialog(
            sources = freeConfigSources,
            onToggleSource = onToggleFreeConfigSource,
            onAddSource = onAddFreeConfigSource,
            onRemoveSource = onRemoveFreeConfigSource,
            onResetDefaults = onResetFreeConfigSources,
            onDismiss = { showFreeSourcesDialog = false }
        )
    }
}

@Composable
fun CompactServerGridCard(
    server: ServerConfig,
    isSelected: Boolean,
    isLive: Boolean,
    isTestingPing: Boolean,
    isProtected: Boolean = false,
    protectedSpec: ExclusiveSubscriptions.SubSpec? = null,
    onSelect: () -> Unit,
    onConnect: () -> Unit,
    onTestPing: () -> Unit
) {
    val palette = PompColors.current
    val geoVersion by NetworkDiagnosticsUtil.geoCacheVersion.collectAsState()
    val (flag, countryFa) = remember(server.name, server.server, geoVersion) {
        NetworkDiagnosticsUtil.resolveFlagAndCountryFa(server.name, server.server)
    }
    val pingColor = when {
        server.lastLatency in 1L..199L -> palette.accentSuccess
        server.lastLatency in 200L..449L -> Color(0xFFF59E0B)
        server.lastLatency >= 450L -> Color(0xFFFF7043)
        server.lastLatency == 0L -> palette.accentError
        else -> palette.textSecondary
    }
    GlassCard(
        borderColor = when {
            isLive -> palette.accentSuccess
            isSelected -> palette.primaryAccent
            else -> palette.borderSubtle
        },
        shape = RoundedCornerShape(14.dp),
        borderWidth = if (isLive || isSelected) 1.5.dp else 1.0.dp,
        frostAlpha = 0.92f,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .testTag("compact_server_card_${server.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$flag ${if (countryFa == "بین‌الملل") server.protocol else countryFa}",
                    color = palette.primaryGlow,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(enabled = !isTestingPing) { onTestPing() }
                        .background(pingColor.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isTestingPing) "…" else if (server.lastLatency > 0L) "${server.lastLatency}ms" else if (server.lastLatency == 0L) "خطا" else "تست",
                        color = pingColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = server.name,
                color = palette.textPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        protectedSpec != null -> "${server.protocol} • 🔒 ${protectedSpec.linkBadgeFa}"
                        isProtected -> "${server.protocol} • 🔒 اختصاصی اپ"
                        else -> server.protocol
                    },
                    color = if (protectedSpec != null || isProtected) palette.cyberGlow else palette.textMuted,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onConnect, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "اتصال",
                        tint = if (isLive) palette.accentSuccess else palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ServerCardItem(
    server: ServerConfig,
    isSelected: Boolean,
    isLive: Boolean,
    isFavorite: Boolean = false,
    speedRank: Int? = null,
    isTestingPing: Boolean = false,
    isDragging: Boolean = false,
    hideAddress: Boolean = false,
    isProtected: Boolean = false,
    protectedSpec: ExclusiveSubscriptions.SubSpec? = null,
    onDragStart: () -> Unit = {},
    onDragDelta: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onSelect: () -> Unit,
    onConnect: () -> Unit,
    onTestPing: () -> Unit,
    onTestTcpPing: () -> Unit = onTestPing,
    onToggleFavorite: () -> Unit = {},
    onInspectJson: () -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onShare: () -> Unit,
    onGenerateQr: () -> Unit
) {
    val palette = PompColors.current
    val borderColor = when {
        isDragging -> palette.secondaryAccent
        isLive -> palette.accentSuccess
        isSelected -> palette.primaryAccent
        else -> palette.borderSubtle
    }
    val displayHost = remember(server.server, hideAddress, isProtected) {
        when {
            isProtected -> ExclusiveSubscriptions.PROTECTED_HOST_DISPLAY
            hideAddress -> AppSecurityManager.maskAddress(server.server)
            else -> server.server
        }
    }

    GlassCard(
        borderColor = borderColor,
        shape = RoundedCornerShape(16.dp),
        borderWidth = if (isDragging) 2.dp else if (isLive || isSelected) 1.6.dp else 1.0.dp,
        frostAlpha = if (isDragging) 0.96f else 0.94f,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .testTag("server_card_${server.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            // Iconic v2rayNG active/selected vertical neon accent indicator bar
            Box(
                modifier = Modifier
                    .width(if (isLive || isSelected) 4.dp else 2.5.dp)
                    .height(92.dp)
                    .padding(vertical = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        when {
                            isLive -> palette.accentSuccess
                            isSelected -> palette.cyberGlow
                            else -> palette.borderSubtle.copy(alpha = 0.55f)
                        }
                    )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 8.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    // Tactile touch-drag handle for smooth list reordering
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.bgCardElevated.copy(alpha = 0.65f))
                            .pointerInput(server.id) {
                                detectDragGestures(
                                    onDragStart = { onDragStart() },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        onDragDelta(dragAmount.y)
                                    },
                                    onDragEnd = { onDragEnd() },
                                    onDragCancel = { onDragEnd() }
                                )
                            }
                            .testTag("drag_handle_${server.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = "جابه‌جایی با درگ",
                            tint = if (isDragging) palette.secondaryAccent else palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val isRealityVless = server.protocol.equals("VLESS", true) && server.tlsSettings.equals("reality", true)
                    val badgeBg = when (server.protocol.uppercase()) {
                        "VLESS" -> if (isRealityVless) palette.primaryAccent else palette.violetAccent
                        "VMESS" -> Color(0xFF7C3AED)
                        "TROJAN" -> Color(0xFFE11D48)
                        "HYSTERIA2" -> Color(0xFF0891B2)
                        "SHADOWSOCKS" -> Color(0xFF059669)
                        "WIREGUARD" -> Color(0xFFDB2777)
                        "CUSTOM" -> Color(0xFF9333EA)
                        else -> Color(0xFFD97706)
                    }
                    val badgeFg = if (isRealityVless) palette.onPrimaryAccent else Color.White

                    Text(
                        text = if (isRealityVless) "Reality" else server.protocol,
                        color = badgeFg,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .background(badgeBg, RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )

                    if (speedRank != null && speedRank in 1..3) {
                        Spacer(modifier = Modifier.width(5.dp))
                        val medalText = when (speedRank) {
                            1 -> "🥇 #1"
                            2 -> "🥈 #2"
                            else -> "🥉 #3"
                        }
                        val medalColor = when (speedRank) {
                            1 -> Color(0xFFFBBF24)
                            2 -> Color(0xFF94A3B8)
                            else -> Color(0xFFD97706)
                        }
                        Text(
                            text = medalText,
                            color = medalColor,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .background(medalColor.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                .border(0.8.dp, medalColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val geoVersion by NetworkDiagnosticsUtil.geoCacheVersion.collectAsState()
                    val formattedServerName = remember(server.name, server.server, geoVersion) {
                        NetworkDiagnosticsUtil.formatServerNameWithFlag(server.name, server.server)
                    }

                    Text(
                        text = formattedServerName,
                        color = palette.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }

                if (isLive) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(palette.accentSuccess.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(palette.accentSuccess, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(text = "متصل", color = palette.accentSuccess, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "انتخاب شده",
                        tint = palette.primaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (protectedSpec?.index == 4 || server.name.contains("تانل ۱", true)) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF311056).copy(alpha = 0.85f))
                        .border(0.8.dp, palette.cyberGlow.copy(alpha = 0.75f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "📌 پین‌شده اول لیست • سرور اختصاصی تانل ۱ MoeinVenom",
                        color = palette.cyberGlow,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            } else if (protectedSpec?.index == 5 || server.name.contains("پمپ نت محمد")) {
                Box(
                    modifier = Modifier
                        .padding(bottom = 5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF231146).copy(alpha = 0.90f))
                        .border(0.8.dp, palette.violetAccent.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "📌 پین‌شده دوم لیست • پمپ نت محمد (قفل و خودکار)",
                        color = palette.violetAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isProtected) {
                        val protectedLabel = protectedSpec?.let { "🔒 ${it.linkRoleFa}" } ?: ExclusiveSubscriptions.PROTECTED_HOST_DISPLAY
                        "$protectedLabel • ${server.transport}${if (server.tlsSettings != "none") " • ${server.tlsSettings}" else ""}"
                    } else {
                        "$displayHost:${server.port} • ${server.transport}${if (server.tlsSettings != "none") " • ${server.tlsSettings}" else ""}"
                    },
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                val pingColor = when {
                    server.lastLatency in 1L..199L -> palette.accentSuccess
                    server.lastLatency in 200L..449L -> Color(0xFFF59E0B)
                    server.lastLatency >= 450L -> Color(0xFFFF7043)
                    server.lastLatency == 0L -> palette.accentError
                    else -> palette.textSecondary
                }
                val pingLabel = when {
                    server.lastLatency > 0L -> "${server.lastLatency} ms"
                    server.lastLatency == 0L -> "تایم‌اوت"
                    else -> "پینگ واقعی"
                }

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Quick individual TCP Socket Ping mini pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(enabled = !isTestingPing) { onTestTcpPing() }
                            .background(palette.bgCardElevated.copy(alpha = 0.78f))
                            .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(7.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("server_tcp_ping_button_${server.id}")
                    ) {
                        Text(
                            text = "TCP",
                            color = palette.primaryAccent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }

                    // Individual Real Xray Delay Ping pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isTestingPing) { onTestPing() }
                            .background(pingColor.copy(alpha = 0.14f))
                            .border(0.9.dp, pingColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("server_ping_button_${server.id}")
                    ) {
                        if (isTestingPing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                color = palette.primaryAccent,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "تست…",
                                color = palette.primaryAccent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "تست پینگ واقعی",
                                tint = pingColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = pingLabel,
                                color = pingColor,
                                fontFamily = if (server.lastLatency > 0L) PompFonts.displayCyber else PompFonts.uiBody,
                                fontSize = if (server.lastLatency > 0L) 10.sp else 10.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(32.dp).testTag("server_fav_button_${server.id}")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "برگزیده",
                            tint = if (isFavorite) Color(0xFFFBBF24) else palette.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (!isProtected) {
                        IconButton(
                            onClick = onInspectJson,
                            modifier = Modifier.size(32.dp).testTag("server_json_button_${server.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = "مشاهده Xray JSON",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    } else {
                        val badgeAccent = when (protectedSpec?.index) {
                            1 -> palette.cyberGlow
                            2 -> palette.violetAccent
                            3 -> palette.accentSuccess
                            5 -> palette.violetAccent
                            else -> palette.cyberGlow
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeAccent.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                .testTag("server_protected_badge_${server.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "اختصاصی و قفل‌شده",
                                tint = badgeAccent,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = protectedSpec?.linkBadgeFa ?: "اختصاصی اپ",
                                color = badgeAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onConnect, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "اتصال", tint = palette.accentSuccess, modifier = Modifier.size(18.dp))
                    }
                    if (!isProtected) {
                        IconButton(onClick = onGenerateQr, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.QrCode, contentDescription = "بارکد", tint = palette.primaryAccent, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = onShare, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Share, contentDescription = "اشتراک", tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = onDuplicate, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "کپی", tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "ویرایش", tint = palette.violetAccent, modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = palette.accentError, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun ConfigEditDialog(
    initialConfig: ServerConfig,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (ServerConfig) -> Unit
) {
    val palette = PompColors.current
    var name by remember { mutableStateOf(initialConfig.name) }
    var protocol by remember { mutableStateOf(initialConfig.protocol) }
    var server by remember { mutableStateOf(initialConfig.server) }
    var portStr by remember { mutableStateOf(initialConfig.port.toString()) }
    var passwordOrUuid by remember { mutableStateOf(initialConfig.passwordOrUuid) }
    var transport by remember { mutableStateOf(initialConfig.transport) }
    var tlsSettings by remember { mutableStateOf(initialConfig.tlsSettings) }
    var sni by remember { mutableStateOf(initialConfig.sni) }
    var publicKey by remember { mutableStateOf(initialConfig.publicKey) }
    var shortId by remember { mutableStateOf(initialConfig.shortId) }
    var flow by remember { mutableStateOf(initialConfig.flow) }
    var wsPath by remember { mutableStateOf(initialConfig.wsPath) }
    var wsHeaders by remember { mutableStateOf(initialConfig.wsHeaders) }
    var grpcService by remember { mutableStateOf(initialConfig.grpcServiceName) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            frostAlpha = 0.88f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Text(
                    text = if (isNew) "افزودن کانفیگ دستی" else "ویرایش کانفیگ",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام سرور (Remark)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Protocol selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("VLESS", "VMESS", "TROJAN", "HYSTERIA2", "SHADOWSOCKS", "WIREGUARD", "SOCKS", "HTTP", "CUSTOM").forEach { p ->
                        val selected = protocol.equals(p, true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) palette.primaryAccent else palette.bgCardElevated)
                                .clickable { protocol = p }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = p,
                                color = if (selected) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (protocol.equals("CUSTOM", true)) {
                    OutlinedTextField(
                        value = wsHeaders,
                        onValueChange = { wsHeaders = it },
                        label = { Text("متن کامل Xray JSON (outbounds / routing)") },
                        placeholder = { Text("{\"outbounds\": [...]}") },
                        minLines = 6,
                        maxLines = 12,
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = server,
                            onValueChange = { server = it },
                            label = { Text("آدرس سرور / IP") },
                            modifier = Modifier.weight(2f)
                        )
                        OutlinedTextField(
                            value = portStr,
                            onValueChange = { portStr = it },
                            label = { Text("پورت") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = passwordOrUuid,
                        onValueChange = { passwordOrUuid = it },
                        label = {
                            Text(
                                when {
                                    protocol.equals("WIREGUARD", true) -> "Private Key"
                                    protocol.equals("HYSTERIA2", true) -> "رمز عبور Hysteria2"
                                    protocol.equals("SOCKS", true) || protocol.equals("HTTP", true) -> "user:pass (اختیاری)"
                                    else -> "UUID / رمز عبور"
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (protocol.equals("HYSTERIA2", true)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = sni,
                            onValueChange = { sni = it },
                            label = { Text("SNI") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = wsHeaders,
                            onValueChange = { wsHeaders = it },
                            label = { Text("Obfs Salamander Password (اختیاری)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = wsPath,
                            onValueChange = { wsPath = it },
                            label = { Text("Port Hopping mport (مثال: 20000-40000)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (protocol.equals("WIREGUARD", true)) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = publicKey,
                            onValueChange = { publicKey = it },
                            label = { Text("Peer Public Key") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = wsPath,
                            onValueChange = { wsPath = it },
                            label = { Text("Local Address (مثال: 172.16.0.2/32)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = transport,
                                onValueChange = { transport = it },
                                label = { Text("انتقال (tcp/ws/grpc/xhttp)") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tlsSettings,
                                onValueChange = { tlsSettings = it },
                                label = { Text("امنیت (none/tls/reality)") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = sni,
                            onValueChange = { sni = it },
                            label = { Text("SNI (نام دامنه)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (tlsSettings.equals("reality", true)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = publicKey,
                                onValueChange = { publicKey = it },
                                label = { Text("Reality Public Key (pbk)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = shortId,
                                onValueChange = { shortId = it },
                                label = { Text("Reality Short ID (sid)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = flow,
                                onValueChange = { flow = it },
                                label = { Text("Flow (مثال: xtls-rprx-vision)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (transport.equals("ws", true) || transport.equals("httpupgrade", true) || transport.equals("xhttp", true)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = wsPath,
                                onValueChange = { wsPath = it },
                                label = { Text("مسیر (Path)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = wsHeaders,
                                onValueChange = { wsHeaders = it },
                                label = { Text("Host Header (اختیاری)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (transport.equals("grpc", true)) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = grpcService,
                                onValueChange = { grpcService = it },
                                label = { Text("نام سرویس gRPC") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (validationError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = validationError!!,
                        color = palette.accentError,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("انصراف", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val candidate = if (protocol.equals("CUSTOM", true)) {
                                val parsedCustom = ConfigParser.parse(wsHeaders)
                                (parsedCustom ?: initialConfig).copy(
                                    id = initialConfig.id,
                                    name = name.ifBlank { parsedCustom?.name ?: "Custom Xray JSON" },
                                    protocol = "CUSTOM",
                                    wsHeaders = wsHeaders.trim()
                                )
                            } else {
                                val port = portStr.toIntOrNull() ?: -1
                                initialConfig.copy(
                                    name = name.ifBlank { "سرور $server" },
                                    protocol = protocol.uppercase(),
                                    server = server.trim(),
                                    port = port,
                                    passwordOrUuid = passwordOrUuid.trim(),
                                    transport = transport.lowercase().trim(),
                                    tlsSettings = tlsSettings.lowercase().trim(),
                                    sni = sni.trim(),
                                    publicKey = publicKey.trim(),
                                    shortId = shortId.trim(),
                                    flow = flow.trim(),
                                    wsPath = wsPath.trim(),
                                    wsHeaders = wsHeaders.trim(),
                                    networkType = if (protocol.equals("HYSTERIA2", true) && wsHeaders.isNotBlank()) "salamander" else initialConfig.networkType,
                                    grpcServiceName = grpcService.trim()
                                )
                            }
                            val err = com.example.core.V2rayConfigGenerator.validateServerConfig(candidate)
                            if (err != null) {
                                validationError = err
                            } else {
                                validationError = null
                                onSave(candidate)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent)
                    ) {
                        Text("ذخیره", color = Color.White)
                    }
                }
            }
        }
    }
}
