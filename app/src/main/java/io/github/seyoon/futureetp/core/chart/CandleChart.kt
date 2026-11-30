package io.github.seyoon.futureetp.core.chart

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.theme.UpDownPalette
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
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
private const val Y_TICKS = 5

/**
 * C-a 일봉 차트(D-056, D-087). log y축, 보이는 봉 기준 y 자동 맞춤, 롤 음영, 선(이평선·rare-level)은 보이는 구간만
 * 1px에 점 하나 이하로(D-106). 봉은 등락 색마다 `drawLines` 두 번(꼬리·몸통)으로 그려 봉 수가 많아도 호출 수가 같다
 */
@Composable
fun CandleChart(
    state: ChartViewportState,
    series: CandleSeries,
    lines: List<ChartLine>,
    rollSegments: List<IntRange>,
    palette: UpDownPalette,
    priceText: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val buffers = remember(series) { CandleBuffers(series.size) }
    val paints = remember { CandlePaints() }
    Canvas(modifier.chartGestures(state)) {
        val labelStyle = TextStyle(color = ChartColors.tick, fontSize = 10.sp)
        val labelWidth = measurer.measure(priceText(series.hi.maxOrNull() ?: 1.0), labelStyle).size.width
        val xLabelHeight = 20.dp.toPx()
        val plot = Size(size.width - labelWidth - 10.dp.toPx(), size.height - xLabelHeight)
        state.plotLeft = 0f
        state.plotWidth = plot.width
        val window = state.window
        val range = visibleRange(series.size, window) ?: return@Canvas
        val (minPrice, maxPrice) = priceRange(series.hi, series.lo, range) ?: return@Canvas
        val scale = LogYScale(minPrice, maxPrice, 0f, plot.height)
        val barPx = plot.width / window.span.toFloat()
        val x = { i: Int -> (window.fractionOf(i) * plot.width).toFloat() }

        clipRect(0f, 0f, plot.width, plot.height) {
            drawRoll(rollSegments, range, x, barPx, plot.height)
            drawYGrid(scale, minPrice, maxPrice, plot.width)
            drawIntoCanvas { canvas ->
                buffers.fill(series, range, x, scale)
                paints.update(palette, bodyWidth = max(barPx * BODY_RATIO, 1f))
                canvas.nativeCanvas.apply {
                    drawLines(buffers.upWicks, 0, buffers.upCount * SEGMENT, paints.upWick)
                    drawLines(buffers.downWicks, 0, buffers.downCount * SEGMENT, paints.downWick)
                    drawLines(buffers.upBodies, 0, buffers.upCount * SEGMENT, paints.upBody)
                    drawLines(buffers.downBodies, 0, buffers.downCount * SEGMENT, paints.downBody)
                }
            }
            lines.forEach { drawSeriesLine(it, window, plot.width, x, scale) }
            state.crosshair?.let { drawCrosshair(x(it), scale.y(series.close[it]), plot) }
        }
        drawYLabels(measurer, labelStyle, scale, minPrice, maxPrice, plot, priceText)
        state.crosshair?.let {
            val price = series.close[it]
            drawCrosshairLabel(measurer, priceText(price), scale.y(price), plot)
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

private fun DrawScope.drawRoll(
    segments: List<IntRange>,
    range: IntRange,
    x: (Int) -> Float,
    barPx: Float,
    height: Float,
) {
    for (segment in segments) {
        if (segment.last < range.first || segment.first > range.last) continue
        val left = x(segment.first) - barPx / 2
        drawRect(ChartColors.rollShade, Offset(left, 0f), Size(x(segment.last) + barPx / 2 - left, height))
    }
}

private fun DrawScope.drawSeriesLine(
    line: ChartLine,
    window: BarWindow,
    width: Float,
    x: (Int) -> Float,
    scale: LogYScale,
) {
    val sample = lineSample(line.values.size, window, width) ?: return
    val path = Path()
    var open = false
    var i = sample.first
    while (i <= sample.last) {
        val v = line.values[i]
        if (v.isNaN()) {
            open = false
        } else if (open) {
            path.lineTo(x(i), scale.y(v))
        } else {
            path.moveTo(x(i), scale.y(v))
            open = true
        }
        i += sample.step
    }
    drawPath(path, line.color, style = Stroke(width = line.widthDp.dp.toPx()))
}

/** 보이는 가격 범위를 log 간격으로 나눈 가로 격자. 눈금 고르기는 C-a 본 구현에서 RN `YAxisLayer` 규칙으로 바꾼다 */
private fun yTicks(
    minPrice: Double,
    maxPrice: Double,
): List<Double> {
    val lnMin = ln(minPrice)
    val step = (ln(maxPrice) - lnMin) / Y_TICKS
    return (1 until Y_TICKS).map { exp(lnMin + it * step) }
}

private fun DrawScope.drawYGrid(
    scale: LogYScale,
    minPrice: Double,
    maxPrice: Double,
    width: Float,
) {
    for (p in yTicks(minPrice, maxPrice)) {
        val y = scale.y(p)
        drawLine(ChartColors.grid, Offset(0f, y), Offset(width, y))
    }
}

private fun DrawScope.drawYLabels(
    measurer: TextMeasurer,
    style: TextStyle,
    scale: LogYScale,
    minPrice: Double,
    maxPrice: Double,
    plot: Size,
    priceText: (Double) -> String,
) {
    for (p in yTicks(minPrice, maxPrice)) {
        val layout = measurer.measure(priceText(p), style)
        drawText(layout, topLeft = Offset(plot.width + 5.dp.toPx(), scale.y(p) - layout.size.height / 2))
    }
}

private val crosshairDash = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))

private fun DrawScope.drawCrosshair(
    cx: Float,
    cy: Float,
    plot: Size,
) {
    drawLine(ChartColors.crosshairLine, Offset(cx, 0f), Offset(cx, plot.height), pathEffect = crosshairDash)
    drawLine(ChartColors.crosshairLine, Offset(0f, cy), Offset(plot.width, cy), pathEffect = crosshairDash)
}

private fun DrawScope.drawCrosshairLabel(
    measurer: TextMeasurer,
    text: String,
    cy: Float,
    plot: Size,
) {
    val layout = measurer.measure(text, TextStyle(color = ChartColors.crosshairText, fontSize = 10.sp))
    val pad = 3.dp.toPx()
    val top = (cy - layout.size.height / 2 - pad).coerceIn(0f, abs(plot.height - layout.size.height - 2 * pad))
    drawRect(
        ChartColors.crosshair,
        Offset(plot.width, top),
        Size(size.width - plot.width, layout.size.height + 2 * pad),
    )
    drawText(layout, topLeft = Offset(plot.width + pad, top + pad))
}
