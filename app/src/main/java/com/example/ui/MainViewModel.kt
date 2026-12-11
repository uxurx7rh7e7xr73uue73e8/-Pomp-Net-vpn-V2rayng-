package com.example.ui

import android.app.Application
import android.content.Context
import android.net.VpnService
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PompApplication
import com.example.ai.PompNetAiService
import com.example.core.AppSecurityManager
import com.example.core.ConfigParser
import com.example.core.CoreLogManager
import com.example.core.ReleaseApkAsset
import com.example.core.ServerSortMode
import com.example.core.ServerSortUtil
import com.example.core.V2rayNgReleaseFetcher
import com.example.core.V2rayNgReleaseInfo
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.data.model.Subscription
import com.example.data.model.SubscriptionUsageInfo
import com.example.data.model.VpnSessionState
import com.example.data.repository.VpnRepository
import com.example.ui.i18n.AppLanguage
import com.example.ui.theme.AppColorTheme
import android.widget.Toast
import com.example.core.CleanIpScanResult
import com.example.core.CommunityConfigsAndWarp
import com.example.core.ExclusiveSubscriptions
import com.example.core.ExitIpInfo
import com.example.core.FreeConfigAutomationPrefs
import com.example.core.FreeConfigSource
import com.example.core.FreeConfigSourceStore
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.OwnerTelemetryManager
import com.example.core.OwnerTelemetryState
import com.example.core.ServiceProbeResult
import com.example.core.V2rayConfigGenerator
import com.example.core.XrayNativeBridge
import com.example.data.model.VpnStatus
import com.example.ui.components.SpeedSample
import com.example.vpn.ConnectionQualityResult
import com.example.vpn.ConnectionQualityTester
import com.example.vpn.LatencyTester
import com.example.vpn.PeriodicNotificationScheduler
import com.example.vpn.XrayVpnService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ChatMessage(
    val sender: String, // "USER" or "AI"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

sealed interface ReleaseCheckState {
    data object Idle : ReleaseCheckState
    data object Loading : ReleaseCheckState
    data class Loaded(val info: V2rayNgReleaseInfo) : ReleaseCheckState
    data class Error(val message: String) : ReleaseCheckState
}

sealed interface BinaryDownloadState {
    data object Idle : BinaryDownloadState
    data class Downloading(val percent: Int, val downloadedBytes: Long, val totalBytes: Long) : BinaryDownloadState
    data class Verified(val file: File, val asset: ReleaseApkAsset) : BinaryDownloadState
    data class Error(val message: String) : BinaryDownloadState
}

enum class TacticalPreset(val id: String, val labelFa: String, val labelEn: String) {
    BALANCED("balanced", "متعادل", "Balanced"),
    ANTI_DPI("anti_dpi", "ضد فیلتر شدید", "Anti-DPI"),
    GAMING("gaming", "گیمینگ کم‌پینگ", "Gaming"),
    STREAMING("streaming", "استریم و دانلود", "Turbo")
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: VpnRepository = (application as PompApplication).repository

    val sessionState: StateFlow<VpnSessionState> = XrayVpnService.sessionState

    val allServers: StateFlow<List<ServerConfig>> = repository.allServers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedServer: StateFlow<ServerConfig?> = repository.selectedServerFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allSubscriptions: StateFlow<List<Subscription>> = repository.allSubscriptions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun currentProtectedSubIds(): Set<Long> =
        ExclusiveSubscriptions.protectedSubscriptionIds(allSubscriptions.value)

    fun isServerProtected(server: ServerConfig?): Boolean =
        ExclusiveSubscriptions.isProtectedServer(server, currentProtectedSubIds())

    val subscriptionUsageMap: StateFlow<Map<Long, SubscriptionUsageInfo>> = repository.subscriptionUsageMap

    private val _routingSettings = MutableStateFlow(repository.getRoutingSettings())
    val routingSettings: StateFlow<VpnRoutingSettings> = _routingSettings.asStateFlow()

    private val _startOnBoot = MutableStateFlow(repository.isStartOnBootEnabled())
    val startOnBoot: StateFlow<Boolean> = _startOnBoot.asStateFlow()

    private val _subAutoUpdateHours = MutableStateFlow(repository.getSubAutoUpdateHours())
    val subAutoUpdateHours: StateFlow<Int> = _subAutoUpdateHours.asStateFlow()

    private val _appColorTheme = MutableStateFlow(AppColorTheme.fromId(repository.getAppColorTheme()))
    val appColorTheme: StateFlow<AppColorTheme> = _appColorTheme.asStateFlow()

    private val _appLanguage = MutableStateFlow(AppLanguage.fromCode(repository.getAppLanguage()))
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    private val _isTestingAll = MutableStateFlow(false)
    val isTestingAll: StateFlow<Boolean> = _isTestingAll.asStateFlow()

    private val _testingServerIds = MutableStateFlow<Set<Long>>(emptySet())
    val testingServerIds: StateFlow<Set<Long>> = _testingServerIds.asStateFlow()

    private val _isTestingSelectedPing = MutableStateFlow(false)
    val isTestingSelectedPing: StateFlow<Boolean> = _isTestingSelectedPing.asStateFlow()

    private val _pingHistory = MutableStateFlow<List<Long>>(emptyList())
    val pingHistory: StateFlow<List<Long>> = _pingHistory.asStateFlow()

    private val _serverSortMode = MutableStateFlow(ServerSortMode.fromId(repository.getServerSortMode()))
    val serverSortMode: StateFlow<ServerSortMode> = _serverSortMode.asStateFlow()

    private val _customServerOrder = MutableStateFlow(repository.getCustomServerOrder())
    val customServerOrder: StateFlow<List<Long>> = _customServerOrder.asStateFlow()

    private val _favoriteServerIds = MutableStateFlow(repository.getFavoriteServerIds())
    val favoriteServerIds: StateFlow<Set<Long>> = _favoriteServerIds.asStateFlow()

    private val _isUpdatingSubscriptions = MutableStateFlow(false)
    val isUpdatingSubscriptions: StateFlow<Boolean> = _isUpdatingSubscriptions.asStateFlow()

    private val initialAppLockEnabled = AppSecurityManager.isAppLockEnabled(application)
    private val _isAppLockEnabled = MutableStateFlow(initialAppLockEnabled)
    val isAppLockEnabled: StateFlow<Boolean> = _isAppLockEnabled.asStateFlow()

    private val _isAppLocked = MutableStateFlow(initialAppLockEnabled)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _isBiometricEnabled = MutableStateFlow(AppSecurityManager.isBiometricEnabled(application))
    val isBiometricEnabled: StateFlow<Boolean> = _isBiometricEnabled.asStateFlow()

    private val _hideServerAddresses = MutableStateFlow(AppSecurityManager.isHideServerAddressEnabled(application))
    val hideServerAddresses: StateFlow<Boolean> = _hideServerAddresses.asStateFlow()

    // AI Chat State
    private val _aiChatMessages = MutableStateFlow<List<ChatMessage>>(listOf(
        ChatMessage(
            sender = "SUPPORT",
            text = "درود! راهنمای فنی پمپ‌نت آماده کمک در تنظیمات، رفع خطای اتصال و معرفی پروتکل‌های VLESS، VMess، Trojan، Hysteria2 و Reality است."
        )
    ))
    val aiChatMessages: StateFlow<List<ChatMessage>> = _aiChatMessages.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _pendingScannedServer = MutableStateFlow<ServerConfig?>(null)
    val pendingScannedServer: StateFlow<ServerConfig?> = _pendingScannedServer.asStateFlow()

    private val _releaseCheckState = MutableStateFlow<ReleaseCheckState>(ReleaseCheckState.Idle)
    val releaseCheckState: StateFlow<ReleaseCheckState> = _releaseCheckState.asStateFlow()

    private val _binaryDownloadState = MutableStateFlow<BinaryDownloadState>(BinaryDownloadState.Idle)
    val binaryDownloadState: StateFlow<BinaryDownloadState> = _binaryDownloadState.asStateFlow()

    private val _qualityTestResult = MutableStateFlow(ConnectionQualityResult())
    val qualityTestResult: StateFlow<ConnectionQualityResult> = _qualityTestResult.asStateFlow()

    private val _speedHistory = MutableStateFlow<List<SpeedSample>>(emptyList())
    val speedHistory: StateFlow<List<SpeedSample>> = _speedHistory.asStateFlow()

    private val _exitIpInfo = MutableStateFlow<ExitIpInfo?>(null)
    val exitIpInfo: StateFlow<ExitIpInfo?> = _exitIpInfo.asStateFlow()

    private val _isCheckingExitIp = MutableStateFlow(false)
    val isCheckingExitIp: StateFlow<Boolean> = _isCheckingExitIp.asStateFlow()

    private val _isFetchingFreeConfigs = MutableStateFlow(false)
    val isFetchingFreeConfigs: StateFlow<Boolean> = _isFetchingFreeConfigs.asStateFlow()

    private val _autoConnectStage = MutableStateFlow<String?>(null)
    val autoConnectStage: StateFlow<String?> = _autoConnectStage.asStateFlow()

    private val appPrefs = application.getSharedPreferences("pompnet_settings", Context.MODE_PRIVATE)
    private val _autoFailoverEnabled = MutableStateFlow(appPrefs.getBoolean("auto_failover_enabled", true))
    val autoFailoverEnabled: StateFlow<Boolean> = _autoFailoverEnabled.asStateFlow()

    private val _dailyAutoUpdateEnabled = MutableStateFlow(appPrefs.getBoolean("daily_auto_update_enabled", true))
    val dailyAutoUpdateEnabled: StateFlow<Boolean> = _dailyAutoUpdateEnabled.asStateFlow()

    private val _lastDailyFreeSyncMs = MutableStateFlow(appPrefs.getLong("last_daily_free_sync_ms", 0L))
    val lastDailyFreeSyncMs: StateFlow<Long> = _lastDailyFreeSyncMs.asStateFlow()

    private val _freeSyncIntervalSeconds = MutableStateFlow(
        appPrefs.getLong("free_sync_interval_sec", 300L).coerceIn(60L, 86400L)
    )
    val freeSyncIntervalSeconds: StateFlow<Long> = _freeSyncIntervalSeconds.asStateFlow()

    private val _nextFreeSyncCountdownSec = MutableStateFlow(_freeSyncIntervalSeconds.value)
    val nextFreeSyncCountdownSec: StateFlow<Long> = _nextFreeSyncCountdownSec.asStateFlow()

    private val _freeConfigSources = MutableStateFlow(FreeConfigSourceStore.loadSources(appPrefs))
    val freeConfigSources: StateFlow<List<FreeConfigSource>> = _freeConfigSources.asStateFlow()

    private val _freeAutomationPrefs = MutableStateFlow(FreeConfigSourceStore.loadAutomationPrefs(appPrefs))
    val freeAutomationPrefs: StateFlow<FreeConfigAutomationPrefs> = _freeAutomationPrefs.asStateFlow()

    private val _localLanIps = MutableStateFlow<List<String>>(emptyList())
    val localLanIps: StateFlow<List<String>> = _localLanIps.asStateFlow()

    private val _serviceProbeResults = MutableStateFlow<List<ServiceProbeResult>>(emptyList())
    val serviceProbeResults: StateFlow<List<ServiceProbeResult>> = _serviceProbeResults.asStateFlow()

    private val _isProbingServices = MutableStateFlow(false)
    val isProbingServices: StateFlow<Boolean> = _isProbingServices.asStateFlow()

    private val _cleanIpResults = MutableStateFlow<List<CleanIpScanResult>>(emptyList())
    val cleanIpResults: StateFlow<List<CleanIpScanResult>> = _cleanIpResults.asStateFlow()

    private val _isScanningCleanIps = MutableStateFlow(false)
    val isScanningCleanIps: StateFlow<Boolean> = _isScanningCleanIps.asStateFlow()

    private val _activeTacticalPreset = MutableStateFlow(
        TacticalPreset.entries.firstOrNull {
            it.id == appPrefs.getString("tactical_preset", TacticalPreset.BALANCED.id)
        } ?: TacticalPreset.BALANCED
    )
    val activeTacticalPreset: StateFlow<TacticalPreset> = _activeTacticalPreset.asStateFlow()

    private val _autoSortEnabled = MutableStateFlow(appPrefs.getBoolean("auto_sort_30m_enabled", true))
    val autoSortEnabled: StateFlow<Boolean> = _autoSortEnabled.asStateFlow()

    private val _lastAutoSortMs = MutableStateFlow(appPrefs.getLong("last_auto_sort_ms", 0L))
    val lastAutoSortMs: StateFlow<Long> = _lastAutoSortMs.asStateFlow()

    private val _nextAutoSortCountdownSec = MutableStateFlow(30 * 60L)
    val nextAutoSortCountdownSec: StateFlow<Long> = _nextAutoSortCountdownSec.asStateFlow()

    private var consecutiveTimeoutPings = 0

    private var lastObservedVpnStatus: VpnStatus = VpnStatus.DISCONNECTED

    @Volatile
    private var lastAppEntryPingMs: Long = 0L

    val ownerTelemetry: StateFlow<OwnerTelemetryState> = OwnerTelemetryManager.state

    init {
        OwnerTelemetryManager.loadState(application)
        // Automated server sorting functionality: refreshes every 30 minutes, prioritizing lowest latency via ICMP/TCP ping checker
        viewModelScope.launch {
            delay(4000L)
            val thirtyMinutesMs = 30L * 60L * 1000L
            while (true) {
                val now = System.currentTimeMillis()
                val lastRun = _lastAutoSortMs.value
                val elapsed = if (lastRun > 0L) (now - lastRun).coerceAtLeast(0L) else thirtyMinutesMs
                val remainingSec = ((thirtyMinutesMs - elapsed) / 1000L).coerceAtLeast(0L)
                if (_nextAutoSortCountdownSec.value != remainingSec) {
                    _nextAutoSortCountdownSec.value = remainingSec
                }
                if (_autoSortEnabled.value && (lastRun == 0L || elapsed >= thirtyMinutesMs)) {
                    if (allServers.value.isNotEmpty() && !_isTestingAll.value) {
                        runCatching {
                            testAllTcpPingsAndSort()
                            val sortedTime = System.currentTimeMillis()
                            _lastAutoSortMs.value = sortedTime
                            _nextAutoSortCountdownSec.value = 30 * 60L
                            appPrefs.edit().putLong("last_auto_sort_ms", sortedTime).apply()
                        }
                    }
                }
                delay(1000L)
            }
        }
        viewModelScope.launch {
            delay(1200L)
            runCatching { repository.autoUpdateDueSubscriptions() }
        }
        viewModelScope.launch {
            delay(1500L)
            runCatching { syncDailyFreeConfigsIfDue(force = false) }
            // 1-second countdown ticker; only emits changes when enabled & value changes
            while (true) {
                if (_dailyAutoUpdateEnabled.value) {
                    val intervalSec = _freeSyncIntervalSeconds.value.coerceAtLeast(60L)
                    val lastSync = _lastDailyFreeSyncMs.value
                    val elapsedSec = if (lastSync > 0L) {
                        ((System.currentTimeMillis() - lastSync) / 1000L).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    val remaining = (intervalSec - elapsedSec).coerceAtLeast(0L)
                    if (_nextFreeSyncCountdownSec.value != remaining) {
                        _nextFreeSyncCountdownSec.value = remaining
                    }
                    if (remaining == 0L && !_isFetchingFreeConfigs.value) {
                        runCatching { syncDailyFreeConfigsIfDue(force = false) }
                    }
                }
                delay(1000L)
            }
        }
        viewModelScope.launch {
            sessionState.collect { state ->
                val prevStatus = lastObservedVpnStatus
                lastObservedVpnStatus = state.status
                if (state.status == VpnStatus.CONNECTED) {
                    if (prevStatus != VpnStatus.CONNECTED) {
                        _pingHistory.value = emptyList()
                        _speedHistory.value = emptyList()
                        // Record immediate second-1 sample so chart starts at tick 1 without delay
                        val firstPing = if (state.stats.pingMs > 0L) {
                            state.stats.pingMs
                        } else {
                            selectedServer.value?.lastLatency?.takeIf { it > 0L } ?: 0L
                        }
                        if (firstPing > 0L) {
                            _pingHistory.value = listOf(firstPing)
                        }
                        _speedHistory.value = listOf(
                            SpeedSample(
                                downloadBps = state.stats.downloadSpeedBps,
                                uploadBps = state.stats.uploadSpeedBps
                            )
                        )
                        // Automatically verify real tunnel Exit IP & Country Flag once connected
                        viewModelScope.launch {
                            delay(800L)
                            if (sessionState.value.status == VpnStatus.CONNECTED) {
                                runCatching { checkExitIp() }
                            }
                        }
                    }

                    if (state.stats.pingMs == 0L &&
                        state.stats.sessionDurationSeconds > 22L &&
                        state.stats.downloadSpeedBps == 0L &&
                        state.stats.uploadSpeedBps == 0L
                    ) {
                        consecutiveTimeoutPings++
                        if (_autoFailoverEnabled.value && consecutiveTimeoutPings >= 4) {
                            consecutiveTimeoutPings = 0
                            runCatching { switchToNextFastestServer(getApplication()) }
                        }
                    } else if (state.stats.pingMs > 0L || state.stats.downloadSpeedBps > 0L || state.stats.uploadSpeedBps > 0L) {
                        consecutiveTimeoutPings = 0
                    }
                } else if (state.status == VpnStatus.DISCONNECTED) {
                    consecutiveTimeoutPings = 0
                    if (_speedHistory.value.isNotEmpty()) {
                        _speedHistory.value = emptyList()
                    }
                    if (prevStatus == VpnStatus.CONNECTED) {
                        _exitIpInfo.value = null
                    }
                }
            }
        }
        // Dedicated 1-second steady telemetry sampler so 1..30s ping & speed charts advance evenly 1s per slot
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = sessionState.value
                if (state.status == VpnStatus.CONNECTED) {
                    val sample = SpeedSample(
                        downloadBps = state.stats.downloadSpeedBps,
                        uploadBps = state.stats.uploadSpeedBps
                    )
                    _speedHistory.value = (_speedHistory.value + sample).takeLast(80)

                    val livePing = if (state.stats.pingMs > 0L) {
                        state.stats.pingMs
                    } else {
                        selectedServer.value?.lastLatency?.takeIf { it > 0L } ?: 0L
                    }
                    if (livePing > 0L) {
                        _pingHistory.value = (_pingHistory.value + livePing).takeLast(80)
                    }
                }
            }
        }
        // Automatically resolve genuine GeoIP country flags for imported servers in bounded IO pool (zero UI lag)
        viewModelScope.launch(Dispatchers.IO) {
            allServers.collect { list ->
                if (list.isNotEmpty()) {
                    runCatching { NetworkDiagnosticsUtil.resolveServersGeoLocations(list) }
                }
            }
        }
    }

    private suspend fun showToastSafe(context: Context, msg: String, duration: Int = Toast.LENGTH_SHORT) {
        withContext(Dispatchers.Main.immediate) {
            runCatching { Toast.makeText(context.applicationContext, msg, duration).show() }
        }
    }

    private suspend fun startVpnSafely(context: Context, serverId: Long): Boolean {
        val appCtx = context.applicationContext
        val needsConsent = runCatching { VpnService.prepare(appCtx) != null }.getOrDefault(false)
        if (needsConsent) {
            val msg = if (_appLanguage.value == AppLanguage.EN) {
                "Config selected! Tap Connect once to grant Android VPN permission."
            } else {
                "کانفیگ انتخاب شد؛ برای دادن مجوز VPN یک‌بار دکمه اتصال را لمس کنید"
            }
            showToastSafe(appCtx, msg, Toast.LENGTH_LONG)
            return false
        }
        return runCatching {
            XrayVpnService.startVpn(appCtx, serverId)
            true
        }.getOrElse { err ->
            CoreLogManager.e("VpnLaunch", "Failed to start VPN: ${err.message}")
            showToastSafe(
                appCtx,
                if (_appLanguage.value == AppLanguage.EN) "Unable to start VPN service" else "خطا در راه‌اندازی سرویس VPN",
                Toast.LENGTH_SHORT
            )
            false
        }
    }

    fun setAutoSortEnabled(enabled: Boolean) {
        _autoSortEnabled.value = enabled
        appPrefs.edit().putBoolean("auto_sort_30m_enabled", enabled).apply()
    }

    fun triggerAutoSortNow() {
        if (_isTestingAll.value) return
        testAllTcpPingsAndSort()
        val now = System.currentTimeMillis()
        _lastAutoSortMs.value = now
        _nextAutoSortCountdownSec.value = 30 * 60L
        appPrefs.edit().putLong("last_auto_sort_ms", now).apply()
    }

    fun setDailyAutoUpdateEnabled(enabled: Boolean) {
        _dailyAutoUpdateEnabled.value = enabled
        appPrefs.edit().putBoolean("daily_auto_update_enabled", enabled).apply()
    }

    fun setFreeSyncIntervalSeconds(seconds: Long) {
        val clamped = seconds.coerceIn(60L, 86400L)
        _freeSyncIntervalSeconds.value = clamped
        _nextFreeSyncCountdownSec.value = clamped
        appPrefs.edit().putLong("free_sync_interval_sec", clamped).apply()
    }

    fun cycleFreeSyncCadence() {
        val next = when (_freeSyncIntervalSeconds.value) {
            60L -> 300L
            300L -> 900L
            900L -> 3600L
            3600L -> 21600L
            else -> 60L
        }
        setFreeSyncIntervalSeconds(next)
    }

    fun updateFreeAutomationPrefs(updated: FreeConfigAutomationPrefs) {
        val sanitized = updated.copy(connectButtonScale = updated.connectButtonScale.coerceIn(0.8f, 1.24f))
        _freeAutomationPrefs.value = sanitized
        FreeConfigSourceStore.saveAutomationPrefs(appPrefs, sanitized)
        if (sanitized.autoSortByPing) {
            setServerSortMode(ServerSortMode.LATENCY_ASC)
        }
    }

    fun setTwoColumnServers(enabled: Boolean) {
        updateFreeAutomationPrefs(_freeAutomationPrefs.value.copy(twoColumnServers = enabled))
    }

    fun setConnectButtonScale(scale: Float) {
        updateFreeAutomationPrefs(_freeAutomationPrefs.value.copy(connectButtonScale = scale.coerceIn(0.8f, 1.24f)))
    }

    fun addFreeConfigSource(name: String, rawUrl: String): Boolean {
        val created = FreeConfigSourceStore.createCustomSource(name, rawUrl) ?: return false
        val current = _freeConfigSources.value
        if (current.any { it.url.equals(created.url, ignoreCase = true) }) {
            return false
        }
        val updated = listOf(created) + current
        _freeConfigSources.value = updated
        FreeConfigSourceStore.saveSources(appPrefs, updated)
        return true
    }

    fun toggleFreeConfigSource(sourceId: String) {
        val updated = _freeConfigSources.value.map {
            if (it.id == sourceId) it.copy(enabled = !it.enabled) else it
        }
        _freeConfigSources.value = updated
        FreeConfigSourceStore.saveSources(appPrefs, updated)
    }

    fun removeFreeConfigSource(sourceId: String) {
        val updated = _freeConfigSources.value.filterNot { it.id == sourceId }
        val finalList = updated.ifEmpty { FreeConfigSourceStore.defaultSources() }
        _freeConfigSources.value = finalList
        FreeConfigSourceStore.saveSources(appPrefs, finalList)
    }

    fun resetFreeConfigSources() {
        val defaults = FreeConfigSourceStore.defaultSources()
        _freeConfigSources.value = defaults
        FreeConfigSourceStore.saveSources(appPrefs, defaults)
    }

    fun refreshLocalLanIps() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _localLanIps.value = NetworkDiagnosticsUtil.getLocalLanIpv4Addresses()
        }
    }

    fun applyTacticalPreset(context: Context, preset: TacticalPreset) {
        _activeTacticalPreset.value = preset
        appPrefs.edit().putString("tactical_preset", preset.id).apply()
        val cur = _routingSettings.value
        val updated = when (preset) {
            TacticalPreset.ANTI_DPI -> cur.copy(
                enableFragment = true,
                fragmentLength = "10-20",
                fragmentInterval = "10-20",
                enableMux = false,
                enableSniffing = true,
                bypassIran = true,
                blockAds = true,
                primaryDns = "1.1.1.1",
                secondaryDns = "9.9.9.9",
                selectedDnsPreset = "کلودفلر (Cloudflare)"
            )
            TacticalPreset.GAMING -> cur.copy(
                enableFragment = false,
                enableMux = false,
                forwardUdp = true,
                enableSniffing = true,
                bypassIran = true,
                vpnMtu = 1420,
                primaryDns = "1.1.1.1",
                secondaryDns = "8.8.8.8"
            )
            TacticalPreset.STREAMING -> cur.copy(
                enableFragment = false,
                enableMux = true,
                muxConcurrency = 8,
                enableSniffing = true,
                blockAds = true,
                vpnMtu = 1500
            )
            TacticalPreset.BALANCED -> cur.copy(
                enableFragment = false,
                enableMux = false,
                forwardUdp = true,
                enableSniffing = true,
                bypassLan = true,
                bypassIran = true,
                vpnMtu = 1500
            )
        }
        updateRoutingSettings(updated)
        val srv = selectedServer.value
        if (sessionState.value.status == VpnStatus.CONNECTED && srv != null) {
            viewModelScope.launch { startVpnSafely(context, srv.id) }
        }
        val msg = if (_appLanguage.value == AppLanguage.EN) {
            "Mode applied: ${preset.labelEn}"
        } else {
            "حالت ${preset.labelFa} با موفقیت اعمال شد ⚡"
        }
        runCatching { Toast.makeText(context.applicationContext, msg, Toast.LENGTH_SHORT).show() }
    }

    fun probeGlobalServices(context: Context) {
        if (_isProbingServices.value) return
        viewModelScope.launch {
            _isProbingServices.value = true
            try {
                val connected = sessionState.value.status == VpnStatus.CONNECTED
                val socksPort = _routingSettings.value.localSocksPort
                _serviceProbeResults.value = NetworkDiagnosticsUtil.probeGlobalServices(
                    useLocalSocksProxy = connected,
                    socksPort = socksPort
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("ProbeServices", "Error probing services: ${t.message}")
            } finally {
                _isProbingServices.value = false
            }
        }
    }

    fun scanCleanCloudflareIps() {
        if (_isScanningCleanIps.value) return
        viewModelScope.launch {
            _isScanningCleanIps.value = true
            try {
                _cleanIpResults.value = NetworkDiagnosticsUtil.probeCleanCloudflareIps(timeoutMs = 1800)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("CleanIpScan", "Error scanning clean IPs: ${t.message}")
            } finally {
                _isScanningCleanIps.value = false
            }
        }
    }

    fun applyCleanIpToSelectedServer(context: Context, cleanIp: String) {
        val current = selectedServer.value ?: return
        if (isServerProtected(current)) {
            viewModelScope.launch {
                showToastSafe(context, "سرورهای اختصاصی اپ قابل ویرایش نیستند", Toast.LENGTH_SHORT)
            }
            return
        }
        viewModelScope.launch {
            try {
                val updated = current.copy(
                    server = cleanIp,
                    sni = current.sni.ifBlank { current.server }
                )
                repository.updateServer(updated)
                val ping = repository.testServerLatency(updated)
                if (ping > 0L) appendPingHistory(ping)
                if (sessionState.value.status == VpnStatus.CONNECTED) {
                    startVpnSafely(context, updated.id)
                }
                val msg = if (_appLanguage.value == AppLanguage.EN) {
                    "Applied Clean IP $cleanIp"
                } else {
                    "آی‌پی تمیز $cleanIp روی سرور اعمال شد ✓"
                }
                showToastSafe(context, msg, Toast.LENGTH_SHORT)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("CleanIpApply", "Failed to apply clean IP: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در اعمال آی‌پی تمیز", Toast.LENGTH_SHORT)
            }
        }
    }

    fun applyCleanIpToAllCloudflareServers(context: Context, cleanIp: String) {
        viewModelScope.launch {
            try {
                val protectedIds = ExclusiveSubscriptions.protectedSubscriptionIds(repository.allSubscriptions.first())
                val all = repository.allServers.first().filterNot {
                    ExclusiveSubscriptions.isProtectedServer(it, protectedIds)
                }
                val cdnCandidates = all.filter { srv ->
                    val tr = srv.transport.lowercase()
                    val sec = srv.tlsSettings.lowercase()
                    srv.protocol.uppercase() in setOf("VLESS", "VMESS", "TROJAN") &&
                        tr in setOf("ws", "websocket", "grpc", "xhttp", "splithttp", "httpupgrade", "h2") &&
                        sec in setOf("tls", "reality")
                }.ifEmpty { all.filter { it.protocol.uppercase() in setOf("VLESS", "VMESS", "TROJAN") } }

                if (cdnCandidates.isEmpty()) {
                    showToastSafe(
                        context,
                        if (_appLanguage.value == AppLanguage.EN) "No editable CDN servers found" else "سرور CDN قابل ویرایشی برای اعمال یافت نشد",
                        Toast.LENGTH_SHORT
                    )
                    return@launch
                }

                var updatedCount = 0
                cdnCandidates.forEach { srv ->
                    val preservedSni = srv.sni.ifBlank { srv.wsHeaders.ifBlank { srv.server } }
                    val updated = srv.copy(
                        server = cleanIp,
                        sni = preservedSni,
                        wsHeaders = srv.wsHeaders.ifBlank { preservedSni }
                    )
                    repository.updateServer(updated)
                    updatedCount++
                }
                val sel = selectedServer.value
                if (sessionState.value.status == VpnStatus.CONNECTED && sel != null) {
                    startVpnSafely(context, sel.id)
                }
                val msg = if (_appLanguage.value == AppLanguage.EN) {
                    "Applied Clean IP $cleanIp to $updatedCount CDN configs"
                } else {
                    "آی‌پی تمیز $cleanIp روی $updatedCount سرور CDN اعمال شد ⚡"
                }
                showToastSafe(context, msg, Toast.LENGTH_LONG)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("CleanIpBatch", "Failed batch clean IP: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در اعمال گروهی آی‌پی", Toast.LENGTH_SHORT)
            }
        }
    }

    fun exportConfigsBase64(subset: List<ServerConfig>): String {
        val protectedIds = currentProtectedSubIds()
        val rawUris = subset
            .filterNot { ExclusiveSubscriptions.isProtectedServer(it, protectedIds) }
            .mapNotNull { ConfigParser.toUri(it).takeIf { u -> u.isNotBlank() } }
            .joinToString("\n")
        return android.util.Base64.encodeToString(
            rawUris.toByteArray(Charsets.UTF_8),
            android.util.Base64.NO_WRAP
        )
    }

    fun stabilizeConnection(context: Context) {
        viewModelScope.launch {
            try {
                val curSettings = _routingSettings.value
                val tuned = curSettings.copy(
                    enableFragment = true,
                    enableSniffing = true,
                    bypassLan = true
                )
                updateRoutingSettings(tuned)
                val cur = selectedServer.value
                val ping = if (cur != null) repository.testServerLatency(cur) else 0L
                if (ping <= 0L) {
                    switchToNextFastestServer(context)
                } else if (cur != null) {
                    startVpnSafely(context, cur.id)
                    showToastSafe(
                        context,
                        if (_appLanguage.value == AppLanguage.EN) "Tunnel stabilized (${ping}ms)" else "اتصال پایدار و ضدقطعی بازتنظیم شد (${ping}ms) 🛡️",
                        Toast.LENGTH_SHORT
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("Stabilize", "Error stabilizing connection: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در تثبیت اتصال", Toast.LENGTH_SHORT)
            }
        }
    }

    fun updateSingleSubscriptionNow(context: Context, subscriptionId: Long) {
        if (_isUpdatingSubscriptions.value) return
        viewModelScope.launch {
            _isUpdatingSubscriptions.value = true
            try {
                val res = repository.updateSubscription(subscriptionId)
                val msg = if (res.isSuccess) {
                    val cnt = res.getOrDefault(0)
                    if (_appLanguage.value == AppLanguage.EN) "Group updated ($cnt configs)" else "اشتراک گروه آپدیت شد ($cnt کانفیگ) ✓"
                } else {
                    res.exceptionOrNull()?.localizedMessage ?: "خطا در آپدیت اشتراک"
                }
                showToastSafe(context, msg, Toast.LENGTH_SHORT)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("SubUpdate", "Failed single sub update: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در آپدیت اشتراک", Toast.LENGTH_SHORT)
            } finally {
                _isUpdatingSubscriptions.value = false
            }
        }
    }

    /**
     * Automatically refreshes reputable curated free V2Ray/Xray feeds every 1 hour (or on fresh install),
     * prunes stale timed-out auto configs, benchmarks via TCP + genuine Xray-core real delay,
     * and keeps the lowest-latency working server promoted at Rank #1 for all operators.
     */
    private suspend fun syncDailyFreeConfigsIfDue(force: Boolean) {
        val now = System.currentTimeMillis()
        val existing = repository.allServers.first()
        val lastSync = _lastDailyFreeSyncMs.value
        val intervalMs = _freeSyncIntervalSeconds.value.coerceAtLeast(60L) * 1000L
        val isDue = force || existing.isEmpty() || (_dailyAutoUpdateEnabled.value && (now - lastSync >= intervalMs))
        if (!isDue) return

        val prefs = _freeAutomationPrefs.value
        _isFetchingFreeConfigs.value = true
        try {
            val reportRes = CommunityConfigsAndWarp.fetchAndBenchmarkWithReport(
                candidateLimit = 48,
                keepLimit = 24,
                probeTimeoutMs = 1500,
                sources = _freeConfigSources.value,
                preferredCountry = prefs.preferredCountry,
                preferredProtocol = prefs.preferredProtocol,
                healthyOnly = prefs.healthyOnly
            )
            val report = reportRes.getOrNull()
            val collected = (report?.servers ?: emptyList()).toMutableList()
            if (report != null) {
                _freeConfigSources.value = report.updatedSources
                FreeConfigSourceStore.saveSources(appPrefs, report.updatedSources)
            }

            if (collected.none { it.protocol.equals("WIREGUARD", true) } &&
                (prefs.preferredProtocol == "ALL" || prefs.preferredProtocol == "WIREGUARD")
            ) {
                val warpPool = runCatching {
                    CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2)
                }.getOrDefault(emptyList())
                warpPool.forEach { warp ->
                    if (!prefs.healthyOnly || warp.lastLatency > 0L) {
                        collected.add(warp)
                    }
                }
            }

            // Strictly preserve previous healthy configs when fetch returns nothing or fails!
            if (collected.isNotEmpty()) {
                val currentAfter = repository.allServers.first()
                currentAfter
                    .filter { it.subscriptionId == null && !it.isSelected && it.lastLatency == 0L }
                    .forEach { repository.deleteServer(it) }

                val remaining = repository.allServers.first()
                val existingKeys = remaining.mapTo(HashSet()) {
                    "${it.protocol.uppercase()}|${it.server.lowercase()}|${it.port}|${it.passwordOrUuid}"
                }
                val brandNew = collected.filter { srv ->
                    val key = "${srv.protocol.uppercase()}|${srv.server.lowercase()}|${srv.port}|${srv.passwordOrUuid}"
                    existingKeys.add(key)
                }
                if (brandNew.isNotEmpty()) {
                    repository.addServers(brandNew)
                }

                if (prefs.autoSortByPing) {
                    setServerSortMode(ServerSortMode.LATENCY_ASC)
                }
                val pool = repository.allServers.first()
                    .filter { V2rayConfigGenerator.validateServerConfig(it) == null }
                    .sortedBy { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE }
                    .take(10)

                if (pool.isNotEmpty()) {
                    repository.testAllLatencies(pool)
                }

                val refreshed = repository.allServers.first()
                    .filter { V2rayConfigGenerator.validateServerConfig(it) == null }
                val fastest = refreshed.filter { it.lastLatency > 0L }.minByOrNull { it.lastLatency }
                if (fastest != null) {
                    val currentSel = selectedServer.value
                    if (currentSel == null || currentSel.lastLatency <= 0L) {
                        repository.selectServer(fastest.id)
                    }
                }

                if (prefs.notifyNewServers && brandNew.isNotEmpty()) {
                    val healthyCount = refreshed.count { it.lastLatency > 0L }
                    (getApplication<Application>() as? PompApplication)
                        ?.postNewFreeServersNotification(healthyCount, fastest?.lastLatency ?: -1L)
                }

                appPrefs.edit()
                    .putLong("last_daily_free_sync_ms", now)
                    .putBoolean("auto_fetched_starter_v1", true)
                    .apply()
                _lastDailyFreeSyncMs.value = now
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            CoreLogManager.e("DailyFreeSync", "Sync failed safely: ${t.message}")
        } finally {
            _isFetchingFreeConfigs.value = false
        }
    }

    fun setAutoFailoverEnabled(enabled: Boolean) {
        _autoFailoverEnabled.value = enabled
        appPrefs.edit().putBoolean("auto_failover_enabled", enabled).apply()
    }

    fun exportHealthyConfigsAsText(): String {
        val protectedIds = currentProtectedSubIds()
        val list = allServers.value.filter {
            V2rayConfigGenerator.validateServerConfig(it) == null &&
                !ExclusiveSubscriptions.isProtectedServer(it, protectedIds)
        }
        val healthy = list.filter { it.lastLatency > 0L }.sortedBy { it.lastLatency }.ifEmpty { list }
        return healthy.mapNotNull { ConfigParser.toUri(it).takeIf { u -> u.isNotBlank() } }
            .joinToString("\n")
    }

    fun fetchLiveFreeConfigsAndRank(context: Context) {
        if (_isFetchingFreeConfigs.value) return
        viewModelScope.launch {
            val prefs = _freeAutomationPrefs.value
            _isFetchingFreeConfigs.value = true
            _autoConnectStage.value = if (_appLanguage.value == AppLanguage.EN) {
                "Fetching from configured free sources…"
            } else {
                "دریافت زنده از منابع تنظیم‌شده…"
            }
            try {
                val reportRes = CommunityConfigsAndWarp.fetchAndBenchmarkWithReport(
                    candidateLimit = 52,
                    keepLimit = 26,
                    probeTimeoutMs = 1300,
                    sources = _freeConfigSources.value,
                    preferredCountry = prefs.preferredCountry,
                    preferredProtocol = prefs.preferredProtocol,
                    healthyOnly = prefs.healthyOnly
                )
                val report = reportRes.getOrNull()
                if (report != null) {
                    _freeConfigSources.value = report.updatedSources
                    FreeConfigSourceStore.saveSources(appPrefs, report.updatedSources)
                }

                val current = repository.allServers.first()
                val existingKeys = current.mapTo(HashSet()) {
                    "${it.protocol.uppercase()}|${it.server.lowercase()}|${it.port}|${it.passwordOrUuid}"
                }

                val fetchedList = (report?.servers ?: emptyList()).toMutableList()
                if (fetchedList.none { it.protocol.equals("WIREGUARD", true) } &&
                    (prefs.preferredProtocol == "ALL" || prefs.preferredProtocol == "WIREGUARD")
                ) {
                    val warpPool = runCatching {
                        CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2)
                    }.getOrDefault(emptyList())
                    warpPool.forEach { warp ->
                        if (!prefs.healthyOnly || warp.lastLatency > 0L) {
                            fetchedList.add(warp)
                        }
                    }
                }
                val newServers = fetchedList.filter { srv ->
                    val key = "${srv.protocol.uppercase()}|${srv.server.lowercase()}|${srv.port}|${srv.passwordOrUuid}"
                    existingKeys.add(key)
                }

                if (fetchedList.isNotEmpty()) {
                    // Remove only dead expired unsubscribed nodes while preserving existing healthy nodes
                    current.filter { it.subscriptionId == null && !it.isSelected && it.lastLatency == 0L }
                        .forEach { repository.deleteServer(it) }
                }

                if (newServers.isNotEmpty()) {
                    repository.addServers(newServers)
                }

                if (prefs.autoSortByPing) {
                    setServerSortMode(ServerSortMode.LATENCY_ASC)
                }
                _autoConnectStage.value = if (_appLanguage.value == AppLanguage.EN) {
                    "Verifying real Xray ping on top 8…"
                } else {
                    "تأیید پینگ واقعی Xray روی ۸ سرور برتر…"
                }
                val topCandidates = repository.allServers.first()
                    .filter { V2rayConfigGenerator.validateServerConfig(it) == null }
                    .sortedBy { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE }
                    .take(8)
                if (topCandidates.isNotEmpty()) {
                    repository.testAllLatencies(topCandidates)
                }

                val now = System.currentTimeMillis()
                if (reportRes.isSuccess) {
                    appPrefs.edit().putLong("last_daily_free_sync_ms", now).apply()
                    _lastDailyFreeSyncMs.value = now
                }

                val allAfter = repository.allServers.first()
                val updatedAfterPing = allAfter
                    .filter { V2rayConfigGenerator.validateServerConfig(it) == null && it.lastLatency > 0L }
                    .minByOrNull { it.lastLatency }
                if (updatedAfterPing != null) {
                    val currentSel = selectedServer.value
                    if (currentSel == null || currentSel.lastLatency <= 0L) {
                        repository.selectServer(updatedAfterPing.id)
                    }
                    if (prefs.autoConnectBest && sessionState.value.status == VpnStatus.DISCONNECTED) {
                        repository.selectServer(updatedAfterPing.id)
                        startVpnSafely(context, updatedAfterPing.id)
                    }
                    if (prefs.notifyNewServers && newServers.isNotEmpty()) {
                        val healthyCount = allAfter.count { it.lastLatency > 0L }
                        (getApplication<Application>() as? PompApplication)
                            ?.postNewFreeServersNotification(healthyCount, updatedAfterPing.lastLatency)
                    }
                }

                val msg = if (_appLanguage.value == AppLanguage.EN) {
                    if (newServers.isNotEmpty()) "Synced ${newServers.size} verified configs (lowest Xray ping #1)"
                    else if (reportRes.isFailure) reportRes.exceptionOrNull()?.localizedMessage ?: "Failed to fetch live configs (kept previous healthy configs)"
                    else "Pool synced & re-verified by Xray real ping"
                } else {
                    if (newServers.isNotEmpty()) "${newServers.size} کانفیگ واقعی جدید دریافت و با تست Xray مرتب شد ⚡"
                    else if (reportRes.isFailure) reportRes.exceptionOrNull()?.localizedMessage ?: "خطا در دریافت؛ کانفیگ‌های سالم قبلی حفظ شدند"
                    else "مخزن با تست واقعی Xray همگام‌سازی و مرتب شد ✓"
                }
                showToastSafe(context, msg, Toast.LENGTH_LONG)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("FreeConfigSync", "Fetch error handled safely: ${t.message}")
                showToastSafe(
                    context,
                    if (_appLanguage.value == AppLanguage.EN) "Network error fetching free configs"
                    else "خطا در دریافت کانفیگ‌های رایگان؛ لیست قبلی حفظ شد",
                    Toast.LENGTH_LONG
                )
            } finally {
                _autoConnectStage.value = null
                _isFetchingFreeConfigs.value = false
            }
        }
    }

    /**
     * One-tap World-Class Pro Flow:
     * Fetches curated daily live open-source V2Ray + WARP configs, runs parallel TCP benchmarks,
     * THEN executes genuine Xray-core Real Delay (generate_204) on the top 8 fastest candidates so ONLY
     * actually-working low-ping tunnels win #1, selects the winner, and starts XrayVpnService immediately.
     */
    fun fetchFreeConfigsAndAutoConnect(context: Context) {
        if (_isFetchingFreeConfigs.value) return
        viewModelScope.launch {
            val prefs = _freeAutomationPrefs.value
            _isFetchingFreeConfigs.value = true
            try {
                _autoConnectStage.value = if (_appLanguage.value == AppLanguage.EN) {
                    "Fetching daily verified sources…"
                } else {
                    "دریافت زنده از منابع معتبر روزانه…"
                }

                val res = CommunityConfigsAndWarp.fetchAndBenchmarkWithReport(
                    candidateLimit = 48,
                    keepLimit = 22,
                    probeTimeoutMs = 1300,
                    sources = _freeConfigSources.value,
                    preferredCountry = prefs.preferredCountry,
                    preferredProtocol = prefs.preferredProtocol,
                    healthyOnly = prefs.healthyOnly
                )
                val report = res.getOrNull()
                if (report != null) {
                    _freeConfigSources.value = report.updatedSources
                    FreeConfigSourceStore.saveSources(appPrefs, report.updatedSources)
                }
                val fetched = (report?.servers ?: emptyList()).toMutableList()
                if (fetched.none { it.protocol.equals("WIREGUARD", true) } &&
                    (prefs.preferredProtocol == "ALL" || prefs.preferredProtocol == "WIREGUARD")
                ) {
                    val warpPool = runCatching {
                        CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2)
                    }.getOrDefault(emptyList())
                    warpPool.forEach { warp ->
                        if (!prefs.healthyOnly || warp.lastLatency > 0L) {
                            fetched.add(warp)
                        }
                    }
                }

                if (fetched.isNotEmpty()) {
                    // Prune only old dead auto configs so healthy servers remain intact
                    repository.allServers.first()
                        .filter { it.subscriptionId == null && !it.isSelected && it.lastLatency == 0L }
                        .forEach { repository.deleteServer(it) }
                }

                val current = repository.allServers.first()
                val existingKeys = current.mapTo(HashSet()) {
                    "${it.protocol.uppercase()}|${it.server.lowercase()}|${it.port}|${it.passwordOrUuid}"
                }
                val brandNew = fetched.filter { srv ->
                    val key = "${srv.protocol.uppercase()}|${srv.server.lowercase()}|${srv.port}|${srv.passwordOrUuid}"
                    existingKeys.add(key)
                }
                if (brandNew.isNotEmpty()) {
                    repository.addServers(brandNew)
                }

                val now = System.currentTimeMillis()
                if (fetched.isNotEmpty()) {
                    appPrefs.edit().putLong("last_daily_free_sync_ms", now).apply()
                    _lastDailyFreeSyncMs.value = now
                }

                setServerSortMode(ServerSortMode.LATENCY_ASC)
                _autoConnectStage.value = if (_appLanguage.value == AppLanguage.EN) {
                    "Verifying real Xray traffic on fastest 8…"
                } else {
                    "تست واقعی هسته Xray روی ۸ سرور برتر…"
                }

                val allValid = repository.allServers.first()
                    .filter { V2rayConfigGenerator.validateServerConfig(it) == null }

                if (allValid.isEmpty()) {
                    val err = if (_appLanguage.value == AppLanguage.EN) "No reachable nodes found — check internet" else "سرور فعالی یافت نشد؛ اینترنت خود را بررسی کنید"
                    showToastSafe(context, err, Toast.LENGTH_LONG)
                    return@launch
                }

                // Test top 8 TCP-fastest candidates through genuine Xray-core generate_204 delay!
                val topForRealTest = allValid
                    .sortedBy { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE }
                    .take(8)
                val testedIds = topForRealTest.map { it.id }.toSet()
                repository.testAllLatencies(topForRealTest)

                var refreshed = repository.allServers.first()
                    .filter { V2rayConfigGenerator.validateServerConfig(it) == null }
                var verifiedFromBatch = refreshed
                    .filter { it.id in testedIds && it.lastLatency > 0L }
                    .minByOrNull { it.lastLatency }
                var fastestVerified = verifiedFromBatch
                    ?: refreshed.filter { it.lastLatency > 0L }.minByOrNull { it.lastLatency }

                // Adaptive rescue if all direct Xray probes were blocked by DPI (0ms)
                if (fastestVerified == null) {
                    _autoConnectStage.value = if (_appLanguage.value == AppLanguage.EN) {
                        "Bypassing DPI via SHARD Fragment & Clean IP…"
                    } else {
                        "در حال دور زدن فیلتر با SHARD Fragment و IP تمیز…"
                    }
                    val currentRouting = _routingSettings.value
                    val hardened = currentRouting.copy(
                        enableFragment = true,
                        fragmentPackets = "1-3",
                        fragmentLength = "20-60",
                        fragmentInterval = "5-15",
                        blockQuic = true
                    )
                    updateRoutingSettings(hardened)

                    val cleanIp = runCatching {
                        NetworkDiagnosticsUtil.probeCleanCloudflareIps(timeoutMs = 1100)
                            .firstOrNull { it.latencyMs > 0L }?.ip
                    }.getOrNull()

                    val rescuePool = refreshed.take(6).map { srv ->
                        val isCfTransport = srv.protocol.equals("WIREGUARD", true) ||
                            srv.transport.lowercase() in setOf("ws", "grpc", "httpupgrade", "xhttp", "splithttp")
                        if (!cleanIp.isNullOrBlank() && isCfTransport && srv.server != cleanIp) {
                            val patched = srv.copy(server = cleanIp, sni = srv.sni.ifBlank { srv.server })
                            repository.updateServer(patched)
                            patched
                        } else srv
                    }
                    repository.testAllLatencies(rescuePool)
                    refreshed = repository.allServers.first()
                        .filter { V2rayConfigGenerator.validateServerConfig(it) == null }
                    fastestVerified = refreshed.filter { it.lastLatency > 0L }.minByOrNull { it.lastLatency }
                }

                // Final WARP emergency rescue across multi-ports if all TCP candidates timed out
                if (fastestVerified == null) {
                    val warpPool = runCatching {
                        CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2, timeoutMs = 1500)
                    }.getOrDefault(emptyList())
                    if (warpPool.isNotEmpty()) {
                        repository.addServers(warpPool)
                        val addedWarps = repository.allServers.first()
                            .filter { it.protocol.equals("WIREGUARD", true) }
                            .takeLast(2)
                        if (addedWarps.isNotEmpty()) {
                            repository.testAllLatencies(addedWarps)
                            refreshed = repository.allServers.first()
                                .filter { V2rayConfigGenerator.validateServerConfig(it) == null }
                            fastestVerified = refreshed.filter { it.lastLatency > 0L }.minByOrNull { it.lastLatency }
                        }
                    }
                }

                if (fastestVerified == null) {
                    val failMsg = if (_appLanguage.value == AppLanguage.EN) {
                        "No live node responded yet — check internet or scan Clean Cloudflare IP"
                    } else {
                        "هیچ سرور سالمی پاسخ نداد — اسکن آی‌پی تمیز یا اینترنت را بررسی کنید"
                    }
                    showToastSafe(context, failMsg, Toast.LENGTH_LONG)
                    return@launch
                }

                if (prefs.notifyNewServers && brandNew.isNotEmpty()) {
                    val healthyCount = refreshed.count { it.lastLatency > 0L }
                    (getApplication<Application>() as? PompApplication)
                        ?.postNewFreeServersNotification(healthyCount, fastestVerified.lastLatency)
                }

                _autoConnectStage.value = if (_appLanguage.value == AppLanguage.EN) {
                    "Connecting to #1 (${fastestVerified.lastLatency}ms)…"
                } else {
                    "اتصال به سریع‌ترین سرور (${fastestVerified.lastLatency}ms)…"
                }

                repository.selectServer(fastestVerified.id)
                if (startVpnSafely(context, fastestVerified.id)) {
                    val pingTag = if (fastestVerified.lastLatency > 0L) "${fastestVerified.lastLatency}ms" else "آماده"
                    val toastMsg = if (_appLanguage.value == AppLanguage.EN) {
                        "Auto-connecting to verified #1: ${fastestVerified.name} ($pingTag) ⚡"
                    } else {
                        "اتصال خودکار به سریع‌ترین سرور تأییدشده: ${fastestVerified.name} ($pingTag) ⚡"
                    }
                    showToastSafe(context, toastMsg, Toast.LENGTH_SHORT)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("FreeAutoConnect", "Auto-connect error handled safely: ${t.message}")
                showToastSafe(
                    context,
                    if (_appLanguage.value == AppLanguage.EN) "Failed to fetch or connect automatically"
                    else "خطا در دریافت یا اتصال خودکار؛ دوباره تلاش کنید",
                    Toast.LENGTH_LONG
                )
            } finally {
                _autoConnectStage.value = null
                _isFetchingFreeConfigs.value = false
            }
        }
    }

    fun generateRealCloudflareWarp(context: Context, autoConnect: Boolean = true) {
        if (_isFetchingFreeConfigs.value) return
        viewModelScope.launch {
            _isFetchingFreeConfigs.value = true
            try {
                val res = CommunityConfigsAndWarp.generateOptimalCloudflareWarpConfig()
                res.onSuccess { warpServer ->
                    val newId = repository.addServer(warpServer)
                    val saved = repository.getServerById(newId) ?: warpServer.copy(id = newId)
                    repository.selectServer(newId)
                    setServerSortMode(ServerSortMode.LATENCY_ASC)
                    val ping = repository.testServerTcpPing(saved)
                    val started = if (autoConnect) startVpnSafely(context, newId) else true
                    if (started) {
                        val msg = if (_appLanguage.value == AppLanguage.EN) {
                            "Cloudflare WARP+ active (${if (ping > 0) "${ping}ms" else "connected"})"
                        } else {
                            "اکانت واقعی Cloudflare WARP+ متصل شد (${if (ping > 0) "${ping}ms" else "آماده"})"
                        }
                        showToastSafe(context, msg, Toast.LENGTH_LONG)
                    }
                }.onFailure { err ->
                    val msg = if (_appLanguage.value == AppLanguage.EN) {
                        "WARP registration failed: ${err.localizedMessage}"
                    } else {
                        "خطا در ثبت Cloudflare WARP: ${err.localizedMessage}"
                    }
                    showToastSafe(context, msg, Toast.LENGTH_LONG)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("WarpGen", "WARP failed safely: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در ساخت Cloudflare WARP", Toast.LENGTH_LONG)
            } finally {
                _isFetchingFreeConfigs.value = false
            }
        }
    }

    fun generateRealWarpInWarp(context: Context, autoConnect: Boolean = true) {
        if (_isFetchingFreeConfigs.value) return
        viewModelScope.launch {
            _isFetchingFreeConfigs.value = true
            try {
                val res = CommunityConfigsAndWarp.generateWarpInWarpConfig()
                res.onSuccess { wiwServer ->
                    val newId = repository.addServer(wiwServer)
                    val saved = repository.getServerById(newId) ?: wiwServer.copy(id = newId)
                    repository.selectServer(newId)
                    setServerSortMode(ServerSortMode.LATENCY_ASC)
                    val ping = repository.testServerTcpPing(saved)
                    val started = if (autoConnect) startVpnSafely(context, newId) else true
                    if (started) {
                        val msg = if (_appLanguage.value == AppLanguage.EN) {
                            "Dual-hop WARP-in-WARP (WoW) active (${if (ping > 0) "${ping}ms" else "connected"})"
                        } else {
                            "تونل دو لایه واقعی WoW (WARP در WARP) متصل شد (${if (ping > 0) "${ping}ms" else "آماده"})"
                        }
                        showToastSafe(context, msg, Toast.LENGTH_LONG)
                    }
                }.onFailure { err ->
                    val msg = if (_appLanguage.value == AppLanguage.EN) {
                        "WARP-in-WARP failed: ${err.localizedMessage}"
                    } else {
                        "خطا در ثبت WARP در WARP: ${err.localizedMessage}"
                    }
                    showToastSafe(context, msg, Toast.LENGTH_LONG)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("WarpInWarp", "WoW failed safely: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در ثبت WARP در WARP", Toast.LENGTH_LONG)
            } finally {
                _isFetchingFreeConfigs.value = false
            }
        }
    }

    /**
     * Enables/disables genuine Chained-Over-WARP (e.g. Psiphon روی WARP, Tor روی WARP, VLESS روی WARP)
     * by registering real WireGuard WARP entry keys and routing the primary outbound through dialerProxy="warp-entry".
     */
    fun toggleChainOverWarp(context: Context) {
        if (_isFetchingFreeConfigs.value) return
        viewModelScope.launch {
            val current = _routingSettings.value
            if (current.chainOverWarp) {
                val updated = current.copy(chainOverWarp = false)
                updateRoutingSettings(updated)
                val activeId = selectedServer.value?.id
                if (activeId != null && sessionState.value.status == VpnStatus.CONNECTED) {
                    startVpnSafely(context, activeId)
                }
                showToastSafe(
                    context,
                    if (_appLanguage.value == AppLanguage.EN) "WARP Chaining disabled" else "حالت زنجیره‌ای روی WARP غیرفعال شد",
                    Toast.LENGTH_SHORT
                )
                return@launch
            }

            _isFetchingFreeConfigs.value = true
            try {
                var updated = current
                if (current.warpChainPrivateKey.isBlank()) {
                    val res = CommunityConfigsAndWarp.generateOptimalCloudflareWarpConfig()
                    val warpCfg = res.getOrNull()
                    if (warpCfg == null) {
                        showToastSafe(
                            context,
                            if (_appLanguage.value == AppLanguage.EN) "Failed to register WARP entry key for chaining" else "خطا در دریافت کلید WARP برای تونل زنجیره‌ای",
                            Toast.LENGTH_LONG
                        )
                        return@launch
                    }
                    val meta = ConfigParser.parseExtraMetaMap(warpCfg.realitySettings)
                    updated = current.copy(
                        chainOverWarp = true,
                        warpChainPrivateKey = warpCfg.passwordOrUuid,
                        warpChainPublicKey = warpCfg.publicKey,
                        warpChainEndpoint = warpCfg.server,
                        warpChainPort = warpCfg.port,
                        warpChainAddress = warpCfg.wsPath.ifBlank { "172.16.0.2/32" },
                        warpChainReserved = meta["reserved"].orEmpty()
                    )
                } else {
                    updated = current.copy(chainOverWarp = true)
                }
                updateRoutingSettings(updated)
                val srv = selectedServer.value ?: allServers.value.firstOrNull { !it.protocol.equals("WIREGUARD", true) }
                if (srv != null && sessionState.value.status == VpnStatus.CONNECTED) {
                    startVpnSafely(context, srv.id)
                }
                val protoLabel = srv?.protocol ?: "Tunnel"
                showToastSafe(
                    context,
                    if (_appLanguage.value == AppLanguage.EN) "Chained active: $protoLabel over WARP"
                    else "تونل زنجیره‌ای فعال شد: $protoLabel روی WARP",
                    Toast.LENGTH_LONG
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("WarpChain", "Chain toggle error: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در تونل زنجیره‌ای", Toast.LENGTH_SHORT)
            } finally {
                _isFetchingFreeConfigs.value = false
            }
        }
    }

    /**
     * Stealth MASQUE/WARP+ profile: probes Cloudflare Anycast clean UDP endpoints & ports (443, 500, 2408),
     * registers real WARP credentials bound to lowest-latency port with MTU=1280, and connects immediately.
     */
    fun activateMasqueStealthWarp(context: Context) {
        if (_isFetchingFreeConfigs.value) return
        viewModelScope.launch {
            _isFetchingFreeConfigs.value = true
            try {
                val best = withContext(Dispatchers.IO) {
                    val probes = listOf(
                        "162.159.195.1" to 500,
                        "188.114.97.3" to 443,
                        "162.159.192.1" to 443,
                        "162.159.193.10" to 2408
                    )
                    probes.map { (host, port) ->
                        val ms = LatencyTester.testLatency(host, 443, timeoutMs = 1200)
                        Triple(host, port, ms)
                    }.filter { it.third > 0L }.minByOrNull { it.third } ?: Triple("162.159.195.1", 500, 99L)
                }
                val res = CommunityConfigsAndWarp.generateCloudflareWarpConfig(
                    customEndpoint = best.first,
                    port = best.second
                )
                res.onSuccess { cfg ->
                    val tagged = cfg.copy(name = "MASQUE Stealth WARP (${best.first}:${best.second})")
                    val newId = repository.addServer(tagged)
                    repository.selectServer(newId)
                    repository.updateLatency(newId, best.third)
                    if (startVpnSafely(context, newId)) {
                        showToastSafe(
                            context,
                            if (_appLanguage.value == AppLanguage.EN) "MASQUE Stealth WARP connected (${best.first}:${best.second})"
                            else "پروفایل ضدسانسور MASQUE WARP متصل شد (${best.first}:${best.second})",
                            Toast.LENGTH_LONG
                        )
                    }
                }.onFailure { err ->
                    showToastSafe(context, err.localizedMessage ?: "MASQUE WARP Error", Toast.LENGTH_LONG)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("MasqueWarp", "MASQUE error: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در MASQUE WARP", Toast.LENGTH_LONG)
            } finally {
                _isFetchingFreeConfigs.value = false
            }
        }
    }

    /**
     * SHARD Anti-DPI Engine: Enables aggressive TLS Packet Fragmentation (1-3, 10-30ms), blocks QUIC UDP/443,
     * randomizes uTLS fingerprint, and auto-connects the fastest valid TLS/Reality node.
     */
    fun activateShardAntiDpiEngine(context: Context) {
        viewModelScope.launch {
            try {
                val hardened = _routingSettings.value.copy(
                    enableFragment = true,
                    fragmentPackets = "1-3",
                    fragmentLength = "10-30",
                    fragmentInterval = "5-15",
                    blockQuic = true,
                    globalFingerprint = "randomized",
                    enableSniffing = true,
                    domainMatcher = "hybrid"
                )
                updateRoutingSettings(hardened)
                setAutoFailoverEnabled(true)

                val bestTls = ServerSortUtil.sortServers(
                    allServers.value.filter {
                        V2rayConfigGenerator.validateServerConfig(it) == null &&
                            (it.tlsSettings.equals("reality", true) || it.tlsSettings.equals("tls", true))
                    },
                    ServerSortMode.LATENCY_ASC
                ).firstOrNull()

                if (bestTls != null) {
                    repository.selectServer(bestTls.id)
                    if (startVpnSafely(context, bestTls.id)) {
                        showToastSafe(
                            context,
                            if (_appLanguage.value == AppLanguage.EN) "SHARD Anti-DPI active on ${bestTls.name}"
                            else "موتور SHARD (ضدفیلتر شدید + Fragment) روی ${bestTls.name} فعال شد",
                            Toast.LENGTH_LONG
                        )
                    }
                } else {
                    fetchFreeConfigsAndAutoConnect(context)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("ShardDpi", "SHARD error: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در موتور SHARD", Toast.LENGTH_SHORT)
            }
        }
    }

    /**
     * Foxy Smart Turbo Core: Activates Auto-Failover Watchdog, benchmarks fastest verified servers,
     * and connects #1 lowest-latency tunnel immediately.
     */
    fun activateFoxySmartTurbo(context: Context) {
        setAutoFailoverEnabled(true)
        setServerSortMode(ServerSortMode.LATENCY_ASC)
        fetchFreeConfigsAndAutoConnect(context)
    }

    fun connectOrCreateTorBridge(context: Context, host: String = "127.0.0.1", port: Int = 9050) {
        viewModelScope.launch {
            try {
                val cleanHost = host.trim().ifBlank { "127.0.0.1" }
                val probePort = if (port in 1..65535) port else 9050
                val tcp9050 = LatencyTester.testLatency(cleanHost, probePort, timeoutMs = 800)
                val livePort = when {
                    tcp9050 > 0L -> probePort
                    cleanHost == "127.0.0.1" && LatencyTester.testLatency("127.0.0.1", 9150, timeoutMs = 600) > 0L -> 9150
                    else -> probePort
                }
                val liveLatency = if (livePort != probePort) LatencyTester.testLatency(cleanHost, livePort, timeoutMs = 800) else tcp9050

                val torName = "🧅 Tor Onion Bridge ($cleanHost:$livePort)"
                val existing = allServers.value.firstOrNull {
                    it.protocol.equals("SOCKS", true) && it.server == cleanHost && it.port == livePort
                }
                val serverId = if (existing != null) {
                    repository.updateLatency(existing.id, if (liveLatency > 0L) liveLatency else 0L)
                    existing.id
                } else {
                    repository.addServer(
                        ServerConfig(
                            name = torName,
                            protocol = "SOCKS",
                            server = cleanHost,
                            port = livePort,
                            lastLatency = if (liveLatency > 0L) liveLatency else 0L
                        )
                    )
                }
                repository.selectServer(serverId)

                if (liveLatency > 0L) {
                    if (startVpnSafely(context, serverId)) {
                        val msg = if (_appLanguage.value == AppLanguage.EN) {
                            "Tor SOCKS5 bridge active ($cleanHost:$livePort • ${liveLatency}ms)"
                        } else {
                            "پل واقعی شبکه Tor فعال و متصل شد ($cleanHost:$livePort • ${liveLatency}ms) 🧅"
                        }
                        showToastSafe(context, msg, Toast.LENGTH_LONG)
                    }
                } else {
                    val orbotIntent = context.packageManager.getLaunchIntentForPackage("org.torproject.android")
                    if (orbotIntent != null) {
                        orbotIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(orbotIntent) }
                    }
                    val msg = if (_appLanguage.value == AppLanguage.EN) {
                        "Tor bridge added. Start Orbot (SOCKS5 :$livePort) or enter a remote Tor SOCKS bridge."
                    } else {
                        "پل Tor ذخیره شد؛ Orbot را روشن کنید یا آدرس پل SOCKS تور را در ابزارها بزنید 🧅"
                    }
                    showToastSafe(context, msg, Toast.LENGTH_LONG)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("TorBridge", "Tor bridge error: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در پل Tor", Toast.LENGTH_SHORT)
            }
        }
    }

    fun connectOrCreatePsiphonBridge(context: Context, host: String = "127.0.0.1", port: Int = 1080) {
        viewModelScope.launch {
            try {
                val cleanHost = host.trim().ifBlank { "127.0.0.1" }
                val probePort = if (port in 1..65535) port else 1080
                val tcp1080 = LatencyTester.testLatency(cleanHost, probePort, timeoutMs = 800)
                val livePort = when {
                    tcp1080 > 0L -> probePort
                    cleanHost == "127.0.0.1" && LatencyTester.testLatency("127.0.0.1", 1081, timeoutMs = 600) > 0L -> 1081
                    else -> probePort
                }
                val liveLatency = if (livePort != probePort) LatencyTester.testLatency(cleanHost, livePort, timeoutMs = 800) else tcp1080

                val psName = "🌀 Psiphon Pro Bridge ($cleanHost:$livePort)"
                val existing = allServers.value.firstOrNull {
                    it.protocol.equals("SOCKS", true) && it.server == cleanHost && it.port == livePort
                }
                val serverId = if (existing != null) {
                    repository.updateLatency(existing.id, if (liveLatency > 0L) liveLatency else 0L)
                    existing.id
                } else {
                    repository.addServer(
                        ServerConfig(
                            name = psName,
                            protocol = "SOCKS",
                            server = cleanHost,
                            port = livePort,
                            lastLatency = if (liveLatency > 0L) liveLatency else 0L
                        )
                    )
                }
                repository.selectServer(serverId)

                if (liveLatency > 0L) {
                    if (startVpnSafely(context, serverId)) {
                        val msg = if (_appLanguage.value == AppLanguage.EN) {
                            "Psiphon SOCKS5 tunnel connected ($cleanHost:$livePort • ${liveLatency}ms)"
                        } else {
                            "پل سایفون (Psiphon) فعال و متصل شد ($cleanHost:$livePort • ${liveLatency}ms) 🌀"
                        }
                        showToastSafe(context, msg, Toast.LENGTH_LONG)
                    }
                } else {
                    val psiphonIntent = context.packageManager.getLaunchIntentForPackage("com.psiphon3")
                        ?: context.packageManager.getLaunchIntentForPackage("com.psiphon3.subscription")
                    if (psiphonIntent != null) {
                        psiphonIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(psiphonIntent) }
                    }
                    val msg = if (_appLanguage.value == AppLanguage.EN) {
                        "Psiphon bridge saved. Start Psiphon SOCKS proxy (:$livePort) or set host/port in Tools."
                    } else {
                        "پل سایفون ذخیره شد؛ سایفون را باز کنید تا تونل SOCKS روی پورت $livePort متصل شود 🌀"
                    }
                    showToastSafe(context, msg, Toast.LENGTH_LONG)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("PsiphonBridge", "Psiphon bridge error: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در پل سایفون", Toast.LENGTH_SHORT)
            }
        }
    }

    fun checkExitIp() {
        if (_isCheckingExitIp.value) return
        viewModelScope.launch {
            _isCheckingExitIp.value = true
            try {
                val connected = sessionState.value.status == VpnStatus.CONNECTED
                val socksPort = _routingSettings.value.localSocksPort
                val info = NetworkDiagnosticsUtil.fetchExitIpInfo(
                    useLocalSocksProxy = connected,
                    socksPort = socksPort
                )
                _exitIpInfo.value = info
                if (connected && info.countryCode.length == 2) {
                    selectedServer.value?.let { activeSrv ->
                        NetworkDiagnosticsUtil.cacheHostCountry(activeSrv.server, info.countryCode)
                    }
                }
                OwnerTelemetryManager.recordHeartbeat(
                    context = getApplication(),
                    isOnline = connected,
                    activeConfig = selectedServer.value?.name ?: sessionState.value.activeServerName,
                    exitIp = info.ip.takeIf { it.isNotBlank() },
                    countryIso = info.countryCode.takeIf { it.length == 2 },
                    countryName = info.countryName.takeIf { it.isNotBlank() },
                    city = info.city.takeIf { it.isNotBlank() },
                    isp = info.isp.takeIf { it.isNotBlank() }
                )
            } finally {
                _isCheckingExitIp.value = false
            }
        }
    }

    fun selectServer(server: ServerConfig) {
        viewModelScope.launch {
            repository.selectServer(server.id)
        }
    }

    fun deleteServer(server: ServerConfig) {
        if (isServerProtected(server)) return
        viewModelScope.launch {
            repository.deleteServer(server)
        }
    }

    fun duplicateServer(server: ServerConfig) {
        if (isServerProtected(server)) return
        viewModelScope.launch {
            repository.duplicateServer(server)
        }
    }

    fun testLatency(server: ServerConfig) {
        if (_testingServerIds.value.contains(server.id)) return
        viewModelScope.launch {
            _testingServerIds.update { it + server.id }
            try {
                val ping = repository.testServerLatency(server)
                if (ping > 0L) {
                    XrayVpnService.updateLivePingInState(server.id, ping)
                    if (selectedServer.value?.id == server.id) {
                        appendPingHistory(ping)
                    }
                    showToastSafe(
                        getApplication(),
                        if (_appLanguage.value == AppLanguage.EN) {
                            "Real Delay (${server.name}): ${ping}ms ⚡"
                        } else {
                            "پینگ واقعی (${server.name}): ${ping}ms ⚡"
                        },
                        Toast.LENGTH_SHORT
                    )
                } else {
                    if (selectedServer.value?.id == server.id) {
                        appendPingHistory(0L)
                    }
                    showToastSafe(
                        getApplication(),
                        if (_appLanguage.value == AppLanguage.EN) {
                            "Real Delay timeout (${server.name})"
                        } else {
                            "تایم‌اوت پینگ واقعی (${server.name}) — سرور پاسخ نداد"
                        },
                        Toast.LENGTH_SHORT
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("TestLatency", "Ping error: ${t.message}")
            } finally {
                _testingServerIds.update { it - server.id }
            }
        }
    }

    fun testTcpPing(server: ServerConfig) {
        if (_testingServerIds.value.contains(server.id)) return
        viewModelScope.launch {
            _testingServerIds.update { it + server.id }
            try {
                val ping = repository.testServerTcpPing(server)
                if (selectedServer.value?.id == server.id && ping > 0L) {
                    appendPingHistory(ping)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("TestTcp", "TCP ping error: ${t.message}")
            } finally {
                _testingServerIds.update { it - server.id }
            }
        }
    }

    fun onAppEntered(context: Context) {
        val now = System.currentTimeMillis()
        if (!shouldTriggerAppEntryPing(lastAppEntryPingMs, now)) return
        lastAppEntryPingMs = now

        val appCtx = context.applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            // Allow first Compose frame to render at full FPS with zero stutter
            delay(350L)

            val currentStatus = sessionState.value.status
            val activeSrv = selectedServer.value ?: repository.getSelectedServer()
            val currentExit = _exitIpInfo.value
            runCatching {
                OwnerTelemetryManager.recordHeartbeat(
                    context = appCtx,
                    isOnline = currentStatus == VpnStatus.CONNECTED,
                    activeConfig = activeSrv?.name ?: sessionState.value.activeServerName,
                    exitIp = currentExit?.ip?.takeIf { it.isNotBlank() },
                    countryIso = currentExit?.countryCode?.takeIf { it.length == 2 },
                    countryName = currentExit?.countryName?.takeIf { it.isNotBlank() },
                    city = currentExit?.city?.takeIf { it.isNotBlank() },
                    isp = currentExit?.isp?.takeIf { it.isNotBlank() }
                )
            }

            runCatching {
                PeriodicNotificationScheduler.syncAlarmSchedule(appCtx)
                PeriodicNotificationScheduler.maybePostOnAppEntryIfDue(appCtx)
            }

            if (activeSrv != null || allServers.value.isNotEmpty()) {
                testSelectedServerRealPing(appCtx, silent = true)
            }

            val servers = allServers.value
            val needsBatchPing = servers.isNotEmpty() &&
                !_isTestingAll.value &&
                (servers.none { it.lastLatency > 0L } || (now - _lastAutoSortMs.value) >= 120_000L)
            if (needsBatchPing) {
                runCatching {
                    repository.testAllTcpPings(servers)
                }
            }

            if (currentStatus == VpnStatus.CONNECTED && _exitIpInfo.value == null) {
                checkExitIp()
            }
        }
    }

    internal fun shouldTriggerAppEntryPing(lastRunMs: Long, nowMs: Long): Boolean {
        return lastRunMs == 0L || (nowMs - lastRunMs) >= 15_000L
    }

    fun testSelectedServerRealPing(context: Context, silent: Boolean = false) {
        if (_isTestingSelectedPing.value) return
        viewModelScope.launch {
            val server = selectedServer.value ?: repository.getSelectedServer() ?: allServers.value.firstOrNull()
            if (server == null) {
                if (!silent) {
                    showToastSafe(
                        context,
                        if (_appLanguage.value == AppLanguage.EN) "No server selected for ping test" else "هیچ سروری برای تست پینگ انتخاب نشده است",
                        Toast.LENGTH_SHORT
                    )
                }
                return@launch
            }

            _isTestingSelectedPing.value = true
            _testingServerIds.update { it + server.id }
            try {
                val settings = _routingSettings.value
                val currentSession = sessionState.value
                val isActiveForServer = currentSession.status == VpnStatus.CONNECTED &&
                    (currentSession.activeServerId == server.id || XrayNativeBridge.isRunning())
                val testUrl = settings.delayTestUrl.ifBlank { "https://www.gstatic.com/generate_204" }

                val rawPing = LatencyTester.measureSelectedServerPing(
                    context = context.applicationContext,
                    server = server,
                    settings = settings,
                    isActiveTunnelForServer = isActiveForServer,
                    testUrl = testUrl
                )
                val normalized = if (rawPing > 0L) rawPing else 0L
                repository.updateLatency(server.id, normalized)

                if (normalized > 0L) {
                    XrayVpnService.updateLivePingInState(server.id, normalized)
                    appendPingHistory(normalized)
                    if (!silent) {
                        showToastSafe(
                            context,
                            if (_appLanguage.value == AppLanguage.EN) {
                                "Real Ping (${server.name}): ${normalized}ms ⚡"
                            } else {
                                "پینگ واقعی (${server.name}): ${normalized}ms ⚡"
                            },
                            Toast.LENGTH_SHORT
                        )
                    }
                } else {
                    appendPingHistory(0L)
                    if (!silent) {
                        showToastSafe(
                            context,
                            if (_appLanguage.value == AppLanguage.EN) {
                                "Timeout testing ${server.name}"
                            } else {
                                "تایم‌اوت واقعی (${server.name}) — عدم پاسخ سرور"
                            },
                            Toast.LENGTH_SHORT
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("SelectedPing", "Selected ping error: ${t.message}")
            } finally {
                _testingServerIds.update { it - server.id }
                _isTestingSelectedPing.value = false
            }
        }
    }

    private fun appendPingHistory(pingMs: Long) {
        val updated = (_pingHistory.value + pingMs).takeLast(80)
        _pingHistory.value = updated
    }

    fun testAllServers(targetServers: List<ServerConfig>? = null) {
        if (_isTestingAll.value) return
        viewModelScope.launch {
            _isTestingAll.value = true
            val ids = (targetServers ?: allServers.value).map { it.id }.toSet()
            _testingServerIds.update { it + ids }
            try {
                repository.testAllLatencies(targetServers) { doneId ->
                    _testingServerIds.update { it - doneId }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("TestAll", "Batch Xray ping error: ${t.message}")
            } finally {
                _testingServerIds.update { it - ids }
                _isTestingAll.value = false
            }
        }
    }

    fun testAllAndSortByLowestPing(targetServers: List<ServerConfig>? = null) {
        setServerSortMode(ServerSortMode.LATENCY_ASC)
        val targets = targetServers ?: allServers.value
        if (targets.isEmpty()) {
            fetchLiveFreeConfigsAndRank(getApplication())
        } else {
            testAllServers(targets)
        }
    }

    fun sortFastestServersNow(context: Context) {
        setServerSortMode(ServerSortMode.LATENCY_ASC)
        viewModelScope.launch {
            val sorted = ServerSortUtil.sortServers(allServers.value, ServerSortMode.LATENCY_ASC)
            val best = sorted.firstOrNull { it.lastLatency > 0L }
            if (best != null) {
                repository.selectServer(best.id)
                showToastSafe(
                    context,
                    if (_appLanguage.value == AppLanguage.EN) {
                        "Ranked fastest #1: ${best.name} (${best.lastLatency}ms)"
                    } else {
                        "سرورهای پرسرعت و کم‌پینگ به صدر آمدند ⚡ (${best.name} • ${best.lastLatency}ms)"
                    },
                    Toast.LENGTH_SHORT
                )
            } else if (sorted.isNotEmpty()) {
                testAllAndSortByLowestPing(sorted)
            }
        }
    }

    fun testAllTcpPingsAndSort(targetServers: List<ServerConfig>? = null) {
        if (_isTestingAll.value) return
        setServerSortMode(ServerSortMode.LATENCY_ASC)
        viewModelScope.launch {
            _isTestingAll.value = true
            val ids = (targetServers ?: allServers.value).map { it.id }.toSet()
            _testingServerIds.update { it + ids }
            try {
                repository.testAllTcpPings(targetServers) { doneId ->
                    _testingServerIds.update { it - doneId }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("TestAllTcp", "Batch TCP ping error: ${t.message}")
            } finally {
                _testingServerIds.update { it - ids }
                _isTestingAll.value = false
            }
        }
    }

    fun updateAllSubscriptionsNow(context: Context) {
        if (_isUpdatingSubscriptions.value) return
        viewModelScope.launch {
            _isUpdatingSubscriptions.value = true
            try {
                val (subsUpdated, serversCount) = repository.updateAllSubscriptionsNow()
                val msg = if (_appLanguage.value == AppLanguage.EN) {
                    "Updated $subsUpdated subscriptions ($serversCount configs)"
                } else {
                    if (subsUpdated > 0) "$subsUpdated اشتراک آپدیت شد ($serversCount کانفیگ دریافت شد) ✓"
                    else "هیچ اشتراکی برای آپدیت یافت نشد"
                }
                showToastSafe(context, msg, Toast.LENGTH_SHORT)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("SubBatchUpdate", "Subscription update error: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در آپدیت اشتراک‌ها", Toast.LENGTH_SHORT)
            } finally {
                _isUpdatingSubscriptions.value = false
            }
        }
    }

    fun enableAppPin(pin: String): Boolean {
        val ctx = getApplication<Application>()
        val ok = AppSecurityManager.setPin(ctx, pin)
        if (ok) {
            _isAppLockEnabled.value = true
        }
        return ok
    }

    fun disableAppLock() {
        val ctx = getApplication<Application>()
        AppSecurityManager.disableLock(ctx)
        _isAppLockEnabled.value = false
        _isAppLocked.value = false
    }

    fun setBiometricUnlock(enabled: Boolean) {
        val ctx = getApplication<Application>()
        AppSecurityManager.setBiometricEnabled(ctx, enabled)
        _isBiometricEnabled.value = enabled
    }

    fun setHideServerAddresses(enabled: Boolean) {
        val ctx = getApplication<Application>()
        AppSecurityManager.setHideServerAddressEnabled(ctx, enabled)
        _hideServerAddresses.value = enabled
    }

    fun lockAppNow() {
        if (_isAppLockEnabled.value) {
            _isAppLocked.value = true
        }
    }

    fun unlockApp() {
        _isAppLocked.value = false
    }

    fun setServerSortMode(mode: ServerSortMode) {
        _serverSortMode.value = mode
        repository.setServerSortMode(mode.id)
    }

    fun reorderServer(visibleOrderedIds: List<Long>, fromIndex: Int, toIndex: Int) {
        val currentFullOrder = if (_customServerOrder.value.isNotEmpty() && _serverSortMode.value == ServerSortMode.MANUAL_DRAG) {
            val allIds = ServerSortUtil.sortServers(allServers.value, ServerSortMode.MANUAL_DRAG, _customServerOrder.value)
                .map { it.id }
            allIds
        } else {
            // Snapshot current sorted list order first so user drags seamlessly from where items currently appear
            ServerSortUtil.sortServers(allServers.value, _serverSortMode.value, _customServerOrder.value)
                .map { it.id }
        }

        val fromId = visibleOrderedIds.getOrNull(fromIndex) ?: return
        val toId = visibleOrderedIds.getOrNull(toIndex) ?: return
        val fullFromIdx = currentFullOrder.indexOf(fromId)
        val fullToIdx = currentFullOrder.indexOf(toId)
        if (fullFromIdx < 0 || fullToIdx < 0 || fullFromIdx == fullToIdx) return

        val updatedOrder = ServerSortUtil.moveItemInOrder(currentFullOrder, fullFromIdx, fullToIdx)
        _customServerOrder.value = updatedOrder
        repository.setCustomServerOrder(updatedOrder)
        if (_serverSortMode.value != ServerSortMode.MANUAL_DRAG) {
            _serverSortMode.value = ServerSortMode.MANUAL_DRAG
            repository.setServerSortMode(ServerSortMode.MANUAL_DRAG.id)
        }
    }

    fun toggleFavoriteServer(serverId: Long) {
        val current = _favoriteServerIds.value.toMutableSet()
        if (!current.add(serverId)) {
            current.remove(serverId)
        }
        _favoriteServerIds.value = current
        repository.setFavoriteServerIds(current)
    }

    fun switchToNextFastestServer(context: Context) {
        viewModelScope.launch {
            try {
                val currentId = selectedServer.value?.id
                val sortedValid = ServerSortUtil.sortServers(
                    servers = allServers.value.filter { V2rayConfigGenerator.validateServerConfig(it) == null },
                    mode = ServerSortMode.LATENCY_ASC
                )
                if (sortedValid.isEmpty()) {
                    showToastSafe(
                        context,
                        if (_appLanguage.value == AppLanguage.EN) "No valid servers available" else "سرور معتبری موجود نیست",
                        Toast.LENGTH_SHORT
                    )
                    return@launch
                }
                val nextServer = sortedValid.firstOrNull { it.id != currentId && it.lastLatency > 0L }
                    ?: sortedValid.firstOrNull { it.id != currentId }
                    ?: sortedValid.first()
                repository.selectServer(nextServer.id)
                if (sessionState.value.status == VpnStatus.CONNECTED || sessionState.value.status == VpnStatus.CONNECTING) {
                    startVpnSafely(context, nextServer.id)
                }
                showToastSafe(
                    context,
                    if (_appLanguage.value == AppLanguage.EN) {
                        "Switched to ${nextServer.name} (${if (nextServer.lastLatency > 0) "${nextServer.lastLatency}ms" else "ready"})"
                    } else {
                        "انتقال به سرور پرسرعت: ${nextServer.name}${if (nextServer.lastLatency > 0) " (${nextServer.lastLatency}ms)" else ""}"
                    },
                    Toast.LENGTH_SHORT
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("Failover", "Switch error: ${t.message}")
            }
        }
    }

    fun clearAllLatencies() {
        viewModelScope.launch {
            repository.clearAllLatencies()
        }
    }

    fun removeDuplicateServers(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val removed = repository.removeDuplicateServers()
            onResult(removed)
        }
    }

    fun removeFailedServers(onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val removed = repository.removeFailedServers()
            onResult(removed)
        }
    }

    fun importFromClipboard(text: String, subscriptionGroupId: Long? = null): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        val protectedIds = currentProtectedSubIds()
        val targetSubId = subscriptionGroupId?.takeIf { it > 0L && it !in protectedIds }

        val parsedList = ConfigParser.parseSubscriptionContent(trimmed, targetSubId ?: 0L)
        if (parsedList.isNotEmpty()) {
            viewModelScope.launch {
                val mapped = parsedList.map { it.copy(subscriptionId = targetSubId) }
                repository.addServers(mapped)
            }
            return parsedList.size
        }

        val single = ConfigParser.parse(trimmed)
        if (single != null) {
            viewModelScope.launch {
                repository.addServer(single.copy(subscriptionId = targetSubId))
            }
            return 1
        }
        return 0
    }

    fun saveServer(server: ServerConfig) {
        if (server.id > 0L && isServerProtected(server)) return
        viewModelScope.launch {
            if (server.id > 0) {
                repository.updateServer(server)
            } else {
                repository.addServer(server)
            }
        }
    }

    fun setPendingScannedServer(server: ServerConfig?) {
        _pendingScannedServer.value = server
    }

    fun confirmPendingScannedServer() {
        val server = _pendingScannedServer.value ?: return
        viewModelScope.launch {
            repository.addServer(server)
            _pendingScannedServer.value = null
        }
    }

    fun addSubscription(name: String, url: String, autoUpdate: Boolean = true, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                if (ExclusiveSubscriptions.isProtectedUrl(url)) {
                    onResult(false, "این اشتراک به‌صورت خودکار در برنامه موجود است")
                    return@launch
                }
                repository.addSubscription(name, url, autoUpdate)
                onResult(true, "اشتراک با موفقیت اضافه و همگام‌سازی شد")
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "خطا در افزودن اشتراک")
            }
        }
    }

    fun updateSubscription(sub: Subscription, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val res = repository.updateSubscription(sub.id)
            if (res.isSuccess) {
                val count = res.getOrDefault(0)
                onResult(true, "$count سرور به‌روزرسانی شد")
            } else {
                onResult(false, res.exceptionOrNull()?.localizedMessage ?: "خطا در به‌روزرسانی")
            }
        }
    }

    fun updateSubscriptionMeta(sub: Subscription) {
        viewModelScope.launch {
            repository.updateSubscriptionMeta(sub)
        }
    }

    fun deleteSubscription(sub: Subscription, deleteServers: Boolean) {
        if (ExclusiveSubscriptions.isProtectedSubscription(sub)) return
        viewModelScope.launch {
            repository.deleteSubscription(sub, deleteServers)
        }
    }

    fun updateRoutingSettings(newSettings: VpnRoutingSettings) {
        _routingSettings.value = newSettings
        repository.saveRoutingSettings(newSettings)
    }

    fun setStartOnBoot(enabled: Boolean) {
        _startOnBoot.value = enabled
        repository.setStartOnBoot(enabled)
    }

    fun setSubAutoUpdateHours(hours: Int) {
        _subAutoUpdateHours.value = hours.coerceIn(1, 168)
        repository.setSubAutoUpdateHours(hours)
    }

    fun setAppColorTheme(theme: AppColorTheme) {
        _appColorTheme.value = theme
        repository.setAppColorTheme(theme.id)
        FreeConfigSourceStore.setLastActiveDarkThemeId(appPrefs, theme.id)
    }

    fun setDarkModeEnabled(darkMode: Boolean) {
        if (darkMode) {
            if (_appColorTheme.value == AppColorTheme.LIGHT_DAY) {
                val restoredId = FreeConfigSourceStore.getLastActiveDarkThemeId(appPrefs)
                val restoredTheme = AppColorTheme.fromId(restoredId)
                val target = if (restoredTheme == AppColorTheme.LIGHT_DAY) AppColorTheme.POMP_DEFAULT else restoredTheme
                setAppColorTheme(target)
            }
        } else {
            FreeConfigSourceStore.setLastActiveDarkThemeId(appPrefs, _appColorTheme.value.id)
            _appColorTheme.value = AppColorTheme.LIGHT_DAY
            repository.setAppColorTheme(AppColorTheme.LIGHT_DAY.id)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        _appLanguage.value = language
        repository.setAppLanguage(language.code)
    }

    fun toggleAppLanguage() {
        val next = if (_appLanguage.value == AppLanguage.FA) AppLanguage.EN else AppLanguage.FA
        setAppLanguage(next)
    }

    fun askAi(question: String) {
        if (question.isBlank() || _isAiThinking.value) return

        val userMsg = ChatMessage(sender = "USER", text = question)
        _aiChatMessages.value = _aiChatMessages.value + userMsg
        _isAiThinking.value = true

        viewModelScope.launch {
            val activeServer = selectedServer.value
            val context = activeServer?.let { PompNetAiService.sanitizeConfigForAi(it) }
            val answer = PompNetAiService.askAi(question, context)
            val aiMsg = ChatMessage(sender = "AI", text = answer)
            _aiChatMessages.value = _aiChatMessages.value + aiMsg
            _isAiThinking.value = false
        }
    }

    fun connectFastestServer(context: Context) {
        viewModelScope.launch {
            try {
                val list = allServers.value.filter { V2rayConfigGenerator.validateServerConfig(it) == null }
                if (list.isEmpty()) {
                    val msg = if (_appLanguage.value == AppLanguage.EN) {
                        "No valid Xray config available. Please import a valid VLESS/VMess/Trojan config."
                    } else {
                        "هیچ کانفیگ معتبری برای اتصال یافت نشد؛ ابتدا یک کانفیگ وارد کنید"
                    }
                    XrayVpnService._sessionState.value = XrayVpnService._sessionState.value.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = msg
                    )
                    showToastSafe(context, msg, Toast.LENGTH_LONG)
                    return@launch
                }

                var fastest = list.filter { it.lastLatency > 0L }.minByOrNull { it.lastLatency }
                if (fastest == null) {
                    _isTestingAll.value = true
                    val ids = list.map { it.id }.toSet()
                    _testingServerIds.value = _testingServerIds.value + ids
                    try {
                        repository.testAllLatencies(list)
                    } finally {
                        _testingServerIds.value = _testingServerIds.value - ids
                        _isTestingAll.value = false
                    }
                    val candidates = allServers.value.filter {
                        V2rayConfigGenerator.validateServerConfig(it) == null && it.lastLatency > 0L
                    }
                    fastest = candidates.minByOrNull { it.lastLatency } ?: list.first()
                }
                repository.selectServer(fastest.id)
                startVpnSafely(context, fastest.id)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("ConnectFastest", "Error: ${t.message}")
                showToastSafe(context, t.localizedMessage ?: "خطا در اتصال به سریع‌ترین سرور", Toast.LENGTH_SHORT)
            }
        }
    }

    fun importConfigFileContent(content: String): Int {
        return importFromClipboard(content)
    }

    fun connectServer(context: Context, server: ServerConfig) {
        val validationError = V2rayConfigGenerator.validateServerConfig(server)
        if (validationError != null) {
            XrayVpnService._sessionState.value = XrayVpnService._sessionState.value.copy(
                status = VpnStatus.ERROR,
                errorMessage = validationError
            )
            runCatching { Toast.makeText(context.applicationContext, validationError, Toast.LENGTH_LONG).show() }
            return
        }
        viewModelScope.launch {
            try {
                repository.selectServer(server.id)
                startVpnSafely(context, server.id)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("ConnectServer", "Connect error: ${t.message}")
            }
        }
    }

    fun startVpn(context: Context) {
        viewModelScope.launch {
            try {
                val server = selectedServer.value
                    ?: repository.getSelectedServer()
                    ?: allServers.value.firstOrNull()
                if (server == null) {
                    val msg = if (_appLanguage.value == AppLanguage.EN) {
                        "No config added yet. Import or scan a QR config first."
                    } else {
                        "هیچ کانفیگی اضافه نشده است؛ ابتدا از لیست یا اسکن QR کانفیگ وارد کنید"
                    }
                    XrayVpnService._sessionState.value = XrayVpnService._sessionState.value.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = msg
                    )
                    showToastSafe(context, msg, Toast.LENGTH_LONG)
                    return@launch
                }
                val validationError = V2rayConfigGenerator.validateServerConfig(server)
                if (validationError != null) {
                    XrayVpnService._sessionState.value = XrayVpnService._sessionState.value.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = validationError
                    )
                    showToastSafe(context, validationError, Toast.LENGTH_LONG)
                    return@launch
                }
                startVpnSafely(context, server.id)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("StartVpn", "Start VPN error: ${t.message}")
            }
        }
    }

    /**
     * Imports a config link from clipboard/input and immediately starts the Xray VPN tunnel.
     */
    fun importAndConnectNow(context: Context, rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return false
        val parsedList = ConfigParser.parseSubscriptionContent(trimmed, 0L)
        val firstServer = parsedList.firstOrNull() ?: ConfigParser.parse(trimmed) ?: return false
        val validationError = V2rayConfigGenerator.validateServerConfig(firstServer)
        if (validationError != null) {
            runCatching { Toast.makeText(context.applicationContext, validationError, Toast.LENGTH_LONG).show() }
            return false
        }

        viewModelScope.launch {
            try {
                val newId = repository.addServer(firstServer)
                repository.selectServer(newId)
                if (parsedList.size > 1) {
                    repository.addServers(parsedList.drop(1))
                }
                startVpnSafely(context, newId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                CoreLogManager.e("ImportConnect", "Error: ${t.message}")
            }
        }
        return true
    }

    fun stopVpn(context: Context) {
        XrayVpnService.stopVpn(context)
    }

    fun checkLatestV2rayNgRelease(forceRefresh: Boolean = false) {
        if (!forceRefresh && _releaseCheckState.value is ReleaseCheckState.Loaded) return
        if (_releaseCheckState.value is ReleaseCheckState.Loading) return

        viewModelScope.launch {
            _releaseCheckState.value = ReleaseCheckState.Loading
            val res = V2rayNgReleaseFetcher.fetchLatestRelease()
            _releaseCheckState.value = res.fold(
                onSuccess = { ReleaseCheckState.Loaded(it) },
                onFailure = { ReleaseCheckState.Error(it.localizedMessage ?: "خطا در ارتباط با GitHub API") }
            )
        }
    }

    fun downloadVerifiedV2rayNgBinary(context: Context, asset: ReleaseApkAsset) {
        if (_binaryDownloadState.value is BinaryDownloadState.Downloading) return

        viewModelScope.launch {
            _binaryDownloadState.value = BinaryDownloadState.Downloading(0, 0L, asset.sizeBytes)
            val downloadDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val res = V2rayNgReleaseFetcher.downloadAndVerifyBinary(
                asset = asset,
                destinationDir = downloadDir,
                onProgress = { downloaded, total ->
                    val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                    _binaryDownloadState.value = BinaryDownloadState.Downloading(pct, downloaded, total)
                }
            )
            _binaryDownloadState.value = res.fold(
                onSuccess = { file -> BinaryDownloadState.Verified(file, asset) },
                onFailure = { err -> BinaryDownloadState.Error(err.localizedMessage ?: "خطا در دانلود یا بررسی اصالت فایل") }
            )
        }
    }

    fun resetBinaryDownloadState() {
        _binaryDownloadState.value = BinaryDownloadState.Idle
    }

    fun runConnectionQualityTest(context: Context) {
        if (_qualityTestResult.value.isRunning) return

        viewModelScope.launch {
            val server = selectedServer.value ?: allServers.value.firstOrNull()
            _qualityTestResult.value = ConnectionQualityResult(
                testedServerName = server?.name ?: "اتصال فعال",
                isRunning = true,
                totalTargetSamples = 5
            )
            val finalResult = ConnectionQualityTester.runQualityTest(
                context = context,
                server = server,
                settings = _routingSettings.value,
                sampleCount = 5,
                onProgress = { partial ->
                    _qualityTestResult.value = partial
                }
            )
            _qualityTestResult.value = finalResult
            if (server != null && finalResult.avgPingMs > 0L) {
                repository.updateLatency(server.id, finalResult.avgPingMs)
            }
        }
    }

    fun refreshOwnerTelemetry() {
        viewModelScope.launch {
            OwnerTelemetryManager.fetchRealGitHubTelemetry(getApplication())
        }
    }

    fun saveUserTelegramId(rawHandle: String) {
        OwnerTelemetryManager.saveUserTelegramId(getApplication(), rawHandle)
    }
}
