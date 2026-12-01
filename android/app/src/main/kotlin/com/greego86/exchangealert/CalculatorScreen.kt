package com.greego86.exchangealert

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** iOS ProfitCalculatorView: 달러 매수 기록으로 미실현·실현 손익. USD 매매기준율(시장 환율이면 시장)로 평가. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(currentRate: Double, onClose: () -> Unit) {
    val list by AppStore.investments.collectAsState()
    val today = dotDate(Date())
    val stats = InvestmentStats.of(list, currentRate, today)
    var adding by remember { mutableStateOf(false) }
    var sellTarget by remember { mutableStateOf<FXInvestment?>(null) }
    var partialTarget by remember { mutableStateOf<FXInvestment?>(null) }
    val focus = LocalFocusManager.current

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SheetHeader("환차익 계산기", onClose)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .clickable(indication = null, interactionSource = null) { focus.clearFocus() }
                .padding(16.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Summary(stats, currentRate)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AppColors.primary).clickable { adding = !adding }.padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (adding) Icons.Filled.Close else Icons.Filled.Add, null, tint = AppColors.onPrimary)
                Spacer(Modifier.width(6.dp))
                Text(if (adding) "입력 닫기" else "매수 기록 추가", color = AppColors.onPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            AnimatedVisibility(adding) {
                AddForm(currentRate) { inv -> AppStore.setInvestments(listOf(inv) + list); adding = false }
            }
            Text("투자 내역", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            if (list.isEmpty()) {
                Text("아직 기록이 없습니다.\n달러를 샀다면 매수 기록을 추가해 보세요.", color = AppColors.secondary(), textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp))
            }
            list.forEach { inv ->
                InvestmentRow(
                    inv, currentRate,
                    onSell = { sellTarget = inv },
                    onPartial = { partialTarget = inv },
                    onDelete = { AppStore.setInvestments(list.filterNot { it.id == inv.id }) },
                    onRevert = { AppStore.setInvestments(list.map { if (it.id == inv.id) it.copy(status = InvestmentStatus.holding, sellRate = null, sellDate = null) else it }) },
                )
            }
        }
    }

    sellTarget?.let { inv ->
        var rateText by remember { mutableStateOf(fmt1(currentRate)) }
        AlertDialog(
            onDismissRequest = { sellTarget = null },
            title = { Text("전체 매도") },
            text = { Column { Text("매도 환율을 입력하세요."); Spacer(Modifier.height(8.dp)); Field("매도 환율", rateText) { rateText = it } } },
            confirmButton = {
                TextButton(enabled = parsePositive(rateText) != null, onClick = {
                    val r = parsePositive(rateText) ?: return@TextButton
                    AppStore.setInvestments(list.map { if (it.id == inv.id) it.copy(status = InvestmentStatus.sold, sellRate = r, sellDate = today) else it })
                    sellTarget = null
                }) { Text("매도 확정", color = AppColors.accentText()) }
            },
            dismissButton = { TextButton(onClick = { sellTarget = null }) { Text("취소", color = AppColors.secondary()) } },
        )
    }

    partialTarget?.let { inv ->
        var amount by remember { mutableStateOf("") }
        var rateText by remember { mutableStateOf(fmt1(currentRate)) }
        ModalBottomSheet(onDismissRequest = { partialTarget = null }, containerColor = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("분할 매도", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                CardView {
                    InfoRow("매수일", inv.date); InfoRow("보유 금액", usdText(inv.usdAmount)); InfoRow("매수 환율", "${fmt1(inv.buyRate)}원")
                }
                Text("매도 금액 (USD)", fontSize = 12.sp, color = AppColors.secondary())
                Field("USD", amount) { amount = it }
                Text("매도 환율 (원)", fontSize = 12.sp, color = AppColors.secondary())
                Field("KRW", rateText) { rateText = it }
                val ok = parsePositive(amount) != null && parsePositive(rateText) != null
                PrimaryButton("매도 확정", enabled = ok) {
                    AppStore.setInvestments(partialSell(list, inv.id, parsePositive(amount)!!, parsePositive(rateText)!!, today))
                    partialTarget = null
                }
            }
        }
    }
}

fun dotDate(d: Date): String = SimpleDateFormat("yyyy.M.d.", Locale.US).format(d)

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f)); Text(value, fontSize = 15.sp)
    }
}

@Composable
private fun Summary(stats: InvestmentStats, currentRate: Double) {
    CardView {
        Text("미실현 손익", fontSize = 12.sp, color = AppColors.secondary())
        Spacer(Modifier.height(4.dp))
        if (currentRate > 0) {
            val p = stats.unrealizedProfit
            Text((if (p > 0) "+" else "") + won(p), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = profitColor(p), style = TextStyle(fontFeatureSettings = "tnum"))
            Text("수익률 ${String.format(Locale.US, "%+.2f", stats.roi)}%", fontSize = 15.sp, color = profitColor(p))
        } else Text("--", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = AppColors.secondary())
        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        SummaryRow("보유 달러", usdText(stats.totalHoldingUsd), "원금 ${won(stats.totalHoldingBuyKrw)}")
        SummaryRow("평균 매수가", if (stats.avgBuyRate > 0) "${fmt1(stats.avgBuyRate)}원" else "--")
        SummaryRow("오늘 실현 손익", won(stats.realizedToday))
        SummaryRow("이번 달 실현 손익", won(stats.realizedMonth))
        Spacer(Modifier.height(12.dp))
        Text(if (currentRate > 0) "USD 매매기준율 ${fmt2(currentRate)}원 기준" else "환율 불러오는 중", fontSize = 11.sp, color = AppColors.secondary())
    }
}

