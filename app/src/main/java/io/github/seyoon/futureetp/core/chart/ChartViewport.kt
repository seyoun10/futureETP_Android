package io.github.seyoon.futureetp.core.chart

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

// C-a·C-c 공용 x축 확대·이동 계산(RN `charts/fitTransform.ts`, D-056). 모두 순수 함수다.
// RN은 픽셀 변환 행렬(k, tx)로 다루지만 여기서는 봉 순번 공간의 창으로 다룬다. 봉 i는 [i, i+1)을 차지하고
// 가운데가 i + 0.5다. 창은 화면 왼쪽 끝의 소수 봉 순번(first)과 화면 폭에 들어가는 봉 수(span)다.
// 과거 봉이 앞에 붙으면 first에 붙은 봉 수만 더하면 보던 날짜 범위가 그대로다(D-104)

/** 최대 확대에서도 보이는 최소 봉 수 */
const val MIN_VISIBLE_BARS = 20

/** 위·아래 여백(차트 높이 대비) */
private const val Y_PADDING = 0.06f
private const val EPSILON = 1e-3

/** 봉 가운데(봉 i는 [i, i+1)) */
private const val BAR_CENTER = 0.5

/** 보이는 창. [first]는 화면 왼쪽 끝 봉 순번(소수), [span]은 화면 폭에 들어가는 봉 수 */
data class BarWindow(
    val first: Double,
    val span: Double,
) {
    val last: Double get() = first + span

    /** 봉 [index] 가운데의 화면 위치(0 = 왼쪽 끝, 1 = 오른쪽 끝) */
    fun fractionOf(index: Int): Double = (index + BAR_CENTER - first) / span

    /** 화면 위치 [fraction](0~1)의 소수 봉 순번 */
    fun barAt(fraction: Double): Double = first + fraction * span

    fun near(other: BarWindow): Boolean = abs(first - other.first) < EPSILON && abs(span - other.span) < EPSILON
}

/** 드래그(이동)는 보이는 봉 수가 그대로라 기간 선택 표시를 남기고, 핀치(확대·축소)는 지운다(screens.md C-a) */
enum class ChartGesture { PAN, ZOOM }

/** 확대 상한. 봉이 최소 봉 수보다 적으면 확대하지 않는다 */
private fun minSpan(count: Int): Double = min(MIN_VISIBLE_BARS, count).toDouble()

/** 축소는 '전체'까지, 확대는 최소 봉 수까지, 이동은 데이터 시작부터 끝까지 */
fun clampWindow(
    count: Int,
    window: BarWindow,
): BarWindow {
    if (count <= 0) return BarWindow(0.0, 1.0)
    val span = window.span.coerceIn(minSpan(count), count.toDouble())
    return BarWindow(window.first.coerceIn(0.0, count - span), span)
}

/** '전체'(모든 봉) */
fun fullWindow(count: Int): BarWindow = clampWindow(count, BarWindow(0.0, count.toDouble()))

/** 마지막 [barCount]개 봉이 보이는 창(기간 버튼) */
fun periodWindow(
    count: Int,
    barCount: Int,
): BarWindow = clampWindow(count, BarWindow((count - barCount).toDouble(), barCount.toDouble()))

/** 손가락 아래 지점이 그대로 손가락 아래에 오게 끈다. [deltaFraction]은 화면 폭 대비 이동량(오른쪽 +) */
fun panWindow(
    count: Int,
    window: BarWindow,
    deltaFraction: Double,
): BarWindow = clampWindow(count, window.copy(first = window.first - deltaFraction * window.span))

/**
 * 핀치 한 프레임. 이전 프레임 손가락 가운데([fromFraction])에 있던 봉 순번이 지금 손가락 가운데([toFraction])에 오도록
 * [zoom]배 확대한다(1보다 크면 확대). 배율을 먼저 제한해 최대·최소 배율에서 더 벌리거나 오므려도 화면이 밀리지 않는다
 */
fun pinchWindow(
    count: Int,
    window: BarWindow,
    zoom: Double,
    fromFraction: Double,
    toFraction: Double,
): BarWindow {
    if (count <= 0 || zoom <= 0.0) return window
    val span = (window.span / zoom).coerceIn(minSpan(count), count.toDouble())
    val anchor = window.barAt(fromFraction)
    return clampWindow(count, BarWindow(anchor - toFraction * span, span))
}

