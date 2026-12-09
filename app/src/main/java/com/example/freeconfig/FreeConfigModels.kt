package com.example.freeconfig

import com.example.core.ExitIpInfo
import com.example.data.model.ServerConfig

enum class FreeConfigOrigin(val labelFa: String, val labelEn: String) {
    AUTHORIZED_API("API مجاز متصل", "Authorized HTTPS API"),
    PUBLIC_HTTPS_FEED("منابع عمومی HTTPS", "Public HTTPS Feed"),
    CLOUDFLARE_WARP("کلودفلر WARP رسمی", "Official Cloudflare WARP"),
    IMPORTED_LINK("ورودی لینک مستقیم", "Imported Link"),
    IMPORTED_JSON("ورودی JSON پشتیبانی‌شده", "Imported Xray JSON"),
    IMPORTED_SUBSCRIPTION("اشتراک HTTPS واردشده", "Imported Subscription")
}

enum class FreeConfigSortMode(val id: String, val labelFa: String, val labelEn: String) {
    PING_ASC("ping_asc", "کم‌ترین پینگ", "Lowest Ping"),
    SPEED_DESC("speed_desc", "بیشترین سرعت", "Fastest Speed"),
    NEWEST("newest", "جدیدترین", "Newest"),
    PROTOCOL("protocol", "نوع پروتکل", "Protocol"),
    COUNTRY("country", "کشور", "Country")
}

data class ProtocolSupportInfo(
    val protocolId: String,
    val displayName: String,
    val supportedByCore: Boolean,
    val transportDetails: String,
    val statusNoteFa: String,
    val statusNoteEn: String
) {
    companion object {
        fun getCoreCompatibilityMatrix(): List<ProtocolSupportInfo> = listOf(
            ProtocolSupportInfo(
                protocolId = "VLESS",
                displayName = "VLESS",
                supportedByCore = true,
                transportDetails = "Reality • XTLS-Vision • WS • gRPC • XHTTP • HTTPUpgrade",
                statusNoteFa = "پشتیبانی کامل و بومی در هسته Xray-core v26",
                statusNoteEn = "Fully supported natively by Xray-core v26"
            ),
            ProtocolSupportInfo(
                protocolId = "VMESS",
                displayName = "VMess",
                supportedByCore = true,
                transportDetails = "AEAD • TCP • WebSocket • gRPC • HTTP/2",
                statusNoteFa = "پشتیبانی کامل و بومی در هسته Xray-core v26",
                statusNoteEn = "Fully supported natively by Xray-core v26"
            ),
            ProtocolSupportInfo(
                protocolId = "TROJAN",
                displayName = "Trojan",
                supportedByCore = true,
                transportDetails = "TLS • Reality • WebSocket • gRPC",
                statusNoteFa = "پشتیبانی کامل و بومی در هسته Xray-core v26",
                statusNoteEn = "Fully supported natively by Xray-core v26"
            ),
            ProtocolSupportInfo(
                protocolId = "SHADOWSOCKS",
                displayName = "Shadowsocks",
                supportedByCore = true,
                transportDetails = "2022-Blake3 • AES-GCM • ChaCha20-Poly1305",
                statusNoteFa = "پشتیبانی کامل و بومی در هسته Xray-core v26",
                statusNoteEn = "Fully supported natively by Xray-core v26"
            ),
            ProtocolSupportInfo(
                protocolId = "WIREGUARD",
                displayName = "WireGuard / WARP",
                supportedByCore = true,
                transportDetails = "Curve25519 • Reserved Bits • WARP-in-WARP",
                statusNoteFa = "پشتیبانی کامل بومی در هسته Xray-core v26",
                statusNoteEn = "Fully supported natively by Xray-core v26"
            ),
            ProtocolSupportInfo(
                protocolId = "HYSTERIA2",
                displayName = "Hysteria2",
                supportedByCore = true,
                transportDetails = "QUIC • Salamander Obfs • Port Hopping",
                statusNoteFa = "پشتیبانی کامل و بومی در هسته Xray-core v26",
                statusNoteEn = "Fully supported natively by Xray-core v26"
            ),
            ProtocolSupportInfo(
                protocolId = "CUSTOM",
                displayName = "Xray JSON (Outbound)",
                supportedByCore = true,
                transportDetails = "Full Xray outbounds/routing JSON pass-through",
                statusNoteFa = "پشتیبانی کامل با اعتبارسنجی امنیتی ساختار",
                statusNoteEn = "Fully supported with strict structural validation"
            ),
            ProtocolSupportInfo(
                protocolId = "SOCKS",
                displayName = "SOCKS5 / HTTP Proxy",
                supportedByCore = true,
                transportDetails = "SOCKS5 • HTTP • Tor/Psiphon Local Bridges",
                statusNoteFa = "پشتیبانی کامل در هسته Xray-core v26",
                statusNoteEn = "Fully supported by Xray-core v26"
            ),
            ProtocolSupportInfo(
                protocolId = "TUIC",
                displayName = "TUIC v5",
                supportedByCore = false,
                transportDetails = "نیازمند هسته sing-box",
                statusNoteFa = "در هسته فعلی Xray-core v26 پیاده‌سازی نشده (به‌صورت صوری فعال نمایش داده نمی‌شود)",
                statusNoteEn = "Not supported natively by Xray-core v26 (honestly disabled)"
            )
        )
    }
}

