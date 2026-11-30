package io.github.seyoon.futureetp.core.chart

import kotlin.math.abs
import kotlin.math.ln

/**
 * C-a·C-c 기간 버튼(RN `charts/chartPeriods.ts`, D-102). 한 줄에 다 들어가게 6개만 두고 더 긴 범위는 핀치로 본다.
 * [bars]는 보여 주는 거래일 봉 수(월 21일로 어림한다)
 */
enum class ChartPeriod(
    val label: String,
    val bars: Int,
) {
    M2("2M", 42),
    M4("4M", 84),
    M6("6M", 126),
    M8("8M", 168),
    M10("10M", 210),
    M12("12M", 252),
    ;

    companion object {
        /** 원자재에 들어올 때마다 6M으로 시작한다(D-107) */
        val DEFAULT = M6
    }
}

/**
 * 보이는 봉 수와 가장 가까운 기간(핀치 뒤 기간 칩 테두리). 비율로 비교하고, 전체 봉 수보다 긴 기간은 전체 봉 수로 줄여 비교하며,
 * 같으면 짧은 기간을 고른다
 */
fun nearestPeriod(
    visibleBars: Int,
    totalBars: Int,
): ChartPeriod =
    ChartPeriod.entries.minBy { period ->
        abs(ln(visibleBars.toDouble() / minOf(period.bars, totalBars)))
    }
