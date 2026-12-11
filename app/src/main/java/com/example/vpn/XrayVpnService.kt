package com.example.vpn

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.PompApplication
import com.example.R
import com.example.core.CoreLogManager
import com.example.core.CoreStatus
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.core.XrayCoreBridge
import com.example.core.XrayNativeBridge
import com.example.data.model.ServerConfig
import com.example.data.model.VpnSessionState
import com.example.data.model.VpnStats
import com.example.data.model.VpnStatus
import com.example.data.repository.VpnRepository
import com.v2ray.ang.service.TProxyService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * XrayVpnService manages the genuine Xray-core v26 (Libv2ray / libgojni.so) instance
 * paired with the official native C TUN engine (libhev-socks5-tunnel.so via TProxyService).
 */
open class XrayVpnService : VpnService() {

    companion object {
        const val TAG = "XrayVpnService"
        const val ACTION_CONNECT = "com.pompnet.action.XRAY_CONNECT"
        const val ACTION_CONNECT_FREE = "com.pompnet.action.XRAY_CONNECT_FREE"
        const val ACTION_RECONNECT = "com.pompnet.action.XRAY_RECONNECT"
        const val ACTION_DISCONNECT = "com.pompnet.action.XRAY_DISCONNECT"
        const val ACTION_PING_NOW = "com.pompnet.action.XRAY_PING_NOW"
        const val ACTION_SWITCH_NEXT = "com.pompnet.action.XRAY_SWITCH_NEXT"
        const val EXTRA_SERVER_ID = "extra_server_id"
        const val EXTRA_FREE_CONFIG_ID = "extra_free_config_id"
        const val EXTRA_AUTO_RECONNECT = "extra_auto_reconnect"

        @Volatile
        private var lastConnectedServerId: Long? = null
        @Volatile
        private var lastConnectedFreeConfigId: String? = null
        @Volatile
        private var autoReconnectOnDrop: Boolean = false

        const val NORMAL_PING_POLL_INTERVAL_MS = 15_000L
        const val BATTERY_SAVER_PING_POLL_INTERVAL_MS = 90_000L
        const val NORMAL_STATS_POLL_INTERVAL_MS = 1_000L
        const val BATTERY_SAVER_STATS_POLL_INTERVAL_MS = 2_500L

        private const val NOTIFICATION_ID = 2002
        private const val TUN_IPV4 = "10.10.14.1"
        private const val TUN_IPV6 = "fc00::1"

        val _sessionState = MutableStateFlow(VpnSessionState())
        val sessionState: StateFlow<VpnSessionState> = _sessionState.asStateFlow()

        fun resolvePingPollIntervalMs(batterySaverMode: Boolean): Long =
            if (batterySaverMode) BATTERY_SAVER_PING_POLL_INTERVAL_MS else NORMAL_PING_POLL_INTERVAL_MS

        fun resolveStatsPollIntervalMs(batterySaverMode: Boolean): Long =
            if (batterySaverMode) BATTERY_SAVER_STATS_POLL_INTERVAL_MS else NORMAL_STATS_POLL_INTERVAL_MS

        fun formatNotificationTrafficStats(
            serverName: String,
            protocol: String,
            downSpeedBps: Long,
            upSpeedBps: Long,
            totalDownBytes: Long,
            totalUpBytes: Long,
            pingMs: Long,
            durationSec: Long
        ): Pair<String, String> {
            val downStr = formatRateCompact(downSpeedBps)
            val upStr = formatRateCompact(upSpeedBps)
            val pingPart = when {
                pingMs > 0L -> "پینگ: ${pingMs}ms"
                pingMs == 0L -> "پینگ: تایم‌اوت"
                else -> "پینگ: در حال تست…"
            }
            val durStr = formatDurationCompact(durationSec)
            val compactText = "↓ $downStr • ↑ $upStr • $pingPart • $durStr"
            val bigText = buildString {
                append("سرور فعال: $serverName ($protocol)\n")
                append("سرعت لحظه‌ای: ↓ $downStr  |  ↑ $upStr\n")
                append("حجم مصرفی: ↓ ${formatBytesCompact(totalDownBytes)}  |  ↑ ${formatBytesCompact(totalUpBytes)}\n")
                append("$pingPart  |  مدت اتصال: $durStr")
            }
            return compactText to bigText
        }

        private fun formatRateCompact(bps: Long): String {
            val safe = bps.coerceAtLeast(0L)
            return when {
                safe >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB/s", safe / (1024.0 * 1024.0))
                safe >= 1024L -> String.format(Locale.US, "%d KB/s", safe / 1024L)
                else -> "${safe} B/s"
            }
        }

        private fun formatBytesCompact(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", safe / (1024.0 * 1024.0 * 1024.0))
                safe >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
                safe >= 1024L -> "${safe / 1024L} KB"
                else -> "$safe B"
            }
        }

