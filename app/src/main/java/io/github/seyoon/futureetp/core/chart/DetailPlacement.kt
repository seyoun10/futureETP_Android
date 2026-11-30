package io.github.seyoon.futureetp.core.chart

import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/**
 * 십자선 상세 박스 위치(RN `useDetailPlacement`, screens.md C-a 길게 누르기). 차트 영역(위 정보 줄 제외)에서 [inset] 안쪽 네 귀퉁이 중
 * 봉·선을 가장 적게 가리는 곳이다. [lineWidths]는 선마다 굵기(px)
 */
@Suppress("LongParameterList")
internal fun detailOffset(
    frame: ChartFrame,
    series: CandleSeries,
    lines: List<ChartLine>,
    lineWidths: FloatArray,
    crosshair: Int,
    boxWidth: Int,
    boxHeight: Int,
    inset: Float,
): IntOffset {
    val area = ChartRect(inset, frame.dataTop + inset, frame.plotWidth - inset, frame.plotHeight - inset)
    val y = frame.scale::y
    val corner =
        leastCoveredCorner(area, boxWidth.toFloat(), boxHeight.toFloat(), frame.x(crosshair)) { x0, x1, visit ->
            for (i in frame.centersIn(x0, x1, series.size)) {
                visit(y(series.high[i]), y(series.low[i]))
                lines.forEachIndexed { n, line ->
                    val p = line.values[i]
                    if (p.isNaN() || p <= 0) return@forEachIndexed
                    val ly = y(p)
                    visit(ly - lineWidths[n] / 2, ly + lineWidths[n] / 2)
                }
            }
        }
    val r = cornerRect(area, boxWidth.toFloat(), boxHeight.toFloat(), corner)
    return IntOffset(r.left.roundToInt(), r.top.roundToInt())
}
