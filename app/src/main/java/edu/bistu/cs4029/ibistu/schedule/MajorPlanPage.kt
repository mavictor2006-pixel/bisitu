package edu.bistu.cs4029.ibistu.schedule

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.bistu.cs4029.ibistu.common.state.AppState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

/** 培养方案页面：缓存优先加载、方案概述 + 学业进度 + 课程清单（支持搜索）+ 课程分类。 */
@Composable
fun MajorPlanPage(
    state: AppState,
    onOpenLogin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) }

    suspend fun refreshPlan() {
        if (!state.isLoggedIn) {
            error = "请先登录教务账号"
            return
        }
        loading = true
        error = ""
        try {
            coroutineScope {
                val planDef = async { runCatching { state.majorPlanRepo.fetchAndCache(state.login) }.getOrNull() }
                val progressDef = async { runCatching { fetchAcademicProgress(state.login) }.getOrNull() }
                val fetchedPlan = planDef.await()
                val fetchedProgress = progressDef.await()
                if (fetchedPlan != null) state.majorPlan = fetchedPlan
                else if (state.majorPlan == null) error = "培养方案获取失败，请重新登录教务"
                if (fetchedProgress != null) state.academicProgress = fetchedProgress
            }
        } finally {
            loading = false
        }
    }

    LaunchedEffect(state.isLoggedIn) {
        if (state.majorPlan == null) {
            state.majorPlanRepo.loadCached()?.let { state.majorPlan = it }
        }
        if (state.isLoggedIn && (state.majorPlan == null || state.academicProgress == null)) {
            refreshPlan()
        } else if (!state.isLoggedIn && state.majorPlan == null) {
            error = "请先登录教务账号"
        }
    }

    val current = state.majorPlan
    val progress = state.academicProgress

    if (loading && current == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("正在获取培养方案...", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    if (current == null) {
        Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    error.ifBlank { "培养方案未获取到" },
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                if (state.isLoggedIn) {
                    Button(onClick = { scope.launch { refreshPlan() } }) { Text("重试") }
                } else {
                    Button(onClick = onOpenLogin) { Text("去登录") }
                }
            }
        }
        return
    }

    val requiredCredit = progress?.totalRequired?.takeIf { it > 0.0 }
        ?: current.totalCredit.takeIf { it > 0.0 }
        ?: current.groups.sumOf { it.requiredCredit }.takeIf { it > 0.0 } ?: 0.0

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部信息
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        current.planName.ifBlank { "我的培养方案" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        enabled = state.isLoggedIn && !loading,
                        onClick = { scope.launch { refreshPlan() } }
                    ) {
                        if (loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "刷新培养方案",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                val info = listOfNotNull(
                    current.levelName.takeIf { it.isNotBlank() },
                    current.department.takeIf { it.isNotBlank() },
                    current.categoryName.takeIf { it.isNotBlank() }
                ).joinToString(" | ")
                if (info.isNotBlank()) {
                    Text(
                        info,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column {
                        Text(
                            "要求学分",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            if (requiredCredit > 0) formatCredit(requiredCredit) else "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            "已修学分",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            progress?.totalTaken?.let(::formatCredit) ?: "—",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            "课程数",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            current.courses.size.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                if (progress != null && progress.totalRequired > 0.0) {
                    Spacer(Modifier.height(10.dp))
                    val ratio = (progress.totalTaken / progress.totalRequired).toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f)
                    )
                }
            }
        }

        SecondaryTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("学业进度") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("课程清单") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("课程分类") })
        }

        when (tab) {
            0 -> ProgressTab(progress, isLoggedIn = state.isLoggedIn, onRetry = { scope.launch { refreshPlan() } })
            1 -> CourseListTab(current.courses)
            else -> GroupTab(current.groups)
        }
    }
}

@Composable
private fun ProgressTab(
    progress: AcademicProgress?,
    isLoggedIn: Boolean,
    onRetry: () -> Unit
) {
    if (progress == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (isLoggedIn) "暂未获取到学业进度" else "请先登录教务账号查看学业进度",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isLoggedIn) {
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onRetry) { Text("刷新") }
                }
            }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            Text(
                "已修 ${formatCredit(progress.totalTaken)} / ${formatCredit(progress.totalRequired)} 学分",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                if (progress.passed) "已完成全部学分要求" else "尚未完成全部学分要求",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(progress.categories.size) { i ->
            ProgressNodeCard(progress.categories[i])
        }
    }
}

@Composable
private fun GroupTab(groups: List<MajorPlanGroup>) {
    if (groups.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("暂无课程分类数据", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(16.dp)
    ) {
        items(groups.size) { i ->
            val g = groups[i]
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(g.groupName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        if (g.category.isNotBlank() && g.category != g.groupName) {
                            Text(g.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            if (g.requiredCredit > 0) "${formatCredit(g.requiredCredit)} 学分" else "—",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (g.courseCount > 0) {
                            Text("${g.courseCount} 门", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseListTab(courses: List<MajorPlanCourse>) {
    if (courses.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("暂无课程数据", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }
    var searchQuery by remember { mutableStateOf("") }
    val expandedMap = remember { mutableStateMapOf<String, Boolean>() }
    val filteredCourses = remember(courses, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) courses
        else courses.filter {
            it.courseName.contains(q, ignoreCase = true) ||
                it.courseId.contains(q, ignoreCase = true) ||
                it.termDisplay.contains(q, ignoreCase = true)
        }
    }
    val grouped = remember(filteredCourses) {
        filteredCourses.groupBy { it.courseType.ifBlank { "其他" } }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("搜索课程名 / 课程号 / 学期") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "清除搜索")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        if (filteredCourses.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("没有匹配的课程", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            grouped.forEach { (type, items) ->
                item(key = type) {
                    val expanded = if (searchQuery.isNotBlank()) true else (expandedMap[type] == true)
                    Column {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedMap[type] = !expanded },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    type,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${items.size} 门 · ${formatCredit(items.sumOf { it.nutrientIncrement })} 学分",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (expanded) "▾" else "▸", color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                        AnimatedVisibility(visible = expanded) {
                            Column {
                                items.forEach { c ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(c.courseName, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                listOfNotNull(c.courseId.takeIf { it.isNotBlank() }, c.termDisplay.takeIf { it.isNotBlank() }).joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text("${formatCredit(c.nutrientIncrement)} 学分", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 学业进度分类卡片。 */
@Composable
private fun ProgressNodeCard(node: ProgressNode, depth: Int = 0) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(start = (12 + depth * 12).dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    node.name,
                    style = if (depth == 0) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                    fontWeight = if (depth == 0) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${formatCredit(node.takenCredit)} / ${formatCredit(node.requiredCredit)} 学分",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (node.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            if (depth == 0 && node.requiredCredit > 0.0) {
                Spacer(Modifier.height(6.dp))
                val ratio = (node.takenCredit / node.requiredCredit).toFloat().coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { ratio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = if (node.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            }
            if (node.children.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                node.children.forEach { child ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Text(child.name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${formatCredit(child.takenCredit)}/${formatCredit(child.requiredCredit)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (child.passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun formatCredit(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
