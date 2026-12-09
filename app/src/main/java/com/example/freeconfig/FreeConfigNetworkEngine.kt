package com.example.freeconfig

import android.content.Context
import com.example.core.CommunityConfigsAndWarp
import com.example.core.CoreLogManager
import com.example.core.ExitIpInfo
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.core.XrayNativeBridge
import com.example.vpn.LatencyTester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException

/**
 * Network I/O, HTTPS Feed Fetcher, Real Core Probe & Speed Diagnostics Engine
 * for POMP NET FREE CONFIG.
 * - Enforces HTTPS with default OS TLS certificate verification (never trust-all).
 * - Uses bounded timeouts, max 1 retry, and a single coreOperationMutex to prevent multiple concurrent Cores.
 * - Zero fake configs, zero fake pings, zero fake speeds.
 */
object FreeConfigNetworkEngine {

    private const val TAG = "FreeConfigNet"

    // Prevents concurrent Xray core outbound delay tests / core operations
    val coreOperationMutex = Mutex()

    private val strictHttpsClient: OkHttpClient = CommunityConfigsAndWarp.resilientHttpClient.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .callTimeout(11, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    data class PublicFeedFetchResult(
        val items: List<FreeConfigItem>,
        val skippedDuplicates: Int,
        val activeFeedsTried: Int,
        val succeededFeeds: Int,
        val errorMessage: String?
    )

    /**
     * Fetches genuine free configs from verified public HTTPS open-source repositories
     * and official Cloudflare WARP registration, strictly skipping duplicates.
     */
    suspend fun fetchPublicHttpsFreeConfigs(
        existingDedupKeys: Set<String>,
        maxItems: Int = 96,
        authorizedApiUrl: String = "",
        authorizedApiToken: String = ""
    ): PublicFeedFetchResult = withContext(Dispatchers.IO) {
        val collected = mutableListOf<FreeConfigItem>()
        val seenKeys = existingDedupKeys.toMutableSet()
        var skippedDuplicates = 0
        var succeededFeeds = 0
        var lastError: String? = null
        var authFeedsCount = 0

        // 0. Authorized HTTPS API / Subscription endpoint provided by user or config provider
        val cleanAuthUrl = authorizedApiUrl.trim()
        if (cleanAuthUrl.isNotBlank() && FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl(cleanAuthUrl)) {
            authFeedsCount = 1
            val headers = if (authorizedApiToken.isNotBlank()) {
                mapOf("Authorization" to "Bearer ${authorizedApiToken.trim()}")
            } else emptyMap()
            val authRes = withTimeoutOrNull(7_000L) {
                fetchUrlTextWithRetry(cleanAuthUrl, maxRetries = 1, extraHeaders = headers)
            } ?: Result.failure(IOException("Timeout"))
            authRes.onSuccess { body ->
                succeededFeeds++
                val hostLabel = cleanAuthUrl.substringAfter("://").substringBefore("/")
                val preview = FreeConfigParserAndValidator.parseBatchInput(
                    rawInput = body,
                    origin = FreeConfigOrigin.AUTHORIZED_API,
                    sourceLabel = hostLabel,
                    existingDedupKeys = seenKeys,
                    maxParsedItems = maxItems
                )
                skippedDuplicates += preview.skippedDuplicates
                preview.items.forEach { item ->
                    if (collected.size < maxItems && seenKeys.add(item.dedupKey)) {
                        collected.add(item)
                    }
                }
            }.onFailure { err ->
                lastError = err.message
            }
        }

        val allSources = com.example.core.FreeConfigSourceStore.defaultSources().filter { it.enabled }
        val sem = Semaphore(permits = 6)

        val batchResults = coroutineScope {
            allSources.map { src ->
                async {
                    sem.withPermit {
                        withTimeoutOrNull(7_000L) {
                            val candidateUrls = if (src.isTelegramChannel) {
                                listOf(src.url)
                            } else {
                                CommunityConfigsAndWarp.resolveCandidateFeedUrls(src.url)
                            }
                            var body: String? = null
                            for (targetUrl in candidateUrls) {
                                val res = fetchUrlTextWithRetry(targetUrl, maxRetries = 1)
                                if (res.isSuccess) {
                                    body = res.getOrNull()
                                    if (!body.isNullOrBlank()) break
                                }
                            }
                            if (body.isNullOrBlank()) {
                                null
                            } else {
                                val rawText = if (src.isTelegramChannel) {
                                    val cleaned = body
                                        .replace("<br/>", "\n")
                                        .replace("<br>", "\n")
                                        .replace("&amp;", "&")
                                        .replace("&lt;", " ")
                                        .replace("&gt;", " ")
                                        .replace("&quot;", " ")
                                        .replace("&#39;", "'")
                                    val uriRegex = Regex("""(?i)(vless|vmess|trojan|hysteria2|hy2|ss)://[^\s<>"'`\]]+""")
                                    val extracted = uriRegex.findAll(cleaned)
                                        .map { it.value.trimEnd('.', ',', ';', ')') }
                                        .toList()
                                        .asReversed()
                                        .take(80)
                                        .joinToString("\n")
                                    extracted
                                } else {
                                    body
                                }
                                if (rawText.isBlank()) null else (src to rawText)
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        val perFeedItems = mutableListOf<List<FreeConfigItem>>()
        batchResults.filterNotNull().forEach { (src, rawContent) ->
            succeededFeeds++
            val cleanSrc = src.name.trim()
            val preview = FreeConfigParserAndValidator.parseBatchInput(
                rawInput = rawContent,
                origin = FreeConfigOrigin.PUBLIC_HTTPS_FEED,
                sourceLabel = cleanSrc,
                existingDedupKeys = seenKeys,
                maxParsedItems = 35
            )
            skippedDuplicates += preview.skippedDuplicates
            val prioritized = preview.items
                .sortedBy { protocolRank(it) }
                .take(10)
            val taggedList = prioritized.mapNotNull { item ->
                if (!seenKeys.add(item.dedupKey)) return@mapNotNull null
                val taggedName = if (!item.name.contains(cleanSrc, ignoreCase = true)) {
                    "$cleanSrc • ${item.name.trim()}".take(64)
                } else item.name.trim()
                item.copy(name = taggedName, sourceLabel = cleanSrc)
            }
            if (taggedList.isNotEmpty()) {
                perFeedItems.add(taggedList)
            }
        }

        // Reserve up to 2 slots for genuine Cloudflare WARP endpoints when capacity is non-trivial
        val feedLimit = if (maxItems > 4) maxItems - 2 else maxItems
        val maxPerFeedDepth = perFeedItems.maxOfOrNull { it.size } ?: 0
        for (depth in 0 until maxPerFeedDepth) {
            if (collected.size >= feedLimit) break
            for (feedList in perFeedItems) {
                if (collected.size >= feedLimit) break
                if (depth < feedList.size) {
                    collected.add(feedList[depth])
                }
            }
        }

        // Also register genuine Cloudflare WARP WireGuard endpoints over HTTPS
        if (collected.size < maxItems) {
            runCatching {
                CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2, timeoutMs = 1500)
            }.getOrDefault(emptyList()).forEach { warp ->
                if (collected.size >= maxItems) return@forEach
                val item = FreeConfigParserAndValidator.toFreeConfigItem(
                    srv = warp,
                    rawPayload = com.example.core.ConfigParser.toUri(warp),
                    origin = FreeConfigOrigin.CLOUDFLARE_WARP,
                    sourceLabel = "Cloudflare WARP"
                )
                if (item != null) {
                    if (seenKeys.add(item.dedupKey)) {
                        collected.add(item)
                    } else {
                        skippedDuplicates++
                    }
                }
            }
        }

        val finalError = if (collected.isEmpty() && succeededFeeds == 0) {
            lastError ?: "خطا در اتصال HTTPS به منابع عمومی؛ وضعیت اینترنت را بررسی کنید"
        } else null

        CoreLogManager.i(
            TAG,
            "Public HTTPS sync: feedsOk=$succeededFeeds/${allSources.size + authFeedsCount}, added=${collected.size}, skippedDup=$skippedDuplicates"
        )

        PublicFeedFetchResult(
            items = collected,
            skippedDuplicates = skippedDuplicates,
            activeFeedsTried = allSources.size + authFeedsCount,
            succeededFeeds = succeededFeeds,
            errorMessage = finalError
        )
    }

    /**
     * Downloads and parses an HTTPS subscription link with TLS verification & timeout protection.
     */
    suspend fun fetchHttpsSubscription(
        subscriptionUrl: String,
        existingDedupKeys: Set<String>
    ): Result<FreeConfigSubImportPreview> = withContext(Dispatchers.IO) {
        val cleanUrl = subscriptionUrl.trim()
        if (!FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl(cleanUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("برای امنیت فقط لینک اشتراک HTTPS با دامنه/آی‌پی عمومی معتبر پذیرفته می‌شود.")
            )
        }
        val bodyRes = fetchUrlTextWithRetry(cleanUrl, maxRetries = 1)
        bodyRes.mapCatching { body ->
            val label = cleanUrl.substringAfter("://").substringBefore("/").take(32)
            FreeConfigParserAndValidator.parseBatchInput(
                rawInput = body,
                origin = FreeConfigOrigin.IMPORTED_SUBSCRIPTION,
                sourceLabel = label,
                existingDedupKeys = existingDedupKeys
            )
        }
    }

    private suspend fun fetchUrlTextWithRetry(
        url: String,
        maxRetries: Int,
        extraHeaders: Map<String, String> = emptyMap()
    ): Result<String> {
        val candidateUrls = buildList {
            add(url)
            CommunityConfigsAndWarp.toJsDelivrMirrorUrl(url)?.let { add(it) }
        }
        var lastErr: Throwable? = null
        for (targetUrl in candidateUrls) {
            var attempt = 0
            while (attempt <= maxRetries) {
                try {
                    val reqBuilder = Request.Builder()
                        .url(targetUrl)
                        .header("User-Agent", "PompNet/3.0 (Android)")
                    extraHeaders.forEach { (k, v) ->
                        if (k.isNotBlank() && v.isNotBlank()) reqBuilder.header(k, v)
                    }
                    val req = reqBuilder.build()
                    strictHttpsClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            lastErr = IOException("HTTP ${resp.code}")
                            return@use
                        }
                        val text = resp.body?.string().orEmpty()
                        if (text.isBlank()) {
                            lastErr = IOException("پاسخ سرور خالی است")
                            return@use
                        }
                        return Result.success(text)
                    }
                    break
                } catch (ssl: SSLHandshakeException) {
                    CoreLogManager.w(TAG, "TLS verification rejected for ${FreeConfigParserAndValidator.redactUrlForLog(targetUrl)}")
                    lastErr = IOException("گواهی امنیتی TLS سرور نامعتبر است")
                    break
                } catch (t: Throwable) {
                    lastErr = t
                    attempt++
                    if (attempt <= maxRetries) delay(300L)
                }
            }
        }
        return Result.failure(lastErr ?: IOException("خطای شبکه"))
    }

    /**
     * Benchmarks real ping (Xray Real Delay) for a single FreeConfigItem cleanly under coreOperationMutex.
     */
    suspend fun testSingleConfigRealPing(
        context: Context,
        item: FreeConfigItem,
        routingSettings: VpnRoutingSettings,
        isActiveFreeTunnelForItem: Boolean
    ): Long = withContext(Dispatchers.IO) {
        if (!item.isSupportedByCore) return@withContext 0L
        coreOperationMutex.withLock {
            val ms = LatencyTester.measureSelectedServerPing(
                context = context.applicationContext,
                server = item.serverConfig,
                settings = routingSettings,
                isActiveTunnelForServer = isActiveFreeTunnelForItem,
                testUrl = routingSettings.delayTestUrl.ifBlank { "https://www.gstatic.com/generate_204" }
            )
            if (ms > 0L) ms else 0L
        }
    }

    data class AdaptivePingOutcome(
        val item: FreeConfigItem,
        val pingMs: Long,
        val usedAntiDpiFragment: Boolean,
        val usedCleanCloudflareIp: String? = null
    )

    private fun protocolRank(item: FreeConfigItem): Int {
        val proto = item.protocol.uppercase()
        val sec = item.serverConfig.tlsSettings.lowercase()
        val net = item.serverConfig.transport.lowercase()
        return when {
            proto == "VLESS" && sec == "reality" -> 0
            proto == "HYSTERIA2" -> 1
            proto == "VLESS" && net in setOf("ws", "grpc", "xhttp", "httpupgrade") -> 1
            proto == "TROJAN" && sec == "tls" -> 2
            proto == "VLESS" -> 2
            proto == "VMESS" && net in setOf("ws", "grpc") -> 3
            proto == "TROJAN" -> 3
            proto == "VMESS" -> 4
            else -> 5
        }
    }

    internal fun isFragmentEligible(item: FreeConfigItem): Boolean {
        val proto = item.protocol.uppercase()
        val sec = item.serverConfig.tlsSettings.lowercase()
        return proto in setOf("VLESS", "VMESS", "TROJAN") &&
            sec in setOf("tls", "reality") &&
            item.serverConfig.flow.isBlank()
    }

    internal fun isCloudflareFrontedItem(item: FreeConfigItem): Boolean {
        val proto = item.protocol.uppercase()
        if (proto == "WIREGUARD") return true
        val net = item.serverConfig.transport.lowercase()
        return net in setOf("ws", "grpc", "httpupgrade", "xhttp", "splithttp")
    }

    /**
     * Builds a genuine Xray-core v26 Serverless Anti-DPI TLS-Fragment profile (CUSTOM JSON):
     * uses freedom + fragment + DoH + direct fallback, requiring zero external VPS.
     */
    fun buildMahsaServerlessFragmentConfig(
        packets: String = "1-3",
        length: String = "15-35",
        interval: String = "5-15"
    ): FreeConfigItem? {
        val rawJson = JSONObject().apply {
            put("remarks", "⚡ مهسا سرورلس ضدسانسور (TLS Fragment)")
            put("dns", JSONObject().apply {
                put("servers", org.json.JSONArray().apply {
                    put("https://1.1.1.1/dns-query")
                    put("tcp://1.1.1.1")
                    put("tcp://8.8.8.8")
                })
                put("queryStrategy", "UseIPv4")
            })
            put("outbounds", org.json.JSONArray().apply {
                put(JSONObject().apply {
                    put("tag", "proxy")
                    put("protocol", "freedom")
                    put("settings", JSONObject().apply {
                        put("domainStrategy", "UseIPv4")
                        put("fragment", JSONObject().apply {
                            put("packets", packets.ifBlank { "1-3" })
                            put("length", length.ifBlank { "15-35" })
                            put("interval", interval.ifBlank { "5-15" })
                        })
                    })
                    put("streamSettings", JSONObject().apply {
                        put("sockopt", JSONObject().apply {
                            put("tcpNoDelay", true)
                            put("tcpKeepAliveIdle", 30)
                        })
                    })
                })
                put(JSONObject().apply {
                    put("tag", "direct")
                    put("protocol", "freedom")
                })
                put(JSONObject().apply {
                    put("tag", "block")
                    put("protocol", "blackhole")
                })
            })
            put("routing", JSONObject().apply {
                put("domainStrategy", "IPOnDemand")
                put("rules", org.json.JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", "block")
                        put("network", "udp")
                        put("port", "443")
                    })
                    put(JSONObject().apply {
                        put("type", "field")
                        put("outboundTag", "proxy")
                        put("network", "tcp,udp")
                    })
                })
            })
        }.toString(2)

        val srv = com.example.data.model.ServerConfig(
            name = "⚡ مهسا سرورلس ضدسانسور (Fragment مستقیم)",
            protocol = "CUSTOM",
            server = "1.1.1.1",
            port = 443,
            passwordOrUuid = "serverless-fragment",
            transport = "freedom",
            tlsSettings = "fragment",
            wsHeaders = rawJson
        )
        return FreeConfigParserAndValidator.toFreeConfigItem(
            srv = srv,
            rawPayload = rawJson,
            origin = FreeConfigOrigin.IMPORTED_JSON,
            sourceLabel = "مهسا سرورلس"
        )
    }

    /**
     * Fetches dedicated Mahsa MCI/MTN 4-location live feeds + Cloudflare WARP + Serverless TLS Fragment.
     */
    suspend fun fetchMahsaDedicatedConfigs(
        existingDedupKeys: Set<String>,
        maxItems: Int = 48
    ): PublicFeedFetchResult = withContext(Dispatchers.IO) {
        val collected = mutableListOf<FreeConfigItem>()
        val seenKeys = existingDedupKeys.toMutableSet()
        var skippedDuplicates = 0
        var succeededFeeds = 0
        var lastError: String? = null

        val mahsaSources = com.example.core.FreeConfigSourceStore.defaultSources()
            .filter { src ->
                src.url.contains("MahsaFreeConfig", ignoreCase = true) ||
                    src.url.contains("NiREvil", ignoreCase = true) ||
                    src.url.contains("barry-far", ignoreCase = true)
            }
            .take(12)

        val mahsaJsonSpecs = listOf(
            "⚡ مهسا رسمی (Fragment WS)" to "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/fragment/tlshello_ws443_noGeoip.json",
            "⚡ مهسا رسمی (IranBypass)" to "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/fragment/tlshello_ws443_IranBypass.json",
            "🛡️ مهسا رسمی (WARP Noise)" to "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/udp_noise/warp_mmm_noise.json",
            "🛡️ مهسا رسمی (WARP-on-WARP)" to "https://cdn.jsdelivr.net/gh/mahsanet/MahsaFreeConfig@main/warp/WarpOnWarp.json"
        )

        val sem = Semaphore(permits = 6)
        val jsonSpecsDeferred = coroutineScope {
            async {
                mahsaJsonSpecs.map { (label, url) ->
                    async {
                        sem.withPermit {
                            withTimeoutOrNull(6_000L) {
                                val candidates = CommunityConfigsAndWarp.resolveCandidateFeedUrls(url)
                                var body: String? = null
                                for (u in candidates) {
                                    val r = fetchUrlTextWithRetry(u, maxRetries = 1)
                                    if (r.isSuccess && !r.getOrNull().isNullOrBlank()) {
                                        body = r.getOrNull()
                                        break
                                    }
                                }
                                if (body.isNullOrBlank()) null else (label to body)
                            }
                        }
                    }
                }.awaitAll()
            }
        }

        val batchResults = coroutineScope {
            mahsaSources.map { src ->
                async {
                    sem.withPermit {
                        withTimeoutOrNull(7_000L) {
                            val urls = CommunityConfigsAndWarp.resolveCandidateFeedUrls(src.url)
                            var body: String? = null
                            for (u in urls) {
                                val r = fetchUrlTextWithRetry(u, maxRetries = 1)
                                if (r.isSuccess && !r.getOrNull().isNullOrBlank()) {
                                    body = r.getOrNull()
                                    break
                                }
                            }
                            if (body.isNullOrBlank()) null else (src to body)
                        }
                    }
                }
            }.awaitAll()
        }

        val perFeed = mutableListOf<List<FreeConfigItem>>()
        batchResults.filterNotNull().forEach { (src, rawContent) ->
            succeededFeeds++
            val preview = FreeConfigParserAndValidator.parseBatchInput(
                rawInput = rawContent,
                origin = FreeConfigOrigin.PUBLIC_HTTPS_FEED,
                sourceLabel = src.name,
                existingDedupKeys = seenKeys,
                maxParsedItems = 35
            )
            skippedDuplicates += preview.skippedDuplicates
            val sorted = preview.items.sortedBy { protocolRank(it) }.take(10).mapNotNull { item ->
                if (!seenKeys.add(item.dedupKey)) return@mapNotNull null
                val taggedName = if (!item.name.contains(src.name, true)) {
                    "${src.name} • ${item.name}".take(64)
                } else item.name
                item.copy(name = taggedName, sourceLabel = src.name)
            }
            if (sorted.isNotEmpty()) perFeed.add(sorted)
        }

        val officialJsonItems = mutableListOf<FreeConfigItem>()
        jsonSpecsDeferred.await().filterNotNull().forEach { (label, rawJson) ->
            succeededFeeds++
            val preview = FreeConfigParserAndValidator.parseBatchInput(
                rawInput = rawJson,
                origin = FreeConfigOrigin.PUBLIC_HTTPS_FEED,
                sourceLabel = label,
                existingDedupKeys = seenKeys,
                maxParsedItems = 4
            )
            preview.items.forEach { parsed ->
                if (seenKeys.add(parsed.dedupKey)) {
                    officialJsonItems.add(parsed.copy(name = label, sourceLabel = label))
                }
            }
        }

        collected.addAll(officialJsonItems.take(4))

        val maxDepth = perFeed.maxOfOrNull { it.size } ?: 0
        for (depth in 0 until maxDepth) {
            if (collected.size >= maxItems - 2) break
            for (list in perFeed) {
                if (collected.size >= maxItems - 2) break
                if (depth < list.size) collected.add(list[depth])
            }
        }

        runCatching {
            CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2, timeoutMs = 1500)
        }.getOrDefault(emptyList()).forEach { warp ->
            if (collected.size >= maxItems) return@forEach
            val item = FreeConfigParserAndValidator.toFreeConfigItem(
                srv = warp,
                rawPayload = com.example.core.ConfigParser.toUri(warp),
                origin = FreeConfigOrigin.CLOUDFLARE_WARP,
                sourceLabel = "Cloudflare WARP"
            )
            if (item != null && seenKeys.add(item.dedupKey)) {
                collected.add(item)
            }
        }

        buildMahsaServerlessFragmentConfig()?.let { sl ->
            if (seenKeys.add(sl.dedupKey)) {
                collected.add(0, sl)
            }
        }

        val err = if (collected.isEmpty() && succeededFeeds == 0) {
            lastError ?: "خطا در دریافت سرورهای مهسا؛ اتصال اینترنت را بررسی کنید"
        } else null

        PublicFeedFetchResult(
            items = collected,
            skippedDuplicates = skippedDuplicates,
            activeFeedsTried = mahsaSources.size + mahsaJsonSpecs.size,
            succeededFeeds = succeededFeeds,
            errorMessage = err
        )
    }

