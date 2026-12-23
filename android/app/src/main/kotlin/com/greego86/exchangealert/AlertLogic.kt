package com.greego86.exchangealert

import java.util.Calendar
import java.util.TimeZone

/**
 * 알림 판정 (iOS AlertTriggerGate·checkAlertThresholds, 서버 fcm-alert-logic.js와 같은 규칙).
 * 저장소 없이 순수 함수로 두어 단위 시험한다. 상태(active·signature)는 부르는 쪽이 저장한다.
 */
object AlertLogic {
    /** 기준선 부근 흔들림으로 알림이 반복되지 않도록, 이만큼 되돌아와야 다시 알림 가능 */
    const val REARM_MARGIN = 0.002
    const val SERVER_PUSH_WINDOW_MS = 30 * 60 * 1000L
    const val SPAM_GUARD_MS = 5 * 60 * 1000L

    data class GateState(val signature: String, val active: Boolean)

    fun signature(s: AlertSettings): String = "${s.thresholdType.raw}|${s.threshold}"

    /** (조건 충족, 해제) */
    fun evaluate(s: AlertSettings, rate: Double): Pair<Boolean, Boolean> {
        val t = s.threshold
        return when (s.thresholdType) {
            ThresholdType.UPPER -> (rate >= t) to (rate < t * (1 - REARM_MARGIN))
            ThresholdType.LOWER -> (rate <= t) to (rate > t * (1 + REARM_MARGIN))
            ThresholdType.BOTH3 -> band(t, 0.03, rate)
            ThresholdType.BOTH5 -> band(t, 0.05, rate)
        }
    }

    private fun band(t: Double, p: Double, rate: Double): Pair<Boolean, Boolean> {
        val upper = t * (1 + p); val lower = t * (1 - p)
        return (rate >= upper || rate <= lower) to (rate < upper * (1 - REARM_MARGIN) && rate > lower * (1 + REARM_MARGIN))
    }

    /** 처음 켤 때 넣는 기준값과 지금 환율의 거리. 달러면 10원쯤 */
    const val SUGGEST_MARGIN = 0.0075

    /**
     * 처음 켜거나 타입만 바꿀 때 넣어 줄 기준값. 지금 환율을 그대로 넣으면 이미 조건을 넘은 상태라 알림이 오지 않는다(2026-12-23).
     * 상한선은 조금 위, 하한선은 조금 아래, 변동은 지금 환율.
     */
    fun suggestedThreshold(rate: Double, type: ThresholdType): Double {
        val raw = when (type) {
            ThresholdType.UPPER -> rate * (1 + SUGGEST_MARGIN)
            ThresholdType.LOWER -> rate * (1 - SUGGEST_MARGIN)
            ThresholdType.BOTH3, ThresholdType.BOTH5 -> rate
        }
        val unit = if (rate >= 100) 1.0 else if (rate >= 10) 10.0 else 100.0
        return Math.round(raw * unit) / unit
    }

    /** 타입을 바꾼 설정. 기준값을 손대지 않았을 때만 새 타입에 맞는 값으로 바꾸고, 직접 넣은 값은 지킨다 */
    fun withType(s: AlertSettings, type: ThresholdType, rate: Double?): AlertSettings {
        val untouched = rate != null && s.threshold == suggestedThreshold(rate, s.thresholdType)
        return s.copy(thresholdType = type, threshold = if (untouched) suggestedThreshold(rate!!, type) else s.threshold)
    }

    /**
     * 조건을 처음 넘는 순간에만 true. 돌려준 새 상태를 저장한다.
     * 처음 확인(저장된 상태 없음)은 현재 상태만 기록하고 알리지 않는다 — 이미 넘은 사용자에게 몰리지 않게.
     */
    fun shouldFire(stored: GateState?, s: AlertSettings, rate: Double): Pair<Boolean, GateState> {
        val sig = signature(s)
        if (s.threshold <= 0 || rate <= 0) return false to (stored ?: GateState(sig, false))
        val (met, cleared) = evaluate(s, rate)
        if (stored == null) return false to GateState(sig, met)
        val wasActive = stored.signature == sig && stored.active
        if (wasActive) return false to (if (cleared) GateState(sig, false) else stored)
        return met to GateState(sig, met)
    }

    /** 알림 문구 (iOS와 같은 말). 조건이 아니면 null */
    fun message(s: AlertSettings, rate: Double, rateText: String, name: String): String? {
        val t = String.format("%.0f", s.threshold)
        return when (s.thresholdType) {
            ThresholdType.UPPER -> if (rate >= s.threshold) "💰 $name 매매기준율이 ${rateText}원으로 기준값(${t}원) 이상이 되었습니다!" else null
            ThresholdType.LOWER -> if (rate <= s.threshold) "💸 $name 매매기준율이 ${rateText}원으로 기준값(${t}원) 이하로 떨어졌습니다!" else null
            ThresholdType.BOTH3, ThresholdType.BOTH5 -> {
                val p = if (s.thresholdType == ThresholdType.BOTH3) 3 else 5
                when {
                    rate >= s.threshold * (1 + p / 100.0) -> "💰 $name 매매기준율이 ${rateText}원으로 기준값(${t}원)에서 $p% 상승했습니다!"
                    rate <= s.threshold * (1 - p / 100.0) -> "💸 $name 매매기준율이 ${rateText}원으로 기준값(${t}원)에서 $p% 하락했습니다!"
                    else -> null
                }
            }
        }
    }

