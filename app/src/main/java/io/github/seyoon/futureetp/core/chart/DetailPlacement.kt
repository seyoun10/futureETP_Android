package io.github.seyoon.futureetp.core.chart

import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

/**
 * 십자선 상세 박스 위치(RN `useDetailPlacement`, screens.md C-a 길게 누르기). 차트 영역(위 정보 줄 제외)에서 [inset] 안쪽 네 귀퉁이 중
 * 봉·선을 가장 적게 가리는 곳이다. [marksAt]은 봉 순번 하나에서 그려진 것의 화면 y 구간(위, 아래)을 모두 알린다
 */
@Suppress("LongParameterList")
internal fun detailOffset(
    frame: ChartFrame,
    count: Int,
    crosshair: Int,
    boxWidth: Int,
    boxHeight: Int,
    inset: Float,
    marksAt: (index: Int, visit: (Float, Float) -> Unit) -> Unit,
): IntOffset {
    val area = ChartRect(inset, frame.dataTop + inset, frame.plotWidth - inset, frame.plotHeight - inset)
    val corner =
        leastCoveredCorner(area, boxWidth.toFloat(), boxHeight.toFloat(), frame.x(crosshair)) { x0, x1, visit ->
            for (i in frame.centersIn(x0, x1, count)) marksAt(i, visit)
        }
    val r = cornerRect(area, boxWidth.toFloat(), boxHeight.toFloat(), corner)
    return IntOffset(r.left.roundToInt(), r.top.roundToInt())
}

/** 봉 순번 [index]에서 값이 있는 선마다 선 굵기([lineWidths], px)만큼의 y 구간을 알린다 */
internal fun visitLines(
    lines: List<ChartLine>,
    lineWidths: FloatArray,
    index: Int,
    scale: YScale,
    visit: (Float, Float) -> Unit,
) {
    lines.forEachIndexed { n, line ->
        val p = line.values[index]
        if (p.isNaN() || (scale.log && p <= 0)) return@forEachIndexed
        val y = scale.y(p)
        visit(y - lineWidths[n] / 2, y + lineWidths[n] / 2)
    }
}
