package io.github.seyoon.futureetp.core.chart

import kotlin.math.max
import kotlin.math.min

// 십자선 상세 박스를 둘 차트 귀퉁이 고르기(RN `charts/detailCorner.ts`, screens.md C-a 길게 누르기). 순수 함수다

data class DetailCorner(
    val top: Boolean,
    val left: Boolean,
)

data class ChartRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

private const val COVERS_CROSSHAIR = 1e9f

/**
 * 박스 영역과 겹치는 표시(봉·선)의 세로 길이 합이 가장 작은 귀퉁이. 십자선 x를 덮는 귀퉁이는 다른 곳이 없을 때만 고르고,
 * 같으면 손가락 반대편, 위쪽 순이다. [marksIn]은 화면 x 범위 [x0, x1]의 표시마다 세로 구간 (y0, y1)을 [visit]에 넘긴다
 */
fun leastCoveredCorner(
    area: ChartRect,
    boxWidth: Float,
    boxHeight: Float,
    crosshairX: Float,
    marksIn: (x0: Float, x1: Float, visit: (y0: Float, y1: Float) -> Unit) -> Unit,
): DetailCorner {
    val oppositeLeft = crosshairX >= (area.left + area.right) / 2
    val corners =
        listOf(
            DetailCorner(top = true, left = oppositeLeft),
            DetailCorner(top = false, left = oppositeLeft),
            DetailCorner(top = true, left = !oppositeLeft),
            DetailCorner(top = false, left = !oppositeLeft),
        )
    return corners.minBy { corner ->
        val r = cornerRect(area, boxWidth, boxHeight, corner)
        var score = if (crosshairX >= r.left && crosshairX <= r.right) COVERS_CROSSHAIR else 0f
        marksIn(r.left, r.right) { y0, y1 -> score += max(0f, min(y1, r.bottom) - max(y0, r.top)) }
        score
    }
}

fun cornerRect(
    area: ChartRect,
    boxWidth: Float,
    boxHeight: Float,
    corner: DetailCorner,
): ChartRect {
    val left = if (corner.left) area.left else area.right - boxWidth
    val top = if (corner.top) area.top else area.bottom - boxHeight
    return ChartRect(left, top, left + boxWidth, top + boxHeight)
}
