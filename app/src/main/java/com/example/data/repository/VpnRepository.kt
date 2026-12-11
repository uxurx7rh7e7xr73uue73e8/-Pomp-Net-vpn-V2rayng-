package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.core.ConfigParser
import com.example.core.ExclusiveSubscriptions
import com.example.core.IranResilientDns
import com.example.core.VpnRoutingSettings
import com.example.data.db.ServerDao
import com.example.data.db.SubscriptionDao
import com.example.data.model.ServerConfig
import com.example.data.model.Subscription
import com.example.data.model.SubscriptionUsageInfo
import com.example.vpn.LatencyTester
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

class VpnRepository(
    private val serverDao: ServerDao,
    private val subscriptionDao: SubscriptionDao,
    context: Context
) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("pompnet_settings", Context.MODE_PRIVATE)
    private val subInfoPrefs: SharedPreferences = appContext.getSharedPreferences("pompnet_sub_info", Context.MODE_PRIVATE)
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val subInitMutex = Mutex()

    private val httpClient = OkHttpClient.Builder()
        .dns(IranResilientDns)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    companion object {
        private val SUB_ID_REGEX = Regex("^sub_(\\d+)_")
    }

    init {
        repoScope.launch {
            runCatching { ensureExclusiveSubscriptionsInitialized() }
            runCatching { autoUpdateDueSubscriptions() }
        }
    }

    suspend fun ensureExclusiveSubscriptionsInitialized() = withContext(Dispatchers.IO) {
        subInitMutex.withLock {
            val existingSubs = subscriptionDao.getAllSubscriptions().first()
            val allServersNow = serverDao.getAllServersSnapshot()

            for (spec in ExclusiveSubscriptions.SPECS) {
                var sub = existingSubs.firstOrNull {
                    ExclusiveSubscriptions.findSpecByUrl(it.url)?.index == spec.index
                }
                val subId = if (sub == null) {
                    val insertedId = subscriptionDao.insertSubscription(
                        Subscription(
                            name = spec.exclusiveName,
                            url = spec.url,
                            lastUpdate = 0L,
                            autoUpdate = true,
                            serverCount = 0
                        )
                    )
                    sub = subscriptionDao.getSubscriptionById(insertedId)
                    insertedId
                } else {
                    if (sub.name != spec.exclusiveName || sub.url != spec.url) {
                        val updatedSub = sub.copy(name = spec.exclusiveName, url = spec.url)
                        subscriptionDao.updateSubscription(updatedSub)
                        sub = updatedSub
                    }
                    sub.id
                }

                // Clear any previously leaked panel/sub URL from usage prefs for built-in exclusive subs
                if (!subInfoPrefs.getString("sub_${subId}_web", null).isNullOrBlank()) {
                    subInfoPrefs.edit()
                        .remove("sub_${subId}_web")
                        .remove("sub_${subId}_support")
                        .apply()
                    _subscriptionUsageMap.value = loadAllSubUsageInfo()
                }

                val existingForSub = allServersNow.filter { it.subscriptionId == subId }
                if (existingForSub.isEmpty()) {
                    val fallbackBody = ExclusiveSubscriptions.getFallbackPayload(appContext, spec.index)
                    if (!fallbackBody.isNullOrBlank()) {
                        val parsed = ConfigParser.parseSubscriptionContent(fallbackBody, subId)
                        if (parsed.isNotEmpty()) {
                            val sanitized = ExclusiveSubscriptions.sanitizeProtectedServers(spec.index, parsed)
                            serverDao.insertServers(sanitized)
                            subscriptionDao.updateStats(subId, System.currentTimeMillis(), sanitized.size)
                        }
                    } else {
                        repoScope.launch {
                            runCatching { updateSubscription(subId) }
                        }
                    }
                } else {
                    val needsSanitize = existingForSub.any {
                        !ExclusiveSubscriptions.isProtectedDisplayName(it.name, spec.index)
                    }
                    if (needsSanitize) {
                        val sanitized = ExclusiveSubscriptions.sanitizeProtectedServers(spec.index, existingForSub)
                        sanitized.forEach { serverDao.updateServer(it) }
                    }
                    if (sub != null && sub.serverCount != existingForSub.size) {
                        subscriptionDao.updateStats(subId, sub.lastUpdate.takeIf { it > 0L } ?: System.currentTimeMillis(), existingForSub.size)
                    }
                }
            }

            val selected = serverDao.getSelectedServer()
            val refreshedAll = serverDao.getAllServersSnapshot()
            if (selected == null || com.example.core.V2rayConfigGenerator.validateServerConfig(selected) != null) {
                ExclusiveSubscriptions.pickBestDefaultServer(refreshedAll)?.let { best ->
                    selectServer(best.id)
                }
            }
        }
    }

    val allServers: Flow<List<ServerConfig>> = serverDao.getAllServers()
    val allSubscriptions: Flow<List<Subscription>> = subscriptionDao.getAllSubscriptions()
    val selectedServerFlow: Flow<ServerConfig?> = serverDao.getSelectedServerFlow()

    private val _subscriptionUsageMap = MutableStateFlow<Map<Long, SubscriptionUsageInfo>>(loadAllSubUsageInfo())
    val subscriptionUsageMap: StateFlow<Map<Long, SubscriptionUsageInfo>> = _subscriptionUsageMap.asStateFlow()

    suspend fun getServerById(id: Long): ServerConfig? = serverDao.getServerById(id)

    suspend fun getSelectedServer(): ServerConfig? = serverDao.getSelectedServer()

    suspend fun addServer(server: ServerConfig): Long = withContext(Dispatchers.IO) {
        val id = serverDao.insertServer(server)
        val selected = serverDao.getSelectedServer()
        if (selected == null) {
            selectServer(id)
        }
        id
    }

    suspend fun addServers(servers: List<ServerConfig>): Int = withContext(Dispatchers.IO) {
        if (servers.isEmpty()) return@withContext 0
        val ids = serverDao.insertServers(servers)
        if (serverDao.getSelectedServer() == null && ids.isNotEmpty()) {
            selectServer(ids.first())
        }
        ids.size
    }

    private suspend fun isProtectedSubscriptionId(subId: Long?): Boolean {
        if (subId == null || subId <= 0L) return false
        val sub = subscriptionDao.getSubscriptionById(subId)
        return ExclusiveSubscriptions.isProtectedSubscription(sub)
    }

    suspend fun updateServer(server: ServerConfig) = withContext(Dispatchers.IO) {
        val current = if (server.id > 0L) serverDao.getServerById(server.id) else null
        if (isProtectedSubscriptionId(current?.subscriptionId ?: server.subscriptionId)) return@withContext
        serverDao.updateServer(server)
    }

    suspend fun deleteServer(server: ServerConfig) = withContext(Dispatchers.IO) {
        val current = if (server.id > 0L) serverDao.getServerById(server.id) else server
        if (isProtectedSubscriptionId((current ?: server).subscriptionId)) return@withContext
        serverDao.deleteServer(server)
    }

    suspend fun duplicateServer(server: ServerConfig) = withContext(Dispatchers.IO) {
        val current = if (server.id > 0L) serverDao.getServerById(server.id) else server
        if (isProtectedSubscriptionId((current ?: server).subscriptionId)) return@withContext
        val copy = server.copy(
            id = 0,
            name = "${server.name} (کپی)",
            isSelected = false
        )
        serverDao.insertServer(copy)
    }

    suspend fun selectServer(id: Long) = withContext(Dispatchers.IO) {
        serverDao.clearSelected()
        serverDao.setSelected(id)
    }

    suspend fun testServerLatency(server: ServerConfig): Long = withContext(Dispatchers.IO) {
        if (com.example.core.V2rayConfigGenerator.validateServerConfig(server) != null) {
            serverDao.updateLatency(server.id, 0L)
            return@withContext 0L
        }
        val settings = getRoutingSettings()
        val testUrl = settings.delayTestUrl.ifBlank { "https://www.gstatic.com/generate_204" }
        val activeState = com.example.vpn.XrayVpnService.sessionState.value
        val isActiveTunnel = activeState.status == com.example.data.model.VpnStatus.CONNECTED &&
            activeState.activeServerId == server.id
        val rawPing = LatencyTester.measureSelectedServerPing(
            context = appContext,
            server = server,
            settings = settings,
            isActiveTunnelForServer = isActiveTunnel,
            testUrl = testUrl
        )
        // 0L distinguishes "tested & timed out" from -1L ("untested")
        val normalized = if (rawPing > 0L) rawPing else 0L
        serverDao.updateLatency(server.id, normalized)
        normalized
    }

    suspend fun testServerTcpPing(server: ServerConfig): Long = withContext(Dispatchers.IO) {
        val rawPing = LatencyTester.testLatency(server.server, server.port, timeoutMs = 3000)
        val normalized = if (rawPing > 0L) rawPing else 0L
        serverDao.updateLatency(server.id, normalized)
        normalized
    }

    suspend fun testAllTcpPings(
        targetServers: List<ServerConfig>? = null,
        onServerPingDone: ((Long) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val list = targetServers ?: serverDao.getAllServersSnapshot()
        if (list.isEmpty()) return@withContext
        val semaphore = Semaphore(permits = 24)
        val batchMutex = Mutex()
        val pendingUpdates = mutableListOf<Pair<Long, Long>>()
        coroutineScope {
            list.map { server ->
                async {
                    try {
                        semaphore.withPermit {
                            val rawPing = LatencyTester.testIcmpOrTcpLatency(server.server, server.port, timeoutMs = 1400)
                            val normalized = if (rawPing > 0L) rawPing else 0L
                            var flushBatch: List<Pair<Long, Long>>? = null
                            batchMutex.withLock {
                                pendingUpdates.add(server.id to normalized)
                                if (pendingUpdates.size >= 6) {
                                    flushBatch = pendingUpdates.toList()
                                    pendingUpdates.clear()
                                }
                            }
                            flushBatch?.let { serverDao.updateLatencies(it) }
                        }
                    } finally {
                        onServerPingDone?.invoke(server.id)
                    }
                }
            }.awaitAll()
        }
        if (pendingUpdates.isNotEmpty()) {
            serverDao.updateLatencies(pendingUpdates.toList())
        }
    }

    suspend fun updateLatency(serverId: Long, latency: Long) = withContext(Dispatchers.IO) {
        serverDao.updateLatency(serverId, latency)
    }

    suspend fun testAllLatencies(
        targetServers: List<ServerConfig>? = null,
        onServerPingDone: ((Long) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val list = targetServers ?: serverDao.getAllServersSnapshot()
        if (list.isEmpty()) return@withContext

        val batchMutex = Mutex()
        val pendingUpdates = mutableListOf<Pair<Long, Long>>()
        suspend fun recordLatency(serverId: Long, latency: Long, flushSize: Int = 4) {
            var flushBatch: List<Pair<Long, Long>>? = null
            batchMutex.withLock {
                pendingUpdates.add(serverId to latency)
                if (pendingUpdates.size >= flushSize) {
                    flushBatch = pendingUpdates.toList()
                    pendingUpdates.clear()
                }
            }
            flushBatch?.let { serverDao.updateLatencies(it) }
            onServerPingDone?.invoke(serverId)
        }

        // Stage 1: Fast parallel TCP reachability pre-filter (1500ms budget for real-world 4G/LTE & DNS lookup)
        val tcpSem = Semaphore(permits = 32)
        val stage2Candidates = java.util.Collections.synchronizedList(mutableListOf<Pair<ServerConfig, Long>>())
        coroutineScope {
            list.map { server ->
                async {
                    if (com.example.core.V2rayConfigGenerator.validateServerConfig(server) != null) {
                        recordLatency(server.id, 0L, flushSize = 8)
                    } else if (LatencyTester.isTcpBasedProtocol(server)) {
                        val tcpMs = tcpSem.withPermit {
                            LatencyTester.quickTcpConnectCheck(server.server, server.port, 1500)
                        }
                        if (tcpMs > 0L) {
                            stage2Candidates.add(server to tcpMs)
                        } else {
                            recordLatency(server.id, 0L, flushSize = 8)
                        }
                    } else {
                        stage2Candidates.add(server to 120L)
                    }
                }
            }.awaitAll()
        }
        val flushMid = batchMutex.withLock {
            pendingUpdates.toList().also { pendingUpdates.clear() }
        }
        if (flushMid.isNotEmpty()) {
            serverDao.updateLatencies(flushMid)
        }

        // Stage 2: Genuine Xray Real Delay on TCP-alive & UDP nodes ordered fastest-TCP first (bounded 3 parallel Go probes)
        if (stage2Candidates.isNotEmpty()) {
            val xraySem = Semaphore(permits = 3)
            val routingSettings = getRoutingSettings()
            val testUrl = routingSettings.delayTestUrl.ifBlank { "https://www.gstatic.com/generate_204" }
            val ordered = stage2Candidates.sortedBy { it.second }
            coroutineScope {
                ordered.map { (server, _) ->
                    async {
                        xraySem.withPermit {
                            val rawPing = LatencyTester.testServerRealDelay(
                                context = appContext,
                                server = server,
                                settings = routingSettings,
                                testUrl = testUrl,
                                retrySecondary = true,
                                skipTcpPrecheck = true
                            )
                            val normalized = if (rawPing > 0L) rawPing else 0L
                            recordLatency(server.id, normalized, flushSize = 2)
                        }
                    }
                }.awaitAll()
            }
        }

        val flushEnd = batchMutex.withLock {
            pendingUpdates.toList().also { pendingUpdates.clear() }
        }
        if (flushEnd.isNotEmpty()) {
            serverDao.updateLatencies(flushEnd)
        }
    }

    suspend fun clearAllLatencies() = withContext(Dispatchers.IO) {
        serverDao.clearAllLatencies()
    }

    suspend fun removeDuplicateServers(): Int = withContext(Dispatchers.IO) {
        val protectedSubIds = ExclusiveSubscriptions.protectedSubscriptionIds(
            subscriptionDao.getAllSubscriptions().first()
        )
        val all = serverDao.getAllServersSnapshot()
        val seen = HashSet<String>()
        val duplicates = mutableListOf<ServerConfig>()
        // Prefer keeping selected or lowest-latency servers first; never touch protected exclusive subscriptions
        val prioritized = all.sortedWith(
            compareByDescending<ServerConfig> { it.isSelected }
                .thenBy { if (it.lastLatency > 0) 0 else 1 }
                .thenBy { if (it.lastLatency > 0) it.lastLatency else Long.MAX_VALUE }
        )
        for (s in prioritized) {
            if (ExclusiveSubscriptions.isProtectedServer(s, protectedSubIds)) continue
            val key = "${s.protocol.uppercase()}|${s.server.lowercase()}|${s.port}|${s.passwordOrUuid}|${s.transport}|${s.tlsSettings}"
            if (!seen.add(key)) {
                duplicates.add(s)
            }
        }
        if (duplicates.isNotEmpty()) {
            serverDao.deleteServers(duplicates)
        }
        duplicates.size
    }

    suspend fun removeFailedServers(): Int = withContext(Dispatchers.IO) {
        val protectedSubIds = ExclusiveSubscriptions.protectedSubscriptionIds(
            subscriptionDao.getAllSubscriptions().first()
        )
        val all = serverDao.getAllServersSnapshot()
        val failed = all.filter {
            it.lastLatency == 0L && !ExclusiveSubscriptions.isProtectedServer(it, protectedSubIds)
        }
        if (failed.isNotEmpty()) {
            serverDao.deleteServers(failed)
        }
        failed.size
    }

    // Subscription operations
    suspend fun addSubscription(name: String, url: String, autoUpdate: Boolean = true): Long = withContext(Dispatchers.IO) {
        val sub = Subscription(
            name = name,
            url = url,
            lastUpdate = 0L,
            autoUpdate = autoUpdate,
            serverCount = 0
        )
        val subId = subscriptionDao.insertSubscription(sub)
        updateSubscription(subId)
        subId
    }

    suspend fun updateSubscriptionMeta(sub: Subscription) = withContext(Dispatchers.IO) {
        val existing = subscriptionDao.getSubscriptionById(sub.id)
        val spec = ExclusiveSubscriptions.findSpecForSubscription(existing ?: sub)
        if (spec != null && existing != null) {
            // Only allow toggling autoUpdate on built-in exclusive subscriptions
            subscriptionDao.updateSubscription(
                existing.copy(
                    name = spec.exclusiveName,
                    url = spec.url,
                    autoUpdate = sub.autoUpdate
                )
            )
        } else if (!ExclusiveSubscriptions.isProtectedSubscription(existing) && !ExclusiveSubscriptions.isProtectedSubscription(sub)) {
            subscriptionDao.updateSubscription(sub)
        }
    }

    suspend fun updateSubscription(subscriptionId: Long): Result<Int> = withContext(Dispatchers.IO) {
        val sub = subscriptionDao.getSubscriptionById(subscriptionId)
            ?: return@withContext Result.failure(Exception("لینک اشتراک یافت نشد"))
        val exclusiveSpec = ExclusiveSubscriptions.findSpecForSubscription(sub)

        try {
            val request = Request.Builder()
                .url(sub.url)
                .header("User-Agent", "v2rayNG/1.10.0 (POMP NET MOHAMMAD & MoeinVenom)")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    if (exclusiveSpec != null) {
                        val count = ensureProtectedFallbackIfEmpty(subscriptionId, exclusiveSpec)
                        if (count > 0) return@withContext Result.success(count)
                    }
                    return@withContext Result.failure(Exception("پاسخ سرور اشتراک: ${response.code}"))
                }

                // Parse Subscription-Userinfo (never store protected raw URL into webPageUrl)
                parseAndSaveSubscriptionHeaders(
                    subId = subscriptionId,
                    userInfoHeader = response.header("Subscription-Userinfo") ?: response.header("subscription-userinfo"),
                    supportUrl = if (exclusiveSpec != null) null else (response.header("Support-Url") ?: response.header("support-url")),
                    webPageUrl = if (exclusiveSpec != null) null else (response.header("Profile-Web-Page-Url") ?: response.header("profile-web-page-url") ?: sub.url)
                )

                val bodyStr = response.body?.string() ?: ""
                val rawParsed = ConfigParser.parseSubscriptionContent(bodyStr, subscriptionId)
                val parsedServers = if (exclusiveSpec != null) {
                    ExclusiveSubscriptions.sanitizeProtectedServers(exclusiveSpec.index, rawParsed)
                } else {
                    rawParsed
                }

                if (parsedServers.isNotEmpty()) {
                    val wasSelectedFromThisSub = serverDao.getSelectedServer()?.subscriptionId == subscriptionId
                    serverDao.deleteServersBySubscription(subscriptionId)
                    val insertedIds = serverDao.insertServers(parsedServers)

                    subscriptionDao.updateStats(
                        subscriptionId,
                        System.currentTimeMillis(),
                        parsedServers.size
                    )

                    if ((wasSelectedFromThisSub || serverDao.getSelectedServer() == null) && insertedIds.isNotEmpty()) {
                        val allNow = serverDao.getAllServersSnapshot().filter { it.subscriptionId == subscriptionId }
                        val best = ExclusiveSubscriptions.pickBestDefaultServer(allNow)
                        selectServer(best?.id ?: insertedIds.first())
                    }
                    Result.success(parsedServers.size)
                } else if (exclusiveSpec != null) {
                    val count = ensureProtectedFallbackIfEmpty(subscriptionId, exclusiveSpec)
                    Result.success(count)
                } else {
                    subscriptionDao.updateStats(subscriptionId, System.currentTimeMillis(), 0)
                    Result.success(0)
                }
            }
        } catch (e: Exception) {
            if (exclusiveSpec != null) {
                val count = ensureProtectedFallbackIfEmpty(subscriptionId, exclusiveSpec)
                if (count > 0) return@withContext Result.success(count)
            }
            Result.failure(e)
        }
    }

    private suspend fun ensureProtectedFallbackIfEmpty(
        subscriptionId: Long,
        spec: ExclusiveSubscriptions.SubSpec
    ): Int {
        val existing = serverDao.getAllServersSnapshot().filter { it.subscriptionId == subscriptionId }
        if (existing.isNotEmpty()) {
            subscriptionDao.updateStats(subscriptionId, System.currentTimeMillis(), existing.size)
            return existing.size
        }
        val fallbackBody = ExclusiveSubscriptions.getFallbackPayload(appContext, spec.index) ?: return 0
        val parsed = ConfigParser.parseSubscriptionContent(fallbackBody, subscriptionId)
        if (parsed.isEmpty()) return 0
        val sanitized = ExclusiveSubscriptions.sanitizeProtectedServers(spec.index, parsed)
        val insertedIds = serverDao.insertServers(sanitized)
        subscriptionDao.updateStats(subscriptionId, System.currentTimeMillis(), sanitized.size)
        if (serverDao.getSelectedServer() == null && insertedIds.isNotEmpty()) {
            val allNow = serverDao.getAllServersSnapshot().filter { it.subscriptionId == subscriptionId }
            val best = ExclusiveSubscriptions.pickBestDefaultServer(allNow)
            selectServer(best?.id ?: insertedIds.first())
        }
        return sanitized.size
    }

    suspend fun autoUpdateDueSubscriptions(): Int = withContext(Dispatchers.IO) {
        val intervalMs = TimeUnit.HOURS.toMillis(getSubAutoUpdateHours().toLong().coerceAtLeast(1L))
        val now = System.currentTimeMillis()
        val subs = subscriptionDao.getAllSubscriptions().first()
        var updatedCount = 0
        subs.filter { it.autoUpdate && (now - it.lastUpdate >= intervalMs) }.forEach { sub ->
            val res = updateSubscription(sub.id)
            if (res.isSuccess) updatedCount++
        }
        updatedCount
    }

    suspend fun updateAllSubscriptionsNow(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val subs = subscriptionDao.getAllSubscriptions().first()
        var successSubs = 0
        var totalServers = 0
        subs.forEach { sub ->
            val res = updateSubscription(sub.id)
            if (res.isSuccess) {
                successSubs++
                totalServers += res.getOrDefault(0)
            }
        }
        successSubs to totalServers
    }

    suspend fun deleteSubscription(sub: Subscription, deleteServers: Boolean = true) = withContext(Dispatchers.IO) {
        val stored = subscriptionDao.getSubscriptionById(sub.id) ?: sub
        if (ExclusiveSubscriptions.isProtectedSubscription(stored)) return@withContext
        subscriptionDao.deleteSubscription(sub)
        removeSubUsageInfo(sub.id)
        if (deleteServers) {
            serverDao.deleteServersBySubscription(sub.id)
        }
    }

    private fun parseAndSaveSubscriptionHeaders(
        subId: Long,
        userInfoHeader: String?,
        supportUrl: String?,
        webPageUrl: String?
    ) {
        val fields = mutableMapOf<String, Long>()
        if (!userInfoHeader.isNullOrBlank()) {
            userInfoHeader.split(';').forEach { part ->
                val idx = part.indexOf('=')
                if (idx > 0) {
                    val key = part.substring(0, idx).trim().lowercase(Locale.ROOT)
                    val rawVal = part.substring(idx + 1).trim()
                    val num = rawVal.toLongOrNull() ?: rawVal.toDoubleOrNull()?.takeIf { it.isFinite() }?.toLong()
                    if (num != null) {
                        fields[key] = num.coerceAtLeast(0L)
                    }
                }
            }
        }
        val rawExpire = fields["expire"] ?: 0L
        val normalizedExpire = if (rawExpire >= 100_000_000_000L) rawExpire / 1000L else rawExpire
        val safeSupport = sanitizeHttpOrTgUrl(supportUrl)
        val safeWeb = sanitizeHttpOrTgUrl(webPageUrl)

        if (fields.isEmpty() && safeSupport == null && safeWeb == null) return

        val info = SubscriptionUsageInfo(
            uploadBytes = fields["upload"] ?: 0L,
            downloadBytes = fields["download"] ?: 0L,
            totalBytes = fields["total"] ?: 0L,
            expireEpochSeconds = normalizedExpire,
            supportUrl = safeSupport,
            webPageUrl = safeWeb
        )

        subInfoPrefs.edit()
            .putLong("sub_${subId}_up", info.uploadBytes)
            .putLong("sub_${subId}_down", info.downloadBytes)
            .putLong("sub_${subId}_total", info.totalBytes)
            .putLong("sub_${subId}_expire", info.expireEpochSeconds)
            .putString("sub_${subId}_support", info.supportUrl)
            .putString("sub_${subId}_web", info.webPageUrl)
            .apply()

        _subscriptionUsageMap.value = loadAllSubUsageInfo()
    }

    private fun removeSubUsageInfo(subId: Long) {
        subInfoPrefs.edit()
            .remove("sub_${subId}_up")
            .remove("sub_${subId}_down")
            .remove("sub_${subId}_total")
            .remove("sub_${subId}_expire")
            .remove("sub_${subId}_support")
            .remove("sub_${subId}_web")
            .apply()
        _subscriptionUsageMap.value = loadAllSubUsageInfo()
    }

    private fun loadAllSubUsageInfo(): Map<Long, SubscriptionUsageInfo> {
        val result = mutableMapOf<Long, SubscriptionUsageInfo>()
        val ids = subInfoPrefs.all.keys
            .mapNotNull { SUB_ID_REGEX.find(it)?.groupValues?.get(1)?.toLongOrNull() }
            .toSet()
        for (id in ids) {
            result[id] = SubscriptionUsageInfo(
                uploadBytes = subInfoPrefs.getLong("sub_${id}_up", 0L),
                downloadBytes = subInfoPrefs.getLong("sub_${id}_down", 0L),
                totalBytes = subInfoPrefs.getLong("sub_${id}_total", 0L),
                expireEpochSeconds = subInfoPrefs.getLong("sub_${id}_expire", 0L),
                supportUrl = subInfoPrefs.getString("sub_${id}_support", null),
                webPageUrl = subInfoPrefs.getString("sub_${id}_web", null)
            )
        }
        return result
    }

    private fun sanitizeHttpOrTgUrl(raw: String?): String? {
        val v = raw?.trim()?.takeIf { it.isNotEmpty() && it.length <= 2048 } ?: return null
        val scheme = runCatching { URI(v).scheme?.lowercase(Locale.ROOT) }.getOrNull() ?: return null
        return if (scheme in setOf("http", "https", "tg")) v else null
    }

    // Settings
    fun isBatterySaverMode(): Boolean = prefs.getBoolean("battery_saver_mode", false)

    fun getRoutingSettings(): VpnRoutingSettings {
        return VpnRoutingSettings(
            bypassLan = prefs.getBoolean("bypass_lan", true),
            bypassIran = prefs.getBoolean("bypass_iran", true),
            blockAds = prefs.getBoolean("block_ads", false),
            routingMode = prefs.getString("routing_mode", "BYPASS_LAN") ?: "BYPASS_LAN",
            domainStrategy = prefs.getString("domain_strategy", "IPOnDemand") ?: "IPOnDemand",
            customDirectRules = prefs.getString("custom_direct_rules", "") ?: "",
            customProxyRules = prefs.getString("custom_proxy_rules", "") ?: "",
            customBlockRules = prefs.getString("custom_block_rules", "") ?: "",
            enableIpv6 = prefs.getBoolean("enable_ipv6", false),
            forwardUdp = prefs.getBoolean("forward_udp", true),
            enableSniffing = prefs.getBoolean("enable_sniffing", true),
            sniffingRouteOnly = prefs.getBoolean("sniffing_route_only", false),
            enableMux = prefs.getBoolean("enable_mux", false),
            muxConcurrency = prefs.getInt("mux_concurrency", 8),
            muxXudpConcurrency = prefs.getInt("mux_xudp_concurrency", 8),
            allowInsecureGlobal = prefs.getBoolean("allow_insecure_global", false),
            logLevel = prefs.getString("log_level", "warning") ?: "warning",
            primaryDns = prefs.getString("primary_dns", "1.1.1.1") ?: "1.1.1.1",
            secondaryDns = prefs.getString("secondary_dns", "8.8.8.8") ?: "8.8.8.8",
            localSocksPort = prefs.getInt("local_socks_port", 10808),
            localHttpPort = prefs.getInt("local_http_port", 10809),
            perAppMode = prefs.getString("per_app_mode", "ALL") ?: "ALL",
            selectedPackages = prefs.getStringSet("selected_packages", emptySet()) ?: emptySet(),
            enableFragment = prefs.getBoolean("enable_fragment", true),
            fragmentLength = prefs.getString("fragment_length", "20-60") ?: "20-60",
            fragmentInterval = prefs.getString("fragment_interval", "5-15") ?: "5-15",
            selectedDnsPreset = prefs.getString("selected_dns_preset", "کلودفلر (Cloudflare)") ?: "کلودفلر (Cloudflare)",
            allowLanConnection = prefs.getBoolean("allow_lan_connection", false),
            enableFakeDns = prefs.getBoolean("enable_fake_dns", false),
            enableLocalDns = prefs.getBoolean("enable_local_dns", true),
            delayTestUrl = prefs.getString("delay_test_url", "https://www.gstatic.com/generate_204") ?: "https://www.gstatic.com/generate_204",
            vpnMtu = prefs.getInt("vpn_mtu", 1500),
            batterySaverMode = prefs.getBoolean("battery_saver_mode", false),
            blockQuic = prefs.getBoolean("block_quic", true),
            globalFingerprint = prefs.getString("global_fingerprint", "") ?: "",
            fragmentPackets = prefs.getString("fragment_packets", "1-3")?.let {
                if (it.isBlank() || it.equals("tlshello", ignoreCase = true)) "1-3" else it
            } ?: "1-3",
            domainMatcher = prefs.getString("domain_matcher", "hybrid") ?: "hybrid",
            dnsStrategy = prefs.getString("dns_strategy", "UseIPv4") ?: "UseIPv4",
            chainOverWarp = prefs.getBoolean("chain_over_warp", false),
            warpChainPrivateKey = prefs.getString("warp_chain_priv", "") ?: "",
            warpChainPublicKey = prefs.getString("warp_chain_pub", "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=") ?: "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo=",
            warpChainEndpoint = prefs.getString("warp_chain_ep", "162.159.192.1") ?: "162.159.192.1",
            warpChainPort = prefs.getInt("warp_chain_port", 2408),
            warpChainAddress = prefs.getString("warp_chain_addr", "172.16.0.2/32") ?: "172.16.0.2/32",
            warpChainReserved = prefs.getString("warp_chain_res", "") ?: ""
        )
    }

    fun saveRoutingSettings(settings: VpnRoutingSettings) {
        prefs.edit()
            .putBoolean("bypass_lan", settings.bypassLan)
            .putBoolean("bypass_iran", settings.bypassIran)
            .putBoolean("block_ads", settings.blockAds)
            .putString("routing_mode", settings.routingMode)
            .putString("domain_strategy", settings.domainStrategy)
            .putString("custom_direct_rules", settings.customDirectRules)
            .putString("custom_proxy_rules", settings.customProxyRules)
            .putString("custom_block_rules", settings.customBlockRules)
            .putBoolean("enable_ipv6", settings.enableIpv6)
            .putBoolean("forward_udp", settings.forwardUdp)
            .putBoolean("enable_sniffing", settings.enableSniffing)
            .putBoolean("sniffing_route_only", settings.sniffingRouteOnly)
            .putBoolean("enable_mux", settings.enableMux)
            .putInt("mux_concurrency", settings.muxConcurrency)
            .putInt("mux_xudp_concurrency", settings.muxXudpConcurrency)
            .putBoolean("allow_insecure_global", settings.allowInsecureGlobal)
            .putString("log_level", settings.logLevel)
            .putString("primary_dns", settings.primaryDns)
            .putString("secondary_dns", settings.secondaryDns)
            .putInt("local_socks_port", settings.localSocksPort)
            .putInt("local_http_port", settings.localHttpPort)
            .putString("per_app_mode", settings.perAppMode)
            .putStringSet("selected_packages", settings.selectedPackages)
            .putBoolean("enable_fragment", settings.enableFragment)
            .putString("fragment_length", settings.fragmentLength)
            .putString("fragment_interval", settings.fragmentInterval)
            .putString("selected_dns_preset", settings.selectedDnsPreset)
            .putBoolean("allow_lan_connection", settings.allowLanConnection)
            .putBoolean("enable_fake_dns", settings.enableFakeDns)
            .putBoolean("enable_local_dns", settings.enableLocalDns)
            .putString("delay_test_url", settings.delayTestUrl)
            .putInt("vpn_mtu", settings.vpnMtu)
            .putBoolean("battery_saver_mode", settings.batterySaverMode)
            .putBoolean("block_quic", settings.blockQuic)
            .putString("global_fingerprint", settings.globalFingerprint)
            .putString("fragment_packets", settings.fragmentPackets)
            .putString("domain_matcher", settings.domainMatcher)
            .putString("dns_strategy", settings.dnsStrategy)
            .putBoolean("chain_over_warp", settings.chainOverWarp)
            .putString("warp_chain_priv", settings.warpChainPrivateKey)
            .putString("warp_chain_pub", settings.warpChainPublicKey)
            .putString("warp_chain_ep", settings.warpChainEndpoint)
            .putInt("warp_chain_port", settings.warpChainPort)
            .putString("warp_chain_addr", settings.warpChainAddress)
            .putString("warp_chain_res", settings.warpChainReserved)
            .apply()
    }

    fun isStartOnBootEnabled(): Boolean = prefs.getBoolean("start_on_boot", false)

    fun setStartOnBoot(enabled: Boolean) {
        prefs.edit().putBoolean("start_on_boot", enabled).apply()
    }

    fun isAutoReconnectEnabled(): Boolean = prefs.getBoolean("auto_reconnect", true)

    fun setAutoReconnect(enabled: Boolean) {
        prefs.edit().putBoolean("auto_reconnect", enabled).apply()
    }

    fun getSubAutoUpdateHours(): Int = prefs.getInt("sub_auto_update_hours", 6)

    fun setSubAutoUpdateHours(hours: Int) {
        prefs.edit().putInt("sub_auto_update_hours", hours.coerceIn(1, 168)).apply()
    }

    fun getAppColorTheme(): String =
        prefs.getString("app_color_theme", "pomp_default") ?: "pomp_default"

    fun setAppColorTheme(themeId: String) {
        prefs.edit().putString("app_color_theme", themeId).apply()
    }

    fun getAppLanguage(): String =
        prefs.getString("app_language", "fa") ?: "fa"

    fun setAppLanguage(langCode: String) {
        prefs.edit().putString("app_language", langCode).apply()
    }

    fun getServerSortMode(): String =
        prefs.getString("server_sort_mode", com.example.core.ServerSortMode.LATENCY_ASC.id)
            ?: com.example.core.ServerSortMode.LATENCY_ASC.id

    fun setServerSortMode(modeId: String) {
        prefs.edit().putString("server_sort_mode", modeId).apply()
    }

    fun getCustomServerOrder(): List<Long> {
        val raw = prefs.getString("custom_server_order", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toLongOrNull() }
    }

    fun setCustomServerOrder(orderIds: List<Long>) {
        prefs.edit().putString("custom_server_order", orderIds.joinToString(",")).apply()
    }

    fun getFavoriteServerIds(): Set<Long> {
        val raw = prefs.getStringSet("favorite_server_ids", emptySet()) ?: emptySet()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun setFavoriteServerIds(ids: Set<Long>) {
        prefs.edit().putStringSet("favorite_server_ids", ids.map { it.toString() }.toSet()).apply()
    }
}
