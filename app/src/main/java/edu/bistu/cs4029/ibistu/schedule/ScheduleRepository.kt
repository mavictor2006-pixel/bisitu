package edu.bistu.cs4029.ibistu.schedule

import android.util.Log
import edu.bistu.cs4029.ibistu.login.BistuLogin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "ScheduleRepository"
private const val WEEKLY_FETCH_CONCURRENCY = 4

/** 从教务系统获取当前学期课表（或指定 termCode 的课表）。
 *  同时抓取整学期课表与逐周课表并合并，以周课表为权威（修正调课/停课/补课/分周换教室），
 *  对拉取失败或未覆盖的周次用学期课表兜底。 */
suspend fun fetchSchedule(login: BistuLogin, termCode: String? = null): ScheduleData = withContext(Dispatchers.IO) {
    val actualTermCode: String
    val actualTermName: String

    if (termCode != null) {
        actualTermCode = termCode
        actualTermName = runCatching {
            val termJson = login.get(
                "https://jwxt.bistu.edu.cn/jwapp/sys/homeapp/api/home/kb/xnxq.do"
            )
            val termList = JSONObject(termJson).getJSONArray("datas")
            findTermName(termList, termCode)
        }.onFailure { if (it is CancellationException) throw it }.getOrNull() ?: run {
            Log.w(TAG, "termCode=$termCode 未在 xnxq.do 中找到或解析失败，回退到默认名称")
            "$termCode 学期"
        }
    } else {
        val termJson = login.post(
            "https://jwxt.bistu.edu.cn/jwapp/sys/jwpubapp/modules/gg/cxmrxnxq.do",
            mapOf("CSDM" to "SYS", "ZCSDM" to "DQXNXQDM", "SFSY" to "1")
        )
        val termRows = JSONObject(termJson)
            .getJSONObject("datas")
            .getJSONObject("cxmrxnxq")
            .getJSONArray("rows")
        val term = termRows.getJSONObject(0)
        actualTermCode = term.getString("XNXQDM")
        actualTermName = term.getString("XNXQMC")
    }

    // 先获取教学周日期映射
    val termWeeks = runCatching {
        val weeksJson = login.post(
            "https://jwxt.bistu.edu.cn/jwapp/sys/kbbpapp/api/schoolCalendar/getTermWeeks.do",
            mapOf("XNXQDM" to actualTermCode)
        )
        val weeks = JSONObject(weeksJson)
            .getJSONObject("datas")
            .getJSONArray("getTermWeeks")

        val list = (0 until weeks.length()).map { index ->
            val week = weeks.getJSONObject(index)
            week.optInt("serialNumber", 0) to Pair(
                week.optString("startDate", ""),
                week.optString("endDate", "")
            )
        }
        list.filter { it.first > 0 }.associate { (num, dates) ->
            num to TermWeek(weekNumber = num, startDate = dates.first, endDate = dates.second)
        }
    }.onFailure { error ->
        if (error is CancellationException) throw error
        Log.w(TAG, "Unable to load term week dates", error)
    }.getOrDefault(emptyMap())

    val campusJson = login.get(
        "https://jwxt.bistu.edu.cn/jwapp/sys/homeapp/api/home/student/getMyScheduledCampus.do?termCode=$actualTermCode"
    )
    val campusRoot = JSONObject(campusJson)
    checkScheduleResponse(campusRoot)
    val campuses = campusRoot.getJSONArray("datas")
    val campusCodes = (0 until campuses.length()).map { campuses.getJSONObject(it).getString("id") }.distinct()
    val semesterCourses = campusCodes.flatMap { campusCode ->
        fetchTermCourses(login, actualTermCode, campusCode)
    }

    val allCourses = if (termWeeks.isNotEmpty() && campusCodes.isNotEmpty()) {
        val sortedWeeks = termWeeks.keys.sorted()
        val semaphore = Semaphore(WEEKLY_FETCH_CONCURRENCY)
        val weeklyResults = coroutineScope {
            sortedWeeks.map { weekNum ->
                async {
                    semaphore.withPermit {
                        runCatching {
                            campusCodes.flatMap { campusCode ->
                                fetchWeekCourses(login, actualTermCode, campusCode, weekNum)
                            }
                        }.onFailure { error ->
                            if (error is CancellationException) throw error
                            Log.w(TAG, "Failed to fetch weekly schedule for term=$actualTermCode week=$weekNum: ${error.message}")
                        }.let { result -> weekNum to result }
                    }
                }
            }.awaitAll()
        }

        val weeklyByWeek = linkedMapOf<Int, List<Course>>()
        val failedWeeks = linkedSetOf<Int>()
        for ((weekNum, result) in weeklyResults) {
            result.onSuccess { list ->
                weeklyByWeek[weekNum] = list
            }.onFailure {
                failedWeeks.add(weekNum)
            }
        }

        val merged = mergeWeeklyAndSemesterCourses(semesterCourses, weeklyByWeek, failedWeeks)
        Log.d(
            TAG,
            "Loaded $actualTermName ($actualTermCode): semester=${semesterCourses.size}, " +
                "weeklyOk=${weeklyByWeek.size}/${sortedWeeks.size}, failedWeeks=$failedWeeks, merged=${merged.size}"
        )
        merged
    } else {
        Log.d(TAG, "Loaded ${semesterCourses.size} semester-only courses for $actualTermName ($actualTermCode)")
        semesterCourses
    }

    ScheduleData(termCode = actualTermCode, termName = actualTermName, courses = allCourses, termWeeks = termWeeks)
}

