package edu.bistu.cs4029.ibistu.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import edu.bistu.cs4029.ibistu.common.state.AppState
import edu.bistu.cs4029.ibistu.common.ui.theme.BiSiTuHeroEndDark
import edu.bistu.cs4029.ibistu.common.ui.theme.BiSiTuHeroEndLight
import edu.bistu.cs4029.ibistu.common.ui.theme.BiSiTuHeroStartDark
import edu.bistu.cs4029.ibistu.common.ui.theme.BiSiTuHeroStartLight
import edu.bistu.cs4029.ibistu.common.ui.theme.IBistuTheme
import edu.bistu.cs4029.ibistu.schedule.Course
import edu.bistu.cs4029.ibistu.schedule.Exam
import edu.bistu.cs4029.ibistu.text.BiSiTuBadge
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/** 「比斯兔」Bento 风格校园首页：渐变 Hero 卡片 + 非对称快捷网格 + 票据式考试卡 + 时间线课程表。 */
@Composable
fun TodayCampusPage(
    modifier: Modifier = Modifier,
    state: AppState,
    onOpenSchedule: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenFood: () -> Unit,
    onOpenLogin: () -> Unit = {},
    onOpenPayment: () -> Unit = {},
    onOpenSecondClass: () -> Unit = {},
    onOpenToolbox: () -> Unit = {}
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            now = LocalDateTime.now()
        }
    }

    val model = remember(state.courses, state.exams, state.currentWeek, now) {
        buildTodayCampusUiModel(
            courses = state.courses,
            exams = state.exams,
            currentWeek = state.currentWeek,
            now = now
        )
    }

    TodayCampusContent(
        modifier = modifier,
        model = model,
        isLoggedIn = state.isLoggedIn || state.courses.isNotEmpty(),
        onOpenSchedule = onOpenSchedule,
        onOpenExams = onOpenExams,
        onOpenFood = onOpenFood,
        onOpenLogin = onOpenLogin,
        onOpenPayment = onOpenPayment,
        onOpenSecondClass = onOpenSecondClass,
        onOpenToolbox = onOpenToolbox
    )
}

