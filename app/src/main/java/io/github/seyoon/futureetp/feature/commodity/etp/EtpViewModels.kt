package io.github.seyoon.futureetp.feature.commodity.etp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.seyoon.futureetp.core.api.model.EtpDetail
import io.github.seyoon.futureetp.core.api.model.EtpList
import io.github.seyoon.futureetp.core.query.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * C-d ETP 목록 탭(screens.md C-d, RN `EtpListScreen` + `useEtps`). 하루 1회 수집이라 자동 새로고침은 없고
 * 앱 복귀·새 접근 키 저장 때만 다시 조회한다. 필터·정렬은 받은 목록 안에서 하고 기억하지 않는다(D-017)
 */
class EtpListViewModel(
    fetch: suspend () -> EtpList,
    appReturns: Flow<Unit> = emptyFlow(),
    invalidations: Flow<Unit> = emptyFlow(),
    now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val query: Query<EtpList> =
        Query(viewModelScope, fetch, appReturns = appReturns, invalidations = invalidations, now = now)

    private val _filters = MutableStateFlow(EtpFilters())
    val filters: StateFlow<EtpFilters> = _filters.asStateFlow()

    private val _sort = MutableStateFlow(EtpSort.DEFAULT)
    val sort: StateFlow<EtpSort> = _sort.asStateFlow()

    fun setFilters(filters: EtpFilters) {
        _filters.value = filters
    }

    fun setSort(sort: EtpSort) {
        _sort.value = sort
    }

    fun retry() = query.refetch()
}

/** C-d-a ETP 상세(screens.md C-d-a, RN `EtpDetailScreen` + `useEtp`). 자동 새로고침은 없다 */
class EtpDetailViewModel(
    fetch: suspend () -> EtpDetail,
    appReturns: Flow<Unit> = emptyFlow(),
    invalidations: Flow<Unit> = emptyFlow(),
    now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    val query: Query<EtpDetail> =
        Query(viewModelScope, fetch, appReturns = appReturns, invalidations = invalidations, now = now)

    fun retry() = query.refetch()
}
