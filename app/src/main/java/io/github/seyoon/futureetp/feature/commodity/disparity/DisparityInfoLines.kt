package io.github.seyoon.futureetp.feature.commodity.disparity

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.api.model.Basis
import io.github.seyoon.futureetp.core.api.model.CommodityCode
import io.github.seyoon.futureetp.core.api.model.Direction
import io.github.seyoon.futureetp.core.api.model.DisparityChart
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.util.formatChange
import io.github.seyoon.futureetp.core.util.formatChangePct
import io.github.seyoon.futureetp.core.util.formatContractMonth
import io.github.seyoon.futureetp.core.util.formatPrice

// C-a 차트 위 정보 줄 두 줄(screens.md C-a 상단 첫 줄·둘째 줄)

internal const val DISPARITY_DECIMALS = 1
internal const val PERCENT = 100.0

internal fun formatDisparity(value: Double) = "${formatChange(value, DISPARITY_DECIMALS)}%"

@StringRes
internal fun Basis.nameRes(): Int =
    when (this) {
        Basis.FRONT -> R.string.settings_basis_front
        Basis.KR -> R.string.settings_basis_kr
        Basis.US -> R.string.settings_basis_us
    }

@StringRes
internal fun Direction.tailRes(): Int =
    when (this) {
        Direction.UP -> R.string.disparity_tail_up
        Direction.DOWN -> R.string.disparity_tail_down
    }

private val lineText = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs)

/** 상단 첫 줄: 기준값 · 오늘 시고저종. 기준값을 누르면 안내가 열린다(screens.md C-a 상단 첫 줄) */
@Composable
internal fun TodayLine(
    code: CommodityCode,
    data: DisparityChart,
    model: DisparityChartModel,
    requestedBasis: Basis?,
) {
    var hintOpen by rememberSaveable { mutableStateOf(false) }
    var height by remember { mutableIntStateOf(0) }
    val today = model.bars.last()
    val basisName = stringResource(data.basis.nameRes())
    val front = today.holdings.firstOrNull()?.contractMonth
    val basisLabel =
        when {
            data.basis == Basis.FRONT && front != null ->
                "${if (data.fallback) {
                    stringResource(
                        R.string.disparity_basis_fallback,
                        basisName,
                    )
                } else {
                    basisName
                }} ${formatContractMonth(front)}"
            data.fallback -> stringResource(R.string.disparity_basis_fallback, basisName)
            data.basis != Basis.FRONT && today.inRoll -> stringResource(R.string.disparity_basis_in_roll, basisName)
            else -> basisName
        }
    val text =
        buildAnnotatedString {
            withLink(
                LinkAnnotation.Clickable(
                    "basis",
                    TextLinkStyles(
                        SpanStyle(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
                    ),
                ) { hintOpen = !hintOpen },
            ) { append(basisLabel) }
            append(" · ")
            append(ohlcText(today, data.priceDecimals))
        }
    Box {
        Text(
            text,
            lineText.onSizeChanged { height = it.height },
            color = AppColors.text,
            fontSize = FontSize.caption,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (hintOpen) {
            Popup(offset = IntOffset(0, height), onDismissRequest = { hintOpen = false }) {
                BasisHint(hints(code, data.basis, data.fallback, requestedBasis, basisName)) { hintOpen = false }
            }
        }
    }
}

@Composable
private fun hints(
    code: CommodityCode,
    basis: Basis,
    fallback: Boolean,
    requestedBasis: Basis?,
    basisName: String,
): List<String> =
    buildList {
        add(
            if (basis == Basis.FRONT) {
                stringResource(R.string.disparity_hint_front)
            } else {
                stringResource(R.string.disparity_hint_adjusted, basisName)
            },
        )
        if (fallback && requestedBasis != null && requestedBasis != Basis.FRONT) {
            add(stringResource(R.string.disparity_hint_fallback, stringResource(requestedBasis.nameRes())))
        }
        // 금·은은 미국형과 한국형이 같은 지수다(D-014)
        if (basis == Basis.US && (code == CommodityCode.GC || code == CommodityCode.SI)) {
            add(stringResource(R.string.disparity_hint_same_as_kr))
        }
    }

@Composable
private fun BasisHint(
    hints: List<String>,
    onClose: () -> Unit,
) {
    Column(
        Modifier
            .padding(horizontal = Spacing.lg)
            .background(AppColors.surface, RoundedCornerShape(Spacing.sm))
            .clickable(onClick = onClose)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        hints.forEach { Text(it, color = AppColors.text, fontSize = FontSize.caption) }
    }
}

@Composable
private fun ohlcText(
    bar: ChartBar,
    decimals: Int,
): String =
    listOf(
        R.string.disparity_open to bar.open,
        R.string.disparity_high to bar.high,
        R.string.disparity_low to bar.low,
        R.string.disparity_close to bar.close,
    ).map { (label, value) -> stringResource(label) + formatPrice(value, decimals) }
        .joinToString(" ")

/** 상단 둘째 줄: 이격도(꼬리 백분위) · 저점대비 · 고점대비. LC·HC는 보이는 봉 기준이다 */
@Composable
internal fun StatsLine(
    data: DisparityChart,
    model: DisparityChartModel,
    range: IntRange?,
) {
    val today = model.bars.last()
    // 새로 조회해 봉이 줄었을 수 있어 범위를 봉 안으로 자른다
    val stats = range?.let { visibleStats(model.bars, it.first..minOf(it.last, model.bars.size - 1)) }
    val items =
        buildList {
            today.disparity?.let { d ->
                val tail =
                    data.currentTail
                        ?.let {
                            " (${stringResource(
                                it.side.tailRes(),
                                formatTailPct(it.pct),
                            )})"
                        }.orEmpty()
                add(stringResource(R.string.disparity_disparity, formatDisparity(d)) + tail)
            }
            if (stats != null) {
                add(stringResource(R.string.disparity_from_low, formatChangePct(stats.fromLowPct)))
                add(stringResource(R.string.disparity_from_high, formatChangePct(stats.fromHighPct)))
            }
        }
    Text(
        items.joinToString(" · "),
        lineText,
        color = AppColors.text,
        fontSize = FontSize.caption,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
