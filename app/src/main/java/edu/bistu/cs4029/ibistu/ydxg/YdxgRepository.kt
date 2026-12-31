package edu.bistu.cs4029.ibistu.ydxg

import android.content.Context
import android.webkit.CookieManager
import edu.bistu.cs4029.ibistu.common.preferences.AppPreferences
import edu.bistu.cs4029.ibistu.login.BistuLogin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

object YdxgClient {
    const val BASE_URL = "https://ydxg.bistu.edu.cn"
    const val SZXG_BASE_URL = "https://szxg.bistu.edu.cn"
    const val XUEGONG_HOME_TARGET = "/webApp/xuegong/index.html"
    const val MOBILE_PORTAL_URL = "$BASE_URL$XUEGONG_HOME_TARGET"
    const val ACTIVITY_PLAZA_TARGET = "/webApp/xuegong/index.html#/dmkj/baomingViews?type=hdbm"
    const val SCORE_STAT_TARGET = "/webApp/xuegong/index.html#/dmkj/hdtjlist"
    const val ACTIVITY_PLAZA_URL = "$BASE_URL$ACTIVITY_PLAZA_TARGET"
    const val SCORE_STAT_URL = "$BASE_URL$SCORE_STAT_TARGET"
    private const val SSO_SERVICE_URL =
        "https://sso.bistu.edu.cn/login?service=https%3A%2F%2Fszxg.bistu.edu.cn%2Foauth%2Fcallback"
    private const val WECHAT_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/126.0.6478.188 " +
            "Mobile Safari/537.36 MicroMessenger/8.0.50.2701 NetType/WIFI Language/zh_CN"

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectionSpecs(listOf(ConnectionSpec.COMPATIBLE_TLS, ConnectionSpec.MODERN_TLS))
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var currentCookie: String = ""

    @Volatile
    private var lastSzxgJwt: String = ""

    @Volatile
    private var currentStudentId: String = ""

    private class InMemorySsoCookieJar(initialCookies: List<Cookie>) : CookieJar {
        private val lock = Any()
        private val store = mutableListOf<Cookie>().apply { addAll(initialCookies) }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(lock) {
                for (incoming in cookies) {
                    store.removeAll {
                        it.name == incoming.name &&
                            it.domain.equals(incoming.domain, ignoreCase = true) &&
                            it.path == incoming.path
                    }
                    store.add(incoming)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            synchronized(lock) {
                return store.filter { c ->
                    c.expiresAt >= now && (
                        c.matches(url) ||
                            url.host.equals(c.domain.trimStart('.'), ignoreCase = true)
                        )
                }
            }
        }

        fun allCookies(): List<Cookie> = synchronized(lock) { store.toList() }
    }

    fun loadSavedCookie(context: Context): String {
        val saved = AppPreferences(context).ydxgCookie
        if (saved.isNotBlank()) currentCookie = saved
        return currentCookie
    }

    fun saveCookie(context: Context, rawInput: String): String {
        val parsed = parseCookieInput(rawInput)
        currentCookie = parsed
        AppPreferences(context).ydxgCookie = parsed
        if (parsed.isNotBlank()) {
            runCatching {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                parsed.split(";").map { it.trim() }.filter { it.contains("=") }.forEach { pair ->
                    cm.setCookie(BASE_URL, pair)
                }
                cm.flush()
            }
        }
        return parsed
    }

    fun injectBistuSsoCookiesToWebView(ssoCookies: List<Cookie>) {
        if (ssoCookies.isEmpty()) return
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            ssoCookies.forEach { c ->
                val host = c.domain.trimStart('.')
                if (host.isBlank()) return@forEach
                val attrs = buildString {
                    append(c.name).append("=").append(c.value)
                    append("; Domain=").append(c.domain)
                    append("; Path=").append(c.path.ifBlank { "/" })
                    if (c.secure) append("; Secure")
                }
                cm.setCookie("https://$host", attrs)
            }
            cm.flush()
        }
    }

    fun authenticatedWebUrl(targetOrUrl: String): String {
        val path = if (targetOrUrl.startsWith(BASE_URL)) {
            targetOrUrl.removePrefix(BASE_URL)
        } else {
            targetOrUrl
        }
        val jwt = lastSzxgJwt
        if (jwt.isNotBlank() && path.startsWith("/")) {
            return "$SZXG_BASE_URL/api/sso/jwt/redirect?access_token=" +
                URLEncoder.encode(jwt, "UTF-8") +
                "&target=" + URLEncoder.encode(path, "UTF-8")
        }
        return if (targetOrUrl.startsWith("http")) targetOrUrl else "$BASE_URL$path"
    }

