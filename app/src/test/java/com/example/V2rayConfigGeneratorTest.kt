package com.example

import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class V2rayConfigGeneratorTest {

    private val sampleVlessServer = ServerConfig(
        id = 1L,
        name = "Test VLESS Reality",
        protocol = "VLESS",
        server = "198.51.100.10",
        port = 443,
        passwordOrUuid = "11111111-2222-3333-4444-555555555555",
        transport = "tcp",
        tlsSettings = "reality",
        sni = "www.cloudflare.com",
        publicKey = "samplePublicKey",
        shortId = "abcd"
    )

    @Test
    fun `default config excludes localhost dns and includes dns-out rule`() {
        val jsonStr = V2rayConfigGenerator.generateJson(
            config = sampleVlessServer,
            settings = VpnRoutingSettings(),
            forDelayTest = false
        )
        val root = JSONObject(jsonStr)
        val dnsServers = root.getJSONObject("dns").getJSONArray("servers")
        val dnsList = (0 until dnsServers.length()).map { dnsServers.getString(it) }
        assertFalse(dnsList.contains("localhost"))
        assertFalse(dnsList.contains("127.0.0.1"))
        assertTrue(dnsList.contains("1.1.1.1"))

        val outbounds = root.getJSONArray("outbounds")
        val tags = (0 until outbounds.length()).map { outbounds.getJSONObject(it).getString("tag") }
        assertTrue(tags.contains("dns-out"))

        val socksInbound = root.getJSONArray("inbounds").getJSONObject(0)
        assertEquals("127.0.0.1", socksInbound.getString("listen"))
    }

    @Test
    fun `allowLanConnection and FakeDNS configure 0_0_0_0 listener and fakedns pool`() {
        val settings = VpnRoutingSettings(
            allowLanConnection = true,
            enableFakeDns = true,
            enableLocalDns = true,
            enableMux = true,
            muxConcurrency = 16
        )
        val jsonStr = V2rayConfigGenerator.generateJson(
            config = sampleVlessServer,
            settings = settings,
            forDelayTest = false
        )
        val root = JSONObject(jsonStr)

        // FakeDNS pool + dns entry + sniffing destOverride
        assertTrue(root.has("fakedns"))
        val dnsServers = root.getJSONObject("dns").getJSONArray("servers")
        assertEquals("fakedns", dnsServers.getString(0))

        // LAN sharing 0.0.0.0 listener
        val inbounds = root.getJSONArray("inbounds")
        assertEquals("0.0.0.0", inbounds.getJSONObject(0).getString("listen"))
        assertEquals("0.0.0.0", inbounds.getJSONObject(1).getString("listen"))

        // Mux enabled on VLESS TCP
        val proxyOutbound = root.getJSONArray("outbounds").getJSONObject(0)
        val mux = proxyOutbound.getJSONObject("mux")
        assertTrue(mux.getBoolean("enabled"))
        assertEquals(16, mux.getInt("concurrency"))
    }
}
