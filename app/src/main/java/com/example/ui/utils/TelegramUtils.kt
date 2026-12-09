package com.example.ui.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object TelegramUtils {
    const val ADMIN_ID = "NovaTunneli"
    const val ADMIN_HANDLE = "@NovaTunneli"
    const val ADMIN_URL = "https://t.me/NovaTunneli"

    /**
     * Opens Telegram directly using native URI scheme tg://resolve?domain=...
     * and gracefully falls back to https://t.me/... in browser if app isn't installed.
     * Works seamlessly both with and without VPN on Android.
     */
    fun openChat(context: Context, handleOrId: String = ADMIN_ID) {
        val cleanId = handleOrId.removePrefix("@").trim()
        val appUri = Uri.parse("tg://resolve?domain=$cleanId")
        val webUri = Uri.parse("https://t.me/$cleanId")

        try {
            val intent = Intent(Intent.ACTION_VIEW, appUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            try {
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            } catch (err: Exception) {
                Toast.makeText(context, "خطا در اتصال به تلگرام: $handleOrId", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
