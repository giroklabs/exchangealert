package com.greego86.exchangealert

import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.util.Locale
import java.util.UUID

// iOS Models/ExchangeRate.swift · Investment.swift 와 같은 자료. 저장 키·값 문자열도 iOS·서버와 맞춘다.

/** 수출입은행 고시 환율 한 줄 (data/exchange-rates.json). 시장 환율을 덮으면 ttb·tts는 비운다. */
data class ExchangeRate(
    val curUnit: String,
    val curNm: String?,
    val ttb: String?,
    val tts: String?,
    val dealBasR: String?,
) {
    /** 매매기준율 숫자 (쉼표 제거) */
    val value: Double? get() = dealBasR?.replace(",", "")?.toDoubleOrNull()

    fun toJson(): JSONObject = JSONObject().apply {
        put("cur_unit", curUnit); curNm?.let { put("cur_nm", it) }
        ttb?.let { put("ttb", it) }; tts?.let { put("tts", it) }; dealBasR?.let { put("deal_bas_r", it) }
    }

    companion object {
        /** 데이터 코드 → 앱 코드: CNY→CNH, JPY(100)→JPY, IDR(100)→IDR */
        fun appCode(dataCode: String): String = when (dataCode) {
            "CNY" -> "CNH"
            "JPY(100)" -> "JPY"
            "IDR(100)" -> "IDR"
            else -> dataCode
        }

        fun fromJson(o: JSONObject): ExchangeRate? {
            val unit = o.optString("cur_unit").takeIf { it.isNotEmpty() && it != "META" } ?: return null
            fun s(k: String) = if (o.has(k) && !o.isNull(k)) o.optString(k) else null
            return ExchangeRate(appCode(unit), s("cur_nm"), s("ttb"), s("tts"), s("deal_bas_r"))
        }

        /** 환율 파일 전체 → 통화별 표. 앱이 모르는 통화는 뺀다. */
        fun parseFile(text: String): Map<CurrencyType, ExchangeRate> {
            val arr = JSONArray(text)
            val out = linkedMapOf<CurrencyType, ExchangeRate>()
            for (i in 0 until arr.length()) {
                val rate = fromJson(arr.optJSONObject(i) ?: continue) ?: continue
                CurrencyType.from(rate.curUnit)?.let { out[it] = rate }
            }
            return out
        }

        /** META 항목의 rate_date(yyyy-MM-dd). 없으면 null */
        fun noticeDate(text: String): String? {
            val arr = runCatching { JSONArray(text) }.getOrNull() ?: return null
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("cur_unit") == "META") return o.optString("rate_date").takeIf { it.length == 10 }
            }
            return null
        }
    }
}

enum class ThresholdType(val raw: String, val description: String) {
    UPPER("상한선", "기준값 이상일 때 알림"),
    LOWER("하한선", "기준값 이하일 때 알림"),
    BOTH3("3% 변동", "기준값에서 3% 벗어날 때 알림"),
    BOTH5("5% 변동", "기준값에서 5% 벗어날 때 알림");

    companion object { fun from(raw: String?) = entries.firstOrNull { it.raw == raw } ?: UPPER }
}

data class AlertSettings(
    val isEnabled: Boolean = false,
    val threshold: Double = 1400.0,
    val thresholdType: ThresholdType = ThresholdType.UPPER,
    val lastNotificationTime: Long? = null,
) {
    fun toJson() = JSONObject().apply {
        put("isEnabled", isEnabled); put("threshold", threshold); put("thresholdType", thresholdType.raw)
        lastNotificationTime?.let { put("lastNotificationTime", it) }
    }

    companion object {
        val DEFAULT = AlertSettings()
        fun fromJson(o: JSONObject) = AlertSettings(
            o.optBoolean("isEnabled"), o.optDouble("threshold", 1400.0), ThresholdType.from(o.optString("thresholdType")),
            if (o.has("lastNotificationTime")) o.optLong("lastNotificationTime") else null,
        )
    }
}

