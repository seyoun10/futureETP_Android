package io.github.seyoon.futureetp.core.chart

import android.graphics.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.util.formatChangePct
import io.github.seyoon.futureetp.core.util.formatPrice
import io.github.seyoon.futureetp.core.util.formatTradeDate
import java.time.LocalDate
import kotlin.math.min

// 봉 위 표시: 롤, 선, 최고가·최저가 꼬리표, 십자선(RN `RollLayer`·`LineLayer`·`ExtremeTagsLayer`·`CrosshairLayer`)

/** 롤 표시(screens.md C-a). [shading]은 한국형·미국형 롤 기간 봉 구간, [switches]는 대표월물 전환일 봉 순번(세로 점선) */
data class RollMarks(
    val shading: List<IntRange>,
    val switches: List<Int>,
) {
    companion object {
        val NONE = RollMarks(emptyList(), emptyList())
    }
}

internal fun DrawScope.drawRoll(
    roll: RollMarks,
    frame: ChartFrame,
    dash: PathEffect,
) {
    val half = frame.barPx / 2
    for (segment in roll.shading) {
        val left = frame.x(segment.first) - half
        val right = frame.x(segment.last) + half
        if (right < 0 || left > frame.plotWidth) continue
        drawRect(ChartColors.rollShade, Offset(left, 0f), Size(right - left, frame.plotHeight))
    }
    for (index in roll.switches) {
        val x = frame.x(index)
        if (x < 0 || x > frame.plotWidth) continue
        drawLine(ChartColors.rollSwitch, Offset(x, 0f), Offset(x, frame.plotHeight), pathEffect = dash)
    }
}

/** 선은 보이는 구간만 1px에 점 하나 이하로 그린다(D-106). 값이 없는 봉(NaN) 앞뒤에서 끊긴다 */
internal fun DrawScope.drawSeriesLine(
    line: ChartLine,
    frame: ChartFrame,
) {
    val sample = lineSample(line.values.size, frame.window, frame.plotWidth) ?: return
    val path = Path()
    var open = false
    var i = sample.first
    while (i <= sample.last) {
        val v = line.values[i]
        if (v.isNaN()) {
            open = false
        } else if (open) {
            path.lineTo(frame.x(i), frame.scale.y(v))
        } else {
            path.moveTo(frame.x(i), frame.scale.y(v))
            open = true
        }
        i += sample.step
    }
    drawPath(path, line.color, style = Stroke(width = line.widthDp * density))
}

/** 꼬리표 글자(i18n은 화면이 넘긴다). price·pct·date를 받아 `고가 5.810(+86.2%, 01/27)`을 만든다 */
class ExtremeTagText(
    val high: (price: String, pct: String, date: String) -> String,
    val low: (price: String, pct: String, date: String) -> String,
)

private const val HIGH_ARROW = "↓"
private const val LOW_ARROW = "↑"
private const val PERCENT = 100

/**
 * 보이는 봉 중 최고가·최저가 봉의 꼬리표 `가격(현재가 대비 %, 날짜)`(screens.md C-a). 꼬리가 화면 밖인 봉은 고가·저가가 안 보이므로
 * 가운데가 그림 영역 안인 봉만 본다. 현재가 점선([guideY])을 비켜 놓는다
 */
@Suppress("LongParameterList")
internal fun drawExtremeTags(
    canvas: Canvas,
    frame: ChartFrame,
    series: CandleSeries,
    dates: List<LocalDate>,
    tags: ExtremeTagText,
    text: ChartText,
    priceDecimals: Int,
    guideY: Float,
) {
    val range = frame.centersIn(0f, frame.plotWidth, series.size)
    if (range.isEmpty()) return
    var hi = range.first
    var lo = range.first
    for (i in range) {
        if (series.high[i] > series.high[hi]) hi = i
        if (series.low[i] < series.low[lo]) lo = i
    }
    val current = series.close[series.size - 1]
    for (high in listOf(true, false)) {
        val index = if (high) hi else lo
        val price = if (high) series.high[index] else series.low[index]
        val label =
            (if (high) tags.high else tags.low)(
                formatPrice(price, priceDecimals),
                formatChangePct((price / current - 1) * PERCENT),
                formatTradeDate(dates[index]),
            )
        val arrow = if (high) HIGH_ARROW else LOW_ARROW
        val placement =
            extremeTagLeft(high, frame.x(index), text.width(arrow + label), text.width(arrow), 0f, frame.plotWidth)
        val top =
            extremeTagTop(high, frame.scale.y(price), text.lineHeight, text.pad, guideY, 0f, frame.plotHeight)
        val shown = if (placement.arrowFirst) arrow + label else label + arrow
        text.drawTop(canvas, shown, placement.left, top, ChartColors.extremeTag)
    }
}

/** 십자선 점선(그림 영역 안) */
internal fun DrawScope.drawCrosshairLines(
    at: Offset,
    frame: ChartFrame,
    dash: PathEffect,
) {
    drawLine(ChartColors.crosshairLine, Offset(at.x, 0f), Offset(at.x, frame.plotHeight), pathEffect = dash)
    drawLine(ChartColors.crosshairLine, Offset(0f, at.y), Offset(frame.plotWidth, at.y), pathEffect = dash)
}

/** 십자선 y축 가격 라벨(우측 축 전체 너비)과 x축 날짜 라벨. 흰 상자라 기본 눈금(회색)과 구분된다(D-056) */
@Suppress("LongParameterList")
internal fun DrawScope.drawCrosshairLabels(
    canvas: Canvas,
    at: Offset,
    frame: ChartFrame,
    text: ChartText,
    price: String,
    date: String,
) {
    val h = text.labelHeight
    drawRect(
        ChartColors.crosshair,
        Offset(frame.plotWidth + 1, at.y - h / 2),
        Size(size.width - frame.plotWidth - 1, h),
    )
    text.drawCentered(canvas, price, frame.plotWidth + 1 + text.pad, at.y, ChartColors.crosshairText)
    val left = min(maxOf(at.x - text.dateWidth / 2, 0f), frame.plotWidth - text.dateWidth)
    val top = frame.plotHeight + 2
    drawRect(ChartColors.crosshair, Offset(left, top), Size(text.dateWidth, h))
    text.drawCentered(canvas, date, left + text.pad, top + h / 2, ChartColors.crosshairText)
}
