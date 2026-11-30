package io.github.seyoon.futureetp.feature.calendar

import androidx.lifecycle.ViewModel
import io.github.seyoon.futureetp.core.api.model.CalendarQuery
import io.github.seyoon.futureetp.core.api.model.MarketCalendar
import io.github.seyoon.futureetp.core.data.CalendarRepository
import io.github.seyoon.futureetp.core.query.Query
import io.github.seyoon.futureetp.core.query.QueryState
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** 이번 달부터 보이는 달 수 */
const val CALENDAR_MONTH_COUNT = 3

/**
 * A-a 휴장 달력(screens.md A-a, RN `CalendarScreen`). 오늘·기기 시간대는 화면을 열 때 고정해
 * 연 동안 날짜가 바뀌어도 다시 열 때까지 그대로 둔다(D-144)
 */
class CalendarViewModel(
    repository: CalendarRepository,
    today: LocalDate = LocalDate.now(),
    val zone: ZoneId = ZoneId.systemDefault(),
) : ViewModel() {
    val today: LocalDate = today
    val months: List<YearMonth> = monthsFrom(today, CALENDAR_MONTH_COUNT)

    /** 화면에 보이는 범위(첫 달 1일 ~ 마지막 달 말일) */
    val range: DateRange = monthsRange(months)

    private val query: Query<MarketCalendar> =
        // 로컬로 옮기면 시장 날짜가 하루 앞뒤로 움직이므로 하루씩 넓혀 받는다
        widenRange(range).let { repository.enter(CalendarQuery(it.from, it.to)) }

    val state: StateFlow<QueryState<MarketCalendar>> = query.state

    fun retry() = query.refetch()
}
