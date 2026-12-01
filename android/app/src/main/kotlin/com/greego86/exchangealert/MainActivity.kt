package com.greego86.exchangealert

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.greego86.exchangealert.ui.theme.AppTheme

/** 화면 이동은 단순한 상태 하나로(홈 → 설정 → 광고 제거). 화면이 늘면 Navigation3로 바꾼다. */
enum class Route { Home, Settings, Paywall }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ProStore.start(this)
        Ads.startIfNeeded(this)
        handleIntent(intent)
        setContent {
            AppTheme {
                var route by remember { mutableStateOf(Route.Home) }
                when (route) {
                    Route.Home -> HomeScreen(onSettings = { route = Route.Settings })
                    Route.Settings -> SettingsScreen(onBack = { route = Route.Home }, onRemoveAds = { route = Route.Paywall })
                    Route.Paywall -> PaywallScreen(onClose = { route = Route.Settings })
                }
            }
        }
    }

    // "다른 앱으로 열기"·공유로 들어온 파일 (launchMode=singleTask라 앱이 떠 있으면 여기로 옴)
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handleIntent(intent) }
    private fun handleIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        // TODO: 받은 파일 처리(iOS onOpenURL과 같은 일). content:// 는 contentResolver.openInputStream(uri)로 읽는다.
    }
}
