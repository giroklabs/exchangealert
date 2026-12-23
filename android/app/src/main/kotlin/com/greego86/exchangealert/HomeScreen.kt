package com.greego86.exchangealert

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** iOS ContentView: 머리(로고·제목·계산기·알림·설정) · 환율 카드 · 알림 설정 카드 · 환율 추이 · 아래 배너(무료만) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: ExchangeViewModel, onCalculator: () -> Unit, onNotifications: () -> Unit, onSettings: () -> Unit, onPro: () -> Unit) {
    val state by vm.state.collectAsState()
    val isPro by ProStore.isPro.collectAsState()
    val alerts by AppStore.alerts.collectAsState()
    val focus = LocalFocusManager.current
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(state.isLoading) { if (!state.isLoading) refreshing = false }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.statusBarsPadding().fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppTitle()
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onCalculator) { Icon(painterResource(R.drawable.ic_calc), "환차익 계산기", tint = AppColors.primary) }
            IconButton(onClick = onNotifications) { Icon(Icons.Filled.Notifications, "알림 센터", tint = AppColors.primary) }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "설정", tint = AppColors.primary) }
        }
        TopSeparator()

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { refreshing = true; vm.refresh(force = true) },
            modifier = Modifier.weight(1f),
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .clickable(indication = null, interactionSource = null) { focus.clearFocus() }
                    .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val rate = state.currentRate
                val dim = if (state.isLoading && rate != null) 0.6f else 1f
                when {
                    rate != null -> ExchangeRateCard(state, rate, alerts[state.selected] ?: AlertSettings.DEFAULT, vm::select, Modifier.alpha(dim))
                    state.errorMessage != null -> ErrorState(state.errorMessage!!) { vm.refresh() }
                    else -> LoadingCard()
                }
                AlertSettingsCard(state.selected, state, alerts, vm::updateAlert)
                RateChartCard(state, alerts[state.selected], isPro, onPro)
            }
        }

        if (!isPro) AdBanner(Modifier.fillMaxWidth().navigationBarsPadding())
        else Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
fun AppTitle(size: Int = 26) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.app_logo), null, Modifier.size((size * 1.15).dp).clip(RoundedCornerShape((size * 0.27).dp)))
        Spacer(Modifier.width(8.dp))
        Text("환율알라미", fontSize = size.sp, fontWeight = FontWeight.Black, color = AppColors.primary)
    }
}

// ── 환율 카드 ──

@Composable
private fun ExchangeRateCard(state: ExchangeViewModel.UiState, rate: ExchangeRate, settings: AlertSettings, onSelect: (CurrencyType) -> Unit, modifier: Modifier) {
    val c = state.selected
    CardView(modifier) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                CurrencyMenu(c, onSelect) {
                    Text("${c.name}/KRW", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Text(rate.curNm ?: c.displayName, fontSize = 12.sp, color = AppColors.secondary())
            }
            Text("🕒 " + updatedLabel(state), fontSize = 12.sp, color = AppColors.secondary(), modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(18.dp))
        val value = rate.value
        if (value != null) {
            val title = if (state.isMarket) "시장 환율" else "매매기준율"
            Text(c.quoteUnitLabel?.let { "$title ($it)" } ?: title, fontSize = 12.sp, color = AppColors.secondary(), modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            val color = when (AlertLogic.trend(value, settings)) { 1 -> AppColors.rising; -1 -> AppColors.falling; else -> MaterialTheme.colorScheme.onSurface }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Top) {
                Text(fmt2(value), fontSize = 44.sp, fontWeight = FontWeight.Bold, color = color, style = TextStyle(fontFeatureSettings = "tnum"))
                Text("원", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = color, modifier = Modifier.padding(start = 4.dp, top = 10.dp))
            }
        }
        Spacer(Modifier.height(14.dp))
        val change = state.dailyChange(c)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            when {
                state.history == null && state.historyLoading -> Text("전일 대비 불러오는 중", fontSize = 15.sp, color = AppColors.secondary())
                change != null -> {
                    Text("전일 대비 ", fontSize = 15.sp, color = AppColors.secondary())
                    Text(change.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (change.isPositive) AppColors.rising else AppColors.falling)
                }
                else -> Text("전일 대비 데이터 없음", fontSize = 15.sp, color = AppColors.secondary())
            }
        }
        Spacer(Modifier.height(22.dp))
        if (value != null) BuySell(state, rate, value)
    }
}