    /**
     * Probes clean Cloudflare Anycast IPs + MASQUE stealth ports (443, 500, 894, 4500, 2408, 988)
     * and generates a real Xray-compatible WireGuard WARP config targeting the best probed endpoint.
     */
    suspend fun probeAndBuildMasqueWarpConfig(): FreeConfigItem? = withContext(Dispatchers.IO) {
        val cleanIp = runCatching {
            NetworkDiagnosticsUtil.probeCleanCloudflareIps(timeoutMs = 1200)
                .firstOrNull { it.latencyMs > 0L }?.ip
        }.getOrNull() ?: "162.159.192.1"

        val masqueCandidatePorts = listOf(443, 500, 894, 4500, 2408, 988)
        val bestPortProbe = coroutineScope {
            masqueCandidatePorts.map { port ->
                async {
                    val ms = LatencyTester.testLatency(cleanIp, port, timeoutMs = 1100)
                    port to ms
                }
            }.awaitAll()
        }.filter { it.second > 0L }.minByOrNull { it.second }

        val targetPort = bestPortProbe?.first ?: 894
        val cfg = CommunityConfigsAndWarp.generateCloudflareWarpConfig(
            customEndpoint = cleanIp,
            port = targetPort
        ).getOrNull() ?: return@withContext null

        val stamped = cfg.copy(
            name = "🛡️ MASQUE Stealth WARP ($cleanIp:$targetPort)",
            lastLatency = bestPortProbe?.second ?: -1L
        )
        FreeConfigParserAndValidator.toFreeConfigItem(
            srv = stamped,
            rawPayload = com.example.core.ConfigParser.toUri(stamped),
            origin = FreeConfigOrigin.CLOUDFLARE_WARP,
            sourceLabel = "MASQUE WARP"
        )
    }

