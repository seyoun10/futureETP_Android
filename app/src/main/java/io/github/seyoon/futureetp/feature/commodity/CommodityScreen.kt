package io.github.seyoon.futureetp.feature.commodity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.core.api.model.CommodityCode
import io.github.seyoon.futureetp.core.api.model.Freshness
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.ui.AlertBell
import io.github.seyoon.futureetp.core.ui.FreshnessFooter
import io.github.seyoon.futureetp.core.ui.ScreenHeader
import io.github.seyoon.futureetp.core.ui.SettingsHeaderButton
import io.github.seyoon.futureetp.core.ui.TouchBlocker
import io.github.seyoon.futureetp.core.ui.nameRes
import io.github.seyoon.futureetp.feature.commodity.disparity.DisparityChartTab
import io.github.seyoon.futureetp.feature.commodity.disparity.DisparityChartViewModel

@Composable
fun CommodityRoute(
    viewModel: CommodityViewModel,
    disparity: DisparityChartViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val title by viewModel.title.collectAsStateWithLifecycle()
    val chart by disparity.chart.collectAsStateWithLifecycle()
    val busy by disparity.loadingOlder.collectAsStateWithLifecycle()
    CommodityScreen(viewModel.code, title, chart.data?.freshness, busy, onBack, onOpenSettings) {
        DisparityChartTab(viewModel.code, disparity)
    }
}

/**
 * C 원자재 화면 틀. title-bar `[←] 원자재명 (심볼) (🔔) [⚙]`(RN `CommodityTitleBar`), 탭 내용, 최하단 지금 탭의 기준 시각 줄.
 * 차트가 이전 3년을 받는 동안([busy])은 title-bar까지 모든 터치를 막는다(D-139). 탭 바·[⟲]는 C-c와 함께 붙인다
 */
@Composable
fun CommodityScreen(
    code: CommodityCode,
    title: CommodityTitleState,
    freshness: Freshness?,
    busy: Boolean,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(AppColors.background)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                "${stringResource(code.nameRes)} (${code.name})",
                onBack = onBack,
                titleAccessory = if (title.isAlert) ({ AlertBell() }) else null,
            ) {
                SettingsHeaderButton(title.alertOff, onOpenSettings)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            FreshnessFooter(freshness)
        }
        if (busy) TouchBlocker()
    }
}
