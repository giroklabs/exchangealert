package com.greego86.exchangealert

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 홈 화면 위젯 (iOS ExchangeRateWidget 작은 크기, 프로 전용).
 * 앱에서 고른 통화를 보여준다. 시스템이 30분마다 부르고, 앱이 환율을 새로 받거나 프로가 바뀌면 바로 갱신한다.
 */
class RateWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { render(context, manager, ids) } finally { pending.finish() }
        }
    }

    companion object {
        /** 추이선 그림 (iOS 위젯 Sparkline처럼 선 + 아래로 옅은 채움) */
        private fun sparkline(values: List<Double>, color: Int): android.graphics.Bitmap {
            val w = 600; val h = 220; val pad = 8f
            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val cv = android.graphics.Canvas(bmp)
            val lo = values.min(); val hi = values.max(); val span = (hi - lo).takeIf { it > 0 } ?: 1.0
            fun x(i: Int) = pad + (w - 2 * pad) * i / (values.size - 1)
            fun y(v: Double) = (pad + (h - 2 * pad) * (1 - (v - lo) / span)).toFloat()
            val line = android.graphics.Path(); val area = android.graphics.Path()
            values.forEachIndexed { i, v -> if (i == 0) { line.moveTo(x(i), y(v)); area.moveTo(x(i), h.toFloat()); area.lineTo(x(i), y(v)) } else { line.lineTo(x(i), y(v)); area.lineTo(x(i), y(v)) } }
            area.lineTo(x(values.size - 1), h.toFloat()); area.close()
            val fill = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), (color and 0x00FFFFFF) or 0x40000000, color and 0x00FFFFFF, android.graphics.Shader.TileMode.CLAMP)
            }
            cv.drawPath(area, fill)
            cv.drawPath(line, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color; style = android.graphics.Paint.Style.STROKE; strokeWidth = 6f
                strokeJoin = android.graphics.Paint.Join.ROUND; strokeCap = android.graphics.Paint.Cap.ROUND
            })
            return bmp
        }

        /** 앱 쪽에서 부른다 (프로 변경·환율 갱신) */
        fun refresh(context: Context) {
            val m = AppWidgetManager.getInstance(context)
            val ids = m.getAppWidgetIds(ComponentName(context, RateWidget::class.java))
            if (ids.isEmpty()) return
            context.sendBroadcast(Intent(context, RateWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids))
        }

        private suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
            AppStore.init(context)
            val views = RemoteViews(context.packageName, R.layout.widget_rate)
            val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widget_root, open)
            val pro = context.getSharedPreferences("pro", Context.MODE_PRIVATE).getBoolean("isProCached", false)
            views.setViewVisibility(R.id.widget_locked, if (pro) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.widget_content, if (pro) View.VISIBLE else View.GONE)
            if (pro) fill(context, views)
            manager.updateAppWidget(ids, views)
        }

        private suspend fun fill(context: Context, v: RemoteViews) {
            val c = AppStore.selectedCurrency
            val repo = RateRepository(context)
            val notice = repo.loadNotice()
            val market = Cloud.fetchMarket(context)?.takeIf { it.isUsable() }
            val history = repo.loadHistory()
            val rate = (market?.applied(notice?.rates.orEmpty()) ?: notice?.rates)?.get(c)?.value
            v.setTextViewText(R.id.w_currency, c.name)
            v.setTextViewText(R.id.w_name, c.quoteUnitLabel?.let { "${c.displayName} · $it" } ?: c.displayName)
            v.setTextViewText(R.id.w_rate, rate?.let(::grouped2) ?: "--")
            // 전일 대비: 시장이면 오늘 이전 마지막 고시, 고시면 고시일 이전
            val cutoff = if (market != null) RateRepository.todayKST() else notice?.noticeDate ?: RateRepository.todayKST()
            val prev = history?.lastBefore(c, cutoff)
            if (rate != null && prev != null && prev > 0) {
                val d = rate - prev
                val sign = if (d > 0) "▲" else if (d < 0) "▼" else ""
                v.setTextViewText(R.id.w_change, "$sign${grouped2(kotlin.math.abs(d))} (${String.format(Locale.US, "%+.2f", d / prev * 100)}%)")
                v.setTextColor(R.id.w_change, if (d > 0) 0xFFFF3B30.toInt() else if (d < 0) 0xFF007AFF.toInt() else 0xFF8E8E93.toInt())
            } else v.setTextViewText(R.id.w_change, "")
            val kst = TimeZone.getTimeZone("Asia/Seoul")
            v.setTextViewText(R.id.w_updated, when {
                market != null -> {
                    val today = RateRepository.todayKST() == RateRepository.todayKST(market.fetchedAt)
                    SimpleDateFormat(if (today) "HH:mm 기준" else "M/d HH:mm 기준", Locale.US).apply { timeZone = kst }.format(Date(market.fetchedAt))
                }
                notice?.noticeDate != null -> SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(notice.noticeDate)
                    ?.let { SimpleDateFormat("M/d 고시", Locale.US).format(it) } ?: ""
                else -> ""
            })
            v.setViewVisibility(R.id.w_attr, if (market != null) View.VISIBLE else View.GONE)
            // 최근 1개월 추이선 (오늘 값이 기록에 없으면 끝에 붙인다)
            val series = history?.series(c).orEmpty().takeLast(22).map { it.second }.toMutableList()
            if (rate != null && series.isNotEmpty() && kotlin.math.abs(series.last() - rate) > 0.0001) series += rate
            val up = series.size > 1 && series.last() >= series.first()
            val color = if (series.size < 2) 0xFF8E8E93.toInt() else if (up) 0xFFFF3B30.toInt() else 0xFF007AFF.toInt()
            if (series.size > 1) v.setImageViewBitmap(R.id.w_spark, sparkline(series, color))
            v.setViewVisibility(R.id.w_spark, if (series.size > 1) View.VISIBLE else View.INVISIBLE)
        }
    }
}
