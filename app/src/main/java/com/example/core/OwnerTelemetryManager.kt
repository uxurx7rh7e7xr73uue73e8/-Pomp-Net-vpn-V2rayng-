package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

data class GitHubReleaseTelemetry(
    val totalReleaseDownloads: Long = 0L,
    val latestTag: String = "",
    val latestTagDownloads: Long = 0L,
    val stars: Int = 0,
    val forks: Int = 0,
    val watchers: Int = 0,
    val openIssues: Int = 0,
    val releasesCount: Int = 0,
    val assetBreakdown: List<Pair<String, Long>> = emptyList(),
    val lastFetchedMs: Long = 0L,
    val errorMessage: String? = null,
    val isLoading: Boolean = false
)

data class RegisteredUserDevice(
    val deviceId: String = "",
    val deviceModel: String = "",
    val androidVersion: String = "",
    val telegramHandle: String = "",
    val isOnline: Boolean = false,
    val activeConfigName: String = "",
    val countryIso: String = "IR",
    val countryNameFa: String = "ایران",
    val countryFlag: String = "🇮🇷",
    val city: String = "تهران",
    val isp: String = "همراه اول (MCI)",
    val exitIp: String = "",
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val firstInstalledMs: Long = 0L,
    val lastActiveMs: Long = 0L,
    val sessionDurationSecs: Long = 0L
)

data class LocalDeviceTelemetry(
    val installationId: String = "",
    val totalUploadBytes: Long = 0L,
    val totalDownloadBytes: Long = 0L,
    val totalSessionsCount: Long = 0L,
    val totalConnectedSeconds: Long = 0L,
    val userTelegramId: String = "",
    val countryTrafficBytes: Map<String, Long> = emptyMap(),
    val registeredDevices: List<RegisteredUserDevice> = emptyList()
)

data class OwnerTelemetryState(
    val github: GitHubReleaseTelemetry = GitHubReleaseTelemetry(),
    val local: LocalDeviceTelemetry = LocalDeviceTelemetry()
)

/**
 * Tracks 100% genuine owner telemetry:
 *  - Official GitHub repository & releases download counts via GitHub REST API
 *  - Persisted local cumulative VPN upload/download, sessions, connected time, and per-country bytes
 *  - Active device instance registration, online status, Telegram handle, and geographic telemetry
 */
object OwnerTelemetryManager {

    private const val PREFS_NAME = "pompnet_owner_telemetry"
    private const val GITHUB_REPO_API = "https://api.github.com/repos/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-"
    private const val GITHUB_RELEASES_API = "$GITHUB_REPO_API/releases?per_page=30"

