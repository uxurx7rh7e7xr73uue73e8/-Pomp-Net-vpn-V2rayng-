package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ExclusiveSubscriptions
import com.example.data.model.Subscription
import com.example.data.model.SubscriptionUsageInfo
import com.example.ui.components.GlassCard
import com.example.ui.theme.PompColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SubscriptionScreen(
    subscriptions: List<Subscription>,
    usageMap: Map<Long, SubscriptionUsageInfo> = emptyMap(),
    onAddSubscription: (name: String, url: String, autoUpdate: Boolean, onResult: (Boolean, String) -> Unit) -> Unit,
    onUpdateSubscription: (Subscription, onResult: (Boolean, String) -> Unit) -> Unit,
    onEditSubscription: (Subscription) -> Unit = {},
    onDeleteSubscription: (Subscription, deleteServers: Boolean) -> Unit,
    onOpenQrScanner: () -> Unit = {},
    onImportFromClipboardOrKeyboard: (String) -> Int = { 0 },
    onFetchFreeConfigs: () -> Unit = {},
    onUpdateAllSubscriptions: () -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val palette = PompColors.current
    var isAddingDialog by remember { mutableStateOf(false) }
    var isKeyboardImportDialog by remember { mutableStateOf(false) }
    var isHamburgerMenuOpen by remember { mutableStateOf(false) }
    var isMoreMenuOpen by remember { mutableStateOf(false) }
    var editingSub by remember { mutableStateOf<Subscription?>(null) }
    var updatingSubId by remember { mutableStateOf<Long?>(null) }
    var subToDelete by remember { mutableStateOf<Subscription?>(null) }

    fun triggerUpdateAll() {
        onUpdateAllSubscriptions()
        subscriptions.forEach { sub ->
            updatingSubId = sub.id
            onUpdateSubscription(sub) { _, msg ->
                updatingSubId = null
                Toast.makeText(context, "${sub.name}: $msg", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    // Top Three-Lines Menu (☰) right in Subscriptions header
                    Box {
                        IconButton(
                            onClick = { isHamburgerMenuOpen = true },
                            modifier = Modifier.testTag("sub_hamburger_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Menu,
                                contentDescription = "منوی اشتراک، اسکن و کیبورد",
                                tint = palette.cyberGlow
                            )
                        }
                        DropdownMenu(
                            expanded = isHamburgerMenuOpen,
                            onDismissRequest = { isHamburgerMenuOpen = false },
                            modifier = Modifier
                                .background(palette.bgCard)
                                .border(1.2.dp, palette.secondaryAccent, RoundedCornerShape(12.dp))
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "📷 اسکن بارکد QR با دوربین",
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = palette.cyberGlow)
                                },
                                onClick = {
                                    isHamburgerMenuOpen = false
                                    onOpenQrScanner()
                                },
                                modifier = Modifier.testTag("sub_menu_qr_scan")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "⌨️ وارد کردن با کیبورد / کلیپ‌بورد",
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Keyboard, contentDescription = null, tint = palette.violetAccent)
                                },
                                onClick = {
                                    isHamburgerMenuOpen = false
                                    isKeyboardImportDialog = true
                                },
                                modifier = Modifier.testTag("sub_menu_keyboard_paste")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "🔗 افزودن اشتراک با لینک URL",
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Link, contentDescription = null, tint = palette.primaryAccent)
                                },
                                onClick = {
                                    isHamburgerMenuOpen = false
                                    isAddingDialog = true
                                },
                                modifier = Modifier.testTag("sub_menu_add_url")
                            )
                            HorizontalDivider(color = palette.borderSubtle)
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "🌐 دریافت کانفیگ رایگان (گیت‌هاب و کانال‌ها)",
                                        color = palette.accentSuccess,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, tint = palette.accentSuccess)
                                },
                                onClick = {
                                    isHamburgerMenuOpen = false
                                    onFetchFreeConfigs()
                                },
                                modifier = Modifier.testTag("sub_menu_fetch_free")
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "🔄 آپدیت همه اشتراک‌ها",
                                        color = palette.primaryGlow,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Refresh, contentDescription = null, tint = palette.primaryGlow)
                                },
                                onClick = {
                                    isHamburgerMenuOpen = false
                                    triggerUpdateAll()
                                },
                                modifier = Modifier.testTag("sub_menu_update_all")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    Text(
                        text = "مدیریت اشتراک‌ها (${subscriptions.size})",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { triggerUpdateAll() },
                        enabled = subscriptions.isNotEmpty() && updatingSubId == null,
                        modifier = Modifier.testTag("update_all_subs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = "به‌روزرسانی همه",
                            tint = palette.primaryAccent
                        )
                    }

                    // Secondary Three-Dots Quick Menu (⋮)
                    Box {
                        IconButton(
                            onClick = { isMoreMenuOpen = true },
                            modifier = Modifier.testTag("sub_more_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "گزینه‌های بیشتر اشتراک",
                                tint = palette.violetAccent
                            )
                        }
                        DropdownMenu(
                            expanded = isMoreMenuOpen,
                            onDismissRequest = { isMoreMenuOpen = false },
                            modifier = Modifier
                                .background(palette.bgCard)
                                .border(1.2.dp, palette.primaryAccent, RoundedCornerShape(12.dp))
                        ) {
                            DropdownMenuItem(
                                text = { Text("📷 اسکن بارکد QR", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                onClick = {
                                    isMoreMenuOpen = false
                                    onOpenQrScanner()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("⌨️ ورود با کیبورد و کلیپ‌بورد", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                onClick = {
                                    isMoreMenuOpen = false
                                    isKeyboardImportDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("🌐 دریافت کانفیگ رایگان", color = palette.accentSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                                onClick = {
                                    isMoreMenuOpen = false
                                    onFetchFreeConfigs()
                                }
                            )
                        }
                    }
                }
            }

            if (subscriptions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Subscriptions,
                            contentDescription = null,
                            tint = palette.textMuted,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "هنوز هیچ لینک اشتراکی ثبت نشده است",
                            color = palette.textSecondary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "با زدن دکمه + لینک سابسکریپشن خود را وارد کنید تا سرورها به صورت خودکار بارگیری و بروزرسانی شوند.",
                            color = palette.textMuted,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                val sortedSubs = remember(subscriptions) {
                    subscriptions.sortedWith(
                        compareBy<Subscription> { ExclusiveSubscriptions.displaySortPriority(it) }
                            .thenBy { it.id }
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(sortedSubs, key = { it.id }) { sub ->
                        val isUpdating = updatingSubId == sub.id
                        val isProtectedSub = ExclusiveSubscriptions.isProtectedSubscription(sub)
                        SubscriptionCardItem(
                            subscription = sub,
                            usageInfo = usageMap[sub.id],
                            isUpdating = isUpdating,
                            onUpdate = {
                                updatingSubId = sub.id
                                onUpdateSubscription(sub) { _, msg ->
                                    updatingSubId = null
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            onEdit = { if (!isProtectedSub) editingSub = sub },
                            onToggleAutoUpdate = { enabled ->
                                onEditSubscription(sub.copy(autoUpdate = enabled))
                            },
                            onDelete = { if (!isProtectedSub) subToDelete = sub }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { isAddingDialog = true },
            containerColor = palette.primaryAccent,
            contentColor = palette.onPrimaryAccent,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_subscription_fab")
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "افزودن اشتراک")
        }
    }

    // Keyboard & Clipboard Direct Import Dialog inside Subscriptions
    if (isKeyboardImportDialog) {
        var rawConfigText by remember { mutableStateOf("") }

        Dialog(
            onDismissRequest = { isKeyboardImportDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 420.dp)
                    .testTag("sub_keyboard_import_dialog"),
                borderColor = palette.violetAccent,
                frostAlpha = 0.97f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "⌨️ افزودن کانفیگ / لینک از کیبورد",
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black
                        )
                        IconButton(onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
                            if (clipText.isNotEmpty()) {
                                rawConfigText = clipText
                            } else {
                                Toast.makeText(context, "متنی در کلیپ‌بورد یافت نشد", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = "چسباندن", tint = palette.cyberGlow)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "لینک اشتراک (https://...) یا کانفیگ‌های VLESS / VMess / Trojan / Hysteria2 را تایپ یا پیست کنید:",
                        color = palette.textSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = rawConfigText,
                        onValueChange = { rawConfigText = it },
                        placeholder = { Text("vless://... یا https://...", fontSize = 11.sp) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.cyberGlow,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp, max = 148.dp)
                            .testTag("sub_keyboard_input")
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                isKeyboardImportDialog = false
                                onOpenQrScanner()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = palette.cyberGlow, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("اسکن QR", color = palette.cyberGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                val trimmed = rawConfigText.trim()
                                if (trimmed.isBlank()) {
                                    Toast.makeText(context, "لطفاً لینک یا کانفیگ را وارد کنید", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                if (trimmed.startsWith("http", ignoreCase = true) && !trimmed.contains("\n") && !trimmed.contains("vless://")) {
                                    onAddSubscription("اشتراک جدید ${subscriptions.size + 1}", trimmed, true) { _, msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                    isKeyboardImportDialog = false
                                } else {
                                    val count = onImportFromClipboardOrKeyboard(trimmed)
                                    if (count > 0) {
                                        Toast.makeText(context, "✅ $count کانفیگ واقعی با موفقیت اضافه شد", Toast.LENGTH_SHORT).show()
                                        isKeyboardImportDialog = false
                                    } else {
                                        Toast.makeText(context, "هیچ کانفیگ معتبری شناسایی نشد", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent),
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("sub_keyboard_submit")
                        ) {
                            Text("ثبت و افزودن ✓", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }

    // Add Subscription Dialog
    if (isAddingDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var autoUpdate by remember { mutableStateOf(true) }
        var isSubmitting by remember { mutableStateOf(false) }

        Dialog(onDismissRequest = { if (!isSubmitting) isAddingDialog = false }) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                frostAlpha = 0.97f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "افزودن لینک اشتراک جدید",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("عنوان اشتراک (اختیاری)") },
                        placeholder = { Text("مثال: اشتراک یک‌ماهه PompNet") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("آدرس URL اشتراک (Subscription URL)") },
                        placeholder = { Text("https://...") },
                        trailingIcon = {
                            IconButton(onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.trim().orEmpty()
                                if (clipText.startsWith("http", ignoreCase = true)) {
                                    url = clipText
                                } else {
                                    Toast.makeText(context, "لینک اشتراک در کلیپ‌بورد یافت نشد", Toast.LENGTH_SHORT).show()
                                }
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "چسباندن لینک", tint = palette.primaryAccent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "به‌روزرسانی خودکار دوره‌ای", color = palette.textSecondary, fontSize = 13.sp)
                        Switch(
                            checked = autoUpdate,
                            onCheckedChange = { autoUpdate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimaryAccent,
                                checkedTrackColor = palette.primaryAccent
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { isAddingDialog = false },
                            enabled = !isSubmitting
                        ) {
                            Text("انصراف", color = palette.textSecondary)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Button(
                            onClick = {
                                if (url.isBlank()) {
                                    Toast.makeText(context, "لطفاً آدرس لینک اشتراک را وارد کنید", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isSubmitting = true
                                val title = if (name.isBlank()) "اشتراک ${subscriptions.size + 1}" else name.trim()
                                onAddSubscription(title, url.trim(), autoUpdate) { _, msg ->
                                    isSubmitting = false
                                    isAddingDialog = false
                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isSubmitting,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("بارگیری و افزودن", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Subscription Dialog (never opens for protected exclusive subscriptions)
    if (editingSub != null && !ExclusiveSubscriptions.isProtectedSubscription(editingSub!!)) {
        val current = editingSub!!
        var name by remember(current) { mutableStateOf(current.name) }
        var url by remember(current) { mutableStateOf(current.url) }
        var autoUpdate by remember(current) { mutableStateOf(current.autoUpdate) }

        Dialog(onDismissRequest = { editingSub = null }) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                frostAlpha = 0.97f
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(
                        text = "ویرایش اشتراک",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("عنوان اشتراک") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("آدرس URL") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "به‌روزرسانی خودکار", color = palette.textSecondary, fontSize = 13.sp)
                        Switch(
                            checked = autoUpdate,
                            onCheckedChange = { autoUpdate = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onPrimaryAccent,
                                checkedTrackColor = palette.primaryAccent
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { editingSub = null }) {
                            Text("انصراف", color = palette.textSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (url.isNotBlank()) {
                                    onEditSubscription(
                                        current.copy(
                                            name = name.ifBlank { current.name },
                                            url = url.trim(),
                                            autoUpdate = autoUpdate
                                        )
                                    )
                                    editingSub = null
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent)
                        ) {
                            Text("ذخیره تغییرات", color = Color.White)
                        }
                    }
                }
            }
        }
    }

    // Delete confirmation dialog (never opens for protected exclusive subscriptions)
    if (subToDelete != null && !ExclusiveSubscriptions.isProtectedSubscription(subToDelete!!)) {
        var deleteAttachedServers by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { subToDelete = null },
            containerColor = palette.bgCard,
            title = { Text("حذف اشتراک", color = palette.textPrimary) },
            text = {
                Column {
                    Text(
                        text = "آیا از حذف اشتراک «${subToDelete!!.name}» اطمینان دارید؟",
                        color = palette.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { deleteAttachedServers = !deleteAttachedServers }
                    ) {
                        Checkbox(
                            checked = deleteAttachedServers,
                            onCheckedChange = { deleteAttachedServers = it }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "کانفیگ‌های مربوط به این اشتراک نیز حذف شوند (${subToDelete!!.serverCount} سرور)",
                            color = palette.textPrimary,
                            fontSize = 13.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sub = subToDelete!!
                        subToDelete = null
                        onDeleteSubscription(sub, deleteAttachedServers)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentError)
                ) {
                    Text("حذف", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { subToDelete = null }) {
                    Text("انصراف", color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
fun SubscriptionCardItem(
    subscription: Subscription,
    usageInfo: SubscriptionUsageInfo?,
    isUpdating: Boolean,
    onUpdate: () -> Unit,
    onEdit: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val palette = PompColors.current
    val protectedSpec = remember(subscription.id, subscription.url) {
        ExclusiveSubscriptions.findSpecForSubscription(subscription)
    }
    val isProtected = remember(subscription.id, subscription.url, protectedSpec) {
        protectedSpec != null || ExclusiveSubscriptions.isProtectedSubscription(subscription)
    }
    val linkAccent = when (protectedSpec?.index) {
        4 -> Color(0xFFF59E0B)
        5 -> palette.violetAccent
        1 -> palette.cyberGlow
        2 -> Color(0xFFA855F7)
        3 -> palette.accentSuccess
        else -> palette.primaryAccent
    }
    val dateStr = if (subscription.lastUpdate > 0) {
        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(subscription.lastUpdate))
    } else {
        "هنوز به‌روزرسانی نشده"
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("subscription_card_${subscription.id}"),
        borderColor = if (isProtected) linkAccent.copy(alpha = 0.65f) else palette.borderSubtle
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isProtected) linkAccent.copy(alpha = 0.20f) else palette.deepAccent.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (protectedSpec != null) {
                            Text(
                                text = when (protectedSpec.index) {
                                    4 -> "T1"
                                    5 -> "PM"
                                    else -> ExclusiveSubscriptions.toPersianDigits(protectedSpec.index)
                                },
                                color = linkAccent,
                                fontSize = if (protectedSpec.index == 4 || protectedSpec.index == 5) 13.sp else 16.sp,
                                fontWeight = FontWeight.Black
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = subscription.name,
                            color = palette.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (protectedSpec != null) {
                            Text(
                                text = protectedSpec.linkRoleFa,
                                color = linkAccent,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${subscription.serverCount} سرور",
                                color = palette.primaryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (subscription.autoUpdate) palette.accentSuccess.copy(alpha = 0.16f) else palette.bgCardElevated)
                                    .clickable { onToggleAutoUpdate(!subscription.autoUpdate) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (subscription.autoUpdate) "آپدیت خودکار ✓" else "آپدیت دستی",
                                    color = if (subscription.autoUpdate) palette.accentSuccess else palette.textMuted,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onUpdate,
                        enabled = !isUpdating
                    ) {
                        if (isUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = palette.primaryAccent,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "به‌روزرسانی",
                                tint = palette.primaryAccent
                            )
                        }
                    }

                    if (!isProtected) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "ویرایش",
                                tint = palette.violetAccent
                            )
                        }

                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "حذف",
                                tint = palette.accentError
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(linkAccent.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "🔒 ${protectedSpec?.linkBadgeFa ?: "اختصاصی اپ"}",
                                color = linkAccent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (usageInfo != null && (usageInfo.totalBytes > 0L || usageInfo.usedBytes > 0L || usageInfo.expireEpochSeconds > 0L)) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.8f))
                        .padding(10.dp)
                ) {
                    if (usageInfo.totalBytes > 0L) {
                        val progress = (usageInfo.usedBytes.toFloat() / usageInfo.totalBytes.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "حجم مصرفی: ${formatBytesShort(usageInfo.usedBytes)}",
                                color = palette.textPrimary,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "کل: ${formatBytesShort(usageInfo.totalBytes)}",
                                color = palette.primaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (progress > 0.85f) palette.accentError else palette.primaryAccent,
                            trackColor = palette.borderSubtle,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    } else if (usageInfo.usedBytes > 0L) {
                        Text(
                            text = "ترافیک مصرف‌شده: ${formatBytesShort(usageInfo.usedBytes)}",
                            color = palette.primaryAccent,
                            fontSize = 11.sp
                        )
                    }

                    if (usageInfo.expireEpochSeconds > 0L) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val expireDate = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())
                            .format(Date(usageInfo.expireEpochSeconds * 1000L))
                        Text(
                            text = "تاریخ انقضا: $expireDate",
                            color = palette.textSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = when {
                    protectedSpec != null -> protectedSpec.maskedUrlDisplay
                    isProtected -> ExclusiveSubscriptions.PROTECTED_URL_DISPLAY
                    else -> subscription.url
                },
                color = if (isProtected) linkAccent else palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "آخرین به‌روزرسانی: $dateStr",
                    color = palette.textMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

private fun formatBytesShort(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}
