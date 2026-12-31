package edu.bistu.cs4029.ibistu.schedule

import android.util.Log
import edu.bistu.cs4029.ibistu.login.BistuLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "NoticeRepository"

private const val ANNOUNCEMENT_API =
    "https://jwxt.bistu.edu.cn/jwapp/sys/homeapp/api/home/announcement.do"

private val XHR_HEADERS = mapOf("X-Requested-With" to "XMLHttpRequest")

/**
 * 从教务系统获取近期通知（新版 homeapp announcement 接口）。
 *
 * @param login 已建立教务系统会话的登录客户端。
 * @return 通知列表；取不到时返回空列表。
 */
suspend fun fetchNotices(login: BistuLogin): List<Notice> = withContext(Dispatchers.IO) {
    try {
        val json = login.getWithHeaders(ANNOUNCEMENT_API, XHR_HEADERS)
        parseAnnouncementJson(json)
    } catch (e: Exception) {
        Log.w(TAG, "fetchNotices failed: ${e.message}")
        emptyList()
    }
}

/** 防御性解析：兼容 data.rows / data.list / datas / 顶层数组多种结构。 */
private fun parseAnnouncementJson(jsonStr: String): List<Notice> {
    val trimmed = jsonStr.trimStart()
    return try {
        if (trimmed.startsWith("[")) {
            parseNoticeArray(JSONArray(trimmed))
        } else {
            val root = JSONObject(trimmed)
            if (root.optString("code") != "0") {
                Log.w(TAG, "announcement code=${root.optString("code")}")
                return emptyList()
            }
            val data = root.optJSONObject("data")
                ?: root.optJSONObject("datas")
                ?: return emptyList()
            data.optJSONArray("rows")?.let { parseNoticeArray(it) }
                ?: data.optJSONArray("list")?.let { parseNoticeArray(it) }
                ?: data.optJSONArray("notices")?.let { parseNoticeArray(it) }
                ?: emptyList()
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parseNoticeArray(arr: JSONArray): List<Notice> {
    val list = mutableListOf<Notice>()
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val title = obj.optString("title", obj.optString("noticeTitle", ""))
        if (title.isBlank()) continue
        list.add(
            Notice(
                id = obj.optString("id", obj.optString("noticeId", title)),
                title = title,
                content = obj.optString("content", obj.optString("summary", "")),
                publishDate = obj.optString("publishDate", obj.optString("createTime", "")),
                noticeType = obj.optString("type", obj.optString("noticeType", "通知")),
                url = obj.optString("url", null).takeIf { it.isNotBlank() }
            )
        )
    }
    return list
}
