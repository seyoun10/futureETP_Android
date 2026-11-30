package io.github.seyoon.futureetp.feature.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

// 휴장 달력 화면의 달·칸 계산(RN `monthGrid.ts`). 날짜는 모두 기기 로컬 기준이다

const val DAYS_IN_WEEK = 7

/** 일요일 = 0 순번(칸·요일 이름 배열) */
fun sundayFirstIndex(day: DayOfWeek): Int = day.value % DAYS_IN_WEEK

/** [today]가 속한 달부터 [count]개월 */
fun monthsFrom(
    today: LocalDate,
    count: Int,
): List<YearMonth> = List(count) { YearMonth.from(today).plusMonths(it.toLong()) }

/** 첫 달 1일 ~ 마지막 달 말일 */
fun monthsRange(months: List<YearMonth>): DateRange {
    require(months.isNotEmpty()) { "months must not be empty" }
    return DateRange(months.first().atDay(1), months.last().atEndOfMonth())
}

/** 일요일 시작 주 단위 칸. 그 달이 아닌 칸은 null이고, 길이는 7의 배수다 */
fun monthCells(month: YearMonth): List<LocalDate?> {
    val lead = sundayFirstIndex(month.atDay(1).dayOfWeek)
    val cells = MutableList<LocalDate?>(lead) { null }
    for (day in 1..month.lengthOfMonth()) cells += month.atDay(day)
    while (cells.size % DAYS_IN_WEEK != 0) cells += null
    return cells
}

fun isWeekend(day: DayOfWeek): Boolean = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY
