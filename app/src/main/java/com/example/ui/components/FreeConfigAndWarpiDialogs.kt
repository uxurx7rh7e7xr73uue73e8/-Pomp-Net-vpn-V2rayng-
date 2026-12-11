package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.FreeConfigSource
import com.example.ui.theme.PompColors
import kotlin.math.abs
import kotlin.random.Random

fun sharePompNetApp(context: Context) {
    val shareText = buildString {
        appendLine("🚀 POMP NET MOHAMMAD & MoeinVenom v${com.example.BuildConfig.VERSION_NAME}")
        appendLine("کلاینت سریع و ضد فیلتر Xray-core v26 + سرورهای اختصاصی MoeinVenom")
        appendLine("• پشتیبانی کامل از VLESS Reality، Hysteria2، VMess، Trojan، WireGuard")
        appendLine("• تست پینگ واقعی، اشتراک‌گذاری با کامپیوتر و آپدیت خودکار سرورها")
        appendLine()
        appendLine("📦 دانلود نسخه جدید از گیت‌هاب:")
        appendLine("https://github.com/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-/releases/latest")
        appendLine()
        appendLine("🌐 سایت رسمی دانلود:")
        append("https://uxurx7rh7e7xr73uue73e8.github.io/-Pomp-Net-vpn-V2rayng-/")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "POMP NET MOHAMMAD & MoeinVenom VPN")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری POMP NET MOHAMMAD & MoeinVenom"))
    }
}