    internal fun unescapeHexJsString(raw: String): String {
        return Regex("""\\x([0-9a-fA-F]{2})""").replace(raw) { match ->
            match.groupValues[1].toInt(16).toChar().toString()
        }
    }

    internal fun parseSecJsParams(js: String): Triple<String, String, String>? {
        fun extract(fnName: String): String {
            val m = Regex("""function\s+$fnName\s*\(\)\s*\{\s*return\s*["']([^"']+)["']""")
                .find(js) ?: return ""
            return unescapeHexJsString(m.groupValues[1]).trim()
        }
        val dk = extract("_DK")
        val modHex = extract("_M")
        val expHex = extract("_E")
        if (dk.isBlank() || modHex.isBlank() || expHex.isBlank()) return null
        return Triple(dk, modHex, expHex)
    }

    internal fun encryptSzxgTicket(
        dk: String,
        ticket: String,
        expHex: String,
        modHex: String
    ): String {
        val plain = URLEncoder.encode(dk + ticket, "UTF-8").replace("+", "%20")
        val n = BigInteger(modHex, 16)
        val e = BigInteger(expHex, 16)
        val chunkSize = ((n.bitLength() + 7) / 8) - 2
        require(chunkSize > 0) { "Invalid RSA modulus bitLength: ${n.bitLength()}" }
        val bytes = plain.toByteArray(Charsets.US_ASCII)
        val chunks = mutableListOf<String>()
        var offset = 0
        while (offset < bytes.size) {
            val end = minOf(offset + chunkSize, bytes.size)
            val slice = bytes.copyOfRange(offset, end)
            val m = BigInteger(1, slice.reversedArray())
            chunks.add(m.modPow(e, n).toString(16))
            offset += chunkSize
        }
        return chunks.joinToString(" ")
    }

    /**
     * 通过比斯兔已登录的 sso.bistu.edu.cn TGC 会话，自动完成：
     * szxg /api/sec_js -> CAS ticket -> RSAUtils /api/cas/callback (JWT) -> /api/sso/jwt/redirect -> ydxg JSESSIONID。
     * 全程无需打开微信/企业微信，也无需手动粘贴 Cookie。
     */
    suspend fun loginViaBistuSso(context: Context, login: BistuLogin): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val seedCookies = runCatching { login.getAllCookies() }.getOrDefault(emptyList())
                val cookieJar = InMemorySsoCookieJar(seedCookies)
                val ssoHttp = http.newBuilder().cookieJar(cookieJar).build()

