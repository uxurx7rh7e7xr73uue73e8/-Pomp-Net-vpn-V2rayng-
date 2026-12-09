package com.example.core

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.ServerConfig
import com.example.vpn.LatencyTester
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ExitIpInfo(
    val ip: String = "",
    val countryName: String = "",
    val countryCode: String = "",
    val city: String = "",
    val isp: String = "",
    val routedViaTunnel: Boolean = false,
    val checkedAtMs: Long = 0L,
    val errorMessage: String? = null
)

data class ServiceProbeResult(
    val id: String,
    val label: String,
    val url: String,
    val latencyMs: Long, // > 0 reachable, <= 0 failed/timeout
    val httpCode: Int = 0,
    val viaTunnel: Boolean = false
)

data class CleanIpScanResult(
    val ip: String,
    val latencyMs: Long
)

/**
 * Real HTTP exit IP, Geo-location, Global Service Reachability, and Clean Cloudflare IP prober.
 * When VPN is connected, routes HTTP probes through the local Xray SOCKS5 proxy so the user sees
 * authentic VPN exit IP, real service RTT (YouTube, Telegram, Google, Cloudflare, GitHub), and ISP.
 */
object NetworkDiagnosticsUtil {

    private val baseClient = OkHttpClient.Builder()
        .dns(IranResilientDns)
        .build()

