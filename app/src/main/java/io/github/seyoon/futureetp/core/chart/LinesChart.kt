package io.github.seyoon.futureetp.core.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import io.github.seyoon.futureetp.core.util.formatPrice

/**
 * C-c 겹친 선차트(RN `charts/LinesChart.tsx`, screens.md C-c). y축은 C-a처럼 log(0 이하 값이 있으면 선형), 확대·이동·십자선·기간 맞춤은
 * C-a와 같은 [ChartViewportState]다. 십자선 가로선은 그날 값이 있는 첫 선(만기가 가장 가까운 월물)을 따라간다.
 * [overlayTop]·[onResetView]·[detail]은 [CandleChart]와 같다
 */
@Composable
fun LinesChart(
    state: ChartViewportState,
    data: LinesChartData,
    monthNames: List<String>,
    modifier: Modifier = Modifier,
    overlayTop: (@Composable () -> Unit)? = null,
    onResetView: (() -> Unit)? = null,
    detail: @Composable (Int) -> Unit,
) {
    val density = LocalDensity.current
    val chartText = remember(density) { ChartText(density) }
    val geometry =
        remember(chartText, data) {
            ChartGeometry(
                data.hi,
                data.lo,
                ChartGeometry.labelWidth(chartText, data.widestPrices, data.priceDecimals),
                chartText,
                data.log,
            )
        }
    val axisStyle =
        remember(chartText, monthNames) { AxisStyle(chartText, with(density) { TICK_GAP.toPx() }, monthNames) }
    val widths = rememberLineWidths(data.lines)
    val count = data.dates.size
    ChartBox(
        state,
        geometry,
        count,
        modifier,
        overlayTop,
        onResetView,
        marksAt = { frame, i, visit -> visitLines(data.lines, widths, i, frame.scale, visit) },
        canvas = { dataTop ->
            Canvas(Modifier.fillMaxSize().chartGestures(state)) {
                val frame = beginFrame(state, geometry, dataTop()) ?: return@Canvas
                val dash = guideDash()
                val axes = axisLayout(frame, axisStyle, data.dates, data.endLabels, data.priceDecimals)
                val crosshair = crosshairPoint(state, frame, count) { data.crosshairPrice[it] }
                clipRect(0f, 0f, frame.plotWidth, frame.plotHeight) {
                    drawGrid(frame, axes)
                    data.lines.forEach { drawSeriesLine(it, frame) }
                    crosshair?.let { drawCrosshairLines(it, frame, dash) }
                }
                drawIntoCanvas { canvas ->
                    val native = canvas.nativeCanvas
                    drawAxisLabels(native, frame, axes, chartText, crosshair)
                    val index = state.crosshair
                    if (crosshair != null && index != null) {
                        drawCrosshairLabels(
                            native,
                            crosshair,
                            frame,
                            chartText,
                            formatPrice(data.crosshairPrice[index], data.priceDecimals),
                            data.dates[index].toString(),
                        )
                    }
                }
            }
        },
        detail = detail,
    )
}
