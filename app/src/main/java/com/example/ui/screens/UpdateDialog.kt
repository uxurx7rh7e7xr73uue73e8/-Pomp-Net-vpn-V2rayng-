package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.ReleaseApkAsset
import com.example.ui.BinaryDownloadState
import com.example.ui.ReleaseCheckState
import com.example.ui.components.GlassCard
import com.example.ui.components.PompLogo
import com.example.ui.theme.PompColors

@Composable
fun UpdateDialog(
    releaseCheckState: ReleaseCheckState = ReleaseCheckState.Idle,
    binaryDownloadState: BinaryDownloadState = BinaryDownloadState.Idle,
    onCheckLatestRelease: (Boolean) -> Unit = {},
    onDownloadVerifiedBinary: (ReleaseApkAsset) -> Unit = {},
    onDismiss: () -> Unit,
    onOpenPlayStoreGuide: () -> Unit
) {
    val context = LocalContext.current
    val palette = PompColors.current
    val siteUrl = "https://ais-pre-y5tbattlzmc5t4jeo5b5l7-591879487657.europe-west1.run.app"
    val downloadApkUrl = "$siteUrl/Mohammad-V2RayNG.apk"

    LaunchedEffect(Unit) {
        onCheckLatestRelease(false)
    }

    var selectedAssetName by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            frostAlpha = 0.88f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                PompLogo(size = 56.dp, isGlowing = true)
                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "مرکز دانلود و بروزرسانی POMP NET MOHAMMAD & MoeinVenom",
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "کد نویسی شده توسط تیم پمپ‌نت • سرورهای اختصاصی MoeinVenom ⚡",
                    color = palette.primaryAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Official 2dust/v2rayNG GitHub API Live Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.72f))
                        .border(1.dp, palette.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = { onCheckLatestRelease(true) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("refresh_github_release_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "بروزرسانی از GitHub API",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "مرجع رسمی GitHub (2dust/v2rayNG)",
                                color = palette.primaryAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = palette.accentSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    when (releaseCheckState) {
                        is ReleaseCheckState.Idle,
                        is ReleaseCheckState.Loading -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = palette.primaryAccent,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "در حال دریافت آخرین نسخه رسمی از GitHub API...",
                                    color = palette.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        is ReleaseCheckState.Error -> {
                            Text(
                                text = "خطا: ${releaseCheckState.message}",
                                color = palette.accentError,
                                fontSize = 11.sp,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = { onCheckLatestRelease(true) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("تلاش مجدد", color = palette.primaryAccent, fontSize = 11.sp)
                            }
                        }

                        is ReleaseCheckState.Loaded -> {
                            val info = releaseCheckState.info
                            val nonFdroidAssets = info.availableApks.filter { !it.isFdroid }.ifEmpty { info.availableApks }
                            val selectedAsset = nonFdroidAssets.firstOrNull { it.name == selectedAssetName }
                                ?: info.preferredApk
                                ?: nonFdroidAssets.firstOrNull()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.accentSuccess.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "نسخه رسمی: v${info.versionTag}",
                                        color = palette.accentSuccess,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = info.publishedAt.take(10).ifBlank { "دائمی • GitHub" },
                                    color = palette.textMuted,
                                    fontSize = 11.sp
                                )
                            }

                            if (nonFdroidAssets.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    nonFdroidAssets.forEach { asset ->
                                        val isSelected = asset.name == selectedAsset?.name
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isSelected) palette.primaryAccent.copy(alpha = 0.2f) else palette.bgCard
                                                )
                                                .border(
                                                    1.dp,
                                                    if (isSelected) palette.primaryAccent else palette.borderSubtle,
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable { selectedAssetName = asset.name }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = "${asset.abi} (${asset.sizeMegabytes})",
                                                color = if (isSelected) palette.primaryAccent else palette.textSecondary,
                                                fontSize = 10.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        }
                                    }
                                }
                            }

                            if (selectedAsset != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "فایل: ${selectedAsset.name}",
                                    color = palette.textPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End
                                )
                                selectedAsset.cleanSha256Hex?.let { sha ->
                                    Text(
                                        text = "SHA-256: ${sha.take(16)}...${sha.takeLast(8)}",
                                        color = palette.accentSuccess,
                                        fontSize = 10.sp,
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.End
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                when (binaryDownloadState) {
                                    is BinaryDownloadState.Downloading -> {
                                        LinearProgressIndicator(
                                            progress = { binaryDownloadState.percent / 100f },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = palette.primaryAccent,
                                            trackColor = palette.borderSubtle
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "در حال دریافت و بررسی SHA-256: ${binaryDownloadState.percent}%",
                                            color = palette.primaryAccent,
                                            fontSize = 10.sp
                                        )
                                    }

                                    is BinaryDownloadState.Verified -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(palette.accentSuccess.copy(alpha = 0.15f))
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            Text(
                                                text = "باینری تأیید و ذخیره شد: ${binaryDownloadState.file.name}",
                                                color = palette.accentSuccess,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = palette.accentSuccess,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    is BinaryDownloadState.Error -> {
                                        Text(
                                            text = binaryDownloadState.message,
                                            color = palette.accentError,
                                            fontSize = 10.sp,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.End
                                        )
                                    }

                                    is BinaryDownloadState.Idle -> Unit
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Button(
                                    onClick = {
                                        try {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(selectedAsset.downloadUrl))
                                            context.startActivity(intent)
                                        } catch (_: Exception) {
                                            Toast.makeText(context, "خطا در باز کردن لینک", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("download_official_github_apk_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accentSuccess),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(imageVector = Icons.Default.CloudDownload, contentDescription = null, tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "دانلود دائمی APK رسمی (${selectedAsset.abi})",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                OutlinedButton(
                                    onClick = { onDownloadVerifiedBinary(selectedAsset) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("verify_sha256_download_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    enabled = binaryDownloadState !is BinaryDownloadState.Downloading
                                ) {
                                    Text(
                                        text = "بررسی و دانلود درون‌برنامه‌ای با چک SHA-256",
                                        color = palette.primaryAccent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Changelog Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.72f))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "امکانات نسخه ${com.example.BuildConfig.VERSION_NAME} POMP NET MOHAMMAD & MoeinVenom",
                            color = palette.primaryAccent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.End
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.NewReleases,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = "• افزودن پکیج پین‌شده و قفل اختصاصی تانل ۱ معین ونوم (MoeinVenom Tunnel 1) و مجموع ۴ اشتراک محافظت‌شده", color = palette.textPrimary, fontSize = 11.sp)
                    Text(text = "• پنل آمار اختصاصی مالک با آمار واقعی دانلود GitHub، مصرف ترافیک، پینگ زنده و تفکیک کشورها", color = palette.textPrimary, fontSize = 11.sp)
                    Text(text = "• بخش ارتباط با ما زیر صفحه VIP با آیدی‌ها و کانال‌های رسمی تیم پمپ‌نت و معین ونوم", color = palette.textPrimary, fontSize = 11.sp)
                    Text(text = "• هسته بومی Xray-core v26 + طراحی Liquid Glass آیفونی بدون لگ و آیکن اختصاصی برند", color = palette.textPrimary, fontSize = 11.sp)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadApkUrl))
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(siteUrl))
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("download_update_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Download, contentDescription = null, tint = palette.onPrimaryAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "دانلود مستقیم نسخه ${com.example.BuildConfig.VERSION_NAME} (APK)",
                        color = palette.onPrimaryAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(siteUrl))
                            context.startActivity(intent)
                        } catch (_: Exception) {}
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary)
                ) {
                    Icon(imageVector = Icons.Default.Language, contentDescription = null, tint = palette.primaryAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "باز کردن سایت دانلود در مرورگر", fontSize = 12.sp, color = palette.textPrimary)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.deepAccent.copy(alpha = 0.22f))
                        .border(1.dp, palette.violetAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable { onOpenPlayStoreGuide() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shop,
                        contentDescription = null,
                        tint = palette.violetAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "راهنمای انتشار در گوگل پلی (Play Store)",
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(onClick = onDismiss) {
                    Text(text = "بستن", color = palette.textMuted)
                }
            }
        }
    }
}
