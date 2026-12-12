package com.example.core

import android.content.Context
import android.util.Base64
import com.example.data.model.ServerConfig
import com.example.data.model.Subscription
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Built-in protected subscriptions ("اختصاصی اپ ۱/۲/۳ • MoeinVenom & PompNet").
 * Prevents exposing raw subscription URLs, remote server domains/IPs, or editing/exporting/deleting nodes.
 */
object ExclusiveSubscriptions {

    data class SubSpec(
        val index: Int,
        val exclusiveName: String,
        val shortTabName: String,
        val linkBadgeFa: String,
        val linkRoleFa: String,
        val maskedUrlDisplay: String,
        val url: String
    )

    const val BRAND_SUFFIX = "MoeinVenom & PompNet"
    const val PROTECTED_URL_DISPLAY = "🔒 اشتراک اختصاصی و رمزنگاری‌شده اپ"
    const val PROTECTED_HOST_DISPLAY = "🔒 اختصاصی و محافظت‌شده"

    val SPECS: List<SubSpec> = listOf(
        SubSpec(
            index = 4,
            exclusiveName = "سرور اختصاصی تانل ۱ MoeinVenom",
            shortTabName = "تانل ۱ • MoeinVenom",
            linkBadgeFa = "تانل ۱ MoeinVenom",
            linkRoleFa = "تانل ۱ اختصاصی MoeinVenom • پرسرعت و قفل‌شده",
            maskedUrlDisplay = "🔒 اشتراک اختصاصی تانل ۱ MoeinVenom (مخفی و محافظت‌شده)",
            url = "https://www.speedur.org:2096/sub/djMsMTg3NjM1NiwxNzk3MDExNjYx.6ZG7t_vnO-y8uQgu9Jx9dBwTYFD69W9A8RfNV4pYZwo"
        ),
        SubSpec(
            index = 5,
            exclusiveName = "پمپ نت محمد",
            shortTabName = "پمپ نت محمد",
            linkBadgeFa = "پمپ نت محمد",
            linkRoleFa = "اشتراک اختصاصی پمپ نت محمد • قفل و خودکار",
            maskedUrlDisplay = "🔒 اشتراک اختصاصی پمپ نت محمد (مخفی و محافظت‌شده)",
            url = "https://mohammadpompnetpanel.paroond.ir:9443/sub/djMsNTAsMTc5NzA3Mjc0MA.Bwx50rM2AbOCagaXVf3-LGnK6bEjyxodMZquS7d4t9g"
        ),
        SubSpec(
            index = 1,
            exclusiveName = "اختصاصی اپ ۱ • پکیج اصلی (لینک ۱)",
            shortTabName = "لینک ۱ • پکیج اصلی",
            linkBadgeFa = "لینک اشتراک ۱",
            linkRoleFa = "پکیج اصلی ۱ • مستقیم و Reality",
            maskedUrlDisplay = "🔒 لینک اشتراک شماره ۱ (مخفی و محافظت‌شده)",
            url = "https://panel.sorcekade.ir:2096/sub22-ahbvoltnetvpnstan-namehode-sub/djMsMjM4NiwxNzk2ODE3MTA5._naaKC8COn8xmNziLKPDVeomZYGSno2i2uJitMh7Nz8"
        ),
        SubSpec(
            index = 2,
            exclusiveName = "اختصاصی اپ ۲ • کلودفلر خام (لینک ۲)",
            shortTabName = "لینک ۲ • کلودفلر خام",
            linkBadgeFa = "لینک اشتراک ۲",
            linkRoleFa = "پکیج ۲ • کلودفلر خام (Raw)",
            maskedUrlDisplay = "🔒 لینک اشتراک شماره ۲ (کلودفلر خام • محافظت‌شده)",
            url = "https://mohammadamir.mohammadimohammad9990-7d50.workers.dev/5c79006e9c1e/sub/raw?app=xray"
        ),
        SubSpec(
            index = 3,
            exclusiveName = "اختصاصی اپ ۳ • فرگمنت ضد فیلتر (لینک ۳)",
            shortTabName = "لینک ۳ • فرگمنت",
            linkBadgeFa = "لینک اشتراک ۳",
            linkRoleFa = "پکیج ۳ • فرگمنت پیشرفته (JSON)",
            maskedUrlDisplay = "🔒 لینک اشتراک شماره ۳ (فرگمنت • محافظت‌شده)",
            url = "https://mohammadamir.mohammadimohammad9990-7d50.workers.dev/5c79006e9c1e/sub/fragment?app=xray"
        )
    )