/** 获取一个校区的整学期安排；错误向上传递，防止用空课表覆盖缓存。 */
private suspend fun fetchTermCourses(login: BistuLogin, termCode: String, campusCode: String): List<Course> {
    val json = login.post(
        "https://jwxt.bistu.edu.cn/jwapp/sys/kbapp/api/wdkbcx/getMyScheduleDetail.do",
        mapOf("XNXQDM" to termCode, "XQDM" to campusCode)
    )
    val root = JSONObject(json)
    checkScheduleResponse(root)
    val detail = root.getJSONObject("datas").getJSONObject("getMyScheduleDetail")
    val arrangedList = detail.getJSONArray("arrangedList")
    return (0 until arrangedList.length()).map { index ->
        parseCourse(arrangedList.getJSONObject(index), overrideWeek = null)
    }
}

/** 获取一个校区指定教学周的安排；周次以请求参数 ZC 为权威值。 */
private suspend fun fetchWeekCourses(
    login: BistuLogin,
    termCode: String,
    campusCode: String,
    weekNumber: Int
): List<Course> {
    val json = login.post(
        "https://jwxt.bistu.edu.cn/jwapp/sys/kbapp/api/wdkbcx/getMyScheduleDetail.do",
        mapOf("XNXQDM" to termCode, "XQDM" to campusCode, "ZC" to weekNumber.toString())
    )
    val root = JSONObject(json)
    checkScheduleResponse(root)
    val arrangedList = root
        .optJSONObject("datas")
        ?.optJSONObject("getMyScheduleDetail")
        ?.optJSONArray("arrangedList")
        ?: return emptyList()
    return (0 until arrangedList.length()).map { index ->
        parseCourse(arrangedList.getJSONObject(index), overrideWeek = weekNumber.toString())
    }
}

private fun parseCourse(course: JSONObject, overrideWeek: String?): Course {
    val rawWeeksAndTeachers = course.optCleanString("weeksAndTeachers")
    val weekText = overrideWeek ?: scheduleWeekText(course.getString("week"))
    return Course(
        name = course.optCleanString("courseName"),
        code = course.optCleanString("courseCode"),
        credit = course.optCleanString("credit"),
        teacher = extractTeacherName(rawWeeksAndTeachers),
        classroom = course.optCleanString("placeName"),
        campus = course.optCleanString("campusName"),
        week = weekText,
        dayOfWeek = course.optInt("dayOfWeek", 0),
        beginSection = course.optInt("beginSection", 0),
        endSection = course.optInt("endSection", 0),
        beginTime = course.optCleanString("beginTime"),
        endTime = course.optCleanString("endTime")
    )
}

