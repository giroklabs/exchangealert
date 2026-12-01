package com.greego86.exchangealert

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 메인 화면 상태 (iOS ExchangeRateManager). 고시 환율을 받고, 시장 환율이 쓸 만하면 그 위에 덮고,
 * 일별 기록으로 전일 대비를 계산하고, 기기 안 알림을 판정한다. 화면이 보이는 동안 2분마다 새로 받는다.
 */
class ExchangeViewModel(app: Application) : AndroidViewModel(app) {
    data class UiState(
        val rates: Map<CurrencyType, ExchangeRate> = emptyMap(),
        val noticeRates: Map<CurrencyType, ExchangeRate> = emptyMap(),
        val selected: CurrencyType = CurrencyType.USD,
        val isLoading: Boolean = false,
        val errorMessage: String? = null,
        val noticeDate: String? = null,
        /** 시장 환율을 보여주는 중이면 기준 시각 */
        val marketAt: Long? = null,
        val fromCache: Boolean = false,
        val history: RateHistory? = null,
        val historyLoading: Boolean = true,
        val historyFailed: Boolean = false,
    ) {
        val currentRate get() = rates[selected]
        val isMarket get() = marketAt != null
        fun noticeValue(c: CurrencyType) = noticeRates[c]?.value

        /** 전일 대비: 시장 환율이면 오늘 이전 마지막 고시, 고시 환율이면 고시일 이전 마지막 고시와 비교 */
        fun dailyChange(c: CurrencyType): DailyChange? {
            val now = rates[c]?.value ?: return null
            val cutoff = if (isMarket) RateRepository.todayKST() else noticeDate ?: RateRepository.todayKST()
            val prev = history?.lastBefore(c, cutoff) ?: return null
            if (prev <= 0) return null
            return DailyChange(now - prev, (now - prev) / prev * 100)
        }
    }

    private val repo = RateRepository(app)
    private val _state = MutableStateFlow(UiState(selected = AppStore.selectedCurrency))
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var market: MarketSnapshot? = null
    private var lastMarketFetch = 0L
    private var loop: Job? = null
    private var widgetKey: String? = null

    /** 화면이 보일 때 시작, 안 보이면 멈춘다 (배터리) */
    fun startAutoRefresh() {
        if (loop?.isActive == true) return
        loop = viewModelScope.launch {
            while (isActive) {
                refresh(force = false)
                delay(120_000)
            }
        }
    }

    fun stopAutoRefresh() { loop?.cancel(); loop = null }

    fun refresh(force: Boolean = true) {
        viewModelScope.launch { load(force) }
    }

    private suspend fun load(force: Boolean) {
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        val app = getApplication<Application>()
        val notice = repo.loadNotice()
        if (force || System.currentTimeMillis() - lastMarketFetch > 5 * 60_000) {
            lastMarketFetch = System.currentTimeMillis()
            Cloud.fetchMarket(app)?.let { market = it }
        }
        val history = repo.loadHistory(force)
        if (notice == null) {
            _state.update {
                it.copy(isLoading = false, history = history ?: it.history, historyLoading = false, historyFailed = history == null && it.history == null,
                    errorMessage = if (it.rates.isEmpty()) "환율 정보를 불러오지 못했습니다.\n인터넷 연결을 확인해 주세요." else null)
            }
            return
        }
        val m = market?.takeIf { it.isUsable() }
        val shown = m?.applied(notice.rates) ?: notice.rates
        _state.update {
            it.copy(
                rates = shown, noticeRates = notice.rates, noticeDate = notice.noticeDate, marketAt = m?.fetchedAt,
                fromCache = notice.fromCache, isLoading = false, history = history ?: it.history, historyLoading = false,
                historyFailed = history == null && it.history == null,
            )
        }
        AlertChecker.check(app, shown)
        // 위젯은 숫자가 바뀌었을 때만 다시 그린다 (2분마다 위젯까지 네트워크를 쓰지 않게)
        val key = "${shown[state.value.selected]?.dealBasR}|${m?.fetchedAt}"
        if (key != widgetKey) { widgetKey = key; RateWidget.refresh(app) }
    }

    fun select(c: CurrencyType) {
        AppStore.selectedCurrency = c
        RateWidget.refresh(getApplication())
        _state.update { it.copy(selected = c) }
    }

    /** 알림 설정 저장 + 서버 동기화 */
    fun updateAlert(c: CurrencyType, s: AlertSettings) {
        AppStore.setAlert(c, s)
        viewModelScope.launch { Cloud.syncAlerts(getApplication()) }
    }
}
