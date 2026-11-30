package io.github.seyoon.futureetp.feature.commodity.etp

import io.github.seyoon.futureetp.core.api.model.EtpMarket
import io.github.seyoon.futureetp.core.api.model.EtpSummary
import io.github.seyoon.futureetp.core.api.model.EtpType
import io.github.seyoon.futureetp.core.api.model.FxHedge
import java.math.BigDecimal
import java.text.Collator
import kotlin.math.abs

// C-d 필터·정렬(RN `etpListModel.ts`, screens.md C-d, D-017). 모두 순수 함수다

/** C-d 정렬 기준 */
enum class EtpSort { DEFAULT, AUM, TRADING_VALUE }

/** C-d 필터. null은 전체(거르지 않음). 선택은 기억하지 않는다(D-017) */
data class EtpFilters(
    val market: EtpMarket? = null,
    val type: EtpType? = null,
    val leverage: Double? = null,
    val fxHedge: FxHedge? = null,
)

fun filterEtps(
    etps: List<EtpSummary>,
    filters: EtpFilters,
): List<EtpSummary> =
    etps.filter {
        (filters.market == null || it.market == filters.market) &&
            (filters.type == null || it.type == filters.type) &&
            (filters.leverage == null || it.leverage == filters.leverage) &&
            (filters.fxHedge == null || it.fxHedge == filters.fxHedge)
    }

/** 배수 순서: 양수 먼저, 각각 절댓값 오름차순(1, 2, -1, -2) */
val leverageOrder: Comparator<Double> =
    compareBy<Double> { it < 0 }.thenBy { abs(it) }

private val byMarket: Comparator<EtpSummary> = compareBy { it.market.ordinal }

/** 이름순은 RN `localeCompare`처럼 기기 언어의 사전 순서 */
private fun byDefault(collator: Collator): Comparator<EtpSummary> =
    byMarket
        .thenBy(leverageOrder) { it.leverage }
        .thenBy(collator) { it.name }

/** 큰 순서이고 값이 없으면 뒤로 */
private val byValueDesc: Comparator<Double?> =
    Comparator { a, b ->
        when {
            a == b -> 0
            a == null -> 1
            b == null -> -1
            else -> b.compareTo(a)
        }
    }

/** 순자산·평균 거래대금(20거래일). 기본 정렬은 값이 없다 */
private fun EtpSort.value(etp: EtpSummary): Double? =
    when (this) {
        EtpSort.DEFAULT -> null
        EtpSort.AUM -> etp.aum
        EtpSort.TRADING_VALUE -> etp.avgTradingValue
    }

/** 기본: 시장(KRX → US), 배수, 이름순. 순자산·거래대금은 통화가 달라 시장 안에서만 큰 순서로 정렬한다(D-017) */
fun sortEtps(
    etps: List<EtpSummary>,
    sort: EtpSort,
    collator: Collator = Collator.getInstance(),
): List<EtpSummary> {
    val default = byDefault(collator)
    if (sort == EtpSort.DEFAULT) return etps.sortedWith(default)
    return etps.sortedWith(byMarket.thenBy(byValueDesc) { sort.value(it) }.then(default))
}

/** 배수 필터 선택지: 받은 상품에 있는 배수만 */
fun leverageOptions(etps: List<EtpSummary>): List<Double> =
    etps.map { it.leverage }.distinct().sortedWith(leverageOrder)

/** 행 둘째 줄 끝에 붙일 정렬 값. 기본 정렬 밖에서 값이 없으면(null) `—`을 붙인다 */
fun sortValue(
    etp: EtpSummary,
    sort: EtpSort,
): Double? = sort.value(etp)

/** 배수·총보수 숫자는 RN `{{n}}`(JS 숫자 문자열)처럼 쓴다: `2`, `-1`, `1.5`, `0.45` */
fun formatPlainNumber(value: Double): String = BigDecimal(value.toString()).stripTrailingZeros().toPlainString()

/** 미국 상장은 티커 + 이름(screens.md C-d) */
fun etpTitle(etp: EtpSummary): String {
    val ticker = etp.tickers.firstOrNull()
    return if (etp.market == EtpMarket.US && ticker != null) "$ticker  ${etp.name}" else etp.name
}

/** 수집한 주소라도 웹 페이지만 연다(RN `isWebUrl`) */
fun isWebUrl(url: String): Boolean = Regex("^https?://", RegexOption.IGNORE_CASE).containsMatchIn(url)
