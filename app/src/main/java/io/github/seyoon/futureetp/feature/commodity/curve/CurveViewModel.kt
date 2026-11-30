package io.github.seyoon.futureetp.feature.commodity.curve

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.seyoon.futureetp.core.api.model.Curve
import io.github.seyoon.futureetp.core.api.model.CurveQuery
import io.github.seyoon.futureetp.core.data.CacheSlot
import io.github.seyoon.futureetp.core.data.Cached
import io.github.seyoon.futureetp.core.data.isChartStale
import io.github.seyoon.futureetp.core.query.Query
import io.github.seyoon.futureetp.core.query.QueryState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 휴장일 이동 안내를 보이는 시간(RN `MOVED_NOTICE_MS`) */
const val MOVED_NOTICE_MS = 3_000L

/** 조회 결과와 그 조회의 기준일 요청(null = 서버 기본값 D-1) */
class CurveResult(
    val request: LocalDate?,
    val curve: Curve,
)

/**
 * C-b 월물커브 탭(screens.md C-b, RN `CurveScreen` + `useCurve`, D-090, D-114, D-115). 전역 설정은 쓰지 않는다.
 * 기준일은 null(서버 기본값 D-1)부터 시작하고 화면을 떠나면 잊는다. 기준일을 옮기는 동안 이전 커브를 계속 보여 준다.
 * 기준일 요청마다 [cache]에 두고, 본 적 있는 기준일은 캐시 값을 바로 보여 준다(`nextUpdateAt` 전이면 다시 조회하지 않음, AOS-022)
 */
class CurveViewModel(
    private val fetch: suspend (CurveQuery) -> Curve,
    appReturns: Flow<Unit> = emptyFlow(),
    invalidations: Flow<Unit> = emptyFlow(),
    private val now: () -> Long = System::currentTimeMillis,
    private val cache: (LocalDate?) -> CacheSlot<Curve>? = { null },
) : ViewModel() {
    private val baseDate = MutableStateFlow<LocalDate?>(null)

    /** 시트에서 고른 날짜. 응답 기준일이 다르면(휴장일) 옮긴 날짜를 잠깐 안내한다 */
    private val picked = MutableStateFlow<LocalDate?>(null)

    /** 자동 새로고침 대상(화면이 보이는 동안) */
    val query: Query<CurveResult> =
        Query(
            viewModelScope,
            fetch = {
                val request = baseDate.value
                CurveResult(request, fetch(CurveQuery(request)))
            },
            nextUpdateAt = { it.curve.freshness.nextUpdateAt },
            isStale = { data, _ -> isChartStale(data.curve.freshness.nextUpdateAt, now()) },
            appReturns = appReturns,
            invalidations = invalidations,
            now = now,
            initial = cache(null)?.get()?.toState(null) ?: QueryState(),
        )

    val chart: StateFlow<QueryState<Curve>> =
        query.state
            .map { it.toCurveState() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, query.state.value.toCurveState())

    /** 휴장일을 골라 서버가 옮긴 기준일. 지금 요청의 응답이 오기 전에는 null */
    val movedTo: StateFlow<LocalDate?> =
        combine(query.state, baseDate, picked) { state, request, date ->
            val result = state.data
            val resolved = result?.curve?.baseDate?.takeIf { result.request == request && !state.isFetching }
            resolved?.takeIf { date != null && it != date }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            query.state.collect { state ->
                state.data?.let { cache(it.request)?.put(Cached(it.curve, state.dataUpdatedAt)) }
            }
        }
        viewModelScope.launch {
            movedTo.collectLatest {
                if (it != null) {
                    delay(MOVED_NOTICE_MS)
                    picked.value = null
                }
            }
        }
    }

    fun retry() = query.refetch()

    /** `-`: 1 거래일 앞으로 */
    fun stepBack() {
        val curve = chart.value.data ?: return
        curve.prevBaseDate?.let { change(requestFor(it, curve.maxBaseDate)) }
    }

    /** `+`: 1 거래일 뒤로. D-1이 상한이다 */
    fun stepForward() {
        val curve = chart.value.data ?: return
        curve.nextBaseDate?.let { change(requestFor(it, curve.maxBaseDate)) }
    }

    /** [↻]: D-1로 되돌린다 */
    fun resetBaseDate() = change(null)

    /** 날짜 피커에서 고른 날짜. 휴장일이면 서버가 가까운 거래일로 옮긴다 */
    fun pickBaseDate(date: LocalDate) {
        val curve = chart.value.data ?: return
        picked.value = date
        setRequest(requestFor(date, curve.maxBaseDate))
    }

    private fun change(next: LocalDate?) {
        picked.value = null
        setRequest(next)
    }

    private fun setRequest(next: LocalDate?) {
        if (baseDate.value == next) return
        cache(baseDate.value)?.release()
        baseDate.value = next
        val cached = cache(next)?.get()
        if (cached == null) {
            query.refetch()
            return
        }
        query.restore(CurveResult(next, cached.data), cached.updatedAt)
        query.refetchIfStale()
    }

    override fun onCleared() {
        cache(baseDate.value)?.release()
    }
}

private fun Cached<Curve>.toState(request: LocalDate?): QueryState<CurveResult> =
    QueryState(data = CurveResult(request, data), dataUpdatedAt = updatedAt)

private fun QueryState<CurveResult>.toCurveState(): QueryState<Curve> =
    QueryState(data?.curve, error, isFetching, dataUpdatedAt, errorUpdatedAt)
