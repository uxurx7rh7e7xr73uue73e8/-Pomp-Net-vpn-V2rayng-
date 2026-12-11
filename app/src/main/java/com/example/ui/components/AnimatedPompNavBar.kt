package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val testTag: String
)

/**
 * Clean, Simple, Uniform Bottom Navigation Bar matching the exact styling of "آمار مالک":
 * [VIP] • [تنظیمات] • [اشتراک] • [آمار مالک] • [M] • [خاص و خوب] • [مهسا] • [کانفیگ] • [آمار] • [اتصال]
 * Every tab has transparent background when unselected, matching soft silver icon and text.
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

    val leftItems = remember(strings) {
        listOf(
            PompNavItem(NavTab.VIP_PURCHASE, strings.navVip, "VIP", Icons.Default.Diamond, "nav_tab_vip"),
            PompNavItem(NavTab.SETTINGS, strings.navSettings, strings.navSettings, Icons.Default.Settings, "nav_tab_settings"),
            PompNavItem(NavTab.SUBSCRIPTIONS, strings.navSubscriptions, strings.navSubscriptions, Icons.Default.Subscriptions, "nav_tab_subscriptions"),
            PompNavItem(NavTab.OWNER_STATS, strings.navOwnerStats, strings.navOwnerStats, Icons.Default.AdminPanelSettings, "nav_tab_owner_stats")
        )
    }

    val centerItem = remember(strings) {
        PompNavItem(NavTab.PROTOCOLS, strings.navProtocols, "M", Icons.Default.Dns, "nav_tab_protocols")
    }

    val rightItems = remember(strings) {
        listOf(
            PompNavItem(NavTab.FREE_CONFIGS, strings.navFreeConfigs, strings.navFreeConfigs, Icons.Default.Public, "nav_tab_free_configs"),
            PompNavItem(NavTab.MAHSA_ENGINE, strings.navMahsa, strings.navMahsa, Icons.Default.Shield, "nav_tab_mahsa"),
            PompNavItem(NavTab.CONFIGS, strings.navConfigs, strings.navConfigs, Icons.Default.Dns, "nav_tab_configs"),
            PompNavItem(NavTab.STATS, strings.navStats, strings.navStats, Icons.Default.BarChart, "nav_tab_stats"),
            PompNavItem(NavTab.DASHBOARD, strings.navConnect, strings.navConnect, Icons.Default.PowerSettingsNew, "nav_tab_dashboard")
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
            listOf(palette.borderSubtle.copy(alpha = 0.85f), palette.borderSubtle.copy(alpha = 0.65f))
        )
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
                    .clip(RoundedCornerShape(22.dp))
                    .background(barBrush)
                    .border(1.2.dp, barBorderBrush, RoundedCornerShape(22.dp))
                    .padding(horizontal = 3.dp, vertical = 3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Side Half (Equal weight to Right Side -> M stays dead center!)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        leftItems.forEach { item ->
                            NavStandardTabButton(
                                item = item,
                                isSelected = item.tab == currentTab,
                                onTabSelected = onTabSelected,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Exact Dead-Center "M" Button (Clean, Simple, 100% Matching "آمار مالک")
                    NavCenterMTabButton(
                        item = centerItem,
                        isSelected = centerItem.tab == currentTab,
                        onTabSelected = onTabSelected,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )

                    // Right Side Half (Equal weight to Left Side -> 100% Clean and Matching)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        rightItems.forEach { item ->
                            NavStandardTabButton(
                                item = item,
                                isSelected = item.tab == currentTab,
                                onTabSelected = onTabSelected,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Standard uniform nav tab button used for all buttons, styled identically to "آمار مالک".
 */
@Composable
private fun NavStandardTabButton(
    item: PompNavItem,
    isSelected: Boolean,
    onTabSelected: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "scale_${item.testTag}"
    )
    val tintColor by animateColorAsState(
        targetValue = if (isSelected) palette.cyberGlow else palette.textSecondary,
        animationSpec = tween(180),
        label = "tint_${item.testTag}"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (isSelected) {
                    Modifier
                        .background(palette.secondaryAccent.copy(alpha = 0.28f))
                        .border(1.1.dp, palette.cyberGlow.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = palette.primaryAccent)
            ) { onTabSelected(item.tab) }
            .padding(horizontal = 1.dp)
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
            color = if (isSelected) palette.textPrimary else tintColor,
            fontSize = 6.2.sp,
            letterSpacing = (-0.3).sp,
            fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Center "M" button rendered with matching simple styling, identical to all other buttons.
 */
@Composable
private fun NavCenterMTabButton(
    item: PompNavItem,
    isSelected: Boolean,
    onTabSelected: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "scale_${item.testTag}"
    )
    val tintColor by animateColorAsState(
        targetValue = if (isSelected) palette.cyberGlow else palette.textSecondary,
        animationSpec = tween(180),
        label = "tint_${item.testTag}"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 3.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (isSelected) {
                    Modifier
                        .background(palette.secondaryAccent.copy(alpha = 0.28f))
                        .border(1.1.dp, palette.cyberGlow.copy(alpha = 0.78f), RoundedCornerShape(12.dp))
                } else Modifier
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = palette.primaryAccent)
            ) { onTabSelected(item.tab) }
            .padding(horizontal = 4.dp)
            .testTag(item.testTag)
    ) {
        Text(
            text = "M",
            color = tintColor,
            fontFamily = PompFonts.displayCyber,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier
                .offset(y = if (isSelected) (-1).dp else 0.dp)
                .scale(iconScale)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.displayLabel,
            color = if (isSelected) palette.textPrimary else tintColor,
            fontSize = 6.2.sp,
            letterSpacing = (-0.3).sp,
            fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
