package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GlassCard
import com.example.ui.components.TelegramIcon
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.PompStrings
import com.example.ui.theme.PompColors
import com.example.ui.utils.TelegramUtils

@Composable
fun VipPurchaseScreen(
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val palette = PompColors.current
    val strings = PompStrings.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    var showContent by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        showContent = true
    }

    val infiniteTransition = rememberInfiniteTransition(label = "vip_shimmer")
    val ctaScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cta_pulse"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "border_glow"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = showContent,
            enter = fadeIn(tween(350)) + slideInVertically(tween(400)) { -28 }
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                borderColor = palette.primaryAccent.copy(alpha = glowAlpha),
                borderWidth = 1.5.dp,
                frostAlpha = 0.68f
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        palette.primaryAccent.copy(alpha = 0.35f),
                                        palette.deepAccent.copy(alpha = 0.55f)
                                    )
                                )
                            )
                            .border(1.5.dp, palette.primaryAccent.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Diamond,
                            contentDescription = strings.vipScreenTitle,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = strings.vipScreenTitle,
                        color = palette.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = strings.vipScreenBody,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (palette.isLight) palette.bgCardElevated.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.42f))
                            .border(1.dp, palette.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TelegramIcon(size = 24.dp, tint = palette.primaryAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.vipDirectHandleLabel,
                                    color = palette.textMuted,
                                    fontSize = 11.sp
                                )
                                Text(
                                    text = TelegramUtils.ADMIN_HANDLE,
                                    color = palette.primaryAccent,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.accentSuccess.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = strings.vipInstantDelivery,
                                color = palette.accentSuccess,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { TelegramUtils.openChat(context, TelegramUtils.ADMIN_ID) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = palette.onPrimaryAccent
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .scale(ctaScale)
                            .testTag("vip_screen_buy_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.vipMessageBtn,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(TelegramUtils.ADMIN_HANDLE))
                            Toast.makeText(
                                context,
                                if (isEn) "${TelegramUtils.ADMIN_HANDLE} copied ✓" else "آیدی ${TelegramUtils.ADMIN_HANDLE} کپی شد ✓",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("vip_screen_copy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = strings.vipCopyIdBtn,
                            tint = palette.violetAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.vipCopyIdBtn,
                            color = palette.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        AnimatedVisibility(
            visible = showContent,
            enter = fadeIn(tween(500, delayMillis = 100)) + slideInVertically(tween(500, delayMillis = 100)) { 30 }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.vipWhyTitle,
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)
                )

                VipFeatureRow(
                    icon = Icons.Default.Bolt,
                    tint = palette.primaryAccent,
                    title = if (isEn) "Dedicated High Speed (Single-User)" else "سرعت واقعی و تک‌کاربره (بدون افت سرعت)",
                    subtitle = if (isEn) "Private bandwidth with zero crowding; ideal for 4K YouTube, Telegram, Instagram, and downloads."
                    else "پهنای باند اختصاصی بدون شلوغی؛ مناسب دانلود سنگین، یوتیوب 4K، تلگرام و اینستاگرام بدون لگ."
                )

                VipFeatureRow(
                    icon = Icons.Default.SportsEsports,
                    tint = palette.accentSuccess,
                    title = if (isEn) "Ultra-Low Ping for Gaming" else "پینگ پایین و ثابت برای گیمرها",
                    subtitle = if (isEn) "Near-zero jitter & 0% packet loss for PUBG Mobile, Call of Duty, and online matches."
                    else "جیتر نزدیک به صفر و پکت‌لاس ۰٪ برای پابجی موبایل، کالاف دیوتی، کلش و بازی‌های آنلاین."
                )

                VipFeatureRow(
                    icon = Icons.Default.Shield,
                    tint = palette.violetAccent,
                    title = if (isEn) "Works Across All Carriers" else "سازگار با همه اپراتورهای ایران",
                    subtitle = if (isEn) "Stable VLESS Reality, XHTTP & Hysteria2 servers tuned for every ISP & mobile network."
                    else "کانفیگ‌های تمیز VLESS Reality، XHTTP و Hysteria2 پایدار روی همراه اول، ایرانسل، رایتل و مخابرات."
                )

                VipFeatureRow(
                    icon = Icons.Default.Speed,
                    tint = Color(0xFFF59E0B),
                    title = if (isEn) "24/7 Support & Full Replacement Guarantee" else "پشتیبانی و گارانتی تعویض تا آخرین روز",
                    subtitle = if (isEn) "Direct Telegram support (@NovaTunneli) throughout your entire subscription period."
                    else "در هر لحظه پشتیبانی مستقیم در تلگرام (@NovaTunneli) و تضمین کارکرد کامل در طول اشتراک."
                )

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = palette.accentSuccess,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isEn) {
                                "Simply message @NovaTunneli to receive the fastest dedicated config matched to your connection."
                            } else {
                                "کافیست پیام «خرید کانفیگ اختصاصی» را به @NovaTunneli بفرستید تا متناسب با اینترنت شما بهترین سرور ارسال شود."
                            },
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // CONTACT US SECTION UNDER VIP SCREEN
        AnimatedVisibility(
            visible = showContent,
            enter = fadeIn(tween(500, delayMillis = 180)) + slideInVertically(tween(500, delayMillis = 180)) { 36 }
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = palette.secondaryAccent.copy(alpha = 0.55f),
                borderWidth = 1.3.dp
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isEn) "Contact Us & Official Channels" else "ارتباط با ما و راه‌های ارتباطی رسمی",
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isEn) "MoeinVenom & PompNet Official Network" else "شبکه رسمی معین ونوم و پمپ‌نت",
                        color = palette.primaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    val contacts = listOf(
                        Triple("آیدی معین ونوم", "@moeinvenom", "https://t.me/moeinvenom"),
                        Triple("چنل مجموعه پمپ نت محمد", "@pompnet", "https://t.me/pompnet"),
                        Triple("آیدی گپ معین ونوم", "@moeinvenomgp", "https://t.me/moeinvenomgp"),
                        Triple("گپ مجموعه پمپ نت محمد", "@pompnett", "https://t.me/pompnett"),
                        Triple("آیدی پشتیبانی معین ونوم", "@moeinvenom_sup", "https://t.me/moeinvenom_sup"),
                        Triple("پشتیبانی تیم پمپ نت محمد", "@NovaTunneli", "https://t.me/NovaTunneli")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        contacts.forEach { (label, handle, _) ->
                            val cleanTag = handle.removePrefix("@")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.bgCardElevated.copy(alpha = 0.78f))
                                    .border(1.dp, palette.violetAccent.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                                    .clickable { TelegramUtils.openChat(context, handle) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("vip_contact_$cleanTag"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    TelegramIcon(size = 20.dp, tint = palette.cyberGlow)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = label,
                                        color = palette.textSecondary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = handle,
                                        color = palette.primaryAccent,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(palette.cyberGlow.copy(alpha = 0.14f))
                                            .border(1.dp, palette.cyberGlow.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = handle,
                                            tint = palette.cyberGlow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun VipFeatureRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String
) {
    val palette = PompColors.current
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.16f))
                    .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
