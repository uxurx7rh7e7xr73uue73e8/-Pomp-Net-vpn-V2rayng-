package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subscriptions")
data class Subscription(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val url: String,
    val lastUpdate: Long = 0,
    val autoUpdate: Boolean = true,
    val serverCount: Int = 0
)

/**
 * Parsed panel header quota/expiry metadata (Subscription-Userinfo, Profile-Title, Support-Url).
 * Stored alongside Subscription ID in SharedPreferences to preserve Room schema compatibility.
 */
data class SubscriptionUsageInfo(
    val uploadBytes: Long = 0L,
    val downloadBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val expireEpochSeconds: Long = 0L,
    val supportUrl: String? = null,
    val webPageUrl: String? = null
) {
    val usedBytes: Long get() = (uploadBytes + downloadBytes).coerceAtLeast(0L)
}
