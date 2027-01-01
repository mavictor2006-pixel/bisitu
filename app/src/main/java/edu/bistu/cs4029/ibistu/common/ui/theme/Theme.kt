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
    primary = BistuTealDark,
    onPrimary = BistuOnTealDark,
    primaryContainer = BistuTealContainerDark,
    onPrimaryContainer = BistuOnTealContainerDark,
    secondary = BistuSkyDark,
    onSecondary = BistuOnSkyDark,
    secondaryContainer = BistuSkyContainerDark,
    onSecondaryContainer = BistuOnSkyContainerDark,
    tertiary = BistuApricotDark,
    onTertiary = BistuOnApricotDark,
    tertiaryContainer = BistuApricotContainerDark,
    onTertiaryContainer = BistuOnApricotContainerDark,
    background = BistuBgDark,
    onBackground = BistuOnDark,
    surface = BistuSurfaceDark,
    onSurface = BistuOnDark,
    surfaceVariant = BistuSurfaceCardDark,
    onSurfaceVariant = BistuOnMutedDark,
    surfaceContainerLowest = BistuBgDark,
    surfaceContainerLow = BistuSurfaceLowDark,
    surfaceContainer = BistuSurfaceCardDark,
    surfaceContainerHigh = BistuSurfaceHighDark,
    surfaceContainerHighest = BistuSurfaceHighestDark,
    outline = BistuOutlineDark,
    outlineVariant = Color(0xFF1F2D3B)
)

private val LightColorScheme = lightColorScheme(
    primary = BistuTealLight,
    onPrimary = BistuOnTealLight,
    primaryContainer = BistuTealContainerLight,
    onPrimaryContainer = BistuOnTealContainerLight,
    secondary = BistuSkyLight,
    onSecondary = BistuOnSkyLight,
    secondaryContainer = BistuSkyContainerLight,
    onSecondaryContainer = BistuOnSkyContainerLight,
    tertiary = BistuApricotLight,
    onTertiary = BistuOnApricotLight,
    tertiaryContainer = BistuApricotContainerLight,
    onTertiaryContainer = BistuOnApricotContainerLight,
    background = BistuBgLight,
    onBackground = BistuOnLight,
    surface = BistuSurfaceLight,
    onSurface = BistuOnLight,
    surfaceVariant = BistuSurfaceCardLight,
    onSurfaceVariant = BistuOnMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = BistuSurfaceLowLight,
    surfaceContainer = BistuSurfaceCardLight,
    surfaceContainerHigh = BistuSurfaceHighLight,
    surfaceContainerHighest = BistuSurfaceHighestLight,
    outline = BistuOutlineLight,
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
