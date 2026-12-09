package com.example.freeconfig

import android.net.Uri
import android.util.Base64
import com.example.core.ConfigParser
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.V2rayConfigGenerator
import com.example.data.model.ServerConfig
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

/**
 * Strict validator & parser for POMP NET FREE CONFIG.
 * Supports URI schemes (vless/vmess/trojan/hy2/ss/wg/socks/http), Base64 subscriptions,
 * and standard Xray outbounds JSON / JSON arrays, while enforcing security hygiene
 * (no bogon targets, no unknown/executable payloads, no secret leakage, honest TUIC rejection).
 */
object FreeConfigParserAndValidator {

    private val SUPPORTED_PROTOCOLS = setOf(
        "VLESS", "VMESS", "TROJAN", "HYSTERIA2", "HYSTERIA",
        "SHADOWSOCKS", "WIREGUARD", "SOCKS", "HTTP", "CUSTOM"
    )

    private val BOGON_HOSTS = setOf(
        "127.0.0.1", "0.0.0.0", "localhost", "::1", "::", "localhost.localdomain"
    )

    private val INLINE_URI_REGEX = Regex(
        """(?i)(vless|vmess|trojan|hysteria2|hy2|ss|wireguard|wg|warp|tuic|socks|socks5)://[^\s<>"'`\]]+"""
    )

