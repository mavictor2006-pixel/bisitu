package edu.bistu.cs4029.ibistu.toolbox

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

// ── 自习室学习记录 ──────────────────────────────────────────

val STUDY_SUBJECT_OPTIONS = listOf("高数", "线代", "C语言", "英语", "专业课", "实验/论文", "自由自习")
val DEFAULT_STUDY_PRESETS = listOf(15, 25, 45, 60, 90)

fun encodeStringList(list: List<String>): String {
    val arr = JSONArray()
    list.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.forEach { arr.put(it) }
    return arr.toString()
}

fun decodeStringList(raw: String, defaults: List<String>): List<String> {
    if (raw.isBlank()) return defaults
    return runCatching {
        val arr = JSONArray(raw)
        val parsed = (0 until arr.length())
            .map { arr.optString(it, "").trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        parsed.ifEmpty { defaults }
    }.getOrDefault(defaults)
}

fun encodeIntList(list: List<Int>): String {
    val arr = JSONArray()
    list.filter { it in 1..360 }.distinct().sorted().forEach { arr.put(it) }
    return arr.toString()
}

fun decodeIntList(raw: String, defaults: List<Int>): List<Int> {
    if (raw.isBlank()) return defaults
    return runCatching {
        val arr = JSONArray(raw)
        val parsed = (0 until arr.length())
            .map { arr.optInt(it, -1) }
            .filter { it in 1..360 }
            .distinct()
            .sorted()
        parsed.ifEmpty { defaults }
    }.getOrDefault(defaults)
}

data class StudySession(
    val id: String,
    val subject: String,
    val note: String = "",
    val durationMinutes: Int,
    val dateIso: String,
    val timeLabel: String = ""
)

data class StudyStats(
    val todayMinutes: Int,
    val totalMinutes: Int,
    val streakDays: Int,
    val levelIndex: Int,
    val levelName: String,
    val levelProgress: Float,
    val bySubjectMinutes: List<Pair<String, Int>>
)

private val STUDY_LEVELS = listOf(
    0 to "萌新兔",
    120 to "认真兔",
    360 to "卷王兔",
    900 to "学霸兔",
    1800 to "战神兔"
)

fun computeStudyStats(
    sessions: List<StudySession>,
    today: LocalDate = LocalDate.now()
): StudyStats {
    val todayIso = today.toString()
    val todayMinutes = sessions.filter { it.dateIso == todayIso }.sumOf { it.durationMinutes }
    val totalMinutes = sessions.sumOf { it.durationMinutes }

    val activeDates = sessions.mapNotNull { runCatching { LocalDate.parse(it.dateIso) }.getOrNull() }.toSet()
    var streak = 0
    var cursor = if (today in activeDates) today else today.minusDays(1)
    while (cursor in activeDates) {
        streak++
        cursor = cursor.minusDays(1)
    }

    var levelIdx = 0
    for (i in STUDY_LEVELS.indices) {
        if (totalMinutes >= STUDY_LEVELS[i].first) levelIdx = i
    }
    val curMin = STUDY_LEVELS[levelIdx].first
    val nextMin = STUDY_LEVELS.getOrNull(levelIdx + 1)?.first
    val progress = if (nextMin == null) 1f else ((totalMinutes - curMin).toFloat() / (nextMin - curMin)).coerceIn(0f, 1f)

    val bySubject = sessions
        .groupBy { it.subject.ifBlank { "自由自习" } }
        .mapValues { (_, list) -> list.sumOf { it.durationMinutes } }
        .entries
        .sortedByDescending { it.value }
        .map { it.key to it.value }

    return StudyStats(
        todayMinutes = todayMinutes,
        totalMinutes = totalMinutes,
        streakDays = streak,
        levelIndex = levelIdx + 1,
        levelName = STUDY_LEVELS[levelIdx].second,
        levelProgress = progress,
        bySubjectMinutes = bySubject
    )
}

fun encodeStudySessions(sessions: List<StudySession>): String {
    val arr = JSONArray()
    sessions.forEach {
        arr.put(
            JSONObject()
                .put("id", it.id)
                .put("subject", it.subject)
                .put("note", it.note)
                .put("durationMinutes", it.durationMinutes)
                .put("dateIso", it.dateIso)
                .put("timeLabel", it.timeLabel)
        )
    }
    return arr.toString()
}

fun decodeStudySessions(raw: String): List<StudySession> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val dur = o.optInt("durationMinutes", 0)
            if (dur <= 0) return@mapNotNull null
            StudySession(
                id = o.optString("id", "ss-$i"),
                subject = o.optString("subject", "自由自习"),
                note = o.optString("note", ""),
                durationMinutes = dur,
                dateIso = o.optString("dateIso", LocalDate.now().toString()),
                timeLabel = o.optString("timeLabel", "")
            )
        }
    }.getOrDefault(emptyList())
}

// ── 自律习惯打卡 ──────────────────────────────────────────

