package io.github.seyoon.futureetp.feature.commodity.disparity

import io.github.seyoon.futureetp.core.api.model.Basis
import io.github.seyoon.futureetp.core.api.model.Direction
import io.github.seyoon.futureetp.core.api.model.DisparityBar
import io.github.seyoon.futureetp.core.api.model.DisparityChart
import io.github.seyoon.futureetp.core.api.model.Holding
import io.github.seyoon.futureetp.core.api.model.RareLevel
import io.github.seyoon.futureetp.core.chart.CandleSeries
import io.github.seyoon.futureetp.core.chart.ChartLine
import io.github.seyoon.futureetp.core.chart.PriceLabel
import io.github.seyoon.futureetp.core.chart.RollMarks
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.util.formatContractMonth
import io.github.seyoon.futureetp.core.util.formatRareLevel
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

// C-a 응답 → CandleChart 입력(RN `disparitySeries.ts`·`disparityChartModel.ts`, screens.md C-a, D-086). 모두 순수 함수다

/** OHLC가 모두 있는 봉. 산출 불가일은 차트에서 뺀다(x는 봉 순번이라 빈칸 없이 이어진다) */
data class ChartBar(
    val tradeDate: LocalDate,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val ma: Double?,
    val disparity: Double?,
    val inRoll: Boolean,
    val holdings: List<Holding>,
)

fun chartBars(bars: List<DisparityBar>): List<ChartBar> =
    bars.mapNotNull { b ->
        val open = b.open ?: return@mapNotNull null
        val high = b.high ?: return@mapNotNull null
        val low = b.low ?: return@mapNotNull null
        val close = b.close ?: return@mapNotNull null
        ChartBar(b.tradeDate, open, high, low, close, b.ma, b.disparity, b.inRoll, b.holdings)
    }

/**
 * rare-level 밴드 하나: 이평선(t) × (1 + 레벨 이격도/100), 이평선이 없는 날은 NaN.
 * [rank] 0 = 가장 덜 드문 레벨(옅음) … 레벨 수−1 = 가장 드문 레벨(진함). 색은 레벨 값이 아니라 순위로 고른다
 */
class BandLine(
    val direction: Direction,
    val level: Double,
    val rank: Int,
    val values: DoubleArray,
) {
    val key: String get() = "${direction.name}-${formatRareLevel(level)}"
}

fun bandLines(
    bars: List<ChartBar>,
    rareLevels: List<RareLevel>,
): List<BandLine> =
    rareLevels.map { line ->
        // 응답은 방향마다 레벨 오름차순이라, 같은 방향 안에서 작은 레벨(드묾)일수록 순위가 높다
        val same = rareLevels.filter { it.direction == line.direction }
        val rank = same.size - 1 - same.indexOfFirst { it.level == line.level }
        BandLine(
            line.direction,
            line.level,
            rank,
            DoubleArray(bars.size) { i -> bars[i].ma?.let { it * (1 + line.disparity / PERCENT) } ?: Double.NaN },
        )
    }

/** 롤 기간 음영 구간(한국형·미국형). 이어진 롤 중 봉을 구간 하나로 묶는다 */
fun rollSegments(bars: List<ChartBar>): List<IntRange> {
    val segments = mutableListOf<IntRange>()
    bars.forEachIndexed { i, b ->
        if (!b.inRoll) return@forEachIndexed
        val last = segments.lastOrNull()
        if (last != null && last.last == i - 1) segments[segments.size - 1] = last.first..i else segments += i..i
    }
    return segments
}

/**
 * 대표월물 전환일 봉 순번 → 새 월물(전환일 세로 점선, 새 월물명은 십자선 상세, D-103). 봉 t의 보유 월물은 t−1 종가 뒤 비중이라
 * 보유 월물이 바뀐 봉의 바로 앞 봉(옛 월물의 마지막 날)이 전환일이다
 */
fun frontSwitches(bars: List<ChartBar>): Map<Int, YearMonth> =
    buildMap {
        for (i in 1 until bars.size) {
            val prev = bars[i - 1].holdings.firstOrNull()?.contractMonth
            val cur = bars[i].holdings.firstOrNull()?.contractMonth
            if (prev != null && cur != null && prev != cur) put(i - 1, cur)
        }
    }

/** 보이는 봉 [range]의 최고가·최저가 봉과 현재가(마지막 봉 종가) 기준 저점대비(LC)·고점대비(HC) % */
data class VisibleStats(
    val highIndex: Int,
    val lowIndex: Int,
    val fromLowPct: Double,
    val fromHighPct: Double,
)

fun visibleStats(
    bars: List<ChartBar>,
    range: IntRange,
): VisibleStats? {
    val current = bars.lastOrNull()
    val inBars = !range.isEmpty() && range.first >= 0 && range.last < bars.size
    if (current == null || !inBars) return null
    var high = range.first
    var low = range.first
    for (i in range) {
        if (bars[i].high > bars[high].high) high = i
        if (bars[i].low < bars[low].low) low = i
    }
    return VisibleStats(
        high,
        low,
        (current.close / bars[low].low - 1) * PERCENT,
        (current.close / bars[high].high - 1) * PERCENT,
    )
}

