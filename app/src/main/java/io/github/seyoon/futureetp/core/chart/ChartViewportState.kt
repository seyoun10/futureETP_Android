package io.github.seyoon.futureetp.core.chart

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * C-a·C-c 공용 확대·이동·십자선 상태(RN `charts/useChartViewport.ts`, D-056, D-087).
 * x만 핀치·드래그, 보이는 봉 기준 y 자동 맞춤(그리기에서 [visibleRange]로), 기간 버튼 범위,
 * 길게 누르기 십자선(봉에 붙을 때 [onSnap], 한 번 더 누르면 사라짐). 그리기 단계에서만 [window]를 읽어
 * 제스처 중에는 다시 그리기만 일어나고 recomposition은 없다
 */
@Stable
class ChartViewportState {
    var count by mutableIntStateOf(0)
        private set
    var window by mutableStateOf(BarWindow(0.0, 1.0))
        private set

    /** 십자선이 붙은 봉 순번. 없으면 null. 손을 떼도 남는다 */
    var crosshair by mutableStateOf<Int?>(null)
        private set

    /** 과거 데이터를 받는 동안 true. 새 터치를 받지 않는다(D-108) */
    var locked by mutableStateOf(false)

    /** 제스처가 기간 범위에서 벗어나면 그 제스처로, 다시 기간 범위(최근 끝)로 돌아오면 null로 부른다 */
    var onViewChange: (ChartGesture?) -> Unit = {}

    /** 보이는 봉 범위가 바뀌거나 핀치·드래그가 끝날 때(가장 과거 봉이 보이면 이전 3년 받기, D-104·D-139) */
    var onVisibleRange: (IntRange) -> Unit = {}

    /** 십자선이 새 봉에 붙을 때(햅틱·상세 박스) */
    var onSnap: (Int) -> Unit = {}

    /** 제스처가 화면 x를 봉 순번으로 바꿀 때 쓰는 그리기 영역. 그리기 단계가 고친다 */
    internal var plotLeft = 0f
    internal var plotWidth = 1f

    /** 이번 터치에서 핀치가 시작됐는지. 켜진 동안 십자선을 켜지 않는다(D-056 보충 2026-11-23) */
    internal var pinchedInTouch = false

    private var homeBars: Int? = null
    private var activeGesture: ChartGesture? = null
    private var away: ChartGesture? = null
    private var lastRange: IntRange? = null

    /** '전체'보다 확대돼 있는지. '전체'에서는 드래그를 막는다(D-056) */
    val zoomed: Boolean get() = window.span < count - 1e-3

    /**
     * 봉 배열을 바꾼다. 앞에 [prepended]개 과거 봉이 붙었으면 보던 날짜 범위를 유지하고(D-104),
     * 기간 범위에 있으면 같은 기간으로 다시 맞춘다. 데이터가 바뀌면 십자선을 지운다(옛 순번으로 다른 봉을 가리키지 않게)
     */
    fun setData(
        count: Int,
        prepended: Int = 0,
    ) {
        val first = this.count == 0
        this.count = count
        crosshair = null
        val home = homeBars
        window =
            when {
                home != null && (first || away == null) -> periodWindow(count, home)
                first -> fullWindow(count)
                else -> shiftedWindow(count, window, prepended)
            }
        reportRange(force = false)
    }

    /** 기간 버튼·되돌리기. 마지막 [barCount]개 봉에 맞추고 십자선을 지운다 */
    fun showPeriod(barCount: Int) {
        homeBars = barCount
        away = null
        crosshair = null
        window = periodWindow(count, barCount)
        reportRange(force = false)
    }

    fun hideCrosshair() {
        crosshair = null
    }

    internal fun fraction(x: Float): Double = ((x - plotLeft) / plotWidth).toDouble()

    internal fun pressAt(x: Float) {
        if (pinchedInTouch || count == 0) return
        val index = barIndexAt(count, window, fraction(x))
        if (index != crosshair) {
            crosshair = index
            onSnap(index)
        }
    }

    internal fun beginGesture(gesture: ChartGesture) {
        activeGesture = gesture
        if (gesture == ChartGesture.ZOOM) pinchedInTouch = true
    }

    internal fun pan(deltaX: Float) {
        if (activeGesture != ChartGesture.PAN) return
        moveTo(panWindow(count, window, (deltaX / plotWidth).toDouble()))
    }

    internal fun pinch(
        zoom: Float,
        fromX: Float,
        toX: Float,
    ) {
        moveTo(pinchWindow(count, window, zoom.toDouble(), fraction(fromX), fraction(toX)))
    }

    /** 핀치·드래그가 끝나면 범위가 그대로여도 다시 알린다(가장 과거 끝에서 더 끌어 다시 받기, D-139) */
    internal fun endGesture() {
        activeGesture = null
        reportRange(force = true)
    }

    private fun moveTo(next: BarWindow) {
        if (next.near(window)) return
        window = next
        val home = homeBars
        if (home != null) {
            val change = nextAway(next, periodWindow(count, home), activeGesture, away)
            if (change is AwayChange.To) {
                away = change.away
                onViewChange(change.away)
            }
        }
        reportRange(force = false)
    }

    private fun reportRange(force: Boolean) {
        val range = visibleRange(count, window) ?: return
        if (force || range != lastRange) {
            lastRange = range
            onVisibleRange(range)
        }
    }
}
