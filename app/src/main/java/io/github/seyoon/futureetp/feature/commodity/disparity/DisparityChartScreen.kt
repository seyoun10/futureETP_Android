package io.github.seyoon.futureetp.feature.commodity.disparity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.api.model.Basis
import io.github.seyoon.futureetp.core.api.model.CommodityCode
import io.github.seyoon.futureetp.core.api.model.DisparityChart
import io.github.seyoon.futureetp.core.chart.CandleChart
import io.github.seyoon.futureetp.core.chart.CandleChartData
import io.github.seyoon.futureetp.core.chart.CandleChartText
import io.github.seyoon.futureetp.core.chart.ChartGesture
import io.github.seyoon.futureetp.core.chart.ChartSkeleton
import io.github.seyoon.futureetp.core.chart.DetailBox
import io.github.seyoon.futureetp.core.chart.DetailPair
import io.github.seyoon.futureetp.core.chart.DetailRow
import io.github.seyoon.futureetp.core.chart.ExtremeTagText
import io.github.seyoon.futureetp.core.chart.OlderDataIndicator
import io.github.seyoon.futureetp.core.chart.PeriodChips
import io.github.seyoon.futureetp.core.chart.nearestPeriod
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.LocalUpDownPalette
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.theme.changeColor
import io.github.seyoon.futureetp.core.theme.changePairColor
import io.github.seyoon.futureetp.core.ui.AutoRefreshEffect
import io.github.seyoon.futureetp.core.ui.ErrorView
import io.github.seyoon.futureetp.core.ui.QueryStateView
import io.github.seyoon.futureetp.core.ui.rememberRefreshHaptic
import io.github.seyoon.futureetp.core.util.formatChange
import io.github.seyoon.futureetp.core.util.formatChangePct
import io.github.seyoon.futureetp.core.util.formatPrice
import io.github.seyoon.futureetp.core.util.formatRareLevel

/** C-a 이격도차트 탭(screens.md C-a, D-086, D-087). 설정을 못 읽으면 C-a 조회를 시작할 수 없어 설정 오류를 보여 준다 */
@Composable
fun DisparityChartTab(
    code: CommodityCode,
    viewModel: DisparityChartViewModel,
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val chart by viewModel.chart.collectAsStateWithLifecycle()
    val model by viewModel.model.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    query?.let { AutoRefreshEffect(it) }

    val settingsError = settings.error
    if (settings.data == null && settingsError != null && !settings.isFetching) {
        ErrorView(settingsError, viewModel::retry)
        return
    }
    QueryStateView(chart, viewModel::retry, skeleton = { ChartSkeleton() }) { data ->
        val current = model
        if (current == null) {
            ChartSkeleton()
        } else {
            DisparityChartView(code, data, current, settings.data?.basis, viewModel)
        }
    }
    OlderFailedAlert(viewModel)
}

