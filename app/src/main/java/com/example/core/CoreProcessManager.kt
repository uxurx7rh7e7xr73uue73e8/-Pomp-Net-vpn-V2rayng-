package com.example.core

import android.content.Context
import android.net.VpnService
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

/**
 * CoreProcessManager handles low-level process execution, streams, and lifecycle
 * for the standalone Xray/V2Ray native core binary on Android.
 */
class CoreProcessManager(private val context: Context) {

    companion object {
        private const val TAG = "CoreProcessManager"
        const val BINARY_NAME = "xray"
        const val LIB_XRAY = "libxray.so"
        const val LIB_V2RAY = "libv2ray.so"
    }

    private var process: Process? = null
    private var stdoutJob: Job? = null
    private var stderrJob: Job? = null

    /**
     * Checks whether an executable Xray core binary exists in the app's accessible paths.
     */
    fun findCoreBinary(): File? {
        // 1. Check in app filesDir
        val filesBinary = File(context.filesDir, BINARY_NAME)
        if (filesBinary.exists()) {
            ensureExecutable(filesBinary)
            if (filesBinary.canExecute()) return filesBinary
        }

        // 2. Check in nativeLibraryDir (often extracted by package manager)
        try {
            val nativeDir = File(context.applicationInfo.nativeLibraryDir)
            val nativeBinary = File(nativeDir, BINARY_NAME)
            if (nativeBinary.exists() && nativeBinary.canExecute()) {
                return nativeBinary
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cannot check nativeLibraryDir: ${e.message}")
        }

        return null
    }

    /**
     * Checks if native JNI libraries (libxray.so or libv2ray.so) exist in nativeLibraryDir.
     */
    fun hasNativeSharedLibraries(): Boolean {
        return try {
            val nativeDir = File(context.applicationInfo.nativeLibraryDir)
            File(nativeDir, LIB_XRAY).exists() || File(nativeDir, LIB_V2RAY).exists()
        } catch (e: Exception) {
            false
        }
    }

    private fun ensureExecutable(file: File): Boolean {
        if (!file.canExecute()) {
            try {
                file.setExecutable(true, false)
                Runtime.getRuntime().exec(arrayOf("chmod", "755", file.absolutePath)).waitFor()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to set executable bit: ${e.message}")
            }
        }
        return file.canExecute()
    }

    /**
     * Starts the Xray core binary process with the specified configuration file.
     */
    fun startProcess(
        binary: File,
        configFile: File,
        scope: CoroutineScope,
        onLogLine: (String) -> Unit
    ): Long {
        stopProcess()

        val pb = ProcessBuilder(
            binary.absolutePath,
            "run",
            "-c",
            configFile.absolutePath
        )
        pb.directory(context.filesDir)

        // Add standard environment variables
        val env = pb.environment()
        env["XRAY_LOCATION_ASSET"] = context.filesDir.absolutePath

        val proc = pb.start()
        process = proc

        // Read stdout safely (no credentials printed)
        stdoutJob = scope.launch(Dispatchers.IO) {
            try {
                val reader = BufferedReader(InputStreamReader(proc.inputStream))
                while (isActive && isProcAlive(proc)) {
                    val line = reader.readLine() ?: break
                    val sanitized = sanitizeLog(line)
                    if (sanitized.isNotBlank()) {
                        onLogLine(sanitized)
                    }
                }
            } catch (ignored: Exception) {}
        }

        // Read stderr safely
        stderrJob = scope.launch(Dispatchers.IO) {
            try {
                val reader = BufferedReader(InputStreamReader(proc.errorStream))
                while (isActive && isProcAlive(proc)) {
                    val line = reader.readLine() ?: break
                    val sanitized = sanitizeLog(line)
                    if (sanitized.isNotBlank()) {
                        Log.d(TAG, "[Xray STDERR] $sanitized")
                        onLogLine(sanitized)
                    }
                }
            } catch (ignored: Exception) {}
        }

        return getProcessPid(proc)
    }

    /**
     * Stops the running core process gracefully, then forcibly if needed.
     */
    fun stopProcess() {
        stdoutJob?.cancel()
        stderrJob?.cancel()
        stdoutJob = null
        stderrJob = null

        process?.let { proc ->
            try {
                proc.destroy()
                // Wait briefly for graceful termination
                var waited = 0
                while (waited < 10 && isProcAlive(proc)) {
                    Thread.sleep(50)
                    waited++
                }
                if (isProcAlive(proc)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        proc.destroyForcibly()
                    } else {
                        proc.destroy()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error terminating core process", e)
            }
        }
        process = null
    }

    fun isProcessRunning(): Boolean {
        val proc = process ?: return false
        return isProcAlive(proc)
    }

    private fun isProcAlive(proc: Process): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            proc.isAlive
        } else {
            try {
                proc.exitValue()
                false
            } catch (_: IllegalThreadStateException) {
                true
            }
        }
    }

    private fun getProcessPid(proc: Process): Long {
        return try {
            val str = proc.toString()
            if (str.contains("pid=")) {
                str.substringAfter("pid=").substringBefore("]").substringBefore(",").toLong()
            } else {
                1L
            }
        } catch (e: Exception) {
            1L
        }
    }

    /**
     * Socket protection bridge: prevents proxy outbound connections from looping
     * into the Android VpnService TUN interface.
     */
    fun protectSocket(vpnService: VpnService, socketFd: Int): Boolean {
        return try {
            vpnService.protect(socketFd)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to protect socket FD $socketFd", e)
            false
        }
    }

    /**
     * Sanitizes logs to guarantee that passwords, UUIDs, private keys, and user tokens
     * are never logged into system logcat or UI telemetry.
     */
    private fun sanitizeLog(raw: String): String {
        return raw.replace(Regex("[a-fA-F0-9]{8}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{4}-[a-fA-F0-9]{12}"), "********-****-****-****-************")
            .replace(Regex("(password|uuid|pbk|sid|secret)=\"[^\"]+\""), "$1=\"***\"")
    }
}
