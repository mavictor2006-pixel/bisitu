package edu.bistu.cs4029.ibistu.toolbox

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.bistu.cs4029.ibistu.common.preferences.AppPreferences
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class CampusCountdownItem(
    val id: String,
    val title: String,
    val targetDate: String
)

private fun defaultCountdowns(): List<CampusCountdownItem> {
    val today = LocalDate.now()
    val year = today.year
    val nextWinterBreak = LocalDate.of(if (today.monthValue >= 2) year + 1 else year, 1, 18)
    val cetDay = LocalDate.of(if (today.monthValue >= 12) year + 1 else year, 6, 13)
    return listOf(
        CampusCountdownItem("def-winter", "寒假放假", nextWinterBreak.toString()),
        CampusCountdownItem("def-cet", "四六级笔试（参考）", cetDay.toString())
    )
}

private fun loadCountdowns(prefs: AppPreferences): List<CampusCountdownItem> {
    val raw = prefs.customCountdowns.trim()
    if (raw.isBlank()) return defaultCountdowns()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val title = o.optString("title").trim()
            val date = o.optString("targetDate").trim()
            if (title.isBlank() || date.isBlank()) return@mapNotNull null
            CampusCountdownItem(o.optString("id", "cd-$i"), title, date)
        }.ifEmpty { defaultCountdowns() }
    }.getOrDefault(defaultCountdowns())
}

private fun saveCountdowns(prefs: AppPreferences, items: List<CampusCountdownItem>) {
    val arr = JSONArray()
    items.forEach {
        arr.put(JSONObject().put("id", it.id).put("title", it.title).put("targetDate", it.targetDate))
    }
    prefs.customCountdowns = arr.toString()
}

private fun formatMinutesLabel(minutes: Int): String = when {
    minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60}h"
    minutes >= 60 -> "${minutes / 60}h ${minutes % 60}m"
    else -> "${minutes}m"
}

/**
 * Apple HIG 极简质感「比斯兔百宝箱」（全维度自由自定义）：
 * - Tab 0 自习室（自定义课程+一键导入课表、自定义时长预设与精确输入、倒计时/心流正计时、学习记录）
 * - Tab 1 自律 & DDL（习惯增删改打卡、日历选择器 DDL 增删改、常用直达）
 * - Tab 2 校园账本（自定义收支分类、预算管理、账单增删改、分类统计）
 */
