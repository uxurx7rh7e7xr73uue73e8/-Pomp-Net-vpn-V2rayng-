package com.v2ray.ang.service

import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.core.CoreLogManager
import java.io.File

/**
 * Official JNI wrapper for libhev-socks5-tunnel.so (hev-socks5-tunnel).
 * Must remain in package com.v2ray.ang.service to match JNI_OnLoad RegisterNatives bindings.
 */
class TProxyService(
    private val context: Context,
    private val vpnInterface: ParcelFileDescriptor,
    private val isRunningProvider: () -> Boolean,
    private val onUnexpectedExit: () -> Unit
) {
    companion object {
        private const val TAG = "TProxyService"

        var isNativeLoaded: Boolean = false
            private set

        init {
            try {
                System.loadLibrary("hev-socks5-tunnel")
                isNativeLoaded = true
                CoreLogManager.i(TAG, "libhev-socks5-tunnel.so loaded cleanly")
            } catch (t: Throwable) {
                isNativeLoaded = false
                CoreLogManager.e(TAG, "Failed to load libhev-socks5-tunnel.so: ${t.message}")
                Log.e(TAG, "Failed to load hev-socks5-tunnel", t)
            }
        }

        @JvmStatic
        private external fun TProxyStartService(configPath: String, fd: Int): Boolean

        @JvmStatic
        private external fun TProxyStopService(): Boolean

        @JvmStatic
        private external fun TProxyIsRunning(): Boolean

        @JvmStatic
        private external fun TProxyGetStats(): LongArray?

        fun isTunnelRunning(): Boolean {
            if (!isNativeLoaded) return false
            return try {
                TProxyIsRunning()
            } catch (_: Throwable) {
                false
            }
        }

        /**
         * Returns [txPackets, txBytes, rxPackets, rxBytes] or null if unavailable.
         */
        fun getStats(): LongArray? {
            if (!isNativeLoaded) return null
            return try {
                TProxyGetStats()
            } catch (_: Throwable) {
                null
            }
        }
    }

    fun startTun2Socks(
        socksPort: Int,
        mtu: Int = 1500,
        enableIpv6: Boolean = false,
        udpInUdp: Boolean = true,
        tunIpv4: String = "10.10.14.1",
        tunIpv6: String = "fc00::1"
    ): Boolean {
        if (!isNativeLoaded) {
            CoreLogManager.e(TAG, "Native TUN library libhev-socks5-tunnel.so not loaded")
            return false
        }
        val configFile = writeTproxyConf(
            socksPort = socksPort,
            mtu = mtu,
            enableIpv6 = enableIpv6,
            udpInUdp = udpInUdp,
            tunIpv4 = tunIpv4,
            tunIpv6 = tunIpv6
        ) ?: return false

        CoreLogManager.i(
            TAG,
            "Starting hev-socks5-tunnel on fd=${vpnInterface.fd}, socks=127.0.0.1:$socksPort, mtu=$mtu"
        )

        return try {
            val started = TProxyStartService(configFile.absolutePath, vpnInterface.fd)
            if (started) {
                CoreLogManager.i(TAG, "hev-socks5-tunnel active (TProxyStartService=true)")
            } else {
                CoreLogManager.e(TAG, "TProxyStartService returned false")
            }
            started
        } catch (t: Throwable) {
            CoreLogManager.e(TAG, "Exception starting TProxyService: ${t.message}")
            Log.e(TAG, "Exception starting TProxyService", t)
            if (isRunningProvider()) {
                onUnexpectedExit()
            }
            false
        }
    }

    fun stopTun2Socks() {
        if (!isNativeLoaded) return
        try {
            CoreLogManager.i(TAG, "Stopping hev-socks5-tunnel...")
            TProxyStopService()
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to stop TProxyService", t)
        }
    }

    private fun writeTproxyConf(
        socksPort: Int,
        mtu: Int,
        enableIpv6: Boolean,
        udpInUdp: Boolean,
        tunIpv4: String,
        tunIpv6: String
    ): File? {
        return try {
            val confFile = File(context.filesDir, "hev-socks5-tunnel.yaml")
            val sb = StringBuilder()
            sb.appendLine("tunnel:")
            sb.appendLine("  mtu: $mtu")
            sb.appendLine("  ipv4: $tunIpv4")
            if (enableIpv6) {
                sb.appendLine("  ipv6: '$tunIpv6'")
            }
            sb.appendLine("socks5:")
            sb.appendLine("  port: $socksPort")
            sb.appendLine("  address: 127.0.0.1")
            sb.appendLine("  udp: '${if (udpInUdp) "udp" else "tcp"}'")
            sb.appendLine("misc:")
            sb.appendLine("  task-stack-size: 81920")
            sb.appendLine("  tcp-buffer-size: 131072")
            sb.appendLine("  connect-timeout: 5000")
            sb.appendLine("  read-write-timeout: 300000")
            sb.appendLine("  log-file: stderr")
            sb.appendLine("  log-level: warn")

            confFile.writeText(sb.toString(), Charsets.UTF_8)
            confFile
        } catch (e: Exception) {
            CoreLogManager.e(TAG, "Failed to write hev-socks5-tunnel.yaml: ${e.message}")
            null
        }
    }
}
