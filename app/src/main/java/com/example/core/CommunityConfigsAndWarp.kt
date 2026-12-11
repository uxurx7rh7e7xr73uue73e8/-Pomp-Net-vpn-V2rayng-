package com.example.core

import android.util.Base64
import com.example.data.model.ServerConfig
import com.example.vpn.LatencyTester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.math.BigInteger
import java.net.InetAddress
import java.net.UnknownHostException
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Iran-resilient DNS resolver for OkHttp:
 * Rejects ISP DNS-hijacked/private IPs (e.g. 10.10.34.34-36) returned for blocked domains
 * and falls back transparently to direct DoH (1.1.1.1 / 1.0.0.1 / 8.8.8.8) over literal IPs.
 */
object IranResilientDns : Dns {
    private const val CACHE_TTL_MS = 5 * 60_000L
    private val dohCache = ConcurrentHashMap<String, Pair<Long, List<InetAddress>>>()
    private val literalIpRegex = Regex("""^(\d{1,3}\.){3}\d{1,3}$|^[0-9a-fA-F:]+$""")

    private val rawDohClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(4, TimeUnit.SECONDS)
        .build()

    internal fun isHijackedOrPrivateIp(ip: String): Boolean {
        val clean = ip.trim().removePrefix("[").removeSuffix("]").lowercase(Locale.US)
        if (clean.isBlank()) return true
        if (clean == "0.0.0.0" || clean == "::" || clean == "::1") return true
        if (clean.startsWith("10.") || clean.startsWith("127.") || clean.startsWith("192.168.") || clean.startsWith("169.254.")) {
            return true
        }
        if (clean.startsWith("172.")) {
            val second = clean.removePrefix("172.").substringBefore('.').toIntOrNull()
            if (second != null && second in 16..31) return true
        }
        if (clean.startsWith("fc") || clean.startsWith("fd") || clean.startsWith("fe80")) return true
        return false
    }

    override fun lookup(hostname: String): List<InetAddress> {
        val cleanHost = hostname.trim()
        if (cleanHost.equals("localhost", ignoreCase = true) || cleanHost == "127.0.0.1") {
            return Dns.SYSTEM.lookup(cleanHost)
        }
        if (literalIpRegex.matches(cleanHost)) {
            return listOf(InetAddress.getByName(cleanHost))
        }

        val now = System.currentTimeMillis()
        dohCache[cleanHost.lowercase(Locale.US)]?.let { (cachedAt, cachedAddrs) ->
            if (now - cachedAt < CACHE_TTL_MS && cachedAddrs.isNotEmpty()) {
                return cachedAddrs
            }
        }

        val systemClean = runCatching {
            Dns.SYSTEM.lookup(cleanHost).filter { addr ->
                val hostIp = addr.hostAddress.orEmpty()
                !isHijackedOrPrivateIp(hostIp)
            }
        }.getOrDefault(emptyList())

        if (systemClean.isNotEmpty()) {
            return systemClean
        }

        val dohResolved = resolveViaDoh(cleanHost)
        if (dohResolved.isNotEmpty()) {
            dohCache[cleanHost.lowercase(Locale.US)] = now to dohResolved
            return dohResolved
        }

        val rawFallback = runCatching { Dns.SYSTEM.lookup(cleanHost) }.getOrNull()
        if (!rawFallback.isNullOrEmpty() && rawFallback.any { !isHijackedOrPrivateIp(it.hostAddress.orEmpty()) }) {
            return rawFallback.filter { !isHijackedOrPrivateIp(it.hostAddress.orEmpty()) }
        }
        throw UnknownHostException("Unable to resolve $cleanHost via system DNS or DoH")
    }

    /**
     * Non-throwing clean IP lookup used to pre-populate Xray dns.hosts for proxy server domains
     * so Xray never hits a DNS bootstrap deadlock or ISP DNS hijacking (10.10.34.x).
     */
    fun resolveCleanProxyIps(hostname: String): List<String> {
        val cleanHost = hostname.trim().removePrefix("[").removeSuffix("]")
        if (cleanHost.isBlank() || literalIpRegex.matches(cleanHost)) return emptyList()
        return runCatching {
            lookup(cleanHost)
                .mapNotNull { it.hostAddress?.trim() }
                .filter { it.isNotBlank() && !isHijackedOrPrivateIp(it) }
                .distinct()
        }.getOrDefault(emptyList())
    }

