@file:OptIn(ExperimentalCoroutinesApi::class)

package io.github.seyoon.futureetp.feature.commodity.disparity

import io.github.seyoon.futureetp.core.api.model.AppLanguage
import io.github.seyoon.futureetp.core.api.model.Basis
import io.github.seyoon.futureetp.core.api.model.ChartWindow
import io.github.seyoon.futureetp.core.api.model.DeviceSettings
import io.github.seyoon.futureetp.core.api.model.DisparityChart
import io.github.seyoon.futureetp.core.api.model.DisparityQuery
import io.github.seyoon.futureetp.core.api.model.MaPeriod
import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartPeriod
import io.github.seyoon.futureetp.core.data.SettingsRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

private val settings =
    DeviceSettings(
        locale = AppLanguage.KO,
        timezone = "Asia/Seoul",
        basis = Basis.KR,
        maPeriod = MaPeriod.MA200,
        window = ChartWindow.Y10,
        rareLevels = listOf(1.0, 2.0, 4.0, 8.0, 16.0),
        alertCommodity = null,
        quietTime = null,
    )

private val LATEST_FIRST: LocalDate = LocalDate.of(2023, 1, 1)
private const val PAGE = 300

class DisparityChartViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val requests = mutableListOf<DisparityQuery>()

    /** 이전 페이지 요청마다 다음 응답을 기다린다(없으면 바로 준다) */
    private val olderGates = ArrayDeque<CompletableDeferred<Result<Unit>>>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun page(query: DisparityQuery): DisparityChart {
        requests += query
        val before = query.before ?: return disparityChart(barsFrom(LATEST_FIRST, PAGE), hasMore = true)
        olderGates.removeFirstOrNull()?.await()?.getOrThrow()
        return disparityChart(barsFrom(before.minusDays(PAGE.toLong()), PAGE), hasMore = false)
    }

    private fun TestScope.viewModel(): DisparityChartViewModel {
        val repo = SettingsRepository(backgroundScope, fetch = { settings }, patch = { settings })
        return DisparityChartViewModel(
            repo,
            fetch = ::page,
            now = { testScheduler.currentTime },
            modelDispatcher = dispatcher,
        ).also {
            it.viewport.plotWidth = 1000f
            runCurrent()
        }
    }

    /** 가장 과거 봉이 보이게 끝까지 축소한다 */
    private fun DisparityChartViewModel.zoomOutToTheStart() {
        viewport.beginGesture(ChartGesture.ZOOM)
        viewport.pinch(0.01f, 500f, 500f)
        viewport.endGesture()
    }

    @Test
    fun firstPageUsesTheSettingsAndFitsTheDefaultPeriod() =
        runTest(dispatcher) {
            val vm = viewModel()
            assertEquals(
                DisparityQuery(Basis.KR, MaPeriod.MA200, ChartWindow.Y10, settings.rareLevels),
                requests.single(),
            )
            assertEquals(
                PAGE,
                vm.model.value
                    ?.bars
                    ?.size,
            )
            assertEquals((PAGE - ChartPeriod.DEFAULT.bars).toDouble(), vm.viewport.window.first, 1e-9)
        }

    @Test
    fun seeingTheOldestBarPrependsOlderBarsKeepingTheView() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.zoomOutToTheStart()
            assertTrue(vm.loadingOlder.value)
            assertTrue(vm.viewport.locked)
            runCurrent()
            assertEquals(LATEST_FIRST, requests.last().before)
            assertEquals(
                2 * PAGE,
                vm.model.value
                    ?.bars
                    ?.size,
            )
            // 보던 범위(전체 300봉)는 그대로, 앞에 300봉이 붙었다
            assertEquals(PAGE.toDouble(), vm.viewport.window.first, 1e-9)
            assertFalse(vm.loadingOlder.value)
            assertFalse(vm.viewport.locked)
            assertEquals(ChartGesture.ZOOM, vm.gesture.value)
        }

    @Test
    fun slowOlderPageTimesOutButIsStillPrependedLater() =
        runTest(dispatcher) {
            val vm = viewModel()
            val gate = CompletableDeferred<Result<Unit>>().also(olderGates::add)
            vm.zoomOutToTheStart()
            advanceTimeBy(OLDER_TIMEOUT_MS + 1)
            assertFalse(vm.loadingOlder.value)
            assertTrue(vm.olderFailed.value)
            gate.complete(Result.success(Unit))
            runCurrent()
            assertEquals(
                2 * PAGE,
                vm.model.value
                    ?.bars
                    ?.size,
            )
            // 늦은 응답은 상태를 바꾸지 않는다
            assertTrue(vm.olderFailed.value)
            vm.dismissOlderFailed()
            assertFalse(vm.olderFailed.value)
        }

    @Test
    fun failedOlderPageShowsTheAlertAndRetriesOnTheNextGesture() =
        runTest(dispatcher) {
            val vm = viewModel()
            CompletableDeferred(Result.failure<Unit>(IllegalStateException("down"))).also(olderGates::add)
            vm.zoomOutToTheStart()
            runCurrent()
            assertTrue(vm.olderFailed.value)
            assertEquals(
                PAGE,
                vm.model.value
                    ?.bars
                    ?.size,
            )
            // 가장 과거 끝에서 다시 끌면(범위 그대로) 다시 받는다
            vm.viewport.beginGesture(ChartGesture.PAN)
            vm.viewport.endGesture()
            runCurrent()
            assertEquals(
                2 * PAGE,
                vm.model.value
                    ?.bars
                    ?.size,
            )
        }

    @Test
    fun refreshRefetchesEveryLoadedPage() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.zoomOutToTheStart()
            runCurrent()
            requests.clear()
            vm.retry()
            runCurrent()
            assertEquals(listOf(null, LATEST_FIRST), requests.map { it.before })
            assertEquals(
                2 * PAGE,
                vm.model.value
                    ?.bars
                    ?.size,
            )
        }

    @Test
    fun periodChipAndResetReturnToTheLatestBars() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.viewport.crosshair.let { assertNull(it) }
            vm.viewport.beginGesture(ChartGesture.PAN)
            vm.viewport.pan(200f)
            vm.viewport.endGesture()
            assertEquals(ChartGesture.PAN, vm.gesture.value)
            vm.resetView()
            assertNull(vm.gesture.value)
            vm.selectPeriod(ChartPeriod.M2)
            assertEquals(ChartPeriod.M2, vm.period.value)
            assertEquals((PAGE - ChartPeriod.M2.bars).toDouble(), vm.viewport.window.first, 1e-9)
        }

    @Test
    fun zoomStaysTheGestureAfterALaterPan() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.viewport.beginGesture(ChartGesture.ZOOM)
            vm.viewport.pinch(2f, 500f, 500f)
            vm.viewport.endGesture()
            vm.viewport.beginGesture(ChartGesture.PAN)
            vm.viewport.pan(100f)
            vm.viewport.endGesture()
            assertEquals(ChartGesture.ZOOM, vm.gesture.value)
        }
}
