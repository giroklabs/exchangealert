package com.greego86.exchangealert

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import java.util.concurrent.atomic.AtomicBoolean

/** 광고 정책: 무료 사용자에게만 화면 아래 배너 하나 (iOS AdPolicy와 같음) */
object Ads {
    private val started = AtomicBoolean(false)

    /** 무료 사용자일 때만 광고 SDK를 켠다 (프로는 광고 SDK를 아예 시작하지 않음) */
    fun startIfNeeded(context: Context) {
        if (ProStore.isPro.value || !started.compareAndSet(false, true)) return
        Thread { MobileAds.initialize(context.applicationContext) {} }.start()
    }
}

/**
 * 화면 아래 적응형 배너. 광고 ID는 빌드 설정(BuildConfig.ADMOB_BANNER_ID)에서 온다:
 * 개발 빌드는 Google 공식 테스트 ID, 출시 빌드는 gradle.properties의 실제 ID.
 */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    // 광고 보기(AdView)는 처음 만들 때 웹 엔진을 띄우느라 수백 ms~수 초 걸린다.
    // 화면이 먼저 그려진 뒤에 만들어 앱 시작·문서 열기를 막지 않는다.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        delay(1200)
        ready = true
    }
    if (ready) BannerView(modifier)
}

@Composable
private fun BannerView(modifier: Modifier) {
    val context = LocalContext.current
    val widthDp = LocalConfiguration.current.screenWidthDp
    val adView = remember(widthDp) {
        Ads.startIfNeeded(context)
        AdView(context).apply {
            adUnitId = BuildConfig.ADMOB_BANNER_ID
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp))
            adListener = object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) { Log.w("Ads", "banner failed: ${error.message}") }
            }
            loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(adView) { onDispose { adView.destroy() } }
    AndroidView(factory = { adView }, modifier = modifier.fillMaxWidth().navigationBarsPadding())
}
