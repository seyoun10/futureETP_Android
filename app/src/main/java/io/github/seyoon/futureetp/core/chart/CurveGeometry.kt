package io.github.seyoon.futureetp.core.chart

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.theme.UpDownPalette
import io.github.seyoon.futureetp.core.theme.changeColor
import io.github.seyoon.futureetp.core.util.formatPrice
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

// C-b 커브 차트 배치(RN `CurveChart`의 layout·pctLabels·detail 귀퉁이). 그리기와 나눠 크기·데이터가 바뀔 때만 계산한다

private const val TICK_COUNT = 5

/** 점은 칸 가운데 */
private const val HALF = 0.5f

/** 위아래 여백 = 값 범위의 이 비율 */
private const val Y_PAD_RATIO = 0.08

/** 모두 같은 값이면 값의 이 비율 폭을 기준으로 여백을 둔다 */
private const val FLAT_SPAN_RATIO = 0.02

/** 커브 차트 길이(px) */
internal class CurveDims(
    private val density: Density,
) {
    private fun px(dp: Float) = with(density) { dp.dp.toPx() }

    val dot = px(DOT_DP)
    val stroke = px(1f)
    val labelGap = px(LABEL_GAP_DP)
    val yLabelGap = px(LABEL_GAP_DP)
    val inset = with(density) { Spacing.sm.toPx() }
    val dashOn = px(DASH_ON_DP)
    val dashOff = px(DASH_OFF_DP)

    private companion object {
        const val DOT_DP = 3f
        const val LABEL_GAP_DP = 4f

        /** 비교일 점선(RN `CURVE_DASH`, 촘촘한 3·2) */
        const val DASH_ON_DP = 3f
        const val DASH_OFF_DP = 2f
    }
}

/**
 * 크기 하나의 커브 배치. 선·점은 정보 줄 사이([dataTop]~[dataBottom])에 맞추고, 격자·눈금은 그림 영역 전체([top]~[plotBottom])에 그린다.
 * y축은 C-a처럼 log이고 0 이하 값이 있으면(2020-04 CL 음수 정산) 선형이다(D-113)
 */
@Suppress("LongParameterList")
internal class CurveGeometry(
    val top: Float,
    val dataTop: Float,
    val dataBottom: Float,
    val plotBottom: Float,
    val right: Float,
    val slot: Float,
    val ticks: List<Double>,
    val tickLabels: List<String>,
    private val log: Boolean,
    private val yMax: Double,
    private val perPx: Double,
) {
    fun x(i: Int): Float = slot * (i + HALF)

    fun y(v: Double): Float = (dataTop + (yMax - axis(log, v)) / perPx).toFloat()

    /** 점 가운데에 맞춘 글자 왼쪽. 첫·끝 칸에서 칸 반폭보다 넓으면 그림 영역 안으로 민다 */
    fun textX(
        i: Int,
        width: Float,
    ): Float = min(max(x(i) - width / 2, 0f), right - width)
}

private fun axis(
    log: Boolean,
    v: Double,
): Double = if (log) ln(v) else v

private fun fromAxis(
    log: Boolean,
    v: Double,
): Double = if (log) exp(v) else v

/** 배치할 수 없으면(값이 없거나 크기 0) null */
@Suppress("LongParameterList")
internal fun curveGeometry(
    data: CurveChartData,
    width: Float,
    height: Float,
    overlayTop: Float,
    overlayBottom: Float,
    text: ChartText,
    dims: CurveDims,
): CurveGeometry? {
    val prices = data.points.flatMap { listOfNotNull(it.base, it.current) }
    if (prices.isEmpty() || width <= 0f || height <= 0f) return null
    val lo = prices.min()
    val hi = prices.max()
    val log = lo > 0
    val span = axis(log, hi) - axis(log, lo)
    val flat = if (log) FLAT_SPAN_RATIO else abs(hi) * FLAT_SPAN_RATIO
    val pad = (span.takeIf { it != 0.0 } ?: flat.takeIf { it != 0.0 } ?: 1.0) * Y_PAD_RATIO
    val yMin = axis(log, lo) - pad
    val yMax = axis(log, hi) + pad
    // 위 여백은 RN `TOP = CHART_FONT_SIZE + spacing.sm`
    val top = text.textHeight + dims.inset
    val plotBottom = height - text.xLabelHeight
    val dataTop = top + overlayTop
    val dataBottom = plotBottom - overlayBottom
    val perPx = (yMax - yMin) / max(dataBottom - dataTop, 1f)
    // 눈금 값은 1·2·5 간격(커브는 한 자릿수 배 안쪽이라 log 눈금 대신 C-a처럼 고른 값)
    val ticks =
        niceTicks(
            fromAxis(log, yMin - (plotBottom - dataBottom) * perPx),
            fromAxis(log, yMax + (dataTop - top) * perPx),
            TICK_COUNT,
        )
    val decimals = tickDecimals(ticks, data.priceDecimals)
    val tickLabels = ticks.map { formatPrice(it, decimals) }
    // 축 폭은 눈금 글자와 십자선 가격 라벨(가격 자릿수 전부) 중 넓은 쪽. 눈금만 보면 `86.85`가 잘린다
    val tickWidth = (tickLabels.maxOfOrNull(text::width) ?: 0f) + text.yLabelPad
    val widestPrice =
        data.points
            .mapNotNull { it.current ?: it.base }
            .maxOfOrNull { text.width(formatPrice(it, data.priceDecimals)) } ?: 0f
    val crosshairWidth = widestPrice + text.pad * 2 + 1
    val right = width - max(tickWidth, crosshairWidth)
    val slot = right / data.points.size
    return CurveGeometry(top, dataTop, dataBottom, plotBottom, right, slot, ticks, tickLabels, log, yMax, perPx)
}