@Composable
fun ToolboxPage(
    onBack: () -> Unit,
    scheduleCourseNames: List<String> = emptyList(),
    onOpenPayment: () -> Unit = {},
    onOpenSecondClass: () -> Unit = {},
    onOpenFood: () -> Unit = {},
    onOpenExpress: () -> Unit = {},
    onOpenUpdate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences(context) }

    var activeTab by remember { mutableIntStateOf(0) }
    var studySessions by remember { mutableStateOf(decodeStudySessions(prefs.studySessionsJson)) }
    var studySubjects by remember { mutableStateOf(decodeStringList(prefs.studySubjectsJson, STUDY_SUBJECT_OPTIONS)) }
    var studyPresets by remember { mutableStateOf(decodeIntList(prefs.studyPresetsJson, DEFAULT_STUDY_PRESETS)) }
    var habits by remember { mutableStateOf(decodeHabits(prefs.habitsJson)) }
    var countdowns by remember { mutableStateOf(loadCountdowns(prefs)) }
    var ledgerEntries by remember { mutableStateOf(decodeLedgerEntries(prefs.ledgerEntriesJson)) }
    var expenseCategories by remember { mutableStateOf(decodeStringList(prefs.expenseCategoriesJson, EXPENSE_CATEGORIES)) }
    var incomeCategories by remember { mutableStateOf(decodeStringList(prefs.incomeCategoriesJson, INCOME_CATEGORIES)) }
    var monthlyBudget by remember { mutableFloatStateOf(prefs.monthlyBudgetYuan) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("百宝箱", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "自习 · 自律 · 校园账本（全项可自定义）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        AppleSegmentedControl(
            options = listOf("自习室", "自律 & DDL", "校园账本"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )

        when (activeTab) {
            0 -> StudyRoomTab(
                sessions = studySessions,
                subjects = studySubjects,
                presets = studyPresets,
                scheduleCourseNames = scheduleCourseNames,
                onSubjectsChange = { updated ->
                    studySubjects = updated
                    prefs.studySubjectsJson = encodeStringList(updated)
                },
                onPresetsChange = { updated ->
                    val cleaned = updated.filter { it in 1..360 }.distinct().sorted().ifEmpty { DEFAULT_STUDY_PRESETS }
                    studyPresets = cleaned
                    prefs.studyPresetsJson = encodeIntList(cleaned)
                },
                onAddSession = { session ->
                    val updated = listOf(session) + studySessions
                    studySessions = updated
                    prefs.studySessionsJson = encodeStudySessions(updated)
                },
                onDeleteSession = { id ->
                    val updated = studySessions.filterNot { it.id == id }
                    studySessions = updated
                    prefs.studySessionsJson = encodeStudySessions(updated)
                }
            )
            1 -> DisciplineAndDdlTab(
                habits = habits,
                onHabitsChange = { updated ->
                    habits = updated
                    prefs.habitsJson = encodeHabits(updated)
                },
                countdowns = countdowns,
                onCountdownsChange = { updated ->
                    countdowns = updated
                    saveCountdowns(prefs, updated)
                },
                onOpenPayment = onOpenPayment,
                onOpenSecondClass = onOpenSecondClass,
                onOpenFood = onOpenFood,
                onOpenExpress = onOpenExpress,
                onOpenUpdate = onOpenUpdate
            )
            else -> LedgerTab(
                entries = ledgerEntries,
                expenseCategories = expenseCategories,
                incomeCategories = incomeCategories,
                monthlyBudget = monthlyBudget,
                onExpenseCategoriesChange = { updated ->
                    expenseCategories = updated
                    prefs.expenseCategoriesJson = encodeStringList(updated)
                },
                onIncomeCategoriesChange = { updated ->
                    incomeCategories = updated
                    prefs.incomeCategoriesJson = encodeStringList(updated)
                },
                onBudgetChange = { value ->
                    monthlyBudget = value
                    prefs.monthlyBudgetYuan = value
                },
                onUpsertEntry = { entry ->
                    val exists = ledgerEntries.any { it.id == entry.id }
                    val updated = if (exists) {
                        ledgerEntries.map { if (it.id == entry.id) entry else it }
                    } else {
                        listOf(entry) + ledgerEntries
                    }
                    ledgerEntries = updated
                    prefs.ledgerEntriesJson = encodeLedgerEntries(updated)
                },
                onDeleteEntry = { id ->
                    val updated = ledgerEntries.filterNot { it.id == id }
                    ledgerEntries = updated
                    prefs.ledgerEntriesJson = encodeLedgerEntries(updated)
                }
            )
        }
    }
}

// ── Tab 0: 自习室 ──────────────────────────────────────────

