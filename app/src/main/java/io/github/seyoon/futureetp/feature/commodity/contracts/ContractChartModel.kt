package io.github.seyoon.futureetp.feature.commodity.contracts

import androidx.compose.ui.graphics.Color
import io.github.seyoon.futureetp.core.api.model.ContractsChart
import io.github.seyoon.futureetp.core.chart.ChartLine
import io.github.seyoon.futureetp.core.chart.PriceLabel
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.util.formatContractMonth
import io.github.seyoon.futureetp.core.util.formatPrice
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// C-c 응답 → LinesChart 입력(선 색, 끝값 라벨, y 자동 맞춤 범위)과 범례·롤 수익률(RN `contractChartModel.ts`). 모두 순수 함수다

/** 대표월물 표식(A 원자재 목록과 같다) */
const val FRONT_MARK = "●"

/** C-c 선 굵기(RN `SERIES_STROKE`) */
private const val CONTRACT_STROKE_DP = 1f

private const val DAYS_PER_YEAR = 365.0
private const val PERCENT = 100.0

/** 차트 위 선 색 범례 한 칸(만기순). 대표월물은 A처럼 ● 표식 */
data class LegendItem(
    val key: String,
    val color: Color,
    val label: String,
    val isFront: Boolean,
)

class ContractChartModel(
    val dates: List<LocalDate>,
    /** 월물마다 선 하나. 값이 없는 날(상장 전)은 NaN */
    val lines: List<ChartLine>,
    /** 날짜마다 그날 값이 있는 선들의 위·아래 끝. 값이 없으면 -∞·+∞ */
    val hi: DoubleArray,
    val lo: DoubleArray,
    /** 십자선 가로선 가격: 그날 값이 있는 첫 선(만기가 가장 가까운 월물). 없으면 NaN */
    val crosshairPrice: DoubleArray,
    /** 선마다 가장 긴 값. 이동해도 우측 라벨 자리가 바뀌지 않게 너비만 잰다 */
    val widestPrices: List<Double>,
    val legend: List<LegendItem>,
)

private fun lineColor(index: Int): Color = ChartColors.contractLines[minOf(index, ChartColors.contractLines.size - 1)]

fun contractChartModel(chart: ContractsChart): ContractChartModel {
    val n = chart.dates.size
    val lines =
        chart.contracts.mapIndexed { i, c ->
            ChartLine(DoubleArray(n) { d -> c.prices.getOrNull(d) ?: Double.NaN }, lineColor(i), CONTRACT_STROKE_DP)
        }
    val hi = DoubleArray(n) { Double.NEGATIVE_INFINITY }
    val lo = DoubleArray(n) { Double.POSITIVE_INFINITY }
    val crosshair = DoubleArray(n) { Double.NaN }
    for (line in lines) {
        line.values.forEachIndexed { d, v ->
            if (v.isNaN()) return@forEachIndexed
            if (v > hi[d]) hi[d] = v
            if (v < lo[d]) lo[d] = v
            if (crosshair[d].isNaN()) crosshair[d] = v
        }
    }
    val widest =
        chart.contracts.mapNotNull { c ->
            val values = c.prices.filterNotNull()
            if (values.isEmpty()) return@mapNotNull null
            val min = values.min()
            val max = values.max()
            val width = { v: Double -> formatPrice(v, chart.priceDecimals).length }
            if (width(min) > width(max)) min else max
        }
    val legend =
        chart.contracts.mapIndexed { i, c ->
            LegendItem(c.symbol, lineColor(i), formatContractMonth(c.contractMonth), c.isFront)
        }
    return ContractChartModel(chart.dates, lines, hi, lo, crosshair, widest, legend)
}

/**
 * 보이는 범위 [range]에서 각 선의 마지막 값(D-093). 월물은 차트 위 범례 색으로 구분한다.
 * 범위 안에 값이 없는 선은 보이지 않으므로 라벨도 없다
 */
fun visibleEndLabels(
    chart: ContractsChart,
    range: IntRange,
): List<PriceLabel> =
    chart.contracts.mapIndexedNotNull { i, c ->
        val last = minOf(range.last, c.prices.size - 1)
        val first = maxOf(range.first, 0)
        (last downTo first).firstNotNullOfOrNull { c.prices[it] }?.let { PriceLabel(c.symbol, it, lineColor(i)) }
    }

/**
 * 그날 양끝 월물(값이 있는 가장 가까운·먼 만기)의 연환산 롤 수익률(%, D-118).
 * (near / far − 1) × 365 / 두 최종 거래일 사이 일수 × 100. 양수 = 백워데이션(롤 이익)으로 C-b와 부호가 같다.
 * 값이 있는 월물이 둘 미만이거나 값이 0 이하이거나 최종 거래일이 같으면 null
 */
fun endsRollYieldPct(
    chart: ContractsChart,
    index: Int,
): Double? {
    val priced =
        chart.contracts
            .mapNotNull { c -> c.prices.getOrNull(index)?.let { it to c.lastTradeDate } }
            .sortedBy { it.second }
    val (nearPrice, nearDate) = priced.firstOrNull() ?: return null
    val (farPrice, farDate) = priced.last()
    val days = ChronoUnit.DAYS.between(nearDate, farDate)
    // 값이 하나뿐이면 near = far라 일수가 0이다
    val valid = nearPrice > 0 && farPrice > 0 && days > 0
    return if (valid) (nearPrice / farPrice - 1) * DAYS_PER_YEAR / days * PERCENT else null
}
