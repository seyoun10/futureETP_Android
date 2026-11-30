package io.github.seyoon.futureetp.feature.calendar

import androidx.compose.ui.graphics.Color
import io.github.seyoon.futureetp.core.api.model.CalendarKind
import io.github.seyoon.futureetp.core.api.model.CalendarMarket
import io.github.seyoon.futureetp.core.theme.MarketColors

/** 시장별 점·태그 색(`colors.market`) */
fun marketColor(market: CalendarMarket): Color =
    when (market) {
        CalendarMarket.CME -> MarketColors.cme
        CalendarMarket.KRX -> MarketColors.krx
        CalendarMarket.NYSE -> MarketColors.nyse
    }

/** 채운 점: 휴장과 CME 공휴일 중간 정지(정산 없음). 빈 점: 조기 마감·개장 지연 */
fun LocalCalendarException.isClosed(): Boolean =
    exception.kind == CalendarKind.CLOSED || exception.kind == CalendarKind.HALT
