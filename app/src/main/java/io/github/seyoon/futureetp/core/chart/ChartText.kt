package io.github.seyoon.futureetp.core.chart

import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 차트 글자 크기(RN `CHART_FONT_SIZE`) */
private val CHART_FONT_SIZE = 11.sp

/** 십자선 라벨 상자 안쪽 여백(RN `CROSSHAIR_LABEL_PAD`) */
private val LABEL_PAD = 3.dp

/** y축 라벨 자리 = 가장 넓은 라벨 폭 + 이 여백(RN `Y_LABEL_PAD`) */
private val Y_LABEL_PAD = 10.dp

/** 차트 아래 x축 라벨 자리(RN `X_LABEL_HEIGHT`) */
internal val X_LABEL_HEIGHT = 20.dp

private const val DATE_SAMPLE = "0000-00-00"

/**
 * 차트 캔버스 글자(RN `charts/chartText.ts`). 축·라벨·꼬리표를 프레임마다 그려 Compose 글자 측정 대신 `Paint`로 바로 그린다.
 * 한글(월 라벨·꼬리표)은 시스템 대체 글꼴로 나온다
 */
internal class ChartText(
    density: Density,
) {
    private val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = with(density) { CHART_FONT_SIZE.toPx() }
            isSubpixelText = true
        }
    private val metrics = paint.fontMetrics

    val pad: Float = with(density) { LABEL_PAD.toPx() }
    val yLabelPad: Float = with(density) { Y_LABEL_PAD.toPx() }
    val xLabelHeight: Float = with(density) { X_LABEL_HEIGHT.toPx() }

    /** 글자 크기(px). C-b 변화율 라벨 겹침 판정 높이(RN `CHART_FONT_SIZE`) */
    val textHeight: Float = paint.textSize

    /** 글자 줄 높이 */
    val lineHeight: Float = metrics.descent - metrics.ascent

    /** 라벨 상자 높이(겹침 판정에도 쓴다, RN `crosshairLabelHeight`) */
    val labelHeight: Float = paint.textSize + 2 * pad

    /** 십자선 날짜 라벨 상자 너비(RN `crosshairDateWidth`) */
    val dateWidth: Float = width(DATE_SAMPLE) + 2 * pad

    fun width(text: String): Float = paint.measureText(text)

    /** 왼쪽 [x], 세로 가운데 [centerY]에 쓴다 */
    fun drawCentered(
        canvas: Canvas,
        text: String,
        x: Float,
        centerY: Float,
        color: Color,
    ) {
        paint.color = color.toArgb()
        canvas.drawText(text, x, centerY - (metrics.ascent + metrics.descent) / 2, paint)
    }

    /** 왼쪽 [x], 줄 위쪽 [top]에 쓴다 */
    fun drawTop(
        canvas: Canvas,
        text: String,
        x: Float,
        top: Float,
        color: Color,
    ) {
        paint.color = color.toArgb()
        canvas.drawText(text, x, top - metrics.ascent, paint)
    }
}
