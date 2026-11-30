package io.github.seyoon.futureetp.feature.commodity.curve

import android.app.DatePickerDialog
import android.content.Context
import android.content.DialogInterface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.api.model.Curve
import io.github.seyoon.futureetp.core.chart.ChartSkeleton
import io.github.seyoon.futureetp.core.chart.CurveChart
import io.github.seyoon.futureetp.core.chart.DetailBox
import io.github.seyoon.futureetp.core.chart.DetailRow
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.LocalUpDownPalette
import io.github.seyoon.futureetp.core.theme.Size
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.ui.AutoRefreshEffect
import io.github.seyoon.futureetp.core.ui.QueryStateView
import io.github.seyoon.futureetp.core.ui.isLandscape
import io.github.seyoon.futureetp.core.util.formatContractMonth
import io.github.seyoon.futureetp.core.util.formatPrice
import java.time.LocalDate
import java.time.ZoneId

/** 범례 줄 앞 선 견본 길이(RN `LEGEND_LINE_WIDTH`). 점선도 실선과 길이가 같다(D-118) */
private val LEGEND_LINE_WIDTH = 18.dp
private val LEGEND_LINE_HEIGHT = 1.dp

/** 비교일 점선 마디(RN `CURVE_DASH`) */
private val DASH_ON = 3.dp
private val DASH_OFF = 2.dp

private const val DISABLED_ALPHA = 0.4f

private val legendText = TextStyle(color = AppColors.text, fontSize = FontSize.caption, fontFeatureSettings = "tnum")

/** C-b 월물커브 탭(screens.md C-b, D-090, D-114~D-123) */
@Composable
fun CurveTab(viewModel: CurveViewModel) {
    val chart by viewModel.chart.collectAsStateWithLifecycle()
    AutoRefreshEffect(viewModel.query)
    QueryStateView(chart, viewModel::retry, skeleton = { ChartSkeleton() }) { data -> CurveView(data, viewModel) }
}

@Composable
private fun CurveView(
    data: Curve,
    viewModel: CurveViewModel,
) {
    val movedTo by viewModel.movedTo.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val confirm = stringResource(R.string.common_confirm)
    val cancel = stringResource(R.string.common_cancel)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = Spacing.sm)) {
            if (data.points.isEmpty()) {
                Text(
                    stringResource(R.string.curve_no_data),
                    Modifier.fillMaxWidth().padding(Spacing.lg),
                    color = AppColors.text,
                    fontSize = FontSize.body,
                    textAlign = TextAlign.Center,
                )
            } else {
                CurveChartView(data, movedTo, viewModel)
            }
        }
        // 가로 모드에서는 기준일 버튼 줄을 숨긴다(D-103)
        if (!isLandscape()) {
            BaseDateControls(
                data,
                onPrev = data.prevBaseDate?.let { { viewModel.stepBack() } },
                onNext = data.nextBaseDate?.let { { viewModel.stepForward() } },
                onPick = { openBaseDatePicker(context, data, confirm, cancel, viewModel::pickBaseDate) },
            )
        }
    }
}

@Composable
private fun CurveChartView(
    data: Curve,
    movedTo: LocalDate?,
    viewModel: CurveViewModel,
) {
    val chartData = remember(data) { curveChartData(data) }
    val months = stringArrayResource(R.array.chart_months).toList()
    val currentDate = data.freshness.tradeDate
    CurveChart(
        data = chartData,
        monthNames = months,
        palette = LocalUpDownPalette.current,
        modifier = Modifier.fillMaxSize(),
        overlayTop = { TopLine(data) },
        floating = movedTo?.let { { MovedNotice(it, currentDate) } },
        // 기준일을 과거로 옮겼을 때만 C-a·C-c 같은 되돌리기 버튼(D-115)
        onResetView = if (data.baseDate == data.maxBaseDate) null else viewModel::resetBaseDate,
        resetLabel = stringResource(R.string.curve_reset),
    ) { index -> CurveDetail(data, index) }
}

/** 범례(`── 10/21   ╌╌ 10/22`, D-115)와 롤 수익률(비교일 커브 값만, D-119)을 한 줄에 둔다. 좁으면 다음 줄로 넘긴다 */
@Composable
private fun TopLine(data: Curve) {
    val currentDate = data.freshness.tradeDate
    val rollValue =
        data.current?.let { stringResource(R.string.curve_per_year, formatCurvePct(it.rollYieldPct)) }
            ?: stringResource(R.string.curve_unavailable)
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            LegendItem(ChartColors.curveBase, dashed = false, formatLegendDate(data.baseDate, currentDate))
            LegendItem(ChartColors.curveCurrent, dashed = true, formatLegendDate(data.compareDate, currentDate))
        }
        Text(stringResource(R.string.curve_roll_yield, rollValue), style = legendText, maxLines = 1)
    }
}

@Composable
private fun LegendItem(
    color: Color,
    dashed: Boolean,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        LegendLine(color, dashed)
        Text(label, style = legendText)
    }
}