enum class CurrencyType(val displayName: String, val symbol: String) {
    USD("미국달러", "$"), EUR("유로", "€"), GBP("영국파운드", "£"), JPY("일본엔", "¥"), CNH("중국위안", "元"),
    HKD("홍콩달러", "HK$"), THB("태국바트", "฿"), SGD("싱가포르달러", "S$"), MYR("말레이시아링기트", "RM"),
    IDR("인도네시아루피아", "Rp"), CHF("스위스프랑", "CHF"), CAD("캐나다달러", "C$"), AUD("호주달러", "A$"),
    NZD("뉴질랜드달러", "NZ$"), NOK("노르웨이크로네", "kr"), SEK("스웨덴크로나", "kr"), DKK("덴마크크로네", "kr"),
    AED("아랍에미리트디르함", "د.إ"), BHD("바레인디나르", ".د.ب"), BND("브루나이달러", "B$"),
    KWD("쿠웨이트디나르", "د.ك"), SAR("사우디리얄", "﷼");

    /** 100단위로 고시되는 통화 (엔화·루피아) */
    val quoteUnitLabel: String?
        get() = when (this) { JPY -> "100엔당"; IDR -> "100루피아당"; else -> null }

    /** 시장 환율·차트 데이터의 통화 코드 (위안화만 CNY) */
    val dataCode: String get() = if (this == CNH) "CNY" else name

    companion object { fun from(code: String?) = entries.firstOrNull { it.name == code } }
}

data class DailyChange(val changeValue: Double, val changePercent: Double) {
    val isPositive get() = changeValue >= 0
    val text: String
        get() {
            val sign = if (isPositive) "+" else ""
            return "$sign${fmt2(changeValue)} ($sign${fmt2(changePercent)}%)"
        }
}

enum class InvestmentStatus { holding, sold }

/** 환차익 계산기 기록 (달러만). 날짜는 iOS와 같은 "yyyy.M.d." 문자열 */
data class FXInvestment(
    val id: String = UUID.randomUUID().toString(),
    val date: String,
    val usdAmount: Double,
    val buyRate: Double,
    val sellRate: Double? = null,
    val sellDate: String? = null,
    val status: InvestmentStatus = InvestmentStatus.holding,
    val memo: String = "",
) {
    fun toJson() = JSONObject().apply {
        put("id", id); put("date", date); put("usdAmount", usdAmount); put("buyRate", buyRate)
        sellRate?.let { put("sellRate", it) }; sellDate?.let { put("sellDate", it) }
        put("status", status.name); put("memo", memo)
    }

    companion object {
        fun fromJson(o: JSONObject) = FXInvestment(
            o.optString("id").ifEmpty { UUID.randomUUID().toString() }, o.optString("date"), o.optDouble("usdAmount", 0.0),
            o.optDouble("buyRate", 0.0), if (o.has("sellRate")) o.optDouble("sellRate") else null,
            if (o.has("sellDate")) o.optString("sellDate") else null,
            if (o.optString("status") == "sold") InvestmentStatus.sold else InvestmentStatus.holding, o.optString("memo"),
        )
    }
}

data class NotificationRecord(val id: String = UUID.randomUUID().toString(), val date: Long, val currency: String, val message: String) {
    fun toJson() = JSONObject().apply { put("id", id); put("date", date); put("currency", currency); put("message", message) }
    companion object {
        fun fromJson(o: JSONObject) = NotificationRecord(o.optString("id"), o.optLong("date"), o.optString("currency"), o.optString("message"))
    }
}

// ── 숫자 표시 ──
fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)
fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)

/** 1,234.56 */
fun grouped2(v: Double): String = DecimalFormat("#,##0.00").format(v)

/** 1,234원 */
fun won(v: Double): String = DecimalFormat("#,##0").format(Math.round(v)) + "원"

/** $150.75 (센트까지, 끝자리 0은 생략) */
fun usdText(v: Double): String = "$" + DecimalFormat("#,##0.##").format(v)

/** 천 단위 쉼표·공백을 허용하고 0 이하·숫자 아님은 거부 */
fun parsePositive(text: String): Double? {
    val v = text.replace(",", "").trim().toDoubleOrNull() ?: return null
    return if (v.isFinite() && v > 0) v else null
}
