package io.github.seyoon.futureetp.feature.commodity.disparity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.seyoon.futureetp.core.api.model.DeviceSettings
import io.github.seyoon.futureetp.core.api.model.DisparityChart
import io.github.seyoon.futureetp.core.api.model.DisparityQuery
import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartPeriod
import io.github.seyoon.futureetp.core.chart.ChartViewportState
import io.github.seyoon.futureetp.core.data.CacheSlot
import io.github.seyoon.futureetp.core.data.ChartPages
import io.github.seyoon.futureetp.core.data.DisparityPaging
import io.github.seyoon.futureetp.core.data.SettingsRepository
import io.github.seyoon.futureetp.core.query.Query
import io.github.seyoon.futureetp.core.query.QueryState
import io.github.seyoon.futureetp.feature.commodity.ChartTabController
import io.github.seyoon.futureetp.feature.commodity.prependedShift
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 설정(기준값·이평선·윈도·rare 레벨)으로 만든 C-a 조회 값(D-086) */
fun disparityQuery(settings: DeviceSettings): DisparityQuery =
    DisparityQuery(settings.basis, settings.maPeriod, settings.window, settings.rareLevels)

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
    private val cache: (DisparityQuery) -> CacheSlot<DisparityChart>? = { null },
) : ViewModel() {
    val settingsState: StateFlow<QueryState<DeviceSettings>> = settings.state
    private val retrySettings = settings::retry

    private val pages = MutableStateFlow<ChartPages<DisparityChart>?>(null)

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

    private val tab = ChartTabController(viewModelScope) { pages.value }
    val viewport: ChartViewportState get() = tab.viewport
    val period: StateFlow<ChartPeriod> = tab.period
    val gesture: StateFlow<ChartGesture?> = tab.gesture
    val range: StateFlow<IntRange?> = tab.range
    val loadingOlder: StateFlow<Boolean> = tab.loadingOlder
    val olderFailed: StateFlow<Boolean> = tab.olderFailed

    init {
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
                    tab.setData(next.bars.size, shift)
                    _model.value = next
                }
        }
        settings.refresh()
    }

    private suspend fun follow(query: DisparityQuery): Nothing =
        coroutineScope {
            pages.value =
                ChartPages(
                    this,
                    DisparityPaging,
                    fetchPage = { before -> fetch(query.copy(before = before)) },
                    appReturns = appReturns,
                    invalidations = invalidations,
                    now = now,
                    cache = cache(query),
                )
            awaitCancellation()
        }

    fun retry() {
        if (pages.value == null) retrySettings() else pages.value?.query?.refetch()
    }

    fun selectPeriod(next: ChartPeriod) = tab.selectPeriod(next)

    fun resetView() = tab.resetView()

    fun dismissOlderFailed() = tab.dismissOlderFailed()
}
