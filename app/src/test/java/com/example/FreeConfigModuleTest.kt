package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.data.db.AppDatabase
import com.example.data.model.ServerConfig
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.freeconfig.FreeConfigFilter
import com.example.freeconfig.FreeConfigOrigin
import com.example.freeconfig.FreeConfigParserAndValidator
import com.example.freeconfig.FreeConfigSourceStatus
import com.example.freeconfig.FreeConfigStorage
import com.example.freeconfig.NetworkToolsState
import com.example.freeconfig.ProtocolSupportInfo
import com.example.freeconfig.ui.PompFreeConfigScreenContent
import com.example.ui.components.AnimatedPompNavBar
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.PersianStrings
import com.example.ui.theme.PompNetTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33])
class FreeConfigModuleTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        FreeConfigStorage.saveItems(context, emptyList())
    }

    @Test
    fun `security validator enforces HTTPS and rejects cleartext HTTP, bogon IPs, and scripts`() {
        assertTrue(FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl("https://raw.githubusercontent.com/org/repo/main/sub.txt"))
        assertFalse(FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl("http://example.com/sub.txt"))
        assertFalse(FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl("https://127.0.0.1/sub.txt"))
        assertFalse(FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl("https://192.168.1.10/sub.txt"))
        assertFalse(FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl("https://10.0.0.5/sub.txt"))

        val scriptResult = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = "<script>alert('xss')</script>",
            origin = FreeConfigOrigin.IMPORTED_LINK,
            sourceLabel = "test"
        )
        assertTrue(scriptResult.items.isEmpty())
        assertTrue(scriptResult.rejectedInvalidCount >= 1)
    }

    @Test
    fun `parser handles multi-protocol URIs, deduplicates, flags TUIC honestly, and generates valid Xray JSON`() {
        val vlessUri = "vless://11111111-2222-3333-4444-555555555555@de.example.org:443?encryption=none&security=tls&type=ws&path=%2Fws#Germany-Fast"
        val trojanUri = "trojan://secretpass123@nl.example.org:443?security=tls&sni=nl.example.org#Netherlands-Edge"
        val tuicUri = "tuic://11111111-2222-3333-4444-555555555555:pw@us.example.org:443#US-TUIC"
        val dupVless = "vless://11111111-2222-3333-4444-555555555555@de.example.org:443?encryption=none&security=tls&type=ws&path=%2Fws#Germany-Dup"

        val preview = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = listOf(vlessUri, trojanUri, tuicUri, dupVless).joinToString("\n"),
            origin = FreeConfigOrigin.IMPORTED_LINK,
            sourceLabel = "BatchTest"
        )

        // Germany + Netherlands + TUIC (audit-only unsupported) = 3 unique, 1 duplicate skipped
        assertEquals(3, preview.items.size)
        assertEquals(1, preview.skippedDuplicates)

        val germany = preview.items.first { it.protocol == "VLESS" }
        assertTrue(germany.isSupportedByCore)
        assertTrue(germany.isEnabled)

        // Ensure TUIC is honestly disabled and not marked supported
        val tuic = preview.items.first { it.protocol == "TUIC" }
        assertFalse(tuic.isSupportedByCore)
        assertFalse(tuic.isEnabled)
        assertNotNull(tuic.unsupportedReason)

        // Ensure logs redact UUIDs & passwords cleanly
        val redacted = FreeConfigParserAndValidator.redactForLog(preview.items.first { it.protocol == "TROJAN" })
        assertFalse(redacted.contains("secretpass123"))

        // Verify Xray core JSON generation compiles without error
        val generatedJson = V2rayConfigGenerator.generateJson(
            config = germany.serverConfig,
            settings = VpnRoutingSettings(),
            forDelayTest = false,
            hasGeoIp = false,
            hasGeoSite = false
        )
        val parsedJson = JSONObject(generatedJson)
        assertTrue(parsedJson.has("outbounds"))
        assertTrue(parsedJson.getJSONArray("outbounds").length() >= 1)
    }

    @Test
    fun `parser imports full Xray outbounds JSON cleanly`() {
        val rawXrayJson = """
            {
              "outbounds": [
                {
                  "tag": "proxy",
                  "protocol": "vless",
                  "settings": {
                    "vnext": [
                      {
                        "address": "fr.example.org",
                        "port": 443,
                        "users": [{"id": "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", "encryption": "none"}]
                      }
                    ]
                  },
                  "streamSettings": {"network": "tcp", "security": "tls"}
                }
              ]
            }
        """.trimIndent()

        val preview = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = rawXrayJson,
            origin = FreeConfigOrigin.IMPORTED_JSON,
            sourceLabel = "JSONTest"
        )
        assertEquals(1, preview.items.size)
        val item = preview.items.first()
        assertTrue(item.isSupportedByCore)
        assertEquals("fr.example.org", item.server)
        assertEquals(443, item.port)
    }

    @Test
    fun `isolated FreeConfigStorage persists vault without modifying personal AppDatabase`() = runBlocking {
        val db = AppDatabase.getDatabase(context)
        val personalServer = ServerConfig(
            name = "My Personal VIP Server",
            protocol = "VLESS",
            server = "vip.personal.org",
            port = 443,
            passwordOrUuid = "99999999-8888-7777-6666-555555555555"
        )
        db.serverDao().insertServer(personalServer)
        val personalBefore = db.serverDao().getAllServers().first()

        val freePreview = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = "vless://11111111-2222-3333-4444-555555555555@free.node.org:443#FreeNode",
            origin = FreeConfigOrigin.PUBLIC_HTTPS_FEED,
            sourceLabel = "TestFeed"
        )
        FreeConfigStorage.saveItems(context, freePreview.items)

        val reloadedFree = FreeConfigStorage.loadItems(context)
        assertEquals(1, reloadedFree.size)
        assertEquals("free.node.org", reloadedFree.first().server)

        // Personal Room database remains 100% isolated with zero free configs mixed in
        val personalAfter = db.serverDao().getAllServers().first()
        assertEquals(personalBefore.size, personalAfter.size)
        assertTrue(personalAfter.none { it.server == "free.node.org" })

        // Runtime ping update syncs cleanly
        FreeConfigStorage.updateItemPing(context, reloadedFree.first().id, 87L)
        val pinged = FreeConfigStorage.findItemById(context, reloadedFree.first().id)
        assertEquals(87L, pinged?.pingMs)
    }

    @Test
    fun `AnimatedPompNavBar displays Free Config tab next to Configs and routes cleanly`() {
        var currentTab = NavTab.DASHBOARD
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.FA,
                LocalAppStrings provides PersianStrings
            ) {
                PompNetTheme {
                    AnimatedPompNavBar(
                        currentTab = currentTab,
                        onTabSelected = { currentTab = it }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("nav_tab_configs").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_free_configs").assertIsDisplayed().performClick()
        assertEquals(NavTab.FREE_CONFIGS, currentTab)
        composeTestRule.onNodeWithTag("nav_tab_mahsa").assertIsDisplayed().performClick()
        assertEquals(NavTab.MAHSA_ENGINE, currentTab)
        composeTestRule.onNodeWithTag("nav_tab_stats").assertIsDisplayed().performClick()
        assertEquals(NavTab.STATS, currentTab)
        composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()
    }

    @Test
    fun `PompFreeConfigScreen renders POMP NET FREE CONFIG branding without MahsaNG branding and navigates subtabs`() {
        val sample = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = "vless://11111111-2222-3333-4444-555555555555@sg.example.org:443#Singapore-Free",
            origin = FreeConfigOrigin.PUBLIC_HTTPS_FEED,
            sourceLabel = "Public"
        ).items

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.FA,
                LocalAppStrings provides PersianStrings
            ) {
                PompNetTheme {
                    PompFreeConfigScreenContent(
                        sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                        allItems = sample,
                        filteredItems = sample,
                        filter = FreeConfigFilter(),
                        selectedConfigId = sample.firstOrNull()?.id,
                        autoUpdateEnabled = true,
                        autoUpdateIntervalHours = 6,
                        autoReconnectEnabled = true,
                        sourceStatus = FreeConfigSourceStatus(),
                        isRefreshing = false,
                        testingConfigIds = emptySet(),
                        speedTestingConfigId = null,
                        toolsState = NetworkToolsState(),
                        protocolMatrix = ProtocolSupportInfo.getCoreCompatibilityMatrix(),
                        onRefresh = {},
                        onImportSubmit = {},
                        onPickFile = {},
                        onUpdateFilter = {},
                        onSelectConfig = {},
                        onToggleEnabled = {},
                        onDeleteConfig = {},
                        onClearUnhealthy = {},
                        onToggleAutoUpdate = {},
                        onCycleIntervalHours = {},
                        onToggleAutoReconnect = {},
                        onTestSinglePing = {},
                        onTestBatchPing = {},
                        onConnectItem = {},
                        onDisconnectVpn = {},
                        onReconnectVpn = {},
                        onCheckHealth = {},
                        onRunSpeedTest = {},
                        onUpdateToolsHostPort = { _, _ -> },
                        onRunPingTool = {},
                        onRunTcpTool = {},
                        onRunDnsTool = {},
                        onRunHttpTool = {},
                        onRunIpLookup = {}
                    )
                }
            }
        }

        // Verify POMP NET FREE CONFIG branding is present
        composeTestRule.onNodeWithTag("free_config_brand_title").assertIsDisplayed()
        composeTestRule.onNodeWithText("POMP NET FREE CONFIG").assertIsDisplayed()
        // Never display MahsaNG as app branding
        assertTrue(composeTestRule.onAllNodesWithText("MahsaNG").fetchSemanticsNodes().isEmpty())

        // Verify honest disclosure card expands
        composeTestRule.onNodeWithTag("source_transparency_toggle").performClick()

        // Switch to Network Tools sub-tab and verify real tools render
        composeTestRule.onNodeWithTag("free_subtab_tools").performClick()
        composeTestRule.onNodeWithTag("tool_speed_test_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tool_ping_btn").performScrollTo().assertIsDisplayed()

        // Scroll back to subtab switcher, click Protocol Compatibility sub-tab, and verify TUIC card
        composeTestRule.onNodeWithTag("free_configs_lazy_list")
            .performScrollToNode(hasTestTag("free_subtab_protocols"))
        composeTestRule.onNodeWithTag("free_subtab_protocols").performClick()
        composeTestRule.onNodeWithTag("free_configs_lazy_list")
            .performScrollToNode(hasTestTag("proto_card_TUIC"))
        composeTestRule.onNodeWithTag("proto_card_TUIC").assertExists()
        composeTestRule.onNodeWithText("TUIC v5").assertExists()
    }

    @Test
    fun `authorized api metadata persists cleanly and duplicate IDs are deduplicated across storage and UI`() {
        val dupItem1 = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = "vless://11111111-2222-3333-4444-555555555555@dup.example.org:443#Dup1",
            origin = FreeConfigOrigin.AUTHORIZED_API,
            sourceLabel = "api.example.org"
        ).items.first()
        val dupItem2 = dupItem1.copy(name = "Dup2")

        // Saving duplicate IDs should cleanly persist only unique IDs
        FreeConfigStorage.saveItems(context, listOf(dupItem1, dupItem2))
        val loaded = FreeConfigStorage.loadItems(context)
        assertEquals(1, loaded.size)

        // Authorized HTTPS API metadata persistence
        val meta = FreeConfigStorage.loadMetadata(context).copy(
            authorizedApiUrl = "https://api.example.org/free-configs.json",
            authorizedApiToken = "token_abc_123"
        )
        FreeConfigStorage.saveMetadata(context, meta)
        val reloadedMeta = FreeConfigStorage.loadMetadata(context)
        assertEquals("https://api.example.org/free-configs.json", reloadedMeta.authorizedApiUrl)
        assertEquals("token_abc_123", reloadedMeta.authorizedApiToken)

        // Compose screen renders safely even if caller passes duplicate item IDs
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.FA,
                LocalAppStrings provides PersianStrings
            ) {
                PompNetTheme {
                    PompFreeConfigScreenContent(
                        sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                        allItems = listOf(dupItem1, dupItem2),
                        filteredItems = listOf(dupItem1, dupItem2),
                        filter = FreeConfigFilter(),
                        selectedConfigId = dupItem1.id,
                        autoUpdateEnabled = true,
                        autoUpdateIntervalHours = 6,
                        autoReconnectEnabled = true,
                        sourceStatus = FreeConfigSourceStatus(authorizedApiUrl = reloadedMeta.authorizedApiUrl),
                        isRefreshing = false,
                        testingConfigIds = emptySet(),
                        speedTestingConfigId = null,
                        toolsState = NetworkToolsState(),
                        protocolMatrix = ProtocolSupportInfo.getCoreCompatibilityMatrix(),
                        onRefresh = {},
                        onImportSubmit = {},
                        onPickFile = {},
                        onUpdateFilter = {},
                        onSelectConfig = {},
                        onToggleEnabled = {},
                        onDeleteConfig = {},
                        onClearUnhealthy = {},
                        onToggleAutoUpdate = {},
                        onCycleIntervalHours = {},
                        onToggleAutoReconnect = {},
                        onTestSinglePing = {},
                        onTestBatchPing = {},
                        onConnectItem = {},
                        onDisconnectVpn = {},
                        onReconnectVpn = {},
                        onCheckHealth = {},
                        onRunSpeedTest = {},
                        onUpdateToolsHostPort = { _, _ -> },
                        onRunPingTool = {},
                        onRunTcpTool = {},
                        onRunDnsTool = {},
                        onRunHttpTool = {},
                        onRunIpLookup = {}
                    )
                }
            }
        }

        // Expand transparency disclosure & verify authorized API button renders cleanly
        composeTestRule.onNodeWithTag("source_transparency_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("free_authorized_api_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `parser safely caps oversized multi-line feeds without throwing`() {
        val massiveFeed = (1..300).joinToString("\n") { idx ->
            "vless://11111111-2222-3333-4444-555555555555@node$idx.example.org:443?encryption=none&security=tls#Node-$idx"
        }
        val preview = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = massiveFeed,
            origin = FreeConfigOrigin.PUBLIC_HTTPS_FEED,
            sourceLabel = "MassiveFeed",
            maxParsedItems = 50
        )
        assertEquals(50, preview.items.size)
    }

    @Test
    fun `default sources include MCI and MTN 4 locations and active Telegram without third-party app names`() {
        val sources = com.example.core.FreeConfigSourceStore.defaultSources()
        val forbidden = listOf("JumpJump", "Soren", "V7 Net", "SpeedTop", "iWar", "VPN Man")
        sources.forEach { src ->
            assertTrue("Source URL must be HTTPS: ${src.url}", src.url.startsWith("https://"))
            forbidden.forEach { bad ->
                assertFalse("Unexpected third-party name '$bad' in ${src.name}", src.name.contains(bad, ignoreCase = true))
            }
        }
        val mciCount = sources.count { it.url.contains("/mci/", ignoreCase = true) }
        val mtnCount = sources.count { it.url.contains("/mtn/", ignoreCase = true) }
        val tgCount = sources.count { it.isTelegramChannel }
        assertEquals(4, mciCount)
        assertEquals(4, mtnCount)
        assertTrue(tgCount >= 6)
    }

    @Test
    fun `config generator populates dns hosts for preResolvedProxyIps and skips fragment on shadowsocks`() {
        val vlessTls = ServerConfig(
            name = "VLESS-TLS",
            protocol = "VLESS",
            server = "edge.example.org",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            tlsSettings = "tls"
        )
        val settings = VpnRoutingSettings(enableFragment = true)
        val vlessJson = JSONObject(
            V2rayConfigGenerator.generateJson(
                config = vlessTls,
                settings = settings,
                forDelayTest = false,
                hasGeoIp = false,
                hasGeoSite = false,
                preResolvedProxyIps = listOf("104.18.10.20")
            )
        )
        val dnsHosts = vlessJson.getJSONObject("dns").getJSONObject("hosts")
        assertEquals("104.18.10.20", dnsHosts.getString("full:edge.example.org"))

        val vlessOutbounds = vlessJson.getJSONArray("outbounds")
        var hasFragmentOutbound = false
        for (i in 0 until vlessOutbounds.length()) {
            if (vlessOutbounds.getJSONObject(i).optString("tag") == "fragment") {
                hasFragmentOutbound = true
            }
        }
        assertTrue("VLESS+TLS should attach fragment outbound", hasFragmentOutbound)

        val ssServer = ServerConfig(
            name = "SS-Plain",
            protocol = "SHADOWSOCKS",
            server = "ss.example.org",
            port = 8388,
            passwordOrUuid = "pass1234",
            securityMethod = "aes-256-gcm",
            tlsSettings = "none"
        )
        val ssJson = JSONObject(
            V2rayConfigGenerator.generateJson(
                config = ssServer,
                settings = settings,
                forDelayTest = false,
                hasGeoIp = false,
                hasGeoSite = false
            )
        )
        val ssOutbounds = ssJson.getJSONArray("outbounds")
        var ssHasFragment = false
        for (i in 0 until ssOutbounds.length()) {
            if (ssOutbounds.getJSONObject(i).optString("tag") == "fragment") {
                ssHasFragment = true
            }
        }
        assertFalse("Shadowsocks must not use TLS fragment outbound", ssHasFragment)
    }

    @Test
    fun `mahsa serverless fragment builder generates valid CUSTOM config and UI toggles respond`() {
        val serverless = com.example.freeconfig.FreeConfigNetworkEngine.buildMahsaServerlessFragmentConfig(
            packets = "1-3",
            length = "15-35",
            interval = "5-15"
        )
        assertNotNull(serverless)
        assertTrue(serverless!!.isSupportedByCore)
        assertEquals("CUSTOM", serverless.protocol)
        val valErr = V2rayConfigGenerator.validateServerConfig(serverless.serverConfig)
        assertTrue("Expected null validation error but got: $valErr", valErr == null)

        var toggledFragment = false
        var serverlessClicked = false
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.FA,
                LocalAppStrings provides PersianStrings
            ) {
                PompNetTheme {
                    PompFreeConfigScreenContent(
                        sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                        allItems = listOf(serverless),
                        filteredItems = listOf(serverless),
                        filter = FreeConfigFilter(),
                        selectedConfigId = serverless.id,
                        autoUpdateEnabled = true,
                        autoUpdateIntervalHours = 6,
                        autoReconnectEnabled = true,
                        sourceStatus = FreeConfigSourceStatus(),
                        isRefreshing = false,
                        testingConfigIds = emptySet(),
                        speedTestingConfigId = null,
                        toolsState = NetworkToolsState(),
                        protocolMatrix = ProtocolSupportInfo.getCoreCompatibilityMatrix(),
                        onRefresh = {},
                        onImportSubmit = {},
                        onPickFile = {},
                        onUpdateFilter = {},
                        onSelectConfig = {},
                        onToggleEnabled = {},
                        onDeleteConfig = {},
                        onClearUnhealthy = {},
                        onToggleAutoUpdate = {},
                        onCycleIntervalHours = {},
                        onToggleAutoReconnect = {},
                        onTestSinglePing = {},
                        onTestBatchPing = {},
                        onConnectItem = {},
                        onDisconnectVpn = {},
                        onReconnectVpn = {},
                        onCheckHealth = {},
                        onRunSpeedTest = {},
                        onUpdateToolsHostPort = { _, _ -> },
                        onRunPingTool = {},
                        onRunTcpTool = {},
                        onRunDnsTool = {},
                        onRunHttpTool = {},
                        onRunIpLookup = {},
                        routingSettings = VpnRoutingSettings(enableFragment = true),
                        onUpdateRoutingSettings = { updated ->
                            if (!updated.enableFragment) toggledFragment = true
                        },
                        onAddServerlessFragment = { serverlessClicked = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("free_configs_lazy_list").performScrollToIndex(3)
        composeTestRule.onNodeWithTag("mahsa_toggle_fragment").performScrollTo().performClick()
        assertTrue(toggledFragment)
        composeTestRule.onNodeWithTag("mahsa_serverless_btn").performScrollTo().performClick()
        assertTrue(serverlessClicked)
    }

    @Test
    fun `hysteria2 self signed link enables allowInsecure when omitted and honors explicit insecure=0`() {
        val hy2Default = com.example.core.ConfigParser.parse("hy2://pass123@203.0.113.5:443?sni=bing.com#SelfSignedHy2")
        assertNotNull(hy2Default)
        val genDefault = JSONObject(
            V2rayConfigGenerator.generateJson(hy2Default!!, VpnRoutingSettings(), false, false, false)
        )
        val tlsDefault = genDefault.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("tlsSettings")
        assertTrue(tlsDefault.getBoolean("allowInsecure"))

        val hy2Strict = com.example.core.ConfigParser.parse("hy2://pass123@hy2.example.org:443?sni=hy2.example.org&insecure=0#StrictHy2")
        assertNotNull(hy2Strict)
        val genStrict = JSONObject(
            V2rayConfigGenerator.generateJson(hy2Strict!!, VpnRoutingSettings(allowInsecureGlobal = false), false, false, false)
        )
        val tlsStrict = genStrict.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("tlsSettings")
        assertFalse(tlsStrict.getBoolean("allowInsecure"))
    }

    @Test
    fun `mahsa engine chained config builder and outbounds json export work cleanly and UI subtabs render`() {
        val sample = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = "vless://11111111-2222-3333-4444-555555555555@nl.example.org:443?security=tls&type=ws#NL-Node",
            origin = FreeConfigOrigin.PUBLIC_HTTPS_FEED,
            sourceLabel = "همراه اول • لوکیشن ۱"
        ).items.first()

        val chained = com.example.freeconfig.FreeConfigNetworkEngine.buildChainedSocksProxyConfig(
            baseItem = sample,
            hopHost = "127.0.0.1",
            hopPort = 1080,
            chainLabel = "Psiphon"
        )
        assertNotNull(chained)
        assertTrue(chained!!.rawPayload.contains("hop-socks"))
        assertTrue(chained.rawPayload.contains("\"dialerProxy\": \"hop-socks\"") || chained.rawPayload.contains("dialerProxy"))

        val outboundsExport = com.example.freeconfig.FreeConfigNetworkEngine.buildOutboundsOnlyJson(
            listOf(sample),
            VpnRoutingSettings()
        )
        val parsedExport = JSONObject(outboundsExport)
        assertEquals(1, parsedExport.getJSONArray("outbounds").length())

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppLanguage provides AppLanguage.FA,
                LocalAppStrings provides PersianStrings
            ) {
                PompNetTheme {
                    com.example.freeconfig.ui.PompMahsaEngineScreenContent(
                        sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                        allItems = listOf(sample, chained),
                        selectedConfigId = sample.id,
                        isRefreshing = false,
                        testingConfigIds = emptySet(),
                        speedTestingConfigId = null,
                        toolsState = NetworkToolsState(),
                        routingSettings = VpnRoutingSettings()
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("mahsa_engine_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mahsa_subtab_ip_warp").performClick()
        composeTestRule.onNodeWithTag("mahsa_scan_config_ip_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("mahsa_refresh_warp_key_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("mahsa_masque_stealth_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("mahsa_engine_lazy_list").performScrollToIndex(1)
        composeTestRule.onNodeWithTag("mahsa_subtab_anti_dpi").performClick()
        composeTestRule.onNodeWithTag("mahsa_launch_psiphon_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("mahsa_launch_tor_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("mahsa_v19_create_chain_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `official mahsa warp_mmm_noise json parses peer endpoint accurately without rejecting interface cidr`() {
        val sampleWarpNoiseJson = """
            {
              "remarks": "warp_mmm_noise",
              "outbounds": [
                {
                  "protocol": "wireguard",
                  "tag": "warpMain",
                  "settings": {
                    "secretKey": "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                    "address": ["172.16.0.2/32", "2606:4700:110::2/128"],
                    "mtu": 1280,
                    "peers": [
                      {
                        "endpoint": "188.114.98.0:988",
                        "publicKey": "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo="
                      }
                    ]
                  },
                  "streamSettings": {
                    "sockopt": { "dialerProxy": "MMMnoise" }
                  }
                },
                {
                  "protocol": "freedom",
                  "tag": "MMMnoise",
                  "settings": {
                    "noises": [
                      { "type": "rand", "packet": "10-20", "delay": "10-16" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val preview = FreeConfigParserAndValidator.parseBatchInput(
            rawInput = sampleWarpNoiseJson,
            origin = FreeConfigOrigin.PUBLIC_HTTPS_FEED,
            sourceLabel = "مهسا رسمی (WARP Noise)"
        )
        assertEquals(1, preview.items.size)
        val parsed = preview.items.first()
        assertEquals("CUSTOM", parsed.protocol)
        assertEquals("188.114.98.0", parsed.server)
        assertEquals(988, parsed.port)
        assertTrue(parsed.isSupportedByCore)
    }
}