/** 점 위 변화율 라벨 하나. [y]는 글자 아래 끝 */
internal class CurvePctLabel(
    val text: String,
    val color: Color,
    val x: Float,
    val y: Float,
    val width: Float,
)

/** 표시 자릿수로 반올림해 음수인지(0.0%는 방향 없음이라 위) */
internal fun roundsNegative(
    pct: Double,
    decimals: Int,
): Boolean = !pct.isNaN() && BigDecimal(pct).setScale(decimals, RoundingMode.HALF_UP).signum() < 0

/** 두 선의 선분. 값이 빠진 월물에서 끊긴다 */
internal fun curveSegments(
    points: List<CurveChartPoint>,
    g: CurveGeometry,
): List<Segment> =
    listOf(CurveChartPoint::base, CurveChartPoint::current).flatMap { value ->
        points.indices.toList().zipWithNext().mapNotNull { (i, j) ->
            val v = value(points[i]) ?: return@mapNotNull null
            val next = value(points[j]) ?: return@mapNotNull null
            Segment(g.x(i), g.y(v), g.x(j), g.y(next))
        }
    }

/**
 * 변화율은 모든 월물에 붙인다. 오르면 점 위, 내리면 점 아래이고, 이웃과 겹치면 같은 쪽 바깥으로 밀어낸다.
 * 선과 겹치면 좌우로 민다(D-118, D-122, D-123)
 */
internal fun curvePctLabels(
    data: CurveChartData,
    g: CurveGeometry,
    text: ChartText,
    dims: CurveDims,
    palette: UpDownPalette,
): List<CurvePctLabel> {
    class Item(
        val label: String,
        val color: Color,
        val input: PctLabelInput,
    )
    val items =
        data.points.mapIndexedNotNull { i, p ->
            val pct = p.changePct ?: return@mapIndexedNotNull null
            val ys = listOfNotNull(p.base, p.current).map(g::y)
            val label = data.formatPct(pct)
            val width = text.width(label)
            Item(
                label,
                changeColor(pct, palette, data.pctDecimals),
                PctLabelInput(
                    x = g.textX(i, width),
                    anchor = g.x(i),
                    width = width,
                    top = ys.min() - dims.dot,
                    bottom = ys.max() + dims.dot,
                    below = roundsNegative(pct, data.pctDecimals),
                ),
            )
        }
    val positions =
        placePctLabels(
            items.map { it.input },
            PctLabelBounds(text.textHeight, dims.labelGap, g.dataTop, g.dataBottom, 0f, g.right),
            curveSegments(data.points, g),
        )
    return items.mapIndexed { n, item ->
        CurvePctLabel(item.label, item.color, positions[n].x, positions[n].y, item.input.width)
    }
}

/** 상세 박스 귀퉁이 고르기용: 화면 x 범위 [x0, x1]의 점·선분·변화율 라벨 세로 구간을 [visit]에 넘긴다 */
@Suppress("LongParameterList")
internal fun curveMarksIn(
    points: List<CurveChartPoint>,
    g: CurveGeometry,
    labels: List<CurvePctLabel>,
    dims: CurveDims,
    textHeight: Float,
    x0: Float,
    x1: Float,
    visit: (Float, Float) -> Unit,
) {
    for (value in listOf(CurveChartPoint::base, CurveChartPoint::current)) {
        points.forEachIndexed { i, p ->
            val v = value(p) ?: return@forEachIndexed
            val px = g.x(i)
            val py = g.y(v)
            if (px >= x0 - dims.dot && px <= x1 + dims.dot) visit(py - dims.dot, py + dims.dot)
        }
    }
    for (s in curveSegments(points, g)) {
        val a = max(s.x0, x0)
        val b = min(s.x1, x1)
        if (a > b) continue
        val at = { x: Float -> s.y0 + (s.y1 - s.y0) * (x - s.x0) / (s.x1 - s.x0) }
        visit(min(at(a), at(b)), max(at(a), at(b)))
    }
    for (l in labels) {
        if (l.x + l.width >= x0 && l.x <= x1) visit(l.y - textHeight, l.y)
    }
}
