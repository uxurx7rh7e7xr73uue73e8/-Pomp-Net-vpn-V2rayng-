package com.example

import android.content.Context
import android.graphics.Color
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.ConfigParser
import com.example.core.OwnerTelemetryState
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.data.db.AppDatabase
import com.example.data.model.ServerConfig
import com.example.data.model.Subscription
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.data.repository.VpnRepository
import com.example.qr.QrCodeGenerator
import com.example.ui.components.AnimatedPompNavBar
import com.example.ui.screens.MainScreen
import com.example.ui.screens.OwnerStatsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PompNetTheme
import com.example.vpn.XrayVpnService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ProductionFixesAndFeaturesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `config generator avoids missing geoip geosite files and removes restricted SO_MARK`() {
        val server = ServerConfig(
            id = 10L,
            name = "Reality Node",
            protocol = "VLESS",
            server = "[2001:db8::1]",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "tcp",
            tlsSettings = "reality",
            sni = "www.cloudflare.com",
            publicKey = "abcPublicKey123",
            shortId = "ab"
        )
        val settings = VpnRoutingSettings(
            bypassLan = true,
            bypassIran = true,
            blockAds = true,
            routingMode = "BYPASS_IRAN_AND_LAN"
        )

        val jsonStr = V2rayConfigGenerator.generateJson(server, settings, forDelayTest = false)
        assertFalse("Should not reference missing geoip:", jsonStr.contains("\"geoip:"))
        assertFalse("Should not reference missing geosite:", jsonStr.contains("\"geosite:"))
        assertFalse("Should not set restricted SO_MARK", jsonStr.contains("\"mark\""))

        val root = JSONObject(jsonStr)
        val vnextAddress = root.getJSONArray("outbounds")
            .getJSONObject(0)
            .getJSONObject("settings")
            .getJSONArray("vnext")
            .getJSONObject(0)
            .getString("address")
        assertEquals("2001:db8::1", vnextAddress)

        val rules = root.getJSONObject("routing").getJSONArray("rules")
        val catchAll = rules.getJSONObject(rules.length() - 1)
        assertEquals("tcp,udp", catchAll.getString("network"))
    }

    @Test
    fun `config generator forDelayTest uses clean global DNS and empty routing rules`() {
        val server = ServerConfig(
            name = "Delay Node",
            protocol = "TROJAN",
            server = "vpn.example.org",
            port = 443,
            passwordOrUuid = "secret-pass",
            transport = "tcp",
            tlsSettings = "tls",
            sni = "vpn.example.org"
        )
        val jsonStr = V2rayConfigGenerator.generateJson(
            config = server,
            settings = VpnRoutingSettings(bypassLan = true, bypassIran = true, blockAds = true),
            forDelayTest = true
        )
        val root = JSONObject(jsonStr)
        assertEquals(0, root.getJSONObject("routing").getJSONArray("rules").length())
        val dns = root.getJSONObject("dns").getJSONArray("servers")
        val dnsList = (0 until dns.length()).map { dns.getString(it) }
        assertTrue(dnsList.contains("1.1.1.1"))
        assertTrue(dnsList.contains("https://1.1.1.1/dns-query"))
    }

    @Test
    fun `validateServerConfig detects invalid and unsupported configs`() {
        val openVpn = ServerConfig(name = "OVPN", protocol = "OPENVPN", server = "1.1.1.1", port = 1194)
        assertNotNull(V2rayConfigGenerator.validateServerConfig(openVpn))

        val blankHost = ServerConfig(name = "Empty", protocol = "VLESS", server = "", port = 443, passwordOrUuid = "uuid")
        assertNotNull(V2rayConfigGenerator.validateServerConfig(blankHost))

        val badPort = ServerConfig(name = "BadPort", protocol = "VLESS", server = "1.1.1.1", port = 0, passwordOrUuid = "uuid")
        assertNotNull(V2rayConfigGenerator.validateServerConfig(badPort))

        val missingWgKeys = ServerConfig(name = "WG", protocol = "WIREGUARD", server = "1.1.1.1", port = 2408)
        assertNotNull(V2rayConfigGenerator.validateServerConfig(missingWgKeys))

        val validVless = ServerConfig(name = "Valid", protocol = "VLESS", server = "1.2.3.4", port = 443, passwordOrUuid = "11111111-2222-3333-4444-555555555555")
        assertNull(V2rayConfigGenerator.validateServerConfig(validVless))
    }

    @Test
    fun `config parser handles url-safe unpadded vmess with remark suffix and legacy ipv6 shadowsocks`() {
        val vmessPayload = """{"v":"2","ps":"Iran Node #1","add":"example.com","port":"443","id":"11111111-2222-3333-4444-555555555555","net":"ws","path":"/ws","tls":"tls","sni":"example.com"}"""
        val urlSafeUnpadded = Base64.getUrlEncoder().withoutPadding().encodeToString(vmessPayload.toByteArray())
        val parsedVmess = ConfigParser.parse("vmess://$urlSafeUnpadded#OverrideRemark")
        assertNotNull(parsedVmess)
        assertEquals("VMESS", parsedVmess!!.protocol)
        assertEquals("example.com", parsedVmess.server)
        assertEquals(443, parsedVmess.port)
        assertEquals("OverrideRemark", parsedVmess.name)

        val ssCreds = Base64.getUrlEncoder().withoutPadding().encodeToString("chacha20-ietf-poly1305:mypassword".toByteArray())
        val parsedSs = ConfigParser.parse("ss://$ssCreds@[2001:db8::5]:8388#IPv6Node")
        assertNotNull(parsedSs)
        assertEquals("SHADOWSOCKS", parsedSs!!.protocol)
        assertEquals("2001:db8::5", parsedSs.server)
        assertEquals(8388, parsedSs.port)
        assertEquals("mypassword", parsedSs.passwordOrUuid)
    }

    @Test
    fun `xray service poll intervals respect battery saver mode and repository persists setting`() {
        assertEquals(15_000L, XrayVpnService.resolvePingPollIntervalMs(batterySaverMode = false))
        assertEquals(90_000L, XrayVpnService.resolvePingPollIntervalMs(batterySaverMode = true))
        assertEquals(1_000L, XrayVpnService.resolveStatsPollIntervalMs(batterySaverMode = false))
        assertEquals(2_500L, XrayVpnService.resolveStatsPollIntervalMs(batterySaverMode = true))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        val repo = VpnRepository(db.serverDao(), db.subscriptionDao(), context)

        repo.saveRoutingSettings(repo.getRoutingSettings().copy(batterySaverMode = true))
        assertTrue(repo.getRoutingSettings().batterySaverMode)

        repo.saveRoutingSettings(repo.getRoutingSettings().copy(batterySaverMode = false))
        assertFalse(repo.getRoutingSettings().batterySaverMode)
    }

    @Test
    fun `qr code generator renders high contrast black on white pixels`() = runBlocking {
        val uri = "vless://11111111-2222-3333-4444-555555555555@vpn.example.com:443?security=tls#TestNode"
        val bitmap = QrCodeGenerator.generateQrBitmap(uri, size = 256)
        assertNotNull(bitmap)

        val width = bitmap!!.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val hasBlack = pixels.any { it == Color.BLACK }
        val hasWhite = pixels.any { it == Color.WHITE }
        assertTrue("QR bitmap must contain black modules", hasBlack)
        assertTrue("QR bitmap must contain white quiet/background", hasWhite)
    }

    @Test
    fun `main screen exposes visual ping indicator, qr scanner shortcut, and logs viewer triggers`() {
        var qrClicked = false
        var pingClicked = false
        var logsClicked = false

        val server = ServerConfig(
            id = 5L,
            name = "Germany 01",
            protocol = "VLESS",
            server = "de.example.com",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            lastLatency = 84L
        )

        composeRule.setContent {
            PompNetTheme {
                MainScreen(
                    sessionState = VpnSessionState(),
                    selectedServer = server,
                    pingHistory = listOf(120L, 95L, 84L),
                    onConnectRequested = {},
                    onDisconnectRequested = {},
                    onSelectServerClicked = {},
                    onOpenQrScanner = { qrClicked = true },
                    onTestSelectedPing = { pingClicked = true },
                    onOpenLogs = { logsClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("main_qr_scanner_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("main_real_ping_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("main_logs_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("visual_ping_card").performScrollTo().assertIsDisplayed().performClick()

        assertTrue(qrClicked)
        assertTrue(pingClicked)
        assertTrue(logsClicked)
    }

    @Test
    fun `settings screen toggles battery saver mode and opens log viewer`() {
        var savedSettings = VpnRoutingSettings(batterySaverMode = false)
        var logsOpened = false

        composeRule.setContent {
            PompNetTheme {
                SettingsScreen(
                    routingSettings = savedSettings,
                    onSaveSettings = { savedSettings = it },
                    onOpenLogs = { logsOpened = true }
                )
            }
        }

        composeRule.onNodeWithTag("battery_saver_toggle").performScrollTo().assertIsDisplayed().performClick()
        assertTrue("Battery saver switch should persist enabled state", savedSettings.batterySaverMode)

        composeRule.onNodeWithTag("settings_open_logs_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(logsOpened)
    }

    @Test
    fun `config parser does not fabricate fake uuids for worker or subscription urls and xray generator hardens routing`() {
        assertNull(ConfigParser.parse("https://sub.example.workers.dev/sub?token=abc"))
        assertNull(ConfigParser.parse("https://panel.example.com/api/v1/client/subscribe"))

        val explicitWebTunnel = ConfigParser.parse("https://11111111-2222-3333-4444-555555555555@edge.workers.dev/ws#MyWorker")
        assertNotNull(explicitWebTunnel)
        assertEquals("VLESS", explicitWebTunnel!!.protocol)
        assertEquals("11111111-2222-3333-4444-555555555555", explicitWebTunnel.passwordOrUuid)
        assertEquals("MyWorker", explicitWebTunnel.name)

        val visionNode = ServerConfig(
            name = "Vision Reality",
            protocol = "VLESS",
            server = "203.0.113.10",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "raw",
            tlsSettings = "reality",
            flow = "xtls-rprx-vision",
            sni = "www.cloudflare.com",
            publicKey = "sampleKey"
        )
        val jsonStr = V2rayConfigGenerator.generateJson(
            config = visionNode,
            settings = VpnRoutingSettings(enableMux = true, forwardUdp = false),
            forDelayTest = false
        )
        val root = JSONObject(jsonStr)

        // DNS fallback entries present
        val dnsServers = root.getJSONObject("dns").getJSONArray("servers")
        val dnsEntries = (0 until dnsServers.length()).map { dnsServers.getString(it) }
        assertTrue(dnsEntries.contains("https://1.1.1.1/dns-query"))
        assertTrue(dnsEntries.contains("tcp://8.8.8.8"))

        // Local SOCKS inbound keeps udp=true for DNS even when forwardUdp=false
        val socksUdp = root.getJSONArray("inbounds").getJSONObject(0).getJSONObject("settings").getBoolean("udp")
        assertTrue(socksUdp)

        // Vision flow disables Mux and normalizes raw -> tcp
        val proxyOutbound = root.getJSONArray("outbounds").getJSONObject(0)
        assertFalse(proxyOutbound.has("mux"))
        assertEquals("tcp", proxyOutbound.getJSONObject("streamSettings").getString("network"))

        // Direct outbound uses AsIs and dns-out rule uses port "53"
        val outbounds = root.getJSONArray("outbounds")
        val direct = (0 until outbounds.length()).map { outbounds.getJSONObject(it) }.first { it.getString("tag") == "direct" }
        assertEquals("AsIs", direct.getJSONObject("settings").getString("domainStrategy"))

        val dnsRule = root.getJSONObject("routing").getJSONArray("rules").getJSONObject(0)
        assertEquals("53", dnsRule.getString("port"))
        assertEquals("dns-out", dnsRule.getString("outboundTag"))
    }

    @Test
    fun `xray xudp basekey normalizer removes padding and heals legacy len-30 keys to exact 32 bytes`() {
        val legacyBroken = "vmyKv8vay2ZEguhPJQEpXgGvwmAyM-Av0isfNfyuTZU="
        val healed = com.example.core.XrayNativeBridge.normalizeOrGenerateXudpKey(legacyBroken)
        assertFalse("Healed key must not contain padding '='", healed.contains("="))
        assertEquals("Unpadded 256-bit key must be 43 chars", 43, healed.length)
        assertTrue("Key must contain only URL/Std-safe alphanumerics", healed.matches(Regex("^[A-Za-z0-9]{43}$")))
        assertEquals("Must decode to exact 32 bytes cleanly", 32, Base64.getUrlDecoder().decode(healed).size)

        val pureAlnum = com.example.core.XrayNativeBridge.generateValidXudpKey()
        assertEquals(pureAlnum, com.example.core.XrayNativeBridge.normalizeOrGenerateXudpKey(pureAlnum))
        assertEquals(32, Base64.getDecoder().decode(pureAlnum).size)
        assertEquals(32, Base64.getUrlDecoder().decode(pureAlnum).size)
    }

    @Test
    fun `config parser and generator preserve vless encryption and infer reality or tls on omission`() {
        val encUri = "vless://11111111-2222-3333-4444-555555555555@198.51.100.10:8080?encryption=mlkem768x25519plus.native.0rtt.testkey&security=none&type=tcp#VlessEnc"
        val parsedEnc = ConfigParser.parse(encUri)
        assertNotNull(parsedEnc)
        assertEquals("mlkem768x25519plus.native.0rtt.testkey", parsedEnc!!.securityMethod)

        val genEnc = JSONObject(V2rayConfigGenerator.generateJson(parsedEnc, VpnRoutingSettings()))
        val outboundEnc = genEnc.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("settings").getJSONArray("vnext").getJSONObject(0)
            .getJSONArray("users").getJSONObject(0).getString("encryption")
        assertEquals("mlkem768x25519plus.native.0rtt.testkey", outboundEnc)
        assertTrue(ConfigParser.toUri(parsedEnc).contains("encryption=mlkem768x25519plus"))

        val shorthandReality = ConfigParser.parse("vless://11111111-2222-3333-4444-555555555555@198.51.100.20:8443?pbk=MyPubKey123&sni=www.google.com#RealityAuto")
        assertNotNull(shorthandReality)
        assertEquals("reality", shorthandReality!!.tlsSettings)

        val cfHttpsOmittedSec = ConfigParser.parse("vless://11111111-2222-3333-4444-555555555555@198.51.100.30:2053?type=ws&host=edge.workers.dev#CF2053")
        assertNotNull(cfHttpsOmittedSec)
        assertEquals("tls", cfHttpsOmittedSec!!.tlsSettings)
    }

    @Test
    fun `v2ray config generator preserves warp reserved bytes from realitySettings`() {
        val warpNode = ServerConfig(
            name = "CF WARP",
            protocol = "WIREGUARD",
            server = "162.159.192.1",
            port = 2408,
            passwordOrUuid = "privateKeyBase64==",
            publicKey = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=",
            realitySettings = "reserved=12,34,56;mtu=1280"
        )
        val jsonStr = V2rayConfigGenerator.generateJson(warpNode, VpnRoutingSettings())
        val outboundSettings = JSONObject(jsonStr)
            .getJSONArray("outbounds")
            .getJSONObject(0)
            .getJSONObject("settings")
        val reserved = outboundSettings.getJSONArray("reserved")
        assertEquals(3, reserved.length())
        assertEquals(12, reserved.getInt(0))
        assertEquals(34, reserved.getInt(1))
        assertEquals(56, reserved.getInt(2))
        assertEquals(1280, outboundSettings.getInt("mtu"))
    }

    @Test
    fun `latency tester measures local tcp socket rapidly without 1500ms tls handshake delay`() = runBlocking {
        java.net.ServerSocket(0).use { serverSocket ->
            val acceptThread = Thread {
                try {
                    serverSocket.accept().use { }
                } catch (_: Exception) { }
            }
            acceptThread.start()

            val startNs = System.nanoTime()
            val rtt = com.example.vpn.LatencyTester.testLatency(
                host = "127.0.0.1",
                port = serverSocket.localPort,
                timeoutMs = 800
            )
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
            assertTrue("Expected valid loopback RTT >= 1ms, got $rtt", rtt >= 1L)
            assertTrue("Expected fast TCP connect < 500ms, got ${elapsedMs}ms", elapsedMs < 500L)
        }

        val unreachable = com.example.vpn.LatencyTester.testLatency(
            host = "127.0.0.1",
            port = 1,
            timeoutMs = 250
        )
        assertEquals(-1L, unreachable)
    }

    @Test
    fun `config parser round trips vless tcp http headerType and grpc mode`() {
        val httpNode = ServerConfig(
            name = "HTTP Obfs",
            protocol = "VLESS",
            server = "198.51.100.40",
            port = 80,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "tcp",
            networkType = "http",
            wsHeaders = "cdn.example.com",
            wsPath = "/stream"
        )
        val httpUri = ConfigParser.toUri(httpNode)
        assertTrue(httpUri.contains("headerType=http"))
        val reparsedHttp = ConfigParser.parse(httpUri)
        assertNotNull(reparsedHttp)
        assertEquals("http", reparsedHttp!!.networkType)

        val grpcNode = ServerConfig(
            name = "gRPC Multi",
            protocol = "VLESS",
            server = "198.51.100.41",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "grpc",
            networkType = "multi",
            grpcServiceName = "mygrpc",
            tlsSettings = "tls",
            sni = "198.51.100.41"
        )
        val grpcUri = ConfigParser.toUri(grpcNode)
        assertTrue(grpcUri.contains("mode=multi"))
        val reparsedGrpc = ConfigParser.parse(grpcUri)
        assertNotNull(reparsedGrpc)
        assertEquals("multi", reparsedGrpc!!.networkType)
    }

    @Test
    fun `runtime config prioritizes encrypted DNS over plain UDP, uses IPOnDemand, and avoids tcpFastOpen`() {
        val node = ServerConfig(
            name = "WS TLS CDN",
            protocol = "VLESS",
            server = "cdn.example.com",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "ws",
            wsPath = "/ws",
            wsHeaders = "cdn.example.com",
            tlsSettings = "tls",
            sni = "cdn.example.com"
        )
        val jsonStr = V2rayConfigGenerator.generateJson(node, VpnRoutingSettings(), forDelayTest = false)
        assertFalse("tcpFastOpen must be disabled for mobile carrier reliability", jsonStr.contains("tcpFastOpen"))

        val root = JSONObject(jsonStr)
        assertEquals("IPOnDemand", root.getJSONObject("routing").getString("domainStrategy"))

        val dnsServers = root.getJSONObject("dns").getJSONArray("servers")
        assertEquals("https://1.1.1.1/dns-query", dnsServers.getString(0))
        assertEquals("tcp://1.1.1.1", dnsServers.getString(1))
    }

    @Test
    fun `community external validator rejects unencrypted tcp vless and keyless reality`() {
        val unencryptedTcpVless = ServerConfig(
            name = "Broken Plain VLESS",
            protocol = "VLESS",
            server = "198.51.100.55",
            port = 80,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "tcp",
            tlsSettings = "none",
            securityMethod = "none"
        )
        assertFalse(com.example.core.CommunityConfigsAndWarp.isValidExternalServer(unencryptedTcpVless))

        val keylessReality = ServerConfig(
            name = "Broken Reality",
            protocol = "VLESS",
            server = "198.51.100.56",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "tcp",
            tlsSettings = "reality",
            publicKey = ""
        )
        assertFalse(com.example.core.CommunityConfigsAndWarp.isValidExternalServer(keylessReality))

        val validReality = keylessReality.copy(publicKey = "validPublicKeyABC123")
        assertTrue(com.example.core.CommunityConfigsAndWarp.isValidExternalServer(validReality))
    }

    @Test
    fun `xray pro settings serialize blockQuic, globalFingerprint override, fragmentPackets, domainMatcher, and dnsStrategy`() {
        val tlsNode = ServerConfig(
            name = "Pro Reality",
            protocol = "VLESS",
            server = "203.0.113.88",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "tcp",
            tlsSettings = "reality",
            sni = "www.cloudflare.com",
            publicKey = "pubKeySample123",
            shortId = "ab",
            realitySettings = "fp=chrome"
        )
        val proSettings = VpnRoutingSettings(
            enableFragment = true,
            fragmentPackets = "1-3",
            fragmentLength = "12-40",
            fragmentInterval = "5-15",
            blockQuic = true,
            globalFingerprint = "firefox",
            domainMatcher = "linear",
            dnsStrategy = "UseIP"
        )
        val root = JSONObject(V2rayConfigGenerator.generateJson(tlsNode, proSettings, forDelayTest = false))

        assertEquals("UseIP", root.getJSONObject("dns").getString("queryStrategy"))

        val routing = root.getJSONObject("routing")
        assertEquals("linear", routing.getString("domainMatcher"))

        val rules = routing.getJSONArray("rules")
        val hasQuicBlock = (0 until rules.length()).any { idx ->
            val r = rules.getJSONObject(idx)
            r.optString("network") == "udp" &&
                r.optString("port") == "443" &&
                r.optString("outboundTag") == "block"
        }
        assertTrue("QUIC UDP/443 block rule should be injected when blockQuic=true", hasQuicBlock)

        val outbounds = root.getJSONArray("outbounds")
        val proxyReality = outbounds.getJSONObject(0)
            .getJSONObject("streamSettings")
            .getJSONObject("realitySettings")
        assertEquals("firefox", proxyReality.getString("fingerprint"))

        val fragOutbound = (0 until outbounds.length())
            .map { outbounds.getJSONObject(it) }
            .firstOrNull { it.optString("tag") == "fragment" }
        assertNotNull("Fragment outbound must exist", fragOutbound)
        assertEquals("1-3", fragOutbound!!.getJSONObject("settings").getJSONObject("fragment").getString("packets"))
    }

    @Test
    fun `warp in warp metadata emits dual-hop warp-entry outbound and dialerProxy chaining`() {
        val wiwNode = ServerConfig(
            name = "Dual WARP-in-WARP",
            protocol = "WIREGUARD",
            server = "162.159.193.10",
            port = 2408,
            passwordOrUuid = "exitPrivKey==",
            publicKey = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=",
            wsPath = "172.16.0.3/32",
            realitySettings = "reserved=10,20,30;mtu=1280;warp2_priv=entryPrivKey==;warp2_pub=bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=;warp2_ep=162.159.192.1;warp2_port=2408;warp2_addr=172.16.0.2/32;warp2_res=1,2,3"
        )
        val root = JSONObject(V2rayConfigGenerator.generateJson(wiwNode, VpnRoutingSettings(), forDelayTest = false))
        val outbounds = root.getJSONArray("outbounds")
        val exitProxy = outbounds.getJSONObject(0)
        assertEquals("proxy", exitProxy.getString("tag"))
        assertEquals("warp-entry", exitProxy.getJSONObject("streamSettings").getJSONObject("sockopt").getString("dialerProxy"))

        val entryOutbound = (0 until outbounds.length())
            .map { outbounds.getJSONObject(it) }
            .firstOrNull { it.optString("tag") == "warp-entry" }
        assertNotNull("WARP-in-WARP must emit second WireGuard outbound tagged warp-entry", entryOutbound)
        assertEquals("wireguard", entryOutbound!!.getString("protocol"))
        assertEquals("162.159.192.1:2408", entryOutbound.getJSONObject("settings").getJSONArray("peers").getJSONObject(0).getString("endpoint"))
    }

    @Test
    fun `main screen exposes top community support strip, multi-engine triggers, and defense block quic toggle`() {
        var wiwClicked = false
        var torClicked = false
        var psiphonClicked = false
        var quicClicked = false
        org.robolectric.shadows.ShadowVpnService.setPrepareResult(null)

        composeRule.setContent {
            PompNetTheme {
                MainScreen(
                    sessionState = VpnSessionState(),
                    selectedServer = null,
                    routingSettings = VpnRoutingSettings(blockQuic = false),
                    onUpdateRoutingSettings = { if (it.blockQuic) quicClicked = true },
                    onGenerateWarpInWarp = { wiwClicked = true },
                    onConnectTorBridge = { torClicked = true },
                    onConnectPsiphonBridge = { psiphonClicked = true },
                    onConnectRequested = {},
                    onDisconnectRequested = {},
                    onSelectServerClicked = {}
                )
            }
        }

        composeRule.onNodeWithTag("top_animated_signature_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("engine_warp_in_warp_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("engine_tor_bridge_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("engine_psiphon_bridge_btn").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("defense_block_quic_toggle").performScrollTo().assertIsDisplayed().performClick()

        assertTrue(wiwClicked)
        assertTrue(torClicked)
        assertTrue(psiphonClicked)
        assertTrue(quicClicked)

        composeRule.onNodeWithTag("top_community_support_strip").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("creator_community_hub_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_copy_card_btn").assertIsDisplayed()
    }

    @Test
    fun `exclusive subscription fallbacks parse completely with pqv cs finalmask and mixed-in fixes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sub1Raw = context.resources.openRawResource(com.example.R.raw.exclusive_sub1_fallback).bufferedReader().use { it.readText() }
        val sub2Raw = context.resources.openRawResource(com.example.R.raw.exclusive_sub2_fallback).bufferedReader().use { it.readText() }
        val sub3Raw = context.resources.openRawResource(com.example.R.raw.exclusive_sub3_fallback).bufferedReader().use { it.readText() }

        val parsed1 = ConfigParser.parseSubscriptionContent(sub1Raw, 1L)
        assertEquals("Sorcekade fallback must skip 127.0.0.1:3 info node and parse all 23 real servers", 23, parsed1.size)
        val pqvNode = parsed1.firstOrNull { it.realitySettings.contains("pqv=") }
        assertNotNull("Sorcekade node with pqv (mldsa65Verify) must be preserved", pqvNode)
        val pqvJson = JSONObject(V2rayConfigGenerator.generateJson(pqvNode!!, VpnRoutingSettings(), forDelayTest = false))
        val realityObj = pqvJson.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("realitySettings")
        assertTrue("mldsa65Verify must be emitted from pqv", realityObj.optString("mldsa65Verify").isNotBlank())

        val parsed2 = ConfigParser.parseSubscriptionContent(sub2Raw, 2L)
        assertEquals("Workers raw fallback must parse 8 servers", 8, parsed2.size)
        val fmNode = parsed2.firstOrNull { it.realitySettings.contains("fmb64=") }
        assertNotNull("Workers raw node with finalmask (fm) and cipherSuites (cs) must be parsed", fmNode)
        val fmJson = JSONObject(V2rayConfigGenerator.generateJson(fmNode!!, VpnRoutingSettings(enableFragment = true), forDelayTest = false))
        val proxyStream = fmJson.getJSONArray("outbounds").getJSONObject(0).getJSONObject("streamSettings")
        assertTrue("finalmask JSON must be emitted in streamSettings", proxyStream.has("finalmask"))
        assertTrue("cipherSuites must be emitted in tlsSettings", proxyStream.getJSONObject("tlsSettings").optString("cipherSuites").isNotBlank())
        assertFalse(
            "When finalmask is present on outbound, redundant dialerProxy='fragment' must not be injected",
            proxyStream.optJSONObject("sockopt")?.optString("dialerProxy") == "fragment"
        )

        val parsed3 = ConfigParser.parseSubscriptionContent(sub3Raw, 3L)
        assertEquals("Workers fragment JSON fallback must parse 12 CUSTOM profiles", 12, parsed3.size)
        val fragRuntime = JSONObject(V2rayConfigGenerator.generateJson(parsed3.first(), VpnRoutingSettings(localSocksPort = 10808), forDelayTest = false))
        val inbounds = fragRuntime.getJSONArray("inbounds")
        val port10808Inbounds = (0 until inbounds.length()).map { inbounds.getJSONObject(it) }.filter { it.optInt("port") == 10808 }
        assertEquals("CUSTOM mixed-in on port 10808 must deduplicate instead of colliding with duplicate 10808 inbound", 1, port10808Inbounds.size)
        assertEquals("mixed-in", port10808Inbounds.first().getString("tag"))

        val fragDelay = JSONObject(V2rayConfigGenerator.generateJson(parsed3.first(), VpnRoutingSettings(localSocksPort = 10808), forDelayTest = true))
        val delayRules = fragDelay.getJSONObject("routing").getJSONArray("rules")
        for (i in 0 until delayRules.length()) {
            val tags = delayRules.getJSONObject(i).optJSONArray("inboundTag")
            if (tags != null) {
                for (j in 0 until tags.length()) {
                    val t = tags.getString(j)
                    assertFalse("forDelayTest must strip removed inboundTag '$t'", t == "mixed-in" || t == "dns-in")
                }
            }
        }
    }

    @Test
    fun `repository seeds all 5 exclusive subscriptions with Tunnel 1 MoeinVenom 1st and پمپ نت محمد 2nd locked`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = AppDatabase.getDatabase(context)
        val repo = VpnRepository(db.serverDao(), db.subscriptionDao(), context)

        repo.ensureExclusiveSubscriptionsInitialized()

        val subs = db.subscriptionDao().getAllSubscriptions().first()
            .sortedBy { com.example.core.ExclusiveSubscriptions.displaySortPriority(it) }
        assertEquals(5, subs.size)
        assertEquals("سرور اختصاصی تانل ۱ MoeinVenom", subs[0].name)
        assertEquals("پمپ نت محمد", subs[1].name)
        assertTrue(subs[1].autoUpdate)
        subs.forEach { sub ->
            assertTrue(com.example.core.ExclusiveSubscriptions.isProtectedSubscription(sub))
            assertTrue(
                sub.name.startsWith("اختصاصی اپ") ||
                    sub.name.contains("تانل ۱ MoeinVenom") ||
                    sub.name == "پمپ نت محمد"
            )
            assertFalse(
                "Protected sub name must not contain external domain",
                sub.name.contains("sorcekade", true) ||
                    sub.name.contains("workers.dev", true) ||
                    sub.name.contains("speedur", true) ||
                    sub.name.contains("paroond", true)
            )
        }

        val servers = db.serverDao().getAllServersSnapshot()
        assertTrue("Exclusive subs should seed at least 50 fallback servers", servers.size >= 50)
        servers.forEach { srv ->
            assertTrue(
                srv.name.contains("اختصاصی اپ") ||
                    srv.name.contains("تانل ۱ MoeinVenom") ||
                    srv.name.contains("پمپ نت محمد")
            )
            assertFalse(
                "Sanitized name must not leak domains",
                srv.name.contains("abol", true) ||
                    srv.name.contains("workers.dev", true) ||
                    srv.name.contains("speedur", true) ||
                    srv.name.contains("paroond", true)
            )
        }

        // Verify delete, edit, duplicate are blocked on protected items including Tunnel 1 & پمپ نت محمد
        val tunnel1Sub = subs[0]
        val pompMohammadSub = subs[1]
        val firstServer = servers.first()
        repo.deleteSubscription(tunnel1Sub, deleteServers = true)
        repo.deleteSubscription(pompMohammadSub, deleteServers = true)
        assertEquals(5, db.subscriptionDao().getAllSubscriptions().first().size)

        val beforeMutationCount = servers.size
        repo.deleteServer(firstServer)
        repo.updateServer(firstServer.copy(name = "Hacked", server = "1.2.3.4"))
        repo.duplicateServer(firstServer)
        val afterMutationAttempt = db.serverDao().getAllServersSnapshot()
        assertEquals(beforeMutationCount, afterMutationAttempt.size)
        assertFalse(afterMutationAttempt.any { it.name == "Hacked" })
    }

    @Test
    fun `plain unencrypted VLESS uses loopback dokodemo bridge for Xray v26 and sanitized names distinguish links`() {
        val plainVlessWs = ServerConfig(
            name = "🇫🇷 France VIP",
            protocol = "VLESS",
            server = "france.sorcekade.ir",
            port = 8080,
            passwordOrUuid = "8df8327c-2564-4136-8c4f-bbdfd5acf255",
            securityMethod = "none",
            transport = "ws",
            tlsSettings = "none",
            wsPath = "/ws",
            wsHeaders = "france.sorcekade.ir"
        )
        assertTrue(V2rayConfigGenerator.needsPlainVlessLoopbackBridge(plainVlessWs))

        val vpnJson = JSONObject(V2rayConfigGenerator.generateJson(plainVlessWs, VpnRoutingSettings(), forDelayTest = false))
        val vnext = vpnJson.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("settings").getJSONArray("vnext").getJSONObject(0)
        assertEquals("127.0.0.1", vnext.getString("address"))
        val bridgePort = vnext.getInt("port")
        assertTrue(bridgePort in 1024..65535)

        val wsHost = vpnJson.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("streamSettings").getJSONObject("wsSettings")
            .getJSONObject("headers").getString("Host")
        assertEquals("france.sorcekade.ir", wsHost)

        val inbounds = vpnJson.getJSONArray("inbounds")
        val bridgeInbound = (0 until inbounds.length()).map { inbounds.getJSONObject(it) }
            .firstOrNull { it.optString("tag") == "vless-local-bridge" }
        assertNotNull("dokodemo-door bridge inbound must be generated for plain VLESS", bridgeInbound)
        assertEquals("dokodemo-door", bridgeInbound!!.getString("protocol"))
        assertEquals(bridgePort, bridgeInbound.getInt("port"))
        assertEquals("france.sorcekade.ir", bridgeInbound.getJSONObject("settings").getString("address"))
        assertEquals(8080, bridgeInbound.getJSONObject("settings").getInt("port"))

        val firstRule = vpnJson.getJSONObject("routing").getJSONArray("rules").getJSONObject(0)
        assertEquals("direct", firstRule.getString("outboundTag"))
        assertEquals("vless-local-bridge", firstRule.getJSONArray("inboundTag").getString(0))

        // Real Delay mode with ephemeral relay port also rewrites outbound target to 127.0.0.1
        val delayJson = JSONObject(
            V2rayConfigGenerator.generateJson(
                plainVlessWs,
                VpnRoutingSettings(),
                forDelayTest = true,
                plainVlessBridgePort = 23456
            )
        )
        val delayVnext = delayJson.getJSONArray("outbounds").getJSONObject(0)
            .getJSONObject("settings").getJSONArray("vnext").getJSONObject(0)
        assertEquals("127.0.0.1", delayVnext.getString("address"))
        assertEquals(23456, delayVnext.getInt("port"))

        // Verify sanitized names avoid BiDi numeric collision and distinguish Tunnel 1 + links 1/2/3 clearly
        val sanitized21 = com.example.core.ExclusiveSubscriptions.sanitizeProtectedServers(
            1,
            List(21) { plainVlessWs }
        )
        assertEquals("🇫🇷 اختصاصی اپ ۱ • سرور ۲۱", sanitized21[20].name)
        assertTrue(com.example.core.ExclusiveSubscriptions.isProtectedDisplayName(sanitized21[20].name, 1))

        val sanitizedTunnel = com.example.core.ExclusiveSubscriptions.sanitizeProtectedServers(
            4,
            listOf(plainVlessWs)
        )
        assertEquals("🇫🇷 سرور اختصاصی تانل ۱ MoeinVenom • سرور ۱", sanitizedTunnel[0].name)
        assertTrue(com.example.core.ExclusiveSubscriptions.isProtectedDisplayName(sanitizedTunnel[0].name, 4))

        val sanitizedPompMohammad = com.example.core.ExclusiveSubscriptions.sanitizeProtectedServers(
            5,
            listOf(plainVlessWs)
        )
        assertEquals("🇫🇷 پمپ نت محمد • سرور ۱", sanitizedPompMohammad[0].name)
        assertTrue(com.example.core.ExclusiveSubscriptions.isProtectedDisplayName(sanitizedPompMohammad[0].name, 5))

        assertEquals("تانل ۱ MoeinVenom", com.example.core.ExclusiveSubscriptions.SPECS[0].linkBadgeFa)
        assertEquals("پمپ نت محمد", com.example.core.ExclusiveSubscriptions.SPECS[1].linkBadgeFa)
        assertEquals("لینک اشتراک ۱", com.example.core.ExclusiveSubscriptions.SPECS[2].linkBadgeFa)
        assertEquals("لینک اشتراک ۲", com.example.core.ExclusiveSubscriptions.SPECS[3].linkBadgeFa)
        assertEquals("لینک اشتراک ۳", com.example.core.ExclusiveSubscriptions.SPECS[4].linkBadgeFa)
    }

    @Test
    fun `OwnerStatsScreen enforces PIN 787439, displays real telemetry, and saves Telegram handle`() {
        var savedHandle = ""
        composeRule.setContent {
            PompNetTheme {
                OwnerStatsScreen(
                    subscriptions = listOf(
                        Subscription(
                            id = 1L,
                            name = "سرور اختصاصی تانل ۱ MoeinVenom",
                            url = com.example.core.ExclusiveSubscriptions.SPECS.first().url
                        )
                    ),
                    allServers = listOf(
                        ServerConfig(
                            id = 1L,
                            name = "🇩🇪 سرور اختصاصی تانل ۱ MoeinVenom • سرور ۱",
                            protocol = "VLESS",
                            server = "speed.example",
                            port = 443,
                            lastLatency = 88L
                        )
                    ),
                    sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                    ownerTelemetry = OwnerTelemetryState(),
                    onSaveUserTelegramId = { savedHandle = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_stats_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_pin_input").performTextReplacement("123456")
        composeRule.onNodeWithTag("owner_unlock_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_pin_error").assertIsDisplayed()

        composeRule.onNodeWithTag("owner_pin_input").performTextReplacement("787439")
        composeRule.onNodeWithTag("owner_unlock_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_unlocked_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_unlocked_dashboard")
            .performScrollToNode(hasTestTag("owner_user_search_input"))
        composeRule.onNodeWithTag("owner_user_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_unlocked_dashboard")
            .performScrollToNode(hasTestTag("owner_saved_telegram_display"))
        composeRule.onNodeWithTag("owner_saved_telegram_display").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_unlocked_dashboard")
            .performScrollToNode(hasTestTag("owner_user_telegram_input"))
        composeRule.onNodeWithTag("owner_user_telegram_input").performTextReplacement("@test_owner")
        composeRule.onNodeWithTag("owner_save_telegram_btn").performClick()
        composeRule.waitForIdle()
        assertEquals("@test_owner", savedHandle)

        composeRule.onNodeWithTag("owner_unlocked_dashboard")
            .performScrollToNode(hasTestTag("owner_lock_button"))
        composeRule.onNodeWithTag("owner_lock_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("owner_pin_input").assertIsDisplayed()
    }

    @Test
    fun `AnimatedPompNavBar exposes OwnerStats next to Subscriptions and MainScreen shows MoeinVenom credit`() {
        var activeTab = NavTab.DASHBOARD
        composeRule.setContent {
            PompNetTheme {
                Scaffold(
                    bottomBar = {
                        AnimatedPompNavBar(
                            currentTab = activeTab,
                            onTabSelected = { activeTab = it }
                        )
                    }
                ) { innerPadding ->
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        MainScreen(
                            sessionState = VpnSessionState(status = VpnStatus.DISCONNECTED),
                            selectedServer = null,
                            onConnectRequested = {},
                            onDisconnectRequested = {},
                            onSelectServerClicked = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("moeinvenom_servers_credit_text", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_subscriptions").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_owner_stats").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(NavTab.OWNER_STATS, activeTab)
    }
}
