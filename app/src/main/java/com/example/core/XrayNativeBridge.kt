package com.example.core

import android.content.Context
import android.util.Base64
import android.util.Log
import go.Seq
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray
import java.io.File
import java.security.SecureRandom

/**
 * Genuine Xray-core v26 JNI bridge backed directly by official 2dust/AndroidLibXrayLite (libv2ray.aar / libgojni.so).
 */
object XrayNativeBridge {

    private const val TAG = "XrayNativeBridge"
    private const val PREF_NAME = "pompnet_xray_env"
    private const val KEY_XUDP = "xudp_base_key"

    private val lock = Any()
    private var envInitialized = false
    private var coreController: CoreController? = null

    @Volatile
    var isLoaded: Boolean = false
        private set

    @Volatile
    var hasGeoIpAvailable: Boolean = false
        private set

    @Volatile
    var hasGeoSiteAvailable: Boolean = false
        private set

    init {
        isLoaded = try {
            Libv2ray.touch()
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Libv2ray touch notice: ${t.message}")
            false
        }
    }

    /**
     * Initializes Go/Xray runtime context, copies geoip/geosite assets if needed,
     * and invokes Libv2ray.initCoreEnv. Must be called before starting core or testing delay.
     */
    fun ensureInitialized(context: Context): Boolean = synchronized(lock) {
        if (envInitialized && isLoaded) return true
        return try {
            val appCtx = context.applicationContext
            Seq.setContext(appCtx)

            val assetDir = File(appCtx.filesDir, "xray_assets").apply {
                if (!exists()) mkdirs()
            }
            copyGeoAssetsIfNeeded(appCtx, assetDir)
            hasGeoIpAvailable = File(assetDir, "geoip.dat").let { it.exists() && it.length() > 0L }
            hasGeoSiteAvailable = File(assetDir, "geosite.dat").let { it.exists() && it.length() > 0L }

            val xudpKey = getOrCreateXudpKey(appCtx)
            Libv2ray.initCoreEnv(assetDir.absolutePath, xudpKey)

            isLoaded = true
            envInitialized = true
            val ver = getVersion()
            CoreLogManager.i(
                TAG,
                "هسته رسمی Xray آماده شد: $ver (geoip=${hasGeoIpAvailable}, geosite=${hasGeoSiteAvailable})"
            )
            true
        } catch (t: Throwable) {
            isLoaded = false
            CoreLogManager.e(TAG, "خطا در مقداردهی اولیه هسته Xray: ${t.message}")
            Log.e(TAG, "ensureInitialized failed", t)
            false
        }
    }

    private fun copyGeoAssetsIfNeeded(context: Context, destDir: File) {
        val assetFiles = listOf("geoip.dat", "geosite.dat", "geoip-only-cn-private.dat")
        for (name in assetFiles) {
            val outFile = File(destDir, name)
            if (!outFile.exists() || outFile.length() == 0L) {
                try {
                    context.assets.open(name).use { input ->
                        outFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "Asset not bundled for $name (using built-in CIDR/regex rules): ${e.message}")
                }
            }
        }
    }

    private val VALID_XUDP_KEY_REGEX = Regex("^[A-Za-z0-9]{43}$")

    /**
     * Go's xray-core/common/xudp decodes xray.xudp.basekey with base64.RawURLEncoding (strictly NO '=' padding).
     * Previously generated padded keys ending in '=' caused Go to decode only 30 bytes instead of 32 bytes.
     * Enforcing a 43-char alphanumeric string guarantees exact 32-byte decoding across all Base64 variants
     * and transparently heals any stale padded key already stored in SharedPreferences.
     */
    internal fun normalizeOrGenerateXudpKey(existing: String?): String {
        if (existing != null) {
            val candidate = existing.trim().trimEnd('=')
            if (VALID_XUDP_KEY_REGEX.matches(candidate)) {
                return candidate
            }
        }
        return generateValidXudpKey()
    }

    internal fun generateValidXudpKey(): String {
        val rng = SecureRandom()
        val randomBytes = ByteArray(32)
        while (true) {
            rng.nextBytes(randomBytes)
            val candidate = Base64.encodeToString(
                randomBytes,
                Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
            )
            if (VALID_XUDP_KEY_REGEX.matches(candidate)) {
                return candidate
            }
        }
    }

    fun translateXrayError(rawMessage: String?): String {
        val msg = rawMessage?.trim().orEmpty()
        if (msg.isEmpty()) return "خطای ناشناخته در هسته Xray"
        return when {
            msg.contains("xray.xudp.basekey", ignoreCase = true) ||
                msg.contains("BaseKey must be 32 bytes", ignoreCase = true) ->
                "کلید داخلی XUDP نامعتبر بود و اکنون خودکار بازنشانی شد؛ لطفاً دوباره اتصال بزنید"
            msg.contains("vless without TLS or other encryption is prohibited", ignoreCase = true) ->
                "این کانفیگ VLESS روی IP عمومی بدون TLS/Reality یا رمزنگاری VLESS است (Xray v26 اتصال VLESS بدون رمزنگاری روی IP عمومی را نمی‌پذیرد)"
            msg.contains("failed to load geoip", ignoreCase = true) ||
                msg.contains("failed to load geosite", ignoreCase = true) ->
                "فایل مسیریابی Geo در این کانفیگ یافت نشد ($msg)"
            else -> msg
        }
    }