/** 과거 봉 [shift]개가 앞에 붙은 뒤에도 같은 날짜 범위가 보이는 창(D-104) */
fun shiftedWindow(
    count: Int,
    window: BarWindow,
    shift: Int,
): BarWindow = clampWindow(count, window.copy(first = window.first + shift))

/** 일부라도 화면 안에 있는 봉 순번 범위 [i0, i1]. 봉이 없으면 null */
fun visibleRange(
    count: Int,
    window: BarWindow,
): IntRange? {
    if (count <= 0) return null
    val i0 = floor(window.first).toInt().coerceIn(0, count - 1)
    val i1 = (ceil(window.last).toInt() - 1).coerceIn(i0, count - 1)
    return i0..i1
}

/** 화면 위치 [fraction]에 있는 봉 순번(십자선 스냅) */
fun barIndexAt(
    count: Int,
    window: BarWindow,
    fraction: Double,
): Int = floor(window.barAt(fraction)).toInt().coerceIn(0, max(count - 1, 0))

/**
 * 제스처 뒤 창이 기간 범위([home])에서 벗어났거나 돌아왔을 때의 다음 상태(RN `viewportChange.nextAway`).
 * [away]는 벗어났다고 알린 제스처다. 범위 끝에서 더 밀어 그대로면 알리지 않는다.
 * 알릴 것이 없으면 [AwayChange.None], 있으면 새 away(돌아오면 null)
 */
fun nextAway(
    window: BarWindow,
    home: BarWindow,
    gesture: ChartGesture?,
    away: ChartGesture?,
): AwayChange {
    val sameSpan = abs(window.span - home.span) < EPSILON
    val atHome = sameSpan && abs(window.first - home.first) < EPSILON
    return when {
        atHome && away == null -> AwayChange.None
        atHome -> AwayChange.To(null)
        gesture != null && away == null -> AwayChange.To(gesture)
        // 드래그로 벗어난 뒤 핀치로 배율까지 바꿨다
        gesture == ChartGesture.ZOOM && away == ChartGesture.PAN && !sameSpan -> AwayChange.To(ChartGesture.ZOOM)
        else -> AwayChange.None
    }
}

sealed interface AwayChange {
    data object None : AwayChange

    data class To(
        val away: ChartGesture?,
    ) : AwayChange
}

/** y축 가격 ↔ 화면 px. [log]면 log scale(눈금도 log) */
interface YScale {
    val log: Boolean

    fun y(price: Double): Float

    fun price(y: Float): Double
}

/** 보이는 봉의 위·아래 끝 가격(봉 위 선까지 포함한 envelope)으로 정한 log y축. [top]·[bottom]은 화면 px */
class LogYScale(
    minPrice: Double,
    maxPrice: Double,
    top: Float,
    bottom: Float,
) : YScale {
    private val lnMax = ln(max(maxPrice, Double.MIN_VALUE))
    private val lnMin = ln(max(minPrice, Double.MIN_VALUE))
    private val pad = (bottom - top) * Y_PADDING
    private val y0 = top + pad
    private val scale = (bottom - top - 2 * pad) / max(lnMax - lnMin, 1e-9)

    override val log: Boolean get() = true

    override fun y(price: Double): Float = (y0 + (lnMax - ln(price)) * scale).toFloat()

    override fun price(y: Float): Double = exp(lnMax - (y - y0) / scale)
}

/** 0 이하 값이 있어 log를 못 쓸 때의 선형 y축(C-c, 2020-04 CL 음수 정산, D-113) */
class LinearYScale(
    private val minPrice: Double,
    private val maxPrice: Double,
    top: Float,
    bottom: Float,
) : YScale {
    private val pad = (bottom - top) * Y_PADDING
    private val y0 = top + pad
    private val scale = (bottom - top - 2 * pad) / max(maxPrice - minPrice, 1e-9)

    override val log: Boolean get() = false

    override fun y(price: Double): Float = (y0 + (maxPrice - price) * scale).toFloat()

    override fun price(y: Float): Double = maxPrice - (y - y0) / scale
}

/** [range] 안 봉의 envelope 최저·최고 가격. 값이 없으면 null */
fun priceRange(
    hi: DoubleArray,
    lo: DoubleArray,
    range: IntRange,
): Pair<Double, Double>? {
    var min = Double.POSITIVE_INFINITY
    var max = Double.NEGATIVE_INFINITY
    for (i in range) {
        if (lo[i] < min) min = lo[i]
        if (hi[i] > max) max = hi[i]
    }
    return if (min.isFinite() && max.isFinite()) min to max else null
}
