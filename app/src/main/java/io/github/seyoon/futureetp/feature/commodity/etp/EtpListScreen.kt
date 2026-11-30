package io.github.seyoon.futureetp.feature.commodity.etp

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.api.model.EtpMarket
import io.github.seyoon.futureetp.core.api.model.EtpSummary
import io.github.seyoon.futureetp.core.api.model.EtpType
import io.github.seyoon.futureetp.core.api.model.FxHedge
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.ui.QueryStateView
import io.github.seyoon.futureetp.core.ui.SegmentOption
import io.github.seyoon.futureetp.core.ui.SegmentedControl
import io.github.seyoon.futureetp.core.ui.rememberTapHaptic
import io.github.seyoon.futureetp.core.util.AmountScheme
import io.github.seyoon.futureetp.core.util.compactAmount

/** 배수 선택지가 이보다 많으면 이름을 위에 두고 전체 폭을 쓴다 */
private const val INLINE_LEVERAGE_OPTIONS = 4

@StringRes
fun FxHedge.labelRes(): Int =
    when (this) {
        FxHedge.HEDGED -> R.string.etp_fx_hedged
        FxHedge.UNHEDGED -> R.string.etp_fx_unhedged
        FxHedge.NA -> R.string.etp_fx_na
    }

@StringRes
private fun EtpSort.labelRes(): Int =
    when (this) {
        EtpSort.DEFAULT -> R.string.etp_sort_default
        EtpSort.AUM -> R.string.etp_sort_aum
        EtpSort.TRADING_VALUE -> R.string.etp_sort_trading_value
    }

@Composable
fun leverageLabel(leverage: Double): String = stringResource(R.string.etp_leverage_value, formatPlainNumber(leverage))

/**
 * C-d ETP 목록 탭(screens.md C-d, RN `EtpListScreen`). 필터·정렬은 받은 목록 안에서 하고 기억하지 않는다(D-017).
 * 수집 시각은 다른 탭의 기준 시각 줄 자리(tab-bar 아래)에 보인다(C 화면이 그린다)
 */
@Composable
fun EtpListTab(
    viewModel: EtpListViewModel,
    onOpenEtp: (String) -> Unit,
) {
    val state by viewModel.query.state.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    QueryStateView(state, viewModel::retry) { data ->
        if (data.etps.isEmpty()) {
            Message(stringResource(R.string.etp_empty))
        } else {
            EtpList(data.etps, filters, viewModel::setFilters, sort, viewModel::setSort, onOpenEtp)
        }
    }
}

@Composable
private fun EtpList(
    etps: List<EtpSummary>,
    filters: EtpFilters,
    onFiltersChange: (EtpFilters) -> Unit,
    sort: EtpSort,
    onSortChange: (EtpSort) -> Unit,
    onOpenEtp: (String) -> Unit,
) {
    val rows = remember(etps, filters, sort) { sortEtps(filterEtps(etps, filters), sort) }
    LazyColumn(Modifier.fillMaxSize().background(AppColors.background).testTag("etp-list")) {
        item(key = "filters") { Filters(etps, filters, onFiltersChange, sort, onSortChange) }
        if (rows.isEmpty()) {
            item(key = "no-match") { Message(stringResource(R.string.etp_no_match)) }
        }
        items(rows, key = { it.id }) { EtpRow(it, sort) { onOpenEtp(it.id) } }
    }
}

@Composable
private fun Filters(
    etps: List<EtpSummary>,
    filters: EtpFilters,
    onChange: (EtpFilters) -> Unit,
    sort: EtpSort,
    onSortChange: (EtpSort) -> Unit,
) {
    val all = stringResource(R.string.etp_all)
    val leverages = leverageOptions(etps)
    Column {
        SegmentedControl(
            stringResource(R.string.etp_market),
            listOf(SegmentOption<EtpMarket?>(null, all)) + EtpMarket.entries.map { SegmentOption(it, it.name) },
            filters.market,
            { onChange(filters.copy(market = it)) },
        )
        SegmentedControl(
            stringResource(R.string.etp_type),
            listOf(SegmentOption<EtpType?>(null, all)) + EtpType.entries.map { SegmentOption(it, it.name) },
            filters.type,
            { onChange(filters.copy(type = it)) },
        )
        SegmentedControl(
            stringResource(R.string.etp_leverage),
            listOf(SegmentOption<Double?>(null, all)) + leverages.map { SegmentOption(it, leverageLabel(it)) },
            filters.leverage,
            { onChange(filters.copy(leverage = it)) },
            stacked = leverages.size > INLINE_LEVERAGE_OPTIONS,
        )
        SegmentedControl(
            stringResource(R.string.etp_fx_hedge),
            listOf(SegmentOption<FxHedge?>(null, all)) +
                FxHedge.entries.map { SegmentOption(it, stringResource(it.labelRes())) },
            filters.fxHedge,
            { onChange(filters.copy(fxHedge = it)) },
            stacked = true,
        )
        SegmentedControl(
            stringResource(R.string.etp_sort),
            EtpSort.entries.map { SegmentOption(it, stringResource(it.labelRes())) },
            sort,
            onSortChange,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.separator))
    }
}

/** 행 둘째 줄: `KRX · ETF · 1x · 환헤지`, 정렬을 고르면 끝에 `순자산 1,234억 원` */
@Composable
private fun EtpRow(
    etp: EtpSummary,
    sort: EtpSort,
    onClick: () -> Unit,
) {
    val haptic = rememberTapHaptic()
    val attrs =
        listOfNotNull(
            etp.market.name,
            etp.type.name,
            leverageLabel(etp.leverage),
            stringResource(etp.fxHedge.labelRes()),
            if (sort == EtpSort.DEFAULT) null else sortValueText(etp, sort),
        )
    Column(
        Modifier.clickable(role = Role.Button) {
            haptic()
            onClick()
        },
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    etpTitle(etp),
                    color = AppColors.text,
                    fontSize = FontSize.body,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    attrs.joinToString(" · "),
                    color = AppColors.textSecondary,
                    fontSize = FontSize.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = AppColors.textSecondary,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(AppColors.separator))
    }
}

@Composable
private fun sortValueText(
    etp: EtpSummary,
    sort: EtpSort,
): String {
    val value = sortValue(etp, sort)
    val amount =
        if (value == null) {
            stringResource(R.string.etp_no_value)
        } else {
            // 달러는 언어와 상관없이 si
            val krwScheme = if (stringResource(R.string.etp_krw_scheme) == "si") AmountScheme.SI else AmountScheme.EOK
            val scheme = if (etp.market == EtpMarket.US) AmountScheme.SI else krwScheme
            val format = if (etp.market == EtpMarket.US) R.string.etp_amount_us else R.string.etp_amount_krx
            stringResource(format, compactAmount(value, scheme))
        }
    return stringResource(R.string.etp_sort_value, stringResource(sort.labelRes()), amount)
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(Spacing.xl),
        color = AppColors.textSecondary,
        fontSize = FontSize.body,
        textAlign = TextAlign.Center,
    )
}
