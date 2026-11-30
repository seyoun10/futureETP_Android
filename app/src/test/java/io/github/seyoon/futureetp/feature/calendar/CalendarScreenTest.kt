package io.github.seyoon.futureetp.feature.calendar

import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.seyoon.futureetp.core.api.model.CalendarException
import io.github.seyoon.futureetp.core.api.model.CalendarKind
import io.github.seyoon.futureetp.core.api.model.CalendarMarket
import io.github.seyoon.futureetp.core.api.model.MarketCalendar
import io.github.seyoon.futureetp.core.api.model.MissingYear
import io.github.seyoon.futureetp.core.query.QueryState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private fun ex(
    market: CalendarMarket,
    date: String,
    kind: CalendarKind,
    at: String?,
    note: String,
) = CalendarException(market, LocalDate.parse(date), kind, at?.let(LocalTime::parse), note)

// screens.md A-a 그림(한국 기준)의 2026년 11월
private val CALENDAR =
    MarketCalendar(
        from = LocalDate.parse("2026-10-31"),
        to = LocalDate.parse("2027-02-01"),
        exceptions =
            listOf(
                ex(CalendarMarket.CME, "2026-11-26", CalendarKind.HALT, "13:30", "Thanksgiving Day"),
                ex(CalendarMarket.NYSE, "2026-11-26", CalendarKind.CLOSED, null, "Thanksgiving Day"),
                ex(CalendarMarket.CME, "2026-11-27", CalendarKind.EARLY_CLOSE, "13:45", "Day after Thanksgiving"),
                ex(CalendarMarket.NYSE, "2026-11-27", CalendarKind.EARLY_CLOSE, "13:00", "Day after Thanksgiving"),
            ),
        missing = listOf(MissingYear(CalendarMarket.KRX, 2027), MissingYear(CalendarMarket.NYSE, 2028)),
    )

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "ko")
class CalendarScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show() {
        val today = LocalDate.parse("2026-11-27")
        compose.setContent {
            CalendarScreen(
                CalendarUiState(
                    QueryState(data = CALENDAR),
                    monthsFrom(today, CALENDAR_MONTH_COUNT),
                    today,
                    ZoneId.of("Asia/Seoul"),
                ),
                onBack = {},
                onRetry = {},
            )
        }
    }

    @Test
    fun listsExceptionsInLocalTimeOrder() {
        show()
        compose.onNodeWithText("2026년 11월").assertExists()
        compose.onNodeWithText("휴장 · Thanksgiving Day").assertExists()
        compose.onNodeWithText("휴장 (04:30 거래 중단) · Thanksgiving Day").assertExists()
        compose.onNodeWithText("조기 마감 03:00 · Day after Thanksgiving").assertExists()
        compose.onNodeWithText("조기 마감 04:45 · Day after Thanksgiving").assertExists()
        compose.onAllNodesWithText("11/28 (토)").assertCountEquals(2)
    }

    @Test
    fun missingYearsOnlyInsideTheShownMonths() {
        show()
        compose.onNodeWithText("KRX 2027년 휴장 정보가 아직 없습니다").assertExists()
        compose.onNodeWithText("NYSE 2028년 휴장 정보가 아직 없습니다").assertDoesNotExist()
    }

    @Test
    fun monthsWithoutExceptionsSayNone() {
        show()
        compose.onAllNodesWithText("휴장·단축 거래 없음").assertCountEquals(2)
    }

    @Test
    fun dayCellReadsDateTodayAndExceptions() {
        show()
        compose
            .onNodeWithTag("calendar-day-2026-11-27")
            .assertContentDescriptionEquals("11월 27일, 오늘, CME 휴장 (04:30 거래 중단)")
        compose
            .onNodeWithTag("calendar-day-2026-11-26")
            .assertContentDescriptionEquals("11월 26일, NYSE 휴장")
    }
}
