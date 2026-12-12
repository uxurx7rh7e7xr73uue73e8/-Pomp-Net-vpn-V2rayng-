package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.FreeConfigAutomationPrefs
import com.example.core.FreeConfigSourceStore
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStats
import com.example.data.model.VpnStatus
import com.example.ui.screens.ConfigsScreen
import com.example.ui.screens.MainScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PompNetTheme
import com.example.vpn.PeriodicNotificationScheduler
import com.example.vpn.XrayVpnService
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class WarpiV2FeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `version bumped cleanly to 4_0_0 and notification ids do not collide`() {
        assertEquals(4, BuildConfig.VERSION_CODE)
        assertEquals("4.0.0", BuildConfig.VERSION_NAME)
        assertNotEquals(2002, PompApplication.FREE_CONFIGS_NOTIFICATION_ID)
        assertNotEquals(PompApplication.FREE_CONFIGS_NOTIFICATION_ID, PompApplication.VPN_ALERT_NOTIFICATION_ID)
    }

    @Test
    fun `free config source store normalizes urls and persists sources and automation prefs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_warpi_store", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        assertEquals("https://t.me/s/v2rayng" to true, FreeConfigSourceStore.normalizeUserSourceUrl("@v2rayng"))
        assertEquals("https://t.me/s/pompnet" to true, FreeConfigSourceStore.normalizeUserSourceUrl("https://t.me/pompnet"))
        assertEquals("https://example.com/sub.txt" to false, FreeConfigSourceStore.normalizeUserSourceUrl("https://example.com/sub.txt"))
        assertNull(FreeConfigSourceStore.normalizeUserSourceUrl("invalid_source_text"))

        val custom = FreeConfigSourceStore.createCustomSource("کانال تست", "@mychannel_test")
        assertNotNull(custom)
        val merged = listOf(custom!!) + FreeConfigSourceStore.defaultSources()
        FreeConfigSourceStore.saveSources(prefs, merged)
        val loaded = FreeConfigSourceStore.loadSources(prefs)
        assertEquals(merged.size, loaded.size)
        assertTrue(loaded.first().isCustom)
        assertEquals("https://t.me/s/mychannel_test", loaded.first().url)

        FreeConfigSourceStore.saveAutomationPrefs(
            prefs,
            FreeConfigAutomationPrefs(
                healthyOnly = true,
                autoConnectBest = true,
                autoSortByPing = true,
                preferredCountry = "DE",
                preferredProtocol = "VLESS",
                notifyNewServers = true,
                twoColumnServers = true,
                connectButtonScale = 1.99f // should clamp cleanly to 1.24f
            )
        )
        val loadedPrefs = FreeConfigSourceStore.loadAutomationPrefs(prefs)
        assertTrue(loadedPrefs.autoConnectBest)
        assertTrue(loadedPrefs.twoColumnServers)
        assertEquals("DE", loadedPrefs.preferredCountry)
        assertEquals("VLESS", loadedPrefs.preferredProtocol)
        assertEquals(1.24f, loadedPrefs.connectButtonScale, 0.001f)
    }

    @Test
    fun `country inference and notification formatting helpers return accurate data`() {
        assertEquals("DE", NetworkDiagnosticsUtil.inferCountryCode("🇩🇪 Frankfurt VLESS", "de1.example.com"))
        assertEquals("NL", NetworkDiagnosticsUtil.inferCountryCode("Amsterdam Node", "nl-1.host"))
        assertEquals("FI", NetworkDiagnosticsUtil.inferCountryCode("Helsinki Edge", "1.2.3.4"))
        assertEquals("INT", NetworkDiagnosticsUtil.inferCountryCode("Edge Relay", "9.9.9.9"))
        assertEquals("US", NetworkDiagnosticsUtil.inferCountryCode("USA New York Node", "1.2.3.4"))
        assertEquals("🇺🇸 آمریکا", NetworkDiagnosticsUtil.resolveFlagAndCountryFa("Ashburn VIP", "us1.host").let { "${it.first} ${it.second}" })
        assertEquals("🇺🇸 VIP USA", NetworkDiagnosticsUtil.formatServerNameWithFlag("VIP USA", "example.com"))
        assertEquals("🇺🇸 VIP USA", NetworkDiagnosticsUtil.formatServerNameWithFlag("🇺🇸 VIP USA", "example.com"))
        assertNotNull(NetworkDiagnosticsUtil.getLocalLanIpv4Addresses())

        assertEquals(XrayVpnService.NORMAL_PING_POLL_INTERVAL_MS, XrayVpnService.resolvePingPollIntervalMs(batterySaverMode = false))
        assertEquals(XrayVpnService.BATTERY_SAVER_PING_POLL_INTERVAL_MS, XrayVpnService.resolvePingPollIntervalMs(batterySaverMode = true))
        assertEquals(XrayVpnService.NORMAL_STATS_POLL_INTERVAL_MS, XrayVpnService.resolveStatsPollIntervalMs(batterySaverMode = false))
        assertEquals(XrayVpnService.BATTERY_SAVER_STATS_POLL_INTERVAL_MS, XrayVpnService.resolveStatsPollIntervalMs(batterySaverMode = true))

        val (compact, expanded) = XrayVpnService.formatNotificationTrafficStats(
            serverName = "DE-Fast",
            protocol = "VLESS",
            downSpeedBps = 20480L,
            upSpeedBps = 4096L,
            totalDownBytes = 1048576L,
            totalUpBytes = 524288L,
            pingMs = 112L,
            durationSec = 95L
        )
        assertTrue(compact.contains("112ms"))
        assertTrue(compact.contains("01:35"))
        assertTrue(expanded.contains("DE-Fast"))
    }

    @Test
    fun `allow lan binds 0_0_0_0 on both standard and custom json configs`() {
        val srv = ServerConfig(
            id = 5L,
            name = "PC Share Node",
            protocol = "VLESS",
            server = "de.example.org",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555"
        )
        val lanJson = V2rayConfigGenerator.generateJson(
            srv,
            VpnRoutingSettings(allowLanConnection = true, localSocksPort = 10808, localHttpPort = 10809)
        )
        val inbounds = JSONObject(lanJson).getJSONArray("inbounds")
        assertEquals("0.0.0.0", inbounds.getJSONObject(0).getString("listen"))
        assertEquals("0.0.0.0", inbounds.getJSONObject(1).getString("listen"))

        val customSrv = ServerConfig(
            id = 6L,
            name = "Custom LAN",
            protocol = "CUSTOM",
            server = "custom.example.com",
            port = 443,
            wsHeaders = """{"outbounds":[{"protocol":"freedom","tag":"proxy"}]}"""
        )
        val customLanJson = V2rayConfigGenerator.generateJson(
            customSrv,
            VpnRoutingSettings(allowLanConnection = true, localSocksPort = 10808, localHttpPort = 10809)
        )
        val customInbounds = JSONObject(customLanJson).getJSONArray("inbounds")
        assertEquals("0.0.0.0", customInbounds.getJSONObject(0).getString("listen"))
        assertEquals("0.0.0.0", customInbounds.getJSONObject(1).getString("listen"))
    }

    @Test
    fun `periodic notification scheduler stores interval and formats rich custom messages`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        PeriodicNotificationScheduler.setSchedule(context, enabled = true, intervalHours = 6)
        assertTrue(PeriodicNotificationScheduler.isEnabled(context))
        assertEquals(6, PeriodicNotificationScheduler.getIntervalHours(context))

        val (title, shortMsg, expanded) = PeriodicNotificationScheduler.buildCuratedMessage(
            variant = 0,
            totalCount = 12,
            healthyCount = 8,
            bestName = "DE-Fast",
            bestFlag = "🇩🇪",
            bestPingText = "98ms",
            intervalHours = 6,
            isTest = false
        )
        assertTrue(title.contains("MoeinVenom & Pompnet"))
        assertTrue(shortMsg.contains("98ms"))
        assertTrue(expanded.contains("8 سرور سالم"))

        val allVariants = (0 until 8).map { v ->
            PeriodicNotificationScheduler.buildCuratedMessage(
                variant = v,
                totalCount = 12,
                healthyCount = 8,
                bestName = "DE-Fast",
                bestFlag = "🇩🇪",
                bestPingText = "98ms",
                intervalHours = 6,
                isTest = false
            )
        }
        allVariants.forEach { (t, s, e) ->
            assertTrue(t.isNotBlank())
            assertTrue(s.isNotBlank())
            assertTrue(e.isNotBlank())
        }
        assertTrue(allVariants.any { it.third.contains("معین ونوم") || it.first.contains("MoeinVenom") })
        assertTrue(allVariants.any { it.third.contains("آقا محمد") || it.first.contains("آقا محمد") })
    }

    @Test
    fun `pink status badge runs real ping even when vpn is connected`() {
        var realPingInvocations = 0
        var exitIpInvocations = 0
        composeRule.setContent {
            PompNetTheme {
                MainScreen(
                    sessionState = VpnSessionState(
                        status = VpnStatus.CONNECTED,
                        stats = VpnStats(pingMs = 145L, sessionDurationSeconds = 40L)
                    ),
                    selectedServer = ServerConfig(
                        id = 1L,
                        name = "Germany Test",
                        protocol = "VLESS",
                        server = "de.example.com",
                        port = 443,
                        lastLatency = 145L
                    ),
                    isTestingSelectedPing = false,
                    isTestingAll = true, // background 30m sort should NOT hijack the pink badge!
                    onTestSelectedPing = { realPingInvocations++ },
                    onCheckExitIp = { exitIpInvocations++ },
                    onConnectRequested = {},
                    onDisconnectRequested = {},
                    onSelectServerClicked = {}
                )
            }
        }
        composeRule.onNodeWithTag("dynamic_vpn_status_badge").performScrollTo().performClick()
        assertEquals(1, realPingInvocations)
        assertEquals(0, exitIpInvocations)
    }

    @Test
    fun `configs screen shows free configs dashboard and toggles two column grid`() {
        var toggledTwoCol = false
        val servers = listOf(
            ServerConfig(id = 1L, name = "DE-1", protocol = "VLESS", server = "de.host.org", port = 443, lastLatency = 95L),
            ServerConfig(id = 2L, name = "NL-2", protocol = "TROJAN", server = "nl.host.org", port = 443, lastLatency = 120L)
        )
        composeRule.setContent {
            PompNetTheme {
                ConfigsScreen(
                    servers = servers,
                    selectedServerId = 1L,
                    vpnStatus = VpnStatus.DISCONNECTED,
                    isTestingAll = false,
                    freeConfigSources = FreeConfigSourceStore.defaultSources(),
                    freeAutomationPrefs = FreeConfigAutomationPrefs(twoColumnServers = true),
                    onSelectServer = {},
                    onConnectServer = {},
                    onDeleteServer = {},
                    onDuplicateServer = {},
                    onTestLatency = {},
                    onTestAll = {},
                    onSaveServer = {},
                    onImportFromClipboard = { _, _ -> 0 },
                    onOpenScanner = {},
                    onToggleTwoColumnServers = { toggledTwoCol = true }
                )
            }
        }
        composeRule.onNodeWithTag("free_configs_warpi_card").assertIsDisplayed()
        composeRule.onNodeWithTag("compact_server_card_1").assertIsDisplayed()
        composeRule.onNodeWithTag("header_two_column_toggle").performClick()
        assertTrue(toggledTwoCol)
    }

    @Test
    fun `settings screen renders warpi automation permissions and orb size controls`() {
        var chosenScale = 1.0f
        composeRule.setContent {
            PompNetTheme {
                SettingsScreen(
                    routingSettings = VpnRoutingSettings(),
                    onSaveSettings = {},
                    freeConfigSources = FreeConfigSourceStore.defaultSources(),
                    localLanIps = listOf("192.168.1.55"),
                    onSetConnectButtonScale = { chosenScale = it }
                )
            }
        }
        composeRule.onNodeWithTag("orb_scale_1.24").performClick()
        assertEquals(1.24f, chosenScale, 0.001f)
        composeRule.onNodeWithTag("settings_free_configs_warpi_card").assertExists()
        composeRule.onNodeWithTag("settings_permissions_card").assertExists()
    }

    @Test
    fun `source catalog upgrades dead v1 feeds while preserving custom user sources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("test_catalog_upgrade", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val staleDefault = com.example.core.FreeConfigSource(
            id = "def_sub_99",
            name = "Stale 404 Source",
            url = "https://raw.githubusercontent.com/ebrasha/free-v2ray-public-list/refs/heads/main/all_extracted_configs.txt",
            isCustom = false
        )
        val userCustom = com.example.core.FreeConfigSource(
            id = "custom_vip",
            name = "My Custom Feed",
            url = "https://example.org/my-sub.txt",
            isCustom = true
        )
        FreeConfigSourceStore.saveSources(prefs, listOf(userCustom, staleDefault))
        // Simulate v1 install without catalog_version key
        prefs.edit().remove("free_config_catalog_version").commit()

        val migrated = FreeConfigSourceStore.loadSources(prefs)
        assertTrue(migrated.any { it.id == "custom_vip" && it.url == "https://example.org/my-sub.txt" })
        assertTrue(migrated.none { it.url.contains("ebrasha") })
        assertTrue(com.example.core.CommunityConfigsAndWarp.PUBLIC_SUB_FEEDS.none {
            it.contains("ebrasha") || it.contains("hy2.txt") || it.contains("Netherlands.txt")
        })
    }
}
