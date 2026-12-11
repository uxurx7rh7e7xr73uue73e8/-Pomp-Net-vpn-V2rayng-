package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ExclusiveSubscriptions
import com.example.ui.MainViewModel
import com.example.ui.components.AnimatedPompNavBar
import com.example.ui.components.AppLockOverlay
import com.example.ui.components.CyberAnimatedBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.PompLogo
import com.example.ui.components.TelegramIcon
import com.example.ui.components.ThemeSelectorComponent
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsForLanguage
import com.example.ui.screens.AboutDialog
import com.example.ui.screens.AiScreen
import com.example.ui.screens.ConfigsScreen
import com.example.ui.screens.CoreLogsDialog
import com.example.ui.screens.MainScreen
import com.example.ui.screens.OwnerStatsScreen
import com.example.ui.screens.PlayStoreGuideDialog
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.ToolsAndProtocolsScreen
import com.example.ui.screens.UpdateDialog
import com.example.ui.screens.VipPurchaseScreen
import com.example.freeconfig.FreeConfigViewModel
import com.example.freeconfig.ui.PompFreeConfigScreen
import com.example.freeconfig.ui.PompMahsaEngineScreen
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts
import com.example.ui.theme.PompNetTheme
import com.example.ui.utils.TelegramUtils

enum class NavTab {
    DASHBOARD,
    STATS,
    CONFIGS,
    FREE_CONFIGS,
    MAHSA_ENGINE,
    PROTOCOLS,
    SUBSCRIPTIONS,
    OWNER_STATS,
    SETTINGS,
    VIP_PURCHASE,
    AI
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val freeConfigViewModel: FreeConfigViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val activeTheme by viewModel.appColorTheme.collectAsState()
            PompNetTheme(colorTheme = activeTheme) {
                PompNetApp(
                    viewModel = viewModel,
                    freeConfigViewModel = freeConfigViewModel
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PompNetApp(
    viewModel: MainViewModel,
    freeConfigViewModel: FreeConfigViewModel
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sessionState by viewModel.sessionState.collectAsState()
    val allServers by viewModel.allServers.collectAsState()
    val selectedServer by viewModel.selectedServer.collectAsState()
    val allSubscriptions by viewModel.allSubscriptions.collectAsState()
    val subscriptionUsageMap by viewModel.subscriptionUsageMap.collectAsState()
    val routingSettings by viewModel.routingSettings.collectAsState()
    val startOnBoot by viewModel.startOnBoot.collectAsState()
    val subAutoUpdateHours by viewModel.subAutoUpdateHours.collectAsState()
    val isTestingAll by viewModel.isTestingAll.collectAsState()
    val testingServerIds by viewModel.testingServerIds.collectAsState()
    val isTestingSelectedPing by viewModel.isTestingSelectedPing.collectAsState()
    val pingHistory by viewModel.pingHistory.collectAsState()
    val aiMessages by viewModel.aiChatMessages.collectAsState()
    val isAiThinking by viewModel.isAiThinking.collectAsState()
    val pendingScannedServer by viewModel.pendingScannedServer.collectAsState()
    val releaseCheckState by viewModel.releaseCheckState.collectAsState()
    val binaryDownloadState by viewModel.binaryDownloadState.collectAsState()
    val qualityTestResult by viewModel.qualityTestResult.collectAsState()
    val speedHistory by viewModel.speedHistory.collectAsState()
    val exitIpInfo by viewModel.exitIpInfo.collectAsState()
    val isCheckingExitIp by viewModel.isCheckingExitIp.collectAsState()
    val appColorTheme by viewModel.appColorTheme.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val serverSortMode by viewModel.serverSortMode.collectAsState()
    val customServerOrder by viewModel.customServerOrder.collectAsState()
    val favoriteServerIds by viewModel.favoriteServerIds.collectAsState()
    val isUpdatingSubscriptions by viewModel.isUpdatingSubscriptions.collectAsState()
    val isAppLockEnabled by viewModel.isAppLockEnabled.collectAsState()
    val isAppLocked by viewModel.isAppLocked.collectAsState()
    val isBiometricEnabled by viewModel.isBiometricEnabled.collectAsState()
    val hideServerAddresses by viewModel.hideServerAddresses.collectAsState()
    val isFetchingFreeConfigs by viewModel.isFetchingFreeConfigs.collectAsState()
    val autoConnectStage by viewModel.autoConnectStage.collectAsState()
    val dailyAutoUpdateEnabled by viewModel.dailyAutoUpdateEnabled.collectAsState()
    val lastDailyFreeSyncMs by viewModel.lastDailyFreeSyncMs.collectAsState()
    val autoFailoverEnabled by viewModel.autoFailoverEnabled.collectAsState()
    val activeTacticalPreset by viewModel.activeTacticalPreset.collectAsState()
    val freeSyncIntervalSeconds by viewModel.freeSyncIntervalSeconds.collectAsState()
    val serviceProbeResults by viewModel.serviceProbeResults.collectAsState()
    val isProbingServices by viewModel.isProbingServices.collectAsState()
    val cleanIpResults by viewModel.cleanIpResults.collectAsState()
    val isScanningCleanIps by viewModel.isScanningCleanIps.collectAsState()
    val autoSortEnabled by viewModel.autoSortEnabled.collectAsState()
    val nextAutoSortCountdownSec by viewModel.nextAutoSortCountdownSec.collectAsState()
    val freeConfigSources by viewModel.freeConfigSources.collectAsState()
    val freeAutomationPrefs by viewModel.freeAutomationPrefs.collectAsState()
    val localLanIps by viewModel.localLanIps.collectAsState()
    val ownerTelemetry by viewModel.ownerTelemetry.collectAsState()

    val palette = PompColors.current
    val appStrings = remember(appLanguage) { stringsForLanguage(appLanguage) }
    val layoutDir = if (appLanguage == AppLanguage.EN) LayoutDirection.Ltr else LayoutDirection.Rtl

    var showSplash by remember { mutableStateOf(true) }
    var currentTab by remember { mutableStateOf(NavTab.DASHBOARD) }
    var isQrScannerOpen by remember { mutableStateOf(false) }
    var isLogsDialogOpen by remember { mutableStateOf(false) }
    var isAboutDialogOpen by remember { mutableStateOf(false) }
    var isUpdateDialogOpen by remember { mutableStateOf(false) }
    var isPlayStoreGuideOpen by remember { mutableStateOf(false) }
    var isThemePickerOpen by remember { mutableStateOf(false) }

    val startupNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, showSplash) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !showSplash) {
                viewModel.onAppEntered(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    androidx.compose.runtime.LaunchedEffect(showSplash) {
        if (!showSplash) {
            viewModel.onAppEntered(context)
        }
        if (!showSplash && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                val bootPrefs = context.applicationContext.getSharedPreferences("pompnet_boot_prefs", Context.MODE_PRIVATE)
                if (!bootPrefs.getBoolean("startup_notif_prompted_v2", false)) {
                    bootPrefs.edit().putBoolean("startup_notif_prompted_v2", true).apply()
                    startupNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(sessionState.status, sessionState.errorMessage) {
        if (sessionState.status == com.example.data.model.VpnStatus.ERROR && !sessionState.errorMessage.isNullOrBlank()) {
            android.widget.Toast.makeText(context, sessionState.errorMessage, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDir,
        LocalAppLanguage provides appLanguage,
        LocalAppStrings provides appStrings
    ) {
        if (showSplash) {
            com.example.ui.screens.SplashScreen(
                onSplashFinished = { showSplash = false }
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().background(palette.bgDark)) {
                // Clean, crystal-sharp deep obsidian & rich violet-indigo backdrop (zero ghosted baked-in text behind cards)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    palette.bgDark,
                                    palette.deepAccent.copy(alpha = if (palette.isLight) 0.08f else 0.34f),
                                    palette.bgDarkSurface,
                                    palette.bgDark
                                )
                            )
                        )
                )

                CyberAnimatedBackground(alpha = 0.56f)

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    topBar = {
                        if (currentTab != NavTab.DASHBOARD) {
                        TopAppBar(
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PompLogo(size = 30.dp, isGlowing = true)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "POMP NET MOHAMMAD & MoeinVenom",
                                            color = palette.textPrimary,
                                            fontFamily = PompFonts.displayCyber,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = appStrings.appSubtitle,
                                            color = palette.primaryGlow,
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            },
                            actions = {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.secondaryAccent.copy(alpha = 0.20f))
                                        .border(1.dp, palette.secondaryAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                        .clickable { viewModel.toggleAppLanguage() }
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                        .testTag("language_toggle_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (appLanguage == AppLanguage.FA) "EN" else "FA",
                                        color = palette.primaryGlow,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                                IconButton(
                                    onClick = { isThemePickerOpen = true },
                                    modifier = Modifier.testTag("theme_quick_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = appStrings.colorThemeLabel,
                                        tint = palette.secondaryAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (isAppLockEnabled) {
                                    IconButton(
                                        onClick = { viewModel.lockAppNow() },
                                        modifier = Modifier.testTag("lock_top_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Lock App",
                                            tint = palette.accentSuccess,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { isAboutDialogOpen = true },
                                    modifier = Modifier.testTag("about_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "About",
                                        tint = palette.textMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = palette.bgDarkSurface.copy(alpha = 0.96f),
                                titleContentColor = palette.textPrimary
                            )
                        )
                        }
                    },
                    bottomBar = {
                        AnimatedPompNavBar(
                            currentTab = currentTab,
                            onTabSelected = { currentTab = it }
                        )
                    }
                ) { innerPadding ->
                    BackHandler(enabled = currentTab != NavTab.DASHBOARD) {
                        currentTab = NavTab.DASHBOARD
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                val forward = targetState.ordinal >= initialState.ordinal
                                val enterOffset = if (forward) -120 else 120
                                val exitOffset = if (forward) 120 else -120
                                (slideInHorizontally(animationSpec = tween(280)) { enterOffset } +
                                    fadeIn(animationSpec = tween(260)) +
                                    scaleIn(initialScale = 0.97f, animationSpec = tween(280)))
                                    .togetherWith(
                                        slideOutHorizontally(animationSpec = tween(200)) { exitOffset } +
                                            fadeOut(animationSpec = tween(180))
                                    )
                            },
                            label = "pomp_tab_transition"
                        ) { targetTab ->
                            when (targetTab) {
                                NavTab.DASHBOARD -> MainScreen(
                                    sessionState = sessionState,
                                    selectedServer = selectedServer,
                                    allServers = allServers,
                                    qualityResult = qualityTestResult,
                                    activeColorTheme = appColorTheme,
                                    isTestingSelectedPing = isTestingSelectedPing,
                                    isTestingAll = isTestingAll,
                                    isFetchingFreeConfigs = isFetchingFreeConfigs,
                                    autoConnectStage = autoConnectStage,
                                    dailyAutoUpdateEnabled = dailyAutoUpdateEnabled,
                                    lastDailyFreeSyncMs = lastDailyFreeSyncMs,
                                    autoSortEnabled = autoSortEnabled,
                                    nextAutoSortCountdownSec = nextAutoSortCountdownSec,
                                    pingHistory = pingHistory,
                                    speedHistory = speedHistory,
                                    exitIpInfo = exitIpInfo,
                                    isCheckingExitIp = isCheckingExitIp,
                                    hideServerAddresses = hideServerAddresses,
                                    routingSettings = routingSettings,
                                    activeTacticalPreset = activeTacticalPreset,
                                    autoFailoverEnabled = autoFailoverEnabled,
                                    freeSyncCountdownFlow = viewModel.nextFreeSyncCountdownSec,
                                    freeSyncIntervalSeconds = freeSyncIntervalSeconds,
                                    serviceProbeResults = serviceProbeResults,
                                    isProbingServices = isProbingServices,
                                    cleanIpResults = cleanIpResults,
                                    isScanningCleanIps = isScanningCleanIps,
                                    connectButtonScale = freeAutomationPrefs.connectButtonScale,
                                    isSelectedServerProtected = ExclusiveSubscriptions.isProtectedServer(
                                        selectedServer,
                                        ExclusiveSubscriptions.protectedSubscriptionIds(allSubscriptions)
                                    ),
                                    selectedServerProtectedSpec = ExclusiveSubscriptions.findSpecForServer(
                                        selectedServer,
                                        allSubscriptions
                                    ),
                                    onSelectColorTheme = { viewModel.setAppColorTheme(it) },
                                    onRunQualityTest = {
                                        viewModel.runConnectionQualityTest(context)
                                    },
                                    onTestSelectedPing = {
                                        viewModel.testSelectedServerRealPing(context)
                                    },
                                    onTestSelectedTcpPing = {
                                        val srv = selectedServer ?: allServers.firstOrNull()
                                        if (srv != null) viewModel.testTcpPing(srv)
                                    },
                                    onTriggerAutoSort = {
                                        viewModel.triggerAutoSortNow()
                                    },
                                    onToggleAutoSort = {
                                        viewModel.setAutoSortEnabled(it)
                                    },
                                    onCheckExitIp = {
                                        viewModel.checkExitIp()
                                    },
                                    onQuickSwitchServer = { server ->
                                        viewModel.connectServer(context, server)
                                    },
                                    onSwitchNextFastest = {
                                        viewModel.switchToNextFastestServer(context)
                                    },
                                    onConnectFastest = {
                                        viewModel.connectFastestServer(context)
                                    },
                                    onFetchFreeConfigs = {
                                        viewModel.fetchLiveFreeConfigsAndRank(context)
                                    },
                                    onFetchAndAutoConnect = {
                                        viewModel.fetchFreeConfigsAndAutoConnect(context)
                                    },
                                    onToggleDailyAutoUpdate = { enabled ->
                                        viewModel.setDailyAutoUpdateEnabled(enabled)
                                    },
                                    onCycleFreeSyncCadence = {
                                        viewModel.cycleFreeSyncCadence()
                                    },
                                    onGenerateOptimalWarp = {
                                        viewModel.generateRealCloudflareWarp(context)
                                    },
                                    onGenerateWarpInWarp = {
                                        viewModel.generateRealWarpInWarp(context)
                                    },
                                    onConnectTorBridge = {
                                        viewModel.connectOrCreateTorBridge(context)
                                    },
                                    onConnectPsiphonBridge = {
                                        viewModel.connectOrCreatePsiphonBridge(context)
                                    },
                                    onSelectTacticalPreset = { preset ->
                                        viewModel.applyTacticalPreset(context, preset)
                                    },
                                    onUpdateRoutingSettings = { newSettings ->
                                        viewModel.updateRoutingSettings(newSettings)
                                    },
                                    onToggleAutoFailover = { enabled ->
                                        viewModel.setAutoFailoverEnabled(enabled)
                                    },
                                    onStabilizeConnection = {
                                        viewModel.stabilizeConnection(context)
                                    },
                                    onProbeGlobalServices = {
                                        viewModel.probeGlobalServices(context)
                                    },
                                    onScanCleanIps = {
                                        viewModel.scanCleanCloudflareIps()
                                    },
                                    onApplyCleanIp = { cleanIp ->
                                        viewModel.applyCleanIpToSelectedServer(context, cleanIp)
                                    },
                                    onApplyCleanIpToAll = { cleanIp ->
                                        viewModel.applyCleanIpToAllCloudflareServers(context, cleanIp)
                                    },
                                    onConnectRequested = {
                                        viewModel.startVpn(context)
                                    },
                                    onDisconnectRequested = {
                                        viewModel.stopVpn(context)
                                    },
                                    onPasteAndConnect = { raw ->
                                        viewModel.importAndConnectNow(context, raw)
                                    },
                                    onSelectServerClicked = {
                                        currentTab = NavTab.CONFIGS
                                    },
                                    onNavigateToStats = {
                                        currentTab = NavTab.STATS
                                    },
                                    onNavigateToProtocols = {
                                        currentTab = NavTab.PROTOCOLS
                                    },
                                    onOpenUpdater = {
                                        isUpdateDialogOpen = true
                                    },
                                    onOpenQrScanner = {
                                        isQrScannerOpen = true
                                    },
                                    onOpenLogs = {
                                        isLogsDialogOpen = true
                                    },
                                    onOpenThemePicker = {
                                        isThemePickerOpen = true
                                    },
                                    onNavigateToSettings = {
                                        currentTab = NavTab.SETTINGS
                                    },
                                    onOpenAbout = {
                                        isAboutDialogOpen = true
                                    },
                                    onToggleLanguage = {
                                        viewModel.toggleAppLanguage()
                                    }
                                )
                                NavTab.STATS -> StatsScreen(
                                    sessionState = sessionState,
                                    selectedServer = selectedServer,
                                    allServers = allServers,
                                    routingSettings = routingSettings,
                                    qualityResult = qualityTestResult,
                                    activeColorTheme = appColorTheme,
                                    isTestingSelectedPing = isTestingSelectedPing,
                                    pingHistory = pingHistory,
                                    speedHistory = speedHistory,
                                    exitIpInfo = exitIpInfo,
                                    isCheckingExitIp = isCheckingExitIp,
                                    hideServerAddresses = hideServerAddresses,
                                    autoFailoverEnabled = autoFailoverEnabled,
                                    onToggleAutoFailover = { viewModel.setAutoFailoverEnabled(it) },
                                    onExportHealthyConfigs = { viewModel.exportHealthyConfigsAsText() },
                                    onSelectColorTheme = { viewModel.setAppColorTheme(it) },
                                    onRunQualityTest = { viewModel.runConnectionQualityTest(context) },
                                    onTestSelectedPing = { viewModel.testSelectedServerRealPing(context) },
                                    onCheckExitIp = { viewModel.checkExitIp() },
                                    onSwitchNextFastest = { viewModel.switchToNextFastestServer(context) },
                                    onOpenThemePicker = { isThemePickerOpen = true }
                                )
                                NavTab.CONFIGS -> ConfigsScreen(
                                    servers = allServers,
                                    subscriptions = allSubscriptions,
                                    selectedServerId = selectedServer?.id,
                                    vpnStatus = sessionState.status,
                                    isTestingAll = isTestingAll,
                                    testingServerIds = testingServerIds,
                                    routingSettings = routingSettings,
                                    sortMode = serverSortMode,
                                    customServerOrder = customServerOrder,
                                    favoriteServerIds = favoriteServerIds,
                                    isUpdatingSubscriptions = isUpdatingSubscriptions,
                                    isFetchingFreeConfigs = isFetchingFreeConfigs,
                                    hideServerAddresses = hideServerAddresses,
                                    freeConfigSources = freeConfigSources,
                                    freeAutomationPrefs = freeAutomationPrefs,
                                    lastDailyFreeSyncMs = lastDailyFreeSyncMs,
                                    onSelectServer = { viewModel.selectServer(it) },
                                    onConnectServer = { server ->
                                        viewModel.connectServer(context, server)
                                    },
                                    onConnectFastest = {
                                        viewModel.connectFastestServer(context)
                                    },
                                    onDisconnect = {
                                        viewModel.stopVpn(context)
                                    },
                                    onDeleteServer = { viewModel.deleteServer(it) },
                                    onDuplicateServer = { viewModel.duplicateServer(it) },
                                    onTestLatency = { viewModel.testLatency(it) },
                                    onTestTcpPing = { viewModel.testTcpPing(it) },
                                    onTestAll = { list -> viewModel.testAllServers(list) },
                                    onTestAllAndSort = { list -> viewModel.testAllAndSortByLowestPing(list) },
                                    onTestAllTcpPings = { list -> viewModel.testAllTcpPingsAndSort(list) },
                                    onUpdateAllSubscriptions = { viewModel.updateAllSubscriptionsNow(context) },
                                    onUpdateSingleSubscription = { subId -> viewModel.updateSingleSubscriptionNow(context, subId) },
                                    onFetchFreeConfigs = { viewModel.fetchLiveFreeConfigsAndRank(context) },
                                    onFetchAndAutoConnect = { viewModel.fetchFreeConfigsAndAutoConnect(context) },
                                    onSortFastestNow = { viewModel.sortFastestServersNow(context) },
                                    onGenerateWarpConfig = { viewModel.generateRealCloudflareWarp(context) },
                                    onToggleHideAddresses = { viewModel.setHideServerAddresses(it) },
                                    onToggleTwoColumnServers = { viewModel.setTwoColumnServers(it) },
                                    onAddFreeConfigSource = { name, url -> viewModel.addFreeConfigSource(name, url) },
                                    onToggleFreeConfigSource = { viewModel.toggleFreeConfigSource(it) },
                                    onRemoveFreeConfigSource = { viewModel.removeFreeConfigSource(it) },
                                    onResetFreeConfigSources = { viewModel.resetFreeConfigSources() },
                                    onChangeSortMode = { mode -> viewModel.setServerSortMode(mode) },
                                    onReorderServers = { ids, from, to -> viewModel.reorderServer(ids, from, to) },
                                    onToggleFavorite = { serverId -> viewModel.toggleFavoriteServer(serverId) },
                                    onClearLatencies = { viewModel.clearAllLatencies() },
                                    onRemoveDuplicates = { cb -> viewModel.removeDuplicateServers(cb) },
                                    onRemoveFailed = { cb -> viewModel.removeFailedServers(cb) },
                                    onSaveServer = { viewModel.saveServer(it) },
                                    onImportFromClipboard = { text, subId -> viewModel.importFromClipboard(text, subId) },
                                    onImportConfigFile = { content ->
                                        viewModel.importConfigFileContent(content)
                                    },
                                    onOpenScanner = { isQrScannerOpen = true }
                                )
                                NavTab.FREE_CONFIGS -> PompFreeConfigScreen(
                                    viewModel = freeConfigViewModel,
                                    routingSettings = routingSettings,
                                    onUpdateRoutingSettings = { viewModel.updateRoutingSettings(it) }
                                )
                                NavTab.MAHSA_ENGINE -> PompMahsaEngineScreen(
                                    viewModel = freeConfigViewModel,
                                    routingSettings = routingSettings,
                                    onUpdateRoutingSettings = { viewModel.updateRoutingSettings(it) }
                                )
                                NavTab.PROTOCOLS -> ToolsAndProtocolsScreen(
                                    routingSettings = routingSettings,
                                    isFetchingFreeConfigs = isFetchingFreeConfigs,
                                    onSaveSettings = { viewModel.updateRoutingSettings(it) },
                                    onAddServer = { viewModel.saveServer(it) },
                                    onGenerateWarpConfig = { viewModel.generateRealCloudflareWarp(context) },
                                    onGenerateWarpInWarpConfig = { viewModel.generateRealWarpInWarp(context) },
                                    onConnectTorBridge = { host, port -> viewModel.connectOrCreateTorBridge(context, host, port) },
                                    onConnectPsiphonBridge = { host, port -> viewModel.connectOrCreatePsiphonBridge(context, host, port) },
                                    onOpenUpdater = { isUpdateDialogOpen = true }
                                )
                                NavTab.SUBSCRIPTIONS -> SubscriptionScreen(
                                    subscriptions = allSubscriptions,
                                    usageMap = subscriptionUsageMap,
                                    onAddSubscription = { name, url, autoUpd, cb ->
                                        viewModel.addSubscription(name, url, autoUpd, cb)
                                    },
                                    onUpdateSubscription = { sub, cb -> viewModel.updateSubscription(sub, cb) },
                                    onEditSubscription = { sub -> viewModel.updateSubscriptionMeta(sub) },
                                    onDeleteSubscription = { sub, del -> viewModel.deleteSubscription(sub, del) },
                                    onOpenQrScanner = { isQrScannerOpen = true },
                                    onImportFromClipboardOrKeyboard = { text -> viewModel.importFromClipboard(text, null) },
                                    onFetchFreeConfigs = { viewModel.fetchLiveFreeConfigsAndRank(context) },
                                    onUpdateAllSubscriptions = { viewModel.updateAllSubscriptionsNow(context) }
                                )
                                NavTab.OWNER_STATS -> OwnerStatsScreen(
                                    subscriptions = allSubscriptions,
                                    usageMap = subscriptionUsageMap,
                                    allServers = allServers,
                                    sessionState = sessionState,
                                    exitIpInfo = exitIpInfo,
                                    ownerTelemetry = ownerTelemetry,
                                    onRefreshTelemetry = { viewModel.refreshOwnerTelemetry() },
                                    onSaveUserTelegramId = { viewModel.saveUserTelegramId(it) },
                                    onBack = { currentTab = NavTab.DASHBOARD }
                                )
                                NavTab.AI -> AiScreen(
                                    messages = aiMessages,
                                    isThinking = isAiThinking,
                                    onSendMessage = { viewModel.askAi(it) }
                                )
                                NavTab.SETTINGS -> SettingsScreen(
                                    routingSettings = routingSettings,
                                    onSaveSettings = { viewModel.updateRoutingSettings(it) },
                                    startOnBoot = startOnBoot,
                                    onToggleStartOnBoot = { viewModel.setStartOnBoot(it) },
                                    subAutoUpdateHours = subAutoUpdateHours,
                                    onChangeSubAutoUpdateHours = { viewModel.setSubAutoUpdateHours(it) },
                                    activeColorTheme = appColorTheme,
                                    onSelectColorTheme = { viewModel.setAppColorTheme(it) },
                                    activeLanguage = appLanguage,
                                    onSelectLanguage = { viewModel.setAppLanguage(it) },
                                    isAppLockEnabled = isAppLockEnabled,
                                    isBiometricEnabled = isBiometricEnabled,
                                    hideServerAddresses = hideServerAddresses,
                                    freeConfigSources = freeConfigSources,
                                    freeAutomationPrefs = freeAutomationPrefs,
                                    localLanIps = localLanIps,
                                    dailyAutoUpdateEnabled = dailyAutoUpdateEnabled,
                                    freeSyncIntervalSeconds = freeSyncIntervalSeconds,
                                    onToggleDailyAutoUpdate = { viewModel.setDailyAutoUpdateEnabled(it) },
                                    onChangeFreeSyncIntervalSeconds = { viewModel.setFreeSyncIntervalSeconds(it) },
                                    onUpdateFreeAutomationPrefs = { viewModel.updateFreeAutomationPrefs(it) },
                                    onSetDarkModeEnabled = { viewModel.setDarkModeEnabled(it) },
                                    onSetConnectButtonScale = { viewModel.setConnectButtonScale(it) },
                                    onSetTwoColumnServers = { viewModel.setTwoColumnServers(it) },
                                    onRefreshLocalLanIps = { viewModel.refreshLocalLanIps() },
                                    onAddFreeConfigSource = { name, url -> viewModel.addFreeConfigSource(name, url) },
                                    onToggleFreeConfigSource = { viewModel.toggleFreeConfigSource(it) },
                                    onRemoveFreeConfigSource = { viewModel.removeFreeConfigSource(it) },
                                    onResetFreeConfigSources = { viewModel.resetFreeConfigSources() },
                                    onEnableAppPin = { pin -> viewModel.enableAppPin(pin) },
                                    onDisableAppLock = { viewModel.disableAppLock() },
                                    onToggleBiometricUnlock = { viewModel.setBiometricUnlock(it) },
                                    onToggleHideAddresses = { viewModel.setHideServerAddresses(it) },
                                    onLockAppNow = { viewModel.lockAppNow() },
                                    onOpenLogs = { isLogsDialogOpen = true }
                                )
                                NavTab.VIP_PURCHASE -> VipPurchaseScreen(
                                    onBack = { currentTab = NavTab.DASHBOARD }
                                )
                            }
                        }
                    }
                }

            // Camera QR Scanner Modal
            if (isQrScannerOpen) {
                QrScannerScreen(
                    onServerScanned = { server ->
                        isQrScannerOpen = false
                        viewModel.setPendingScannedServer(server)
                    },
                    onClose = { isQrScannerOpen = false }
                )
            }

            // Confirmation Dialog for Scanned Server
            if (pendingScannedServer != null) {
                val sc = pendingScannedServer!!
                AlertDialog(
                    onDismissRequest = { viewModel.setPendingScannedServer(null) },
                    containerColor = palette.bgCard,
                    title = { Text("تایید افزودن کانفیگ اسکن‌شده", color = palette.textPrimary) },
                    text = {
                        Column {
                            Text("نام سرور: ${sc.name}", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("پروتکل: ${sc.protocol}", color = palette.primaryAccent)
                            Text("آدرس: ${sc.server}:${sc.port}", color = palette.textSecondary)
                            Text("حمل‌ونقل: ${sc.transport} (TLS: ${sc.tlsSettings})", color = palette.textSecondary)
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = { viewModel.confirmPendingScannedServer() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = palette.onPrimaryAccent
                            )
                        ) {
                            Text("افزودن به لیست")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.setPendingScannedServer(null) }) {
                            Text("انصراف", color = palette.textSecondary)
                        }
                    }
                )
            }

            // About Dialog
            if (isAboutDialogOpen) {
                AboutDialog(onDismiss = { isAboutDialogOpen = false })
            }

            // Core Logs Dialog
            if (isLogsDialogOpen) {
                CoreLogsDialog(onDismiss = { isLogsDialogOpen = false })
            }

            // Update Dialog
            if (isUpdateDialogOpen) {
                UpdateDialog(
                    releaseCheckState = releaseCheckState,
                    binaryDownloadState = binaryDownloadState,
                    onCheckLatestRelease = { force -> viewModel.checkLatestV2rayNgRelease(force) },
                    onDownloadVerifiedBinary = { asset -> viewModel.downloadVerifiedV2rayNgBinary(context, asset) },
                    onDismiss = {
                        viewModel.resetBinaryDownloadState()
                        isUpdateDialogOpen = false
                    },
                    onOpenPlayStoreGuide = {
                        isUpdateDialogOpen = false
                        isPlayStoreGuideOpen = true
                    }
                )
            }

            // Google Play Store & Publication Guide Dialog
            if (isPlayStoreGuideOpen) {
                PlayStoreGuideDialog(onDismiss = { isPlayStoreGuideOpen = false })
            }

            // Frosted Quick Theme (112 Themes) & Language Picker Dialog
            if (isThemePickerOpen) {
                Dialog(
                    onDismissRequest = { isThemePickerOpen = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth(0.95f)
                            .widthIn(max = 560.dp),
                        shape = RoundedCornerShape(24.dp),
                        frostAlpha = 0.97f
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = appStrings.appearanceSectionTitle,
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    val selected = lang == appLanguage
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) palette.primaryAccent else palette.bgCardElevated.copy(alpha = 0.65f))
                                            .border(
                                                1.dp,
                                                if (selected) palette.primaryAccent else palette.borderSubtle,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { viewModel.setAppLanguage(lang) }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = lang.nativeName,
                                            color = if (selected) palette.onPrimaryAccent else palette.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            ThemeSelectorComponent(
                                currentTheme = appColorTheme,
                                onSelectTheme = { viewModel.setAppColorTheme(it) },
                                compact = false
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = { isThemePickerOpen = false },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(
                                    text = if (appLanguage == AppLanguage.EN) "Close" else "بستن",
                                    color = palette.primaryAccent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            // Secure App Entry Overlay (gates full UI until PIN or biometric unlocks)
            if (isAppLocked) {
                AppLockOverlay(
                    biometricEnabled = isBiometricEnabled,
                    onUnlocked = { viewModel.unlockApp() }
                )
            }
            }
        }
    }
}

/**
 * Kept for test suite backward compatibility (e.g. GreetingScreenshotTest)
 */
@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(text = "Hello $name!", modifier = modifier)
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MyApplicationTheme { Greeting("Android") }
}
