package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NavTab
import com.example.ui.i18n.PompStrings
import com.example.ui.theme.PompColors
import com.example.ui.theme.PompFonts

data class PompNavItem(
    val tab: NavTab,
    val label: String,
    val displayLabel: String = label,
    val icon: ImageVector,
    val testTag: String,
    val isCenterCrest: Boolean = false,
    val isPowerOrb: Boolean = false,
    val isVipAccent: Boolean = false,
    val isSpecialFree: Boolean = false,
    val isSpecialMahsa: Boolean = false
)

/**
 * Bottom Navigation Bar:
 * [VIP 💎] • [تنظیمات ⚙️] • [اشتراک] • [👑 M Medallion] • [خاص و خوب] • [مهسا v19 🛡️] • [کانفیگ] • [آمار] • [⏻ اتصال Orb]
 */
@Composable
fun AnimatedPompNavBar(
    currentTab: NavTab,
    onTabSelected: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val isLight = palette.isLight
    val strings = PompStrings.current

    val navItems = remember(strings) {
        listOf(
            PompNavItem(NavTab.VIP_PURCHASE, strings.navVip, "VIP", Icons.Default.Diamond, "nav_tab_vip", isVipAccent = true),
            PompNavItem(NavTab.SETTINGS, strings.navSettings, strings.navSettings, Icons.Default.Settings, "nav_tab_settings"),
            PompNavItem(NavTab.SUBSCRIPTIONS, strings.navSubscriptions, strings.navSubscriptions, Icons.Default.Subscriptions, "nav_tab_subscriptions"),
            PompNavItem(NavTab.PROTOCOLS, strings.navProtocols, "M", Icons.Default.Dns, "nav_tab_protocols", isCenterCrest = true),
            PompNavItem(NavTab.FREE_CONFIGS, strings.navFreeConfigs, strings.navFreeConfigs, Icons.Default.Public, "nav_tab_free_configs", isSpecialFree = true),
            PompNavItem(NavTab.MAHSA_ENGINE, strings.navMahsa, strings.navMahsa, Icons.Default.Shield, "nav_tab_mahsa", isSpecialMahsa = true),
            PompNavItem(NavTab.CONFIGS, strings.navConfigs, strings.navConfigs, Icons.Default.Dns, "nav_tab_configs"),
            PompNavItem(NavTab.STATS, strings.navStats, strings.navStats, Icons.Default.BarChart, "nav_tab_stats"),
            PompNavItem(NavTab.DASHBOARD, strings.navConnect, strings.navConnect, Icons.Default.PowerSettingsNew, "nav_tab_dashboard", isPowerOrb = true)
        )
    }

    val barBrush = remember(palette, isLight) {
        if (isLight) {
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.98f), palette.bgCardElevated.copy(alpha = 0.96f)))
        } else {
            Brush.verticalGradient(listOf(palette.bgCard.copy(alpha = 0.98f), palette.bgDarkSurface.copy(alpha = 0.99f), palette.bgDark))
        }
    }

    val barBorderBrush = remember(palette) {
        Brush.horizontalGradient(
            listOf(palette.secondaryAccent, palette.violetAccent, palette.cyberGlow, palette.primaryAccent)
        )
    }

    val crestBorderBrush = remember(palette) {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.8f), palette.violetAccent, palette.cyberGlow))
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(70.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(barBrush)
                    .border(1.5.dp, barBorderBrush, RoundedCornerShape(24.dp))
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    navItems.forEach { item ->
                        val isSelected = item.tab == currentTab
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.10f else 0.96f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                            label = "scale_${item.testTag}"
                        )
                        val tintColor by animateColorAsState(
                            targetValue = when {
                                isSelected -> palette.cyberGlow
                                item.isSpecialMahsa -> Color(0xFF10B981)
                                item.isSpecialFree -> palette.cyberGlow
                                item.isVipAccent -> palette.violetAccent
                                else -> palette.textSecondary
                            },
                            animationSpec = tween(200),
                            label = "tint_${item.testTag}"
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        if (item.isCenterCrest) {
                            // Raised Center Apple Liquid Glass "M" Squircle Medallion
                            val navMPath = remember { Path() }
                            val crestFillBrush = remember(palette, isSelected) {
                                Brush.radialGradient(
                                    listOf(
                                        palette.secondaryAccent.copy(alpha = if (isSelected) 0.94f else 0.72f),
                                        palette.deepAccent.copy(alpha = 0.90f),
                                        palette.bgDark
                                    )
                                )
                            }
                            val crestMStrokeBrush = remember(palette, isSelected) {
                                Brush.linearGradient(
                                    listOf(Color(0xFFFFD166), Color.White, palette.cyberGlow)
                                )
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1.05f)
                                    .fillMaxHeight()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = ripple(bounded = true, color = palette.violetAccent)
                                    ) { onTabSelected(item.tab) }
                                    .testTag(item.testTag)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .scale(iconScale)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(crestFillBrush)
                                        .border(
                                            1.8.dp,
                                            crestBorderBrush,
                                            RoundedCornerShape(16.dp)
                                        )
                                ) {
                                    // Top iPhone Liquid Glass inner specular hairline
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(0.7.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                    )
                                    // Sculpted Canvas Crown + Geometric 'M' Emblem
                                    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                                        val w = size.width
                                        val h = size.height
                                        navMPath.reset()
                                        navMPath.moveTo(w * 0.14f, h * 0.84f)
                                        navMPath.lineTo(w * 0.14f, h * 0.30f)
                                        navMPath.lineTo(w * 0.50f, h * 0.64f)
                                        navMPath.lineTo(w * 0.86f, h * 0.30f)
                                        navMPath.lineTo(w * 0.86f, h * 0.84f)
                                        drawPath(
                                            path = navMPath,
                                            color = palette.cyberGlow.copy(alpha = if (isSelected) 0.62f else 0.32f),
                                            style = Stroke(width = 5.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                        drawPath(
                                            path = navMPath,
                                            brush = crestMStrokeBrush,
                                            style = Stroke(width = 2.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                        // Crown jewel apex dot above M
                                        drawCircle(
                                            color = if (isSelected) palette.cyberGlow else Color(0xFFFFD166),
                                            radius = 2.6.dp.toPx(),
                                            center = Offset(w * 0.50f, h * 0.15f)
                                        )
                                        drawCircle(
                                            color = Color.White,
                                            radius = 1.2.dp.toPx(),
                                            center = Offset(w * 0.50f, h * 0.15f)
                                        )
                                    }
                                }
                            }
                        } else if (item.isPowerOrb) {
                            // Signature Large Circular Connect Button on the Right Edge (matches Image 2 اتصال Circle)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1.15f)
                                    .fillMaxHeight()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = ripple(bounded = true, color = palette.cyberGlow)
                                    ) { onTabSelected(item.tab) }
                                    .testTag(item.testTag)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .scale(iconScale)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                if (isSelected) listOf(palette.secondaryAccent.copy(alpha = 0.65f), palette.bgDark)
                                                else listOf(palette.bgCardElevated, palette.bgDark)
                                            )
                                        )
                                        .border(
                                            1.6.dp,
                                            Brush.linearGradient(
                                                if (isSelected) listOf(palette.cyberGlow, palette.violetAccent)
                                                else listOf(palette.borderSubtle, palette.secondaryAccent.copy(alpha = 0.6f))
                                            ),
                                            CircleShape
                                        )
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = if (isSelected) Color.White else palette.textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = item.displayLabel,
                                        color = if (isSelected) palette.cyberGlow else palette.textSecondary,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(
                                        when {
                                            item.isSpecialFree || item.isSpecialMahsa -> 1.14f
                                            else -> 0.88f
                                        }
                                    )
                                    .fillMaxHeight()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        when {
                                            isSelected -> Modifier
                                                .background(palette.secondaryAccent.copy(alpha = 0.28f))
                                                .border(1.1.dp, palette.cyberGlow.copy(alpha = 0.78f), RoundedCornerShape(14.dp))
                                            item.isSpecialMahsa -> Modifier
                                                .background(Color(0xFF10B981).copy(alpha = 0.14f))
                                                .border(0.9.dp, Color(0xFF10B981).copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                            item.isSpecialFree -> Modifier
                                                .background(palette.cyberGlow.copy(alpha = 0.12f))
                                                .border(0.9.dp, palette.cyberGlow.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                            else -> Modifier
                                        }
                                    )
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = ripple(bounded = true, color = palette.primaryAccent)
                                    ) { onTabSelected(item.tab) }
                                    .testTag(item.testTag)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = tintColor,
                                    modifier = Modifier
                                        .offset(y = if (isSelected) (-1).dp else 0.dp)
                                        .scale(iconScale)
                                        .size(16.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.displayLabel,
                                    color = if (isSelected || item.isSpecialFree || item.isSpecialMahsa) palette.textPrimary else tintColor,
                                    fontSize = if (item.isSpecialFree || item.isSpecialMahsa) 6.9.sp else 7.2.sp,
                                    letterSpacing = (-0.3).sp,
                                    fontWeight = if (isSelected || item.isVipAccent || item.isSpecialFree || item.isSpecialMahsa) FontWeight.Black else FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