    /** 화면 환율 색: 1=상승(빨강) -1=하락(파랑) 0=보통 (iOS ExchangeColorHelper) */
    fun trend(rate: Double, s: AlertSettings): Int = when (s.thresholdType) {
        ThresholdType.UPPER -> if (rate >= s.threshold) 1 else 0
        ThresholdType.LOWER -> if (rate <= s.threshold) -1 else 0
        ThresholdType.BOTH3, ThresholdType.BOTH5 -> {
            val p = if (s.thresholdType == ThresholdType.BOTH3) 0.03 else 0.05
            when { rate >= s.threshold * (1 + p) -> 1; rate <= s.threshold * (1 - p) -> -1; else -> 0 }
        }
    }
}

/** 시장 환율 스냅샷 (Firestore rates/live, UniRateAPI). iOS MarketSnapshot과 같은 쓸 수 있음 기준. */
data class MarketSnapshot(val rates: Map<String, Double>, val fetchedAt: Long) {
    /** 장중 30분, 외환시장이 닫힌 주말엔 72시간 이내만 쓴다 (서버 판정과 같음) */
    fun isUsable(now: Long = System.currentTimeMillis()): Boolean {
        if (rates["USD"] == null) return false
        val minutes = (now - fetchedAt) / 60000.0
        if (minutes < -5) return false
        return if (isFxMarketOpen(now)) minutes <= 30 else minutes <= 72 * 60
    }

    /** 고시 환율 위에 시장 환율을 덮는다. 살때·팔때는 ±1.8%로 계산하도록 비운다. */
    fun applied(notice: Map<CurrencyType, ExchangeRate>): Map<CurrencyType, ExchangeRate> =
        notice.mapValues { (c, r) ->
            val v = rates[c.dataCode]
            if (v != null && v > 0) r.copy(ttb = null, tts = null, dealBasR = fmt2(v)) else r
        }

    companion object {
        const val ATTRIBUTION = "Exchange Rates By UniRateAPI"
        const val ATTRIBUTION_URL = "https://unirateapi.com"

        /** 국제 외환시장: 일요일 21:00 ~ 금요일 22:00 (UTC) */
        fun isFxMarketOpen(now: Long): Boolean {
            val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = now }
            val hour = c.get(Calendar.HOUR_OF_DAY)
            return when (c.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SATURDAY -> false
                Calendar.SUNDAY -> hour >= 21
                Calendar.FRIDAY -> hour < 22
                else -> true
            }
        }
    }
}

/** 환차익 계산 (iOS InvestmentManager.calculateStats). 오늘·이번 달은 "yyyy.M.d." 문자열로 비교. */
data class InvestmentStats(
    val totalHoldingUsd: Double, val totalHoldingBuyKrw: Double, val unrealizedProfit: Double,
    val avgBuyRate: Double, val realizedToday: Double, val realizedMonth: Double,
) {
    val roi get() = if (totalHoldingBuyKrw > 0) unrealizedProfit / totalHoldingBuyKrw * 100 else 0.0

    companion object {
        fun of(list: List<FXInvestment>, currentRate: Double, today: String): InvestmentStats {
            val holdings = list.filter { it.status == InvestmentStatus.holding }
            val solds = list.filter { it.status == InvestmentStatus.sold }
            val usd = holdings.sumOf { it.usdAmount }
            val krw = holdings.sumOf { it.usdAmount * it.buyRate }
            fun realized(i: FXInvestment) = i.sellRate?.let { i.usdAmount * (it - i.buyRate) } ?: 0.0
            // "2026.1." 이 "2026.10.x"에도 맞지 않도록 연·월을 나눠 비교한다
            fun ym(d: String) = d.split(".").take(2)
            val month = ym(today)
            return InvestmentStats(
                usd, krw, usd * currentRate - krw, if (usd > 0) krw / usd else 0.0,
                solds.filter { it.sellDate == today }.sumOf(::realized),
                solds.filter { it.sellDate?.let(::ym) == month }.sumOf(::realized),
            )
        }
    }
}

/** 분할 매도 (iOS partialSell). 전량 이상이면 전체 매도. */
fun partialSell(list: List<FXInvestment>, id: String, amount: Double, sellRate: Double, sellDate: String): List<FXInvestment> {
    val i = list.indexOfFirst { it.id == id }
    if (amount <= 0 || i < 0) return list
    val orig = list[i]
    if (amount >= orig.usdAmount) return list.map { if (it.id == id) it.copy(status = InvestmentStatus.sold, sellRate = sellRate, sellDate = sellDate) else it }
    val sold = FXInvestment(
        date = orig.date, usdAmount = amount, buyRate = orig.buyRate, sellRate = sellRate, sellDate = sellDate,
        status = InvestmentStatus.sold, memo = if (orig.memo.isEmpty()) "(분할매도)" else "${orig.memo} (분할매도)",
    )
    return listOf(sold) + list.map { if (it.id == id) it.copy(usdAmount = it.usdAmount - amount) else it }
}
