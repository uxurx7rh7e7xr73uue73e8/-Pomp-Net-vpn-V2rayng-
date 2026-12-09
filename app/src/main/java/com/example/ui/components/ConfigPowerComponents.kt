package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.ServerSortMode
import com.example.core.V2rayConfigGenerator
import com.example.core.VpnRoutingSettings
import com.example.data.model.ServerConfig
import com.example.ui.theme.PompColors
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Live analytics summary bar showing genuine healthy/failed server counts,
 * fastest measured Xray ping, and quick Sort Mode switcher (Lowest Ping First <-> Manual Drag).
 */
@Composable
fun ConfigHealthSummaryBar(
    servers: List<ServerConfig>,
    sortMode: ServerSortMode,
    isTestingAll: Boolean,
    isUpdatingSubs: Boolean = false,
    hasSubscriptions: Boolean = false,
    onSelectSortMode: (ServerSortMode) -> Unit,
    onTestAllAndRank: () -> Unit,
    onTestAllTcpPings: () -> Unit = {},
    onUpdateAllSubscriptions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = PompColors.current
    val healthyCount = remember(servers) { servers.count { it.lastLatency > 0L } }
    val failedCount = remember(servers) { servers.count { it.lastLatency == 0L } }
    val bestPing = remember(servers) { servers.filter { it.lastLatency > 0L }.minOfOrNull { it.lastLatency } }

    Column(modifier = modifier.fillMaxWidth()) {
        // Real Live Stats Strip (Heavy Matte Obsidian-Violet)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.bgCard.copy(alpha = 0.94f))
                .border(
                    1.1.dp,
                    Brush.horizontalGradient(listOf(palette.secondaryAccent.copy(alpha = 0.55f), palette.primaryAccent.copy(alpha = 0.55f))),
                    RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MetricMiniPill(
                label = "کل: ${servers.size}",
                color = palette.textPrimary
            )
            MetricMiniPill(
                label = "سالم: $healthyCount",
                color = palette.accentSuccess
            )
            MetricMiniPill(
                label = if (bestPing != null) "بهترین: ${bestPing}ms" else "بهترین: —",
                color = palette.primaryAccent
            )
            MetricMiniPill(
                label = "تایم‌اوت: $failedCount",
                color = if (failedCount > 0) palette.accentError else palette.textMuted
            )
        }

        Spacer(modifier = Modifier.height(7.dp))

        // Quick Ping & Sort Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1-Tap Real Xray Delay Test & Rank Lowest Ping First
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(palette.secondaryAccent, palette.primaryAccent)
                        )
                    )
                    .clickable(enabled = !isTestingAll && servers.isNotEmpty()) { onTestAllAndRank() }
                    .padding(horizontal = 11.dp, vertical = 7.dp)
                    .testTag("test_and_sort_lowest_ping_button")
            ) {
                Icon(
                    imageVector = Icons.Default.NetworkPing,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (isTestingAll) "تست پینگ واقعی…" else "پینگ واقعی (Real) ⚡",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black
                )
            }

            // 1-Tap TCP Socket Ping All & Rank Lowest Ping First
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(palette.bgCardElevated.copy(alpha = 0.94f))
                    .border(1.1.dp, palette.accentSuccess.copy(alpha = 0.65f), RoundedCornerShape(11.dp))
                    .clickable(enabled = !isTestingAll && servers.isNotEmpty()) { onTestAllTcpPings() }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("test_all_tcp_ping_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = palette.accentSuccess,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "پینگ TCP 📡",
                    color = palette.accentSuccess,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black
                )
            }

            if (hasSubscriptions) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.bgCardElevated.copy(alpha = 0.94f))
                        .border(1.1.dp, palette.violetAccent.copy(alpha = 0.65f), RoundedCornerShape(11.dp))
                        .clickable(enabled = !isUpdatingSubs) { onUpdateAllSubscriptions() }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("configs_update_subs_button")
                ) {
                    Text(
                        text = if (isUpdatingSubs) "در حال آپدیت…" else "🔄 آپدیت اشتراک",
                        color = palette.textPrimary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            ServerSortMode.entries.forEach { mode ->
                val active = sortMode == mode
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (active) palette.deepAccent.copy(alpha = 0.96f)
                            else palette.bgCard.copy(alpha = 0.92f)
                        )
                        .border(
                            1.1.dp,
                            if (active) palette.primaryAccent else palette.borderSubtle,
                            RoundedCornerShape(11.dp)
                        )
                        .clickable { onSelectSortMode(mode) }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("sort_mode_${mode.id}")
                ) {
                    if (mode == ServerSortMode.MANUAL_DRAG) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = null,
                            tint = if (active) Color.White else palette.primaryAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    } else if (mode == ServerSortMode.LATENCY_ASC) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = null,
                            tint = if (active) Color.White else palette.accentSuccess,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = mode.labelFa,
                        color = if (active) Color.White else palette.textSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = if (active) FontWeight.Black else FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricMiniPill(label: String, color: Color) {
    Text(
        text = label,
        color = color,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1
    )
}

/**
 * Interactive drag-to-reorder state for LazyColumn items using visible item midpoints.
 */
class LazyColumnDragDropState(
    private val listState: LazyListState,
    private val getIds: () -> List<Long>,
    private val onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    private val scope: kotlinx.coroutines.CoroutineScope
) {
    var draggedItemId by mutableStateOf<Long?>(null)
        private set
    var draggedOffsetY by mutableFloatStateOf(0f)
        private set

    fun onDragStart(itemId: Long) {
        draggedItemId = itemId
        draggedOffsetY = 0f
    }

    fun onDragBy(deltaY: Float) {
        val activeId = draggedItemId ?: return
        draggedOffsetY += deltaY

        val visibleItems = listState.layoutInfo.visibleItemsInfo
        val currentVisible = visibleItems.firstOrNull { it.key == activeId } ?: return

        val ids = getIds()
        val currentIdx = ids.indexOf(activeId)
        if (currentIdx < 0) return

        val currentTop = currentVisible.offset + draggedOffsetY
        val currentBottom = currentTop + currentVisible.size
        val currentMid = (currentTop + currentBottom) * 0.5f

        val targetVisible = if (draggedOffsetY > 0f) {
            visibleItems.firstOrNull {
                it.key is Long &&
                    it.key != activeId &&
                    it.index > currentVisible.index &&
                    currentMid > (it.offset + it.size * 0.5f)
            }
        } else if (draggedOffsetY < 0f) {
            visibleItems.lastOrNull {
                it.key is Long &&
                    it.key != activeId &&
                    it.index < currentVisible.index &&
                    currentMid < (it.offset + it.size * 0.5f)
            }
        } else {
            null
        }

        if (targetVisible != null) {
            val targetId = targetVisible.key as? Long ?: return
            val targetIdx = ids.indexOf(targetId)
            if (targetIdx >= 0 && targetIdx != currentIdx) {
                draggedOffsetY += (currentVisible.offset - targetVisible.offset)
                onMove(currentIdx, targetIdx)
            }
        }

        // Gentle auto-scroll near viewport edges
        val viewportTop = listState.layoutInfo.viewportStartOffset
        val viewportBottom = listState.layoutInfo.viewportEndOffset
        val overBottom = currentBottom - (viewportBottom - 60f)
        val overTop = (viewportTop + 60f) - currentTop
        if (overBottom > 0f) {
            scope.launch { listState.scrollBy(overBottom.coerceAtMost(28f)) }
        } else if (overTop > 0f) {
            scope.launch { listState.scrollBy(-overTop.coerceAtMost(28f)) }
        }
    }

    fun onDragEnd() {
        draggedItemId = null
        draggedOffsetY = 0f
    }
}

private suspend fun LazyListState.scrollBy(delta: Float): Float {
    var consumed = 0f
    scroll {
        consumed = scrollBy(delta)
    }
    return consumed
}

@Composable
fun rememberLazyColumnDragDropState(
    listState: LazyListState,
    orderedIds: List<Long>,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit
): LazyColumnDragDropState {
    val scope = rememberCoroutineScope()
    val latestIds = remember { mutableStateOf(orderedIds) }
    latestIds.value = orderedIds
    val latestOnMove = remember { mutableStateOf(onMove) }
    latestOnMove.value = onMove

    return remember(listState) {
        LazyColumnDragDropState(
            listState = listState,
            getIds = { latestIds.value },
            onMove = { from, to -> latestOnMove.value.invoke(from, to) },
            scope = scope
        )
    }
}

/**
 * Live Xray-core JSON Config Inspector Dialog — shows the exact outbound/routing/fragment JSON
 * produced by V2rayConfigGenerator for the chosen server.
 */
@Composable
fun XrayJsonInspectorDialog(
    server: ServerConfig,
    routingSettings: VpnRoutingSettings,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = PompColors.current

    val prettyJson = remember(server, routingSettings) {
        runCatching {
            val raw = V2rayConfigGenerator.generateJson(server, routingSettings, forDelayTest = false)
            JSONObject(raw).toString(2)
        }.getOrElse { "// خطا در تولید JSON: ${it.localizedMessage}" }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 16.dp)
                .testTag("xray_json_inspector_dialog"),
            frostAlpha = 0.90f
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
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "ساختار واقعی Xray JSON",
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "${server.name} • ${server.protocol}",
                                color = palette.primaryAccent,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = palette.accentSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "REAL XRAY",
                            color = palette.accentSuccess,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 300.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(
                        text = prettyJson,
                        color = Color(0xFFA7F3D0),
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Xray Config JSON", prettyJson))
                            Toast.makeText(context, "ساختار کامل Xray JSON کپی شد ✓", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("کپی JSON", color = palette.textPrimary, fontSize = 12.sp)
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("بستن", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
