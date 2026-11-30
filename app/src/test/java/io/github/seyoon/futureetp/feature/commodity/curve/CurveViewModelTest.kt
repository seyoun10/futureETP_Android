@file:OptIn(ExperimentalCoroutinesApi::class)

package io.github.seyoon.futureetp.feature.commodity.curve

import io.github.seyoon.futureetp.core.api.model.Curve
import io.github.seyoon.futureetp.core.api.model.CurveQuery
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
}
