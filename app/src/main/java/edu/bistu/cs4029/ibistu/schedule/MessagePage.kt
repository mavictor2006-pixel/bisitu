package edu.bistu.cs4029.ibistu.schedule

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.bistu.cs4029.ibistu.common.state.AppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 消息收件箱页面：合并教学通知 + 考试提醒，支持筛选、刷新和查看详情。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagePage(state: AppState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    var refreshError by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf<MessageCategory?>(null) }
    var selectedMessage by remember { mutableStateOf<Message?>(null) }

    val allMessages = remember(state.notices, state.exams) {
        mergeMessages(state.notices, state.exams)
    }
    val filtered = remember(allMessages, selectedFilter) {
        if (selectedFilter == null) allMessages
        else allMessages.filter { it.category == selectedFilter }
    }

    suspend fun refreshMessages() {
        if (!state.isLoggedIn || refreshing) return
        refreshing = true
        refreshError = ""
        try {
            val noticeRes = withContext(Dispatchers.IO) {
                runCatching { state.noticesRepo.fetchAndCache(state.login) }
            }
            if (noticeRes.isSuccess) {
                val freshNotices = noticeRes.getOrDefault(emptyList())
                if (freshNotices.isNotEmpty()) state.notices = freshNotices
            } else {
                refreshError = "刷新通知失败：${noticeRes.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: "请稍后重试"}"
            }
            if (state.exams.isEmpty() && state.termCode.isNotBlank()) {
                val examRes = withContext(Dispatchers.IO) {
                    runCatching { state.examRepo.fetchAndCache(state.login, state.termCode) }
                }
                if (examRes.isSuccess) {
                    state.exams = examRes.getOrDefault(emptyList())
                } else if (refreshError.isBlank()) {
                    refreshError = "刷新考试失败：${examRes.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: "请稍后重试"}"
                }
            }
        } finally {
            refreshing = false
        }
    }

    LaunchedEffect(state.isLoggedIn) {
        if (state.notices.isEmpty() && state.isLoggedIn) {
            refreshMessages()
        }
    }

    Column(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("消息", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "共 ${filtered.size} 条",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                enabled = state.isLoggedIn && !refreshing,
                onClick = { scope.launch { refreshMessages() } }
            ) {
                if (refreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新消息")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("全部") }
            )
            FilterChip(
                selected = selectedFilter == MessageCategory.EXAM,
                onClick = { selectedFilter = MessageCategory.EXAM },
                label = { Text("考试") }
            )
            FilterChip(
                selected = selectedFilter == MessageCategory.NOTICE,
                onClick = { selectedFilter = MessageCategory.NOTICE },
                label = { Text("通知") }
            )
        }

        if (refreshError.isNotBlank()) {
            Text(
                refreshError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("📭", style = MaterialTheme.typography.displaySmall)
                    Spacer(Modifier.height(8.dp))
                    Text("暂无消息", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("教务通知和考试提醒会显示在这里", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                itemsIndexed(filtered, key = { idx, msg -> "${msg.id}-$idx" }) { _, message ->
                    MessageCard(message = message, onClick = { selectedMessage = message })
                }
            }
        }
    }

    selectedMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            title = { Text(msg.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${msg.publishDate.ifBlank { "未知日期" }} · ${msg.source}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (msg.content.isNotBlank()) {
                        Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text("暂无详细内容", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            confirmButton = {
                if (!msg.url.isNullOrBlank()) {
                    TextButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(msg.url)))
                        }
                    }) {
                        Text("打开链接")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedMessage = null }) {
                    Text("关闭")
                }
            }
        )
    }
}

@Composable
private fun MessageCard(message: Message, onClick: () -> Unit) {
    val (accent, icon) = when (message.category) {
        MessageCategory.EXAM -> MaterialTheme.colorScheme.error to "📝"
        MessageCategory.EVENT -> MaterialTheme.colorScheme.tertiary to "🎉"
        else -> MaterialTheme.colorScheme.primary to "📢"
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(icon, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    message.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (message.content.isNotBlank()) {
                    Text(
                        message.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "${message.publishDate} · ${message.source}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
