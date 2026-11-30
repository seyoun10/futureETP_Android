@file:OptIn(ExperimentalCoroutinesApi::class)

package io.github.seyoon.futureetp.feature.commodity.curve

import io.github.seyoon.futureetp.core.api.model.Curve
import io.github.seyoon.futureetp.core.api.model.CurveQuery
import io.github.seyoon.futureetp.core.data.ChartCache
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

private val SATURDAY: LocalDate = LocalDate.of(2026, 10, 17)
private val FRIDAY: LocalDate = LocalDate.of(2026, 10, 16)

class CurveViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val requests = mutableListOf<CurveQuery>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** 서버처럼 기본값은 D-1, 주말은 그 이전 거래일(금요일)로 옮긴다 */
    private fun serve(query: CurveQuery): Curve {
        requests += query
        val date = query.baseDate ?: CURVE_MAX
        val resolved =
            when (date.dayOfWeek) {
                DayOfWeek.SATURDAY -> date.minusDays(1)
                DayOfWeek.SUNDAY -> date.minusDays(2)
                else -> date
            }
        return curve(resolved)
    }

    private fun TestScope.viewModel(): CurveViewModel =
        CurveViewModel(fetch = ::serve, now = { testScheduler.currentTime }).also { runCurrent() }

    @Test
    fun firstRequestUsesTheServerDefault() =
        runTest(dispatcher) {
            val vm = viewModel()
            assertEquals(listOf(CurveQuery()), requests)
            assertEquals(
                CURVE_MAX,
                vm.chart.value.data
                    ?.baseDate,
            )
        }

    @Test
    fun steppingBackAndForwardReturnsToTheDefaultRequest() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.stepBack()
            runCurrent()
            assertEquals(CurveQuery(CURVE_MAX.minusDays(1)), requests.last())
            vm.stepForward()
            runCurrent()
            // D-1로 오면 기본값과 같은 조회를 쓴다
            assertEquals(CurveQuery(), requests.last())
            assertEquals(
                CURVE_MAX,
                vm.chart.value.data
                    ?.baseDate,
            )
        }

    @Test
    fun resetGoesBackToTheLatestBaseDate() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.stepBack()
            runCurrent()
            vm.resetBaseDate()
            runCurrent()
            assertEquals(CurveQuery(), requests.last())
            assertEquals(
                CURVE_MAX,
                vm.chart.value.data
                    ?.baseDate,
            )
        }

    @Test
    fun pickingAHolidayShowsTheMovedDateBriefly() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.pickBaseDate(SATURDAY)
            runCurrent()
            assertEquals(CurveQuery(SATURDAY), requests.last())
            assertEquals(
                FRIDAY,
                vm.chart.value.data
                    ?.baseDate,
            )
            assertEquals(FRIDAY, vm.movedTo.value)
            advanceTimeBy(MOVED_NOTICE_MS + 1)
            assertNull(vm.movedTo.value)
        }

    @Test
    fun pickingATradingDayShowsNoNotice() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.pickBaseDate(FRIDAY)
            runCurrent()
            assertEquals(
                FRIDAY,
                vm.chart.value.data
                    ?.baseDate,
            )
            assertNull(vm.movedTo.value)
            // D-1을 고르면 기본값과 같은 조회다
            vm.pickBaseDate(CURVE_MAX)
            runCurrent()
            assertEquals(CurveQuery(), requests.last())
            assertNull(vm.movedTo.value)
        }

    /** 다음 배치가 멀어 캐시 값이 오래되지 않은 응답 */
    private fun serveFresh(query: CurveQuery): Curve {
        val c = serve(query)
        return c.copy(freshness = c.freshness.copy(nextUpdateAt = Instant.parse("2099-01-01T00:00:00Z")))
    }

    @Test
    fun seenBaseDatesComeFromTheCacheWithoutRefetching() =
        runTest(dispatcher) {
            val cache = ChartCache(now = { testScheduler.currentTime })
            val vm =
                CurveViewModel(
                    fetch = ::serveFresh,
                    now = { testScheduler.currentTime },
                    cache = { cache.slot(it ?: "default") },
                ).also { runCurrent() }
            vm.stepBack()
            runCurrent()
            vm.stepForward()
            runCurrent()
            assertEquals(listOf(CurveQuery(), CurveQuery(CURVE_MAX.minusDays(1))), requests)
            assertEquals(
                CURVE_MAX,
                vm.chart.value.data
                    ?.baseDate,
            )

            // C 화면에 다시 들어와도 D-1 커브를 다시 받지 않는다
            val again =
                CurveViewModel(
                    fetch = ::serveFresh,
                    now = { testScheduler.currentTime },
                    cache = { cache.slot(it ?: "default") },
                ).also { runCurrent() }
            assertEquals(2, requests.size)
            assertEquals(
                CURVE_MAX,
                again.chart.value.data
                    ?.baseDate,
            )
        }
}