@Composable
private fun StudyRoomTab(
    sessions: List<StudySession>,
    subjects: List<String>,
    presets: List<Int>,
    scheduleCourseNames: List<String>,
    onSubjectsChange: (List<String>) -> Unit,
    onPresetsChange: (List<Int>) -> Unit,
    onAddSession: (StudySession) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val today = remember { LocalDate.now() }
    val stats = remember(sessions, today) { computeStudyStats(sessions, today) }

    var timerMode by remember { mutableIntStateOf(0) } // 0 = 倒计时, 1 = 正计时心流
    var targetMinutes by remember { mutableIntStateOf(presets.firstOrNull { it == 25 } ?: presets.firstOrNull() ?: 25) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var selectedSubject by remember(subjects) {
        mutableStateOf(if (subjects.contains("高数")) "高数" else subjects.firstOrNull() ?: "自由自习")
    }
    var studyNote by remember { mutableStateOf("") }
    var toastMsg by remember { mutableStateOf("") }
    var showManualDialog by remember { mutableStateOf(false) }
    var showManageSubjectsDialog by remember { mutableStateOf(false) }
    var showManagePresetsDialog by remember { mutableStateOf(false) }
    var showExactMinutesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(subjects) {
        if (selectedSubject !in subjects && subjects.isNotEmpty()) {
            selectedSubject = subjects.first()
        }
    }

    fun saveSession(minutes: Int, subject: String, note: String, dateIso: String) {
        if (minutes <= 0) return
        val timeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        onAddSession(
            StudySession(
                id = "ss-${System.currentTimeMillis()}",
                subject = subject,
                note = note.trim(),
                durationMinutes = minutes,
                dateIso = dateIso,
                timeLabel = timeStr
            )
        )
        toastMsg = "已记录：$subject ${minutes} 分钟 ✓"
    }

    LaunchedEffect(running, timerMode, targetMinutes) {
        while (running) {
            delay(1000L)
            elapsedSeconds += 1
            if (timerMode == 0 && elapsedSeconds >= targetMinutes * 60) {
                running = false
                saveSession(targetMinutes, selectedSubject, studyNote, LocalDate.now().toString())
                elapsedSeconds = 0
                studyNote = ""
            }
        }
    }

    if (showManualDialog) {
        ManualStudyDialog(
            subjects = subjects,
            defaultSubject = selectedSubject,
            onManageSubjects = { showManageSubjectsDialog = true },
            onDismiss = { showManualDialog = false },
            onSave = { subj, note, mins, date ->
                saveSession(mins, subj, note, date.toString())
                showManualDialog = false
            }
        )
    }

    if (showManageSubjectsDialog) {
        ManageStringListDialog(
            title = "自定义学习课程 / 学科",
            hint = "输入任意课程或主题（如：电路分析、考研数学）",
            items = subjects,
            defaults = STUDY_SUBJECT_OPTIONS,
            extraActionLabel = if (scheduleCourseNames.isNotEmpty()) "从我的课表导入（${scheduleCourseNames.size}门）" else null,
            onExtraAction = if (scheduleCourseNames.isNotEmpty()) {
                {
                    val merged = (subjects + scheduleCourseNames).distinctBy { it.lowercase() }
                    onSubjectsChange(merged)
                }
            } else {
                null
            },
            onSave = { updated ->
                onSubjectsChange(updated)
                showManageSubjectsDialog = false
            },
            onDismiss = { showManageSubjectsDialog = false }
        )
    }

    if (showManagePresetsDialog) {
        ManagePresetsDialog(
            presets = presets,
            onSave = { updated ->
                onPresetsChange(updated)
                showManagePresetsDialog = false
            },
            onDismiss = { showManagePresetsDialog = false }
        )
    }

    if (showExactMinutesDialog) {
        var draft by remember(targetMinutes) { mutableStateOf(targetMinutes.toString()) }
        AlertDialog(
            onDismissRequest = { showExactMinutesDialog = false },
            title = { Text("自定义本次时长") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("分钟数（1 - 360）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                val mins = draft.toIntOrNull()
                Button(
                    enabled = mins != null && mins in 1..360,
                    onClick = {
                        if (mins != null) targetMinutes = mins
                        showExactMinutesDialog = false
                    }
                ) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showExactMinutesDialog = false }) { Text("取消") } }
        )
    }

    val totalSec = targetMinutes * 60
    val displaySec = if (timerMode == 0) (totalSec - elapsedSeconds).coerceAtLeast(0) else elapsedSeconds
    val ringProgress = if (timerMode == 0) {
        if (totalSec > 0) displaySec.toFloat() / totalSec else 0f
    } else {
        ((elapsedSeconds % 3600).toFloat() / 3600f).coerceIn(0f, 1f)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AppleInsetCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            "Lv.${stats.levelIndex} ${stats.levelName}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = { showManualDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("补录记录")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricBlock("今日专注", formatMinutesLabel(stats.todayMinutes), MaterialTheme.colorScheme.primary)
                    MetricBlock("连续自律", "${stats.streakDays} 天", MaterialTheme.colorScheme.tertiary)
                    MetricBlock("累计时长", formatMinutesLabel(stats.totalMinutes), MaterialTheme.colorScheme.secondary)
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { stats.levelProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }

        item {
            AppleInsetCard {
                AppleSegmentedControl(
                    options = listOf("倒计时", "正计时心流"),
                    selectedIndex = timerMode,
                    onSelect = {
                        running = false
                        elapsedSeconds = 0
                        timerMode = it
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))

                // 学科芯片 + 自定义管理入口
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subjects.forEach { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showManageSubjectsDialog = true },
                        label = { Text("+ 自定义课程", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                OutlinedTextField(
                    value = studyNote,
                    onValueChange = { studyNote = it.take(40) },
                    label = { Text("这次学了什么（可选，如：线代第三章习题）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (timerMode == 0 && !running && elapsedSeconds == 0) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { mins ->
                            FilterChip(
                                selected = targetMinutes == mins,
                                onClick = { targetMinutes = mins },
                                label = { Text("${mins}m", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { showManagePresetsDialog = true },
                            label = { Text("+ 管理时长", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "当前：${targetMinutes} 分钟 ✎",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showExactMinutesDialog = true }
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .width(110.dp)
                        )
                        Slider(
                            value = targetMinutes.coerceIn(1, 180).toFloat(),
                            onValueChange = { targetMinutes = it.toInt().coerceIn(1, 180) },
                            valueRange = 1f..180f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                val ringStart = MaterialTheme.colorScheme.primary
                val ringEnd = MaterialTheme.colorScheme.tertiary
                val trackColor = MaterialTheme.colorScheme.outlineVariant

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 14.dp.toPx()
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(ringStart, ringEnd, ringStart)),
                                startAngle = -90f,
                                sweepAngle = 360f * ringProgress,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val hh = displaySec / 3600
                            val mm = (displaySec % 3600) / 60
                            val ss = displaySec % 60
                            val formatted = if (hh > 0) {
                                String.format(Locale.US, "%d:%02d:%02d", hh, mm, ss)
                            } else {
                                String.format(Locale.US, "%02d:%02d", mm, ss)
                            }
                            Text(
                                formatted,
                                style = TextStyle(
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            )
                            Text(
                                if (running) "$selectedSubject · 专注中" else selectedSubject,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                }

                if (toastMsg.isNotBlank()) {
                    Text(
                        toastMsg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                    Spacer(Modifier.height(4.dp))
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(onClick = { toastMsg = ""; running = !running }) {
                        Icon(
                            if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (running) "暂停" else if (elapsedSeconds > 0) "继续" else "开始")
                    }
                    if (elapsedSeconds >= 60) {
                        OutlinedButton(onClick = {
                            running = false
                            val mins = (elapsedSeconds / 60).coerceAtLeast(1)
                            saveSession(mins, selectedSubject, studyNote, LocalDate.now().toString())
                            elapsedSeconds = 0
                            studyNote = ""
                        }) {
                            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("结算记录")
                        }
                    }
                    OutlinedButton(onClick = { running = false; elapsedSeconds = 0 }) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("重置")
                    }
                }
            }
        }

        if (stats.bySubjectMinutes.isNotEmpty()) {
            item {
                AppleInsetCard {
                    Text("学科时长分布", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    val maxMins = stats.bySubjectMinutes.maxOf { it.second }.coerceAtLeast(1)
                    stats.bySubjectMinutes.take(6).forEach { (subj, mins) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(subj, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(72.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            LinearProgressIndicator(
                                progress = { mins.toFloat() / maxMins },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.outlineVariant
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                formatMinutesLabel(mins),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(44.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                "学习记录（${sessions.size}）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        if (sessions.isEmpty()) {
            item {
                AppleInsetCard {
                    Text(
                        "还没有学习记录，开始一次专注或点击「补录记录」吧。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item {
                AppleInsetCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                    sessions.take(20).forEachIndexed { idx, s ->
                        if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (s.note.isNotBlank()) "${s.subject} · ${s.note}" else s.subject,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    listOf(s.dateIso, s.timeLabel).filter { it.isNotBlank() }.joinToString(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "${s.durationMinutes} min",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { onDeleteSession(s.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "删除", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

// ── Tab 1: 自律 & DDL ──────────────────────────────────────

@Composable
private fun DisciplineAndDdlTab(
    habits: List<HabitItem>,
    onHabitsChange: (List<HabitItem>) -> Unit,
    countdowns: List<CampusCountdownItem>,
    onCountdownsChange: (List<CampusCountdownItem>) -> Unit,
    onOpenPayment: () -> Unit,
    onOpenSecondClass: () -> Unit,
    onOpenFood: () -> Unit,
    onOpenExpress: () -> Unit,
    onOpenUpdate: () -> Unit
) {
    val today = remember { LocalDate.now() }
    val todayIso = today.toString()
    val doneCount = habits.count { todayIso in it.checkedDates }

    var editingHabit by remember { mutableStateOf<HabitItem?>(null) }
    var showAddHabit by remember { mutableStateOf(false) }
    var editingDdl by remember { mutableStateOf<CampusCountdownItem?>(null) }
    var showAddDdl by remember { mutableStateOf(false) }

    if (showAddHabit || editingHabit != null) {
        val target = editingHabit
        var nameDraft by remember(target) { mutableStateOf(target?.name ?: "") }
        AlertDialog(
            onDismissRequest = { showAddHabit = false; editingHabit = null },
            title = { Text(if (target == null) "添加自律习惯" else "编辑自律习惯") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(24) },
                    label = { Text("习惯名称（如：早睡不熬夜）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = nameDraft.isNotBlank(),
                    onClick = {
                        val trimmed = nameDraft.trim()
                        if (target == null) {
                            onHabitsChange(habits + HabitItem("h-${System.currentTimeMillis()}", trimmed))
                        } else {
                            onHabitsChange(habits.map { if (it.id == target.id) it.copy(name = trimmed) else it })
                        }
                        showAddHabit = false
                        editingHabit = null
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showAddHabit = false; editingHabit = null }) { Text("取消") }
            }
        )
    }

    if (showAddDdl || editingDdl != null) {
        val target = editingDdl
        val initialDate = target?.targetDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now().plusDays(14)
        AddOrEditCountdownDialog(
            dialogTitle = if (target == null) "添加 DDL 倒计时" else "编辑 DDL 倒计时",
            initialTitle = target?.title ?: "",
            initialDate = initialDate,
            onDismiss = { showAddDdl = false; editingDdl = null },
            onSave = { title, date ->
                if (target == null) {
                    onCountdownsChange(countdowns + CampusCountdownItem("cd-${System.currentTimeMillis()}", title, date.toString()))
                } else {
                    onCountdownsChange(countdowns.map { if (it.id == target.id) it.copy(title = title, targetDate = date.toString()) else it })
                }
                showAddDdl = false
                editingDdl = null
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AppleInsetCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("今日自律打卡", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "已完成 $doneCount / ${habits.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showAddHabit = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("添加")
                    }
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { if (habits.isEmpty()) 0f else doneCount.toFloat() / habits.size },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
                Spacer(Modifier.height(8.dp))
                habits.forEachIndexed { idx, habit ->
                    if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    val checked = todayIso in habit.checkedDates
                    val streak = habitStreak(habit, today)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onHabitsChange(habits.map { if (it.id == habit.id) toggleHabitOnDate(it, todayIso) else it })
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
                            border = BorderStroke(
                                1.5.dp,
                                if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.size(24.dp)
                        ) {
                            if (checked) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            habit.name,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (streak > 0) {
                            Text("${streak}天", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.tertiary)
                        }
                        IconButton(onClick = { editingHabit = habit }) {
                            Icon(Icons.Filled.Edit, contentDescription = "编辑", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onHabitsChange(habits.filterNot { it.id == habit.id }) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("校园 DDL 倒计时", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showAddDdl = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("添加")
                }
            }
        }
        itemsIndexed(countdowns, key = { idx, item -> "${item.id}-$idx" }) { _, item ->
            val target = remember(item.targetDate) {
                runCatching { LocalDate.parse(item.targetDate, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
            }
            val days = target?.let { ChronoUnit.DAYS.between(today, it) }
            val badgeText = when {
                days == null -> "—"
                days > 0L -> "D-$days"
                days == 0L -> "TODAY"
                else -> "+${-days}"
            }
            AppleInsetCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editingDdl = item },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (days != null && days in 0..7) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            badgeText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (days != null && days in 0..7) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            item.targetDate + when {
                                days == null -> ""
                                days > 0 -> " · 还有 $days 天"
                                days == 0L -> " · 就是今天"
                                else -> " · 已过 ${-days} 天"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editingDdl = item }) {
                        Icon(Icons.Filled.Edit, contentDescription = "编辑", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onCountdownsChange(countdowns.filterNot { it.id == item.id }) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "删除", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Text("常用直达", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickPill("付款码", Icons.Filled.QrCode2, onOpenPayment)
                QuickPill("活动与二课", Icons.Filled.EventAvailable, onOpenSecondClass)
                QuickPill("今天吃啥", Icons.Filled.Restaurant, onOpenFood)
                QuickPill("快递查询", Icons.Filled.LocalShipping, onOpenExpress)
                QuickPill("检查更新", Icons.Filled.SystemUpdate, onOpenUpdate)
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

// ── Tab 2: 校园账本 ──────────────────────────────────────────

@Composable
private fun LedgerTab(
    entries: List<LedgerEntry>,
    expenseCategories: List<String>,
    incomeCategories: List<String>,
    monthlyBudget: Float,
    onExpenseCategoriesChange: (List<String>) -> Unit,
    onIncomeCategoriesChange: (List<String>) -> Unit,
    onBudgetChange: (Float) -> Unit,
    onUpsertEntry: (LedgerEntry) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    val today = remember { LocalDate.now() }
    val stats = remember(entries, today) { computeMonthlyLedgerStats(entries, today) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<LedgerEntry?>(null) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var managingCategoryType by remember { mutableStateOf<Boolean?>(null) } // true=支出, false=收入

    if (showBudgetDialog) {
        var draft by remember(monthlyBudget) { mutableStateOf(monthlyBudget.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("设置每月生活费预算") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("预算金额（元）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    draft.toFloatOrNull()?.takeIf { it >= 0f }?.let(onBudgetChange)
                    showBudgetDialog = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showBudgetDialog = false }) { Text("取消") } }
        )
    }

    managingCategoryType?.let { isExp ->
        ManageStringListDialog(
            title = if (isExp) "自定义支出分类" else "自定义收入分类",
            hint = "输入新分类名（如：奶茶、水电、网费）",
            items = if (isExp) expenseCategories else incomeCategories,
            defaults = if (isExp) EXPENSE_CATEGORIES else INCOME_CATEGORIES,
            onSave = { updated ->
                if (isExp) onExpenseCategoriesChange(updated) else onIncomeCategoriesChange(updated)
                managingCategoryType = null
            },
            onDismiss = { managingCategoryType = null }
        )
    }

    if (showAddDialog || editingEntry != null) {
        AddOrEditLedgerDialog(
            initialEntry = editingEntry,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            onManageCategories = { isExp -> managingCategoryType = isExp },
            onDismiss = { showAddDialog = false; editingEntry = null },
            onSave = { entry ->
                onUpsertEntry(entry)
                showAddDialog = false
                editingEntry = null
            }
        )
    }

    val budgetLeft = monthlyBudget - stats.monthExpense
    val budgetRatio = if (monthlyBudget > 0f) (stats.monthExpense / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AppleInsetCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${today.monthValue}月生活费概览", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showBudgetDialog = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("预算 ¥${monthlyBudget.toInt()}")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricBlock("本月支出", String.format(Locale.US, "¥%.2f", stats.monthExpense), MaterialTheme.colorScheme.tertiary)
                    MetricBlock("本月收入", String.format(Locale.US, "¥%.2f", stats.monthIncome), MaterialTheme.colorScheme.primary)
                    MetricBlock("今日花费", String.format(Locale.US, "¥%.2f", stats.todayExpense), MaterialTheme.colorScheme.secondary)
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { budgetRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = if (budgetLeft < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (budgetLeft >= 0) "预算剩余 ¥${String.format(Locale.US, "%.2f", budgetLeft)}"
                    else "已超支 ¥${String.format(Locale.US, "%.2f", -budgetLeft)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (budgetLeft < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showAddDialog = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("记一笔")
                    }
                    OutlinedButton(onClick = { managingCategoryType = true }) {
                        Text("管理分类")
                    }
                }
            }
        }

        if (stats.byCategory.isNotEmpty()) {
            item {
                AppleInsetCard {
                    Text("本月消费分类", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    val maxAmt = stats.byCategory.maxOf { it.second }.coerceAtLeast(1.0)
                    stats.byCategory.forEach { (cat, amt) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(cat, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(68.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            LinearProgressIndicator(
                                progress = { (amt / maxAmt).toFloat() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.outlineVariant
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                String.format(Locale.US, "¥%.1f", amt),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(56.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                "账单明细（${entries.size}）",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (entries.isEmpty()) {
            item {
                AppleInsetCard {
                    Text(
                        "还没有账单记录，点击上方「记一笔」开始记录吧。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val sorted = entries.sortedWith(compareByDescending<LedgerEntry> { it.dateIso }.thenByDescending { it.id })
            item {
                AppleInsetCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)) {
                    sorted.take(30).forEachIndexed { idx, e ->
                        if (idx > 0) HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingEntry = e }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (e.note.isNotBlank()) "${e.category} · ${e.note}" else e.category,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(e.dateIso, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                (if (e.isExpense) "-" else "+") + String.format(Locale.US, "¥%.2f", e.amountYuan),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                color = if (e.isExpense) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { editingEntry = e }) {
                                Icon(Icons.Filled.Edit, contentDescription = "编辑", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteEntry(e.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "删除", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

// ── 通用自定义管理弹窗 ──────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageStringListDialog(
    title: String,
    hint: String,
    items: List<String>,
    defaults: List<String>,
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var list by remember(items) { mutableStateOf(items) }
    var draft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.take(18) },
                        label = { Text(hint) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = draft.isNotBlank(),
                        onClick = {
                            val trimmed = draft.trim()
                            if (list.none { it.equals(trimmed, ignoreCase = true) }) {
                                list = list + trimmed
                            }
                            draft = ""
                        }
                    ) { Text("添加") }
                }
                if (extraActionLabel != null && onExtraAction != null) {
                    OutlinedButton(
                        onClick = {
                            onExtraAction()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(extraActionLabel) }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    list.forEach { entry ->
                        InputChip(
                            selected = true,
                            onClick = { if (list.size > 1) list = list.filterNot { it == entry } },
                            label = { Text(entry, style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = {
                                if (list.size > 1) {
                                    Icon(Icons.Filled.Close, contentDescription = "删除", modifier = Modifier.size(14.dp))
                                }
                            }
                        )
                    }
                }
                TextButton(onClick = { list = defaults }) {
                    Text("恢复默认列表")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(list.ifEmpty { defaults }) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManagePresetsDialog(
    presets: List<Int>,
    onSave: (List<Int>) -> Unit,
    onDismiss: () -> Unit
) {
    var list by remember(presets) { mutableStateOf(presets) }
    var draft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义专注时长预设") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("分钟数（1-360）") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    val parsed = draft.toIntOrNull()
                    Button(
                        enabled = parsed != null && parsed in 1..360,
                        onClick = {
                            if (parsed != null) {
                                list = (list + parsed).distinct().sorted()
                            }
                            draft = ""
                        }
                    ) { Text("添加") }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    list.forEach { mins ->
                        InputChip(
                            selected = true,
                            onClick = { if (list.size > 1) list = list.filterNot { it == mins } },
                            label = { Text("${mins}m", style = MaterialTheme.typography.labelSmall) },
                            trailingIcon = {
                                if (list.size > 1) {
                                    Icon(Icons.Filled.Close, contentDescription = "删除", modifier = Modifier.size(14.dp))
                                }
                            }
                        )
                    }
                }
                TextButton(onClick = { list = DEFAULT_STUDY_PRESETS }) {
                    Text("恢复默认时长")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(list.ifEmpty { DEFAULT_STUDY_PRESETS }) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

// ── 业务弹窗（统一内置日历 DatePickerDialog）────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampusDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val initialMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = pickerState.selectedDateMillis
                val picked = millis?.let {
                    Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                } ?: initialDate
                onConfirm(picked)
            }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
private fun AddOrEditCountdownDialog(
    dialogTitle: String,
    initialTitle: String,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (String, LocalDate) -> Unit
) {
    var titleDraft by remember { mutableStateOf(initialTitle) }
    var selectedDate by remember { mutableStateOf(initialDate) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        CampusDatePickerDialog(
            initialDate = selectedDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { selectedDate = it; showDatePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it.take(20) },
                    label = { Text("事件名称（如：期末周、实验DDL）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DateSelectorField(selectedDate = selectedDate, onClick = { showDatePicker = true })
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(7L to "+7天", 14L to "+14天", 30L to "+30天").forEach { (d, label) ->
                        FilterChip(
                            selected = false,
                            onClick = { selectedDate = LocalDate.now().plusDays(d) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = titleDraft.isNotBlank(),
                onClick = { onSave(titleDraft.trim(), selectedDate) }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ManualStudyDialog(
    subjects: List<String>,
    defaultSubject: String,
    onManageSubjects: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (subject: String, note: String, minutes: Int, date: LocalDate) -> Unit
) {
    var subject by remember(subjects) { mutableStateOf(if (defaultSubject in subjects) defaultSubject else subjects.firstOrNull() ?: "自由自习") }
    var note by remember { mutableStateOf("") }
    var minutesDraft by remember { mutableStateOf("45") }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        CampusDatePickerDialog(
            initialDate = selectedDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { selectedDate = it; showDatePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("补录学习记录") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subjects.forEach { subj ->
                        FilterChip(
                            selected = subject == subj,
                            onClick = { subject = subj },
                            label = { Text(subj, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = onManageSubjects,
                        label = { Text("+ 自定义", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                OutlinedTextField(
                    value = minutesDraft,
                    onValueChange = { minutesDraft = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("学习时长（分钟）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(40) },
                    label = { Text("学了什么（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DateSelectorField(selectedDate = selectedDate, onClick = { showDatePicker = true })
            }
        },
        confirmButton = {
            val mins = minutesDraft.toIntOrNull() ?: 0
            Button(enabled = mins > 0, onClick = { onSave(subject, note, mins, selectedDate) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun AddOrEditLedgerDialog(
    initialEntry: LedgerEntry?,
    expenseCategories: List<String>,
    incomeCategories: List<String>,
    onManageCategories: (isExpense: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSave: (LedgerEntry) -> Unit
) {
    var typeIndex by remember(initialEntry) { mutableIntStateOf(if (initialEntry?.isExpense == false) 1 else 0) }
    val isExpense = typeIndex == 0
    val categories = if (isExpense) expenseCategories else incomeCategories
    var selectedCategory by remember(initialEntry, categories) {
        mutableStateOf(
            initialEntry?.category?.takeIf { it in categories } ?: categories.firstOrNull() ?: "其他"
        )
    }
    var amountDraft by remember(initialEntry) {
        mutableStateOf(initialEntry?.amountYuan?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "")
    }
    var noteDraft by remember(initialEntry) { mutableStateOf(initialEntry?.note ?: "") }
    var selectedDate by remember(initialEntry) {
        mutableStateOf(initialEntry?.dateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        CampusDatePickerDialog(
            initialDate = selectedDate,
            onDismiss = { showDatePicker = false },
            onConfirm = { selectedDate = it; showDatePicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialEntry == null) "记一笔" else "编辑账单") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppleSegmentedControl(
                    options = listOf("支出", "收入"),
                    selectedIndex = typeIndex,
                    onSelect = {
                        typeIndex = it
                        selectedCategory = (if (it == 0) expenseCategories else incomeCategories).firstOrNull() ?: "其他"
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountDraft,
                    onValueChange = { amountDraft = it },
                    label = { Text("金额（元）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { onManageCategories(isExpense) },
                        label = { Text("+ 自定义", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it.take(30) },
                    label = { Text("备注（可选，如：一食堂午饭）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DateSelectorField(selectedDate = selectedDate, onClick = { showDatePicker = true })
            }
        },
        confirmButton = {
            val amount = amountDraft.toDoubleOrNull() ?: 0.0
            Button(
                enabled = amount > 0.0,
                onClick = {
                    onSave(
                        LedgerEntry(
                            id = initialEntry?.id ?: "lg-${System.currentTimeMillis()}",
                            amountYuan = amount,
                            isExpense = isExpense,
                            category = selectedCategory,
                            note = noteDraft.trim(),
                            dateIso = selectedDate.toString()
                        )
                    )
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

// ── Apple HIG 通用基础组件 ──────────────────────────────────

@Composable
private fun AppleSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val trackBg = if (isDark) Color(0xFF1A2633) else Color(0xFFE4EBF1)
    val selectedBg = if (isDark) Color(0xFF28394B) else Color.White

    Surface(modifier = modifier, shape = RoundedCornerShape(14.dp), color = trackBg) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEachIndexed { index, label ->
                val active = index == selectedIndex
                val bg by animateColorAsState(
                    targetValue = if (active) selectedBg else Color.Transparent,
                    label = "seg-bg"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(bg)
                        .clickable { onSelect(index) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AppleInsetCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
private fun DateSelectorField(
    selectedDate: LocalDate,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("日期（点击选择）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    selectedDate.toString(),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text("选择 ›", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun MetricBlock(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.ExtraBold,
            color = accent
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuickPill(label: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