/** 십자선 상세에 쓰는 선 이름: 이평선, 또는 rare-level 방향·레벨 */
sealed interface LineLabel {
    data object Ma : LineLabel

    data class Band(
        val direction: Direction,
        val level: Double,
    ) : LineLabel
}

class DisparityLine(
    val key: String,
    val line: ChartLine,
    val label: LineLabel,
)

class DisparityChartModel(
    val bars: List<ChartBar>,
    val series: CandleSeries,
    val dates: List<LocalDate>,
    /** 밴드를 먼저, 이평선을 마지막에 그려 밴드 위에 오게 한다 */
    val lines: List<DisparityLine>,
    val roll: RollMarks,
    /** 대표월물 전환일 봉 순번 → 새 월물명(십자선 상세용) */
    val frontSwitchAt: Map<Int, String>,
)

private const val MA_STROKE = 2.5f
private const val BAND_STROKE = 1f

private fun bandColor(rank: Int) = ChartColors.rareLevels[rank.coerceAtMost(ChartColors.rareLevels.size - 1)]

fun disparityChartModel(chart: DisparityChart): DisparityChartModel {
    val bars = chartBars(chart.bars)
    val bands = bandLines(bars, chart.rareLevels)
    val ma = DoubleArray(bars.size) { bars[it].ma ?: Double.NaN }
    val lines =
        bands.map {
            DisparityLine(
                it.key,
                ChartLine(it.values, bandColor(it.rank), BAND_STROKE),
                LineLabel.Band(it.direction, it.level),
            )
        } +
            DisparityLine("ma", ChartLine(ma, ChartColors.movingAverage, MA_STROKE), LineLabel.Ma)
    // 실제로 그린 기준값의 롤 정보만: 한국형·미국형은 음영, 대표월물은 전환일 세로 점선(screens.md C-a 롤 표시)
    val switches = if (chart.basis == Basis.FRONT) frontSwitches(bars) else emptyMap()
    val roll =
        if (chart.basis ==
            Basis.FRONT
        ) {
            RollMarks(emptyList(), switches.keys.sorted())
        } else {
            RollMarks(rollSegments(bars), emptyList())
        }
    return DisparityChartModel(
        bars = bars,
        series = candleSeries(bars, lines.map { it.line.values }),
        dates = bars.map { it.tradeDate },
        lines = lines,
        roll = roll,
        frontSwitchAt = switches.mapValues { formatContractMonth(it.value) },
    )
}

/** 봉마다 그 봉 위 선까지 포함한 위·아래 끝 가격(y 자동 맞춤이 봉과 선을 모두 넣게, RN `chartEnvelope`) */
private fun candleSeries(
    bars: List<ChartBar>,
    lines: List<DoubleArray>,
): CandleSeries {
    val hi = DoubleArray(bars.size) { bars[it].high }
    val lo = DoubleArray(bars.size) { bars[it].low }
    for (values in lines) {
        for (i in bars.indices) {
            val v = values[i]
            if (v.isNaN()) continue
            if (v > hi[i]) hi[i] = v
            if (v < lo[i]) lo[i] = v
        }
    }
    return CandleSeries(
        DoubleArray(bars.size) { bars[it].open },
        DoubleArray(bars.size) { bars[it].high },
        DoubleArray(bars.size) { bars[it].low },
        DoubleArray(bars.size) { bars[it].close },
        hi,
        lo,
    )
}

/**
 * y축 특수 라벨: 마지막 봉 종가(흰색), 봉 [index](보이는 마지막 봉)의 종가(회색)와 이평선·rare-level 값(선 색).
 * 보이는 마지막 봉이 마지막 봉이면 종가는 흰색 하나만
 */
fun priceLabelsAt(
    model: DisparityChartModel,
    index: Int,
): List<PriceLabel> {
    val bar = model.bars.getOrNull(index) ?: return emptyList()
    val last = model.bars.last()
    return buildList {
        add(PriceLabel("last", last.close, ChartColors.lastPrice))
        if (index != model.bars.size - 1) add(PriceLabel("current", bar.close, ChartColors.currentPrice))
        for (line in model.lines) {
            val price = line.line.values[index]
            if (!price.isNaN()) add(PriceLabel(line.key, price, line.line.color))
        }
    }
}

/** 십자선 상세의 월물 구성: 대표월물은 월물명, 한국형·미국형은 `DEC26 60% · JAN27 40%`. 보유 월물이 없으면 null */
fun holdingsText(
    bar: ChartBar,
    basis: Basis,
): String? =
    when {
        bar.holdings.isEmpty() -> null
        basis == Basis.FRONT -> formatContractMonth(bar.holdings.first().contractMonth)
        else ->
            bar.holdings.joinToString(" · ") {
                "${formatContractMonth(it.contractMonth)} ${Math.round(
                    it.weight * PERCENT,
                )}%"
            }
    }

/** 꼬리 백분위 표시값. 1% 미만은 소수 첫째 자리까지 보여 0%로 뭉개지지 않게 한다 */
fun formatTailPct(pct: Double): String =
    if (pct < 1) String.format(Locale.ROOT, "%.1f", pct) else Math.round(pct).toString()
