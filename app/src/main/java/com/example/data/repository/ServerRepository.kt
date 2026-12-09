package com.example.data.repository

import android.content.Context
import com.example.core.VpnRoutingSettings
import com.example.data.db.ServerDao
import com.example.data.db.SubscriptionDao
import com.example.data.model.ServerConfig
import com.example.data.model.Subscription
import kotlinx.coroutines.flow.Flow

/**
 * ServerRepository provides clean, reactive access to Server configurations
 * and Subscriptions backed by Room local persistence.
 */
class ServerRepository(
    private val vpnRepository: VpnRepository
) {
    constructor(serverDao: ServerDao, subscriptionDao: SubscriptionDao, context: Context) : 
        this(VpnRepository(serverDao, subscriptionDao, context))

    val allServers: Flow<List<ServerConfig>> = vpnRepository.allServers
    val allSubscriptions: Flow<List<Subscription>> = vpnRepository.allSubscriptions
    val selectedServerFlow: Flow<ServerConfig?> = vpnRepository.selectedServerFlow

    suspend fun getServerById(id: Long): ServerConfig? = vpnRepository.getServerById(id)
    suspend fun getSelectedServer(): ServerConfig? = vpnRepository.getSelectedServer()
    suspend fun addServer(server: ServerConfig): Long = vpnRepository.addServer(server)
    suspend fun updateServer(server: ServerConfig) = vpnRepository.updateServer(server)
    suspend fun deleteServer(server: ServerConfig) = vpnRepository.deleteServer(server)
    suspend fun duplicateServer(server: ServerConfig) = vpnRepository.duplicateServer(server)
    suspend fun selectServer(id: Long) = vpnRepository.selectServer(id)
    suspend fun testServerLatency(server: ServerConfig): Long = vpnRepository.testServerLatency(server)
    suspend fun updateLatency(serverId: Long, latency: Long) = vpnRepository.updateLatency(serverId, latency)
    suspend fun testAllLatencies() = vpnRepository.testAllLatencies()

    suspend fun addSubscription(name: String, url: String): Long = vpnRepository.addSubscription(name, url)
    suspend fun updateSubscription(subscriptionId: Long): Result<Int> = vpnRepository.updateSubscription(subscriptionId)
    suspend fun deleteSubscription(sub: Subscription, deleteServers: Boolean = true) = vpnRepository.deleteSubscription(sub, deleteServers)

    fun getRoutingSettings(): VpnRoutingSettings = vpnRepository.getRoutingSettings()
    fun saveRoutingSettings(settings: VpnRoutingSettings) = vpnRepository.saveRoutingSettings(settings)
}
