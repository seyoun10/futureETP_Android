package io.github.seyoon.futureetp.core.data

import io.github.seyoon.futureetp.core.api.model.DisparityChart
import io.github.seyoon.futureetp.core.query.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.time.LocalDate

/**
 * C-a 조회 하나(RN `useDisparityChart` infinite query). 서버는 3년씩 주고(D-104) 이전 페이지는 지금까지 받은 가장 이른 봉보다 이전 3년이다.
 * 받은 페이지를 한 응답처럼 이어 붙인다(최근 페이지 값 + 이전 페이지 봉을 앞에). 새로고침은 받은 페이지 수만큼 최근부터 다시 받는다
 * (최근 페이지만 다시 받으면 3년 창이 밀려 이음매 봉이 빠진다)
 */
class DisparityChartPages(
    scope: CoroutineScope,
    private val fetchPage: suspend (before: LocalDate?) -> DisparityChart,
    appReturns: Flow<Unit> = emptyFlow(),
    invalidations: Flow<Unit> = emptyFlow(),
    now: () -> Long = System::currentTimeMillis,
) {
    private var pageCount = 1

    val query: Query<DisparityChart> =
        Query(
            scope,
            fetch = { fetchPages(pageCount) },
            nextUpdateAt = { it.freshness.nextUpdateAt },
            appReturns = appReturns,
            invalidations = invalidations,
            now = now,
        )

    private suspend fun fetchPages(count: Int): DisparityChart {
        var merged = fetchPage(null)
        repeat(count - 1) {
            val before = nextBefore(merged) ?: return merged
            merged = prepend(merged, fetchPage(before))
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
                ?.let(::nextBefore) ?: return true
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
            if (current != null && nextBefore(current) == before) {
                pageCount++
                query.setData(prepend(current, it))
            }
        }
        return older.isSuccess
    }

    companion object {
        /** 다음(이전) 페이지 기준일. 더 없으면 null */
        fun nextBefore(chart: DisparityChart): LocalDate? =
            if (chart.hasMore) chart.bars.firstOrNull()?.tradeDate else null

        fun prepend(
            latest: DisparityChart,
            older: DisparityChart,
        ): DisparityChart = latest.copy(bars = older.bars + latest.bars, hasMore = older.hasMore)
    }
}
