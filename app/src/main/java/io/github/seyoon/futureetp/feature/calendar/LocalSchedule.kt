package io.github.seyoon.futureetp.feature.calendar

import io.github.seyoon.futureetp.core.api.model.CalendarException
import io.github.seyoon.futureetp.core.api.model.CalendarMarket
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

// 휴장 달력의 예외 일정(시장 현지 날짜·시각)을 기기 로컬 날짜·시각으로 옮긴다(D-144, RN `localSchedule.ts`).
// 시각이 있는 일정은 그 시각을, 휴장(CLOSED)은 그 시장 정규 개장 시각을 로컬로 바꾼 날짜에 둔다.

private val MARKET_ZONES: Map<CalendarMarket, ZoneId> =
    mapOf(
        CalendarMarket.CME to ZoneId.of("America/Chicago"),
        CalendarMarket.KRX to ZoneId.of("Asia/Seoul"),
        CalendarMarket.NYSE to ZoneId.of("America/New_York"),
    )

/** 정규 개장 시각. CME 거래일 세션은 전날 17:00 CT에 열린다(D-061) */
private data class RegularOpen(
    val dayOffset: Long,
    val at: LocalTime,
)

private val REGULAR_OPEN: Map<CalendarMarket, RegularOpen> =
    mapOf(
        CalendarMarket.CME to RegularOpen(-1, LocalTime.of(17, 0)),
        CalendarMarket.KRX to RegularOpen(0, LocalTime.of(9, 0)),
        CalendarMarket.NYSE to RegularOpen(0, LocalTime.of(9, 30)),
    )

data class DateRange(
    val from: LocalDate,
    val to: LocalDate,
)

data class LocalCalendarException(
    val exception: CalendarException,
    /** 기기 로컬 날짜 */
    val localDate: LocalDate,
    /** 기기 로컬 시각. at이 없는 휴장은 null */
    val localTime: LocalTime?,
    /** 정렬 기준 시각. at, 휴장은 정규 개장 시각 */
    val instant: Instant,
)

/** 시장 벽시계 날짜·시각 → 시각. 서머타임 경계는 java.time 규칙(겹치면 이른 쪽, 빈 시각은 뒤로)을 따른다 */
fun marketTimeToInstant(
    date: LocalDate,
    time: LocalTime,
    market: CalendarMarket,
): Instant = ZonedDateTime.of(date, time, MARKET_ZONES.getValue(market)).toInstant()

fun toLocalException(
    e: CalendarException,
    zone: ZoneId,
): LocalCalendarException {
    val at = e.at
    val instant =
        if (at != null) {
            marketTimeToInstant(e.date, at, e.market)
        } else {
            val open = REGULAR_OPEN.getValue(e.market)
            marketTimeToInstant(e.date.plusDays(open.dayOffset), open.at, e.market)
        }
    val local = instant.atZone(zone)
    return LocalCalendarException(
        exception = e,
        localDate = local.toLocalDate(),
        localTime = if (at != null) local.toLocalTime() else null,
        instant = instant,
    )
}

/** 로컬 시각순(휴장은 정규 개장 시각), 같은 시각은 시장 순(CME·KRX·NYSE) */
fun toLocalExceptions(
    exceptions: List<CalendarException>,
    zone: ZoneId,
): List<LocalCalendarException> =
    exceptions
        .map { toLocalException(it, zone) }
        .sortedWith(compareBy<LocalCalendarException> { it.instant }.thenBy { it.exception.market.ordinal })

/** 로컬 날짜로 옮기면 시장 날짜가 하루 앞뒤로 움직이므로 조회 범위를 하루씩 넓힌다 */
fun widenRange(range: DateRange): DateRange = DateRange(range.from.minusDays(1), range.to.plusDays(1))
