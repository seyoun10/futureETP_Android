package io.github.seyoon.futureetp.feature.calendar

import io.github.seyoon.futureetp.core.api.model.CalendarException
import io.github.seyoon.futureetp.core.api.model.CalendarKind
import io.github.seyoon.futureetp.core.api.model.CalendarMarket
import io.github.seyoon.futureetp.core.api.model.CalendarMarket.CME
import io.github.seyoon.futureetp.core.api.model.CalendarMarket.KRX
import io.github.seyoon.futureetp.core.api.model.CalendarMarket.NYSE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private fun ex(
    market: CalendarMarket,
    date: String,
    kind: CalendarKind = CalendarKind.CLOSED,
    at: String? = null,
) = CalendarException(market, LocalDate.parse(date), kind, at?.let(LocalTime::parse), "")

private val SEOUL = ZoneId.of("Asia/Seoul")

class LocalScheduleTest {
    @Test
    fun `시장 벽시계 시각을 서머타임에 맞춰 바꾼다`() {
        fun at(
            date: String,
            time: String,
            market: CalendarMarket,
        ) = marketTimeToInstant(LocalDate.parse(date), LocalTime.parse(time), market)
        assertEquals(Instant.parse("2026-11-27T18:00:00Z"), at("2026-11-27", "13:00", NYSE))
        assertEquals(Instant.parse("2026-07-03T18:30:00Z"), at("2026-07-03", "13:30", CME))
        // 서머타임 시작일(3/8 02:00 CST → 03:00 CDT) 당일 오후
        assertEquals(Instant.parse("2026-03-08T22:00:00Z"), at("2026-03-08", "17:00", CME))
    }

    @Test
    fun `시각이 있는 일정은 그 시각의 로컬 날짜·시각으로 옮긴다`() {
        val halt = ex(CME, "2026-11-26", CalendarKind.HALT, "13:30")
        toLocalException(halt, SEOUL).let {
            assertEquals(LocalDate.parse("2026-11-27"), it.localDate)
            assertEquals(LocalTime.parse("04:30"), it.localTime)
        }
        toLocalException(halt, ZoneId.of("America/Los_Angeles")).let {
            assertEquals(LocalDate.parse("2026-11-26"), it.localDate)
            assertEquals(LocalTime.parse("11:30"), it.localTime)
        }
        val lateOpen = ex(KRX, "2027-01-04", CalendarKind.LATE_OPEN, "10:00")
        toLocalException(lateOpen, ZoneId.of("America/New_York")).let {
            assertEquals(LocalDate.parse("2027-01-03"), it.localDate)
            assertEquals(LocalTime.parse("20:00"), it.localTime)
        }
    }

    @Test
    fun `휴장은 그 시장 정규 개장 시각의 로컬 날짜에 둔다`() {
        toLocalException(ex(NYSE, "2026-11-26"), SEOUL).let {
            assertEquals(LocalDate.parse("2026-11-26"), it.localDate)
            assertNull(it.localTime)
        }
        // CME 거래일 세션은 전날 17:00 CT에 열린다
        val cme = ex(CME, "2026-12-25")
        assertEquals(LocalDate.parse("2026-12-25"), toLocalException(cme, SEOUL).localDate)
        assertEquals(LocalDate.parse("2026-12-24"), toLocalException(cme, ZoneId.of("America/Chicago")).localDate)
        val krx = ex(KRX, "2026-12-31")
        assertEquals(LocalDate.parse("2026-12-30"), toLocalException(krx, ZoneId.of("America/New_York")).localDate)
    }

    @Test
    fun `로컬 시각순으로 정렬하고 휴장은 정규 개장 시각으로 센다`() {
        val list =
            toLocalExceptions(
                listOf(
                    ex(KRX, "2026-12-25"),
                    ex(CME, "2026-12-24", CalendarKind.EARLY_CLOSE, "12:45"),
                    ex(NYSE, "2026-12-25"),
                    ex(CME, "2026-12-25"),
                    ex(NYSE, "2026-12-24", CalendarKind.EARLY_CLOSE, "13:00"),
                ),
                SEOUL,
            )
        // 03:00 NYSE 조기 마감, 03:45 CME 조기 마감, 08:00 CME 개장, 09:00 KRX 개장, 23:30 NYSE 개장
        assertEquals(
            listOf(
                Triple("2026-12-25", NYSE, CalendarKind.EARLY_CLOSE),
                Triple("2026-12-25", CME, CalendarKind.EARLY_CLOSE),
                Triple("2026-12-25", CME, CalendarKind.CLOSED),
                Triple("2026-12-25", KRX, CalendarKind.CLOSED),
                Triple("2026-12-25", NYSE, CalendarKind.CLOSED),
            ),
            list.map { Triple(it.localDate.toString(), it.exception.market, it.exception.kind) },
        )
    }

    @Test
    fun `같은 시각이면 시장 순이다`() {
        // 13:30 CT = 14:30 ET
        val list =
            toLocalExceptions(
                listOf(
                    ex(NYSE, "2026-11-26", CalendarKind.EARLY_CLOSE, "14:30"),
                    ex(CME, "2026-11-26", CalendarKind.HALT, "13:30"),
                ),
                SEOUL,
            )
        assertEquals(listOf(CME, NYSE), list.map { it.exception.market })
    }

    @Test
    fun `조회 범위를 앞뒤 하루씩 넓힌다`() {
        assertEquals(
            DateRange(LocalDate.parse("2026-12-31"), LocalDate.parse("2027-03-01")),
            widenRange(DateRange(LocalDate.parse("2027-01-01"), LocalDate.parse("2027-02-28"))),
        )
    }
}