/** 살때·팔때: 데이터 값이 있으면 그대로, 없으면(시장 환율) 기준값 ±1.8% (iOS와 같음) */
@Composable
private fun BuySell(state: ExchangeViewModel.UiState, rate: ExchangeRate, base: Double) {
    val buy = rate.ttb ?: fmt2(base * 1.018)
    val sell = rate.tts ?: fmt2(base * 0.982)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        BuySellItem("살때", buy)
        VerticalDivider(Modifier.height(32.dp).padding(horizontal = 15.dp), color = MaterialTheme.colorScheme.outlineVariant)
        BuySellItem("팔때", sell)
    }
    Spacer(Modifier.height(8.dp))
    val small = TextStyle(fontSize = 11.sp, color = AppColors.secondary(), textAlign = TextAlign.Center)
    if (state.isMarket) {
        val uri = LocalUriHandler.current
        state.noticeValue(state.selected)?.let { Text("오늘 고시 ${fmt2(it)}원 (한국수출입은행)", style = small, modifier = Modifier.fillMaxWidth()) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            // 시장 환율 제공처 표기 (이용 약관상 필수)
            Text(MarketSnapshot.ATTRIBUTION, style = small.copy(textDecoration = TextDecoration.Underline), modifier = Modifier.clickable { uri.openUri(MarketSnapshot.ATTRIBUTION_URL) })
            Text(" · 살때·팔때 ±1.8% 참고값", style = small)
        }
    } else {
        Text("자료: 한국수출입은행 · 살때·팔때는 ±1.8% 참고값", style = small, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun BuySellItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 12.sp, color = AppColors.secondary())
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Text("원", fontSize = 11.sp, color = AppColors.secondary(), modifier = Modifier.padding(start = 2.dp, bottom = 2.dp))
        }
    }
}

/** 시장 환율이면 "HH:mm 기준"(오늘 아니면 "M.d.(E) HH:mm 기준"), 고시면 "M.d.(E) 고시" */
private fun updatedLabel(state: ExchangeViewModel.UiState): String {
    val kst = TimeZone.getTimeZone("Asia/Seoul")
    state.marketAt?.let { at ->
        val today = RateRepository.todayKST() == RateRepository.todayKST(at)
        return SimpleDateFormat(if (today) "HH:mm 기준" else "M.d.(E) HH:mm 기준", Locale.KOREAN).apply { timeZone = kst }.format(Date(at))
    }
    state.noticeDate?.let { d ->
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = kst }.parse(d) ?: return d
        return SimpleDateFormat("M.d.(E) 고시", Locale.KOREAN).apply { timeZone = kst }.format(date)
    }
    return SimpleDateFormat("M.d.(E) HH:mm", Locale.KOREAN).format(Calendar.getInstance().time)
}

@Composable
fun CurrencyMenu(selected: CurrencyType, onSelect: (CurrencyType) -> Unit, label: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.clickable { open = true }, verticalAlignment = Alignment.CenterVertically) {
            label()
            Icon(Icons.Filled.KeyboardArrowDown, "통화 바꾸기", tint = AppColors.secondary(), modifier = Modifier.size(18.dp))
        }
        DropdownMenu(open, { open = false }) {
            CurrencyType.entries.forEach { c ->
                DropdownMenuItem(
                    text = { Text("${c.symbol}(${c.displayName})") },
                    trailingIcon = { if (c == selected) Icon(Icons.Filled.Check, null, tint = AppColors.accentText()) },
                    onClick = { open = false; onSelect(c) },
                )
            }
        }
    }
}

@Composable
private fun LoadingCard() {
    Column(Modifier.fillMaxWidth().height(200.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = AppColors.primary)
        Spacer(Modifier.height(16.dp))
        Text("환율 정보를 가져오는 중...", color = AppColors.secondary())
    }
}

