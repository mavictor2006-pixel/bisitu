package edu.bistu.cs4029.ibistu.chaoxing

import android.content.Context
import android.util.Base64
import android.util.Log
import edu.bistu.cs4029.ibistu.common.preferences.AppPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val TAG = "ChaoxingRepository"

private const val AES_KEY = "u2oh6Vu^HWe4_AES"
private const val LOGIN_URL = "https://passport2.chaoxing.com/fanyalogin"
private const val MOOC = "https://mooc1.chaoxing.com"
private const val MOOC_API = "https://mooc1-api.chaoxing.com"
private const val MOOC_FALLBACK = "https://mooc1-2.chaoxing.com"
private const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
private const val MOBILE_UA = "Dalvik/2.1.0 (Linux; U; Android 14; Mobile) com.chaoxing.mobile/ChaoXingStudy_3_6.5.1_android_phone_10837_265"

/** 学习通（超星）登录与作业抓取客户端。 */
object ChaoxingClient {
    private val cookieStore = mutableListOf<Cookie>()

    private val cookieJar = object : CookieJar {
        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            synchronized(cookieStore) { cookieStore.filter { it.matches(url) } }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(cookieStore) {
                cookies.forEach { newCookie ->
                    // 保留服务器返回的原始域（不覆盖），确保子域匹配
                    cookieStore.removeAll { it.name == newCookie.name && it.domain == newCookie.domain }
                    cookieStore.add(newCookie)
                }
            }
        }
    }

    private val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    var isLoggedIn: Boolean = false
        private set

    /** 最近一次调试信息，供 UI 展示和复制。 */
    var debugInfo: String = ""
        private set

    /** 本次抓取是否被学习通风控（9010 验证码）拦截。 */
    var verifyBlocked: Boolean = false
        private set

    /** 上次成功抓取的作业（本地缓存，风控时可继续显示）。 */
    var lastHomework: List<ChaoxingHomework> = emptyList()
        private set

    fun saveHomeworkCache(context: Context, list: List<ChaoxingHomework>) {
        lastHomework = list
        val arr = org.json.JSONArray()
        list.forEach { hw ->
            arr.put(
                org.json.JSONObject()
                    .put("id", hw.id)
                    .put("courseName", hw.courseName)
                    .put("title", hw.title)
                    .put("deadline", hw.deadline)
                    .put("status", hw.status)
                    .put("detailUrl", hw.detailUrl)
            )
        }
        AppPreferences(context).homeworkSnapshot = arr.toString()
    }

    fun loadHomeworkCache(context: Context): List<ChaoxingHomework> {
        val raw = AppPreferences(context).homeworkSnapshot ?: return emptyList()
        val trimmed = raw.trim()
        val list = if (trimmed.startsWith("[")) {
            runCatching {
                val arr = org.json.JSONArray(trimmed)
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    ChaoxingHomework(
                        id = o.optString("id"),
                        courseName = o.optString("courseName"),
                        title = o.optString("title"),
                        deadline = o.optString("deadline"),
                        status = o.optString("status"),
                        detailUrl = o.optString("detailUrl")
                    )
                }
            }.getOrDefault(emptyList())
        } else {
            // 向后兼容旧版 \u0001 分隔格式
            raw.split("\n").filter { it.isNotBlank() }.mapNotNull { line ->
                val p = line.split("\u0001")
                if (p.size < 5) return@mapNotNull null
                ChaoxingHomework(
                    id = p[0],
                    courseName = p[1],
                    title = p[2],
                    deadline = p[3],
                    status = p[4],
                    detailUrl = p.getOrElse(5) { "" }
                )
            }
        }
        lastHomework = list
        return list
    }

    fun logout(context: Context? = null) {
        synchronized(cookieStore) { cookieStore.clear() }
        isLoggedIn = false
        lastHomework = emptyList()
        debugInfo = ""
        verifyBlocked = false
        if (context != null) {
            AppPreferences(context).chaoxingCookies = null
            AppPreferences(context).homeworkSnapshot = null
        }
    }

    /** 恢复上次登录的 Cookie（带原始 domain，避免 host-only 导致子域不匹配）。 */
    fun restoreCookies(context: Context) {
        val raw = AppPreferences(context).chaoxingCookies ?: return
        val cookies = raw.split("\n").mapNotNull { line ->
            val parts = line.split("\t")
            if (parts.size < 3) return@mapNotNull null
            val domain = parts[0]
            val name = parts[1]
            val value = parts[2]
            if (name.isBlank()) return@mapNotNull null
            runCatching {
                Cookie.Builder().name(name).value(value).domain(domain).path("/").build()
            }.getOrNull()
        }
        synchronized(cookieStore) {
            cookieStore.clear()
            cookieStore.addAll(cookies)
        }
        isLoggedIn = cookies.isNotEmpty()
    }

    /** 持久化当前 Cookie（保留 domain + name + value）。 */
    fun persistCookies(context: Context) {
        val raw = synchronized(cookieStore) {
            cookieStore.joinToString("\n") { it.domain + "\t" + it.name + "\t" + it.value }
        }
        AppPreferences(context).chaoxingCookies = raw
    }

    private fun encrypt(text: String): String {
        val keyBytes = AES_KEY.toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            IvParameterSpec(keyBytes, 0, 16)
        )
        return Base64.encodeToString(cipher.doFinal(text.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    /** 账号密码登录学习通，成功后持久化 Cookie。 */
    suspend fun login(context: Context, uname: String, password: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("fid", "-1")
                .addFormDataPart("uname", encrypt(uname))
                .addFormDataPart("password", encrypt(password))
                .addFormDataPart("refer", "https://i.chaoxing.com")
                .addFormDataPart("t", "true")
                .addFormDataPart("forbidotherlogin", "0")
                .build()
            val req = Request.Builder()
                .url(LOGIN_URL)
                .header("User-Agent", UA)
                .post(body)
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body.string()
                Log.i(TAG, "login response: " + text.take(500))
                val (hasCookie, cookieCount, cookieNames) = synchronized(cookieStore) {
                    val has = cookieStore.any {
                        it.name.contains("_uid", true) || it.name == "UID" || it.name == "sso"
                    }
                    Triple(has, cookieStore.size, cookieStore.joinToString(",") { it.name })
                }
                if (hasCookie || (resp.code == 200 && cookieCount > 0)) {
                    isLoggedIn = true
                    persistCookies(context)
                    debugInfo = "登录成功 cookies=$cookieNames"
                    Log.i(TAG, "login ok, cookies=$cookieCount")
                    Result.success(Unit)
                } else {
                    val json = runCatching { org.json.JSONObject(text) }.getOrNull()
                    val msg = json?.optString("msg", "")?.ifBlank { null }
                        ?: "登录失败（账号密码错误或需要验证码）"
                    debugInfo = "登录失败 resp=" + text.take(300)
                    Result.failure(IllegalStateException(msg))
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "login failed: " + e.message)
            debugInfo = "登录异常 " + e.message
            Result.failure(e)
        }
    }

    data class CourseRef(val courseId: String, val clazzId: String, val cpi: String, val title: String)

    private fun clean(s: String): String =
        s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&quot;", "\"")
            .replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")
            .replace(Regex("<[^>]+>"), "")
            .replace(Regex("\\s+"), " ").trim()

    /** 解析移动端课程接口 backclazzdata JSON，返回 courseId -> 课程名 映射。 */
    internal fun parseCourseNameMap(jsonText: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        val root = runCatching { org.json.JSONObject(jsonText) }.getOrNull() ?: return map
        val channels = root.optJSONArray("channelList") ?: return map
        for (i in 0 until channels.length()) {
            val content = channels.optJSONObject(i)?.optJSONObject("content") ?: continue
            val courseObj = content.optJSONObject("course") ?: continue
            val dataArr = courseObj.optJSONArray("data") ?: continue
            val first = dataArr.optJSONObject(0) ?: continue
            val id = first.optString("id", "").trim()
            val name = clean(first.optString("name", ""))
            if (id.isNotBlank() && name.isNotBlank()) {
                map[id] = name
            }
        }
        return map
    }

    /** 解析移动端 /work/stu-work HTML，提取全部课程的作业（含未提交、已过期、待批阅、已完成）。 */
    internal fun parseStuWorkHtml(html: String, courseMap: Map<String, String>): List<ChaoxingHomework> {
        val list = mutableListOf<ChaoxingHomework>()
        val liRe = Regex(
            "<li\\b([^>]*)>(.*?)</li>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val dataAttrRe = Regex("data\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE)
        val pRe = Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val spanRe = Regex("<span[^>]*>(.*?)</span>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        val courseIdRe = Regex("course(?:Id|id)=(\\d+)")
        val taskIdRe = Regex("(?:taskrefId|workRelationId|workId)=(\\d+)")
        val bookRe = Regex("《([^》]+)》")

        for (m in liRe.findAll(html)) {
            val attrs = m.groupValues[1]
            if (!attrs.contains("goTask(", ignoreCase = true)) continue
            val rawData = dataAttrRe.find(attrs)?.groupValues?.get(1)?.let(::clean).orEmpty()
            val body = m.groupValues[2]
            val title = pRe.find(body)?.groupValues?.get(1)?.let(::clean).orEmpty()
            if (title.isBlank()) continue

            val spans = spanRe.findAll(body).map { clean(it.groupValues[1]) }.filter { it.isNotBlank() }.toList()
            val rawStatus = spans.firstOrNull { s ->
                s.contains("未提交") || s.contains("未交") || s.contains("待做") ||
                    s.contains("待批阅") || s.contains("已完成") || s.contains("已批阅") ||
                    s.contains("已互评") || s.contains("待重做") || s.contains("已过期") ||
                    s.contains("未完成") || s.contains("已提交")
            }.orEmpty()

            val remaining = spans.firstOrNull { it.contains("剩余") }.orEmpty()
            val bookCourse = spans.firstNotNullOfOrNull { s ->
                bookRe.find(s)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
            }.orEmpty()

            val courseId = courseIdRe.find(rawData)?.groupValues?.get(1)
            val resolvedCourse = when {
                courseId != null && courseMap.containsKey(courseId) -> courseMap.getValue(courseId)
                bookCourse.isNotBlank() -> {
                    val cleanPrefix = bookCourse.removeSuffix("...").removeSuffix("…").trim()
                    courseMap.values.firstOrNull { it == bookCourse }
                        ?: courseMap.values.firstOrNull { cleanPrefix.isNotBlank() && it.startsWith(cleanPrefix) }
                        ?: bookCourse
                }
                else -> "未知课程"
            }

            val isPendingStatus = rawStatus.contains("未提交") || rawStatus.contains("未交") ||
                rawStatus.contains("待做") || rawStatus.contains("待重做") ||
                rawStatus.contains("未完成") || rawStatus.isBlank()
            val finalStatus = when {
                isPendingStatus && remaining.isBlank() -> if (rawStatus.isNotBlank()) "${rawStatus}·已过期" else "已过期"
                rawStatus.isNotBlank() -> rawStatus
                else -> "未交"
            }
            val deadlineText = when {
                remaining.isNotBlank() -> remaining
                finalStatus.contains("已过期") -> "已过期"
                else -> "—"
            }
            val detailUrl = when {
                rawData.startsWith("http://") || rawData.startsWith("https://") -> rawData
                rawData.startsWith("/") -> "$MOOC_API$rawData"
                else -> ""
            }
            val idPrefix = if (isPendingStatus) "todo" else "done"
            val taskId = taskIdRe.find(rawData)?.groupValues?.get(1)
            val hwId = if (taskId != null) {
                "$idPrefix-$resolvedCourse-$title-$taskId-$finalStatus"
            } else {
                "$idPrefix-$resolvedCourse-$title-$finalStatus"
            }
            list.add(
                ChaoxingHomework(
                    id = hwId,
                    courseName = resolvedCourse,
                    title = title,
                    deadline = deadlineText,
                    status = finalStatus,
                    detailUrl = detailUrl
                )
            )
        }
        return list.distinctBy { it.id }
    }

    /** 解析课程列表：<a class="courseName" href='...?courseid=&clazzid=&cpi=' title="课程名">。 */
    private fun parseCourses(html: String): List<CourseRef> {
        val result = linkedMapOf<String, CourseRef>()
        val linkRe = Regex("<a[^>]*class=\"courseName\"[^>]*href=['\"]([^'\"]+)['\"][^>]*title=\"([^\"]*)", RegexOption.IGNORE_CASE)
        for (m in linkRe.findAll(html)) {
            val link = m.groupValues[1]
            val title = clean(m.groupValues[2])
            val courseId = Regex("courseid=(\\d+)").find(link)?.groupValues?.get(1) ?: continue
            val clazzId = Regex("clazzid=(\\d+)").find(link)?.groupValues?.get(1) ?: ""
            val cpi = Regex("cpi=(\\d+)").find(link)?.groupValues?.get(1) ?: "0"
            result[courseId] = CourseRef(courseId, clazzId, cpi, title.ifBlank { "课程$courseId" })
        }
        return result.values.toList()
    }

    /** 从课程中间页 HTML 提取带 enc 签名的作业列表链接。 */
    private fun extractWorkLink(html: String): String? {
        val m = Regex("(/work/getAllWork\\?[^'\"\\s]+)").find(html) ?: return null
        return clean(m.groupValues[1].replace("&amp;", "&"))
    }

    /** 解析作业列表 HTML：inspectTask（待做/已过期）/ selectWorkQuestionYiPiYue（已批阅）。 */
    private fun parseHomework(html: String, courseName: String): List<ChaoxingHomework> {
        val list = mutableListOf<ChaoxingHomework>()
        val inspectRe = Regex("class=\"inspectTask\"[^>]*?title=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        for (m in inspectRe.findAll(html)) {
            val title = clean(m.groupValues[1])
            if (title.isBlank()) continue
            val block = html.substring(maxOf(0, m.range.first - 800), minOf(html.length, m.range.last + 800))
            val deadline = Regex("截止时间：</span>([^<]+)").find(block)?.groupValues?.get(1)?.trim() ?: ""
            val strongStatus = Regex("<strong>([^<]+)</strong>", RegexOption.IGNORE_CASE)
                .find(block)?.groupValues?.get(1)?.let(::clean).orEmpty()
            val status = when {
                strongStatus.contains("过期") -> "未提交·已过期"
                strongStatus.contains("未交") || strongStatus.contains("待做") || strongStatus.contains("未提交") -> strongStatus
                else -> "待做"
            }
            list.add(
                ChaoxingHomework(
                    id = "todo-" + courseName + "-" + title,
                    courseName = courseName,
                    title = title,
                    deadline = deadline.ifBlank { if (status.contains("过期")) "已过期" else "—" },
                    status = status,
                    detailUrl = ""
                )
            )
        }
        val yipyueRe = Regex("selectWorkQuestionYiPiYue\\?[^'\"]*workId=(\\d+)&workAnswerId=(\\d+)[^'\"]*\"[^>]*title=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        for (m in yipyueRe.findAll(html)) {
            val title = clean(m.groupValues[3])
            if (title.isBlank()) continue
            val block = html.substring(maxOf(0, m.range.first - 800), minOf(html.length, m.range.last + 800))
            val deadline = Regex("截止时间：</span>([^<]+)").find(block)?.groupValues?.get(1)?.trim() ?: ""
            list.add(
                ChaoxingHomework(
                    id = "done-" + courseName + "-" + title,
                    courseName = courseName,
                    title = title,
                    deadline = deadline.ifBlank { "—" },
                    status = "已批阅",
                    detailUrl = ""
                )
            )
        }
        return list
    }

    /** 把全部 Cookie 拼成请求头（跨子域显式携带）。 */
    private fun httpGet(url: String, referer: String): String? = try {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Referer", referer)
            .header("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .build()
        http.newCall(req).execute().use { resp ->
            Log.i(TAG, "httpGet " + url + " code=" + resp.code)
            val body = resp.body.string()
            Log.i(TAG, "httpGet body len=" + body.length + " head=" + body.take(120))
            // HTTP 202 = 学习通风控验证页（【9010】操作异常），视为失败但给出明确原因
            if (resp.code == 202 && (body.contains("9010") || body.contains("验证码") || body.contains("验证"))) {
                verifyBlocked = true
                return null
            }
            if (resp.code != 200 && resp.code != 202) return null
            if (body.contains("请重新登录")) return null else body
        }
    } catch (e: Exception) {
        Log.w(TAG, "httpGet failed " + url + ": " + e.message)
        null
    }

    private fun httpGetMobile(url: String): String? = try {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", MOBILE_UA)
            .header("Accept", "text/html,application/json,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .build()
        http.newCall(req).execute().use { resp ->
            Log.i(TAG, "httpGetMobile $url code=${resp.code}")
            val body = resp.body.string()
            if (resp.code == 202 && (body.contains("9010") || body.contains("验证码") || body.contains("验证"))) {
                verifyBlocked = true
                return null
            }
            if (resp.code != 200) return null
            if (body.contains("请重新登录") && !body.contains("goTask(")) null else body
        }
    } catch (e: Exception) {
        Log.w(TAG, "httpGetMobile failed $url: ${e.message}")
        null
    }

    /** 拉取全部课程 + 作业列表（优先移动端 2 次请求聚合接口，失败再回退网页镜像）。 */
    suspend fun fetchAllHomework(): ChaoxingResult = withContext(Dispatchers.IO) {
        verifyBlocked = false
        val cookieSnapshotNames = synchronized(cookieStore) { cookieStore.joinToString(",") { it.name } }
        val cookieCount = synchronized(cookieStore) { cookieStore.size }
        Log.i(TAG, "fetchAllHomework start, loggedIn=$isLoggedIn cookies=$cookieCount")
        try {
            if (!isLoggedIn) {
                debugInfo = "未登录"
                return@withContext ChaoxingResult(ChaoxingLoadStatus.ERROR, error = "请先登录学习通")
            }

            // 路径一：移动端聚合接口（仅 2 次请求，绕过逐课程抓取触发的 9010 风控）
            val courseMapJson = httpGetMobile("$MOOC_API/mycourse/backclazzdata?view=json&rss=1")
            val courseMap = if (!courseMapJson.isNullOrBlank()) parseCourseNameMap(courseMapJson) else emptyMap()
            val stuWorkHtml = httpGetMobile("$MOOC_API/work/stu-work")
            if (!stuWorkHtml.isNullOrBlank() && stuWorkHtml.contains("goTask(")) {
                val parsed = parseStuWorkHtml(stuWorkHtml, courseMap)
                if (parsed.isNotEmpty()) {
                    debugInfo = "聚合抓取成功 课程=${courseMap.size} 作业=${parsed.size} cookies=$cookieSnapshotNames"
                    Log.i(TAG, "mobile stu-work ok: courses=${courseMap.size} homework=${parsed.size}")
                    return@withContext ChaoxingResult(ChaoxingLoadStatus.SUCCESS, parsed)
                }
            }
            if (verifyBlocked) {
                debugInfo = "聚合接口触发验证（9010），尝试镜像回退..."
                verifyBlocked = false
            }

            // 路径二：回退 mooc1-2 镜像逐课程抓取
            val baseMooc = MOOC_FALLBACK
            val coursesHtml = httpGet("$baseMooc/visit/courses", "$baseMooc/")
            if (verifyBlocked) {
                debugInfo = "被学习通风控拦截（9010 验证码），请到学习通 App 手动通过验证后再试"
                return@withContext ChaoxingResult(ChaoxingLoadStatus.ERROR, error = "学习通需要验证（9010），请先在手机学习通中通过验证")
            }
            Log.i(TAG, "courses html len=" + (coursesHtml?.length ?: -1))
            if (coursesHtml.isNullOrEmpty()) {
                debugInfo = "课程列表请求失败 cookies=$cookieSnapshotNames"
                return@withContext ChaoxingResult(ChaoxingLoadStatus.ERROR, error = "课程列表请求失败（登录可能已失效）")
            }
            val courses = parseCourses(coursesHtml)
            Log.i(TAG, "courses=" + courses.size)
            debugInfo = "镜像课程数=${courses.size} cookies=$cookieSnapshotNames"

            val all = mutableListOf<ChaoxingHomework>()
            for ((index, c) in courses.withIndex()) {
                try {
                    if (index > 0) delay(300)
                    val midUrl = "$baseMooc/visit/stucoursemiddle?courseid=" + c.courseId + "&clazzid=" + c.clazzId + "&vc=1&cpi=" + c.cpi
                    val midHtml = httpGet(midUrl, "$baseMooc/mycourse/")
                    if (verifyBlocked) {
                        debugInfo = "抓取第 ${index + 1}/${courses.size} 门课时触发风控（9010）"
                        return@withContext ChaoxingResult(ChaoxingLoadStatus.ERROR, error = "学习通触发验证（9010），未返回不完整数据")
                    }
                    if (midHtml == null) continue
                    val workPath = extractWorkLink(midHtml) ?: continue
                    val sep = if (workPath.contains("?")) "&" else "?"
                    val workUrl = "$baseMooc/mooc-ans" + workPath + sep + "start=0&size=50"
                    val workHtml = httpGet(workUrl, "$baseMooc/mycourse/")
                    if (verifyBlocked) {
                        debugInfo = "抓取作业列表(${c.title})时触发风控（9010）"
                        return@withContext ChaoxingResult(ChaoxingLoadStatus.ERROR, error = "学习通触发验证（9010），未返回不完整数据")
                    }
                    if (workHtml == null) continue
                    val items = parseHomework(workHtml, c.title)
                    if (items.isNotEmpty()) {
                        Log.i(TAG, "course " + (index + 1) + "/" + courses.size + " " + c.title + ": " + items.size + " items")
                        all.addAll(items)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "course " + c.courseId + " failed: " + e.message)
                }
            }
            val deduped = all.distinctBy { it.id }
            Log.i(TAG, "total homework=${deduped.size}")
            ChaoxingResult(ChaoxingLoadStatus.SUCCESS, deduped)
        } catch (e: Exception) {
            Log.w(TAG, "fetchAllHomework failed: " + e.message)
            debugInfo = "抓取异常 " + (e.message ?: "")
            ChaoxingResult(ChaoxingLoadStatus.ERROR, error = e.message ?: "获取学习通作业失败")
        }
    }
}
