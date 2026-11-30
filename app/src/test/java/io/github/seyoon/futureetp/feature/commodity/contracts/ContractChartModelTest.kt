package io.github.seyoon.futureetp.feature.commodity.contracts

import io.github.seyoon.futureetp.core.theme.ChartColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ContractChartModelTest {
    private val dates = datesFrom(LocalDate.of(2026, 10, 19), 3)
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val jan = YearMonth.of(2027, 1)

    private val chart =
        contractsChart(
            dates,
            listOf(
                contractSeries(nov, listOf(2.5, 2.6, null)),
                contractSeries(dec, listOf(3.0, 3.1, 3.2), isFront = true),
                // 상장 전(앞 이틀)은 값이 없다
                contractSeries(jan, listOf(null, null, 10.25)),
            ),
        )

    @Test
    fun linesUseNaNGapsAndMaturityColors() {
        val model = contractChartModel(chart)
        assertTrue(model.lines[2].values[0].isNaN())
        assertEquals(10.25, model.lines[2].values[2], 0.0)
        assertEquals(listOf(0, 1, 2).map { ChartColors.contractLines[it] }, model.lines.map { it.color })
        assertEquals(listOf("NOV26", "DEC26", "JAN27"), model.legend.map { it.label })
        assertEquals(listOf(false, true, false), model.legend.map { it.isFront })
    }

    @Test
    fun sixthAndLaterLinesAreGray() {
        val many = contractsChart(dates, List(7) { contractSeries(nov.plusMonths(it.toLong()), listOf(1.0, 1.0, 1.0)) })
        val colors = contractChartModel(many).lines.map { it.color }
        assertEquals(ChartColors.contractLines.last(), colors[5])
        assertEquals(ChartColors.contractLines.last(), colors[6])
    }

    @Test
    fun envelopeAndCrosshairFollowLinesWithValues() {
        val model = contractChartModel(chart)
        assertEquals(listOf(3.0, 3.1, 10.25), model.hi.toList())
        assertEquals(listOf(2.5, 2.6, 3.2), model.lo.toList())
        // 그날 값이 있는 첫(만기가 가장 가까운) 선
        assertEquals(listOf(2.5, 2.6, 3.2), model.crosshairPrice.toList())
    }

    @Test
    fun widestPriceIsTheLongestLabelPerLine() {
        assertEquals(listOf(2.6, 3.2, 10.25), contractChartModel(chart).widestPrices)
    }

    @Test
    fun endLabelsUseTheLastValueInTheVisibleRange() {
        val labels = visibleEndLabels(chart, 0..2)
        assertEquals(listOf(2.6, 3.2, 10.25), labels.map { it.price })
        assertEquals(ChartColors.contractLines[1], labels[1].color)
        // 범위 안에 값이 없는 선은 라벨도 없다
        assertEquals(listOf(2.5, 3.0), visibleEndLabels(chart, 0..0).map { it.price })
    }

    @Test
    fun rollYieldUsesTheNearestAndFarthestPricedContracts() {
        // 10/19: NOV(11/20) 2.5, DEC(12/20) 3.0 → (2.5 / 3.0 − 1) × 365 / 30 × 100
        assertEquals((2.5 / 3.0 - 1) * 365 / 30 * 100, endsRollYieldPct(chart, 0)!!, 1e-9)
        // 10/21: NOV 값이 없어 DEC·JAN
        val days = 31.0
        assertEquals((3.2 / 10.25 - 1) * 365 / days * 100, endsRollYieldPct(chart, 2)!!, 1e-9)
    }

    @Test
    fun rollYieldNeedsTwoPositivePricesAndDistinctDates() {
        val one = contractsChart(dates.take(1), listOf(contractSeries(nov, listOf(2.5))))
        assertNull(endsRollYieldPct(one, 0))
        val negative =
            contractsChart(
                dates.take(1),
                listOf(contractSeries(nov, listOf(-1.0)), contractSeries(dec, listOf(3.0))),
            )
        assertNull(endsRollYieldPct(negative, 0))
        val sameDate =
            contractsChart(
                dates.take(1),
                listOf(
                    contractSeries(nov, listOf(2.5), lastTradeDate = LocalDate.of(2026, 11, 20)),
                    contractSeries(dec, listOf(3.0), lastTradeDate = LocalDate.of(2026, 11, 20)),
                ),
            )
        assertNull(endsRollYieldPct(sameDate, 0))
    }
}