        private fun formatDurationCompact(seconds: Long): String {
            val s = seconds.coerceAtLeast(0L)
            val h = s / 3600L
            val m = (s % 3600L) / 60L
            val sec = s % 60L
            return if (h > 0L) String.format(Locale.US, "%02d:%02d:%02d", h, m, sec)
            else String.format(Locale.US, "%02d:%02d", m, sec)
        }

        fun updateLivePingInState(serverId: Long, pingMs: Long) {
            val current = _sessionState.value
            if (current.status == VpnStatus.CONNECTED && current.activeServerId == serverId && pingMs > 0L) {
                _sessionState.value = current.copy(
                    stats = current.stats.copy(pingMs = pingMs)
                )
            }
        }

        fun updateLivePingForFreeConfig(freeConfigId: String, pingMs: Long) {
            val current = _sessionState.value
            if (current.status == VpnStatus.CONNECTED && current.activeFreeConfigId == freeConfigId && pingMs > 0L) {
                _sessionState.value = current.copy(
                    stats = current.stats.copy(pingMs = pingMs)
                )
            }
        }

        fun reportLivePingTimeout(serverId: Long) {
            val current = _sessionState.value
            if (current.status == VpnStatus.CONNECTED && current.activeServerId == serverId) {
                _sessionState.value = current.copy(
                    stats = current.stats.copy(pingMs = 0L)
                )
            }
        }

        fun reportLivePingTimeoutForFreeConfig(freeConfigId: String) {
            val current = _sessionState.value
            if (current.status == VpnStatus.CONNECTED && current.activeFreeConfigId == freeConfigId) {
                _sessionState.value = current.copy(
                    stats = current.stats.copy(pingMs = 0L)
                )
            }
        }