data class HabitItem(
    val id: String,
    val name: String,
    val checkedDates: Set<String> = emptySet()
)

fun defaultHabits(): List<HabitItem> = listOf(
    HabitItem("h-c", "写 C 语言代码 45 分钟"),
    HabitItem("h-math", "高数 / 线代刷题"),
    HabitItem("h-en", "背英语单词 / 听力"),
    HabitItem("h-sport", "运动或拉伸 30 分钟")
)

fun habitStreak(habit: HabitItem, today: LocalDate = LocalDate.now()): Int {
    val dates = habit.checkedDates.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
    var streak = 0
    var cursor = if (today in dates) today else today.minusDays(1)
    while (cursor in dates) {
        streak++
        cursor = cursor.minusDays(1)
    }
    return streak
}

fun toggleHabitOnDate(habit: HabitItem, dateIso: String): HabitItem {
    val updated = if (dateIso in habit.checkedDates) {
        habit.checkedDates - dateIso
    } else {
        habit.checkedDates + dateIso
    }
    return habit.copy(checkedDates = updated)
}

fun encodeHabits(habits: List<HabitItem>): String {
    val arr = JSONArray()
    habits.forEach { h ->
        val dArr = JSONArray()
        h.checkedDates.sorted().forEach { dArr.put(it) }
        arr.put(
            JSONObject()
                .put("id", h.id)
                .put("name", h.name)
                .put("checkedDates", dArr)
        )
    }
    return arr.toString()
}

fun decodeHabits(raw: String): List<HabitItem> {
    if (raw.isBlank()) return defaultHabits()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("name", "").trim()
            if (name.isBlank()) return@mapNotNull null
            val dArr = o.optJSONArray("checkedDates")
            val dates = buildSet {
                if (dArr != null) {
                    for (j in 0 until dArr.length()) {
                        val s = dArr.optString(j, "").trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
            HabitItem(
                id = o.optString("id", "h-$i"),
                name = name,
                checkedDates = dates
            )
        }.ifEmpty { defaultHabits() }
    }.getOrDefault(defaultHabits())
}

// ── 校园极简账本 ──────────────────────────────────────────

val EXPENSE_CATEGORIES = listOf("餐饮", "饮品零食", "日用百货", "学习打印", "交通出行", "娱乐社交", "其他")
val INCOME_CATEGORIES = listOf("生活费", "兼职稿费", "奖学金", "转账报销", "其他")

data class LedgerEntry(
    val id: String,
    val amountYuan: Double,
    val isExpense: Boolean,
    val category: String,
    val note: String = "",
    val dateIso: String
)

data class MonthlyLedgerStats(
    val monthExpense: Double,
    val monthIncome: Double,
    val todayExpense: Double,
    val byCategory: List<Pair<String, Double>>
)

fun computeMonthlyLedgerStats(
    entries: List<LedgerEntry>,
    today: LocalDate = LocalDate.now()
): MonthlyLedgerStats {
    val monthPrefix = today.toString().take(7) // yyyy-MM
    val todayIso = today.toString()
    val inMonth = entries.filter { it.dateIso.startsWith(monthPrefix) }
    val monthExpense = inMonth.filter { it.isExpense }.sumOf { it.amountYuan }
    val monthIncome = inMonth.filter { !it.isExpense }.sumOf { it.amountYuan }
    val todayExpense = inMonth.filter { it.isExpense && it.dateIso == todayIso }.sumOf { it.amountYuan }
    val byCat = inMonth
        .filter { it.isExpense }
        .groupBy { it.category.ifBlank { "其他" } }
        .mapValues { (_, list) -> list.sumOf { it.amountYuan } }
        .entries
        .sortedByDescending { it.value }
        .map { it.key to it.value }
    return MonthlyLedgerStats(
        monthExpense = monthExpense,
        monthIncome = monthIncome,
        todayExpense = todayExpense,
        byCategory = byCat
    )
}

fun encodeLedgerEntries(entries: List<LedgerEntry>): String {
    val arr = JSONArray()
    entries.forEach {
        arr.put(
            JSONObject()
                .put("id", it.id)
                .put("amountYuan", it.amountYuan)
                .put("isExpense", it.isExpense)
                .put("category", it.category)
                .put("note", it.note)
                .put("dateIso", it.dateIso)
        )
    }
    return arr.toString()
}

fun decodeLedgerEntries(raw: String): List<LedgerEntry> {
    if (raw.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val amt = o.optDouble("amountYuan", 0.0)
            if (amt <= 0.0 || amt.isNaN()) return@mapNotNull null
            LedgerEntry(
                id = o.optString("id", "lg-$i"),
                amountYuan = amt,
                isExpense = o.optBoolean("isExpense", true),
                category = o.optString("category", "其他"),
                note = o.optString("note", ""),
                dateIso = o.optString("dateIso", LocalDate.now().toString())
            )
        }
    }.getOrDefault(emptyList())
}
