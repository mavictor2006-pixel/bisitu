package edu.bistu.cs4029.ibistu.update

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import edu.bistu.cs4029.ibistu.common.preferences.AppPreferences
import kotlinx.coroutines.launch
import java.io.File

/** 应用内检查更新 / 一键下载安装页面。 */
@Composable
fun UpdatePage(
    onBack: () -> Unit,
    initialRelease: AppReleaseInfo? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences(context) }
    val scope = rememberCoroutineScope()

    val currentInfo = remember(context) {
        runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            PackageInfoCompat.getLongVersionCode(info) to (info.versionName ?: "1.0.0")
        }.getOrDefault(1L to "1.0.0")
    }
    val currentCode = currentInfo.first
    val currentName = currentInfo.second

    var feedUrl by remember { mutableStateOf(prefs.updateFeedUrl) }
    var useMirror by remember { mutableStateOf(prefs.updateUseChinaMirror) }
    var checking by remember { mutableStateOf(false) }
    var hasChecked by remember(initialRelease) { mutableStateOf(initialRelease != null) }
    var releaseInfo by remember(initialRelease) { mutableStateOf(initialRelease) }
    var errorMsg by remember { mutableStateOf("") }
    var downloading by remember { mutableStateOf(false) }
    var downloadedBytes by remember { mutableLongStateOf(0L) }
    var totalBytes by remember { mutableLongStateOf(0L) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }
    var showConfigDialog by remember { mutableStateOf(false) }
    var showInstallPermDialog by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }

    val hasNewVersion = releaseInfo?.let {
        UpdateRepository.isNewerVersion(currentCode, currentName, it)
    } == true

    fun triggerInstall(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            showInstallPermDialog = true
            return
        }
        val installRes = UpdateRepository.installApk(context, apkFile)
        if (installRes.isFailure) {
            errorMsg = "调起系统安装器失败：${installRes.exceptionOrNull()?.message.orEmpty()}"
        }
    }

    suspend fun runCheck(targetUrl: String = feedUrl) {
        if (checking || downloading) return
        checking = true
        errorMsg = ""
        hasChecked = false
        val res = UpdateRepository.checkLatestRelease(targetUrl)
        checking = false
        hasChecked = true
        if (res.isSuccess) {
            releaseInfo = res.getOrNull()
        } else {
            releaseInfo = null
            errorMsg = res.exceptionOrNull()?.message ?: "检查更新失败"
        }
    }

    if (showConfigDialog) {
        var draft by remember(feedUrl) { mutableStateOf(feedUrl) }
        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            title = { Text("配置更新源地址") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "支持以下任一格式：\n" +
                            "1. GitHub 仓库：https://github.com/用户名/仓库名\n" +
                            "2. 自定义 JSON：https://你的域名/latest.json",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("更新源 URL") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val saved = draft.trim()
                    feedUrl = saved
                    prefs.updateFeedUrl = saved
                    showConfigDialog = false
                    if (saved.isNotBlank()) {
                        scope.launch { runCheck(saved) }
                    }
                }) { Text("保存并检查") }
            },
            dismissButton = {
                TextButton(onClick = { showConfigDialog = false }) { Text("取消") }
            }
        )
    }

    if (showInstallPermDialog) {
        AlertDialog(
            onDismissRequest = { showInstallPermDialog = false },
            title = { Text("需要安装未知应用权限") },
            text = {
                Text("安装包已下载完成。请先在系统设置中允许「比斯兔」安装应用，返回后再点击「安装已下载安装包」即可完成覆盖升级。")
            },
            confirmButton = {
                Button(onClick = {
                    showInstallPermDialog = false
                    runCatching {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                }) { Text("去授权") }
            },
            dismissButton = {
                TextButton(onClick = { showInstallPermDialog = false }) { Text("取消") }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                "检查更新",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showConfigDialog = true }) {
                Icon(Icons.Filled.Settings, contentDescription = "配置更新源")
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 当前版本卡片
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "比斯兔",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "当前版本：v$currentName ($currentCode)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (feedUrl.isBlank()) "更新源：尚未配置（点击下方或右上角配置）"
                        else "更新源：${UpdateRepository.normalizeFeedUrl(feedUrl)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !checking && !downloading,
                            onClick = {
                                if (feedUrl.isBlank()) {
                                    showConfigDialog = true
                                } else {
                                    scope.launch { runCheck() }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            if (checking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("检查中...")
                            } else {
                                Text(if (feedUrl.isBlank()) "配置更新源" else "立即检查更新")
                            }
                        }
                        if (feedUrl.isNotBlank()) {
                            OutlinedButton(
                                enabled = !checking && !downloading,
                                onClick = { showConfigDialog = true }
                            ) {
                                Text("更换源")
                            }
                        }
                    }
                }
            }

            // 国内镜像加速开关
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("GitHub 国内下载加速", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "开启后优先通过镜像节点下载 APK，失败时自动回退直连",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = useMirror,
                        onCheckedChange = {
                            useMirror = it
                            prefs.updateUseChinaMirror = it
                        }
                    )
                }
            }

            if (errorMsg.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        errorMsg,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            // 检查结果
            val info = releaseInfo
            if (hasChecked && info != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasNewVersion) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!hasNewVersion) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                if (hasNewVersion) {
                                    "发现新版本 v${info.versionName}" +
                                        if (info.versionCode > 0L) " (${info.versionCode})" else ""
                                } else {
                                    "当前已是最新版本 (v${info.versionName})"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        val meta = buildList {
                            if (info.publishedAt.isNotBlank()) add("发布日期：${info.publishedAt}")
                            if (info.fileSizeBytes > 0L) add("大小：${UpdateRepository.formatFileSize(info.fileSizeBytes)}")
                        }.joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (info.changelog.isNotBlank()) {
                            Text(
                                info.changelog,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (downloading) {
                            val ratio = if (totalBytes > 0L) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                if (totalBytes > 0L) {
                                    "正在下载：${UpdateRepository.formatFileSize(downloadedBytes)} / ${UpdateRepository.formatFileSize(totalBytes)} (${(ratio * 100).toInt()}%)"
                                } else {
                                    "正在下载：${UpdateRepository.formatFileSize(downloadedBytes)}"
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        if (hasNewVersion) {
                            Button(
                                enabled = !downloading,
                                onClick = {
                                    val cached = downloadedApk
                                    if (cached != null && cached.exists() &&
                                        cached.name.contains(info.versionName)
                                    ) {
                                        triggerInstall(cached)
                                        return@Button
                                    }
                                    downloading = true
                                    downloadedBytes = 0L
                                    totalBytes = info.fileSizeBytes
                                    errorMsg = ""
                                    scope.launch {
                                        val res = UpdateRepository.downloadApk(
                                            context = context,
                                            release = info,
                                            useMirror = useMirror,
                                            onProgress = { cur, tot ->
                                                downloadedBytes = cur
                                                totalBytes = tot
                                            }
                                        )
                                        downloading = false
                                        if (res.isSuccess) {
                                            val file = res.getOrThrow()
                                            downloadedApk = file
                                            triggerInstall(file)
                                        } else {
                                            errorMsg = res.exceptionOrNull()?.message ?: "下载安装包失败"
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (downloadedApk?.exists() == true) "安装已下载安装包"
                                    else "下载并安装新版"
                                )
                            }
                        }
                    }
                }
            }

            // 发布指南折叠卡片
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGuide = !showGuide },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "如何发布新版给同学更新",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(if (showGuide) "▾" else "▸")
                    }
                    AnimatedVisibility(visible = showGuide) {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                "方式 1（最省事 · GitHub Releases）：\n" +
                                    "把打包好的 APK 上传到你自己的 GitHub 仓库 Release，标签写 v1.0.1（更新说明里可写 versionCode=2）。把仓库地址填进 AppPreferences.DEFAULT_UPDATE_FEED_URL，之后发版不用再反复发 APK。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "方式 2（任意静态托管 · latest.json）：\n" +
                                    "在 Gitee/CDN/服务器放一个 latest.json：\n" +
                                    """{"versionCode":2,"versionName":"1.0.1","apkUrl":"https://.../bisitu-1.0.1.apk","changelog":"修复若干问题","sha256":"..."}""",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "提醒：每次发版请递增 versionCode 并使用同一签名密钥，同学才能直接覆盖安装、保留登录和课表数据。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}
