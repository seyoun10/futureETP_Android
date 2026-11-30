package io.github.seyoon.futureetp.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.api.model.CalendarKind
import io.github.seyoon.futureetp.core.api.model.CalendarMarket
import io.github.seyoon.futureetp.core.api.model.MarketCalendar
import io.github.seyoon.futureetp.core.query.QueryState
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.Radius
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.ui.QueryStateView
import io.github.seyoon.futureetp.core.ui.ScreenHeader
import io.github.seyoon.futureetp.core.util.formatTradeDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DOT = 6.dp
private val DAY_SIZE = 30.dp
private val CELL_MIN_HEIGHT = 48.dp
private val LIST_DATE_WIDTH = 64.dp
private val MARKET_TAG_WIDTH = 40.dp
private val TODAY_BORDER = 1.5.dp
private val LEGEND_TODAY = 12.dp
private val MARKET_TAG_FONT = 10.sp
private val LOCAL_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

class CalendarUiState(
    val calendar: QueryState<MarketCalendar>,
    val months: List<YearMonth>,
    val today: LocalDate,
    val zone: ZoneId,
)

@Composable
fun CalendarRoute(
    viewModel: CalendarViewModel,
    onBack: () -> Unit,
) {
    val calendar by viewModel.state.collectAsStateWithLifecycle()
    CalendarScreen(
        CalendarUiState(calendar, viewModel.months, viewModel.today, viewModel.zone),
        onBack = onBack,
        onRetry = viewModel::retry,
    )
}

/** A-a 휴장 달력(screens.md A-a, D-143). 이번 달~다다음 달을 세로로 놓고 CME·KRX·NYSE 예외 일정을 함께 그린다 */
@Composable
fun CalendarScreen(
    state: CalendarUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(AppColors.background)) {
        ScreenHeader(stringResource(R.string.calendar_title), onBack = onBack)
        Box(Modifier.weight(1f)) {
            QueryStateView(state.calendar, onRetry) { data -> CalendarBody(data, state) }
        }
    }
}