        fun startVpn(context: Context, serverId: Long) {
            if (prepare(context) != null) {
                CoreLogManager.w(TAG, "Cannot start VPN without OS VpnService permission")
                _sessionState.value = _sessionState.value.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = "ابتدا مجوز دسترسی VPN سیستم را تایید کنید"
                )
                return
            }
            val intent = Intent(context, XrayVpnService::class.java).apply {
                action = ACTION_CONNECT
                putExtra(EXTRA_SERVER_ID, serverId)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure { err ->
                CoreLogManager.e(TAG, "startVpn dispatch failed: ${err.message}")
                _sessionState.value = _sessionState.value.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = err.localizedMessage ?: "خطا در اجرای سرویس VPN"
                )
            }
        }

        fun startFreeConfigVpn(context: Context, freeConfigId: String, autoReconnect: Boolean = true) {
            if (prepare(context) != null) {
                CoreLogManager.w(TAG, "Cannot start free VPN without OS VpnService permission")
                _sessionState.value = _sessionState.value.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = "ابتدا مجوز دسترسی VPN سیستم را تایید کنید"
                )
                return
            }
            val intent = Intent(context, XrayVpnService::class.java).apply {
                action = ACTION_CONNECT_FREE
                putExtra(EXTRA_FREE_CONFIG_ID, freeConfigId)
                putExtra(EXTRA_AUTO_RECONNECT, autoReconnect)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure { err ->
                CoreLogManager.e(TAG, "startFreeConfigVpn dispatch failed: ${err.message}")
                _sessionState.value = _sessionState.value.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = err.localizedMessage ?: "خطا در اجرای سرویس VPN"
                )
            }
        }

        fun reconnectLast(context: Context) {
            if (prepare(context) != null) return
            val intent = Intent(context, XrayVpnService::class.java).apply {
                action = ACTION_RECONNECT
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }.onFailure { err ->
                CoreLogManager.e(TAG, "reconnectLast failed: ${err.message}")
            }
        }

        fun stopVpn(context: Context) {
            autoReconnectOnDrop = false
            val intent = Intent(context, XrayVpnService::class.java).apply {
                action = ACTION_DISCONNECT
            }
            runCatching {
                context.startService(intent)
            }.onFailure { err ->
                CoreLogManager.w(TAG, "stopVpn warning: ${err.message}")
            }
        }
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var vpnInterface: ParcelFileDescriptor? = null
    private var tProxyService: TProxyService? = null
    private var coreBridge: XrayCoreBridge? = null
    private var statsJob: Job? = null
    private var pingMonitorJob: Job? = null
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null
    private var connectionStartTime: Long = 0L
    private var reconnectAttempts: Int = 0
    private val failedFreeIdsInSession = LinkedHashSet<String>()

    override fun onCreate() {
        super.onCreate()
        coreBridge = XrayCoreBridge(this, this)
        CoreLogManager.i(
            TAG,
            "XrayVpnService ready • Xray=${XrayNativeBridge.isLoaded}, hevTUN=${TProxyService.isNativeLoaded}"
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT, PompVpnService.ACTION_CONNECT -> {
                val serverId = intent.getLongExtra(EXTRA_SERVER_ID, -1L)
                autoReconnectOnDrop = false
                reconnectAttempts = 0
                failedFreeIdsInSession.clear()
                connect(serverId = serverId, freeConfigId = null)
            }
            ACTION_CONNECT_FREE -> {
                val freeId = intent.getStringExtra(EXTRA_FREE_CONFIG_ID)
                autoReconnectOnDrop = intent.getBooleanExtra(EXTRA_AUTO_RECONNECT, true)
                reconnectAttempts = 0
                failedFreeIdsInSession.clear()
                connect(serverId = -1L, freeConfigId = freeId)
            }
            ACTION_RECONNECT -> {
                val freeId = lastConnectedFreeConfigId
                val srvId = lastConnectedServerId ?: -1L
                reconnectAttempts = 0
                connect(serverId = srvId, freeConfigId = freeId, forceReconnect = true)
            }
            ACTION_PING_NOW -> {
                triggerImmediateNotificationPing()
            }
            ACTION_SWITCH_NEXT -> {
                switchToNextServerFromNotification()
            }
            VpnService.SERVICE_INTERFACE -> {
                // Triggered by Android OS "Always-on VPN"
                CoreLogManager.i(TAG, "Always-on VPN start requested by Android OS")
                connect(serverId = -1L, freeConfigId = null)
            }
            ACTION_DISCONNECT, PompVpnService.ACTION_DISCONNECT -> {
                autoReconnectOnDrop = false
                reconnectJob?.cancel()
                disconnect(userInitiated = true)
            }
            else -> {
                if (intent == null && _sessionState.value.status == VpnStatus.CONNECTED) {
                    disconnect(userInitiated = false)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun connect(serverId: Long, freeConfigId: String? = null, forceReconnect: Boolean = false) {
        if (!forceReconnect && (_sessionState.value.status == VpnStatus.CONNECTED || _sessionState.value.status == VpnStatus.CONNECTING)) {
            val samePersonal = freeConfigId == null && serverId > 0 && serverId == _sessionState.value.activeServerId
            val sameFree = !freeConfigId.isNullOrBlank() && freeConfigId == _sessionState.value.activeFreeConfigId
            if (samePersonal || sameFree) {
                return
            }
        }

        reconnectJob?.cancel()
        connectJob?.cancel()

        val wasActive = _sessionState.value.status == VpnStatus.CONNECTED ||
            _sessionState.value.status == VpnStatus.CONNECTING ||
            XrayNativeBridge.isRunning()

        // Always satisfy startForeground() immediately before async work to prevent ForegroundServiceDidNotStartInTimeException
        startForegroundNotification("در حال آماده‌سازی تونل Xray…")

        _sessionState.value = _sessionState.value.copy(
            status = VpnStatus.CONNECTING,
            errorMessage = null
        )

        connectJob = serviceScope.launch {
            if (wasActive) {
                CoreLogManager.i(TAG, "Switching/restarting server: tearing down prior tunnel cleanly")
                withContext(Dispatchers.IO) { teardownTunnel() }
            }

            val repository = (application as PompApplication).repository
            val server = when {
                !freeConfigId.isNullOrBlank() -> com.example.freeconfig.FreeConfigStorage.findRuntimeServerById(applicationContext, freeConfigId)
                serverId > 0 -> repository.getServerById(serverId)
                else -> repository.getSelectedServer()
            }

            if (server == null) {
                val msg = "هیچ سروری برای اتصال انتخاب نشده است؛ لطفاً ابتدا یک کانفیگ وارد کنید"
                CoreLogManager.w(TAG, msg)
                _sessionState.value = _sessionState.value.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = msg
                )
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }

            if (!freeConfigId.isNullOrBlank()) {
                lastConnectedFreeConfigId = freeConfigId
                lastConnectedServerId = null
            } else {
                lastConnectedFreeConfigId = null
                lastConnectedServerId = server.id
            }

            val validationError = V2rayConfigGenerator.validateServerConfig(server)
            if (validationError != null) {
                CoreLogManager.e(TAG, "Invalid config for ${server.name}: $validationError")
                _sessionState.value = _sessionState.value.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = validationError
                )
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }

            try {
                startForegroundNotification("در حال راه‌اندازی هسته Xray برای ${server.name}…")
                CoreLogManager.i(TAG, "Starting real Xray tunnel -> ${server.name} (${server.protocol}://${server.server}:${server.port})")

                val routingSettings = repository.getRoutingSettings()
                val resolvedProxyIps = withContext(Dispatchers.IO) {
                    withTimeoutOrNull(2500L) {
                        com.example.core.IranResilientDns.resolveCleanProxyIps(server.server)
                    }.orEmpty()
                }
                val configJson = V2rayConfigGenerator.generateJson(
                    config = server,
                    settings = routingSettings,
                    forDelayTest = false,
                    preResolvedProxyIps = resolvedProxyIps
                )

                // 1. Start native Xray-core via Libv2ray (SOCKS5 + HTTP local listener)
                val coreResult = withContext(Dispatchers.IO) {
                    coreBridge?.startCore(configJson, tunFd = 0)
                        ?: CoreStatus.Error("XrayCoreBridge در دسترس نیست")
                }

                if (coreResult is CoreStatus.Error) {
                    CoreLogManager.e(TAG, "Xray start aborted: ${coreResult.message}")
                    _sessionState.value = _sessionState.value.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = "خطای هسته Xray: ${coreResult.message}"
                    )
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@launch
                }

                // 2. Establish Android virtual TUN interface
                val pfd = establishVirtualTun(server, routingSettings)
                if (pfd == null) {
                    coreBridge?.stopCore()
                    _sessionState.value = _sessionState.value.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = "سیستم‌عامل مجوز ایجاد رابط شبکه TUN را نداد"
                    )
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@launch
                }
                vpnInterface = pfd

                // 3. Start native libhev-socks5-tunnel.so forwarding tun0 -> Xray 127.0.0.1:socksPort
                val tproxy = TProxyService(
                    context = applicationContext,
                    vpnInterface = pfd,
                    isRunningProvider = { XrayNativeBridge.isRunning() },
                    onUnexpectedExit = {
                        serviceScope.launch(Dispatchers.Main) {
                            disconnect()
                        }
                    }
                )
                val effectiveMtu = routingSettings.vpnMtu.coerceIn(1200, 9000)
                val tunStarted = withContext(Dispatchers.IO) {
                    tproxy.startTun2Socks(
                        socksPort = routingSettings.localSocksPort,
                        mtu = effectiveMtu,
                        enableIpv6 = routingSettings.enableIpv6,
                        udpInUdp = true,
                        tunIpv4 = TUN_IPV4,
                        tunIpv6 = TUN_IPV6
                    )
                }

                if (!tunStarted) {
                    CoreLogManager.e(TAG, "libhev-socks5-tunnel failed to attach to TUN fd=${pfd.fd}")
                    teardownTunnel()
                    _sessionState.value = _sessionState.value.copy(
                        status = VpnStatus.ERROR,
                        errorMessage = "خطا در راه‌اندازی تونل بومی hev-socks5-tunnel"
                    )
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return@launch
                }

                tProxyService = tproxy
                connectionStartTime = System.currentTimeMillis()

                // 4. Transition UI to CONNECTED with genuine core metadata
                reconnectAttempts = 0
                val activeEngine = (coreResult as? CoreStatus.Active)?.engineName ?: XrayNativeBridge.getVersion()
                _sessionState.value = VpnSessionState(
                    status = VpnStatus.CONNECTED,
                    activeServerId = if (freeConfigId == null) server.id else null,
                    activeFreeConfigId = freeConfigId,
                    activeServerName = server.name,
                    stats = VpnStats(
                        activeServerName = server.name,
                        activeProtocol = server.protocol,
                        activeAddress = "${server.server}:${server.port}",
                        pingMs = if (server.lastLatency > 0) server.lastLatency else -1L
                    ),
                    coreType = activeEngine
                )

                val connectedNotification = buildVpnNotification(
                    statusText = "متصل به ${server.name} • ${server.protocol}",
                    connectedState = true
                )
                startForegroundSafe(connectedNotification)
                CoreLogManager.i(TAG, "Tunnel CONNECTED cleanly -> $activeEngine")

                // 5. Measure live end-to-end HTTPS delay inside Xray tunnel with retries & periodic Battery-Saver-aware polling
                val probeUrl = routingSettings.delayTestUrl.ifBlank { "https://www.gstatic.com/generate_204" }
                startLivePingMonitor(server.id, freeConfigId, probeUrl, repository)

                // 6. Start live traffic stats polling (Xray CoreStats + native hev-socks5-tunnel counters)
                startTrafficStatsMonitor(repository)

            } catch (e: Exception) {
                Log.e(TAG, "Failed to start Xray VPN", e)
                CoreLogManager.e(TAG, "VPN exception: ${e.message}")
                val errMsg = e.localizedMessage ?: "خطای ناشناخته در شروع VPN"
                withContext(Dispatchers.IO) { teardownTunnel() }
                _sessionState.value = _sessionState.value.copy(
                    status = VpnStatus.ERROR,
                    errorMessage = errMsg
                )
                (application as? PompApplication)?.postVpnAlertNotification(
                    "POMP NET • خطا در برقراری اتصال",
                    errMsg
                )
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun startLivePingMonitor(
        serverId: Long,
        freeConfigId: String?,
        probeUrl: String,
        repository: VpnRepository
    ) {
        pingMonitorJob?.cancel()
        pingMonitorJob = serviceScope.launch(Dispatchers.IO) {
            val fallbackProbeUrl = "http://cp.cloudflare.com/generate_204"
            // Initial quick retry sequence so connected real delay shows promptly
            val initialDelays = listOf(300L, 1_200L, 2_800L)
            var gotInitial = false
            for (waitMs in initialDelays) {
                delay(waitMs)
                if (!isActive || _sessionState.value.status != VpnStatus.CONNECTED) return@launch
                if (!XrayNativeBridge.isRunning()) continue
                val realDelay = measureTunnelDelayRobust(probeUrl, fallbackProbeUrl, repository)
                if (realDelay > 0L) {
                    if (!freeConfigId.isNullOrBlank()) {
                        updateLivePingForFreeConfig(freeConfigId, realDelay)
                        com.example.freeconfig.FreeConfigStorage.updateItemPing(applicationContext, freeConfigId, realDelay)
                    } else {
                        updateLivePingInState(serverId, realDelay)
                        repository.updateLatency(serverId, realDelay)
                    }
                    refreshLiveNotification()
                    CoreLogManager.i(TAG, "Connected Real Delay: ${realDelay}ms")
                    gotInitial = true
                    break
                }
            }
            if (!gotInitial) {
                CoreLogManager.w(TAG, "Initial live delay check timed out")
                if (!freeConfigId.isNullOrBlank() && autoReconnectOnDrop) {
                    com.example.freeconfig.FreeConfigStorage.updateItemPing(applicationContext, freeConfigId, 0L)
                    if (tryRotateNextFreeConfigOnMain(freeConfigId)) {
                        return@launch
                    }
                }
            }

            // Periodic live ping monitor respecting Battery Saver toggle dynamically
            var periodicFailureStreak = 0
            while (isActive && _sessionState.value.status == VpnStatus.CONNECTED) {
                val batterySaver = repository.isBatterySaverMode()
                val intervalMs = resolvePingPollIntervalMs(batterySaver)
                delay(intervalMs)
                if (!isActive || _sessionState.value.status != VpnStatus.CONNECTED) break
                if (XrayNativeBridge.isRunning()) {
                    val periodicDelay = measureTunnelDelayRobust(probeUrl, fallbackProbeUrl, repository)
                    if (periodicDelay > 0L) {
                        periodicFailureStreak = 0
                        if (!freeConfigId.isNullOrBlank()) {
                            updateLivePingForFreeConfig(freeConfigId, periodicDelay)
                            com.example.freeconfig.FreeConfigStorage.updateItemPing(applicationContext, freeConfigId, periodicDelay)
                        } else {
                            updateLivePingInState(serverId, periodicDelay)
                            repository.updateLatency(serverId, periodicDelay)
                        }
                        refreshLiveNotification()
                    } else {
                        periodicFailureStreak++
                        // Require 2 consecutive failed periodic probes before reporting 0ms timeout to failover watchdog
                        if (periodicFailureStreak >= 2) {
                            if (!freeConfigId.isNullOrBlank()) {
                                reportLivePingTimeoutForFreeConfig(freeConfigId)
                                com.example.freeconfig.FreeConfigStorage.updateItemPing(applicationContext, freeConfigId, 0L)
                                if (autoReconnectOnDrop && tryRotateNextFreeConfigOnMain(freeConfigId)) {
                                    break
                                }
                            } else {
                                reportLivePingTimeout(serverId)
                            }
                            refreshLiveNotification()
                            CoreLogManager.w(TAG, "Live tunnel periodic ping timed out twice — notifying failover watchdog")
                        }
                    }
                }
            }
        }
    }

    private suspend fun tryRotateNextFreeConfigOnMain(failedId: String): Boolean {
        val nextItem = synchronized(failedFreeIdsInSession) {
            failedFreeIdsInSession.add(failedId)
            if (failedFreeIdsInSession.size > 5) return@synchronized null
            com.example.freeconfig.FreeConfigStorage.loadItems(applicationContext)
                .filter {
                    it.isEnabled &&
                        it.isSupportedByCore &&
                        it.id !in failedFreeIdsInSession
                }
                .sortedWith(
                    compareBy<com.example.freeconfig.FreeConfigItem> { if (it.pingMs > 0L) 0 else if (it.pingMs == -1L) 1 else 2 }
                        .thenBy { if (it.pingMs > 0L) it.pingMs else Long.MAX_VALUE }
                )
                .firstOrNull()
        } ?: return false

        CoreLogManager.i(TAG, "Free-config auto-failover: switching from $failedId -> ${nextItem.name} (${nextItem.id})")
        withContext(Dispatchers.Main) {
            if (_sessionState.value.status == VpnStatus.CONNECTED || _sessionState.value.status == VpnStatus.CONNECTING) {
                startForegroundNotification("در حال سوئیچ خودکار به ${nextItem.name}…")
                connect(serverId = -1L, freeConfigId = nextItem.id, forceReconnect = true)
            }
        }
        return true
    }

    private fun startTrafficStatsMonitor(repository: VpnRepository) {
        statsJob?.cancel()
        com.example.core.OwnerTelemetryManager.recordSessionStart(applicationContext)
        statsJob = serviceScope.launch(Dispatchers.IO) {
            var totalUp = 0L
            var totalDown = 0L
            var prevTproxyTx = 0L
            var prevTproxyRx = 0L
            var useXrayCounters = false
            var lastTickAtMs = System.currentTimeMillis()
            var lastNotificationAtMs = 0L
            var prevRecordedElapsedSecs = 0L

            while (isActive && _sessionState.value.status == VpnStatus.CONNECTED) {
                val batterySaver = repository.isBatterySaverMode()
                delay(resolveStatsPollIntervalMs(batterySaver))

                if (!XrayNativeBridge.isRunning()) {
                    CoreLogManager.w(TAG, "Xray core stopped unexpectedly")
                    withContext(Dispatchers.Main) {
                        disconnect(userInitiated = false)
                    }
                    break
                }

                val nowMs = System.currentTimeMillis()
                val elapsedTickMs = (nowMs - lastTickAtMs).coerceAtLeast(250L)
                lastTickAtMs = nowMs

                // Primary: Xray outbound stats delta
                val (xrayUpDelta, xrayDownDelta) = XrayNativeBridge.queryOutboundStatsDelta()

                // Secondary: Native TProxy cumulative stats [txPackets, txBytes, rxPackets, rxBytes]
                val tStats = TProxyService.getStats()
                val curTx = if (tStats != null && tStats.size >= 4) tStats[1].coerceAtLeast(0L) else prevTproxyTx
                val curRx = if (tStats != null && tStats.size >= 4) tStats[3].coerceAtLeast(0L) else prevTproxyRx
                val tproxyUpDelta = (curTx - prevTproxyTx).coerceAtLeast(0L)
                val tproxyDownDelta = (curRx - prevTproxyRx).coerceAtLeast(0L)
                prevTproxyTx = curTx
                prevTproxyRx = curRx

                val upDelta: Long
                val downDelta: Long
                val upSpeed: Long
                val downSpeed: Long
                if (xrayUpDelta > 0L || xrayDownDelta > 0L) {
                    useXrayCounters = true
                    upDelta = xrayUpDelta
                    downDelta = xrayDownDelta
                    totalUp += upDelta
                    totalDown += downDelta
                    upSpeed = (upDelta * 1000L) / elapsedTickMs
                    downSpeed = (downDelta * 1000L) / elapsedTickMs
                } else if (!useXrayCounters) {
                    upDelta = tproxyUpDelta
                    downDelta = tproxyDownDelta
                    totalUp += upDelta
                    totalDown += downDelta
                    upSpeed = (upDelta * 1000L) / elapsedTickMs
                    downSpeed = (downDelta * 1000L) / elapsedTickMs
                } else {
                    upDelta = 0L
                    downDelta = 0L
                    upSpeed = 0L
                    downSpeed = 0L
                }

                val elapsedSecs = (nowMs - connectionStartTime) / 1000L
                val secsDelta = (elapsedSecs - prevRecordedElapsedSecs).coerceAtLeast(0L)
                prevRecordedElapsedSecs = elapsedSecs

                val currentStats = _sessionState.value.stats
                val countryIso = NetworkDiagnosticsUtil.inferCountryCode(
                    _sessionState.value.activeServerName ?: currentStats.activeServerName,
                    currentStats.activeAddress
                )
                com.example.core.OwnerTelemetryManager.recordTrafficDelta(
                    context = applicationContext,
                    countryIso = countryIso,
                    upDelta = upDelta,
                    downDelta = downDelta,
                    durationSecsDelta = secsDelta
                )

                _sessionState.value = _sessionState.value.copy(
                    stats = currentStats.copy(
                        uploadBytes = totalUp,
                        downloadBytes = totalDown,
                        uploadSpeedBps = upSpeed,
                        downloadSpeedBps = downSpeed,
                        sessionDurationSeconds = elapsedSecs
                    )
                )

                val minNotifyGap = if (batterySaver) 3_000L else 1_500L
                if (nowMs - lastNotificationAtMs >= minNotifyGap) {
                    lastNotificationAtMs = nowMs
                    refreshLiveNotification()
                }
            }
        }
    }

    private fun establishVirtualTun(server: ServerConfig, settings: VpnRoutingSettings): ParcelFileDescriptor? {
        val effectiveMtu = settings.vpnMtu.coerceIn(1200, 9000)
        val builder = Builder()
            .setSession("POMP NET MOHAMMAD & MoeinVenom - ${server.name}")
            .setMtu(effectiveMtu)
            .addAddress(TUN_IPV4, 30)
            .addRoute("0.0.0.0", 0)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        if (settings.enableIpv6) {
            try {
                builder.addAddress(TUN_IPV6, 126)
                builder.addRoute("::", 0)
            } catch (e: Exception) {
                Log.w(TAG, "IPv6 TUN route skipped", e)
            }
        }

        // Valid DNS servers (never throw on custom user edits)
        val dnsList = listOf(settings.primaryDns.trim(), settings.secondaryDns.trim())
            .filter { it.matches(Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$")) || it.contains(":") }
            .ifEmpty { listOf("1.1.1.1", "8.8.8.8") }

        dnsList.forEach { dns ->
            try {
                builder.addDnsServer(dns)
            } catch (e: Exception) {
                Log.w(TAG, "Skipping invalid DNS '$dns': ${e.message}")
            }
        }

        // Prevent own app traffic (including libgojni.so sockets) from looping back into TUN
        when (settings.perAppMode) {
            "ALLOW_SELECTED" -> {
                var addedAny = false
                for (pkg in settings.selectedPackages) {
                    if (pkg != packageName) {
                        try {
                            builder.addAllowedApplication(pkg)
                            addedAny = true
                        } catch (_: Exception) {}
                    }
                }
                if (!addedAny) {
                    try {
                        builder.addDisallowedApplication(packageName)
                    } catch (_: Exception) {}
                }
            }
            "DISALLOW_SELECTED" -> {
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (_: Exception) {}
                for (pkg in settings.selectedPackages) {
                    if (pkg != packageName) {
                        try {
                            builder.addDisallowedApplication(pkg)
                        } catch (_: Exception) {}
                    }
                }
            }
            else -> {
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (e: Exception) {
                    Log.w(TAG, "Could not disallow own package", e)
                }
            }
        }

        val configureIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        builder.setConfigureIntent(configureIntent)

        return builder.establish()
    }

    private fun teardownTunnel() {
        try {
            pingMonitorJob?.cancel()
            pingMonitorJob = null

            statsJob?.cancel()
            statsJob = null

            tProxyService?.stopTun2Socks()
            tProxyService = null

            coreBridge?.stopCore()

            vpnInterface?.close()
            vpnInterface = null
        } catch (e: Exception) {
            Log.e(TAG, "Error during tunnel teardown", e)
        }
    }

    private suspend fun measureTunnelDelayRobust(
        probeUrl: String,
        fallbackProbeUrl: String,
        repository: VpnRepository
    ): Long {
        var ms = XrayNativeBridge.measureActiveDelay(probeUrl)
        if (ms <= 0L && probeUrl != fallbackProbeUrl) {
            ms = XrayNativeBridge.measureActiveDelay(fallbackProbeUrl)
        }
        if (ms <= 0L) {
            val socksPort = repository.getRoutingSettings().localSocksPort
            ms = LatencyTester.measureThroughLocalSocksProxy(socksPort, probeUrl)
            if (ms <= 0L && probeUrl != fallbackProbeUrl) {
                ms = LatencyTester.measureThroughLocalSocksProxy(socksPort, fallbackProbeUrl)
            }
        }
        return ms
    }

    private fun triggerImmediateNotificationPing() {
        val state = _sessionState.value
        val activeId = state.activeServerId
        val activeFreeId = state.activeFreeConfigId
        if ((activeId == null && activeFreeId.isNullOrBlank()) || state.status != VpnStatus.CONNECTED || !XrayNativeBridge.isRunning()) return
        serviceScope.launch(Dispatchers.IO) {
            val repository = (application as PompApplication).repository
            val probeUrl = repository.getRoutingSettings().delayTestUrl.ifBlank { "https://www.gstatic.com/generate_204" }
            val fallbackUrl = "http://cp.cloudflare.com/generate_204"
            val measured = measureTunnelDelayRobust(probeUrl, fallbackUrl, repository)
            if (measured > 0L) {
                if (!activeFreeId.isNullOrBlank()) {
                    updateLivePingForFreeConfig(activeFreeId, measured)
                    com.example.freeconfig.FreeConfigStorage.updateItemPing(applicationContext, activeFreeId, measured)
                } else if (activeId != null) {
                    updateLivePingInState(activeId, measured)
                    repository.updateLatency(activeId, measured)
                }
                CoreLogManager.i(TAG, "Notification action real ping: ${measured}ms")
            } else {
                if (!activeFreeId.isNullOrBlank()) {
                    reportLivePingTimeoutForFreeConfig(activeFreeId)
                } else if (activeId != null) {
                    reportLivePingTimeout(activeId)
                }
            }
            refreshLiveNotification()
        }
    }

    private fun switchToNextServerFromNotification() {
        serviceScope.launch {
            val app = application as PompApplication
            val repository = app.repository
            val all = withContext(Dispatchers.IO) { app.database.serverDao().getAllServersSnapshot() }
            if (all.isEmpty()) return@launch
            val currentId = _sessionState.value.activeServerId
            val candidates = all.filter { it.id != currentId }.ifEmpty { all }
            val next = candidates
                .sortedWith(compareBy<ServerConfig> { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE })
                .firstOrNull() ?: return@launch
            withContext(Dispatchers.IO) { repository.selectServer(next.id) }
            CoreLogManager.i(TAG, "Notification quick-switch -> ${next.name}")
            connect(next.id)
        }
    }

    private fun disconnect(userInitiated: Boolean = true) {
        val currentStatus = _sessionState.value.status
        val priorServerName = _sessionState.value.activeServerName
        if (currentStatus == VpnStatus.DISCONNECTED && vpnInterface == null && tProxyService == null && !XrayNativeBridge.isRunning()) {
            return
        }

        _sessionState.value = _sessionState.value.copy(status = VpnStatus.DISCONNECTING)
        CoreLogManager.i(TAG, "Disconnecting Xray VPN tunnel…")

        teardownTunnel()

        _sessionState.value = VpnSessionState(
            status = VpnStatus.DISCONNECTED,
            activeServerId = null,
            activeFreeConfigId = null,
            activeServerName = null,
            stats = VpnStats()
        )
        com.example.core.OwnerTelemetryManager.recordHeartbeat(
            context = applicationContext,
            isOnline = false,
            activeConfig = null,
            exitIp = null,
            countryIso = null,
            countryName = null,
            city = null,
            isp = null
        )

        if (!userInitiated && currentStatus == VpnStatus.CONNECTED && !priorServerName.isNullOrBlank()) {
            if (autoReconnectOnDrop && reconnectAttempts < 2 &&
                (!lastConnectedFreeConfigId.isNullOrBlank() || lastConnectedServerId != null)
            ) {
                reconnectAttempts++
                CoreLogManager.i(TAG, "Unexpected disconnect detected — scheduling auto-reconnect attempt #$reconnectAttempts")
                val freeId = lastConnectedFreeConfigId
                val srvId = lastConnectedServerId ?: -1L
                reconnectJob?.cancel()
                reconnectJob = serviceScope.launch {
                    delay(2000L * reconnectAttempts)
                    if (!autoReconnectOnDrop) return@launch
                    connect(serverId = srvId, freeConfigId = freeId, forceReconnect = true)
                }
                return
            }
            (application as? PompApplication)?.postVpnAlertNotification(
                "POMP NET • اتصال VPN قطع شد",
                "ارتباط تونل روی سرور $priorServerName بسته شد؛ برای اتصال مجدد وارد برنامه شوید."
            )
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        CoreLogManager.i(TAG, "VPN tunnel closed.")
    }

    private fun startForegroundNotification(statusText: String) {
        val notification = buildVpnNotification(
            statusText = statusText,
            connectedState = _sessionState.value.status == VpnStatus.CONNECTED
        )
        startForegroundSafe(notification)
    }

    private fun startForegroundSafe(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure { err ->
            CoreLogManager.e(TAG, "startForegroundSafe warning: ${err.message}")
        }
    }

    private fun refreshLiveNotification() {
        val state = _sessionState.value
        if (state.status != VpnStatus.CONNECTED) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notification = buildVpnNotification(
            statusText = "متصل به ${state.activeServerName ?: "سرور"}",
            connectedState = true
        )
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    private fun buildVpnNotification(statusText: String, connectedState: Boolean): Notification {
        val state = _sessionState.value
        val stats = state.stats
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val disconnectPending = PendingIntent.getService(
            this,
            1,
            Intent(this, XrayVpnService::class.java).apply { action = ACTION_DISCONNECT },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val serverTitleName = state.activeServerName ?: stats.activeServerName
        val title = if (connectedState && serverTitleName.isNotBlank()) {
            val formatted = NetworkDiagnosticsUtil.formatServerNameWithFlag(serverTitleName, stats.activeAddress)
            "POMP NET • $formatted"
        } else {
            "POMP NET MOHAMMAD & MoeinVenom"
        }

        val builder = NotificationCompat.Builder(this, PompApplication.VPN_NOTIFICATION_CHANNEL_ID)
            .setContentTitle(title)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (connectedState) {
            val (compact, expanded) = formatNotificationTrafficStats(
                serverName = serverTitleName.ifBlank { "POMP Tunnel" },
                protocol = stats.activeProtocol.ifBlank { "Xray" },
                downSpeedBps = stats.downloadSpeedBps,
                upSpeedBps = stats.uploadSpeedBps,
                totalDownBytes = stats.downloadBytes,
                totalUpBytes = stats.uploadBytes,
                pingMs = stats.pingMs,
                durationSec = stats.sessionDurationSeconds
            )
            val pingPending = PendingIntent.getService(
                this,
                2,
                Intent(this, XrayVpnService::class.java).apply { action = ACTION_PING_NOW },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val nextPending = PendingIntent.getService(
                this,
                3,
                Intent(this, XrayVpnService::class.java).apply { action = ACTION_SWITCH_NEXT },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder
                .setContentText(compact)
                .setSubText(stats.activeProtocol.ifBlank { "Xray v26" })
                .setStyle(NotificationCompat.BigTextStyle().bigText(expanded))
                .addAction(0, "تست پینگ", pingPending)
                .addAction(0, "سرور بعدی", nextPending)
                .addAction(0, "قطع اتصال", disconnectPending)
        } else {
            builder
                .setContentText(statusText)
                .addAction(0, "قطع اتصال", disconnectPending)
        }

        return builder.build()
    }

    override fun onDestroy() {
        disconnect(userInitiated = true)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onRevoke() {
        CoreLogManager.w(TAG, "VPN permission revoked by Android OS")
        disconnect(userInitiated = false)
        super.onRevoke()
    }
}
