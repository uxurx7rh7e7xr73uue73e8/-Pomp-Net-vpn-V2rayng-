package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "servers")
data class ServerConfig(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val protocol: String, // VLESS, VMESS, TROJAN, SHADOWSOCKS, SOCKS, HTTP
    val server: String,
    val port: Int,
    val passwordOrUuid: String = "",
    val transport: String = "tcp", // tcp, ws, grpc
    val tlsSettings: String = "none", // none, tls, reality
    val realitySettings: String = "", // e.g. pbk=...,sid=...
    val sni: String = "",
    val publicKey: String = "",
    val shortId: String = "",
    val flow: String = "", // xtls-rprx-vision etc.
    val wsPath: String = "",
    val wsHeaders: String = "",
    val grpcServiceName: String = "",
    val networkType: String = "tcp",
    val subscriptionId: Long? = null,
    val lastLatency: Long = -1, // -1 means untested or timeout, in ms
    val lastConnectedTime: Long = 0,
    val isSelected: Boolean = false,
    val alterId: Int = 0,
    val securityMethod: String = "auto" // for Shadowsocks (aes-256-gcm, etc.) or VMess
)
