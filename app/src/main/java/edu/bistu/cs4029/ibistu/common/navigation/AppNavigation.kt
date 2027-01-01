package edu.bistu.cs4029.ibistu.common.navigation

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import edu.bistu.cs4029.ibistu.R
import edu.bistu.cs4029.ibistu.chaoxing.ChaoxingPage
import edu.bistu.cs4029.ibistu.common.state.AppState
import edu.bistu.cs4029.ibistu.express.ExpressPage
import edu.bistu.cs4029.ibistu.food.EatWhatPage
import edu.bistu.cs4029.ibistu.grades.GradePage
import edu.bistu.cs4029.ibistu.login.BistuLogin
import edu.bistu.cs4029.ibistu.profile.ProfilePage
import edu.bistu.cs4029.ibistu.schedule.ExamPage
import edu.bistu.cs4029.ibistu.schedule.HomePage
import edu.bistu.cs4029.ibistu.schedule.MajorPlanPage
import edu.bistu.cs4029.ibistu.schedule.MessagePage
import edu.bistu.cs4029.ibistu.settings.SettingsPage
import edu.bistu.cs4029.ibistu.text.SplashScreen
import edu.bistu.cs4029.ibistu.today.TodayCampusPage
import edu.bistu.cs4029.ibistu.toolbox.ToolboxPage
import edu.bistu.cs4029.ibistu.update.UpdatePage
import edu.bistu.cs4029.ibistu.update.UpdateRepository
import edu.bistu.cs4029.ibistu.ydxg.YdxgPage
import edu.bistu.cs4029.ibistu.ykt.YktPayPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AppNavigation"

@Composable
fun IBistuRoot() {
    val context = LocalContext.current
    var contentVisible by remember { mutableStateOf(false) }
    val state = remember { AppState(context) }
    var showSplash by rememberSaveable { mutableStateOf(state.showSplashGreeting) }

    LaunchedEffect(state) {
        // 后台恢复会话与静默检查更新，不阻塞界面打开（网络慢/断时 App 也能秒开）
        state.restoreChaoxingSession()
        state.isRestoring = false
        state.appScope.launch { restoreSession(state) }
        state.checkForUpdateSilently()
        if (!state.showSplashGreeting) contentVisible = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = contentVisible,
            enter = fadeIn(animationSpec = tween(800, easing = FastOutSlowInEasing)) +
                slideInVertically(animationSpec = tween(600, easing = FastOutSlowInEasing), initialOffsetY = { it / 20 })
        ) {
            if (state.isRestoring) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text("加载中...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                IBistuApp(state = state)
            }
        }
        if (showSplash && state.showSplashGreeting) {
            SplashScreen(onFadeStart = { contentVisible = true }, onTimeout = { showSplash = false })
        }
    }
}

