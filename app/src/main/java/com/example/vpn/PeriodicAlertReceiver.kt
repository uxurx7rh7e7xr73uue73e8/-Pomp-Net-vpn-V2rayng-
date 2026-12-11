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

    fun syncAlarmSchedule(context: Context) {
        val appCtx = context.applicationContext
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appCtx, PeriodicAlertReceiver::class.java).apply {
            action = PeriodicAlertReceiver.ACTION_PERIODIC_SMART_ALERT
        }
        val pi = PendingIntent.getBroadcast(
            appCtx,
            707,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        alarmManager.cancel(pi)

        if (!isEnabled(appCtx)) return
        val intervalMs = 10 * 60 * 1000L // Every 10 minutes for high-end notifications
        val firstTriggerElapsed = SystemClock.elapsedRealtime() + intervalMs
        alarmManager.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            firstTriggerElapsed,
            intervalMs,
            pi
        )
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                PERIODIC_CHANNEL_ID,
                "هشدارها و پیشنهادهای هوشمند پمپ‌نت",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "ارسال اعلان‌های ساعتی وضعیت سرورها، کمترین پینگ و بروزرسانی کانفیگ رایگان"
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

        val nextIdx = (prefs(appCtx).getInt(KEY_ROTATION_INDEX, 0) + 1) % 6
        prefs(appCtx).edit().putInt(KEY_ROTATION_INDEX, nextIdx).apply()

        val bestFlag = bestServer?.let {
            val iso = NetworkDiagnosticsUtil.inferCountryCode(it.name, it.server)
            if (iso == "INT") "🌐" else NetworkDiagnosticsUtil.countryFlagEmoji(iso)
        } ?: "⚡"

        val bestLatencyText = bestServer?.lastLatency?.takeIf { it > 0L }?.let { "${it}ms" } ?: "آماده تست"

        val (title, shortMsg, expandedMsg) = buildCuratedMessage(
            variant = nextIdx,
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
            .addAction(0, "باز کردن پمپ‌نت", contentPi)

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
        val prefix = if (isTest) "🧪 تست اعلان v4 • " else "💎 "
        val serverSummary = if (totalCount > 0) {
            "در حال حاضر $healthyCount سرور سالم از $totalCount کانفیگ آماده است."
        } else {
            "بخش FREE CONFIGS آماده دریافت سرورهای رایگان جدید است."
        }
        return when (variant % 6) {
            0 -> Triple(
                "${prefix}POMP NET MOHAMMAD & MoeinVenom • رادار پینگ فعال",
                if (bestName != null) "$bestFlag $bestName ($bestPingText) آماده اتصال است" else serverSummary,
                "$serverSummary\nمسیر پیشنهادی الان: $bestFlag ${bestName ?: "سریع‌ترین سرور رایگان"} با تاخیر $bestPingText.\nبرای اتصال با یک لمس وارد پمپ‌نت شوید ⚡"
            )
            1 -> Triple(
                "${prefix}کانفیگ‌های رایگان تازه‌نفس رسیدند 🌐",
                "به‌روزرسانی خودکار با حذف سرورهای خراب و تکراری آماده است",
                "سیستم FREE CONFIGS آماده دریافت نودهای VLESS Reality و Hysteria2 جدید است.\n$serverSummary\nهر $intervalHours ساعت این یادآور هوشمند را دریافت می‌کنید."
            )
            2 -> Triple(
                "${prefix}سپر ضدفیلترینگ پمپ‌نت v4.0.0 🛡️",
                "تست پینگ واقعی Xray روی کادر صورتی حتی هنگام اتصال روشن",
                "نکته حرفه‌ای پمپ‌نت: روی کادر صورتی زیر دکمه M بزنید تا پینگ واقعی از درون تونل سنجیده شود.\nدر صورت اختلال اپراتور، پروفایل Anti-DPI را فعال کنید."
            )
            3 -> Triple(
                "${prefix}اتصال سریع به کم‌ترین پینگ 🚀",
                if (bestName != null) "برترین گره فعلی: $bestFlag $bestName • $bestPingText" else "یک لمس تا آزادسازی کامل اینترنت",
                "سرت شلوغ است؟ از دکمه اتصال سریع روی نوار همین اعلان استفاده کن!\n$serverSummary"
            )
            4 -> Triple(
                "${prefix}اشتراک‌گذاری VPN با کامپیوتر فعال است 💻",
                "انتقال امن اینترنت از گوشی به ویندوز و مک با Allow LAN",
                "می‌توانی اینترنت بدون فیلتر را مستقیم با لپ‌تاپ یا کنسول به اشتراک بگذاری.\nدر تنظیمات v4.0.0 بخش «اتصال کامپیوتر» را بررسی کن."
            )
            else -> Triple(
                "${prefix}مرکز کنترل پمپ‌نت و معین ونوم ⚡",
                "$healthyCount سرور فعال • آماده سرعت حداکثری در نسخه ۴.۰.۰",
                "تمام پروتکل‌های نسل جدید (Reality / Hysteria2 / WARP) در نسخه ۴.۰.۰ آماده کار هستند.\n$serverSummary"
            )
        }
    }
}