    /**
     * Real IP Scanner with Selected Config: substitutes each candidate Clean IP into the
     * selected config (preserving SNI & Host) and executes real Xray Core Delay measurements.
     */
    suspend fun scanCleanIpsWithTemplateConfig(
        context: Context,
        templateItem: FreeConfigItem,
        candidateIps: List<String>,
        routingSettings: VpnRoutingSettings
    ): List<ConfigCleanIpResult> = withContext(Dispatchers.IO) {
        val cleanList = candidateIps.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(8)
        if (cleanList.isEmpty() || !templateItem.isSupportedByCore) return@withContext emptyList()
        val preservedSni = templateItem.serverConfig.sni.ifBlank { templateItem.server }
        val results = mutableListOf<ConfigCleanIpResult>()
        for (ip in cleanList) {
            val probeSrv = templateItem.serverConfig.copy(
                server = ip,
                sni = preservedSni
            )
            val delayMs = coreOperationMutex.withLock {
                LatencyTester.measureSelectedServerPing(
                    context = context.applicationContext,
                    server = probeSrv,
                    settings = routingSettings,
                    isActiveTunnelForServer = false,
                    testUrl = routingSettings.delayTestUrl.ifBlank { "https://www.gstatic.com/generate_204" }
                )
            }
            results.add(
                ConfigCleanIpResult(
                    ip = ip,
                    realDelayMs = if (delayMs > 0L) delayMs else 0L,
                    templateConfigName = templateItem.name,
                    success = delayMs > 0L
                )
            )
        }
        results.sortedWith(
            compareBy<ConfigCleanIpResult> { if (it.success) 0 else 1 }
                .thenBy { if (it.realDelayMs > 0L) it.realDelayMs else Long.MAX_VALUE }
        )
    }

