package io.github.seyoon.futureetp.core.chart

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.theme.UpDownPalette
import io.github.seyoon.futureetp.core.util.formatPrice
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min

/**
 * 일봉 계열. 배열은 모두 같은 길이·거래일 오름차순이다. [hi]·[lo]는 봉마다 그 봉 위 선까지 포함한 위·아래 끝 가격으로
 * y 자동 맞춤에 쓴다(RN `chartEnvelope`)
 */
class CandleSeries(
    val open: DoubleArray,
    val high: DoubleArray,
    val low: DoubleArray,
    val close: DoubleArray,
    val hi: DoubleArray,
    val lo: DoubleArray,
) {
    val size: Int get() = close.size
}

/** 봉 위 선. 값이 없는 봉은 NaN(그 앞뒤에서 선이 끊긴다) */
class ChartLine(
    val values: DoubleArray,
    val color: Color,
    val widthDp: Float = 1f,
)

private const val BODY_RATIO = 0.7f

/** `drawLines`의 선분 하나 = float 4개 */
private const val SEGMENT = 4

/** 가이드 점선(십자선·현재가·대표월물 전환일)의 선·빈칸 길이(RN `GUIDE_DASH`) */
private val GUIDE_DASH = 2.dp

/** 이웃 월 라벨 사이 최소 여백(RN `TICK_GAP`) */
private val TICK_GAP = 8.dp

private val RESET_SIZE = 40.dp

/** 차트가 그리는 값 묶음. 계열·선·라벨이 바뀔 때만 새로 만든다 */
class CandleChartData(
    val series: CandleSeries,
    /** 봉마다 거래일(x축 월 눈금·꼬리표·십자선 날짜) */
    val dates: List<LocalDate>,
    val lines: List<ChartLine>,
    val roll: RollMarks,
    /** 보이는 마지막 봉 기준 y축 특수 라벨. 겹치면 위·아래로 민다 */
    val priceLabels: List<PriceLabel>,
    /** 회색 수평 점선 가격(보이는 마지막 봉 종가). 마지막 봉 종가는 흰색 점선으로 함께 그린다 */
    val guidePrice: Double,
    val priceDecimals: Int,
)

/** 차트 글자(i18n은 화면이 넘긴다). [monthNames]는 1월부터 12개 */
class CandleChartText(
    val monthNames: List<String>,
    val tags: ExtremeTagText,
)

/**
 * C-a 일봉 차트(RN `charts/CandleChart.tsx`, D-056, D-087). log y축, 보이는 봉 기준 y 자동 맞춤, 우측 y축 눈금·특수 라벨·가이드 점선,
 * 하단 월 눈금, 롤 표시, 최고가·최저가 꼬리표, 십자선과 상세 박스. 선(이평선·rare-level)은 보이는 구간만 1px에 점 하나 이하로(D-106).
 * 봉은 등락 색마다 `drawLines` 두 번(꼬리·몸통)으로 그려 봉 수가 많아도 호출 수가 같다.
 * - [overlayTop]: 차트 안 위쪽에 겹치는 정보 줄(반투명 배경). y 맞춤은 그 아래에 봉·선을 넣는다(RN `ChartOverlay`)
 * - [onResetView]: 있으면 x축 라벨 위 가운데에 [↻]을 띄운다. 누르면 십자선을 지우고 부른다
 * - [detail]: 십자선 상세 박스 내용. 박스는 봉·선을 가장 적게 가리는 귀퉁이에 둔다
 */
