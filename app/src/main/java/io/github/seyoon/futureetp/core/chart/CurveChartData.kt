package io.github.seyoon.futureetp.core.chart

import java.time.YearMonth

/** 만기순 월물 하나(C-b). 그 커브에 없는 값은 null */
class CurveChartPoint(
    /** 십자선 x축 라벨(`YYMM`) */
    val label: String,
    /** x축 라벨은 월만 쓰고 1월은 연도다(C-a·C-c x축과 같다) */
    val contractMonth: YearMonth,
    val base: Double?,
    val current: Double?,
    val changePct: Double?,
)

/** 커브 차트가 그리는 값 묶음. [formatPct]는 점 위 변화율 글자, [pctDecimals]는 그 소수 자릿수(반올림해 0이면 방향 없는 색) */
class CurveChartData(
    val points: List<CurveChartPoint>,
    val priceDecimals: Int,
    val pctDecimals: Int,
    val formatPct: (Double) -> String,
)
