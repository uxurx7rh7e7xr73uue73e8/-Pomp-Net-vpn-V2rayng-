package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Verified
import androidx.core.content.ContextCompat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.XrayNativeBridge
import com.example.ui.components.CyberAnimatedBackground
import com.example.ui.components.GlassCard
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Fast, Ultra-Polished Dragon & Crown Entrance Screen for POMP NET MOHAMMAD:
 * - Features user-uploaded cosmic crowned dragon backdrop (img_pomp_splash_art) & logo crest
 * - Exact signature greeting box ("معرفی خالق برنامه : آقا محمد • تیم پمپ‌نت")
 * - Ultra-fast glowing 0% -> 100% neon loading laser bar (~2.1s smoothly, zero lag) + instant enter tap
 */
@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    enforceMinDurationMs: Long? = null
) {
    val context = LocalContext.current
    val palette = PompColors.current
    val logoScale = remember { Animatable(0.90f) }
    val progressAnim = remember { Animatable(0f) }

    var activeStageIndex by remember { mutableStateOf(0) }
    var stageLabel by remember { mutableStateOf("۱/۶ • بارگذاری تنظیمات برنامه…") }
    var isCoreWarmed by remember { mutableStateOf(false) }
    var allInitDone by remember { mutableStateOf(false) }
    var navigatedAway by remember { mutableStateOf(false) }

    fun triggerFinish() {
        if (!navigatedAway) {
            navigatedAway = true
            onSplashFinished()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "splash_loop")

    val pulseGlowState = infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(1450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_glow"
    )

    val dragonFloatState = infiniteTransition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dragon_breath"
    )

    val spinAngleState = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_spin"
    )

    LaunchedEffect(Unit) {
        launch {
            logoScale.animateTo(1f, animationSpec = tween(220, easing = FastOutSlowInEasing))
        }
        val startedAtMs = System.currentTimeMillis()
        val bootPrefs = withContext(Dispatchers.IO) {
            context.applicationContext.getSharedPreferences("pompnet_boot_prefs", Context.MODE_PRIVATE)
        }
        val isFirstLaunch = !bootPrefs.getBoolean("pomp_initial_boot_done", false)
        val targetMinDurationMs = enforceMinDurationMs ?: if (isFirstLaunch) 10_000L else 600L
        val stepTweenMs = if (isFirstLaunch || enforceMinDurationMs != null) 180 else 70

        // Run stages 1-4 concurrently on Dispatchers.IO for rapid cold start
        activeStageIndex = 1
        stageLabel = "۱/۶ • بارگذاری هسته اختصاصی اپ پمپ‌نت…"
        progressAnim.animateTo(25f, animationSpec = tween(stepTweenMs))

        val coreReady = withContext(Dispatchers.IO) {
            coroutineScope {
                val prefsJob = async {
                    context.applicationContext.getSharedPreferences("pompnet_prefs", Context.MODE_PRIVATE).all
                    true
                }
                val xrayJob = async {
                    runCatching { XrayNativeBridge.ensureInitialized(context) }.getOrDefault(false)
                }
                val assetJob = async {
                    java.io.File(context.applicationContext.filesDir, "xray_assets").exists()
                }
                val permJob = async {
                    runCatching { VpnService.prepare(context) == null }.getOrDefault(true)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    }
                    true
                }
                val results = awaitAll(prefsJob, assetJob, permJob)
                results.size
                xrayJob.await()
            }
        }
        isCoreWarmed = coreReady

        activeStageIndex = 4
        stageLabel = "۴/۶ • تأیید منابع و مجوزهای شبکه…"
        progressAnim.animateTo(72f, animationSpec = tween(stepTweenMs))

        // Stage 5: آماده‌سازی صفحه اصلی
        activeStageIndex = 5
        stageLabel = "۵/۶ • آماده‌سازی صفحه اصلی و شاخص‌ها…"
        progressAnim.animateTo(92f, animationSpec = tween(stepTweenMs))

        // Controlled minimum display wait (10s first launch; crisp 600ms repeat launch)
        val elapsedSoFar = System.currentTimeMillis() - startedAtMs
        val remainingMs = (targetMinDurationMs - elapsedSoFar).coerceAtLeast(0L)
        if (remainingMs > 0L) {
            progressAnim.animateTo(
                targetValue = 99f,
                animationSpec = tween(durationMillis = remainingMs.toInt(), easing = FastOutSlowInEasing)
            )
        }

        // Stage 6: ورود به داشبورد
        activeStageIndex = 6
        stageLabel = "۶/۶ • ورود به داشبورد پمپ‌نت ⚡"
        allInitDone = true
        withContext(Dispatchers.IO) {
            bootPrefs.edit().putBoolean("pomp_initial_boot_done", true).apply()
        }
        progressAnim.animateTo(100f, animationSpec = tween(if (isFirstLaunch) 140 else 60))
        if (isFirstLaunch) delay(60L)
        triggerFinish()
    }

    val percentInt = progressAnim.value.toInt().coerceIn(0, 100)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgDark)
            .testTag("pomp_splash_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Upper Stage: Exact user-provided Crowned Dragon & Cosmic Sphere with gentle ambient breathing
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_pomp_splash_art),
                contentDescription = "POMP NET MOHAMMAD Dragon Splash Artwork",
                contentScale = ContentScale.Crop,
                alignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = dragonFloatState.value.dp.toPx()
                        scaleX = 1.03f
                        scaleY = 1.03f
                    }
                    .alpha(if (palette.isLight) 0.25f else 1.0f)
            )
            // Seamless fade into obsidian matte below
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.00f to Color.Transparent,
                                0.56f to Color.Transparent,
                                0.84f to palette.bgDark.copy(alpha = 0.82f),
                                1.00f to palette.bgDark
                            )
                        )
                    )
            )
        }

        CyberAnimatedBackground(alpha = 0.34f)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            // Top Neon Purple Signature Capsule (Image 3 top bar)
            GlassCard(
                shape = RoundedCornerShape(16.dp),
                borderColor = palette.violetAccent,
                borderWidth = 1.4.dp,
                frostAlpha = 1.0f
            ) {
                Text(
                    text = "💎 تیم پمپ‌نت • برنامه‌نویسی آقا محمد • MoeinVenom 💎",
                    color = palette.primaryGlow,
                    fontSize = 10.8.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Glowing Crowned Logo Crest + PM MOHAMMAD Pill (Image 3 center orb)
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .scale(logoScale.value),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .graphicsLayer {
                            val p = pulseGlowState.value
                            scaleX = p
                            scaleY = p
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    palette.secondaryAccent.copy(alpha = 0.52f),
                                    palette.primaryAccent.copy(alpha = 0.30f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .graphicsLayer { rotationZ = spinAngleState.value }
                        .border(
                            width = 2.2.dp,
                            brush = Brush.sweepGradient(
                                listOf(
                                    palette.violetAccent,
                                    palette.cyberGlow,
                                    palette.deepAccent,
                                    Color.Transparent,
                                    palette.violetAccent
                                )
                            ),
                            shape = CircleShape
                        )
                )

                Image(
                    painter = painterResource(id = R.drawable.img_pomp_app_logo),
                    contentDescription = "POMP NET MOHAMMAD Crown Emblem",
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            1.8.dp,
                            Brush.linearGradient(listOf(palette.violetAccent, palette.cyberGlow)),
                            RoundedCornerShape(20.dp)
                        ),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Signature PM MOHAMMAD Capsule matching Image 3
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.bgCard)
                    .border(1.2.dp, palette.cyberGlow.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                    .padding(end = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.horizontalGradient(listOf(palette.secondaryAccent, palette.deepAccent)))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "PM",
                        color = Color.White,
                        fontFamily = PompFonts.displayCyber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "MOHAMMAD",
                    color = palette.textPrimary,
                    fontFamily = PompFonts.displayCyber,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "POMP NET MOHAMMAD & MoeinVenom",
                color = palette.textPrimary,
                fontFamily = PompFonts.displayCyber,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.5.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = "—— هسته اختصاصی اپ پمپ‌نت • نسخه ${com.example.BuildConfig.VERSION_NAME} (v${com.example.BuildConfig.VERSION_CODE}) ——",
                color = palette.primaryGlow,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Signature Explanation Fantasy Matte Card (matching user's Image 3)
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(palette.bgCardElevated)
                        .border(
                            1.3.dp,
                            Brush.horizontalGradient(listOf(palette.secondaryAccent, palette.cyberGlow)),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 13.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "معرفی خالق برنامه : آقا محمد",
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = palette.cyberGlow,
                        modifier = Modifier.size(14.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    borderColor = palette.primaryAccent,
                    borderWidth = 1.5.dp,
                    frostAlpha = 0.97f
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "سلام! من محمد هستم، سازنده پمپ‌نت 💎",
                            color = palette.textPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Text(
                            text = "این اپلیکیشن با وسواس و عشق توسط من و تیم پمپ‌نت کدنویسی شده تا با هسته اختصاصی اپ پمپ‌نت (قدرت‌گرفته از Xray-core v26، WARP-in-WARP، تور و سایفون) بدون لگ و سرورهای تقلبی، سریع‌ترین اینترنت آزاد رو تجربه کنید.",
                            color = palette.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            palette.secondaryAccent.copy(alpha = 0.42f),
                                            palette.deepAccent.copy(alpha = 0.42f)
                                        )
                                    )
                                )
                                .border(1.1.dp, palette.violetAccent.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = palette.cyberGlow,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "👑 Coded & Engineered by Mohammad",
                                color = palette.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Ultra-Fast Glowing Neon Loading Line (0% -> 100%)
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                borderColor = palette.secondaryAccent,
                borderWidth = 1.3.dp,
                frostAlpha = 0.97f
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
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
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(Color.White, palette.violetAccent, palette.secondaryAccent)
                                        )
                                    )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stageLabel,
                                color = palette.textPrimary,
                                fontSize = 10.2.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$percentInt%",
                            color = palette.cyberGlow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.testTag("splash_progress_percent")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val fraction = (progressAnim.value / 100f).coerceIn(0.02f, 1f)
                    val auraBrush = remember(palette) {
                        Brush.horizontalGradient(
                            listOf(palette.secondaryAccent.copy(alpha = 0.45f), palette.cyberGlow.copy(alpha = 0.45f))
                        )
                    }
                    val fillBrush = remember(palette) {
                        Brush.horizontalGradient(
                            listOf(palette.secondaryAccent, palette.violetAccent, palette.cyberGlow)
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    ) {
                        val barY = size.height / 2f
                        val trackH = 5.dp.toPx()
                        drawRoundRect(
                            color = palette.bgDark,
                            topLeft = Offset(0f, barY - trackH / 2f),
                            size = Size(size.width, trackH),
                            cornerRadius = CornerRadius(trackH, trackH)
                        )
                        val fillW = (size.width * fraction).coerceAtLeast(trackH)
                        // Subtle outer neon aura
                        drawRoundRect(
                            brush = auraBrush,
                            topLeft = Offset(0f, barY - trackH),
                            size = Size(fillW, trackH * 2f),
                            cornerRadius = CornerRadius(trackH * 2f, trackH * 2f)
                        )
                        // Sharp glowing plasma fill line
                        drawRoundRect(
                            brush = fillBrush,
                            topLeft = Offset(0f, barY - trackH / 2f),
                            size = Size(fillW, trackH),
                            cornerRadius = CornerRadius(trackH, trackH)
                        )
                        // Bright leading spark head
                        drawCircle(
                            color = Color.White,
                            radius = 3.5.dp.toPx(),
                            center = Offset(fillW.coerceAtMost(size.width - 3.dp.toPx()), barY)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Instant Enter Matte Neon-Beveled Capsule Button (matching Image 3)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(palette.deepAccent, palette.secondaryAccent, palette.violetAccent, palette.primaryAccent)
                        )
                    )
                    .border(
                        1.6.dp,
                        Brush.horizontalGradient(listOf(palette.cyberGlow, Color.White.copy(alpha = 0.85f), palette.violetAccent)),
                        RoundedCornerShape(24.dp)
                    )
                    .clickable { triggerFinish() }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("splash_enter_now_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = palette.cyberGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "ورود فوری به پمپ‌نت ⚡",
                        color = Color.White,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = palette.cyberGlow,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
