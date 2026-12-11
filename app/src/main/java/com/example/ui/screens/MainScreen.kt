package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.AppSecurityManager
import com.example.core.CleanIpScanResult
import com.example.core.ExclusiveSubscriptions
import com.example.core.ExitIpInfo
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.ServerSortMode
import com.example.core.ServerSortUtil
import com.example.core.ServiceProbeResult
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.ui.TacticalPreset
import com.example.ui.components.ActiveServerQrShareDialog
import com.example.ui.components.AutoSortStatusChip
import com.example.ui.components.CleanIpScannerDialog
import com.example.ui.components.CreatorCommunityHubDialog
import com.example.ui.components.CrownedCrystalPowerOrb
import com.example.ui.components.DynamicVpnStatusBadge
import com.example.ui.components.FlankedSpeedTelemetryRow
import com.example.ui.components.GlassCard
import com.example.ui.components.GlobalServiceProbeCard
import com.example.ui.components.MultiEngineProtocolStrip
import com.example.ui.components.PompLogo
import com.example.ui.components.SpeedSample
import com.example.ui.components.TacticalDefenseCockpitCard
import com.example.ui.components.TopCommunitySupportStrip
import com.example.ui.components.TripleMetricEqualizerRow
import com.example.ui.components.VisualPingIndicatorCard
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.PompStrings
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts
import com.example.vpn.ConnectionQualityResult
import java.util.Locale

/**
 * Heavy-Matte Obsidian Purple & Neon Electric Blue Cockpit Screen for POMP NET MOHAMMAD:
 * Matches user Image 2 aesthetics while empowering 100% genuine Xray-core v26 networking tools.
 */
