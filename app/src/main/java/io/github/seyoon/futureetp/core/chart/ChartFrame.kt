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
    val scale: LogYScale,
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

/** 봉 계열 하나의 프레임 계산. y축 라벨 폭은 계열이 바뀔 때만 잰다 */
internal class ChartGeometry(
    private val text: ChartText,
    private val series: CandleSeries,
    priceDecimals: Int,
) {
    /** 우측 y축 라벨 자리(가장 큰 가격 라벨 + 여백) */
    val labelWidth: Float = text.width(formatPrice(series.hi.maxOrNull() ?: 1.0, priceDecimals)) + text.yLabelPad

    fun frame(
        width: Float,
        height: Float,
        window: BarWindow,
        dataTop: Float,
    ): ChartFrame? {
        val plotWidth = width - labelWidth
        val plotHeight = height - text.xLabelHeight
        val range = visibleRange(series.size, window)
        val prices = range?.let { priceRange(series.hi, series.lo, it) }
        val fits = plotWidth > 0 && plotHeight > dataTop
        if (range == null || prices == null || !fits) return null
        return ChartFrame(
            plotWidth,
            plotHeight,
            dataTop,
            window,
            range,
            LogYScale(prices.first, prices.second, dataTop, plotHeight),
        )
    }
}
