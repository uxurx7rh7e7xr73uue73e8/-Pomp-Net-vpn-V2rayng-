package com.example.vpn

import android.content.Context
import com.example.core.CoreLogManager
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.core.XrayNativeBridge
import com.example.data.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume

object LatencyTester {

    private const val TAG = "LatencyTester"
    private const val DEFAULT_DELAY_URL = "https://www.gstatic.com/generate_204"
    private const val SECONDARY_DELAY_URL = "http://cp.cloudflare.com/generate_204"
    private const val REAL_DELAY_TIMEOUT_MS = 4500L
    private const val SECONDARY_DELAY_TIMEOUT_MS = 3000L
    private const val FAST_TCP_PRECHECK_MS = 1600

    private val threadSeq = AtomicInteger(1)
    private val xrayProbeExecutor = Executors.newCachedThreadPool { r ->
        Thread(r, "xray-probe-${threadSeq.getAndIncrement()}").apply {
            isDaemon = true
        }
    }

    internal fun isTcpBasedProtocol(server: ServerConfig): Boolean {
        val proto = server.protocol.uppercase()
        val net = server.transport.lowercase()
        if (proto == "HYSTERIA2" || proto == "HYSTERIA" || proto == "WIREGUARD") return false
        if (net == "kcp" || net == "mkcp" || net == "quic" || net == "hysteria" || net == "udp") return false
        return true
    }

