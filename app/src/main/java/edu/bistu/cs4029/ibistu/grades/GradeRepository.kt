package edu.bistu.cs4029.ibistu.grades

import android.util.Log
import edu.bistu.cs4029.ibistu.login.BistuLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val TAG = "GradeRepository"

private const val SCORES_API =
    "https://jwxt.bistu.edu.cn/jwapp/sys/homeapp/api/home/student/scores.do?termCode="
private const val CJCX_INDEX_URL =
    "https://jwxt.bistu.edu.cn/jwapp/sys/cjzhcxapp/*default/index.do"
private const val CJCX_QUERY_API =
    "https://jwxt.bistu.edu.cn/jwapp/sys/cjzhcxapp/modules/wdcj/cxwdcj.do"

private val XHR_HEADERS = mapOf("X-Requested-With" to "XMLHttpRequest")

/**
 * 从教务系统获取指定学期的成绩：
 * 优先请求官方「我的成绩」模块 (cjzhcxapp/modules/wdcj/cxwdcj.do) 以获取真实单科绩点 JD，
 * 失败时自动回退至 homeapp/api/home/student/scores.do 并按北信科 5 分制计算。
 */
suspend fun fetchGrades(login: BistuLogin, termCode: String): GradesResult = withContext(Dispatchers.IO) {
    // 1. 优先官方「我的成绩」接口（含精确单科 JD）
    val officialResult = runCatching {
        runCatching { login.get(CJCX_INDEX_URL) }
        val json = login.post(
            CJCX_QUERY_API,
            mapOf("XNXQDM" to termCode, "pageSize" to "200", "pageNumber" to "1")
        )
        Log.i(TAG, "RAW cxwdcj[$termCode]: ${json.take(1200)}")
        parseOfficialGrades(json, termCode)
    }.onFailure {
        Log.w(TAG, "cxwdcj failed, fallback to scores.do: ${it.message}")
    }.getOrNull()
    if (officialResult != null && officialResult.status == GradeLoadStatus.SUCCESS && officialResult.items.isNotEmpty()) {
        return@withContext officialResult
    }

    // 2. 回退 homeapp 接口
    try {
        val json = login.getWithHeaders("$SCORES_API$termCode", XHR_HEADERS)
        Log.i(TAG, "RAW scores[$termCode]: ${json.take(1500)}")
        parseScores(json, termCode)
    } catch (e: Exception) {
        Log.w(TAG, "fetchGrades failed: ${e.message}")
        officialResult?.takeIf { it.status == GradeLoadStatus.SUCCESS }
            ?: GradesResult(GradeLoadStatus.ERROR, error = e.message ?: "获取成绩失败")
    }
}

/**
 * 解析成绩文本为数值分数。
 * - 数字成绩直接解析
 * - 五级制映射到常见区间中值（优=95, 良=85, 中=75, 及格=65, 不及格=0）
 * - 二级制“合格/通过/免修”返回 -1.0（标记为不计入均分/绩点计算，但可通过 isPassed 判定为通过）
 */
fun parseScoreValue(scoreText: String): Double {
    val trimmed = scoreText.trim()
    trimmed.toDoubleOrNull()?.let { return it }
    return when (trimmed) {
        "优秀", "优" -> 95.0
        "良好", "良" -> 85.0
        "中等", "中" -> 75.0
        "及格" -> 65.0
        "不及格", "不合格", "未通过", "缺考", "旷考", "作弊" -> 0.0
        "合格", "通过", "免修" -> -1.0
        else -> -1.0
    }
}

private val PASSED_GRADE_LABELS = setOf("合格", "通过", "免修", "优", "优秀", "良", "良好", "中", "中等", "及格")

