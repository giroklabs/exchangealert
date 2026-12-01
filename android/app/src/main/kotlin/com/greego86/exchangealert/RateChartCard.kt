package com.greego86.exchangealert

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** iOS RateChartCard: 기간(1·3·6개월·1년) · 기간 변동 · 선 차트(눌러서 날짜 보기) · 프로는 평단·목표가 점선 */
private val PERIODS = listOf("1개월" to 1, "3개월" to 3, "6개월" to 6, "1년" to 12)

private data class RefLine(val label: String, val value: Double, val color: Color)

@Composable
fun RateChartCard(state: ExchangeViewModel.UiState, settings: AlertSettings?, isPro: Boolean, onPro: () -> Unit) {
    val c = state.selected
    var period by remember { mutableStateOf(AppStore.chartPeriod) }
    var selected by remember(c, period) { mutableStateOf<Int?>(null) }
    val investments by AppStore.investments.collectAsState()
    val months = PERIODS.firstOrNull { it.first == period }?.second ?: 3

    val points = remember(state.history, c, months) {
        val all = state.history?.series(c).orEmpty()
        val last = all.lastOrNull()?.first ?: return@remember all
        val start = Calendar.getInstance().apply { time = ymd.parse(last)!!; add(Calendar.MONTH, -months) }.time
        all.filter { ymd.parse(it.first)!! >= start }
    }

    // 평단: 보유 중인 달러의 평균 매수가 (계산기는 달러만)
    val avg = if (c == CurrencyType.USD) investments.filter { it.status == InvestmentStatus.holding && it.usdAmount > 0 && it.buyRate > 0 }
        .let { h -> h.sumOf { it.usdAmount }.takeIf { it > 0 }?.let { usd -> h.sumOf { it.usdAmount * it.buyRate } / usd } } else null
    val target = settings?.takeIf { it.isEnabled && it.threshold > 0 }?.let {
        RefLine(if (it.thresholdType == ThresholdType.UPPER || it.thresholdType == ThresholdType.LOWER) "목표" else "기준", it.threshold, AppColors.warning)
    }
    val lines = if (isPro) listOfNotNull(avg?.let { RefLine("평단", it, AppColors.purple) }, target) else emptyList()

    val first = points.firstOrNull()?.second
    val last = points.lastOrNull()?.second
    val trendColor = when { first == null || last == null -> AppColors.secondary(); last > first -> AppColors.rising; last < first -> AppColors.falling; else -> AppColors.secondary() }

    CardView {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("환율 추이", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            c.quoteUnitLabel?.let { Text(" $it", fontSize = 12.sp, color = AppColors.secondary()) }
            Spacer(Modifier.weight(1f))
            if (!isPro) {
                Row(Modifier.clickable(onClick = onPro), verticalAlignment = Alignment.CenterVertically) {
                    ProBadge(); Spacer(Modifier.width(4.dp))
                    Text("평단·목표가 선", fontSize = 12.sp, color = AppColors.secondary())
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        val sel = selected?.let { points.getOrNull(it) }
        val sub = TextStyle(fontSize = 15.sp, fontFeatureSettings = "tnum")
        when {
            sel != null -> Row {
                Text(dayLabel(sel.first) + " ", style = sub, color = AppColors.secondary())
                Text("${grouped2(sel.second)}원", style = sub, fontWeight = FontWeight.SemiBold)
            }
            first != null && last != null && points.size > 1 -> Row {
                val diff = last - first
                Text("$period 전보다 ", style = sub, color = AppColors.secondary())
                Text("${if (diff >= 0) "▲" else "▼"} ${grouped2(kotlin.math.abs(diff))}원 (${String.format(Locale.US, "%+.2f", diff / first * 100)}%)",
                    style = sub, fontWeight = FontWeight.SemiBold, color = trendColor)
            }
            else -> Text(" ", style = sub)
        }
        Spacer(Modifier.height(12.dp))
        Segmented(PERIODS.map { it.first }, period, { it }, { period = it; AppStore.chartPeriod = it })
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
            when {
                points.size > 1 -> LineChart(points, lines, trendColor, selected) { selected = it }
                state.historyLoading -> CircularProgressIndicator(color = AppColors.primary, modifier = Modifier.size(28.dp))
                else -> Text(if (state.historyFailed) "기록을 불러오지 못했습니다" else "표시할 기록이 없습니다", fontSize = 12.sp, color = AppColors.secondary())
            }
        }
        if (lines.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                lines.forEach { l ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(14.dp, 3.dp).clip(RoundedCornerShape(2.dp)).background(l.color))
                        Text(" ${l.label} ${grouped2(l.value)}원", fontSize = 12.sp, color = AppColors.secondary())
                    }
                }
            }
        }
    }
}

