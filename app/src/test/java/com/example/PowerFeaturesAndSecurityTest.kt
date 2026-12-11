package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppSecurityManager
import com.example.core.CommunityConfigsAndWarp
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.PinVerifyResult
import com.example.core.ServerSortMode
import com.example.core.ServerSortUtil
import com.example.data.model.ServerConfig
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.core.VpnRoutingSettings
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.data.model.Subscription
import com.example.ui.TacticalPreset
import com.example.ui.components.AnimatedPompNavBar
import com.example.ui.components.AppLockOverlay
import com.example.ui.screens.ConfigsScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.PompNetTheme
import com.example.vpn.ConnectionQualityResult
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowVpnService

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class PowerFeaturesAndSecurityTest {

    @get:Rule val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        ShadowVpnService.setPrepareResult(null)
        AppSecurityManager.disableLock(context)
        AppSecurityManager.setHideServerAddressEnabled(context, false)
    }

    private fun sampleServer(
        id: Long,
        name: String,
        protocol: String = "VLESS",
        latency: Long = -1L
    ) = ServerConfig(
        id = id,
        name = name,
        protocol = protocol,
        server = "cdn$id.example.com",
        port = 443,
        passwordOrUuid = "11111111-2222-3333-4444-555555555555",
        transport = "tcp",
        tlsSettings = "reality",
        sni = "www.cloudflare.com",
        publicKey = "samplePubKey",
        shortId = "1234",
        lastLatency = latency
    )

    @Test
    fun `ServerSortUtil LATENCY_ASC puts lowest positive ping first, untested next, timeout last`() {
        val servers = listOf(
            sampleServer(1L, "Timeout", latency = 0L),
            sampleServer(2L, "High Ping", latency = 450L),
            sampleServer(3L, "Untested", latency = -1L),
            sampleServer(4L, "Ultra Fast", latency = 35L),
            sampleServer(5L, "Medium", latency = 120L)
        )

        val sorted = ServerSortUtil.sortServers(servers, ServerSortMode.LATENCY_ASC)
        assertEquals(listOf(4L, 5L, 2L, 3L, 1L), sorted.map { it.id })
    }

    @Test
    fun `ServerSortUtil MANUAL_DRAG preserves drag order and appends new servers by lowest ping`() {
        val servers = listOf(
            sampleServer(10L, "Alpha", latency = 200L),
            sampleServer(20L, "Beta", latency = 90L),
            sampleServer(30L, "Gamma", latency = 300L),
            sampleServer(40L, "Delta NewlyAdded", latency = 45L)
        )

        val reorderedIds = ServerSortUtil.moveItemInOrder(listOf(10L, 20L, 30L), fromIndex = 2, toIndex = 0)
        assertEquals(listOf(30L, 10L, 20L), reorderedIds)

        val sorted = ServerSortUtil.sortServers(servers, ServerSortMode.MANUAL_DRAG, reorderedIds)
        assertEquals(listOf(30L, 10L, 20L, 40L), sorted.map { it.id })
    }

    @Test
    fun `AppSecurityManager salted SHA-256 PIN verification enforces length, lockout after 5 fails, and disable`() {
        assertFalse(AppSecurityManager.setPin(context, "123")) // too short
        assertFalse(AppSecurityManager.setPin(context, "12ab")) // non-digits
        assertTrue(AppSecurityManager.setPin(context, "258963"))
        assertTrue(AppSecurityManager.isAppLockEnabled(context))
        assertEquals(6, AppSecurityManager.getPinLength(context))

        val ok = AppSecurityManager.verifyPin(context, "258963", nowMs = 1000L)
        assertTrue(ok is PinVerifyResult.Success)

        // Trigger 5 invalid attempts
        repeat(4) { attempt ->
            val res = AppSecurityManager.verifyPin(context, "000000", nowMs = 2000L + attempt)
            assertTrue(res is PinVerifyResult.Invalid)
        }
        val locked = AppSecurityManager.verifyPin(context, "000000", nowMs = 5000L)
        assertTrue(locked is PinVerifyResult.LockedOut)

        // Even correct PIN is rejected during lockout
        val blockedEvenCorrect = AppSecurityManager.verifyPin(context, "258963", nowMs = 10_000L)
        assertTrue(blockedEvenCorrect is PinVerifyResult.LockedOut)

        // Succeeds after 30s lockout expires
        val unlockedLater = AppSecurityManager.verifyPin(context, "258963", nowMs = 36_000L)
        assertTrue(unlockedLater is PinVerifyResult.Success)

        AppSecurityManager.disableLock(context)
        assertFalse(AppSecurityManager.isAppLockEnabled(context))
        assertEquals("cd••••••om", AppSecurityManager.maskAddress("cdn1.example.com"))
    }

    @Test
    fun `NetworkDiagnosticsUtil builds accurate country flag emojis`() {
        assertEquals("🇩🇪", NetworkDiagnosticsUtil.countryFlagEmoji("DE"))
        assertEquals("🇮🇷", NetworkDiagnosticsUtil.countryFlagEmoji("ir"))
        assertEquals("🌐", NetworkDiagnosticsUtil.countryFlagEmoji("INVALID"))
    }

    @Test
    fun `ConfigsScreen displays lowest-ping ranked cards, drag handles, TCP button, and JSON inspector`() {
        val servers = listOf(
            sampleServer(1L, "Slow Node", latency = 380L),
            sampleServer(2L, "Fastest Node", latency = 42L)
        )
        var tcpClickedId: Long? = null

        composeTestRule.setContent {
            PompNetTheme(colorTheme = AppColorTheme.PINK_BLACK_LUXE) {
                ConfigsScreen(
                    servers = servers,
                    selectedServerId = 2L,
                    vpnStatus = VpnStatus.DISCONNECTED,
                    isTestingAll = false,
                    sortMode = ServerSortMode.LATENCY_ASC,
                    onSelectServer = {},
                    onConnectServer = {},
                    onDeleteServer = {},
                    onDuplicateServer = {},
                    onTestLatency = {},
                    onTestTcpPing = { tcpClickedId = it.id },
                    onTestAll = {},
                    onSaveServer = {},
                    onImportFromClipboard = { _, _ -> 0 },
                    onOpenScanner = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("drag_handle_2", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("server_tcp_ping_button_2").performClick()
        assertEquals(2L, tcpClickedId)

        composeTestRule.onNodeWithTag("server_json_button_2").performClick()
        composeTestRule.onNodeWithTag("xray_json_inspector_dialog").assertIsDisplayed()
    }

    @Test
    fun `ConfigsScreen 3-dots command menu triggers free fetch, instant real ping, and fastest sort immediately`() {
        val servers = listOf(
            sampleServer(1L, "Slow Node", latency = 380L),
            sampleServer(2L, "Fastest Node", latency = 42L)
        )
        var freeFetchClicked = false
        var instantRealPingClicked = false
        var sortFastestClicked = false
        var lastSortMode = ServerSortMode.NEWEST

        composeTestRule.setContent {
            PompNetTheme(colorTheme = AppColorTheme.POMP_DEFAULT) {
                ConfigsScreen(
                    servers = servers,
                    selectedServerId = 2L,
                    vpnStatus = VpnStatus.DISCONNECTED,
                    isTestingAll = false,
                    sortMode = lastSortMode,
                    onSelectServer = {},
                    onConnectServer = {},
                    onDeleteServer = {},
                    onDuplicateServer = {},
                    onTestLatency = {},
                    onTestAll = {},
                    onTestAllAndSort = { instantRealPingClicked = true },
                    onFetchFreeConfigs = { freeFetchClicked = true },
                    onSortFastestNow = { sortFastestClicked = true },
                    onChangeSortMode = { lastSortMode = it },
                    onSaveServer = {},
                    onImportFromClipboard = { _, _ -> 0 },
                    onOpenScanner = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("auto_fastest_server_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("sort_menu_button").assertDoesNotExist()

        composeTestRule.onNodeWithTag("server_tools_menu_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("auto_fastest_server_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sort_menu_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("configs_fetch_free_button").assertIsDisplayed().performClick()
        assertTrue(freeFetchClicked)

        composeTestRule.onNodeWithTag("server_tools_menu_button").performClick()
        composeTestRule.onNodeWithTag("configs_instant_real_ping_button").assertIsDisplayed().performClick()
        assertTrue(instantRealPingClicked)

        composeTestRule.onNodeWithTag("server_tools_menu_button").performClick()
        composeTestRule.onNodeWithTag("configs_sort_fastest_button").assertIsDisplayed().performClick()
        assertTrue(sortFastestClicked)
        assertEquals(ServerSortMode.LATENCY_ASC, lastSortMode)
    }

    @Test
    fun `AppLockOverlay unlocks with configured 4-digit PIN keypad`() {
        assertTrue(AppSecurityManager.setPin(context, "2468"))
        var unlocked = false

        composeTestRule.setContent {
            PompNetTheme(colorTheme = AppColorTheme.POMP_DEFAULT) {
                AppLockOverlay(
                    biometricEnabled = false,
                    onUnlocked = { unlocked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("lock_key_2").performClick()
        composeTestRule.onNodeWithTag("lock_key_4").performClick()
        composeTestRule.onNodeWithTag("lock_key_6").performClick()
        assertFalse(unlocked)
        composeTestRule.onNodeWithTag("lock_key_8").performClick()
        composeTestRule.waitForIdle()
        assertTrue(unlocked)
    }

    @Test
    fun `CommunityConfigsAndWarp RFC 7748 X25519 scalar multiplication matches official test vector`() {
        // RFC 7748 Section 5.2 test vector:
        // scalar = a546e36bf0527c9d3b16154b82465edd62144c0ac1fc5a18506a2244ba449ac4
        // u-coord = e6db6867583030db3594c1a424b15f7c726624ec26b3353b10a903a6d0ab1c4c
        // expected = c3da55379de9c6908e94ea4df28d084f32eccf03491c71f754b4075577a28552
        fun hexToBytes(hex: String): ByteArray =
            hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()

        val scalar = hexToBytes("a546e36bf0527c9d3b16154b82465edd62144c0ac1fc5a18506a2244ba449ac4")
        val uCoord = hexToBytes("e6db6867583030db3594c1a424b15f7c726624ec26b3353b10a903a6d0ab1c4c")
        val expected = hexToBytes("c3da55379de9c6908e94ea4df28d084f32eccf03491c71f754b4075577a28552")

        val actual = CommunityConfigsAndWarp.x25519ScalarMult(scalar, uCoord)
        assertArrayEquals(expected, actual)

        val priv = CommunityConfigsAndWarp.generateX25519PrivateKey()
        assertEquals(32, priv.size)
        val pub = CommunityConfigsAndWarp.computeX25519PublicKey(priv)
        assertEquals(32, pub.size)
    }

    @Test
    fun `SplashScreen renders PM badge, creator bio card, glowing fast progress bar, and enter button`() {
        var finished = false
        composeTestRule.setContent {
            PompNetTheme(colorTheme = AppColorTheme.POMP_DEFAULT) {
                SplashScreen(onSplashFinished = { finished = true })
            }
        }

        composeTestRule.onNodeWithTag("pomp_splash_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("POMP NET MOHAMMAD & MoeinVenom").assertIsDisplayed()
        composeTestRule.onNodeWithText("PM").assertIsDisplayed()
        runCatching { composeTestRule.onNodeWithText("معرفی خالق برنامه : آقا محمد").performScrollTo() }
        composeTestRule.onNodeWithText("معرفی خالق برنامه : آقا محمد").assertIsDisplayed()
        runCatching { composeTestRule.onNodeWithTag("splash_progress_percent").performScrollTo() }
        composeTestRule.onNodeWithTag("splash_progress_percent").assertIsDisplayed()
        runCatching { composeTestRule.onNodeWithTag("splash_enter_now_button").performScrollTo() }
        composeTestRule.onNodeWithTag("splash_enter_now_button").assertIsDisplayed().performClick()
        assertTrue(finished)
    }

    @Test
    fun `MainScreen command center renders Hero orb, server HUD pill, and fastest connect action`() {
        var fastestClicked = false
        var selectorClicked = false
        val servers = listOf(
            sampleServer(1L, "Slow Node", latency = 310L),
            sampleServer(2L, "Prime Reality", latency = 42L)
        )

        composeTestRule.setContent {
            PompNetTheme(colorTheme = AppColorTheme.PINK_BLACK_LUXE) {
                MainScreen(
                    sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                    selectedServer = servers[1],
                    allServers = servers,
                    onConnectFastest = { fastestClicked = true },
                    onConnectRequested = {},
                    onDisconnectRequested = {},
                    onSelectServerClicked = { selectorClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("top_moeinvenom_signature_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("top_animated_signature_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("کدنویسی شده توسط تیم پمپ‌نت").assertIsDisplayed()
        composeTestRule.onNodeWithText("برنامه‌نویسی شده توسط آقا محمد • واقعی و بدون لگ").assertIsDisplayed()
        composeTestRule.onNodeWithTag("connect_disconnect_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("main_auto_connect_fastest_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(fastestClicked)

        composeTestRule.onNodeWithTag("server_selector_card").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(selectorClicked)
    }

    @Test
    fun `MainScreen exposes 1-tap free config auto-connect, daily update toggle, and Stats tab jump`() {
        var autoFreeClicked = false
        var goToStatsClicked = false
        var dailyToggledValue = true
        val servers = listOf(sampleServer(1L, "Fast Reality", latency = 45L))

        composeTestRule.setContent {
            PompNetTheme {
                MainScreen(
                    sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                    selectedServer = servers[0],
                    allServers = servers,
                    dailyAutoUpdateEnabled = dailyToggledValue,
                    onFetchAndAutoConnect = { autoFreeClicked = true },
                    onToggleDailyAutoUpdate = { dailyToggledValue = it },
                    onNavigateToStats = { goToStatsClicked = true },
                    onConnectRequested = {},
                    onDisconnectRequested = {},
                    onSelectServerClicked = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("daily_auto_update_pill", useUnmergedTree = true).performScrollTo().assertIsDisplayed().performClick()
        assertFalse(dailyToggledValue)

        composeTestRule.onNodeWithTag("auto_fetch_connect_free_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(autoFreeClicked)

        composeTestRule.onNodeWithTag("go_to_stats_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(goToStatsClicked)
    }

    @Test
    fun `AnimatedPompNavBar includes dedicated Stats tab immediately after Connect and switches cleanly`() {
        var selectedTab = NavTab.DASHBOARD

        composeTestRule.setContent {
            PompNetTheme {
                AnimatedPompNavBar(
                    currentTab = selectedTab,
                    onTabSelected = { selectedTab = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_stats").assertIsDisplayed().performClick()
        assertEquals(NavTab.STATS, selectedTab)
        composeTestRule.onNodeWithTag("nav_tab_vip").assertIsDisplayed().performClick()
        assertEquals(NavTab.VIP_PURCHASE, selectedTab)
    }

    @Test
    fun `StatsScreen renders telemetry, auto-failover watchdog toggle, and healthy export`() {
        var failoverEnabled = false
        var exportClicked = false
        val server = sampleServer(1L, "Turbo Node", latency = 52L)

        composeTestRule.setContent {
            PompNetTheme(colorTheme = AppColorTheme.POMP_DEFAULT) {
                StatsScreen(
                    sessionState = VpnSessionState(status = VpnStatus.CONNECTED),
                    selectedServer = server,
                    allServers = listOf(server),
                    routingSettings = VpnRoutingSettings(),
                    qualityResult = ConnectionQualityResult(),
                    activeColorTheme = AppColorTheme.POMP_DEFAULT,
                    isTestingSelectedPing = false,
                    pingHistory = listOf(58L, 52L),
                    speedHistory = emptyList(),
                    exitIpInfo = null,
                    isCheckingExitIp = false,
                    hideServerAddresses = false,
                    autoFailoverEnabled = failoverEnabled,
                    onToggleAutoFailover = { failoverEnabled = it },
                    onExportHealthyConfigs = {
                        exportClicked = true
                        "vless://11111111-2222-3333-4444-555555555555@example.com:443#Turbo"
                    },
                    onSelectColorTheme = {},
                    onRunQualityTest = {},
                    onTestSelectedPing = {},
                    onCheckExitIp = {},
                    onSwitchNextFastest = {},
                    onOpenThemePicker = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("stats_screen_root").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stats_failover_switch").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(failoverEnabled)

        composeTestRule.onNodeWithTag("export_healthy_configs_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(exportClicked)

        composeTestRule.onNodeWithTag("visual_ping_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("live_speed_graph_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `curated public community feeds contain verified HTTPS mirrors and Telegram channels`() {
        assertTrue(CommunityConfigsAndWarp.PUBLIC_SUB_FEEDS.size >= 8)
        assertTrue(CommunityConfigsAndWarp.PUBLIC_SUB_FEEDS.all { it.startsWith("https://") })
        assertTrue(CommunityConfigsAndWarp.PUBLIC_TELEGRAM_CHANNELS.size >= 6)
        assertTrue(CommunityConfigsAndWarp.PUBLIC_TELEGRAM_CHANNELS.all { it.startsWith("https://t.me/s/") })
    }

    @Test
    fun `SubscriptionScreen top hamburger menu opens QR scan, keyboard import dialog, and free fetch`() {
        var qrOpened = false
        var freeFetched = false
        var importedText = ""

        composeTestRule.setContent {
            PompNetTheme(colorTheme = AppColorTheme.POMP_DEFAULT) {
                SubscriptionScreen(
                    subscriptions = listOf(Subscription(id = 1L, name = "Sub A", url = "https://sub.example.com/1")),
                    onAddSubscription = { _, _, _, _ -> },
                    onUpdateSubscription = { _, _ -> },
                    onDeleteSubscription = { _, _ -> },
                    onOpenQrScanner = { qrOpened = true },
                    onImportFromClipboardOrKeyboard = { text ->
                        importedText = text
                        1
                    },
                    onFetchFreeConfigs = { freeFetched = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("sub_hamburger_menu_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("sub_menu_qr_scan").assertIsDisplayed().performClick()
        assertTrue(qrOpened)

        composeTestRule.onNodeWithTag("sub_hamburger_menu_button").performClick()
        composeTestRule.onNodeWithTag("sub_menu_fetch_free").assertIsDisplayed().performClick()
        assertTrue(freeFetched)

        composeTestRule.onNodeWithTag("sub_hamburger_menu_button").performClick()
        composeTestRule.onNodeWithTag("sub_menu_keyboard_paste").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("sub_keyboard_import_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sub_keyboard_input")
            .performTextReplacement("vless://11111111-2222-3333-4444-555555555555@1.1.1.1:443#KeyNode")
        composeTestRule.onNodeWithTag("sub_keyboard_submit").performClick()
        assertTrue(importedText.contains("KeyNode"))
    }

    @Test
    fun `MainScreen tactical preset selector and service probe card trigger real callbacks`() {
        var selectedPreset = TacticalPreset.BALANCED
        var probeTriggered = false
        val server = sampleServer(1L, "Turbo Node", latency = 45L)

        composeTestRule.setContent {
            PompNetTheme(colorTheme = AppColorTheme.POMP_DEFAULT) {
                MainScreen(
                    sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                    selectedServer = server,
                    allServers = listOf(server),
                    activeTacticalPreset = selectedPreset,
                    onSelectTacticalPreset = { selectedPreset = it },
                    onProbeGlobalServices = { probeTriggered = true },
                    onConnectRequested = {},
                    onDisconnectRequested = {},
                    onSelectServerClicked = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("tactical_defense_cockpit_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tactical_preset_anti_dpi").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(TacticalPreset.ANTI_DPI, selectedPreset)

        composeTestRule.onNodeWithTag("global_service_probe_card").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(probeTriggered)
    }
}
