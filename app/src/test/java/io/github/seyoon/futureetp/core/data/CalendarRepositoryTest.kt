@file:OptIn(ExperimentalCoroutinesApi::class)

package io.github.seyoon.futureetp.core.data

import io.github.seyoon.futureetp.core.api.model.CalendarMarket
import io.github.seyoon.futureetp.core.api.model.CalendarQuery
import io.github.seyoon.futureetp.core.api.model.MarketCalendar
import io.github.seyoon.futureetp.core.api.model.MissingYear
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate

private const val MINUTE = 60_000L

private val NOV = CalendarQuery(LocalDate.parse("2026-10-31"), LocalDate.parse("2027-02-01"))
private val DEC = CalendarQuery(LocalDate.parse("2026-11-30"), LocalDate.parse("2027-03-01"))

private fun calendar(missing: Boolean) =
    MarketCalendar(
        from = NOV.from,
        to = NOV.to,
        exceptions = emptyList(),
        missing = if (missing) listOf(MissingYear(CalendarMarket.KRX, 2027)) else emptyList(),
    )

private class Fixture(
    test: TestScope,
    missing: Boolean,
) {
    val calls = mutableListOf<CalendarQuery>()
    val returns = MutableSharedFlow<Unit>()
    val repo =
        CalendarRepository(
            scope = test.backgroundScope,
            fetch = {
                calls += it
                calendar(missing)
            },
            appReturns = returns,
            now = { test.testScheduler.currentTime },
        )
}

class CalendarRepositoryTest {
    @Test
    fun reentryWithin12HoursKeepsData() =
        runTest {
            val f = Fixture(this, missing = false)
            val first = f.repo.enter(NOV)
            runCurrent()
            advanceTimeBy(11 * 60 * MINUTE)
            assertSame(first, f.repo.enter(NOV))
            runCurrent()
            assertEquals(1, f.calls.size)
            advanceTimeBy(60 * MINUTE)
            f.repo.enter(NOV)
            runCurrent()
            assertEquals(2, f.calls.size)
        }

    @Test
    fun missingYearsGoStaleAfterFiveMinutes() =
        runTest {
            val f = Fixture(this, missing = true)
            f.repo.enter(NOV)
            runCurrent()
            advanceTimeBy(4 * MINUTE)
            f.repo.enter(NOV)
            runCurrent()
            assertEquals(1, f.calls.size)
            advanceTimeBy(MINUTE)
            f.returns.emit(Unit)
            runCurrent()
            assertEquals(2, f.calls.size)
        }

    @Test
    fun newRangeFetchesAndDropsTheOldQuery() =
        runTest {
            val f = Fixture(this, missing = true)
            val old = f.repo.enter(NOV)
            runCurrent()
            assertNotSame(old, f.repo.enter(DEC))
            runCurrent()
            assertEquals(listOf(NOV, DEC), f.calls)
            // 옛 범위 조회는 앱 복귀에도 다시 받지 않는다
            advanceTimeBy(10 * MINUTE)
            f.returns.emit(Unit)
            runCurrent()
            assertEquals(listOf(NOV, DEC, DEC), f.calls)
        }
}
