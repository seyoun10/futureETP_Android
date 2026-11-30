package io.github.seyoon.futureetp.core.chart

import java.time.LocalDate

/**
 * 겹친 선차트가 그리는 값 묶음. 배열은 모두 [dates]와 같은 길이다.
 * - [hi]·[lo]: 날짜마다 그날 값이 있는 선들의 위·아래 끝(y 자동 맞춤). 값이 하나도 없으면 -∞·+∞
 * - [crosshairPrice]: 십자선 가로선 가격(그날 값이 있는 첫 선)
 * - [endLabels]: y축에 선 색으로 쓰는 라벨. 겹치면 위·아래로 민다
 * - [widestPrices]: 우측 라벨 자리를 잡는 데만 쓴다(이동해도 너비가 바뀌지 않게)
 */
class LinesChartData(
    val dates: List<LocalDate>,
    val lines: List<ChartLine>,
    val hi: DoubleArray,
    val lo: DoubleArray,
    val crosshairPrice: DoubleArray,
    val endLabels: List<PriceLabel>,
    val widestPrices: List<Double>,
    val priceDecimals: Int,
) {
    /** 0 이하 값이 있으면(2020-04 CL 음수 정산) log를 못 써 선형 y축이다(D-113) */
    val log: Boolean = lo.all { !it.isFinite() || it > 0 }
}
