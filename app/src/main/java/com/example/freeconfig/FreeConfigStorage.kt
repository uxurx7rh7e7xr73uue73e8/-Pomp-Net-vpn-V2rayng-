package com.example.freeconfig

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.model.ServerConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.concurrent.locks.ReentrantReadWriteLock
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Completely isolated, encrypted local storage for POMP NET FREE CONFIG.
 * Never touches AppDatabase (pompnet_v2ray.db) so personal servers and subscriptions
 * remain untouched across updates and cannot mix with free configs.
 */
object FreeConfigStorage {

    private const val VAULT_FILE = "pompnet_free_config_vault.dat"
    private const val PREFS_NAME = "pompnet_free_config_meta"
    private const val KEYSTORE_ALIAS = "PompNetFreeConfigVaultKey_v1"

    private const val KEY_LAST_UPDATED_MS = "last_updated_ms"
    private const val KEY_AUTO_UPDATE_ENABLED = "auto_update_enabled"
    private const val KEY_AUTO_UPDATE_HOURS = "auto_update_hours"
    private const val KEY_SELECTED_ID = "selected_free_config_id"
    private const val KEY_AUTO_RECONNECT = "auto_reconnect_enabled"
    private const val KEY_LAST_ADDED_COUNT = "last_added_count"
    private const val KEY_LAST_SKIPPED_DUP = "last_skipped_dup"
    private const val KEY_LAST_ERROR = "last_error"
    private const val KEY_AUTH_API_URL = "authorized_api_url"
    private const val KEY_AUTH_API_TOKEN = "authorized_api_token"

    private val rwLock = ReentrantReadWriteLock()
    private val _vaultRevision = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val vaultRevision: kotlinx.coroutines.flow.StateFlow<Long> = _vaultRevision

    data class PersistedMetadata(
        val lastUpdatedMs: Long = 0L,
        val autoUpdateEnabled: Boolean = true,
        val autoUpdateIntervalHours: Int = 6,
        val selectedFreeConfigId: String? = null,
        val autoReconnectEnabled: Boolean = true,
        val lastAddedCount: Int = 0,
        val lastSkippedDuplicates: Int = 0,
        val lastError: String? = null,
        val authorizedApiUrl: String = "",
        val authorizedApiToken: String = ""
    )

    fun loadItems(context: Context): List<FreeConfigItem> = rwLock.read {
        val file = File(context.applicationContext.filesDir, VAULT_FILE)
        if (!file.exists()) return emptyList()
        return runCatching {
            val rawBytes = file.readBytes()
            if (rawBytes.isEmpty()) return emptyList()
            val jsonText = decryptOrDecodeVault(rawBytes)
            deserializeItems(jsonText)
                .filterNot { it.id.startsWith("seed_") }
                .distinctBy { it.id }
        }.getOrDefault(emptyList())
    }

    fun saveItems(context: Context, items: List<FreeConfigItem>) = rwLock.write {
        val deduped = items.distinctBy { it.id }
        val file = File(context.applicationContext.filesDir, VAULT_FILE)
        val tmpFile = File(context.applicationContext.filesDir, "$VAULT_FILE.tmp")
        val jsonText = serializeItems(deduped)
        val payload = encryptOrEncodeVault(jsonText)
        tmpFile.writeBytes(payload)
        if (file.exists()) file.delete()
        if (!tmpFile.renameTo(file)) {
            file.writeBytes(payload)
            tmpFile.delete()
        }
    }

    fun findItemById(context: Context, id: String): FreeConfigItem? {
        if (id.isBlank()) return null
        return loadItems(context).firstOrNull { it.id == id }
    }

    fun findRuntimeServerById(context: Context, id: String): ServerConfig? {
        val item = findItemById(context, id) ?: return null
        if (!item.isSupportedByCore) return null
        return item.serverConfig
    }

    fun updateItemPing(context: Context, id: String, pingMs: Long, testedAtMs: Long = System.currentTimeMillis()) {
        if (id.isBlank()) return
        var updatedAny = false
        rwLock.write {
            val current = loadItems(context)
            val updated = current.map { item ->
                if (item.id == id) {
                    updatedAny = true
                    item.copy(
                        pingMs = pingMs,
                        lastTestedAtMs = testedAtMs,
                        serverConfig = item.serverConfig.copy(lastLatency = pingMs)
                    )
                } else {
                    item
                }
            }
            if (updatedAny) saveItems(context, updated)
        }
        if (updatedAny) {
            _vaultRevision.value = _vaultRevision.value + 1L
        }
    }

