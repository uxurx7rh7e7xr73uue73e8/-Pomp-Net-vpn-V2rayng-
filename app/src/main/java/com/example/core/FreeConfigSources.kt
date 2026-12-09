package com.example.core

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class FreeConfigSource(
    val id: String,
    val name: String,
    val url: String,
    val isTelegramChannel: Boolean = false,
    val enabled: Boolean = true,
    val isCustom: Boolean = false,
    val lastFetchedCount: Int = 0,
    val lastHealthyCount: Int = 0,
    val lastError: String? = null
)

data class FreeConfigAutomationPrefs(
    val healthyOnly: Boolean = true,
    val autoConnectBest: Boolean = false,
    val autoSortByPing: Boolean = true,
    val preferredCountry: String = "ALL",
    val preferredProtocol: String = "ALL",
    val notifyNewServers: Boolean = true,
    val twoColumnServers: Boolean = false,
    val connectButtonScale: Float = 1.0f
)

object FreeConfigSourceStore {

    private const val KEY_SOURCES_JSON = "free_config_sources_v2"
    private const val KEY_CATALOG_VERSION = "free_config_catalog_version"
    private const val CURRENT_CATALOG_VERSION = 5
    private const val KEY_HEALTHY_ONLY = "free_sync_healthy_only"
    private const val KEY_AUTO_CONNECT_BEST = "free_sync_auto_connect_best"
    private const val KEY_AUTO_SORT_PING = "free_sync_auto_sort_ping"
    private const val KEY_PREFERRED_COUNTRY = "free_sync_preferred_country"
    private const val KEY_PREFERRED_PROTOCOL = "free_sync_preferred_protocol"
    private const val KEY_NOTIFY_NEW = "free_sync_notify_new_servers"
    private const val KEY_TWO_COL_SERVERS = "ui_two_column_servers"
    private const val KEY_CONNECT_BTN_SCALE = "ui_connect_button_scale"
    private const val KEY_LAST_ACTIVE_DARK_THEME = "last_active_dark_theme_id"

    fun defaultSources(): List<FreeConfigSource> {
        val gitSources = CommunityConfigsAndWarp.PUBLIC_SUB_FEEDS.mapIndexed { idx, url ->
            val subNum = Regex("""sub_(\d+)\.txt""").find(url)?.groupValues?.getOrNull(1)
            val label = when {
                url.contains("/mci/", true) -> "همراه اول • لوکیشن ${subNum ?: "۱"}"
                url.contains("/mtn/", true) -> "ایرانسل • لوکیشن ${subNum ?: "۱"}"
                url.contains("jumpjumpvpn", true) -> "جامپ جامپ • فید گیت‌هاب"
                url.contains("NiREvil", true) || url.contains("vless", true) -> "فید VLESS ویژه"
                url.contains("Finland", true) -> "لوکیشن فنلاند"
                url.contains("Germany", true) -> "لوکیشن آلمان"
                url.contains("United_States", true) -> "لوکیشن آمریکا"
                url.contains("United_Kingdom", true) -> "لوکیشن انگلستان"
                url.contains("France", true) -> "لوکیشن فرانسه"
                url.contains("Canada", true) -> "لوکیشن کانادا"
                url.contains("barry-far", true) && url.contains("trojan", true) -> "فید Trojan چندپروتکل"
                url.contains("barry-far", true) && url.contains("vmess", true) -> "فید VMess چندپروتکل"
                url.contains("barry-far", true) && url.contains("ss.txt", true) -> "فید Shadowsocks"
                else -> "فید توربو چندپروتکل"
            }
            FreeConfigSource(
                id = "def_sub_$idx",
                name = label,
                url = url,
                isTelegramChannel = false,
                enabled = true,
                isCustom = false
            )
        }
        val tgSources = CommunityConfigsAndWarp.PUBLIC_TELEGRAM_CHANNELS.mapIndexed { idx, url ->
            val handle = url.substringAfterLast("/").ifBlank { "tg_$idx" }
            FreeConfigSource(
                id = "def_tg_$idx",
                name = "تلگرام زنده • @$handle",
                url = url,
                isTelegramChannel = true,
                enabled = true,
                isCustom = false
            )
        }
        return gitSources + tgSources
    }