    /**
     * Exports selected configs as clean Outbound-only Xray JSON (excluding private TUN/local system fields).
     */
    fun buildOutboundsOnlyJson(
        items: List<FreeConfigItem>,
        routingSettings: VpnRoutingSettings
    ): String {
        val validItems = items.filter { it.isSupportedByCore }
        if (validItems.isEmpty()) return "{}"
        val outboundsArr = org.json.JSONArray()
        validItems.forEachIndexed { idx, item ->
            runCatching {
                val generated = JSONObject(
                    V2rayConfigGenerator.generateJson(
                        config = item.serverConfig,
                        settings = routingSettings,
                        forDelayTest = false,
                        hasGeoIp = false,
                        hasGeoSite = false
                    )
                )
                val obs = generated.optJSONArray("outbounds")
                if (obs != null && obs.length() > 0) {
                    val primary = JSONObject(obs.getJSONObject(0).toString())
                    primary.put("tag", if (idx == 0) "proxy" else "proxy-${idx + 1}")
                    outboundsArr.put(primary)
                }
            }
        }
        return JSONObject().apply {
            put("remarks", validItems.first().name)
            put("outbounds", outboundsArr)
        }.toString(2)
    }

    /**
     * Builds a real multi-hop Chained Xray CUSTOM JSON routing [baseItem] through an intermediate
     * SOCKS5 hop (such as Psiphon :1080 or Tor :9050) using streamSettings.sockopt.dialerProxy.
     */
    fun buildChainedSocksProxyConfig(
        baseItem: FreeConfigItem,
        hopHost: String,
        hopPort: Int,
        chainLabel: String
    ): FreeConfigItem? {
        if (!baseItem.isSupportedByCore) return null
        val fullJson = runCatching {
            JSONObject(
                V2rayConfigGenerator.generateJson(
                    config = baseItem.serverConfig,
                    settings = VpnRoutingSettings(),
                    forDelayTest = false,
                    hasGeoIp = false,
                    hasGeoSite = false
                )
            )
        }.getOrNull() ?: return null

        val obs = fullJson.optJSONArray("outbounds") ?: return null
        if (obs.length() == 0) return null
        val proxyOb = obs.getJSONObject(0)
        val stream = proxyOb.optJSONObject("streamSettings") ?: JSONObject().also {
            proxyOb.put("streamSettings", it)
        }
        val sockopt = stream.optJSONObject("sockopt") ?: JSONObject().also {
            stream.put("sockopt", it)
        }
        sockopt.put("dialerProxy", "hop-socks")
        sockopt.put("tcpNoDelay", true)

        val hopOutbound = JSONObject().apply {
            put("tag", "hop-socks")
            put("protocol", "socks")
            put("settings", JSONObject().apply {
                put("servers", org.json.JSONArray().apply {
                    put(JSONObject().apply {
                        put("address", hopHost.ifBlank { "127.0.0.1" })
                        put("port", hopPort.coerceIn(1, 65535))
                    })
                })
            })
        }

        val newOutbounds = org.json.JSONArray().apply {
            put(proxyOb)
            put(hopOutbound)
            for (i in 1 until obs.length()) {
                put(obs.get(i))
            }
        }
        fullJson.put("outbounds", newOutbounds)
        fullJson.put("remarks", "⛓️ زنجیره ${baseItem.name} روی $chainLabel")

        val rawJson = fullJson.toString(2)
        val srv = com.example.data.model.ServerConfig(
            name = "⛓️ ${baseItem.name.take(24)} ← $chainLabel",
            protocol = "CUSTOM",
            server = baseItem.server,
            port = baseItem.port,
            passwordOrUuid = "chained-socks",
            transport = "custom",
            tlsSettings = "chained",
            wsHeaders = rawJson
        )
        return FreeConfigParserAndValidator.toFreeConfigItem(
            srv = srv,
            rawPayload = rawJson,
            origin = FreeConfigOrigin.IMPORTED_JSON,
            sourceLabel = "زنجیره مهسا"
        )
    }

