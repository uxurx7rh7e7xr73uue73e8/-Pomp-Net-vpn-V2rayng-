package com.example.core

import android.content.Context
import android.net.VpnService
import android.util.Log
import java.io.File
import java.io.FileOutputStream

sealed class CoreStatus {
    data class Active(val engineName: String, val processId: Long, val configPath: String) : CoreStatus()
    data class Error(val message: String) : CoreStatus()
    object Inactive : CoreStatus()
}

/**
 * XrayCoreBridge provides direct lifecycle control over 2dust/AndroidLibXrayLite (Libv2ray).
 */
class XrayCoreBridge(private val context: Context, private val vpnService: VpnService) {

    companion object {
        private const val TAG = "XrayCoreBridge"
        private const val CONFIG_FILE_NAME = "v2rayng_active_config.json"

        val isNativeCorePresent: Boolean
            get() = XrayNativeBridge.isLoaded
    }

    private var currentStatus: CoreStatus = CoreStatus.Inactive

    init {
        XrayNativeBridge.ensureInitialized(context)
    }

    fun startCore(configJson: String, tunFd: Int = 0): CoreStatus {
        return try {
            val configFile = File(context.filesDir, CONFIG_FILE_NAME)
            FileOutputStream(configFile).use { out ->
                out.write(configJson.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            CoreLogManager.i(TAG, "Xray config written to ${configFile.name} (${configJson.length} bytes)")

            val result = XrayNativeBridge.startCore(
                context = context,
                configJson = configJson,
                tunFd = tunFd
            )

            result.fold(
                onSuccess = { version ->
                    currentStatus = CoreStatus.Active(
                        engineName = version,
                        processId = android.os.Process.myPid().toLong(),
                        configPath = configFile.absolutePath
                    )
                    currentStatus
                },
                onFailure = { err ->
                    currentStatus = CoreStatus.Error(err.message ?: "خطا در اجرای هسته Xray")
                    currentStatus
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start Xray core", e)
            currentStatus = CoreStatus.Error(e.message ?: "خطای ناشناخته در شروع Xray")
            currentStatus
        }
    }

    fun protectSocket(socketFd: Int): Boolean {
        return try {
            vpnService.protect(socketFd)
        } catch (_: Exception) {
            false
        }
    }

    fun stopCore() {
        try {
            XrayNativeBridge.stopCore()
            currentStatus = CoreStatus.Inactive
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping core", e)
        }
    }

    fun getStatus(): CoreStatus = currentStatus
}
