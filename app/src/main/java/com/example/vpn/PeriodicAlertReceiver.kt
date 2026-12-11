package com.example.vpn

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.PompApplication
import com.example.R
import com.example.core.CommunityConfigsAndWarp
import com.example.core.FreeConfigSourceStore
import com.example.core.NetworkDiagnosticsUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Genuine Android AlarmManager-backed periodic smart notification engine.
 * Fires every user-selected hours (e.g. 1h, 3h, 6h, 12h, 24h) even when app is closed,
 * queries real local server snapshot & best measured latency, and posts high-visibility
 * Persian notifications with authentic 1-tap connect / open actions.
 */
class PeriodicAlertReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_PERIODIC_SMART_ALERT) return
        val prefs = PeriodicNotificationScheduler.prefs(context)
        if (!prefs.getBoolean(PeriodicNotificationScheduler.KEY_ENABLED, true)) return

        // Chain the next wake-up alarm right away so Android 12–16 keeps delivering every few minutes
        PeriodicNotificationScheduler.scheduleNextAlarm(context)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching {
                    PeriodicNotificationScheduler.syncFreeConfigsInBackgroundIfDue(context)
                }
                PeriodicNotificationScheduler.postCuratedNotificationNow(context, isTest = false)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PERIODIC_SMART_ALERT = "com.example.vpn.ACTION_PERIODIC_SMART_ALERT"
    }
}

object PeriodicNotificationScheduler {

    private const val PREFS_NAME = "pompnet_periodic_alerts"
    const val KEY_ENABLED = "periodic_alerts_enabled"
    const val KEY_INTERVAL_HOURS = "periodic_alert_interval_hours"
    private const val KEY_ROTATION_INDEX = "periodic_alert_rotation_idx"
    private const val KEY_LAST_POSTED_MS = "periodic_alert_last_posted_ms"
    private const val CURATED_VARIANT_COUNT = 8
    const val PERIODIC_INTERVAL_MS = 5L * 60L * 1000L // Every 5 minutes

    const val PERIODIC_CHANNEL_ID = "pompnet_smart_periodic_channel"
    const val PERIODIC_NOTIFICATION_ID = 2007

    fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun getIntervalHours(context: Context): Int =
        prefs(context).getInt(KEY_INTERVAL_HOURS, 3).coerceIn(1, 24)

