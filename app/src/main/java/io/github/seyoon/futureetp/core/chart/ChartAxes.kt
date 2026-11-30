package io.github.seyoon.futureetp.core.chart

import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.util.formatPrice
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// 우측 y축·하단 x축(RN `YAxisLayer`·`XAxisLayer`, D-056). 격자선은 봉 아래, 글자는 위에 그리도록 배치와 그리기를 나눈다

/** y축 특수 라벨(현재가·이평선·rare-level·C-c 월물 끝값 등). 글자색은 선 색과 같다 */
data class PriceLabel(
    val key: String,
    val price: Double,
    val color: Color,
)

private const val Y_TICK_COUNT = 6

/** 십자선 날짜 라벨과 월 라벨 사이 최소 여백 */
private const val DATE_LABEL_GAP = 2f

internal class AxisTick(
    val pos: Float,
    val text: String?,
)

internal class PlacedLabel(
    val y: Float,
    val text: String,
    val color: Color,
)

/** 한 프레임의 축 배치. 겹치는 글자는 [AxisTick.text]가 null이다(격자선은 남긴다) */
internal class AxisLayout(
    val yTicks: List<AxisTick>,
    val special: List<PlacedLabel>,
    val monthTicks: List<AxisTick>,
)

/** 월 라벨 사이 최소 여백(RN `TICK_GAP`) */
internal class AxisStyle(
    val text: ChartText,
    val tickGap: Float,
    val monthNames: List<String>,
) {
    /** 1월(연도)을 포함한 모든 월 라벨 중 가장 넓은 너비. 겹침 판정은 이 너비로 한다 */
    val widestMonth: Float =
        (1..MONTHS).maxOf { m -> text.width(monthTickLabel(MonthTick(0, WIDEST_YEAR, m), monthNames)) }

    private companion object {
        const val MONTHS = 12
        const val WIDEST_YEAR = 2000
    }
}

internal fun axisLayout(
    frame: ChartFrame,
    style: AxisStyle,
    dates: List<LocalDate>,
    labels: List<PriceLabel>,
    priceDecimals: Int,
): AxisLayout {
    val text = style.text
    val h = text.labelHeight
    val ys = FloatArray(labels.size) { frame.scale.y(labels[it].price) }
    val special =
        stackLabels(ys, h, 0f, frame.plotHeight).map { (i, y) ->
            PlacedLabel(y, formatPrice(labels[i].price, priceDecimals), labels[i].color)
        }
    val specialYs = FloatArray(special.size) { special[it].y }
    val (bottom, top) = frame.scale.price(frame.plotHeight) to frame.scale.price(0f)
    val ticks = if (frame.scale.log) logTicks(bottom, top, Y_TICK_COUNT) else niceTicks(bottom, top, Y_TICK_COUNT)
    val decimals = tickDecimals(ticks, priceDecimals)
    val yTicks =
        ticks.mapNotNull { t ->
            val y = frame.scale.y(t)
            if (y < 0 || y > frame.plotHeight) return@mapNotNull null
            // 끝에 붙은 눈금 글자는 잘리므로 격자선만 그린다
            val clipped = y != clampLabelY(y, h, 0f, frame.plotHeight)
            AxisTick(y, if (clipped || overlapsAny(y, specialYs, h)) null else formatPrice(t, decimals))
        }
    val range = frame.range
    val months =
        monthTicks(dates, range.first, range.last, ((style.widestMonth + style.tickGap) / frame.barPx).toDouble())
            .map { AxisTick(frame.x(it.index), monthTickLabel(it, style.monthNames)) }
    return AxisLayout(yTicks, special, months)
}

internal fun DrawScope.drawGrid(
    frame: ChartFrame,
    axes: AxisLayout,
) {
    for (t in axes.yTicks) drawLine(ChartColors.grid, Offset(0f, t.pos), Offset(frame.plotWidth, t.pos))
    for (t in axes.monthTicks) drawLine(ChartColors.grid, Offset(t.pos, 0f), Offset(t.pos, frame.plotHeight))
}

/** 현재가 가이드 점선. 뒤에 둔 것이 위에 그려진다(마지막 봉 종가 흰색이 보이는 마지막 봉 종가 회색 위) */
internal fun DrawScope.drawGuides(
    frame: ChartFrame,
    guides: List<Pair<Double, Color>>,
    dash: PathEffect,
) {
    for ((price, color) in guides) {
        val y = frame.scale.y(price)
        if (y < 0 || y > frame.plotHeight) continue
        drawLine(color, Offset(0f, y), Offset(frame.plotWidth, y), pathEffect = dash)
    }
}

/** 축 글자. 십자선 라벨과 겹치는 글자는 숨긴다 */
internal fun drawAxisLabels(
    canvas: Canvas,
    frame: ChartFrame,
    axes: AxisLayout,
    text: ChartText,
    crosshair: Offset?,
) {
    val x = frame.plotWidth + text.pad + 1
    val hiddenY = { y: Float -> crosshair != null && abs(y - crosshair.y) < text.labelHeight }
    for (t in axes.yTicks) {
        if (t.text != null && !hiddenY(t.pos)) text.drawCentered(canvas, t.text, x, t.pos, ChartColors.tick)
    }
    for (l in axes.special) if (!hiddenY(l.y)) text.drawCentered(canvas, l.text, x, l.y, l.color)
    val top = frame.plotHeight + text.pad + 1
    for (t in axes.monthTicks) {
        val label = t.text ?: continue
        val width = text.width(label)
        val left = min(max(t.pos - width / 2, 0f), frame.plotWidth - width)
        val center = left + width / 2
        val hidden = crosshair != null && abs(center - crosshair.x) < width / 2 + text.dateWidth / 2 + DATE_LABEL_GAP
        if (!hidden) text.drawTop(canvas, label, left, top, ChartColors.tick)
    }
}