private fun JSONObject.optCleanString(key: String): String {
    if (isNull(key)) return ""
    val value = optString(key, "").trim()
    return if (value.equals("null", ignoreCase = true)) "" else value
}

private data class CourseSlotKey(
    val name: String,
    val code: String,
    val credit: String,
    val teacher: String,
    val classroom: String,
    val campus: String,
    val dayOfWeek: Int,
    val beginSection: Int,
    val endSection: Int,
    val beginTime: String,
    val endTime: String
)

private fun Course.slotKey(): CourseSlotKey = CourseSlotKey(
    name = name,
    code = code,
    credit = credit,
    teacher = teacher,
    classroom = classroom,
    campus = campus,
    dayOfWeek = dayOfWeek,
    beginSection = beginSection,
    endSection = endSection,
    beginTime = beginTime,
    endTime = endTime
)

/**
 * 合并学期课表与逐周课表：
 * - 若 [weeklyByWeek] 为空，直接返回 [semesterCourses]
 * - 逐周课表覆盖对应周次的安排（以周课表为权威，修正调课/停课/补课/分周换教室）
 * - 对拉取失败或未出现在 [weeklyByWeek] 中的学期周次，用 [semesterCourses] 兜底
 * - 同一时段/教室/教师的课程按周次合并压缩为紧凑文本，并按固定顺序排序
 */
internal fun mergeWeeklyAndSemesterCourses(
    semesterCourses: List<Course>,
    weeklyByWeek: Map<Int, List<Course>>,
    failedWeeks: Set<Int> = emptySet()
): List<Course> {
    if (weeklyByWeek.isEmpty()) return semesterCourses

    val metadataByCode = mutableMapOf<String, Course>()
    val metadataByName = mutableMapOf<String, Course>()
    for (c in semesterCourses) {
        if (c.code.isNotBlank() && c.code !in metadataByCode) metadataByCode[c.code] = c
        if (c.name.isNotBlank() && c.name !in metadataByName) metadataByName[c.name] = c
    }

    val weeksBySlot = linkedMapOf<CourseSlotKey, MutableSet<Int>>()

    fun addEntry(weekNum: Int, course: Course) {
        if (weekNum <= 0) return
        val key = course.slotKey()
        weeksBySlot.getOrPut(key) { linkedSetOf() }.add(weekNum)
    }

    for ((weekNum, courses) in weeklyByWeek) {
        val seenInWeek = mutableSetOf<CourseSlotKey>()
        for (course in courses) {
            val meta = metadataByCode[course.code] ?: metadataByName[course.name]
            val enriched = if (meta != null && (course.code.isBlank() || course.credit.isBlank())) {
                course.copy(
                    code = course.code.ifBlank { meta.code },
                    credit = course.credit.ifBlank { meta.credit }
                )
            } else {
                course
            }
            val key = enriched.slotKey()
            if (seenInWeek.add(key)) {
                addEntry(weekNum, enriched)
            }
        }
    }

    val semesterWeeks = semesterCourses.flatMapTo(linkedSetOf()) { ScheduleUtils.getCourseWeeks(it.week) }
    val fallbackWeeks = (failedWeeks + semesterWeeks) - weeklyByWeek.keys
    for (weekNum in fallbackWeeks) {
        val seenInWeek = mutableSetOf<CourseSlotKey>()
        for (course in semesterCourses) {
            if (weekNum in ScheduleUtils.getCourseWeeks(course.week)) {
                val key = course.slotKey()
                if (seenInWeek.add(key)) {
                    addEntry(weekNum, course)
                }
            }
        }
    }

    return weeksBySlot.map { (key, weeks) ->
        Course(
            name = key.name,
            code = key.code,
            credit = key.credit,
            teacher = key.teacher,
            classroom = key.classroom,
            campus = key.campus,
            week = formatWeekNumbers(weeks),
            dayOfWeek = key.dayOfWeek,
            beginSection = key.beginSection,
            endSection = key.endSection,
            beginTime = key.beginTime,
            endTime = key.endTime
        )
    }.sortedWith(
        compareBy<Course>({ it.dayOfWeek }, { it.beginSection }, { it.endSection }, { it.name }, { it.week })
    )
}

