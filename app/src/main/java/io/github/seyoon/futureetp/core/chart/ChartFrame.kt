package io.github.seyoon.futureetp.core.chart

import io.github.seyoon.futureetp.core.util.formatPrice
import kotlin.math.ceil
import kotlin.math.floor

/** 한 프레임의 그림 영역과 축. 그리기와 상세 박스 배치가 같은 값을 쓴다 */
internal class ChartFrame(
    val plotWidth: Float,
    val plotHeight: Float,
    /** 위 정보 줄 아래. y 자동 맞춤은 이 아래에 봉·선을 넣는다 */
    val dataTop: Float,
    val window: BarWindow,
    /** 일부라도 보이는 봉(y 맞춤용) */
    val range: IntRange,
    val scale: YScale,
) {
    val barPx: Float = plotWidth / window.span.toFloat()

    fun x(index: Int): Float = (window.fractionOf(index) * plotWidth).toFloat()

    /** 화면 x 범위 [x0, x1]에 가운데가 들어가는 봉 순번(비어 있을 수 있다) */
    fun centersIn(
        x0: Float,
        x1: Float,
        count: Int,
    ): IntRange {
        val first = ceil(window.barAt((x0 / plotWidth).toDouble()) - BAR_HALF).toInt().coerceAtLeast(0)
        val last = floor(window.barAt((x1 / plotWidth).toDouble()) - BAR_HALF).toInt().coerceAtMost(count - 1)
        return first..last
    }
}

private const val BAR_HALF = 0.5

/**
 * 계열 하나의 프레임 계산. [hi]·[lo]는 봉마다 y 맞춤 위·아래 끝, [labelWidth]는 우측 y축 라벨 자리(가장 긴 라벨 + 여백)다.
 * [log]가 false면 선형 y축(0 이하 값이 있을 때, D-113)
 */
internal class ChartGeometry(
    private val hi: DoubleArray,
    private val lo: DoubleArray,
    val labelWidth: Float,
    private val text: ChartText,
    private val log: Boolean = true,
) {
    fun frame(
        width: Float,
        height: Float,
        window: BarWindow,
        dataTop: Float,
    ): ChartFrame? {
        val plotWidth = width - labelWidth
        val plotHeight = height - text.xLabelHeight
        val range = visibleRange(hi.size, window)
        val prices = range?.let { priceRange(hi, lo, it) }
        val fits = plotWidth > 0 && plotHeight > dataTop
        if (range == null || prices == null || !fits) return null
        val (min, max) = prices
        val scale =
            if (log) LogYScale(min, max, dataTop, plotHeight) else LinearYScale(min, max, dataTop, plotHeight)
        return ChartFrame(plotWidth, plotHeight, dataTop, window, range, scale)
    }

    companion object {
        /** 우측 y축 라벨 자리: [prices] 중 가장 긴 가격 라벨 + 여백 */
        fun labelWidth(
            text: ChartText,
            prices: Iterable<Double>,
            priceDecimals: Int,
        ): Float =
            (prices.maxOfOrNull { text.width(formatPrice(it, priceDecimals)) } ?: text.width("0")) + text.yLabelPad
    }
}
