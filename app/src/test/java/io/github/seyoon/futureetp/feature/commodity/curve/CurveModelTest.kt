package io.github.seyoon.futureetp.feature.commodity.curve

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class CurveModelTest {
    private val today = LocalDate.of(2026, 10, 22)

    @Test
    fun baseDateButtonAlwaysShowsTheYear() {
        assertEquals("2026/10/21", formatFullDate(LocalDate.of(2026, 10, 21)))
    }

    @Test
    fun legendDatesDropTheYearOnlyInTheCurrentYear() {
        assertEquals("10/21", formatLegendDate(LocalDate.of(2026, 10, 21), today))
        assertEquals("2024/03/15", formatLegendDate(LocalDate.of(2024, 3, 15), today))
    }

    @Test
    fun curvePctUsesOneDecimalAndNoSignForZero() {
        assertEquals("+0.5%", formatCurvePct(0.51))
        assertEquals("-1.0%", formatCurvePct(-0.96))
        assertEquals("0.0%", formatCurvePct(-0.04))
    }

    @Test
    fun weekdayFollowsTheLocale() {
        val friday = LocalDate.of(2026, 10, 16)
        assertEquals("금", formatWeekday(friday, Locale.KOREAN))
        assertEquals("Fri", formatWeekday(friday, Locale.ENGLISH))
    }

    @Test
    fun theLatestBaseDateUsesTheDefaultRequest() {
        assertNull(requestFor(CURVE_MAX, CURVE_MAX))
        assertEquals(LocalDate.of(2026, 10, 20), requestFor(LocalDate.of(2026, 10, 20), CURVE_MAX))
    }

    @Test
    fun chartPointsKeepMissingValuesAndUseShortMonthLabels() {
        val dec = YearMonth.of(2026, 12)
        val data = curveChartData(curve(points = listOf(curvePoint(dec, 3.1, null, null))))
        val p = data.points.single()
        assertEquals("2612", p.label)
        assertEquals(3.1, p.base)
        assertNull(p.current)
        assertEquals(1, data.pctDecimals)
        assertEquals("+1.2%", data.formatPct(1.23))
    }
}