/** 解析官方 cjzhcxapp/modules/wdcj/cxwdcj.do 响应（含精确单科 JD）。 */
internal fun parseOfficialGrades(jsonStr: String, termCode: String): GradesResult {
    return try {
        val root = JSONObject(jsonStr)
        if (root.optString("code") != "0") {
            return GradesResult(
                GradeLoadStatus.ERROR,
                error = root.optString("msg", "获取成绩失败(code=${root.optString("code")})")
            )
        }
        val rows = root.optJSONObject("datas")
            ?.optJSONObject("cxwdcj")
            ?.optJSONArray("rows")
            ?: return GradesResult(GradeLoadStatus.SUCCESS, emptyList())
        val items = (0 until rows.length()).mapNotNull { i ->
            val o = rows.optJSONObject(i) ?: return@mapNotNull null
            val scoreText = o.optString("XSZCJ", "").trim()
                .ifBlank { o.optString("ZCJ", "").trim() }
            val score = parseScoreValue(scoreText)
            val jdRaw = if (o.has("JD") && !o.isNull("JD")) o.optString("JD", "").trim() else ""
            val gradePoint = jdRaw.toDoubleOrNull()
            val sfjg = o.optString("SFJG", "").trim()
            val isPassed = when (sfjg) {
                "1" -> true
                "0" -> false
                else -> score >= 60.0 || scoreText in PASSED_GRADE_LABELS
            }
            val typeText = o.optString("KCLBDM_DISPLAY", "").trim()
                .ifBlank { o.optString("KCXZDM_DISPLAY", "").trim() }
            val credit = o.optDouble("XF", 0.0).let { if (it.isNaN()) 0.0 else it }
            GradeItem(
                courseName = o.optString("KCM", "").trim(),
                courseCode = o.optString("KCH", "").trim(),
                score = score,
                totalScore = 100.0,
                grade = scoreText,
                type = typeText,
                semester = o.optString("XNXQDM", termCode).ifBlank { termCode },
                semesterGrade = if (isPassed) "通过" else "未通过",
                credit = credit,
                isPassed = isPassed,
                gradePoint = gradePoint
            )
        }
        GradesResult(GradeLoadStatus.SUCCESS, items)
    } catch (e: Exception) {
        Log.w(TAG, "parseOfficialGrades failed: ${e.message}")
        GradesResult(GradeLoadStatus.ERROR, error = e.message ?: "解析官方成绩失败")
    }
}

internal fun parseScores(jsonStr: String, termCode: String): GradesResult {
    return try {
        val root = JSONObject(jsonStr)
        if (root.optString("code") != "0") {
            return GradesResult(
                GradeLoadStatus.ERROR,
                error = root.optString("msg", "获取成绩失败(code=${root.optString("code")})")
            )
        }
        val arr = root.optJSONArray("datas") ?: return GradesResult(GradeLoadStatus.SUCCESS, emptyList())
        val items = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val scoreText = o.optString("score", "").trim()
            val score = parseScoreValue(scoreText)
            val inferredPassed = score >= 60.0 || scoreText in PASSED_GRADE_LABELS
            val isPassed = if (o.has("passStatus") && !o.isNull("passStatus")) {
                o.optBoolean("passStatus", inferredPassed)
            } else {
                inferredPassed
            }
            val officialJd = if (o.has("gradePoint") && !o.isNull("gradePoint")) {
                o.optString("gradePoint", "").toDoubleOrNull()
            } else {
                null
            }
            GradeItem(
                courseName = o.optString("courseName", ""),
                courseCode = o.optString("courseNo", ""),
                score = score,
                totalScore = 100.0,
                grade = scoreText,
                type = o.optString("courseType", ""),
                semester = termCode,
                semesterGrade = if (isPassed) "通过" else "未通过",
                credit = o.optDouble("credit", 0.0),
                isPassed = isPassed,
                gradePoint = officialJd
            )
        }
        GradesResult(GradeLoadStatus.SUCCESS, items)
    } catch (e: Exception) {
        Log.w(TAG, "parseScores failed: ${e.message}")
        GradesResult(GradeLoadStatus.ERROR, error = e.message ?: "解析成绩失败")
    }
}

/**
 * 北京信息科技大学官方 5.0 线性绩点换算（经教务 cxwdcj.do 实测核对）：
 * - ≥60 分：JD = (score - 50) / 10（如 90→4.0, 95→4.5, 97→4.7, 100→5.0）
 * - <60 分：0.0
 */
fun scoreToGradePoint(score: Double): Double =
    if (score >= 60.0) ((score - 50.0) / 10.0).coerceIn(1.0, 5.0) else 0.0

/** 优先使用教务返回的官方单科 JD，否则按 5.0 线性公式换算。 */
fun effectiveGradePoint(item: GradeItem): Double? =
    item.gradePoint ?: if (item.score >= 0.0) scoreToGradePoint(item.score) else null

/** 计算加权平均绩点与加权平均分。 */
fun computeGpa(items: List<GradeItem>): Pair<Double, Double> {
    var gpSum = 0.0
    var gpCredit = 0.0
    var scoreSum = 0.0
    var scoreCredit = 0.0
    for (it in items) {
        if (it.credit <= 0.0) continue
        val gp = effectiveGradePoint(it)
        if (gp != null) {
            gpSum += gp * it.credit
            gpCredit += it.credit
        }
        if (it.score >= 0.0) {
            scoreSum += it.score * it.credit
            scoreCredit += it.credit
        }
    }
    val gpa = if (gpCredit > 0.0) gpSum / gpCredit else 0.0
    val avg = if (scoreCredit > 0.0) scoreSum / scoreCredit else 0.0
    return gpa to avg
}
