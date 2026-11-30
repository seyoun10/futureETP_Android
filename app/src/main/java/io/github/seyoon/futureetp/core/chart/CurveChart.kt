package io.github.seyoon.futureetp.core.chart

import android.graphics.Canvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.theme.UpDownPalette
import io.github.seyoon.futureetp.core.util.formatPrice
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 월 라벨 위 여백(RN `y={size.height - BOTTOM + 4}`) */
private const val MONTH_LABEL_TOP = 4f

/** 십자선 x축 라벨 상자 위 여백 */
private const val CROSSHAIR_LABEL_TOP = 2f

private class CurvePaths(
    val base: Path,
    val current: Path,
)

private fun curvePaths(
    points: List<CurveChartPoint>,
    g: CurveGeometry,
): CurvePaths {
    fun build(value: (CurveChartPoint) -> Double?): Path =
        Path().apply {
            var drawing = false
            points.forEachIndexed { i, p ->
                val v = value(p)
                if (v == null) {
                    drawing = false
                } else {
                    if (drawing) lineTo(g.x(i), g.y(v)) else moveTo(g.x(i), g.y(v))
                    drawing = true
                }
            }
        }
    return CurvePaths(build(CurveChartPoint::base), build(CurveChartPoint::current))
}

/** 한 크기의 그리기 입력 묶음 */
private class CurveScene(
    val g: CurveGeometry,
    val paths: CurvePaths,
    val pct: List<CurvePctLabel>,
    val monthLabels: List<String>,
    val monthStride: Int,
    val strideAnchor: Int,
)

/**
 * C-b 월물커브 선차트(RN `charts/CurveChart.tsx`, screens.md C-b). 기준일은 흰색 실선 + 빈 점, 비교일은 회색 점선 + 찬 점,
 * 변화율은 등락 색으로 오르면 점 위, 내리면 점 아래(반올림해 0이면 위). 확대·이동이 없다.
 * 십자선은 C-a와 같다(D-056): 길게 누르면 나타나 끄는 대로 월물에 붙고(햅틱), 손을 떼도 남아 있는 동안은 길게 누르지 않고 끌어도
 * 따라오며, 한 번 더 누르면 사라진다. 가로선·y축 가격 라벨은 현재가(없으면 기준일 값)를 따른다.
 * - [overlayTop]: 차트 안 위쪽 정보 줄(범례·롤 수익률). 선·점은 그 아래에 맞춘다
 * - [floating]: x축 라벨 위 가운데 안내(휴장일 이동). [onResetView]가 있으면 그 아래 [↻]을 띄운다. 선·점은 둘 위에 맞춘다
 * - [detail]: 십자선이 붙은 월물의 상세 박스. 점·선·변화율을 가장 적게 가리는 귀퉁이에 둔다
 */