@Composable
fun IBistuApp(state: AppState) {
    val scope = rememberCoroutineScope()
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.TODAY) }
    var previousDestination by rememberSaveable { mutableStateOf(AppDestination.TODAY) }
    var scheduleTab by rememberSaveable { mutableStateOf("课表") }

    fun navigateTo(dest: AppDestination) {
        if (dest != currentDestination) {
            previousDestination = currentDestination
            currentDestination = dest
        }
    }

    val handleBack = currentDestination != AppDestination.TODAY ||
        (currentDestination == AppDestination.SCHEDULE && (state.showExamPage || scheduleTab != "课表"))
    BackHandler(enabled = handleBack) {
        when {
            currentDestination == AppDestination.YKT_PAY ||
                currentDestination == AppDestination.YDXG ||
                currentDestination == AppDestination.UPDATE ||
                currentDestination == AppDestination.TOOLBOX ->
                currentDestination = previousDestination.takeIf { it != currentDestination } ?: AppDestination.TODAY
            currentDestination == AppDestination.PROFILE ->
                currentDestination = previousDestination.takeIf { it != AppDestination.PROFILE } ?: AppDestination.SETTINGS
            currentDestination == AppDestination.EXPRESS ->
                currentDestination = AppDestination.SETTINGS
            currentDestination == AppDestination.FOOD ->
                currentDestination = AppDestination.TODAY
            currentDestination == AppDestination.SCHEDULE && state.showExamPage ->
                state.showExamPage = false
            currentDestination == AppDestination.SCHEDULE && scheduleTab != "课表" ->
                scheduleTab = "课表"
            else -> currentDestination = AppDestination.TODAY
        }
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestination.entries.filter { it.showInNavigation }.forEach { dest ->
                val showDot = dest == AppDestination.SETTINGS && state.availableUpdate != null
                item(
                    icon = {
                        BadgedBox(
                            badge = {
                                if (showDot) Badge()
                            }
                        ) {
                            dest.icon?.let { Icon(imageVector = it, contentDescription = dest.label) }
                                ?: Icon(painter = painterResource(dest.iconRes!!), contentDescription = dest.label)
                        }
                    },
                    label = { Text(dest.label) },
                    selected = dest == currentDestination,
                    onClick = { currentDestination = dest }
                )
            }
        }
    ) {
        when (currentDestination) {
            AppDestination.TODAY -> TodayCampusPage(
                state = state,
                onOpenSchedule = {
                    scheduleTab = "课表"
                    state.showExamPage = false
                    currentDestination = AppDestination.SCHEDULE
                },
                onOpenExams = {
                    scheduleTab = "课表"
                    state.showExamPage = true
                    currentDestination = AppDestination.SCHEDULE
                },
                onOpenFood = { currentDestination = AppDestination.FOOD },
                onOpenLogin = { navigateTo(AppDestination.PROFILE) },
                onOpenPayment = { navigateTo(AppDestination.YKT_PAY) },
                onOpenSecondClass = { navigateTo(AppDestination.YDXG) },
                onOpenToolbox = { navigateTo(AppDestination.TOOLBOX) }
            )
            AppDestination.SCHEDULE -> {
                val tabs = listOf("课表", "成绩", "培养方案")
                val selectedIndex = tabs.indexOf(scheduleTab).takeIf { it >= 0 } ?: 0
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    PrimaryTabRow(selectedTabIndex = selectedIndex) {
                        tabs.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedIndex == index,
                                onClick = { scheduleTab = title },
                                text = { Text(title) }
                            )
                        }
                    }
                    when (scheduleTab) {
                        "成绩" -> GradePage(
                            state = state,
                            onOpenLogin = { navigateTo(AppDestination.PROFILE) }
                        )
                        "培养方案" -> MajorPlanPage(
                            state = state,
                            onOpenLogin = { navigateTo(AppDestination.PROFILE) }
                        )
                        else -> if (state.showExamPage) {
                            ExamPage(state)
                        } else {
                            HomePage(
                                state = state,
                                onOpenLogin = { navigateTo(AppDestination.PROFILE) }
                            )
                        }
                    }
                }
            }
            AppDestination.MESSAGE -> MessagePage(state = state)
            AppDestination.HOMEWORK -> ChaoxingPage(state = state)
            AppDestination.FOOD -> EatWhatPage(
                showThursdayReminder = state.showCrazyThursdayReminder,
                onBack = { currentDestination = AppDestination.TODAY }
            )
            AppDestination.SETTINGS -> SettingsPage(
                state = state,
                scope = scope,
                onNavigateToSchedule = {
                    scheduleTab = "培养方案"
                    currentDestination = AppDestination.SCHEDULE
                },
                onOpenLogin = { navigateTo(AppDestination.PROFILE) },
                onOpenExpress = { currentDestination = AppDestination.EXPRESS },
                onOpenPayment = { navigateTo(AppDestination.YKT_PAY) },
                onOpenSecondClass = { navigateTo(AppDestination.YDXG) },
                onOpenUpdate = { navigateTo(AppDestination.UPDATE) }
            )
            AppDestination.YKT_PAY -> YktPayPage(
                onBack = {
                    currentDestination = previousDestination.takeIf { it != AppDestination.YKT_PAY } ?: AppDestination.TODAY
                }
            )
            AppDestination.YDXG -> YdxgPage(
                state = state,
                onBack = {
                    currentDestination = previousDestination.takeIf { it != AppDestination.YDXG } ?: AppDestination.TODAY
                }
            )
            AppDestination.UPDATE -> UpdatePage(
                initialRelease = state.availableUpdate,
                autoStartDownload = state.autoStartUpdateDownload,
                onAutoDownloadConsumed = { state.autoStartUpdateDownload = false },
                onBack = {
                    currentDestination = previousDestination.takeIf { it != AppDestination.UPDATE } ?: AppDestination.SETTINGS
                }
            )
            AppDestination.TOOLBOX -> ToolboxPage(
                onBack = {
                    currentDestination = previousDestination.takeIf { it != AppDestination.TOOLBOX } ?: AppDestination.TODAY
                },
                scheduleCourseNames = state.courses.map { it.name }.filter { it.isNotBlank() }.distinct(),
                onOpenPayment = { navigateTo(AppDestination.YKT_PAY) },
                onOpenSecondClass = { navigateTo(AppDestination.YDXG) },
                onOpenFood = { navigateTo(AppDestination.FOOD) },
                onOpenExpress = { navigateTo(AppDestination.EXPRESS) },
                onOpenUpdate = { navigateTo(AppDestination.UPDATE) }
            )
            AppDestination.EXPRESS -> ExpressPage(
                onBack = { currentDestination = AppDestination.SETTINGS }
            )
            AppDestination.PROFILE -> {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    TextButton(
                        onClick = {
                            currentDestination = previousDestination.takeIf { it != AppDestination.PROFILE }
                                ?: AppDestination.SETTINGS
                        },
                        modifier = Modifier.padding(start = 8.dp, top = 8.dp)
                    ) { Text("← 返回") }
                    ProfilePage(state, scope)
                }
            }
        }
    }

    val pendingUpdate = state.availableUpdate
    if (state.showUpdatePrompt && pendingUpdate != null) {
        AlertDialog(
            onDismissRequest = { state.dismissUpdateReminder(ignoreVersion = false) },
            title = { Text("发现新版本 v${pendingUpdate.versionName}") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    val meta = buildList {
                        if (pendingUpdate.publishedAt.isNotBlank()) add("发布日期：${pendingUpdate.publishedAt}")
                        if (pendingUpdate.fileSizeBytes > 0L) add("大小：${UpdateRepository.formatFileSize(pendingUpdate.fileSizeBytes)}")
                    }.joinToString(" · ")
                    if (meta.isNotBlank()) {
                        Text(
                            meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        pendingUpdate.changelog.ifBlank { "包含体验优化与问题修复，建议升级到最新版本。" },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "同包名覆盖安装，会自动保留账号与本地数据。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    state.showUpdatePrompt = false
                    state.autoStartUpdateDownload = true
                    navigateTo(AppDestination.UPDATE)
                }) { Text("立即更新") }
            },
            dismissButton = {
                Column {
                    TextButton(onClick = { state.dismissUpdateReminder(ignoreVersion = false) }) {
                        Text("稍后")
                    }
                    TextButton(onClick = { state.dismissUpdateReminder(ignoreVersion = true) }) {
                        Text("忽略此版本")
                    }
                }
            }
        )
    }
}

