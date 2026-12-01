package com.greego86.exchangealert

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * 화면 전체를 덮는 Dialog(신구대조표·문서 이력·여러 문서 변환·결제) 안에서 부른다.
 * Dialog는 자기 창을 따로 가져서 상태 표시줄 아이콘 색을 앱 화면에서 물려받지 않는다.
 * 밝은 화면에서는 아이콘을 어둡게, 다크 모드에서는 밝게 맞춘다.
 */
@Composable
fun FullScreenDialogSystemBars() {
    val view = LocalView.current
    val dark = isSystemInDarkTheme()
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
