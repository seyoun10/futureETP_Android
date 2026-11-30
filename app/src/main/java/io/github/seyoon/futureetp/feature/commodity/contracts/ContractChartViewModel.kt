package io.github.seyoon.futureetp.feature.commodity.contracts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.seyoon.futureetp.core.api.model.ContractsChart
import io.github.seyoon.futureetp.core.api.model.ContractsQuery
import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartPeriod
import io.github.seyoon.futureetp.core.chart.ChartViewportState
import io.github.seyoon.futureetp.core.data.CacheSlot
import io.github.seyoon.futureetp.core.data.ChartPages
import io.github.seyoon.futureetp.core.data.ContractsPaging
import io.github.seyoon.futureetp.core.query.Query
import io.github.seyoon.futureetp.core.query.QueryState
import io.github.seyoon.futureetp.feature.commodity.ChartTabController
import io.github.seyoon.futureetp.feature.commodity.prependedShift
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * C-c 월물차트 탭(screens.md C-c, RN `ContractChartScreen` + `useContracts`). 전역 설정은 쓰지 않는다.
 * 이어 받기·기간·제스처·실패 Alert는 C-a와 같은 [ChartTabController]이고, 기간은 C-a와 따로 기억한다(D-107)
 */
class ContractChartViewModel(
    private val fetch: suspend (ContractsQuery) -> ContractsChart,
    appReturns: Flow<Unit> = emptyFlow(),
    invalidations: Flow<Unit> = emptyFlow(),
    now: () -> Long = System::currentTimeMillis,
    private val modelDispatcher: CoroutineDispatcher = Dispatchers.Default,
    cache: CacheSlot<ContractsChart>? = null,
) : ViewModel() {
    private val pages =
        ChartPages(
            viewModelScope,
            ContractsPaging,
            fetchPage = { before -> fetch(ContractsQuery(before)) },
            appReturns = appReturns,
            invalidations = invalidations,
            now = now,
            cache = cache,
        )

    /** 자동 새로고침 대상(화면이 보이는 동안) */
    val query: Query<ContractsChart> = pages.query
    val chart: StateFlow<QueryState<ContractsChart>> = pages.query.state

    private val _model = MutableStateFlow<ContractChartModel?>(null)

    /** [chart]의 데이터로 만든 차트 입력. 데이터가 와도 만들기 전까지 null이다 */
    val model: StateFlow<ContractChartModel?> = _model.asStateFlow()

    private val tab = ChartTabController(viewModelScope) { pages }
    val viewport: ChartViewportState get() = tab.viewport
    val period: StateFlow<ChartPeriod> = tab.period
    val gesture: StateFlow<ChartGesture?> = tab.gesture
    val range: StateFlow<IntRange?> = tab.range
    val loadingOlder: StateFlow<Boolean> = tab.loadingOlder
    val olderFailed: StateFlow<Boolean> = tab.olderFailed

    init {
        viewModelScope.launch {
            chart
                .map { it.data }
                .filterNotNull()
                .distinctUntilChanged { a, b -> a === b }
                .collect { data ->
                    val next = withContext(modelDispatcher) { contractChartModel(data) }
                    val shift = prependedShift(_model.value?.dates.orEmpty(), next.dates)
                    tab.setData(next.dates.size, shift)
                    _model.value = next
                }
        }
    }

    fun retry() = pages.query.refetch()

    fun selectPeriod(next: ChartPeriod) = tab.selectPeriod(next)

    fun resetView() = tab.resetView()

    fun dismissOlderFailed() = tab.dismissOlderFailed()
}
