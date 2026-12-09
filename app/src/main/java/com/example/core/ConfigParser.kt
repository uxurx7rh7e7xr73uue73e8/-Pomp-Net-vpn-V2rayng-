package com.example.core

import android.net.Uri
import android.util.Base64
import com.example.data.model.ServerConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object ConfigParser {

    internal fun decodeHtmlUriEntities(raw: String): String {
        if (!raw.contains("&")) return raw
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
    }

    fun parse(rawUri: String): ServerConfig? {
        val rawTrimmed = rawUri.trim()
        if (rawTrimmed.isEmpty()) return null
        val trimmed = if (rawTrimmed.startsWith("{")) rawTrimmed else decodeHtmlUriEntities(rawTrimmed)
        return try {
            when {
                trimmed.startsWith("{") && trimmed.endsWith("}") -> parseCustomJson(trimmed)
                trimmed.startsWith("vless://", ignoreCase = true) -> parseVless(trimmed)
                trimmed.startsWith("vmess://", ignoreCase = true) -> parseVmess(trimmed)
                trimmed.startsWith("trojan://", ignoreCase = true) -> parseTrojan(trimmed)
                trimmed.startsWith("hysteria2://", ignoreCase = true) || trimmed.startsWith("hy2://", ignoreCase = true) -> parseHysteria2(trimmed)
                trimmed.startsWith("ss://", ignoreCase = true) -> parseShadowsocks(trimmed)
                trimmed.startsWith("socks://", ignoreCase = true) || trimmed.startsWith("socks5://", ignoreCase = true) -> parseSocks(trimmed)
                trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> {
                    val parsedHttpUri = Uri.parse(trimmed)
                    val hasCredentials = !parsedHttpUri.userInfo.isNullOrBlank()
                    val hasExplicitPort = parsedHttpUri.port in 1..65535
                    val pathClean = parsedHttpUri.path.orEmpty()
                    val isLikelySubscriptionUrl = !hasCredentials &&
                        (!parsedHttpUri.query.isNullOrBlank() || (pathClean.isNotBlank() && pathClean != "/"))
                    when {
                        hasCredentials && (trimmed.contains(".pages.dev") || trimmed.contains(".workers.dev") || trimmed.contains(".up.railway.app") || trimmed.contains("cloudflare")) ->
                            parseWebTunnelUrl(trimmed) ?: parseHttp(trimmed)
                        hasCredentials || (hasExplicitPort && !isLikelySubscriptionUrl) ->
                            parseHttp(trimmed)
                        else -> null
                    }
                }
                trimmed.startsWith("warp://", ignoreCase = true) || trimmed.startsWith("cf://", ignoreCase = true) -> parseCloudflareWarp(trimmed)
                trimmed.startsWith("railway://", ignoreCase = true) -> parseRailway(trimmed)
                trimmed.startsWith("wireguard://", ignoreCase = true) || trimmed.startsWith("wg://", ignoreCase = true) || trimmed.contains("[Interface]") -> parseWireguard(trimmed)
                trimmed.startsWith("openvpn://", ignoreCase = true) || (trimmed.contains("remote ") && trimmed.contains("client")) -> parseOpenVpn(trimmed)
                else -> null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseCustomJson(rawJson: String): ServerConfig? {
        return try {
            val root = JSONObject(rawJson)
            val outbounds = root.optJSONArray("outbounds")
            if (outbounds == null || outbounds.length() == 0) return null

            var displayServer = "custom.xray.json"
            var displayPort = 443
            var detectedProto = "CUSTOM"

            for (i in 0 until outbounds.length()) {
                val ob = outbounds.optJSONObject(i) ?: continue
                val p = ob.optString("protocol", "").lowercase()
                if (p !in setOf("freedom", "blackhole", "dns", "")) {
                    detectedProto = "CUSTOM"
                    val settings = ob.optJSONObject("settings")
                    val vnext = settings?.optJSONArray("vnext")?.optJSONObject(0)
                    val servers = settings?.optJSONArray("servers")?.optJSONObject(0)
                    val wgPeerEndpoint = if (p == "wireguard") {
                        settings?.optJSONArray("peers")?.optJSONObject(0)?.optString("endpoint")
                    } else null
                    val wgSplit = wgPeerEndpoint?.trim()?.takeIf { it.isNotBlank() }?.let { ep ->
                        if (ep.startsWith("[") && ep.contains("]:")) {
                            ep.substringBefore("]:").removePrefix("[") to ep.substringAfter("]:").toIntOrNull()
                        } else if (ep.contains(":")) {
                            ep.substringBeforeLast(":") to ep.substringAfterLast(":").toIntOrNull()
                        } else {
                            ep to null
                        }
                    }
                    val scalarAddr = settings?.opt("address")?.let { if (it is String) it else null }
                    val host = vnext?.optString("address")?.takeIf { it.isNotBlank() }
                        ?: servers?.optString("address")?.takeIf { it.isNotBlank() }
                        ?: wgSplit?.first?.takeIf { it.isNotBlank() }
                        ?: scalarAddr?.takeIf { it.isNotBlank() }
                    val port = vnext?.optInt("port", 0)?.takeIf { it > 0 }
                        ?: servers?.optInt("port", 0)?.takeIf { it > 0 }
                        ?: wgSplit?.second?.takeIf { it > 0 }
                        ?: settings?.optInt("port", 0)?.takeIf { it > 0 }
                    if (!host.isNullOrBlank()) displayServer = host
                    if (port != null) displayPort = port
                    break
                }
            }

            val remarks = root.optString("remarks", "").ifBlank {
                "Custom JSON ($displayServer)"
            }

            ServerConfig(
                name = remarks,
                protocol = detectedProto,
                server = displayServer,
                port = displayPort,
                passwordOrUuid = "custom-json",
                transport = "custom",
                tlsSettings = "custom",
                wsHeaders = root.toString() // Full Xray JSON stored intact
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseHysteria2(raw: String): ServerConfig? {
        val normalized = if (raw.startsWith("hy2://", ignoreCase = true)) {
            "hysteria2://" + raw.substring(6)
        } else {
            raw
        }
        val uri = Uri.parse(normalized)
        val password = decodeUrl(uri.userInfo ?: "")
        val host = uri.host ?: return null
        val port = if (uri.port > 0) uri.port else 443
        val queryParams = parseQueryParams(uri)
        val remark = uri.fragment?.let { decodeUrl(it) }?.ifBlank { null } ?: "Hysteria2 $host:$port"

        val sni = queryParams["sni"] ?: queryParams["peer"] ?: host
        val obfs = queryParams["obfs"] ?: ""
        val obfsPassword = queryParams["obfs-password"] ?: ""
        val mport = queryParams["mport"] ?: ""
        val alpn = queryParams["alpn"]?.let { decodeUrl(it) }?.ifBlank { "h3" } ?: "h3"
        val pinSha256 = queryParams["pinsha256"] ?: ""
        val explicitInsecure = queryParams["insecure"]
            ?: queryParams["allowinsecure"]
            ?: queryParams["allow_insecure"]
            ?: queryParams["allow-insecure"]
            ?: queryParams["skip-cert-verify"]
        val insecure = when {
            explicitInsecure != null -> if (explicitInsecure.equals("true", true) || explicitInsecure == "1") "1" else "0"
            pinSha256.isBlank() -> "1"
            else -> "0"
        }
        val fp = queryParams["fp"] ?: ""

        val extraMeta = buildExtraMeta(
            fp = fp,
            spx = "",
            alpn = alpn,
            allowInsecure = insecure,
            pinSha256 = pinSha256
        )

        return ServerConfig(
            name = remark,
            protocol = "HYSTERIA2",
            server = host,
            port = port,
            passwordOrUuid = password,
            transport = "hysteria",
            tlsSettings = "tls",
            realitySettings = extraMeta,
            sni = sni,
            wsPath = mport,
            wsHeaders = obfsPassword,
            networkType = obfs
        )
    }

    private fun parseCloudflareWarp(raw: String): ServerConfig? {
        val clean = raw.replaceFirst(Regex("^(warp|cf)://", RegexOption.IGNORE_CASE), "wireguard://")
        val parsed = parseWireguard(clean)
        return parsed?.copy(
            name = "⚡ Cloudflare WARP (${parsed.server})",
            protocol = "WIREGUARD"
        )
    }

    private fun parseRailway(raw: String): ServerConfig? {
        val clean = raw.replaceFirst(Regex("^railway://", RegexOption.IGNORE_CASE), "trojan://")
        val parsed = parseTrojan(clean) ?: parseVless(raw.replaceFirst(Regex("^railway://", RegexOption.IGNORE_CASE), "vless://"))
        return parsed?.copy(
            name = "🚂 Railway Cloud (${parsed.server})"
        )
    }

    private fun parseWebTunnelUrl(raw: String): ServerConfig? {
        return try {
            val uri = Uri.parse(raw)
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            val userId = uri.userInfo?.trim()?.takeIf { it.isNotBlank() } ?: return null
            val port = if (uri.port > 0) uri.port else (if (uri.scheme?.lowercase() == "https") 443 else 80)
            val path = uri.path?.ifBlank { "/" } ?: "/"
            val isRailway = host.contains("railway.app")
            val isCloudflare = host.contains("pages.dev") || host.contains("workers.dev") || host.contains("cloudflare")
            val remark = uri.fragment?.let { decodeUrl(it) }?.ifBlank { null } ?: when {
                isRailway -> "Railway ($host)"
                isCloudflare -> "Cloudflare Edge ($host)"
                else -> "Web Tunnel ($host)"
            }

            ServerConfig(
                name = remark,
                protocol = "VLESS",
                server = host,
                port = port,
                passwordOrUuid = userId,
                transport = "ws",
                tlsSettings = if (port == 443 || uri.scheme?.lowercase() == "https") "tls" else "none",
                sni = host,
                wsPath = path
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun parseWireguard(raw: String): ServerConfig? {
        if (raw.contains("[Interface]") && raw.contains("[Peer]")) {
            var privateKey = ""
            var endpoint = ""
            var port = 51820
            var publicKey = ""
            var address = "172.16.0.2/32"
            var mtu = "1420"
            var reserved = ""
            var psk = ""

            raw.lines().forEach { line ->
                val parts = line.split("=", limit = 2).map { it.trim() }
                if (parts.size == 2) {
                    when (parts[0].lowercase()) {
                        "privatekey" -> privateKey = parts[1]
                        "publickey" -> publicKey = parts[1]
                        "presharedkey" -> psk = parts[1]
                        "mtu" -> mtu = parts[1]
                        "reserved" -> reserved = parts[1]
                        "endpoint" -> {
                            val ep = parts[1]
                            if (ep.startsWith("[")) {
                                endpoint = ep.substringAfter("[").substringBefore("]")
                                port = ep.substringAfter("]").removePrefix(":").toIntOrNull() ?: 51820
                            } else {
                                val epParts = ep.split(":")
                                endpoint = epParts[0]
                                port = epParts.getOrNull(1)?.toIntOrNull() ?: 51820
                            }
                        }
                        "address" -> address = parts[1]
                    }
                }
            }
            if (endpoint.isEmpty()) endpoint = "engage.cloudflareclient.com"
            val extra = buildExtraMeta(mtu = mtu, reserved = reserved, psk = psk)
            return ServerConfig(
                name = "⚡ WireGuard ($endpoint)",
                protocol = "WIREGUARD",
                server = endpoint,
                port = port,
                passwordOrUuid = privateKey,
                publicKey = publicKey,
                transport = "udp",
                wsPath = address,
                realitySettings = extra
            )
        }

        val clean = if (raw.startsWith("wg://", ignoreCase = true)) {
            "wireguard://" + raw.substring(5)
        } else raw

        val uri = Uri.parse(clean)
        val privateKey = decodeUrl(uri.userInfo ?: "")
        val host = uri.host ?: "engage.cloudflareclient.com"
        val port = if (uri.port > 0) uri.port else 2408
        val queryParams = parseQueryParams(uri)
        val pubKey = queryParams["public_key"] ?: queryParams["publickey"] ?: queryParams["pubkey"] ?: ""
        val address = queryParams["address"] ?: "172.16.0.2/32"
        val mtu = queryParams["mtu"] ?: "1420"
        val reserved = queryParams["reserved"] ?: ""
        val psk = queryParams["presharedkey"] ?: ""
        val remark = uri.fragment?.let { decodeUrl(it) }?.ifBlank { null } ?: "⚡ WireGuard $host:$port"

        val extra = buildExtraMeta(mtu = mtu, reserved = reserved, psk = psk)

        return ServerConfig(
            name = remark,
            protocol = "WIREGUARD",
            server = host,
            port = port,
            passwordOrUuid = privateKey,
            publicKey = pubKey,
            transport = "udp",
            wsPath = address,
            realitySettings = extra
        )
    }

    private fun parseOpenVpn(raw: String): ServerConfig? {
        if (raw.contains("remote ") || raw.contains("client")) {
            var remoteHost = "vpn.openvpn.net"
            var remotePort = 1194
            var proto = "udp"

            raw.lines().forEach { line ->
                val tokens = line.trim().split("\\s+".toRegex())
                if (tokens.isNotEmpty()) {
                    if (tokens[0].equals("remote", true) && tokens.size >= 2) {
                        remoteHost = tokens[1]
                        remotePort = tokens.getOrNull(2)?.toIntOrNull() ?: 1194
                    } else if (tokens[0].equals("proto", true) && tokens.size >= 2) {
                        proto = tokens[1].lowercase()
                    }
                }
            }
            return ServerConfig(
                name = "🛡️ OpenVPN ($remoteHost:$remotePort)",
                protocol = "OPENVPN",
                server = remoteHost,
                port = remotePort,
                transport = proto,
                passwordOrUuid = raw
            )
        }

        val uri = Uri.parse(raw)
        val host = uri.host ?: "openvpn.server.net"
        val port = if (uri.port > 0) uri.port else 1194
        val queryParams = parseQueryParams(uri)
        val proto = queryParams["proto"] ?: "udp"
        val remark = uri.fragment?.let { decodeUrl(it) } ?: "🛡️ OpenVPN $host:$port"

        return ServerConfig(
            name = remark,
            protocol = "OPENVPN",
            server = host,
            port = port,
            transport = proto,
            passwordOrUuid = raw
        )
    }

    fun parseSubscriptionContent(content: String, subscriptionId: Long): List<ServerConfig> {
        val results = mutableListOf<ServerConfig>()
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return results

        // Handle JSON arrays of configs or single full Xray JSON config
        if (trimmed.startsWith("{")) {
            parseCustomJson(trimmed)?.let {
                results.add(it.copy(subscriptionId = if (subscriptionId > 0) subscriptionId else null))
                return results
            }
        } else if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            try {
                val arr = JSONArray(trimmed)
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    parseCustomJson(item.toString())?.let {
                        results.add(it.copy(subscriptionId = if (subscriptionId > 0) subscriptionId else null))
                    }
                }
                if (results.isNotEmpty()) return results
            } catch (_: Exception) {}
        }

        val textToProcess = if (trimmed.contains("://") || trimmed.contains("[Interface]")) {
            trimmed
        } else {
            decodeBase64Flexible(trimmed) ?: trimmed
        }

        if (textToProcess.contains("[Interface]") && textToProcess.contains("[Peer]")) {
            parseWireguard(textToProcess)?.let {
                results.add(it.copy(subscriptionId = if (subscriptionId > 0) subscriptionId else null))
                return results
            }
        }

        var parsedLines = 0
        textToProcess.lineSequence().forEach { line ->
            if (results.size >= 400 || parsedLines >= 1500) return@forEach
            val cleanLine = decodeHtmlUriEntities(line.trim())
            if (cleanLine.isNotEmpty() && !cleanLine.startsWith("#")) {
                parsedLines++
                val parsed = parse(cleanLine)
                if (parsed != null && !(parsed.server in setOf("127.0.0.1", "0.0.0.0") && parsed.port in 1..10)) {
                    results.add(parsed.copy(subscriptionId = if (subscriptionId > 0) subscriptionId else null))
                }
            }
        }
        return results
    }

    private fun parseVless(uriStr: String): ServerConfig? {
        val uri = Uri.parse(uriStr)
        val userInfo = uri.userInfo ?: uri.host ?: return null
        val host = uri.host?.removePrefix("[")?.removeSuffix("]") ?: ""
        if (host.isBlank()) return null
        val port = if (uri.port in 1..65535) uri.port else 443

        val queryParams = parseQueryParams(uri)
        val remark = uri.fragment?.let { decodeUrl(it) }?.ifBlank { null } ?: "VLESS $host:$port"

        val pbk = queryParams["pbk"] ?: queryParams["publickey"] ?: ""
        val sid = queryParams["sid"] ?: queryParams["shortid"] ?: ""
        val transport = queryParams["type"] ?: queryParams["net"] ?: queryParams["network"] ?: "tcp"
        val rawSecurity = queryParams["security"]?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val security = rawSecurity ?: when {
            pbk.isNotBlank() -> "reality"
            port in setOf(443, 2053, 2083, 2087, 2096, 8443) -> "tls"
            !queryParams["alpn"].isNullOrBlank() ||
                !queryParams["fp"].isNullOrBlank() ||
                !queryParams["fingerprint"].isNullOrBlank() -> "tls"
            else -> "none"
        }
        val encryption = queryParams["encryption"]?.trim()?.takeIf { it.isNotBlank() } ?: "auto"
        val sni = queryParams["sni"] ?: queryParams["peer"] ?: queryParams["host"] ?: ""
        val headerHost = queryParams["host"] ?: queryParams["authority"] ?: ""
        val flow = queryParams["flow"] ?: ""
        val wsPath = queryParams["path"]?.let { decodeUrl(it) } ?: "/"
        val grpcService = queryParams["servicename"] ?: queryParams["service"] ?: ""
        val headerType = queryParams["headertype"] ?: queryParams["mode"] ?: transport

        val fmRaw = queryParams["fm"]?.let { decodeUrl(it) }?.trim().orEmpty()
        val fmB64 = if (fmRaw.startsWith("{")) ExclusiveSubscriptions.encodeFinalmaskBase64(fmRaw) else ""
        val extraMeta = buildExtraMeta(
            fp = queryParams["fp"] ?: queryParams["fingerprint"] ?: "",
            spx = queryParams["spx"]?.let { decodeUrl(it) } ?: "",
            alpn = queryParams["alpn"]?.let { decodeUrl(it) } ?: "",
            allowInsecure = queryParams["allowinsecure"] ?: queryParams["insecure"] ?: "",
            pqv = queryParams["pqv"]?.trim() ?: "",
            cs = queryParams["cs"]?.let { decodeUrl(it) }?.trim() ?: "",
            fmB64 = fmB64
        )

        return ServerConfig(
            name = remark,
            protocol = "VLESS",
            server = host,
            port = port,
            passwordOrUuid = userInfo,
            securityMethod = encryption,
            transport = transport,
            tlsSettings = security,
            realitySettings = extraMeta,
            sni = sni,
            publicKey = pbk,
            shortId = sid,
            flow = flow,
            wsPath = wsPath,
            wsHeaders = headerHost,
            grpcServiceName = grpcService,
            networkType = headerType
        )
    }

    private fun parseVmess(uriStr: String): ServerConfig? {
        val afterScheme = uriStr.substringAfter("vmess://", "").trim()
        val base64Payload = afterScheme.substringBefore("#").trim()
        val fragmentRemark = afterScheme.substringAfter("#", "").takeIf { it.isNotBlank() }?.let { decodeUrl(it) }
        val jsonStr = decodeBase64Flexible(base64Payload) ?: return null
        val obj = JSONObject(jsonStr)

        val remark = fragmentRemark?.takeIf { it.isNotBlank() } ?: obj.optString("ps", "").ifBlank { "VMess Server" }
        val add = obj.optString("add", "").trim().removePrefix("[").removeSuffix("]")
        if (add.isBlank()) return null
        val port = obj.optString("port", "443").toIntOrNull()?.takeIf { it in 1..65535 }
            ?: obj.optInt("port", 443).takeIf { it in 1..65535 } ?: 443
        val id = obj.optString("id", "").trim()
        val aid = obj.optString("aid", "0").toIntOrNull() ?: obj.optInt("aid", 0)
        val scy = obj.optString("scy", "auto").ifBlank { "auto" }
        val net = obj.optString("net", "tcp").ifBlank { "tcp" }
        val type = obj.optString("type", "none").ifBlank { "none" }
        val host = obj.optString("host", "")
        val path = obj.optString("path", "")
        val tls = obj.optString("tls", "none")
        val sni = obj.optString("sni", "").ifBlank { host }
        val fp = obj.optString("fp", "")
        val alpn = obj.optString("alpn", "")
        val allowInsecure = obj.optString("allowInsecure", obj.optString("insecure", ""))
        val extraMeta = buildExtraMeta(fp = fp, spx = "", alpn = alpn, allowInsecure = allowInsecure)

        return ServerConfig(
            name = remark,
            protocol = "VMESS",
            server = add,
            port = port,
            passwordOrUuid = id,
            alterId = aid,
            securityMethod = scy,
            transport = net,
            tlsSettings = if (tls.equals("tls", true)) "tls" else "none",
            realitySettings = extraMeta,
            sni = sni,
            wsPath = path,
            wsHeaders = host,
            grpcServiceName = if (net.equals("grpc", true)) path else "",
            networkType = type
        )
    }

    private fun parseTrojan(uriStr: String): ServerConfig? {
        val uri = Uri.parse(uriStr)
        val password = decodeUrl(uri.userInfo ?: "")
        val host = uri.host?.removePrefix("[")?.removeSuffix("]") ?: ""
        if (host.isBlank()) return null
        val port = if (uri.port in 1..65535) uri.port else 443

        val queryParams = parseQueryParams(uri)
        val remark = uri.fragment?.let { decodeUrl(it) }?.ifBlank { null } ?: "Trojan $host:$port"
        val sni = queryParams["sni"] ?: queryParams["peer"] ?: queryParams["host"] ?: host
        val headerHost = queryParams["host"] ?: queryParams["authority"] ?: ""
        val security = queryParams["security"] ?: "tls"
        val transport = queryParams["type"] ?: queryParams["net"] ?: queryParams["network"] ?: "tcp"
        val wsPath = queryParams["path"]?.let { decodeUrl(it) } ?: "/"
        val grpcService = queryParams["servicename"] ?: queryParams["service"] ?: ""
        val headerType = queryParams["headertype"] ?: queryParams["mode"] ?: transport

        val fmRaw = queryParams["fm"]?.let { decodeUrl(it) }?.trim().orEmpty()
        val fmB64 = if (fmRaw.startsWith("{")) ExclusiveSubscriptions.encodeFinalmaskBase64(fmRaw) else ""
        val extraMeta = buildExtraMeta(
            fp = queryParams["fp"] ?: queryParams["fingerprint"] ?: "",
            spx = queryParams["spx"]?.let { decodeUrl(it) } ?: "",
            alpn = queryParams["alpn"]?.let { decodeUrl(it) } ?: "",
            allowInsecure = queryParams["allowinsecure"] ?: queryParams["insecure"] ?: "",
            cs = queryParams["cs"]?.let { decodeUrl(it) }?.trim() ?: "",
            fmB64 = fmB64
        )

        return ServerConfig(
            name = remark,
            protocol = "TROJAN",
            server = host,
            port = port,
            passwordOrUuid = password,
            transport = transport,
            tlsSettings = security,
            realitySettings = extraMeta,
            sni = sni,
            wsPath = wsPath,
            wsHeaders = headerHost,
            grpcServiceName = grpcService,
            networkType = headerType
        )
    }

    private fun parseShadowsocks(uriStr: String): ServerConfig? {
        val uri = Uri.parse(uriStr)
        val remark = uri.fragment?.let { decodeUrl(it) }?.ifBlank { null } ?: "Shadowsocks"
        var userInfo = uri.userInfo
        var host = uri.host?.removePrefix("[")?.removeSuffix("]") ?: ""
        var port = uri.port

        if (userInfo == null || host.isBlank()) {
            val authority = uriStr.substringAfter("ss://").substringBefore("#").substringBefore("?")
            val decodedAuth = decodeBase64Flexible(authority)
            if (decodedAuth != null && decodedAuth.contains("@")) {
                userInfo = decodedAuth.substringBeforeLast("@")
                val hostPort = decodedAuth.substringAfterLast("@").trim()
                if (hostPort.startsWith("[")) {
                    host = hostPort.substringAfter("[").substringBefore("]")
                    port = hostPort.substringAfter("]").removePrefix(":").toIntOrNull() ?: 8388
                } else {
                    val lastColon = hostPort.lastIndexOf(':')
                    if (lastColon > 0) {
                        host = hostPort.substring(0, lastColon)
                        port = hostPort.substring(lastColon + 1).toIntOrNull() ?: 8388
                    } else {
                        host = hostPort
                    }
                }
            }
        }
        if (host.isBlank()) return null

        var method = "aes-256-gcm"
        var password = ""
        if (userInfo != null) {
            val parts = userInfo.split(":", limit = 2)
            if (parts.size == 2) {
                method = decodeUrl(parts[0])
                password = decodeUrl(parts[1])
            } else {
                val decoded = decodeBase64Flexible(userInfo)
                if (decoded != null && decoded.contains(":")) {
                    val subParts = decoded.split(":", limit = 2)
                    method = subParts[0]
                    password = subParts[1]
                } else {
                    password = userInfo
                }
            }
        }

        return ServerConfig(
            name = remark,
            protocol = "SHADOWSOCKS",
            server = host,
            port = if (port in 1..65535) port else 8388,
            passwordOrUuid = password,
            securityMethod = method,
            transport = "tcp"
        )
    }

    private fun parseSocks(uriStr: String): ServerConfig? {
        val uri = Uri.parse(uriStr)
        val userInfo = uri.userInfo ?: ""
        val host = uri.host?.removePrefix("[")?.removeSuffix("]") ?: ""
        if (host.isBlank()) return null
        val port = if (uri.port in 1..65535) uri.port else 1080
        val remark = uri.fragment?.let { decodeUrl(it) }?.ifBlank { null } ?: "SOCKS $host:$port"

        return ServerConfig(
            name = remark,
            protocol = "SOCKS",
            server = host,
            port = port,
            passwordOrUuid = userInfo,
            transport = "tcp"
        )
    }

    private fun parseHttp(uriStr: String): ServerConfig? {
        val uri = Uri.parse(uriStr)
        val userInfo = uri.userInfo ?: ""
        val host = uri.host?.removePrefix("[")?.removeSuffix("]") ?: ""
        if (host.isBlank()) return null
        val port = if (uri.port in 1..65535) uri.port else 8080
        val remark = uri.fragment?.let { decodeUrl(it) }?.ifBlank { null } ?: "HTTP Proxy $host:$port"

        return ServerConfig(
            name = remark,
            protocol = "HTTP",
            server = host,
            port = port,
            passwordOrUuid = userInfo,
            transport = "tcp"
        )
    }

    fun toUri(config: ServerConfig): String {
        val encodedName = URLEncoder.encode(config.name, "UTF-8")
        val meta = parseExtraMetaMap(config.realitySettings)
        return when (config.protocol.uppercase()) {
            "CUSTOM" -> config.wsHeaders.ifBlank { "{}" }
            "HYSTERIA2" -> {
                val params = mutableListOf<String>()
                if (config.sni.isNotBlank()) params.add("sni=${URLEncoder.encode(config.sni, "UTF-8")}")
                meta["alpn"]?.takeIf { it.isNotBlank() }?.let { params.add("alpn=${URLEncoder.encode(it, "UTF-8")}") }
                meta["allowinsecure"]?.takeIf { it.isNotBlank() }?.let { params.add("insecure=$it") }
                if (config.networkType.isNotBlank() && config.wsHeaders.isNotBlank()) {
                    params.add("obfs=${config.networkType}")
                    params.add("obfs-password=${URLEncoder.encode(config.wsHeaders, "UTF-8")}")
                }
                if (config.wsPath.isNotBlank()) params.add("mport=${URLEncoder.encode(config.wsPath, "UTF-8")}")
                meta["pinsha256"]?.takeIf { it.isNotBlank() }?.let { params.add("pinSHA256=${URLEncoder.encode(it, "UTF-8")}") }
                val query = if (params.isNotEmpty()) "?" + params.joinToString("&") else ""
                "hy2://${URLEncoder.encode(config.passwordOrUuid, "UTF-8")}@${config.server}:${config.port}$query#$encodedName"
            }
            "WIREGUARD" -> {
                val params = mutableListOf<String>()
                if (config.publicKey.isNotBlank()) params.add("publickey=${URLEncoder.encode(config.publicKey, "UTF-8")}")
                if (config.wsPath.isNotBlank()) params.add("address=${URLEncoder.encode(config.wsPath, "UTF-8")}")
                meta["mtu"]?.takeIf { it.isNotBlank() }?.let { params.add("mtu=$it") }
                meta["reserved"]?.takeIf { it.isNotBlank() }?.let { params.add("reserved=${URLEncoder.encode(it, "UTF-8")}") }
                meta["psk"]?.takeIf { it.isNotBlank() }?.let { params.add("presharedkey=${URLEncoder.encode(it, "UTF-8")}") }
                val query = if (params.isNotEmpty()) "?" + params.joinToString("&") else ""
                "wireguard://${URLEncoder.encode(config.passwordOrUuid, "UTF-8")}@${config.server}:${config.port}$query#$encodedName"
            }
            "VLESS" -> {
                val params = mutableListOf<String>()
                params.add("type=${config.transport}")
                params.add("security=${config.tlsSettings}")
                if (config.transport.equals("tcp", true) && config.networkType.equals("http", true)) {
                    params.add("headerType=http")
                } else if ((config.transport.equals("grpc", true) || config.transport.equals("xhttp", true)) &&
                    config.networkType.isNotBlank() &&
                    !config.networkType.equals(config.transport, true)
                ) {
                    params.add("mode=${URLEncoder.encode(config.networkType, "UTF-8")}")
                }
                val enc = config.securityMethod.trim()
                if (enc.isNotEmpty() && !enc.equals("auto", true) && !enc.equals("none", true)) {
                    params.add("encryption=${URLEncoder.encode(enc, "UTF-8")}")
                }
                if (config.sni.isNotEmpty()) params.add("sni=${config.sni}")
                if (config.wsHeaders.isNotEmpty()) params.add("host=${URLEncoder.encode(config.wsHeaders, "UTF-8")}")
                if (config.publicKey.isNotEmpty()) params.add("pbk=${config.publicKey}")
                if (config.shortId.isNotEmpty()) params.add("sid=${config.shortId}")
                if (config.flow.isNotEmpty()) params.add("flow=${config.flow}")
                if (config.wsPath.isNotEmpty()) params.add("path=${URLEncoder.encode(config.wsPath, "UTF-8")}")
                if (config.grpcServiceName.isNotEmpty()) params.add("serviceName=${config.grpcServiceName}")
                meta["fp"]?.takeIf { it.isNotBlank() }?.let { params.add("fp=$it") }
                meta["spx"]?.takeIf { it.isNotBlank() }?.let { params.add("spx=${URLEncoder.encode(it, "UTF-8")}") }
                meta["alpn"]?.takeIf { it.isNotBlank() }?.let { params.add("alpn=${URLEncoder.encode(it, "UTF-8")}") }
                meta["pqv"]?.takeIf { it.isNotBlank() }?.let { params.add("pqv=${URLEncoder.encode(it, "UTF-8")}") }
                meta["cs"]?.takeIf { it.isNotBlank() }?.let { params.add("cs=${URLEncoder.encode(it, "UTF-8")}") }
                meta["fmb64"]?.takeIf { it.isNotBlank() }?.let { encodedFm ->
                    ExclusiveSubscriptions.decodeFinalmaskBase64(encodedFm)?.let { fmJson ->
                        params.add("fm=${URLEncoder.encode(fmJson, "UTF-8")}")
                    }
                }
                val query = if (params.isNotEmpty()) "?" + params.joinToString("&") else ""
                "vless://${config.passwordOrUuid}@${config.server}:${config.port}$query#$encodedName"
            }
            "VMESS" -> {
                val obj = JSONObject()
                obj.put("v", "2")
                obj.put("ps", config.name)
                obj.put("add", config.server)
                obj.put("port", config.port)
                obj.put("id", config.passwordOrUuid)
                obj.put("aid", config.alterId)
                obj.put("scy", config.securityMethod.ifBlank { "auto" })
                obj.put("net", config.transport)
                obj.put("type", config.networkType.ifBlank { "none" })
                obj.put("host", config.wsHeaders.ifBlank { config.sni })
                obj.put("path", config.wsPath)
                obj.put("tls", if (config.tlsSettings.equals("tls", true)) "tls" else "none")
                obj.put("sni", config.sni)
                meta["fp"]?.takeIf { it.isNotBlank() }?.let { obj.put("fp", it) }
                meta["alpn"]?.takeIf { it.isNotBlank() }?.let { obj.put("alpn", it) }
                val jsonStr = obj.toString()
                val encoded = Base64.encodeToString(jsonStr.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                "vmess://$encoded"
            }
            "TROJAN" -> {
                val params = mutableListOf<String>()
                params.add("security=${config.tlsSettings}")
                if (config.sni.isNotEmpty()) params.add("sni=${config.sni}")
                if (config.wsHeaders.isNotEmpty()) params.add("host=${URLEncoder.encode(config.wsHeaders, "UTF-8")}")
                params.add("type=${config.transport}")
                if (config.transport.equals("tcp", true) && config.networkType.equals("http", true)) {
                    params.add("headerType=http")
                }
                if (config.wsPath.isNotEmpty() && config.wsPath != "/") params.add("path=${URLEncoder.encode(config.wsPath, "UTF-8")}")
                if (config.grpcServiceName.isNotEmpty()) params.add("serviceName=${config.grpcServiceName}")
                meta["fp"]?.takeIf { it.isNotBlank() }?.let { params.add("fp=$it") }
                meta["alpn"]?.takeIf { it.isNotBlank() }?.let { params.add("alpn=${URLEncoder.encode(it, "UTF-8")}") }
                meta["cs"]?.takeIf { it.isNotBlank() }?.let { params.add("cs=${URLEncoder.encode(it, "UTF-8")}") }
                meta["fmb64"]?.takeIf { it.isNotBlank() }?.let { encodedFm ->
                    ExclusiveSubscriptions.decodeFinalmaskBase64(encodedFm)?.let { fmJson ->
                        params.add("fm=${URLEncoder.encode(fmJson, "UTF-8")}")
                    }
                }
                val query = if (params.isNotEmpty()) "?" + params.joinToString("&") else ""
                "trojan://${config.passwordOrUuid}@${config.server}:${config.port}$query#$encodedName"
            }
            "SHADOWSOCKS" -> {
                val auth = "${config.securityMethod}:${config.passwordOrUuid}@${config.server}:${config.port}"
                val encoded = Base64.encodeToString(auth.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                "ss://$encoded#$encodedName"
            }
            "SOCKS" -> "socks://${config.passwordOrUuid}@${config.server}:${config.port}#$encodedName"
            "HTTP" -> "http://${config.passwordOrUuid}@${config.server}:${config.port}#$encodedName"
            else -> "${config.protocol.lowercase()}://${config.server}:${config.port}#$encodedName"
        }
    }

    private fun buildExtraMeta(
        fp: String = "",
        spx: String = "",
        alpn: String = "",
        allowInsecure: String = "",
        pinSha256: String = "",
        mtu: String = "",
        reserved: String = "",
        psk: String = "",
        pqv: String = "",
        cs: String = "",
        fmB64: String = ""
    ): String {
        val parts = mutableListOf<String>()
        if (fp.isNotBlank()) parts.add("fp=$fp")
        if (spx.isNotBlank()) parts.add("spx=$spx")
        if (alpn.isNotBlank()) parts.add("alpn=$alpn")
        if (allowInsecure.isNotBlank()) parts.add("allowInsecure=$allowInsecure")
        if (pinSha256.isNotBlank()) parts.add("pinSha256=$pinSha256")
        if (mtu.isNotBlank()) parts.add("mtu=$mtu")
        if (reserved.isNotBlank()) parts.add("reserved=$reserved")
        if (psk.isNotBlank()) parts.add("psk=$psk")
        if (pqv.isNotBlank()) parts.add("pqv=$pqv")
        if (cs.isNotBlank()) parts.add("cs=$cs")
        if (fmB64.isNotBlank()) parts.add("fmb64=$fmB64")
        return parts.joinToString(";")
    }

    fun parseExtraMetaMap(metaStr: String): Map<String, String> {
        if (metaStr.isBlank()) return emptyMap()
        val map = mutableMapOf<String, String>()
        metaStr.split(";").forEach { token ->
            val idx = token.indexOf('=')
            if (idx > 0) {
                map[token.substring(0, idx).trim().lowercase()] = token.substring(idx + 1).trim()
            }
        }
        return map
    }

    private fun parseQueryParams(uri: Uri): Map<String, String> {
        val map = mutableMapOf<String, String>()
        try {
            uri.queryParameterNames.forEach { name ->
                val value = uri.getQueryParameter(name)
                if (value != null) {
                    map[name.lowercase()] = value
                }
            }
        } catch (e: Exception) {
            val query = uri.query ?: ""
            query.split("&").forEach { pair ->
                val parts = pair.split("=", limit = 2)
                if (parts.size == 2) {
                    map[parts[0].lowercase()] = decodeUrl(parts[1])
                }
            }
        }
        return map
    }

    fun decodeBase64Flexible(input: String): String? {
        val cleaned = input.trim().replace("\n", "").replace("\r", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val standard = cleaned.replace('-', '+').replace('_', '/')
        val padded = when (standard.length % 4) {
            2 -> "$standard=="
            3 -> "$standard="
            else -> standard
        }
        return try {
            val bytes = Base64.decode(padded, Base64.DEFAULT)
            String(bytes, StandardCharsets.UTF_8)
        } catch (_: Exception) {
            try {
                val bytes = Base64.decode(cleaned, Base64.URL_SAFE or Base64.NO_PADDING)
                String(bytes, StandardCharsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun decodeUrl(str: String): String {
        return try {
            URLDecoder.decode(str, "UTF-8")
        } catch (e: Exception) {
            str
        }
    }
}
