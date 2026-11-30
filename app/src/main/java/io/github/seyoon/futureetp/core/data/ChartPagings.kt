package io.github.seyoon.futureetp.core.data

import io.github.seyoon.futureetp.core.api.model.ContractsChart
import io.github.seyoon.futureetp.core.api.model.DisparityChart
import java.time.Instant
import java.time.LocalDate

/** C-a: 이전 페이지 봉을 앞에 붙인다. 더 받을지는 가장 이른 페이지를 따른다 */
object DisparityPaging : ChartPaging<DisparityChart> {
    override fun nextBefore(chart: DisparityChart): LocalDate? =
        if (chart.hasMore) chart.bars.firstOrNull()?.tradeDate else null

    override fun prepend(
        latest: DisparityChart,
        older: DisparityChart,
    ): DisparityChart = latest.copy(bars = older.bars + latest.bars, hasMore = older.hasMore)

    override fun nextUpdateAt(chart: DisparityChart): Instant? = chart.freshness.nextUpdateAt
}

/**
 * C-c(RN `mergeContractPages`): 최근 쪽 값에 이전 페이지의 날짜·가격을 앞에 붙인다. 월물은 최근 쪽 목록을 따르고,
 * 이전 페이지에 없는 월물은 그 구간을 null로 채운다
 */
object ContractsPaging : ChartPaging<ContractsChart> {
    override fun nextBefore(chart: ContractsChart): LocalDate? = if (chart.hasMore) chart.dates.firstOrNull() else null

    override fun prepend(
        latest: ContractsChart,
        older: ContractsChart,
    ): ContractsChart {
        val olderBySymbol = older.contracts.associateBy { it.symbol }
        val gap = List(older.dates.size) { null }
        return latest.copy(
            dates = older.dates + latest.dates,
            contracts =
                latest.contracts.map { c ->
                    c.copy(prices = (olderBySymbol[c.symbol]?.prices ?: gap) + c.prices)
                },
            hasMore = older.hasMore,
        )
    }

    override fun nextUpdateAt(chart: ContractsChart): Instant? = chart.freshness.nextUpdateAt
}