/** 可独立预览和测试的今日校园页面内容。 */
@Composable
fun TodayCampusContent(
    modifier: Modifier = Modifier,
    model: TodayCampusUiModel,
    isLoggedIn: Boolean = true,
    onOpenSchedule: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenFood: () -> Unit,
    onOpenLogin: () -> Unit = {},
    onOpenPayment: () -> Unit = {},
    onOpenSecondClass: () -> Unit = {},
    onOpenToolbox: () -> Unit = {}
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("today-campus-page"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            TodayHeader(model)
        }
        item {
            HighlightedCourseCard(model, onOpenSchedule)
        }
        item {
            QuickActions(
                onOpenSchedule = onOpenSchedule,
                onOpenExams = onOpenExams,
                onOpenFood = onOpenFood,
                onOpenPayment = onOpenPayment,
                onOpenSecondClass = onOpenSecondClass,
                onOpenToolbox = onOpenToolbox
            )
        }
        model.nextExam?.let { exam ->
            item {
                NextExamCard(
                    exam = exam,
                    daysRemaining = model.nextExamDays,
                    onClick = onOpenExams
                )
            }
        }
        item {
            SectionTitle(
                title = "今日时间线",
                supportingText = "${model.todayCourses.size} 门课程",
                onClick = onOpenSchedule
            )
        }
        if (model.todayCourses.isEmpty()) {
            item {
                EmptyTodayCard(
                    isLoggedIn = isLoggedIn,
                    onOpenSchedule = onOpenSchedule,
                    onOpenLogin = onOpenLogin
                )
            }
        } else {
            itemsIndexed(
                model.todayCourses,
                key = { idx, it -> "${it.code}-${it.beginTime}-${it.classroom}-$idx" }
            ) { idx, course ->
                TodayCourseCard(
                    course = course,
                    isHighlighted = course == model.highlightedCourse,
                    isLast = idx == model.todayCourses.lastIndex
                )
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun TodayHeader(model: TodayCampusUiModel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "比斯兔 · ${model.weekLabel}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = model.dateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = model.greeting,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.width(12.dp))
        BiSiTuBadge(
            primary = MaterialTheme.colorScheme.primary,
            accent = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(50.dp)
        )
    }
}

@Composable
private fun HighlightedCourseCard(
    model: TodayCampusUiModel,
    onOpenSchedule: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val startColor = if (isDark) BiSiTuHeroStartDark else BiSiTuHeroStartLight
    val endColor = if (isDark) BiSiTuHeroEndDark else BiSiTuHeroEndLight
    val accentGlow = MaterialTheme.colorScheme.tertiary

    Surface(
        onClick = onOpenSchedule,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today-highlight-card"),
        shape = RoundedCornerShape(26.dp),
        color = Color.Transparent,
        tonalElevation = 4.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(startColor, endColor)))
        ) {
            // 几何装饰圆弧
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.height * 0.82f,
                    center = Offset(size.width * 0.94f, size.height * 0.12f)
                )
                drawCircle(
                    color = accentGlow.copy(alpha = 0.18f),
                    radius = size.height * 0.36f,
                    center = Offset(size.width * 0.82f, size.height * 0.95f)
                )
            }

            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = model.highlightedLabel,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "打开课表",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = model.highlightedCourse?.name ?: model.highlightedStatus,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (model.highlightedCourse != null) {
                    Spacer(Modifier.height(8.dp))
                    CourseMetaLine(
                        icon = Icons.Filled.AccessTime,
                        text = "${model.highlightedCourse.beginTime} - ${model.highlightedCourse.endTime}"
                    )
                    Spacer(Modifier.height(4.dp))
                    CourseMetaLine(
                        icon = Icons.Filled.LocationOn,
                        text = listOf(model.highlightedCourse.classroom, model.highlightedCourse.campus)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                    )
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { model.highlightedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = accentGlow,
                        trackColor = Color.White.copy(alpha = 0.22f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = model.highlightedStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "点击查看本周完整课表 ›",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseMetaLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = Color.White.copy(alpha = 0.88f)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickActions(
    onOpenSchedule: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenFood: () -> Unit,
    onOpenPayment: () -> Unit,
    onOpenSecondClass: () -> Unit,
    onOpenToolbox: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 第一行：2 张主打大卡（免微信高频刚需）
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryBentoCard(
                modifier = Modifier.weight(1f),
                title = "校园付款码",
                subtitle = "免微信秒出示",
                icon = Icons.Filled.QrCode2,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                iconBg = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                iconTint = MaterialTheme.colorScheme.secondary,
                onClick = onOpenPayment
            )
            PrimaryBentoCard(
                modifier = Modifier.weight(1f),
                title = "活动与二课",
                subtitle = "报名 · 查学分",
                icon = Icons.Filled.EventAvailable,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconBg = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                iconTint = MaterialTheme.colorScheme.tertiary,
                onClick = onOpenSecondClass
            )
        }
        // 第二行：4 个紧凑入口
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactToolTile(
                modifier = Modifier.weight(1f),
                label = "完整课表",
                icon = Icons.Filled.CalendarMonth,
                onClick = onOpenSchedule
            )
            CompactToolTile(
                modifier = Modifier.weight(1f),
                label = "考试安排",
                icon = Icons.AutoMirrored.Filled.Assignment,
                onClick = onOpenExams
            )
            CompactToolTile(
                modifier = Modifier.weight(1f),
                label = "今天吃啥",
                icon = Icons.Filled.Restaurant,
                onClick = onOpenFood
            )
            CompactToolTile(
                modifier = Modifier.weight(1f),
                label = "百宝箱",
                icon = Icons.Filled.Widgets,
                onClick = onOpenToolbox
            )
        }
    }
}