@Composable
fun FreeConfigSourcesDialog(
    sources: List<FreeConfigSource>,
    onToggleSource: (String) -> Unit,
    onAddSource: (String, String) -> Boolean,
    onRemoveSource: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = PompColors.current
    var nameInput by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .height(600.dp)
                .testTag("free_config_sources_dialog"),
            frostAlpha = 0.94f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            tint = palette.primaryAccent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "مدیریت منابع کانفیگ رایگان",
                                color = palette.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "${sources.count { it.enabled }} از ${sources.size} منبع عمومی فعال",
                                color = palette.textMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "بستن", tint = palette.textMuted)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Add custom public GitHub/HTTP subscription or @TelegramChannel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.72f))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it; errorText = null },
                        label = { Text("نام منبع (اختیاری)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it; errorText = null },
                            label = { Text("لینک HTTPS یا @کانال_تلگرام", fontSize = 11.sp) },
                            placeholder = { Text("@channel یا https://...", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("free_source_url_input")
                        )
                        Button(
                            onClick = {
                                val ok = onAddSource(nameInput, urlInput)
                                if (ok) {
                                    nameInput = ""
                                    urlInput = ""
                                    errorText = null
                                } else {
                                    errorText = "لینک معتبر HTTPS یا @نام_کانال وارد کنید (تکراری نباشد)"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(50.dp).testTag("free_source_add_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "افزودن", tint = palette.onPrimaryAccent)
                        }
                    }
                    if (!errorText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = errorText!!, color = palette.accentError, fontSize = 10.5.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(sources, key = { it.id }) { src ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.bgCardElevated.copy(alpha = if (src.enabled) 0.85f else 0.45f))
                                .border(
                                    1.dp,
                                    if (src.enabled) palette.primaryAccent.copy(alpha = 0.35f) else palette.borderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (src.isTelegramChannel) "TG" else "RAW",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (src.isTelegramChannel) Color(0xFF0088CC) else palette.violetAccent)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = src.name,
                                        color = palette.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = src.url,
                                    color = palette.textMuted,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (src.lastFetchedCount > 0 || !src.lastError.isNullOrBlank()) {
                                    Text(
                                        text = if (!src.lastError.isNullOrBlank()) {
                                            "خطا: ${src.lastError}"
                                        } else {
                                            "دریافتی: ${src.lastFetchedCount} • سالم: ${src.lastHealthyCount}"
                                        },
                                        color = if (!src.lastError.isNullOrBlank()) palette.accentError else palette.accentSuccess,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (src.isCustom) {
                                IconButton(
                                    onClick = { onRemoveSource(src.id) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "حذف منبع",
                                        tint = palette.accentError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Switch(
                                checked = src.enabled,
                                onCheckedChange = { onToggleSource(src.id) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onPrimaryAccent,
                                    checkedTrackColor = palette.primaryAccent
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(onClick = onResetDefaults, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بازگردانی پیش‌فرض", fontSize = 11.5.sp)
                    }
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("تایید و بستن", color = palette.onPrimaryAccent, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
fun AppHelpGuideDialog(onDismiss: () -> Unit) {
    val palette = PompColors.current
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("help_guide_dialog"),
            frostAlpha = 0.94f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                        contentDescription = null,
                        tint = palette.primaryAccent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "راهنمای جامع POMP NET MOHAMMAD",
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                val guideItems = listOf(
                    "۱. بخش FREE CONFIGS (کانفیگ‌های رایگان)" to
                        "با یک لمس سرورهای سالم واقعی از منابع عمومی گیت‌هاب و کانال‌ها دریافت شده، کانفیگ‌های تکراری و منقضی حذف می‌شوند و بهترین سرور از نظر پینگ بالا قرار می‌گیرد. هنگام خطای شبکه، کانفیگ‌های سالم قبلی حفظ می‌شوند.",
                    "۲. کادر صورتی تست پینگ واقعی زیر دکمه M" to
                        "چه وقتی VPN خاموش است و چه وقتی VPN روشن است، لمس کادر صورتی مستقیماً تست تأخیر واقعی (Xray Real Delay / SOCKS5) روی سرور انتخابی اجرا کرده و پینگ دقیق را ثبت می‌کند.",
                    "۳. اشتراک‌گذاری VPN با کامپیوتر (Allow LAN)" to
                        "در بخش تنظیمات گزینه «اشتراک‌گذاری پروکسی در شبکه محلی» را روشن کنید، گوشی و کامپیوتر را به یک وای‌فای یا هات‌اسپات وصل کنید و آدرس IP و پورت HTTP (10809) یا SOCKS5 (10808) نمایش‌داده‌شده را در تنظیمات پروکسی ویندوز یا مک وارد کنید.",
                    "۴. انتخاب برنامه‌های مجاز (Per-App Proxy)" to
                        "از تنظیمات می‌توانید تعیین کنید فقط برنامه‌های منتخب از تونل عبور کنند یا برنامه‌های بانکی و ایرانی مستقیماً با اینترنت عادی باز شوند.",
                    "۵. پایداری بیشتر روی اینترنت همراه" to
                        "در صورت اختلال اپراتورها از پروفایل Anti-DPI (TLS Fragment) یا ابزار اسکنر آی‌پی تمیز کلودفلر و WARP در بخش ابزارها استفاده کنید."
                )

                guideItems.forEachIndexed { idx, (title, body) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.bgCardElevated.copy(alpha = 0.7f))
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(11.dp)
                    ) {
                        Text(text = title, color = palette.primaryGlow, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = body, color = palette.textSecondary, fontSize = 11.sp, lineHeight = 18.sp)
                    }
                    if (idx < guideItems.lastIndex) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("متوجه شدم", color = palette.onPrimaryAccent, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

private data class SpaceRock(
    val id: Int,
    var xRatio: Float,
    var yRatio: Float,
    val radiusDp: Float,
    val speedPerSec: Float
)

@Composable
fun OfflineSpaceGameCard() {
    val context = LocalContext.current
    val palette = PompColors.current
    val prefs = remember { context.getSharedPreferences("pomp_mini_game", Context.MODE_PRIVATE) }

    var isPlaying by remember { mutableStateOf(false) }
    var gameOver by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var highScore by remember { mutableIntStateOf(prefs.getInt("high_score", 0)) }
    var shipXRatio by remember { mutableFloatStateOf(0.5f) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val rocks = remember { mutableStateListOf<SpaceRock>() }
    var nextRockId by remember { mutableIntStateOf(1) }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastTimeNs = 0L
        var spawnAccum = 0f
        var scoreAccum = 0f
        while (isPlaying) {
            withFrameNanos { frameNs ->
                if (lastTimeNs == 0L) {
                    lastTimeNs = frameNs
                    return@withFrameNanos
                }
                val dt = ((frameNs - lastTimeNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastTimeNs = frameNs

                spawnAccum += dt
                scoreAccum += dt * 10f
                val newScore = scoreAccum.toInt()
                if (newScore != score) {
                    score = newScore
                    if (newScore > highScore) {
                        highScore = newScore
                        prefs.edit().putInt("high_score", newScore).apply()
                    }
                }

                val spawnPeriod = (0.55f - (score * 0.0018f)).coerceAtLeast(0.20f)
                if (spawnAccum >= spawnPeriod) {
                    spawnAccum = 0f
                    rocks.add(
                        SpaceRock(
                            id = nextRockId++,
                            xRatio = Random.nextFloat().coerceIn(0.08f, 0.92f),
                            yRatio = -0.05f,
                            radiusDp = Random.nextInt(10, 17).toFloat(),
                            speedPerSec = (0.42f + (score * 0.0028f)).coerceAtMost(1.15f)
                        )
                    )
                }

                val iterator = rocks.listIterator()
                while (iterator.hasNext()) {
                    val rock = iterator.next()
                    val nextY = rock.yRatio + rock.speedPerSec * dt
                    if (nextY > 1.12f) {
                        iterator.remove()
                    } else {
                        iterator.set(rock.copy(yRatio = nextY))
                        // Hitbox check near ship (yRatio ~ 0.84)
                        val dx = abs(rock.xRatio - shipXRatio)
                        val dy = abs(nextY - 0.84f)
                        if (dx < 0.075f && dy < 0.075f) {
                            isPlaying = false
                            gameOver = true
                            break
                        }
                    }
                }
            }
        }
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .testTag("offline_space_game_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.violetAccent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = palette.violetAccent, modifier = Modifier.size(19.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(text = "بازی آفلاین فضایی پمپ‌نت", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "امتیاز: $score • رکورد: $highScore",
                            color = palette.primaryGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Button(
                    onClick = {
                        rocks.clear()
                        score = 0
                        shipXRatio = 0.5f
                        gameOver = false
                        isPlaying = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryAccent),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = palette.onPrimaryAccent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isPlaying) "شروع مجدد" else if (gameOver) "تلاش دوباره" else "شروع بازی",
                        color = palette.onPrimaryAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val primaryColor = palette.primaryAccent
            val cyberColor = palette.cyberGlow
            val errorColor = palette.accentError
            val spaceBg = remember(primaryColor) {
                Brush.verticalGradient(listOf(Color(0xFF070412), Color(0xFF15092B), Color(0xFF0A0518)))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(spaceBg)
                    .border(1.dp, palette.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(isPlaying) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            if (isPlaying && canvasSize.width > 0) {
                                val delta = dragAmount.x / canvasSize.width.toFloat()
                                shipXRatio = (shipXRatio + delta).coerceIn(0.08f, 0.92f)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Subtle starfield
                    for (i in 0..14) {
                        val sx = ((i * 73) % 100) / 100f * size.width
                        val sy = ((i * 41) % 100) / 100f * size.height
                        drawCircle(Color.White.copy(alpha = 0.25f), radius = 1.5.dp.toPx(), center = Offset(sx, sy))
                    }

                    // Rocks
                    rocks.forEach { r ->
                        val cx = r.xRatio * size.width
                        val cy = r.yRatio * size.height
                        drawCircle(
                            color = errorColor.copy(alpha = 0.28f),
                            radius = (r.radiusDp + 4f).dp.toPx(),
                            center = Offset(cx, cy)
                        )
                        drawCircle(
                            color = errorColor,
                            radius = r.radiusDp.dp.toPx(),
                            center = Offset(cx, cy)
                        )
                    }

                    // Spaceship triangle
                    val sx = shipXRatio * size.width
                    val sy = 0.84f * size.height
                    val shipW = 14.dp.toPx()
                    val shipH = 18.dp.toPx()
                    val path = Path().apply {
                        moveTo(sx, sy - shipH * 0.65f)
                        lineTo(sx - shipW, sy + shipH * 0.55f)
                        lineTo(sx, sy + shipH * 0.25f)
                        lineTo(sx + shipW, sy + shipH * 0.55f)
                        close()
                    }
                    drawPath(path = path, color = cyberColor)
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.45f),
                        topLeft = Offset(sx - 4.dp.toPx(), sy + shipH * 0.4f),
                        size = Size(8.dp.toPx(), 6.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }

                if (!isPlaying) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (gameOver) "برخورد! امتیاز شما: $score" else "برای حرکت سفینه انگشت خود را بکشید",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
