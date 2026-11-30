package io.github.seyoon.futureetp.core.data

import io.github.seyoon.futureetp.core.api.model.ContractsChart
import io.github.seyoon.futureetp.feature.commodity.contracts.contractSeries
import io.github.seyoon.futureetp.feature.commodity.contracts.contractsChart
import io.github.seyoon.futureetp.feature.commodity.contracts.datesFrom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

private const val MINUTE = 60_000L

@OptIn(ExperimentalCoroutinesApi::class)
class ChartCacheTest {
    private var time = 0L
    private val cache = ChartCache(now = { time })

    @Test
    fun entriesExpireAnHourAfterTheLastPutOrRelease() {
        cache.put("a", Cached("A", updatedAt = 0))
        time = 50 * MINUTE
        cache.release("a")
        time = 105 * MINUTE
        assertEquals("A", cache.get<String>("a")?.data)
        time = 111 * MINUTE
        assertNull(cache.get<String>("a"))
    }

    @Test
    fun clearDropsEverything() {
        cache.put("a", Cached("A", updatedAt = 0))
        cache.clear()
        assertNull(cache.get<String>("a"))
    }

    @Test
    fun staleOnceNextUpdatePassesOrWhenUnknown() {
        val next = Instant.ofEpochMilli(10 * MINUTE)
        assertTrue(!isChartStale(next, 9 * MINUTE))
        assertTrue(isChartStale(next, 10 * MINUTE))
        assertTrue(isChartStale(null, 0))
    }

    private val nov = YearMonth.of(2026, 11)

    /** 최근 3년(hasMore)과 그 이전 3년 두 페이지, 다음 배치는 [nextUpdateMs] */
    private fun page(
        before: LocalDate?,
        nextUpdateMs: Long,
    ): ContractsChart {
        val chart =
            if (before == null) {
                contractsChart(
                    datesFrom(LocalDate.of(2026, 10, 20), 2),
                    listOf(contractSeries(nov, listOf(1.0, 2.0))),
                    true,
                )
            } else {
                contractsChart(datesFrom(LocalDate.of(2026, 10, 18), 2), listOf(contractSeries(nov, listOf(0.5, 0.8))))
            }
        return chart.copy(freshness = chart.freshness.copy(nextUpdateAt = Instant.ofEpochMilli(nextUpdateMs)))
    }

    private val requests = mutableListOf<LocalDate?>()

    private fun TestScope.pages(
        scope: CoroutineScope,
        nextUpdateMs: Long = 30 * MINUTE,
    ): ChartPages<ContractsChart> =
        ChartPages(
            scope,
            ContractsPaging,
            fetchPage = { before ->
                requests += before
                page(before, nextUpdateMs)
            },
            now = { testScheduler.currentTime },
            cache = cache.slot("contracts"),
        ).also { runCurrent() }

    @Test
    fun freshCacheIsShownWithoutFetchingAndKeepsOlderPages() =
        runTest {
            time = 0
            val first = Job()
            val p = pages(CoroutineScope(coroutineContext + first))
            p.fetchOlder()
            runCurrent()
            assertEquals(listOf(null, LocalDate.of(2026, 10, 20)), requests)
            first.cancel()

            requests.clear()
            val second = Job()
            val again = pages(CoroutineScope(coroutineContext + second))
            assertEquals(emptyList<LocalDate?>(), requests)
            assertEquals(
                4,
                again.query.state.value.data
                    ?.dates
                    ?.size,
            )
            second.cancel()
        }

    @Test
    fun staleCacheIsShownWhileRefetchingAllPages() =
        runTest {
            val first = Job()
            pages(CoroutineScope(coroutineContext + first)).fetchOlder()
            runCurrent()
            first.cancel()

            advanceTimeBy(31 * MINUTE)
            requests.clear()
            val second = Job()
            val again = pages(CoroutineScope(coroutineContext + second), nextUpdateMs = 90 * MINUTE)
            assertEquals(listOf(null, LocalDate.of(2026, 10, 20)), requests)
            assertEquals(
                4,
                again.query.state.value.data
                    ?.dates
                    ?.size,
            )
            second.cancel()
            coroutineContext.cancelChildren()
        }
}
