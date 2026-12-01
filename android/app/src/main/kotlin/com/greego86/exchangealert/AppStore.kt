package com.greego86.exchangealert

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * 기기 저장 (iOS UserDefaults와 같은 키 이름). 바뀌는 즉시 apply로 쓰므로 앱이 갑자기 꺼져도 남는다.
 * 화면·알림 수신 서비스·백그라운드 작업이 같이 쓰므로 하나의 object로 둔다.
 */
object AppStore {
    private lateinit var prefs: SharedPreferences

    private val _alerts = MutableStateFlow<Map<CurrencyType, AlertSettings>>(emptyMap())
    val alerts: StateFlow<Map<CurrencyType, AlertSettings>> = _alerts.asStateFlow()

    private val _investments = MutableStateFlow<List<FXInvestment>>(emptyList())
    val investments: StateFlow<List<FXInvestment>> = _investments.asStateFlow()

    private val _history = MutableStateFlow<List<NotificationRecord>>(emptyList())
    val history: StateFlow<List<NotificationRecord>> = _history.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("app", Context.MODE_PRIVATE)
        _alerts.value = readAlerts()
        _investments.value = readList("fx-investments", FXInvestment::fromJson)
        _history.value = readList("NotificationHistory", NotificationRecord::fromJson).sortedByDescending { it.date }
    }

    // ── 알림 설정 (통화별) ──
    fun alertSettings(c: CurrencyType) = _alerts.value[c] ?: AlertSettings.DEFAULT
    fun hasAlertSettings(c: CurrencyType) = _alerts.value.containsKey(c)

    fun setAlert(c: CurrencyType, s: AlertSettings) {
        _alerts.value = _alerts.value + (c to s)
        val o = JSONObject(); _alerts.value.forEach { (k, v) -> o.put(k.name, v.toJson()) }
        prefs.edit().putString("CurrencyAlertSettings", o.toString()).apply()
    }

    private fun readAlerts(): Map<CurrencyType, AlertSettings> = runCatching {
        val o = JSONObject(prefs.getString("CurrencyAlertSettings", null) ?: return emptyMap())
        o.keys().asSequence().mapNotNull { k -> CurrencyType.from(k)?.let { it to AlertSettings.fromJson(o.getJSONObject(k)) } }.toMap()
    }.getOrDefault(emptyMap())

    // ── 환차익 기록 ──
    fun setInvestments(list: List<FXInvestment>) {
        _investments.value = list
        prefs.edit().putString("fx-investments", JSONArray(list.map { it.toJson() }).toString()).apply()
    }

    // ── 알림 내역 (최대 100개) ──
    fun addHistory(currency: String, message: String) {
        setHistory((listOf(NotificationRecord(date = System.currentTimeMillis(), currency = currency, message = message)) + _history.value).take(100))
    }

    fun setHistory(list: List<NotificationRecord>) {
        _history.value = list
        prefs.edit().putString("NotificationHistory", JSONArray(list.map { it.toJson() }).toString()).apply()
    }

    private fun <T> readList(key: String, parse: (JSONObject) -> T): List<T> = runCatching {
        val a = JSONArray(prefs.getString(key, null) ?: return emptyList())
        (0 until a.length()).mapNotNull { runCatching { parse(a.getJSONObject(it)) }.getOrNull() }
    }.getOrDefault(emptyList())

    // ── 알림 판정 상태 ──
    fun gateState(c: CurrencyType): AlertLogic.GateState? {
        val sig = prefs.getString("AlertTriggerState_${c.name}_sig", null) ?: return null
        return AlertLogic.GateState(sig, prefs.getBoolean("AlertTriggerState_${c.name}_active", false))
    }

    fun setGateState(c: CurrencyType, s: AlertLogic.GateState) {
        prefs.edit().putString("AlertTriggerState_${c.name}_sig", s.signature).putBoolean("AlertTriggerState_${c.name}_active", s.active).apply()
    }

    fun serverPushAt(c: String) = prefs.getLong("ServerPush_$c", 0)
    fun setServerPush(c: String, window: String?) {
        prefs.edit().putLong("ServerPush_$c", System.currentTimeMillis()).apply { window?.let { putString("ServerPushWindow_$c", it) } }.apply()
    }
    fun serverPushWindow(c: String) = prefs.getString("ServerPushWindow_$c", null)

    // ── 그 밖 ──
    var selectedCurrency: CurrencyType
        get() = CurrencyType.from(prefs.getString("selectedCurrency", null)) ?: CurrencyType.USD
        set(v) { prefs.edit().putString("selectedCurrency", v.name).apply() }

    var chartPeriod: String
        get() = prefs.getString("chartPeriod", "3개월")!!
        set(v) { prefs.edit().putString("chartPeriod", v).apply() }

    var fcmToken: String?
        get() = prefs.getString("FCMToken", null)
        set(v) {
            val prev = fcmToken
            prefs.edit().apply {
                if (prev != null && prev != v) putString("PreviousFCMToken", prev)
                putString("FCMToken", v)
            }.apply()
        }

    var previousFcmToken: String?
        get() = prefs.getString("PreviousFCMToken", null)
        set(v) { prefs.edit().putString("PreviousFCMToken", v).apply() }

    /** 알림 권한을 한 번 물어봤는지 (거절한 사용자에게 매번 묻지 않음) */
    var askedNotificationPermission: Boolean
        get() = prefs.getBoolean("askedNotificationPermission", false)
        set(v) { prefs.edit().putBoolean("askedNotificationPermission", v).apply() }
}
