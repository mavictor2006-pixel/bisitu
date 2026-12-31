package edu.bistu.cs4029.ibistu.schedule

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.bistu.cs4029.ibistu.common.state.AppState
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** 按周展示的七列课程表首页。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomePage(
    state: AppState,
    onOpenLogin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isLoggedIn = state.isLoggedIn ||
        state.login.getAllCookies().isNotEmpty() ||
        (state.loginResult?.isSuccess == true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshMessage by remember { mutableStateOf("") }
    var selectedCourses by remember { mutableStateOf<List<Course>>(emptyList()) }
    var showWeekPicker by remember { mutableStateOf(false) }

    // 未登录且无缓存课表数据时才提示登录；允许离线查看已缓存课表
    if (!isLoggedIn && state.courses.isEmpty()) {
        Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("请先登录教务账号", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "登录后自动同步整学期课表、考试和成绩",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onOpenLogin) { Text("去登录") }
            }
        }
        return
    }

    val actualCurrentWeek = remember(state.termWeeks, state.weekRange) {
        state.resolveTodayWeek()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SemesterSelector(
                termOptions = state.termOptions,
                currentTermCode = state.termCode,
                currentTermName = state.termName,
                selectedTermName = state.selectedTermName,
                isLoading = state.isLoadingTerm,
                onSwitchToTerm = { code, name -> state.switchToTerm(code, name) },
                modifier = Modifier.weight(1f)
            )
            IconButton(
                enabled = isLoggedIn && !isRefreshing,
                onClick = {
                    isRefreshing = true
                    refreshMessage = ""
                    scope.launch {
                        try {
                            val termCode = state.termCode.takeIf { it.isNotBlank() }
                            val fresh = state.scheduleRepo.fetchAndCache(state.login, termCode)
                            state.applySchedule(fresh)
                            runCatching {
                                val freshExams = state.examRepo.fetchAndCache(state.login, fresh.termCode)
                                state.exams = freshExams
                            }
                            refreshMessage = "已同步最新课表（含逐周校对 · ${fresh.courses.size} 条）"
                        } catch (e: Exception) {
                            refreshMessage = "刷新失败：${e.message?.takeIf { it.isNotBlank() } ?: "请检查网络"}"
                        } finally {
                            isRefreshing = false
                        }
                    }
                }
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(imageVector = Icons.Filled.Refresh, contentDescription = "刷新课表")
                }
            }
            IconButton(
                enabled = state.courses.isNotEmpty(),
                onClick = {
                    val data = ScheduleData(
                        termName = state.termName,
                        courses = state.courses,
                        termWeeks = state.termWeeks,
                        termCode = state.termCode
                    )
                    ScheduleToIcal.shareIcs(context, data)
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "导出课表"
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = { state.showExamPage = true },
                label = { Text("考试安排") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Assignment,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
            AssistChip(
                onClick = {
                    val todayDow = LocalDate.now().dayOfWeek.value
                    val section = resolveCurrentSection(LocalTime.now())
                    state.queryEmptyClassroomsAt(todayDow, section)
                },
                label = { Text("空教室") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.MeetingRoom,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
            if (state.currentWeek != actualCurrentWeek && actualCurrentWeek in state.weekRange) {
                AssistChip(
                    onClick = { state.currentWeek = actualCurrentWeek },
                    label = { Text("回到本周") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Today,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }
        if (refreshMessage.isNotBlank()) {
            Text(
                text = refreshMessage,
                style = MaterialTheme.typography.labelSmall,
                color = if (refreshMessage.startsWith("刷新失败")) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
        if (state.termSwitchError.isNotBlank()) {
            Text(
                text = state.termSwitchError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(4.dp))
        WeekNavigator(
            currentWeek = state.currentWeek,
            actualCurrentWeek = actualCurrentWeek,
            weekRange = state.weekRange,
            onPrevious = {
                if (state.currentWeek > state.weekRange.first) state.currentWeek--
            },
            onNext = {
                if (state.currentWeek < state.weekRange.last) state.currentWeek++
            },
            onPickWeek = { showWeekPicker = true }
        )
        state.termWeeks[state.currentWeek]?.let { week ->
            if (week.startDate.isNotBlank() || week.endDate.isNotBlank()) {
                Text(
                    text = formatDateRange(week.startDate, week.endDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
        val sectionCount = remember(state.courses) {
            maxOf(DEFAULT_SECTION_COUNT, state.courses.maxOfOrNull { it.endSection } ?: DEFAULT_SECTION_COUNT)
                .coerceAtMost(MAX_SECTION_COUNT)
        }
        val todayDowForHeader = if (state.currentWeek == actualCurrentWeek) {
            LocalDate.now().dayOfWeek.value
        } else {
            null
        }
        Spacer(Modifier.height(4.dp))
        WeeklyTimeTable(
            courses = state.courses,
            currentWeek = state.currentWeek,
            sectionCount = sectionCount,
            todayDayOfWeek = todayDowForHeader,
            weekStartDate = state.termWeeks[state.currentWeek]?.startDate,
            onClickCell = { dayOfWeek, section ->
                val hits = state.courses.filter { c ->
                    c.dayOfWeek == dayOfWeek &&
                        c.beginSection <= section &&
                        c.endSection >= section &&
                        ScheduleUtils.isCourseInWeek(c.week, state.currentWeek)
                }
                if (hits.isNotEmpty()) {
                    selectedCourses = hits
                }
            },
            onLongPressCell = { dayOfWeek, section ->
                state.queryEmptyClassroomsAt(dayOfWeek, section)
            }
        )
    }

    if (showWeekPicker) {
        WeekPickerDialog(
            weekRange = state.weekRange,
            selectedWeek = state.currentWeek,
            actualCurrentWeek = actualCurrentWeek,
            onSelect = { w ->
                state.currentWeek = w
                showWeekPicker = false
            },
            onDismiss = { showWeekPicker = false }
        )
    }

    if (selectedCourses.isNotEmpty()) {
        CourseDetailDialog(
            courses = selectedCourses,
            onDismiss = { selectedCourses = emptyList() },
            onQueryEmptyClassrooms = {
                val primary = selectedCourses.first()
                selectedCourses = emptyList()
                state.queryEmptyClassroomsAt(primary.dayOfWeek, primary.beginSection)
            }
        )
    }

    // 空教室结果 BottomSheet
    if (state.showEmptyClassroomSheet) {
        EmptyClassroomSheet(state)
    }
}

@Composable
private fun CourseDetailDialog(
    courses: List<Course>,
    onDismiss: () -> Unit,
    onQueryEmptyClassrooms: () -> Unit
) {
    val primary = courses.first()
    val titleText = if (courses.size == 1) primary.name else "此时段共有 ${courses.size} 门课程"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleText, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                courses.forEachIndexed { index, course ->
                    if (index > 0) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (courses.size > 1) {
                            Text(
                                text = course.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val dayLabel = ScheduleUtils.dayLabels[course.dayOfWeek] ?: "周${course.dayOfWeek}"
                        val timeRange = listOf(course.beginTime.take(5), course.endTime.take(5))
                            .filter { it.isNotBlank() }
                            .joinToString("-")
                        val timeSuffix = if (timeRange.isNotBlank()) "（$timeRange）" else ""
                        Text("时间：$dayLabel 第${course.beginSection}-${course.endSection}节$timeSuffix")
                        if (course.classroom.isNotBlank() || course.campus.isNotBlank()) {
                            val room = listOf(course.campus, course.classroom)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            Text("地点：$room")
                        }
                        if (course.teacher.isNotBlank()) Text("教师：${course.teacher}")
                        if (course.week.isNotBlank()) Text("周次：${course.week}")
                        if (course.credit.isNotBlank()) Text("学分：${course.credit}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onQueryEmptyClassrooms) {
                Text("查此时段空教室")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

private fun resolveCurrentSection(now: LocalTime): Int {
    val fmt = DateTimeFormatter.ofPattern("HH:mm")
    for (i in sectionStartTimes.indices) {
        val end = runCatching { LocalTime.parse(sectionEndTimes[i], fmt) }.getOrNull() ?: continue
        if (!now.isAfter(end)) return i + 1
    }
    return 1
}

/** 学期名称下拉选择框。列表为空时仅显示纯文本，有列表时显示可交互下拉框。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SemesterSelector(
    termOptions: List<TermOption>,
    currentTermCode: String,
    currentTermName: String,
    selectedTermName: String,
    isLoading: Boolean,
    onSwitchToTerm: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val displayText = selectedTermName.ifBlank {
        termOptions.firstOrNull { it.termCode == currentTermCode }?.termName ?: currentTermName
    }

    if (termOptions.isEmpty()) {
        // 学期列表尚未加载：显示纯文本，与改造前行为一致
        Text(
            text = if (isLoading) "加载中…" else displayText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = modifier
        )
        return
    }

    // 学期列表已加载：显示可交互下拉框
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (!isLoading) expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = if (isLoading) "加载中…" else displayText,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            ),
            trailingIcon = {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp).padding(end = 4.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = !isLoading)
                .fillMaxWidth(),
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            termOptions.forEach { option ->
                val isSelected = option.termCode == currentTermCode
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option.termName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        if (!isSelected) {
                            onSwitchToTerm(option.termCode, option.termName)
                        }
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun formatDateRange(start: String, end: String): String {
    fun format(value: String): String {
        val parts = value.substringBefore(' ').split('-')
        if (parts.size < 3) return value
        val month = parts[1].trimStart('0').ifBlank { "0" }
        val day = parts[2].trimStart('0').ifBlank { "0" }
        return "${month}月${day}日"
    }

    return listOf(start, end)
        .filter(String::isNotBlank)
        .joinToString(" — ", transform = ::format)
}

@Composable
private fun WeekNavigator(
    currentWeek: Int,
    actualCurrentWeek: Int,
    weekRange: IntRange,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPickWeek: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious, enabled = currentWeek > weekRange.first) {
            Text("<", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onPickWeek)
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Text(
                text = "第 $currentWeek 周 ▾",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (currentWeek == actualCurrentWeek) {
                Text(
                    text = "本周",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        IconButton(onClick = onNext, enabled = currentWeek < weekRange.last) {
            Text(">", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun WeekPickerDialog(
    weekRange: IntRange,
    selectedWeek: Int,
    actualCurrentWeek: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val weeks = remember(weekRange) { weekRange.toList() }
    val rows = remember(weeks) { weeks.chunked(4) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("快速切换教学周", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { rowWeeks ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowWeeks.forEach { week ->
                            val isSelected = week == selectedWeek
                            val isActual = week == actualCurrentWeek
                            val bgColor = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isActual -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val fgColor = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                isActual -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bgColor)
                                    .then(
                                        if (isActual && !isSelected) {
                                            Modifier.border(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(10.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { onSelect(week) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "第${week}周",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected || isActual) FontWeight.Bold else FontWeight.Normal,
                                        color = fgColor
                                    )
                                    if (isActual) {
                                        Text(
                                            text = "本周",
                                            fontSize = 8.sp,
                                            color = fgColor.copy(alpha = 0.9f)
                                        )
                                    }
                                }
                            }
                        }
                        repeat(4 - rowWeeks.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (actualCurrentWeek in weekRange && actualCurrentWeek != selectedWeek) {
                TextButton(onClick = { onSelect(actualCurrentWeek) }) {
                    Text("回到本周")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WeeklyTimeTable(
    courses: List<Course>,
    currentWeek: Int,
    sectionCount: Int,
    todayDayOfWeek: Int? = null,
    weekStartDate: String? = null,
    onClickCell: (dayOfWeek: Int, section: Int) -> Unit,
    onLongPressCell: (dayOfWeek: Int, section: Int) -> Unit
) {
    val rowHeight = 52.dp
    val sectionLabelWidth = 38.dp
    val weekCourses = remember(courses, currentWeek) {
        courses.filter { c ->
            c.dayOfWeek in 1..DAYS_PER_WEEK &&
                c.beginSection >= 1 &&
                c.endSection >= c.beginSection &&
                ScheduleUtils.isCourseInWeek(c.week, currentWeek)
        }
    }

    Column {
        WeekdayHeader(
            sectionLabelWidth = sectionLabelWidth,
            todayDayOfWeek = todayDayOfWeek,
            weekStartDate = weekStartDate
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val dayWidth = (maxWidth - sectionLabelWidth) / DAYS_PER_WEEK

            // 课程卡片（下层，穿透触摸）
            weekCourses.forEach { course ->
                val clampedBegin = course.beginSection.coerceIn(1, sectionCount)
                val clampedEnd = course.endSection.coerceIn(clampedBegin, sectionCount)
                val topOffset = (rowHeight + DIVIDER_SIZE) * (clampedBegin - 1).toFloat()
                val sectionSpan = clampedEnd - clampedBegin + 1
                val cardHeight = (rowHeight + DIVIDER_SIZE) * sectionSpan.toFloat() - 2.dp
                val leftOffset = sectionLabelWidth + dayWidth * (course.dayOfWeek - 1).toFloat()
                val overlapCount = weekCourses.count { other ->
                    other.dayOfWeek == course.dayOfWeek &&
                        other.beginSection <= course.endSection &&
                        other.endSection >= course.beginSection
                } - 1

                Box(
                    modifier = Modifier
                        .offset(x = leftOffset + CELL_PADDING, y = topOffset + CELL_PADDING)
                        .width(dayWidth - CELL_PADDING * 2)
                        .height(cardHeight)
                ) {
                    TimeTableCell(course = course, overlapCount = overlapCount.coerceAtLeast(0))
                }
            }

            // 网格单元格（上层，响应点击查看详情与长按查空教室）
            TimetableGrid(
                sectionCount = sectionCount,
                rowHeight = rowHeight,
                sectionLabelWidth = sectionLabelWidth,
                onClickCell = onClickCell,
                onLongPressCell = onLongPressCell
            )

            if (weekCourses.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (courses.isEmpty()) "课表尚未发布" else "本周无课",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekdayHeader(
    sectionLabelWidth: androidx.compose.ui.unit.Dp,
    todayDayOfWeek: Int? = null,
    weekStartDate: String? = null
) {
    val baseDate = remember(weekStartDate) {
        weekStartDate?.substringBefore(' ')?.takeIf { it.isNotBlank() }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.width(sectionLabelWidth),
            contentAlignment = Alignment.Center
        ) {
            baseDate?.let {
                Text(
                    text = "${it.monthValue}月",
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        for (day in 1..DAYS_PER_WEEK) {
            val isToday = day == todayDayOfWeek
            val dayDate = baseDate?.plusDays((day - 1).toLong())
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = ScheduleUtils.dayLabels[day] ?: "?",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                    )
                    dayDate?.let {
                        Text(
                            text = "${it.dayOfMonth}",
                            fontSize = 9.sp,
                            color = if (isToday) {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimetableGrid(
    sectionCount: Int,
    rowHeight: androidx.compose.ui.unit.Dp,
    sectionLabelWidth: androidx.compose.ui.unit.Dp,
    onClickCell: (dayOfWeek: Int, section: Int) -> Unit,
    onLongPressCell: (dayOfWeek: Int, section: Int) -> Unit
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    Column(Modifier.fillMaxWidth()) {
        for (section in 1..sectionCount) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
            ) {
                SectionLabel(section = section, width = sectionLabelWidth)
                repeat(DAYS_PER_WEEK) { dayIndex ->
                    val dayOfWeek = dayIndex + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .combinedClickable(
                                onClick = { onClickCell(dayOfWeek, section) },
                                onLongClick = { onLongPressCell(dayOfWeek, section) }
                            )
                    ) {
                        if (dayIndex < DAYS_PER_WEEK - 1) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(DIVIDER_SIZE)
                                    .fillMaxHeight()
                                    .background(gridColor)
                            )
                        }
                    }
                }
            }
            if (section < sectionCount) {
                HorizontalDivider(thickness = DIVIDER_SIZE, color = gridColor)
            }
        }
    }
}

@Composable
private fun SectionLabel(section: Int, width: androidx.compose.ui.unit.Dp) {
    val startTime = sectionStartTimes.getOrNull(section - 1)
    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = section.toString(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            startTime?.let {
                Text(
                    text = it,
                    fontSize = 7.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun TimeTableCell(
    course: Course,
    overlapCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val (bg, fg) = coursePalette(course.name.hashCode(), isDark)
    Card(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 3.dp, vertical = 3.dp)
            ) {
                Text(
                    text = course.name,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 11.sp
                )
                Spacer(Modifier.height(1.dp))
                if (course.classroom.isNotBlank()) {
                    Text(
                        text = course.classroom,
                        fontSize = 8.sp,
                        lineHeight = 9.5.sp,
                        color = fg.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val start = course.beginTime.take(5).trim()
                val end = course.endTime.take(5).trim()
                val timeText = when {
                    start.isNotBlank() && end.isNotBlank() -> "$start\n$end"
                    start.isNotBlank() -> start
                    else -> end
                }
                if (timeText.isNotBlank()) {
                    Text(
                        text = timeText,
                        fontSize = 8.sp,
                        lineHeight = 9.5.sp,
                        color = fg.copy(alpha = 0.78f),
                        softWrap = false,
                        maxLines = 2,
                        overflow = TextOverflow.Clip
                    )
                }
            }
            if (overlapCount > 0) {
                Text(
                    text = "+$overlapCount",
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(2.dp)
                        .background(
                            color = fg.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 3.dp, vertical = 0.5.dp)
                )
            }
        }
    }
}

private fun coursePalette(hash: Int, isDark: Boolean): Pair<Color, Color> {
    val palette = if (isDark) darkCourseColors else lightCourseColors
    return palette[(hash and Int.MAX_VALUE) % palette.size]
}

// ── 空教室查询 BottomSheet ────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmptyClassroomSheet(state: AppState) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = {
            state.showEmptyClassroomSheet = false
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "查询空教室",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (state.queryContextText.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = state.queryContextText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))

            if (state.isClassTimeQuery) {
                Text(
                    text = "📚 要好好上课哦",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(8.dp))
            }

            when {
                state.isLoadingEmptyClassrooms -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(8.dp))
                            Text("正在查询空闲教室…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                state.emptyClassroomError.isNotBlank() && state.emptyClassrooms.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.emptyClassroomError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                else -> {
                    var searchText by remember { mutableStateOf("") }
                    val filtered = remember(state.emptyClassrooms, searchText) {
                        if (searchText.isBlank()) state.emptyClassrooms
                        else state.emptyClassrooms.filter {
                            it.name.contains(searchText, ignoreCase = true)
                        }
                    }

                    OutlinedTextField(
                        value = searchText,
                        onValueChange = { searchText = it },
                        placeholder = { Text("搜索教室名称…") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("emptyClassroomSearch")
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "共 ${filtered.size} 间空闲教室" +
                            if (searchText.isNotBlank()) "（共 ${state.emptyClassrooms.size} 间）" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(60.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("无匹配结果", style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        LazyColumn(modifier = Modifier.height(400.dp)) {
                            items(filtered, key = { it.id }) { room ->
                                EmptyClassroomRow(room)
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyClassroomRow(room: EmptyClassroom) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = room.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${room.classSeats}座",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = room.buildingName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${room.floor}层",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = room.typeName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (room.note.isNotBlank()) {
            Text(
                text = room.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

private const val DAYS_PER_WEEK = 7
private const val DEFAULT_SECTION_COUNT = 12
private const val MAX_SECTION_COUNT = 16
private val DIVIDER_SIZE = 0.5.dp
private val CELL_PADDING = 1.5.dp

private val sectionStartTimes = listOf(
    "08:00", "08:50", "09:50", "10:40", "11:30", "13:30", "14:20",
    "15:20", "16:10", "18:30", "19:20", "20:10", "21:00"
)

private val sectionEndTimes = listOf(
    "08:50", "09:50", "10:40", "11:30", "12:20", "14:20", "15:20",
    "16:10", "17:00", "19:20", "20:10", "21:00", "21:50"
)

private val lightCourseColors = listOf(
    Color(0xFFE3F2FD) to Color(0xFF0D47A1),
    Color(0xFFE8F5E9) to Color(0xFF1B5E20),
    Color(0xFFFFF3E0) to Color(0xFFE65100),
    Color(0xFFF3E5F5) to Color(0xFF4A148C),
    Color(0xFFE0F7FA) to Color(0xFF006064),
    Color(0xFFFFEBEE) to Color(0xFFB71C1C),
    Color(0xFFF1F8E9) to Color(0xFF33691E),
    Color(0xFFFFF8E1) to Color(0xFFFF6F00),
    Color(0xFFE8EAF6) to Color(0xFF1A237E),
    Color(0xFFFCE4EC) to Color(0xFF880E4F)
)

private val darkCourseColors = listOf(
    Color(0xFF16324A) to Color(0xFFD1E9FF),
    Color(0xFF1B3A24) to Color(0xFFC8F0D2),
    Color(0xFF452C12) to Color(0xFFFFE0B2),
    Color(0xFF3A1F47) to Color(0xFFEED2F7),
    Color(0xFF123840) to Color(0xFFC7F2F8),
    Color(0xFF471C22) to Color(0xFFFFCDD2),
    Color(0xFF283919) to Color(0xFFDCECC6),
    Color(0xFF423410) to Color(0xFFFFECB3),
    Color(0xFF1F274A) to Color(0xFFD5DCFA),
    Color(0xFF451B31) to Color(0xFFF8CBE0)
)