data class FreeConfigItem(
    val id: String,
    val name: String,
    val protocol: String,
    val server: String,
    val port: Int,
    val countryCode: String,
    val countryNameFa: String,
    val flagEmoji: String,
    val origin: FreeConfigOrigin,
    val sourceLabel: String,
    val rawPayload: String,
    val serverConfig: ServerConfig,
    val isEnabled: Boolean = true,
    val isSupportedByCore: Boolean = true,
    val unsupportedReason: String? = null,
    val pingMs: Long = -1L,          // -1 = untested, 0 = failed/timeout, >0 = real ms
    val downloadMbps: Double = -1.0, // -1.0 = untested, >=0.0 = real Mbps
    val uploadMbps: Double = -1.0,   // -1.0 = untested, >=0.0 = real Mbps
    val lastTestedAtMs: Long = 0L,
    val addedAtMs: Long = System.currentTimeMillis(),
    val dedupKey: String
) {
    val isHealthy: Boolean
        get() = isEnabled && isSupportedByCore && pingMs > 0L
}

data class FreeConfigSourceStatus(
    val mahsaOfficialApiAvailable: Boolean = false,
    val authorizedApiUrl: String = "",
    val mahsaStatusTitleFa: String = "وضعیت اتصال API و منابع دریافت",
    val mahsaStatusDetailFa: String = "اگر آدرس API / سابسکریپشن اختصاصی و توکن مجاز از ارائه‌دهنده دریافت کرده‌اید، در بخش «تنظیم API مجاز» ثبت کنید تا به‌صورت خودکار و رمزنگاری‌شده دریافت شود. در غیر این صورت، منابع عمومی HTTPS، کلودفلر WARP رسمی و Import لینک/JSON بدون نیاز به کلید خصوصی فعال هستند.",
    val lastUpdatedMs: Long = 0L,
    val lastAddedCount: Int = 0,
    val lastSkippedDuplicates: Int = 0,
    val activeHttpsFeedsCount: Int = 0,
    val lastError: String? = null
)

data class SingleDiagnosticResult(
    val title: String,
    val isRunning: Boolean = false,
    val success: Boolean? = null,
    val latencyMs: Long = -1L,
    val summary: String = "آزمایش نشده",
    val details: String = "",
    val measuredAtMs: Long = 0L
)

data class RealSpeedTestResult(
    val isRunning: Boolean = false,
    val stageLabel: String = "",
    val downloadMbps: Double = -1.0,
    val uploadMbps: Double = -1.0,
    val downloadedBytes: Long = 0L,
    val uploadedBytes: Long = 0L,
    val viaTunnel: Boolean = false,
    val errorMessage: String? = null,
    val measuredAtMs: Long = 0L
)

data class ConfigHealthReport(
    val configId: String,
    val configName: String,
    val isRunning: Boolean = false,
    val validationOk: Boolean = false,
    val tcpReachableMs: Long = -1L,
    val xrayRealDelayMs: Long = -1L,
    val isHealthy: Boolean = false,
    val diagnosticMessage: String = "",
    val checkedAtMs: Long = 0L
)

data class ConfigCleanIpResult(
    val ip: String,
    val realDelayMs: Long,
    val templateConfigName: String,
    val success: Boolean
)

data class NetworkToolsState(
    val pingTest: SingleDiagnosticResult = SingleDiagnosticResult("Ping Test (Xray / ICMP)"),
    val tcpTest: SingleDiagnosticResult = SingleDiagnosticResult("TCP Handshake Test"),
    val dnsTest: SingleDiagnosticResult = SingleDiagnosticResult("DNS & DoH Test"),
    val httpTest: SingleDiagnosticResult = SingleDiagnosticResult("HTTPS Connectivity Test"),
    val ipLookup: ExitIpInfo? = null,
    val isIpLookupRunning: Boolean = false,
    val speedTest: RealSpeedTestResult = RealSpeedTestResult(),
    val configHealth: ConfigHealthReport? = null,
    val cleanIpResults: List<com.example.core.CleanIpScanResult> = emptyList(),
    val isScanningCleanIps: Boolean = false,
    val configIpScanResults: List<ConfigCleanIpResult> = emptyList(),
    val isScanningConfigIps: Boolean = false,
    val serviceProbeResults: List<com.example.core.ServiceProbeResult> = emptyList(),
    val isProbingServices: Boolean = false,
    val targetHostInput: String = "1.1.1.1",
    val targetPortInput: String = "443"
)

data class FreeConfigFilter(
    val query: String = "",
    val healthyOnly: Boolean = false,
    val enabledOnly: Boolean = false,
    val protocolFilter: String = "ALL",
    val countryFilter: String = "ALL",
    val sourceFilter: String = "ALL",
    val sortMode: FreeConfigSortMode = FreeConfigSortMode.PING_ASC
)

data class FreeConfigSubImportPreview(
    val items: List<FreeConfigItem>,
    val skippedDuplicates: Int,
    val rejectedInvalidCount: Int
)
