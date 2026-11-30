package io.github.seyoon.futureetp.feature.commodity.disparity

import io.github.seyoon.futureetp.core.api.model.Basis
import io.github.seyoon.futureetp.core.api.model.Direction
import io.github.seyoon.futureetp.core.api.model.Holding
import io.github.seyoon.futureetp.core.api.model.RareLevel
import io.github.seyoon.futureetp.core.chart.RollMarks
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.feature.commodity.prependedShift
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class DisparityChartModelTest {
    private val d = { day: Int -> LocalDate.of(2026, 10, day) }

    @Test
    fun barsWithoutOhlcAreDropped() {
        val bars =
            listOf(disparityBar(d(20), 10.0), disparityBar(d(21), 11.0).copy(close = null), disparityBar(d(22), 12.0))
        assertEquals(listOf(d(20), d(22)), chartBars(bars).map { it.tradeDate })
    }

    @Test
    fun bandsFollowTheMovingAverageAndRankByRarity() {
        val bars = chartBars(listOf(disparityBar(d(20), 10.0, ma = null), disparityBar(d(21), 11.0, ma = 100.0)))
        val levels =
            listOf(
                RareLevel(Direction.UP, 5.0, 20.0, null),
                RareLevel(Direction.UP, 10.0, 10.0, null),
                RareLevel(Direction.DOWN, 5.0, -20.0, null),
            )
        val bands = bandLines(bars, levels)
        assertTrue(bands[0].values[0].isNaN())
        assertEquals(120.0, bands[0].values[1], 1e-9)
        assertEquals(80.0, bands[2].values[1], 1e-9)
        assertEquals(listOf("UP-5" to 1, "UP-10" to 0, "DOWN-5" to 0), bands.map { it.key to it.rank })
    }

    @Test
    fun envelopeIncludesLinesAndBandColorsFollowRank() {
        val model = disparityChartModel(disparityChart(listOf(disparityBar(d(21), 100.0), disparityBar(d(22), 102.0))))
        assertEquals(listOf("UP-5", "UP-25", "DOWN-5", "DOWN-25", "ma"), model.lines.map { it.key })
        assertEquals(ChartColors.rareLevels[1], model.lines[0].line.color)
        assertEquals(ChartColors.rareLevels[0], model.lines[1].line.color)
        assertEquals(ChartColors.movingAverage, model.lines[4].line.color)
        assertTrue(model.lines[4].line.widthDp > model.lines[0].line.widthDp)
        // 상위 5%(+10%) 밴드가 고가보다 높다
        assertArrayEquals(doubleArrayOf(110.0, 112.2), model.series.hi, 1e-9)
        assertArrayEquals(doubleArrayOf(90.0, 91.8), model.series.lo, 1e-9)
    }

    @Test
    fun priceLabelsUseTheGivenBarAndSkipMissingLines() {
        val model =
            disparityChartModel(
                disparityChart(listOf(disparityBar(d(21), 100.0, ma = null), disparityBar(d(22), 102.0))),
            )
        val atLast = priceLabelsAt(model, 1)
        assertEquals("last", atLast[0].key)
        assertEquals(ChartColors.lastPrice, atLast[0].color)
        assertNull(atLast.find { it.key == "current" })
        assertEquals(112.2, atLast.first { it.key == "UP-5" }.price, 1e-9)
        assertEquals(listOf("last" to 102.0, "current" to 100.0), priceLabelsAt(model, 0).map { it.key to it.price })
        assertEquals(emptyList<Any>(), priceLabelsAt(model, 5))
    }

    @Test
    fun rollShadesForAdjustedAndSwitchLinesForFront() {
        val bars =
            listOf(
                disparityBar(d(20), 100.0),
                disparityBar(d(21), 101.0, inRoll = true),
                disparityBar(d(22), 102.0, holdings = listOf(Holding(YearMonth.of(2027, 2), 1.0))),
            )
        assertEquals(RollMarks(listOf(1..1), emptyList()), disparityChartModel(disparityChart(bars)).roll)
        val front = disparityChartModel(disparityChart(bars, basis = Basis.FRONT))
        assertEquals(RollMarks(emptyList(), listOf(1)), front.roll)
        assertEquals(mapOf(1 to "FEB27"), front.frontSwitchAt)
    }

    @Test
    fun rollSegmentsJoinConsecutiveBars() {
        val bars =
            chartBars(
                listOf(false, true, true, false, true).mapIndexed {
                    i,
                    r,
                    ->
                    disparityBar(d(10 + i), 10.0, inRoll = r)
                },
            )
        assertEquals(listOf(1..2, 4..4), rollSegments(bars))
    }

    @Test
    fun visibleStatsUseOnlyTheVisibleBars() {
        val bars = chartBars(listOf(10.0, 21.0, 5.0, 15.0).mapIndexed { i, c -> disparityBar(d(10 + i), c) })
        val stats = visibleStats(bars, 0..3)!!
        assertEquals(1, stats.highIndex)
        assertEquals(2, stats.lowIndex)
        assertEquals(275.0, stats.fromLowPct, 1e-6)
        assertEquals(-31.818, stats.fromHighPct, 1e-3)
        assertEquals(3 to 2, visibleStats(bars, 2..3)!!.let { it.highIndex to it.lowIndex })
    }

    @Test
    fun holdingsAndTailText() {
        val bar =
            chartBars(
                listOf(
                    disparityBar(
                        d(22),
                        100.0,
                        holdings = listOf(Holding(YearMonth.of(2026, 12), 0.6), Holding(YearMonth.of(2027, 1), 0.4)),
                    ),
                ),
            ).first()
        assertEquals("DEC26 60% · JAN27 40%", holdingsText(bar, Basis.KR))
        assertEquals("DEC26", holdingsText(bar, Basis.FRONT))
        assertNull(holdingsText(bar.copy(holdings = emptyList()), Basis.KR))
        assertEquals("9", formatTailPct(9.4))
        assertEquals("0.4", formatTailPct(0.42))
    }

    @Test
    fun prependedShiftKeepsTheSameDates() {
        val old = (10..20).map(d)
        assertEquals(5, prependedShift(old, (5..20).map(d)))
        // 새로고침으로 창이 하루 밀렸다
        assertEquals(-1, prependedShift(old, (11..21).map(d)))
        assertEquals(0, prependedShift(emptyList(), old))
    }
}