    fun normalizeUserSourceUrl(rawInput: String): Pair<String, Boolean>? {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("@") && trimmed.length > 2) {
            val handle = trimmed.removePrefix("@").trim().replace(Regex("[^A-Za-z0-9_]"), "")
            if (handle.length < 3) return null
            return "https://t.me/s/$handle" to true
        }
        if (trimmed.startsWith("https://t.me/", ignoreCase = true) || trimmed.startsWith("http://t.me/", ignoreCase = true)) {
            val cleanPath = trimmed.substringAfter("t.me/").removePrefix("s/").trim('/')
            val handle = cleanPath.substringBefore("/").substringBefore("?")
            if (handle.isBlank()) return null
            return "https://t.me/s/$handle" to true
        }
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            return trimmed to false
        }
        return null
    }

    fun loadSources(prefs: SharedPreferences): List<FreeConfigSource> {
        val raw = prefs.getString(KEY_SOURCES_JSON, null)
        if (raw.isNullOrBlank()) {
            val defaults = defaultSources()
            prefs.edit().putInt(KEY_CATALOG_VERSION, CURRENT_CATALOG_VERSION).apply()
            return defaults
        }
        val parsed = try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").ifBlank { "src_$i" }
                    val url = obj.optString("url")
                    if (url.isBlank()) continue
                    add(
                        FreeConfigSource(
                            id = id,
                            name = obj.optString("name", url.take(36)),
                            url = url,
                            isTelegramChannel = obj.optBoolean("isTelegram", url.contains("t.me/s/", true)),
                            enabled = obj.optBoolean("enabled", true),
                            isCustom = obj.optBoolean("isCustom", false),
                            lastFetchedCount = obj.optInt("lastFetched", 0),
                            lastHealthyCount = obj.optInt("lastHealthy", 0),
                            lastError = obj.optString("lastError", "").ifBlank { null }
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
        if (parsed.isEmpty()) {
            val defaults = defaultSources()
            prefs.edit().putInt(KEY_CATALOG_VERSION, CURRENT_CATALOG_VERSION).apply()
            return defaults
        }

        // Always synchronize default source names and categories while preserving custom sources and user toggles
        val prevByUrl = parsed.associateBy { it.url }
        val customSources = parsed.filter { it.isCustom }
        val refreshedDefaults = defaultSources().map { def ->
            val prev = prevByUrl[def.url]
            if (prev != null) {
                def.copy(
                    enabled = prev.enabled,
                    lastFetchedCount = prev.lastFetchedCount,
                    lastHealthyCount = prev.lastHealthyCount,
                    lastError = prev.lastError
                )
            } else def
        }
        val merged = customSources + refreshedDefaults
        saveSources(prefs, merged)
        prefs.edit().putInt(KEY_CATALOG_VERSION, CURRENT_CATALOG_VERSION).apply()
        return merged
    }

    fun saveSources(prefs: SharedPreferences, sources: List<FreeConfigSource>) {
        val arr = JSONArray()
        sources.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("url", s.url)
                put("isTelegram", s.isTelegramChannel)
                put("enabled", s.enabled)
                put("isCustom", s.isCustom)
                put("lastFetched", s.lastFetchedCount)
                put("lastHealthy", s.lastHealthyCount)
                if (!s.lastError.isNullOrBlank()) put("lastError", s.lastError)
            })
        }
        prefs.edit().putString(KEY_SOURCES_JSON, arr.toString()).apply()
    }

    fun createCustomSource(name: String, rawUrl: String): FreeConfigSource? {
        val (normalizedUrl, isTg) = normalizeUserSourceUrl(rawUrl) ?: return null
        val displayName = name.trim().ifBlank {
            if (isTg) "@${normalizedUrl.substringAfterLast("/")}"
            else normalizedUrl.substringAfter("://").substringBefore("/").take(28)
        }
        return FreeConfigSource(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = displayName,
            url = normalizedUrl,
            isTelegramChannel = isTg,
            enabled = true,
            isCustom = true
        )
    }

    fun loadAutomationPrefs(prefs: SharedPreferences): FreeConfigAutomationPrefs {
        return FreeConfigAutomationPrefs(
            healthyOnly = prefs.getBoolean(KEY_HEALTHY_ONLY, true),
            autoConnectBest = prefs.getBoolean(KEY_AUTO_CONNECT_BEST, false),
            autoSortByPing = prefs.getBoolean(KEY_AUTO_SORT_PING, true),
            preferredCountry = prefs.getString(KEY_PREFERRED_COUNTRY, "ALL") ?: "ALL",
            preferredProtocol = prefs.getString(KEY_PREFERRED_PROTOCOL, "ALL") ?: "ALL",
            notifyNewServers = prefs.getBoolean(KEY_NOTIFY_NEW, true),
            twoColumnServers = prefs.getBoolean(KEY_TWO_COL_SERVERS, false),
            connectButtonScale = prefs.getFloat(KEY_CONNECT_BTN_SCALE, 1.0f).coerceIn(0.8f, 1.24f)
        )
    }

    fun saveAutomationPrefs(prefs: SharedPreferences, value: FreeConfigAutomationPrefs) {
        prefs.edit()
            .putBoolean(KEY_HEALTHY_ONLY, value.healthyOnly)
            .putBoolean(KEY_AUTO_CONNECT_BEST, value.autoConnectBest)
            .putBoolean(KEY_AUTO_SORT_PING, value.autoSortByPing)
            .putString(KEY_PREFERRED_COUNTRY, value.preferredCountry)
            .putString(KEY_PREFERRED_PROTOCOL, value.preferredProtocol)
            .putBoolean(KEY_NOTIFY_NEW, value.notifyNewServers)
            .putBoolean(KEY_TWO_COL_SERVERS, value.twoColumnServers)
            .putFloat(KEY_CONNECT_BTN_SCALE, value.connectButtonScale.coerceIn(0.8f, 1.24f))
            .apply()
    }

    fun getLastActiveDarkThemeId(prefs: SharedPreferences): String =
        prefs.getString(KEY_LAST_ACTIVE_DARK_THEME, "pomp_default") ?: "pomp_default"

    fun setLastActiveDarkThemeId(prefs: SharedPreferences, themeId: String) {
        if (themeId != "light_day") {
            prefs.edit().putString(KEY_LAST_ACTIVE_DARK_THEME, themeId).apply()
        }
    }
}
