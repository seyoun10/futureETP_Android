package io.github.seyoon.futureetp.feature.commodity.disparity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.seyoon.futureetp.core.api.model.DeviceSettings
import io.github.seyoon.futureetp.core.api.model.DisparityChart
import io.github.seyoon.futureetp.core.api.model.DisparityQuery
import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartPeriod
import io.github.seyoon.futureetp.core.chart.ChartViewportState
import io.github.seyoon.futureetp.core.data.DisparityChartPages
import io.github.seyoon.futureetp.core.data.SettingsRepository
import io.github.seyoon.futureetp.core.query.Query
import io.github.seyoon.futureetp.core.query.QueryState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** 이전 3년 받기가 이 시간 안에 끝나지 않으면 로딩·차단을 거두고 실패 Alert를 띄운다(D-139) */
const val OLDER_TIMEOUT_MS = 5_000L

/** 설정(기준값·이평선·윈도·rare 레벨)으로 만든 C-a 조회 값(D-086) */
fun disparityQuery(settings: DeviceSettings): DisparityQuery =
    DisparityQuery(settings.basis, settings.maPeriod, settings.window, settings.rareLevels)

/**
 * 봉 배열이 바뀔 때 앞에 붙은 봉 수. 옛 첫 봉이 새 배열에 있으면 그 순번(이전 3년), 새 첫 봉이 옛 배열에 있으면 음수(새로고침으로 창이 밀림).
 * 보던 날짜 범위를 그대로 두는 데 쓴다(D-104)
 */
fun prependedShift(
    old: List<LocalDate>,
    new: List<LocalDate>,
): Int {
    val prepended = old.firstOrNull()?.let(new::binarySearch) ?: -1
    val dropped = new.firstOrNull()?.let(old::binarySearch) ?: -1
    return when {
        prepended >= 0 -> prepended
        dropped >= 0 -> -dropped
        else -> 0
    }
}