    /**
     * Multi-stage anti-censorship real ping probe:
     * 1) Standard Xray Real Delay probe
     * 2) TLS Fragment ("1-3", 20-60 bytes, 5-15ms) rescue if DPI reset the direct probe
     * 3) Clean Cloudflare Anycast IP swap (preserving SNI/Host) + Fragment for CF-backed configs
     */
    suspend fun adaptiveTestConfigRealPing(
        context: Context,
        item: FreeConfigItem,
        routingSettings: VpnRoutingSettings,
        isActiveFreeTunnelForItem: Boolean,
        cachedCleanIp: String? = null
    ): AdaptivePingOutcome = withContext(Dispatchers.IO) {
        if (!item.isSupportedByCore) {
            return@withContext AdaptivePingOutcome(item, 0L, usedAntiDpiFragment = false)
        }
        val directPing = testSingleConfigRealPing(context, item, routingSettings, isActiveFreeTunnelForItem)
        if (directPing > 0L) {
            return@withContext AdaptivePingOutcome(item, directPing, usedAntiDpiFragment = false)
        }

        val fragmentSettings = routingSettings.copy(
            enableFragment = true,
            fragmentPackets = "1-3",
            fragmentLength = "20-60",
            fragmentInterval = "5-15",
            blockQuic = true
        )
        if (!routingSettings.enableFragment && isFragmentEligible(item)) {
            val fragPing = testSingleConfigRealPing(context, item, fragmentSettings, isActiveFreeTunnelForItem = false)
            if (fragPing > 0L) {
                return@withContext AdaptivePingOutcome(item, fragPing, usedAntiDpiFragment = true)
            }
        }

        if (isCloudflareFrontedItem(item)) {
            val cleanIp = cachedCleanIp?.takeIf { it.isNotBlank() }
                ?: runCatching {
                    NetworkDiagnosticsUtil.probeCleanCloudflareIps(timeoutMs = 1100)
                        .firstOrNull { it.latencyMs > 0L }?.ip
                }.getOrNull()
            if (!cleanIp.isNullOrBlank() && cleanIp != item.server) {
                val preserveSni = item.serverConfig.sni.ifBlank { item.server }
                val patchedSrv = item.serverConfig.copy(server = cleanIp, sni = preserveSni)
                val patchedItem = item.copy(
                    server = cleanIp,
                    serverConfig = patchedSrv,
                    rawPayload = com.example.core.ConfigParser.toUri(patchedSrv)
                )
                val probeSettings = if (isFragmentEligible(patchedItem)) fragmentSettings else routingSettings
                val cfPing = testSingleConfigRealPing(context, patchedItem, probeSettings, isActiveFreeTunnelForItem = false)
                if (cfPing > 0L) {
                    return@withContext AdaptivePingOutcome(
                        item = patchedItem,
                        pingMs = cfPing,
                        usedAntiDpiFragment = probeSettings.enableFragment,
                        usedCleanCloudflareIp = cleanIp
                    )
                }
            }
        }

        AdaptivePingOutcome(item, 0L, usedAntiDpiFragment = false)
    }

