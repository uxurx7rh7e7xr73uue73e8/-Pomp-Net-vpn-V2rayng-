package com.example

import com.example.core.ConfigParser
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VpnConfigUnitTest {

    @Test
    fun testVlessRealityParsing() {
        val vlessUrl = "vless://98765432-1234-1234-1234-1234567890ab@pompnet.server.com:443?type=tcp&security=reality&pbk=1234567890abcdef&sid=123456&sni=microsoft.com&flow=xtls-rprx-vision#PompNet%20Reality"
        val server = ConfigParser.parse(vlessUrl)

        assertNotNull(server)
        assertEquals("VLESS", server!!.protocol)
        assertEquals("pompnet.server.com", server.server)
        assertEquals(443, server.port)
        assertEquals("98765432-1234-1234-1234-1234567890ab", server.passwordOrUuid)
        assertEquals("reality", server.tlsSettings)
        assertEquals("microsoft.com", server.sni)
        assertEquals("1234567890abcdef", server.publicKey)
        assertEquals("123456", server.shortId)
        assertEquals("xtls-rprx-vision", server.flow)
    }

    @Test
    fun testV2rayJsonGeneration() {
        val server = ServerConfig(
            name = "Test VLESS",
            protocol = "VLESS",
            server = "vpn.example.com",
            port = 443,
            passwordOrUuid = "11111111-2222-3333-4444-555555555555",
            transport = "ws",
            tlsSettings = "tls",
            sni = "cdn.example.com",
            wsPath = "/graphql"
        )
        val settings = VpnRoutingSettings()
        val json = V2rayConfigGenerator.generateJson(server, settings)

        assertTrue(json.contains("\"protocol\": \"vless\""))
        assertTrue(json.contains("\"network\": \"ws\""))
        assertTrue(json.contains("\"security\": \"tls\""))
        assertTrue(json.contains("\"serverName\": \"cdn.example.com\""))
        assertTrue(json.contains("\"path\"") && json.contains("graphql"))
    }

    @Test
    fun testTrojanParsing() {
        val trojanUrl = "trojan://secretpassword@trojan.pompnet.org:443?security=tls&sni=trojan.pompnet.org&type=tcp#PompNet%20Trojan"
        val server = ConfigParser.parse(trojanUrl)

        assertNotNull(server)
        assertEquals("TROJAN", server!!.protocol)
        assertEquals("trojan.pompnet.org", server.server)
        assertEquals(443, server.port)
        assertEquals("secretpassword", server.passwordOrUuid)
        assertEquals("tls", server.tlsSettings)
    }

    @Test
    fun testSerializationRoundTrip() {
        val original = ServerConfig(
            name = "Direct Server",
            protocol = "VLESS",
            server = "1.2.3.4",
            port = 8443,
            passwordOrUuid = "abcd-1234",
            transport = "tcp",
            tlsSettings = "none"
        )
        val uri = ConfigParser.toUri(original)
        val parsed = ConfigParser.parse(uri)

        assertNotNull(parsed)
        assertEquals(original.protocol, parsed!!.protocol)
        assertEquals(original.server, parsed.server)
        assertEquals(original.port, parsed.port)
        assertEquals(original.passwordOrUuid, parsed.passwordOrUuid)
    }
}
