package io.github.seyoon.futureetp.feature.commodity.curve

import io.github.seyoon.futureetp.core.api.model.Curve
import io.github.seyoon.futureetp.core.api.model.CurvePoint
import io.github.seyoon.futureetp.core.api.model.Freshness
import io.github.seyoon.futureetp.core.api.model.MarketState
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

val CURVE_MIN: LocalDate = LocalDate.of(2010, 6, 7)
val CURVE_MAX: LocalDate = LocalDate.of(2026, 10, 21)

fun curvePoint(
    month: YearMonth,
    base: Double?,
    current: Double?,
    changePct: Double?,
): CurvePoint = CurvePoint("NG${month.monthValue}${month.year % 100}", month, base, current, changePct)

/** 기준일 [baseDate]의 커브. 이전·다음 기준일은 하루씩이고 D-1([CURVE_MAX])이 상한이다 */
fun curve(
    baseDate: LocalDate = CURVE_MAX,
    points: List<CurvePoint> = emptyList(),
): Curve =
    Curve(
        freshness =
            Freshness(
                Instant.parse("2026-10-22T14:45:00Z"),
                LocalDate.of(2026, 10, 22),
                true,
                MarketState.OPEN,
                null,
            ),
        priceDecimals = 3,
        baseDate = baseDate,
        baseOffset = 1,
        prevBaseDate = baseDate.minusDays(1).takeIf { it >= CURVE_MIN },
        nextBaseDate = baseDate.plusDays(1).takeIf { it <= CURVE_MAX },
        minBaseDate = CURVE_MIN,
        maxBaseDate = CURVE_MAX,
        compareDate = baseDate.plusDays(1),
        points = points,
        current = null,
        base = null,
    )
