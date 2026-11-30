package io.github.seyoon.futureetp.core.chart

import kotlin.math.max
import kotlin.math.min

// 보이는 구간 최고가·최저가 꼬리표 배치(RN `charts/extremeTagLayout.ts`, screens.md C-a). 순수 함수다

/**
 * 꼬리표 위쪽 y. 고가는 봉 위, 저가는 봉 아래에 두고 차트 위·아래 끝 안으로 민다. 현재가 점선([lineY])이 글자를 지나가면
 * 점선 바깥(봉 반대쪽)으로 옮기고, 그쪽이 차트를 넘으면 봉 쪽으로 옮긴다
 */
@Suppress("LongParameterList")
fun extremeTagTop(
    high: Boolean,
    y: Float,
    height: Float,
    gap: Float,
    lineY: Float?,
    top: Float,
    bottom: Float,
): Float {
    val clamp = { v: Float -> min(max(v, top), bottom - height) }
    val placed = clamp(if (high) y - height - gap else y + gap)
    if (lineY == null || lineY < placed - gap || lineY > placed + height + gap) return placed
    val above = lineY - height - gap
    val below = lineY + gap
    val first = if (high) above else below
    val second = if (high) below else above
    return if (first >= top && first <= bottom - height) first else clamp(second)
}

/** 꼬리표 왼쪽 x와 화살표를 글자 앞에 둘지 */
data class TagPlacement(
    val left: Float,
    val arrowFirst: Boolean,
)

/**
 * 꼬리표 가로 위치. 화살표 글자 가운데가 봉 x에 오게 둔다. 화살표는 고가면 글자 뒤, 저가면 앞이 기본이고,
 * 그쪽으로 두면 차트 끝을 넘을 때 반대쪽에 붙인다. 양쪽 다 넘으면 덜 넘치는 쪽으로 두고 차트 안으로 민다
 */
@Suppress("LongParameterList")
fun extremeTagLeft(
    high: Boolean,
    x: Float,
    width: Float,
    arrowWidth: Float,
    left: Float,
    right: Float,
): TagPlacement {
    val overflow = { v: Float -> max(0f, left - v) + max(0f, v + width - right) }
    val at = { first: Boolean -> if (first) x - arrowWidth / 2 else x + arrowWidth / 2 - width }
    val preferred = !high
    val arrowFirst = if (overflow(at(!preferred)) < overflow(at(preferred))) !preferred else preferred
    return TagPlacement(min(max(at(arrowFirst), left), right - width), arrowFirst)
}
