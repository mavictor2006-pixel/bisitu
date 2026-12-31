package edu.bistu.cs4029.ibistu.schedule

import android.util.Log
import edu.bistu.cs4029.ibistu.login.BistuLogin
import edu.bistu.cs4029.ibistu.schedule.model.MajorPlanCacheEntity
import edu.bistu.cs4029.ibistu.schedule.model.MajorPlanDao
import edu.bistu.cs4029.ibistu.schedule.model.XxHash32
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "CachedMajorPlanRepository"

/** 缓存优先的培养方案仓储。 */
class CachedMajorPlanRepository(private val dao: MajorPlanDao) {

    /** 读取缓存的 JSON（无缓存返回 "{}"）。 */
    suspend fun loadCachedJson(): String = withContext(Dispatchers.IO) {
        dao.load()?.majorPlanJson ?: "{}"
    }

    /** 从 Room 反序列化完整培养方案，无缓存或解析失败返回 null。 */
    suspend fun loadCached(): MajorPlan? = withContext(Dispatchers.IO) {
        val raw = dao.load()?.majorPlanJson ?: return@withContext null
        runCatching { deserializeMajorPlan(raw) }
            .onFailure { Log.w(TAG, "loadCached deserialize failed: ${it.message}") }
            .getOrNull()
    }

    /** 从网络获取并缓存。hash 不变则跳过写盘。 */
    suspend fun fetchAndCache(login: BistuLogin): MajorPlan? = withContext(Dispatchers.IO) {
        val plan = fetchMajorPlan(login) ?: return@withContext null
        val json = serializeMajorPlan(plan)
        val cachedHash = dao.load()?.jsonHash ?: ""
        val freshHash = XxHash32.hashStringHex(json)
        if (cachedHash != freshHash) {
            dao.insertOrReplace(
                MajorPlanCacheEntity(
                    id = 0,
                    majorName = plan.planName,
                    jsonHash = freshHash,
                    majorPlanJson = json,
                    cachedAt = System.currentTimeMillis()
                )
            )
        }
        plan
    }

    /** 清除培养方案缓存。 */
    suspend fun clearCache() = withContext(Dispatchers.IO) {
        dao.clear()
    }
}

private fun serializeMajorPlan(plan: MajorPlan): String {
    val root = JSONObject()
    root.put("planId", plan.planId)
    root.put("planName", plan.planName)
    root.put("totalCredit", plan.totalCredit)
    root.put("alreadyGainCredit", plan.alreadyGainCredit)
    root.put("academicRate", plan.academicRate)
    root.put("graduate", plan.graduate)
    root.put("flunkCount", plan.flunkCount)
    root.put("wid", plan.wid)
    root.put("levelName", plan.levelName)
    root.put("categoryName", plan.categoryName)
    root.put("department", plan.department)
    root.put("majorName", plan.majorName)

    val groupsArr = JSONArray()
    for (g in plan.groups) {
        groupsArr.put(JSONObject().apply {
            put("groupId", g.groupId)
            put("groupName", g.groupName)
            put("requiredCredit", g.requiredCredit)
            put("courseCount", g.courseCount)
            put("groupLevel", g.groupLevel)
            put("category", g.category)
        })
    }
    root.put("groups", groupsArr)

    val arr = JSONArray()
    for (c in plan.courses) {
        arr.put(JSONObject().apply {
            put("courseId", c.courseId)
            put("courseName", c.courseName)
            put("nutrientIncrement", c.nutrientIncrement)
            put("nutrientSum", c.nutrientSum)
            put("courseType", c.courseType)
            put("termDisplay", c.termDisplay)
            put("groupName", c.groupName)
        })
    }
    root.put("courses", arr)
    return root.toString()
}

private fun deserializeMajorPlan(json: String): MajorPlan? {
    if (json.isBlank() || json == "{}") return null
    val root = JSONObject(json)
    val planId = root.optString("planId", "")
    val planName = root.optString("planName", "")
    if (planId.isBlank() && planName.isBlank()) return null

    val groupsArr = root.optJSONArray("groups") ?: JSONArray()
    val groups = buildList {
        for (i in 0 until groupsArr.length()) {
            val g = groupsArr.optJSONObject(i) ?: continue
            add(
                MajorPlanGroup(
                    groupId = g.optString("groupId", ""),
                    groupName = g.optString("groupName", ""),
                    requiredCredit = g.optDouble("requiredCredit", 0.0),
                    courseCount = g.optInt("courseCount", 0),
                    groupLevel = g.optString("groupLevel", ""),
                    category = g.optString("category", "")
                )
            )
        }
    }

    val coursesArr = root.optJSONArray("courses") ?: JSONArray()
    val courses = buildList {
        for (i in 0 until coursesArr.length()) {
            val c = coursesArr.optJSONObject(i) ?: continue
            add(
                MajorPlanCourse(
                    courseId = c.optString("courseId", ""),
                    courseName = c.optString("courseName", ""),
                    nutrientIncrement = c.optDouble("nutrientIncrement", 0.0),
                    nutrientSum = c.optDouble("nutrientSum", 0.0),
                    courseType = c.optString("courseType", ""),
                    termDisplay = c.optString("termDisplay", ""),
                    groupName = c.optString("groupName", "")
                )
            )
        }
    }

    return MajorPlan(
        planId = planId,
        planName = planName,
        totalCredit = root.optDouble("totalCredit", 0.0),
        alreadyGainCredit = root.optDouble("alreadyGainCredit", 0.0),
        academicRate = root.optDouble("academicRate", 0.0),
        courses = courses,
        graduate = root.optBoolean("graduate", false),
        flunkCount = root.optInt("flunkCount", 0),
        wid = root.optString("wid", ""),
        levelName = root.optString("levelName", ""),
        categoryName = root.optString("categoryName", ""),
        department = root.optString("department", ""),
        majorName = root.optString("majorName", ""),
        groups = groups
    )
}
