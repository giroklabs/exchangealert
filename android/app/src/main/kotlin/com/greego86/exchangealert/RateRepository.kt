package com.greego86.exchangealert

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 공개 데이터 읽기 (iOS ExchangeRateManager·RateHistoryStore와 같은 주소).
 * - 고시 환율: data/exchange-rates.json (수출입은행, 영업일 1회, 서버가 GitHub에 올림)
 * - 일별 기록: data/fx-chart-history.json (차트·전일 대비)
 * 받은 원본은 캐시 폴더에 두고, 네트워크가 없으면 그것을 쓴다.
 */
class RateRepository(context: Context) {
    private val cacheDir = context.cacheDir

    data class Notice(val rates: Map<CurrencyType, ExchangeRate>, val noticeDate: String?, val fromCache: Boolean)

    suspend fun loadNotice(): Notice? = withContext(Dispatchers.IO) {
        val fresh = fetch(NOTICE_URL)
        val text = fresh ?: cached(NOTICE_FILE) ?: return@withContext null
        val rates = runCatching { ExchangeRate.parseFile(text) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return@withContext null
        if (fresh != null) save(NOTICE_FILE, fresh)
        Notice(rates, ExchangeRate.noticeDate(text), fresh == null)
    }

    /** 일별 기록. force가 아니면 캐시가 30분 안이면 그대로 쓴다. */
    suspend fun loadHistory(force: Boolean = false): RateHistory? = withContext(Dispatchers.IO) {
        val file = File(cacheDir, HISTORY_FILE)
        val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < 30 * 60_000
        if (!force && fresh) return@withContext cached(HISTORY_FILE)?.let(RateHistory::parse)
        val text = fetch(HISTORY_URL)
        if (text != null) RateHistory.parse(text)?.let { save(HISTORY_FILE, text); return@withContext it }
        cached(HISTORY_FILE)?.let(RateHistory::parse)
    }

    private fun cached(name: String): String? = File(cacheDir, name).takeIf { it.exists() }?.readText()
    private fun save(name: String, text: String) { runCatching { File(cacheDir, name).writeText(text) } }

    private fun fetch(url: String): String? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000; c.readTimeout = 15_000; c.useCaches = false
        c.setRequestProperty("Cache-Control", "no-cache")
        try { if (c.responseCode == 200) c.inputStream.bufferedReader().readText() else null } finally { c.disconnect() }
    }.getOrNull()

    companion object {
        private const val BASE = "https://raw.githubusercontent.com/giroklabs/exchangealert/main/data"
        const val NOTICE_URL = "$BASE/exchange-rates.json"
        const val HISTORY_URL = "$BASE/fx-chart-history.json"
        private const val NOTICE_FILE = "exchange-rates.json"
        private const val HISTORY_FILE = "fx-chart-history.json"

        fun todayKST(now: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Seoul") }.format(Date(now))
    }
}

/** fx-chart-history.json: dates[] 와 통화별 값 배열(null 가능). 통화 코드는 앱 코드(CNH). */
class RateHistory(val points: Map<String, List<Pair<String, Double>>>) {
    fun series(c: CurrencyType): List<Pair<String, Double>> = points[c.name] ?: points[c.dataCode] ?: emptyList()

    /** cutoff(yyyy-MM-dd) 보다 앞선 마지막 값 = 전일 고시 환율 */
    fun lastBefore(c: CurrencyType, cutoff: String): Double? = series(c).lastOrNull { it.first < cutoff }?.second

    companion object {
        fun parse(text: String): RateHistory? = runCatching {
            val o = JSONObject(text)
            val dates = o.getJSONArray("dates").let { a -> List(a.length()) { a.getString(it) } }
            val rates = o.getJSONObject("rates")
            val out = mutableMapOf<String, List<Pair<String, Double>>>()
            for (code in rates.keys()) {
                val a = rates.getJSONArray(code)
                out[code] = (0 until minOf(a.length(), dates.size)).mapNotNull { i ->
                    if (a.isNull(i)) null else a.optDouble(i).takeIf { it > 0 }?.let { dates[i] to it }
                }
            }
            RateHistory(out).takeIf { out.isNotEmpty() }
        }.getOrNull()
    }
}
