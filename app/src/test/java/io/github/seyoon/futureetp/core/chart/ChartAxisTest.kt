package io.github.seyoon.futureetp.core.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class ChartAxisTest {
    @Test
    fun niceTicksUseOneTwoFiveSteps() {
        assertEquals(listOf(2.8, 3.0, 3.2, 3.4), niceTicks(2.7, 3.5, 5))
        assertEquals(listOf(62.0, 64.0, 66.0, 68.0, 70.0, 72.0, 74.0), niceTicks(61.3, 74.9, 6))
        assertEquals(listOf(2400.0, 2450.0, 2500.0, 2550.0, 2600.0), niceTicks(2400.0, 2600.0, 5))
        assertEquals(listOf(70.0), niceTicks(70.0, 70.0, 5))
    }

    @Test
    fun logTicksPickDigitsTimesPowersOrFallBackToLinear() {
        // 2.4~5.8: 3·4·5(6개의 반 이상)
        assertEquals(listOf(3.0, 4.0, 5.0), logTicks(2.4, 5.8, 6))
        // 3.0~3.5: k×10ⁿ가 없어 선형
        assertEquals(listOf(3.0, 3.1, 3.2, 3.3, 3.4, 3.5), logTicks(3.0, 3.5, 6))
        // 0.5~3,000: 10배 단위가 count보다 좁으면 k×10ⁿ 전부
        assertEquals(9, logTicks(1.0, 9.0, 6).size)
        // 10배 단위가 count 이상이면 10ⁿ 눈금
        assertEquals(listOf(1.0, 10.0, 100.0, 1000.0, 1e4, 1e5, 1e6), logTicks(1.0, 1e6, 6))
    }

    @Test
    fun tickDecimalsFollowTheNarrowestStep() {
        assertEquals(1, tickDecimals(listOf(2.8, 3.0, 3.2), 3))
        assertEquals(0, tickDecimals(listOf(2400.0, 2450.0), 1))
        assertEquals(2, tickDecimals(listOf(2.905, 2.91), 2))
        assertEquals(2, tickDecimals(listOf(70.0), 2))
        // 1.2 - 1.1 = 0.0999…라 보정 없이는 2자리가 된다
        assertEquals(1, tickDecimals(listOf(1.0, 1.1, 1.2), 3))
        assertEquals(1, tickDecimals(listOf(2795.8, 2795.9, 2796.0), 2))
        assertEquals(2, tickDecimals(listOf(3.65, 3.66, 3.67), 4))
    }

    @Test
    fun labelsClampInsideAndOverlap() {
        assertEquals(7f, clampLabelY(0f, 14f, 0f, 500f))
        assertEquals(250f, clampLabelY(250f, 14f, 0f, 500f))
        assertEquals(493f, clampLabelY(500f, 14f, 0f, 500f))
        assertTrue(overlapsAny(110f, floatArrayOf(100f), 14f))
        assertTrue(!overlapsAny(114f, floatArrayOf(100f), 14f))
    }

    @Test
    fun stackLabelsPushesDownThenBackUp() {
        assertEquals(
            listOf(1 to 100f, 0 to 114f, 2 to 200f),
            stackLabels(floatArrayOf(105f, 100f, 200f), 14f, 0f, 500f),
        )
        assertEquals(
            listOf(465f, 479f, 493f),
            stackLabels(floatArrayOf(490f, 495f, 500f), 14f, 0f, 500f).map { it.second },
        )
        // 차트 밖 라벨은 뺀다
        assertEquals(listOf(1, 2), stackLabels(floatArrayOf(-5f, 50f, 55f), 14f, 0f, 500f).map { it.first })
    }

    private val dates: List<LocalDate> =
        generateSequence(LocalDate.of(2010, 6, 1)) { it.plusDays(1) }
            .filter { it.dayOfWeek != DayOfWeek.SATURDAY && it.dayOfWeek != DayOfWeek.SUNDAY }
            .take(4000)
            .toList()

    private fun indexOf(date: String) = dates.indexOfFirst { it >= LocalDate.parse(date) }

    @Test
    fun monthTicksAreMonthlyWhenThereIsRoom() {
        val ticks = monthTicks(dates, indexOf("2010-11-01"), indexOf("2011-03-15"), 10.0)
        assertEquals(listOf(2010 to 11, 2010 to 12, 2011 to 1, 2011 to 2, 2011 to 3), ticks.map { it.year to it.month })
    }

    @Test
    fun monthTicksWidenTheStepKeepingJanuary() {
        val ticks = monthTicks(dates, indexOf("2010-11-01"), indexOf("2011-08-15"), 30.0)
        assertEquals(listOf(2010 to 11, 2011 to 1, 2011 to 3, 2011 to 5, 2011 to 7), ticks.map { it.year to it.month })
    }

    @Test
    fun monthTicksStayApartOverLongRanges() {
        val ticks = monthTicks(dates, 0, dates.size - 1, 300.0)
        assertTrue(ticks.isNotEmpty())
        ticks.zipWithNext().forEach { (a, b) -> assertTrue(b.index - a.index >= 300) }
        for (t in monthTicks(dates, 0, 500, 1.0)) assertNotEquals(dates[t.index - 1].month, dates[t.index].month)
    }

    @Test
    fun monthLabelIsTheYearInJanuary() {
        val names = (1..12).map { "m$it" }
        assertEquals("2027", monthTickLabel(MonthTick(0, 2027, 1), names))
        assertEquals("m3", monthTickLabel(MonthTick(0, 2027, 3), names))
    }

    @Test
    fun nearestPeriodComparesRatios() {
        assertEquals(ChartPeriod.M6, nearestPeriod(126, 4000))
        assertEquals(ChartPeriod.M6, nearestPeriod(140, 4000))
        assertEquals(ChartPeriod.M2, nearestPeriod(30, 4000))
        assertEquals(ChartPeriod.M12, nearestPeriod(1000, 4000))
        // 봉 150개: 8M·10M·12M은 모두 150개로 같아 짧은 기간
        assertEquals(ChartPeriod.M8, nearestPeriod(150, 150))
        assertEquals(ChartPeriod.M6, nearestPeriod(120, 150))
    }

    @Test
    fun extremeTagTopAvoidsTheGuideLine() {
        val place = { high: Boolean, y: Float, line: Float? -> extremeTagTop(high, y, 14f, 3f, line, 0f, 500f) }
        assertEquals(183f, place(true, 200f, null))
        assertEquals(203f, place(false, 200f, null))
        assertEquals(183f, place(true, 200f, 300f))
        assertEquals(203f, place(false, 200f, 100f))
        assertEquals(173f, place(true, 200f, 190f))
        assertEquals(213f, place(false, 200f, 210f))
        assertEquals(11f, place(true, 10f, 8f))
        assertEquals(473f, place(false, 495f, 490f))
    }

    @Test
    fun extremeTagLeftKeepsTheArrowOnTheBar() {
        val place = { high: Boolean, x: Float -> extremeTagLeft(high, x, 100f, 10f, 0f, 500f) }
        assertEquals(TagPlacement(155f, false), place(true, 250f))
        assertEquals(TagPlacement(245f, true), place(false, 250f))
        assertEquals(TagPlacement(35f, true), place(true, 40f))
        assertEquals(TagPlacement(365f, false), place(false, 460f))
        assertEquals(TagPlacement(0f, true), place(true, 3f))
        assertEquals(TagPlacement(400f, false), place(false, 498f))
        assertEquals(TagPlacement(20f, true), extremeTagLeft(true, 50f, 100f, 10f, 0f, 120f))
        assertEquals(TagPlacement(0f, false), extremeTagLeft(true, 80f, 100f, 10f, 0f, 120f))
    }

    private val area = ChartRect(0f, 0f, 400f, 600f)

    /** x 10마다 세로 구간 하나씩 */
    private fun marks(yAt: (Float) -> Pair<Float, Float>?) =
        { x0: Float, x1: Float, visit: (Float, Float) -> Unit ->
            var x = kotlin.math.ceil(x0 / 10f) * 10f
            while (x <= x1) {
                yAt(x)?.let { visit(it.first, it.second) }
                x += 10f
            }
        }

    @Test
    fun detailCornerAvoidsMarksAndTheCrosshair() {
        val none = marks { null }
        assertEquals(DetailCorner(top = true, left = false), leastCoveredCorner(area, 100f, 100f, 50f, none))
        assertEquals(DetailCorner(top = true, left = true), leastCoveredCorner(area, 100f, 100f, 350f, none))
        assertEquals(
            DetailCorner(top = false, left = false),
            leastCoveredCorner(area, 100f, 100f, 50f, marks { 0f to 200f }),
        )
        val rightFull = marks { x -> if (x >= 300f) 0f to 600f else null }
        assertEquals(DetailCorner(top = true, left = true), leastCoveredCorner(area, 100f, 100f, 150f, rightFull))
        assertEquals(DetailCorner(top = true, left = false), leastCoveredCorner(area, 100f, 100f, 50f, rightFull))
    }
}
