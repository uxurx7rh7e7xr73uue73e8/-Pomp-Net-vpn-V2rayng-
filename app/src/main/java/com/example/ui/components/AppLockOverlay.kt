package com.example.ui.components

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.AppSecurityManager
import com.example.core.PinVerifyResult
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.PompColors
import kotlinx.coroutines.delay

/**
 * Full-screen frosted-glass security lock screen verifying SHA-256 PIN
 * or Android system biometric/device credential via KeyguardManager.
 */
@Composable
fun AppLockOverlay(
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = PompColors.current
    val haptic = LocalHapticFeedback.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    val expectedPinLength = remember(context) { AppSecurityManager.getPinLength(context) }
    var enteredPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lockoutSeconds by remember { mutableIntStateOf(AppSecurityManager.getRemainingLockoutSeconds(context)) }

    val deviceCredentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlocked()
        }
    }

    val canUseDeviceAuth = remember(context, biometricEnabled) {
        if (!biometricEnabled) false
        else {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.isDeviceSecure == true
        }
    }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds = AppSecurityManager.getRemainingLockoutSeconds(context)
        }
    }

    fun submitPin(pin: String) {
        when (val res = AppSecurityManager.verifyPin(context, pin)) {
            is PinVerifyResult.Success -> {
                enteredPin = ""
                errorMessage = null
                onUnlocked()
            }
            is PinVerifyResult.Invalid -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                enteredPin = ""
                errorMessage = if (isEn) {
                    "Incorrect PIN (${res.remainingAttempts} tries left)"
                } else {
                    "رمز اشتباه است (${res.remainingAttempts} تلاش باقی‌مانده)"
                }
            }
            is PinVerifyResult.LockedOut -> {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                enteredPin = ""
                lockoutSeconds = res.secondsRemaining
                errorMessage = if (isEn) {
                    "Too many attempts. Wait ${res.secondsRemaining}s"
                } else {
                    "تلاش بیش از حد! ${res.secondsRemaining} ثانیه صبر کنید"
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bgDark.copy(alpha = 0.96f))
            .testTag("app_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        CyberAnimatedBackground(alpha = 0.85f)

        GlassCard(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 400.dp)
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            borderColor = palette.primaryAccent,
            frostAlpha = 0.86f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(palette.primaryAccent, palette.secondaryAccent))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = palette.onPrimaryAccent,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (isEn) "POMP NET Secure Entry" else "ورود امن POMP NET",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isEn) "Enter your security PIN to access configs" else "برای دسترسی به سرورها و تنظیمات رمز امنیتی را وارد کنید",
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                // PIN Dots Indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val totalSlots = expectedPinLength
                    for (i in 0 until totalSlots) {
                        val filled = i < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) palette.primaryAccent else palette.bgCardElevated
                                )
                                .border(
                                    1.2.dp,
                                    if (filled) palette.primaryAccent else palette.borderSubtle,
                                    CircleShape
                                )
                        )
                    }
                }

                if (errorMessage != null || lockoutSeconds > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (lockoutSeconds > 0) {
                            if (isEn) "Locked for ${lockoutSeconds}s" else "قفل موقت: $lockoutSeconds ثانیه دیگر"
                        } else {
                            errorMessage.orEmpty()
                        },
                        color = palette.accentError,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Numeric Keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("OK", "0", "DEL")
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                        ) {
                            row.forEach { key ->
                                val isAction = key == "OK" || key == "DEL"
                                Box(
                                    modifier = Modifier
                                        .size(width = 72.dp, height = 54.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            when (key) {
                                                "OK" -> palette.primaryAccent
                                                "DEL" -> palette.bgCardElevated.copy(alpha = 0.72f)
                                                else -> palette.bgCardElevated.copy(alpha = 0.85f)
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (key == "OK") palette.primaryAccent else palette.borderSubtle,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable(enabled = lockoutSeconds <= 0) {
                                            when (key) {
                                                "DEL" -> if (enteredPin.isNotEmpty()) {
                                                    enteredPin = enteredPin.dropLast(1)
                                                    errorMessage = null
                                                }
                                                "OK" -> if (enteredPin.length >= 4) {
                                                    submitPin(enteredPin)
                                                }
                                                else -> {
                                                    if (enteredPin.length < 8) {
                                                        enteredPin += key
                                                        errorMessage = null
                                                        if (enteredPin.length == expectedPinLength) {
                                                            submitPin(enteredPin)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("lock_key_$key"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when (key) {
                                        "DEL" -> Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                                            contentDescription = "حذف",
                                            tint = palette.textPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        "OK" -> Text(
                                            text = if (isEn) "Unlock" else "باز کردن",
                                            color = palette.onPrimaryAccent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                        else -> Text(
                                            text = key,
                                            color = if (isAction) palette.onPrimaryAccent else palette.textPrimary,
                                            fontSize = 20.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (canUseDeviceAuth) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = {
                            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                            @Suppress("DEPRECATION")
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                km?.createConfirmDeviceCredentialIntent(
                                    if (isEn) "POMP NET Security" else "ورود امن به برنامه",
                                    if (isEn) "Confirm fingerprint, face, or screen lock" else "با اثر انگشت یا رمز گوشی وارد شوید"
                                )
                            } else null
                            if (intent != null) {
                                deviceCredentialLauncher.launch(intent)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.bgCardElevated,
                            contentColor = palette.primaryAccent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("lock_biometric_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isEn) "Use Fingerprint / Device Lock" else "ورود با اثر انگشت / قفل گوشی",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
