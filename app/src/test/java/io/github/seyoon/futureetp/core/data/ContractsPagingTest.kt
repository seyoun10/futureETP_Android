package io.github.seyoon.futureetp.core.data

import io.github.seyoon.futureetp.feature.commodity.contracts.contractSeries
import io.github.seyoon.futureetp.feature.commodity.contracts.contractsChart
import io.github.seyoon.futureetp.feature.commodity.contracts.datesFrom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ContractsPagingTest {
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val jan = YearMonth.of(2027, 1)
    private val latest =
        contractsChart(
            datesFrom(LocalDate.of(2026, 10, 20), 2),
            listOf(contractSeries(nov, listOf(1.0, 2.0)), contractSeries(jan, listOf(5.0, 6.0))),
            hasMore = true,
        )

    @Test
    fun nextBeforeIsTheEarliestDateWhileMoreRemain() {
        assertEquals(LocalDate.of(2026, 10, 20), ContractsPaging.nextBefore(latest))
        assertNull(ContractsPaging.nextBefore(latest.copy(hasMore = false)))
    }

    @Test
    fun prependKeepsLatestContractsAndFillsMissingOnesWithNull() {
        val older =
            contractsChart(
                datesFrom(LocalDate.of(2026, 10, 18), 2),
                // DEC는 최근 쪽 목록에 없어 버리고, JAN은 이전 페이지에 없어 null로 채운다
                listOf(contractSeries(nov, listOf(0.5, 0.8)), contractSeries(dec, listOf(9.0, 9.0))),
                hasMore = false,
            )
        val merged = ContractsPaging.prepend(latest, older)
        assertEquals(datesFrom(LocalDate.of(2026, 10, 18), 4), merged.dates)
        assertEquals(listOf(nov, jan), merged.contracts.map { it.contractMonth })
        assertEquals(listOf(0.5, 0.8, 1.0, 2.0), merged.contracts[0].prices)
        assertEquals(listOf(null, null, 5.0, 6.0), merged.contracts[1].prices)
        assertFalse(merged.hasMore)
    }
}
