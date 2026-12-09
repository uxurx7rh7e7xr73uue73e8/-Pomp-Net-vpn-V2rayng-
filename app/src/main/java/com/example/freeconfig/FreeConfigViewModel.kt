package com.example.freeconfig

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PompApplication
import com.example.core.CoreLogManager
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.core.XrayNativeBridge
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStatus
import com.example.vpn.XrayVpnService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Independent ViewModel managing the POMP NET FREE CONFIG ecosystem:
 * - Isolated from personal servers/subscriptions (zero DB mixing).
 * - Deduplicated HTTPS fetching, authorized API endpoint support, manual & screen-entry sync,
 *   URI/Subscription/Xray-JSON importing, search/filter/sort,
 *   real Ping/Speed/Health diagnostics, and direct real Xray VPN connection.
 */
class FreeConfigViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val fetchMutex = Mutex()
    private val storageMutex = Mutex()
    @Volatile
    private var autoLoopStarted = false

    val sessionState: StateFlow<VpnSessionState> = XrayVpnService.sessionState

    private val initialItems = FreeConfigStorage.loadItems(appContext).distinctBy { it.id }
    private val initialMeta = FreeConfigStorage.loadMetadata(appContext)

    private val _items = MutableStateFlow(initialItems)
    val items: StateFlow<List<FreeConfigItem>> = _items.asStateFlow()

    private val _filter = MutableStateFlow(FreeConfigFilter())
    val filter: StateFlow<FreeConfigFilter> = _filter.asStateFlow()

    private val _selectedConfigId = MutableStateFlow(initialMeta.selectedFreeConfigId)
    val selectedConfigId: StateFlow<String?> = _selectedConfigId.asStateFlow()

    private val _autoUpdateEnabled = MutableStateFlow(initialMeta.autoUpdateEnabled)
    val autoUpdateEnabled: StateFlow<Boolean> = _autoUpdateEnabled.asStateFlow()

    private val _autoUpdateIntervalHours = MutableStateFlow(initialMeta.autoUpdateIntervalHours)
    val autoUpdateIntervalHours: StateFlow<Int> = _autoUpdateIntervalHours.asStateFlow()

    private val _autoReconnectEnabled = MutableStateFlow(initialMeta.autoReconnectEnabled)
    val autoReconnectEnabled: StateFlow<Boolean> = _autoReconnectEnabled.asStateFlow()

    @Volatile
    private var authorizedApiUrlCache: String = initialMeta.authorizedApiUrl

    @Volatile
    private var authorizedApiTokenCache: String = initialMeta.authorizedApiToken

    private val _sourceStatus = MutableStateFlow(
        FreeConfigSourceStatus(
            mahsaOfficialApiAvailable = initialMeta.authorizedApiUrl.isNotBlank(),
            authorizedApiUrl = initialMeta.authorizedApiUrl,
            lastUpdatedMs = initialMeta.lastUpdatedMs,
            lastAddedCount = initialMeta.lastAddedCount,
            lastSkippedDuplicates = initialMeta.lastSkippedDuplicates,
            lastError = initialMeta.lastError
        )
    )
    val sourceStatus: StateFlow<FreeConfigSourceStatus> = _sourceStatus.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _testingConfigIds = MutableStateFlow<Set<String>>(emptySet())
    val testingConfigIds: StateFlow<Set<String>> = _testingConfigIds.asStateFlow()

    private val _speedTestingConfigId = MutableStateFlow<String?>(null)
    val speedTestingConfigId: StateFlow<String?> = _speedTestingConfigId.asStateFlow()

    private val _toolsState = MutableStateFlow(NetworkToolsState())
    val toolsState: StateFlow<NetworkToolsState> = _toolsState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val protocolMatrix: List<ProtocolSupportInfo> = ProtocolSupportInfo.getCoreCompatibilityMatrix()

    val filteredItems: StateFlow<List<FreeConfigItem>> = combine(
        _items,
        _filter
    ) { list, f ->
        applyFilterAndSort(list, f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), applyFilterAndSort(initialItems, FreeConfigFilter()))

    init {
        // Observe background vault ping updates written by XrayVpnService
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                FreeConfigStorage.vaultRevision.collect { rev ->
                    if (rev > 0L) {
                        val fresh = FreeConfigStorage.loadItems(appContext)
                        if (fresh.isNotEmpty()) {
                            val pingMap = fresh.associateBy { it.id }
                            _items.update { current ->
                                current.map { item ->
                                    val synced = pingMap[item.id]
                                    if (synced != null && synced.lastTestedAtMs > item.lastTestedAtMs) {
                                        item.copy(
                                            pingMs = synced.pingMs,
                                            lastTestedAtMs = synced.lastTestedAtMs,
                                            serverConfig = item.serverConfig.copy(lastLatency = synced.pingMs)
                                        )
                                    } else item
                                }.distinctBy { it.id }
                            }
                        }
                    }
                }
            }
        }
        // Sync geo locations live when NetworkDiagnosticsUtil resolves server IPs
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                NetworkDiagnosticsUtil.geoCacheVersion.collect {
                    applyResolvedGeoToItems()
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            if (_items.value.isNotEmpty()) {
                runCatching {
                    val servers = _items.value.map { it.serverConfig }
                    NetworkDiagnosticsUtil.resolveServersGeoLocations(servers)
                }
            }
        }
    }

    /**
     * Called lazily when the user opens POMP NET FREE CONFIG so cold boot remains instant and zero-lag.
     */
    fun onScreenEntered() {
        if (_items.value.isEmpty() && !_isRefreshing.value) {
            refreshFreeConfigs(manual = false)
        }
        if (autoLoopStarted) return
        autoLoopStarted = true
        viewModelScope.launch {
            delay(400L)
            while (true) {
                try {
                    val meta = _sourceStatus.value
                    val intervalMs = 5 * 60_000L // Automatically refresh every 5 minutes
                    val needsInitialData = _items.value.isEmpty()
                    val due = meta.lastUpdatedMs == 0L || (System.currentTimeMillis() - meta.lastUpdatedMs >= intervalMs)
                    if ((needsInitialData || (isNetworkValidated() && _autoUpdateEnabled.value && due)) && !_isRefreshing.value) {
                        refreshFreeConfigs(manual = false)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    CoreLogManager.w("FreeConfigVM", "Auto-sync loop error: ${t.message}")
                }
                delay(20_000L)
            }
        }
    }

    /**
     * Called when opening the dedicated Mahsa v19 tab: starts auto-sync AND auto-loads official
     * Mahsa resources (MCI/MTN, JSON Fragment/Noise, WARP, Serverless) if not present yet.
     */
    fun onMahsaEngineEntered() {
        onScreenEntered()
        val hasMahsa = _items.value.any {
            it.sourceLabel.contains("مهسا", true) ||
                it.sourceLabel.contains("همراه اول", true) ||
                it.sourceLabel.contains("ایرانسل", true)
        }
        if (!hasMahsa && !_isRefreshing.value) {
            fetchMahsaV19Pack()
        }
    }

    fun addServerlessMahsaFragmentConfig(routing: VpnRoutingSettings = getRoutingSettings()) {
        val packets = routing.fragmentPackets.ifBlank { "1-3" }
        val length = routing.fragmentLength.ifBlank { "15-35" }
        val interval = routing.fragmentInterval.ifBlank { "5-15" }
        val item = FreeConfigNetworkEngine.buildMahsaServerlessFragmentConfig(packets, length, interval)
        if (item == null) {
            _actionMessage.value = "ساخت پروفایل سرورلس مهسا ناموفق بود"
            return
        }
        val existing = _items.value.filterNot { it.sourceLabel == "مهسا سرورلس" }
        val updated = (listOf(item) + existing).distinctBy { it.id }.take(250)
        updateAndSaveItems(updated)
        selectConfig(item.id)
        testSinglePing(item)
        _actionMessage.value = "پروفایل سرورلس مهسا (TLS Fragment مستقیم $packets / $length) ساخته و آماده اتصال شد ⚡"
    }

    fun fetchAndFocusPack(sourceFilterKey: String) {
        updateFilter { it.copy(sourceFilter = sourceFilterKey) }
        val matching = _items.value.filter { item ->
            when (sourceFilterKey) {
                "MAHSA" -> item.sourceLabel.contains("همراه اول", true) ||
                    item.sourceLabel.contains("ایرانسل", true) ||
                    item.sourceLabel.contains("مهسا", true)
                "JUMP_JUMP" -> item.sourceLabel.contains("جامپ جامپ", true) ||
                    item.name.contains("جامپ جامپ", true)
                else -> true
            }
        }
        if (matching.isEmpty()) {
            refreshFreeConfigs(manual = true)
        } else {
            testBatchPing(matching.take(8))
            _actionMessage.value = "${matching.size} کانفیگ فعال یافت شد — در حال تست پینگ واقعی…"
        }
    }

    fun setAuthorizedApiEndpoint(rawUrl: String, rawToken: String) {
        val cleanUrl = rawUrl.trim()
        val cleanToken = rawToken.trim()
        if (cleanUrl.isNotBlank() && !FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl(cleanUrl)) {
            _actionMessage.value = "برای امنیت فقط آدرس API با پروتکل HTTPS و دامنه معتبر پذیرفته می‌شود."
            return
        }
        authorizedApiUrlCache = cleanUrl
        authorizedApiTokenCache = cleanToken
        _sourceStatus.update {
            it.copy(
                mahsaOfficialApiAvailable = cleanUrl.isNotBlank(),
                authorizedApiUrl = cleanUrl
            )
        }
        persistMetadata(authorizedApiUrl = cleanUrl, authorizedApiToken = cleanToken)
        if (cleanUrl.isNotBlank()) {
            _actionMessage.value = "آدرس API مجاز ذخیره شد؛ در حال دریافت کانفیگ‌های جدید…"
            refreshFreeConfigs(manual = true)
        } else {
            _actionMessage.value = "API اختصاصی غیرفعال شد"
        }
    }

    private fun getRoutingSettings(): VpnRoutingSettings {
        return runCatching {
            (getApplication<Application>() as PompApplication).repository.getRoutingSettings()
        }.getOrDefault(VpnRoutingSettings())
    }

    private fun isNetworkValidated(): Boolean {
        return runCatching {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun updateFilter(transform: (FreeConfigFilter) -> FreeConfigFilter) {
        _filter.update(transform)
    }

    fun selectConfig(id: String) {
        _selectedConfigId.value = id
        persistMetadata(selectedId = id)
    }

    fun toggleConfigEnabled(id: String) {
        val current = _items.value
        val updated = current.map { item ->
            if (item.id == id && item.isSupportedByCore) {
                item.copy(isEnabled = !item.isEnabled)
            } else {
                item
            }
        }
        updateAndSaveItems(updated)
    }

    fun deleteConfig(id: String) {
        val updated = _items.value.filterNot { it.id == id }
        if (_selectedConfigId.value == id) {
            val nextSel = updated.firstOrNull { it.isEnabled && it.isSupportedByCore }?.id
            _selectedConfigId.value = nextSel
            persistMetadata(selectedId = nextSel)
        }
        updateAndSaveItems(updated)
        _actionMessage.value = "کانفیگ از لیست رایگان حذف شد"
    }

    fun clearUnhealthyConfigs() {
        val before = _items.value.size
        val updated = _items.value.filter { it.pingMs != 0L && it.isSupportedByCore }
        val removed = before - updated.size
        updateAndSaveItems(updated)
        _actionMessage.value = if (removed > 0) "$removed کانفیگ ناسالم/نامعتبر حذف شد" else "کانفیگ ناسالمی وجود نداشت"
    }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        _autoUpdateEnabled.value = enabled
        persistMetadata(autoUpdate = enabled)
    }

    fun setAutoUpdateIntervalHours(hours: Int) {
        val safe = hours.coerceIn(1, 24)
        _autoUpdateIntervalHours.value = safe
        persistMetadata(intervalHours = safe)
    }

    fun setAutoReconnectEnabled(enabled: Boolean) {
        _autoReconnectEnabled.value = enabled
        persistMetadata(autoReconnect = enabled)
    }

    fun refreshFreeConfigs(manual: Boolean = true) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            fetchMutex.withLock {
                _isRefreshing.value = true
                try {
                    val existingKeys = _items.value.mapTo(HashSet()) { it.dedupKey }
                    val res = FreeConfigNetworkEngine.fetchPublicHttpsFreeConfigs(
                        existingDedupKeys = existingKeys,
                        maxItems = 96,
                        authorizedApiUrl = authorizedApiUrlCache,
                        authorizedApiToken = authorizedApiTokenCache
                    )
                    val merged = (res.items + _items.value).distinctBy { it.id }.take(250)
                    if (res.items.isNotEmpty()) {
                        updateAndSaveItems(merged)
                        if (_selectedConfigId.value == null) {
                            merged.firstOrNull { it.isSupportedByCore && it.isEnabled }?.let {
                                _selectedConfigId.value = it.id
                                persistMetadata(selectedId = it.id)
                            }
                        }
                    }

                    val now = System.currentTimeMillis()
                    _sourceStatus.update {
                        it.copy(
                            lastUpdatedMs = if (res.succeededFeeds > 0 || res.items.isNotEmpty()) now else it.lastUpdatedMs,
                            lastAddedCount = res.items.size,
                            lastSkippedDuplicates = res.skippedDuplicates,
                            activeHttpsFeedsCount = res.succeededFeeds,
                            lastError = res.errorMessage
                        )
                    }
                    persistMetadata(
                        lastUpdatedMs = if (res.succeededFeeds > 0 || res.items.isNotEmpty()) now else _sourceStatus.value.lastUpdatedMs,
                        addedCount = res.items.size,
                        skippedDup = res.skippedDuplicates,
                        lastError = res.errorMessage
                    )

                    if (res.items.isNotEmpty()) {
                        viewModelScope.launch(Dispatchers.IO) {
                            runCatching {
                                NetworkDiagnosticsUtil.resolveServersGeoLocations(res.items.map { it.serverConfig })
                            }
                        }
                        testBatchPing(res.items.take(8))
                    }

                    if (manual) {
                        _actionMessage.value = when {
                            res.items.isNotEmpty() -> "${res.items.size} کانفیگ جدید دریافت شد (${res.skippedDuplicates} تکراری نادیده گرفته شد)"
                            res.errorMessage != null -> res.errorMessage
                            else -> "کانفیگ جدیدی نسبت به لیست فعلی یافت نشد (${res.skippedDuplicates} تکراری)"
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    CoreLogManager.e("FreeConfigVM", "refreshFreeConfigs error: ${t.message}")
                    if (manual) {
                        _actionMessage.value = "خطا در دریافت کانفیگ‌های رایگان: ${t.localizedMessage ?: "بررسی اینترنت"}"
                    }
                } finally {
                    _isRefreshing.value = false
                }
            }
        }
    }

    fun importLinksOrJson(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            _actionMessage.value = "لطفاً لینک کانفیگ، لینک اشتراک HTTPS یا JSON معتبر وارد کنید"
            return
        }

        // Handle HTTPS Subscription URL directly
        if ((trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) &&
            !trimmed.contains("\n")
        ) {
            if (!FreeConfigParserAndValidator.isAllowedRemoteHttpsUrl(trimmed)) {
                _actionMessage.value = "برای امنیت، فقط لینک اشتراک HTTPS با گواهی TLS معتبر پشتیبانی می‌شود (HTTP ناامن مسدود است)"
                return
            }
            if (_isRefreshing.value) return
            viewModelScope.launch {
                fetchMutex.withLock {
                    _isRefreshing.value = true
                    try {
                        val existingKeys = _items.value.mapTo(HashSet()) { it.dedupKey }
                        val res = FreeConfigNetworkEngine.fetchHttpsSubscription(trimmed, existingKeys)
                        res.onSuccess { preview ->
                            applyImportPreview(preview, "از لینک اشتراک HTTPS")
                        }.onFailure { err ->
                            _actionMessage.value = "خطا در دریافت اشتراک: ${err.localizedMessage ?: err.message}"
                        }
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        _actionMessage.value = "خطا در دریافت اشتراک: ${t.localizedMessage ?: t.message}"
                    } finally {
                        _isRefreshing.value = false
                    }
                }
            }
            return
        }

        // Direct URI(s), Base64, or Xray JSON
        val origin = if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            FreeConfigOrigin.IMPORTED_JSON
        } else {
            FreeConfigOrigin.IMPORTED_LINK
        }
        val existingKeys = _items.value.mapTo(HashSet()) { it.dedupKey }
        val preview = runCatching {
            FreeConfigParserAndValidator.parseBatchInput(
                rawInput = trimmed,
                origin = origin,
                sourceLabel = if (origin == FreeConfigOrigin.IMPORTED_JSON) "JSON کاربر" else "لینک کاربر",
                existingDedupKeys = existingKeys
            )
        }.getOrElse {
            FreeConfigSubImportPreview(emptyList(), 0, 1)
        }
        applyImportPreview(preview, "از ورودی")
    }

    private fun applyImportPreview(preview: FreeConfigSubImportPreview, prefixLabel: String) {
        if (preview.items.isNotEmpty()) {
            val merged = (preview.items + _items.value).distinctBy { it.id }.take(250)
            updateAndSaveItems(merged)
            val firstSupported = preview.items.firstOrNull { it.isSupportedByCore && it.isEnabled }
            if (firstSupported != null) {
                _selectedConfigId.value = firstSupported.id
                persistMetadata(selectedId = firstSupported.id)
            }
            val now = System.currentTimeMillis()
            _sourceStatus.update {
                it.copy(
                    lastUpdatedMs = now,
                    lastAddedCount = preview.items.size,
                    lastSkippedDuplicates = preview.skippedDuplicates,
                    lastError = null
                )
            }
            persistMetadata(
                lastUpdatedMs = now,
                addedCount = preview.items.size,
                skippedDup = preview.skippedDuplicates,
                lastError = null
            )
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    NetworkDiagnosticsUtil.resolveServersGeoLocations(preview.items.map { it.serverConfig })
                }
            }
            testBatchPing(preview.items.filter { it.isSupportedByCore }.take(8))
        }

        _actionMessage.value = buildString {
            append("${preview.items.size} کانفیگ $prefixLabel اضافه شد")
            if (preview.skippedDuplicates > 0) append(" • ${preview.skippedDuplicates} تکراری رد شد")
            if (preview.rejectedInvalidCount > 0) append(" • ${preview.rejectedInvalidCount} نامعتبر")
        }
    }

    fun testSinglePing(item: FreeConfigItem) {
        if (!item.isSupportedByCore) {
            _actionMessage.value = item.unsupportedReason ?: "پروتکل پشتیبانی نمی‌شود"
            return
        }
        if (_testingConfigIds.value.contains(item.id)) return
        viewModelScope.launch {
            _testingConfigIds.update { it + item.id }
            try {
                val activeId = sessionState.value.activeFreeConfigId
                val isActive = sessionState.value.status == VpnStatus.CONNECTED && activeId == item.id
                val outcome = FreeConfigNetworkEngine.adaptiveTestConfigRealPing(
                    context = appContext,
                    item = item,
                    routingSettings = getRoutingSettings(),
                    isActiveFreeTunnelForItem = isActive
                )
                if (outcome.item != item && outcome.pingMs > 0L) {
                    applyAdaptedItemUpdate(outcome.item, outcome.pingMs)
                } else {
                    updateItemPingInState(item.id, outcome.pingMs)
                }
                if (isActive && outcome.pingMs > 0L) {
                    XrayVpnService.updateLivePingForFreeConfig(item.id, outcome.pingMs)
                }
                if (outcome.pingMs > 0L && (outcome.usedAntiDpiFragment || outcome.usedCleanCloudflareIp != null)) {
                    if (outcome.usedAntiDpiFragment) {
                        enableAntiDpiFragmentInRepo()
                    }
                    _actionMessage.value = "پینگ ${outcome.pingMs}ms با کمک موتور ضدفیلتر واقعی برقرار شد ⚡"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.w("FreeConfigVM", "testSinglePing failed: ${t.message}")
            } finally {
                _testingConfigIds.update { it - item.id }
            }
        }
    }

    fun testBatchPing(subset: List<FreeConfigItem>? = null) {
        val target = (subset ?: filteredItems.value).filter { it.isEnabled && it.isSupportedByCore }
        if (target.isEmpty()) return
        viewModelScope.launch {
            val ids = target.map { it.id }.toSet()
            _testingConfigIds.update { it + ids }
            try {
                FreeConfigNetworkEngine.testMultipleConfigsRealPing(
                    context = appContext,
                    items = target,
                    routingSettings = getRoutingSettings(),
                    activeFreeConfigId = sessionState.value.activeFreeConfigId,
                    onEachDone = { id, ping ->
                        updateItemPingInState(id, ping)
                        _testingConfigIds.update { it - id }
                    }
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.w("FreeConfigVM", "testBatchPing failed: ${t.message}")
            } finally {
                _testingConfigIds.update { it - ids }
            }
        }
    }

    fun connectFreeConfig(context: Context, item: FreeConfigItem) {
        if (!item.isSupportedByCore) {
            _actionMessage.value = item.unsupportedReason ?: "این پروتکل در هسته فعلی پشتیبانی نمی‌شود"
            return
        }
        if (!item.isEnabled) {
            _actionMessage.value = "این کانفیگ غیرفعال شده است؛ ابتدا آن را فعال کنید"
            return
        }
        _selectedConfigId.value = item.id
        persistMetadata(selectedId = item.id)
        // Flush synchronously to FreeConfigStorage so XrayVpnService immediately reads newly generated configs
        val currentSnapshot = if (_items.value.any { it.id == item.id }) {
            _items.value.distinctBy { it.id }
        } else {
            (listOf(item) + _items.value).distinctBy { it.id }.take(250)
        }
        FreeConfigStorage.saveItems(appContext, currentSnapshot)
        CoreLogManager.i("FreeConfig", "Connecting: ${FreeConfigParserAndValidator.redactForLog(item)}")
        XrayVpnService.startFreeConfigVpn(
            context = context,
            freeConfigId = item.id,
            autoReconnect = _autoReconnectEnabled.value
        )
    }

    fun disconnectVpn(context: Context) {
        XrayVpnService.stopVpn(context)
    }

    fun reconnectVpn(context: Context) {
        val currentFreeId = sessionState.value.activeFreeConfigId ?: _selectedConfigId.value
        if (!currentFreeId.isNullOrBlank()) {
            val item = _items.value.firstOrNull { it.id == currentFreeId }
            if (item != null && item.isSupportedByCore && item.isEnabled) {
                connectFreeConfig(context, item)
                return
            }
        }
        XrayVpnService.reconnectLast(context)
    }

    private fun enableAntiDpiFragmentInRepo() {
        runCatching {
            val repo = (getApplication<Application>() as PompApplication).repository
            val current = repo.getRoutingSettings()
            if (!current.enableFragment || current.fragmentPackets.equals("tlshello", true)) {
                repo.saveRoutingSettings(
                    current.copy(
                        enableFragment = true,
                        fragmentPackets = "1-3",
                        fragmentLength = "20-60",
                        fragmentInterval = "5-15",
                        blockQuic = true
                    )
                )
            }
        }
    }

    private fun applyAdaptedItemUpdate(updatedItem: FreeConfigItem, pingMs: Long) {
        val now = System.currentTimeMillis()
        val stamped = updatedItem.copy(
            pingMs = pingMs,
            lastTestedAtMs = now,
            serverConfig = updatedItem.serverConfig.copy(lastLatency = pingMs)
        )
        _items.update { current ->
            current.map { if (it.id == stamped.id) stamped else it }.distinctBy { it.id }
        }
        persistCurrentItemsAsync()
    }

    /**
     * Benchmarks enabled free configs, ranks by real Xray delay (with adaptive Anti-DPI Fragment,
     * Clean Cloudflare IP, and multi-port WARP fallback if direct path is filtered), and connects immediately.
     */
    fun connectFastestFreeConfig(context: Context) {
        viewModelScope.launch {
            try {
                if (_isRefreshing.value) {
                    _actionMessage.value = "در حال تکمیل همگام‌سازی و انتخاب سریع‌ترین سرور…"
                    fetchMutex.withLock { }
                }

                var candidates = _items.value.filter { it.isEnabled && it.isSupportedByCore }
                if (candidates.isEmpty()) {
                    _actionMessage.value = "ابتدا در حال دریافت کانفیگ‌های رایگان و تست پینگ برای یافتن سریع‌ترین سرور…"
                    fetchMutex.withLock {
                        val res = FreeConfigNetworkEngine.fetchPublicHttpsFreeConfigs(
                            existingDedupKeys = emptySet(),
                            maxItems = 60,
                            authorizedApiUrl = authorizedApiUrlCache,
                            authorizedApiToken = authorizedApiTokenCache
                        )
                        if (res.items.isNotEmpty()) {
                            updateAndSaveItems(res.items)
                            candidates = res.items.filter { it.isEnabled && it.isSupportedByCore }
                        }
                    }
                }

                val currentRouting = getRoutingSettings()
                if (candidates.isNotEmpty()) {
                    _actionMessage.value = "در حال سنجش پینگ واقعی برای انتخاب سریع‌ترین سرور…"
                    val batch = candidates
                        .sortedWith(
                            compareBy<FreeConfigItem> { if (it.pingMs > 0L) 0 else if (it.pingMs == -1L) 1 else 2 }
                                .thenBy { if (it.pingMs > 0L) it.pingMs else Long.MAX_VALUE }
                        )
                        .take(16)
                    val ids = batch.map { it.id }.toSet()
                    _testingConfigIds.update { it + ids }
                    try {
                        FreeConfigNetworkEngine.testMultipleConfigsRealPing(
                            context = appContext,
                            items = batch,
                            routingSettings = currentRouting,
                            activeFreeConfigId = sessionState.value.activeFreeConfigId,
                            onEachDone = { id, ping ->
                                updateItemPingInState(id, ping)
                                _testingConfigIds.update { it - id }
                            }
                        )
                    } finally {
                        _testingConfigIds.update { it - ids }
                    }
                }

                var best = _items.value
                    .filter { it.isEnabled && it.isSupportedByCore && it.pingMs > 0L }
                    .minByOrNull { it.pingMs }

                // Stage 2 Rescue: Adaptive Fragment + Clean Cloudflare Anycast IP if all direct probes failed (0ms)
                if (best == null && candidates.isNotEmpty()) {
                    _actionMessage.value = "فیلترینگ تشخیص داده شد — در حال تست هوشمند با Fragment و IP تمیز…"
                    val cleanIp = kotlinx.coroutines.withContext(Dispatchers.IO) {
                        runCatching {
                            NetworkDiagnosticsUtil.probeCleanCloudflareIps(timeoutMs = 1100)
                                .firstOrNull { it.latencyMs > 0L }?.ip
                        }.getOrNull()
                    }
                    val diverseCandidates = candidates
                        .sortedWith(
                            compareBy<FreeConfigItem> {
                                when {
                                    it.protocol.equals("WIREGUARD", true) -> 0
                                    FreeConfigNetworkEngine.isCloudflareFrontedItem(it) -> 1
                                    FreeConfigNetworkEngine.isFragmentEligible(it) -> 2
                                    else -> 3
                                }
                            }
                        )
                        .take(6)

                    var bestAdapted: FreeConfigNetworkEngine.AdaptivePingOutcome? = null
                    for (cand in diverseCandidates) {
                        _testingConfigIds.update { it + cand.id }
                        val outcome = FreeConfigNetworkEngine.adaptiveTestConfigRealPing(
                            context = appContext,
                            item = cand,
                            routingSettings = currentRouting,
                            isActiveFreeTunnelForItem = false,
                            cachedCleanIp = cleanIp
                        )
                        _testingConfigIds.update { it - cand.id }
                        if (outcome.pingMs > 0L) {
                            applyAdaptedItemUpdate(outcome.item, outcome.pingMs)
                            if (bestAdapted == null || outcome.pingMs < bestAdapted.pingMs) {
                                bestAdapted = outcome
                            }
                            if (outcome.pingMs < 1200L) break
                        }
                    }
                    if (bestAdapted != null) {
                        if (bestAdapted.usedAntiDpiFragment) {
                            enableAntiDpiFragmentInRepo()
                        }
                        best = _items.value.firstOrNull { it.id == bestAdapted.item.id } ?: bestAdapted.item
                    }
                }

                // Stage 3 Rescue: Generate fresh multi-port Cloudflare WARP endpoints and verify real ping
                if (best == null) {
                    _actionMessage.value = "در حال تست اضطراری پورت‌های ضدسانسور Cloudflare WARP…"
                    val existingKeys = _items.value.mapTo(HashSet()) { it.dedupKey }
                    val warps = kotlinx.coroutines.withContext(Dispatchers.IO) {
                        runCatching {
                            com.example.core.CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2, timeoutMs = 1500)
                        }.getOrDefault(emptyList())
                    }
                    val warpItems = warps.mapNotNull { srv ->
                        FreeConfigParserAndValidator.toFreeConfigItem(
                            srv = srv,
                            rawPayload = com.example.core.ConfigParser.toUri(srv),
                            origin = FreeConfigOrigin.CLOUDFLARE_WARP,
                            sourceLabel = "Cloudflare WARP"
                        )
                    }
                    if (warpItems.isNotEmpty()) {
                        val toAdd = warpItems.filter { existingKeys.add(it.dedupKey) }
                        if (toAdd.isNotEmpty()) {
                            updateAndSaveItems((toAdd + _items.value).distinctBy { it.id }.take(250))
                        }
                        for (w in warpItems) {
                            val ping = FreeConfigNetworkEngine.testSingleConfigRealPing(
                                context = appContext,
                                item = w,
                                routingSettings = currentRouting,
                                isActiveFreeTunnelForItem = false
                            )
                            updateItemPingInState(w.id, ping)
                            if (ping > 0L && (best == null || ping < best.pingMs)) {
                                best = w.copy(pingMs = ping, serverConfig = w.serverConfig.copy(lastLatency = ping))
                            }
                        }
                    }
                }

                if (best != null) {
                    if (android.net.VpnService.prepare(context) == null) {
                        connectFreeConfig(context, best)
                        val pingText = if (best.pingMs > 0L) " (${best.pingMs} ms)" else ""
                        _actionMessage.value = "اتصال هوشمند به سریع‌ترین کانفیگ: ${best.flagEmoji} ${best.name}$pingText"
                    } else {
                        selectConfig(best.id)
                        _actionMessage.value = "سریع‌ترین سرور انتخاب شد (${best.name}) — روی دکمه اتصال بزنید"
                    }
                } else {
                    _actionMessage.value = "هیچ سرور فعالی پاسخ نداد — وضعیت اینترنت یا موتور SHARD / IP تمیز را بررسی کنید"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("FreeConfigVM", "connectFastestFreeConfig error: ${t.message}")
                _actionMessage.value = "خطا در اتصال هوشمند: ${t.localizedMessage ?: "مجدد تلاش کنید"}"
            }
        }
    }

    /**
     * Registers a real Cloudflare WARP WireGuard endpoint into the isolated Free Config vault.
     */
    fun generateOfficialWarpFreeConfig() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val existingKeys = _items.value.mapTo(HashSet()) { it.dedupKey }
                val warps = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    runCatching {
                        com.example.core.CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2, timeoutMs = 1500)
                    }.getOrDefault(emptyList())
                }
                val newItems = warps.mapNotNull { srv ->
                    FreeConfigParserAndValidator.toFreeConfigItem(
                        srv = srv,
                        rawPayload = com.example.core.ConfigParser.toUri(srv),
                        origin = FreeConfigOrigin.CLOUDFLARE_WARP,
                        sourceLabel = "Cloudflare WARP"
                    )
                }.filter { existingKeys.add(it.dedupKey) }

                if (newItems.isNotEmpty()) {
                    val merged = (newItems + _items.value).distinctBy { it.id }.take(250)
                    updateAndSaveItems(merged)
                    _selectedConfigId.value = newItems.first().id
                    persistMetadata(selectedId = newItems.first().id)
                    testBatchPing(newItems)
                    _actionMessage.value = "${newItems.size} کانفیگ رسمی Cloudflare WARP به لیست رایگان اضافه شد ⚡"
                } else {
                    _actionMessage.value = "کانفیگ جدید WARP دریافت نشد یا قبلاً در لیست موجود است"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _actionMessage.value = "خطا در ساخت WARP رسمی: ${t.localizedMessage ?: "بررسی اینترنت"}"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun exportHealthyFreeConfigsText(): String {
        val healthy = _items.value.filter { it.isHealthy && it.rawPayload.isNotBlank() }
        if (healthy.isEmpty()) {
            _actionMessage.value = "کانفیگ سالمِ تست‌شده‌ای برای خروجی گرفتن وجود ندارد"
            return ""
        }
        val text = healthy.joinToString("\n") { it.rawPayload }
        _actionMessage.value = "${healthy.size} کانفیگ سالم در کلیپ‌بورد کپی شد ✓"
        return text
    }

    // =========================================================================
    // Network Diagnostic Tools & Real Speed Test Actions
    // =========================================================================

    fun updateToolsHostPort(host: String, port: String) {
        _toolsState.update { it.copy(targetHostInput = host, targetPortInput = port) }
    }

    fun runPingTool() {
        if (_toolsState.value.pingTest.isRunning) return
        viewModelScope.launch {
            _toolsState.update { it.copy(pingTest = it.pingTest.copy(isRunning = true, summary = "در حال تست…")) }
            try {
                val selId = sessionState.value.activeFreeConfigId ?: _selectedConfigId.value
                val selItem = _items.value.firstOrNull { it.id == selId }
                val isActive = sessionState.value.status == VpnStatus.CONNECTED && selItem?.id == sessionState.value.activeFreeConfigId
                val res = FreeConfigNetworkEngine.runPingTool(
                    context = appContext,
                    selectedItem = selItem,
                    fallbackHost = _toolsState.value.targetHostInput,
                    routingSettings = getRoutingSettings(),
                    isActiveFreeTunnel = isActive
                )
                _toolsState.update { it.copy(pingTest = res) }
                if (selItem != null && res.latencyMs > 0L) {
                    updateItemPingInState(selItem.id, res.latencyMs)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _toolsState.update {
                    it.copy(
                        pingTest = it.pingTest.copy(
                            isRunning = false,
                            success = false,
                            summary = "خطا در اجرای تست پینگ"
                        )
                    )
                }
            }
        }
    }

    fun runTcpTool() {
        if (_toolsState.value.tcpTest.isRunning) return
        viewModelScope.launch {
            _toolsState.update { it.copy(tcpTest = it.tcpTest.copy(isRunning = true, summary = "در حال تست TCP…")) }
            try {
                val selItem = _items.value.firstOrNull { it.id == (_selectedConfigId.value ?: "") }
                val host = _toolsState.value.targetHostInput.trim().ifBlank { selItem?.server ?: "1.1.1.1" }
                val port = _toolsState.value.targetPortInput.toIntOrNull() ?: selItem?.port ?: 443
                val res = FreeConfigNetworkEngine.runTcpTest(host, port)
                _toolsState.update { it.copy(tcpTest = res) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _toolsState.update { it.copy(tcpTest = it.tcpTest.copy(isRunning = false, success = false, summary = "خطای TCP")) }
            }
        }
    }

    fun runDnsTool() {
        if (_toolsState.value.dnsTest.isRunning) return
        viewModelScope.launch {
            _toolsState.update { it.copy(dnsTest = it.dnsTest.copy(isRunning = true, summary = "در حال تست DNS…")) }
            try {
                val connected = sessionState.value.status == VpnStatus.CONNECTED
                val res = FreeConfigNetworkEngine.runDnsTest(
                    domain = "cloudflare.com",
                    viaTunnel = connected,
                    socksPort = getRoutingSettings().localSocksPort
                )
                _toolsState.update { it.copy(dnsTest = res) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _toolsState.update { it.copy(dnsTest = it.dnsTest.copy(isRunning = false, success = false, summary = "خطای DNS")) }
            }
        }
    }

    fun runHttpTool() {
        if (_toolsState.value.httpTest.isRunning) return
        viewModelScope.launch {
            _toolsState.update { it.copy(httpTest = it.httpTest.copy(isRunning = true, summary = "در حال تست HTTPS…")) }
            try {
                val connected = sessionState.value.status == VpnStatus.CONNECTED
                val res = FreeConfigNetworkEngine.runHttpTest(
                    viaTunnel = connected,
                    socksPort = getRoutingSettings().localSocksPort
                )
                _toolsState.update { it.copy(httpTest = res) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _toolsState.update { it.copy(httpTest = it.httpTest.copy(isRunning = false, success = false, summary = "خطای HTTPS")) }
            }
        }
    }

    fun runIpLookupTool() {
        if (_toolsState.value.isIpLookupRunning) return
        viewModelScope.launch {
            _toolsState.update { it.copy(isIpLookupRunning = true) }
            try {
                val connected = sessionState.value.status == VpnStatus.CONNECTED
                val info = FreeConfigNetworkEngine.runIpLookup(
                    viaTunnel = connected,
                    socksPort = getRoutingSettings().localSocksPort
                )
                _toolsState.update { it.copy(ipLookup = info) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep UI responsive
            } finally {
                _toolsState.update { it.copy(isIpLookupRunning = false) }
            }
        }
    }

    fun runRealSpeedTest(forConfigId: String? = null) {
        if (_toolsState.value.speedTest.isRunning) return
        viewModelScope.launch {
            val connected = sessionState.value.status == VpnStatus.CONNECTED
            if (forConfigId != null && (!connected || sessionState.value.activeFreeConfigId != forConfigId)) {
                _items.value.firstOrNull { it.id == forConfigId && it.isSupportedByCore }?.let {
                    testSinglePing(it)
                }
                _actionMessage.value = "پینگ واقعی در حال تست است؛ برای سنجش کامل دانلود و آپلود (UL/DL) ابتدا به همین کانفیگ متصل شوید."
                return@launch
            }
            _speedTestingConfigId.value = forConfigId ?: sessionState.value.activeFreeConfigId
            try {
                val finalSpeed = FreeConfigNetworkEngine.runRealSpeedTest(
                    viaTunnel = connected,
                    socksPort = getRoutingSettings().localSocksPort,
                    onStageUpdate = { partial ->
                        _toolsState.update { it.copy(speedTest = partial) }
                    }
                )
                val targetId = forConfigId ?: sessionState.value.activeFreeConfigId
                if (!targetId.isNullOrBlank() && (finalSpeed.downloadMbps >= 0.0 || finalSpeed.uploadMbps >= 0.0)) {
                    _items.update { current ->
                        current.map { item ->
                            if (item.id == targetId) {
                                item.copy(
                                    downloadMbps = if (finalSpeed.downloadMbps >= 0.0) finalSpeed.downloadMbps else item.downloadMbps,
                                    uploadMbps = if (finalSpeed.uploadMbps >= 0.0) finalSpeed.uploadMbps else item.uploadMbps,
                                    lastTestedAtMs = finalSpeed.measuredAtMs
                                )
                            } else item
                        }.distinctBy { it.id }
                    }
                    persistCurrentItemsAsync()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _toolsState.update {
                    it.copy(
                        speedTest = it.speedTest.copy(
                            isRunning = false,
                            errorMessage = t.localizedMessage ?: "خطا در تست سرعت"
                        )
                    )
                }
            } finally {
                _speedTestingConfigId.value = null
            }
        }
    }

    fun checkConfigHealth(item: FreeConfigItem) {
        viewModelScope.launch {
            _toolsState.update {
                it.copy(
                    configHealth = ConfigHealthReport(
                        configId = item.id,
                        configName = item.name,
                        isRunning = true,
                        diagnosticMessage = "در حال بررسی سلامت واقعی کانفیگ…"
                    )
                )
            }
            try {
                val isActive = sessionState.value.status == VpnStatus.CONNECTED &&
                    sessionState.value.activeFreeConfigId == item.id
                val report = FreeConfigNetworkEngine.runConfigHealthCheck(
                    context = appContext,
                    item = item,
                    routingSettings = getRoutingSettings(),
                    isActiveTunnelForItem = isActive
                )
                _toolsState.update { it.copy(configHealth = report) }
                if (report.xrayRealDelayMs >= 0L) {
                    updateItemPingInState(item.id, report.xrayRealDelayMs)
                }
                _actionMessage.value = report.diagnosticMessage
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _toolsState.update {
                    it.copy(
                        configHealth = ConfigHealthReport(
                            configId = item.id,
                            configName = item.name,
                            isRunning = false,
                            isHealthy = false,
                            diagnosticMessage = "خطا در بررسی سلامت: ${t.localizedMessage ?: "ناموفق"}"
                        )
                    )
                }
            }
        }
    }

    fun scanCleanIpsTool() {
        if (_toolsState.value.isScanningCleanIps) return
        viewModelScope.launch {
            _toolsState.update { it.copy(isScanningCleanIps = true) }
            try {
                val results = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    runCatching { NetworkDiagnosticsUtil.probeCleanCloudflareIps() }.getOrDefault(emptyList())
                }
                _toolsState.update { it.copy(cleanIpResults = results) }
                val best = results.firstOrNull { it.latencyMs > 0L }
                _actionMessage.value = if (best != null) {
                    "سریع‌ترین آی‌پی تمیز یافت شد: ${best.ip} (${best.latencyMs} ms)"
                } else {
                    "اسکن آی‌پی تمیز تکمیل شد"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _actionMessage.value = "خطا در اسکن آی‌پی تمیز"
            } finally {
                _toolsState.update { it.copy(isScanningCleanIps = false) }
            }
        }
    }

    fun applyCleanIpToFreeConfigs(cleanIp: String) {
        val target = cleanIp.trim()
        if (target.isBlank()) return
        var applied = 0
        _items.update { current ->
            current.map { item ->
                val proto = item.protocol.uppercase()
                val isCfLike = proto == "WIREGUARD" ||
                    item.serverConfig.transport.equals("ws", ignoreCase = true) ||
                    item.serverConfig.transport.equals("grpc", ignoreCase = true) ||
                    item.serverConfig.transport.equals("httpupgrade", ignoreCase = true) ||
                    item.serverConfig.transport.equals("xhttp", ignoreCase = true)
                if (item.isSupportedByCore && isCfLike) {
                    applied++
                    val preserveSni = item.serverConfig.sni.ifBlank { item.server }
                    val newSrv = item.serverConfig.copy(server = target, sni = preserveSni)
                    item.copy(
                        server = target,
                        serverConfig = newSrv,
                        pingMs = -1L
                    )
                } else item
            }.distinctBy { it.id }
        }
        if (applied > 0) {
            persistCurrentItemsAsync()
            _actionMessage.value = "آی‌پی تمیز $target روی $applied کانفیگ رایگان اعمال شد ⚡"
        } else {
            _actionMessage.value = "کانفیگ سازگار با آی‌پی تمیز (WS/gRPC/WARP) در لیست پیدا نشد"
        }
    }

    // =========================================================================
    // MahsaNG v19 Dedicated Engine Actions (Real Xray-core / WARP / Chain)
    // =========================================================================

    fun fetchMahsaV19Pack() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            fetchMutex.withLock {
                _isRefreshing.value = true
                try {
                    val existingKeys = _items.value.mapTo(HashSet()) { it.dedupKey }
                    val res = FreeConfigNetworkEngine.fetchMahsaDedicatedConfigs(
                        existingDedupKeys = existingKeys,
                        maxItems = 48
                    )
                    if (res.items.isNotEmpty()) {
                        val merged = (res.items + _items.value).distinctBy { it.id }.take(250)
                        updateAndSaveItems(merged)
                        if (_selectedConfigId.value == null) {
                            res.items.firstOrNull { it.isSupportedByCore && it.isEnabled }?.let {
                                selectConfig(it.id)
                            }
                        }
                        testBatchPing(res.items.filter { it.isSupportedByCore }.take(10))
                        _actionMessage.value = "${res.items.size} کانفیگ واقعی مهسا دریافت شد (MCI/MTN/WARP/Serverless) ⚡"
                    } else {
                        _actionMessage.value = res.errorMessage ?: "کانفیگ جدیدی از منابع مهسا یافت نشد (${res.skippedDuplicates} تکراری)"
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    _actionMessage.value = "خطا در دریافت سرورهای مهسا: ${t.localizedMessage ?: "بررسی اینترنت"}"
                } finally {
                    _isRefreshing.value = false
                }
            }
        }
    }

    fun scanCleanIpsWithSelectedConfig(customIpsInput: String = "") {
        if (_toolsState.value.isScanningConfigIps) return
        val selected = _items.value.firstOrNull {
            it.id == (sessionState.value.activeFreeConfigId ?: _selectedConfigId.value) &&
                it.isSupportedByCore &&
                !it.protocol.equals("CUSTOM", ignoreCase = true)
        } ?: _items.value.firstOrNull {
            it.isSupportedByCore && FreeConfigNetworkEngine.isCloudflareFrontedItem(it)
        } ?: _items.value.firstOrNull {
            it.isSupportedByCore && !it.protocol.equals("CUSTOM", ignoreCase = true)
        }
        if (selected == null) {
            _actionMessage.value = "ابتدا یک کانفیگ معتبر انتخاب یا دریافت کنید تا اسکن IP با آن اجرا شود"
            return
        }
        val parsedCustom = customIpsInput
            .split(",", "\n", " ", ";")
            .map { it.trim() }
            .filter { Regex("""^(\d{1,3}\.){3}\d{1,3}$""").matches(it) }
        val candidates = (parsedCustom + listOf(
            "162.159.192.1",
            "188.114.96.1",
            "104.16.12.18",
            "172.67.74.2",
            "104.21.55.229",
            "162.159.195.1"
        )).distinct().take(8)

        viewModelScope.launch {
            _toolsState.update { it.copy(isScanningConfigIps = true) }
            try {
                val results = FreeConfigNetworkEngine.scanCleanIpsWithTemplateConfig(
                    context = appContext,
                    templateItem = selected,
                    candidateIps = candidates,
                    routingSettings = getRoutingSettings()
                )
                _toolsState.update { it.copy(configIpScanResults = results) }
                val best = results.firstOrNull { it.success }
                _actionMessage.value = if (best != null) {
                    "بهترین IP با کانفیگ «${selected.name}»: ${best.ip} (${best.realDelayMs} ms) ⚡"
                } else {
                    "اسکن IP با کانفیگ «${selected.name}» کامل شد؛ مورد پاسخ‌گویی یافت نشد"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                _actionMessage.value = "خطا در اسکن IP با کانفیگ"
            } finally {
                _toolsState.update { it.copy(isScanningConfigIps = false) }
            }
        }
    }

    fun applyCleanIpToSingleConfig(configId: String?, cleanIp: String) {
        val ip = cleanIp.trim()
        if (ip.isBlank()) return
        val targetId = configId ?: sessionState.value.activeFreeConfigId ?: _selectedConfigId.value
        val targetItem = _items.value.firstOrNull { it.id == targetId && it.isSupportedByCore }
        if (targetItem == null) {
            applyCleanIpToFreeConfigs(ip)
            return
        }
        val preserveSni = targetItem.serverConfig.sni.ifBlank { targetItem.server }
        val updatedItem = targetItem.copy(
            server = ip,
            serverConfig = targetItem.serverConfig.copy(server = ip, sni = preserveSni),
            pingMs = -1L
        )
        _items.update { current ->
            current.map { if (it.id == updatedItem.id) updatedItem else it }.distinctBy { it.id }
        }
        persistCurrentItemsAsync()
        selectConfig(updatedItem.id)
        testSinglePing(updatedItem)
        _actionMessage.value = "IP تمیز $ip روی «${updatedItem.name}» اعمال و در حال تست پینگ واقعی شد ⚡"
    }

    fun refreshWarpAndChainKeys(
        currentRouting: VpnRoutingSettings,
        onUpdateRouting: (VpnRoutingSettings) -> Unit
    ) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val warpCfg = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    com.example.core.CommunityConfigsAndWarp.generateOptimalCloudflareWarpConfig().getOrNull()
                }
                if (warpCfg == null) {
                    _actionMessage.value = "ثبت کلید رسمی WARP ناموفق بود؛ اینترنت را بررسی کنید"
                    return@launch
                }
                val meta = com.example.core.ConfigParser.parseExtraMetaMap(warpCfg.realitySettings)
                val updatedRouting = currentRouting.copy(
                    chainOverWarp = true,
                    warpChainPrivateKey = warpCfg.passwordOrUuid,
                    warpChainPublicKey = warpCfg.publicKey,
                    warpChainEndpoint = warpCfg.server,
                    warpChainPort = warpCfg.port,
                    warpChainAddress = warpCfg.wsPath.ifBlank { "172.16.0.2/32" },
                    warpChainReserved = meta["reserved"].orEmpty()
                )
                onUpdateRouting(updatedRouting)

                val item = FreeConfigParserAndValidator.toFreeConfigItem(
                    srv = warpCfg,
                    rawPayload = com.example.core.ConfigParser.toUri(warpCfg),
                    origin = FreeConfigOrigin.CLOUDFLARE_WARP,
                    sourceLabel = "Cloudflare WARP"
                )
                if (item != null) {
                    updateAndSaveItems((listOf(item) + _items.value).distinctBy { it.id }.take(250))
                    selectConfig(item.id)
                    testSinglePing(item)
                }
                _actionMessage.value = "کلید جدید WARP/MASQUE ثبت شد و زنجیره WARP فعال گردید (${warpCfg.server}:${warpCfg.port}) ⚡"
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _actionMessage.value = "خطا در به‌روزرسانی کلید WARP: ${t.localizedMessage ?: "ناموفق"}"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun generateWarpInWarpFreeConfig() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    com.example.core.CommunityConfigsAndWarp.generateWarpInWarpConfig()
                }
                val wowCfg = res.getOrNull()
                if (wowCfg == null) {
                    _actionMessage.value = "ساخت تونل دو لایه WARP-in-WARP ناموفق بود"
                    return@launch
                }
                val item = FreeConfigParserAndValidator.toFreeConfigItem(
                    srv = wowCfg,
                    rawPayload = com.example.core.ConfigParser.toUri(wowCfg),
                    origin = FreeConfigOrigin.CLOUDFLARE_WARP,
                    sourceLabel = "WARP-in-WARP"
                )
                if (item != null) {
                    updateAndSaveItems((listOf(item) + _items.value).distinctBy { it.id }.take(250))
                    selectConfig(item.id)
                    testSinglePing(item)
                    _actionMessage.value = "پروفایل واقعی دو لایه WARP-in-WARP (WoW) ساخته شد 🛡️"
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _actionMessage.value = "خطا در ساخت WoW: ${t.localizedMessage ?: "ناموفق"}"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun activateMasqueStealthWarpFree(
        currentRouting: VpnRoutingSettings,
        onUpdateRouting: (VpnRoutingSettings) -> Unit
    ) {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                _actionMessage.value = "در حال تست پورت‌های ضدفیلتر WARP/MASQUE روی IPهای تمیز…"
                val masqueItem = FreeConfigNetworkEngine.probeAndBuildMasqueWarpConfig()
                if (masqueItem == null) {
                    _actionMessage.value = "ثبت پروفایل MASQUE Stealth WARP ناموفق بود"
                    return@launch
                }
                val srv = masqueItem.serverConfig
                val meta = com.example.core.ConfigParser.parseExtraMetaMap(srv.realitySettings)
                onUpdateRouting(
                    currentRouting.copy(
                        chainOverWarp = true,
                        warpChainPrivateKey = srv.passwordOrUuid,
                        warpChainPublicKey = srv.publicKey,
                        warpChainEndpoint = srv.server,
                        warpChainPort = srv.port,
                        warpChainAddress = srv.wsPath.ifBlank { "172.16.0.2/32" },
                        warpChainReserved = meta["reserved"].orEmpty(),
                        blockQuic = false
                    )
                )
                updateAndSaveItems((listOf(masqueItem) + _items.value).distinctBy { it.id }.take(250))
                selectConfig(masqueItem.id)
                testSinglePing(masqueItem)
                _actionMessage.value = "تونل ${masqueItem.name} ساخته و آماده اتصال واقعی شد 🛡️"
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _actionMessage.value = "خطا در MASQUE WARP: ${t.localizedMessage ?: "ناموفق"}"
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun applyMahsaFragmentPreset(
        packets: String,
        length: String,
        interval: String,
        currentRouting: VpnRoutingSettings,
        onUpdateRouting: (VpnRoutingSettings) -> Unit
    ) {
        onUpdateRouting(
            currentRouting.copy(
                enableFragment = true,
                fragmentPackets = packets,
                fragmentLength = length,
                fragmentInterval = interval
            )
        )
        _actionMessage.value = "الگوی Fragment مهسا ($packets • $length • ${interval}ms) فعال شد ⚡"
    }

    fun createChainedProxyConfig(
        baseConfigId: String?,
        hopHost: String,
        hopPort: Int,
        chainLabel: String
    ) {
        val base = _items.value.firstOrNull {
            it.id == (baseConfigId ?: _selectedConfigId.value) && it.isSupportedByCore
        } ?: _items.value.firstOrNull {
            it.isSupportedByCore && it.protocol !in setOf("CUSTOM", "SOCKS")
        }
        if (base == null) {
            _actionMessage.value = "ابتدا یک کانفیگ پایه VLESS / VMess / Trojan را انتخاب کنید"
            return
        }
        val chained = FreeConfigNetworkEngine.buildChainedSocksProxyConfig(
            baseItem = base,
            hopHost = hopHost,
            hopPort = hopPort,
            chainLabel = chainLabel
        )
        if (chained == null) {
            _actionMessage.value = "ساخت کانفیگ زنجیره‌ای ناموفق بود"
            return
        }
        updateAndSaveItems((listOf(chained) + _items.value).distinctBy { it.id }.take(250))
        selectConfig(chained.id)
        _actionMessage.value = "کانفیگ زنجیره‌ای روی $chainLabel ($hopHost:$hopPort) ساخته شد ⛓️"
    }

    fun batchDeleteConfigs(ids: Set<String>) {
        if (ids.isEmpty()) return
        val updated = _items.value.filterNot { it.id in ids }
        if (_selectedConfigId.value in ids) {
            val nextSel = updated.firstOrNull { it.isEnabled && it.isSupportedByCore }?.id
            _selectedConfigId.value = nextSel
            persistMetadata(selectedId = nextSel)
        }
        updateAndSaveItems(updated)
        _actionMessage.value = "${ids.size} کانفیگ انتخاب‌شده حذف شد"
    }

    fun exportBatchLinksOrJson(
        ids: Set<String>,
        asOutboundsJson: Boolean,
        routingSettings: VpnRoutingSettings = getRoutingSettings()
    ): String {
        val picked = _items.value.filter { it.id in ids && it.isSupportedByCore }
        if (picked.isEmpty()) {
            _actionMessage.value = "هیچ کانفیگ معتبری انتخاب نشده است"
            return ""
        }
        return if (asOutboundsJson) {
            _actionMessage.value = "خروجی Outbound JSON برای ${picked.size} کانفیگ آماده شد"
            FreeConfigNetworkEngine.buildOutboundsOnlyJson(picked, routingSettings)
        } else {
            _actionMessage.value = "${picked.size} لینک کانفیگ کپی شد ✓"
            picked.mapNotNull { it.rawPayload.takeIf { raw -> raw.isNotBlank() } }.joinToString("\n")
        }
    }

    fun buildFullXrayJsonForConfig(
        configId: String?,
        routingSettings: VpnRoutingSettings = getRoutingSettings()
    ): String {
        val item = _items.value.firstOrNull {
            it.id == (configId ?: sessionState.value.activeFreeConfigId ?: _selectedConfigId.value)
        } ?: _items.value.firstOrNull { it.isSupportedByCore } ?: return "{}"
        return V2rayConfigGenerator.generateJson(
            config = item.serverConfig,
            settings = routingSettings,
            forDelayTest = false,
            hasGeoIp = XrayNativeBridge.hasGeoIpAvailable,
            hasGeoSite = XrayNativeBridge.hasGeoSiteAvailable
        )
    }

    fun locateCurrentActiveConfig(): FreeConfigItem? {
        val targetId = sessionState.value.activeFreeConfigId ?: _selectedConfigId.value
        val found = _items.value.firstOrNull { it.id == targetId }
        if (found != null) {
            selectConfig(found.id)
            _actionMessage.value = "کانفیگ فعال: ${found.flagEmoji} ${found.name} (${found.protocol})"
        } else {
            _actionMessage.value = "کانفیگ فعالی در لیست مهسا پیدا نشد"
        }
        return found
    }

    fun probeServicesTool() {
        if (_toolsState.value.isProbingServices) return
        viewModelScope.launch {
            _toolsState.update { it.copy(isProbingServices = true) }
            try {
                val connected = sessionState.value.status == VpnStatus.CONNECTED
                val results = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    runCatching {
                        NetworkDiagnosticsUtil.probeGlobalServices(
                            useLocalSocksProxy = connected,
                            socksPort = getRoutingSettings().localSocksPort
                        )
                    }.getOrDefault(emptyList())
                }
                _toolsState.update { it.copy(serviceProbeResults = results) }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // Keep UI responsive
            } finally {
                _toolsState.update { it.copy(isProbingServices = false) }
            }
        }
    }

    private fun applyResolvedGeoToItems() {
        var anyUpdated = false
        _items.update { current ->
            if (current.isEmpty()) return@update current
            current.map { item ->
                if (item.countryCode == "INT") {
                    val iso = NetworkDiagnosticsUtil.inferCountryCode(item.name, item.server)
                    if (iso != "INT") {
                        val (flag, countryFa) = NetworkDiagnosticsUtil.resolveFlagAndCountryFa(item.name, item.server)
                        anyUpdated = true
                        item.copy(countryCode = iso, countryNameFa = countryFa, flagEmoji = flag)
                    } else item
                } else item
            }.distinctBy { it.id }
        }
        if (anyUpdated) {
            persistCurrentItemsAsync()
        }
    }

    private fun updateItemPingInState(id: String, pingMs: Long) {
        val now = System.currentTimeMillis()
        _items.update { current ->
            current.map { item ->
                if (item.id == id) {
                    item.copy(
                        pingMs = pingMs,
                        lastTestedAtMs = now,
                        serverConfig = item.serverConfig.copy(lastLatency = pingMs)
                    )
                } else item
            }.distinctBy { it.id }
        }
        persistCurrentItemsAsync()
    }

    private fun updateAndSaveItems(updated: List<FreeConfigItem>) {
        val unique = updated.distinctBy { it.id }
        _items.value = unique
        persistCurrentItemsAsync()
    }

    private fun persistCurrentItemsAsync() {
        val snapshot = _items.value.distinctBy { it.id }
        viewModelScope.launch(Dispatchers.IO) {
            storageMutex.withLock {
                runCatching { FreeConfigStorage.saveItems(appContext, snapshot) }
            }
        }
    }

    private fun persistMetadata(
        lastUpdatedMs: Long = _sourceStatus.value.lastUpdatedMs,
        autoUpdate: Boolean = _autoUpdateEnabled.value,
        intervalHours: Int = _autoUpdateIntervalHours.value,
        selectedId: String? = _selectedConfigId.value,
        autoReconnect: Boolean = _autoReconnectEnabled.value,
        addedCount: Int = _sourceStatus.value.lastAddedCount,
        skippedDup: Int = _sourceStatus.value.lastSkippedDuplicates,
        lastError: String? = _sourceStatus.value.lastError,
        authorizedApiUrl: String = authorizedApiUrlCache,
        authorizedApiToken: String = authorizedApiTokenCache
    ) {
        runCatching {
            FreeConfigStorage.saveMetadata(
                appContext,
                FreeConfigStorage.PersistedMetadata(
                    lastUpdatedMs = lastUpdatedMs,
                    autoUpdateEnabled = autoUpdate,
                    autoUpdateIntervalHours = intervalHours,
                    selectedFreeConfigId = selectedId,
                    autoReconnectEnabled = autoReconnect,
                    lastAddedCount = addedCount,
                    lastSkippedDuplicates = skippedDup,
                    lastError = lastError,
                    authorizedApiUrl = authorizedApiUrl,
                    authorizedApiToken = authorizedApiToken
                )
            )
        }
    }

    private fun applyFilterAndSort(list: List<FreeConfigItem>, f: FreeConfigFilter): List<FreeConfigItem> {
        var filtered = list.distinctBy { it.id }
        if (f.healthyOnly) {
            filtered = filtered.filter { it.isHealthy }
        }
        if (f.enabledOnly) {
            filtered = filtered.filter { it.isEnabled && it.isSupportedByCore }
        }
        if (f.protocolFilter != "ALL") {
            filtered = filtered.filter { it.protocol.equals(f.protocolFilter, ignoreCase = true) }
        }
        if (f.countryFilter != "ALL") {
            filtered = filtered.filter { it.countryCode.equals(f.countryFilter, ignoreCase = true) }
        }
        if (f.sourceFilter != "ALL") {
            filtered = filtered.filter { item ->
                when (f.sourceFilter) {
                    "MAHSA" -> item.sourceLabel.contains("همراه اول", true) ||
                        item.sourceLabel.contains("ایرانسل", true) ||
                        item.sourceLabel.contains("مهسا", true) ||
                        item.sourceLabel.contains("mahsa", true) ||
                        item.name.contains("همراه اول", true) ||
                        item.name.contains("ایرانسل", true)
                    "JUMP_JUMP" -> item.sourceLabel.contains("جامپ جامپ", true) ||
                        item.sourceLabel.contains("jumpjump", true) ||
                        item.name.contains("جامپ جامپ", true) ||
                        item.name.contains("jumpjump", true) ||
                        item.name.contains("yoyapai", true) ||
                        item.name.contains("mibei77", true)
                    "MCI" -> item.sourceLabel.contains("همراه اول", true) ||
                        item.name.contains("همراه اول", true) ||
                        item.sourceLabel.contains("mci", true)
                    "MTN" -> item.sourceLabel.contains("ایرانسل", true) ||
                        item.name.contains("ایرانسل", true) ||
                        item.sourceLabel.contains("mtn", true)
                    "VLESS_REALITY" -> item.sourceLabel.contains("VLESS", true) ||
                        item.sourceLabel.contains("ویژه", true) ||
                        (item.protocol.equals("VLESS", true) && item.serverConfig.tlsSettings.equals("reality", true))
                    "TURBO_MIX" -> item.sourceLabel.contains("توربو", true) ||
                        item.sourceLabel.contains("چندپروتکل", true) ||
                        item.sourceLabel.contains("Shadowsocks", true) ||
                        item.sourceLabel.startsWith("لوکیشن ")
                    "TELEGRAM" -> item.sourceLabel.contains("تلگرام", true) ||
                        item.sourceLabel.contains("@")
                    "WARP" -> item.origin == FreeConfigOrigin.CLOUDFLARE_WARP ||
                        item.sourceLabel.contains("WARP", true) ||
                        item.protocol.equals("WIREGUARD", true)
                    else -> item.sourceLabel.contains(f.sourceFilter, ignoreCase = true) ||
                        item.name.contains(f.sourceFilter, ignoreCase = true)
                }
            }
        }
        if (f.query.isNotBlank()) {
            val q = f.query.trim().lowercase()
            filtered = filtered.filter {
                it.name.lowercase().contains(q) ||
                    it.server.lowercase().contains(q) ||
                    it.protocol.lowercase().contains(q) ||
                    it.countryNameFa.lowercase().contains(q) ||
                    it.countryCode.lowercase().contains(q)
            }
        }
        return when (f.sortMode) {
            FreeConfigSortMode.PING_ASC -> filtered.sortedWith(
                compareBy<FreeConfigItem> { if (!it.isSupportedByCore) 2 else if (it.isEnabled) 0 else 1 }
                    .thenBy { if (it.pingMs > 0L) 0 else if (it.pingMs == -1L) 1 else 2 }
                    .thenBy { if (it.pingMs > 0L) it.pingMs else Long.MAX_VALUE }
            )
            FreeConfigSortMode.SPEED_DESC -> filtered.sortedWith(
                compareByDescending<FreeConfigItem> { it.downloadMbps }
                    .thenBy { if (it.pingMs > 0L) it.pingMs else Long.MAX_VALUE }
            )
            FreeConfigSortMode.NEWEST -> filtered.sortedByDescending { it.addedAtMs }
            FreeConfigSortMode.PROTOCOL -> filtered.sortedWith(compareBy<FreeConfigItem> { it.protocol }.thenBy { it.name })
            FreeConfigSortMode.COUNTRY -> filtered.sortedWith(compareBy<FreeConfigItem> { it.countryNameFa }.thenBy { it.name })
        }
    }
}