@Suppress("LongParameterList")
@Composable
fun CurveChart(
    data: CurveChartData,
    monthNames: List<String>,
    palette: UpDownPalette,
    modifier: Modifier = Modifier,
    overlayTop: (@Composable () -> Unit)? = null,
    floating: (@Composable () -> Unit)? = null,
    onResetView: (() -> Unit)? = null,
    resetLabel: String = "",
    detail: @Composable (Int) -> Unit,
) {
    val density = LocalDensity.current
    val text = remember(density) { ChartText(density) }
    val dims = remember(density) { CurveDims(density) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var insetTop by remember { mutableFloatStateOf(0f) }
    var insetBottom by remember { mutableFloatStateOf(0f) }
    // 십자선이 붙은 월물. null이면 십자선이 없다
    var selected by remember { mutableStateOf<Int?>(null) }
    val scene =
        remember(data, size, insetTop, insetBottom, text, palette, monthNames) {
            curveScene(data, size, insetTop, insetBottom, text, dims, palette, monthNames)
        }
    val haptic = LocalHapticFeedback.current
    // 제스처는 한 번만 붙이므로 최신 배치·데이터를 읽는다
    val snapTo by rememberUpdatedState { x: Float ->
        scene?.let { s ->
            val index = nearestSlot(x, 0f, s.g.slot, data.points.size)
            if (index != null && index != selected) {
                selected = index
                haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
        Unit
    }
    val shown = selected?.takeIf { it < data.points.size }

    Box(modifier.onSizeChanged { size = it }) {
        Canvas(
            Modifier
                .fillMaxSize()
                .curveGestures({ selected != null }, { snapTo(it) }) { selected = null },
        ) {
            val s = scene ?: return@Canvas
            drawScene(s, data, text, dims, shown)
        }
        overlayTop?.let { content ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(AppColors.overlay)
                    .onSizeChanged { insetTop = it.height.toFloat() },
            ) { content() }
        }
        FloatingControls(floating, onResetView, resetLabel, { selected = null }) {
            insetBottom = if (it > 0) it + dims.inset else 0f
        }
        if (shown != null && scene != null) {
            CurveDetailPlacement(scene, data.points, dims, text.textHeight, shown) { detail(shown) }
        }
    }
}

/** x축 라벨 위 가운데 안내와 [↻]. 높이를 [onHeight]로 알려 선·점이 그 위에 오게 한다 */
@Composable
private fun BoxScope.FloatingControls(
    floating: (@Composable () -> Unit)?,
    onResetView: (() -> Unit)?,
    resetLabel: String,
    hideCrosshair: () -> Unit,
    onHeight: (Int) -> Unit,
) {
    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = X_LABEL_HEIGHT + Spacing.sm)
            .onSizeChanged { onHeight(it.height) },
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        floating?.invoke()
        onResetView?.let { reset ->
            ChartResetButton(resetLabel) {
                hideCrosshair()
                reset()
            }
        }
    }
}

@Suppress("LongParameterList")
private fun curveScene(
    data: CurveChartData,
    size: IntSize,
    insetTop: Float,
    insetBottom: Float,
    text: ChartText,
    dims: CurveDims,
    palette: UpDownPalette,
    monthNames: List<String>,
): CurveScene? {
    val g =
        curveGeometry(data, size.width.toFloat(), size.height.toFloat(), insetTop, insetBottom, text, dims)
            ?: return null
    val months =
        data.points.map { monthTickLabel(MonthTick(0, it.contractMonth.year, it.contractMonth.monthValue), monthNames) }
    // x축 라벨은 겹치지 않게 n개마다 하나씩 쓰고, 첫 1월(연도)이 빠지지 않게 그 칸에 맞춘다(D-121)
    val widest = AxisStyle(text, dims.labelGap, monthNames).widestMonth
    val stride = labelStride(g.slot, widest + dims.labelGap)
    val firstJanuary = data.points.indexOfFirst { it.contractMonth.monthValue == 1 }
    return CurveScene(
        g = g,
        paths = curvePaths(data.points, g),
        pct = curvePctLabels(data, g, text, dims, palette),
        monthLabels = months,
        monthStride = stride,
        strideAnchor = if (firstJanuary < 0) 0 else firstJanuary % stride,
    )
}

private fun DrawScope.drawScene(
    s: CurveScene,
    data: CurveChartData,
    text: ChartText,
    dims: CurveDims,
    selected: Int?,
) {
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        drawTicks(native, s.g, text, dims)
        drawCurves(s, data.points, dims)
        drawMonthLabels(native, s, text)
        s.pct.forEach { text.drawCentered(native, it.text, it.x, it.y - text.textHeight / 2, it.color) }
        if (selected != null) drawCrosshair(native, s.g, data, text, selected)
    }
}

private fun DrawScope.drawTicks(
    canvas: Canvas,
    g: CurveGeometry,
    text: ChartText,
    dims: CurveDims,
) {
    g.ticks.forEachIndexed { i, t ->
        val y = g.y(t)
        if (y < g.top || y > g.plotBottom) return@forEachIndexed
        drawLine(ChartColors.grid, Offset(0f, y), Offset(g.right, y))
        text.drawCentered(canvas, g.tickLabels[i], g.right + dims.yLabelGap, y, ChartColors.tick)
    }
}