@Composable
private fun ErrorState(message: String, retry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Warning, null, tint = AppColors.rising, modifier = Modifier.size(50.dp))
        Spacer(Modifier.height(20.dp))
        Text("오류 발생", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(message, color = AppColors.secondary(), textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(20.dp))
        PrimaryButton("다시 시도", height = 56, onClick = retry)
    }
}

// ── 알림 설정 카드 ──

@Composable
private fun AlertSettingsCard(c: CurrencyType, state: ExchangeViewModel.UiState, alerts: Map<CurrencyType, AlertSettings>, update: (CurrencyType, AlertSettings) -> Unit) {
    val settings = alerts[c] ?: AlertSettings.DEFAULT
    val askPermission = rememberNotificationPermission()
    CardView {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Notifications, null, tint = AppColors.primary)
            Spacer(Modifier.width(8.dp))
            Text("알림 설정", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Switch(
                checked = settings.isEnabled,
                onCheckedChange = { on ->
                    var s = settings.copy(isEnabled = on)
                    // 처음 켤 때는 지금 환율에서 조금 떨어진 값을 기준값으로
                    if (on && c !in alerts) state.rates[c]?.value?.let { s = s.copy(threshold = AlertLogic.suggestedThreshold(it, s.thresholdType)) }
                    update(c, s)
                    if (on) askPermission()
                },
                colors = SwitchDefaults.colors(checkedTrackColor = AppColors.primary, checkedThumbColor = Color.White, checkedBorderColor = AppColors.primary),
            )
        }
        AnimatedVisibility(settings.isEnabled) {
            Column(Modifier.padding(top = 12.dp)) {
                Text("알림 타입", fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                Segmented(ThresholdType.entries, settings.thresholdType, { it.raw }, { update(c, AlertLogic.withType(settings, it, state.rates[c]?.value)) })
                Spacer(Modifier.height(8.dp))
                Text(settings.thresholdType.description, fontSize = 12.sp, color = AppColors.secondary())
                Spacer(Modifier.height(12.dp))
                Text(c.quoteUnitLabel?.let { "기준값 (원, $it)" } ?: "기준값 (원)", fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                ThresholdField(settings.threshold) { v -> if (v != settings.threshold) update(c, settings.copy(threshold = v)) }
                if (state.rates[c]?.value?.let { AlertLogic.evaluate(settings, it).first } == true) {
                    Spacer(Modifier.height(8.dp))
                    Text("지금 환율이 이미 기준값에 닿아 있어요. 벗어났다가 다시 닿으면 알려 드려요.", fontSize = 12.sp, color = AppColors.secondary())
                }
            }
        }
    }
}

/** 글자마다 저장하면 입력 중간값이 서버 기준값으로 올라가므로, 입력을 마쳤을 때(완료·포커스 해제)만 저장 */
@Composable
private fun ThresholdField(threshold: Double, commit: (Double) -> Unit) {
    fun format(v: Double) = if (v <= 0) "" else if (v % 1.0 == 0.0) String.format(Locale.US, "%.0f", v) else v.toString()
    var text by remember(threshold) { mutableStateOf(format(threshold)) }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    fun done() { parsePositive(text)?.let(commit) ?: run { text = format(threshold) } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = TextStyle(fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(AppColors.accentText()),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            modifier = Modifier.weight(1f)
                .onFocusChanged { if (focused && !it.isFocused) done(); focused = it.isFocused }
                .fieldBackground(AppColors.fieldBg(), AppColors.fieldBorder()).padding(horizontal = 16.dp, vertical = 12.dp),
            decorationBox = { inner -> if (text.isEmpty()) Text("예: 1350.50", color = AppColors.secondary(), fontSize = 17.sp); inner() },
        )
        Spacer(Modifier.width(8.dp))
        if (focused) {
            Surface(color = AppColors.primary, shape = RoundedCornerShape(8.dp), modifier = Modifier.clickable { focus.clearFocus() }) {
                Text("완료", color = AppColors.onPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        } else Text("원", fontSize = 12.sp, color = AppColors.secondary())
    }
}
