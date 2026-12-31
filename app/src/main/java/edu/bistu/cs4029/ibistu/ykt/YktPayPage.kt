package edu.bistu.cs4029.ibistu.ykt

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import edu.bistu.cs4029.ibistu.common.preferences.AppPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YktPayPage(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) { AppPreferences(context) }
    val scope = rememberCoroutineScope()

    var openIdInput by remember { mutableStateOf(prefs.yktOpenId) }
    var payType by remember { mutableStateOf("1") }
    var paymentState by remember { mutableStateOf<YktPaymentState?>(null) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var barcodeBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var secondsLeft by remember { mutableIntStateOf(60) }
    var showBalance by remember { mutableStateOf(true) }
    var showConfigDialog by remember { mutableStateOf(false) }
    var showWebView by remember { mutableStateOf(false) }
    var webUrl by remember { mutableStateOf(YktClient.billWebViewUrl(prefs.yktOpenId)) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var showWechatRechargeDialog by remember { mutableStateOf(false) }

    fun openWechatRechargeDialog() {
        val entryUrl = YktClient.wechatEntryUrl(openIdInput)
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("yktapp_url", entryUrl))
        }
        showWechatRechargeDialog = true
    }

    BackHandler(enabled = showWebView) {
        if (canGoBack && webViewRef?.canGoBack() == true) {
            webViewRef?.goBack()
        } else {
            showWebView = false
        }
    }

    // 付款码视图自动拉满屏幕亮度，退出时恢复原亮度
    DisposableEffect(showWebView) {
        val window = context.findActivity()?.window
        val prevBrightness = window?.attributes?.screenBrightness ?: -1f
        if (!showWebView && window != null) {
            val lp = window.attributes
            lp.screenBrightness = 1.0f
            window.attributes = lp
        }
        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = prevBrightness
                window.attributes = lp
            }
        }
    }

    suspend fun refreshCode() {
        if (loading) return
        loading = true
        error = ""
        val result = YktClient.fetchPaymentCode(openIdInput, payType)
        loading = false
        if (result.isSuccess) {
            val state = result.getOrThrow()
            paymentState = state
            qrBitmap = runCatching { QrCodeGenerator.generatePaymentQrBitmap(state.code) }.getOrNull()
            barcodeBitmap = state.barcode.takeIf { it.isNotBlank() }?.let {
                QrCodeGenerator.generateBarcodeBitmap(it)
            }
            secondsLeft = 60
        } else {
            error = result.exceptionOrNull()?.message ?: "获取付款码失败"
        }
    }

    fun clearCachedPayment() {
        paymentState = null
        qrBitmap = null
        barcodeBitmap = null
        error = ""
    }

    fun bindFromText(raw: String): Boolean {
        val extracted = YktCrypto.extractOpenId(raw)
        if (extracted.isBlank()) {
            error = "未识别到有效 openid，请复制微信里打开学校一卡通后的完整链接"
            return false
        }
        clearCachedPayment()
        openIdInput = extracted
        prefs.yktOpenId = extracted
        return true
    }

    LaunchedEffect(payType, openIdInput, showWebView) {
        if (!showWebView && openIdInput.isNotBlank()) {
            refreshCode()
        }
    }

    LaunchedEffect(showWebView, openIdInput, paymentState?.updatedAtMillis) {
        if (showWebView || openIdInput.isBlank()) return@LaunchedEffect
        secondsLeft = 60
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
        if (!showWebView && openIdInput.isNotBlank() && !loading) {
            refreshCode()
        }
    }

    if (showWechatRechargeDialog) {
        AlertDialog(
            onDismissRequest = { showWechatRechargeDialog = false },
            title = { Text("请前往微信充值") },
            text = {
                Text(
                    "学校一卡通充值仅支持微信内 JSAPI 支付，外部网页/WebView 调用会报错「调用支付前置生成预订单失败」。\n\n" +
                        "比斯兔内可直接使用离线付款码和账单流水查询。已为你复制一卡通链接到剪贴板，点击「打开微信」后粘贴打开即可充值。",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(onClick = {
                    showWechatRechargeDialog = false
                    runCatching {
                        val intent = context.packageManager.getLaunchIntentForPackage("com.tencent.mm")
                        if (intent != null) context.startActivity(intent)
                    }
                }) { Text("打开微信") }
            },
            dismissButton = {
                TextButton(onClick = { showWechatRechargeDialog = false }) { Text("关闭") }
            }
        )
    }

    if (showConfigDialog) {
        var draft by remember(openIdInput) { mutableStateOf(openIdInput) }
        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            title = { Text("配置一卡通链接 / openid") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "可直接粘贴微信里的一卡通完整链接，或只填 openid。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text("URL 或 openid") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val extracted = YktCrypto.extractOpenId(draft)
                    val saved = extracted.ifBlank { draft.trim() }
                    clearCachedPayment()
                    openIdInput = saved
                    prefs.yktOpenId = saved
                    showConfigDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showConfigDialog = false }) { Text("取消") }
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
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                if (showWebView) {
                    if (canGoBack && webViewRef?.canGoBack() == true) {
                        webViewRef?.goBack()
                    } else {
                        showWebView = false
                    }
                } else {
                    onBack()
                }
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(
                "校园付款码",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = {
                if (openIdInput.isBlank()) {
                    showConfigDialog = true
                } else {
                    if (!showWebView) {
                        webUrl = YktClient.billWebViewUrl(openIdInput)
                    }
                    showWebView = !showWebView
                }
            }) {
                Icon(
                    if (showWebView) Icons.Filled.QrCode2 else Icons.Filled.Language,
                    contentDescription = if (showWebView) "切回付款码" else "打开网页端"
                )
            }
            IconButton(onClick = { showConfigDialog = true }) {
                Icon(Icons.Filled.Settings, contentDescription = "配置 openid")
            }
        }

        if (showWebView) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        "流水/挂失可直接操作；校园卡充值仅支持微信内支付",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(onClick = {
                            webUrl = YktClient.billWebViewUrl(openIdInput)
                            webViewRef?.loadUrl(webUrl)
                        }) { Text("查流水") }
                        TextButton(onClick = {
                            webUrl = YktClient.webViewUrl(openIdInput)
                            webViewRef?.loadUrl(webUrl)
                        }) { Text("一卡通首页") }
                        TextButton(onClick = { openWechatRechargeDialog() }) {
                            Text("去微信充值")
                        }
                    }
                }
            }
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                canGoBack = view?.canGoBack() == true
                                if (url?.contains("/pages/common/fail/fail") == true) {
                                    openWechatRechargeDialog()
                                }
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView?,
                                url: String?,
                                isReload: Boolean
                            ) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                canGoBack = view?.canGoBack() == true
                                if (url?.contains("/pages/common/fail/fail") == true) {
                                    openWechatRechargeDialog()
                                }
                            }
                        }
                        loadUrl(webUrl)
                    }
                },
                update = { view ->
                    webViewRef = view
                    if (view.url.isNullOrBlank()) view.loadUrl(webUrl)
                },
                onRelease = { view ->
                    view.stopLoading()
                    view.destroy()
                },
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }

        if (openIdInput.isBlank()) {
            var bindDraft by remember { mutableStateOf("") }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "绑定本人校园一卡通",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "1. 在微信打开「北京信息科技大学」→ 校园一卡通；\n2. 点击右上角「…」→ 复制链接；\n3. 回到这里点击下方按钮一键绑定，之后即可免微信直接出示付款码。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (clipText.isBlank()) {
                                    error = "剪贴板为空，请先在微信复制一卡通链接"
                                } else {
                                    bindDraft = clipText
                                    bindFromText(clipText)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("从剪贴板一键绑定")
                        }
                        OutlinedTextField(
                            value = bindDraft,
                            onValueChange = { bindDraft = it },
                            label = { Text("或手动粘贴链接 / openid") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            enabled = bindDraft.isNotBlank(),
                            onClick = { bindFromText(bindDraft) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("确认绑定")
                        }
                        if (error.isNotBlank()) {
                            Text(
                                error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                FilterChip(
                    selected = payType == "1",
                    onClick = { payType = "1" },
                    label = { Text("一卡通余额") }
                )
                FilterChip(
                    selected = payType == "3",
                    onClick = { payType = "3" },
                    label = { Text("微信代扣") }
                )
            }

            Spacer(Modifier.height(14.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (paymentState != null) {
                        val s = paymentState!!
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    listOf(s.realName, s.idSerial).filter { it.isNotBlank() }
                                        .joinToString(" · ").ifBlank { "校园一卡通" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (s.department.isNotBlank() || s.accountStatus.isNotBlank()) {
                                    Text(
                                        listOf(s.department, s.accountStatus).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (s.balance.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (showBalance) "¥${s.balance}" else "¥****",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    IconButton(onClick = { showBalance = !showBalance }) {
                                        Icon(
                                            if (showBalance) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                            contentDescription = if (showBalance) "隐藏余额" else "显示余额",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !loading) { scope.launch { refreshCode() } }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(260.dp)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                loading && qrBitmap == null -> CircularProgressIndicator()
                                qrBitmap != null -> Image(
                                    bitmap = qrBitmap!!.asImageBitmap(),
                                    contentDescription = "校园付款二维码",
                                    modifier = Modifier.fillMaxSize()
                                )
                                else -> Text(
                                    error.ifBlank { "暂未获取到付款码" },
                                    color = Color.DarkGray,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (barcodeBitmap != null) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = barcodeBitmap!!.asImageBitmap(),
                                contentDescription = "校园付款条形码",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (loading) "正在刷新付款码..." else "点击二维码可手动刷新 · ${secondsLeft}s 后自动刷新",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (error.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { scope.launch { refreshCode() } },
                            enabled = !loading
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("刷新")
                        }
                        TextButton(onClick = {
                            webUrl = YktClient.billWebViewUrl(openIdInput)
                            showWebView = true
                        }) {
                            Text("账单流水")
                        }
                        TextButton(onClick = { openWechatRechargeDialog() }) {
                            Text("去微信充值")
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "已自动调高屏幕亮度以便食堂扫码枪识别。无需打开微信即可出示付款码；如需充值请点击「去微信充值」。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