@Composable
fun CandleChart(
    state: ChartViewportState,
    data: CandleChartData,
    text: CandleChartText,
    palette: UpDownPalette,
    modifier: Modifier = Modifier,
    overlayTop: (@Composable () -> Unit)? = null,
    onResetView: (() -> Unit)? = null,
    detail: @Composable (Int) -> Unit,
) {
    val density = LocalDensity.current
    val chartText = remember(density) { ChartText(density) }
    val geometry = remember(chartText, data) { ChartGeometry(chartText, data.series, data.priceDecimals) }
    val axisStyle =
        remember(chartText, text) { AxisStyle(chartText, with(density) { TICK_GAP.toPx() }, text.monthNames) }
    var dataTop by remember { mutableFloatStateOf(0f) }

    Box(modifier) {
        ChartCanvas(state, data, text, palette, chartText, geometry, axisStyle) { dataTop }
        overlayTop?.let { content ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(AppColors.overlay)
                    .onSizeChanged { dataTop = it.height.toFloat() },
            ) { content() }
        }
        onResetView?.let { reset ->
            ResetButton {
                state.hideCrosshair()
                reset()
            }
        }
        state.crosshair?.let { index ->
            if (index <
                data.series.size
            ) {
                DetailBoxPlacement(state, data, geometry, index, { dataTop }) { detail(index) }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ChartCanvas(
    state: ChartViewportState,
    data: CandleChartData,
    text: CandleChartText,
    palette: UpDownPalette,
    chartText: ChartText,
    geometry: ChartGeometry,
    axisStyle: AxisStyle,
    dataTop: () -> Float,
) {
    val buffers = remember(data.series) { CandleBuffers(data.series.size) }
    val paints = remember { CandlePaints() }
    Canvas(Modifier.fillMaxSize().chartGestures(state)) {
        val frame = geometry.frame(size.width, size.height, state.window, dataTop()) ?: return@Canvas
        state.plotLeft = 0f
        state.plotWidth = frame.plotWidth
        val dash = PathEffect.dashPathEffect(floatArrayOf(GUIDE_DASH.toPx(), GUIDE_DASH.toPx()))
        val axes = axisLayout(frame, axisStyle, data.dates, data.priceLabels, data.priceDecimals)
        val s = data.series
        val crosshair = state.crosshair?.takeIf { it < s.size }?.let { Offset(frame.x(it), frame.scale.y(s.close[it])) }
        clipRect(0f, 0f, frame.plotWidth, frame.plotHeight) {
            drawRoll(data.roll, frame, dash)
            drawGrid(frame, axes)
            drawCandles(buffers, paints, s, frame, palette)
            data.lines.forEach { drawSeriesLine(it, frame) }
            drawGuides(
                frame,
                listOf(
                    data.guidePrice to ChartColors.currentPrice,
                    s.close[s.size - 1] to ChartColors.lastPrice,
                ),
                dash,
            )
            crosshair?.let { drawCrosshairLines(it, frame, dash) }
        }
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            drawExtremeTags(
                native,
                frame,
                s,
                data.dates,
                text.tags,
                chartText,
                data.priceDecimals,
                frame.scale.y(data.guidePrice),
            )
            drawAxisLabels(native, frame, axes, chartText, crosshair)
            val index = state.crosshair
            if (crosshair != null && index != null) {
                drawCrosshairLabels(
                    native,
                    crosshair,
                    frame,
                    chartText,
                    formatPrice(s.close[index], data.priceDecimals),
                    data.dates[index].toString(),
                )
            }
        }
    }
}

private fun DrawScope.drawCandles(
    buffers: CandleBuffers,
    paints: CandlePaints,
    series: CandleSeries,
    frame: ChartFrame,
    palette: UpDownPalette,
) {
    drawIntoCanvas { canvas ->
        buffers.fill(series, frame.range, frame::x, frame.scale)
        paints.update(palette, bodyWidth = max(frame.barPx * BODY_RATIO, 1f))
        canvas.nativeCanvas.apply {
            drawLines(buffers.upWicks, 0, buffers.upCount * SEGMENT, paints.upWick)
            drawLines(buffers.downWicks, 0, buffers.downCount * SEGMENT, paints.downWick)
            drawLines(buffers.upBodies, 0, buffers.upCount * SEGMENT, paints.upBody)
            drawLines(buffers.downBodies, 0, buffers.downCount * SEGMENT, paints.downBody)
        }
    }
}

/**
 * 차트 하단 가운데 [↻](restore 아이콘): 드래그·핀치로 바꾼 범위를 선택한 기간의 최근 위치로 되돌린다(RN `ChartResetButton`).
 * x축 라벨 바로 위에 띄운다
 */
@Composable
private fun BoxScope.ResetButton(onClick: () -> Unit) {
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = X_LABEL_HEIGHT + Spacing.sm)
            .size(RESET_SIZE)
            .background(AppColors.surface, CircleShape)
            .border(1.dp, AppColors.separator, CircleShape)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_restore),
            contentDescription = stringResource(R.string.chart_reset_view),
            tint = AppColors.text,
        )
    }
}

