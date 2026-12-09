package com.example.core

import android.content.Context
import android.net.VpnService
import android.util.Log
import com.example.data.model.ServerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream

sealed class CoreRuntimeState {
    data class Active(
        val engine: String,
        val processId: Long,
        val socksPort: Int,
        val httpPort: Int,
        val configPath: String
    ) : CoreRuntimeState()

    data class Error(val message: String) : CoreRuntimeState()
    object Stopped : CoreRuntimeState()
}

/**
 * XrayCoreManager coordinates real Xray-core v26 config serialization and CoreController lifecycle.
 */
class XrayCoreManager(
    private val context: Context,
    private val vpnService: VpnService
) {

    companion object {
        private const val TAG = "XrayCoreManager"
        const val ACTIVE_CONFIG_FILENAME = "pompnet_active_config.json"

        val isNativeCorePresent: Boolean
            get() = XrayNativeBridge.isLoaded
    }

    private val _coreState = MutableStateFlow<CoreRuntimeState>(CoreRuntimeState.Stopped)
    val coreState: StateFlow<CoreRuntimeState> = _coreState.asStateFlow()

    fun checkCoreAvailability(): Boolean {
        return XrayNativeBridge.ensureInitialized(context)
    }

    fun startCore(
        server: ServerConfig,
        settings: VpnRoutingSettings,
        @Suppress("UNUSED_PARAMETER") scope: CoroutineScope,
        tunFd: Int = 0
    ): CoreRuntimeState {
        return try {
            val configJson = V2rayConfigGenerator.generateJson(server, settings)
            val configFile = File(context.filesDir, ACTIVE_CONFIG_FILENAME)
            FileOutputStream(configFile).use { out ->
                out.write(configJson.toByteArray(Charsets.UTF_8))
                out.flush()
            }

            val res = XrayNativeBridge.startCore(
                context = context,
                configJson = configJson,
                tunFd = tunFd
            )

            res.fold(
                onSuccess = { version ->
                    val activeState = CoreRuntimeState.Active(
                        engine = version,
                        processId = android.os.Process.myPid().toLong(),
                        socksPort = settings.localSocksPort,
                        httpPort = settings.localHttpPort,
                        configPath = configFile.absolutePath
                    )
                    _coreState.value = activeState
                    activeState
                },
                onFailure = { err ->
                    val errorState = CoreRuntimeState.Error(err.message ?: "راه‌اندازی هسته Xray ناموفق بود")
                    _coreState.value = errorState
                    errorState
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Core start failed", e)
            val err = CoreRuntimeState.Error(e.message ?: "خطا در آماده‌سازی هسته Xray")
            _coreState.value = err
            err
        }
    }

    fun stopCore() {
        try {
            XrayNativeBridge.stopCore()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping core", e)
        }
        _coreState.value = CoreRuntimeState.Stopped
    }

    fun protectSocket(socketFd: Int): Boolean {
        return try {
            vpnService.protect(socketFd)
        } catch (_: Exception) {
            false
        }
    }
}
