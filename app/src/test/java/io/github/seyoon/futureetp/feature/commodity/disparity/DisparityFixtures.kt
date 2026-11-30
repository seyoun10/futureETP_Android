package io.github.seyoon.futureetp.feature.commodity.disparity

import io.github.seyoon.futureetp.core.api.model.Basis
import io.github.seyoon.futureetp.core.api.model.ChartWindow
import io.github.seyoon.futureetp.core.api.model.Direction
import io.github.seyoon.futureetp.core.api.model.DisparityBar
import io.github.seyoon.futureetp.core.api.model.DisparityChart
import io.github.seyoon.futureetp.core.api.model.Freshness
import io.github.seyoon.futureetp.core.api.model.Holding
import io.github.seyoon.futureetp.core.api.model.MaPeriod
import io.github.seyoon.futureetp.core.api.model.MarketState
import io.github.seyoon.futureetp.core.api.model.RareLevel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

fun disparityBar(
    tradeDate: LocalDate,
    close: Double,
    ma: Double? = close,
    inRoll: Boolean = false,
    holdings: List<Holding> = listOf(Holding(YearMonth.of(2026, 12), 1.0)),
): DisparityBar = DisparityBar(tradeDate, close, close + 1, close - 1, close, ma, 0.0, inRoll, holdings)

fun disparityChart(
    bars: List<DisparityBar>,
    basis: Basis = Basis.KR,
    hasMore: Boolean = false,
): DisparityChart =
    DisparityChart(
        freshness =
            Freshness(
                Instant.parse("2026-10-22T14:45:00Z"),
                LocalDate.of(2026, 10, 22),
                true,
                MarketState.OPEN,
                null,
            ),
        priceDecimals = 1,
        basis = basis,
        fallback = false,
        maPeriod = MaPeriod.MA200,
        window = ChartWindow.Y10,
        distribution = null,
        rareLevels =
            listOf(
                RareLevel(Direction.UP, 5.0, 10.0, null),
                RareLevel(Direction.UP, 25.0, 4.0, null),
                RareLevel(Direction.DOWN, 5.0, -10.0, null),
                RareLevel(Direction.DOWN, 25.0, -4.0, null),
            ),
        currentTail = null,
        provisional = false,
        bars = bars,
        hasMore = hasMore,
    )

/** [first]부터 하루씩 [count]개 봉(주말은 무시) */
fun barsFrom(
    first: LocalDate,
    count: Int,
): List<DisparityBar> = List(count) { disparityBar(first.plusDays(it.toLong()), 100.0 + it) }
