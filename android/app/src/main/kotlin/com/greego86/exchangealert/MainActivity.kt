package com.greego86.exchangealert

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.greego86.exchangealert.ui.theme.AppTheme
import kotlinx.coroutines.launch

/** iOS는 시트로 띄우는 화면들(계산기·알림 센터·설정·프로)을 아래에서 올라오는 전체 화면으로 */
enum class Route { Home, Calculator, Notifications, Settings, Pro }

class MainActivity : ComponentActivity() {
    private val vm: ExchangeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 개발 확인용: adb shell am start -n …/.MainActivity -e forcePro true
        intent?.getStringExtra("forcePro")?.let { ProStore.debugOverride = it == "true" }
        ProStore.start(this)
        Ads.startIfNeeded(this)
        // 화면이 보이는 동안만 2분마다 새로 받는다. 돌아올 때는 결제 상태도 다시 확인(환불·다른 기기 구매).
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) { vm.startAutoRefresh(); ProStore.refresh() }
            override fun onStop(owner: LifecycleOwner) { vm.stopAutoRefresh() }
        })
        // 알림 동기화 (토큰·익명 로그인이 준비되면 서버 문서에 반영)
        lifecycleScope.launch { Cloud.syncAlerts(applicationContext) }
        setContent {
            AppTheme {
                var stack by rememberSaveable { mutableStateOf(listOf(Route.Home.name)) }
                val route = Route.valueOf(stack.last())
                fun go(r: Route) { stack = stack + r.name }
                fun back() { if (stack.size > 1) stack = stack.dropLast(1) }
                BackHandler(enabled = stack.size > 1) { back() }
                val state by vm.state.collectAsState()
                AnimatedContent(route, transitionSpec = {
                    if (targetState.ordinal > initialState.ordinal) (slideInVertically { it / 6 } + fadeIn()) togetherWith fadeOut()
                    else fadeIn() togetherWith (slideOutVertically { it / 6 } + fadeOut())
                }, label = "route") { r ->
                    when (r) {
                        Route.Home -> HomeScreen(vm, { go(Route.Calculator) }, { go(Route.Notifications) }, { go(Route.Settings) }, { go(Route.Pro) })
                        Route.Calculator -> CalculatorScreen(state.rates[CurrencyType.USD]?.value ?: 0.0, ::back)
                        Route.Notifications -> NotificationCenterScreen(::back)
                        Route.Settings -> SettingsScreen(::back) { go(Route.Pro) }
                        Route.Pro -> ProScreen(::back)
                    }
                }
            }
        }
    }
}