    /**
     * Benchmarks real pings on enabled supported configs with bounded concurrency to respect battery & memory.
     */
    suspend fun testMultipleConfigsRealPing(
        context: Context,
        items: List<FreeConfigItem>,
        routingSettings: VpnRoutingSettings,
        activeFreeConfigId: String?,
        onEachDone: suspend (String, Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val candidates = items.filter { it.isEnabled && it.isSupportedByCore }.take(30)
        if (candidates.isEmpty()) return@withContext

        // Phase 1: Parallel fast TCP pre-filter for TCP-based nodes so dead endpoints fail cleanly in <1.5s
        val sem = Semaphore(permits = 12)
        val prechecked = coroutineScope {
            candidates.map { item ->
                async {
                    if (!LatencyTester.isTcpBasedProtocol(item.serverConfig)) {
                        item to 1L
                    } else {
                        val tcpMs = sem.withPermit {
                            LatencyTester.testLatency(item.server, item.port, timeoutMs = 1400)
                        }
                        item to tcpMs
                    }
                }
            }.awaitAll()
        }

        val reachableForCore = mutableListOf<FreeConfigItem>()
        for ((item, tcpMs) in prechecked) {
            if (tcpMs <= 0L) {
                onEachDone(item.id, 0L)
            } else {
                reachableForCore.add(item)
            }
        }

        // Phase 2: Sequential/mutex-protected genuine Xray outbound delay probe (max 10 alive nodes per batch)
        for (item in reachableForCore.take(12)) {
            val isActive = XrayNativeBridge.isRunning() && item.id == activeFreeConfigId
            val ms = testSingleConfigRealPing(context, item, routingSettings, isActive)
            onEachDone(item.id, ms)
        }
    }

    // =========================================================================
    // Independent Real Network Diagnostics Tools (Zero Mock / Zero Fabrication)
    // =========================================================================

    suspend fun runPingTool(
        context: Context,
        selectedItem: FreeConfigItem?,
        fallbackHost: String,
        routingSettings: VpnRoutingSettings,
        isActiveFreeTunnel: Boolean
    ): SingleDiagnosticResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (selectedItem != null && selectedItem.isSupportedByCore) {
            val ms = testSingleConfigRealPing(context, selectedItem, routingSettings, isActiveFreeTunnel)
            return@withContext if (ms > 0L) {
                SingleDiagnosticResult(
                    title = "Ping Test (Xray Real Delay)",
                    success = true,
                    latencyMs = ms,
                    summary = "${ms} ms واقعی",
                    details = "هدف: ${selectedItem.name} (${selectedItem.protocol})",
                    measuredAtMs = System.currentTimeMillis()
                )
            } else {
                SingleDiagnosticResult(
                    title = "Ping Test (Xray Real Delay)",
                    success = false,
                    latencyMs = 0L,
                    summary = "تایم‌اوت / عدم پاسخ",
                    details = "سرور ${selectedItem.server}:${selectedItem.port} پاسخ نداد",
                    measuredAtMs = System.currentTimeMillis()
                )
            }
        }

        val cleanHost = fallbackHost.trim().ifBlank { "1.1.1.1" }
        val rtt = LatencyTester.testIcmpOrTcpLatency(cleanHost, 443, timeoutMs = 2500)
        if (rtt > 0L) {
            SingleDiagnosticResult(
                title = "Ping Test (ICMP / TCP)",
                success = true,
                latencyMs = rtt,
                summary = "$rtt ms",
                details = "میزبان: $cleanHost",
                measuredAtMs = System.currentTimeMillis()
            )
        } else {
            SingleDiagnosticResult(
                title = "Ping Test (ICMP / TCP)",
                success = false,
                latencyMs = 0L,
                summary = "عدم پاسخ ($cleanHost)",
                details = "پاسخی از شبکه دریافت نشد",
                measuredAtMs = now
            )
        }
    }

