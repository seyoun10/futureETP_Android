package io.github.seyoon.futureetp.feature.commodity.curve

import io.github.seyoon.futureetp.core.api.model.Curve
import io.github.seyoon.futureetp.core.chart.CurveChartData
import io.github.seyoon.futureetp.core.chart.CurveChartPoint
import io.github.seyoon.futureetp.core.util.formatChange
import io.github.seyoon.futureetp.core.util.formatContractMonthShort
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

// C-b 응답 → 커브 차트 입력과 날짜·변화율 글자(RN `curveModel.ts`). 모두 순수 함수다

private val FULL_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd")
private val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MM/dd")

/** 기준일 버튼은 멀리 옮길 수 있어 연도를 항상 쓴다(screens.md C-b 버튼, D-115) */
fun formatFullDate(date: LocalDate): String = FULL_DATE.format(date)

/** 범례·상세 박스 날짜: D와 같은 해면 `MM/DD`, 아니면 `YYYY/MM/DD`(D-116) */
fun formatLegendDate(
    date: LocalDate,
    currentDate: LocalDate,
): String = if (date.year == currentDate.year) SHORT_DATE.format(date) else formatFullDate(date)

/** 휴장일 안내의 요일(`10/16(금)`) */
fun formatWeekday(
    date: LocalDate,
    locale: Locale,
): String = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)

/** 차트 점·상세 박스 변화율. 커브는 점이 많아 소수 첫째 자리까지 */
const val CURVE_PCT_DECIMALS = 1

fun formatCurvePct(pct: Double): String = "${formatChange(pct, CURVE_PCT_DECIMALS)}%"

fun curveChartData(curve: Curve): CurveChartData =
    CurveChartData(
        points =
            curve.points.map {
                CurveChartPoint(
                    label = formatContractMonthShort(it.contractMonth),
                    contractMonth = it.contractMonth,
                    base = it.basePrice,
                    current = it.currentPrice,
                    changePct = it.changePct,
                )
            },
        priceDecimals = curve.priceDecimals,
        pctDecimals = CURVE_PCT_DECIMALS,
        formatPct = ::formatCurvePct,
    )

/** D-1이면 서버 기본값과 같은 조회(null)를 쓴다 */
internal fun requestFor(
    date: LocalDate?,
    maxBaseDate: LocalDate,
): LocalDate? = date?.takeIf { it != maxBaseDate }
