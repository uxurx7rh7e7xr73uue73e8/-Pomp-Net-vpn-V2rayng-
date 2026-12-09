package com.example.freeconfig.ui

import android.app.Activity
import android.net.VpnService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.core.VpnRoutingSettings
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.freeconfig.FreeConfigItem
import com.example.freeconfig.FreeConfigNetworkEngine
import com.example.freeconfig.FreeConfigViewModel
import com.example.freeconfig.NetworkToolsState
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import kotlinx.coroutines.launch

private enum class MahsaSectionTab {
    CONFIGS,
    IP_AND_WARP,
    ANTI_DPI_AND_CHAIN
}

@Composable
fun PompMahsaEngineScreen(
    viewModel: FreeConfigViewModel,
    routingSettings: VpnRoutingSettings = VpnRoutingSettings(),
    onUpdateRoutingSettings: (VpnRoutingSettings) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sessionState by viewModel.sessionState.collectAsState()
    val allItems by viewModel.items.collectAsState()
    val selectedConfigId by viewModel.selectedConfigId.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val testingConfigIds by viewModel.testingConfigIds.collectAsState()
    val speedTestingConfigId by viewModel.speedTestingConfigId.collectAsState()
    val toolsState by viewModel.toolsState.collectAsState()
    val actionMessage by viewModel.actionMessage.collectAsState()

    var pendingVpnItem by remember { mutableStateOf<FreeConfigItem?>(null) }
    var pendingJsonToSave by remember { mutableStateOf<String?>(null) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val item = pendingVpnItem
        pendingVpnItem = null
        if (result.resultCode == Activity.RESULT_OK && item != null) {
            viewModel.connectFreeConfig(context, item)
        } else if (result.resultCode != Activity.RESULT_OK) {
            Toast.makeText(context, "مجوز سرویس VPN تایید نشد", Toast.LENGTH_SHORT).show()
        }
    }

    val createJsonFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = pendingJsonToSave
        pendingJsonToSave = null
        if (uri != null && !json.isNullOrBlank()) {
            val savedOk = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                true
            }.getOrDefault(false)
            Toast.makeText(
                context,
                if (savedOk) "فایل JSON با موفقیت ذخیره شد ✓" else "ذخیره فایل ناموفق بود",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onMahsaEngineEntered()
    }

    LaunchedEffect(actionMessage) {
        if (!actionMessage.isNullOrBlank()) {
            runCatching { Toast.makeText(context, actionMessage, Toast.LENGTH_LONG).show() }
            viewModel.clearActionMessage()
        }
    }

    fun requestVpnConnect(item: FreeConfigItem) {
        val prep = VpnService.prepare(context)
        if (prep != null) {
            pendingVpnItem = item
            vpnPermissionLauncher.launch(prep)
        } else {
            viewModel.connectFreeConfig(context, item)
        }
    }

    PompMahsaEngineScreenContent(
        sessionState = sessionState,
        allItems = allItems,
        selectedConfigId = selectedConfigId,
        isRefreshing = isRefreshing,
        testingConfigIds = testingConfigIds,
        speedTestingConfigId = speedTestingConfigId,
        toolsState = toolsState,
        routingSettings = routingSettings,
        onUpdateRoutingSettings = onUpdateRoutingSettings,
        onFetchMahsaPack = { viewModel.fetchMahsaV19Pack() },
        onConnectItem = { requestVpnConnect(it) },
        onDisconnectVpn = { viewModel.disconnectVpn(context) },
        onSelectConfig = { viewModel.selectConfig(it) },
        onLocateActiveConfig = { viewModel.locateCurrentActiveConfig() },
        onTestSinglePing = { viewModel.testSinglePing(it) },
        onTestSpeed = { item -> viewModel.runRealSpeedTest(item.id) },
        onDeleteConfig = { viewModel.deleteConfig(it) },
        onBatchDelete = { viewModel.batchDeleteConfigs(it) },
        onExportBatch = { ids, asOutbounds -> viewModel.exportBatchLinksOrJson(ids, asOutbounds, routingSettings) },
        onExportSingleOutbound = { item -> FreeConfigNetworkEngine.buildOutboundsOnlyJson(listOf(item), routingSettings) },
        onSaveJsonToFile = { jsonContent, fileName ->
            pendingJsonToSave = jsonContent
            createJsonFileLauncher.launch(fileName)
        },
        onBuildFullJson = { id -> viewModel.buildFullXrayJsonForConfig(id, routingSettings) },
        onScanConfigIps = { customIps -> viewModel.scanCleanIpsWithSelectedConfig(customIps) },
        onApplyScannedIp = { ip -> viewModel.applyCleanIpToSingleConfig(null, ip) },
        onRefreshWarpKeys = { viewModel.refreshWarpAndChainKeys(routingSettings, onUpdateRoutingSettings) },
        onGenerateWarpInWarp = { viewModel.generateWarpInWarpFreeConfig() },
        onActivateMasqueWarp = { viewModel.activateMasqueStealthWarpFree(routingSettings, onUpdateRoutingSettings) },
        onApplyFragmentPreset = { p, l, i -> viewModel.applyMahsaFragmentPreset(p, l, i, routingSettings, onUpdateRoutingSettings) },
        onCreateServerless = { viewModel.addServerlessMahsaFragmentConfig(routingSettings) },
        onCreateChainedConfig = { host, port, label -> viewModel.createChainedProxyConfig(null, host, port, label) },
        modifier = modifier
    )
}