    suspend fun runTcpTest(host: String, port: Int): SingleDiagnosticResult = withContext(Dispatchers.IO) {
        val cleanHost = host.trim().ifBlank { "1.1.1.1" }
        val safePort = if (port in 1..65535) port else 443
        var socket: Socket? = null
        try {
            val t0 = System.nanoTime()
            socket = Socket()
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(cleanHost, safePort), 3000)
            val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
            SingleDiagnosticResult(
                title = "TCP Handshake Test",
                success = true,
                latencyMs = elapsedMs,
                summary = "متصل شد • $elapsedMs ms",
                details = "TCP SYN/ACK به $cleanHost:$safePort برقرار شد",
                measuredAtMs = System.currentTimeMillis()
            )
        } catch (t: Throwable) {
            SingleDiagnosticResult(
                title = "TCP Handshake Test",
                success = false,
                latencyMs = 0L,
                summary = "ناموفق (${t.javaClass.simpleName})",
                details = "پورت $cleanHost:$safePort در دسترس نیست: ${t.message?.take(60) ?: "Timeout"}",
                measuredAtMs = System.currentTimeMillis()
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    suspend fun runDnsTest(
        domain: String = "cloudflare.com",
        viaTunnel: Boolean,
        socksPort: Int
    ): SingleDiagnosticResult = withContext(Dispatchers.IO) {
        val cleanDomain = domain.trim().ifBlank { "cloudflare.com" }
        val t0 = System.nanoTime()
        val systemResult = runCatching {
            InetAddress.getAllByName(cleanDomain)
                .mapNotNull { it.hostAddress }
                .take(3)
        }.getOrDefault(emptyList())
        val sysMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)

        // Also test DoH JSON lookup directly or through SOCKS5 tunnel
        val dohStart = System.nanoTime()
        val dohClient = buildDiagClient(viaTunnel, socksPort, timeoutSec = 5L)
        val dohResult = runCatching {
            val req = Request.Builder()
                .url("https://1.1.1.1/dns-query?name=$cleanDomain&type=A")
                .header("Accept", "application/dns-json")
                .build()
            dohClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList<String>()
                val json = JSONObject(resp.body?.string().orEmpty())
                val ans = json.optJSONArray("Answer") ?: return@use emptyList<String>()
                buildList {
                    for (i in 0 until ans.length()) {
                        val data = ans.optJSONObject(i)?.optString("data")
                        if (!data.isNullOrBlank()) add(data)
                    }
                }.take(3)
            }
        }.getOrDefault(emptyList())
        val dohMs = ((System.nanoTime() - dohStart) / 1_000_000L).coerceAtLeast(1L)

        val resolved = dohResult.ifEmpty { systemResult }
        val totalMs = if (dohResult.isNotEmpty()) dohMs else sysMs
        if (resolved.isNotEmpty()) {
            SingleDiagnosticResult(
                title = "DNS & DoH Test",
                success = true,
                latencyMs = totalMs,
                summary = "موفق • $totalMs ms",
                details = "دامنه $cleanDomain → ${resolved.joinToString(", ")} (${if (dohResult.isNotEmpty()) "DoH 1.1.1.1" else "System DNS"})",
                measuredAtMs = System.currentTimeMillis()
            )
        } else {
            SingleDiagnosticResult(
                title = "DNS & DoH Test",
                success = false,
                latencyMs = 0L,
                summary = "خطای تفکیک DNS",
                details = "تفکیک نام دامنه $cleanDomain انجام نشد",
                measuredAtMs = System.currentTimeMillis()
            )
        }
    }