@Composable
private fun CalendarBody(
    data: MarketCalendar,
    state: CalendarUiState,
) {
    val byDate =
        remember(data, state.zone) {
            toLocalExceptions(data.exceptions, state.zone).groupBy { it.localDate }
        }
    // 넓혀 받은 하루 때문에 화면 밖 연도의 미입력 안내가 섞이지 않게 거른다
    val years = state.months.first().year..state.months.last().year
    val missing = data.missing.filter { it.year in years }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = Spacing.xl),
    ) {
        Legend()
        missing.forEach { (market, year) ->
            Text(
                stringResource(R.string.calendar_missing, market.name, year),
                Modifier.padding(bottom = Spacing.xs),
                color = AppColors.error,
                fontSize = FontSize.caption,
            )
        }
        state.months.forEach { month -> MonthView(month, byDate, state.today) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(
        Modifier.fillMaxWidth().padding(vertical = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        CalendarMarket.entries.forEach { market ->
            LegendItem(market.name) { Dot(marketColor(market), filled = true) }
        }
        LegendItem(stringResource(R.string.calendar_legend_closed)) { Dot(AppColors.textSecondary, filled = true) }
        LegendItem(stringResource(R.string.calendar_legend_shortened)) { Dot(AppColors.textSecondary, filled = false) }
        LegendItem(stringResource(R.string.calendar_legend_today)) {
            Box(Modifier.size(LEGEND_TODAY).border(1.dp, AppColors.today, CircleShape))
        }
    }
}

@Composable
private fun LegendItem(
    text: String,
    mark: @Composable () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        mark()
        Text(text, color = AppColors.textSecondary, fontSize = FontSize.caption)
    }
}

@Composable
private fun Dot(
    color: Color,
    filled: Boolean,
) {
    val base = Modifier.size(DOT)
    Box(if (filled) base.background(color, CircleShape) else base.border(1.dp, color, CircleShape))
}

@Composable
private fun MonthView(
    month: YearMonth,
    byDate: Map<LocalDate, List<LocalCalendarException>>,
    today: LocalDate,
) {
    val monthName = stringArrayResource(R.array.calendar_months)[month.monthValue - 1]
    val weekdays = stringArrayResource(R.array.calendar_weekdays)
    val cells = monthCells(month)
    val items = cells.filterNotNull().flatMap { byDate[it].orEmpty() }
    Column(Modifier.padding(top = Spacing.sm).testTag("calendar-month-$month")) {
        HorizontalDivider(color = AppColors.separator)
        Text(
            stringResource(R.string.calendar_month_title, month.year, monthName),
            Modifier.padding(top = Spacing.lg, bottom = Spacing.sm).semantics { heading() },
            color = AppColors.text,
            fontSize = FontSize.title,
            fontWeight = FontWeight.SemiBold,
        )
        Row {
            weekdays.forEachIndexed { i, name ->
                Text(
                    name,
                    Modifier.weight(1f).padding(bottom = Spacing.xs),
                    color = if (i == 0 || i == DAYS_IN_WEEK - 1) AppColors.textSecondary else AppColors.text,
                    fontSize = FontSize.caption,
                    textAlign = TextAlign.Center,
                )
            }
        }
        cells.chunked(DAYS_IN_WEEK).forEach { week ->
            Row {
                week.forEach { date ->
                    if (date == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        DayCell(date, monthName, byDate[date].orEmpty(), date == today)
                    }
                }
            }
        }
        Column(Modifier.padding(top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (items.isEmpty()) {
                Text(
                    stringResource(R.string.calendar_none),
                    color = AppColors.textSecondary,
                    fontSize = FontSize.caption,
                )
            } else {
                items.forEach { ExceptionLine(it, weekdays) }
            }
        }
    }
}

@Composable
private fun kindText(e: LocalCalendarException): String {
    val time = e.localTime?.let(LOCAL_TIME::format).orEmpty()
    return when (e.exception.kind) {
        CalendarKind.CLOSED -> stringResource(R.string.calendar_kind_closed)
        CalendarKind.HALT -> stringResource(R.string.calendar_kind_halt, time)
        CalendarKind.EARLY_CLOSE -> stringResource(R.string.calendar_kind_early_close, time)
        CalendarKind.LATE_OPEN -> stringResource(R.string.calendar_kind_late_open, time)
    }
}

@Composable
private fun RowScope.DayCell(
    date: LocalDate,
    monthName: String,
    exceptions: List<LocalCalendarException>,
    isToday: Boolean,
) {
    val label =
        buildList {
            add(stringResource(R.string.calendar_cell_date, monthName, date.dayOfMonth))
            if (isToday) add(stringResource(R.string.calendar_legend_today))
            exceptions.forEach { add("${it.exception.market.name} ${kindText(it)}") }
        }.joinToString(", ")
    Column(
        Modifier
            .weight(1f)
            .heightIn(min = CELL_MIN_HEIGHT)
            .padding(vertical = Spacing.xs)
            .testTag("calendar-day-$date")
            .clearAndSetSemantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(DAY_SIZE)
                .then(if (isToday) Modifier.border(TODAY_BORDER, AppColors.today, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                date.dayOfMonth.toString(),
                color = if (isWeekend(date.dayOfWeek)) AppColors.textSecondary else AppColors.text,
                style = TextStyle(fontSize = FontSize.body, fontFeatureSettings = "tnum"),
            )
        }
        Row(
            Modifier.padding(top = 2.dp).height(DOT + 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            exceptions.forEach { Dot(marketColor(it.exception.market), filled = it.isClosed()) }
        }
    }
}

@Composable
private fun ExceptionLine(
    e: LocalCalendarException,
    weekdays: Array<String>,
) {
    val color = marketColor(e.exception.market)
    val kind = kindText(e)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
        Text(
            stringResource(
                R.string.calendar_list_date,
                formatTradeDate(e.localDate),
                weekdays[sundayFirstIndex(e.localDate.dayOfWeek)],
            ),
            Modifier.width(LIST_DATE_WIDTH),
            color = AppColors.text,
            style = TextStyle(fontSize = FontSize.caption, fontFeatureSettings = "tnum"),
        )
        Box(
            Modifier.width(MARKET_TAG_WIDTH).border(1.dp, color, RoundedCornerShape(Radius.sm)),
            contentAlignment = Alignment.Center,
        ) {
            Text(e.exception.market.name, color = color, fontSize = MARKET_TAG_FONT, fontWeight = FontWeight.SemiBold)
        }
        Text(
            buildAnnotatedString {
                append(kind)
                withStyle(SpanStyle(color = AppColors.textSecondary)) { append(" · ${e.exception.note}") }
            },
            Modifier.weight(1f),
            color = AppColors.text,
            fontSize = FontSize.caption,
        )
    }
}
