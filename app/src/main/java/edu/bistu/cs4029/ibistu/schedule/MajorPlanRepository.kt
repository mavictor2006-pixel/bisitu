package edu.bistu.cs4029.ibistu.schedule

import android.util.Log
import edu.bistu.cs4029.ibistu.login.BistuLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val TAG = "MajorPlanRepository"

/**
 * 培养方案接口（CDP 实测确认的真实接口）。
 *
 * 1. pyfagl/modules/wdpyfa/wdpyfaxxcx.do      我的培养方案（方案名/编号/层次/类别）
 * 2. pyfagl/modules/pyfaglepg/pyfakzcx.do      课程组分类树（通识教育 70 学分 等 40 组）
 * 3. pyfagl/modules/pyfaglepg/pyfakzkccx.do    课程清单（219 门）
 * 4. pyfagl/modules/pyfaglepg/cxpyfa.do        方案详情（院系/学制）
 */
private const val WDPYFA_API =
    "https://jwxt.bistu.edu.cn/jwapp/sys/pyfagl/modules/wdpyfa/wdpyfaxxcx.do"
private const val PLAN_GROUP_API =
    "https://jwxt.bistu.edu.cn/jwapp/sys/pyfagl/modules/pyfaglepg/pyfakzcx.do"
private const val PLAN_COURSE_API =
    "https://jwxt.bistu.edu.cn/jwapp/sys/pyfagl/modules/pyfaglepg/pyfakzkccx.do"
private const val PLAN_DETAIL_API =
    "https://jwxt.bistu.edu.cn/jwapp/sys/pyfagl/modules/pyfaglepg/cxpyfa.do"

private val XHR_HEADERS = mapOf("X-Requested-With" to "XMLHttpRequest")

/**
 * 从教务系统获取培养方案（方案信息 + 分类树 + 课程清单）。
 */
suspend fun fetchMajorPlan(login: BistuLogin): MajorPlan? = withContext(Dispatchers.IO) {
    try {
        val headJson = login.getWithHeaders(WDPYFA_API, XHR_HEADERS)
        Log.i(TAG, "RAW wdpyfaxxcx: ${headJson.take(400)}")
        val head = parseWDPYFA(headJson) ?: return@withContext null

        // 并行获取方案详情、课程组分类树、课程清单
        coroutineScope {
            val detailDeferred = async {
                runCatching {
                    val detail = login.post(PLAN_DETAIL_API, mapOf("PYFADM" to head.planId))
                    val d = JSONObject(detail).optJSONObject("datas")
                        ?.optJSONObject("cxpyfa")?.optJSONArray("rows")?.optJSONObject(0)
                    d?.optString("DWDM_DISPLAY", "") ?: ""
                }.getOrDefault("")
            }
            val groupsDeferred = async {
                runCatching {
                    val g = login.post(PLAN_GROUP_API, mapOf("PYFADM" to head.planId))
                    Log.i(TAG, "RAW pyfakzcx len=${g.length}")
                    parsePlanGroups(g)
                }.getOrDefault(emptyList())
            }
            val coursesDeferred = async {
                runCatching {
                    val c = login.post(PLAN_COURSE_API, mapOf("PYFADM" to head.planId))
                    Log.i(TAG, "RAW pyfakzkccx len=${c.length}")
                    parsePlanCourses(c)
                }.getOrDefault(emptyList())
            }

            head.copy(
                department = detailDeferred.await(),
                groups = groupsDeferred.await(),
                courses = coursesDeferred.await()
            )
        }
    } catch (e: Exception) {
        Log.w(TAG, "fetchMajorPlan failed: ${e.message}")
        null
    }
}

private fun parseWDPYFA(jsonStr: String): MajorPlan? {
    return try {
        val root = JSONObject(jsonStr)
        if (root.optString("code") != "0") {
            Log.w(TAG, "wdpyfa code=${root.optString("code")}")
            return null
        }
        val datas = root.optJSONObject("datas") ?: return null
        val wdpyfa = datas.optJSONObject("wdpyfaxxcx") ?: return null
        val rows = wdpyfa.optJSONArray("rows") ?: return null
        if (rows.length() == 0) return null
        val row = rows.getJSONObject(0)
        MajorPlan(
            planId = row.optString("PYFADM", ""),
            planName = row.optString("PYFAMC", ""),
            totalCredit = 0.0,
            alreadyGainCredit = 0.0,
            academicRate = 0.0,
            courses = emptyList(),
            graduate = false,
            flunkCount = 0,
            wid = row.optString("WID", ""),
            levelName = row.optString("PYCCDM_DISPLAY", ""),
            categoryName = row.optString("XDLXDM_DISPLAY", "")
        )
    } catch (e: Exception) {
        Log.w(TAG, "parseWDPYFA failed: ${e.message}")
        null
    }
}

private fun parsePlanGroups(jsonStr: String): List<MajorPlanGroup> {
    val list = mutableListOf<MajorPlanGroup>()
    try {
        val root = JSONObject(jsonStr)
        if (root.optString("code") != "0") return list
        val rows = root.optJSONObject("datas")
            ?.optJSONObject("pyfakzcx")
            ?.optJSONArray("rows") ?: return list
        for (i in 0 until rows.length()) {
            val r = rows.optJSONObject(i) ?: continue
            val name = r.optString("KZM", "").ifBlank { r.optString("KCLBDM_DISPLAY", "") }
            if (name.isBlank()) continue
            list.add(
                MajorPlanGroup(
                    groupId = r.optString("KZH", ""),
                    groupName = name,
                    requiredCredit = r.optDouble("ZSXDXF", 0.0),
                    courseCount = r.optInt("KCZMS", 0),
                    groupLevel = r.optString("KZLXDM_DISPLAY", ""),
                    category = r.optString("KCLBDM_DISPLAY", "")
                )
            )
        }
    } catch (e: Exception) {
        Log.w(TAG, "parsePlanGroups failed: ${e.message}")
    }
    return list
}

private fun parsePlanCourses(jsonStr: String): List<MajorPlanCourse> {
    val list = mutableListOf<MajorPlanCourse>()
    try {
        val root = JSONObject(jsonStr)
        if (root.optString("code") != "0") return list
        val rows = root.optJSONObject("datas")
            ?.optJSONObject("pyfakzkccx")
            ?.optJSONArray("rows") ?: return list
        for (i in 0 until rows.length()) {
            val r = rows.optJSONObject(i) ?: continue
            val name = r.optString("KCM", "")
            if (name.isBlank()) continue
            list.add(
                MajorPlanCourse(
                    courseId = r.optString("KCH", ""),
                    courseName = name,
                    nutrientIncrement = r.optDouble("XF", 0.0),
                    nutrientSum = r.optDouble("XS", 0.0),
                    courseType = r.optString("KCXZDM_DISPLAY", ""),
                    termDisplay = r.optString("XNXQ_DISPLAY", ""),
                    groupName = r.optString("KCZMS_DISPLAY", r.optString("KZM", ""))
                )
            )
        }
    } catch (e: Exception) {
        Log.w(TAG, "parsePlanCourses failed: ${e.message}")
    }
    return list
}
