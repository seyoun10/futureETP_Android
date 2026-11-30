package io.github.seyoon.futureetp.feature.commodity.contracts

import io.github.seyoon.futureetp.core.api.model.ContractSeries
import io.github.seyoon.futureetp.core.api.model.ContractsChart
import io.github.seyoon.futureetp.core.api.model.Freshness
import io.github.seyoon.futureetp.core.api.model.MarketState
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

fun contractSeries(
    month: YearMonth,
    prices: List<Double?>,
    isFront: Boolean = false,
    lastTradeDate: LocalDate = month.atDay(20),
): ContractSeries = ContractSeries("NG${month.monthValue}${month.year % 100}", month, lastTradeDate, isFront, prices)

fun contractsChart(
    dates: List<LocalDate>,
    contracts: List<ContractSeries>,
    hasMore: Boolean = false,
    provisional: Boolean = false,
): ContractsChart =
    ContractsChart(
        freshness =
            Freshness(
                Instant.parse("2026-10-22T14:45:00Z"),
                LocalDate.of(2026, 10, 22),
                true,
                MarketState.OPEN,
                null,
            ),
        priceDecimals = 3,
        dates = dates,
        hasMore = hasMore,
        provisional = provisional,
        contracts = contracts,
    )

/** [first]부터 하루씩 [count]일 */
fun datesFrom(
    first: LocalDate,
    count: Int,
): List<LocalDate> = List(count) { first.plusDays(it.toLong()) }
