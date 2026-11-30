package io.github.seyoon.futureetp.core.chart

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.pow

/**
 * 선 레이어가 프레임마다 그릴 봉 순번(D-106, RN `charts/lineSampling.ts`). 화면 밖은 앞뒤 1봉만 남기고,
 * 봉 간격이 1px보다 좁으면 2의 거듭제곱 간격으로 건너뛰어 화면 1px에 점이 하나 이하가 되게 한다.
 * 시작 순번을 간격의 배수로 맞춰 드래그 중에 선 모양이 흔들리지 않는다
 */
data class LineSample(
    val first: Int,
    val last: Int,
    val step: Int,
)

fun lineSample(
    count: Int,
    window: BarWindow,
    widthPx: Float,
): LineSample? {
    val lo = (floor(window.first).toInt() - 1).coerceAtLeast(0)
    val hi = (ceil(window.last).toInt()).coerceAtMost(count - 1)
    if (count == 0 || widthPx <= 0f || hi < lo) return null
    val px = widthPx / window.span
    val step = if (px >= 1.0) 1 else 2.0.pow(floor(log2(1.0 / px))).toInt()
    return LineSample(lo / step * step, hi, step)
}