    /**
     * Enforces HTTPS for remote subscription feeds and rejects unsafe or local URLs.
     */
    fun isAllowedRemoteHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        return try {
            val uri = Uri.parse(trimmed)
            val host = uri.host?.trim()?.lowercase().orEmpty()
            host.isNotBlank() && !isBogonOrPrivateHost(host)
        } catch (_: Throwable) {
            false
        }
    }

    fun isBogonOrPrivateHost(host: String): Boolean {
        val clean = host.trim().removePrefix("[").removeSuffix("]").lowercase(Locale.US)
        if (clean.isBlank() || clean in BOGON_HOSTS) return true
        if (clean.startsWith("127.") || clean.startsWith("10.") || clean.startsWith("192.168.") || clean.startsWith("169.254.")) {
            return true
        }
        if (clean.startsWith("172.")) {
            val second = clean.removePrefix("172.").substringBefore('.').toIntOrNull()
            if (second != null && second in 16..31) return true
        }
        return false
    }

    /**
     * Never exposes credentials, UUIDs, or private keys in logs.
     */
    fun redactForLog(item: FreeConfigItem): String =
        "${item.protocol}://${item.server}:${item.port} (${item.origin.name})"

    fun redactUrlForLog(rawUrl: String): String {
        val withoutFrag = rawUrl.substringBefore("#")
        val scheme = withoutFrag.substringBefore("://", "https")
        val after = withoutFrag.substringAfter("://", withoutFrag)
        val hostPart = after.substringAfter("@").substringBefore("/").substringBefore("?")
        return "$scheme://$hostPart/***"
    }

    fun computeDedupKey(config: ServerConfig): String {
        val credHash = sha256Hex(config.passwordOrUuid.trim() + "|" + config.wsHeaders.trim().take(256)).take(16)
        return "${config.protocol.uppercase(Locale.US)}|${config.server.trim().lowercase(Locale.US)}|${config.port}|$credHash"
    }

    fun parseBatchInput(
        rawInput: String,
        origin: FreeConfigOrigin,
        sourceLabel: String,
        existingDedupKeys: Set<String> = emptySet(),
        nowMs: Long = System.currentTimeMillis(),
        maxParsedItems: Int = 180
    ): FreeConfigSubImportPreview {
        val safeCap = rawInput.trim().let { if (it.length > 600_000) it.substring(0, 600_000) else it }
        if (safeCap.isBlank()) {
            return FreeConfigSubImportPreview(emptyList(), 0, 0)
        }

        // Security check: reject suspicious executable/script markers immediately
        val lowerHead = safeCap.take(512).lowercase(Locale.US)
        if (lowerHead.contains("<script") || lowerHead.startsWith("dex\n") || lowerHead.startsWith("pk\u0003\u0004")) {
            return FreeConfigSubImportPreview(emptyList(), 0, 1)
        }

        val parsedItems = mutableListOf<FreeConfigItem>()
        var rejectedCount = 0

        // 1. JSON array or object (Xray JSON / wrapper {"configs":[...]})
        if ((safeCap.startsWith("{") && safeCap.endsWith("}")) ||
            (safeCap.startsWith("[") && safeCap.endsWith("]"))
        ) {
            val jsonCandidates = extractFromJsonPayload(safeCap)
            if (jsonCandidates.isNotEmpty()) {
                for (candidate in jsonCandidates) {
                    if (parsedItems.size >= maxParsedItems) break
                    val converted = buildItemFromServerOrRaw(candidate, origin, sourceLabel, nowMs)
                    if (converted != null) parsedItems.add(converted) else rejectedCount++
                }
            } else {
                rejectedCount++
            }
        } else {
            // 2. Plain text lines or Base64 subscription blob
            val decodedText = maybeDecodeBase64Subscription(safeCap)
            val candidateLines = extractCandidateEntries(decodedText, limit = maxParsedItems * 2)

            if (candidateLines.isEmpty()) {
                // Attempt fallback parser from ConfigParser
                val fallbackList = ConfigParser.parseSubscriptionContent(decodedText, 0L)
                if (fallbackList.isEmpty()) {
                    rejectedCount++
                } else {
                    for (srv in fallbackList) {
                        if (parsedItems.size >= maxParsedItems) break
                        val item = toFreeConfigItem(srv, ConfigParser.toUri(srv), origin, sourceLabel, nowMs)
                        if (item != null) parsedItems.add(item) else rejectedCount++
                    }
                }
            } else {
                for (entry in candidateLines) {
                    if (parsedItems.size >= maxParsedItems) break
                    val item = parseSingleEntry(entry, origin, sourceLabel, nowMs)
                    if (item != null) parsedItems.add(item) else rejectedCount++
                }
            }
        }

        val seenKeys = existingDedupKeys.toMutableSet()
        val uniqueItems = mutableListOf<FreeConfigItem>()
        var skippedDuplicates = 0
        for (item in parsedItems) {
            if (seenKeys.add(item.dedupKey)) {
                uniqueItems.add(item)
            } else {
                skippedDuplicates++
            }
        }

        return FreeConfigSubImportPreview(
            items = uniqueItems,
            skippedDuplicates = skippedDuplicates,
            rejectedInvalidCount = rejectedCount
        )
    }

    private fun extractCandidateEntries(text: String, limit: Int = 360): List<String> {
        val out = LinkedHashSet<String>()
        if (text.contains("[Interface]") && text.contains("[Peer]")) {
            out.add(text)
            return out.toList()
        }
        for (line in text.lineSequence()) {
            if (out.size >= limit) break
            val t = ConfigParser.decodeHtmlUriEntities(line.trim())
            if (t.isNotEmpty() && !t.startsWith("#") && !t.startsWith("//")) {
                val matches = INLINE_URI_REGEX.findAll(t)
                for (m in matches) {
                    out.add(m.value.trimEnd('.', ',', ';', ')'))
                    if (out.size >= limit) break
                }
            }
        }
        return out.toList()
    }

    private fun extractFromJsonPayload(rawJson: String): List<Any> {
        val results = mutableListOf<Any>()
        try {
            if (rawJson.startsWith("[")) {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val elem = arr.get(i)
                    when (elem) {
                        is String -> results.add(elem)
                        is JSONObject -> results.add(elem.toString())
                    }
                }
                return results
            }
            val obj = JSONObject(rawJson)
            if (obj.has("outbounds")) {
                results.add(obj.toString())
                return results
            }
            for (key in listOf("configs", "servers", "data", "links", "items")) {
                val arr = obj.optJSONArray(key) ?: continue
                for (i in 0 until arr.length()) {
                    val elem = arr.opt(i) ?: continue
                    when (elem) {
                        is String -> results.add(elem)
                        is JSONObject -> results.add(elem.toString())
                    }
                }
            }
        } catch (_: Throwable) {
            return emptyList()
        }
        return results
    }

    private fun buildItemFromServerOrRaw(
        candidate: Any,
        origin: FreeConfigOrigin,
        sourceLabel: String,
        nowMs: Long
    ): FreeConfigItem? {
        val rawStr = candidate.toString().trim()
        if (rawStr.isBlank()) return null
        if (rawStr.startsWith("{")) {
            if (!isSafeCustomXrayJson(rawStr)) return null
            val srv = ConfigParser.parse(rawStr) ?: return null
            return toFreeConfigItem(srv, rawStr, origin, sourceLabel, nowMs)
        }
        return parseSingleEntry(rawStr, origin, sourceLabel, nowMs)
    }

    internal fun isSafeCustomXrayJson(rawJson: String): Boolean {
        return try {
            val root = JSONObject(rawJson)
            val outbounds = root.optJSONArray("outbounds") ?: return false
            if (outbounds.length() == 0) return false
            for (i in 0 until outbounds.length()) {
                val ob = outbounds.optJSONObject(i) ?: continue
                val proto = ob.optString("protocol", "").lowercase(Locale.US)
                if (proto == "freedom") {
                    val settings = ob.optJSONObject("settings")
                    if (settings != null && (settings.has("fragment") || settings.has("noises"))) {
                        return true
                    }
                }
                if (proto in setOf("vless", "vmess", "trojan", "shadowsocks", "wireguard", "hysteria", "socks", "http")) {
                    val settings = ob.optJSONObject("settings")
                    val scalarAddr = settings?.opt("address")?.let { if (it is String) it else null }
                    val wgEndpointHost = if (proto == "wireguard") {
                        settings?.optJSONArray("peers")?.optJSONObject(0)?.optString("endpoint")
                            ?.trim()
                            ?.let { ep ->
                                when {
                                    ep.startsWith("[") && ep.contains("]:") -> ep.substringBefore("]:").removePrefix("[")
                                    ep.contains(":") -> ep.substringBeforeLast(":")
                                    else -> ep
                                }
                            }
                    } else null
                    val host = settings?.optJSONArray("vnext")?.optJSONObject(0)?.optString("address")?.takeIf { it.isNotBlank() }
                        ?: settings?.optJSONArray("servers")?.optJSONObject(0)?.optString("address")?.takeIf { it.isNotBlank() }
                        ?: wgEndpointHost?.takeIf { it.isNotBlank() }
                        ?: scalarAddr?.takeIf { it.isNotBlank() }
                        ?: ""
                    if (host.isNotBlank() && isBogonOrPrivateHost(host)) {
                        return false
                    }
                    return true
                }
            }
            false
        } catch (_: Throwable) {
            false
        }
    }

    private fun parseSingleEntry(
        entry: String,
        origin: FreeConfigOrigin,
        sourceLabel: String,
        nowMs: Long
    ): FreeConfigItem? {
        val trimmed = entry.trim()
        if (trimmed.isBlank()) return null

        // Honestly detect TUIC and flag as unsupported rather than dropping silently or faking support
        if (trimmed.startsWith("tuic://", ignoreCase = true)) {
            return parseUnsupportedTuicForAudit(trimmed, origin, sourceLabel, nowMs)
        }

        val parsed = ConfigParser.parse(trimmed) ?: return null
        return toFreeConfigItem(parsed, trimmed, origin, sourceLabel, nowMs)
    }

    private fun parseUnsupportedTuicForAudit(
        rawUri: String,
        origin: FreeConfigOrigin,
        sourceLabel: String,
        nowMs: Long
    ): FreeConfigItem? {
        return try {
            val uri = Uri.parse(rawUri)
            val host = uri.host?.trim().orEmpty()
            val port = if (uri.port > 0) uri.port else 443
            if (host.isBlank() || isBogonOrPrivateHost(host)) return null
            val remark = uri.fragment?.takeIf { it.isNotBlank() } ?: "TUIC $host:$port"
            val countryCode = NetworkDiagnosticsUtil.inferCountryCode(remark, host)
            val (flag, countryFa) = NetworkDiagnosticsUtil.resolveFlagAndCountryFa(remark, host)
            val dummyServer = ServerConfig(
                name = remark,
                protocol = "TUIC",
                server = host,
                port = port,
                passwordOrUuid = uri.userInfo.orEmpty()
            )
            val key = computeDedupKey(dummyServer)
            FreeConfigItem(
                id = "fc_${sha256Hex(key).take(14)}",
                name = remark,
                protocol = "TUIC",
                server = host,
                port = port,
                countryCode = countryCode,
                countryNameFa = if (countryCode == "INT") "نامشخص" else countryFa,
                flagEmoji = flag,
                origin = origin,
                sourceLabel = sourceLabel,
                rawPayload = rawUri,
                serverConfig = dummyServer,
                isEnabled = false,
                isSupportedByCore = false,
                unsupportedReason = "پروتکل TUIC در هسته فعلی Xray-core v26 پشتیبانی نمی‌شود",
                dedupKey = key,
                addedAtMs = nowMs
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun toFreeConfigItem(
        srv: ServerConfig,
        rawPayload: String,
        origin: FreeConfigOrigin,
        sourceLabel: String,
        nowMs: Long = System.currentTimeMillis()
    ): FreeConfigItem? {
        val proto = srv.protocol.trim().uppercase(Locale.US)
        if (proto == "OPENVPN" || proto == "TUIC") {
            return null
        }
        if (proto !in SUPPORTED_PROTOCOLS) return null
        if (proto != "CUSTOM" && isBogonOrPrivateHost(srv.server)) return null
        if (V2rayConfigGenerator.validateServerConfig(srv) != null) return null

        // Enforce Xray v26 security: VLESS raw TCP unencrypted on public hosts fails at runtime
        if (proto == "VLESS") {
            val sec = srv.tlsSettings.ifBlank { "none" }.lowercase(Locale.US)
            val net = srv.transport.ifBlank { "tcp" }.lowercase(Locale.US)
            val enc = srv.securityMethod.ifBlank { "none" }.lowercase(Locale.US)
            if (sec == "none" && net == "tcp" && (enc == "auto" || enc == "none")) return null
            if (sec == "reality" && srv.publicKey.isBlank()) return null
        }

        val cleanName = "MoeinVenom & PompNet • $proto Node"
        val countryCode = NetworkDiagnosticsUtil.inferCountryCode(srv.name, srv.server)
        val (flag, resolvedCountryFa) = NetworkDiagnosticsUtil.resolveFlagAndCountryFa(srv.name, srv.server)
        val countryLabelFa = if (countryCode == "INT") "نامشخص" else resolvedCountryFa
        val key = computeDedupKey(srv)
        val id = "fc_${sha256Hex(key).take(14)}"

        val safeSrv = srv.copy(
            name = cleanName,
            id = 0L,
            subscriptionId = null,
            isSelected = false
        )

        return FreeConfigItem(
            id = id,
            name = cleanName,
            protocol = proto,
            server = srv.server.trim(),
            port = srv.port,
            countryCode = countryCode,
            countryNameFa = countryLabelFa,
            flagEmoji = flag,
            origin = origin,
            sourceLabel = "MoeinVenom & PompNet",
            rawPayload = rawPayload.ifBlank { ConfigParser.toUri(safeSrv) },
            serverConfig = safeSrv,
            isEnabled = true,
            isSupportedByCore = true,
            pingMs = srv.lastLatency,
            addedAtMs = nowMs,
            dedupKey = key
        )
    }

    private fun maybeDecodeBase64Subscription(text: String): String {
        val trimmed = text.trim()
        val nonComment = trimmed.lines()
            .filterNot { it.trim().startsWith("#") || it.trim().startsWith("//") }
            .joinToString("\n")
            .trim()
        if (nonComment.contains("://") || nonComment.startsWith("{") || nonComment.startsWith("[")) {
            return nonComment
        }
        return try {
            val padded = nonComment.replace("\n", "").replace("\r", "").replace(" ", "")
            val decoded = String(Base64.decode(padded, Base64.DEFAULT), Charsets.UTF_8)
            if (decoded.contains("://") || decoded.startsWith("{") || decoded.startsWith("[")) decoded else nonComment
        } catch (_: Throwable) {
            nonComment
        }
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
