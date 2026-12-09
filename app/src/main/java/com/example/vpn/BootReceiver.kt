package com.example.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log
import com.example.PompApplication
import com.example.core.CoreLogManager
import com.example.core.V2rayConfigGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d("BootReceiver", "Boot completed received")
            PeriodicNotificationScheduler.syncAlarmSchedule(context)
            val repository = (context.applicationContext as? PompApplication)?.repository ?: return
            if (repository.isStartOnBootEnabled()) {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        if (VpnService.prepare(context) == null) {
                            val selected = repository.getSelectedServer()
                            if (selected != null && V2rayConfigGenerator.validateServerConfig(selected) == null) {
                                XrayVpnService.startVpn(context, selected.id)
                            }
                        } else {
                            CoreLogManager.w("BootReceiver", "Auto-start on boot skipped: VPN consent not granted")
                        }
                    } catch (e: Exception) {
                        CoreLogManager.e("BootReceiver", "BootReceiver error: ${e.message}")
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
