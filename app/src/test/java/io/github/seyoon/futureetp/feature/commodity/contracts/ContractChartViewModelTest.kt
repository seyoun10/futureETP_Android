@file:OptIn(ExperimentalCoroutinesApi::class)

package io.github.seyoon.futureetp.feature.commodity.contracts

import io.github.seyoon.futureetp.core.api.model.ContractsChart
import io.github.seyoon.futureetp.core.api.model.ContractsQuery
import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartPeriod
import io.github.seyoon.futureetp.feature.commodity.OLDER_TIMEOUT_MS
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

private val LATEST_FIRST: LocalDate = LocalDate.of(2023, 1, 1)
private const val PAGE = 300
private val NOV: YearMonth = YearMonth.of(2026, 11)

class ContractChartViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val requests = mutableListOf<ContractsQuery>()
    private val olderGates = ArrayDeque<CompletableDeferred<Unit>>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun page(query: ContractsQuery): ContractsChart {
        requests += query
        val before = query.before
        if (before == null) {
            return contractsChart(datesFrom(LATEST_FIRST, PAGE), listOf(contractSeries(NOV, List(PAGE) { 2.0 })), true)
        }
        olderGates.removeFirstOrNull()?.await()
        return contractsChart(
            datesFrom(before.minusDays(PAGE.toLong()), PAGE),
            listOf(contractSeries(NOV, List(PAGE) { 1.0 })),
        )
    }

    private fun TestScope.viewModel(): ContractChartViewModel =
        ContractChartViewModel(fetch = ::page, now = { testScheduler.currentTime }, modelDispatcher = dispatcher).also {
            it.viewport.plotWidth = 1000f
            runCurrent()
        }

    private fun ContractChartViewModel.zoomOutToTheStart() {
        viewport.beginGesture(ChartGesture.ZOOM)
        viewport.pinch(0.01f, 500f, 500f)
        viewport.endGesture()
    }

    @Test
    fun firstPageFitsTheDefaultPeriod() =
        runTest(dispatcher) {
            val vm = viewModel()
            assertEquals(ContractsQuery(), requests.single())
            assertEquals(
                PAGE,
                vm.model.value
                    ?.dates
                    ?.size,
            )
            assertEquals(ChartPeriod.DEFAULT, vm.period.value)
            assertEquals((PAGE - ChartPeriod.DEFAULT.bars).toDouble(), vm.viewport.window.first, 1e-9)
        }

    @Test
    fun seeingTheOldestDatePrependsOlderPricesKeepingTheView() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.zoomOutToTheStart()
            assertTrue(vm.loadingOlder.value)
            runCurrent()
            assertEquals(LATEST_FIRST, requests.last().before)
            val model = vm.model.value!!
            assertEquals(2 * PAGE, model.dates.size)
            assertEquals(1.0, model.lines[0].values[0], 0.0)
            assertEquals(PAGE.toDouble(), vm.viewport.window.first, 1e-9)
            assertFalse(vm.loadingOlder.value)
        }

    @Test
    fun slowOlderPageShowsTheFailedAlert() =
        runTest(dispatcher) {
            val vm = viewModel()
            olderGates += CompletableDeferred()
            vm.zoomOutToTheStart()
            advanceTimeBy(OLDER_TIMEOUT_MS + 1)
            assertFalse(vm.loadingOlder.value)
            assertTrue(vm.olderFailed.value)
            vm.dismissOlderFailed()
            assertFalse(vm.olderFailed.value)
        }
}