/** 범례 선 견본. 점선 마디는 차트 점선과 같은 길이로 양끝을 맞춰 실선과 길이가 같다(RN `LegendLine`) */
@Composable
private fun LegendLine(
    color: Color,
    dashed: Boolean,
) {
    Canvas(Modifier.size(LEGEND_LINE_WIDTH, LEGEND_LINE_HEIGHT)) {
        val y = size.height / 2
        val effect =
            if (dashed) {
                val on = DASH_ON.toPx()
                val off = DASH_OFF.toPx()
                val count = maxOf(1, ((size.width + off) / (on + off)).toInt())
                // 마디 사이 빈칸을 늘려 마지막 마디가 오른쪽 끝에 닿게 한다
                val gap = if (count > 1) (size.width - on * count) / (count - 1) else off
                PathEffect.dashPathEffect(floatArrayOf(on, gap))
            } else {
                null
            }
        drawLine(color, Offset(0f, y), Offset(size.width, y), size.height, pathEffect = effect)
    }
}

/** 휴장일이라 옮긴 기준일 안내(`휴장일이라 10/16(금)로 옮겼습니다`). x축 라벨 위 가운데에 잠깐 띄운다 */
@Composable
private fun MovedNotice(
    date: LocalDate,
    currentDate: LocalDate,
) {
    val locale = LocalConfiguration.current.locales[0]
    Text(
        stringResource(R.string.curve_moved, formatLegendDate(date, currentDate), formatWeekday(date, locale)),
        Modifier
            .background(AppColors.surface, RoundedCornerShape(Spacing.xs))
            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
        color = AppColors.text,
        fontSize = FontSize.caption,
    )
}

/**
 * 상세 박스: 월물 / 기준일 값 / 비교일 값 / 변화율. 값 항목은 범례와 같은 날짜다(D-116). 그 커브에 없는 값은 줄을 뺀다
 */
@Composable
private fun CurveDetail(
    data: Curve,
    index: Int,
) {
    val point = data.points.getOrNull(index) ?: return
    val currentDate = data.freshness.tradeDate
    val price = { v: Double -> formatPrice(v, data.priceDecimals) }
    DetailBox {
        DetailRow(formatContractMonth(point.contractMonth), null)
        point.basePrice?.let { DetailRow(formatLegendDate(data.baseDate, currentDate), price(it)) }
        point.currentPrice?.let { DetailRow(formatLegendDate(data.compareDate, currentDate), price(it)) }
        point.changePct?.let { DetailRow(stringResource(R.string.curve_tooltip_change), formatCurvePct(it)) }
    }
}

/**
 * `[-] [2026/10/21] [+]`(screens.md C-b 버튼). 범위 끝이면 해당 버튼을 비활성화한다([onPrev]·[onNext]가 null).
 * C-a·C-c 기간 칩 줄과 같은 높이라 차트·[↻] 위치를 세 탭이 맞춘다
 */
@Composable
private fun BaseDateControls(
    data: Curve,
    onPrev: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onPick: () -> Unit,
) {
    val pickLabel = stringResource(R.string.curve_pick_title)
    Row(
        Modifier.fillMaxWidth().height(Size.touchTarget).padding(horizontal = Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepButton(R.drawable.ic_chevron_left, stringResource(R.string.curve_prev), onPrev)
        Box(
            Modifier
                .heightIn(min = Size.touchTarget)
                .clip(RoundedCornerShape(Spacing.sm))
                .background(AppColors.surface)
                .clickable(onClickLabel = pickLabel, role = Role.Button, onClick = onPick)
                .padding(horizontal = Spacing.md),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                formatFullDate(data.baseDate),
                color = AppColors.text,
                fontSize = FontSize.body,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }
        StepButton(R.drawable.ic_chevron_right, stringResource(R.string.curve_next), onNext)
    }
}

@Composable
private fun StepButton(
    icon: Int,
    label: String,
    onClick: (() -> Unit)?,
) {
    val enabled = onClick != null
    Box(
        Modifier
            .widthIn(min = Size.touchTarget)
            .heightIn(min = Size.touchTarget)
            .clip(RoundedCornerShape(Spacing.sm))
            .background(AppColors.surface)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clickable(enabled = enabled, role = Role.Button) { onClick?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = label,
            tint = if (enabled) AppColors.text else AppColors.textSecondary,
        )
    }
}

/**
 * 기준일 선택(screens.md C-b 기준일 선택 시트, D-091). Android는 년·월·일 spinner OS 다이얼로그라 범위 문구가 없다.
 * 범위 밖 날짜는 피커가 막고, 휴장일은 서버가 가까운 거래일로 옮긴다(D-090). 취소·바깥 누름은 바꾸지 않는다
 */
private fun openBaseDatePicker(
    context: Context,
    data: Curve,
    confirm: String,
    cancel: String,
    onPick: (LocalDate) -> Unit,
) {
    val value = data.baseDate
    val dialog =
        DatePickerDialog(
            context,
            R.style.Theme_FutureEtp_DatePickerDialog,
            { _, year, month, day -> onPick(LocalDate.of(year, month + 1, day)) },
            value.year,
            value.monthValue - 1,
            value.dayOfMonth,
        )
    // 피커는 기기 시간대 시각을 쓴다. 날짜만 오가므로 기기 시간대 자정으로 바꾼다
    val zone = ZoneId.systemDefault()
    dialog.datePicker.minDate =
        data.minBaseDate
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    dialog.datePicker.maxDate =
        data.maxBaseDate
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    dialog.setButton(DialogInterface.BUTTON_POSITIVE, confirm, dialog)
    dialog.setButton(DialogInterface.BUTTON_NEGATIVE, cancel, dialog)
    dialog.show()
}
