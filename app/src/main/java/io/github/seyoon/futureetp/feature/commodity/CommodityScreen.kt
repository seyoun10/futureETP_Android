package io.github.seyoon.futureetp.feature.commodity

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.api.model.CommodityCode
import io.github.seyoon.futureetp.core.api.model.EtpList
import io.github.seyoon.futureetp.core.api.model.Freshness
import io.github.seyoon.futureetp.core.query.QueryState
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.Radius
import io.github.seyoon.futureetp.core.theme.Size
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.ui.AlertBell
import io.github.seyoon.futureetp.core.ui.AsOfFooter
import io.github.seyoon.futureetp.core.ui.FreshnessFooter
import io.github.seyoon.futureetp.core.ui.HeaderIconButton
import io.github.seyoon.futureetp.core.ui.ScreenHeader
import io.github.seyoon.futureetp.core.ui.SettingsHeaderButton
import io.github.seyoon.futureetp.core.ui.TouchBlocker
import io.github.seyoon.futureetp.core.ui.isLandscape
import io.github.seyoon.futureetp.core.ui.lockLandscape
import io.github.seyoon.futureetp.core.ui.lockPortrait
import io.github.seyoon.futureetp.core.ui.nameRes
import io.github.seyoon.futureetp.core.ui.rememberTapHaptic
import io.github.seyoon.futureetp.feature.commodity.contracts.ContractChartTab
import io.github.seyoon.futureetp.feature.commodity.contracts.ContractChartViewModel
import io.github.seyoon.futureetp.feature.commodity.curve.CurveTab
import io.github.seyoon.futureetp.feature.commodity.curve.CurveViewModel
import io.github.seyoon.futureetp.feature.commodity.disparity.DisparityChartTab
import io.github.seyoon.futureetp.feature.commodity.disparity.DisparityChartViewModel
import io.github.seyoon.futureetp.feature.commodity.etp.EtpListTab
import io.github.seyoon.futureetp.feature.commodity.etp.EtpListViewModel
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

/**
 * C 원자재 화면. 탭 ViewModel은 그 탭을 처음 열 때 만든다([contracts]·[curve]·[etps]는 nav 항목에 묶인 ViewModel을 돌려준다).
 * 기준 시각 줄(ETP 탭은 수집 시각)과 터치 막기는 지금 탭 것이다(다른 탭이 이전 3년을 받는 중이면 탭을 바꿀 수 없다)
 */
@Composable
fun CommodityRoute(
    viewModel: CommodityViewModel,
    disparity: DisparityChartViewModel,
    contracts: @Composable () -> ContractChartViewModel,
    curve: @Composable () -> CurveViewModel,
    etps: @Composable () -> EtpListViewModel,
    nav: CommodityNav,
) {
    val title by viewModel.title.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(CommodityTab.DISPARITY) }
    val contractsVm = if (tab == CommodityTab.CONTRACTS) contracts() else null
    val curveVm = if (tab == CommodityTab.CURVE) curve() else null
    val etpsVm = if (tab == CommodityTab.ETPS) etps() else null
    val status = currentTabStatus(tab, disparity, contractsVm, curveVm, etpsVm)
    val onRotate = rememberRotate(tab)
    CommodityScreen(
        viewModel.code,
        title,
        tab,
        { tab = it },
        status.footer,
        status.busy,
        nav,
        onRotate,
    ) {
        when (tab) {
            CommodityTab.DISPARITY -> DisparityChartTab(viewModel.code, disparity)
            CommodityTab.CONTRACTS -> contractsVm?.let { ContractChartTab(it) }
            CommodityTab.CURVE -> curveVm?.let { CurveTab(it) }
            CommodityTab.ETPS -> etpsVm?.let { EtpListTab(it, nav.onOpenEtp) }
        }
    }
}

/**
 * [⟲] 동작. ETP 탭이면 [⟲]가 없고 세로로 돌아간다. C를 떠나면(A·B·C-d-a) 세로로 돌아간다(D-076).
 * 화면 회전으로 activity를 다시 만드는 중이면 그대로 둔다
 */
@Composable
internal fun rememberRotate(tab: CommodityTab): (() -> Unit)? {
    val activity = LocalActivity.current
    val landscape = isLandscape()
    LaunchedEffect(tab) { if (tab == CommodityTab.ETPS) activity?.lockPortrait() }
    DisposableEffect(activity) {
        onDispose { if (activity?.isChangingConfigurations == false) activity.lockPortrait() }
    }
    if (tab == CommodityTab.ETPS) return null
    return { if (landscape) activity?.lockPortrait() else activity?.lockLandscape() }
}

/** C 화면에서 나가는 길: [←] A로, [⚙] B로, ETP 행 C-d-a로 */
class CommodityNav(
    val onBack: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenEtp: (String) -> Unit,
)