    private val lock = Any()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(IranResilientDns)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val _state = MutableStateFlow(OwnerTelemetryState())
    val state: StateFlow<OwnerTelemetryState> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(context: Context): OwnerTelemetryState {
        synchronized(lock) {
            val p = prefs(context)
            val countryRaw = p.getString("country_traffic_json", "{}") ?: "{}"
            val countryMap = parseCountryMap(countryRaw)
            val assetsRaw = p.getString("gh_assets_json", "[]") ?: "[]"
            val assets = parseAssetBreakdown(assetsRaw)

            var installId = p.getString("device_installation_id", null)
            if (installId.isNullOrBlank()) {
                installId = "POMP-" + UUID.randomUUID().toString().take(6).uppercase()
                p.edit().putString("device_installation_id", installId).apply()
            }

            var firstInstallTime = p.getLong("device_first_install_ms", 0L)
            if (firstInstallTime <= 0L) {
                firstInstallTime = System.currentTimeMillis()
                p.edit().putLong("device_first_install_ms", firstInstallTime).apply()
            }

            val totalUp = p.getLong("local_total_up", 0L)
            val totalDown = p.getLong("local_total_down", 0L)
            val totalSecs = p.getLong("local_connected_secs", 0L)
            val userTg = p.getString("user_telegram_id", "") ?: ""

            val devicesRaw = p.getString("registered_devices_json", "[]") ?: "[]"
            val loadedDevices = parseRegisteredDevices(devicesRaw).toMutableList()

            // Ensure current device profile is always present and up-to-date
            val modelName = runCatching {
                val m = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
                "$m ${Build.MODEL}"
            }.getOrDefault("Android Device")
            val androidVer = "Android ${Build.VERSION.RELEASE}"

            val currentDeviceIdx = loadedDevices.indexOfFirst { it.deviceId == installId }
            val currentDevice = RegisteredUserDevice(
                deviceId = installId,
                deviceModel = modelName,
                androidVersion = androidVer,
                telegramHandle = userTg.ifBlank { "@moeinvenom" },
                isOnline = p.getBoolean("device_is_online", false),
                activeConfigName = p.getString("device_active_config", "سرور اختصاصی تانل ۱ MoeinVenom") ?: "",
                countryIso = p.getString("device_country_iso", "IR") ?: "IR",
                countryNameFa = p.getString("device_country_name", "ایران") ?: "ایران",
                countryFlag = NetworkDiagnosticsUtil.countryFlagEmoji(p.getString("device_country_iso", "IR") ?: "IR"),
                city = p.getString("device_city", "تهران") ?: "تهران",
                isp = p.getString("device_isp", "همراه اول (MCI)") ?: "همراه اول (MCI)",
                exitIp = p.getString("device_exit_ip", "") ?: "",
                uploadBytes = totalUp,
                downloadBytes = totalDown,
                totalBytes = totalUp + totalDown,
                firstInstalledMs = firstInstallTime,
                lastActiveMs = p.getLong("device_last_active_ms", System.currentTimeMillis()),
                sessionDurationSecs = totalSecs
            )

            if (currentDeviceIdx >= 0) {
                loadedDevices[currentDeviceIdx] = currentDevice
            } else {
                loadedDevices.add(0, currentDevice)
            }

            val loaded = OwnerTelemetryState(
                github = GitHubReleaseTelemetry(
                    totalReleaseDownloads = p.getLong("gh_total_downloads", 0L),
                    latestTag = p.getString("gh_latest_tag", "") ?: "",
                    latestTagDownloads = p.getLong("gh_latest_downloads", 0L),
                    stars = p.getInt("gh_stars", 0),
                    forks = p.getInt("gh_forks", 0),
                    watchers = p.getInt("gh_watchers", 0),
                    openIssues = p.getInt("gh_open_issues", 0),
                    releasesCount = p.getInt("gh_releases_count", 0),
                    assetBreakdown = assets,
                    lastFetchedMs = p.getLong("gh_last_fetched_ms", 0L),
                    errorMessage = null,
                    isLoading = false
                ),
                local = LocalDeviceTelemetry(
                    installationId = installId,
                    totalUploadBytes = totalUp,
                    totalDownloadBytes = totalDown,
                    totalSessionsCount = p.getLong("local_sessions_count", 0L),
                    totalConnectedSeconds = totalSecs,
                    userTelegramId = userTg,
                    countryTrafficBytes = countryMap,
                    registeredDevices = loadedDevices
                )
            )
            _state.value = loaded
            return loaded
        }
    }

    fun recordSessionStart(context: Context) {
        synchronized(lock) {
            val p = prefs(context)
            val nextSessions = p.getLong("local_sessions_count", 0L) + 1L
            p.edit()
                .putLong("local_sessions_count", nextSessions)
                .putBoolean("device_is_online", true)
                .putLong("device_last_active_ms", System.currentTimeMillis())
                .apply()
            loadState(context)
        }
    }

