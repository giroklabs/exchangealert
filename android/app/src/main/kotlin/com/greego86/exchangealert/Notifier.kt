package com.greego86.exchangealert

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/** 알림 띄우기 (iOS UNUserNotificationCenter). 채널 하나: 환율 알림 */
object Notifier {
    const val CHANNEL = "rate_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "환율 알림", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "목표 환율에 닿으면 알려 드립니다"
            })
        }
    }

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun show(context: Context, title: String, body: String) {
        ensureChannel(context)
        if (!canNotify(context)) return
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true).setContentIntent(open).build()
        runCatching { NotificationManagerCompat.from(context).notify(System.currentTimeMillis().toInt(), n) }
    }
}

/**
 * 기기 안 알림 판정 (iOS checkAlertThresholds). 화면 갱신과 백그라운드 작업이 같이 쓴다.
 * 조건을 처음 넘은 순간에만, 5분 안 반복 금지, 서버 푸시를 30분 안에 받았으면 생략.
 */
object AlertChecker {
    fun check(context: Context, rates: Map<CurrencyType, ExchangeRate>) {
        for ((c, s) in AppStore.alerts.value) {
            if (!s.isEnabled) continue
            val rate = rates[c] ?: continue
            val value = rate.value ?: continue
            val now = System.currentTimeMillis()
            if (s.lastNotificationTime != null && now - s.lastNotificationTime < AlertLogic.SPAM_GUARD_MS) continue
            val (fire, state) = AlertLogic.shouldFire(AppStore.gateState(c), s, value)
            AppStore.setGateState(c, state)
            if (!fire) continue
            if (now - AppStore.serverPushAt(c.name) < AlertLogic.SERVER_PUSH_WINDOW_MS) continue
            val msg = AlertLogic.message(s, value, rate.dealBasR ?: fmt2(value), rate.curNm ?: c.displayName) ?: continue
            Notifier.show(context, "💱 환율 알림", msg)
            AppStore.setAlert(c, s.copy(lastNotificationTime = now))
            AppStore.addHistory(c.name, msg)
        }
    }
}

/** 서버 푸시 받기 (iOS AppDelegate didReceiveRemoteNotification). */
class PushService : FirebaseMessagingService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        AppStore.init(this)
        AppStore.fcmToken = token
        scope.launch { Cloud.syncAlerts(applicationContext) }
    }

    /** 앱이 앞에 있을 때와, data만 온 경우 여기로 온다. 알림이 있는 메시지는 앱이 뒤에 있으면 시스템이 띄운다. */
    override fun onMessageReceived(message: RemoteMessage) {
        AppStore.init(this)
        val data = message.data
        val title = message.notification?.title.orEmpty()
        val body = message.notification?.body.orEmpty()
        if (data["type"] == "threshold_alert") {
            val c = data["currency"].orEmpty()
            val window = data["pushWindow"]
            // 같은 푸시가 여러 경로로 들어와도 내역엔 한 번만
            if (window == null || window != AppStore.serverPushWindow(c)) {
                AppStore.addHistory(c, listOf(title, body).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { "$c 목표 환율 알림" })
            }
            AppStore.setServerPush(c, window)
        }
        if (title.isNotEmpty() || body.isNotEmpty()) Notifier.show(this, title, body)
    }
}

/** 앱을 안 열어도 15분마다 고시·시장 환율을 보고 기기 안 알림을 판정한다 (iOS 백그라운드 새로고침). */
class AlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        AppStore.init(applicationContext)
        if (AppStore.alerts.value.values.none { it.isEnabled }) return Result.success()
        val notice = RateRepository(applicationContext).loadNotice() ?: return Result.success()
        val market = Cloud.fetchMarket(applicationContext)?.takeIf { it.isUsable() }
        AlertChecker.check(applicationContext, market?.applied(notice.rates) ?: notice.rates)
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("rate-alerts", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
