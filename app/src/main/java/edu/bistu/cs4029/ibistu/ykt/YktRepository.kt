package edu.bistu.cs4029.ibistu.ykt

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class YktPaymentState(
    val code: String,
    val barcode: String = "",
    val qrcode: String = "",
    val balance: String = "",
    val realName: String = "",
    val idSerial: String = "",
    val department: String = "",
    val accountStatus: String = "",
    val payType: String = "1",
    val updatedAtMillis: Long = System.currentTimeMillis()
)

object YktClient {
    private const val BASE = "https://yktapp.bistu.edu.cn"
    private const val ORG_ID = "2"
    private const val WECHAT_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/126.0.6478.188 " +
            "Mobile Safari/537.36 MicroMessenger/8.0.50.2701 NetType/WIFI Language/zh_CN"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val cookieStore = mutableListOf<Cookie>()
    private val cookieJar = object : CookieJar {
        override fun loadForRequest(url: HttpUrl): List<Cookie> =
            synchronized(cookieStore) { cookieStore.filter { it.matches(url) } }

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(cookieStore) {
                cookies.forEach { cookie ->
                    cookieStore.removeAll { it.name == cookie.name && it.domain == cookie.domain }
                    cookieStore.add(cookie)
                }
            }
        }
    }

    private val http: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectionSpecs(listOf(ConnectionSpec.COMPATIBLE_TLS, ConnectionSpec.MODERN_TLS))
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun webViewUrl(rawOpenIdOrUrl: String): String {
        val openId = YktCrypto.extractOpenId(rawOpenIdOrUrl)
        return "$BASE/?isError=ERROR#/pages/homepage/index/index?openid=$openId&usertype=1"
    }

    fun billWebViewUrl(rawOpenIdOrUrl: String): String {
        val openId = YktCrypto.extractOpenId(rawOpenIdOrUrl)
        return "$BASE/#/pages_other/selftrade/querytrace/querytrace?openid=$openId&displayflag=1&id=202211251014"
    }

    fun wechatEntryUrl(rawOpenIdOrUrl: String): String {
        val openId = YktCrypto.extractOpenId(rawOpenIdOrUrl)
        return "$BASE/#/pages/homepage/index/index?openid=$openId&usertype=1"
    }

    private fun Request.Builder.applyYktHeaders(): Request.Builder = this
        .header("User-Agent", WECHAT_UA)
        .header("x-requested-with", "XMLHttpRequest")
        .header("content-type", "application/json")
        .header("session-type", "uniapp")
        .header("isWechatApp", "true")
        .header("orgid", ORG_ID)
        .header("Referer", "$BASE/")

    private fun unwrapResponseJson(body: String): JSONObject {
        val trimmed = body.trim()
        if (trimmed.isBlank()) throw IllegalStateException("一卡通接口返回为空")
        val parsed = runCatching { JSONObject(trimmed) }.getOrElse {
            throw IllegalStateException("一卡通接口返回非 JSON：${trimmed.take(120)}")
        }
        val wrapped = parsed.optString("datajson", "")
        if (wrapped.length > 16) {
            return runCatching { JSONObject(YktCrypto.unwrapDataJson(wrapped)) }.getOrDefault(parsed)
        }
        return parsed
    }

    suspend fun fetchPaymentCode(
        rawOpenIdOrUrl: String,
        payType: String = "1"
    ): Result<YktPaymentState> = withContext(Dispatchers.IO) {
        try {
            val openId = YktCrypto.extractOpenId(rawOpenIdOrUrl)
            if (openId.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("未识别到有效的 openid，请填写完整链接或 openid"))
            }

            // Step 1: openHomePageApp 初始化 JSESSIONID 并拉取账户信息
            val homePlain = JSONObject()
                .put("openid", openId)
                .put("usertype", "1")
                .put("orgid", ORG_ID)
                .toString()
            val homeWrapped = URLEncoder.encode(YktCrypto.wrapDataJson(homePlain), "UTF-8")
            val homeReq = Request.Builder()
                .url("$BASE/home/openHomePageApp?datajson=$homeWrapped")
                .applyYktHeaders()
                .get()
                .build()

            var balance = ""
            var realName = ""
            var idSerial = ""
            var department = ""
            var accountStatus = ""

            http.newCall(homeReq).execute().use { resp ->
                val body = resp.body.string()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("一卡通首页请求失败 (HTTP ${resp.code})"))
                }
                val json = unwrapResponseJson(body)
                val data = json.optJSONObject("data") ?: json
                val cardInfo = data.optJSONObject("cardinfo")
                if (cardInfo != null) {
                    realName = cardInfo.optString("username", "")
                    idSerial = cardInfo.optString("idserial", "")
                    department = cardInfo.optString("departname", "")
                    balance = cardInfo.optString("cardbal", "")
                    accountStatus = cardInfo.optString("accstatusStr", "")
                }
            }

            // Step 2: openVirtualcard 拉取实时离线付款码
            val codePlain = JSONObject()
                .put("openid", openId)
                .put("paytype", payType)
                .put("orgid", ORG_ID)
                .toString()
            val codeBody = JSONObject()
                .put("datajson", YktCrypto.wrapDataJson(codePlain))
                .toString()
                .toRequestBody(JSON_MEDIA)
            val codeReq = Request.Builder()
                .url("$BASE/offlineCode/openVirtualcard?openid=$openId")
                .applyYktHeaders()
                .post(codeBody)
                .build()

            http.newCall(codeReq).execute().use { resp ->
                val body = resp.body.string()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("付款码接口失败 (HTTP ${resp.code})"))
                }
                val json = unwrapResponseJson(body)
                val data = json.optJSONObject("data") ?: json
                val code = data.optString("code", "").ifBlank { data.optString("qrcode", "") }
                if (code.isBlank()) {
                    val msg = json.optString("msg", "").ifBlank {
                        json.optString("message", "").ifBlank { "未获取到付款码，请检查 openid 是否有效" }
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }
                val barcode = data.optString("barcode", "")
                val qrcode = data.optString("qrcode", "")
                val finalBal = data.optString("cardbal", "").ifBlank { balance }
                val finalName = data.optString("realname", "").ifBlank { realName }
                val finalSerial = data.optString("idserial", "").ifBlank { idSerial }
                Result.success(
                    YktPaymentState(
                        code = code,
                        barcode = barcode,
                        qrcode = qrcode,
                        balance = finalBal,
                        realName = finalName,
                        idSerial = finalSerial,
                        department = department,
                        accountStatus = accountStatus,
                        payType = payType
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