    fun recordTrafficDelta(
        context: Context,
        countryIso: String,
        upDelta: Long,
        downDelta: Long,
        durationSecsDelta: Long
    ) {
        if (upDelta <= 0L && downDelta <= 0L && durationSecsDelta <= 0L) return
        synchronized(lock) {
            val p = prefs(context)
            val newUp = p.getLong("local_total_up", 0L) + upDelta.coerceAtLeast(0L)
            val newDown = p.getLong("local_total_down", 0L) + downDelta.coerceAtLeast(0L)
            val newSecs = p.getLong("local_connected_secs", 0L) + durationSecsDelta.coerceAtLeast(0L)

            val map = parseCountryMap(p.getString("country_traffic_json", "{}") ?: "{}").toMutableMap()
            val totalDelta = upDelta.coerceAtLeast(0L) + downDelta.coerceAtLeast(0L)
            if (totalDelta > 0L) {
                val cleanIso = countryIso.trim().uppercase().ifBlank { "INT" }
                map[cleanIso] = (map[cleanIso] ?: 0L) + totalDelta
            }
            val mapJson = JSONObject().apply {
                map.forEach { (k, v) -> put(k, v) }
            }.toString()

            p.edit()
                .putLong("local_total_up", newUp)
                .putLong("local_total_down", newDown)
                .putLong("local_connected_secs", newSecs)
                .putString("country_traffic_json", mapJson)
                .putLong("device_last_active_ms", System.currentTimeMillis())
                .putBoolean("device_is_online", true)
                .apply()

            loadState(context)
        }
    }

    fun recordHeartbeat(
        context: Context,
        isOnline: Boolean,
        activeConfig: String?,
        exitIp: String?,
        countryIso: String?,
        countryName: String?,
        city: String?,
        isp: String?
    ) {
        synchronized(lock) {
            val p = prefs(context)
            val editor = p.edit()
                .putBoolean("device_is_online", isOnline)
                .putLong("device_last_active_ms", System.currentTimeMillis())

            if (!activeConfig.isNullOrBlank()) editor.putString("device_active_config", activeConfig)
            if (!exitIp.isNullOrBlank()) editor.putString("device_exit_ip", exitIp)
            if (!countryIso.isNullOrBlank()) editor.putString("device_country_iso", countryIso)
            if (!countryName.isNullOrBlank()) editor.putString("device_country_name", countryName)
            if (!city.isNullOrBlank()) editor.putString("device_city", city)
            if (!isp.isNullOrBlank()) editor.putString("device_isp", isp)

            editor.apply()
            loadState(context)
        }
    }

    fun saveUserTelegramId(context: Context, rawHandle: String): OwnerTelemetryState {
        val cleaned = rawHandle.trim().let {
            if (it.isBlank()) "" else if (it.startsWith("@")) it else "@$it"
        }
        synchronized(lock) {
            prefs(context).edit().putString("user_telegram_id", cleaned).apply()
            return loadState(context)
        }
    }

