package edu.bistu.cs4029.ibistu.chaoxing

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.bistu.cs4029.ibistu.common.state.AppState
import kotlinx.coroutines.launch

private enum class HomeworkFilter(val label: String) {
    ACTIVE_PENDING("待交(进行中)"),
    ALL_PENDING("全部未交"),
    ALL("全部")
}

private fun isPendingHomework(hw: ChaoxingHomework): Boolean =
    hw.status.contains("未提交") || hw.status.contains("未交") ||
        hw.status.contains("待做") || hw.status.contains("待重做") ||
        hw.status.contains("未完成") || hw.status.contains("已过期")

private fun isActivePending(hw: ChaoxingHomework): Boolean =
    isPendingHomework(hw) && !hw.status.contains("已过期") && !hw.deadline.contains("已过期")

/** 作业页面：聚合抓取避免触发 9010 风控，支持筛选待交(进行中)/全部未交/全部和持久化隐藏。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChaoxingPage(state: AppState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loggedIn by remember { mutableStateOf(ChaoxingClient.isLoggedIn) }
    var uname by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(HomeworkFilter.ACTIVE_PENDING) }
    var pendingDelete by remember { mutableStateOf<ChaoxingHomework?>(null) }
    var debugInfo by remember { mutableStateOf("") }

    suspend fun loadHomework() {
        if (!ChaoxingClient.isLoggedIn || loading) return
        loading = true
        error = ""
        val res = ChaoxingClient.fetchAllHomework()
        loading = false
        if (res.status == ChaoxingLoadStatus.ERROR) {
            // 保留登录态与缓存数据，避免因风控或网络波动反复强制退出登录
            val cached = if (state.chaoxingHomework.isNotEmpty()) state.chaoxingHomework
            else ChaoxingClient.loadHomeworkCache(context)
            if (cached.isNotEmpty()) {
                state.chaoxingHomework = cached
                state.chaoxingLoaded = true
                error = "刷新失败，当前显示上次缓存：${res.error.orEmpty()}"
            } else {
                error = res.error ?: "获取作业失败"
            }
            debugInfo = ChaoxingClient.debugInfo
        } else {
            state.chaoxingHomework = res.homework
            state.chaoxingLoaded = true
            ChaoxingClient.saveHomeworkCache(context, res.homework)
            debugInfo = ""
        }
    }

    // stale-while-revalidate：先展示本地缓存，本进程首次进入时后台自动刷新最新作业
    LaunchedEffect(Unit) {
        if (!ChaoxingClient.isLoggedIn) {
            ChaoxingClient.restoreCookies(context)
        }
        loggedIn = ChaoxingClient.isLoggedIn
        if (!loggedIn) return@LaunchedEffect

        if (state.chaoxingLoaded) return@LaunchedEffect

        val cached = ChaoxingClient.loadHomeworkCache(context)
        if (cached.isNotEmpty()) {
            state.chaoxingHomework = cached
        }
        loadHomework()
    }

    val nonDismissed = remember(state.chaoxingHomework, state.dismissedHomeworkIds) {
        state.chaoxingHomework.filter { it.id !in state.dismissedHomeworkIds }
    }
    val overduePendingCount = remember(nonDismissed) {
        nonDismissed.count { isPendingHomework(it) && !isActivePending(it) }
    }
    val visibleHomework = remember(nonDismissed, filter) {
        nonDismissed
            .filter { hw ->
                when (filter) {
                    HomeworkFilter.ACTIVE_PENDING -> isActivePending(hw)
                    HomeworkFilter.ALL_PENDING -> isPendingHomework(hw)
                    HomeworkFilter.ALL -> true
                }
            }
            .sortedWith(
                compareByDescending<ChaoxingHomework> { it.deadline.contains("剩余") }
                    .thenByDescending { isActivePending(it) }
                    .thenBy { it.courseName }
            )
    }

    pendingDelete?.let { hw ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("隐藏作业") },
            text = { Text("确定隐藏「${hw.title}」吗？可在页面底部随时恢复。") },
            confirmButton = {
                Button(onClick = {
                    state.dismissHomework(hw.id)
                    pendingDelete = null
                }) { Text("隐藏") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("作业", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (loggedIn) {
                    Text(
                        if (loading) "加载中..." else "共 ${visibleHomework.size} 条 · ${filter.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (loggedIn) {
                IconButton(
                    enabled = !loading,
                    onClick = { scope.launch { loadHomework() } }
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "刷新作业")
                    }
                }
                TextButton(onClick = {
                    ChaoxingClient.logout(context)
                    loggedIn = false
                    state.chaoxingHomework = emptyList()
                    state.chaoxingLoaded = false
                    error = ""
                    debugInfo = ""
                }) {
                    Text("退出")
                }
            }
        }

        if (!loggedIn) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("登录学习通后查看作业", style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = uname, onValueChange = { uname = it },
                                label = { Text("手机号 / 账号") }, singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = password, onValueChange = { password = it },
                                label = { Text("密码") }, singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    if (uname.isBlank() || password.isBlank()) {
                                        error = "请输入账号和密码"; return@Button
                                    }
                                    loading = true; error = ""
                                    scope.launch {
                                        val res = ChaoxingClient.login(context, uname.trim(), password)
                                        loading = false
                                        if (res.isSuccess) {
                                            password = ""
                                            loggedIn = true
                                            state.chaoxingLoaded = false
                                            loadHomework()
                                        } else {
                                            error = res.exceptionOrNull()?.message ?: "登录失败"
                                            debugInfo = ChaoxingClient.debugInfo
                                        }
                                    }
                                },
                                enabled = !loading, modifier = Modifier.fillMaxWidth()
                            ) { Text(if (loading) "登录中..." else "登录学习通") }
                        }
                    }
                }
                if (error.isNotBlank()) {
                    item {
                        Text(error, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            return
        }

        val filterCounts = remember(nonDismissed) {
            mapOf(
                HomeworkFilter.ACTIVE_PENDING to nonDismissed.count { isActivePending(it) },
                HomeworkFilter.ALL_PENDING to nonDismissed.count { isPendingHomework(it) },
                HomeworkFilter.ALL to nonDismissed.size
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeworkFilter.entries.forEach { f ->
                val cnt = filterCounts[f] ?: 0
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text("${f.label} ($cnt)") }
                )
            }
        }

        if (error.isNotBlank()) {
            Text(
                error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        when {
            loading && state.chaoxingHomework.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(8.dp))
                        Text("正在抓取作业...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            visibleHomework.isEmpty() -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("✅", style = MaterialTheme.typography.displaySmall)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            when (filter) {
                                HomeworkFilter.ACTIVE_PENDING -> "没有进行中的待交作业"
                                HomeworkFilter.ALL_PENDING -> "没有未交的作业"
                                HomeworkFilter.ALL -> "暂无作业记录"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (filter == HomeworkFilter.ACTIVE_PENDING && overduePendingCount > 0) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "另有 $overduePendingCount 条已过期未交作业",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { filter = HomeworkFilter.ALL_PENDING }) {
                                Text("查看全部未交")
                            }
                        }
                        if (state.dismissedHomeworkIds.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = state::restoreDismissedHomework) {
                                Text("恢复已隐藏 (${state.dismissedHomeworkIds.size})")
                            }
                        }
                    }
                }
            }

            else -> {
                val grouped = remember(visibleHomework) { visibleHomework.groupBy { it.courseName } }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    grouped.forEach { (course, items) ->
                        item(key = "course-$course") {
                            Text(
                                course,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(items, key = { it.id }) { hw ->
                            HomeworkCard(hw) { pendingDelete = hw }
                        }
                    }
                    if (state.dismissedHomeworkIds.isNotEmpty()) {
                        item {
                            TextButton(
                                onClick = state::restoreDismissedHomework,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("恢复已隐藏 (${state.dismissedHomeworkIds.size})")
                            }
                        }
                    }
                    if (debugInfo.isNotBlank()) {
                        item {
                            Text(
                                debugInfo,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeworkCard(hw: ChaoxingHomework, onDelete: () -> Unit) {
    val isPending = isPendingHomework(hw)
    val isActive = isActivePending(hw)
    val accent = when {
        isActive -> MaterialTheme.colorScheme.error
        isPending -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isPending) "!" else "✓",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    hw.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "截止: ${hw.deadline} · ${hw.status}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onDelete) {
                Text("隐藏", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