    suspend fun runHttpTest(
        url: String = "https://www.gstatic.com/generate_204",
        viaTunnel: Boolean,
        socksPort: Int
    ): SingleDiagnosticResult = withContext(Dispatchers.IO) {
        val targetUrl = if (url.startsWith("https://")) url else "https://www.gstatic.com/generate_204"
        val client = buildDiagClient(viaTunnel, socksPort, timeoutSec = 6L)
        val t0 = System.nanoTime()
        runCatching {
            val req = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "PompNet-HttpCheck/3.0")
                .build()
            client.newCall(req).execute().use { resp ->
                val ms = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
                SingleDiagnosticResult(
                    title = "HTTPS Test",
                    success = resp.code in 200..399,
                    latencyMs = ms,
                    summary = "HTTP ${resp.code} • $ms ms",
                    details = "TLS معتبر • ${if (viaTunnel) "از طریق تونل VPN" else "اتصال مستقیم شبکه"}",
                    measuredAtMs = System.currentTimeMillis()
                )
            }
        }.getOrElse { err ->
            SingleDiagnosticResult(
                title = "HTTPS Test",
                success = false,
                latencyMs = 0L,
                summary = "ناموفق",
                details = err.message?.take(80) ?: "خطا در برقراری HTTPS",
                measuredAtMs = System.currentTimeMillis()
            )
        }
    }

    suspend fun runIpLookup(viaTunnel: Boolean, socksPort: Int): ExitIpInfo =
        NetworkDiagnosticsUtil.fetchExitIpInfo(useLocalSocksProxy = viaTunnel, socksPort = socksPort)

    /**
     * Genuine bounded HTTPS Speed Test (512 KB Download + 256 KB Upload) via Cloudflare Edge.
     * Measures actual transferred bytes / elapsed nanoseconds — never fabricated!
     */
    suspend fun runRealSpeedTest(
        viaTunnel: Boolean,
        socksPort: Int,
        onStageUpdate: (RealSpeedTestResult) -> Unit
    ): RealSpeedTestResult = withContext(Dispatchers.IO) {
        val speedClient = buildDiagClient(viaTunnel, socksPort, timeoutSec = 10L)
        onStageUpdate(
            RealSpeedTestResult(
                isRunning = true,
                stageLabel = "در حال تست واقعی دانلود…",
                viaTunnel = viaTunnel
            )
        )

        var downMbps = -1.0
        var downloadedBytes = 0L
        var errMsg: String? = null

        // 1. Download test (512 KB bounded payload)
        runCatching {
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/__down?bytes=524288")
                .header("Cache-Control", "no-store")
                .build()
            val t0 = System.nanoTime()
            speedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val stream = resp.body?.byteStream() ?: error("Empty download stream")
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    downloadedBytes += read
                }
            }
            val elapsedSec = ((System.nanoTime() - t0).coerceAtLeast(1_000_000L)) / 1_000_000_000.0
            downMbps = (downloadedBytes * 8.0) / (elapsedSec * 1_000_000.0)
        }.onFailure { err ->
            errMsg = "خطای تست دانلود: ${err.message?.take(60)}"
        }

        onStageUpdate(
            RealSpeedTestResult(
                isRunning = true,
                stageLabel = "در حال تست واقعی آپلود…",
                downloadMbps = downMbps,
                downloadedBytes = downloadedBytes,
                viaTunnel = viaTunnel,
                errorMessage = errMsg
            )
        )

        // 2. Upload test (256 KB payload)
        var upMbps = -1.0
        val uploadSize = 262_144
        val uploadPayload = ByteArray(uploadSize).also { SecureRandom().nextBytes(it) }
        runCatching {
            val req = Request.Builder()
                .url("https://speed.cloudflare.com/__up")
                .post(uploadPayload.toRequestBody("application/octet-stream".toMediaType()))
                .build()
            val t0 = System.nanoTime()
            speedClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
            }
            val elapsedSec = ((System.nanoTime() - t0).coerceAtLeast(1_000_000L)) / 1_000_000_000.0
            upMbps = (uploadSize * 8.0) / (elapsedSec * 1_000_000.0)
        }.onFailure { err ->
            val upErr = "خطای تست آپلود: ${err.message?.take(60)}"
            errMsg = if (errMsg == null) upErr else "$errMsg • $upErr"
        }

        val finalRes = RealSpeedTestResult(
            isRunning = false,
            stageLabel = if (downMbps >= 0.0 || upMbps >= 0.0) "تست سرعت کامل شد" else "تست سرعت ناموفق",
            downloadMbps = downMbps,
            uploadMbps = upMbps,
            downloadedBytes = downloadedBytes,
            uploadedBytes = if (upMbps >= 0.0) uploadSize.toLong() else 0L,
            viaTunnel = viaTunnel,
            errorMessage = errMsg,
            measuredAtMs = System.currentTimeMillis()
        )
        onStageUpdate(finalRes)
        finalRes
    }

    suspend fun runConfigHealthCheck(
        context: Context,
        item: FreeConfigItem,
        routingSettings: VpnRoutingSettings,
        isActiveTunnelForItem: Boolean
    ): ConfigHealthReport = withContext(Dispatchers.IO) {
        if (!item.isSupportedByCore) {
            return@withContext ConfigHealthReport(
                configId = item.id,
                configName = item.name,
                isRunning = false,
                validationOk = false,
                isHealthy = false,
                diagnosticMessage = item.unsupportedReason ?: "پروتکل پشتیبانی نمی‌شود",
                checkedAtMs = System.currentTimeMillis()
            )
        }
        val valErr = V2rayConfigGenerator.validateServerConfig(item.serverConfig)
        if (valErr != null) {
            return@withContext ConfigHealthReport(
                configId = item.id,
                configName = item.name,
                isRunning = false,
                validationOk = false,
                isHealthy = false,
                diagnosticMessage = valErr,
                checkedAtMs = System.currentTimeMillis()
            )
        }

        val tcpMs = if (LatencyTester.isTcpBasedProtocol(item.serverConfig)) {
            LatencyTester.testLatency(item.server, item.port, timeoutMs = 2000)
        } else -1L

        val xrayMs = testSingleConfigRealPing(context, item, routingSettings, isActiveTunnelForItem)
        val healthy = xrayMs > 0L

        ConfigHealthReport(
            configId = item.id,
            configName = item.name,
            isRunning = false,
            validationOk = true,
            tcpReachableMs = tcpMs,
            xrayRealDelayMs = xrayMs,
            isHealthy = healthy,
            diagnosticMessage = when {
                healthy -> "کانفیگ سالم است و پاسخ واقعی Xray با تاخیر ${xrayMs}ms دریافت شد."
                tcpMs > 0L -> "پورت TCP باز است (${tcpMs}ms) اما تونل Xray در دسترس‌سنجی تایم‌اوت شد."
                else -> "سرور پاسخ‌گو نیست یا مسدود شده است."
            },
            checkedAtMs = System.currentTimeMillis()
        )
    }

    private fun buildDiagClient(viaTunnel: Boolean, socksPort: Int, timeoutSec: Long): OkHttpClient {
        val b = strictHttpsClient.newBuilder()
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(timeoutSec, TimeUnit.SECONDS)
            .writeTimeout(timeoutSec, TimeUnit.SECONDS)
            .callTimeout(timeoutSec + 4L, TimeUnit.SECONDS)
        if (viaTunnel && socksPort in 1024..65535) {
            b.proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socksPort)))
        }
        return b.build()
    }
}
