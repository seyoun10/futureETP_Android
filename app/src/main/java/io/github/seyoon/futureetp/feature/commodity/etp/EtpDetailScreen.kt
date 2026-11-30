package io.github.seyoon.futureetp.feature.commodity.etp

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.api.model.EtpDetail
import io.github.seyoon.futureetp.core.api.model.EtpSeries
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.Size
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.ui.QueryStateView
import io.github.seyoon.futureetp.core.ui.ScreenHeader
import io.github.seyoon.futureetp.core.ui.nameRes
import io.github.seyoon.futureetp.core.util.formatLocalDateTime

private val LABEL_WIDTH = 88.dp

/** C-d-a ETP 상세(탭 밖 스택, D-047, RN `EtpDetailScreen`). 값은 자동 수집 정보라 원문 언어 그대로 보여 준다 */
@Composable
fun EtpDetailRoute(
    viewModel: EtpDetailViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.query.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(AppColors.background)) {
        ScreenHeader(state.data?.name ?: stringResource(R.string.etp_detail_title), onBack = onBack)
        QueryStateView(state, viewModel::retry) { EtpFields(it) }
    }
}

@Composable
private fun EtpFields(etp: EtpDetail) {
    val noValue = stringResource(R.string.etp_no_value)
    val issuerUrl = etp.issuerUrl?.takeIf(::isWebUrl)
    val uriHandler = LocalUriHandler.current
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Field(R.string.etp_commodity, stringResource(etp.commodityCode.nameRes))
        Field(R.string.etp_market, etp.market.name)
        Field(R.string.etp_type, etp.type.name)
        Field(R.string.etp_leverage, leverageLabel(etp.leverage))
        Field(R.string.etp_fx_hedge, stringResource(etp.fxHedge.labelRes()))
        Field(R.string.etp_issuer, etp.issuer ?: noValue)
        Field(R.string.etp_underlying_index, etp.underlyingIndex ?: noValue)
        Field(
            R.string.etp_expense_ratio,
            etp.expenseRatio?.let {
                stringResource(
                    R.string.etp_expense_ratio_value,
                    formatPlainNumber(it),
                )
            } ?: noValue,
        )
        Field(R.string.etp_listed_date, etp.listedDate?.toString() ?: noValue)
        Field(
            R.string.etp_ticker,
            if (etp.series.isEmpty()) noValue else etp.series.map { seriesLine(it) }.joinToString("\n"),
        )
        if (issuerUrl != null) {
            Text(
                stringResource(R.string.etp_open_issuer),
                modifier =
                    Modifier
                        .padding(top = Spacing.md)
                        .clip(RoundedCornerShape(Spacing.sm))
                        .background(AppColors.surface)
                        .clickable(role = Role.Button) { uriHandler.openUri(issuerUrl) }
                        .heightIn(min = Size.touchTarget)
                        .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                color = AppColors.text,
                fontSize = FontSize.body,
            )
        }
        Note(stringResource(R.string.etp_source_note))
        Note(stringResource(R.string.freshness_as_of, formatLocalDateTime(etp.collectedAt)))
    }
}

/** ETN 후속 시리즈는 줄마다 `B 시리즈 · 530031 · 만기 2031-03-15`(screens.md C-d-a). ETF는 종목코드만 */
@Composable
private fun seriesLine(series: EtpSeries): String =
    listOfNotNull(
        series.seriesCode?.let { stringResource(R.string.etp_series_code, it) },
        series.ticker,
        series.maturityDate?.let { stringResource(R.string.etp_maturity, it.toString()) },
    ).joinToString(" · ")

@Composable
private fun Field(
    label: Int,
    value: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.Top) {
        Text(
            stringResource(label),
            Modifier.width(LABEL_WIDTH),
            color = AppColors.textSecondary,
            fontSize = FontSize.body,
        )
        Text(value, Modifier.weight(1f), color = AppColors.text, fontSize = FontSize.body)
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = AppColors.textSecondary, fontSize = FontSize.caption)
}
