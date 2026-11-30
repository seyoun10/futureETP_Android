package io.github.seyoon.futureetp.feature.commodity

import androidx.annotation.StringRes
import io.github.seyoon.futureetp.R

/** C 하단 탭 4개. 순서는 이격도차트 / 월물차트 / 월물커브 / ETP(D-111) */
enum class CommodityTab(
    @param:StringRes val label: Int,
) {
    DISPARITY(R.string.commodity_tab_disparity),
    CONTRACTS(R.string.commodity_tab_contracts),
    CURVE(R.string.commodity_tab_curve),
    ETPS(R.string.commodity_tab_etps),
}
