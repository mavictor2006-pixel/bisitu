package edu.bistu.cs4029.ibistu.common.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = BiSiTuTealDark,
    onPrimary = BiSiTuOnTealDark,
    primaryContainer = BiSiTuTealContainerDark,
    onPrimaryContainer = BiSiTuOnTealContainerDark,
    secondary = BiSiTuSkyDark,
    onSecondary = BiSiTuOnSkyDark,
    secondaryContainer = BiSiTuSkyContainerDark,
    onSecondaryContainer = BiSiTuOnSkyContainerDark,
    tertiary = BiSiTuApricotDark,
    onTertiary = BiSiTuOnApricotDark,
    tertiaryContainer = BiSiTuApricotContainerDark,
    onTertiaryContainer = BiSiTuOnApricotContainerDark,
    background = BiSiTuBgDark,
    onBackground = BiSiTuOnDark,
    surface = BiSiTuSurfaceDark,
    onSurface = BiSiTuOnDark,
    surfaceVariant = BiSiTuSurfaceCardDark,
    onSurfaceVariant = BiSiTuOnMutedDark,
    surfaceContainerLowest = BiSiTuBgDark,
    surfaceContainerLow = BiSiTuSurfaceLowDark,
    surfaceContainer = BiSiTuSurfaceCardDark,
    surfaceContainerHigh = BiSiTuSurfaceHighDark,
    surfaceContainerHighest = BiSiTuSurfaceHighestDark,
    outline = BiSiTuOutlineDark,
    outlineVariant = Color(0xFF1F2D3B)
)

private val LightColorScheme = lightColorScheme(
    primary = BiSiTuTealLight,
    onPrimary = BiSiTuOnTealLight,
    primaryContainer = BiSiTuTealContainerLight,
    onPrimaryContainer = BiSiTuOnTealContainerLight,
    secondary = BiSiTuSkyLight,
    onSecondary = BiSiTuOnSkyLight,
    secondaryContainer = BiSiTuSkyContainerLight,
    onSecondaryContainer = BiSiTuOnSkyContainerLight,
    tertiary = BiSiTuApricotLight,
    onTertiary = BiSiTuOnApricotLight,
    tertiaryContainer = BiSiTuApricotContainerLight,
    onTertiaryContainer = BiSiTuOnApricotContainerLight,
    background = BiSiTuBgLight,
    onBackground = BiSiTuOnLight,
    surface = BiSiTuSurfaceLight,
    onSurface = BiSiTuOnLight,
    surfaceVariant = BiSiTuSurfaceCardLight,
    onSurfaceVariant = BiSiTuOnMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = BiSiTuSurfaceLowLight,
    surfaceContainer = BiSiTuSurfaceCardLight,
    surfaceContainerHigh = BiSiTuSurfaceHighLight,
    surfaceContainerHighest = BiSiTuSurfaceHighestLight,
    outline = BiSiTuOutlineLight,
    outlineVariant = Color(0xFFD5E0EA)
)

@Composable
fun IBistuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // 默认关闭系统壁纸取色，让全机型保持「比斯兔」深海青 × 暖杏橙专属品牌识别
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
