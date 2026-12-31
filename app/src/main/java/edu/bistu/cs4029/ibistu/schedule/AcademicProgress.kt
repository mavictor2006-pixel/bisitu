package edu.bistu.cs4029.ibistu.schedule

import android.util.Log
import edu.bistu.cs4029.ibistu.login.BistuLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val TAG = "AcademicProgressRepo"

/**
 * 主修专业学业情况接口（CDP 实测确认）：
 *   GET/POST jwapp/sys/byshapp/api/grbg/queryXyzhbx.do
 * 返回学分要求树：fanbx(总) → children[](通识教育/专业教育/专业拓展) → children...
 */
private const val PROGRESS_API =
    "https://jwxt.bistu.edu.cn/jwapp/sys/byshapp/api/grbg/queryXyzhbx.do"

private val XHR_HEADERS = mapOf("X-Requested-With" to "XMLHttpRequest")

/** 学业进度节点（分类树）。 */
data class ProgressNode(
    val name: String,
    val requiredCredit: Double,
    val takenCredit: Double,
    val passed: Boolean,
    val children: List<ProgressNode> = emptyList()
)

/** 主修专业学业情况。 */
data class AcademicProgress(
    val passed: Boolean,
    val totalRequired: Double,
    val totalTaken: Double,
    val categories: List<ProgressNode>
)

/** 获取主修专业学业进度。 */
suspend fun fetchAcademicProgress(login: BistuLogin): AcademicProgress? = withContext(Dispatchers.IO) {
    try {
        val json = login.getWithHeaders(PROGRESS_API, XHR_HEADERS)
        Log.i(TAG, "RAW queryXyzhbx len=${json.length}")
        parseProgress(json)
    } catch (e: Exception) {
        Log.w(TAG, "fetchAcademicProgress failed: ${e.message}")
        null
    }
}

private fun parseProgress(jsonStr: String): AcademicProgress? {
    return try {
        val root = JSONObject(jsonStr)
        if (root.optString("code") != "0") {
            Log.w(TAG, "queryXyzhbx code=${root.optString("code")}")
            return null
        }
        val d = root.optJSONObject("datas")?.optJSONObject("queryXyzhbx") ?: return null
        val fanbx = d.optJSONObject("fanbx") ?: return null
        val children = fanbx.optJSONArray("children")
        val categories = mutableListOf<ProgressNode>()
        if (children != null) {
            for (i in 0 until children.length()) {
                categories.add(parseNode(children.getJSONObject(i)))
            }
        }
        AcademicProgress(
            passed = fanbx.optBoolean("passed", false),
            totalRequired = fanbx.optDouble("creditsRequired", 0.0),
            totalTaken = fanbx.optDouble("creditsTaken", 0.0),
            categories = categories
        )
    } catch (e: Exception) {
        Log.w(TAG, "parseProgress failed: ${e.message}")
        null
    }
}

private fun parseNode(o: JSONObject): ProgressNode {
    val childrenJson = o.optJSONArray("children")
    val sub = mutableListOf<ProgressNode>()
    if (childrenJson != null) {
        for (i in 0 until childrenJson.length()) {
            sub.add(parseNode(childrenJson.getJSONObject(i)))
        }
    }
    return ProgressNode(
        name = o.optString("courseCategoryName", "").ifBlank { o.optString("name", "") },
        requiredCredit = o.optDouble("creditsRequired", 0.0),
        takenCredit = o.optDouble("creditsTaken", 0.0),
        passed = o.optBoolean("passed", false),
        children = sub
    )
}
