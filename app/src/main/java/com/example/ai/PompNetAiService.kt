package com.example.ai

import android.util.Log
import com.example.BuildConfig
import com.example.data.model.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object PompNetAiService {

    private const val TAG = "PompNetAiService"
    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Sanitizes a configuration before sending to AI, removing all private UUIDs, passwords,
     * and exact server IP addresses to protect user privacy.
     */
    fun sanitizeConfigForAi(config: ServerConfig): String {
        return buildString {
            appendLine("Protocol: ${config.protocol}")
            appendLine("Transport: ${config.transport}")
            appendLine("Security/TLS: ${config.tlsSettings}")
            if (config.sni.isNotBlank()) appendLine("SNI: ${config.sni}")
            if (config.flow.isNotBlank()) appendLine("Flow: ${config.flow}")
            if (config.wsPath.isNotBlank()) appendLine("WebSocket Path: (configured)")
            if (config.grpcServiceName.isNotBlank()) appendLine("gRPC Service: (configured)")
            if (config.publicKey.isNotBlank()) appendLine("Reality Public Key: (configured)")
            appendLine("Server Host: [Hidden for Privacy]")
            appendLine("UUID/Password: [Hidden for Privacy]")
        }
    }

    suspend fun askAi(prompt: String, sanitizedContext: String? = null): String = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            ""
        }

        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext getOfflineAiResponse(prompt)
        }

        val fullPrompt = buildString {
            append("You are PompNet AI, an intelligent cybersecurity and V2Ray/Xray proxy assistant for MR:pomp Net Mohammad V2rayng (PompNet). ")
            append("You answer concisely and helpfully in Persian (Farsi) or English depending on the question. ")
            append("Help the user with VLESS, VMess, Reality, TLS, WebSocket, gRPC, DNS, and VPN troubleshooting. ")
            if (!sanitizedContext.isNullOrBlank()) {
                append("\nSanitized Server Context (Credentials removed for privacy):\n")
                append(sanitizedContext)
            }
            append("\nUser Question: ")
            append(prompt)
        }

        try {
            val root = JSONObject()
            val contents = JSONArray()
            val contentObj = JSONObject()
            val parts = JSONArray()
            val partObj = JSONObject().apply {
                put("text", fullPrompt)
            }
            parts.put(partObj)
            contentObj.put("parts", parts)
            contents.put(contentObj)
            root.put("contents", contents)

            val url = "$BASE_URL/$MODEL_NAME:generateContent?key=$apiKey"
            val requestBody = root.toString().toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    Log.e(TAG, "Gemini API error ${response.code}: $bodyStr")
                    return@withContext getOfflineAiResponse(prompt)
                }

                val jsonResponse = JSONObject(bodyStr)
                val candidates = jsonResponse.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val first = candidates.getJSONObject(0)
                    val content = first.optJSONObject("content")
                    val responseParts = content?.optJSONArray("parts")
                    if (responseParts != null && responseParts.length() > 0) {
                        return@withContext responseParts.getJSONObject(0).optString("text", "پاسخی دریافت نشد.")
                    }
                }
                getOfflineAiResponse(prompt)
            }
        } catch (e: Exception) {
            Log.e(TAG, "AI request failed", e)
            getOfflineAiResponse(prompt)
        }
    }

    private fun getOfflineAiResponse(query: String): String {
        val lower = query.lowercase()
        return when {
            lower.contains("vless") -> """
                📘 پروتکل VLESS:
                پروتکل VLESS یک پروتکل انتقال فوق‌العاده سبک و پرسرعت برای Xray است. بر خلاف VMess، در VLESS هیچ رمزنگاری مضاعفی به ترافیک تحمیل نمی‌شود و بار پردازشی به شدت کاهش می‌یابد. امنیت آن کاملاً متکی بر لایه TLS یا Reality است. به همین دلیل دارای پینگ کمتر و سرعت بالاتر نسبت به VMess است.
            """.trimIndent()

            lower.contains("vmess") -> """
                📗 پروتکل VMess:
                پروتکل سنتی و پایدار V2Ray بر پایه رمزنگاری خودکار. مناسب برای زمان‌هایی که TLS در دسترس نیست، اما به دلیل سربار رمزنگاری و محاسبات داخلی، نسبت به VLESS منابع بیشتری از CPU مصرف می‌کند.
            """.trimIndent()

            lower.contains("reality") -> """
                ⚡ فناوری Reality:
                شاهکار جدید Xray-core برای عبور از فیلترینگ پیشرفته (GFW/DPI). با Reality دیگر نیازی به خرید دامنه یا گواهی TLS ندارید؛ ترافیک شما پشت گواهی TLS یک وبسایت معتبر خارجی (مانند مایکروسافت یا اپل) استتار می‌شود و سیستم فیلترینگ قادر به تشخیص یا قطع آن بدون بلاک کردن کل آن سرویس نخواهد بود.
            """.trimIndent()

            lower.contains("grpc") || lower.contains("websocket") || lower.contains("ws") -> """
                🌐 مقایسه WebSocket و gRPC:
                - WebSocket (WS): قابلیت عبور عالی از پشت CDN (مانند Cloudflare) با هدرهای HTTP. برای شرایط فیلترینگ شدید بسیار مقاوم است.
                - gRPC: مالتی‌پلکسینگ واقعی با تاخیر بسیار کمتر و مصرف پهنای‌باند بهینه‌تر بر پایه HTTP/2. برای ارتباطات مستقیم و پرسرعت ایده‌آل است.
            """.trimIndent()

            lower.contains("dns") -> """
                🛡 تنظیمات DNS در PompNet:
                برای جلوگیری از نشت DNS (DNS Leak) و دستکاری پاسخ‌های دامنه‌ها توسط اپراتور، PompNet ترافیک DNS را از طریق سرورهای ایمن 1.1.1.1 (Cloudflare) و 8.8.8.8 (Google) مسیریابی می‌کند. در صورت عدم دسترسی به برخی سایت‌ها، می‌توانید DNS را در بخش تنظیمات تغییر دهید.
            """.trimIndent()

            lower.contains("error") || lower.contains("خطا") || lower.contains("وصل") || lower.contains("قطع") -> """
                🔧 راهنمای عیب‌یابی اتصال VPN:
                ۱. تست پینگ (Latency): بررسی کنید که مقدار پینگ بر حسب میلی‌ثانیه عددی مثبت باشد. در صورتی که منفی یا تایم‌اوت است، آی‌پی سرور مسدود یا خاموش است.
                ۲. زمان سیستم (System Clock): عدم همگامی ساعت گوشی با زمان جهانی (حتی در حد ۱ دقیقه) مانع برقراری ترافیک VMess و Reality می‌شود.
                ۳. بررسی SNI / دامنه استتار: مطمئن شوید دامنه SNI فیلتر نباشد.
                ۴. تغییر پروتکل: اگر پورت‌های TCP بلاک هستند، کانفیگ‌های بر پایه WebSocket یا پورت‌های 443 را امتحان کنید.
            """.trimIndent()

            else -> """
                🛠️ راهنمای فنی پمپ‌نت:
                آماده پاسخ‌گویی به سوالات شما درباره پروتکل‌های VLESS، VMess، Trojan، Reality، شیوه‌های حمل نقل WebSocket و gRPC، بهینه‌سازی تاخیر و پینگ، و رفع خطاهای اتصال VPN.
                
                (نکته امنیتی: کلیدهای خصوصی، UUID و آدرس سرورهای شما به صورت محرمانه روی دستگاه نگهداری می‌شوند.)
            """.trimIndent()
        }
    }
}