@Composable
private fun DisparityChartView(
    code: CommodityCode,
    data: DisparityChart,
    model: DisparityChartModel,
    requestedBasis: Basis?,
    viewModel: DisparityChartViewModel,
) {
    if (model.bars.isEmpty()) {
        Text(
            stringResource(R.string.disparity_no_data),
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
    val palette = LocalUpDownPalette.current
    val haptic = LocalHapticFeedback.current
    state.onSnap = { haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    // 받기 시작에 가벼운 햅틱(D-108)
    val olderHaptic = rememberRefreshHaptic()
    LaunchedEffect(loadingOlder) { if (loadingOlder) olderHaptic() }

    val chartData = rememberChartData(model, range, data.priceDecimals)

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            CandleChart(
                state = state,
                data = chartData,
                text = rememberChartText(),
                palette = palette,
                modifier = Modifier.fillMaxSize(),
                overlayTop = {
                    Column {
                        TodayLine(code, data, model, requestedBasis)
                        StatsLine(data, model, range)
                    }
                },
                onResetView = if (gesture != null) viewModel::resetView else null,
            ) { index -> CrosshairDetail(model, index, data) }
            if (loadingOlder) OlderDataIndicator()
        }
        PeriodChips(
            selected = if (gesture == ChartGesture.ZOOM) null else period,
            nearest =
                range?.takeIf { gesture == ChartGesture.ZOOM }?.let {
                    nearestPeriod(
                        it.last - it.first + 1,
                        model.bars.size,
                    )
                },
            onSelect = viewModel::selectPeriod,
        )
    }
}

/** y축 라벨·점선은 보이는 마지막 봉 값. 새로 조회해 봉이 줄었을 수 있어 봉 안으로 자른다 */
@Composable
private fun rememberChartData(
    model: DisparityChartModel,
    range: IntRange?,
    priceDecimals: Int,
): CandleChartData {
    val labelIndex = minOf(range?.last ?: Int.MAX_VALUE, model.bars.size - 1)
    return remember(model, labelIndex, priceDecimals) {
        CandleChartData(
            series = model.series,
            dates = model.dates,
            lines = model.lines.map { it.line },
            roll = model.roll,
            priceLabels = priceLabelsAt(model, labelIndex),
            guidePrice = model.bars[labelIndex].close,
            priceDecimals = priceDecimals,
        )
    }
}

@Composable
private fun rememberChartText(): CandleChartText {
    val months = stringArrayResource(R.array.chart_months).toList()
    val high = stringResource(R.string.chart_high_tag)
    val low = stringResource(R.string.chart_low_tag)
    return remember(months, high, low) {
        CandleChartText(
            months,
            ExtremeTagText(
                high = { price, pct, date -> high.format(price, pct, date) },
                low = { price, pct, date -> low.format(price, pct, date) },
            ),
        )
    }
}

/**
 * 십자선 상세 박스: 날짜·월물 구성, 시고저종, 전일 대비, 이격도, 이평선·rare-level 값(screens.md C-a 길게 누르기).
 * 전일 대비·이격도는 부호대로 등락 색, 선 값은 가격 높은 순으로 선 색이다
 */
@Composable
private fun CrosshairDetail(
    model: DisparityChartModel,
    index: Int,
    data: DisparityChart,
) {
    val bar = model.bars.getOrNull(index) ?: return
    val palette = LocalUpDownPalette.current
    val prev = model.bars.getOrNull(index - 1)
    val decimals = data.priceDecimals
    val current = holdingsText(bar, data.basis)
    // 대표월물 전환일 봉이면 새 월물명을 이어 쓴다(차트에는 세로 점선만 있다, D-103)
    val holdings = model.frontSwitchAt[index]?.let { next -> current?.let { "$it → $next" } } ?: current
    val lineValues =
        model.lines
            .mapNotNull { line ->
                line.line.values[index]
                    .takeIf { !it.isNaN() }
                    ?.let { line to it }
            }.sortedByDescending { it.second }
    DetailBox {
        DetailRow(bar.tradeDate.toString(), holdings)
        DetailPair(
            { DetailRow(stringResource(R.string.disparity_open), formatPrice(bar.open, decimals), modifier = it) },
            { DetailRow(stringResource(R.string.disparity_high), formatPrice(bar.high, decimals), modifier = it) },
        )
        DetailPair(
            { DetailRow(stringResource(R.string.disparity_close), formatPrice(bar.close, decimals), modifier = it) },
            { DetailRow(stringResource(R.string.disparity_low), formatPrice(bar.low, decimals), modifier = it) },
        )
        if (prev != null) {
            val change = bar.close - prev.close
            val pct = (bar.close / prev.close - 1) * PERCENT
            DetailRow(
                stringResource(R.string.disparity_prev_change),
                "${formatChange(change, decimals)} (${formatChangePct(pct)})",
                color = changePairColor(change, pct, decimals, palette),
            )
        }
        bar.disparity?.let {
            DetailRow(
                stringResource(R.string.disparity_label),
                formatDisparity(it),
                color = changeColor(it, palette, DISPARITY_DECIMALS),
            )
        }
        lineValues.forEach { (line, price) ->
            val label =
                when (val l = line.label) {
                    LineLabel.Ma -> stringResource(R.string.disparity_ma, data.maPeriod.days)
                    is LineLabel.Band -> stringResource(l.direction.tailRes(), formatRareLevel(l.level))
                }
            DetailRow(label, formatPrice(price, decimals), color = line.line.color)
        }
    }
}

/** 이전 3년 받기 실패·시간 초과(D-139) */
@Composable
private fun OlderFailedAlert(viewModel: DisparityChartViewModel) {
    val failed by viewModel.olderFailed.collectAsStateWithLifecycle()
    if (!failed) return
    AlertDialog(
        onDismissRequest = viewModel::dismissOlderFailed,
        confirmButton = {
            TextButton(onClick = viewModel::dismissOlderFailed) {
                Text(stringResource(R.string.common_confirm), color = AppColors.text)
            }
        },
        title = { Text(stringResource(R.string.chart_older_failed_title)) },
        text = { Text(stringResource(R.string.chart_older_failed_message)) },
        containerColor = AppColors.surface,
        titleContentColor = AppColors.text,
        textContentColor = AppColors.textSecondary,
    )
}