    private val geoLookupClient by lazy {
        baseClient.newBuilder()
            .connectTimeout(2500L, TimeUnit.MILLISECONDS)
            .readTimeout(2500L, TimeUnit.MILLISECONDS)
            .build()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val geoDispatcher = Dispatchers.IO.limitedParallelism(4)

    private val geoHostCache = ConcurrentHashMap<String, String>()
    private val geoPendingHosts = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var geoPrefs: SharedPreferences? = null

    private val _geoCacheVersion = MutableStateFlow(0)
    val geoCacheVersion: StateFlow<Int> = _geoCacheVersion.asStateFlow()

    fun initGeoCache(context: Context) {
        if (geoPrefs != null) return
        val prefs = context.applicationContext.getSharedPreferences("pomp_geo_cache", Context.MODE_PRIVATE)
        geoPrefs = prefs
        val entries = prefs.all
        var loaded = 0
        for ((k, v) in entries) {
            val iso = (v as? String)?.trim()?.uppercase()
            if (k.isNotBlank() && iso != null && iso.length == 2 && iso.all { it in 'A'..'Z' }) {
                geoHostCache[k.lowercase()] = iso
                loaded++
            }
        }
        if (loaded > 0) {
            _geoCacheVersion.value = _geoCacheVersion.value + 1
        }
    }

    fun cacheHostCountry(host: String, isoCode: String) {
        val cleanHost = normalizeGeoHost(host)
        val cleanIso = isoCode.trim().uppercase()
        if (cleanHost.isBlank() || cleanIso.length != 2 || cleanIso.any { it !in 'A'..'Z' }) return
        val prev = geoHostCache.put(cleanHost, cleanIso)
        if (prev != cleanIso) {
            geoPrefs?.edit()?.putString(cleanHost, cleanIso)?.apply()
            _geoCacheVersion.value = _geoCacheVersion.value + 1
        }
    }

    fun getCachedCountryCode(host: String): String? {
        val cleanHost = normalizeGeoHost(host)
        return if (cleanHost.isBlank()) null else geoHostCache[cleanHost]
    }

    private fun normalizeGeoHost(host: String): String =
        host.trim().removePrefix("[").removeSuffix("]").lowercase()

    private fun isPrivateOrInvalidHost(host: String): Boolean {
        if (host.isBlank() || host == "localhost" || host == "0.0.0.0" || host == "::1") return true
        if (host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.")) return true
        if (host.startsWith("172.")) {
            val second = host.removePrefix("172.").substringBefore('.').toIntOrNull()
            if (second != null && second in 16..31) return true
        }
        return false
    }

    /**
     * Resolves genuine GeoIP country ISO codes for any server list whose country cannot be determined
     * immediately from remark/domain text. Uses bounded IO concurrency + persistent cache so UI stays 60fps.
     */
    suspend fun resolveServersGeoLocations(servers: List<ServerConfig>) {
        if (servers.isEmpty()) return
        val pending = servers
            .mapNotNull { srv ->
                val cleanHost = normalizeGeoHost(srv.server)
                if (cleanHost.isBlank() || isPrivateOrInvalidHost(cleanHost)) return@mapNotNull null
                // Already resolved via text/TLD or cached? Skip network!
                val alreadyInferred = inferCountryCodeWithoutGeoCache(srv.name, cleanHost)
                if (alreadyInferred != "INT" || geoHostCache.containsKey(cleanHost)) {
                    return@mapNotNull null
                }
                if (!geoPendingHosts.add(cleanHost)) return@mapNotNull null
                cleanHost
            }
            .distinct()
            .take(36)

        if (pending.isEmpty()) return

        withContext(geoDispatcher) {
            try {
                var discovered = 0
                coroutineScope {
                    pending.map { host ->
                        async {
                            try {
                                val resolvedIso = fetchGeoIsoForHost(host)
                                if (resolvedIso != null) {
                                    geoHostCache[host] = resolvedIso
                                    geoPrefs?.edit()?.putString(host, resolvedIso)?.apply()
                                    discovered++
                                }
                            } finally {
                                geoPendingHosts.remove(host)
                            }
                        }
                    }.awaitAll()
                }
                if (discovered > 0) {
                    _geoCacheVersion.value = _geoCacheVersion.value + 1
                }
            } finally {
                pending.forEach { geoPendingHosts.remove(it) }
            }
        }
    }

    private fun fetchGeoIsoForHost(cleanHost: String): String? {
        val targetIp = runCatching {
            val addr = InetAddress.getByName(cleanHost)
            val ip = addr.hostAddress?.trim().orEmpty()
            if (ip.isBlank() || isPrivateOrInvalidHost(ip.lowercase())) null else ip
        }.getOrNull() ?: return null

        // 1. ipwho.is/<ip>
        runCatching {
            val req = Request.Builder()
                .url("https://ipwho.is/$targetIp?fields=success,country_code")
                .header("Accept", "application/json")
                .build()
            geoLookupClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    if (json.optBoolean("success", true)) {
                        val code = json.optString("country_code", "").trim().uppercase()
                        if (code.length == 2 && code.all { it in 'A'..'Z' }) return code
                    }
                }
            }
        }

        // 2. ipinfo.io/<ip>/json
        runCatching {
            val req = Request.Builder()
                .url("https://ipinfo.io/$targetIp/json")
                .header("Accept", "application/json")
                .build()
            geoLookupClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val code = json.optString("country", "").trim().uppercase()
                    if (code.length == 2 && code.all { it in 'A'..'Z' }) return code
                }
            }
        }

        // 3. ip-api.com fallback
        runCatching {
            val req = Request.Builder()
                .url("http://ip-api.com/json/$targetIp?fields=status,countryCode")
                .header("Accept", "application/json")
                .build()
            geoLookupClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val json = JSONObject(resp.body?.string().orEmpty())
                    if (json.optString("status") == "success") {
                        val code = json.optString("countryCode", "").trim().uppercase()
                        if (code.length == 2 && code.all { it in 'A'..'Z' }) return code
                    }
                }
            }
        }

        return null
    }

    private val CLOUDFLARE_ANYCAST_CANDIDATES = listOf(
        "162.159.192.1",
        "162.159.193.10",
        "188.114.96.1",
        "188.114.97.3",
        "104.16.12.18",
        "104.21.55.229",
        "172.67.74.2",
        "162.159.135.42"
    )

    private val SERVICE_TARGETS = listOf(
        Triple("youtube", "YouTube", "https://www.youtube.com/generate_204"),
        Triple("telegram", "Telegram", "https://telegram.org/"),
        Triple("google", "Google", "https://www.gstatic.com/generate_204"),
        Triple("cloudflare", "Cloudflare", "https://cp.cloudflare.com/generate_204"),
        Triple("github", "GitHub", "https://api.github.com/")
    )

    suspend fun fetchExitIpInfo(
        useLocalSocksProxy: Boolean,
        socksPort: Int
    ): ExitIpInfo = withContext(Dispatchers.IO) {
        val client = buildOkHttpClient(useLocalSocksProxy, socksPort, timeoutSec = 7L)

        // Try ipwho.is first (rich JSON without auth key), fallback to ipinfo.io
        val primary = tryParseEndpoint(client, "https://ipwho.is/", useLocalSocksProxy)
        if (primary != null && primary.ip.isNotBlank()) return@withContext primary

        val fallback = tryParseIpInfo(client, "https://ipinfo.io/json", useLocalSocksProxy)
        if (fallback != null && fallback.ip.isNotBlank()) return@withContext fallback

        ExitIpInfo(
            routedViaTunnel = useLocalSocksProxy,
            checkedAtMs = System.currentTimeMillis(),
            errorMessage = "دریافت اطلاعات IP عمومی ناموفق بود (تایم‌اوت شبکه)"
        )
    }

    /**
     * Benchmarks genuine HTTPS reachability & RTT in milliseconds for major global services.
     * Uses local SOCKS5 proxy when tunnel is active.
     */
    suspend fun probeGlobalServices(
        useLocalSocksProxy: Boolean,
        socksPort: Int
    ): List<ServiceProbeResult> = withContext(Dispatchers.IO) {
        val client = buildOkHttpClient(useLocalSocksProxy, socksPort, timeoutSec = 5L)
        coroutineScope {
            SERVICE_TARGETS.map { (id, label, url) ->
                async {
                    val t0 = System.currentTimeMillis()
                    runCatching {
                        val req = Request.Builder()
                            .url(url)
                            .head()
                            .header("User-Agent", "PompNet-Monitor/26")
                            .build()
                        client.newCall(req).execute().use { resp ->
                            val rtt = (System.currentTimeMillis() - t0).coerceAtLeast(1L)
                            ServiceProbeResult(
                                id = id,
                                label = label,
                                url = url,
                                latencyMs = if (resp.code in 200..399) rtt else -1L,
                                httpCode = resp.code,
                                viaTunnel = useLocalSocksProxy
                            )
                        }
                    }.getOrElse {
                        ServiceProbeResult(
                            id = id,
                            label = label,
                            url = url,
                            latencyMs = -1L,
                            httpCode = 0,
                            viaTunnel = useLocalSocksProxy
                        )
                    }
                }
            }.awaitAll()
        }
    }

    /**
     * Scans curated Cloudflare Anycast IPv4 addresses over TLS port 443 concurrently and returns
     * sorted genuine lowest-ping reachable IPs.
     */
    suspend fun probeCleanCloudflareIps(timeoutMs: Int = 1400): List<CleanIpScanResult> =
        withContext(Dispatchers.IO) {
            coroutineScope {
                CLOUDFLARE_ANYCAST_CANDIDATES.map { ip ->
                    async {
                        val ms = LatencyTester.testLatency(ip, 443, timeoutMs = timeoutMs)
                        CleanIpScanResult(ip = ip, latencyMs = ms)
                    }
                }.awaitAll()
            }.sortedWith(
                compareBy<CleanIpScanResult> { if (it.latencyMs > 0L) 0 else 1 }
                    .thenBy { if (it.latencyMs > 0L) it.latencyMs else Long.MAX_VALUE }
            )
        }

    private fun buildOkHttpClient(
        useLocalSocksProxy: Boolean,
        socksPort: Int,
        timeoutSec: Long
    ): OkHttpClient {
        val builder = baseClient.newBuilder()
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(timeoutSec, TimeUnit.SECONDS)
        if (useLocalSocksProxy && socksPort in 1024..65535) {
            builder.proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", socksPort)))
        }
        return builder.build()
    }

    private fun tryParseEndpoint(client: OkHttpClient, url: String, viaTunnel: Boolean): ExitIpInfo? =
        runCatching {
            val req = Request.Builder().url(url).header("Accept", "application/json").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val json = JSONObject(body)
                if (json.has("success") && !json.optBoolean("success", true)) return null
                val conn = json.optJSONObject("connection")
                ExitIpInfo(
                    ip = json.optString("ip", ""),
                    countryName = json.optString("country", ""),
                    countryCode = json.optString("country_code", ""),
                    city = json.optString("city", ""),
                    isp = conn?.optString("isp", "")?.ifBlank { conn.optString("org", "") }
                        ?: json.optString("org", ""),
                    routedViaTunnel = viaTunnel,
                    checkedAtMs = System.currentTimeMillis()
                )
            }
        }.getOrNull()

    private fun tryParseIpInfo(client: OkHttpClient, url: String, viaTunnel: Boolean): ExitIpInfo? =
        runCatching {
            val req = Request.Builder().url(url).header("Accept", "application/json").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val json = JSONObject(body)
                ExitIpInfo(
                    ip = json.optString("ip", ""),
                    countryName = json.optString("country", ""),
                    countryCode = json.optString("country", ""),
                    city = json.optString("city", ""),
                    isp = json.optString("org", ""),
                    routedViaTunnel = viaTunnel,
                    checkedAtMs = System.currentTimeMillis()
                )
            }
        }.getOrNull()

    fun countryFlagEmoji(countryCode: String): String {
        val code = countryCode.trim().uppercase()
        if (code.length != 2 || code.any { it !in 'A'..'Z' }) return "🌐"
        val first = Character.codePointAt(code, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(code, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    /**
     * Reads real non-loopback IPv4 interfaces on the Android device (Wi-Fi / Hotspot / Ethernet)
     * so Windows/macOS/Linux PCs on the same network can route through Xray LAN proxy ports.
     */
    fun getLocalLanIpv4Addresses(): List<String> {
        return try {
            val ips = mutableListOf<String>()
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is java.net.Inet4Address && !addr.isLoopbackAddress) {
                        val host = addr.hostAddress?.trim().orEmpty()
                        // Exclude TUN virtual point-to-point subnet 10.10.10.x
                        if (host.isNotBlank() && !host.startsWith("10.10.10.")) {
                            ips.add(host)
                        }
                    }
                }
            }
            ips.distinct()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private val COUNTRY_KEYWORDS: List<Pair<String, List<String>>> = listOf(
        "US" to listOf("united states", "usa", "america", "new york", "dallas", "chicago", "los angeles", "miami", "seattle", "ashburn", "silicon", "fremont", "san jose", "atlanta", "buffalo", "phoenix", "denver", "virginia", "california", "texas", "nyc", "lax", "sjc", "iad", "ewr", "dfw", "ord", "mia", "us-", "-us", "[us]", "(us)", "_us", "us_", "آمریکا", "امریکا", "ایالات متحده", "نیویورک"),
        "DE" to listOf("germany", "deutsch", "frankfurt", "berlin", "munich", "nuremberg", "falkenstein", "hetzner", "fra-", "de-", "-de", "[de]", "(de)", "_de", "آلمان", "فرانکفورت"),
        "NL" to listOf("netherlands", "holland", "amsterdam", "rotterdam", "ams-", "nl-", "-nl", "[nl]", "(nl)", "_nl", "هلند", "آمستردام"),
        "FI" to listOf("finland", "helsinki", "fi-", "-fi", "[fi]", "(fi)", "_fi", "فنلاند", "هلسینکی"),
        "GB" to listOf("united kingdom", "britain", "england", "london", "manchester", "lhr-", "uk-", "-uk", "gb-", "-gb", "[uk]", "[gb]", "(gb)", "(uk)", "انگلستان", "انگلیس", "لندن"),
        "FR" to listOf("france", "paris", "marseille", "strasbourg", "gravelines", "ovh", "cdg-", "fr-", "-fr", "[fr]", "(fr)", "فرانسه", "پاریس"),
        "TR" to listOf("turkey", "turkiye", "istanbul", "ankara", "izmir", "ist-", "tr-", "-tr", "[tr]", "(tr)", "ترکیه", "استانبول"),
        "SG" to listOf("singapore", "sin-", "sg-", "-sg", "[sg]", "(sg)", "سنگاپور"),
        "JP" to listOf("japan", "tokyo", "osaka", "nrt-", "jp-", "-jp", "[jp]", "(jp)", "ژاپن", "توکیو"),
        "CA" to listOf("canada", "toronto", "montreal", "vancouver", "yyz-", "ca-", "-ca", "[ca]", "(ca)", "کانادا", "تورنتو"),
        "CH" to listOf("switzerland", "zurich", "geneva", "zrh-", "ch-", "-ch", "[ch]", "(ch)", "سوئیس", "زوریخ"),
        "SE" to listOf("sweden", "stockholm", "arn-", "se-", "-se", "[se]", "(se)", "سوئد", "استکهلم"),
        "PL" to listOf("poland", "warsaw", "krakow", "waw-", "pl-", "-pl", "[pl]", "(pl)", "لهستان"),
        "AE" to listOf("emirates", "dubai", "abudhabi", "uae", "dxb", "ae-", "-ae", "[ae]", "(ae)", "امارات", "دبی"),
        "RU" to listOf("russia", "moscow", "spb", "petersburg", "ru-", "-ru", "[ru]", "(ru)", "روسیه", "مسکو"),
        "AT" to listOf("austria", "vienna", "vie-", "at-", "-at", "[at]", "(at)", "اتریش", "وین"),
        "BE" to listOf("belgium", "brussels", "be-", "-be", "[be]", "(be)", "بلژیک"),
        "ES" to listOf("spain", "madrid", "barcelona", "es-", "-es", "[es]", "(es)", "اسپانیا", "مادرید"),
        "IT" to listOf("italy", "milan", "rome", "milano", "it-", "-it", "[it]", "(it)", "ایتالیا"),
        "IE" to listOf("ireland", "dublin", "ie-", "-ie", "[ie]", "(ie)", "ایرلند"),
        "NO" to listOf("norway", "oslo", "no-", "-no", "[no]", "(no)", "نروژ"),
        "DK" to listOf("denmark", "copenhagen", "dk-", "-dk", "[dk]", "(dk)", "دانمارک"),
        "CZ" to listOf("czech", "prague", "cz-", "-cz", "[cz]", "(cz)", "چک"),
        "HU" to listOf("hungary", "budapest", "hu-", "-hu", "[hu]", "(hu)", "مجارستان"),
        "RO" to listOf("romania", "bucharest", "ro-", "-ro", "[ro]", "(ro)", "رومانی"),
        "BG" to listOf("bulgaria", "sofia", "bg-", "-bg", "[bg]", "(bg)", "بلغارستان"),
        "UA" to listOf("ukraine", "kyiv", "kiev", "ua-", "-ua", "[ua]", "(ua)", "اوکراین"),
        "MD" to listOf("moldova", "chisinau", "md-", "-md", "[md]", "(md)", "مولداوی"),
        "EE" to listOf("estonia", "tallinn", "ee-", "-ee", "[ee]", "(ee)", "استونی"),
        "LV" to listOf("latvia", "riga", "lv-", "-lv", "[lv]", "(lv)", "لتونی"),
        "LT" to listOf("lithuania", "vilnius", "lt-", "-lt", "[lt]", "(lt)", "لیتوانی"),
        "LU" to listOf("luxembourg", "lu-", "-lu", "[lu]", "(lu)", "لوکزامبورگ"),
        "KR" to listOf("korea", "seoul", "icn", "kr-", "-kr", "[kr]", "(kr)", "کره"),
        "HK" to listOf("hong kong", "hongkong", "hkg", "hk-", "-hk", "[hk]", "(hk)", "هنگ کنگ"),
        "TW" to listOf("taiwan", "taipei", "tpe", "tw-", "-tw", "[tw]", "(tw)", "تایوان"),
        "IN" to listOf("india", "mumbai", "delhi", "bangalore", "in-", "-in", "[in]", "(in)", "هند"),
        "AU" to listOf("australia", "sydney", "melbourne", "au-", "-au", "[au]", "(au)", "استرالیا"),
        "BR" to listOf("brazil", "sao paulo", "br-", "-br", "[br]", "(br)", "برزیل"),
        "GE" to listOf("georgia", "tbilisi", "ge-", "-ge", "[ge]", "(ge)", "گرجستان"),
        "AM" to listOf("armenia", "yerevan", "am-", "-am", "[am]", "(am)", "ارمنستان"),
        "KZ" to listOf("kazakhstan", "almaty", "kz-", "-kz", "[kz]", "(kz)", "قزاقستان"),
        "IL" to listOf("israel", "tel aviv", "il-", "-il", "[il]", "(il)"),
        "IQ" to listOf("iraq", "baghdad", "erbil", "iq-", "-iq", "[iq]", "(iq)", "عراق")
    )

    private fun extractLeadingOrAnyFlagIso(serverName: String): String? {
        var idx = 0
        while (idx < serverName.length) {
            val cp1 = serverName.codePointAt(idx)
            val charCount1 = Character.charCount(cp1)
            if (cp1 in 0x1F1E6..0x1F1FF && idx + charCount1 < serverName.length) {
                val cp2 = serverName.codePointAt(idx + charCount1)
                if (cp2 in 0x1F1E6..0x1F1FF) {
                    val c1 = ('A'.code + (cp1 - 0x1F1E6)).toChar()
                    val c2 = ('A'.code + (cp2 - 0x1F1E6)).toChar()
                    return "$c1$c2"
                }
            }
            idx += charCount1
        }
        return null
    }

    private fun inferCountryCodeWithoutGeoCache(serverName: String, host: String): String {
        // 1. Check for genuine Unicode Regional Indicator Pair flag inside server name
        extractLeadingOrAnyFlagIso(serverName)?.let { return it }

        // 2. Match explicit city / country / datacenter labels & ISO tokens
        val combined = "${serverName.lowercase()} ${host.lowercase()}"
        for ((iso, keywords) in COUNTRY_KEYWORDS) {
            if (keywords.any { combined.contains(it) }) {
                return iso
            }
        }

        // 3. Match ccTLD if host is domain name (e.g. .de, .nl, .fi, .fr, .uk, .us)
        val tld = normalizeGeoHost(host).substringAfterLast('.', "")
        val ccTlds = setOf(
            "de", "nl", "fi", "us", "uk", "fr", "tr", "sg", "jp", "ca", "ch", "se", "pl", "ae", "ru",
            "at", "be", "es", "it", "ie", "no", "dk", "cz", "hu", "ro", "bg", "ua", "md", "ee", "lv",
            "lt", "lu", "kr", "hk", "tw", "in", "au", "br", "ge", "am", "kz", "iq"
        )
        if (tld in ccTlds) {
            return if (tld == "uk") "GB" else tld.uppercase()
        }
        return "INT"
    }

    /**
     * Infers ISO 3166-1 alpha-2 country code from genuine server remark flag emojis,
     * datacenter city/country tokens, ccTLD suffixes, or genuine asynchronous GeoIP lookup cache.
     * Returns "INT" only when truly unknown.
     */
    fun inferCountryCode(serverName: String, host: String): String {
        val textMatch = inferCountryCodeWithoutGeoCache(serverName, host)
        if (textMatch != "INT") return textMatch

        val cached = geoHostCache[normalizeGeoHost(host)]
        if (cached != null) return cached

        return "INT"
    }

    fun startsWithFlagEmoji(text: String): Boolean {
        val trimmed = text.trimStart()
        if (trimmed.isEmpty()) return false
        val cp1 = trimmed.codePointAt(0)
        val count1 = Character.charCount(cp1)
        if (cp1 !in 0x1F1E6..0x1F1FF || count1 >= trimmed.length) return false
        val cp2 = trimmed.codePointAt(count1)
        return cp2 in 0x1F1E6..0x1F1FF
    }

    fun formatServerNameWithFlag(name: String, host: String): String {
        val iso = inferCountryCode(name, host)
        val flag = if (iso == "INT") "🌐" else countryFlagEmoji(iso)
        return if (startsWithFlagEmoji(name)) name.trimStart() else "$flag $name"
    }

    fun resolveFlagAndCountryFa(name: String, host: String): Pair<String, String> {
        val iso = inferCountryCode(name, host)
        val flag = if (iso == "INT") "🌐" else countryFlagEmoji(iso)
        return flag to countryDisplayNameFa(iso)
    }

    fun countryDisplayNameFa(code: String): String = when (code.uppercase()) {
        "US" -> "آمریکا"
        "DE" -> "آلمان"
        "NL" -> "هلند"
        "FI" -> "فنلاند"
        "GB", "UK" -> "انگلستان"
        "FR" -> "فرانسه"
        "TR" -> "ترکیه"
        "SG" -> "سنگاپور"
        "JP" -> "ژاپن"
        "CA" -> "کانادا"
        "CH" -> "سوئیس"
        "SE" -> "سوئد"
        "PL" -> "لهستان"
        "AE" -> "امارات"
        "RU" -> "روسیه"
        "AT" -> "اتریش"
        "BE" -> "بلژیک"
        "ES" -> "اسپانیا"
        "IT" -> "ایتالیا"
        "IE" -> "ایرلند"
        "NO" -> "نروژ"
        "DK" -> "دانمارک"
        "CZ" -> "چک"
        "HU" -> "مجارستان"
        "RO" -> "رومانی"
        "BG" -> "بلغارستان"
        "UA" -> "اوکراین"
        "MD" -> "مولداوی"
        "EE" -> "استونی"
        "LV" -> "لتونی"
        "LT" -> "لیتوانی"
        "LU" -> "لوکزامبورگ"
        "KR" -> "کره جنوبی"
        "HK" -> "هنگ‌کنگ"
        "TW" -> "تایوان"
        "IN" -> "هند"
        "AU" -> "استرالیا"
        "BR" -> "برزیل"
        "GE" -> "گرجستان"
        "AM" -> "ارمنستان"
        "KZ" -> "قزاقستان"
        "IL" -> "اسرائیل"
        "IQ" -> "عراق"
        else -> "بین‌الملل"
    }
}
