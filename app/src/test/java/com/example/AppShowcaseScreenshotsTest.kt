package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ExitIpInfo
import com.example.core.GitHubReleaseTelemetry
import com.example.core.LocalDeviceTelemetry
import com.example.core.OwnerTelemetryState
import com.example.core.RegisteredUserDevice
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.data.model.Subscription
import com.example.data.model.SubscriptionUsageInfo
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStats
import com.example.data.model.VpnStatus
import com.example.ui.components.AnimatedPompNavBar
import com.example.ui.components.CyberAnimatedBackground
import com.example.ui.components.PompLogo
import com.example.ui.components.SpeedSample
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsForLanguage
import com.example.ui.screens.ConfigsScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.OwnerStatsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.screens.ToolsAndProtocolsScreen
import com.example.ui.screens.VipPurchaseScreen
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts
import com.example.ui.theme.PompNetTheme
import com.example.vpn.ConnectionProbeSample
import com.example.vpn.ConnectionQualityResult
import com.example.vpn.ConnectionQualityTier
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class AppShowcaseScreenshotsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleServers = listOf(
        ServerConfig(
            id = 10L,
            name = "🇩🇪 سرور اختصاصی تانل ۱ MoeinVenom",
            protocol = "VLESS",
            server = "tunnel1.moeinvenom.private",
            port = 443,
            transport = "tcp",
            tlsSettings = "reality",
            flow = "xtls-rprx-vision",
            subscriptionId = 4L,
            lastLatency = 88L,
            isSelected = true
        ),
        ServerConfig(
            id = 11L,
            name = "🇩🇪 آلمان • پمپ نت محمد اختصاصی VIP",
            protocol = "VLESS",
            server = "mohammad.pompnet.private",
            port = 443,
            transport = "tcp",
            tlsSettings = "reality",
            flow = "xtls-rprx-vision",
            subscriptionId = 5L,
            lastLatency = 91L
        ),
        ServerConfig(
            id = 1L,
            name = "🇩🇪 آلمان • VLESS Reality VIP",
            protocol = "VLESS",
            server = "de-fra.pompnet.private",
            port = 443,
            transport = "tcp",
            tlsSettings = "reality",
            flow = "xtls-rprx-vision",
            subscriptionId = 1L,
            lastLatency = 94L
        ),
        ServerConfig(
            id = 2L,
            name = "🇫🇷 فرانسه • پاریس Reality",
            protocol = "VLESS",
            server = "fr-par.pompnet.private",
            port = 443,
            transport = "grpc",
            tlsSettings = "reality",
            subscriptionId = 1L,
            lastLatency = 112L
        ),
        ServerConfig(
            id = 3L,
            name = "🇳🇱 هلند • آمستردام پرسرعت",
            protocol = "TROJAN",
            server = "nl-ams.pompnet.private",
            port = 443,
            transport = "ws",
            tlsSettings = "tls",
            subscriptionId = 2L,
            lastLatency = 128L
        ),
        ServerConfig(
            id = 4L,
            name = "🇫🇮 فنلاند • هلسینکی گیمینگ",
            protocol = "VLESS",
            server = "fi-hel.pompnet.private",
            port = 8443,
            transport = "tcp",
            tlsSettings = "reality",
            subscriptionId = 1L,
            lastLatency = 136L
        ),
        ServerConfig(
            id = 5L,
            name = "🇺🇸 آمریکا • کلودفلر فرگمنت",
            protocol = "VMESS",
            server = "us-edge.pompnet.private",
            port = 443,
            transport = "ws",
            tlsSettings = "tls",
            subscriptionId = 3L,
            lastLatency = 165L
        ),
        ServerConfig(
            id = 6L,
            name = "☁️ Cloudflare WARP • بهینه‌شده",
            protocol = "WIREGUARD",
            server = "engage.cloudflareclient.com",
            port = 2408,
            transport = "udp",
            tlsSettings = "none",
            subscriptionId = 2L,
            lastLatency = 119L
        )
    )

    private val sampleSubscriptions = listOf(
        Subscription(
            id = 4L,
            name = "سرور اختصاصی تانل ۱ MoeinVenom",
            url = "https://www.speedur.org:2096/sub/djMsMTg3NjM1NiwxNzk3MDExNjYx.6ZG7t_vnO-y8uQgu9Jx9dBwTYFD69W9A8RfNV4pYZwo",
            lastUpdate = 1765350000000L,
            autoUpdate = true,
            serverCount = 18
        ),
        Subscription(
            id = 5L,
            name = "پمپ نت محمد",
            url = "https://mohammadpompnetpanel.paroond.ir:9443/sub/djMsNTAsMTc5NzA3Mjc0MA.Bwx50rM2AbOCagaXVf3-LGnK6bEjyxodMZquS7d4t9g",
            lastUpdate = 1765350000000L,
            autoUpdate = true,
            serverCount = 15
        ),
        Subscription(
            id = 1L,
            name = "اختصاصی اپ ۱ • پکیج اصلی (لینک ۱)",
            url = "https://panel.sorcekade.ir:2096/sub22-ahbvoltnetvpnstan-namehode-sub/djMsMjM4NiwxNzk2ODE3MTA5._naaKC8COn8xmNziLKPDVeomZYGSno2i2uJitMh7Nz8",
            lastUpdate = 1765350000000L,
            autoUpdate = true,
            serverCount = 42
        ),
        Subscription(
            id = 2L,
            name = "اختصاصی اپ ۲ • کلودفلر خام (لینک ۲)",
            url = "https://mohammadamir.mohammadimohammad9990-7d50.workers.dev/5c79006e9c1e/sub/raw?app=xray",
            lastUpdate = 1765350000000L,
            autoUpdate = true,
            serverCount = 34
        ),
        Subscription(
            id = 3L,
            name = "اختصاصی اپ ۳ • فرگمنت ضد فیلتر (لینک ۳)",
            url = "https://mohammadamir.mohammadimohammad9990-7d50.workers.dev/5c79006e9c1e/sub/fragment?app=xray",
            lastUpdate = 1765350000000L,
            autoUpdate = true,
            serverCount = 28
        )
    )

    private val sampleUsageMap = mapOf(
        4L to SubscriptionUsageInfo(
            uploadBytes = 2_400_000_000L,
            downloadBytes = 24_600_000_000L,
            totalBytes = 200_000_000_000L,
            expireEpochSeconds = 1800000000L
        ),
        5L to SubscriptionUsageInfo(
            uploadBytes = 1_800_000_000L,
            downloadBytes = 18_400_000_000L,
            totalBytes = 150_000_000_000L,
            expireEpochSeconds = 1800000000L
        ),
        1L to SubscriptionUsageInfo(
            uploadBytes = 1_200_000_000L,
            downloadBytes = 14_800_000_000L,
            totalBytes = 100_000_000_000L,
            expireEpochSeconds = 1800000000L
        ),
        2L to SubscriptionUsageInfo(
            uploadBytes = 600_000_000L,
            downloadBytes = 7_400_000_000L,
            totalBytes = 50_000_000_000L,
            expireEpochSeconds = 1800000000L
        ),
        3L to SubscriptionUsageInfo(
            uploadBytes = 400_000_000L,
            downloadBytes = 3_900_000_000L,
            totalBytes = 50_000_000_000L,
            expireEpochSeconds = 1800000000L
        )
    )

    private val connectedSession = VpnSessionState(
        status = VpnStatus.CONNECTED,
        activeServerId = 1L,
        activeServerName = sampleServers[0].name,
        stats = VpnStats(
            uploadBytes = 148_500_000L,
            downloadBytes = 842_300_000L,
            uploadSpeedBps = 2_450_000L,
            downloadSpeedBps = 6_850_000L,
            sessionDurationSeconds = 1124L,
            activeServerName = sampleServers[0].name,
            activeProtocol = "VLESS • Reality",
            activeAddress = "🔒 اختصاصی و محافظت‌شده",
            pingMs = 94L
        ),
        coreType = "Xray-core v26.11.9"
    )

    private val sampleQuality = ConnectionQualityResult(
        samples = listOf(
            ConnectionProbeSample(0, 92L),
            ConnectionProbeSample(1, 96L),
            ConnectionProbeSample(2, 91L),
            ConnectionProbeSample(3, 98L),
            ConnectionProbeSample(4, 94L)
        ),
        avgPingMs = 94L,
        minPingMs = 91L,
        maxPingMs = 98L,
        jitterMs = 3L,
        packetLossPercent = 0,
        tier = ConnectionQualityTier.EXCELLENT,
        sourceLabel = "Xray-core DoH Tunnel",
        testedServerName = "🇩🇪 آلمان • VLESS Reality VIP"
    )

    private val sampleSpeedHistory = listOf(
        SpeedSample(1_400_000L, 420_000L),
        SpeedSample(2_850_000L, 910_000L),
        SpeedSample(4_200_000L, 1_350_000L),
        SpeedSample(5_600_000L, 1_820_000L),
        SpeedSample(4_900_000L, 1_640_000L),
        SpeedSample(6_350_000L, 2_180_000L),
        SpeedSample(6_850_000L, 2_450_000L)
    )

    private val sampleExitIp = ExitIpInfo(
        ip = "185.217.14.82",
        countryName = "Germany",
        countryCode = "DE",
        city = "Frankfurt",
        isp = "Hetzner Online GmbH",
        routedViaTunnel = true,
        checkedAtMs = 1765350000000L
    )

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ShowcaseShell(
        tab: NavTab,
        showTopBar: Boolean = true,
        content: @Composable () -> Unit
    ) {
        val strings = stringsForLanguage(AppLanguage.FA)
        PompNetTheme(colorTheme = AppColorTheme.POMP_DEFAULT) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalAppLanguage provides AppLanguage.FA,
                LocalAppStrings provides strings
            ) {
                val palette = PompColors.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.bgDark)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        palette.bgDark,
                                        palette.deepAccent.copy(alpha = 0.34f),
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
                            if (showTopBar) {
                                TopAppBar(
                                    title = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            PompLogo(size = 30.dp, isGlowing = true)
                                            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                                            Column {
                                                Text(
                                                    text = "MoeinVenom & Pompnet",
                                                    color = palette.textPrimary,
                                                    fontFamily = PompFonts.displayCyber,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    fontWeight = FontWeight.Black
                                                )
                                                Text(
                                                    text = strings.appSubtitle,
                                                    color = palette.primaryGlow,
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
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
                                currentTab = tab,
                                onTabSelected = {}
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            content()
                        }
                    }
                }
            }
        }
    }

    @Test
    fun capture_cockpit() {
        composeTestRule.setContent {
            ShowcaseShell(tab = NavTab.DASHBOARD, showTopBar = false) {
                MainScreen(
                    sessionState = connectedSession,
                    selectedServer = sampleServers[0],
                    allServers = sampleServers,
                    qualityResult = sampleQuality,
                    pingHistory = listOf(96L, 92L, 98L, 94L),
                    speedHistory = sampleSpeedHistory,
                    exitIpInfo = sampleExitIp,
                    hideServerAddresses = true,
                    onConnectRequested = {},
                    onDisconnectRequested = {},
                    onSelectServerClicked = {}
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/showcase_cockpit.png")
    }

    @Test
    fun capture_servers() {
        composeTestRule.setContent {
            ShowcaseShell(tab = NavTab.CONFIGS) {
                ConfigsScreen(
                    servers = sampleServers,
                    subscriptions = sampleSubscriptions,
                    selectedServerId = 1L,
                    vpnStatus = VpnStatus.CONNECTED,
                    isTestingAll = false,
                    hideServerAddresses = true,
                    onSelectServer = {},
                    onConnectServer = {},
                    onDeleteServer = {},
                    onDuplicateServer = {},
                    onTestLatency = {},
                    onTestAll = {},
                    onSaveServer = {},
                    onImportFromClipboard = { _, _ -> 0 },
                    onOpenScanner = {}
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/showcase_servers.png")
    }

    @Test
    fun capture_subscriptions() {
        composeTestRule.setContent {
            ShowcaseShell(tab = NavTab.SUBSCRIPTIONS) {
                SubscriptionScreen(
                    subscriptions = sampleSubscriptions,
                    usageMap = sampleUsageMap,
                    onAddSubscription = { _, _, _, _ -> },
                    onUpdateSubscription = { _, _ -> },
                    onDeleteSubscription = { _, _ -> }
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/showcase_subscriptions.png")
    }

    @Test
    fun capture_stats() {
        composeTestRule.setContent {
            ShowcaseShell(tab = NavTab.STATS) {
                StatsScreen(
                    sessionState = connectedSession,
                    selectedServer = sampleServers[0],
                    allServers = sampleServers,
                    routingSettings = VpnRoutingSettings(),
                    qualityResult = sampleQuality,
                    activeColorTheme = AppColorTheme.POMP_DEFAULT,
                    isTestingSelectedPing = false,
                    pingHistory = listOf(96L, 92L, 98L, 94L),
                    speedHistory = sampleSpeedHistory,
                    exitIpInfo = sampleExitIp,
                    isCheckingExitIp = false,
                    hideServerAddresses = true,
                    autoFailoverEnabled = true,
                    onToggleAutoFailover = {},
                    onExportHealthyConfigs = { "" },
                    onSelectColorTheme = {},
                    onRunQualityTest = {},
                    onTestSelectedPing = {},
                    onCheckExitIp = {},
                    onSwitchNextFastest = {},
                    onOpenThemePicker = {}
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/showcase_stats.png")
    }

    @Test
    fun capture_protocols() {
        composeTestRule.setContent {
            ShowcaseShell(tab = NavTab.PROTOCOLS) {
                ToolsAndProtocolsScreen(
                    routingSettings = VpnRoutingSettings(),
                    isFetchingFreeConfigs = false,
                    onSaveSettings = {},
                    onAddServer = {},
                    onOpenUpdater = {}
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/showcase_protocols.png")
    }

    @Test
    fun capture_settings() {
        composeTestRule.setContent {
            ShowcaseShell(tab = NavTab.SETTINGS) {
                SettingsScreen(
                    routingSettings = VpnRoutingSettings(),
                    onSaveSettings = {},
                    startOnBoot = true,
                    activeColorTheme = AppColorTheme.POMP_DEFAULT,
                    activeLanguage = AppLanguage.FA,
                    isAppLockEnabled = true,
                    isBiometricEnabled = true,
                    hideServerAddresses = true,
                    localLanIps = listOf("192.168.1.104")
                )
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/showcase_settings.png")
    }

    @Test
    fun capture_vip() {
        composeTestRule.setContent {
            ShowcaseShell(tab = NavTab.VIP_PURCHASE) {
                VipPurchaseScreen(onBack = {})
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/showcase_vip.png")
    }

    @Test
    fun capture_owner_stats() {
        val nowMs = System.currentTimeMillis()
        val telemetrySample = OwnerTelemetryState(
            github = GitHubReleaseTelemetry(
                totalReleaseDownloads = 1840L,
                latestTag = "v4.0.0",
                latestTagDownloads = 920L,
                stars = 48,
                forks = 12,
                watchers = 19,
                openIssues = 1,
                releasesCount = 4
            ),
            local = LocalDeviceTelemetry(
                userTelegramId = "@NovaTunneli",
                installationId = "POMP-884A",
                totalUploadBytes = 840_000_000L,
                totalDownloadBytes = 4_920_000_000L,
                totalSessionsCount = 29L,
                totalConnectedSeconds = 18_420L,
                registeredDevices = listOf(
                    RegisteredUserDevice(
                        deviceId = "POMP-884A",
                        deviceModel = "Samsung Galaxy S24 Ultra",
                        androidVersion = "Android 15",
                        telegramHandle = "@moeinvenom",
                        isOnline = true,
                        activeConfigName = "سرور اختصاصی تانل ۱ MoeinVenom",
                        countryIso = "DE",
                        countryNameFa = "آلمان",
                        countryFlag = "🇩🇪",
                        city = "Frankfurt",
                        isp = "Hetzner Online",
                        exitIp = "185.217.14.82",
                        uploadBytes = 840_000_000L,
                        downloadBytes = 4_920_000_000L,
                        totalBytes = 5_760_000_000L,
                        firstInstalledMs = nowMs - 86_400_000L,
                        lastActiveMs = nowMs,
                        sessionDurationSecs = 18_420L
                    ),
                    RegisteredUserDevice(
                        deviceId = "POMP-912B",
                        deviceModel = "Xiaomi 14 Pro",
                        androidVersion = "Android 14",
                        telegramHandle = "@pompnet",
                        isOnline = true,
                        activeConfigName = "اختصاصی اپ ۱ • پکیج اصلی",
                        countryIso = "NL",
                        countryNameFa = "هلند",
                        countryFlag = "🇳🇱",
                        city = "Amsterdam",
                        isp = "DigitalOcean EU",
                        exitIp = "188.166.92.41",
                        uploadBytes = 320_000_000L,
                        downloadBytes = 2_150_000_000L,
                        totalBytes = 2_470_000_000L,
                        firstInstalledMs = nowMs - 172_800_000L,
                        lastActiveMs = nowMs - 15_000L,
                        sessionDurationSecs = 9_120L
                    )
                )
            )
        )
        composeTestRule.setContent {
            ShowcaseShell(tab = NavTab.OWNER_STATS) {
                OwnerStatsScreen(
                    subscriptions = sampleSubscriptions,
                    usageMap = sampleUsageMap,
                    allServers = sampleServers,
                    sessionState = connectedSession,
                    exitIpInfo = sampleExitIp,
                    ownerTelemetry = telemetrySample,
                    onRefreshTelemetry = {},
                    onSaveUserTelegramId = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("owner_pin_input").performTextInput("787439")
        composeTestRule.onNodeWithTag("owner_unlock_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/showcase_owner_stats.png")
    }
}
