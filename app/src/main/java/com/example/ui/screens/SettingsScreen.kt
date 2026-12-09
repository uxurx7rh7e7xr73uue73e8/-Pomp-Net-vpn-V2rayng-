package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.core.FreeConfigAutomationPrefs
import com.example.core.FreeConfigSource
import com.example.core.NetworkDiagnosticsUtil
import com.example.core.VpnRoutingSettings
import com.example.ui.components.AppHelpGuideDialog
import com.example.ui.components.FreeConfigSourcesDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.ThemeSelectorComponent
import com.example.ui.components.sharePompNetApp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.PompStrings
import com.example.ui.theme.AppColorTheme
import com.example.ui.theme.PompColors
import com.example.vpn.PeriodicNotificationScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledAppItem(
    val packageName: String,
    val appName: String,
    val isSystem: Boolean
)

@Composable
fun SettingsScreen(
    routingSettings: VpnRoutingSettings,
    onSaveSettings: (VpnRoutingSettings) -> Unit,
    startOnBoot: Boolean = false,
    onToggleStartOnBoot: (Boolean) -> Unit = {},
    subAutoUpdateHours: Int = 6,
    onChangeSubAutoUpdateHours: (Int) -> Unit = {},
    activeColorTheme: AppColorTheme = AppColorTheme.POMP_DEFAULT,
    onSelectColorTheme: (AppColorTheme) -> Unit = {},
    activeLanguage: AppLanguage = AppLanguage.FA,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    isAppLockEnabled: Boolean = false,
    isBiometricEnabled: Boolean = true,
    hideServerAddresses: Boolean = false,
    freeConfigSources: List<FreeConfigSource> = emptyList(),
    freeAutomationPrefs: FreeConfigAutomationPrefs = FreeConfigAutomationPrefs(),
    localLanIps: List<String> = emptyList(),
    dailyAutoUpdateEnabled: Boolean = true,
    freeSyncIntervalSeconds: Long = 3600L,
    onToggleDailyAutoUpdate: (Boolean) -> Unit = {},
    onChangeFreeSyncIntervalSeconds: (Long) -> Unit = {},
    onUpdateFreeAutomationPrefs: (FreeConfigAutomationPrefs) -> Unit = {},
    onSetDarkModeEnabled: (Boolean) -> Unit = {},
    onSetConnectButtonScale: (Float) -> Unit = {},
    onSetTwoColumnServers: (Boolean) -> Unit = {},
    onRefreshLocalLanIps: () -> Unit = {},
    onAddFreeConfigSource: (String, String) -> Boolean = { _, _ -> false },
    onToggleFreeConfigSource: (String) -> Unit = {},
    onRemoveFreeConfigSource: (String) -> Unit = {},
    onResetFreeConfigSources: () -> Unit = {},
    onEnableAppPin: (String) -> Boolean = { false },
    onDisableAppLock: () -> Unit = {},
    onToggleBiometricUnlock: (Boolean) -> Unit = {},
    onToggleHideAddresses: (Boolean) -> Unit = {},
    onLockAppNow: () -> Unit = {},
    onOpenLogs: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = PompColors.current
    val strings = PompStrings.current
    val coroutineScope = rememberCoroutineScope()
    var settings by remember(routingSettings) { mutableStateOf(routingSettings) }
    var isAppSelectorOpen by remember { mutableStateOf(false) }
    var showCustomRulesEditor by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showFreeSourcesDialog by remember { mutableStateOf(false) }
    var showHelpGuideDialog by remember { mutableStateOf(false) }
    var permRefreshTick by remember { mutableIntStateOf(0) }
    var periodicAlertsEnabled by remember { mutableStateOf(PeriodicNotificationScheduler.isEnabled(context)) }
    var periodicHours by remember { mutableIntStateOf(PeriodicNotificationScheduler.getIntervalHours(context)) }

    val permissionSingleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permRefreshTick++
        Toast.makeText(
            context,
            if (granted) "دسترسی با موفقیت اعطا شد ✓" else "دسترسی توسط کاربر تایید نشد",
            Toast.LENGTH_SHORT
        ).show()
    }
    val vpnConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        permRefreshTick++
        Toast.makeText(
            context,
            if (result.resultCode == Activity.RESULT_OK) "مجوز سرویس VPN فعال شد ✓" else "مجوز VPN لغو شد",
            Toast.LENGTH_SHORT
        ).show()
    }

    LaunchedEffect(settings.allowLanConnection) {
        onRefreshLocalLanIps()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = strings.settingsHeader,
            color = palette.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // 0. Frosted Glass Appearance, Light/Day Toggle, Color Theme & Language Selector
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Palette, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.appearanceSectionTitle,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = strings.frostedGlassDesc,
                    color = palette.textSecondary,
                    fontSize = 11.5.sp
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(text = strings.languageLabel, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val active = activeLanguage == lang
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated.copy(alpha = 0.7f))
                                .border(
                                    1.dp,
                                    if (active) palette.primaryAccent else palette.borderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectLanguage(lang) }
                                .padding(vertical = 10.dp)
                                .testTag("settings_lang_${lang.code}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lang.nativeName,
                                color = if (active) palette.onPrimaryAccent else palette.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "حالت تاریک (Dark Mode)",
                    description = "تغییر سریع بین ظاهر شب نئونی و حالت روز روشن",
                    checked = !palette.isLight,
                    onCheckedChange = onSetDarkModeEnabled,
                    switchTestTag = "settings_dark_mode_switch"
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "نمایش دو ستونه سرورها",
                    description = "چیدمان فشرده ۲ تایی کارت‌های سرور در بخش کانفیگ‌ها",
                    checked = freeAutomationPrefs.twoColumnServers,
                    onCheckedChange = onSetTwoColumnServers,
                    switchTestTag = "settings_two_col_switch"
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                Text(text = "اندازه دکمه اتصال اصلی (M Orb Size):", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0.85f to "کوچک",
                        1.0f to "استاندارد",
                        1.12f to "بزرگ",
                        1.24f to "خیلی بزرگ"
                    ).forEach { (scaleVal, label) ->
                        val active = kotlin.math.abs(freeAutomationPrefs.connectButtonScale - scaleVal) < 0.04f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated.copy(alpha = 0.72f))
                                .border(1.dp, if (active) palette.primaryAccent else palette.borderSubtle, RoundedCornerShape(10.dp))
                                .clickable { onSetConnectButtonScale(scaleVal) }
                                .padding(vertical = 8.dp)
                                .testTag("orb_scale_${scaleVal}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        ThemeSelectorComponent(
            currentTheme = activeColorTheme,
            onSelectTheme = onSelectColorTheme,
            compact = false
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 0.25 FREE CONFIGS, Smart Server Automation & Real Hourly Notifications
        GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("settings_free_configs_warpi_card"),
            borderColor = palette.primaryAccent.copy(alpha = 0.55f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(imageVector = Icons.Default.CloudDownload, contentDescription = null, tint = palette.primaryAccent)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "کانفیگ رایگان و اعلان‌های ساعتی",
                                color = palette.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "تنظیمات هوشمند FREE CONFIGS • نسخه ${com.example.BuildConfig.VERSION_NAME}",
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SettingSwitchRow(
                    title = "آپدیت خودکار کانفیگ‌های رایگان",
                    description = "دریافت زمان‌بندی‌شده از منابع عمومی معتبر و جایگزینی موارد خراب",
                    checked = dailyAutoUpdateEnabled,
                    onCheckedChange = onToggleDailyAutoUpdate,
                    switchTestTag = "settings_free_auto_update_switch"
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "فاصله زمانی آپدیت کانفیگ‌ها:", color = palette.textSecondary, fontSize = 11.5.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    listOf(
                        60L to "۱د",
                        300L to "۵د",
                        900L to "۱۵د",
                        3600L to "۱س",
                        21600L to "۶س"
                    ).forEach { (sec, label) ->
                        val active = freeSyncIntervalSeconds == sec
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable { onChangeFreeSyncIntervalSeconds(sec) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "فقط دریافت سرورهای سالم",
                    description = "سرورهای تایم‌اوت و قطع‌شده وارد لیست نشوند",
                    checked = freeAutomationPrefs.healthyOnly,
                    onCheckedChange = { onUpdateFreeAutomationPrefs(freeAutomationPrefs.copy(healthyOnly = it)) }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))

                SettingSwitchRow(
                    title = "مرتب‌سازی خودکار براساس پینگ",
                    description = "قرار گرفتن کمترین پینگ واقعی در صدر لیست پس از هر همگام‌سازی",
                    checked = freeAutomationPrefs.autoSortByPing,
                    onCheckedChange = { onUpdateFreeAutomationPrefs(freeAutomationPrefs.copy(autoSortByPing = it)) }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))

                SettingSwitchRow(
                    title = "اتصال خودکار به بهترین سرور",
                    description = "اتصال خودکار به کم‌پینگ‌ترین سرور پس از دریافت سرورهای رایگان",
                    checked = freeAutomationPrefs.autoConnectBest,
                    onCheckedChange = { onUpdateFreeAutomationPrefs(freeAutomationPrefs.copy(autoConnectBest = it)) }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))

                Text(text = "کشور ترجیحی:", color = palette.textSecondary, fontSize = 11.5.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "DE", "NL", "FI", "US", "GB", "FR", "TR", "SG", "AE").forEach { code ->
                        val active = freeAutomationPrefs.preferredCountry == code
                        val label = if (code == "ALL") "🌍 همه" else "${NetworkDiagnosticsUtil.countryFlagEmoji(code)} $code"
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable { onUpdateFreeAutomationPrefs(freeAutomationPrefs.copy(preferredCountry = code)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(text = "پروتکل ترجیحی:", color = palette.textSecondary, fontSize = 11.5.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "VLESS", "VMESS", "TROJAN", "HYSTERIA2", "SHADOWSOCKS", "WIREGUARD").forEach { proto ->
                        val active = freeAutomationPrefs.preferredProtocol == proto
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable { onUpdateFreeAutomationPrefs(freeAutomationPrefs.copy(preferredProtocol = proto)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (proto == "ALL") "همه" else proto,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "اعلان دریافت سرورهای جدید",
                    description = "ارسال اعلان روی صفحه گوشی هنگام یافتن سرورهای سالم جدید",
                    checked = freeAutomationPrefs.notifyNewServers,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionSingleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onUpdateFreeAutomationPrefs(freeAutomationPrefs.copy(notifyNewServers = enabled))
                    }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))

                SettingSwitchRow(
                    title = "اعلان هوشمند دوره‌ای (ساعتی)",
                    description = "ارسال یادآورها و وضعیت کمترین پینگ روی صفحه گوشی هر چند ساعت",
                    checked = periodicAlertsEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionSingleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        periodicAlertsEnabled = enabled
                        PeriodicNotificationScheduler.setSchedule(context, enabled, periodicHours)
                    },
                    switchTestTag = "periodic_notifications_toggle"
                )

                if (periodicAlertsEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        listOf(1 to "۱س", 3 to "۳س", 6 to "۶س", 12 to "۱۲س", 24 to "۲۴س").forEach { (hrs, label) ->
                            val active = periodicHours == hrs
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                    .clickable {
                                        periodicHours = hrs
                                        PeriodicNotificationScheduler.setSchedule(context, true, hrs)
                                    }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "هر $label",
                                    color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                permissionSingleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                coroutineScope.launch {
                                    val posted = PeriodicNotificationScheduler.postCuratedNotificationNow(context, isTest = true)
                                    Toast.makeText(
                                        context,
                                        if (posted) "اعلان واقعی به صفحه گوشی ارسال شد ✓" else "ابتدا مجوز اعلان را تایید کنید",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("test_periodic_notification_button"),
                        shape = RoundedCornerShape(11.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ارسال فوری اعلان روی نوار گوشی (تست واقعی)", color = palette.primaryAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { showFreeSourcesDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.bgCardElevated),
                    modifier = Modifier.fillMaxWidth().testTag("settings_manage_free_sources_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "مدیریت منابع عمومی کانفیگ (${freeConfigSources.count { it.enabled }} فعال)",
                        color = palette.primaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 0.35 Android Permissions & Background Execution Status Card
        val hasNotifPerm = remember(permRefreshTick) {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        }
        val hasCameraPerm = remember(permRefreshTick) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        }
        val hasLocationPerm = remember(permRefreshTick) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
        val isIgnoringBattery = remember(permRefreshTick) {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
        }
        val hasVpnConsent = remember(permRefreshTick) {
            runCatching { VpnService.prepare(context) == null }.getOrDefault(false)
        }

        GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("settings_permissions_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.VerifiedUser, contentDescription = null, tint = palette.accentSuccess)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = "دسترسی‌ها و مجوزهای اندروید", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Black)
                            Text(text = "اعطای واقعی دسترسی‌ها برای اعلان، باتری و تونل بدون قطع", color = palette.textSecondary, fontSize = 10.5.sp)
                        }
                    }
                    IconButton(onClick = { permRefreshTick++ }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "بروزرسانی وضعیت", tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                PermissionActionRow(
                    title = "اعلان‌های گوشی (Notifications)",
                    subtitle = "نمایش پینگ زنده و اعلان‌های ساعتی",
                    granted = hasNotifPerm,
                    onRequest = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionSingleLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))

                PermissionActionRow(
                    title = "فعالیت نامحدود پس‌زمینه (باتری)",
                    subtitle = "جلوگیری از بسته شدن VPN و اعلان ساعتی توسط اندروید",
                    granted = isIgnoringBattery,
                    onRequest = {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        runCatching { context.startActivity(intent) }.onFailure {
                            runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                        }
                    }
                )
                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))

                PermissionActionRow(
                    title = "دوربین (اسکن QR کانفیگ)",
                    subtitle = "فقط هنگام اسکن بارکد سرور استفاده می‌شود",
                    granted = hasCameraPerm,
                    onRequest = { permissionSingleLauncher.launch(Manifest.permission.CAMERA) }
                )
                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))

                PermissionActionRow(
                    title = "موقعیت شبکه (تشخیص وای‌فای محلی)",
                    subtitle = "پشتیبانی از اشتراک‌گذاری LAN و تست اتصال",
                    granted = hasLocationPerm,
                    onRequest = { permissionSingleLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
                )
                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 6.dp))

                PermissionActionRow(
                    title = "مجوز تونل سیستمی VPN",
                    subtitle = "مجوز سیستم‌عامل برای ساخت تونل رمزنگاری‌شده Xray",
                    granted = hasVpnConsent,
                    onRequest = {
                        val prep = VpnService.prepare(context)
                        if (prep != null) {
                            vpnConsentLauncher.launch(prep)
                        } else {
                            permRefreshTick++
                            Toast.makeText(context, "مجوز تونل VPN قبلاً تایید شده است ✓", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        ThemeSelectorComponent(
            currentTheme = activeColorTheme,
            onSelectTheme = onSelectColorTheme,
            compact = false
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 0.5 Secure App Entry (PIN Lock, Biometric/Fingerprint & Privacy Mask)
        GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("settings_security_card"),
            borderColor = if (isAppLockEnabled) palette.accentSuccess else palette.borderSubtle
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (isAppLockEnabled) palette.accentSuccess else palette.primaryAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "ورود امن و حریم خصوصی",
                                color = palette.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = if (isAppLockEnabled) "قفل امنیتی با رمز SHA-256 فعال است" else "قفل برنامه با رمز و اثر انگشت",
                                color = if (isAppLockEnabled) palette.accentSuccess else palette.textSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    if (isAppLockEnabled) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accentSuccess.copy(alpha = 0.16f))
                                .border(1.dp, palette.accentSuccess.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(text = "فعال ✓", color = palette.accentSuccess, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showPinSetupDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("security_setup_pin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = palette.onPrimaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isAppLockEnabled) "تغییر رمز ورود" else "تنظیم رمز ۴ تا ۸ رقمی",
                            color = palette.onPrimaryAccent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }

                    if (isAppLockEnabled) {
                        Button(
                            onClick = onLockAppNow,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.bgCardElevated),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("security_lock_now_button")
                        ) {
                            Text("قفل کن 🔒", color = palette.primaryAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (isAppLockEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = onDisableAppLock,
                        modifier = Modifier.align(Alignment.End).testTag("security_disable_lock_button")
                    ) {
                        Text("غیرفعال کردن قفل امنیتی", color = palette.accentError, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }

                    HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))

                    SettingSwitchRow(
                        title = "ورود با اثر انگشت / قفل سیستم",
                        description = "امکان باز کردن قفل با سنسور اثر انگشت یا تشخیص چهره اندروید",
                        checked = isBiometricEnabled,
                        onCheckedChange = onToggleBiometricUnlock,
                        switchTestTag = "security_biometric_toggle"
                    )
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "مخفی‌سازی آدرس IP سرورها",
                    description = "نمایش مبهم آدرس و هاست کانفیگ‌ها در لیست برای جلوگیری از دیده شدن توسط دیگران",
                    checked = hideServerAddresses,
                    onCheckedChange = onToggleHideAddresses,
                    switchTestTag = "privacy_mask_ip_toggle"
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 1. DNS Configuration Section
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Dns, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = "سرورهای DNS", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = settings.primaryDns,
                    onValueChange = {
                        settings = settings.copy(primaryDns = it)
                        onSaveSettings(settings)
                    },
                    label = { Text("DNS اصلی (پیش‌فرض: 1.1.1.1)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = settings.secondaryDns,
                    onValueChange = {
                        settings = settings.copy(secondaryDns = it)
                        onSaveSettings(settings)
                    },
                    label = { Text("DNS کمکی (پیش‌فرض: 8.8.8.8)") },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "DNS محلی Xray (Local DNS / پورت 53)",
                    description = "عبور درخواست‌های DNS از خروجی dns-out هسته Xray برای جلوگیری از نشت DNS",
                    checked = settings.enableLocalDns,
                    onCheckedChange = {
                        settings = settings.copy(enableLocalDns = it)
                        onSaveSettings(settings)
                    }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "فعال‌سازی FakeDNS",
                    description = "شتاب‌دهی پاسخ DNS و رفع اختلال در شبکه‌های دارای محدودیت UDP",
                    checked = settings.enableFakeDns,
                    onCheckedChange = {
                        settings = settings.copy(enableFakeDns = it)
                        onSaveSettings(settings)
                    }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                Text(text = "استراتژی کوئری DNS (Query Strategy):", color = palette.textSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("UseIPv4", "UseIP", "UseIPv6").forEach { qs ->
                        val active = settings.dnsStrategy == qs
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable {
                                    settings = settings.copy(dnsStrategy = qs)
                                    onSaveSettings(settings)
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = qs,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Xray Core Settings (Mux, Sniffing, AllowInsecure, Ports, LogLevel)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Security, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = "تنظیمات هسته Xray-core", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                SettingSwitchRow(
                    title = "فعال‌سازی Sniffing",
                    description = "تشخیص خودکار نام دامنه از ترافیک HTTP/TLS/QUIC برای مسیریابی دقیق",
                    checked = settings.enableSniffing,
                    onCheckedChange = {
                        settings = settings.copy(enableSniffing = it)
                        onSaveSettings(settings)
                    }
                )

                AnimatedVisibility(visible = settings.enableSniffing) {
                    Column {
                        HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                        SettingSwitchRow(
                            title = "Sniffing فقط برای مسیریابی (RouteOnly)",
                            description = "دامنه شناسایی‌شده فقط برای قوانین مسیریابی استفاده شود",
                            checked = settings.sniffingRouteOnly,
                            onCheckedChange = {
                                settings = settings.copy(sniffingRouteOnly = it)
                                onSaveSettings(settings)
                            }
                        )
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "تجمیع اتصالات (Mux)",
                    description = "کاهش تاخیر دست‌تکانی TCP برای سرورهای VLESS/VMess سازگار",
                    checked = settings.enableMux,
                    onCheckedChange = {
                        settings = settings.copy(enableMux = it)
                        onSaveSettings(settings)
                    }
                )

                AnimatedVisibility(visible = settings.enableMux) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = settings.muxConcurrency.toString(),
                            onValueChange = { raw ->
                                val v = raw.filter { it.isDigit() }.toIntOrNull() ?: 8
                                settings = settings.copy(muxConcurrency = v.coerceIn(1, 1024))
                                onSaveSettings(settings)
                            },
                            label = { Text("Mux Concurrency") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = settings.muxXudpConcurrency.toString(),
                            onValueChange = { raw ->
                                val v = raw.filter { it.isDigit() }.toIntOrNull() ?: 8
                                settings = settings.copy(muxXudpConcurrency = v.coerceIn(1, 1024))
                                onSaveSettings(settings)
                            },
                            label = { Text("XUDP Concurrency") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "پذیرش سراسری TLS ناامن (Allow Insecure)",
                    description = "در صورت خطای گواهینامه SSL سرور، اتصال بدون خطا برقرار می‌شود",
                    checked = settings.allowInsecureGlobal,
                    onCheckedChange = {
                        settings = settings.copy(allowInsecureGlobal = it)
                        onSaveSettings(settings)
                    }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "فرگمنت ضد فیلترینگ (TLS Fragment)",
                    description = "تکه‌تکه کردن ClientHello TLS برای عبور از DPI روی اینترنت همراه و مخابرات",
                    checked = settings.enableFragment,
                    onCheckedChange = {
                        settings = settings.copy(enableFragment = it)
                        onSaveSettings(settings)
                    },
                    switchTestTag = "settings_fragment_toggle"
                )

                AnimatedVisibility(visible = settings.enableFragment) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        Text(text = "حالت بسته فرگمنت (Packets):", color = palette.textSecondary, fontSize = 11.5.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("tlshello", "1-3", "1-5", "1-2").forEach { pkt ->
                                val active = settings.fragmentPackets == pkt
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (active) palette.violetAccent else palette.bgCardElevated)
                                        .clickable {
                                            settings = settings.copy(fragmentPackets = pkt)
                                            onSaveSettings(settings)
                                        }
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = pkt,
                                        color = if (active) Color.White else palette.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = settings.fragmentLength,
                                onValueChange = {
                                    settings = settings.copy(fragmentLength = it)
                                    onSaveSettings(settings)
                                },
                                label = { Text("Length (مثلاً 10-20)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = settings.fragmentInterval,
                                onValueChange = {
                                    settings = settings.copy(fragmentInterval = it)
                                    onSaveSettings(settings)
                                },
                                label = { Text("Interval (مثلاً 10-20)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                Text(text = "اثرانگشت سراسری uTLS Fingerprint (جعل مرورگر واقعی):", color = palette.textSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "" to "Auto",
                        "chrome" to "Chrome",
                        "firefox" to "Firefox",
                        "safari" to "Safari",
                        "ios" to "iOS",
                        "random" to "Random",
                        "randomized" to "Randomized"
                    ).forEach { (fpValue, fpLabel) ->
                        val active = settings.globalFingerprint == fpValue
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable {
                                    settings = settings.copy(globalFingerprint = fpValue)
                                    onSaveSettings(settings)
                                }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                                .testTag("utls_fp_${fpValue.ifBlank { "auto" }}")
                        ) {
                            Text(
                                text = fpLabel,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                Text(text = "سطح ثبت گزارش هسته (Log Level):", color = palette.textSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("warning", "info", "debug", "error", "none").forEach { lvl ->
                        val active = settings.logLevel == lvl
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable {
                                    settings = settings.copy(logLevel = lvl)
                                    onSaveSettings(settings)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = lvl.uppercase(),
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = settings.localSocksPort.toString(),
                        onValueChange = { raw ->
                            val port = raw.filter { it.isDigit() }.toIntOrNull() ?: 10808
                            if (port in 1024..65535) {
                                settings = settings.copy(localSocksPort = port)
                                onSaveSettings(settings)
                            }
                        },
                        label = { Text("پورت محلی SOCKS5") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = settings.localHttpPort.toString(),
                        onValueChange = { raw ->
                            val port = raw.filter { it.isDigit() }.toIntOrNull() ?: 10809
                            if (port in 1024..65535) {
                                settings = settings.copy(localHttpPort = port)
                                onSaveSettings(settings)
                            }
                        },
                        label = { Text("پورت محلی HTTP") },
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "اشتراک‌گذاری پروکسی با کامپیوتر و شبکه محلی (Allow LAN)",
                    description = "باز کردن پورت‌های SOCKS/HTTP روی 0.0.0.0 برای استفاده از ویندوز، مک و هات‌اسپات",
                    checked = settings.allowLanConnection,
                    onCheckedChange = {
                        settings = settings.copy(allowLanConnection = it)
                        onSaveSettings(settings)
                        onRefreshLocalLanIps()
                    },
                    switchTestTag = "allow_lan_pc_share_toggle"
                )

                AnimatedVisibility(visible = settings.allowLanConnection) {
                    val primaryLanIp = localLanIps.firstOrNull() ?: "192.168.43.1"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.bgCardElevated.copy(alpha = 0.78f))
                            .border(1.dp, palette.primaryAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(11.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Laptop, contentDescription = null, tint = palette.primaryGlow, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("مشخصات اتصال در کامپیوتر / ویندوز:", color = palette.primaryGlow, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onRefreshLocalLanIps, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Refresh, contentDescription = "بروزرسانی IP", tint = palette.primaryAccent, modifier = Modifier.size(15.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        val ipDisplay = if (localLanIps.isEmpty()) "هات‌اسپات یا وای‌فای را متصل کنید ($primaryLanIp)" else localLanIps.joinToString(" , ")
                        Text("آی‌پی محلی گوشی: $ipDisplay", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "HTTP: $primaryLanIp:${settings.localHttpPort}" to "$primaryLanIp:${settings.localHttpPort}",
                                "SOCKS5: $primaryLanIp:${settings.localSocksPort}" to "$primaryLanIp:${settings.localSocksPort}"
                            ).forEach { (label, copyVal) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(palette.bgCard)
                                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(9.dp))
                                        .clickable {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("PC Proxy", copyVal))
                                            Toast.makeText(context, "$copyVal کپی شد ✓", Toast.LENGTH_SHORT).show()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(label, color = palette.textPrimary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "در ویندوز (Settings -> Proxy) آدرس HTTP بالا را وارد کنید. پس از تغییر این گزینه، یک بار VPN را قطع و وصل کنید.",
                            color = palette.textMuted,
                            fontSize = 10.sp,
                            lineHeight = 15.sp
                        )
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                OutlinedTextField(
                    value = settings.vpnMtu.toString(),
                    onValueChange = { raw ->
                        val v = raw.filter { it.isDigit() }.toIntOrNull() ?: 1500
                        settings = settings.copy(vpnMtu = v.coerceIn(1200, 9000))
                        onSaveSettings(settings)
                    },
                    label = { Text("اندازه بسته تونل (VPN MTU - پیش‌فرض: 1500)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = settings.delayTestUrl,
                    onValueChange = {
                        settings = settings.copy(delayTestUrl = it)
                        onSaveSettings(settings)
                    },
                    label = { Text("آدرس تست پینگ واقعی (Delay Test URL)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. Routing & GeoIP/GeoSite Rules
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Tune, contentDescription = null, tint = palette.violetAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = "قوانین مسیریابی و دیتابیس Geo", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(text = "حالت مسیریابی پیش‌فرض:", color = palette.textSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))

                listOf(
                    "BYPASS_IRAN_AND_LAN" to "دور زدن سایت‌ها و آی‌پی‌های ایران + شبکه محلی",
                    "BYPASS_LAN" to "فقط دور زدن شبکه محلی (Bypass LAN)",
                    "GLOBAL_PROXY" to "سراسری — عبور تمام ترافیک از پروکسی"
                ).forEach { (mode, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                settings = settings.copy(
                                    routingMode = mode,
                                    bypassLan = mode != "GLOBAL_PROXY",
                                    bypassIran = mode == "BYPASS_IRAN_AND_LAN"
                                )
                                onSaveSettings(settings)
                            }
                            .padding(vertical = 4.dp)
                    ) {
                        RadioButton(
                            selected = settings.routingMode == mode,
                            onClick = {
                                settings = settings.copy(
                                    routingMode = mode,
                                    bypassLan = mode != "GLOBAL_PROXY",
                                    bypassIran = mode == "BYPASS_IRAN_AND_LAN"
                                )
                                onSaveSettings(settings)
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = palette.primaryAccent)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = label, color = palette.textPrimary, fontSize = 13.sp)
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "مسدودسازی تبلیغات (Block Ads)",
                    description = "حذف تبلیغات و ردیاب‌ها با استفاده از geosite:category-ads-all",
                    checked = settings.blockAds,
                    onCheckedChange = {
                        settings = settings.copy(blockAds = it)
                        onSaveSettings(settings)
                    }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "فعال‌سازی IPv6",
                    description = "مسیریابی آدرس‌های پروتکل IPv6 در تونل سیستم",
                    checked = settings.enableIpv6,
                    onCheckedChange = {
                        settings = settings.copy(enableIpv6 = it)
                        onSaveSettings(settings)
                    }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "انتقال ترافیک UDP",
                    description = "پشتیبانی از بازی‌های آنلاین، Hysteria2 و تماس صوتی",
                    checked = settings.forwardUdp,
                    onCheckedChange = {
                        settings = settings.copy(forwardUdp = it)
                        onSaveSettings(settings)
                    }
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = "مسدودسازی QUIC (UDP پورت 443)",
                    description = "اجبار یوتیوب و مرورگر به استفاده از TCP/TLS پایدار در زمان اختلال UDP روی اپراتورها",
                    checked = settings.blockQuic,
                    onCheckedChange = {
                        settings = settings.copy(blockQuic = it)
                        onSaveSettings(settings)
                    },
                    switchTestTag = "block_quic_toggle"
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                Text(text = "الگوریتم تطبیق دامنه (Domain Matcher):", color = palette.textSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("hybrid" to "Hybrid (سریع و هوشمند)", "linear" to "Linear (کم‌مصرف)").forEach { (dm, dmLabel) ->
                        val active = settings.domainMatcher == dm
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable {
                                    settings = settings.copy(domainMatcher = dm)
                                    onSaveSettings(settings)
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dmLabel,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                Text(text = "استراتژی نام دامنه (Domain Strategy):", color = palette.textSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("IPIfNonMatch", "AsIs", "IPOnDemand").forEach { ds ->
                        val active = settings.domainStrategy == ds
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable {
                                    settings = settings.copy(domainStrategy = ds)
                                    onSaveSettings(settings)
                                }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = ds,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { showCustomRulesEditor = !showCustomRulesEditor },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.bgCardElevated),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (showCustomRulesEditor) "بستن قوانین سفارشی (Direct / Proxy / Block)" else "ویرایش قوانین سفارشی (Direct / Proxy / Block)",
                        color = palette.primaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                AnimatedVisibility(visible = showCustomRulesEditor) {
                    Column(modifier = Modifier.padding(top = 10.dp)) {
                        OutlinedTextField(
                            value = settings.customDirectRules,
                            onValueChange = {
                                settings = settings.copy(customDirectRules = it)
                                onSaveSettings(settings)
                            },
                            label = { Text("دامنه/IP مستقیم (Direct) با کاما یا خط جدید") },
                            placeholder = { Text("مثال: geosite:cn, domain:ir, 192.168.1.0/24") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = settings.customProxyRules,
                            onValueChange = {
                                settings = settings.copy(customProxyRules = it)
                                onSaveSettings(settings)
                            },
                            label = { Text("دامنه/IP از پروکسی (Proxy)") },
                            placeholder = { Text("مثال: geosite:google, domain:openai.com") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = settings.customBlockRules,
                            onValueChange = {
                                settings = settings.copy(customBlockRules = it)
                                onSaveSettings(settings)
                            },
                            label = { Text("دامنه/IP مسدودشده (Block)") },
                            placeholder = { Text("مثال: domain:doubleclick.net") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4. Startup & Auto-Update Preferences
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.PowerSettingsNew, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = "راه‌اندازی خودکار و اشتراک", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                SettingSwitchRow(
                    title = "اتصال خودکار پس از روشن شدن گوشی (Start on Boot)",
                    description = "با راه‌اندازی مجدد اندروید، آخرین سرور انتخاب‌شده به صورت خودکار متصل می‌شود",
                    checked = startOnBoot,
                    onCheckedChange = onToggleStartOnBoot
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                SettingSwitchRow(
                    title = strings.batterySaverTitle,
                    description = strings.batterySaverDesc,
                    checked = settings.batterySaverMode,
                    onCheckedChange = { enabled ->
                        settings = settings.copy(batterySaverMode = enabled)
                        onSaveSettings(settings)
                    },
                    switchTestTag = "battery_saver_toggle"
                )

                HorizontalDivider(color = palette.borderSubtle, modifier = Modifier.padding(vertical = 10.dp))

                Text(text = "بازه به‌روزرسانی خودکار اشتراک‌ها:", color = palette.textSecondary, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "۱ ساعت", 3 to "۳ ساعت", 6 to "۶ ساعت", 12 to "۱۲ ساعت", 24 to "۲۴ ساعت").forEach { (hrs, label) ->
                        val active = subAutoUpdateHours == hrs
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.primaryAccent else palette.bgCardElevated)
                                .clickable { onChangeSubAutoUpdateHours(hrs) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) palette.onPrimaryAccent else palette.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 5. Split Tunneling / Per-App Routing Section
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Apps, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = "مسیریابی بر اساس برنامه‌ها (Split Tunneling)", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "تعیین کنید کدام برنامه‌ها باید از فیلترشکن استفاده کنند یا دور زده شوند.",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                listOf(
                    "ALL" to "همه برنامه‌ها (پیش‌فرض)",
                    "ALLOW_SELECTED" to "فقط برنامه‌های انتخاب‌شده",
                    "DISALLOW_SELECTED" to "همه برنامه‌ها به جز انتخاب‌شده‌ها"
                ).forEach { (mode, label) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                settings = settings.copy(perAppMode = mode)
                                onSaveSettings(settings)
                            }
                            .padding(vertical = 6.dp)
                    ) {
                        RadioButton(
                            selected = settings.perAppMode == mode,
                            onClick = {
                                settings = settings.copy(perAppMode = mode)
                                onSaveSettings(settings)
                            },
                            colors = RadioButtonDefaults.colors(selectedColor = palette.primaryAccent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = label, color = palette.textPrimary, fontSize = 14.sp)
                    }
                }

                if (settings.perAppMode != "ALL") {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { isAppSelectorOpen = true },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("انتخاب برنامه‌ها (${settings.selectedPackages.size} برنامه انتخاب شده)")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 6. Kill Switch Section (Android Native OS Always-On VPN)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Lock, contentDescription = null, tint = Color(0xFFF59E0B))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = "کیل‌سوئیچ سیستم‌عامل (Kill Switch)", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "در سیستم‌عامل اندروید، مطمئن‌ترین و واقعی‌ترین روش Kill Switch از طریق قابلیت داخلی «Always-on VPN» و «Block connections without VPN» تنظیم می‌شود. با فعال‌سازی این قابلیت، هیچ ترافیکی بدون اتصال VPN از دستگاه شما خارج نخواهد شد.",
                    color = palette.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        try {
                            val intent = Intent(Settings.ACTION_VPN_SETTINGS)
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            val fallback = Intent(Settings.ACTION_WIRELESS_SETTINGS)
                            context.startActivity(fallback)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.bgCardElevated),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("باز کردن تنظیمات VPN اندروید", color = palette.textPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 7. Permissions explanation card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = palette.textMuted)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = "مجوزهای اندروید و حریم خصوصی", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "• سرویس VpnService: ایجاد تونل امن رمزنگاری‌شده در سطح سیستم.\n" +
                        "• اعلان‌ها (Notifications): نمایش ترافیک و آمار پیوسته در نوار وضعیت.\n" +
                        "• دوربین: فقط برای اسکن بارکد QR کانفیگ‌ها.\n" +
                        "• کلیپ‌بورد: وارد کردن سریع لینک‌های کانفیگ با درخواست شما.",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 20.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 8. Live App & Xray Core Log Viewer Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Terminal, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = strings.openLogsSettingsTitle, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = strings.openLogsSettingsDesc,
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onOpenLogs,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_logs_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = palette.onPrimaryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.openLogsButton, color = palette.onPrimaryAccent, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 9. Help Guide & Share App Card
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "راهنما و اشتراک‌گذاری", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showHelpGuideDialog = true },
                        modifier = Modifier.weight(1f).testTag("settings_open_help_guide_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("صفحه راهنما", color = palette.primaryAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { sharePompNetApp(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                        modifier = Modifier.weight(1f).testTag("settings_share_app_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = palette.onPrimaryAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("اشتراک‌گذاری برنامه", color = palette.onPrimaryAccent, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(60.dp))
    }

    if (isAppSelectorOpen) {
        AppSelectorDialog(
            selectedPackages = settings.selectedPackages,
            onDismiss = { isAppSelectorOpen = false },
            onSave = { updated ->
                settings = settings.copy(selectedPackages = updated)
                onSaveSettings(settings)
                isAppSelectorOpen = false
            }
        )
    }

    if (showPinSetupDialog) {
        PinSetupDialog(
            isChangingExisting = isAppLockEnabled,
            onDismiss = { showPinSetupDialog = false },
            onSavePin = { pin ->
                if (onEnableAppPin(pin)) {
                    showPinSetupDialog = false
                }
            }
        )
    }

    if (showFreeSourcesDialog) {
        FreeConfigSourcesDialog(
            sources = freeConfigSources,
            onToggleSource = onToggleFreeConfigSource,
            onAddSource = onAddFreeConfigSource,
            onRemoveSource = onRemoveFreeConfigSource,
            onResetDefaults = onResetFreeConfigSources,
            onDismiss = { showFreeSourcesDialog = false }
        )
    }

    if (showHelpGuideDialog) {
        AppHelpGuideDialog(onDismiss = { showHelpGuideDialog = false })
    }
}

@Composable
private fun PermissionActionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    val palette = PompColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Text(text = subtitle, color = palette.textMuted, fontSize = 10.sp)
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.accentSuccess.copy(alpha = 0.16f))
                    .border(1.dp, palette.accentSuccess.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text("مجاز ✓", color = palette.accentSuccess, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        } else {
            Button(
                onClick = onRequest,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Text("اجازه دادن", color = palette.onPrimaryAccent, fontSize = 10.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun PinSetupDialog(
    isChangingExisting: Boolean,
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit
) {
    val palette = PompColors.current
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("pin_setup_dialog"),
            frostAlpha = 0.90f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isChangingExisting) "تغییر رمز ورود امن" else "تنظیم رمز ورود امن",
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "یک رمز عددی ۴ تا ۸ رقمی وارد کنید (رمز با هش امن SHA-256 ذخیره می‌شود).",
                    color = palette.textSecondary,
                    fontSize = 11.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { raw ->
                        pin1 = raw.filter { it.isDigit() }.take(8)
                        err = null
                    },
                    label = { Text("رمز عددی جدید (۴ تا ۸ رقم)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pin_setup_input_1")
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { raw ->
                        pin2 = raw.filter { it.isDigit() }.take(8)
                        err = null
                    },
                    label = { Text("تکرار رمز جدید") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pin_setup_input_2")
                )
                if (err != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = err!!, color = palette.accentError, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("انصراف", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            when {
                                pin1.length !in 4..8 -> err = "رمز باید بین ۴ تا ۸ رقم عددی باشد"
                                pin1 != pin2 -> err = "رمز و تکرار آن یکسان نیستند"
                                else -> onSavePin(pin1)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                        modifier = Modifier.testTag("pin_setup_confirm_button")
                    ) {
                        Text("ثبت رمز", color = palette.onPrimaryAccent, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String? = null
) {
    val palette = PompColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = description, color = palette.textSecondary, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onPrimaryAccent,
                checkedTrackColor = palette.primaryAccent,
                uncheckedThumbColor = palette.textMuted,
                uncheckedTrackColor = palette.bgCardElevated
            )
        )
    }
}

@Composable
fun AppSelectorDialog(
    selectedPackages: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    val context = LocalContext.current
    val palette = PompColors.current
    var currentSelection by remember { mutableStateOf(selectedPackages.toMutableSet()) }
    var installedApps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val seen = LinkedHashMap<String, InstalledAppItem>()
            // 1. Query launchable apps cleanly using <queries> ACTION_MAIN + CATEGORY_LAUNCHER
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = pm.queryIntentActivities(launcherIntent, 0)
            resolved.forEach { info ->
                val pkg = info.activityInfo?.packageName ?: return@forEach
                if (pkg == context.packageName) return@forEach
                val appInfo = info.activityInfo?.applicationInfo
                val isSys = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val label = info.loadLabel(pm)?.toString()?.ifBlank { pkg } ?: pkg
                seen[pkg] = InstalledAppItem(pkg, label, isSys)
            }
            // 2. Include user-installed apps if any lack a launcher activity
            runCatching {
                pm.getInstalledApplications(0).forEach { appInfo ->
                    if (appInfo.packageName == context.packageName) return@forEach
                    val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    if (!seen.containsKey(appInfo.packageName)) {
                        seen[appInfo.packageName] = InstalledAppItem(
                            packageName = appInfo.packageName,
                            appName = pm.getApplicationLabel(appInfo).toString(),
                            isSystem = isSys
                        )
                    }
                }
            }
            seen.values.sortedBy { it.appName.lowercase() }
        }
        installedApps = loaded
        isLoading = false
    }

    val filteredApps = remember(installedApps, searchQuery, showSystemApps) {
        val q = searchQuery.trim().lowercase()
        installedApps.filter { app ->
            (showSystemApps || !app.isSystem || currentSelection.contains(app.packageName)) &&
                (q.isBlank() || app.appName.lowercase().contains(q) || app.packageName.lowercase().contains(q))
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .height(540.dp)
                .padding(vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    text = "انتخاب برنامه‌ها (Per-App Proxy)",
                    color = palette.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${currentSelection.size} برنامه انتخاب شده",
                    color = palette.primaryAccent,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("جستجوی نام برنامه یا پکیج", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showSystemApps = !showSystemApps }) {
                        Text(
                            text = if (showSystemApps) "✓ نمایش برنامه‌های سیستمی" else "نمایش برنامه‌های سیستمی",
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                    TextButton(onClick = { currentSelection = mutableSetOf() }) {
                        Text("پاک کردن همه", color = palette.accentError, fontSize = 11.sp)
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(text = "در حال بارگیری برنامه‌ها…", color = palette.textSecondary)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val isChecked = currentSelection.contains(app.packageName)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (isChecked) {
                                            currentSelection.remove(app.packageName)
                                        } else {
                                            currentSelection.add(app.packageName)
                                        }
                                        currentSelection = currentSelection.toMutableSet()
                                    }
                                    .padding(vertical = 5.dp, horizontal = 8.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked) {
                                            currentSelection.add(app.packageName)
                                        } else {
                                            currentSelection.remove(app.packageName)
                                        }
                                        currentSelection = currentSelection.toMutableSet()
                                    }
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(text = app.appName, color = palette.textPrimary, fontSize = 13.5.sp)
                                    Text(text = app.packageName, color = palette.textMuted, fontSize = 10.5.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("انصراف", color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(currentSelection) },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent)
                    ) {
                        Text("اعمال")
                    }
                }
            }
        }
    }
}