@Composable
private fun PrimaryBentoCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    iconBg: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = iconBg,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CompactToolTile(
    modifier: Modifier = Modifier,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NextExamCard(
    exam: Exam,
    daysRemaining: Long?,
    onClick: () -> Unit
) {
    val dateLine = remember(exam.examDate, exam.examTime) {
        when {
            exam.examTime.contains("年") || exam.examTime.contains(exam.examDate) -> exam.examTime
            exam.examTime.isBlank() -> exam.examDate
            else -> "${exam.examDate} · ${exam.examTime}"
        }
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiary
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = when (daysRemaining) {
                            0L -> "今天"
                            1L -> "明天"
                            else -> "${daysRemaining ?: "--"}天"
                        },
                        color = MaterialTheme.colorScheme.onTertiary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "倒计时",
                        color = MaterialTheme.colorScheme.onTertiary.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "下一场考试",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = exam.courseName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dateLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = "查看考试安排",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionTitle(
    title: String,
    supportingText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = supportingText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
        TextButton(onClick = onClick) {
            Text("全部课表 ›")
        }
    }
}

@Composable
private fun TodayCourseCard(
    modifier: Modifier = Modifier,
    course: Course,
    isHighlighted: Boolean,
    isLast: Boolean = false
) {
    val dotColor = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val lineColor = MaterialTheme.colorScheme.outlineVariant

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("today-course-${course.code}-${course.beginTime}"),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            modifier = Modifier
                .width(52.dp)
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = course.beginTime,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = course.endTime,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(
            modifier = Modifier
                .width(24.dp)
                .padding(top = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(if (isHighlighted) 11.dp else 8.dp)
                    .background(dotColor, CircleShape)
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(48.dp)
                        .background(lineColor)
                )
            }
        }
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isHighlighted) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                }
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(
                    text = course.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = listOf(course.classroom, course.teacher)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyTodayCard(
    isLoggedIn: Boolean,
    onOpenSchedule: () -> Unit,
    onOpenLogin: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.LocalCafe,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isLoggedIn) "今天没有课程" else "尚未登录教务账号",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isLoggedIn) "适合去图书馆自习、补实验报告或好好休息" else "登录后自动同步课表、考试、成绩与培养方案",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            if (isLoggedIn) {
                TextButton(onClick = onOpenSchedule) {
                    Text("查看本周课表")
                }
            } else {
                Button(onClick = onOpenLogin) {
                    Text("登录教务账号")
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun TodayCampusPagePreview() {
    IBistuTheme {
        TodayCampusContent(
            model = previewTodayCampusModel(),
            onOpenSchedule = {},
            onOpenExams = {},
            onOpenFood = {}
        )
    }
}

private fun previewTodayCampusModel() = TodayCampusUiModel(
    greeting = "晚上好",
    dateLabel = "12月21日 星期一",
    weekLabel = "第 16 周",
    todayCourses = listOf(
        previewCourse("高等数学", "08:00", "09:35", "教5-101"),
        previewCourse("线性代数A", "10:00", "11:35", "WLA-106")
    ),
    highlightedCourse = previewCourse("线性代数A", "10:00", "11:35", "WLA-106"),
    highlightedLabel = "下一节",
    highlightedStatus = "20 分钟后开始",
    highlightedProgress = 0.35f,
    nextExam = Exam(
        courseName = "思想道德与法治",
        examDate = "2027-01-05",
        examTime = "2027年01月05日 09:00-11:00",
        location = "沙河教学楼",
        seatNumber = "12",
        examType = "期末考试",
        campus = "沙河校区"
    ),
    nextExamDays = 15
)

private fun previewCourse(name: String, begin: String, end: String, classroom: String) = Course(
    name = name,
    code = name,
    credit = "2",
    teacher = "张老师",
    classroom = classroom,
    campus = "沙河校区",
    week = "1-16周",
    dayOfWeek = 1,
    beginSection = 1,
    endSection = 2,
    beginTime = begin,
    endTime = end
)
