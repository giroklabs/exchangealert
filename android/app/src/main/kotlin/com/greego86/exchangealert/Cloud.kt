package com.greego86.exchangealert

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.tasks.await

private const val TAG = "Cloud"

/**
 * Firebase (iOS와 같은 프로젝트 exchange-alert-91b92).
 * - 익명 로그인 → Firestore rates/live(시장 환율) 읽기, alerts/{토큰}_{통화} 쓰기 (보안 규칙이 로그인을 요구)
 * - FCM 토큰으로 서버(send-fcm-alerts.js)가 목표 환율 푸시를 보낸다. 서버는 안드로이드 토큰에도 그대로 보낸다.
 * google-services.json이 없으면(빌드에 Firebase가 안 들어감) 모든 함수가 조용히 아무것도 안 한다.
 */
object Cloud {
    fun isAvailable(context: Context): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    private suspend fun signIn(): Boolean = runCatching {
        val auth = FirebaseAuth.getInstance()
        if (auth.currentUser == null) auth.signInAnonymously().await()
        auth.currentUser != null
    }.onFailure { Log.w(TAG, "익명 로그인 실패: ${it.message}") }.getOrDefault(false)

    suspend fun fetchMarket(context: Context): MarketSnapshot? {
        if (!isAvailable(context) || !signIn()) return null
        return runCatching {
            val doc = FirebaseFirestore.getInstance().collection("rates").document("live").get().await()
            val raw = doc.get("rates") as? Map<*, *> ?: return null
            val at = (doc.get("fetchedAt") as? Timestamp)?.toDate()?.time ?: return null
            val rates = raw.mapNotNull { (k, v) -> (k as? String)?.let { key -> (v as? Number)?.toDouble()?.let { key to it } } }.toMap()
            MarketSnapshot(rates, at).takeIf { rates.isNotEmpty() }
        }.onFailure { Log.i(TAG, "시장 환율 읽기 실패: ${it.message}") }.getOrNull()
    }

    suspend fun refreshToken(context: Context): String? {
        if (!isAvailable(context)) return null
        return runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()?.also { AppStore.fcmToken = it }
    }

    /**
     * 알림 설정을 서버에 맞춘다 (iOS syncSettingsToCloud와 같은 문서 모양 — 보안 규칙 validAlert 통과).
     * 켜진 통화는 merge로 쓰고(서버의 발송 상태 필드 보존), 꺼진 통화는 지운다. 이전 토큰 문서도 정리.
     */
    suspend fun syncAlerts(context: Context) {
        if (!isAvailable(context)) return
        val token = AppStore.fcmToken ?: refreshToken(context) ?: run { Log.w(TAG, "FCM 토큰 없음 — 알림 동기화 건너뜀"); return }
        if (!signIn()) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        val batch = db.batch()
        val alerts = AppStore.alerts.value
        for ((c, s) in alerts) {
            val ref = db.collection("alerts").document("${token}_${c.name}")
            if (s.isEnabled && s.threshold > 0) {
                batch.set(ref, mapOf(
                    "token" to token, "currency" to c.name, "threshold" to s.threshold,
                    "thresholdType" to s.thresholdType.raw, "isEnabled" to true,
                    "updatedAt" to FieldValue.serverTimestamp(), "uid" to uid,
                ), SetOptions.merge())
            } else batch.delete(ref)
        }
        val prev = AppStore.previousFcmToken
        if (prev != null && prev != token) alerts.keys.forEach { batch.delete(db.collection("alerts").document("${prev}_${it.name}")) }
        runCatching { batch.commit().await() }
            .onSuccess {
                if (prev != null) AppStore.previousFcmToken = null
                Log.i(TAG, "알림 동기화 완료: 켜짐 ${alerts.count { it.value.isEnabled }}개")
            }
            .onFailure { Log.w(TAG, "알림 동기화 실패: ${it.message}") }
    }
}
