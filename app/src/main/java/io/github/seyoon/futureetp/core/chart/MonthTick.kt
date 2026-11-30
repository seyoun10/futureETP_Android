package io.github.seyoon.futureetp.core.chart

import java.time.LocalDate

// 보이는 봉 구간에서 월 경계 x축 눈금을 고른다(RN `charts/monthTicks.ts`, D-056, D-121).
// 라벨은 1월이면 연도, 나머지는 월 이름이다(screens.md C-a의 "11월 2026 3월")

data class MonthTick(
    val index: Int,
    val year: Int,
    val month: Int,
)

private val MONTH_STEPS = listOf(1, 2, 3, 6, 12, 24, 48)
private const val MONTHS_PER_YEAR = 12

/**
 * 라벨이 겹치지 않는 가장 촘촘한 월 간격의 눈금. 눈금은 그 달 첫 거래일 봉이다.
 * [minGap]은 이웃 눈금 사이 최소 봉 수(라벨 너비 + 여백 / 봉 간격)
 */
fun monthTicks(
    dates: List<LocalDate>,
    i0: Int,
    i1: Int,
    minGap: Double,
): List<MonthTick> {
    val boundaries = mutableListOf<MonthTick>()
    for (i in maxOf(i0, 1)..minOf(i1, dates.size - 1)) {
        val prev = dates[i - 1]
        val cur = dates[i]
        if (prev.year == cur.year && prev.monthValue == cur.monthValue) continue
        boundaries += MonthTick(i, cur.year, cur.monthValue)
    }
    var ticks = emptyList<MonthTick>()
    for (step in MONTH_STEPS) {
        ticks = boundaries.filter { (it.year * MONTHS_PER_YEAR + it.month - 1) % step == 0 }
        if (ticks.zipWithNext().all { (a, b) -> b.index - a.index >= minGap }) break
    }
    return ticks
}

/** 1월은 연도, 나머지는 [monthNames](1월부터 12개) */
fun monthTickLabel(
    tick: MonthTick,
    monthNames: List<String>,
): String = if (tick.month == 1) tick.year.toString() else monthNames[tick.month - 1]