private fun DrawScope.drawCurves(
    s: CurveScene,
    points: List<CurveChartPoint>,
    dims: CurveDims,
) {
    drawPath(s.paths.base, ChartColors.curveBase, style = Stroke(dims.stroke, join = StrokeJoin.Round))
    val dash = PathEffect.dashPathEffect(floatArrayOf(dims.dashOn, dims.dashOff))
    drawPath(s.paths.current, ChartColors.curveCurrent, style = Stroke(dims.stroke, pathEffect = dash))
    points.forEachIndexed { i, p ->
        val x = s.g.x(i)
        p.base?.let { drawCircle(ChartColors.curveBase, dims.dot, Offset(x, s.g.y(it)), style = Stroke(dims.stroke)) }
        p.current?.let { drawCircle(ChartColors.curveCurrent, dims.dot, Offset(x, s.g.y(it))) }
    }
}

private fun DrawScope.drawMonthLabels(
    canvas: Canvas,
    s: CurveScene,
    text: ChartText,
) {
    val top = s.g.plotBottom + MONTH_LABEL_TOP * density
    s.monthLabels.forEachIndexed { i, label ->
        if (i % s.monthStride != s.strideAnchor) return@forEachIndexed
        text.drawTop(canvas, label, s.g.textX(i, text.width(label)), top, ChartColors.tick)
    }
}

/** 십자선 점선, y축 가격 라벨(현재가, 없으면 기준일 값), x축 월물(`YYMM`) 라벨 */
private fun DrawScope.drawCrosshair(
    canvas: Canvas,
    g: CurveGeometry,
    data: CurveChartData,
    text: ChartText,
    index: Int,
) {
    val p = data.points[index]
    val value = p.current ?: p.base ?: return
    val x = g.x(index)
    val y = g.y(value)
    val dash = guideDash()
    drawLine(ChartColors.crosshairLine, Offset(x, g.top), Offset(x, g.plotBottom), pathEffect = dash)
    drawLine(ChartColors.crosshairLine, Offset(0f, y), Offset(g.right, y), pathEffect = dash)
    val h = text.labelHeight
    drawRect(ChartColors.crosshair, Offset(g.right + 1, y - h / 2), Size(size.width - g.right - 1, h))
    val price = formatPrice(value, data.priceDecimals)
    text.drawCentered(canvas, price, g.right + 1 + text.pad, y, ChartColors.crosshairText)
    val monthWidth = text.width(p.label) + text.pad * 2
    val left = min(max(x - monthWidth / 2, 0f), g.right - monthWidth)
    val top = g.plotBottom + CROSSHAIR_LABEL_TOP * density
    drawRect(ChartColors.crosshair, Offset(left, top), Size(monthWidth, h))
    text.drawCentered(canvas, p.label, left + text.pad, top + h / 2, ChartColors.crosshairText)
}

/** 상세 박스: 정보 줄 사이 그림 영역의 네 귀퉁이 중 점·선·변화율을 가장 적게 가리는 곳(C-a와 같다) */
@Suppress("LongParameterList")
@Composable
private fun BoxScope.CurveDetailPlacement(
    scene: CurveScene,
    points: List<CurveChartPoint>,
    dims: CurveDims,
    textHeight: Float,
    index: Int,
    content: @Composable () -> Unit,
) {
    Layout(content, Modifier.matchParentSize()) { measurables, constraints ->
        val box = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val g = scene.g
            val area = ChartRect(dims.inset, g.dataTop + dims.inset, g.right - dims.inset, g.dataBottom - dims.inset)
            val w = box.width.toFloat()
            val h = box.height.toFloat()
            val corner =
                leastCoveredCorner(area, w, h, g.x(index)) { x0, x1, visit ->
                    curveMarksIn(points, g, scene.pct, dims, textHeight, x0, x1, visit)
                }
            val r = cornerRect(area, w, h, corner)
            box.place(IntOffset(r.left.roundToInt(), r.top.roundToInt()))
        }
    }
}