    fun toPersianDigits(num: Int): String {
        val raw = num.toString()
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            out.append(
                when (ch) {
                    '0' -> '۰'
                    '1' -> '۱'
                    '2' -> '۲'
                    '3' -> '۳'
                    '4' -> '۴'
                    '5' -> '۵'
                    '6' -> '۶'
                    '7' -> '۷'
                    '8' -> '۸'
                    '9' -> '۹'
                    else -> ch
                }
            )
        }
        return out.toString()
    }

    fun displaySortPriority(sub: Subscription?): Int {
        return when (findSpecForSubscription(sub)?.index) {
            4 -> 0
            5 -> 1
            1 -> 2
            2 -> 3
            3 -> 4
            else -> 5
        }
    }

    fun findSpecByUrl(url: String?): SubSpec? {
        val clean = url?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        SPECS.firstOrNull { it.url.equals(clean, ignoreCase = true) }?.let { return it }
        val lower = clean.lowercase(Locale.ROOT)
        return when {
            lower.contains("speedur.org") || lower.contains("djmsmtg3mzm1ni") -> SPECS.first { it.index == 4 }
            lower.contains("mohammadpompnetpanel.paroond.ir") || lower.contains("djmsntaxnzk3mdcynzq") -> SPECS.first { it.index == 5 }
            lower.contains("sorcekade.ir") && lower.contains("ahbvoltnet") -> SPECS.first { it.index == 1 }
            lower.contains("mohammadamir.mohammadimohammad9990-7d50.workers.dev") && lower.contains("/sub/fragment") -> SPECS.first { it.index == 3 }
            lower.contains("mohammadamir.mohammadimohammad9990-7d50.workers.dev") -> SPECS.first { it.index == 2 }
            else -> null
        }
    }

    fun findSpecForSubscription(sub: Subscription?): SubSpec? {
        if (sub == null) return null
        return findSpecByUrl(sub.url)
    }

    fun findSpecForServer(server: ServerConfig?, subscriptions: List<Subscription>): SubSpec? {
        val sid = server?.subscriptionId ?: return null
        if (sid <= 0L) return null
        val sub = subscriptions.firstOrNull { it.id == sid } ?: return null
        return findSpecForSubscription(sub)
    }

    fun isProtectedUrl(url: String?): Boolean {
        val clean = url?.trim()?.lowercase(Locale.ROOT) ?: return false
        return findSpecByUrl(url) != null ||
            clean.contains("speedur.org") ||
            clean.contains("djmsmtg3mzm1ni") ||
            clean.contains("mohammadpompnetpanel.paroond.ir") ||
            clean.contains("djmsntaxnzk3mdcynzq") ||
            clean.contains("sorcekade.ir") ||
            clean.contains("mohammadamir.mohammadimohammad9990-7d50.workers.dev") ||
            clean.contains("workers.dev/5c79006e9c1e") ||
            clean.contains("msn-guard")
    }

    fun isProtectedSubscription(sub: Subscription?): Boolean = sub != null && isProtectedUrl(sub.url)

    fun protectedSubscriptionIds(subscriptions: List<Subscription>): Set<Long> =
        subscriptions.asSequence()
            .filter { isProtectedSubscription(it) }
            .map { it.id }
            .toSet()

    fun isProtectedServer(server: ServerConfig?, protectedSubIds: Set<Long>): Boolean {
        if (server == null) return false
        val sid = server.subscriptionId ?: return false
        return sid > 0L && sid in protectedSubIds
    }

    fun isProtectedServer(server: ServerConfig?, subscriptions: List<Subscription>): Boolean {
        if (server == null) return false
        val sid = server.subscriptionId ?: return false
        if (sid <= 0L) return false
        return subscriptions.any { it.id == sid && isProtectedSubscription(it) }
    }

    fun isProtectedDisplayName(name: String, subIndex: Int): Boolean {
        val expectedPrefix = when (subIndex) {
            4 -> "سرور اختصاصی تانل ۱ MoeinVenom • سرور "
            5 -> "پمپ نت محمد • سرور "
            else -> "اختصاصی اپ ${toPersianDigits(subIndex)} • سرور "
        }
        return name.contains(expectedPrefix)
    }

    fun getFallbackPayload(context: Context, subIndex: Int): String? {
        val resName = when (subIndex) {
            1 -> "exclusive_sub1_fallback"
            2 -> "exclusive_sub2_fallback"
            3 -> "exclusive_sub3_fallback"
            5 -> "exclusive_sub5_fallback"
            else -> return null
        }
        return runCatching {
            val resId = context.resources.getIdentifier(resName, "raw", context.packageName)
            if (resId == 0) return null
            context.resources.openRawResource(resId).bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }

    fun extractSafeFlagEmoji(server: ServerConfig): String {
        val isoFromUtil = NetworkDiagnosticsUtil.inferCountryCode(server.name, server.server)
        if (isoFromUtil != "INT") {
            return NetworkDiagnosticsUtil.countryFlagEmoji(isoFromUtil)
        }
        val lower = "${server.name.lowercase(Locale.ROOT)} ${server.server.lowercase(Locale.ROOT)}"
        return when {
            lower.contains("aussie") || server.name.contains("🦘") -> "🇦🇺"
            lower.contains("holland") -> "🇳🇱"
            lower.contains("britain") -> "🇬🇧"
            lower.contains("stockholm") -> "🇸🇪"
            lower.contains("turkey") || lower.contains("turkeygaming") -> "🇹🇷"
            lower.contains("serverless") -> "🛡️"
            lower.contains("smart fragment") -> "⚡"
            lower.contains("best ping") -> "🚀"
            else -> "🌐"
        }
    }

    fun sanitizeProtectedServers(subIndex: Int, rawServers: List<ServerConfig>): List<ServerConfig> {
        val subNumFa = toPersianDigits(subIndex)
        return rawServers.mapIndexed { idx, srv ->
            val flag = extractSafeFlagEmoji(srv)
            val safeName = when (subIndex) {
                4 -> "$flag سرور اختصاصی تانل ۱ MoeinVenom • سرور ${toPersianDigits(idx + 1)}"
                5 -> "$flag پمپ نت محمد • سرور ${toPersianDigits(idx + 1)}"
                else -> "$flag اختصاصی اپ $subNumFa • سرور ${toPersianDigits(idx + 1)}"
            }
            val safeWsHeaders = if (srv.protocol.equals("CUSTOM", true) && srv.wsHeaders.trim().startsWith("{")) {
                runCatching {
                    val obj = JSONObject(srv.wsHeaders)
                    obj.put("remarks", safeName)
                    obj.toString()
                }.getOrDefault(srv.wsHeaders)
            } else {
                srv.wsHeaders
            }
            srv.copy(
                name = safeName,
                wsHeaders = safeWsHeaders
            )
        }
    }

    fun pickBestDefaultServer(servers: List<ServerConfig>): ServerConfig? {
        val valid = servers.filter { V2rayConfigGenerator.validateServerConfig(it) == null }
        if (valid.isEmpty()) return null
        return valid.minWithOrNull(
            compareBy<ServerConfig>(
                { if (it.lastLatency > 0L) 0 else 1 },
                {
                    val proto = it.protocol.uppercase(Locale.ROOT)
                    val sec = it.tlsSettings.lowercase(Locale.ROOT)
                    val tr = it.transport.lowercase(Locale.ROOT)
                    when {
                        proto == "CUSTOM" -> 0
                        proto == "SHADOWSOCKS" -> 1
                        proto == "TROJAN" && sec in setOf("tls", "reality") -> 2
                        proto == "VLESS" && sec in setOf("reality", "tls") -> 3
                        proto == "HYSTERIA2" || proto == "HYSTERIA" || proto == "WIREGUARD" -> 4
                        proto == "VLESS" && tr in setOf("ws", "xhttp", "grpc") -> 5
                        else -> 6
                    }
                },
                { if (it.lastLatency > 0L) it.lastLatency else Long.MAX_VALUE }
            )
        )
    }

    fun encodeFinalmaskBase64(jsonStr: String): String =
        Base64.encodeToString(
            jsonStr.toByteArray(StandardCharsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

    fun decodeFinalmaskBase64(encoded: String): String? = runCatching {
        val bytes = Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        String(bytes, StandardCharsets.UTF_8)
    }.getOrNull()
}