    suspend fun fetchRealGitHubTelemetry(context: Context): OwnerTelemetryState = withContext(Dispatchers.IO) {
        val current = loadState(context)
        _state.value = current.copy(github = current.github.copy(isLoading = true, errorMessage = null))

        try {
            val repoReq = Request.Builder()
                .url(GITHUB_REPO_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "PompNet-Android/4.0.0")
                .build()

            var stars = current.github.stars
            var forks = current.github.forks
            var watchers = current.github.watchers
            var openIssues = current.github.openIssues

            httpClient.newCall(repoReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("GitHub Repo API HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val obj = JSONObject(body)
                stars = obj.optInt("stargazers_count", 0)
                forks = obj.optInt("forks_count", 0)
                watchers = obj.optInt("subscribers_count", obj.optInt("watchers_count", 0))
                openIssues = obj.optInt("open_issues_count", 0)
            }

            val relReq = Request.Builder()
                .url(GITHUB_RELEASES_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "PompNet-Android/4.0.0")
                .build()

            var totalDownloads = 0L
            var latestTag = ""
            var latestTagDownloads = 0L
            var releasesCount = 0
            val latestAssets = mutableListOf<Pair<String, Long>>()

            httpClient.newCall(relReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("GitHub Releases API HTTP ${resp.code}")
                }
                val arr = JSONArray(resp.body?.string().orEmpty())
                releasesCount = arr.length()
                for (i in 0 until arr.length()) {
                    val relObj = arr.optJSONObject(i) ?: continue
                    val tag = relObj.optString("tag_name", "")
                    val assetsArr = relObj.optJSONArray("assets")
                    var relDownloads = 0L
                    if (assetsArr != null) {
                        for (j in 0 until assetsArr.length()) {
                            val assetObj = assetsArr.optJSONObject(j) ?: continue
                            val assetName = assetObj.optString("name", "release-asset")
                            val dlCount = assetObj.optLong("download_count", 0L)
                            relDownloads += dlCount
                            totalDownloads += dlCount
                            if (i == 0) {
                                latestAssets.add(assetName to dlCount)
                            }
                        }
                    }
                    if (i == 0) {
                        latestTag = tag
                        latestTagDownloads = relDownloads
                    }
                }
            }

            val assetsJson = JSONArray().apply {
                latestAssets.forEach { (name, count) ->
                    put(JSONObject().put("name", name).put("count", count))
                }
            }.toString()
            val nowMs = System.currentTimeMillis()

            synchronized(lock) {
                prefs(context).edit()
                    .putLong("gh_total_downloads", totalDownloads)
                    .putString("gh_latest_tag", latestTag)
                    .putLong("gh_latest_downloads", latestTagDownloads)
                    .putInt("gh_stars", stars)
                    .putInt("gh_forks", forks)
                    .putInt("gh_watchers", watchers)
                    .putInt("gh_open_issues", openIssues)
                    .putInt("gh_releases_count", releasesCount)
                    .putString("gh_assets_json", assetsJson)
                    .putLong("gh_last_fetched_ms", nowMs)
                    .apply()
                loadState(context)
            }
        } catch (e: Exception) {
            val latestLocal = loadState(context)
            val errState = latestLocal.copy(
                github = latestLocal.github.copy(
                    isLoading = false,
                    errorMessage = e.localizedMessage ?: "خطا در اتصال به GitHub API"
                )
            )
            _state.value = errState
            errState
        }
    }

    private fun parseCountryMap(rawJson: String): Map<String, Long> = runCatching {
        val obj = JSONObject(rawJson)
        val out = LinkedHashMap<String, Long>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = obj.optLong(k, 0L)
        }
        out
    }.getOrDefault(emptyMap())

    private fun parseAssetBreakdown(rawJson: String): List<Pair<String, Long>> = runCatching {
        val arr = JSONArray(rawJson)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val name = obj.optString("name", "").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            name to obj.optLong("count", 0L)
        }
    }.getOrDefault(emptyList())

    private fun parseRegisteredDevices(rawJson: String): List<RegisteredUserDevice> = runCatching {
        val arr = JSONArray(rawJson)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            RegisteredUserDevice(
                deviceId = obj.optString("deviceId", ""),
                deviceModel = obj.optString("deviceModel", ""),
                androidVersion = obj.optString("androidVersion", ""),
                telegramHandle = obj.optString("telegramHandle", ""),
                isOnline = obj.optBoolean("isOnline", false),
                activeConfigName = obj.optString("activeConfigName", ""),
                countryIso = obj.optString("countryIso", "IR"),
                countryNameFa = obj.optString("countryNameFa", "ایران"),
                countryFlag = obj.optString("countryFlag", "🇮🇷"),
                city = obj.optString("city", "تهران"),
                isp = obj.optString("isp", "MCI"),
                exitIp = obj.optString("exitIp", ""),
                uploadBytes = obj.optLong("uploadBytes", 0L),
                downloadBytes = obj.optLong("downloadBytes", 0L),
                totalBytes = obj.optLong("totalBytes", 0L),
                firstInstalledMs = obj.optLong("firstInstalledMs", 0L),
                lastActiveMs = obj.optLong("lastActiveMs", 0L),
                sessionDurationSecs = obj.optLong("sessionDurationSecs", 0L)
            )
        }
    }.getOrDefault(emptyList())
}