@Composable
private fun currentTabStatus(
    tab: CommodityTab,
    disparity: DisparityChartViewModel,
    contracts: ContractChartViewModel?,
    curve: CurveViewModel?,
    etps: EtpListViewModel?,
): TabStatus =
    when (tab) {
        CommodityTab.DISPARITY -> tabStatus(disparity.chart, disparity.loadingOlder) { it.freshness }
        CommodityTab.CONTRACTS -> contracts?.let { vm -> tabStatus(vm.chart, vm.loadingOlder) { it.freshness } }
        CommodityTab.CURVE -> curve?.let { vm -> tabStatus(vm.chart, null) { it.freshness } }
        CommodityTab.ETPS -> etps?.let { vm -> collectedStatus(vm.query.state) }
    } ?: TabStatus(TabFooter.Chart(null), busy = false)

/** 지금 탭의 기준 시각 줄과 터치 막기(이전 3년을 받는 중) */
private class TabStatus(
    val footer: TabFooter,
    val busy: Boolean,
)

/** 차트 탭은 기준 시각·거래일·장 상태, ETP 탭은 수집 시각만(screens.md C-d) */
sealed interface TabFooter {
    data class Chart(
        val freshness: Freshness?,
    ) : TabFooter

    data class Collected(
        val asOf: Instant?,
    ) : TabFooter
}

@Composable
private fun <T> tabStatus(
    chart: StateFlow<QueryState<T>>,
    loadingOlder: StateFlow<Boolean>?,
    freshness: (T) -> Freshness,
): TabStatus {
    val state by chart.collectAsStateWithLifecycle()
    val busy = loadingOlder?.collectAsStateWithLifecycle()?.value ?: false
    return TabStatus(TabFooter.Chart(state.data?.let(freshness)), busy)
}

@Composable
private fun collectedStatus(query: StateFlow<QueryState<EtpList>>): TabStatus {
    val state by query.collectAsStateWithLifecycle()
    return TabStatus(TabFooter.Collected(state.data?.asOf), busy = false)
}

/**
 * C 원자재 화면 틀. title-bar `[←] 원자재명 (심볼) (🔔) [⟲] [⚙]`(RN `CommodityTitleBar`), 탭 내용, 탭 바, 최하단 지금 탭의 기준 시각 줄.
 * 차트가 이전 3년을 받는 동안([busy])은 title-bar·탭 바까지 모든 터치를 막는다(D-139).
 * [⟲]([onRotate])는 C-a~C-c에서만 보이고 아이콘은 바뀔 방향의 휴대폰 회전 모양이다(D-076).
 * 가로 모드(창 모양으로 정함)는 높이를 줄인 title-bar와 탭 내용만 남기고 탭 바·기준 시각 줄을 숨긴다(내비게이션 바 여백만, D-103).
 * 좌우는 카메라 컷아웃·옆 내비게이션 바만큼 안쪽에 둔다(D-125)
 */
@Composable
fun CommodityScreen(
    code: CommodityCode,
    title: CommodityTitleState,
    tab: CommodityTab,
    onSelectTab: (CommodityTab) -> Unit,
    footer: TabFooter,
    busy: Boolean,
    nav: CommodityNav,
    onRotate: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val landscape = isLandscape()
    Box(Modifier.fillMaxSize().background(AppColors.background)) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        ) {
            ScreenHeader(
                "${stringResource(code.nameRes)} (${code.name})",
                onBack = nav.onBack,
                titleAccessory = if (title.isAlert) ({ AlertBell() }) else null,
                compact = landscape,
            ) {
                onRotate?.let {
                    HeaderIconButton(
                        if (landscape) R.drawable.ic_phone_rotate_portrait else R.drawable.ic_phone_rotate_landscape,
                        stringResource(R.string.commodity_rotate),
                        compact = landscape,
                        onClick = it,
                    )
                }
                SettingsHeaderButton(title.alertOff, nav.onOpenSettings, compact = landscape)
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            if (landscape) {
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            } else {
                CommodityTabBar(tab, onSelectTab)
                when (footer) {
                    is TabFooter.Chart -> FreshnessFooter(footer.freshness)
                    is TabFooter.Collected -> AsOfFooter(footer.asOf)
                }
            }
        }
        if (busy) TouchBlocker()
    }
}

/**
 * C 탭 바(RN `CommodityTabsLayout`). 위에 1px `barSeparator` 선. 선택한 탭은 기간 칩과 같이 둥근 `surfaceSelected` 배경과 흰 굵은 글자다.
 * 다른 탭으로 바뀔 때만 햅틱(D-109). 스와이프로 탭을 바꾸지 않는다(차트 제스처와 충돌)
 */
@Composable
fun CommodityTabBar(
    selected: CommodityTab,
    onSelect: (CommodityTab) -> Unit,
) {
    val haptic = rememberTapHaptic()
    Column(Modifier.fillMaxWidth().background(AppColors.background)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.barSeparator))
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xs, vertical = Spacing.xs)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CommodityTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Box(
                    Modifier
                        .weight(1f)
                        .height(Size.touchTarget)
                        .clip(RoundedCornerShape(Radius.md))
                        .then(if (isSelected) Modifier.background(AppColors.surfaceSelected) else Modifier)
                        .selectable(isSelected, role = Role.Tab) {
                            if (!isSelected) {
                                haptic()
                                onSelect(tab)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(tab.label),
                        color = if (isSelected) AppColors.text else AppColors.textSecondary,
                        fontSize = FontSize.body,
                        fontWeight = if (isSelected) FontWeight.SemiBold else null,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