@Composable
private fun SummaryRow(label: String, value: String, detail: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, fontSize = 15.sp, color = AppColors.secondary(), modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            detail?.let { Text(it, fontSize = 11.sp, color = AppColors.secondary()) }
        }
    }
}

@Composable
private fun Field(placeholder: String, value: String, keyboard: KeyboardType = KeyboardType.Decimal, onChange: (String) -> Unit) {
    BasicTextField(
        value, onChange, singleLine = true,
        textStyle = TextStyle(fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(AppColors.accentText()),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth().fieldBackground(AppColors.fieldBg(), AppColors.fieldBorder()).padding(horizontal = 16.dp, vertical = 12.dp),
        decorationBox = { inner -> if (value.isEmpty()) Text(placeholder, color = AppColors.secondary(), fontSize = 17.sp); inner() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddForm(currentRate: Double, onSave: (FXInvestment) -> Unit) {
    var date by remember { mutableStateOf(Date()) }
    var usd by remember { mutableStateOf("") }
    var rate by remember { mutableStateOf("") }
    var memo by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    val ok = parsePositive(usd) != null && parsePositive(rate) != null
    CardView {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("매수일", fontSize = 15.sp, color = AppColors.secondary(), modifier = Modifier.weight(1f))
            Surface(color = AppColors.fieldBg(), shape = RoundedCornerShape(8.dp), modifier = Modifier.clickable { picking = true }) {
                Text(SimpleDateFormat("yyyy. M. d.", Locale.KOREAN).format(date), fontSize = 15.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("매수 금액 (USD)", fontSize = 12.sp, color = AppColors.secondary()); Spacer(Modifier.height(6.dp))
        Field("0", usd) { usd = it }
        Spacer(Modifier.height(14.dp))
        Row {
            Text("매수 환율 (원)", fontSize = 12.sp, color = AppColors.secondary(), modifier = Modifier.weight(1f))
            if (currentRate > 0) Text("현재 환율 넣기", fontSize = 12.sp, color = AppColors.accentText(), modifier = Modifier.clickable { rate = fmt1(currentRate) })
        }
        Spacer(Modifier.height(6.dp))
        Field("0.0", rate) { rate = it }
        Spacer(Modifier.height(14.dp))
        Text("메모 (선택)", fontSize = 12.sp, color = AppColors.secondary()); Spacer(Modifier.height(6.dp))
        Field("간단한 메모", memo, KeyboardType.Text) { memo = it }
        Spacer(Modifier.height(14.dp))
        PrimaryButton("저장", enabled = ok) {
            onSave(FXInvestment(date = dotDate(date), usdAmount = parsePositive(usd)!!, buyRate = parsePositive(rate)!!, memo = memo))
        }
    }
    if (picking) {
        val st = rememberDatePickerState(initialSelectedDateMillis = date.time)
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = { st.selectedDateMillis?.let { date = Date(it) }; picking = false }) { Text("확인", color = AppColors.accentText()) } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("취소", color = AppColors.secondary()) } },
        ) { DatePicker(st) }
    }
}

@Composable
private fun InvestmentRow(inv: FXInvestment, currentRate: Double, onSell: () -> Unit, onPartial: () -> Unit, onDelete: () -> Unit, onRevert: () -> Unit) {
    val target = if (inv.status == InvestmentStatus.holding) currentRate else inv.sellRate ?: 0.0
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AppColors.card()).padding(14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(usdText(inv.usdAmount), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                if (inv.status == InvestmentStatus.sold) {
                    Spacer(Modifier.width(6.dp))
                    Surface(color = AppColors.secondary().copy(alpha = 0.12f), shape = RoundedCornerShape(4.dp)) {
                        Text("매도완료", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AppColors.secondary(), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            val buy = "매수 ${fmt1(inv.buyRate)}원"
            Text(if (inv.status == InvestmentStatus.sold && inv.sellRate != null) "${inv.date}\n$buy → 매도 ${fmt1(inv.sellRate)}원" else "${inv.date}\n$buy",
                fontSize = 12.sp, color = AppColors.secondary())
            if (inv.memo.isNotEmpty()) Text(inv.memo, fontSize = 12.sp, color = AppColors.secondary(), maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        if (target > 0 && inv.buyRate > 0) {
            val profit = inv.usdAmount * (target - inv.buyRate)
            Column(horizontalAlignment = Alignment.End) {
                Text((if (profit > 0) "+" else "") + won(profit), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = profitColor(profit))
                Text(String.format(Locale.US, "%+.2f%%", (target / inv.buyRate - 1) * 100), fontSize = 12.sp, color = profitColor(profit))
            }
        } else Text("--", color = AppColors.secondary())
        Box {
            Icon(Icons.Filled.MoreVert, "기록 관리", tint = AppColors.secondary(), modifier = Modifier.size(28.dp).clickable { menu = true }.padding(4.dp))
            DropdownMenu(menu, { menu = false }) {
                if (inv.status == InvestmentStatus.holding) {
                    DropdownMenuItem(text = { Text("전체 매도") }, onClick = { menu = false; onSell() })
                    DropdownMenuItem(text = { Text("분할 매도") }, onClick = { menu = false; onPartial() })
                } else DropdownMenuItem(text = { Text("보유로 되돌리기") }, onClick = { menu = false; onRevert() })
                DropdownMenuItem(text = { Text("삭제", color = AppColors.rising) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}
