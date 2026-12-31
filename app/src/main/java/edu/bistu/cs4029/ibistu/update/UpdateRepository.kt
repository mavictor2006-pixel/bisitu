package edu.bistu.cs4029.ibistu.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val versionCode: Long = 0L,
    val versionName: String,
    val apkUrl: String,
    val changelog: String = "",
    val publishedAt: String = "",
    val fileSizeBytes: Long = 0L,
    val sha256: String = "",
    val htmlUrl: String = ""
)

object UpdateRepository {
    private const val GITHUB_MIRROR_PREFIX = "https://ghfast.top/"
    private const val UA = "BiSiTu-Updater/1.0 (Android)"

    private val apiHttp: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val downloadHttp: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * 规范化用户输入的更新源：
     * - 支持 GitHub 仓库页：https://github.com/owner/repo -> https://api.github.com/repos/owner/repo/releases/latest
     * - 支持 GitHub Releases 页面或 API 地址
     * - 支持任意自定义 latest.json 地址
     */
    internal fun normalizeFeedUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        val githubRepo = Regex(
            """^https?://github\.com/([^/\s]+)/([^/\s#?]+?)(?:\.git)?(?:/releases(?:/latest)?)?$""",
            RegexOption.IGNORE_CASE
        ).find(trimmed)
        if (githubRepo != null) {
            val owner = githubRepo.groupValues[1]
            val repo = githubRepo.groupValues[2]
            return "https://api.github.com/repos/$owner/$repo/releases/latest"
        }
        return trimmed
    }

    /** 仅对 github.com / objects.githubusercontent.com 链接按需添加国内加速前缀。 */
    internal fun wrapMirrorUrl(url: String, useMirror: Boolean): String {
        if (!useMirror) return url
        val lower = url.lowercase(Locale.ROOT)
        if (lower.startsWith(GITHUB_MIRROR_PREFIX)) return url
        val isGithub = lower.startsWith("https://github.com/") ||
            lower.startsWith("https://objects.githubusercontent.com/")
        return if (isGithub) "$GITHUB_MIRROR_PREFIX$url" else url
    }

    private fun extractVersionName(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    private fun extractVersionCodeFromBody(body: String): Long {
        val m = Regex("""versionCode\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE).find(body)
        return m?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    }

    /**
     * 自动识别并解析：
     * 1. GitHub Releases API JSON（含 tag_name + assets[].browser_download_url）
     * 2. 自定义 latest.json（含 versionCode / versionName / apkUrl / changelog / sha256）
     */
    internal fun parseReleaseJson(jsonText: String): AppReleaseInfo? {
        val obj = runCatching { JSONObject(jsonText.trim()) }.getOrNull() ?: return null

        // Case 1: GitHub Releases API
        if (obj.has("tag_name") && obj.has("assets")) {
            val tag = obj.optString("tag_name", "").trim()
            val versionName = extractVersionName(tag.ifBlank { obj.optString("name", "") })
            val assets = obj.optJSONArray("assets")
            var apkUrl = ""
            var fileSize = 0L
            if (assets != null) {
                var fallbackUrl = ""
                var fallbackSize = 0L
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        val url = asset.optString("browser_download_url", "").trim()
                        val size = asset.optLong("size", 0L)
                        if (name.contains("android", ignoreCase = true)) {
                            apkUrl = url
                            fileSize = size
                            break
                        } else if (fallbackUrl.isBlank()) {
                            fallbackUrl = url
                            fallbackSize = size
                        }
                    }
                }
                if (apkUrl.isBlank() && fallbackUrl.isNotBlank()) {
                    apkUrl = fallbackUrl
                    fileSize = fallbackSize
                }
            }
            if (apkUrl.isBlank()) return null
            val body = obj.optString("body", "").trim()
            val publishedAt = obj.optString("published_at", "").trim().take(10)
            val htmlUrl = obj.optString("html_url", "").trim()
            val versionCode = extractVersionCodeFromBody(body)
            val shaMatch = Regex("""sha256\s*[:=]\s*([0-9a-fA-F]{64})""", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.get(1).orEmpty()
            return AppReleaseInfo(
                versionCode = versionCode,
                versionName = versionName.ifBlank { "latest" },
                apkUrl = apkUrl,
                changelog = body,
                publishedAt = publishedAt,
                fileSizeBytes = fileSize,
                sha256 = shaMatch,
                htmlUrl = htmlUrl
            )
        }

        // Case 2: 自定义 latest.json
        val apkUrl = obj.optString("apkUrl", "").trim()
            .ifBlank { obj.optString("downloadUrl", "").trim() }
            .ifBlank { obj.optString("url", "").trim() }
        if (apkUrl.isBlank()) return null
        val versionName = extractVersionName(
            obj.optString("versionName", "").ifBlank { obj.optString("version", "") }
        )
        val versionCode = obj.optLong("versionCode", 0L)
        val changelog = obj.optString("changelog", "").trim()
            .ifBlank { obj.optString("releaseNotes", "").trim() }
            .ifBlank { obj.optString("notes", "").trim() }
        val publishedAt = obj.optString("publishedAt", "").trim()
            .ifBlank { obj.optString("date", "").trim() }
            .take(10)
        val fileSize = obj.optLong("fileSize", 0L).let {
            if (it > 0L) it else obj.optLong("size", 0L)
        }
        val sha256 = obj.optString("sha256", "").trim()
        val htmlUrl = obj.optString("htmlUrl", "").trim()
        return AppReleaseInfo(
            versionCode = versionCode,
            versionName = versionName.ifBlank { "latest" },
            apkUrl = apkUrl,
            changelog = changelog,
            publishedAt = publishedAt,
            fileSizeBytes = fileSize,
            sha256 = sha256,
            htmlUrl = htmlUrl
        )
    }

    /** 比较远端版本是否更新：若远端提供 versionCode > 0 优先按整数比较，否则按 SemVer 逐段比较。 */
    internal fun isNewerVersion(
        currentCode: Long,
        currentName: String,
        remote: AppReleaseInfo
    ): Boolean {
        if (remote.versionCode > 0L) {
            return remote.versionCode > currentCode
        }
        return compareSemVer(remote.versionName, currentName) > 0
    }

    /** 判断是否应当弹出更新提醒对话框（跳过当前已是最新或用户已忽略的版本，除非 force=true）。 */
    internal fun shouldPromptUpdate(
        currentCode: Long,
        currentName: String,
        remote: AppReleaseInfo,
        dismissedVersion: String,
        force: Boolean = false
    ): Boolean {
        if (!isNewerVersion(currentCode, currentName, remote)) return false
        if (force) return true
        val dismissed = extractVersionName(dismissedVersion)
        val remoteVer = extractVersionName(remote.versionName)
        return dismissed.isBlank() || !dismissed.equals(remoteVer, ignoreCase = true)
    }

    internal fun compareSemVer(a: String, b: String): Int {
        fun parts(v: String): List<Int> = extractVersionName(v)
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { it.trim().toIntOrNull() ?: 0 }
        val pa = parts(a)
        val pb = parts(b)
        val len = maxOf(pa.size, pb.size)
        for (i in 0 until len) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    suspend fun checkLatestRelease(rawFeedUrl: String): Result<AppReleaseInfo> =
        withContext(Dispatchers.IO) {
            try {
                val url = normalizeFeedUrl(rawFeedUrl)
                if (url.isBlank()) {
                    return@withContext Result.failure(
                        IllegalArgumentException("尚未配置更新源，请先点击右上角设置图标填写 GitHub 仓库或 latest.json 地址")
                    )
                }
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", UA)
                    .header("Accept", "application/vnd.github+json, application/json")
                    .get()
                    .build()
                val body = apiHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val hint = if (resp.code == 404) "（未找到 Release 或地址有误）" else ""
                        return@withContext Result.failure(
                            IllegalStateException("检查更新失败（HTTP ${resp.code}）$hint")
                        )
                    }
                    resp.body.string()
                }
                val info = parseReleaseJson(body)
                    ?: return@withContext Result.failure(
                        IllegalStateException("未在更新源中找到有效的 APK 安装包信息")
                    )
                Result.success(info)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        useMirror: Boolean,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val candidates = buildList {
            val mirrored = wrapMirrorUrl(release.apkUrl, useMirror)
            add(mirrored)
            if (mirrored != release.apkUrl) add(release.apkUrl)
        }
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = release.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val targetFile = File(updatesDir, "bisitu-$safeName.apk")
        var lastError: Exception? = null

        for (downloadUrl in candidates) {
            try {
                val req = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", UA)
                    .get()
                    .build()
                downloadHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("下载失败（HTTP ${resp.code}）")
                    }
                    val body = resp.body
                    val total = body.contentLength().let {
                        if (it > 0L) it else release.fileSizeBytes
                    }
                    val tempFile = File(updatesDir, "bisitu-$safeName.tmp")
                    val digest = if (release.sha256.isNotBlank()) {
                        MessageDigest.getInstance("SHA-256")
                    } else {
                        null
                    }
                    var downloaded = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                output.write(buf, 0, read)
                                digest?.update(buf, 0, read)
                                downloaded += read
                                onProgress(downloaded, total)
                            }
                            output.flush()
                        }
                    }
                    if (digest != null) {
                        val actualHex = digest.digest().joinToString("") { "%02x".format(it) }
                        if (!actualHex.equals(release.sha256.trim(), ignoreCase = true)) {
                            tempFile.delete()
                            throw IllegalStateException("安装包 SHA-256 校验失败，已取消安装")
                        }
                    }
                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }
                    return@withContext Result.success(targetFile)
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("下载安装包失败"))
    }

    fun installApk(context: Context, apkFile: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        }
    }
}