    private fun getOrCreateXudpKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_XUDP, null)
        val validKey = normalizeOrGenerateXudpKey(existing)
        if (validKey != existing) {
            prefs.edit().putString(KEY_XUDP, validKey).commit()
            Log.i(TAG, "Normalized/regenerated 32-byte unpadded XUDP BaseKey")
        }
        return validKey
    }

    /**
     * Starts real Xray-core instance using CoreController.startLoop(configJson, tunFd).
     */
    fun startCore(
        context: Context,
        configJson: String,
        tunFd: Int = 0,
        onStatus: ((Long, String?) -> Unit)? = null,
        onShutdownCallback: (() -> Unit)? = null
    ): Result<String> = synchronized(lock) {
        if (!ensureInitialized(context)) {
            return Result.failure(IllegalStateException("هسته بومی libgojni.so بارگذاری نشد"))
        }

        return try {
            if (coreController?.isRunning == true) {
                try {
                    coreController?.stopLoop()
                } catch (_: Throwable) {}
            }

            val callback = object : CoreCallbackHandler {
                override fun startup(): Long {
                    CoreLogManager.i(TAG, "Xray CoreController startup callback triggered")
                    return 0L
                }

                override fun shutdown(): Long {
                    CoreLogManager.i(TAG, "Xray CoreController shutdown callback triggered")
                    onShutdownCallback?.invoke()
                    return 0L
                }

                override fun onEmitStatus(p0: Long, p1: String?): Long {
                    if (!p1.isNullOrBlank()) {
                        CoreLogManager.i("XRAY-CORE", "[$p0] $p1")
                    }
                    onStatus?.invoke(p0, p1)
                    return 0L
                }
            }

            val controller = Libv2ray.newCoreController(callback)
            coreController = controller
            controller.startLoop(configJson, tunFd)

            if (!controller.isRunning) {
                Result.failure(IllegalStateException("هسته Xray پس از اجرا در وضعیت متوقف است"))
            } else {
                val ver = getVersion()
                CoreLogManager.i(TAG, "Xray-core loop active cleanly ($ver)")
                Result.success(ver)
            }
        } catch (t: Throwable) {
            val friendlyMsg = translateXrayError(t.message)
            CoreLogManager.e(TAG, "startLoop failed: $friendlyMsg (${t.message})")
            Log.e(TAG, "startLoop failed", t)
            Result.failure(Exception(friendlyMsg, t))
        }
    }

    fun stopCore(): Boolean = synchronized(lock) {
        return try {
            val controller = coreController
            if (controller != null && controller.isRunning) {
                controller.stopLoop()
            }
            coreController = null
            CoreLogManager.i(TAG, "Xray-core متوقف شد")
            true
        } catch (t: Throwable) {
            Log.w(TAG, "stopLoop warning: ${t.message}")
            coreController = null
            false
        }
    }

    fun isRunning(): Boolean {
        return try {
            coreController?.isRunning == true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Queries and resets outbound traffic deltas from active Xray CoreController.
     * Format returned by Xray: "tag,direction,value;tag,direction,value;"
     */
    fun queryOutboundStatsDelta(): Pair<Long, Long> {
        val controller = coreController ?: return 0L to 0L
        return try {
            if (!controller.isRunning) return 0L to 0L
            val raw = controller.queryAllOutboundTrafficStats()
            if (raw.isNullOrBlank()) return 0L to 0L

            var up = 0L
            var down = 0L
            raw.split(";").forEach { entry ->
                val parts = entry.trim().split(",")
                if (parts.size == 3) {
                    val tag = parts[0]
                    val direction = parts[1]
                    val value = parts[2].toLongOrNull() ?: 0L
                    if (tag != "block") {
                        when (direction.lowercase()) {
                            "uplink" -> up += value
                            "downlink" -> down += value
                        }
                    }
                }
            }
            up to down
        } catch (_: Throwable) {
            0L to 0L
        }
    }

    /**
     * Measures real end-to-end proxy delay through the currently running core instance.
     */
    fun measureActiveDelay(url: String = "https://www.gstatic.com/generate_204"): Long {
        val controller = coreController ?: return -1L
        val safeUrl = url.trim().ifBlank { "https://www.gstatic.com/generate_204" }
        return try {
            if (!controller.isRunning) return -1L
            val rtt = controller.measureDelay(safeUrl)
            if (rtt > 0) rtt else -1L
        } catch (t: Throwable) {
            CoreLogManager.w("PING-ACTIVE", "تست پینگ تونل فعال ناموفق: ${t.message}")
            Log.d(TAG, "measureDelay failed: ${t.message}")
            -1L
        }
    }

    /**
     * Measures real end-to-end proxy delay for a given Xray config JSON without starting TUN.
     */
    fun measureOutboundDelay(
        context: Context,
        configJson: String,
        url: String = "https://www.gstatic.com/generate_204"
    ): Long {
        if (!ensureInitialized(context)) return -1L
        val safeUrl = url.trim().ifBlank { "https://www.gstatic.com/generate_204" }
        return try {
            val rtt = Libv2ray.measureOutboundDelay(configJson, safeUrl)
            if (rtt > 0) rtt else -1L
        } catch (t: Throwable) {
            val friendly = translateXrayError(t.message)
            CoreLogManager.w("PING-OUTBOUND", "تست پینگ خروجی ناموفق: $friendly (${t.message})")
            Log.d(TAG, "measureOutboundDelay error: ${t.message}")
            -1L
        }
    }

    fun getVersion(): String {
        return try {
            Libv2ray.checkVersionX().ifBlank { "Xray-core v26" }
        } catch (_: Throwable) {
            "Xray-core v26 (Libv2ray)"
        }
    }
}