    fun loadMetadata(context: Context): PersistedMetadata {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return PersistedMetadata(
            lastUpdatedMs = prefs.getLong(KEY_LAST_UPDATED_MS, 0L),
            autoUpdateEnabled = prefs.getBoolean(KEY_AUTO_UPDATE_ENABLED, true),
            autoUpdateIntervalHours = prefs.getInt(KEY_AUTO_UPDATE_HOURS, 6).coerceIn(1, 24),
            selectedFreeConfigId = prefs.getString(KEY_SELECTED_ID, null),
            autoReconnectEnabled = prefs.getBoolean(KEY_AUTO_RECONNECT, true),
            lastAddedCount = prefs.getInt(KEY_LAST_ADDED_COUNT, 0),
            lastSkippedDuplicates = prefs.getInt(KEY_LAST_SKIPPED_DUP, 0),
            lastError = prefs.getString(KEY_LAST_ERROR, null),
            authorizedApiUrl = prefs.getString(KEY_AUTH_API_URL, "").orEmpty(),
            authorizedApiToken = prefs.getString(KEY_AUTH_API_TOKEN, "").orEmpty()
        )
    }

    fun saveMetadata(context: Context, meta: PersistedMetadata) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putLong(KEY_LAST_UPDATED_MS, meta.lastUpdatedMs)
            .putBoolean(KEY_AUTO_UPDATE_ENABLED, meta.autoUpdateEnabled)
            .putInt(KEY_AUTO_UPDATE_HOURS, meta.autoUpdateIntervalHours.coerceIn(1, 24))
            .putString(KEY_SELECTED_ID, meta.selectedFreeConfigId)
            .putBoolean(KEY_AUTO_RECONNECT, meta.autoReconnectEnabled)
            .putInt(KEY_LAST_ADDED_COUNT, meta.lastAddedCount)
            .putInt(KEY_LAST_SKIPPED_DUP, meta.lastSkippedDuplicates)
            .putString(KEY_LAST_ERROR, meta.lastError)
            .putString(KEY_AUTH_API_URL, meta.authorizedApiUrl.trim())
            .putString(KEY_AUTH_API_TOKEN, meta.authorizedApiToken.trim())
            .apply()
    }

    private fun encryptOrEncodeVault(plainText: String): ByteArray {
        val plainBytes = plainText.toByteArray(Charsets.UTF_8)
        return runCatching {
            val key = getOrCreateAesKey() ?: return@runCatching null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherText = cipher.doFinal(plainBytes)
            val envelope = JSONObject().apply {
                put("v", 1)
                put("enc", "aesgcm")
                put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                put("data", Base64.encodeToString(cipherText, Base64.NO_WRAP))
            }
            envelope.toString().toByteArray(Charsets.UTF_8)
        }.getOrNull() ?: JSONObject().apply {
            put("v", 1)
            put("enc", "b64")
            put("data", Base64.encodeToString(plainBytes, Base64.NO_WRAP))
        }.toString().toByteArray(Charsets.UTF_8)
    }

    private fun decryptOrDecodeVault(rawBytes: ByteArray): String {
        val text = String(rawBytes, Charsets.UTF_8).trim()
        if (text.startsWith("[")) return text
        val env = JSONObject(text)
        return when (env.optString("enc")) {
            "aesgcm" -> {
                val key = getOrCreateAesKey() ?: error("Keystore unavailable")
                val iv = Base64.decode(env.getString("iv"), Base64.NO_WRAP)
                val cipherBytes = Base64.decode(env.getString("data"), Base64.NO_WRAP)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            }
            "b64" -> String(Base64.decode(env.getString("data"), Base64.NO_WRAP), Charsets.UTF_8)
            else -> text
        }
    }

    private fun getOrCreateAesKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore")
            ks.load(null)
            (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            gen.init(
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            gen.generateKey()
        } catch (_: Throwable) {
            // Robolectric JVM tests do not expose hardware AndroidKeyStore
            null
        }
    }

    private fun serializeItems(items: List<FreeConfigItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            val srv = item.serverConfig
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("protocol", item.protocol)
                put("server", item.server)
                put("port", item.port)
                put("countryCode", item.countryCode)
                put("countryNameFa", item.countryNameFa)
                put("flagEmoji", item.flagEmoji)
                put("origin", item.origin.name)
                put("sourceLabel", item.sourceLabel)
                put("rawPayload", item.rawPayload)
                put("isEnabled", item.isEnabled)
                put("isSupportedByCore", item.isSupportedByCore)
                if (!item.unsupportedReason.isNullOrBlank()) put("unsupportedReason", item.unsupportedReason)
                put("pingMs", item.pingMs)
                put("downloadMbps", item.downloadMbps)
                put("uploadMbps", item.uploadMbps)
                put("lastTestedAtMs", item.lastTestedAtMs)
                put("addedAtMs", item.addedAtMs)
                put("dedupKey", item.dedupKey)
                put("srv", JSONObject().apply {
                    put("name", srv.name)
                    put("protocol", srv.protocol)
                    put("server", srv.server)
                    put("port", srv.port)
                    put("passwordOrUuid", srv.passwordOrUuid)
                    put("transport", srv.transport)
                    put("tlsSettings", srv.tlsSettings)
                    put("realitySettings", srv.realitySettings)
                    put("sni", srv.sni)
                    put("publicKey", srv.publicKey)
                    put("shortId", srv.shortId)
                    put("flow", srv.flow)
                    put("wsPath", srv.wsPath)
                    put("wsHeaders", srv.wsHeaders)
                    put("grpcServiceName", srv.grpcServiceName)
                    put("networkType", srv.networkType)
                    put("lastLatency", srv.lastLatency)
                    put("alterId", srv.alterId)
                    put("securityMethod", srv.securityMethod)
                })
            })
        }
        return arr.toString()
    }

    private fun deserializeItems(jsonText: String): List<FreeConfigItem> {
        val arr = JSONArray(jsonText)
        val out = mutableListOf<FreeConfigItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val srvJson = obj.optJSONObject("srv") ?: continue
            val srv = ServerConfig(
                id = 0L,
                name = srvJson.optString("name", obj.optString("name")),
                protocol = srvJson.optString("protocol", obj.optString("protocol")),
                server = srvJson.optString("server", obj.optString("server")),
                port = srvJson.optInt("port", obj.optInt("port")),
                passwordOrUuid = srvJson.optString("passwordOrUuid", ""),
                transport = srvJson.optString("transport", "tcp"),
                tlsSettings = srvJson.optString("tlsSettings", "none"),
                realitySettings = srvJson.optString("realitySettings", ""),
                sni = srvJson.optString("sni", ""),
                publicKey = srvJson.optString("publicKey", ""),
                shortId = srvJson.optString("shortId", ""),
                flow = srvJson.optString("flow", ""),
                wsPath = srvJson.optString("wsPath", ""),
                wsHeaders = srvJson.optString("wsHeaders", ""),
                grpcServiceName = srvJson.optString("grpcServiceName", ""),
                networkType = srvJson.optString("networkType", "tcp"),
                subscriptionId = null,
                lastLatency = srvJson.optLong("lastLatency", -1L),
                alterId = srvJson.optInt("alterId", 0),
                securityMethod = srvJson.optString("securityMethod", "auto")
            )
            val origin = runCatching {
                FreeConfigOrigin.valueOf(obj.optString("origin", FreeConfigOrigin.IMPORTED_LINK.name))
            }.getOrDefault(FreeConfigOrigin.IMPORTED_LINK)

            out.add(
                FreeConfigItem(
                    id = obj.optString("id"),
                    name = obj.optString("name"),
                    protocol = obj.optString("protocol"),
                    server = obj.optString("server"),
                    port = obj.optInt("port"),
                    countryCode = obj.optString("countryCode", "INT"),
                    countryNameFa = obj.optString("countryNameFa", "نامشخص"),
                    flagEmoji = obj.optString("flagEmoji", "🌐"),
                    origin = origin,
                    sourceLabel = obj.optString("sourceLabel", ""),
                    rawPayload = obj.optString("rawPayload", ""),
                    serverConfig = srv,
                    isEnabled = obj.optBoolean("isEnabled", true),
                    isSupportedByCore = obj.optBoolean("isSupportedByCore", true),
                    unsupportedReason = obj.optString("unsupportedReason", "").ifBlank { null },
                    pingMs = obj.optLong("pingMs", -1L),
                    downloadMbps = obj.optDouble("downloadMbps", -1.0),
                    uploadMbps = obj.optDouble("uploadMbps", -1.0),
                    lastTestedAtMs = obj.optLong("lastTestedAtMs", 0L),
                    addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis()),
                    dedupKey = obj.optString("dedupKey")
                )
            )
        }
        return out
    }
}
