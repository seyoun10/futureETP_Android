package io.github.seyoon.futureetp.feature.commodity

import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartPeriod
import io.github.seyoon.futureetp.core.chart.ChartViewportState
import io.github.seyoon.futureetp.core.data.ChartPages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 이전 3년 받기가 이 시간 안에 끝나지 않으면 로딩·차단을 거두고 실패 Alert를 띄운다(D-139) */
const val OLDER_TIMEOUT_MS = 5_000L

/**
 * 날짜 배열이 바뀔 때 앞에 붙은 날 수. 옛 첫 날이 새 배열에 있으면 그 순번(이전 3년), 새 첫 날이 옛 배열에 있으면 음수(새로고침으로 창이 밀림).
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
 * C-a·C-c 차트 탭 공통 상태(RN `useChartPeriodView` + `useOlderPages`, screens.md C-a 기간과 제스처).
 * 차트 상태([viewport]), 기간 선택·제스처, 보이는 범위, 이전 3년 받기(5초 시간 초과·실패 Alert)를 갖는다.
 * 고른 기간은 이것을 가진 ViewModel(C 화면)이 있는 동안 기억하고 목록으로 나가면 잊는다. C-a와 C-c는 따로 고른다(D-107)
 */
class ChartTabController(
    private val scope: CoroutineScope,
    private val pages: () -> ChartPages<*>?,
) {
    val viewport = ChartViewportState()

    private val _period = MutableStateFlow(ChartPeriod.DEFAULT)
    val period: StateFlow<ChartPeriod> = _period.asStateFlow()

    private val _gesture = MutableStateFlow<ChartGesture?>(null)

    /** 제스처로 기간 범위에서 벗어났으면 그 제스처. 한 번 핀치하면 이후 드래그해도 ZOOM이다 */
    val gesture: StateFlow<ChartGesture?> = _gesture.asStateFlow()

    private val _range = MutableStateFlow<IntRange?>(null)

    /** 보이는 날 범위(끝값 라벨, 가까운 기간) */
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
    }

    /** 새 데이터([count]개, 앞에 [shift]개가 붙음). 같은 프레임에 보던 범위를 보정하고 십자선을 지운다 */
    fun setData(
        count: Int,
        shift: Int,
    ) = viewport.setData(count, shift)

    /** 기간 칩. 십자선을 지우고 마지막 날에 맞춘다 */
    fun selectPeriod(next: ChartPeriod) {
        _period.value = next
        resetView()
    }

    /** [↻] 되돌리기: 선택한 기간의 최근 위치로 */
    fun resetView() {
        _gesture.value = null
        viewport.showPeriod(_period.value.bars)
    }

    fun dismissOlderFailed() {
        _olderFailed.value = false
    }

    /**
     * 가장 과거 날이 보이면 이전 3년을 받는다(D-104). 보이는 범위를 알릴 때만 확인해 실패해도 같은 자리에서 반복하지 않는다.
     * 5초가 지나면 로딩을 거두고 실패 Alert. 거둔 회차의 늦은 응답은 데이터만 붙인다(D-139)
     */
    private fun loadOlder() {
        val target = pages()
        if (target == null || !target.hasOlder || _loadingOlder.value) return
        val run = ++olderRun
        setLoading(true)
        scope.launch {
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
}
