package edu.bistu.cs4029.ibistu.ydxg

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import edu.bistu.cs4029.ibistu.common.state.AppState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val ACTIVITY_STATUS_OPTIONS = listOf(
    "" to "全部",
    "报名中" to "报名中",
    "未开始" to "未开始",
    "签到中" to "签到中",
    "进行中" to "进行中",
    "已结束" to "已结束"
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YdxgPage(
    onBack: () -> Unit,
    state: AppState? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tabs = listOf("活动广场", "二课分数", "登录连接 / 网页")

    var selectedTab by remember { mutableIntStateOf(0) }
    var keyword by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf("") }
    var activities by remember { mutableStateOf<List<YdxgActivity>>(emptyList()) }
    var report by remember { mutableStateOf(SecondClassReport()) }
    var sessionOk by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showImportDialog by remember { mutableStateOf(false) }
    var showWechatOpenDialog by remember { mutableStateOf(false) }
    var wechatTargetUrl by remember { mutableStateOf(YdxgClient.ACTIVITY_PLAZA_URL) }
    var webUrl by remember { mutableStateOf(YdxgClient.MOBILE_PORTAL_URL) }
    var webLoadNonce by remember { mutableIntStateOf(0) }
    var lastHandledNonce by remember { mutableIntStateOf(-1) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }

    fun openWebTarget(url: String) {
        webUrl = url
        webLoadNonce += 1
    }

    BackHandler(enabled = selectedTab == 2 && canGoBack) {
        webViewRef?.goBack()
    }

    suspend fun refreshData(
        statusFilter: String = selectedStatus,
        clearIfInvalid: Boolean = false,
        invalidMessage: String? = null,
        allowAutoSso: Boolean = true
    ) {
        loading = true
        error = ""
        var ssoError: String? = null
        var valid = if (YdxgClient.hasCookie()) YdxgClient.checkSession() else false
        if (!valid && allowAutoSso && state != null) {
            val ssoRes = YdxgClient.loginViaBistuSso(context, state.login)
            if (ssoRes.isSuccess) {
                valid = true
            } else {
                ssoError = ssoRes.exceptionOrNull()?.message
            }
        }
        sessionOk = valid
        if (!valid) {
            loading = false
            if (clearIfInvalid) {
                YdxgClient.clearInvalidSavedCookie(context)
            }
            error = invalidMessage ?: ssoError ?: if (YdxgClient.hasCookie()) {
                "当前会话已失效，请点击「一键重连」或导入 Cookie"
            } else {
                "尚未连接数智学工会话：请先登录比斯兔统一身份认证账号后点击「一键重连」"
            }
            return
        }
        if (webUrl == YdxgClient.MOBILE_PORTAL_URL || webUrl == YdxgClient.ACTIVITY_PLAZA_URL) {
            webUrl = YdxgClient.authenticatedWebUrl(YdxgClient.ACTIVITY_PLAZA_TARGET)
        }
        val (actRes, scoreRes) = coroutineScope {
            val actDeferred = async {
                YdxgClient.fetchSignableActivities(status = statusFilter, keyword = keyword.trim())
            }
            val scoreDeferred = async {
                YdxgClient.fetchSecondClassReport()
            }
            actDeferred.await() to scoreDeferred.await()
        }
        loading = false
        if (actRes.isSuccess) activities = actRes.getOrDefault(emptyList())
        if (scoreRes.isSuccess) report = scoreRes.getOrDefault(SecondClassReport())
        val errMsg = actRes.exceptionOrNull()?.message ?: scoreRes.exceptionOrNull()?.message
        if (errMsg != null) error = errMsg
    }

    fun openWechatWithUrl(targetUrl: String) {
        wechatTargetUrl = targetUrl
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("ydxg_url", targetUrl))
        }
        showWechatOpenDialog = true
    }

    LaunchedEffect(Unit) {
        state?.login?.getAllCookies()?.let { ssoCookies ->
            YdxgClient.injectBistuSsoCookiesToWebView(ssoCookies)
        }
        YdxgClient.loadSavedCookie(context)
        refreshData(clearIfInvalid = true)
    }

    if (showWechatOpenDialog) {
        val weworkIntent = remember(context) {
            context.packageManager.getLaunchIntentForPackage("com.tencent.wework")
        }
        val wechatIntent = remember(context) {
            context.packageManager.getLaunchIntentForPackage("com.tencent.mm")
        }
        val launchIntent = weworkIntent ?: wechatIntent
        val targetAppName = if (weworkIntent != null) "企业微信" else "微信"
        AlertDialog(
            onDismissRequest = { showWechatOpenDialog = false },
            title = { Text("前往${targetAppName}打开") },
            text = {
                Text(
                    "已将数智学工链接复制到剪贴板：\n$wechatTargetUrl\n\n" +
                        "在${targetAppName}中打开后可直接使用已登录的企业微信/微信会话查看与报名活动。",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    enabled = launchIntent != null,
                    onClick = {
                        showWechatOpenDialog = false
                        runCatching {
                            if (launchIntent != null) context.startActivity(launchIntent)
                        }
                    }
                ) { Text("打开$targetAppName") }
            },
            dismissButton = {
                TextButton(onClick = { showWechatOpenDialog = false }) { Text("关闭") }
            }
        )
    }

    if (showImportDialog) {
        var cookieDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("导入数智学工 Cookie / cURL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "可粘贴 JSESSIONID=...、完整 Cookie 请求头或 cURL 命令。保存后将立即校验登录状态，无效或匿名 Cookie 不会被保留。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = cookieDraft,
                        onValueChange = { cookieDraft = it },
                        label = { Text("Cookie / cURL") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    YdxgClient.saveCookie(context, cookieDraft)
                    showImportDialog = false
                    scope.launch {
                        refreshData(
                            clearIfInvalid = true,
                            invalidMessage = "导入的 Cookie 无效或已过期（未通过登录校验）",
                            allowAutoSso = false
                        )
                    }
                }) { Text("保存并校验") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("取消") }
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
            Column(modifier = Modifier.weight(1f)) {
                Text("数智学工", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (sessionOk) "会话已连接" else "未连接 / 需登录或导入 Cookie",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sessionOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { showImportDialog = true }) {
                Icon(Icons.Filled.Key, contentDescription = "导入 Cookie")
            }
            IconButton(
                enabled = !loading,
                onClick = { scope.launch { refreshData() } }
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Refresh, contentDescription = "刷新")
                }
            }
        }

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        if (error.isNotBlank() && selectedTab != 2) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        enabled = !loading,
                        onClick = { scope.launch { refreshData(clearIfInvalid = true) } }
                    ) {
                        Text("一键重连")
                    }
                    TextButton(onClick = { selectedTab = 2 }) {
                        Text("网页/导入")
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> ActivityPlazaTab(
                keyword = keyword,
                onKeywordChange = { keyword = it },
                selectedStatus = selectedStatus,
                onStatusChange = { status ->
                    selectedStatus = status
                    if (sessionOk) scope.launch { refreshData(status) }
                },
                onSearch = { scope.launch { refreshData() } },
                activities = activities,
                loading = loading,
                onOpenActivity = { act ->
                    openWebTarget(YdxgClient.authenticatedWebUrl(act.detailTargetPath))
                    selectedTab = 2
                },
                onOpenWebPlaza = {
                    openWebTarget(YdxgClient.authenticatedWebUrl(YdxgClient.ACTIVITY_PLAZA_TARGET))
                    selectedTab = 2
                }
            )
            1 -> SecondClassScoreTab(
                report = report,
                loading = loading,
                onOpenScoreWeb = {
                    openWebTarget(YdxgClient.authenticatedWebUrl(YdxgClient.SCORE_STAT_TARGET))
                    selectedTab = 2
                }
            )
            2 -> Column(Modifier.fillMaxSize()) {
                if (!sessionOk) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            "提示：优先点击「统一认证直连」自动使用比斯兔账号连接数智学工，无需微信；也可从数智学工门户进入或手动粘贴 Cookie。",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        enabled = !loading && state != null,
                        onClick = {
                            scope.launch {
                                refreshData(clearIfInvalid = true)
                                if (sessionOk) {
                                    openWebTarget(YdxgClient.authenticatedWebUrl(YdxgClient.ACTIVITY_PLAZA_TARGET))
                                }
                            }
                        }
                    ) {
                        Text("统一认证直连")
                    }
                    TextButton(onClick = {
                        state?.login?.getAllCookies()?.let { ssoCookies ->
                            YdxgClient.injectBistuSsoCookiesToWebView(ssoCookies)
                        }
                        openWebTarget(YdxgClient.authenticatedWebUrl(YdxgClient.XUEGONG_HOME_TARGET))
                    }) {
                        Text("数智学工门户")
                    }
                    TextButton(onClick = {
                        openWebTarget(YdxgClient.authenticatedWebUrl(YdxgClient.ACTIVITY_PLAZA_TARGET))
                    }) {
                        Text("活动广场")
                    }
                    TextButton(onClick = {
                        openWebTarget(YdxgClient.authenticatedWebUrl(YdxgClient.SCORE_STAT_TARGET))
                    }) {
                        Text("二课统计")
                    }
                    TextButton(onClick = {
                        val target = if (webUrl.contains("hdtjlist")) {
                            YdxgClient.SCORE_STAT_URL
                        } else {
                            YdxgClient.ACTIVITY_PLAZA_URL
                        }
                        openWechatWithUrl(target)
                    }) {
                        Text("去微信打开")
                    }
                    TextButton(onClick = { showImportDialog = true }) {
                        Text("粘贴 Cookie")
                    }
                    Button(onClick = {
                        scope.launch {
                            val ok = YdxgClient.tryCaptureVerifiedWebViewSession(context)
                            if (ok) {
                                refreshData()
                                if (sessionOk) selectedTab = 0
                            } else {
                                sessionOk = false
                                error = "未检测到已登录的数智学工会话，请先从「移动校园门户」进入数智学工或粘贴有效 Cookie"
                            }
                        }
                    }) {
                        Text("检测并抓取")
                    }
                }
                if (error.isNotBlank()) {
                    Text(
                        error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                AndroidView(
                    factory = { ctx ->
                        state?.login?.getAllCookies()?.let { ssoCookies ->
                            YdxgClient.injectBistuSsoCookiesToWebView(ssoCookies)
                        }
                        YdxgClient.applySavedCookiesToWebView(ctx)
                        WebView(ctx).apply {
                            webViewRef = this
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val scheme = uri.scheme?.lowercase().orEmpty()
                                    if (scheme == "http" || scheme == "https") return false
                                    runCatching {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                    }
                                    return true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    canGoBack = view?.canGoBack() == true
                                    if (url?.contains("ydxg.bistu.edu.cn") == true) {
                                        scope.launch {
                                            if (YdxgClient.tryCaptureVerifiedWebViewSession(context) && !sessionOk) {
                                                refreshData()
                                            }
                                        }
                                    }
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    canGoBack = view?.canGoBack() == true
                                }
                            }
                            lastHandledNonce = webLoadNonce
                            loadUrl(webUrl)
                        }
                    },
                    update = { view ->
                        webViewRef = view
                        if (webLoadNonce != lastHandledNonce) {
                            lastHandledNonce = webLoadNonce
                            state?.login?.getAllCookies()?.let { ssoCookies ->
                                YdxgClient.injectBistuSsoCookiesToWebView(ssoCookies)
                            }
                            YdxgClient.applySavedCookiesToWebView(context)
                            view.loadUrl(webUrl)
                        }
                    },
                    onRelease = { view ->
                        view.stopLoading()
                        view.destroy()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun ActivityPlazaTab(
    keyword: String,
    onKeywordChange: (String) -> Unit,
    selectedStatus: String,
    onStatusChange: (String) -> Unit,
    onSearch: () -> Unit,
    activities: List<YdxgActivity>,
    loading: Boolean,
    onOpenActivity: (YdxgActivity) -> Unit,
    onOpenWebPlaza: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = keyword,
                onValueChange = onKeywordChange,
                label = { Text("搜索活动名") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onSearch, enabled = !loading) {
                Text("查询")
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ACTIVITY_STATUS_OPTIONS.forEach { (value, label) ->
                FilterChip(
                    selected = selectedStatus == value,
                    onClick = { onStatusChange(value) },
                    label = { Text(label) }
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onOpenWebPlaza) {
                Text("打开活动广场网页")
            }
        }
        when {
            loading && activities.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            activities.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "暂无可报名活动数据（连接会话后点击刷新）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(activities, key = { idx, act -> "${act.id}-$idx" }) { _, act ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenActivity(act) },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    act.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (act.credits.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            "${act.credits} 分",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            val badges = listOf(act.organizer, act.category, act.subtitle)
                                .filter { it.isNotBlank() }
                            if (badges.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    badges.forEach { badge ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                badge,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            val meta = listOf(act.type, act.level, act.status, act.admitMode)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (act.signupCount.isNotBlank() || act.quota.isNotBlank()) {
                                Text(
                                    "报名人数：${act.signupCount.ifBlank { "-" }} / ${act.quota.ifBlank { "不限" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (act.signupStart.isNotBlank() || act.signupEnd.isNotBlank()) {
                                Text(
                                    "报名：${act.signupStart} ~ ${act.signupEnd}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (act.address.isNotBlank()) {
                                Text(
                                    "地点：${act.address}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecondClassScoreTab(
    report: SecondClassReport,
    loading: Boolean,
    onOpenScoreWeb: () -> Unit
) {
    val hasAny = report.categorySummaries.isNotEmpty() ||
        report.termSummaries.isNotEmpty() ||
        report.creditItems.isNotEmpty()
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onOpenScoreWeb) {
                Text("打开二课统计网页 (hdtjlist)")
            }
        }
        when {
            loading && !hasAny ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            !hasAny ->
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "暂无二课成绩记录（连接会话后点击刷新）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (report.categorySummaries.isNotEmpty()) {
                    item {
                        Text(
                            "分类学分统计",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(report.categorySummaries, key = { "${it.id}-${it.category}" }) { item ->
                        val earned = item.earnedCredits.toFloatOrNull() ?: 0f
                        val target = item.targetCredits.toFloatOrNull() ?: 0f
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                        ) {
                            Column(Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        item.category,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "学分：${item.earnedCredits} / ${item.targetCredits}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (target > 0f) {
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        progress = { (earned / target).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                }
                            }
                        }
                    }
                }

                if (report.termSummaries.isNotEmpty()) {
                    item {
                        Text(
                            "二课汇总分数",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(report.termSummaries, key = { "${it.type}-${it.period}-${it.score}" }) { sum ->
                        val catTotal = remember(report.categorySummaries) {
                            report.categorySummaries.sumOf { it.earnedCredits.toDoubleOrNull() ?: 0.0 }
                        }
                        val certifiedVal = sum.score.toDoubleOrNull() ?: 0.0
                        val pendingDiff = if (sum.type == "xfrd" && catTotal > certifiedVal + 0.01) {
                            catTotal - certifiedVal
                        } else {
                            0.0
                        }
                        val fmtNum: (Double) -> String = { v ->
                            if (v == v.toLong().toDouble()) v.toLong().toString() else "%.1f".format(v)
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        sum.period,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    val who = listOf(sum.studentName, sum.studentId).filter { it.isNotBlank() }.joinToString(" · ")
                                    if (who.isNotBlank()) {
                                        Text(
                                            who,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    if (pendingDiff > 0.01) {
                                        Text(
                                            "分类合计 ${fmtNum(catTotal)} 分（含 ${fmtNum(pendingDiff)} 分待审核/未最终认定）",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                                Text(
                                    "${sum.score} 分",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (report.creditItems.isNotEmpty()) {
                    item {
                        Text(
                            "学分明细（${report.creditItems.size}）",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    itemsIndexed(report.creditItems, key = { idx, item -> "${item.id}-$idx" }) { _, item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.activityName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val tags = listOf(item.category, item.level, item.award, item.status)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    if (tags.isNotBlank()) {
                                        Text(tags, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (item.time.isNotBlank()) {
                                        Text(item.time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (item.credits.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "+${item.credits}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