private suspend fun trySilentRelogin(state: AppState): Boolean {
    val creds = state.loadSavedCredentials() ?: return false
    Log.i(TAG, "═══ SILENT RELOGIN: studentId=${creds.studentId} ═══")
    return try {
        val result = state.login.fullLogin(creds.studentId, creds.password)
        if (result.isSuccess) {
            withContext(Dispatchers.Main) {
                state.studentId = creds.studentId
                state.loginResult = result
                state.isLoggedIn = true
            }
            Log.i(TAG, "✅ 自动无感续登成功")
            true
        } else {
            // 仅当服务端明确拒绝登录（如改密码）时清除保存密码，避免反复尝试锁号
            if (result.message.isNotBlank()) {
                Log.w(TAG, "⚠️ 自动续登被服务端拒绝（code=${result.code}），已清除本地凭据")
                state.clearSavedCredentials()
            }
            false
        }
    } catch (e: Exception) {
        Log.w(TAG, "⚠️ 自动续登网络异常，保留缓存离线模式: ${e.message}")
        false
    }
}

private suspend fun restoreSession(state: AppState) {
    try {
        // 1. 先加载全部本地缓存，确保断网/冷启动立即可看
        state.loadAllCaches()

        // 2. 恢复 Cookie；缺失时尝试使用本机加密凭据自动无感续登
        state.login.restoreCookies()
        val allCookies = state.login.getAllCookies()
        var reloginDone = false
        if (allCookies.isEmpty()) {
            Log.i(TAG, "═══ RESTORE: no cookies, attempting silent relogin ═══")
            reloginDone = trySilentRelogin(state)
            if (!reloginDone) {
                val hasCachedData = state.courses.isNotEmpty()
                withContext(Dispatchers.Main) {
                    state.isLoggedIn = hasCachedData
                    state.isRestoring = false
                }
                return
            }
        }

        // 3. 校验 TGC；网络异常时保留 Cookie 并进入离线缓存模式
        if (!reloginDone) {
            val verifyResult = runCatching { state.login.verifySession() }
            if (verifyResult.isFailure) {
                Log.w(TAG, "⚠️ 网络异常，跳过 TGC 校验并保留本地登录态: ${verifyResult.exceptionOrNull()?.message}")
                withContext(Dispatchers.Main) {
                    state.isLoggedIn = true
                    state.isRestoring = false
                }
                return
            }

            val tgcValid = verifyResult.getOrDefault(false)
            Log.i(TAG, "═══ RESTORE: cookies=${allCookies.size} tgcValid=$tgcValid ═══")
            if (!tgcValid) {
                state.login.clearAllCookies()
                reloginDone = trySilentRelogin(state)
                if (!reloginDone) {
                    withContext(Dispatchers.Main) {
                        state.isLoggedIn = false
                        state.isRestoring = false
                    }
                    Log.w(TAG, "⚠️ TGC 已失效且自动续登未成功")
                    return
                }
            }
        }

        withContext(Dispatchers.Main) {
            state.isLoggedIn = true
            state.isRestoring = false
        }

        // 4. 先完成业务端点 CAS 登录，确保 JWXT 会话生效
        for (ep in BistuLogin.casEndpoints) {
            runCatching { state.login.casLogin(ep) }.onFailure {
                Log.w(TAG, "⚠️ casLogin ${ep.name} 失败: ${it.message}")
            }
        }

        // 5. 再刷新课表、考试和额外数据（培养方案 / 学业进度 / 通知）
        val cachedTermCode = state.termCode.takeIf { it.isNotBlank() }
        try {
            val fresh = state.scheduleRepo.fetchAndCache(state.login, cachedTermCode)
            withContext(Dispatchers.Main) {
                state.applySchedule(fresh)
            }
            val freshExams = runCatching {
                state.examRepo.fetchAndCache(state.login, fresh.termCode)
            }.onFailure {
                Log.w(TAG, "⚠️ 后台刷新考试失败: ${it.message}")
            }.getOrNull()
            if (freshExams != null) {
                withContext(Dispatchers.Main) {
                    state.exams = freshExams
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "⚠️ 后台刷新课表失败: ${e.message}")
        }

        state.refreshExtraData()
    } catch (exception: Exception) {
        Log.w(TAG, "❌ 会话恢复失败", exception)
        if (exception is edu.bistu.cs4029.ibistu.login.AuthException) {
            state.login.clearAllCookies()
            withContext(Dispatchers.Main) {
                state.isLoggedIn = false
            }
        }
    } finally {
        withContext(Dispatchers.Main) {
            state.isRestoring = false
        }
    }
}

private enum class AppDestination(
    val label: String,
    val icon: ImageVector? = null,
    val iconRes: Int? = null,
    val showInNavigation: Boolean = true
) {
    TODAY("今日", Icons.Filled.Today),
    SCHEDULE("课表", Icons.Filled.CalendarMonth),
    MESSAGE("消息", Icons.Filled.Notifications),
    HOMEWORK("作业", Icons.AutoMirrored.Filled.Assignment),
    FOOD("吃啥", iconRes = R.drawable.ic_chicken_leg, showInNavigation = false),
    EXPRESS("快递", Icons.Filled.LocalShipping, showInNavigation = false),
    YKT_PAY("付款码", Icons.Filled.QrCode2, showInNavigation = false),
    YDXG("二课", Icons.Filled.EventAvailable, showInNavigation = false),
    TOOLBOX("百宝箱", Icons.Filled.Widgets, showInNavigation = false),
    UPDATE("更新", Icons.Filled.SystemUpdate, showInNavigation = false),
    SETTINGS("设置", Icons.Filled.Settings),
    PROFILE("登录", Icons.Filled.Person, showInNavigation = false)
}