package io.github.seyoon.futureetp.core.data

import io.github.seyoon.futureetp.core.query.Query
import io.github.seyoon.futureetp.core.query.QueryState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

/** 3년 단위 차트 응답 하나를 이어 붙이는 방법(C-a·C-c) */
interface ChartPaging<T> {
    /** 다음(이전) 페이지 기준일. 더 없으면 null */
    fun nextBefore(chart: T): LocalDate?

    /** 최근 쪽 [latest] 앞에 이전 페이지 [older]를 붙인다 */
    fun prepend(
        latest: T,
        older: T,
    ): T

    fun nextUpdateAt(chart: T): Instant?
}

/**
 * C-a·C-c 조회 하나(RN `useInfiniteQuery` + `useOlderPages`). 서버는 3년씩 주고(D-104) 이전 페이지는 지금까지 받은 가장 이른 날보다 이전 3년이다.
 * 받은 페이지를 한 응답처럼 이어 붙인다(최근 페이지 값 + 이전 페이지를 앞에). 새로고침은 받은 페이지 수만큼 최근부터 다시 받는다
 * (최근 페이지만 다시 받으면 3년 창이 밀려 이음매 날이 빠진다).
 * [cache]에 남은 값이 있으면 그 값(이어 받은 페이지까지)으로 시작하고, `nextUpdateAt` 전이면 다시 조회하지 않는다(AOS-022)
 */
class ChartPages<T : Any>(
    scope: CoroutineScope,
    private val paging: ChartPaging<T>,
    private val fetchPage: suspend (before: LocalDate?) -> T,
    appReturns: Flow<Unit> = emptyFlow(),
    invalidations: Flow<Unit> = emptyFlow(),
    now: () -> Long = System::currentTimeMillis,
    cache: CacheSlot<T>? = null,
) {
    private val cached = cache?.get()
    private var pageCount = cached?.pageCount ?: 1

    val query: Query<T> =
        Query(
            scope,
            fetch = { fetchPages(pageCount) },
            nextUpdateAt = paging::nextUpdateAt,
            isStale = { data, _ -> isChartStale(paging.nextUpdateAt(data), now()) },
            appReturns = appReturns,
            invalidations = invalidations,
            now = now,
            initial = cached?.let { QueryState(data = it.data, dataUpdatedAt = it.updatedAt) } ?: QueryState(),
        )

    init {
        if (cache != null) {
            scope.launch {
                query.state.collect { state ->
                    state.data?.let { cache.put(Cached(it, state.dataUpdatedAt, pageCount)) }
                }
            }
            scope.coroutineContext.job.invokeOnCompletion { cache.release() }
        }
    }

    /** 받은 데이터에 이전 페이지가 더 있으면 true */
    val hasOlder: Boolean
        get() =
            query.state.value.data
                ?.let(paging::nextBefore) != null

    private suspend fun fetchPages(count: Int): T {
        var merged = fetchPage(null)
        repeat(count - 1) {
            val before = paging.nextBefore(merged) ?: return merged
            merged = paging.prepend(merged, fetchPage(before))
        }
        return merged
    }

    /**
     * 이전 3년을 받아 앞에 붙인다. 실패하면 false. 받는 동안 데이터가 바뀌어 이어 붙일 자리가 달라졌으면(새로고침·같은 페이지를 먼저 붙임)
     * 버린다. 더 받을 페이지가 없으면 아무것도 하지 않는다
     */
    suspend fun fetchOlder(): Boolean {
        val before =
            query.state.value.data
                ?.let(paging::nextBefore) ?: return true
        val older =
            try {
                Result.success(fetchPage(before))
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                Result.failure(e)
            }
        older.onSuccess {
            val current = query.state.value.data
            if (current != null && paging.nextBefore(current) == before) {
                pageCount++
                query.setData(paging.prepend(current, it))
            }
        }
        return older.isSuccess
    }
}
