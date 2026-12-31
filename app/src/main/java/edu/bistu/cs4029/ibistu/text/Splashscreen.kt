package edu.bistu.cs4029.ibistu.text

import android.database.Cursor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** 淡出动画时长（毫秒）。 */
private const val FADE_OUT_DURATION = 400

/**
 * 「比斯兔 BiSiTu」原创开屏语录页：
 * 深海青柔光背景 + 极简几何双耳兔徽章 + 暖杏橙大引号 + 轻触任意处跳过。
 */
@Composable
fun SplashScreen(onTimeout: () -> Unit, onFadeStart: () -> Unit = {}) {
    val context = LocalContext.current
    var displayText by remember { mutableStateOf("") }
    var displayAuthor by remember { mutableStateOf("") }
    var fadingOut by remember { mutableStateOf(false) }

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val bg = MaterialTheme.colorScheme.background

    val alpha by animateFloatAsState(
        targetValue = if (fadingOut) 0f else 1f,
        animationSpec = tween(FADE_OUT_DURATION),
        label = "greeting-fade-out"
    )

    fun startExit() {
        if (!fadingOut) {
            fadingOut = true
            onFadeStart()
        }
    }

    LaunchedEffect(Unit) {
        loadSplashItems(context).randomOrNull()?.let { (content, author) ->
            displayText = content
            displayAuthor = author
        }
        delay(2000.milliseconds)
        startExit()
    }

    LaunchedEffect(fadingOut) {
        if (fadingOut) {
            delay(FADE_OUT_DURATION.milliseconds)
            onTimeout()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .alpha(alpha)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { startExit() }
    ) {
        // 柔光径向渐变氛围层
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.16f),
                    radius = size.minDimension * 0.85f
                ),
                radius = size.minDimension * 0.85f,
                center = Offset(size.width * 0.85f, size.height * 0.16f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tertiary.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.12f, size.height * 0.84f),
                    radius = size.minDimension * 0.72f
                ),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width * 0.12f, size.height * 0.84f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.Start
        ) {
            // 顶部品牌徽章
            Row(verticalAlignment = Alignment.CenterVertically) {
                BiSiTuBadge(
                    primary = primary,
                    accent = tertiary,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "比斯兔 · BiSiTu",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = primary
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // 暖杏橙编辑风大引号
            Text(
                text = "“",
                fontSize = 68.sp,
                lineHeight = 52.sp,
                fontWeight = FontWeight.Black,
                color = tertiary.copy(alpha = 0.9f)
            )
            Spacer(Modifier.height(4.dp))

            // 创意语录正文
            Text(
                text = displayText,
                style = MaterialTheme.typography.headlineMedium,
                lineHeight = 38.sp,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )

            // 署名与强调短横线
            if (displayAuthor.isNotBlank()) {
                Spacer(Modifier.height(22.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(3.dp)
                            .background(tertiary, RoundedCornerShape(2.dp))
                    )
                    Text(
                        text = displayAuthor,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.45f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "北京信息科技大学 · 校园助手",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
                Text(
                    text = "轻触跳过 ›",
                    style = MaterialTheme.typography.labelMedium,
                    color = primary.copy(alpha = 0.85f)
                )
            }
        }
    }
}

/** 极简几何双耳兔徽章，供开屏页与首页共享。 */
@Composable
fun BiSiTuBadge(
    primary: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // 圆润底盘
        drawRoundRect(
            color = primary.copy(alpha = 0.16f),
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(w * 0.34f, w * 0.34f)
        )
        // 左兔耳
        rotate(degrees = -12f, pivot = Offset(w * 0.36f, h * 0.42f)) {
            drawRoundRect(
                color = primary,
                topLeft = Offset(w * 0.28f, h * 0.14f),
                size = Size(w * 0.16f, h * 0.38f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
        }
        // 右兔耳
        rotate(degrees = 14f, pivot = Offset(w * 0.64f, h * 0.42f)) {
            drawRoundRect(
                color = accent,
                topLeft = Offset(w * 0.56f, h * 0.16f),
                size = Size(w * 0.16f, h * 0.36f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
            )
        }
        // 圆脸
        drawCircle(
            color = primary,
            radius = w * 0.22f,
            center = Offset(w * 0.50f, h * 0.62f)
        )
        // 小眼睛
        drawCircle(
            color = Color.White,
            radius = w * 0.036f,
            center = Offset(w * 0.43f, h * 0.60f)
        )
        drawCircle(
            color = Color.White,
            radius = w * 0.036f,
            center = Offset(w * 0.57f, h * 0.60f)
        )
    }
}

/** 优先查询 ContentProvider，不可用时直接读取 XML 配置。 */
private fun loadSplashItems(context: android.content.Context): List<Pair<String, String>> {
    val cursor: Cursor? = try {
        context.contentResolver.query(
            SplashProvider.CONTENT_URI,
            arrayOf(SplashProvider.COL_CONTENT, SplashProvider.COL_AUTHOR),
            null,
            null,
            null
        )
    } catch (_: Exception) {
        null
    }

    return cursor?.use { result ->
        val contentIndex = result.getColumnIndex(SplashProvider.COL_CONTENT)
        val authorIndex = result.getColumnIndex(SplashProvider.COL_AUTHOR)
        buildList {
            while (result.moveToNext()) {
                val content = if (contentIndex >= 0) result.getString(contentIndex) else ""
                val author = if (authorIndex >= 0) result.getString(authorIndex) else ""
                add(content to author)
            }
        }
    } ?: SplashConfig.load(context)
}