/** 상세 박스를 재고 귀퉁이에 놓는다. 창·정보 줄 높이는 배치 단계에서 읽어 십자선이 움직여도 다시 그리기만 한다 */
@Composable
private fun BoxScope.DetailBoxPlacement(
    state: ChartViewportState,
    data: CandleChartData,
    geometry: ChartGeometry,
    index: Int,
    dataTop: () -> Float,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val widths =
        remember(data.lines, density) { FloatArray(data.lines.size) { data.lines[it].widthDp * density.density } }
    val inset = with(density) { Spacing.sm.toPx() }
    Layout(content, Modifier.matchParentSize()) { measurables, constraints ->
        val box = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val frame =
                geometry.frame(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), state.window, dataTop())
                    ?: return@layout
            box.place(detailOffset(frame, data.series, data.lines, widths, index, box.width, box.height, inset))
        }
    }
}

private const val HALF_PX = 0.5f

/** `drawLines`용 배열의 [n]번째 선분(x0, y0, x1, y1)에 세로선을 쓴다 */
private fun FloatArray.putSegment(
    n: Int,
    x: Float,
    y0: Float,
    y1: Float,
) {
    val o = n * SEGMENT
    this[o] = x
    this[o + 1] = y0
    this[o + 2] = x
    this[o + SEGMENT - 1] = y1
}

/** 프레임마다 다시 쓰는 봉 좌표(할당 없이). 몸통은 굵은 세로선으로 그린다 */
private class CandleBuffers(
    count: Int,
) {
    val upWicks = FloatArray(count * SEGMENT)
    val downWicks = FloatArray(count * SEGMENT)
    val upBodies = FloatArray(count * SEGMENT)
    val downBodies = FloatArray(count * SEGMENT)
    var upCount = 0
    var downCount = 0

    fun fill(
        s: CandleSeries,
        range: IntRange,
        x: (Int) -> Float,
        scale: LogYScale,
    ) {
        upCount = 0
        downCount = 0
        for (i in range) {
            val up = s.close[i] >= s.open[i]
            val n = if (up) upCount++ else downCount++
            val wicks = if (up) upWicks else downWicks
            val bodies = if (up) upBodies else downBodies
            val cx = x(i)
            wicks.putSegment(n, cx, scale.y(s.high[i]), scale.y(s.low[i]))
            var top = scale.y(max(s.open[i], s.close[i]))
            var bottom = scale.y(min(s.open[i], s.close[i]))
            // 시가 = 종가여도 1px 몸통을 그린다
            if (bottom - top < 1f) {
                top -= HALF_PX
                bottom += HALF_PX
            }
            bodies.putSegment(n, cx, top, bottom)
        }
    }
}

/** 꼬리 굵기 0 = 헤어라인(확대해도 1px). 몸통 굵기는 봉 간격에 맞춰 그릴 때 정한다 */
private class CandlePaints {
    val upWick = Paint()
    val downWick = Paint()
    val upBody = Paint().apply { strokeCap = Paint.Cap.BUTT }
    val downBody = Paint().apply { strokeCap = Paint.Cap.BUTT }

    fun update(
        palette: UpDownPalette,
        bodyWidth: Float,
    ) {
        upWick.color = palette.up.toArgb()
        upBody.color = palette.up.toArgb()
        downWick.color = palette.down.toArgb()
        downBody.color = palette.down.toArgb()
        upBody.strokeWidth = bodyWidth
        downBody.strokeWidth = bodyWidth
    }
}
