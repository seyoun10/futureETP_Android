package io.github.seyoon.futureetp.core.data

import java.time.Instant

/** C 차트 응답은 크고(C-a는 봉 수천 개) 첫 조회·그리기가 느리다. 화면을 떠나도 1시간은 캐시에 둔다(RN `chartCache.ts` `gcTime`) */
const val CHART_GC_TIME_MS = 60 * 60 * 1000L

/**
 * 차트 값은 배치 때만 바뀌므로 `nextUpdateAt`까지는 다시 조회하지 않는다(화면 재진입·앱 복귀, RN `staleUntilNextUpdate`).
 * 시각이 지났거나 null이면 오래된 값이다. 자동 새로고침·다시 시도는 이와 상관없이 조회한다
 */
fun isChartStale(
    nextUpdateAt: Instant?,
    now: Long,
): Boolean = nextUpdateAt == null || now >= nextUpdateAt.toEpochMilli()

/** 캐시에 둔 응답과 받은 시각. 3년 단위 차트는 이어 받은 페이지 수도 둔다(새로고침 때 그만큼 다시 받는다) */
class Cached<T>(
    val data: T,
    val updatedAt: Long,
    val pageCount: Int = 1,
)

/** 캐시 자리 하나(원자재·탭·조회 값). 화면(ViewModel)이 쓰고, 떠날 때 [release]한다 */
interface CacheSlot<T> {
    fun get(): Cached<T>?

    fun put(value: Cached<T>)

    fun release()
}

/**
 * C 차트(C-a·C-b·C-c) 응답 캐시(RN TanStack Query 캐시 + `chartCacheOptions`, AOS-022). 프로세스 동안 앱 범위에 둔다.
 * 마지막으로 넣거나 화면이 놓은 뒤 [gcTimeMs]가 지나면 버린다. 새 접근 키를 저장하면 [clear]한다(RN `invalidateQueries`)
 */
class ChartCache(
    private val now: () -> Long = System::currentTimeMillis,
    private val gcTimeMs: Long = CHART_GC_TIME_MS,
) {
    private class Entry(
        val value: Cached<*>,
        val touchedAt: Long,
    )

    private val entries = HashMap<Any, Entry>()

    @Synchronized
    fun <T> get(key: Any): Cached<T>? {
        prune()
        @Suppress("UNCHECKED_CAST")
        return entries[key]?.value as Cached<T>?
    }

    @Synchronized
    fun put(
        key: Any,
        value: Cached<*>,
    ) {
        prune()
        entries[key] = Entry(value, now())
    }

    /** 화면이 떠난 때부터 [gcTimeMs]를 센다 */
    @Synchronized
    fun release(key: Any) {
        entries[key]?.let { entries[key] = Entry(it.value, now()) }
    }

    @Synchronized
    fun clear() = entries.clear()

    fun <T> slot(key: Any): CacheSlot<T> =
        object : CacheSlot<T> {
            override fun get(): Cached<T>? = this@ChartCache.get(key)

            override fun put(value: Cached<T>) = this@ChartCache.put(key, value)

            override fun release() = this@ChartCache.release(key)
        }

    private fun prune() {
        val time = now()
        entries.entries.removeAll { time - it.value.touchedAt > gcTimeMs }
    }
}
