package io.github.seyoon.futureetp.core.chart

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

// y축 눈금과 특수 라벨 배치(RN `charts/curveLayout.ts`·`priceLabels.ts`·d3 `scaleLog().ticks`, D-056). 모두 순수 함수다

private const val BASE = 10.0
private val E10 = sqrt(50.0)
private val E5 = sqrt(10.0)
private val E2 = sqrt(2.0)
private const val STEP_10 = 10
private const val STEP_5 = 5
private const val STEP_2 = 2
private const val PRECISION = 12
private const val FLOAT_SLACK = 1e-9

/** 1·2·5 × 10^n 간격으로 [min, max] 안에 놓는 눈금. 간격은 d3 ticks처럼 개수가 [count]에 가깝게 고른다 */
fun niceTicks(
    min: Double,
    max: Double,
    count: Int,
): List<Double> =
    when {
        !min.isFinite() || !max.isFinite() -> emptyList()
        min == max -> listOf(min)
        else -> stepTicks(min, max, count)
    }

private fun stepTicks(
    min: Double,
    max: Double,
    count: Int,
): List<Double> {
    val raw = (max - min) / max(count, 1)
    val power = BASE.pow(floor(log10(raw)))
    val ratio = raw / power
    val multiple =
        when {
            ratio >= E10 -> STEP_10
            ratio >= E5 -> STEP_5
            ratio >= E2 -> STEP_2
            else -> 1
        }
    val step = multiple * power
    val ticks = mutableListOf<Double>()
    // 부동소수 오차로 끝 눈금이 빠지지 않게 반올림해 쌓는다
    var i = ceil(min / step)
    while (i * step <= max + step * FLOAT_SLACK) {
        ticks += (i * step).toBigDecimal().round(java.math.MathContext(PRECISION)).toDouble()
        i++
    }
    return ticks
}

/**
 * log 축 눈금(d3 `scaleLog().ticks(count)`). 범위가 10배 단위 [count]개보다 좁으면 `k × 10ⁿ`(k = 1..9) 중 범위 안의 값,
 * 그 값이 count의 반도 안 되면 선형 1·2·5 눈금, 넓으면 10ⁿ 눈금이다
 */
fun logTicks(
    min: Double,
    max: Double,
    count: Int,
): List<Double> {
    val u = min(min, max)
    val v = max(min, max)
    val valid = u > 0 && v.isFinite()
    return when {
        !valid -> emptyList()
        log10(v) - log10(u) >= count -> niceTicks(log10(u), log10(v), count).map { BASE.pow(it) }
        else -> digitTicks(u, v).takeIf { it.size * 2 >= count } ?: niceTicks(u, v, count)
    }
}

/** [u, v] 안의 `k × 10ⁿ`(k = 1..9) */
private fun digitTicks(
    u: Double,
    v: Double,
): List<Double> =
    (floor(log10(u)).toInt()..ceil(log10(v)).toInt())
        .flatMap { e -> (1 until BASE.toInt()).map { k -> if (e < 0) k / BASE.pow(-e) else k * BASE.pow(e) } }
        .filter { it in u..v }

/**
 * 눈금 간격에 맞춘 소수 자릿수. 가격 자릿수 [max]를 넘지 않는다. log 눈금은 간격이 고르지 않아 가장 좁은 간격을 본다.
 * 간격은 부동소수 오차(1.2 - 1.1 = 0.0999…)로 10ⁿ보다 살짝 작을 수 있어 1e-9만큼 올려 잰다
 */
fun tickDecimals(
    ticks: List<Double>,
    max: Int,
): Int {
    var step = Double.POSITIVE_INFINITY
    for (n in 1 until ticks.size) step = min(step, ticks[n] - ticks[n - 1])
    if (!step.isFinite() || step <= 0) return max
    return (-floor(log10(step) + FLOAT_SLACK).toInt()).coerceIn(0, max)
}

/** 라벨은 가운데 y에 그려 차트 위·아래 끝에 붙으면 반이 잘린다. 반 높이만큼 안쪽으로 민다(선은 제자리) */
fun clampLabelY(
    y: Float,
    height: Float,
    top: Float,
    bottom: Float,
): Float = min(max(y, top + height / 2), bottom - height / 2)

fun overlapsAny(
    y: Float,
    ys: FloatArray,
    height: Float,
): Boolean = ys.any { kotlin.math.abs(it - y) < height }

/**
 * 특수 라벨(현재가·이평선·rare-level 등)을 모두 남긴 채 겹치지 않게 놓는다(screens.md C-a y축 라벨). 위에서부터 아래로 밀고,
 * 아래 끝을 넘으면 위로 되민다. 차트 위·아래 밖 라벨은 뺀다. 결과는 (입력 순번, 놓을 y)를 위에서부터
 */
fun stackLabels(
    ys: FloatArray,
    height: Float,
    top: Float,
    bottom: Float,
): List<Pair<Int, Float>> {
    val order = ys.indices.filter { ys[it] in top..bottom }.sortedBy { clampLabelY(ys[it], height, top, bottom) }
    val placed = FloatArray(order.size) { clampLabelY(ys[order[it]], height, top, bottom) }
    for (n in 1 until placed.size) placed[n] = max(placed[n], placed[n - 1] + height)
    for (n in placed.indices.reversed()) {
        val limit = if (n == placed.size - 1) bottom - height / 2 else placed[n + 1] - height
        placed[n] = min(placed[n], limit)
    }
    return order.mapIndexed { n, index -> index to placed[n] }
}
