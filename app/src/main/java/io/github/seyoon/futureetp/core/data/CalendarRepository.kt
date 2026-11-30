package io.github.seyoon.futureetp.core.data

import io.github.seyoon.futureetp.core.api.model.CalendarQuery
import io.github.seyoon.futureetp.core.api.model.MarketCalendar
import io.github.seyoon.futureetp.core.query.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** 휴장 일정은 연 몇 번만 바뀌므로 오래 둔다 */
const val CALENDAR_STALE_MS = 12 * 60 * 60 * 1000L

/** 입력되지 않은 (시장, 연도)가 있으면 곧 import될 수 있으니 화면 재진입·앱 복귀 때 다시 조회한다 */
const val CALENDAR_MISSING_STALE_MS = 5 * 60 * 1000L

/** 빈 달력(missing 있음)을 12시간 붙잡으면 서버에 import한 뒤에도 앱을 다시 켜야 보인다(RN `calendarStaleTime`) */
fun calendarStaleTime(data: MarketCalendar): Long =
    if (data.missing.isNotEmpty()) CALENDAR_MISSING_STALE_MS else CALENDAR_STALE_MS

/**
 * A-a 휴장 달력 조회(RN `useMarketCalendar`, queryKey `calendar(from, to)`, D-143). 화면 사이에 남는다.
 * 범위 하나만 기억하고, 달이 바뀌어 범위가 달라지면 새로 조회한다(AOS-020).
 * 같은 범위로 다시 들어오면 stale일 때만 다시 조회한다(RN 화면 마운트 때 staleTime 확인)
 */
class CalendarRepository(
    private val scope: CoroutineScope,
    private val fetch: suspend (CalendarQuery) -> MarketCalendar,
    private val appReturns: Flow<Unit> = emptyFlow(),
    private val invalidations: Flow<Unit> = emptyFlow(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private var current: Pair<CalendarQuery, ScopedQuery>? = null

    private class ScopedQuery(
        val scope: CoroutineScope,
        val query: Query<MarketCalendar>,
    )

    /** 화면에 들어올 때 부른다. 같은 범위면 기존 조회를(stale이면 다시), 아니면 새 조회를 준다 */
    fun enter(range: CalendarQuery): Query<MarketCalendar> {
        current?.let { (key, scoped) ->
            if (key == range) {
                scoped.query.refetchIfStale()
                return scoped.query
            }
            scoped.scope.cancel()
        }
        val child = CoroutineScope(scope.coroutineContext + Job(scope.coroutineContext[Job]))
        val query =
            Query(
                scope = child,
                fetch = { fetch(range) },
                isStale = { data, updatedAt -> now() - updatedAt >= calendarStaleTime(data) },
                appReturns = appReturns,
                invalidations = invalidations,
                now = now,
            )
        current = range to ScopedQuery(child, query)
        return query
    }
}
