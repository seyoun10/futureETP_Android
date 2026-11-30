package io.github.seyoon.futureetp.feature.calendar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthGridTest {
    @Test
    fun `오늘이 속한 달부터 3개월이고 연도를 넘긴다`() {
        val months = monthsFrom(LocalDate.of(2026, 11, 21), 3)
        assertEquals(listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 12), YearMonth.of(2027, 1)), months)
        assertEquals(DateRange(LocalDate.parse("2026-11-01"), LocalDate.parse("2027-01-31")), monthsRange(months))
    }

    @Test
    fun `말일에 열어도 다음 달을 건너뛰지 않는다`() {
        assertEquals(listOf(YearMonth.of(2027, 1), YearMonth.of(2027, 2)), monthsFrom(LocalDate.of(2027, 1, 31), 2))
        assertEquals(LocalDate.parse("2028-02-29"), monthsRange(listOf(YearMonth.of(2028, 2))).to)
    }

    @Test
    fun `칸은 일요일 시작이고 앞뒤를 빈칸으로 채운다`() {
        // 2026-11-01은 일요일, 30일은 월요일
        val nov = monthCells(YearMonth.of(2026, 11))
        assertEquals(LocalDate.parse("2026-11-01"), nov[0])
        assertEquals(35, nov.size)
        assertEquals(LocalDate.parse("2026-11-30"), nov[29])
        assertEquals(List(5) { null }, nov.drop(30))
        // 2027-01-01은 금요일
        val jan = monthCells(YearMonth.of(2027, 1))
        assertEquals(List(5) { null } + LocalDate.parse("2027-01-01"), jan.take(6))
        assertEquals(0, jan.size % 7)
    }

    @Test
    fun `빈 목록의 범위는 실패한다`() {
        assertThrows(IllegalArgumentException::class.java) { monthsRange(emptyList()) }
    }
}
