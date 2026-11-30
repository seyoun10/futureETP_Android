package io.github.seyoon.futureetp.feature.commodity.etp

import io.github.seyoon.futureetp.core.api.model.EtpMarket
import io.github.seyoon.futureetp.core.api.model.EtpSummary
import io.github.seyoon.futureetp.core.api.model.EtpType
import io.github.seyoon.futureetp.core.api.model.FxHedge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Collator
import java.util.Locale

// RN `etpListModel.test.ts`와 같은 사례
private val ETPS =
    listOf(
        etp("UNG", market = EtpMarket.US, fxHedge = FxHedge.NA, aum = 900.0, avgTradingValue = 50.0),
        etp("KODEX 인버스", leverage = -1.0, aum = 10.0, avgTradingValue = 10.0),
        etp("레버리지 ETN", type = EtpType.ETN, leverage = 2.0, fxHedge = FxHedge.UNHEDGED, aum = 300.0),
        etp("KODEX", aum = 200.0, avgTradingValue = 30.0),
        etp("BOIL", market = EtpMarket.US, leverage = 2.0, fxHedge = FxHedge.NA, aum = 100.0, avgTradingValue = 70.0),
        etp("KOSEF", leverage = -2.0, avgTradingValue = 20.0),
    )

private fun List<EtpSummary>.names() = map { it.name }

private val KO = Collator.getInstance(Locale.KOREAN)

class EtpListModelTest {
    @Test
    fun defaultSortIsMarketLeverageThenName() {
        assertEquals(
            listOf("KODEX", "레버리지 ETN", "KODEX 인버스", "KOSEF", "UNG", "BOIL"),
            sortEtps(ETPS, EtpSort.DEFAULT, KO).names(),
        )
    }

    @Test
    fun namesBreakTiesWithinTheSameLeverage() {
        val etps = listOf(etp("삼성"), etp("KODEX B"), etp("KODEX A"))
        assertEquals(listOf("KODEX A", "KODEX B", "삼성"), sortEtps(etps, EtpSort.DEFAULT, KO).names())
    }

    @Test
    fun valueSortsAreDescendingWithinMarketAndMissingValuesLast() {
        assertEquals(
            listOf("레버리지 ETN", "KODEX", "KODEX 인버스", "KOSEF", "UNG", "BOIL"),
            sortEtps(ETPS, EtpSort.AUM, KO).names(),
        )
        assertEquals(
            listOf("KODEX", "KOSEF", "KODEX 인버스", "레버리지 ETN", "BOIL", "UNG"),
            sortEtps(ETPS, EtpSort.TRADING_VALUE, KO).names(),
        )
    }

    @Test
    fun filtersApplyTogetherAndNullKeepsAll() {
        assertEquals(6, filterEtps(ETPS, EtpFilters()).size)
        assertEquals(listOf("UNG", "BOIL"), filterEtps(ETPS, EtpFilters(market = EtpMarket.US)).names())
        assertEquals(listOf("레버리지 ETN"), filterEtps(ETPS, EtpFilters(type = EtpType.ETN)).names())
        assertEquals(listOf("레버리지 ETN", "BOIL"), filterEtps(ETPS, EtpFilters(leverage = 2.0)).names())
        assertEquals(
            listOf("KODEX 인버스"),
            filterEtps(ETPS, EtpFilters(EtpMarket.KRX, fxHedge = FxHedge.HEDGED, leverage = -1.0)).names(),
        )
    }

    @Test
    fun leverageOptionsAreThoseReceivedInDefaultOrder() {
        assertEquals(listOf(1.0, 2.0, -1.0, -2.0), leverageOptions(ETPS))
    }

    @Test
    fun sortValueIsNullForDefaultSort() {
        assertNull(sortValue(ETPS[0], EtpSort.DEFAULT))
        assertEquals(900.0, sortValue(ETPS[0], EtpSort.AUM))
        assertNull(sortValue(ETPS[2], EtpSort.TRADING_VALUE))
    }

    @Test
    fun plainNumbersDropTrailingZeros() {
        assertEquals("2", formatPlainNumber(2.0))
        assertEquals("-1", formatPlainNumber(-1.0))
        assertEquals("1.5", formatPlainNumber(1.5))
        assertEquals("0.45", formatPlainNumber(0.45))
    }

    @Test
    fun usTitleLeadsWithTicker() {
        assertEquals("UNG  Gas", etpTitle(etp("Gas", market = EtpMarket.US, tickers = listOf("UNG", "X"))))
        assertEquals("KODEX", etpTitle(etp("KODEX", tickers = listOf("271060"))))
        assertEquals("Gas", etpTitle(etp("Gas", market = EtpMarket.US)))
    }

    @Test
    fun onlyWebUrlsOpen() {
        assertTrue(isWebUrl("https://example.com"))
        assertTrue(isWebUrl("HTTP://example.com"))
        assertFalse(isWebUrl("javascript:alert(1)"))
        assertFalse(isWebUrl("tel:123"))
    }
}
