package io.github.seyoon.futureetp.core.chart

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

// C-b 커브 차트 좌표 계산(RN `charts/curveLayout.ts`). 확대·이동이 없어 캔버스에 직접 그린다. 모두 순수 함수다

/** 라벨이 겹치지 않게 몇 개마다 하나씩 그릴지(1 = 모두) */
fun labelStride(
    slotWidth: Float,
    labelWidth: Float,
): Int = if (slotWidth <= 0) 1 else max(1, ceil(labelWidth / slotWidth).toInt())

/** x에 가장 가까운 칸 순번. 그림 영역 밖이면 양끝 칸(십자선을 끌 때) */
fun nearestSlot(
    x: Float,
    left: Float,
    slotWidth: Float,
    count: Int,
): Int? =
    if (slotWidth <= 0 || count == 0) {
        null
    } else {
        floor((x - left) / slotWidth).toInt().coerceIn(0, count - 1)
    }

/**
 * 점 위 변화율 라벨 하나. [x]는 글자 왼쪽(점 가운데 기준), [anchor]는 점 x, [top]·[bottom]은 그 칸 점들의 가장 위·아래 y.
 * [below]면 점 아래에 둔다(하락)
 */
data class PctLabelInput(
    val x: Float,
    val anchor: Float,
    val width: Float,
    val top: Float,
    val bottom: Float,
    val below: Boolean = false,
)

/** 커브 선분 하나 */
data class Segment(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
)

/** 놓을 글자 왼쪽 x와 글자 아래 끝 y(글자는 [y] - 높이 ~ [y]) */
data class LabelPosition(
    val x: Float,
    val y: Float,
)

/** 라벨을 놓을 수 있는 범위와 라벨 크기 */
data class PctLabelBounds(
    val height: Float,
    val gap: Float,
    val minY: Float,
    val maxY: Float,
    val minX: Float = Float.NEGATIVE_INFINITY,
    val maxX: Float = Float.POSITIVE_INFINITY,
)

/** 선분이 [left, right] × [top, bottom] 상자를 지나는지 */
fun segmentHitsBox(
    s: Segment,
    left: Float,
    right: Float,
    top: Float,
    bottom: Float,
): Boolean {
    val a = max(min(s.x0, s.x1), left)
    val b = min(max(s.x0, s.x1), right)
    if (a > b) return false
    val vertical = s.x1 == s.x0
    val at = { x: Float -> s.y0 + (s.y1 - s.y0) * (x - s.x0) / (s.x1 - s.x0) }
    val ya = if (vertical) s.y0 else at(a)
    val yb = if (vertical) s.y1 else at(b)
    return max(ya, yb) >= top && min(ya, yb) <= bottom
}

private class PlacedPct(
    val left: Float,
    val right: Float,
    val y: Float,
)

/** [placePctLabels] 한 번의 배치 상태(이미 놓은 라벨) */
private class PctLabelPlacer(
    private val bounds: PctLabelBounds,
    private val segments: List<Segment>,
) {
    private val placed = mutableListOf<PlacedPct>()

    fun hitsLabel(
        x: Float,
        width: Float,
        y: Float,
    ): PlacedPct? {
        val h = bounds.height
        val g = bounds.gap
        return placed.find { p -> x < p.right + g && p.left < x + width + g && y > p.y - h && p.y > y - h }
    }

    fun hitsLine(
        x: Float,
        width: Float,
        y: Float,
    ): Boolean = segments.any { segmentHitsBox(it, x, x + width, y - bounds.height, y) }

    fun place(l: PctLabelInput): LabelPosition {
        val y = verticalSpot(l)
        val x = if (hitsLine(l.x, l.width, y)) sidestep(l, y) ?: l.x else l.x
        placed += PlacedPct(x, x + l.width, y)
        return LabelPosition(x, y)
    }

    /** 점 위(아래) 자리. 놓은 라벨과 겹치면 그 라벨 바깥으로 밀고, 범위를 벗어나면 끝에 붙인다 */
    private fun verticalSpot(l: PctLabelInput): Float {
        val h = bounds.height
        val g = bounds.gap
        var y = if (l.below) l.bottom + g + h else l.top - g
        // 밀 때마다 y가 한쪽으로만 움직여 놓은 라벨 수만큼 안에 끝난다
        var hit = hitsLabel(l.x, l.width, y)
        while (hit != null) {
            y = if (l.below) hit.y + h + g else hit.y - h - g
            hit = hitsLabel(l.x, l.width, y)
        }
        return min(max(y, bounds.minY + h), bounds.maxY)
    }

    /** 선과 겹치면 점 x가 글자 안에 남고 [minX, maxX] 안인 만큼 1px씩 오른쪽·왼쪽을 번갈아 본다. 없으면 null */
    private fun sidestep(
        l: PctLabelInput,
        y: Float,
    ): Float? {
        val lo = max(l.anchor - l.width, bounds.minX)
        val hi = min(l.anchor, bounds.maxX - l.width)
        val free = { c: Float -> c in lo..hi && !hitsLine(c, l.width, y) && hitsLabel(c, l.width, y) == null }
        var d = 1f
        while (l.x - d >= lo || l.x + d <= hi) {
            val found = listOf(l.x + d, l.x - d).firstOrNull(free)
            if (found != null) return found
            d += 1f
        }
        return null
    }
}

/**
 * 변화율 라벨을 모두 그리되 겹치지 않게 놓을 자리(D-118, D-122, D-123). 오르면 점 위, 내리면([PctLabelInput.below]) 점 아래에만 둔다.
 * 앞 라벨부터 놓고, 이미 놓은 라벨과 겹치면 그 라벨 바깥(위쪽 라벨은 더 위, 아래쪽 라벨은 더 아래)으로 밀어낸다.
 * 밀려서 [minY, maxY]를 벗어나면 그 끝에 붙인다. 그 높이에서 선과 겹치면 좌우로 가장 덜 밀어 선·라벨과 겹치지 않는
 * 자리로 옮긴다. 점 x가 글자 폭 안에 남고 [minX, maxX]를 넘지 않는 만큼만 밀고, 그런 자리가 없으면 그대로 둔다
 */
fun placePctLabels(
    labels: List<PctLabelInput>,
    bounds: PctLabelBounds,
    segments: List<Segment> = emptyList(),
): List<LabelPosition> {
    val placer = PctLabelPlacer(bounds, segments)
    return labels.map(placer::place)
}