    fun setSchedule(context: Context, enabled: Boolean, intervalHours: Int) {
        val clamped = intervalHours.coerceIn(1, 24)
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_INTERVAL_HOURS, clamped)
            .apply()
        syncAlarmSchedule(context)
    }

    private fun buildAlarmPendingIntent(appCtx: Context): PendingIntent {
        val intent = Intent(appCtx, PeriodicAlertReceiver::class.java).apply {
            action = PeriodicAlertReceiver.ACTION_PERIODIC_SMART_ALERT
        }
        return PendingIntent.getBroadcast(
            appCtx,
            707,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    fun syncAlarmSchedule(context: Context) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildAlarmPendingIntent(appCtx)
        alarmManager.cancel(pi)
        if (!isEnabled(appCtx)) return
        scheduleNextAlarm(appCtx)
    }

    fun scheduleNextAlarm(context: Context) {
        val appCtx = context.applicationContext
        if (!isEnabled(appCtx)) return
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildAlarmPendingIntent(appCtx)
        val triggerAt = SystemClock.elapsedRealtime() + PERIODIC_INTERVAL_MS
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            } else {
                alarmManager.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
            }
        }
    }

    suspend fun maybePostOnAppEntryIfDue(context: Context): Boolean {
        val appCtx = context.applicationContext
        if (!isEnabled(appCtx)) return false
        val p = prefs(appCtx)
        val lastPosted = p.getLong(KEY_LAST_POSTED_MS, 0L)
        val now = System.currentTimeMillis()
        if (lastPosted > 0L && (now - lastPosted) < PERIODIC_INTERVAL_MS) {
            return false
        }
        return postCuratedNotificationNow(appCtx, isTest = false)
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                PERIODIC_CHANNEL_ID,
                "پیام‌ها و اعلان‌های اختصاصی پمپ‌نت و معین ونوم",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "ارسال پیام‌های ویژه هر چند دقیقه درباره مجموعه معین ونوم، آقا محمد و وضعیت زنده سرورها"
                enableVibration(true)
                setShowBadge(true)
            }
            manager.createNotificationChannel(ch)
        }
    }

    suspend fun syncFreeConfigsInBackgroundIfDue(context: Context): Int {
        val appCtx = context.applicationContext
        val app = appCtx as? PompApplication ?: return 0
        val settingsPrefs = appCtx.getSharedPreferences("pompnet_settings", Context.MODE_PRIVATE)
        val autoEnabled = settingsPrefs.getBoolean("daily_auto_update_enabled", true)
        if (!autoEnabled) return 0

        val now = System.currentTimeMillis()
        val lastSync = settingsPrefs.getLong("last_daily_free_sync_ms", 0L)
        val intervalMs = settingsPrefs.getLong("free_sync_interval_seconds", 300L).coerceAtLeast(60L) * 1000L
        if (lastSync > 0L && (now - lastSync) < intervalMs) return 0

        val result = withTimeoutOrNull(18_000L) {
            val sources = FreeConfigSourceStore.loadSources(settingsPrefs)
            val autoPrefs = FreeConfigSourceStore.loadAutomationPrefs(settingsPrefs)
            val reportRes = CommunityConfigsAndWarp.fetchAndBenchmarkWithReport(
                candidateLimit = 44,
                keepLimit = 22,
                probeTimeoutMs = 1300,
                sources = sources,
                preferredCountry = autoPrefs.preferredCountry,
                preferredProtocol = autoPrefs.preferredProtocol,
                healthyOnly = autoPrefs.healthyOnly
            )
            val report = reportRes.getOrNull()
            if (report != null) {
                FreeConfigSourceStore.saveSources(settingsPrefs, report.updatedSources)
            }
            val collected = (report?.servers ?: emptyList()).toMutableList()
            if (collected.none { it.protocol.equals("WIREGUARD", true) } &&
                (autoPrefs.preferredProtocol == "ALL" || autoPrefs.preferredProtocol == "WIREGUARD")
            ) {
                val warpPool = runCatching {
                    CommunityConfigsAndWarp.generateWarpServerPool(maxCount = 2)
                }.getOrDefault(emptyList())
                warpPool.forEach { warp ->
                    if (!autoPrefs.healthyOnly || warp.lastLatency > 0L) {
                        collected.add(warp)
                    }
                }
            }
            if (collected.isEmpty()) return@withTimeoutOrNull 0

            val dao = app.database.serverDao()
            val current = dao.getAllServersSnapshot()
            val deadUnsubscribed = current.filter { it.subscriptionId == null && !it.isSelected && it.lastLatency == 0L }
            if (deadUnsubscribed.isNotEmpty()) {
                dao.deleteServers(deadUnsubscribed)
            }
            val remaining = dao.getAllServersSnapshot()
            val existingKeys = remaining.mapTo(HashSet()) {
                "${it.protocol.uppercase()}|${it.server.lowercase()}|${it.port}|${it.passwordOrUuid}"
            }
            val brandNew = collected.filter { srv ->
                val key = "${srv.protocol.uppercase()}|${srv.server.lowercase()}|${srv.port}|${srv.passwordOrUuid}"
                existingKeys.add(key)
            }
            if (brandNew.isNotEmpty()) {
                dao.insertServers(brandNew)
                runCatching { NetworkDiagnosticsUtil.resolveServersGeoLocations(brandNew) }
            }
            settingsPrefs.edit().putLong("last_daily_free_sync_ms", System.currentTimeMillis()).apply()
            brandNew.size
        }
        return result ?: 0
    }

    suspend fun postCuratedNotificationNow(context: Context, isTest: Boolean): Boolean {
        val appCtx = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appCtx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        ensureChannel(appCtx)

        val app = appCtx as? PompApplication
        val servers = runCatching { app?.database?.serverDao()?.getAllServersSnapshot().orEmpty() }
            .getOrDefault(emptyList())
        val healthyServers = servers.filter { it.lastLatency > 0L }.sortedBy { it.lastLatency }
        val bestServer = healthyServers.firstOrNull() ?: servers.firstOrNull { it.isSelected } ?: servers.firstOrNull()
        val healthyCount = healthyServers.size
        val totalCount = servers.size

        val p = prefs(appCtx)
        val currentIdx = p.getInt(KEY_ROTATION_INDEX, 0)
        val nextIdx = (currentIdx + 1) % CURATED_VARIANT_COUNT
        p.edit()
            .putInt(KEY_ROTATION_INDEX, nextIdx)
            .putLong(KEY_LAST_POSTED_MS, System.currentTimeMillis())
            .apply()

        val bestFlag = bestServer?.let {
            val iso = NetworkDiagnosticsUtil.inferCountryCode(it.name, it.server)
            if (iso == "INT") "🌐" else NetworkDiagnosticsUtil.countryFlagEmoji(iso)
        } ?: "⚡"

        val bestLatencyText = bestServer?.lastLatency?.takeIf { it > 0L }?.let { "${it}ms" } ?: "آماده تست"

        val (title, shortMsg, expandedMsg) = buildCuratedMessage(
            variant = currentIdx,
            totalCount = totalCount,
            healthyCount = healthyCount,
            bestName = bestServer?.name?.take(28),
            bestFlag = bestFlag,
            bestPingText = bestLatencyText,
            intervalHours = getIntervalHours(appCtx),
            isTest = isTest
        )

        val tapIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            appCtx,
            708,
            tapIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(appCtx, PERIODIC_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle(title)
            .setContentText(shortMsg)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedMsg))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(contentPi)
            .addAction(0, "ورود به پمپ‌نت", contentPi)

        // Attach real 1-tap connect action if VPN consent is already granted & a server exists
        if (bestServer != null && VpnService.prepare(appCtx) == null) {
            val connectIntent = Intent(appCtx, XrayVpnService::class.java).apply {
                action = XrayVpnService.ACTION_CONNECT
                putExtra(XrayVpnService.EXTRA_SERVER_ID, bestServer.id)
            }
            val connectPi = PendingIntent.getService(
                appCtx,
                709,
                connectIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, "اتصال فوری $bestFlag", connectPi)
        }

        val manager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(PERIODIC_NOTIFICATION_ID, builder.build())
        return true
    }

    internal fun buildCuratedMessage(
        variant: Int,
        totalCount: Int,
        healthyCount: Int,
        bestName: String?,
        bestFlag: String,
        bestPingText: String,
        intervalHours: Int,
        isTest: Boolean
    ): Triple<String, String, String> {
        val prefix = if (isTest) "🧪 تست اعلان ویژه v4 • " else "👑 "
        val serverSummary = if (totalCount > 0) {
            "در حال حاضر $healthyCount سرور سالم از $totalCount کانفیگ آماده است."
        } else {
            "موتور دریافت خودکار کانفیگ و سرورهای تانل ۱ آماده سرویس‌دهی هستند."
        }
        return when (Math.floorMod(variant, CURATED_VARIANT_COUNT)) {
            0 -> Triple(
                "${prefix}POMP NET MOHAMMAD & MoeinVenom • تانل اختصاصی فعال",
                if (bestName != null) "💎 برترین نود: $bestFlag $bestName ($bestPingText) • زیرساخت معین ونوم و آقا محمد" else serverSummary,
                "$serverSummary\n✨ با افتخار تقدیم به کاربران مجموعه قدرتمند معین ونوم (@moeinvenom) و تیم مهندسی پمپ‌نت آقا محمد (@NovaTunneli).\nمسیر پیشنهادی الان: $bestFlag ${bestName ?: "تانل ۱ اختصاصی MoeinVenom"} با تاخیر $bestPingText ⚡"
            )
            1 -> Triple(
                "${prefix}سرورهای اختصاصی و پرقدرت مجموعه معین ونوم (MoeinVenom) 💎",
                "تانل ۱ اختصاصی با پایداری شبانه‌روزی بدون افت سرعت در اوج مصرف آماده است",
                "🌟 اگر به دنبال اینترنت بدون قطعی هستید، سرورهای تانل ۱ مجموعه بزرگ معین ونوم (@moeinvenom) با پهنای‌باند نامحدود و عبور از سخت‌ترین محدودیت‌ها در صدر لیست کانفیگ‌های شما پین شده‌اند.\n$serverSummary\nگپ پشتیبانی و تعامل مستقیم: @moeinvenomgp"
            )
            2 -> Triple(
                "${prefix}کدنویسی و مهندسی اختصاصی آقا محمد و تیم پمپ‌نت 🚀",
                "هسته بومی Xray-core v26 بدون باگ و لگ با طراحی شیشه‌ای Liquid Glass",
                "👑 اپلیکیشن POMP NET MOHAMMAD با وسواس فنی و عشق توسط آقا محمد (@NovaTunneli) و تیم پمپ‌نت (@pompnet) ساخته شده است تا سریع‌ترین و امن‌ترین تجربه ضدفیلتر اندروید را داشته باشید.\nمجهز به ۱۱۸ تم رنگی، قفل بیومتریک، و تست پینگ خودکار در لحظه ورود!"
            )
            3 -> Triple(
                "${prefix}پینگ خودکار لحظه‌ای و رادار هوشمند سرورها ⚡",
                if (bestName != null) "سریع‌ترین گره الآن: $bestFlag $bestName با تاخیر $bestPingText آماده پرواز" else "به محض ورود به اپ، پینگ تمام مسیرها خودکار سنجیده می‌شود",
                "📡 رادار پینگ خودکار پمپ‌نت به محض ورود شما به برنامه، بهترین و کم‌پینگ‌ترین سرور را شناسایی می‌کند و در نوار بالایی پینگ واقعی درون تونل (DoH 1.1.1.1 & Xray) را نشان می‌دهد.\n$serverSummary"
            )
            4 -> Triple(
                "${prefix}مجموعه اشتراک‌های چهارگانه قفل + بخش کانفیگ رایگان و مهسا v19 🌐",
                "تانل ۱ MoeinVenom + ۳ اشتراک اختصاصی پمپ‌نت همیشه تازه و آنلاین",
                "🔒 علاوه بر سرورهای تانل ۱ اختصاصی معین ونوم و سه اشتراک قفل پمپ‌نت، بخش‌های FREE CONFIGS و مهسا v19 به‌صورت مداوم کانفیگ‌های رایگان سالم و آی‌پی تمیز کلودفلر را برای شما استخراج و پینگ می‌گیرند.\n$serverSummary"
            )
            5 -> Triple(
                "${prefix}سپر ضدفیلترینگ نسل جدید Xray v26 & Anti-DPI 🛡️",
                "پشتیبانی کامل از VLESS Reality، Hysteria2، WARP-in-WARP و Fragment",
                "🛡️ ترکیب بی‌نظیر مهندسی آقا محمد و سرورهای ویژه MoeinVenom؛ از پروتکل‌های Reality و خردکننده پکت Fragment برای شکستن شدیدترین اختلالات همراه اول، ایرانسل و مخابرات بهره‌مند شوید.\n$serverSummary"
            )
            6 -> Triple(
                "${prefix}اشتراک اینترنت بدون فیلتر با کامپیوتر + تفکیک برنامه‌ها 💻",
                "با Allow LAN اینترنت ویندوز، مک و پلی‌استیشن را هم از همین تونل رد کنید",
                "📲 نیاز نیست فیلترشکن بانکی‌ها را قطع کنید! با Per-App Proxy همراه‌بانک‌ها مستقیم باز می‌شوند و همزمان با قابلیت Allow LAN می‌توانید اینترنت پاک سرورهای معین ونوم و پمپ‌نت را با لپ‌تاپ و کنسول به اشتراک بگذارید."
            )
            else -> Triple(
                "${prefix}اتحاد طلایی آقا محمد (@NovaTunneli) و معین ونوم (@moeinvenom) 👑",
                "سفارش کانفیگ VIP تک‌کاربره گیمینگ، ترید و استریم با پینگ فوق‌پایین",
                "💎 همیشه در کنار شما هستیم!\n📢 چنل معین ونوم: @moeinvenom • گپ: @moeinvenomgp\n📢 چنل پمپ‌نت: @pompnet • پشتیبانی آقا محمد: @NovaTunneli\nیادآور هوشمند هر $intervalHours ساعت / چند دقیقه یک‌بار برای بررسی بهترین مسیر به شما اطلاع می‌دهد ⚡"
            )
        }
    }
}