    private suspend fun runBlockingProbeTimed(timeoutMs: Long, block: () -> Long): Long {
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                val future = xrayProbeExecutor.submit {
                    val result = try {
                        block()
                    } catch (_: Throwable) {
                        -1L
                    }
                    if (cont.isActive) {
                        cont.resume(result)
                    }
                }
                cont.invokeOnCancellation {
                    future.cancel(false)
                }
            }
        } ?: -1L
    }

    /**
     * Conducts a GENUINE full-protocol Xray-core outbound delay test (v2rayNG "Real Delay")
     * through Libv2ray.measureOutboundDelay on a non-stalling thread pool.
     */
    suspend fun testServerRealDelay(
        context: Context,
        server: ServerConfig,
        settings: VpnRoutingSettings,
        testUrl: String = DEFAULT_DELAY_URL,
        retrySecondary: Boolean = true,
        skipTcpPrecheck: Boolean = false
    ): Long = withContext(Dispatchers.IO) {
        val validationError = V2rayConfigGenerator.validateServerConfig(server)
        if (validationError != null) {
            CoreLogManager.w(TAG, "کانفیگ نامعتبر [${server.name}]: $validationError")
            return@withContext -1L
        }

        val probeUrl = testUrl.trim().takeIf {
            it.startsWith("https://") || it.startsWith("http://")
        } ?: DEFAULT_DELAY_URL

        if (XrayNativeBridge.ensureInitialized(context)) {
            val resolvedProxyIps = withTimeoutOrNull(2000L) {
                com.example.core.IranResilientDns.resolveCleanProxyIps(server.server)
            }.orEmpty()
            val probeHost = resolvedProxyIps.firstOrNull { !it.contains(":") } ?: server.server

            if (!skipTcpPrecheck && isTcpBasedProtocol(server)) {
                val quickTcp = quickTcpConnectCheck(probeHost, server.port, FAST_TCP_PRECHECK_MS)
                if (quickTcp <= 0L) {
                    return@withContext -1L
                }
            }

            var loopBridge: LoopbackTcpRelay? = null
            try {
                if (V2rayConfigGenerator.needsPlainVlessLoopbackBridge(server)) {
                    loopBridge = startLoopbackRelay(probeHost, server.port)
                }
                val bridgePort = loopBridge?.localPort ?: 0
                val configJson = V2rayConfigGenerator.generateJson(
                    config = server,
                    settings = settings,
                    forDelayTest = true,
                    preResolvedProxyIps = resolvedProxyIps,
                    plainVlessBridgePort = bridgePort
                )
                var realDelay = runBlockingProbeTimed(REAL_DELAY_TIMEOUT_MS) {
                    XrayNativeBridge.measureOutboundDelay(context, configJson, probeUrl)
                }
                if (retrySecondary && realDelay <= 0L && probeUrl != SECONDARY_DELAY_URL) {
                    realDelay = runBlockingProbeTimed(SECONDARY_DELAY_TIMEOUT_MS) {
                        XrayNativeBridge.measureOutboundDelay(context, configJson, SECONDARY_DELAY_URL)
                    }
                }
                if (realDelay <= 0L && settings.enableFragment &&
                    server.tlsSettings.lowercase() in setOf("tls", "reality") &&
                    server.protocol.uppercase() in setOf("VLESS", "VMESS", "TROJAN")
                ) {
                    val unfragJson = V2rayConfigGenerator.generateJson(
                        config = server,
                        settings = settings.copy(enableFragment = false),
                        forDelayTest = true,
                        preResolvedProxyIps = resolvedProxyIps,
                        plainVlessBridgePort = bridgePort
                    )
                    realDelay = runBlockingProbeTimed(SECONDARY_DELAY_TIMEOUT_MS) {
                        XrayNativeBridge.measureOutboundDelay(context, unfragJson, SECONDARY_DELAY_URL)
                    }
                }
                CoreLogManager.i(
                    TAG,
                    "Real Xray delay [${server.name}]: ${if (realDelay > 0) "${realDelay}ms" else "timeout/failed"}"
                )
                return@withContext realDelay
            } finally {
                loopBridge?.close()
            }
        }

        // Only reached when running on non-Android host JVM without native libgojni.so
        testLatency(server.server, server.port, FAST_TCP_PRECHECK_MS)
    }

    private class LoopbackTcpRelay(
        private val serverSocket: java.net.ServerSocket,
        private val remoteHost: String,
        private val remotePort: Int
    ) : java.io.Closeable {
        val localPort: Int get() = serverSocket.localPort
        @Volatile
        private var closed = false
        private val sockets = java.util.Collections.synchronizedList(mutableListOf<Socket>())

        fun start() {
            xrayProbeExecutor.execute {
                while (!closed) {
                    try {
                        val client = serverSocket.accept()
                        if (closed) {
                            runCatching { client.close() }
                            break
                        }
                        sockets.add(client)
                        xrayProbeExecutor.execute { pipeToRemote(client) }
                    } catch (_: Throwable) {
                        break
                    }
                }
            }
        }

        private fun pipeToRemote(client: Socket) {
            var remote: Socket? = null
            try {
                client.tcpNoDelay = true
                remote = Socket()
                remote.tcpNoDelay = true
                remote.soTimeout = 5000
                remote.connect(InetSocketAddress(remoteHost.trim().removePrefix("[").removeSuffix("]"), remotePort), 3500)
                sockets.add(remote)

                val t1 = xrayProbeExecutor.submit {
                    runCatching { client.getInputStream().copyTo(remote.getOutputStream()) }
                    runCatching { remote.shutdownOutput() }
                }
                runCatching { remote.getInputStream().copyTo(client.getOutputStream()) }
                runCatching { client.shutdownOutput() }
                runCatching { t1.get() }
            } catch (_: Throwable) {
            } finally {
                runCatching { client.close() }
                runCatching { remote?.close() }
            }
        }

        override fun close() {
            closed = true
            runCatching { serverSocket.close() }
            synchronized(sockets) {
                sockets.forEach { runCatching { it.close() } }
                sockets.clear()
            }
        }
    }

    private fun startLoopbackRelay(remoteHost: String, remotePort: Int): LoopbackTcpRelay? {
        return runCatching {
            val srv = java.net.ServerSocket(0, 8, java.net.InetAddress.getByName("127.0.0.1"))
            srv.soTimeout = 10000
            LoopbackTcpRelay(srv, remoteHost, remotePort).also { it.start() }
        }.getOrNull()
    }

    internal fun quickTcpConnectCheck(host: String, port: Int, timeoutMs: Int): Long {
        val cleanHost = host.trim().removePrefix("[").removeSuffix("]")
        val targetPort = if (port in 1..65535) port else 443
        if (cleanHost.isBlank()) return -1L
        var socket: Socket? = null
        return try {
            val t0 = System.currentTimeMillis()
            socket = Socket()
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(cleanHost, targetPort), timeoutMs)
            (System.currentTimeMillis() - t0).coerceAtLeast(1L)
        } catch (_: Exception) {
            -1L
        } finally {
            try { socket?.close() } catch (_: Exception) {}
        }
    }

    /**
     * Measures genuine Real Delay like v2rayNG: if the active tunnel is running and matches [server],
     * tests through the live CoreController first, otherwise runs genuine Libv2ray.measureOutboundDelay
     * directly without letting OS-level TCP/DNS blocks skip Xray's built-in DoH/Fragment stack.
     */
    suspend fun measureSelectedServerPing(
        context: Context,
        server: ServerConfig,
        settings: VpnRoutingSettings,
        isActiveTunnelForServer: Boolean,
        testUrl: String = DEFAULT_DELAY_URL
    ): Long = withContext(Dispatchers.IO) {
        val probeUrl = testUrl.trim().takeIf {
            it.startsWith("https://") || it.startsWith("http://")
        } ?: DEFAULT_DELAY_URL

        if (isActiveTunnelForServer && XrayNativeBridge.isRunning()) {
            var activeDelay = runBlockingProbeTimed(4000L) {
                XrayNativeBridge.measureActiveDelay(probeUrl)
            }
            if (activeDelay <= 0L && probeUrl != SECONDARY_DELAY_URL) {
                activeDelay = runBlockingProbeTimed(3000L) {
                    XrayNativeBridge.measureActiveDelay(SECONDARY_DELAY_URL)
                }
            }
            if (activeDelay > 0L) {
                CoreLogManager.i(TAG, "Active tunnel real ping [${server.name}]: ${activeDelay}ms")
                return@withContext activeDelay
            }
            // Fallback #2 while tunnel is live: direct HTTP generate_204 request routed through Xray local SOCKS5 proxy
            val socksRtt = measureThroughLocalSocksProxy(settings.localSocksPort, probeUrl)
                .takeIf { it > 0L }
                ?: measureThroughLocalSocksProxy(settings.localSocksPort, SECONDARY_DELAY_URL)
            if (socksRtt > 0L) {
                CoreLogManager.i(TAG, "Active tunnel SOCKS5 real ping [${server.name}]: ${socksRtt}ms")
                return@withContext socksRtt
            }
        }
        testServerRealDelay(
            context = context,
            server = server,
            settings = settings,
            testUrl = probeUrl,
            retrySecondary = true,
            skipTcpPrecheck = true
        )
    }

    internal fun measureThroughLocalSocksProxy(socksPort: Int, targetUrl: String): Long {
        if (socksPort !in 1024..65535) return -1L
        return try {
            val proxy = java.net.Proxy(java.net.Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socksPort))
            val client = okhttp3.OkHttpClient.Builder()
                .proxy(proxy)
                .connectTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(4, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val t0 = System.currentTimeMillis()
            val req = okhttp3.Request.Builder()
                .url(targetUrl)
                .head()
                .header("User-Agent", "PompNet-Ping/3.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code in 200..399) (System.currentTimeMillis() - t0).coerceAtLeast(1L) else -1L
            }
        } catch (_: Throwable) {
            -1L
        }
    }

    /**
     * Direct TCP socket handshake RTT probe (used for raw IP scanning & fast batch TCP checks).
     * Measures pure TCP connect RTT without inflating ping with redundant TLS renegotiation.
     */
    suspend fun testLatency(host: String, port: Int, timeoutMs: Int = 2000): Long = withContext(Dispatchers.IO) {
        val cleanHost = host.trim().removePrefix("[").removeSuffix("]")
        val targetPort = if (port in 1..65535) port else 443

        if (cleanHost.isBlank()) {
            return@withContext -1L
        }

        var socket: Socket? = null
        try {
            val startTime = System.currentTimeMillis()
            socket = Socket()
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(cleanHost, targetPort), timeoutMs)
            return@withContext (System.currentTimeMillis() - startTime).coerceAtLeast(1L)
        } catch (_: Exception) {
            -1L
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {}
        }
    }

    /**
     * Background ICMP & TCP hybrid ping checker for automated 30-minute server sorting.
     * Attempts low-overhead ICMP echo reachability probe first (where supported by OS/SELinux),
     * and seamlessly falls back to direct TCP SYN socket handshake.
     */
    suspend fun testIcmpOrTcpLatency(host: String, port: Int, timeoutMs: Int = 1500): Long = withContext(Dispatchers.IO) {
        val cleanHost = host.trim().removePrefix("[").removeSuffix("]")
        val targetPort = if (port in 1..65535) port else 443
        if (cleanHost.isBlank()) return@withContext -1L

        val t0 = System.currentTimeMillis()
        // Fast ICMP echo probe attempt (capped at 450ms so TCP fallback triggers quickly)
        val icmpResult = try {
            val addr = java.net.InetAddress.getByName(cleanHost)
            if (addr.isReachable(450)) {
                (System.currentTimeMillis() - t0).coerceAtLeast(1L)
            } else -1L
        } catch (_: Throwable) { -1L }

        if (icmpResult > 0L) {
            return@withContext icmpResult
        }

        // Direct TCP socket handshake
        var socket: Socket? = null
        try {
            val startTcp = System.currentTimeMillis()
            socket = Socket()
            socket.tcpNoDelay = true
            socket.connect(InetSocketAddress(cleanHost, targetPort), timeoutMs)
            (System.currentTimeMillis() - startTcp).coerceAtLeast(1L)
        } catch (_: Throwable) {
            -1L
        } finally {
            try { socket?.close() } catch (_: Throwable) {}
        }
    }
}

