package io.github.seyoon.futureetp.feature.commodity.contracts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.api.model.ContractsChart
import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartSkeleton
import io.github.seyoon.futureetp.core.chart.DetailBox
import io.github.seyoon.futureetp.core.chart.DetailRow
import io.github.seyoon.futureetp.core.chart.LinesChart
import io.github.seyoon.futureetp.core.chart.LinesChartData
import io.github.seyoon.futureetp.core.chart.OlderDataIndicator
import io.github.seyoon.futureetp.core.chart.OlderFailedAlert
import io.github.seyoon.futureetp.core.chart.PeriodChips
import io.github.seyoon.futureetp.core.chart.nearestPeriod
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.ui.AutoRefreshEffect
import io.github.seyoon.futureetp.core.ui.QueryStateView
import io.github.seyoon.futureetp.core.ui.rememberRefreshHaptic
import io.github.seyoon.futureetp.core.util.formatChangePct
import io.github.seyoon.futureetp.core.util.formatContractMonth
import io.github.seyoon.futureetp.core.util.formatPrice

/** 범례 줄 앞 선 견본 길이(RN `LEGEND_LINE_WIDTH`) */
private val LEGEND_LINE_WIDTH = 18.dp
private val LEGEND_LINE_HEIGHT = 2.dp

private val legendText = TextStyle(color = AppColors.text, fontSize = FontSize.caption, fontFeatureSettings = "tnum")

/** C-c 월물차트 탭(screens.md C-c, D-092, D-118) */
@Composable
fun ContractChartTab(viewModel: ContractChartViewModel) {
    val chart by viewModel.chart.collectAsStateWithLifecycle()
    val model by viewModel.model.collectAsStateWithLifecycle()
    AutoRefreshEffect(viewModel.query)
    QueryStateView(chart, viewModel::retry, skeleton = { ChartSkeleton() }) { data ->
        val current = model
        if (current == null) ChartSkeleton() else ContractChartView(data, current, viewModel)
    }
    val olderFailed by viewModel.olderFailed.collectAsStateWithLifecycle()
    OlderFailedAlert(olderFailed, viewModel::dismissOlderFailed)
}

@Composable
private fun ContractChartView(
    data: ContractsChart,
    model: ContractChartModel,
    viewModel: ContractChartViewModel,
) {
    if (model.dates.isEmpty() || model.lines.isEmpty()) {
        Text(
            stringResource(R.string.contracts_no_data),
            Modifier.fillMaxWidth().padding(Spacing.lg),
            color = AppColors.text,
            fontSize = FontSize.body,
            textAlign = TextAlign.Center,
        )
        return
    }
    val state = viewModel.viewport
    val period by viewModel.period.collectAsStateWithLifecycle()
    val gesture by viewModel.gesture.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    val loadingOlder by viewModel.loadingOlder.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    state.onSnap = { haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    // 받기 시작에 가벼운 햅틱(D-108)
    val olderHaptic = rememberRefreshHaptic()
    LaunchedEffect(loadingOlder) { if (loadingOlder) olderHaptic() }

    val chartData = rememberChartData(data, model, range)
    val months = stringArrayResource(R.array.chart_months).toList()

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LinesChart(
                state = state,
                data = chartData,
                monthNames = months,
                modifier = Modifier.fillMaxSize(),
                overlayTop = { Legend(model) },
                onResetView = if (gesture != null) viewModel::resetView else null,
            ) { index -> CrosshairDetail(data, model, index) }
            if (loadingOlder) OlderDataIndicator()
        }
        PeriodChips(
            selected = if (gesture == ChartGesture.ZOOM) null else period,
            nearest =
                range?.takeIf { gesture == ChartGesture.ZOOM }?.let {
                    nearestPeriod(it.last - it.first + 1, model.dates.size)
                },
            onSelect = viewModel::selectPeriod,
        )
    }
}

/** 끝값 라벨은 보이는 범위의 마지막 날 값이다(D-093). 범위를 받기 전에는 전체 범위 */
@Composable
private fun rememberChartData(
    data: ContractsChart,
    model: ContractChartModel,
    range: IntRange?,
): LinesChartData {
    val visible = range ?: model.dates.indices
    return remember(data, model, visible) {
        LinesChartData(
            dates = model.dates,
            lines = model.lines,
            hi = model.hi,
            lo = model.lo,
            crosshairPrice = model.crosshairPrice,
            endLabels = visibleEndLabels(data, visible),
            widestPrices = model.widestPrices,
            priceDecimals = data.priceDecimals,
        )
    }
}

/** 차트 위 선 색 범례(가운데 정렬). y축 끝값 라벨은 값만 쓰고 월물은 이 범례로 읽는다 */
@Composable
private fun Legend(model: ContractChartModel) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterHorizontally),
    ) {
        model.legend.forEach { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Box(Modifier.width(LEGEND_LINE_WIDTH).height(LEGEND_LINE_HEIGHT).background(item.color))
                Text(
                    buildAnnotatedString {
                        append(item.label)
                        // 대표월물 표식은 A 원자재 목록과 같은 색(선 색을 따르지 않는다)
                        if (item.isFront) withStyle(SpanStyle(color = AppColors.textSecondary)) { append(FRONT_MARK) }
                    },
                    style = legendText,
                )
            }
        }
    }
}

/**
 * 십자선 상세 박스: 날짜(오늘 잠정 값이면 표시), 그날 값이 있는 월물별 가격(선 색, 대표월물 ●은 A 목록 색),
 * 맨 아래 양끝 월물의 연환산 롤 수익률(값이 있는 월물이 둘 이상일 때만)
 */
@Composable
private fun CrosshairDetail(
    data: ContractsChart,
    model: ContractChartModel,
    index: Int,
) {
    val date = data.dates.getOrNull(index) ?: return
    val provisional = data.provisional && index == data.dates.size - 1
    val rollYield = endsRollYieldPct(data, index)
    DetailBox {
        DetailRow(date.toString(), if (provisional) stringResource(R.string.contracts_provisional) else null)
        data.contracts.forEachIndexed { i, c ->
            val price = c.prices.getOrNull(index) ?: return@forEachIndexed
            DetailRow(
                formatContractMonth(c.contractMonth),
                formatPrice(price, data.priceDecimals),
                color = model.lines[i].color,
                mark = if (c.isFront) FRONT_MARK else null,
            )
        }
        if (rollYield != null) {
            DetailRow(
                stringResource(R.string.contracts_roll_yield),
                stringResource(R.string.curve_per_year, formatChangePct(rollYield)),
            )
        }
    }
}