private val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US)
private fun dayLabel(d: String) = SimpleDateFormat("yyyy.M.d.(E)", Locale.KOREAN).format(ymd.parse(d)!!)

@Composable
private fun LineChart(points: List<Pair<String, Double>>, lines: List<RefLine>, color: Color, selected: Int?, onSelect: (Int?) -> Unit) {
    val measurer = rememberTextMeasurer()
    val labelColor = AppColors.secondary()
    val grid = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)
    val values = points.map { it.second } + lines.map { it.value }
    val low = values.min(); val high = values.max()
    val pad = maxOf((high - low) * 0.12, high * 0.002)
    val yMin = low - pad; val yMax = high + pad
    val axisW = 44.dp; val axisH = 18.dp
    val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)
    val axisFmt = DecimalFormat(if (high < 100) "#,##0.##" else "#,##0")

    Canvas(
        Modifier.fillMaxSize()
            .pointerInput(points) {
                fun idx(x: Float): Int = (((x) / (size.width - axisW.toPx())) * (points.size - 1)).toInt().coerceIn(0, points.size - 1)
                detectTapGestures(onTap = { onSelect(idx(it.x)) })
            }
            .pointerInput(points) {
                fun idx(x: Float): Int = (((x) / (size.width - axisW.toPx())) * (points.size - 1)).toInt().coerceIn(0, points.size - 1)
                detectDragGestures(onDragEnd = { onSelect(null) }) { change, _ -> onSelect(idx(change.position.x)) }
            },
    ) {
        val w = size.width - axisW.toPx(); val h = size.height - axisH.toPx()
        fun x(i: Int) = if (points.size == 1) 0f else w * i / (points.size - 1)
        fun y(v: Double) = (h * (1 - (v - yMin) / (yMax - yMin))).toFloat()

        // 가로 눈금 4개 + 오른쪽 값
        for (k in 0..3) {
            val v = yMin + (yMax - yMin) * (k + 0.5) / 4
            drawLine(grid, Offset(0f, y(v)), Offset(w, y(v)), 1f)
            drawText(measurer, axisFmt.format(v), Offset(w + 4.dp.toPx(), y(v) - 7.dp.toPx()), labelStyle)
        }
        // 아래 날짜 4개
        val dateFmt = SimpleDateFormat("M/d", Locale.US)
        for (k in 0..3) {
            val i = ((points.size - 1) * (k + 0.5) / 4).toInt()
            val text = dateFmt.format(ymd.parse(points[i].first)!!)
            val tw = measurer.measure(text, labelStyle).size.width
            drawLine(grid, Offset(x(i), 0f), Offset(x(i), h), 1f)
            drawText(measurer, text, Offset(x(i) - tw / 2f, h + 3.dp.toPx()), labelStyle)
        }

        val line = Path(); val area = Path()
        points.forEachIndexed { i, p ->
            if (i == 0) { line.moveTo(x(i), y(p.second)); area.moveTo(x(i), h) ; area.lineTo(x(i), y(p.second)) }
            else { line.lineTo(x(i), y(p.second)); area.lineTo(x(i), y(p.second)) }
        }
        area.lineTo(x(points.size - 1), h); area.close()
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0f)), 0f, h))
        drawPath(line, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))

        lines.forEach { l ->
            drawLine(l.color.copy(alpha = 0.8f), Offset(0f, y(l.value)), Offset(w, y(l.value)), 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
        }
        selected?.let { i ->
            val p = points.getOrNull(i) ?: return@let
            drawLine(labelColor.copy(alpha = 0.5f), Offset(x(i), 0f), Offset(x(i), h), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
            drawCircle(color, 4.dp.toPx(), Offset(x(i), y(p.second)))
        }
    }
}
