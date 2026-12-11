package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.components.GlassCard
import com.example.ui.components.PompLogo
import com.example.ui.components.TelegramIcon
import com.example.ui.theme.PompColors
import com.example.ui.utils.TelegramUtils

@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = PompColors.current
    val siteUrl = "https://ais-dev-y5tbattlzmc5t4jeo5b5l7-591879487657.europe-west1.run.app"

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            frostAlpha = 0.88f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PompLogo(
                    size = 76.dp,
                    isGlowing = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "POMP NET MOHAMMAD & MoeinVenom",
                    color = palette.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "v2rayNG Engine • Xray-core v26 Native TUN",
                    color = palette.primaryAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    palette.violetAccent.copy(alpha = if (palette.isLight) 0.16f else 0.35f),
                                    palette.primaryAccent.copy(alpha = if (palette.isLight) 0.14f else 0.25f)
                                )
                            )
                        )
                        .border(1.dp, palette.primaryAccent.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "🚀 ساخت و توسعه توسط تیم POMP NET MOHAMMAD • با سپاس ویژه از معین ونوم (سرورهای اختصاصی اپ متعلق به MoeinVenom است 💎)",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "نسخه ${com.example.BuildConfig.VERSION_NAME} • هسته واقعی Xray-core + hev-socks5-tunnel",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = palette.borderSubtle)
                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.72f))
                        .border(1.dp, palette.primaryAccent.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "مجوز منبع‌باز و انتساب قانونی (GPL-3.0)",
                        color = palette.primaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• بر پایه سورس رسمی 2dust/v2rayNG تحت مجوز GNU General Public License v3.0 (GPL-3.0)\n" +
                            "• هسته شبکه: XTLS/Xray-core (MPL-2.0) و 2dust/AndroidLibXrayLite\n" +
                            "• موتور تونل: heiher/hev-socks5-tunnel (MIT)",
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                        lineHeight = 16.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.78f))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Designed by MR: Mohammad Nazi",
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "x-ui panel | سریع، امن، پایدار",
                        color = palette.primaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = { TelegramUtils.openChat(context, "NovaTunneli") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0088CC)),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        TelegramIcon(size = 18.dp, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("💬 پشتیبانی تیم پمپ‌نت (@NovaTunneli)", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = { TelegramUtils.openChat(context, "moeinvenom") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("👑 آیدی معین ونوم (@moeinvenom)", fontSize = 11.sp, color = Color(0xFF34D399), fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/pompnett"))
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("💬 لینک گپ مجموعه (@pompnett)", fontSize = 11.sp, color = palette.primaryAccent)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/pompnet"))
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📢 کانال رسمی مجموعه (@pompnet)", fontSize = 11.sp, color = palette.textPrimary)
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/polpnet"))
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("⚡ کانال دوم مجموعه (@polpnet)", fontSize = 11.sp, color = palette.violetAccent)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(siteUrl))
                            context.startActivity(intent)
                        } catch (_: Exception) {}
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        "🌐 ورود به سایت رسمی و دانلود نسخه جدید APK",
                        fontSize = 12.sp,
                        color = palette.onPrimaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = { com.example.ui.components.sharePompNetApp(context) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("📤 اشتراک‌گذاری برنامه با دوستان", fontSize = 12.sp, color = palette.primaryAccent, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("بستن", fontSize = 13.sp, color = Color.White)
                }
            }
        }
    }
}
