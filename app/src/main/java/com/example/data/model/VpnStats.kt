package com.example.data.model

data class VpnStats(
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val uploadSpeedBps: Long = 0L,
    val downloadSpeedBps: Long = 0L,
    val sessionDurationSeconds: Long = 0L,
    val activeServerName: String = "",
    val activeProtocol: String = "",
    val activeAddress: String = "",
    val pingMs: Long = -1L
)

enum class VpnStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    ERROR
}

data class VpnSessionState(
    val status: VpnStatus = VpnStatus.DISCONNECTED,
    val errorMessage: String? = null,
    val activeServerId: Long? = null,
    val activeFreeConfigId: String? = null,
    val activeServerName: String? = null,
    val stats: VpnStats = VpnStats(),
    val coreType: String = "Android Native TUN"
)
