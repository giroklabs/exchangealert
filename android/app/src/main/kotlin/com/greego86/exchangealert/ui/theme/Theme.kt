package com.greego86.exchangealert.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

/**
 * iOS 앱과 같은 색: 기본 색은 iOS AppTheme.primary와 같은 값(new 스크립트가 넣음),
 * 배경은 iOS의 회색 묶음 배경(systemGroupedBackground) 위에 흰 카드.
 */
val Brand = Color(0xFFFFCC00)
private val BrandDark = Color(0xFFFFD60A)

private val LightColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFFE5E5FA),
    onPrimaryContainer = Color(0xFF1E1D5C),
    secondary = Color(0xFF8E8E93),
    secondaryContainer = Color(0xFFE5E5FA),
    onSecondaryContainer = Color(0xFF1E1D5C),
    background = Color(0xFFF2F2F7),          // systemGroupedBackground
    onBackground = Color(0xFF000000),
    surface = Color(0xFFF2F2F7),
    onSurface = Color(0xFF000000),
    surfaceContainer = Color(0xFFFFFFFF),    // 카드 (secondarySystemGroupedBackground)
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE5E5EA),
    surfaceVariant = Color(0xFFE9E9EE),      // 검색창·한 줄 메뉴 (secondarySystemBackground 느낌)
    onSurfaceVariant = Color(0xFF6C6C70),    // secondaryLabel
    outlineVariant = Color(0xFFD1D1D6),
)

private val DarkColors = darkColorScheme(
    primary = BrandDark,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF2E2D6B),
    onPrimaryContainer = Color(0xFFE5E5FA),
    secondary = Color(0xFF8E8E93),
    secondaryContainer = Color(0xFF2E2D6B),
    onSecondaryContainer = Color(0xFFE5E5FA),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF1C1C1E),
    surfaceContainerHighest = Color(0xFF2C2C2E),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF98989F),
    outlineVariant = Color(0xFF38383A),
)

@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkColors else LightColors
    // Surface 없이 그리는 글씨도 다크 모드에서 흰색이 되도록 기본 글씨 색을 정한다
    MaterialTheme(colorScheme = colors, typography = Typography) {
        CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
    }
}
