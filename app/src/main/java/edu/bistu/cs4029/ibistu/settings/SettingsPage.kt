package edu.bistu.cs4029.ibistu.settings

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import edu.bistu.cs4029.ibistu.R
import edu.bistu.cs4029.ibistu.common.state.AppState

/** 设置页面：自动静音开关 + 勿扰模式权限引导。 */
@Composable
fun SettingsPage(
    state: AppState,
    scope: kotlinx.coroutines.CoroutineScope = rememberCoroutineScope(),
    onNavigateToSchedule: () -> Unit = {},
    onOpenLogin: () -> Unit = {},
    onOpenExpress: () -> Unit = {},
    onOpenPayment: () -> Unit = {},
    onOpenSecondClass: () -> Unit = {},
    onOpenUpdate: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val nm = context.getSystemService(NotificationManager::class.java)
    val alarm = context.getSystemService(AlarmManager::class.java)

    fun checkDndPermission(): Boolean = nm?.isNotificationPolicyAccessGranted ?: false
    fun checkExactAlarmPermission(): Boolean =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) true
        else alarm?.canScheduleExactAlarms() ?: false
    fun checkNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) true
        else ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

    var hasDndPermission by remember(context) { mutableStateOf(checkDndPermission()) }
    var hasExactAlarmPermission by remember(context) { mutableStateOf(checkExactAlarmPermission()) }
    var hasNotificationPermission by remember(context) { mutableStateOf(checkNotificationPermission()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) state.refreshCourseAutomation()
    }
    val exactAlarmPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasExactAlarmPermission = checkExactAlarmPermission()
        if (hasExactAlarmPermission) state.refreshCourseAutomation()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val prevDnd = hasDndPermission
                val prevExact = hasExactAlarmPermission
                val prevNotify = hasNotificationPermission
                hasDndPermission = checkDndPermission()
                hasExactAlarmPermission = checkExactAlarmPermission()
                hasNotificationPermission = checkNotificationPermission()
                if ((!prevDnd && hasDndPermission) ||
                    (!prevExact && hasExactAlarmPermission) ||
                    (!prevNotify && hasNotificationPermission)
                ) {
                    state.refreshCourseAutomation()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text(
            "设置",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // ── 启动名人名言开关 ─────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.splash_greeting_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    stringResource(R.string.splash_greeting_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = state.showSplashGreeting,
                onCheckedChange = { enabled ->
                    state.toggleSplashGreeting(enabled)
                }
            )
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "疯狂星期四提醒",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "每周四在“吃啥”页面提醒今天可以疯狂星期四",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = state.showCrazyThursdayReminder,
                onCheckedChange = state::toggleCrazyThursdayReminder
            )
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.class_reminder_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    stringResource(R.string.class_reminder_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = state.classReminderEnabled,
                onCheckedChange = state::toggleClassReminder
            )
        }

        if (state.classReminderEnabled) {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.class_reminder_lead_time),
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 10, 15, 30).forEach { minutes ->
                    FilterChip(
                        selected = state.classReminderLeadMinutes == minutes,
                        onClick = { state.updateClassReminderLeadMinutes(minutes) },
                        label = {
                            Text(stringResource(R.string.class_reminder_minutes, minutes))
                        }
                    )
                }
            }
        }

        if (state.classReminderEnabled && !hasNotificationPermission) {
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.class_reminder_permission_required),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.class_reminder_permission_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            ) {
                Text(stringResource(R.string.class_reminder_grant_permission))
            }
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))
        // ── 自动静音开关 ─────────────────────────────────
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.auto_mute_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    stringResource(R.string.auto_mute_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = state.autoMuteEnabled,
                onCheckedChange = { enabled ->
                    state.toggleAutoMute(enabled)
                }
            )
        }

        // ── DND 权限提示 ─────────────────────────────────
        if (state.autoMuteEnabled && !hasDndPermission) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Text(
                stringResource(R.string.auto_mute_permission_required),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.auto_mute_permission_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { openDndSettings(context) }
            ) {
                Text(stringResource(R.string.auto_mute_grant_permission))
            }
        }

        // ── 闹钟权限提示 ─────────────────────────────────
        if ((state.autoMuteEnabled || state.classReminderEnabled) && !hasExactAlarmPermission) {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))

            Text(
                stringResource(R.string.course_alarm_permission_required),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.course_alarm_permission_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    exactAlarmPermissionLauncher.launch(exactAlarmSettingsIntent(context))
                }
            ) {
                Text(stringResource(R.string.course_alarm_grant_permission))
            }
        }

        if (state.classReminderEnabled && state.courses.isNotEmpty()) {
            val reminderReady = hasNotificationPermission && hasExactAlarmPermission
            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text(
                if (reminderReady) stringResource(R.string.class_reminder_status_ready)
                else stringResource(R.string.class_reminder_status_not_ready),
                style = MaterialTheme.typography.bodyMedium,
                color = if (reminderReady) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error
            )
        }

        // ── 状态信息 ─────────────────────────────────
        if (state.autoMuteEnabled && state.courses.isNotEmpty()) {
            val allReady = hasDndPermission && hasExactAlarmPermission
            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text(
                if (allReady) stringResource(R.string.auto_mute_status_enabled)
                else stringResource(R.string.auto_mute_status_not_ready),
                style = MaterialTheme.typography.bodyMedium,
                color = if (allReady) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
            )
            Text(
                stringResource(R.string.auto_mute_course_count, state.courses.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("账号", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onNavigateToSchedule, modifier = Modifier.weight(1f)) {
                        Text("培养方案")
                    }
                    Button(onClick = onOpenLogin, modifier = Modifier.weight(1f)) {
                        Text(if (state.isLoggedIn) "已登录" else "登录")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onOpenPayment, modifier = Modifier.weight(1f)) {
                        Text("校园付款码")
                    }
                    Button(onClick = onOpenSecondClass, modifier = Modifier.weight(1f)) {
                        Text("数智学工 / 二课")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onOpenExpress, modifier = Modifier.weight(1f)) {
                        Text("快递查询")
                    }
                    Button(onClick = onOpenUpdate, modifier = Modifier.weight(1f)) {
                        Text(state.availableUpdate?.let { "更新 v${it.versionName}" } ?: "检查更新")
                    }
                }
            }
        }

        val versionLabel = remember(context) {
            runCatching {
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                val code = PackageInfoCompat.getLongVersionCode(info)
                val name = info.versionName ?: "1.1.0"
                "比斯兔 v$name ($code)"
            }.getOrDefault("比斯兔 v1.1.0 (2)")
        }
        val repoUrl = "https://github.com/mavictor2006-pixel/bisitu"
        Spacer(Modifier.height(16.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("关于与开源", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "$versionLabel · Android & iOS 原生双端",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "GitHub：$repoUrl",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                        }
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onOpenUpdate, modifier = Modifier.weight(1f)) {
                        Text(state.availableUpdate?.let { "更新 v${it.versionName}" } ?: "检查更新")
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("打开仓库")
                    }
                }
            }
        }
        val updateHint = state.availableUpdate?.let { "发现新版 v${it.versionName}" } ?: "点击检查更新"
        Spacer(Modifier.height(12.dp))
        Text(
            text = "$versionLabel · $updateHint",
            style = MaterialTheme.typography.bodySmall,
            color = if (state.availableUpdate != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenUpdate)
                .padding(vertical = 4.dp)
        )
    }
}

/** 打开系统勿扰模式权限设置页。 */
private fun openDndSettings(context: Context) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    context.startActivity(intent)
}

/** 打开应用精确闹钟权限设置页。 */
private fun exactAlarmSettingsIntent(context: Context): Intent =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
