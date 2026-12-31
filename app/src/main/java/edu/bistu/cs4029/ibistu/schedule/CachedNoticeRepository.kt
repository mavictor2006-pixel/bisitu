package edu.bistu.cs4029.ibistu.schedule

import android.util.Log
import edu.bistu.cs4029.ibistu.login.BistuLogin
import edu.bistu.cs4029.ibistu.schedule.model.NoticeCacheEntity
import edu.bistu.cs4029.ibistu.schedule.model.NoticeDao
import edu.bistu.cs4029.ibistu.schedule.model.XxHash32
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "CachedNoticeRepository"

/**
 * 缓存优先的教学通知仓储。
 *
 * 策略：使用 org.json 安全序列化通知列表；
 * 网络获取后比较 xxHash32，相同则跳过写盘；网络失败或为空时回退缓存。
 */
class CachedNoticeRepository(private val dao: NoticeDao) {

    /** 读取缓存的 JSON（无缓存返回 "[]"）。 */
    suspend fun loadCachedJson(): String = withContext(Dispatchers.IO) {
        dao.load()?.noticesJson ?: "[]"
    }

    /** 读取缓存的通知列表，无缓存或解析失败返回 null。 */
    suspend fun loadCached(): List<Notice>? = withContext(Dispatchers.IO) {
        val raw = dao.load()?.noticesJson ?: return@withContext null
        runCatching { deserializeNotices(raw) }
            .onFailure { Log.w(TAG, "loadCached deserialize failed: ${it.message}") }
            .getOrNull()
    }

    /** 从网络获取并缓存。hash 不变则跳过写盘。 */
    suspend fun fetchAndCache(login: BistuLogin): List<Notice> = withContext(Dispatchers.IO) {
        val list = fetchNotices(login)
        if (list.isEmpty()) {
            return@withContext loadCached().orEmpty()
        }
        val json = serializeNotices(list)
        val cachedHash = dao.load()?.jsonHash ?: ""
        val freshHash = XxHash32.hashStringHex(json)
        if (cachedHash != freshHash) {
            dao.insertOrReplace(
                NoticeCacheEntity(
                    id = 0,
                    jsonHash = freshHash,
                    noticesJson = json,
                    cachedAt = System.currentTimeMillis()
                )
            )
        }
        list
    }

    /** 清除通知缓存。 */
    suspend fun clearCache() = withContext(Dispatchers.IO) {
        dao.clear()
    }
}

private fun serializeNotices(list: List<Notice>): String {
    val arr = JSONArray()
    for (n in list) {
        arr.put(JSONObject().apply {
            put("id", n.id)
            put("title", n.title)
            put("content", n.content)
            put("publishDate", n.publishDate)
            put("noticeType", n.noticeType)
            put("url", n.url ?: "")
        })
    }
    return arr.toString()
}

private fun deserializeNotices(json: String): List<Notice>? {
    if (json.isBlank() || json == "[]") return emptyList()
    val arr = JSONArray(json)
    return buildList {
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val title = obj.optString("title", "")
            if (title.isBlank()) continue
            add(
                Notice(
                    id = obj.optString("id", title),
                    title = title,
                    content = obj.optString("content", ""),
                    publishDate = obj.optString("publishDate", ""),
                    noticeType = obj.optString("noticeType", "通知"),
                    url = obj.optString("url", "").takeIf { it.isNotBlank() }
                )
            )
        }
    }
}