                // Step A: 获取动态密钥前缀 _DK 与 RSA 公钥 (_M, _E)
                val secReq = Request.Builder()
                    .url("$SZXG_BASE_URL/api/sec_js")
                    .header("User-Agent", WECHAT_UA)
                    .get()
                    .build()
                val secJs = ssoHttp.newCall(secReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("获取数智学工安全参数失败（HTTP ${resp.code}）")
                        )
                    }
                    resp.body.string()
                }
                val (dk, modHex, expHex) = parseSecJsParams(secJs)
                    ?: return@withContext Result.failure(
                        IllegalStateException("解析数智学工安全参数失败")
                    )

                // Step B: 用统一身份认证 TGC 换取 szxg CAS ticket
                val casLoginReq = Request.Builder()
                    .url(SSO_SERVICE_URL)
                    .header("User-Agent", WECHAT_UA)
                    .get()
                    .build()
                val ticket = ssoHttp.newCall(casLoginReq).execute().use { resp ->
                    resp.request.url.queryParameter("ticket").orEmpty()
                }
                if (ticket.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("统一身份认证未登录或已过期，请先在设置中登录比斯兔账号")
                    )
                }

                // Step C: ohdave RSAUtils 加密 _DK()+ticket 换取 szxg JWT access_token
                val encryptedTicket = encryptSzxgTicket(dk, ticket, expHex, modHex)
                val casCallbackReq = Request.Builder()
                    .url("$SZXG_BASE_URL/api/cas/callback")
                    .header("User-Agent", WECHAT_UA)
                    .header("Referer", "$SZXG_BASE_URL/oauth/callback?ticket=$ticket")
                    .header("Accept", "application/json, text/plain, */*")
                    .post(FormBody.Builder().add("ticket", encryptedTicket).build())
                    .build()
                val casBody = ssoHttp.newCall(casCallbackReq).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("数智学工票据校验失败（HTTP ${resp.code}）")
                        )
                    }
                    resp.body.string()
                }
                val casJson = runCatching { JSONObject(casBody) }.getOrNull()
                val code = casJson?.optInt("code", -1) ?: -1
                val dataObj = casJson?.optJSONObject("data")
                val jwt = dataObj?.optCleanString("access_token").orEmpty()
                if (code != 0 || jwt.isBlank()) {
                    val msg = casJson?.optCleanString("msg").orEmpty().ifBlank { "CAS 换票未返回令牌" }
                    return@withContext Result.failure(IllegalStateException("数智学工认证失败：$msg"))
                }
                lastSzxgJwt = jwt
                dataObj?.optJSONObject("userInfo")?.let { info ->
                    val uid = info.optCleanString("userName").ifBlank { info.optCleanString("account") }
                    if (uid.isNotBlank()) currentStudentId = uid
                }

                // Step D: JWT 单点跳转至 ydxg.bistu.edu.cn 建立已认证 JSESSIONID
                val target = "/webApp/xuegong/index.html#/action/baomingViews/活动广场/hdbm"
                val redirectUrl = "$SZXG_BASE_URL/api/sso/jwt/redirect?access_token=" +
                    URLEncoder.encode(jwt, "UTF-8") +
                    "&target=" + URLEncoder.encode(target, "UTF-8")
                val redirectReq = Request.Builder()
                    .url(redirectUrl)
                    .header("User-Agent", WECHAT_UA)
                    .get()
                    .build()
                val finalRedirectUrl = ssoHttp.newCall(redirectReq).execute().use { resp ->
                    resp.request.url.toString()
                }

                val ydxgUrl = "$BASE_URL/webApp/xuegong/index.html".toHttpUrl()
                val jarCookiePairs = cookieJar.loadForRequest(ydxgUrl)
                    .map { "${it.name}=${it.value}" }
                    .distinct()
                val urlJsession = Regex(";jsessionid=([^#?;]+)", RegexOption.IGNORE_CASE)
                    .find(finalRedirectUrl)
                    ?.groupValues
                    ?.get(1)
                    .orEmpty()
                val ydxgCookie = when {
                    jarCookiePairs.isNotEmpty() -> jarCookiePairs.joinToString("; ")
                    urlJsession.isNotBlank() -> "JSESSIONID=$urlJsession"
                    else -> ""
                }

                injectBistuSsoCookiesToWebView(cookieJar.allCookies())

                if (ydxgCookie.isBlank() || !checkSession(ydxgCookie)) {
                    return@withContext Result.failure(
                        IllegalStateException("数智学工单点跳转完成但未获取到有效会话")
                    )
                }
                saveCookie(context, ydxgCookie)
                Result.success(currentCookie)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * 仅在 WebView 内的 Cookie 通过后端登录校验后才持久化，
     * 避免把未登录的匿名 JSESSIONID 写入 SharedPreferences。
     */
    suspend fun tryCaptureVerifiedWebViewSession(context: Context): Boolean {
        val cmCookie = runCatching { CookieManager.getInstance().getCookie(BASE_URL) }.getOrNull().orEmpty()
        val parsed = parseCookieInput(cmCookie)
        if (parsed.isBlank()) return false
        val ok = checkSession(parsed)
        if (ok) {
            currentCookie = parsed
            AppPreferences(context).ydxgCookie = parsed
        }
        return ok
    }

    fun clearInvalidSavedCookie(context: Context) {
        currentCookie = ""
        AppPreferences(context).ydxgCookie = ""
    }

    fun clearCookie(context: Context) {
        currentCookie = ""
        lastSzxgJwt = ""
        currentStudentId = ""
        AppPreferences(context).ydxgCookie = ""
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }

    fun applySavedCookiesToWebView(context: Context) {
        val cookie = loadSavedCookie(context)
        if (cookie.isBlank()) return
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cookie.split(";").map { it.trim() }.filter { it.contains("=") }.forEach { pair ->
                cm.setCookie(BASE_URL, pair)
            }
            cm.flush()
        }
    }

    fun hasCookie(): Boolean = currentCookie.isNotBlank()

    /**
     * 解析用户粘贴的 Cookie 字符串、请求头或完整 cURL 命令。
     */
    internal fun parseCookieInput(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""

        // 1. cURL 中 -H 'Cookie: ...' 或 -H "cookie: ..."
        val headerMatch = Regex(
            "-H\\s+['\"]?[Cc]ookie:\\s*([^'\"\\r\\n]+)['\"]?"
        ).find(trimmed)
        if (headerMatch != null) return headerMatch.groupValues[1].trim().trimEnd(';')

        // 2. cURL 中 -b '...' 或 --cookie '...'
        val bMatch = Regex(
            "(?:-b|--cookie)\\s+['\"]([^'\"]+)['\"]"
        ).find(trimmed)
        if (bMatch != null) return bMatch.groupValues[1].trim().trimEnd(';')

        // 3. 多行请求头里的 Cookie: ...
        val lineMatch = Regex("(?im)^\\s*cookie\\s*:\\s*(.+)$").find(trimmed)
        if (lineMatch != null) return lineMatch.groupValues[1].trim().trimEnd(';')

        // 4. 去掉开头 Cookie: 前缀
        val stripped = trimmed.replace(Regex("(?i)^cookie\\s*:\\s*"), "").trim().trimEnd(';')

        // 5. 若用户只粘贴了 JSESSIONID 值（不含 =），自动补齐键名
        return if (!stripped.contains("=") && stripped.length >= 8 && !stripped.contains(" ")) {
            "JSESSIONID=$stripped"
        } else {
            stripped
        }
    }

    private fun Request.Builder.applyYdxgHeaders(cookie: String): Request.Builder = this
        .header("User-Agent", WECHAT_UA)
        .header("Referer", "$BASE_URL/webApp/xuegong/index.html")
        .header("X-Requested-With", "XMLHttpRequest")
        .header("Accept", "application/json, text/plain, */*")
        .apply {
            if (cookie.isNotBlank()) header("Cookie", cookie)
        }

    private fun postForm(path: String, params: Map<String, String>, cookie: String): String? {
        val form = FormBody.Builder().apply {
            params.forEach { (k, v) -> add(k, v) }
        }.build()
        val req = Request.Builder()
            .url("$BASE_URL$path")
            .applyYdxgHeaders(cookie)
            .post(form)
            .build()
        return http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body.string()
        }
    }

    private fun getText(path: String, cookie: String): String? {
        val req = Request.Builder()
            .url("$BASE_URL$path")
            .applyYdxgHeaders(cookie)
            .get()
            .build()
        return http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body.string()
        }
    }

    suspend fun checkSession(cookie: String = currentCookie): Boolean = withContext(Dispatchers.IO) {
        if (cookie.isBlank()) return@withContext false
        val userResp = runCatching { getText("/yiban/api/getUserInfo.htm", cookie) }.getOrNull()
        if (!userResp.isNullOrBlank()) {
            val json = runCatching { JSONObject(userResp) }.getOrNull()
            val data = json?.optJSONObject("data")
            val uid = json?.optCleanString("userId").orEmpty()
                .ifBlank { json?.optCleanString("xh").orEmpty() }
                .ifBlank { data?.optCleanString("userId").orEmpty() }
                .ifBlank { data?.optCleanString("xh").orEmpty() }
            if (uid.isNotBlank()) {
                currentStudentId = uid
            }
            val hasIdentity = listOf("userId", "xh", "id", "xm").any { key ->
                json?.optCleanString(key)?.isNotBlank() == true ||
                    data?.optCleanString(key)?.isNotBlank() == true
            }
            if (hasIdentity) {
                runCatching { postForm("/syt/qywx/home/getRole.htm", emptyMap(), cookie) }
                return@withContext true
            }
        }
        val checkResp = runCatching { postForm("/nonlogin/yiban/checkLogin.htm", emptyMap(), cookie) }.getOrNull()
        if (checkResp != null && checkResp.trim().equals("true", ignoreCase = true)) {
            runCatching { postForm("/syt/qywx/home/getRole.htm", emptyMap(), cookie) }
            return@withContext true
        }
        false
    }

    suspend fun fetchSignableActivities(
        status: String = "",
        keyword: String = "",
        cookie: String = currentCookie
    ): Result<List<YdxgActivity>> = withContext(Dispatchers.IO) {
        try {
            if (cookie.isBlank()) {
                return@withContext Result.failure(IllegalStateException("尚未连接数智学工会话，请点击「一键重连」或导入 Cookie"))
            }
            val params = linkedMapOf(
                "pageIndex" to "0",
                "pageSize" to "40",
                "sfkbm" to "是",
                "approveStatus" to "通过"
            )
            if (status.isNotBlank()) params["status"] = status
            if (keyword.isNotBlank()) {
                params["name"] = keyword
                params["hdmc"] = keyword
            }
            val primary = postForm("/syt/stDmkjHdcylb/queryPage.htm", params, cookie)
            val parsedPrimary = primary?.let(::parseActivitiesJson).orEmpty()
            if (parsedPrimary.isNotEmpty() || isValidPageJson(primary)) {
                return@withContext Result.success(parsedPrimary)
            }
            val fallback = postForm("/syt/stDmkjHd/queryPage.htm", params, cookie)
            if (fallback.isNullOrBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("数智学工未登录或会话过期：请点击右上角刷新自动重连")
                )
            }
            if (looksLikeUnauthenticated(fallback)) {
                return@withContext Result.failure(IllegalStateException("数智学工会话已失效，请点击刷新重新连接"))
            }
            Result.success(parseActivitiesJson(fallback))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchSecondClassReport(
        cookie: String = currentCookie
    ): Result<SecondClassReport> = withContext(Dispatchers.IO) {
        try {
            if (cookie.isBlank()) {
                return@withContext Result.failure(IllegalStateException("尚未连接数智学工会话，请点击「一键重连」或导入 Cookie"))
            }
            // 1. #/dmkj/hdtjlist 分类学分统计接口
            val categoryRaw = postForm(
                "/syt/stDmkjHdHxfjl/queryXfSummaryByCategory.htm",
                emptyMap(),
                cookie
            )
            val categorySummaries = parseCategorySummariesJson(categoryRaw.orEmpty())

            // 2. 二课汇总分数：成绩管理认定汇总 + 学年学期/学制期汇总
            val groupRaw = postForm(
                "/syt/stDmkjXfrd/groupList.htm",
                mapOf("pageIndex" to "0", "pageSize" to "20"),
                cookie
            )
            val summaryXnxq = postForm(
                "/syt/zzTwhdDfhz/queryList.htm",
                mapOf("pageIndex" to "0", "pageSize" to "20", "type" to "xnxq"),
                cookie
            )
            val summaryXzq = postForm(
                "/syt/zzTwhdDfhz/queryList.htm",
                mapOf("pageIndex" to "0", "pageSize" to "20", "type" to "xzq"),
                cookie
            )
            val summaries = (
                parseCertifiedGroupSummaryJson(groupRaw.orEmpty()) +
                    parseTermSummariesJson(summaryXnxq.orEmpty(), "xnxq") +
                    parseTermSummariesJson(summaryXzq.orEmpty(), "xzq")
                ).distinctBy { "${it.type}-${it.period}-${it.score}" }

            // 3. 学分/参与明细：避免空数组短路，按优先级查找非空明细
            val xfrdParams = linkedMapOf("pageIndex" to "0", "pageSize" to "50").apply {
                if (currentStudentId.isNotBlank()) put("xh", currentStudentId)
            }
            val defaultPageParams = mapOf("pageIndex" to "0", "pageSize" to "50")
            val creditEndpoints = listOf(
                "/syt/stDmkjHdHxfjl/queryPage.htm" to defaultPageParams,
                "/syt/stDmkjXfrd/queryPage.htm" to xfrdParams,
                "/syt/stDmkjPxxfjl/queryPage.htm" to defaultPageParams,
                "/syt/stDmkjHdcylb/creditList.htm" to defaultPageParams,
                "/syt/stDmkjHdLscyxx/queryPage.htm" to defaultPageParams,
                "/syt/stDmkjHdcylb/signupList.htm" to defaultPageParams
            )
            var credits: List<SecondClassCreditItem> = emptyList()
            val creditResponses = mutableListOf<String?>()
            for ((endpoint, epParams) in creditEndpoints) {
                val raw = postForm(endpoint, epParams, cookie)
                creditResponses.add(raw)
                val parsed = parseCreditItemsJson(raw.orEmpty())
                if (parsed.isNotEmpty()) {
                    credits = parsed
                    break
                }
            }

            val allUnauth = looksLikeUnauthenticated(categoryRaw) &&
                looksLikeUnauthenticated(groupRaw) &&
                looksLikeUnauthenticated(summaryXnxq) &&
                looksLikeUnauthenticated(summaryXzq) &&
                creditResponses.all { looksLikeUnauthenticated(it) }
            if (allUnauth) {
                return@withContext Result.failure(IllegalStateException("数智学工会话已失效，请重新连接"))
            }

            Result.success(
                SecondClassReport(
                    categorySummaries = categorySummaries,
                    termSummaries = summaries,
                    creditItems = credits
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
        if (!has(key) || isNull(key)) return fallback
        val raw = opt(key)?.toString()?.trim().orEmpty()
        return if (raw.isEmpty() || raw.equals("null", ignoreCase = true)) fallback else raw
    }

    private fun isValidPageJson(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return false
        return obj.has("data") || obj.has("totalPage") || obj.has("total")
    }

    private fun looksLikeUnauthenticated(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return true
        val t = raw.trim()
        if (t.startsWith("<") || t.contains("未登录") || t.contains("请登录")) return true
        return false
    }

    private fun extractArray(jsonText: String): JSONArray? {
        val trimmed = jsonText.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("[")) return runCatching { JSONArray(trimmed) }.getOrNull()
        val obj = runCatching { JSONObject(trimmed) }.getOrNull() ?: return null
        return obj.optJSONArray("data")
            ?: obj.optJSONObject("data")?.optJSONArray("list")
            ?: obj.optJSONArray("rows")
            ?: obj.optJSONArray("list")
    }

    internal fun parseActivitiesJson(jsonText: String): List<YdxgActivity> {
        val arr = extractArray(jsonText) ?: return emptyList()
        val list = mutableListOf<YdxgActivity>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val primaryName = o.optCleanString("name")
            val hdmc = o.optCleanString("hdmc")
            val title = primaryName.ifBlank { hdmc }
            if (title.isBlank()) continue
            val subtitle = if (primaryName.isNotBlank() && hdmc.isNotBlank() && hdmc != primaryName) {
                hdmc
            } else {
                ""
            }
            val organizer = o.optCleanString("dwmc").ifBlank { o.optCleanString("fbrdw") }
            val credits = o.optCleanString("xfsl").ifBlank { o.optCleanString("xf") }
            list.add(
                YdxgActivity(
                    id = o.optCleanString("id", "act-$i"),
                    name = title,
                    type = o.optCleanString("hdlx"),
                    level = o.optCleanString("hdjb"),
                    category = o.optCleanString("hdfl"),
                    status = o.optCleanString("status"),
                    signupCount = o.optCleanString("signupNum"),
                    quota = o.optCleanString("lqrs"),
                    signupStart = o.optCleanString("bmkssj"),
                    signupEnd = o.optCleanString("bmjssj"),
                    activityStart = o.optCleanString("hdkssj"),
                    activityEnd = o.optCleanString("hdjssj"),
                    address = o.optCleanString("address"),
                    credits = credits,
                    admitMode = o.optCleanString("lqfs"),
                    subtitle = subtitle,
                    organizer = organizer
                )
            )
        }
        return list
    }

    /** 解析 /syt/stDmkjHdHxfjl/queryXfSummaryByCategory.htm 返回（支持顶层数组或 {data:[...]}）。 */
    internal fun parseCategorySummariesJson(jsonText: String): List<SecondClassCategorySummary> {
        val arr = extractArray(jsonText) ?: return emptyList()
        val list = mutableListOf<SecondClassCategorySummary>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val category = o.optCleanString("category").ifBlank { o.optCleanString("xmlb") }
            if (category.isBlank()) continue
            list.add(
                SecondClassCategorySummary(
                    id = o.optCleanString("id", "cat-$i"),
                    category = category,
                    earnedCredits = o.optCleanString("xfTotal", "0"),
                    targetCredits = o.optCleanString("fz", "0")
                )
            )
        }
        return list
    }

    /** 解析 /syt/stDmkjXfrd/groupList.htm 已认定总学分汇总。 */
    internal fun parseCertifiedGroupSummaryJson(jsonText: String): List<SecondClassTermSummary> {
        val arr = extractArray(jsonText) ?: return emptyList()
        val list = mutableListOf<SecondClassTermSummary>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val score = o.optCleanString("XFSL").ifBlank { o.optCleanString("xfsl") }
            if (score.isBlank()) continue
            val bjmc = o.optCleanString("BJMC").ifBlank { o.optCleanString("bjmc") }
            val period = listOf("已认定总学分", bjmc).filter { it.isNotBlank() }.joinToString(" · ")
            list.add(
                SecondClassTermSummary(
                    period = period,
                    score = score,
                    studentName = o.optCleanString("XM").ifBlank { o.optCleanString("xm") },
                    studentId = o.optCleanString("XH").ifBlank { o.optCleanString("xh") },
                    type = "xfrd"
                )
            )
        }
        return list
    }

    internal fun parseTermSummariesJson(jsonText: String, type: String = ""): List<SecondClassTermSummary> {
        val arr = extractArray(jsonText) ?: return emptyList()
        val list = mutableListOf<SecondClassTermSummary>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val period = o.optCleanString("PDNF").ifBlank { o.optCleanString("pdnf") }
            val score = o.optCleanString("DF").ifBlank { o.optCleanString("df") }
            if (period.isBlank() && score.isBlank()) continue
            list.add(
                SecondClassTermSummary(
                    period = period.ifBlank { "汇总" },
                    score = score.ifBlank { "0" },
                    studentName = o.optCleanString("XM").ifBlank { o.optCleanString("xm") },
                    studentId = o.optCleanString("XH").ifBlank { o.optCleanString("xh") },
                    type = type
                )
            )
        }
        return list
    }

    private val YDXG_TIME_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.of("Asia/Shanghai"))

    /** 将 13 位毫秒或 10 位秒时间戳格式化为 yyyy-MM-dd HH:mm，非时间戳原样返回。 */
    internal fun formatYdxgTime(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val num = trimmed.toLongOrNull() ?: return trimmed
        val epochMillis = when (trimmed.length) {
            13 -> num
            10 -> num * 1000L
            else -> return trimmed
        }
        return runCatching { YDXG_TIME_FORMATTER.format(Instant.ofEpochMilli(epochMillis)) }
            .getOrDefault(trimmed)
    }

    internal fun parseCreditItemsJson(jsonText: String): List<SecondClassCreditItem> {
        val arr = extractArray(jsonText) ?: return emptyList()
        val list = mutableListOf<SecondClassCreditItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val primaryName = o.optCleanString("name")
            val hdmc = o.optCleanString("hdmc")
            val xmmc = o.optCleanString("xmmc").ifBlank { o.optCleanString("rdxmmc") }
            val activityName = primaryName.ifBlank { hdmc.ifBlank { xmmc } }
            if (activityName.isBlank()) continue
            val award = o.optCleanString("hjqk").ifBlank {
                if (primaryName.isNotBlank() && hdmc.isNotBlank() && hdmc != primaryName) hdmc else ""
            }
            val rawTime = o.optCleanString("createTime")
                .ifBlank { o.optCleanString("hdsj") }
                .ifBlank { o.optCleanString("rdsj") }
                .ifBlank { o.optCleanString("hdkssj") }
            list.add(
                SecondClassCreditItem(
                    id = o.optCleanString("id", "credit-$i"),
                    activityName = activityName,
                    projectName = xmmc,
                    category = o.optCleanString("xmlb")
                        .ifBlank { o.optCleanString("hdlx") }
                        .ifBlank { o.optCleanString("rdlb") }
                        .ifBlank { o.optCleanString("hdfl") },
                    level = o.optCleanString("hdjb"),
                    credits = o.optCleanString("xfsl")
                        .ifBlank { o.optCleanString("xf") }
                        .ifBlank { o.optCleanString("rdxf") },
                    status = o.optCleanString("status")
                        .ifBlank { o.optCleanString("shzt") }
                        .ifBlank { o.optCleanString("approveStatus") },
                    award = award,
                    time = formatYdxgTime(rawTime)
                )
            )
        }
        return list
    }
}
