package com.greego86.exchangealert

import org.junit.Assert.*
import org.junit.Test

class AlertLogicTest {
    private val upper = AlertSettings(true, 1400.0, ThresholdType.UPPER)

    @Test fun firstCheckOnlyRecords() {
        val (fire, state) = AlertLogic.shouldFire(null, upper, 1450.0)
        assertFalse(fire); assertTrue(state.active)
    }

    @Test fun firesOnceWhenCrossing() {
        var st = AlertLogic.shouldFire(null, upper, 1390.0).second
        val (fire1, st1) = AlertLogic.shouldFire(st, upper, 1401.0); assertTrue(fire1); st = st1
        val (fire2, st2) = AlertLogic.shouldFire(st, upper, 1405.0); assertFalse(fire2); st = st2
        // 0.2% 안쪽으로 내려온 건 해제 아님
        val (fire3, st3) = AlertLogic.shouldFire(st, upper, 1398.0); assertFalse(fire3); assertTrue(st3.active)
        // 충분히 내려오면 해제 → 다시 넘으면 다시 알림
        val st4 = AlertLogic.shouldFire(st3, upper, 1390.0).second; assertFalse(st4.active)
        assertTrue(AlertLogic.shouldFire(st4, upper, 1400.0).first)
    }

    @Test fun changedThresholdReEvaluates() {
        val st = AlertLogic.shouldFire(null, upper, 1450.0).second
        val newer = upper.copy(threshold = 1440.0)
        assertTrue(AlertLogic.shouldFire(st, newer, 1450.0).first)
    }

    @Test fun bandFiresBothWays() {
        val band = AlertSettings(true, 1000.0, ThresholdType.BOTH3)
        assertEquals(true to false, AlertLogic.evaluate(band, 1030.0))
        assertEquals(true to false, AlertLogic.evaluate(band, 970.0))
        assertEquals(false to true, AlertLogic.evaluate(band, 1000.0))
        assertTrue(AlertLogic.message(band, 965.0, "965.00", "미국 달러")!!.contains("3% 하락"))
    }

    @Test fun marketUsableWindow() {
        // 2026-12-01(화) 01:00 UTC — 장중: 30분까지
        val now = 1764550800000L
        assertTrue(MarketSnapshot(mapOf("USD" to 1.0), now - 29 * 60_000).isUsable(now))
        assertFalse(MarketSnapshot(mapOf("USD" to 1.0), now - 31 * 60_000).isUsable(now))
        assertFalse(MarketSnapshot(mapOf("EUR" to 1.0), now).isUsable(now))
    }

    @Test fun marketOverlayUsesCny() {
        val notice = mapOf(CurrencyType.CNH to ExchangeRate("CNH", "위안", "1", "2", "190.00"))
        val r = MarketSnapshot(mapOf("USD" to 1.0, "CNY" to 200.3), 0).applied(notice)
        assertEquals("200.30", r[CurrencyType.CNH]!!.dealBasR); assertNull(r[CurrencyType.CNH]!!.ttb)
    }

    @Test fun parseFileMapsCodes() {
        val text = """[{"result":1,"cur_unit":"META","rate_date":"2026-12-01"},{"result":1,"cur_unit":"JPY(100)","deal_bas_r":"930.1","cur_nm":"일본 옌"},{"result":1,"cur_unit":"CNH","deal_bas_r":"200"},{"result":1,"cur_unit":"XYZ","deal_bas_r":"1"}]"""
        val m = ExchangeRate.parseFile(text)
        assertEquals(setOf(CurrencyType.JPY, CurrencyType.CNH), m.keys)
        assertEquals(930.1, m[CurrencyType.JPY]!!.value!!, 1e-9)
        assertEquals("2026-12-01", ExchangeRate.noticeDate(text))
    }

    @Test fun suggestedThresholdIsNotAlreadyMet() {
        for (rate in listOf(1338.20, 1562.7, 824.49, 191.5, 100.49, 100.99, 39.02, 10.01, 9.99, 8.14, 7.99)) {
            for (type in ThresholdType.entries) {
                val s = AlertSettings(true, AlertLogic.suggestedThreshold(rate, type), type)
                assertFalse("$rate $type ${s.threshold}", AlertLogic.evaluate(s, rate).first)
            }
        }
        assertEquals(1348.0, AlertLogic.suggestedThreshold(1338.20, ThresholdType.UPPER), 1e-9)
        assertEquals(1328.0, AlertLogic.suggestedThreshold(1338.20, ThresholdType.LOWER), 1e-9)
    }

    @Test fun changingTypeKeepsTypedThreshold() {
        val auto = AlertSettings(true, 1348.0, ThresholdType.UPPER)
        assertEquals(1328.0, AlertLogic.withType(auto, ThresholdType.LOWER, 1338.20).threshold, 1e-9)
        assertEquals(1338.0, AlertLogic.withType(auto, ThresholdType.BOTH3, 1338.20).threshold, 1e-9)
        val typed = auto.copy(threshold = 1400.0)
        assertEquals(1400.0, AlertLogic.withType(typed, ThresholdType.LOWER, 1338.20).threshold, 1e-9)
        assertEquals(1348.0, AlertLogic.withType(auto, ThresholdType.LOWER, null).threshold, 1e-9)
    }

    @Test fun statsAndPartialSell() {
        val a = FXInvestment(id = "a", date = "2026.11.1.", usdAmount = 100.0, buyRate = 1300.0)
        var list = listOf(a)
        list = partialSell(list, "a", 40.0, 1400.0, "2026.12.1.")
        assertEquals(2, list.size); assertEquals(60.0, list.first { it.id == "a" }.usdAmount, 1e-9)
        val s = InvestmentStats.of(list, 1350.0, "2026.12.1.")
        assertEquals(60.0 * 50, s.unrealizedProfit, 1e-6)
        assertEquals(40.0 * 100, s.realizedToday, 1e-6)
        assertEquals(40.0 * 100, s.realizedMonth, 1e-6)
        // 1월 기록이 10월에 섞이지 않는다
        assertEquals(0.0, InvestmentStats.of(list, 1350.0, "2026.1.5.").realizedMonth, 1e-9)
    }

    @Test fun historyLastBefore() {
        val h = RateHistory.parse("""{"dates":["2026-11-28","2026-11-30","2026-12-01"],"rates":{"USD":[1342.7,null,1333.7]}}""")!!
        assertEquals(1342.7, h.lastBefore(CurrencyType.USD, "2026-12-01")!!, 1e-9)
        assertNull(h.lastBefore(CurrencyType.EUR, "2026-12-01"))
    }
}

class TimeAgoTest {
    @Test fun korean() {
        val now = 1_000_000_000_000L
        org.junit.Assert.assertEquals("방금 전", timeAgo(now - 30_000, now))
        org.junit.Assert.assertEquals("5분 전", timeAgo(now - 5 * 60_000, now))
        org.junit.Assert.assertEquals("5시간 전", timeAgo(now - 5 * 3_600_000, now))
        org.junit.Assert.assertEquals("2일 전", timeAgo(now - 2 * 86_400_000, now))
    }
}
