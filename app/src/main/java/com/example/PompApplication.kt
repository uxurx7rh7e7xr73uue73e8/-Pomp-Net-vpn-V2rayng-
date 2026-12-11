package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.core.XrayNativeBridge
import com.example.data.db.AppDatabase
import com.example.data.repository.VpnRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PompApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var repository: VpnRepository
        private set

    lateinit var serverRepository: com.example.data.repository.ServerRepository
        private set

    private val appInitScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = AppDatabase.getDatabase(this)
        repository = VpnRepository(database.serverDao(), database.subscriptionDao(), this)
        serverRepository = com.example.data.repository.ServerRepository(repository)

        createNotificationChannel()
        com.example.core.NetworkDiagnosticsUtil.initGeoCache(this)
        com.example.vpn.PeriodicNotificationScheduler.syncAlarmSchedule(this)

        // Pre-warm Xray-core runtime & geoip/geosite assets in background so first connect is instant
        appInitScope.launch {
            runCatching { XrayNativeBridge.ensureInitialized(applicationContext) }
        }
    }

    private fun createNotificationChannel() {
        com.example.vpn.PeriodicNotificationScheduler.ensureChannel(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val vpnChannel = NotificationChannel(
                VPN_NOTIFICATION_CHANNEL_ID,
                "PompNet VPN Status",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Displays the active status and real traffic of PompNet VPN"
                setShowBadge(false)
            }
            val freeConfigsChannel = NotificationChannel(
                FREE_CONFIGS_NOTIFICATION_CHANNEL_ID,
                "PompNet Free Servers",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when new healthy free VPN servers are verified"
                setShowBadge(true)
            }
            manager.createNotificationChannel(vpnChannel)
            manager.createNotificationChannel(freeConfigsChannel)
        }
    }

    fun postNewFreeServersNotification(healthyCount: Int, bestPingMs: Long) {
        if (healthyCount <= 0) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val tapIntent = android.content.Intent(this, MainActivity::class.java).apply {
            flags = android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = android.app.PendingIntent.getActivity(
            this,
            204,
            tapIntent,
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        val pingText = if (bestPingMs > 0L) " • کمترین پینگ: ${bestPingMs}ms" else ""
        val notification = androidx.core.app.NotificationCompat.Builder(this, FREE_CONFIGS_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle("POMP NET MOHAMMAD & MoeinVenom • سرورهای جدید")
            .setContentText("$healthyCount سرور سالم و تست‌شده دریافت شد$pingText")
            .setStyle(
                androidx.core.app.NotificationCompat.BigTextStyle()
                    .bigText("$healthyCount سرور رایگان واقعی تست شد و با موفقیت به لیست اضافه گردید$pingText\nبرای مشاهده و اتصال ضربه بزنید.")
            )
            .setAutoCancel(true)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(FREE_CONFIGS_NOTIFICATION_ID, notification)
    }

    fun postVpnAlertNotification(title: String, message: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val tapIntent = android.content.Intent(this, MainActivity::class.java).apply {
            flags = android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = android.app.PendingIntent.getActivity(
            this,
            206,
            tapIntent,
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = androidx.core.app.NotificationCompat.Builder(this, FREE_CONFIGS_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .build()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(VPN_ALERT_NOTIFICATION_ID, notification)
    }

    companion object {
        const val VPN_NOTIFICATION_CHANNEL_ID = "pompnet_vpn_service_channel"
        const val FREE_CONFIGS_NOTIFICATION_CHANNEL_ID = "pompnet_free_configs_channel"
        const val FREE_CONFIGS_NOTIFICATION_ID = 2005
        const val VPN_ALERT_NOTIFICATION_ID = 2006
        lateinit var instance: PompApplication
            private set
    }
}
