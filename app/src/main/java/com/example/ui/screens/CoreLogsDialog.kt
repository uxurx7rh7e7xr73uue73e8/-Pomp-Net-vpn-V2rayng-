package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.CoreLogEntry
import com.example.core.CoreLogManager
import com.example.core.LogLevel
import com.example.ui.components.GlassCard
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.theme.PompColors

@Composable
fun CoreLogsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = PompColors.current
    val isEn = LocalAppLanguage.current == AppLanguage.EN
    val logs by CoreLogManager.logs.collectAsState()
    val listState = rememberLazyListState()
    var selectedFilter by remember { mutableStateOf<LogLevel?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredLogs = remember(logs, selectedFilter, searchQuery) {
        val levelFiltered = if (selectedFilter == null) logs else logs.filter { it.level == selectedFilter }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            levelFiltered
        } else {
            levelFiltered.filter {
                it.message.lowercase().contains(q) ||
                    it.tag.lowercase().contains(q) ||
                    it.level.name.lowercase().contains(q)
            }
        }
    }

    val errorCount = remember(logs) { logs.count { it.level == LogLevel.ERROR } }

    LaunchedEffect(filteredLogs.size) {
        if (filteredLogs.isNotEmpty()) {
            listState.animateScrollToItem(filteredLogs.size - 1)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(vertical = 10.dp),
            frostAlpha = 0.88f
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
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.deepAccent.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isEn) "Live App & Core Logs" else "گزارش زنده برنامه و هسته",
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isEn) {
                                    "${filteredLogs.size} events • Xray & hevTUN"
                                } else {
                                    "${filteredLogs.size} رویداد • Xray & hevTUN"
                                },
                                color = palette.primaryAccent,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = {
                                val text = filteredLogs.joinToString("\n") {
                                    "${it.timestamp} [${it.level.name}] [${it.tag}] ${it.message}"
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "POMP NET MOHAMMAD & MoeinVenom Logs")
                                    putExtra(Intent.EXTRA_TEXT, text.ifBlank { "No logs captured yet." })
                                }
                                context.startActivity(Intent.createChooser(intent, if (isEn) "Share Logs" else "اشتراک‌گذاری گزارش"))
                            },
                            modifier = Modifier.size(34.dp).testTag("share_logs_button")
                        ) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = if (isEn) "Share logs" else "اشتراک لاگ‌ها",
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                val text = filteredLogs.joinToString("\n") {
                                    "${it.timestamp} [${it.level.name}] [${it.tag}] ${it.message}"
                                }
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Core Logs", text))
                                Toast.makeText(
                                    context,
                                    if (isEn) "Logs copied to clipboard" else "لاگ‌های برنامه کپی شد",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.size(34.dp).testTag("copy_logs_button")
                        ) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = if (isEn) "Copy logs" else "کپی لاگ‌ها",
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = { CoreLogManager.clear() },
                            modifier = Modifier.size(34.dp).testTag("clear_logs_button")
                        ) {
                            Icon(
                                Icons.Default.ClearAll,
                                contentDescription = if (isEn) "Clear logs" else "پاک کردن",
                                tint = palette.accentError,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Search bar inside Log Viewer
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = if (isEn) "Search tag or message…" else "جستجو در تگ یا متن گزارش…",
                            fontSize = 11.5.sp,
                            color = palette.textMuted
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = if (isEn) "Clear search" else "پاک کردن",
                                    tint = palette.textMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryAccent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.bgCardElevated.copy(alpha = 0.65f),
                        unfocusedContainerColor = palette.bgCardElevated.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logs_search_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Level Filter Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val chips = listOf(
                        null to if (isEn) "ALL (${logs.size})" else "همه (${logs.size})",
                        LogLevel.INFO to "INFO",
                        LogLevel.WARN to "WARN",
                        LogLevel.ERROR to if (errorCount > 0) "ERROR ($errorCount)" else "ERROR",
                        LogLevel.DEBUG to "DEBUG"
                    )
                    chips.forEach { (lvl, label) ->
                        val active = selectedFilter == lvl
                        val isErrorChip = lvl == LogLevel.ERROR && errorCount > 0 && !active
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    when {
                                        active -> palette.primaryAccent
                                        isErrorChip -> palette.accentError.copy(alpha = 0.18f)
                                        else -> palette.bgCardElevated
                                    }
                                )
                                .clickable { selectedFilter = lvl }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                color = when {
                                    active -> palette.onPrimaryAccent
                                    isErrorChip -> palette.accentError
                                    else -> palette.textSecondary
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Terminal Window
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (palette.isLight) Color(0xFF111827) else Color(0xFF07040E))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    if (filteredLogs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (isEn) "No matching logs found" else "لاگی ثبت نشده است",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(filteredLogs, key = { it.id }) { log ->
                                LogRowItem(log)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.deepAccent)
                    ) {
                        Text(if (isEn) "Close" else "بستن", fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun LogRowItem(log: CoreLogEntry) {
    val levelColor = when (log.level) {
        LogLevel.INFO -> Color(0xFF00E676)
        LogLevel.WARN -> Color(0xFFF59E0B)
        LogLevel.ERROR -> Color(0xFFFF5252)
        LogLevel.DEBUG -> Color(0xFF38BDF8)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = log.timestamp,
            color = Color(0xFF94A3B8),
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(end = 6.dp)
        )
        Text(
            text = "[${log.tag}]",
            color = levelColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(end = 6.dp)
        )
        Text(
            text = log.message,
            color = Color(0xFFE2E8F0),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
    }
}
