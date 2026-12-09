package com.example.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Cryptographic App Lock & Privacy Manager using salted SHA-256 PIN verification
 * and optional OS device biometric/credential unlock tracking.
 */
object AppSecurityManager {

    private const val PREFS_NAME = "pompnet_security"
    private const val KEY_LOCK_ENABLED = "app_lock_enabled"
    private const val KEY_PIN_HASH = "pin_hash_b64"
    private const val KEY_PIN_SALT = "pin_salt_b64"
    private const val KEY_PIN_LENGTH = "pin_length"
    private const val KEY_BIOMETRIC_ENABLED = "biometric_unlock_enabled"
    private const val KEY_HIDE_SERVER_ADDR = "hide_server_addresses"
    private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
    private const val KEY_LOCKOUT_UNTIL = "lockout_until_ms"

    private const val MAX_ATTEMPTS = 5
    private const val LOCKOUT_DURATION_MS = 30_000L

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAppLockEnabled(context: Context): Boolean {
        val p = prefs(context)
        return p.getBoolean(KEY_LOCK_ENABLED, false) && !p.getString(KEY_PIN_HASH, null).isNullOrEmpty()
    }

    fun hasPinConfigured(context: Context): Boolean =
        !prefs(context).getString(KEY_PIN_HASH, null).isNullOrEmpty()

    fun getPinLength(context: Context): Int =
        prefs(context).getInt(KEY_PIN_LENGTH, 4).coerceIn(4, 8)

    fun isBiometricEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BIOMETRIC_ENABLED, true)

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun isHideServerAddressEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HIDE_SERVER_ADDR, false)

    fun setHideServerAddressEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HIDE_SERVER_ADDR, enabled).apply()
    }

    fun setPin(context: Context, pin: String): Boolean {
        val clean = pin.trim()
        if (clean.length !in 4..8 || !clean.all { it.isDigit() }) return false
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val digest = hashPin(clean, salt)
        prefs(context).edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(digest, Base64.NO_WRAP))
            .putInt(KEY_PIN_LENGTH, clean.length)
            .putBoolean(KEY_LOCK_ENABLED, true)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        return true
    }

    fun disableLock(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_LOCK_ENABLED, false)
            .remove(KEY_PIN_HASH)
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_LENGTH)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
    }

    fun getRemainingLockoutSeconds(context: Context, nowMs: Long = System.currentTimeMillis()): Int {
        val until = prefs(context).getLong(KEY_LOCKOUT_UNTIL, 0L)
        if (until <= nowMs) return 0
        return (((until - nowMs) + 999L) / 1000L).toInt()
    }

    fun verifyPin(context: Context, inputPin: String, nowMs: Long = System.currentTimeMillis()): PinVerifyResult {
        if (getRemainingLockoutSeconds(context, nowMs) > 0) {
            return PinVerifyResult.LockedOut(getRemainingLockoutSeconds(context, nowMs))
        }
        val p = prefs(context)
        val storedHashB64 = p.getString(KEY_PIN_HASH, null) ?: return PinVerifyResult.Success
        val storedSaltB64 = p.getString(KEY_PIN_SALT, null) ?: return PinVerifyResult.Success

        val salt = runCatching { Base64.decode(storedSaltB64, Base64.NO_WRAP) }.getOrNull() ?: return PinVerifyResult.Invalid(0)
        val storedHash = runCatching { Base64.decode(storedHashB64, Base64.NO_WRAP) }.getOrNull() ?: return PinVerifyResult.Invalid(0)
        val candidateHash = hashPin(inputPin.trim(), salt)

        return if (MessageDigest.isEqual(storedHash, candidateHash)) {
            p.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .apply()
            PinVerifyResult.Success
        } else {
            val attempts = p.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            if (attempts >= MAX_ATTEMPTS) {
                val until = nowMs + LOCKOUT_DURATION_MS
                p.edit()
                    .putInt(KEY_FAILED_ATTEMPTS, 0)
                    .putLong(KEY_LOCKOUT_UNTIL, until)
                    .apply()
                PinVerifyResult.LockedOut((LOCKOUT_DURATION_MS / 1000L).toInt())
            } else {
                p.edit().putInt(KEY_FAILED_ATTEMPTS, attempts).apply()
                PinVerifyResult.Invalid(MAX_ATTEMPTS - attempts)
            }
        }
    }

    private fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(pin.toByteArray(Charsets.UTF_8))
        return md.digest()
    }

    fun maskAddress(host: String): String {
        val clean = host.trim()
        if (clean.length <= 4) return "••••"
        return "${clean.take(2)}••••••${clean.takeLast(2)}"
    }
}

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data class Invalid(val remainingAttempts: Int) : PinVerifyResult
    data class LockedOut(val secondsRemaining: Int) : PinVerifyResult
}
