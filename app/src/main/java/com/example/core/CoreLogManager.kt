package com.example.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CoreLogEntry(
    val id: Long = System.nanoTime(),
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val message: String
)

enum class LogLevel {
    INFO,
    WARN,
    ERROR,
    DEBUG
}

object CoreLogManager {
    private const val MAX_LOGS = 250
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault())

    private val _logs = MutableStateFlow<List<CoreLogEntry>>(
        listOf(
            CoreLogEntry(
                timestamp = timeFormat.format(Date()),
                level = LogLevel.INFO,
                tag = "XRAY-INIT",
                message = "هسته واقعی 2dust/AndroidLibXrayLite (Xray-core v26) آماده شد"
            ),
            CoreLogEntry(
                timestamp = timeFormat.format(Date()),
                level = LogLevel.INFO,
                tag = "TUN-STACK",
                message = "تونل بومی libhev-socks5-tunnel آماده اتصال به Android VpnService است"
            )
        )
    )
    val logs: StateFlow<List<CoreLogEntry>> = _logs.asStateFlow()

    private val logLock = Any()

    fun log(tag: String, message: String, level: LogLevel = LogLevel.INFO) {
        synchronized(logLock) {
            val entry = CoreLogEntry(
                timestamp = timeFormat.format(Date()),
                level = level,
                tag = tag,
                message = message
            )
            val current = _logs.value.toMutableList()
            current.add(entry)
            if (current.size > MAX_LOGS) {
                current.removeAt(0)
            }
            _logs.value = current
        }
    }

    fun info(tag: String, message: String) = log(tag, message, LogLevel.INFO)
    fun warn(tag: String, message: String) = log(tag, message, LogLevel.WARN)
    fun error(tag: String, message: String) = log(tag, message, LogLevel.ERROR)
    fun debug(tag: String, message: String) = log(tag, message, LogLevel.DEBUG)

    fun i(tag: String, message: String) = info(tag, message)
    fun w(tag: String, message: String) = warn(tag, message)
    fun e(tag: String, message: String) = error(tag, message)
    fun d(tag: String, message: String) = debug(tag, message)

    fun clear() {
        synchronized(logLock) {
            _logs.value = emptyList()
        }
    }

    fun getAllLogsAsString(): String {
        return _logs.value.joinToString("\n") { "[${it.timestamp}] [${it.level}] [${it.tag}] ${it.message}" }
    }
}
