package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.PompStrings
import com.example.ui.theme.PompColors
import com.example.vpn.ConnectionQualityResult
import com.example.vpn.ConnectionQualityTier

@Composable
fun ConnectionQualityCard(
    qualityResult: ConnectionQualityResult,
    selectedServerName: String?,
    onRunQualityTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val strings = PompStrings.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN

    val tierColor by animateColorAsState(
        targetValue = when (qualityResult.tier) {
            ConnectionQualityTier.EXCELLENT -> palette.accentSuccess
            ConnectionQualityTier.GOOD -> palette.primaryAccent
            ConnectionQualityTier.FAIR -> palette.accentWarning
            ConnectionQualityTier.POOR -> Color(0xFFFF7043)
            ConnectionQualityTier.UNREACHABLE -> palette.accentError
            ConnectionQualityTier.UNKNOWN -> palette.textMuted
        },
        animationSpec = tween(300),
        label = "tier_color"
    )

    val tierLabel = when (qualityResult.tier) {
        ConnectionQualityTier.UNKNOWN -> if (isEn) "Untested" else "تست نشده"
        ConnectionQualityTier.EXCELLENT -> if (isEn) "Excellent" else "عالی"
        ConnectionQualityTier.GOOD -> if (isEn) "Good" else "خوب"
        ConnectionQualityTier.FAIR -> if (isEn) "Fair" else "متوسط"
        ConnectionQualityTier.POOR -> if (isEn) "Poor" else "ضعیف"
        ConnectionQualityTier.UNREACHABLE -> if (isEn) "Timeout" else "قطع / تایم‌اوت"
    }

    GlassCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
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
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primaryAccent.copy(alpha = 0.16f))
                            .border(1.dp, palette.primaryAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NetworkCheck,
                            contentDescription = strings.qualityCardTitle,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.qualityCardTitle,
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = qualityResult.sourceLabel.ifBlank {
                                selectedServerName?.let {
                                    if (isEn) "Server: $it" else "سرور: $it"
                                } ?: if (isEn) "Real Ping • Jitter • Packet Loss (ms)" else "پینگ • جیتر • پکت‌لاس واقعی (ms)"
                            },
                            color = palette.primaryAccent,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.horizontalGradient(
                                if (qualityResult.isRunning) listOf(
                                    palette.secondaryAccent.copy(alpha = 0.5f),
                                    palette.primaryAccent.copy(alpha = 0.5f)
                                ) else listOf(palette.primaryAccent, palette.secondaryAccent)
                            )
                        )
                        .clickable(enabled = !qualityResult.isRunning) { onRunQualityTest() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("run_quality_test_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (qualityResult.isRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.qualityTestingBtn,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = strings.qualityTestBtn,
                                tint = palette.onPrimaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.qualityTestBtn,
                                color = palette.onPrimaryAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (palette.isLight) palette.bgCardElevated.copy(alpha = 0.65f) else Color.Black.copy(alpha = 0.35f))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                val maxChartMs = (qualityResult.samples.maxOfOrNull { it.latencyMs } ?: 300L).coerceAtLeast(300L)
                for (slot in 1..qualityResult.totalTargetSamples) {
                    val sample = qualityResult.samples.firstOrNull { it.index == slot }
                    val latency = sample?.latencyMs
                    val barColor = when {
                        latency == null -> if (palette.isLight) palette.borderSubtle else Color.White.copy(alpha = 0.16f)
                        latency <= 0L -> palette.accentError
                        latency <= 180L -> palette.accentSuccess
                        latency <= 350L -> palette.primaryAccent
                        else -> palette.accentWarning
                    }
                    val targetFraction = when {
                        latency == null -> 0.18f
                        latency <= 0L -> 0.25f
                        else -> (latency.toFloat() / maxChartMs.toFloat()).coerceIn(0.22f, 1f)
                    }
                    val animatedHeight by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(250),
                        label = "probe_bar_$slot"
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height((42f * animatedHeight).dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(barColor)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when {
                                latency == null -> "—"
                                latency <= 0L -> if (isEn) "Err" else "خطا"
                                else -> "${latency}ms"
                            },
                            color = if (latency == null) palette.textMuted else barColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QualityMetricChip(
                    modifier = Modifier.weight(1f),
                    label = strings.avgPingLabel,
                    value = if (qualityResult.avgPingMs > 0) "${qualityResult.avgPingMs} ms" else "—",
                    valueColor = palette.primaryAccent
                )
                QualityMetricChip(
                    modifier = Modifier.weight(1f),
                    label = strings.jitterLabel,
                    value = if (qualityResult.samples.any { it.latencyMs > 0 }) "${qualityResult.jitterMs} ms" else "—",
                    valueColor = palette.secondaryAccent
                )
                QualityMetricChip(
                    modifier = Modifier.weight(1f),
                    label = strings.packetLossLabel,
                    value = if (qualityResult.samples.isNotEmpty()) "${qualityResult.packetLossPercent}%" else "—",
                    valueColor = if (qualityResult.packetLossPercent > 0) palette.accentError else palette.accentSuccess
                )
                QualityMetricChip(
                    modifier = Modifier.weight(1f),
                    label = strings.qualityLabel,
                    value = tierLabel,
                    valueColor = tierColor
                )
            }

            if (qualityResult.minPingMs > 0 && qualityResult.maxPingMs > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isEn) {
                        "Min: ${qualityResult.minPingMs} ms  •  Max: ${qualityResult.maxPingMs} ms  •  Samples: ${qualityResult.samples.size}/${qualityResult.totalTargetSamples}"
                    } else {
                        "کمینه: ${qualityResult.minPingMs} ms  •  بیشینه: ${qualityResult.maxPingMs} ms  •  تعداد نمونه: ${qualityResult.samples.size}/${qualityResult.totalTargetSamples}"
                    },
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun QualityMetricChip(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    valueColor: Color
) {
    val palette = PompColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (palette.isLight) palette.bgCardElevated.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.05f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            color = palette.textMuted,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