/**
 * C-a 이격도차트 탭(screens.md C-a, RN `DisparityChartScreen` + `useChartPeriodView` + `useOlderPages`).
 * 설정을 먼저 읽고 그 값으로 조회한다. 설정이 바뀌면 새로 조회한다.
 * 차트 상태([viewport])를 여기 두어 새 데이터가 오는 같은 프레임에 보던 범위 보정과 십자선 지우기를 한다.
 * 고른 기간은 이 ViewModel(C 화면)이 있는 동안 기억하고 목록으로 나가면 잊는다(D-107)
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DisparityChartViewModel(
    settings: SettingsRepository,
    private val fetch: suspend (DisparityQuery) -> DisparityChart,
    private val appReturns: Flow<Unit> = emptyFlow(),
    private val invalidations: Flow<Unit> = emptyFlow(),
    private val now: () -> Long = System::currentTimeMillis,
    private val modelDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    val viewport = ChartViewportState()

    val settingsState: StateFlow<QueryState<DeviceSettings>> = settings.state
    private val retrySettings = settings::retry

    private val pages = MutableStateFlow<DisparityChartPages?>(null)

    val chart: StateFlow<QueryState<DisparityChart>> =
        pages
            .flatMapLatest { it?.query?.state ?: flowOf(QueryState()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, QueryState())

    /** 자동 새로고침 대상(화면이 보이는 동안). 설정을 읽기 전엔 null */
    val query: StateFlow<Query<DisparityChart>?> =
        pages.map { it?.query }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _model = MutableStateFlow<DisparityChartModel?>(null)

    /** [chart]의 데이터로 만든 차트 입력. 데이터가 와도 만들기 전까지 null이다 */
    val model: StateFlow<DisparityChartModel?> = _model.asStateFlow()

    private val _period = MutableStateFlow(ChartPeriod.DEFAULT)
    val period: StateFlow<ChartPeriod> = _period.asStateFlow()

    private val _gesture = MutableStateFlow<ChartGesture?>(null)

    /** 제스처로 기간 범위에서 벗어났으면 그 제스처. 한 번 핀치하면 이후 드래그해도 ZOOM이다 */
    val gesture: StateFlow<ChartGesture?> = _gesture.asStateFlow()

    private val _range = MutableStateFlow<IntRange?>(null)

    /** 보이는 봉 범위(저점대비·고점대비, 가까운 기간) */
    val range: StateFlow<IntRange?> = _range.asStateFlow()

    private val _loadingOlder = MutableStateFlow(false)

    /** 이전 3년을 받는 동안 true. 차트 터치와 C 화면 전체 터치를 막는다(D-108, D-139) */
    val loadingOlder: StateFlow<Boolean> = _loadingOlder.asStateFlow()

    private val _olderFailed = MutableStateFlow(false)

    /** 이전 3년 받기 실패·시간 초과 Alert */
    val olderFailed: StateFlow<Boolean> = _olderFailed.asStateFlow()

    private var olderRun = 0

    init {
        viewport.showPeriod(_period.value.bars)
        viewport.onViewChange =
            { next -> _gesture.update { prev -> if (next != null && prev == ChartGesture.ZOOM) prev else next } }
        viewport.onVisibleRange = { r ->
            _range.value = r
            if (r.first == 0) loadOlder()
        }
        viewModelScope.launch {
            settings.state
                .map { it.data?.let(::disparityQuery) }
                .filterNotNull()
                .distinctUntilChanged()
                .collectLatest(::follow)
        }
        viewModelScope.launch {
            chart
                .map { it.data }
                .filterNotNull()
                .distinctUntilChanged { a, b -> a === b }
                .collect { data ->
                    val next = withContext(modelDispatcher) { disparityChartModel(data) }
                    val shift = prependedShift(_model.value?.dates.orEmpty(), next.dates)
                    viewport.setData(next.bars.size, shift)
                    _model.value = next
                }
        }
        settings.refresh()
    }

    private suspend fun follow(query: DisparityQuery): Nothing =
        coroutineScope {
            pages.value =
                DisparityChartPages(
                    this,
                    fetchPage = { before -> fetch(query.copy(before = before)) },
                    appReturns = appReturns,
                    invalidations = invalidations,
                    now = now,
                )
            awaitCancellation()
        }

    fun retry() {
        if (pages.value == null) retrySettings() else pages.value?.query?.refetch()
    }

    /** 기간 칩. 십자선을 지우고 마지막 봉에 맞춘다 */
    fun selectPeriod(next: ChartPeriod) {
        _period.value = next
        resetView()
    }

    /** [↻] 되돌리기: 선택한 기간의 최근 위치로 */
    fun resetView() {
        _gesture.value = null
        viewport.showPeriod(_period.value.bars)
    }

    /**
     * 가장 과거 봉이 보이면 이전 3년을 받는다(D-104). 보이는 범위를 알릴 때만 확인해 실패해도 같은 자리에서 반복하지 않는다.
     * 5초가 지나면 로딩을 거두고 실패 Alert. 거둔 회차의 늦은 응답은 데이터만 붙인다(D-139)
     */
    private fun loadOlder() {
        val target = pages.value
        val before =
            target
                ?.query
                ?.state
                ?.value
                ?.data
                ?.let(DisparityChartPages::nextBefore)
        if (target == null || before == null || _loadingOlder.value) return
        val run = ++olderRun
        setLoading(true)
        viewModelScope.launch {
            val timer =
                launch {
                    delay(OLDER_TIMEOUT_MS)
                    finishOlder(run, failed = true)
                }
            val ok = target.fetchOlder()
            timer.cancel()
            finishOlder(run, failed = !ok)
        }
    }

    private fun finishOlder(
        run: Int,
        failed: Boolean,
    ) {
        if (run != olderRun) return
        olderRun++
        setLoading(false)
        if (failed) _olderFailed.value = true
    }

    private fun setLoading(loading: Boolean) {
        _loadingOlder.value = loading
        viewport.locked = loading
    }

    fun dismissOlderFailed() {
        _olderFailed.value = false
    }
}