@Composable
fun MainScreen(
    sessionState: VpnSessionState,
    selectedServer: ServerConfig?,
    allServers: List<ServerConfig> = emptyList(),
    qualityResult: ConnectionQualityResult = ConnectionQualityResult(),
    activeColorTheme: AppColorTheme = AppColorTheme.POMP_DEFAULT,
    isTestingSelectedPing: Boolean = false,
    isTestingAll: Boolean = false,
    isFetchingFreeConfigs: Boolean = false,
    autoConnectStage: String? = null,
    dailyAutoUpdateEnabled: Boolean = true,
    lastDailyFreeSyncMs: Long = 0L,
    autoSortEnabled: Boolean = true,
    nextAutoSortCountdownSec: Long = 1800L,
    pingHistory: List<Long> = emptyList(),
    speedHistory: List<SpeedSample> = emptyList(),
    exitIpInfo: ExitIpInfo? = null,
    isCheckingExitIp: Boolean = false,
    hideServerAddresses: Boolean = false,
    routingSettings: VpnRoutingSettings = VpnRoutingSettings(),
    activeTacticalPreset: TacticalPreset = TacticalPreset.BALANCED,
    autoFailoverEnabled: Boolean = true,
    nextFreeSyncCountdownSec: Long = 3600L,
    freeSyncCountdownFlow: StateFlow<Long>? = null,
    freeSyncIntervalSeconds: Long = 3600L,
    serviceProbeResults: List<ServiceProbeResult> = emptyList(),
    isProbingServices: Boolean = false,
    cleanIpResults: List<CleanIpScanResult> = emptyList(),
    isScanningCleanIps: Boolean = false,
    connectButtonScale: Float = 1.0f,
    isSelectedServerProtected: Boolean = false,
    selectedServerProtectedSpec: ExclusiveSubscriptions.SubSpec? = null,
    onSelectColorTheme: (AppColorTheme) -> Unit = {},
    onRunQualityTest: () -> Unit = {},
    onTestSelectedPing: () -> Unit = {},
    onTestSelectedTcpPing: () -> Unit = onTestSelectedPing,
    onTriggerAutoSort: () -> Unit = {},
    onToggleAutoSort: (Boolean) -> Unit = {},
    onCheckExitIp: () -> Unit = {},
    onQuickSwitchServer: (ServerConfig) -> Unit = {},
    onSwitchNextFastest: () -> Unit = {},
    onConnectFastest: () -> Unit = {},
    onFetchFreeConfigs: () -> Unit = {},
    onFetchAndAutoConnect: () -> Unit = onFetchFreeConfigs,
    onToggleDailyAutoUpdate: (Boolean) -> Unit = {},
    onCycleFreeSyncCadence: () -> Unit = {},
    onGenerateOptimalWarp: () -> Unit = {},
    onGenerateWarpInWarp: () -> Unit = {},
    onConnectTorBridge: () -> Unit = {},
    onConnectPsiphonBridge: () -> Unit = {},
    onSelectTacticalPreset: (TacticalPreset) -> Unit = {},
    onUpdateRoutingSettings: (VpnRoutingSettings) -> Unit = {},
    onToggleAutoFailover: (Boolean) -> Unit = {},
    onStabilizeConnection: () -> Unit = {},
    onProbeGlobalServices: () -> Unit = {},
    onScanCleanIps: () -> Unit = {},
    onApplyCleanIp: (String) -> Unit = {},
    onApplyCleanIpToAll: (String) -> Unit = {},
    onConnectRequested: () -> Unit,
    onDisconnectRequested: () -> Unit,
    onPasteAndConnect: (String) -> Boolean = { false },
    onSelectServerClicked: () -> Unit,
    onNavigateToStats: () -> Unit = {},
    onNavigateToProtocols: () -> Unit = {},
    onOpenUpdater: () -> Unit = {},
    onOpenQrScanner: () -> Unit = {},
    onOpenLogs: () -> Unit = {},
    onOpenThemePicker: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onToggleLanguage: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val palette = PompColors.current
    val strings = PompStrings.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    val isConnected = sessionState.status == VpnStatus.CONNECTED
    val isConnecting = sessionState.status == VpnStatus.CONNECTING

    var pendingActionAfterVpn by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isCleanIpDialogOpen by remember { mutableStateOf(false) }
    var isQrShareDialogOpen by remember { mutableStateOf(false) }
    var isCreatorHubOpen by remember { mutableStateOf(false) }

    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val action = pendingActionAfterVpn
            pendingActionAfterVpn = null
            if (action != null) action() else onConnectRequested()
        } else {
            pendingActionAfterVpn = null
        }
    }

    fun launchWithVpnPermission(action: () -> Unit) {
        val prepareIntent = VpnService.prepare(context)
        if (prepareIntent != null) {
            pendingActionAfterVpn = action
            vpnPrepareLauncher.launch(prepareIntent)
        } else {
            action()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        launchWithVpnPermission { onConnectRequested() }
    }

    val statusText = when (sessionState.status) {
        VpnStatus.CONNECTED -> strings.statusConnected
        VpnStatus.CONNECTING -> strings.statusConnecting
        VpnStatus.DISCONNECTING -> strings.statusDisconnecting
        VpnStatus.ERROR -> strings.statusError
        VpnStatus.DISCONNECTED -> strings.statusDisconnected
    }

    val statusColor = when (sessionState.status) {
        VpnStatus.CONNECTED -> palette.accentSuccess
        VpnStatus.CONNECTING -> palette.primaryAccent
        VpnStatus.ERROR -> palette.accentError
        else -> palette.textMuted
    }

    val displayedPing = when {
        isConnected && sessionState.stats.pingMs > 0L -> sessionState.stats.pingMs
        selectedServer != null -> selectedServer.lastLatency
        else -> -1L
    }

    val geoVersion by NetworkDiagnosticsUtil.geoCacheVersion.collectAsState()

    val topFastestServers = remember(allServers) {
        ServerSortUtil.sortServers(allServers, ServerSortMode.LATENCY_ASC)
            .filter { it.lastLatency > 0L }
            .take(3)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 0A. Subtle Top Animated Brand Signature Ribbon (Team PompNet • Agha Mohammad • MoeinVenom)
            TopFineSignatureStrip(isEn = isEn)

            Spacer(modifier = Modifier.height(6.dp))

            // 0 + 1. UNIFIED FULL-DRAGON HERO STAGE + CROWNED CRYSTAL POWER ORB
            TopHeroCrestStage(
                isEn = isEn,
                isConnected = isConnected,
                isConnecting = isConnecting,
                pingMs = displayedPing,
                activeProtocol = selectedServer?.protocol,
                onOpenThemePicker = onOpenThemePicker,
                onNavigateToSettings = onNavigateToSettings,
                onOpenHubModal = { isCreatorHubOpen = true },
                onOpenAbout = onOpenAbout,
                onToggleLanguage = onToggleLanguage,
                onGenerateWarp = onGenerateOptimalWarp,
                onOpenCleanIp = { isCleanIpDialogOpen = true },
                onFetchFreeConfigs = { launchWithVpnPermission { onFetchFreeConfigs() } },
                onOpenLogs = onOpenLogs,
                onOpenTelegram = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/pompnet")))
                    }
                },
                errorBanner = {
                    if (sessionState.errorMessage != null) {
                        Text(
                            text = sessionState.errorMessage,
                            color = palette.accentError,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                },
                orbContent = {
                    CrownedCrystalPowerOrb(
                        isConnected = isConnected,
                        isConnecting = isConnecting,
                        tapLabel = if (isConnected) strings.tapDisconnect else if (isConnecting) strings.tapConnecting else strings.tapConnect,
                        durationText = if (isConnected) formatMainDuration(sessionState.stats.sessionDurationSeconds) else null,
                        pingMs = displayedPing,
                        isEn = isEn,
                        buttonScale = connectButtonScale,
                        onToggle = {
                            if (isConnected || isConnecting) {
                                onDisconnectRequested()
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                launchWithVpnPermission { onConnectRequested() }
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    DynamicVpnStatusBadge(
                        vpnStatus = sessionState.status,
                        isPinging = isTestingSelectedPing,
                        pingMs = displayedPing,
                        isEn = isEn,
                        onClick = { onTestSelectedPing() }
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 2. FLANKED LIVE DOWNLOAD (Wave) / SERVER SELECTOR / UPLOAD (Wave) HUD (Image 2 Symmetry)
            FlankedSpeedTelemetryRow(
                downloadBps = sessionState.stats.downloadSpeedBps,
                uploadBps = sessionState.stats.uploadSpeedBps,
                pingMs = displayedPing,
                selectedServer = selectedServer,
                hideServerAddresses = hideServerAddresses,
                isEn = isEn,
                onSelectServerClicked = onSelectServerClicked,
                onOpenQrShare = { if (selectedServer != null && !isSelectedServerProtected) isQrShareDialogOpen = true },
                onTapPing = onTestSelectedPing,
                speedHistory = speedHistory,
                isProtectedServer = isSelectedServerProtected,
                protectedSpec = selectedServerProtectedSpec
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Triple Metric Equalizer Row (Speed, Upload sparkline, Download sparkline)
            TripleMetricEqualizerRow(
                totalDownloadBytes = sessionState.stats.downloadBytes,
                totalUploadBytes = sessionState.stats.uploadBytes,
                downloadSpeedBps = sessionState.stats.downloadSpeedBps,
                uploadSpeedBps = sessionState.stats.uploadSpeedBps,
                speedHistory = speedHistory,
                isConnected = isConnected,
                isEn = isEn
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Automated 30-Minute ICMP/TCP Ping Sorter HUD Chip
            AutoSortStatusChip(
                enabled = autoSortEnabled,
                remainingSeconds = nextAutoSortCountdownSec,
                isTesting = isTestingAll,
                isEn = isEn,
                onToggle = onToggleAutoSort,
                onTriggerNow = onTriggerAutoSort
            )

            Spacer(modifier = Modifier.height(7.dp))

            // 2B. IMAGE-2 3-CELL STATUS BAR: Live Session Duration | Active Server | Real Latency (Clean Normal Font)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                borderColor = palette.secondaryAccent.copy(alpha = 0.72f),
                borderWidth = 1.1.dp,
                frostAlpha = 0.97f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    // Quick Next-Server Circular Switch Arrow (Image 2 left edge button on status strip)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(palette.bgDarkSurface)
                            .border(1.dp, palette.secondaryAccent.copy(alpha = 0.72f), CircleShape)
                            .clickable { onSwitchNextFastest() }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "سوییچ سریع به سرور بعدی",
                            tint = palette.cyberGlow,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    // Cell 1: Status + Live Duration
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.bgDarkSurface)
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Column {
                            Text(
                                text = statusText,
                                color = statusColor,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            Text(
                                text = formatMainDuration(sessionState.stats.sessionDurationSeconds),
                                color = palette.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    // Cell 2: Selected Server Summary + Real Flag
                    val (activeSrvFlag, activeCountryFa) = remember(selectedServer?.name, selectedServer?.server, geoVersion) {
                        if (selectedServer != null) {
                            NetworkDiagnosticsUtil.resolveFlagAndCountryFa(selectedServer.name, selectedServer.server)
                        } else {
                            "🌐" to ""
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1.2f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.bgDarkSurface)
                            .clickable { onSelectServerClicked() }
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        if (selectedServer != null) {
                            Text(text = activeSrvFlag, fontSize = 13.sp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Dns,
                                contentDescription = null,
                                tint = palette.violetAccent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Column {
                            Text(
                                text = if (activeCountryFa.isNotBlank() && activeCountryFa != "بین‌الملل") {
                                    if (isEn) "Active • $activeCountryFa" else "سرور فعال • $activeCountryFa"
                                } else {
                                    if (isEn) "Active Server" else "سرور فعال"
                                },
                                color = palette.textMuted,
                                fontSize = 8.sp
                            )
                            val srvSummary = when {
                                selectedServer == null -> if (isEn) "Tap to select" else "انتخاب سرور"
                                isSelectedServerProtected -> "${selectedServer.protocol} • 🔒 ${selectedServerProtectedSpec?.linkBadgeFa ?: "اختصاصی اپ"}"
                                else -> {
                                    val h = if (hideServerAddresses) AppSecurityManager.maskAddress(selectedServer.server) else selectedServer.server
                                    "${selectedServer.protocol} • $h"
                                }
                            }
                            Text(
                                text = srvSummary,
                                color = palette.textPrimary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Cell 3: Real Ping (clean normal font)
                    val pingClr = when {
                        displayedPing in 1..220 -> palette.accentSuccess
                        displayedPing > 220 -> palette.primaryAccent
                        displayedPing == 0L -> palette.accentError
                        else -> palette.textMuted
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(0.85f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.bgDarkSurface)
                            .clickable(enabled = !isTestingSelectedPing) { onTestSelectedPing() }
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = pingClr,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Column {
                            Text(
                                text = if (isEn) "Real Ping" else "پینگ",
                                color = palette.textMuted,
                                fontSize = 8.sp
                            )
                            Text(
                                text = when {
                                    isTestingSelectedPing -> "…"
                                    displayedPing > 0L -> "${displayedPing}ms"
                                    displayedPing == 0L -> "Timeout"
                                    else -> "— ms"
                                },
                                color = pingClr,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. LIVE HOURLY/MINUTE/SECOND FREE CONFIG AUTO-CONNECT BAR (GitHub + Telegram Channels)
            val cadenceLabel = when (freeSyncIntervalSeconds) {
                60L -> "1m"
                300L -> "5m"
                900L -> "15m"
                else -> "1h"
            }
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(enabled = !isFetchingFreeConfigs) {
                        launchWithVpnPermission { onFetchAndAutoConnect() }
                    }
                    .testTag("auto_fetch_connect_free_button"),
                shape = RoundedCornerShape(16.dp),
                borderColor = palette.secondaryAccent,
                borderWidth = 1.3.dp,
                frostAlpha = 0.97f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 11.dp, vertical = 10.dp),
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
                                .clip(CircleShape)
                                .background(palette.secondaryAccent.copy(alpha = 0.25f))
                                .border(1.1.dp, palette.violetAccent.copy(alpha = 0.75f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Diamond,
                                contentDescription = null,
                                tint = palette.violetAccent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    autoConnectStage != null -> autoConnectStage
                                    isFetchingFreeConfigs -> if (isEn) "Benchmarking GitHub + TG…" else "دریافت زنده از گیت‌هاب و کانال‌ها…"
                                    else -> if (isEn) "Live Free Configs + Auto-Connect ⚡" else "دریافت خودکار کانفیگ رایگان (گیت‌هاب + کانال) ⚡"
                                },
                                color = palette.textPrimary,
                                fontSize = 10.6.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            FreeSyncCountdownText(
                                countdownFlow = freeSyncCountdownFlow,
                                fallbackSeconds = nextFreeSyncCountdownSec,
                                dailyAutoUpdateEnabled = dailyAutoUpdateEnabled,
                                isEn = isEn,
                                color = palette.primaryGlow
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.bgCardElevated)
                                .border(1.dp, palette.primaryAccent.copy(alpha = 0.60f), RoundedCornerShape(8.dp))
                                .clickable { onCycleFreeSyncCadence() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("free_sync_cadence_pill")
                        ) {
                            Text(
                                text = cadenceLabel,
                                color = palette.cyberGlow,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (dailyAutoUpdateEnabled) palette.secondaryAccent.copy(alpha = 0.28f)
                                    else palette.textMuted.copy(alpha = 0.16f)
                                )
                                .border(
                                    1.dp,
                                    (if (dailyAutoUpdateEnabled) palette.violetAccent else palette.textMuted).copy(alpha = 0.70f),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onToggleDailyAutoUpdate(!dailyAutoUpdateEnabled) }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                                .testTag("daily_auto_update_pill")
                        ) {
                            Text(
                                text = if (isEn) {
                                    if (dailyAutoUpdateEnabled) "AUTO ✓" else "OFF"
                                } else {
                                    if (dailyAutoUpdateEnabled) "زنده ✓" else "خاموش"
                                },
                                color = if (dailyAutoUpdateEnabled) palette.cyberGlow else palette.textMuted,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(palette.primaryAccent.copy(alpha = 0.18f))
                                .border(1.dp, palette.cyberGlow.copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isFetchingFreeConfigs) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    color = palette.cyberGlow,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    tint = palette.cyberGlow,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4. EXACT TWO SIDE-BY-SIDE ACTION CAPSULES (Image 2: اتصال با کلیپ‌بورد | اتصال سریع‌ترین #۱)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable {
                            val clipText = clipboardManager.getText()?.text.orEmpty()
                            if (clipText.isBlank()) {
                                Toast.makeText(context, strings.clipboardEmptyOrInvalid, Toast.LENGTH_SHORT).show()
                            } else {
                                launchWithVpnPermission {
                                    val ok = onPasteAndConnect(clipText)
                                    Toast.makeText(
                                        context,
                                        if (ok) strings.quickConnectedMsg else strings.clipboardEmptyOrInvalid,
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                        .testTag("quick_paste_connect_button"),
                    shape = RoundedCornerShape(16.dp),
                    borderColor = palette.violetAccent,
                    borderWidth = 1.3.dp,
                    frostAlpha = 0.99f
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPaste,
                            contentDescription = strings.quickPasteConnect,
                            tint = palette.cyberGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEn) "Connect Clipboard" else "اتصال با کلیپ‌بورد",
                            color = palette.textPrimary,
                            fontSize = 10.8.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = !isFetchingFreeConfigs) {
                            if (allServers.isEmpty()) {
                                launchWithVpnPermission { onFetchAndAutoConnect() }
                            } else {
                                launchWithVpnPermission { onConnectFastest() }
                            }
                        }
                        .testTag("main_auto_connect_fastest_button"),
                    shape = RoundedCornerShape(16.dp),
                    borderColor = palette.secondaryAccent,
                    borderWidth = 1.3.dp,
                    frostAlpha = 0.99f
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.RocketLaunch,
                            contentDescription = null,
                            tint = palette.violetAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isEn) "Fastest Connect #1" else "اتصال سریع‌ترین #۱",
                            color = palette.textPrimary,
                            fontSize = 10.8.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 5. VISUAL LIVE PING RADAR — PROMINENTLY AT THE TOP RIGHT BELOW ACTION BUTTONS (Exact Image 2 Position!)
            VisualPingIndicatorCard(
                pingMs = displayedPing,
                selectedServer = selectedServer,
                pingHistory = pingHistory,
                isTestingPing = isTestingSelectedPing,
                onTapTestPing = onTestSelectedPing
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 6. UNIFIED UTILITY DOCK (QR | Real Ping | WARP+ | Live Stats | Xray Logs)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                borderColor = palette.borderSubtle,
                borderWidth = 1.1.dp,
                frostAlpha = 0.97f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactDockToolButton(
                        modifier = Modifier.weight(1f).testTag("main_qr_scanner_button"),
                        label = strings.quickScanQr,
                        icon = Icons.Default.QrCodeScanner,
                        tint = palette.cyberGlow,
                        onClick = onOpenQrScanner
                    )
                    CompactDockToolButton(
                        modifier = Modifier.weight(1f).testTag("main_real_ping_button"),
                        label = if (isTestingSelectedPing) strings.pingTestingNow else strings.quickRealPing,
                        icon = Icons.Default.NetworkPing,
                        tint = palette.accentSuccess,
                        onClick = onTestSelectedPing
                    )
                    CompactDockToolButton(
                        modifier = Modifier.weight(1f).testTag("main_warp_keygen_button"),
                        label = "WARP+",
                        icon = Icons.Default.Cloud,
                        tint = palette.violetAccent,
                        onClick = onGenerateOptimalWarp
                    )
                    CompactDockToolButton(
                        modifier = Modifier.weight(1f).testTag("go_to_stats_button"),
                        label = if (isEn) "Stats" else "آمار",
                        icon = Icons.Default.BarChart,
                        tint = palette.primaryGlow,
                        onClick = onNavigateToStats
                    )
                    CompactDockToolButton(
                        modifier = Modifier.weight(1f).testTag("main_logs_button"),
                        label = strings.quickAppLogs,
                        icon = Icons.Default.Terminal,
                        tint = palette.secondaryAccent,
                        onClick = onOpenLogs
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 6B. MULTI-PROTOCOL TUNNELS (WARP+ • WARP-in-WARP • Tor • Psiphon)
            MultiEngineProtocolStrip(
                isEn = isEn,
                isBusy = isFetchingFreeConfigs,
                onWarpSingle = onGenerateOptimalWarp,
                onWarpInWarp = onGenerateWarpInWarp,
                onTorBridge = { launchWithVpnPermission { onConnectTorBridge() } },
                onPsiphonBridge = { launchWithVpnPermission { onConnectPsiphonBridge() } }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 7. TACTICAL XRAY DEFENSE MATRIX & PRESETS
            TacticalDefenseCockpitCard(
                activePreset = activeTacticalPreset,
                routingSettings = routingSettings,
                autoFailoverEnabled = autoFailoverEnabled,
                isEn = isEn,
                onSelectPreset = onSelectTacticalPreset,
                onUpdateSettings = onUpdateRoutingSettings,
                onToggleAutoFailover = onToggleAutoFailover,
                onStabilizeConnection = onStabilizeConnection,
                onOpenCleanIpScanner = { isCleanIpDialogOpen = true }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 8. REAL GLOBAL SERVICE PROBE (YouTube / Telegram / Google / Cloudflare / GitHub)
            GlobalServiceProbeCard(
                results = serviceProbeResults,
                isProbing = isProbingServices,
                isEn = isEn,
                onRunProbe = onProbeGlobalServices
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 9. EXIT IP + GEO VERIFIER STRIP
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isCheckingExitIp) { onCheckExitIp() }
                    .testTag("main_exit_ip_bar"),
                shape = RoundedCornerShape(14.dp),
                borderColor = palette.borderSubtle,
                borderWidth = 1.dp,
                frostAlpha = 0.97f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = palette.primaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isCheckingExitIp -> if (isEn) "Checking Exit IP…" else "در حال بررسی IP خروجی…"
                                exitIpInfo != null && exitIpInfo.ip.isNotBlank() ->
                                    "${NetworkDiagnosticsUtil.countryFlagEmoji(exitIpInfo.countryCode)} ${exitIpInfo.ip} • ${exitIpInfo.countryName}"
                                else -> if (isEn) "Tap to Verify Real Exit IP & Geo" else "استعلام واقعی IP خروجی و کشور سرور"
                            },
                            color = palette.textPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isCheckingExitIp) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = palette.cyberGlow, strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = if (isEn) "Check" else "بررسی ✓",
                            color = palette.accentSuccess,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }

            // 10. FLOATING TOP-3 FASTEST CHIPS
            AnimatedVisibility(visible = topFastestServers.isNotEmpty()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("top_fastest_switcher_card"),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        topFastestServers.forEachIndexed { idx, srv ->
                            val isCur = srv.id == selectedServer?.id
                            val medal = when (idx) {
                                0 -> "🥇"
                                1 -> "🥈"
                                else -> "🥉"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isCur) palette.secondaryAccent.copy(alpha = 0.30f)
                                        else palette.bgCard
                                    )
                                    .border(
                                        1.dp,
                                        if (isCur) palette.cyberGlow else palette.borderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onQuickSwitchServer(srv) }
                                    .padding(horizontal = 9.dp, vertical = 6.dp)
                                    .testTag("top_fastest_chip_${idx + 1}")
                            ) {
                                Text(text = medal, fontSize = 10.sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                val chipDisplayName = remember(srv.name, srv.server, geoVersion) {
                                    NetworkDiagnosticsUtil.formatServerNameWithFlag(srv.name, srv.server)
                                }
                                Text(
                                    text = chipDisplayName,
                                    color = palette.textPrimary,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(78.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${srv.lastLatency}ms",
                                    color = palette.accentSuccess,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.primaryAccent.copy(alpha = 0.18f))
                                .border(1.dp, palette.primaryAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                .clickable { onSwitchNextFastest() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("switch_next_fastest_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                tint = palette.cyberGlow,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (isEn) "Next" else "بعدی",
                                color = palette.cyberGlow,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (isCleanIpDialogOpen) {
        CleanIpScannerDialog(
            results = cleanIpResults,
            isScanning = isScanningCleanIps,
            selectedServer = selectedServer,
            isEn = isEn,
            onStartScan = onScanCleanIps,
            onApplyIp = onApplyCleanIp,
            onApplyIpToAllCdn = onApplyCleanIpToAll,
            onDismiss = { isCleanIpDialogOpen = false },
            isSelectedServerProtected = isSelectedServerProtected
        )
    }

    if (isQrShareDialogOpen && selectedServer != null && !isSelectedServerProtected) {
        ActiveServerQrShareDialog(
            server = selectedServer,
            isEn = isEn,
            onDismiss = { isQrShareDialogOpen = false }
        )
    }

    if (isCreatorHubOpen) {
        CreatorCommunityHubDialog(
            isEn = isEn,
            onDismiss = { isCreatorHubOpen = false }
        )
    }
}

@Composable
fun StatBox(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subValue: String? = null,
    icon: ImageVector,
    iconTint: Color
) {
    val palette = PompColors.current
    GlassCard(modifier = modifier, shape = RoundedCornerShape(16.dp), frostAlpha = 0.97f) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = title, color = palette.textSecondary, fontSize = 10.sp)
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(15.dp))
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(text = value, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Black)
            if (subValue != null) {
                Text(text = subValue, color = iconTint, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CompactDockToolButton(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val palette = PompColors.current
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(11.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TopHeroCrestStage(
    isEn: Boolean,
    isConnected: Boolean,
    isConnecting: Boolean,
    pingMs: Long,
    activeProtocol: String?,
    onOpenThemePicker: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onOpenHubModal: () -> Unit,
    onOpenAbout: () -> Unit,
    onToggleLanguage: () -> Unit,
    onGenerateWarp: () -> Unit,
    onOpenCleanIp: () -> Unit,
    onFetchFreeConfigs: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenTelegram: () -> Unit,
    errorBanner: @Composable () -> Unit = {},
    orbContent: @Composable () -> Unit = {}
) {
    val palette = PompColors.current
    val dragonMotion = rememberInfiniteTransition(label = "hero_dragon_motion")
    val dragonBreathYState = dragonMotion.animateFloat(
        initialValue = -2.0f,
        targetValue = 2.0f,
        animationSpec = infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hero_dragon_y"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(
                1.3.dp,
                Brush.verticalGradient(
                    listOf(
                        palette.violetAccent.copy(alpha = 0.82f),
                        palette.secondaryAccent.copy(alpha = 0.55f),
                        palette.primaryAccent.copy(alpha = 0.72f)
                    )
                ),
                RoundedCornerShape(22.dp)
            )
    ) {
        // Clean Cosmic Purple & Neon Blue Crystal Dragon Artwork (zero baked-in UI / fake status bar)
        Image(
            painter = painterResource(id = R.drawable.img_pomp_purple_backdrop),
            contentDescription = "POMP NET MOHAMMAD Crystal Dragon Crest",
            contentScale = ContentScale.Crop,
            alignment = Alignment.Center,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    translationY = dragonBreathYState.value.dp.toPx()
                    scaleX = 1.015f
                    scaleY = 1.015f
                }
        )

        // Edge blends into deep obsidian #050309
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.00f to palette.bgDark.copy(alpha = 0.76f),
                            0.12f to Color.Transparent,
                            0.82f to Color.Transparent,
                            1.00f to palette.bgDark
                        )
                    )
                )
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Upper Stage: Bespoke Top Action & Engine HUD Bar + Dragon Art + Vertical Tool Rail + Brand Badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp)
            ) {
                // Custom Top HUD Bar (Theme + Language | Live Xray v26 Core Engine Capsule | Settings)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.14f), palette.bgCard.copy(alpha = 0.94f))
                                    )
                                )
                                .border(
                                    1.3.dp,
                                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.50f), palette.violetAccent)),
                                    CircleShape
                                )
                                .clickable { onOpenThemePicker() }
                                .testTag("theme_quick_button")
                        ) {
                            Icon(Icons.Default.Person, contentDescription = "پروفایل و تم‌ها", tint = palette.primaryGlow, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.12f), palette.bgCard.copy(alpha = 0.94f))
                                    )
                                )
                                .border(
                                    1.1.dp,
                                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), palette.secondaryAccent.copy(alpha = 0.85f))),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onToggleLanguage() }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("language_toggle_button")
                        ) {
                            Text(
                                text = if (isEn) "FA" else "EN",
                                color = palette.primaryGlow,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    // Bespoke Live Xray-core v26 Telemetry Pill above the Logo/Hero Crest
                    val engineAccent = when {
                        isConnected -> palette.accentSuccess
                        isConnecting -> palette.cyberGlow
                        else -> palette.violetAccent
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.12f), palette.bgCard.copy(alpha = 0.95f))
                                )
                            )
                            .border(
                                1.2.dp,
                                Brush.horizontalGradient(listOf(engineAccent, Color.White.copy(alpha = 0.42f), engineAccent)),
                                RoundedCornerShape(16.dp)
                            )
                            .clickable { onOpenLogs() }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                            .testTag("hero_engine_hud_pill")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(engineAccent)
                        )
                        Text(
                            text = when {
                                isConnected && pingMs > 0L -> if (isEn) "POMP NET CORE • ${activeProtocol ?: "TUN"} • ${pingMs}ms" else "هسته اپ پمپ‌نت • ${activeProtocol ?: "TUN"} • ${pingMs}ms"
                                isConnected -> if (isEn) "POMP NET CORE • ${activeProtocol ?: "LIVE"}" else "هسته اپ پمپ‌نت • متصل (${activeProtocol ?: "LIVE"})"
                                isConnecting -> if (isEn) "POMP NET v${com.example.BuildConfig.VERSION_NAME} • CONNECTING…" else "پمپ‌نت v${com.example.BuildConfig.VERSION_NAME} • اتصال واقعی…"
                                else -> if (isEn) "POMP NET v${com.example.BuildConfig.VERSION_NAME} • REAL CORE" else "پمپ‌نت نسخه ${com.example.BuildConfig.VERSION_NAME} • آماده"
                            },
                            color = palette.textPrimary,
                            fontSize = 8.4.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                    }

                    // Top-Right Compact Pro Hub Micro-Button + Liquid Glass Settings Icon
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TopCommunitySupportStrip(
                            isEn = isEn,
                            onOpenHubModal = onOpenHubModal
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.White.copy(alpha = 0.14f), palette.bgCard.copy(alpha = 0.94f))
                                    )
                                )
                                .border(
                                    1.3.dp,
                                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.50f), palette.secondaryAccent)),
                                    CircleShape
                                )
                                .clickable { onNavigateToSettings() }
                                .testTag("main_settings_corner_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "تنظیمات", tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Left Vertical Floating 5-Icon Rail
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 7.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.bgCard.copy(alpha = 0.96f))
                        .border(1.1.dp, palette.secondaryAccent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 4.dp, vertical = 5.dp)
                ) {
                    HeroRailIcon(Icons.Default.Diamond, "Themes", palette.cyberGlow, onOpenThemePicker)
                    HeroRailIcon(Icons.Default.WorkspacePremium, "WARP+", palette.violetAccent, onGenerateWarp)
                    HeroRailIcon(Icons.Default.Star, "Clean IP", Color(0xFFFACC15), onOpenCleanIp)
                    HeroRailIcon(Icons.Default.CardGiftcard, "Free Configs", palette.accentSuccess, onFetchFreeConfigs)
                    HeroRailIcon(Icons.AutoMirrored.Filled.Send, "Telegram", palette.primaryGlow, onOpenTelegram)
                }

                // Right Beveled Crest Card ("Mohammad V2Ray ✓", opaque obsidian so crisp & clickable for About)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 9.dp, bottom = 14.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.bgCard)
                        .border(1.4.dp, palette.violetAccent, RoundedCornerShape(14.dp))
                        .clickable { onOpenAbout() }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = palette.cyberGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Mohammad",
                        color = palette.textPrimary,
                        fontFamily = PompFonts.displayCyber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "V2Ray ✓",
                        color = palette.primaryGlow,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Solid Opaque Matte Signature Banner anchored between Dragon Crest & Connect Orb (exact Image 1 layout!)
            TopAnimatedSignatureGlassBanner(isEn = isEn)

            errorBanner()

            // Crowned Crystal Power Orb seamlessly integrated over the Dragon's Chains & Altar
            orbContent()
        }
    }
}

@Composable
private fun HeroRailIcon(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(23.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(0.8.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(7.dp))
            .clickable { onClick() }
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(13.dp))
    }
}

@Composable
private fun TopAnimatedSignatureGlassBanner(isEn: Boolean) {
    val palette = PompColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "top_glass_signature")
    val shimmerShiftState = infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val cometOrbitState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "comet_orbit"
    )
    val haloSpinState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_spin"
    )
    val breathPulseState = infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "signature_breath"
    )

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top_animated_signature_banner"),
        shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp, topStart = 8.dp, topEnd = 8.dp),
        borderColor = Color.Transparent,
        borderWidth = 0.dp,
        frostAlpha = 0.98f
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            palette.deepAccent.copy(alpha = 0.34f),
                            palette.bgCard,
                            palette.secondaryAccent.copy(alpha = 0.22f),
                            palette.bgCard
                        )
                    )
                )
        ) {
            // Animated Holographic Shimmer + Aurora Stars + Orbiting Neon Comet Border (Zero Recomposition)
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val tOrbit = cometOrbitState.value
                val pulse = breathPulseState.value
                val centerX = w * shimmerShiftState.value
                val bandHalfWidth = w * 0.26f

                // Diagonal Holographic Glass Sweep
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            palette.cyberGlow.copy(alpha = 0.16f),
                            palette.violetAccent.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        start = Offset(centerX - bandHalfWidth, 0f),
                        end = Offset(centerX + bandHalfWidth, h)
                    )
                )

                // Twinkling Cosmic Constellation Sparkles
                val starAnchors = listOf(
                    0.18f to 0.24f,
                    0.34f to 0.78f,
                    0.56f to 0.20f,
                    0.72f to 0.80f,
                    0.86f to 0.26f
                )
                starAnchors.forEachIndexed { idx, (sxFrac, syFrac) ->
                    val phase = ((tOrbit * 3f + idx * 0.22f) % 1f)
                    val glow = (0.5f + 0.5f * sin(phase * Math.PI * 2.0)).toFloat()
                    val sx = w * sxFrac
                    val sy = h * syFrac
                    drawCircle(
                        color = (if (idx % 2 == 0) palette.cyberGlow else palette.violetAccent).copy(alpha = 0.20f + 0.55f * glow),
                        radius = (1.1f + 1.5f * glow).dp.toPx(),
                        center = Offset(sx, sy)
                    )
                }

                // Animated Kinetic Perimeter Gradient Stroke
                val cornerR = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.cyberGlow,
                            palette.violetAccent,
                            palette.accentSuccess,
                            palette.secondaryAccent,
                            palette.cyberGlow
                        ),
                        start = Offset(w * ((tOrbit * 2f) % 1f), 0f),
                        end = Offset(w * (((tOrbit * 2f) % 1f) + 0.75f), h)
                    ),
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(w - 2.dp.toPx(), h - 2.dp.toPx()),
                    cornerRadius = cornerR,
                    style = Stroke(width = 1.6.dp.toPx())
                )

                // Dual Opposing Photon Comets Gliding Along Top & Bottom Rails
                val pad = 4.dp.toPx()
                val topCometX = pad + (w - 2f * pad) * tOrbit
                val botCometX = pad + (w - 2f * pad) * (1f - tOrbit)
                drawCircle(
                    color = palette.cyberGlow.copy(alpha = 0.50f * pulse),
                    radius = 5.5.dp.toPx(),
                    center = Offset(topCometX, 2.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.1.dp.toPx(),
                    center = Offset(topCometX, 2.dp.toPx())
                )
                drawCircle(
                    color = palette.violetAccent.copy(alpha = 0.50f * pulse),
                    radius = 5.5.dp.toPx(),
                    center = Offset(botCometX, h - 2.dp.toPx())
                )
                drawCircle(
                    color = Color.White,
                    radius = 2.1.dp.toPx(),
                    center = Offset(botCometX, h - 2.dp.toPx())
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Orbiting Halo around PompLogo
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = haloSpinState.value
                                val s = breathPulseState.value
                                scaleX = s
                                scaleY = s
                            }
                    ) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f - 1.dp.toPx()
                        drawCircle(
                            brush = Brush.sweepGradient(listOf(palette.cyberGlow, palette.violetAccent, palette.accentSuccess, palette.cyberGlow)),
                            radius = r,
                            center = c,
                            style = Stroke(width = 1.6.dp.toPx(), pathEffect = dashEffect, cap = StrokeCap.Round)
                        )
                        drawCircle(Color.White, radius = 2.dp.toPx(), center = Offset(c.x + r, c.y))
                    }
                    PompLogo(size = 38.dp, isGlowing = true)
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isEn) "Coded by PompNet Team" else "کدنویسی شده توسط تیم پمپ‌نت",
                            color = palette.textPrimary,
                            fontFamily = PompFonts.fantasyPersian,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF1A1033),
                                            Color(0xFF28174D)
                                        )
                                    )
                                )
                                .border(
                                    width = 0.85.dp,
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.55f),
                                            palette.violetAccent.copy(alpha = 0.9f),
                                            palette.cyberGlow.copy(alpha = 0.85f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(7.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "MoeinVenom",
                                color = Color(0xFFF5F3FF),
                                fontFamily = PompFonts.displayCyber,
                                fontSize = 8.2.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.7.sp,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (isEn) {
                            "Programmed by Agha Mohammad • Real Zero-Lag Core"
                        } else {
                            "برنامه‌نویسی شده توسط آقا محمد • واقعی و بدون لگ"
                        },
                        color = Color(0xFFA5F3FC),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF311056).copy(alpha = 0.90f),
                                        Color(0xFF064E3B).copy(alpha = 0.78f)
                                    )
                                )
                            )
                            .border(
                                0.85.dp,
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFFFDE68A).copy(alpha = 0.78f),
                                        Color(0xFF34D399).copy(alpha = 0.85f)
                                    )
                                ),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isEn) {
                                "💎 Special Thanks & Appreciation to MoeinVenom • Dedicated In-App Servers Owned by MoeinVenom 👑"
                            } else {
                                "💎 با تقدیر و تشکر ویژه از MoeinVenom • سرورهای اختصاصی که در اپلیکیشن هست متعلق به معین ونوم است 👑"
                            },
                            color = Color(0xFFFDE68A),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 12.5.sp,
                            modifier = Modifier.testTag("moeinvenom_servers_credit_text")
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Kinetic Holographic Royal "POMP CORE" Crest Seal
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.linearGradient(listOf(palette.secondaryAccent, palette.deepAccent, palette.primaryAccent.copy(alpha = 0.85f))))
                        .padding(1.5.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.bgDark.copy(alpha = 0.82f))
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "POMP",
                                color = Color.White,
                                fontFamily = PompFonts.displayCyber,
                                fontSize = 9.2.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.graphicsLayer {
                                    val pulse = breathPulseState.value
                                    scaleX = pulse
                                    scaleY = pulse
                                }
                            )
                            Text(
                                text = "CORE v26",
                                color = palette.cyberGlow,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontSize = 6.8.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopFineSignatureStrip(isEn: Boolean) {
    val palette = PompColors.current
    val transition = rememberInfiniteTransition(label = "top_fine_signature")
    // Gentle, hypnotic slow glow breathe (zero dizzying marquee or harsh flash)
    val softGlowAlpha by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "top_fine_glow"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF140D26).copy(alpha = 0.96f),
                        Color(0xFF0A0616).copy(alpha = 0.98f)
                    )
                )
            )
            .testTag("top_moeinvenom_signature_strip")
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val glow = softGlowAlpha
            // Subtle top platinum liquid-glass reflection hairline
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.36f * glow),
                        Color(0xFFA5F3FC).copy(alpha = 0.42f * glow),
                        Color.Transparent
                    )
                ),
                start = Offset(18.dp.toPx(), 1.dp.toPx()),
                end = Offset(w - 18.dp.toPx(), 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
            // Soft outer violet-cyan jewel frame
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        palette.violetAccent.copy(alpha = 0.45f * glow),
                        Color(0xFF60D5FF).copy(alpha = 0.55f * glow),
                        palette.violetAccent.copy(alpha = 0.45f * glow)
                    )
                ),
                topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                size = Size(w - 1.dp.toPx(), h - 1.dp.toPx()),
                cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF2B1254),
                                    Color(0xFF15224A)
                                )
                            )
                        )
                        .border(
                            width = 0.9.dp,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFE9D5FF).copy(alpha = 0.65f),
                                    Color(0xFF38BDF8).copy(alpha = 0.85f)
                                )
                            ),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "MoeinVenom",
                        color = Color.White,
                        fontFamily = PompFonts.displayCyber,
                        fontSize = 8.6.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.9.sp,
                        maxLines = 1
                    )
                }
                Text(
                    text = if (isEn) "PompNet Team • Agha Mohammad" else "تیم پمپ‌نت  •  آقا محمد",
                    color = Color(0xFFF3F0FF),
                    fontFamily = PompFonts.fantasyPersian,
                    fontSize = 10.2.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (isEn) {
                    "Coded by PompNet Team • Programmed by Agha Mohammad • MoeinVenom v${com.example.BuildConfig.VERSION_NAME}"
                } else {
                    "کدنویسی شده توسط تیم پمپ‌نت • برنامه‌نویسی شده توسط آقا محمد"
                },
                color = Color(0xFFA5B4FC),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (isEn) {
                    "💎 Special Thanks to MoeinVenom • Dedicated In-App Servers Owned by MoeinVenom"
                } else {
                    "💎 با تشکر از MoeinVenom • سرورهای اختصاصی این اپ متعلق به معین ونوم است"
                },
                color = Color(0xFFFDE68A),
                fontSize = 8.2.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FreeSyncCountdownText(
    countdownFlow: StateFlow<Long>?,
    fallbackSeconds: Long,
    dailyAutoUpdateEnabled: Boolean,
    isEn: Boolean,
    color: Color
) {
    val liveSec = if (countdownFlow != null) {
        val stateVal by countdownFlow.collectAsState()
        stateVal
    } else {
        fallbackSeconds
    }
    val countdownFormatted = formatCountdownHms(liveSec)
    Text(
        text = if (isEn) {
            "Next Sync: $countdownFormatted • Real Xray Ping"
        } else {
            if (dailyAutoUpdateEnabled) "آپدیت بعدی: $countdownFormatted • پینگ واقعی Xray ✓"
            else "آپدیت خودکار موقتاً متوقف • ضربه برای دریافت فوری"
        },
        color = color,
        fontSize = 8.6.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

private fun formatCountdownHms(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0L)
    val hrs = s / 3600L
    val mins = (s % 3600L) / 60L
    val secs = s % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
}

private fun formatMainDuration(seconds: Long): String {
    val hrs = seconds / 3600
    val mins = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