@Composable
fun PompMahsaEngineScreenContent(
    sessionState: VpnSessionState,
    allItems: List<FreeConfigItem>,
    selectedConfigId: String?,
    isRefreshing: Boolean,
    testingConfigIds: Set<String>,
    speedTestingConfigId: String?,
    toolsState: NetworkToolsState,
    routingSettings: VpnRoutingSettings,
    onUpdateRoutingSettings: (VpnRoutingSettings) -> Unit = {},
    onFetchMahsaPack: () -> Unit = {},
    onConnectItem: (FreeConfigItem) -> Unit = {},
    onDisconnectVpn: () -> Unit = {},
    onSelectConfig: (String) -> Unit = {},
    onLocateActiveConfig: () -> FreeConfigItem? = { null },
    onTestSinglePing: (FreeConfigItem) -> Unit = {},
    onTestSpeed: (FreeConfigItem) -> Unit = {},
    onDeleteConfig: (String) -> Unit = {},
    onBatchDelete: (Set<String>) -> Unit = {},
    onExportBatch: (Set<String>, Boolean) -> String = { _, _ -> "" },
    onExportSingleOutbound: (FreeConfigItem) -> String = { "{}" },
    onSaveJsonToFile: (String, String) -> Unit = { _, _ -> },
    onBuildFullJson: (String?) -> String = { "{}" },
    onScanConfigIps: (String) -> Unit = {},
    onApplyScannedIp: (String) -> Unit = {},
    onRefreshWarpKeys: () -> Unit = {},
    onGenerateWarpInWarp: () -> Unit = {},
    onActivateMasqueWarp: () -> Unit = {},
    onApplyFragmentPreset: (String, String, String) -> Unit = { _, _, _ -> },
    onCreateServerless: () -> Unit = {},
    onCreateChainedConfig: (String, Int, String) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isFa = LocalAppLanguage.current == AppLanguage.FA
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var activeTab by remember { mutableStateOf(MahsaSectionTab.CONFIGS) }
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("ALL") } // ALL, MAHSA, WARP, CHAIN_SERVERLESS
    var batchMode by remember { mutableStateOf(false) }
    var selectedBatchIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val displayedItems = remember(allItems, searchQuery, categoryFilter) {
        var base = allItems.distinctBy { it.id }
        base = when (categoryFilter) {
            "MAHSA" -> base.filter {
                it.sourceLabel.contains("همراه اول", true) ||
                    it.sourceLabel.contains("ایرانسل", true) ||
                    it.sourceLabel.contains("مهسا", true)
            }
            "WARP" -> base.filter {
                it.protocol.equals("WIREGUARD", true) || it.sourceLabel.contains("WARP", true)
            }
            "CHAIN_SERVERLESS" -> base.filter {
                it.protocol.equals("CUSTOM", true) || it.sourceLabel.contains("زنجیره", true) || it.sourceLabel.contains("سرورلس", true)
            }
            else -> base
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            base = base.filter {
                it.name.lowercase().contains(q) ||
                    it.server.lowercase().contains(q) ||
                    it.protocol.lowercase().contains(q) ||
                    it.sourceLabel.lowercase().contains(q)
            }
        }
        base.sortedWith(
            compareBy<FreeConfigItem> {
                val isMahsaFirst = it.sourceLabel.contains("مهسا", true) ||
                    it.sourceLabel.contains("همراه اول", true) ||
                    it.sourceLabel.contains("ایرانسل", true) ||
                    it.protocol.equals("WIREGUARD", true)
                if (isMahsaFirst) 0 else 1
            }.thenBy { if (it.pingMs > 0L) 0 else if (it.pingMs == -1L) 1 else 2 }
                .thenBy { if (it.pingMs > 0L) it.pingMs else Long.MAX_VALUE }
        )
    }

    val selectedItem = remember(allItems, selectedConfigId, sessionState.activeFreeConfigId) {
        val targetId = sessionState.activeFreeConfigId ?: selectedConfigId
        allItems.firstOrNull { it.id == targetId } ?: displayedItems.firstOrNull { it.isSupportedByCore && it.isEnabled }
    }

    val bgBrush = Brush.verticalGradient(
        listOf(
            FreeConfigNeonPalette.DeepBlack,
            Color(0xFF071C22),
            FreeConfigNeonPalette.DeepBlack
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .testTag("pomp_mahsa_engine_screen")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("mahsa_engine_lazy_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. MahsaNG v19 Hero Card
            item {
                NeonGlassCard(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Shield, contentDescription = null, tint = FreeConfigNeonPalette.CyberCyan, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "MAHSA v19 • POMP NET",
                                    color = FreeConfigNeonPalette.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.testTag("mahsa_engine_title")
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (isFa) {
                                    "تمام قابلیت‌های واقعی مهسا v19 • Xray v26 + WARP/WoW + IP تمیز + زنجیره + Hy2 ⚡"
                                } else {
                                    "Full Mahsa v19 Real Core • WARP/WoW • Config IP Scan • Chain • Hy2 ⚡"
                                },
                                color = FreeConfigNeonPalette.TextSecondary,
                                fontSize = 10.5.sp
                            )
                        }

                        // Locate Active Config ("M" shortcut from MahsaNG v19)
                        OutlinedButton(
                            onClick = {
                                val found = onLocateActiveConfig()
                                if (found != null) {
                                    activeTab = MahsaSectionTab.CONFIGS
                                    val idx = displayedItems.indexOfFirst { it.id == found.id }
                                    if (idx >= 0) {
                                        scope.launch { listState.animateScrollToItem(idx + 3) }
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("mahsa_locate_active_m_btn")
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = "Locate Active Config", tint = FreeConfigNeonPalette.CyberCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("M", color = FreeConfigNeonPalette.CyberCyan, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val activeText = when {
                        sessionState.status == VpnStatus.CONNECTED -> {
                            val pingStr = if (sessionState.stats.pingMs > 0L) " • ${sessionState.stats.pingMs} ms" else ""
                            "⚡ ${sessionState.activeServerName ?: "POMP NET"}$pingStr"
                        }
                        selectedItem != null -> "${selectedItem.flagEmoji} ${selectedItem.name} (${selectedItem.protocol})"
                        else -> if (isFa) "برای دریافت سرورهای مهسا، دکمه دریافت زیر را بزنید" else "Tap Fetch Mahsa Nodes below"
                    }
                    Text(
                        text = activeText,
                        color = FreeConfigNeonPalette.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isBusyOrOn = sessionState.status == VpnStatus.CONNECTED || sessionState.status == VpnStatus.CONNECTING
                        Button(
                            onClick = {
                                when {
                                    isBusyOrOn -> onDisconnectVpn()
                                    selectedItem != null -> onConnectItem(selectedItem)
                                    else -> onFetchMahsaPack()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isBusyOrOn) FreeConfigNeonPalette.NeonRed else FreeConfigNeonPalette.NeonGreen,
                                contentColor = if (isBusyOrOn) Color.White else Color.Black
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("mahsa_v19_primary_connect_btn")
                        ) {
                            Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = when {
                                    isBusyOrOn -> if (isFa) "قطع تونل" else "Disconnect"
                                    selectedItem != null -> if (isFa) "اتصال واقعی" else "Connect"
                                    else -> if (isFa) "دریافت و آماده" else "Fetch"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = onFetchMahsaPack,
                            enabled = !isRefreshing,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FreeConfigNeonPalette.CyberCyan.copy(alpha = 0.2f),
                                contentColor = FreeConfigNeonPalette.CyberCyan
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .border(1.dp, FreeConfigNeonPalette.CyberCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                .testTag("mahsa_v19_fetch_btn")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FreeConfigNeonPalette.CyberCyan)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isFa) "دریافت مهسا" else "Fetch Mahsa", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2. Sub-Tabs Switcher
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeonGlassChip(
                        label = if (isFa) "کانفیگ مهسا (${displayedItems.size})" else "Configs (${displayedItems.size})",
                        selected = activeTab == MahsaSectionTab.CONFIGS,
                        onClick = { activeTab = MahsaSectionTab.CONFIGS },
                        accentColor = FreeConfigNeonPalette.CyberCyan,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mahsa_subtab_configs")
                    )
                    NeonGlassChip(
                        label = if (isFa) "IP تمیز و WARP" else "IP Scan & WARP",
                        selected = activeTab == MahsaSectionTab.IP_AND_WARP,
                        onClick = { activeTab = MahsaSectionTab.IP_AND_WARP },
                        accentColor = FreeConfigNeonPalette.NeonAmber,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mahsa_subtab_ip_warp")
                    )
                    NeonGlassChip(
                        label = if (isFa) "ضدفیلتر و زنجیره" else "DPI & Chain",
                        selected = activeTab == MahsaSectionTab.ANTI_DPI_AND_CHAIN,
                        onClick = { activeTab = MahsaSectionTab.ANTI_DPI_AND_CHAIN },
                        accentColor = FreeConfigNeonPalette.NeonGreen,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mahsa_subtab_anti_dpi")
                    )
                }
            }

            when (activeTab) {
                MahsaSectionTab.CONFIGS -> {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = FreeConfigNeonPalette.CyberCyan) },
                                placeholder = { Text(if (isFa) "جست‌وجو فوری بین کانفیگ‌های مهسا…" else "Quick search Mahsa configs…", fontSize = 12.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FreeConfigNeonPalette.CyberCyan,
                                    unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder.copy(alpha = 0.55f),
                                    focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                                    unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mahsa_search_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NeonGlassChip(
                                    label = if (isFa) (if (batchMode) "✓ انتخاب گروهی (${selectedBatchIds.size})" else "انتخاب گروهی") else "Batch",
                                    selected = batchMode,
                                    onClick = {
                                        batchMode = !batchMode
                                        if (!batchMode) selectedBatchIds = emptySet()
                                    },
                                    accentColor = FreeConfigNeonPalette.NeonMagenta,
                                    modifier = Modifier.testTag("mahsa_batch_mode_btn")
                                )
                                listOf(
                                    "ALL" to (if (isFa) "همه" else "All"),
                                    "MAHSA" to (if (isFa) "⚡ مهسا (MCI/MTN)" else "⚡ Mahsa"),
                                    "WARP" to (if (isFa) "🛡️ WARP / WoW" else "🛡️ WARP"),
                                    "CHAIN_SERVERLESS" to (if (isFa) "⛓️ سرورلس & زنجیره" else "⛓️ Serverless/Chain")
                                ).forEach { (key, label) ->
                                    NeonGlassChip(
                                        label = label,
                                        selected = categoryFilter == key,
                                        onClick = { categoryFilter = key },
                                        accentColor = FreeConfigNeonPalette.CyberCyan
                                    )
                                }
                            }

                            if (batchMode && selectedBatchIds.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val txt = onExportBatch(selectedBatchIds, false)
                                            if (txt.isNotBlank()) clipboard.setText(AnnotatedString(txt))
                                        },
                                        modifier = Modifier.testTag("mahsa_batch_copy_btn")
                                    ) {
                                        Text(if (isFa) "کپی لینک‌ها" else "Copy Links", fontSize = 11.sp, color = FreeConfigNeonPalette.CyberCyan)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val json = onExportBatch(selectedBatchIds, true)
                                            if (json.isNotBlank()) clipboard.setText(AnnotatedString(json))
                                        },
                                        modifier = Modifier.testTag("mahsa_batch_export_json_btn")
                                    ) {
                                        Text(if (isFa) "کپی Outbound JSON" else "Copy Outbound JSON", fontSize = 11.sp, color = FreeConfigNeonPalette.NeonPurple)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val json = onExportBatch(selectedBatchIds, true)
                                            if (json.isNotBlank()) onSaveJsonToFile(json, "pomp_mahsa_outbounds.json")
                                        },
                                        modifier = Modifier.testTag("mahsa_batch_save_file_btn")
                                    ) {
                                        Text(if (isFa) "ذخیره فایل JSON" else "Save JSON", fontSize = 11.sp, color = FreeConfigNeonPalette.NeonGreen)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            onBatchDelete(selectedBatchIds)
                                            selectedBatchIds = emptySet()
                                            batchMode = false
                                        },
                                        modifier = Modifier.testTag("mahsa_batch_delete_btn")
                                    ) {
                                        Text(if (isFa) "حذف انتخاب‌شده‌ها" else "Delete Selected", fontSize = 11.sp, color = FreeConfigNeonPalette.NeonRed)
                                    }
                                }
                            }
                        }
                    }

                    if (displayedItems.isEmpty()) {
                        item {
                            NeonGlassCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Bolt, contentDescription = null, tint = FreeConfigNeonPalette.CyberCyan, modifier = Modifier.size(32.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (isFa) "در حال آماده‌سازی یا لیست خالی — دکمه «دریافت مهسا» را بزنید" else "Tap Fetch Mahsa",
                                        color = FreeConfigNeonPalette.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        items(displayedItems, key = { it.id }) { item ->
                            val isSelected = item.id == selectedConfigId
                            val isActive = sessionState.status == VpnStatus.CONNECTED && sessionState.activeFreeConfigId == item.id
                            MahsaConfigNodeCard(
                                item = item,
                                isSelected = isSelected,
                                isActiveTunnel = isActive,
                                isTestingPing = testingConfigIds.contains(item.id),
                                isTestingSpeed = speedTestingConfigId == item.id,
                                batchMode = batchMode,
                                isCheckedForBatch = item.id in selectedBatchIds,
                                isFa = isFa,
                                onSelect = { onSelectConfig(item.id) },
                                onToggleBatchCheck = {
                                    selectedBatchIds = if (item.id in selectedBatchIds) {
                                        selectedBatchIds - item.id
                                    } else {
                                        selectedBatchIds + item.id
                                    }
                                },
                                onConnectOrDisconnect = { if (isActive) onDisconnectVpn() else onConnectItem(item) },
                                onTestPing = { onTestSinglePing(item) },
                                onSpeedTest = { onTestSpeed(item) },
                                onCopyOutboundJson = {
                                    val json = onExportSingleOutbound(item)
                                    clipboard.setText(AnnotatedString(json))
                                    Toast.makeText(context, "ساختار Outbound JSON کپی شد ✓", Toast.LENGTH_SHORT).show()
                                },
                                onDelete = { onDeleteConfig(item.id) }
                            )
                        }
                    }
                }

                MahsaSectionTab.IP_AND_WARP -> {
                    item {
                        MahsaIpAndWarpTabSection(
                            toolsState = toolsState,
                            selectedItem = selectedItem,
                            routingSettings = routingSettings,
                            isRefreshing = isRefreshing,
                            isFa = isFa,
                            onScanConfigIps = onScanConfigIps,
                            onApplyScannedIp = onApplyScannedIp,
                            onRefreshWarpKeys = onRefreshWarpKeys,
                            onGenerateWarpInWarp = onGenerateWarpInWarp,
                            onActivateMasqueWarp = onActivateMasqueWarp
                        )
                    }
                }

                MahsaSectionTab.ANTI_DPI_AND_CHAIN -> {
                    item {
                        MahsaAntiDpiAndChainTabSection(
                            routingSettings = routingSettings,
                            selectedItem = selectedItem,
                            isFa = isFa,
                            onUpdateRoutingSettings = onUpdateRoutingSettings,
                            onApplyFragmentPreset = onApplyFragmentPreset,
                            onCreateServerless = onCreateServerless,
                            onCreateChainedConfig = onCreateChainedConfig,
                            onSaveFullJsonFile = {
                                val full = onBuildFullJson(selectedItem?.id)
                                onSaveJsonToFile(full, "pomp_xray_config.json")
                            }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
