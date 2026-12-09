package com.example.freeconfig.ui

import android.app.Activity
import android.content.Context
import android.net.VpnService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.VpnRoutingSettings
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.freeconfig.FreeConfigFilter
import com.example.freeconfig.FreeConfigItem
import com.example.freeconfig.FreeConfigSortMode
import com.example.freeconfig.FreeConfigSourceStatus
import com.example.freeconfig.FreeConfigViewModel
import com.example.freeconfig.NetworkToolsState
import com.example.freeconfig.ProtocolSupportInfo
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import java.util.Locale

private enum class FreeConfigSectionTab {
    CONFIGS,
    TOOLS,
    PROTOCOLS
}

@Composable
fun PompFreeConfigScreen(
    viewModel: FreeConfigViewModel,
    routingSettings: VpnRoutingSettings = VpnRoutingSettings(),
    onUpdateRoutingSettings: (VpnRoutingSettings) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val sessionState by viewModel.sessionState.collectAsState()
    val allItems by viewModel.items.collectAsState()
    val filteredItems by viewModel.filteredItems.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val selectedConfigId by viewModel.selectedConfigId.collectAsState()
    val autoUpdateEnabled by viewModel.autoUpdateEnabled.collectAsState()
    val autoUpdateIntervalHours by viewModel.autoUpdateIntervalHours.collectAsState()
    val autoReconnectEnabled by viewModel.autoReconnectEnabled.collectAsState()
    val sourceStatus by viewModel.sourceStatus.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val testingConfigIds by viewModel.testingConfigIds.collectAsState()
    val speedTestingConfigId by viewModel.speedTestingConfigId.collectAsState()
    val toolsState by viewModel.toolsState.collectAsState()
    val actionMessage by viewModel.actionMessage.collectAsState()

    var pendingVpnItem by remember { mutableStateOf<FreeConfigItem?>(null) }
    var pendingFastestConnect by remember { mutableStateOf(false) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val itemToRun = pendingVpnItem
        val shouldConnectFastest = pendingFastestConnect
        pendingVpnItem = null
        pendingFastestConnect = false
        if (result.resultCode == Activity.RESULT_OK) {
            when {
                shouldConnectFastest -> viewModel.connectFastestFreeConfig(context)
                itemToRun != null -> viewModel.connectFreeConfig(context, itemToRun)
            }
        } else {
            Toast.makeText(context, "مجوز سرویس VPN سیستم تایید نشد", Toast.LENGTH_SHORT).show()
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!content.isNullOrBlank()) {
                viewModel.importLinksOrJson(content)
            } else {
                Toast.makeText(context, "فایل انتخاب‌شده خالی یا غیرقابل خواندن است", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.onScreenEntered()
    }

    LaunchedEffect(actionMessage) {
        if (!actionMessage.isNullOrBlank()) {
            runCatching { Toast.makeText(context, actionMessage, Toast.LENGTH_LONG).show() }
            viewModel.clearActionMessage()
        }
    }

    fun requestVpnConnect(item: FreeConfigItem) {
        val prepIntent = VpnService.prepare(context)
        if (prepIntent != null) {
            pendingVpnItem = item
            vpnPermissionLauncher.launch(prepIntent)
        } else {
            viewModel.connectFreeConfig(context, item)
        }
    }

    PompFreeConfigScreenContent(
        sessionState = sessionState,
        allItems = allItems,
        filteredItems = filteredItems,
        filter = filter,
        selectedConfigId = selectedConfigId,
        autoUpdateEnabled = autoUpdateEnabled,
        autoUpdateIntervalHours = autoUpdateIntervalHours,
        autoReconnectEnabled = autoReconnectEnabled,
        sourceStatus = sourceStatus,
        isRefreshing = isRefreshing,
        testingConfigIds = testingConfigIds,
        speedTestingConfigId = speedTestingConfigId,
        toolsState = toolsState,
        protocolMatrix = viewModel.protocolMatrix,
        onRefresh = { viewModel.refreshFreeConfigs(manual = true) },
        onImportSubmit = { viewModel.importLinksOrJson(it) },
        onPickFile = { filePickerLauncher.launch(arrayOf("text/plain", "application/json", "*/*")) },
        onUpdateFilter = { viewModel.updateFilter(it) },
        onSelectConfig = { viewModel.selectConfig(it) },
        onToggleEnabled = { viewModel.toggleConfigEnabled(it) },
        onDeleteConfig = { viewModel.deleteConfig(it) },
        onClearUnhealthy = { viewModel.clearUnhealthyConfigs() },
        onToggleAutoUpdate = { viewModel.setAutoUpdateEnabled(it) },
        onCycleIntervalHours = {
            val next = when (autoUpdateIntervalHours) {
                1 -> 3
                3 -> 6
                6 -> 12
                else -> 1
            }
            viewModel.setAutoUpdateIntervalHours(next)
        },
        onToggleAutoReconnect = { viewModel.setAutoReconnectEnabled(it) },
        onTestSinglePing = { viewModel.testSinglePing(it) },
        onTestBatchPing = { viewModel.testBatchPing() },
        onConnectFastest = {
            val prep = VpnService.prepare(context)
            if (prep != null) {
                pendingFastestConnect = true
                pendingVpnItem = null
                vpnPermissionLauncher.launch(prep)
            } else {
                viewModel.connectFastestFreeConfig(context)
            }
        },
        onGenerateWarp = { viewModel.generateOfficialWarpFreeConfig() },
        onExportHealthy = { viewModel.exportHealthyFreeConfigsText() },
        onConnectItem = { requestVpnConnect(it) },
        onDisconnectVpn = { viewModel.disconnectVpn(context) },
        onReconnectVpn = {
            val curId = sessionState.activeFreeConfigId ?: selectedConfigId
            val target = allItems.firstOrNull { it.id == curId }
                ?: allItems.firstOrNull { it.isEnabled && it.isSupportedByCore }
            if (target != null) {
                requestVpnConnect(target)
            } else {
                viewModel.reconnectVpn(context)
            }
        },
        onCheckHealth = { viewModel.checkConfigHealth(it) },
        onRunSpeedTest = { viewModel.runRealSpeedTest(it) },
        onUpdateToolsHostPort = { h, p -> viewModel.updateToolsHostPort(h, p) },
        onRunPingTool = { viewModel.runPingTool() },
        onRunTcpTool = { viewModel.runTcpTool() },
        onRunDnsTool = { viewModel.runDnsTool() },
        onRunHttpTool = { viewModel.runHttpTool() },
        onRunIpLookup = { viewModel.runIpLookupTool() },
        onScanCleanIps = { viewModel.scanCleanIpsTool() },
        onApplyCleanIp = { viewModel.applyCleanIpToFreeConfigs(it) },
        onProbeServices = { viewModel.probeServicesTool() },
        onSaveAuthorizedApi = { url, token -> viewModel.setAuthorizedApiEndpoint(url, token) },
        routingSettings = routingSettings,
        onUpdateRoutingSettings = onUpdateRoutingSettings,
        onAddServerlessFragment = { viewModel.addServerlessMahsaFragmentConfig(routingSettings) },
        onFocusMahsaPack = { viewModel.fetchAndFocusPack("MAHSA") },
        onFocusJumpJumpPack = { viewModel.fetchAndFocusPack("JUMP_JUMP") },
        modifier = modifier
    )
}

@Composable
fun PompFreeConfigScreenContent(
    sessionState: VpnSessionState,
    allItems: List<FreeConfigItem>,
    filteredItems: List<FreeConfigItem>,
    filter: FreeConfigFilter,
    selectedConfigId: String?,
    autoUpdateEnabled: Boolean,
    autoUpdateIntervalHours: Int,
    autoReconnectEnabled: Boolean,
    sourceStatus: FreeConfigSourceStatus,
    isRefreshing: Boolean,
    testingConfigIds: Set<String>,
    speedTestingConfigId: String?,
    toolsState: NetworkToolsState,
    protocolMatrix: List<ProtocolSupportInfo>,
    onRefresh: () -> Unit,
    onImportSubmit: (String) -> Unit,
    onPickFile: () -> Unit,
    onUpdateFilter: ((FreeConfigFilter) -> FreeConfigFilter) -> Unit,
    onSelectConfig: (String) -> Unit,
    onToggleEnabled: (String) -> Unit,
    onDeleteConfig: (String) -> Unit,
    onClearUnhealthy: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onCycleIntervalHours: () -> Unit,
    onToggleAutoReconnect: (Boolean) -> Unit,
    onTestSinglePing: (FreeConfigItem) -> Unit,
    onTestBatchPing: () -> Unit,
    onConnectFastest: () -> Unit = {},
    onGenerateWarp: () -> Unit = {},
    onExportHealthy: () -> String = { "" },
    onConnectItem: (FreeConfigItem) -> Unit,
    onDisconnectVpn: () -> Unit,
    onReconnectVpn: () -> Unit,
    onCheckHealth: (FreeConfigItem) -> Unit,
    onRunSpeedTest: (String?) -> Unit,
    onUpdateToolsHostPort: (String, String) -> Unit,
    onRunPingTool: () -> Unit,
    onRunTcpTool: () -> Unit,
    onRunDnsTool: () -> Unit,
    onRunHttpTool: () -> Unit,
    onRunIpLookup: () -> Unit,
    onScanCleanIps: () -> Unit = {},
    onApplyCleanIp: (String) -> Unit = {},
    onProbeServices: () -> Unit = {},
    onSaveAuthorizedApi: (String, String) -> Unit = { _, _ -> },
    routingSettings: VpnRoutingSettings = VpnRoutingSettings(),
    onUpdateRoutingSettings: (VpnRoutingSettings) -> Unit = {},
    onAddServerlessFragment: () -> Unit = {},
    onFocusMahsaPack: () -> Unit = {},
    onFocusJumpJumpPack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isFa = LocalAppLanguage.current == AppLanguage.FA
    val clipboardManager = LocalClipboardManager.current

    var activeSection by remember { mutableStateOf(FreeConfigSectionTab.CONFIGS) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var showSourceDisclosure by remember { mutableStateOf(false) }
    var showAuthorizedApiDialog by remember { mutableStateOf(false) }
    var apiUrlInput by remember(sourceStatus.authorizedApiUrl) { mutableStateOf(sourceStatus.authorizedApiUrl) }
    var apiTokenInput by remember { mutableStateOf("") }

    val uniqueFilteredItems = remember(filteredItems) {
        filteredItems.distinctBy { it.id }
    }

    val selectedItem = remember(allItems, selectedConfigId, sessionState.activeFreeConfigId) {
        val targetId = sessionState.activeFreeConfigId ?: selectedConfigId
        allItems.firstOrNull { it.id == targetId } ?: allItems.firstOrNull { it.isEnabled && it.isSupportedByCore }
    }

    val pulseTransition = rememberInfiniteTransition(label = "freeConfigPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "orbPulse"
    )

    val bgBrush = Brush.verticalGradient(
        listOf(
            FreeConfigNeonPalette.DeepBlack,
            Color(0xFF130B24),
            FreeConfigNeonPalette.DeepBlack
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgBrush)
            .testTag("pomp_free_config_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("free_configs_lazy_list"),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Hero Header & Live VPN Control Card
            item {
                NeonGlassCard(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = "Pomp Net Free Config",
                                    tint = FreeConfigNeonPalette.NeonMagenta,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "POMP NET FREE CONFIG",
                                    color = FreeConfigNeonPalette.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.testTag("free_config_brand_title")
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = if (isFa) {
                                    "بخش خاص و خوب • تمام قابلیت‌های ضدسانسور مهسا و سرورهای زنده جامپ‌جامپ ⚡"
                                } else {
                                    "Special & Best • Mahsa Anti-Censorship & Live JumpJump Nodes ⚡"
                                },
                                color = FreeConfigNeonPalette.TextSecondary,
                                fontSize = 11.sp
                            )
                        }

                        val statusColor = when (sessionState.status) {
                            VpnStatus.CONNECTED -> FreeConfigNeonPalette.NeonGreen
                            VpnStatus.CONNECTING -> FreeConfigNeonPalette.NeonPurple
                            VpnStatus.ERROR -> FreeConfigNeonPalette.NeonRed
                            else -> FreeConfigNeonPalette.TextMuted
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(statusColor.copy(alpha = 0.16f))
                                .border(1.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .scale(if (sessionState.status == VpnStatus.CONNECTED) pulseScale else 1f)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when (sessionState.status) {
                                        VpnStatus.CONNECTED -> if (isFa) "متصل" else "Connected"
                                        VpnStatus.CONNECTING -> if (isFa) "در حال اتصال" else "Connecting"
                                        VpnStatus.DISCONNECTING -> if (isFa) "در حال قطع" else "Disconnecting"
                                        VpnStatus.ERROR -> if (isFa) "خطا" else "Error"
                                        VpnStatus.DISCONNECTED -> if (isFa) "آماده" else "Ready"
                                    },
                                    color = statusColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Active / Selected Free Config Live Row
                    val activeLine = if (sessionState.status == VpnStatus.CONNECTED) {
                        val pingLabel = if (sessionState.stats.pingMs > 0L) " • ${sessionState.stats.pingMs} ms" else ""
                        "${sessionState.activeServerName ?: "POMP NET"}$pingLabel"
                    } else if (selectedItem != null) {
                        "${selectedItem.flagEmoji} ${selectedItem.name} (${selectedItem.protocol})"
                    } else {
                        if (isFa) "هنوز کانفیگی انتخاب نشده — دریافت یا Import کنید" else "No config selected yet"
                    }
                    Text(
                        text = activeLine,
                        color = FreeConfigNeonPalette.TextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isConnectedOrBusy = sessionState.status == VpnStatus.CONNECTED || sessionState.status == VpnStatus.CONNECTING
                        Button(
                            onClick = {
                                if (isConnectedOrBusy) {
                                    onDisconnectVpn()
                                } else if (selectedItem != null) {
                                    onConnectItem(selectedItem)
                                } else {
                                    onRefresh()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isConnectedOrBusy) FreeConfigNeonPalette.NeonRed else FreeConfigNeonPalette.NeonViolet,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("free_vpn_primary_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PowerSettingsNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isConnectedOrBusy) {
                                    if (isFa) "قطع اتصال" else "Disconnect"
                                } else if (selectedItem != null) {
                                    if (isFa) "اتصال واقعی" else "Connect"
                                } else {
                                    if (isFa) "دریافت کانفیگ" else "Fetch Configs"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onReconnectVpn,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("free_vpn_reconnect_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                tint = FreeConfigNeonPalette.CyberCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isFa) "اتصال مجدد" else "Reconnect",
                                color = FreeConfigNeonPalette.TextPrimary,
                                fontSize = 11.5.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Power Shortcuts: Smart Fastest Auto-Connect, Official WARP, Export Healthy
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeonGlassChip(
                            label = if (isFa) "⚡ اتصال به سریع‌ترین" else "⚡ Smart Fastest",
                            selected = true,
                            onClick = onConnectFastest,
                            accentColor = FreeConfigNeonPalette.NeonGreen,
                            modifier = Modifier.testTag("free_smart_fastest_btn")
                        )
                        NeonGlassChip(
                            label = if (isFa) "🛡️ ساخت WARP رسمی" else "🛡️ Official WARP",
                            selected = false,
                            onClick = onGenerateWarp,
                            accentColor = FreeConfigNeonPalette.CyberCyan,
                            modifier = Modifier.testTag("free_generate_warp_btn")
                        )
                        NeonGlassChip(
                            label = if (isFa) "📋 کپی سالم‌ها" else "📋 Copy Healthy",
                            selected = false,
                            onClick = {
                                val txt = onExportHealthy()
                                if (txt.isNotBlank()) {
                                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(txt))
                                }
                            },
                            accentColor = FreeConfigNeonPalette.NeonMagenta,
                            modifier = Modifier.testTag("free_export_healthy_btn")
                        )
                    }
                }
            }

            // 2. Sub-tabs Switcher (Configs / Network Tools / Protocol Matrix)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NeonGlassChip(
                        label = if (isFa) "کانفیگ‌ها (${allItems.size})" else "Configs (${allItems.size})",
                        selected = activeSection == FreeConfigSectionTab.CONFIGS,
                        onClick = { activeSection = FreeConfigSectionTab.CONFIGS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("free_subtab_configs")
                    )
                    NeonGlassChip(
                        label = if (isFa) "ابزار شبکه" else "Tools",
                        selected = activeSection == FreeConfigSectionTab.TOOLS,
                        onClick = { activeSection = FreeConfigSectionTab.TOOLS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("free_subtab_tools")
                    )
                    NeonGlassChip(
                        label = if (isFa) "پروتکل‌ها" else "Protocols",
                        selected = activeSection == FreeConfigSectionTab.PROTOCOLS,
                        onClick = { activeSection = FreeConfigSectionTab.PROTOCOLS },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("free_subtab_protocols")
                    )
                }
            }

            // 3. Body Content Based on Sub-Tab
            when (activeSection) {
                FreeConfigSectionTab.CONFIGS -> {
                    // Honest Source Disclosure + Sync Controls Card
                    item {
                        NeonGlassCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isFa) "منبع دریافت و به‌روزرسانی خودکار" else "Free Config Feed & Auto-Sync",
                                        color = FreeConfigNeonPalette.TextPrimary,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = (if (isFa) "آخرین به‌روزرسانی: " else "Last Update: ") + formatTimeLabel(sourceStatus.lastUpdatedMs, isFa),
                                        color = FreeConfigNeonPalette.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                IconButton(
                                    onClick = { showSourceDisclosure = !showSourceDisclosure },
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        .testTag("source_transparency_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (showSourceDisclosure) Icons.Default.ExpandLess else Icons.Default.Info,
                                        contentDescription = "Source Info",
                                        tint = FreeConfigNeonPalette.NeonPurple
                                    )
                                }
                            }

                            AnimatedVisibility(visible = showSourceDisclosure) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(FreeConfigNeonPalette.NeonAmber.copy(alpha = 0.12f))
                                        .border(1.dp, FreeConfigNeonPalette.NeonAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .padding(10.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = sourceStatus.mahsaStatusTitleFa,
                                            color = FreeConfigNeonPalette.NeonAmber,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = sourceStatus.mahsaStatusDetailFa,
                                            color = FreeConfigNeonPalette.TextPrimary,
                                            fontSize = 11.sp
                                        )
                                        OutlinedButton(
                                            onClick = { showAuthorizedApiDialog = true },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 40.dp)
                                                .testTag("free_authorized_api_btn")
                                        ) {
                                            Text(
                                                text = if (sourceStatus.authorizedApiUrl.isNotBlank()) {
                                                    if (isFa) "ویرایش API / سابسکریپشن اختصاصی مجاز ✓" else "Edit Authorized HTTPS API ✓"
                                                } else {
                                                    if (isFa) "تنظیم API / سابسکریپشن اختصاصی مجاز" else "Set Authorized HTTPS API"
                                                },
                                                color = FreeConfigNeonPalette.CyberCyan,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Action buttons row (Refresh / Import / Batch Ping / Clean)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onRefresh,
                                    enabled = !isRefreshing,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FreeConfigNeonPalette.NeonPurple,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("free_refresh_btn")
                                ) {
                                    if (isRefreshing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(if (isFa) "دریافت / بروزرسانی" else "Refresh", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { showImportDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("free_import_btn")
                                ) {
                                    Icon(Icons.Default.AddLink, contentDescription = null, tint = FreeConfigNeonPalette.NeonMagenta, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(if (isFa) "Import لینک / JSON" else "Import", color = FreeConfigNeonPalette.TextPrimary, fontSize = 11.5.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onTestBatchPing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("free_batch_ping_btn")
                                ) {
                                    Icon(Icons.Default.NetworkPing, contentDescription = null, tint = FreeConfigNeonPalette.CyberCyan, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(if (isFa) "پینگ واقعی همه" else "Ping All", color = FreeConfigNeonPalette.TextPrimary, fontSize = 11.sp)
                                }
                                OutlinedButton(
                                    onClick = onClearUnhealthy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("free_clear_unhealthy_btn")
                                ) {
                                    Icon(Icons.Default.CleaningServices, contentDescription = null, tint = FreeConfigNeonPalette.NeonAmber, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(if (isFa) "حذف ناسالم‌ها" else "Clean Bad", color = FreeConfigNeonPalette.TextPrimary, fontSize = 11.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Auto-update & Auto-reconnect toggles
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { onCycleIntervalHours() }
                                ) {
                                    Text(
                                        text = if (isFa) "آپدیت خودکار کانفیگ‌ها (هر ۵ دقیقه) ⚡" else "Auto-Sync Configs (Every 5m) ⚡",
                                        color = FreeConfigNeonPalette.TextSecondary,
                                        fontSize = 11.5.sp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(Icons.Default.ExpandMore, contentDescription = "Cycle hours", tint = FreeConfigNeonPalette.NeonPurple, modifier = Modifier.size(16.dp))
                                }
                                Switch(
                                    checked = autoUpdateEnabled,
                                    onCheckedChange = onToggleAutoUpdate,
                                    colors = SwitchDefaults.colors(checkedTrackColor = FreeConfigNeonPalette.NeonPurple)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = FreeConfigNeonPalette.CyberCyan, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isFa) "اتصال مجدد خودکار هنگام قطع تونل" else "Auto-Reconnect on Drop",
                                        color = FreeConfigNeonPalette.TextSecondary,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Switch(
                                    checked = autoReconnectEnabled,
                                    onCheckedChange = onToggleAutoReconnect,
                                    colors = SwitchDefaults.colors(checkedTrackColor = FreeConfigNeonPalette.CyberCyan)
                                )
                            }
                        }
                    }

                    // Mahsa & Jump Anti-Censorship Capabilities Card (Interactive)
                    item {
                        NeonGlassCard(highlighted = true) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = FreeConfigNeonPalette.NeonGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isFa) "موتور ضدفیلتر مهسا & جامپ‌جامپ ⚡" else "Mahsa & Jump Anti-DPI Engine ⚡",
                                            color = FreeConfigNeonPalette.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    val activeCount = listOf(
                                        routingSettings.enableFragment,
                                        routingSettings.blockQuic,
                                        routingSettings.bypassIran,
                                        routingSettings.enableFakeDns
                                    ).count { it }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(FreeConfigNeonPalette.NeonGreen.copy(alpha = 0.16f))
                                            .border(1.dp, FreeConfigNeonPalette.NeonGreen.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = if (isFa) "$activeCount/۴ محافظ فعال" else "$activeCount/4 Active",
                                            color = FreeConfigNeonPalette.NeonGreen,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                // Real interactive Mahsa anti-censorship switches
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NeonGlassChip(
                                        label = if (isFa) {
                                            if (routingSettings.enableFragment) "✓ Fragment (${routingSettings.fragmentPackets})" else "Fragment خاموش"
                                        } else {
                                            if (routingSettings.enableFragment) "✓ Fragment (${routingSettings.fragmentPackets})" else "Fragment Off"
                                        },
                                        selected = routingSettings.enableFragment,
                                        onClick = {
                                            onUpdateRoutingSettings(
                                                routingSettings.copy(enableFragment = !routingSettings.enableFragment)
                                            )
                                        },
                                        accentColor = FreeConfigNeonPalette.CyberCyan,
                                        modifier = Modifier.testTag("mahsa_toggle_fragment")
                                    )
                                    NeonGlassChip(
                                        label = if (isFa) {
                                            if (routingSettings.blockQuic) "✓ مسدودسازی QUIC" else "QUIC آزاد"
                                        } else {
                                            if (routingSettings.blockQuic) "✓ Block QUIC" else "QUIC Allowed"
                                        },
                                        selected = routingSettings.blockQuic,
                                        onClick = {
                                            onUpdateRoutingSettings(
                                                routingSettings.copy(blockQuic = !routingSettings.blockQuic)
                                            )
                                        },
                                        accentColor = FreeConfigNeonPalette.NeonPurple,
                                        modifier = Modifier.testTag("mahsa_toggle_quic")
                                    )
                                    NeonGlassChip(
                                        label = if (isFa) {
                                            if (routingSettings.bypassIran) "✓ مسیر مستقیم ایران" else "عبور کل ترافیک"
                                        } else {
                                            if (routingSettings.bypassIran) "✓ Direct Iran" else "Global Route"
                                        },
                                        selected = routingSettings.bypassIran,
                                        onClick = {
                                            onUpdateRoutingSettings(
                                                routingSettings.copy(bypassIran = !routingSettings.bypassIran)
                                            )
                                        },
                                        accentColor = FreeConfigNeonPalette.NeonMagenta,
                                        modifier = Modifier.testTag("mahsa_toggle_bypass_iran")
                                    )
                                    NeonGlassChip(
                                        label = if (isFa) {
                                            if (routingSettings.enableFakeDns) "✓ FakeDNS + DoH" else "FakeDNS خاموش"
                                        } else {
                                            if (routingSettings.enableFakeDns) "✓ FakeDNS + DoH" else "FakeDNS Off"
                                        },
                                        selected = routingSettings.enableFakeDns,
                                        onClick = {
                                            onUpdateRoutingSettings(
                                                routingSettings.copy(enableFakeDns = !routingSettings.enableFakeDns)
                                            )
                                        },
                                        accentColor = FreeConfigNeonPalette.NeonAmber,
                                        modifier = Modifier.testTag("mahsa_toggle_fakedns")
                                    )
                                    NeonGlassChip(
                                        label = if (isFa) "تنظیم تکه: ${routingSettings.fragmentLength}" else "Slice: ${routingSettings.fragmentLength}",
                                        selected = false,
                                        onClick = {
                                            val (p, l, i) = when (routingSettings.fragmentLength) {
                                                "20-60" -> Triple("1-3", "10-25", "5-10")
                                                "10-25" -> Triple("1-5", "50-100", "10-20")
                                                else -> Triple("1-3", "20-60", "5-15")
                                            }
                                            onUpdateRoutingSettings(
                                                routingSettings.copy(
                                                    enableFragment = true,
                                                    fragmentPackets = p,
                                                    fragmentLength = l,
                                                    fragmentInterval = i
                                                )
                                            )
                                        },
                                        accentColor = FreeConfigNeonPalette.NeonGreen,
                                        modifier = Modifier.testTag("mahsa_cycle_fragment_preset")
                                    )
                                }

                                // Real quick-load pack buttons: Mahsa 4 locations & JumpJump + Serverless
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onFocusMahsaPack,
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("mahsa_fetch_pack_btn")
                                    ) {
                                        Text(
                                            text = if (isFa) "⚡ سرورهای مهسا (۴ لوک)" else "⚡ Mahsa Nodes",
                                            color = FreeConfigNeonPalette.CyberCyan,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onFocusJumpJumpPack,
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("jumpjump_fetch_pack_btn")
                                    ) {
                                        Text(
                                            text = if (isFa) "🚀 سرورهای جامپ جامپ" else "🚀 JumpJump Nodes",
                                            color = FreeConfigNeonPalette.NeonMagenta,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Button(
                                    onClick = onAddServerlessFragment,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = FreeConfigNeonPalette.NeonGreen.copy(alpha = 0.22f),
                                        contentColor = FreeConfigNeonPalette.NeonGreen
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .border(
                                            1.dp,
                                            FreeConfigNeonPalette.NeonGreen.copy(alpha = 0.55f),
                                            RoundedCornerShape(14.dp)
                                        )
                                        .testTag("mahsa_serverless_btn")
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isFa) {
                                            "🛡️ ساخت سرورلس مهسا (Fragment مستقیم بدون سرور)"
                                        } else {
                                            "🛡️ Create Mahsa Serverless (Direct TLS Fragment)"
                                        },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Search, Filter & Sort Controls
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = filter.query,
                                onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = FreeConfigNeonPalette.NeonPurple) },
                                placeholder = { Text(if (isFa) "جست‌وجو نام، کشور، پروتکل یا آدرس…" else "Search name, country, protocol…", fontSize = 12.sp) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = FreeConfigNeonPalette.NeonPurple,
                                    unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder.copy(alpha = 0.55f),
                                    focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                                    unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("free_search_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NeonGlassChip(
                                    label = if (isFa) "فقط سالم" else "Healthy",
                                    selected = filter.healthyOnly,
                                    onClick = { onUpdateFilter { it.copy(healthyOnly = !it.healthyOnly) } },
                                    accentColor = FreeConfigNeonPalette.NeonGreen,
                                    modifier = Modifier.testTag("free_filter_healthy")
                                )
                                NeonGlassChip(
                                    label = if (isFa) "فقط فعال" else "Enabled",
                                    selected = filter.enabledOnly,
                                    onClick = { onUpdateFilter { it.copy(enabledOnly = !it.enabledOnly) } }
                                )
                                listOf("ALL", "VLESS", "VMESS", "TROJAN", "HYSTERIA2", "SHADOWSOCKS", "WIREGUARD").forEach { proto ->
                                    NeonGlassChip(
                                        label = if (proto == "ALL") (if (isFa) "همه پروتکل‌ها" else "All") else proto,
                                        selected = filter.protocolFilter == proto,
                                        onClick = { onUpdateFilter { it.copy(protocolFilter = proto) } }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FreeConfigSortMode.entries.forEach { mode ->
                                    NeonGlassChip(
                                        label = if (isFa) "مرتب: ${mode.labelFa}" else "Sort: ${mode.labelEn}",
                                        selected = filter.sortMode == mode,
                                        onClick = { onUpdateFilter { it.copy(sortMode = mode) } },
                                        accentColor = FreeConfigNeonPalette.CyberCyan
                                    )
                                }
                            }

                            val availableCountries = remember(allItems) {
                                allItems
                                    .map { Triple(it.countryCode, it.flagEmoji, it.countryNameFa) }
                                    .distinctBy { it.first }
                            }
                            if (availableCountries.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    NeonGlassChip(
                                        label = if (isFa) "🌍 همه کشورها" else "🌍 All Countries",
                                        selected = filter.countryFilter == "ALL",
                                        onClick = { onUpdateFilter { it.copy(countryFilter = "ALL") } },
                                        accentColor = FreeConfigNeonPalette.NeonMagenta
                                    )
                                    availableCountries.forEach { (code, flag, nameFa) ->
                                        NeonGlassChip(
                                            label = "$flag $nameFa",
                                            selected = filter.countryFilter == code,
                                            onClick = { onUpdateFilter { it.copy(countryFilter = code) } },
                                            accentColor = FreeConfigNeonPalette.NeonMagenta
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            val categories = listOf(
                                "ALL" to (if (isFa) "📱 همه منابع" else "📱 All Sources"),
                                "MAHSA" to (if (isFa) "⚡ سرورهای مهسا" else "⚡ Mahsa Nodes"),
                                "JUMP_JUMP" to (if (isFa) "🚀 سرورهای جامپ جامپ" else "🚀 JumpJump Nodes"),
                                "MCI" to (if (isFa) "📶 همراه اول (۴ لوک)" else "📶 MCI (4 Locs)"),
                                "MTN" to (if (isFa) "📶 ایرانسل (۴ لوک)" else "📶 MTN (4 Locs)"),
                                "VLESS_REALITY" to (if (isFa) "⚡ VLESS & Reality" else "⚡ VLESS & Reality"),
                                "TURBO_MIX" to (if (isFa) "🚀 توربو چندپروتکل" else "🚀 Multi-Protocol"),
                                "TELEGRAM" to (if (isFa) "✈️ کانال‌های زنده" else "✈️ Live Channels"),
                                "WARP" to (if (isFa) "☁️ کلودفلر WARP رسمی" else "☁️ Official WARP")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                categories.forEach { (key, label) ->
                                    NeonGlassChip(
                                        label = label,
                                        selected = filter.sourceFilter == key,
                                        onClick = { onUpdateFilter { it.copy(sourceFilter = key) } },
                                        accentColor = FreeConfigNeonPalette.CyberCyan
                                    )
                                }
                            }
                        }
                    }

                    // Empty State vs Config Cards
                    if (uniqueFilteredItems.isEmpty()) {
                        item {
                            NeonGlassCard {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Public,
                                        contentDescription = null,
                                        tint = FreeConfigNeonPalette.NeonPurple,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = if (allItems.isEmpty()) {
                                            if (isFa) "فهرست کانفیگ‌های رایگان خالی است" else "Free config list is empty"
                                        } else {
                                            if (isFa) "نتیجه‌ای با این فیلتر پیدا نشد" else "No matching configs"
                                        },
                                        color = FreeConfigNeonPalette.TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (isFa) {
                                            "دکمه «دریافت / بروزرسانی» را بزنید یا لینک اشتراک/کانفیگ/JSON خود را Import کنید."
                                        } else {
                                            "Tap Refresh or Import your HTTPS subscription / link / JSON."
                                        },
                                        color = FreeConfigNeonPalette.TextMuted,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    } else {
                        items(uniqueFilteredItems, key = { it.id }) { item ->
                            val isSelected = item.id == selectedConfigId
                            val isActiveTunnel = sessionState.status == VpnStatus.CONNECTED &&
                                sessionState.activeFreeConfigId == item.id
                            val isTestingPing = testingConfigIds.contains(item.id)
                            val isTestingSpeed = speedTestingConfigId == item.id
                            FreeConfigItemCard(
                                item = item,
                                isSelected = isSelected,
                                isActiveTunnel = isActiveTunnel,
                                isTestingPing = isTestingPing,
                                isTestingSpeed = isTestingSpeed,
                                isFa = isFa,
                                onSelect = { onSelectConfig(item.id) },
                                onToggleEnabled = { onToggleEnabled(item.id) },
                                onConnectOrDisconnect = {
                                    if (isActiveTunnel) onDisconnectVpn() else onConnectItem(item)
                                },
                                onTestPing = { onTestSinglePing(item) },
                                onCheckHealth = { onCheckHealth(item) },
                                onSpeedTest = { onRunSpeedTest(item.id) },
                                onDelete = { onDeleteConfig(item.id) }
                            )
                        }
                    }
                }

                FreeConfigSectionTab.TOOLS -> {
                    item {
                        NetworkToolsTabSection(
                            toolsState = toolsState,
                            selectedItem = selectedItem,
                            isFa = isFa,
                            onUpdateHostPort = onUpdateToolsHostPort,
                            onRunPing = onRunPingTool,
                            onRunTcp = onRunTcpTool,
                            onRunDns = onRunDnsTool,
                            onRunHttp = onRunHttpTool,
                            onRunIpLookup = onRunIpLookup,
                            onRunSpeedTest = { onRunSpeedTest(null) },
                            onCheckSelectedHealth = onCheckHealth,
                            onScanCleanIps = onScanCleanIps,
                            onApplyCleanIp = onApplyCleanIp,
                            onProbeServices = onProbeServices
                        )
                    }
                }

                FreeConfigSectionTab.PROTOCOLS -> {
                    item {
                        ProtocolMatrixTabSection(
                            protocolMatrix = protocolMatrix,
                            isFa = isFa
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = FreeConfigNeonPalette.CardElevated,
            title = {
                Text(
                    text = if (isFa) "ورود لینک کانفیگ / اشتراک HTTPS / JSON" else "Import Config / HTTPS Sub / JSON",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isFa) {
                            "لینک‌های VLESS / VMess / Trojan / Hysteria2 / SS / WireGuard، لینک اشتراک HTTPS یا ساختار Xray JSON را جای‌گذاری یا از فایل انتخاب کنید:"
                        } else {
                            "Paste VLESS/VMess/Trojan/Hysteria2/SS/WireGuard links, HTTPS subscription URL, or Xray JSON:"
                        },
                        color = FreeConfigNeonPalette.TextSecondary,
                        fontSize = 11.5.sp
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        minLines = 4,
                        maxLines = 8,
                        placeholder = { Text("vless://... یا https://... یا {\"outbounds\":[...]}", fontSize = 11.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FreeConfigNeonPalette.NeonPurple,
                            unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder,
                            focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                            unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("free_import_text_field")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clip = clipboardManager.getText()?.text
                                if (!clip.isNullOrBlank()) {
                                    importText = clip
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isFa) "از کلیپ‌بورد" else "Paste", fontSize = 11.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                showImportDialog = false
                                onPickFile()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isFa) "انتخاب فایل" else "File", fontSize = 11.5.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportSubmit(importText)
                        importText = ""
                        showImportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FreeConfigNeonPalette.NeonPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("free_import_confirm_btn")
                ) {
                    Text(if (isFa) "افزودن امن" else "Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(if (isFa) "انصراف" else "Cancel", color = FreeConfigNeonPalette.TextSecondary)
                }
            }
        )
    }

    if (showAuthorizedApiDialog) {
        AlertDialog(
            onDismissRequest = { showAuthorizedApiDialog = false },
            containerColor = FreeConfigNeonPalette.CardElevated,
            title = {
                Text(
                    text = if (isFa) "تنظیم آدرس API یا سابسکریپشن مجاز (HTTPS)" else "Authorized HTTPS API / Sub Endpoint",
                    color = FreeConfigNeonPalette.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isFa) {
                            "اگر صاحب سرویس یا پنل مجوز و آدرس HTTPS API در اختیار شما گذاشته است، اینجا وارد کنید تا با گواهی TLS و بدون ذخیره کلید در لاگ همگام‌سازی شود:"
                        } else {
                            "Enter the authorized HTTPS API or subscription URL (and optional Bearer token) provided by the service owner:"
                        },
                        color = FreeConfigNeonPalette.TextSecondary,
                        fontSize = 11.5.sp
                    )
                    OutlinedTextField(
                        value = apiUrlInput,
                        onValueChange = { apiUrlInput = it },
                        label = { Text("HTTPS URL", fontSize = 11.sp) },
                        singleLine = true,
                        placeholder = { Text("https://api.example.com/v1/free-configs", fontSize = 11.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FreeConfigNeonPalette.CyberCyan,
                            unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder,
                            focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                            unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("free_auth_api_url_field")
                    )
                    OutlinedTextField(
                        value = apiTokenInput,
                        onValueChange = { apiTokenInput = it },
                        label = { Text(if (isFa) "توکن Bearer (اختیاری)" else "Bearer Token (Optional)", fontSize = 11.sp) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = FreeConfigNeonPalette.NeonPurple,
                            unfocusedBorderColor = FreeConfigNeonPalette.GlassBorder,
                            focusedTextColor = FreeConfigNeonPalette.TextPrimary,
                            unfocusedTextColor = FreeConfigNeonPalette.TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("free_auth_api_token_field")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveAuthorizedApi(apiUrlInput, apiTokenInput)
                        showAuthorizedApiDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FreeConfigNeonPalette.CyberCyan,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier.testTag("free_auth_api_save_btn")
                ) {
                    Text(if (isFa) "ذخیره و دریافت" else "Save & Fetch", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAuthorizedApiDialog = false }) {
                    Text(if (isFa) "بستن" else "Close", color = FreeConfigNeonPalette.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun FreeConfigItemCard(
    item: FreeConfigItem,
    isSelected: Boolean,
    isActiveTunnel: Boolean,
    isTestingPing: Boolean,
    isTestingSpeed: Boolean,
    isFa: Boolean,
    onSelect: () -> Unit,
    onToggleEnabled: () -> Unit,
    onConnectOrDisconnect: () -> Unit,
    onTestPing: () -> Unit,
    onCheckHealth: () -> Unit,
    onSpeedTest: () -> Unit,
    onDelete: () -> Unit
) {
    NeonGlassCard(
        highlighted = isActiveTunnel || isSelected,
        onClick = onSelect,
        modifier = Modifier.testTag("free_config_card_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(text = item.flagEmoji, fontSize = 22.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        color = FreeConfigNeonPalette.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.countryNameFa} • ${item.protocol} • ${item.server}:${item.port}",
                        color = FreeConfigNeonPalette.TextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Switch(
                checked = item.isEnabled && item.isSupportedByCore,
                enabled = item.isSupportedByCore,
                onCheckedChange = { onToggleEnabled() },
                colors = SwitchDefaults.colors(checkedTrackColor = FreeConfigNeonPalette.NeonPurple),
                modifier = Modifier.testTag("free_config_switch_${item.id}")
            )
        }

        if (!item.isSupportedByCore && !item.unsupportedReason.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(FreeConfigNeonPalette.NeonRed.copy(alpha = 0.14f))
                    .border(1.dp, FreeConfigNeonPalette.NeonRed.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = item.unsupportedReason,
                    color = FreeConfigNeonPalette.NeonRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Metrics Pills (Real Ping, Real DL/UL Speed, Origin)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val (pingLabel, pingColor) = when {
                isTestingPing -> (if (isFa) "در حال پینگ…" else "Pinging…") to FreeConfigNeonPalette.NeonPurple
                item.pingMs > 0L && item.pingMs < 450L -> "${item.pingMs} ms" to FreeConfigNeonPalette.NeonGreen
                item.pingMs >= 450L -> "${item.pingMs} ms" to FreeConfigNeonPalette.NeonAmber
                item.pingMs == 0L -> (if (isFa) "تایم‌اوت" else "Timeout") to FreeConfigNeonPalette.NeonRed
                else -> (if (isFa) "تست‌نشده" else "Untested") to FreeConfigNeonPalette.TextMuted
            }
            MetricTagBadge(text = "Ping: $pingLabel", color = pingColor)

            if (item.downloadMbps >= 0.0 || item.uploadMbps >= 0.0) {
                val dl = if (item.downloadMbps >= 0.0) String.format(Locale.US, "%.1f", item.downloadMbps) else "--"
                val ul = if (item.uploadMbps >= 0.0) String.format(Locale.US, "%.1f", item.uploadMbps) else "--"
                MetricTagBadge(text = "↓$dl / ↑$ul Mbps", color = FreeConfigNeonPalette.CyberCyan)
            }

            MetricTagBadge(
                text = if (isFa) item.origin.labelFa else item.origin.labelEn,
                color = FreeConfigNeonPalette.NeonViolet
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Action Row (Connect/Disconnect, Ping, Health, Speed, Delete)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = onConnectOrDisconnect,
                enabled = item.isSupportedByCore && item.isEnabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActiveTunnel) FreeConfigNeonPalette.NeonRed else FreeConfigNeonPalette.NeonPurple,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .weight(1.2f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("free_connect_item_${item.id}")
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isActiveTunnel) {
                        if (isFa) "قطع" else "Stop"
                    } else {
                        if (isFa) "اتصال" else "Connect"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            IconButton(
                onClick = onTestPing,
                enabled = item.isSupportedByCore && !isTestingPing,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("free_ping_item_${item.id}")
            ) {
                if (isTestingPing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FreeConfigNeonPalette.CyberCyan)
                } else {
                    Icon(Icons.Default.NetworkPing, contentDescription = "Ping Config", tint = FreeConfigNeonPalette.CyberCyan)
                }
            }

            IconButton(
                onClick = onCheckHealth,
                enabled = item.isSupportedByCore,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("free_health_item_${item.id}")
            ) {
                Icon(Icons.Default.HealthAndSafety, contentDescription = "Health Check", tint = FreeConfigNeonPalette.NeonMagenta)
            }

            IconButton(
                onClick = onSpeedTest,
                enabled = item.isSupportedByCore && !isTestingSpeed,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("free_speed_item_${item.id}")
            ) {
                if (isTestingSpeed) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = FreeConfigNeonPalette.NeonGreen)
                } else {
                    Icon(Icons.Default.Speed, contentDescription = "Speed Test", tint = FreeConfigNeonPalette.NeonGreen)
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("free_delete_item_${item.id}")
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Config", tint = FreeConfigNeonPalette.NeonRed)
            }
        }
    }
}

@Composable
private fun MetricTagBadge(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(0.8.dp, color.copy(alpha = 0.48f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(text = text, color = color, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}