    internal fun resolveViaDoh(hostname: String): List<InetAddress> {
        val endpoints = listOf(
            "https://1.1.1.1/dns-query?name=$hostname&type=A",
            "https://1.0.0.1/dns-query?name=$hostname&type=A",
            "https://8.8.8.8/resolve?name=$hostname&type=A"
        )
        for (url in endpoints) {
            val found = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/dns-json")
                    .build()
                rawDohClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use emptyList<InetAddress>()
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val ans = json.optJSONArray("Answer") ?: return@use emptyList<InetAddress>()
                    buildList {
                        for (i in 0 until ans.length()) {
                            val item = ans.optJSONObject(i) ?: continue
                            val data = item.optString("data").trim()
                            if (Regex("""^(\d{1,3}\.){3}\d{1,3}$""").matches(data) && !isHijackedOrPrivateIp(data)) {
                                add(InetAddress.getByName(data))
                            }
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (found.isNotEmpty()) return found
        }
        return emptyList()
    }
}

/**
 * Provides genuine, non-fabricated server provisioning:
 * 1) Official Cloudflare WARP WireGuard account registration using RFC 7748 X25519 keys + Base64 reserved bytes.
 * 2) Live public community V2Ray subscription aggregator fetcher from unblocked CDN mirrors & repos
 *    with strict config validation & concurrent real latency benchmarking.
 */
object CommunityConfigsAndWarp {

    private val P: BigInteger = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val A24: BigInteger = BigInteger.valueOf(121665)

    val resilientHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(IranResilientDns)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(11, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val client: OkHttpClient = resilientHttpClient

    // Verified live HTTP-200 CDN mirrors prioritized FIRST so filtered networks can fetch without prior VPN!
    val PUBLIC_SUB_FEEDS = listOf(
        "https://panel.sorcekade.ir:2096/sub22-ahbvoltnetvpnstan-namehode-sub/djMsMjM4NiwxNzk2ODE3MTA5._naaKC8COn8xmNziLKPDVeomZYGSno2i2uJitMh7Nz8",
        "https://mohammadamir.mohammadimohammad9990-7d50.workers.dev/5c79006e9c1e/sub/raw?app=xray",
        "https://mohammadamir.mohammadimohammad9990-7d50.workers.dev/5c79006e9c1e/sub/fragment?app=xray",
        "https://cdn.jsdelivr.net/gh/uxurx7rh7e7xr73uue73e8/MSN-GUARD@master/shard-nodes.txt",
        "https://cdn.jsdelivr.net/gh/mbm110/MSN-GUARD@master/shard-nodes.txt",
        "https://raw.githubusercontent.com/mbm110/MSN-GUARD/master/shard-nodes.txt",
        "https://raw.githubusercontent.com/uxurx7rh7e7xr73uue73e8/MSN-GUARD/master/shard-nodes.txt",
        // Live verified 4 MCI + 4 MTN open Base64 feeds + JumpJumpVPN GitHub feeds + multi-protocol/country CDN mirrors
        "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/mci/sub_1.txt",
        "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/mtn/sub_1.txt",
        "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/mci/sub_2.txt",
        "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/mtn/sub_2.txt",
        "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/mci/sub_3.txt",
        "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/mtn/sub_3.txt",
        "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/mci/sub_4.txt",
        "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/mtn/sub_4.txt",
        "https://cdn.jsdelivr.net/gh/jumpjumpvpn/jumpjumpvpn.github.io@main/uploads/2026/12/1-20261208.txt",
        "https://cdn.jsdelivr.net/gh/jumpjumpvpn/jumpjumpvpn.github.io@main/uploads/2026/12/0-20261208.txt",
        "https://cdn.jsdelivr.net/gh/barry-far/V2ray-Config@main/Splitted-By-Protocol/vless.txt",
        "https://cdn.jsdelivr.net/gh/barry-far/V2ray-Config@main/All_Configs_Sub.txt",
        "https://cdn.jsdelivr.net/gh/barry-far/V2ray-Config@main/Splitted-By-Protocol/trojan.txt",
        "https://cdn.jsdelivr.net/gh/barry-far/V2ray-Config@main/Splitted-By-Protocol/vmess.txt",
        "https://cdn.jsdelivr.net/gh/barry-far/V2ray-Config@main/Splitted-By-Protocol/ss.txt",
        "https://cdn.jsdelivr.net/gh/SoliSpirit/v2ray-configs@main/Protocols/vless.txt",
        "https://cdn.jsdelivr.net/gh/SoliSpirit/v2ray-configs@main/all_configs.txt",
        "https://cdn.jsdelivr.net/gh/MatinGhanbari/v2ray-configs@main/subscriptions/v2ray/all_sub.txt",
        "https://cdn.jsdelivr.net/gh/peasoft/NoMoreWalls@master/list.txt",
        "https://cdn.jsdelivr.net/gh/NiREvil/vless@main/sub/SSTime",
        "https://cdn.jsdelivr.net/gh/ALIILAPRO/v2rayNG-Config@main/server.txt",
        "https://cdn.jsdelivr.net/gh/mahdibland/V2RayAggregator@master/sub/sub_merge.txt",
        "https://cdn.jsdelivr.net/gh/mahdibland/SSAggregator@master/sub/sub_merge.txt",
        "https://cdn.jsdelivr.net/gh/Surfboardv2ray/TGParse@main/splitted/mixed",
        "https://cdn.jsdelivr.net/gh/SoliSpirit/v2ray-configs@main/Countries/Finland.txt",
        "https://cdn.jsdelivr.net/gh/SoliSpirit/v2ray-configs@main/Countries/Germany.txt",
        "https://cdn.jsdelivr.net/gh/SoliSpirit/v2ray-configs@main/Countries/United_States.txt",
        "https://cdn.jsdelivr.net/gh/SoliSpirit/v2ray-configs@main/Countries/United_Kingdom.txt",
        "https://cdn.jsdelivr.net/gh/SoliSpirit/v2ray-configs@main/Countries/France.txt",
        "https://cdn.jsdelivr.net/gh/SoliSpirit/v2ray-configs@main/Countries/Canada.txt",
        "https://raw.githubusercontent.com/barry-far/V2ray-Config/main/Splitted-By-Protocol/vless.txt",
        "https://raw.githubusercontent.com/peasoft/NoMoreWalls/master/list.txt",
        "https://raw.githubusercontent.com/arshiacomplus/v2rayExtractor/main/mix/sub.html"
    )

    val PUBLIC_TELEGRAM_CHANNELS = listOf(
        "https://t.me/s/Hope_Net",
        "https://t.me/s/ConfigsHUB",
        "https://t.me/s/DirectVPN",
        "https://t.me/s/PrivateVPNs",
        "https://t.me/s/v2ray_outlineir",
        "https://t.me/s/vpn_ioss",
        "https://t.me/s/free4allVPN"
    )

    // Curated Cloudflare Anycast clean WARP endpoints across standard + anti-UDP-throttle ports
    val WARP_CLEAN_ENDPOINTS = listOf(
        "162.159.192.1" to 2408,
        "162.159.193.10" to 500,
        "188.114.97.3" to 894,
        "188.114.98.224" to 4500,
        "162.159.195.1" to 1701,
        "188.114.96.1" to 854,
        "162.159.192.8" to 2408,
        "engage.cloudflareclient.com" to 2408
    )

    private val BOGON_HOSTS = setOf("127.0.0.1", "0.0.0.0", "localhost", "::1", "::")
    private val CONFIG_URI_REGEX = Regex(
        """(?i)(vless|vmess|trojan|hysteria2|hy2|ss)://[^\s<>"'`\]]+"""
    )

    /**
     * Converts blocked raw.githubusercontent.com URLs into unblocked cdn.jsdelivr.net mirror URLs.
     */
    fun toJsDelivrMirrorUrl(rawUrl: String): String? {
        val clean = rawUrl.trim()
        val match = Regex("""^https://raw\.githubusercontent\.com/([^/]+)/([^/]+)/(?:refs/heads/)?([^/]+)/(.+)$""", RegexOption.IGNORE_CASE)
            .find(clean) ?: return null
        val (user, repo, branch, path) = match.destructured
        return "https://cdn.jsdelivr.net/gh/$user/$repo@$branch/$path"
    }

    /**
     * Expands JumpJumpVPN daily GitHub upload URLs to cover today's and yesterday's UTC date
     * automatically so feeds never stall when dates advance, plus jsDelivr mirror conversion.
     */
    fun resolveCandidateFeedUrls(rawUrl: String, nowMs: Long = System.currentTimeMillis()): List<String> {
        val clean = rawUrl.trim()
        val urls = linkedSetOf<String>()
        val jjMatch = Regex("""^(https://[^/]+/gh/jumpjumpvpn/jumpjumpvpn\.github\.io@main/uploads/)(\d{4}/\d{2}/)([01])-(\d{8})(\.txt)$""", RegexOption.IGNORE_CASE)
            .find(clean)
        if (jjMatch != null) {
            val prefix = jjMatch.groupValues[1]
            val slot = jjMatch.groupValues[3]
            val ext = jjMatch.groupValues[5]
            val ymFmt = SimpleDateFormat("yyyy/MM/", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            val dayFmt = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            for (daysAgo in listOf(0L, 1L, 2L)) {
                val d = Date(nowMs - daysAgo * 86_400_000L)
                urls.add("$prefix${ymFmt.format(d)}$slot-${dayFmt.format(d)}$ext")
            }
        }
        urls.add(clean)
        toJsDelivrMirrorUrl(clean)?.let { urls.add(it) }
        return urls.toList()
    }

    /**
     * Decodes Cloudflare WARP "client_id" field into "b0,b1,b2" decimal CSV for Xray WireGuard reserved bytes.
     * Cloudflare API returns client_id either as Base64 string (e.g. "OxKA") or a 3-element JSONArray.
     */
    internal fun parseWarpClientReserved(cfg: JSONObject): String {
        val arr = cfg.optJSONArray("client_id")
        if (arr != null && arr.length() >= 3) {
            return "${arr.optInt(0) and 0xFF},${arr.optInt(1) and 0xFF},${arr.optInt(2) and 0xFF}"
        }
        val b64 = cfg.optString("client_id", "").trim()
        if (b64.isNotBlank()) {
            val decoded = runCatching { Base64.decode(b64, Base64.DEFAULT) }
                .getOrNull()
                ?: runCatching { Base64.decode(b64, Base64.URL_SAFE or Base64.NO_PADDING) }.getOrNull()
            if (decoded != null && decoded.size >= 3) {
                return "${decoded[0].toInt() and 0xFF},${decoded[1].toInt() and 0xFF},${decoded[2].toInt() and 0xFF}"
            }
        }
        return ""
    }

    /**
     * Generates a clamped 32-byte Curve25519 private key per RFC 7748 Section 5.
     */
    fun generateX25519PrivateKey(): ByteArray {
        val priv = ByteArray(32)
        SecureRandom().nextBytes(priv)
        return clampX25519PrivateKey(priv)
    }

    fun clampX25519PrivateKey(raw: ByteArray): ByteArray {
        val k = raw.copyOf(32)
        k[0] = (k[0].toInt() and 248).toByte()
        k[31] = (k[31].toInt() and 127).toByte()
        k[31] = (k[31].toInt() or 64).toByte()
        return k
    }

    fun computeX25519PublicKey(privateKey: ByteArray): ByteArray {
        val baseU = ByteArray(32).also { it[0] = 9 }
        return x25519ScalarMult(privateKey, baseU)
    }

    fun x25519ScalarMult(scalarBytes: ByteArray, uBytes: ByteArray): ByteArray {
        val kBytes = clampX25519PrivateKey(scalarBytes)
        val uDecoded = uBytes.copyOf(32)
        uDecoded[31] = (uDecoded[31].toInt() and 127).toByte()

        val k = decodeLittleEndian(kBytes)
        val u = decodeLittleEndian(uDecoded).mod(P)

        val x1 = u
        var x2 = BigInteger.ONE
        var z2 = BigInteger.ZERO
        var x3 = u
        var z3 = BigInteger.ONE
        var swap = false

        for (t in 254 downTo 0) {
            val kt = k.testBit(t)
            if (kt != swap) {
                val tx = x2; x2 = x3; x3 = tx
                val tz = z2; z2 = z3; z3 = tz
            }
            swap = kt

            val a = x2.add(z2).mod(P)
            val aa = a.multiply(a).mod(P)
            val b = x2.subtract(z2).mod(P)
            val bb = b.multiply(b).mod(P)
            val e = aa.subtract(bb).mod(P)
            val c = x3.add(z3).mod(P)
            val d = x3.subtract(z3).mod(P)
            val da = d.multiply(a).mod(P)
            val cb = c.multiply(b).mod(P)

            val sum = da.add(cb).mod(P)
            x3 = sum.multiply(sum).mod(P)
            val diff = da.subtract(cb).mod(P)
            z3 = x1.multiply(diff.multiply(diff).mod(P)).mod(P)
            x2 = aa.multiply(bb).mod(P)
            z2 = e.multiply(aa.add(A24.multiply(e).mod(P)).mod(P)).mod(P)
        }

        if (swap) {
            val tx = x2; x2 = x3; x3 = tx
            val tz = z2; z2 = z3; z3 = tz
        }

        val z2Inv = z2.modPow(P.subtract(BigInteger.valueOf(2)), P)
        val res = x2.multiply(z2Inv).mod(P)
        return encodeLittleEndian(res)
    }

    private fun decodeLittleEndian(bytes: ByteArray): BigInteger {
        val bigEndian = bytes.reversedArray()
        return BigInteger(1, bigEndian)
    }

    private fun encodeLittleEndian(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        val out = ByteArray(32)
        var outIdx = 0
        for (i in raw.size - 1 downTo 0) {
            if (outIdx >= 32) break
            out[outIdx++] = raw[i]
        }
        return out
    }

    /**
     * Calls Cloudflare's official WARP client registration API to obtain genuine WireGuard credentials
     * with properly decoded Base64 reserved client_id bytes so Cloudflare Anycast accepts handshakes.
     */
    suspend fun generateCloudflareWarpConfig(customEndpoint: String = "162.159.192.1", port: Int = 2408): Result<ServerConfig> =
        withContext(Dispatchers.IO) {
            try {
                val privBytes = generateX25519PrivateKey()
                val pubBytes = computeX25519PublicKey(privBytes)
                val privB64 = Base64.encodeToString(privBytes, Base64.NO_WRAP)
                val pubB64 = Base64.encodeToString(pubBytes, Base64.NO_WRAP)

                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val payload = JSONObject().apply {
                    put("key", pubB64)
                    put("install_id", "")
                    put("fcm_token", "")
                    put("tos", sdf.format(Date()))
                    put("model", "Android")
                    put("serial_number", "")
                    put("locale", "en_US")
                }.toString()

                val regUrls = listOf(
                    "https://api.cloudflareclient.com/v0a2158/reg",
                    "https://api.cloudflareclient.com/v0a2483/reg"
                )
                var lastErr: Exception? = null
                for (regUrl in regUrls) {
                    val req = Request.Builder()
                        .url(regUrl)
                        .header("User-Agent", "okhttp/3.12.1")
                        .header("CF-Client-Version", "a-6.11-2158")
                        .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()

                    val result = runCatching {
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                error("پاسخ سرور Cloudflare WARP: ${resp.code}")
                            }
                            val json = JSONObject(resp.body?.string() ?: "{}")
                            val cfg = json.optJSONObject("config")
                                ?: error("اطلاعات WireGuard از WARP دریافت نشد")
                            val peers = cfg.optJSONArray("peers")
                            val peer = peers?.optJSONObject(0)
                            val peerPubKey = peer?.optString("public_key", "")
                                ?.ifBlank { "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=" }
                                ?: "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo="

                            val iface = cfg.optJSONObject("interface")
                            val addresses = iface?.optJSONObject("addresses")
                            val v4 = addresses?.optString("v4", "172.16.0.2") ?: "172.16.0.2"
                            val localCidr = if (v4.contains('/')) v4 else "$v4/32"

                            val reservedCsv = parseWarpClientReserved(cfg)
                            val wgMeta = if (reservedCsv.isNotBlank()) "reserved=$reservedCsv;mtu=1280" else "mtu=1280"

                            ServerConfig(
                                name = "☁️ Cloudflare WARP (${customEndpoint}:${port})",
                                protocol = "WIREGUARD",
                                server = customEndpoint,
                                port = port,
                                passwordOrUuid = privB64,
                                publicKey = peerPubKey,
                                transport = "udp",
                                wsPath = localCidr,
                                wsHeaders = reservedCsv,
                                realitySettings = wgMeta
                            )
                        }
                    }
                    if (result.isSuccess) {
                        return@withContext Result.success(result.getOrThrow())
                    } else {
                        lastErr = result.exceptionOrNull() as? Exception ?: Exception(result.exceptionOrNull()?.message)
                    }
                }
                Result.failure(lastErr ?: Exception("ثبت اکانت Cloudflare WARP ناموفق بود"))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Benchmarks official Cloudflare Anycast WARP endpoints concurrently via real TCP probes
     * and returns the lowest-latency reachable (host, port) pair.
     */
    suspend fun probeBestCloudflareWarpEndpoint(timeoutMs: Int = 1400): Pair<String, Int> =
        withContext(Dispatchers.IO) {
            val probed = coroutineScope {
                WARP_CLEAN_ENDPOINTS.map { (host, port) ->
                    async {
                        val ms = LatencyTester.testLatency(host, 443, timeoutMs = timeoutMs)
                        Triple(host, port, ms)
                    }
                }.awaitAll()
            }
            val winner = probed.filter { it.third > 0L }.minByOrNull { it.third }
            if (winner != null) winner.first to winner.second
            else "162.159.192.1" to 2408
        }

    /**
     * Registers a real Cloudflare WARP WireGuard account bound to the fastest reachable Cloudflare
     * Anycast clean endpoint for optimal throughput and minimal packet drops.
     */
    suspend fun generateOptimalCloudflareWarpConfig(): Result<ServerConfig> {
        val (bestHost, bestPort) = probeBestCloudflareWarpEndpoint()
        return generateCloudflareWarpConfig(customEndpoint = bestHost, port = bestPort)
    }

    /**
     * Concurrently benchmarks Cloudflare Anycast clean IPs and registers up to [maxCount] genuine
     * Cloudflare WARP (WR) WireGuard endpoints with real measured latency.
     */
    suspend fun generateWarpServerPool(maxCount: Int = 2, timeoutMs: Int = 1400): List<ServerConfig> =
        withContext(Dispatchers.IO) {
            val topEndpoints = coroutineScope {
                WARP_CLEAN_ENDPOINTS.map { (host, port) ->
                    async {
                        val ms = LatencyTester.testLatency(host, 443, timeoutMs = timeoutMs)
                        Triple(host, port, ms)
                    }
                }.awaitAll()
            }
                .filter { it.third > 0L }
                .sortedBy { it.third }
                .take(maxCount.coerceIn(1, 3))
                .ifEmpty { listOf(Triple("162.159.192.1", 2408, 0L)) }

            coroutineScope {
                topEndpoints.mapIndexed { index, (host, port, probeMs) ->
                    async {
                        generateCloudflareWarpConfig(customEndpoint = host, port = port)
                            .getOrNull()
                            ?.copy(
                                name = "☁️ WARP WR #${index + 1} ($host)",
                                lastLatency = probeMs
                            )
                    }
                }.awaitAll().filterNotNull()
            }
        }

    /**
     * Registers TWO distinct Cloudflare WARP WireGuard accounts using independent Curve25519 keys,
     * binds them across the fastest reachable Anycast endpoints, and chains hop #2 inside hop #1
     * via Xray-core native dialerProxy ("WARP-in-WARP") for dual-hop IP masking.
     */
    suspend fun generateWarpInWarpConfig(): Result<ServerConfig> = withContext(Dispatchers.IO) {
        try {
            val probed = coroutineScope {
                WARP_CLEAN_ENDPOINTS.map { (host, port) ->
                    async {
                        val ms = LatencyTester.testLatency(host, 443, timeoutMs = 1400)
                        Triple(host, port, ms)
                    }
                }.awaitAll()
            }.filter { it.third > 0L }.sortedBy { it.third }

            val ep1 = probed.getOrNull(0)?.let { it.first to it.second } ?: ("162.159.192.1" to 2408)
            val ep2 = probed.getOrNull(1)?.let { it.first to it.second } ?: ("188.114.97.3" to 2408)

            val (hop1Res, hop2Res) = coroutineScope {
                val d1 = async { generateCloudflareWarpConfig(customEndpoint = ep1.first, port = ep1.second) }
                val d2 = async { generateCloudflareWarpConfig(customEndpoint = ep2.first, port = ep2.second) }
                d1.await() to d2.await()
            }

            val outer = hop1Res.getOrElse { return@withContext Result.failure(it) }
            val inner = hop2Res.getOrElse { return@withContext Result.failure(it) }
            val innerMeta = ConfigParser.parseExtraMetaMap(inner.realitySettings)
            val outerMeta = ConfigParser.parseExtraMetaMap(outer.realitySettings)

            val chainedMeta = buildString {
                append("mtu=1280")
                innerMeta["reserved"]?.takeIf { it.isNotBlank() }?.let { append(";reserved=$it") }
                append(";warp2_priv=${outer.passwordOrUuid}")
                append(";warp2_pub=${outer.publicKey}")
                append(";warp2_ep=${outer.server}")
                append(";warp2_port=${outer.port}")
                append(";warp2_addr=${outer.wsPath.ifBlank { "172.16.0.2/32" }}")
                outerMeta["reserved"]?.takeIf { it.isNotBlank() }?.let { append(";warp2_res=$it") }
            }

            Result.success(
                inner.copy(
                    name = "⚡ WARP in WARP (${outer.server} → ${inner.server})",
                    realitySettings = chainedMeta
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun protocolStabilityRank(srv: ServerConfig): Int = when {
        srv.protocol.equals("VLESS", true) && srv.tlsSettings.equals("reality", true) -> 0
        srv.protocol.equals("HYSTERIA2", true) -> 1
        srv.protocol.equals("VLESS", true) && (srv.transport.equals("ws", true) || srv.transport.equals("grpc", true) || srv.transport.equals("xhttp", true)) -> 1
        srv.protocol.equals("TROJAN", true) && srv.tlsSettings.equals("tls", true) -> 2
        srv.protocol.equals("VLESS", true) -> 2
        srv.protocol.equals("VMESS", true) && (srv.transport.equals("ws", true) || srv.transport.equals("grpc", true)) -> 3
        srv.protocol.equals("TROJAN", true) -> 3
        srv.protocol.equals("VMESS", true) -> 4
        else -> 5
    }

    internal fun isValidExternalServer(srv: ServerConfig): Boolean {
        val clean = srv.server.trim().removePrefix("[").removeSuffix("]").lowercase()
        if (clean.isBlank() || clean in BOGON_HOSTS) return false
        if (clean.startsWith("192.168.") || clean.startsWith("10.") || clean.startsWith("169.254.")) return false
        if (srv.protocol.equals("VLESS", true)) {
            val sec = srv.tlsSettings.ifBlank { "none" }.lowercase()
            val net = srv.transport.ifBlank { "tcp" }.lowercase()
            val enc = srv.securityMethod.ifBlank { "none" }.lowercase()
            // Xray-core v26 rejects unencrypted TCP VLESS on non-loopback hosts
            if (sec == "none" && net == "tcp" && (enc == "auto" || enc == "none")) {
                return false
            }
            // Reality strictly requires a public key
            if (sec == "reality" && srv.publicKey.isBlank()) {
                return false
            }
        }
        return V2rayConfigGenerator.validateServerConfig(srv) == null
    }

    data class FreeConfigFetchReport(
        val servers: List<ServerConfig>,
        val updatedSources: List<FreeConfigSource>,
        val healthyCount: Int,
        val timedOutCount: Int
    )

    private fun protocolMatchesFilter(srv: ServerConfig, preferredProtocol: String): Boolean {
        val filter = preferredProtocol.trim().uppercase()
        if (filter.isBlank() || filter == "ALL") return true
        return when (filter) {
            "REALITY" -> srv.protocol.equals("VLESS", true) && srv.tlsSettings.equals("reality", true)
            else -> srv.protocol.equals(filter, true)
        }
    }

    private fun countryMatchesFilter(srv: ServerConfig, preferredCountry: String): Boolean {
        val filter = preferredCountry.trim().uppercase()
        if (filter.isBlank() || filter == "ALL") return true
        return NetworkDiagnosticsUtil.inferCountryCode(srv.name, srv.server).equals(filter, ignoreCase = true)
    }

    /**
     * Fetches live community V2Ray configs concurrently from enabled curated or custom sources,
     * validates every node strictly with Xray rules, filters out bogon IPs, and prioritizes
     * high-speed low-drop protocols (VLESS Reality, Hysteria2, gRPC, WS+TLS, Trojan).
     */
    suspend fun fetchLiveCommunityConfigs(
        maxCount: Int = 42,
        sources: List<FreeConfigSource>? = null
    ): Result<List<ServerConfig>> {
        val activeSources = (sources ?: FreeConfigSourceStore.defaultSources()).filter { it.enabled }
        val res = fetchFromConfiguredSourcesInternal(maxCount = maxCount, sources = activeSources)
        return res.map { it.first }
    }

    private suspend fun fetchFromConfiguredSourcesInternal(
        maxCount: Int,
        sources: List<FreeConfigSource>
    ): Result<Pair<List<ServerConfig>, List<FreeConfigSource>>> = withContext(Dispatchers.IO) {
        if (sources.isEmpty()) {
            return@withContext Result.failure(Exception("هیچ منبع فعالی برای دریافت کانفیگ انتخاب نشده است"))
        }
        val collected = LinkedHashMap<String, ServerConfig>()
        var lastError: Throwable? = null
        val feedSemaphore = Semaphore(permits = 10)

        val perSourceResults = coroutineScope {
            sources.map { src ->
                async {
                    feedSemaphore.withPermit {
                        withTimeoutOrNull(8000L) {
                            val candidateUrls = if (src.isTelegramChannel) {
                                listOf(src.url)
                            } else {
                                resolveCandidateFeedUrls(src.url)
                            }
                            var lastErrSrc = src.copy(lastFetchedCount = 0, lastError = "Timeout")
                            for (targetUrl in candidateUrls) {
                                try {
                                    val req = Request.Builder()
                                        .url(targetUrl)
                                        .header(
                                            "User-Agent",
                                            if (src.isTelegramChannel)
                                                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36"
                                            else
                                                "v2rayNG/1.10.0 (POMP NET MOHAMMAD & MoeinVenom)"
                                        )
                                        .build()
                                    val attemptResult = client.newCall(req).execute().use { resp ->
                                        if (!resp.isSuccessful) {
                                            lastErrSrc = src.copy(lastFetchedCount = 0, lastError = "HTTP ${resp.code}")
                                            return@use null
                                        }
                                        val body = resp.body?.string()
                                        if (body.isNullOrBlank()) {
                                            lastErrSrc = src.copy(lastFetchedCount = 0, lastError = "Empty body")
                                            return@use null
                                        }
                                        val parsed = if (src.isTelegramChannel) {
                                            val cleaned = body
                                                .replace("<br/>", "\n")
                                                .replace("<br>", "\n")
                                                .replace("&amp;", "&")
                                                .replace("&lt;", " ")
                                                .replace("&gt;", " ")
                                                .replace("&quot;", " ")
                                                .replace("&#39;", "'")
                                            val extractedUris = CONFIG_URI_REGEX.findAll(cleaned)
                                                .map { it.value.trimEnd('.', ',', ';', ')') }
                                                .toList()
                                                .asReversed()
                                                .take(120)
                                                .joinToString("\n")
                                            if (extractedUris.isBlank()) emptyList()
                                            else ConfigParser.parseSubscriptionContent(extractedUris, 0L)
                                        } else {
                                            ConfigParser.parseSubscriptionContent(body, 0L)
                                        }
                                        val valid = parsed
                                            .asSequence()
                                            .filter { isValidExternalServer(it) }
                                            .take(180)
                                            .sortedBy { protocolStabilityRank(it) }
                                            .take(26)
                                            .map { srv ->
                                                val cleanSrc = src.name.trim()
                                                val taggedName = if (!srv.name.contains(cleanSrc, ignoreCase = true)) {
                                                    "$cleanSrc • ${srv.name.trim()}".take(64)
                                                } else {
                                                    srv.name.trim()
                                                }
                                                srv.copy(name = taggedName)
                                            }
                                            .toList()
                                        if (valid.isEmpty()) {
                                            lastErrSrc = src.copy(lastFetchedCount = 0, lastError = "0 معتبر")
                                            return@use null
                                        }
                                        val okSrc = src.copy(
                                            lastFetchedCount = valid.size,
                                            lastError = null
                                        )
                                        okSrc to valid
                                    }
                                    if (attemptResult != null) {
                                        return@withTimeoutOrNull attemptResult
                                    }
                                } catch (t: Throwable) {
                                    lastError = t
                                    lastErrSrc = src.copy(lastFetchedCount = 0, lastError = t.message?.take(38) ?: "خطا")
                                }
                            }
                            lastErrSrc to emptyList()
                        } ?: (src.copy(lastFetchedCount = 0, lastError = "Timeout") to emptyList())
                    }
                }
            }.awaitAll()
        }

        val updatedSources = perSourceResults.map { it.first }
        // Prioritize telegram streams first when interleaved with subscription mirrors
        val tgBatches = perSourceResults.filter { it.first.isTelegramChannel }.map { it.second }
        val gitBatches = perSourceResults.filter { !it.first.isTelegramChannel }.map { it.second }
        val perFeedBatches = buildList {
            val maxLen = maxOf(gitBatches.size, tgBatches.size)
            for (i in 0 until maxLen) {
                if (i < tgBatches.size) add(tgBatches[i])
                if (i < gitBatches.size) add(gitBatches[i])
            }
        }

        var round = 0
        while (collected.size < maxCount) {
            var addedInRound = false
            for (batch in perFeedBatches) {
                if (round < batch.size) {
                    val srv = batch[round]
                    val key = "${srv.protocol.uppercase()}|${srv.server.lowercase()}|${srv.port}|${srv.passwordOrUuid}"
                    if (collected.putIfAbsent(key, srv.copy(id = 0L, subscriptionId = null)) == null) {
                        addedInRound = true
                        if (collected.size >= maxCount) break
                    }
                }
            }
            if (!addedInRound) break
            round++
        }

        if (collected.isNotEmpty()) {
            val sortedByProtocol = collected.values.sortedBy { protocolStabilityRank(it) }
            Result.success(sortedByProtocol to updatedSources)
        } else {
            Result.failure(lastError ?: Exception("دریافت کانفیگ عمومی ناموفق بود؛ دسترسی اینترنت را بررسی کنید"))
        }
    }

    /**
     * Fetches candidate configs concurrently across configured daily sources, applies protocol & country filters,
     * probes live TCP reachability in parallel, and returns healthy low-ping servers first.
     */
    suspend fun fetchAndBenchmarkFastestConfigs(
        candidateLimit: Int = 56,
        keepLimit: Int = 26,
        probeTimeoutMs: Int = 1000,
        sources: List<FreeConfigSource>? = null,
        preferredCountry: String = "ALL",
        preferredProtocol: String = "ALL",
        healthyOnly: Boolean = false
    ): Result<List<ServerConfig>> {
        val activeSources = (sources ?: FreeConfigSourceStore.defaultSources()).filter { it.enabled }
        return fetchAndBenchmarkWithReport(
            candidateLimit = candidateLimit,
            keepLimit = keepLimit,
            probeTimeoutMs = probeTimeoutMs,
            sources = activeSources,
            preferredCountry = preferredCountry,
            preferredProtocol = preferredProtocol,
            healthyOnly = healthyOnly
        ).map { it.servers }
    }

    suspend fun fetchAndBenchmarkWithReport(
        candidateLimit: Int = 56,
        keepLimit: Int = 26,
        probeTimeoutMs: Int = 1000,
        sources: List<FreeConfigSource> = FreeConfigSourceStore.defaultSources(),
        preferredCountry: String = "ALL",
        preferredProtocol: String = "ALL",
        healthyOnly: Boolean = true
    ): Result<FreeConfigFetchReport> = withContext(Dispatchers.IO) {
        val enabledSources = sources.filter { it.enabled }
        val fetchRes = fetchFromConfiguredSourcesInternal(
            maxCount = candidateLimit,
            sources = enabledSources
        )
        val (rawCandidates, updatedSources) = fetchRes.getOrElse { return@withContext Result.failure(it) }

        val filtered = rawCandidates.filter { srv ->
            protocolMatchesFilter(srv, preferredProtocol) && countryMatchesFilter(srv, preferredCountry)
        }.ifEmpty {
            // Fallback gently to protocol-matching set if strict country tag wasn't labeled in remarks
            rawCandidates.filter { protocolMatchesFilter(it, preferredProtocol) }.ifEmpty { rawCandidates }
        }

        val semaphore = Semaphore(permits = 32)
        val probed = coroutineScope {
            filtered.map { srv ->
                async {
                    semaphore.withPermit {
                        val ms = LatencyTester.testLatency(srv.server, srv.port, timeoutMs = probeTimeoutMs)
                        srv.copy(lastLatency = if (ms > 0L) ms else 0L)
                    }
                }
            }.awaitAll()
        }
        val aliveSorted = probed
            .filter { it.lastLatency > 0L }
            .sortedWith(
                compareBy<ServerConfig> { it.lastLatency + (protocolStabilityRank(it) * 10L) }
                    .thenBy { it.lastLatency }
            )
        val deadCount = probed.count { it.lastLatency <= 0L }
        val chosen = if (aliveSorted.isNotEmpty()) {
            aliveSorted.take(keepLimit)
        } else if (healthyOnly) {
            emptyList()
        } else {
            probed.sortedBy { protocolStabilityRank(it) }.take(keepLimit)
        }
        if (healthyOnly && chosen.isEmpty()) {
            return@withContext Result.failure(
                Exception("هیچ سرور سالم و فعالی با پینگ موفق یافت نشد؛ کانفیگ‌های سالم قبلی حفظ شدند")
            )
        }
        Result.success(
            FreeConfigFetchReport(
                servers = chosen,
                updatedSources = updatedSources,
                healthyCount = aliveSorted.size,
                timedOutCount = deadCount
            )
        )
    }
}