/** 将正整数周次集合排序去重并压缩连续区间，例如 `[1,2,3,5,8,9]` → `"1-3,5,8-9"`。 */
internal fun formatWeekNumbers(weeks: Collection<Int>): String {
    val sorted = weeks.filter { it > 0 }.distinct().sorted()
    if (sorted.isEmpty()) return ""
    val ranges = mutableListOf<String>()
    var start = sorted.first()
    var prev = start
    for (i in 1 until sorted.size) {
        val current = sorted[i]
        if (current == prev + 1) {
            prev = current
        } else {
            ranges.add(if (start == prev) "$start" else "$start-$prev")
            start = current
            prev = current
        }
    }
    ranges.add(if (start == prev) "$start" else "$start-$prev")
    return ranges.joinToString(",")
}

private fun checkScheduleResponse(root: JSONObject) {
    check(root.getString("code") == "0") {
        "课表接口请求失败：${root.optString("msg", "未知错误")}"
    }
}

/** 从教务系统获取所有可选的学期列表。 */
suspend fun fetchTermList(login: BistuLogin): List<TermOption> = withContext(Dispatchers.IO) {
    val json = login.get(
        "https://jwxt.bistu.edu.cn/jwapp/sys/homeapp/api/home/kb/xnxq.do"
    )
    val arr = JSONObject(json).getJSONArray("datas")
    buildList {
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            add(
                TermOption(
                    termCode = item.getString("itemCode"),
                    termName = item.getString("itemName")
                )
            )
        }
    }
}

/** 在学期列表中查找指定 termCode 的名称。 */
private fun findTermName(termList: JSONArray, targetCode: String): String? {
    for (i in 0 until termList.length()) {
        val item = termList.getJSONObject(i)
        if (item.getString("itemCode") == targetCode) {
            return item.getString("itemName")
        }
    }
    return null
}

/**
 * 从 weeksAndTeachers 字段提取纯教师名。
 * 真实格式示例：
 * - "1周[实验]/张翠平[主讲]" → "张翠平"
 * - "1-16周/张三[主讲]" → "张三"
 * - "1-16周 张三" → "张三"
 * - "1周[实验]/张翠平[主讲]/李四[助教]" → "张翠平, 李四"
 */
internal fun extractTeacherName(raw: String): String {
    if (raw.isBlank()) return ""

    // 先按分号（中英文）拆分，避免 "1周[理论]/史丽茹[主讲]; 2周[理论]/史丽茹[主讲]" 串在一起
    val semiParts = raw.split(Regex("[;；]"))
    val slashParts = semiParts.flatMap { it.split("/") }

    val allSegments = slashParts.flatMap { slashPart ->
        val trimmed = slashPart.trim()
        // 找到 "周" 后面的内容（可能是教师名）
        val weekIdx = trimmed.lastIndexOf('周')
        if (weekIdx >= 0 && weekIdx < trimmed.lastIndex) {
            val afterWeek = trimmed.substring(weekIdx + 1).trim()
            // 只当后续内容看起来像教师名时才分割（排除括号、标点等）
            if (afterWeek.isNotBlank()
                && !afterWeek.startsWith("[")
                && !afterWeek.startsWith("]")
                && !afterWeek.startsWith(")")
                && afterWeek.any { it.isLetter() || it in '\u4e00'..'\u9fff' }
            ) {
                // "1-16周 张三" → ["1-16周", "张三"]
                listOf(trimmed.substring(0, weekIdx + 1), afterWeek)
            } else {
                listOf(trimmed)
            }
        } else {
            listOf(trimmed)
        }
    }

    val teacherNames = allSegments.mapNotNull { seg ->
        val name = seg.trim()
            .replace(Regex("""\[[^]]*]"""), "")   // 去除 [xxx]
            .replace(Regex("""[（(]\s*(单周?|双周?)\s*[）)]"""), "")  // 去除 (单)/(双)
            .trim()
        // 过滤纯周次段
        if (name.isNotBlank() && !name.matches(Regex("""^\d+.*周?$"""))) {
            name
        } else null
    }.distinct()

    return teacherNames.joinToString(", ")
}
