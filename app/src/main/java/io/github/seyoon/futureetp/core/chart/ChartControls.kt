package io.github.seyoon.futureetp.core.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.ChartColors
import io.github.seyoon.futureetp.core.theme.FontSize
import io.github.seyoon.futureetp.core.theme.Radius
import io.github.seyoon.futureetp.core.theme.Size
import io.github.seyoon.futureetp.core.theme.Spacing
import io.github.seyoon.futureetp.core.ui.CenterSpinner
import io.github.seyoon.futureetp.core.ui.isLandscape
import io.github.seyoon.futureetp.core.ui.rememberTapHaptic

// 차트 탭 공용 조각(C-a·C-b·C-c): 상세 박스, 기간 칩, 스켈레톤, 과거 데이터 로딩 표시

/** 숫자 열이 흔들리지 않게 고정 폭 숫자 */
private val detailText = TextStyle(color = AppColors.text, fontSize = FontSize.caption, fontFeatureSettings = "tnum")

/** 십자선·툴팁 상세 박스(RN `DetailBox`). 너비는 가장 긴 줄에 맞춘다 */
@Composable
fun DetailBox(content: @Composable () -> Unit) {
    Column(
        Modifier
            .width(IntrinsicSize.Max)
            .background(AppColors.surface, RoundedCornerShape(Spacing.xs))
            .padding(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) { content() }
}

/**
 * 상세 박스 한 줄: 이름은 왼쪽, 값은 오른쪽 정렬. 둘 사이는 최소 [Spacing.md].
 * [mark]는 이름 뒤 표식(C-c 대표월물 ●)으로, 줄 색을 따르지 않고 A 원자재 목록과 같은 색이다
 */
@Composable
fun DetailRow(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    color: Color = AppColors.text,
    mark: String? = null,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            buildAnnotatedString {
                append(label)
                if (mark != null) withStyle(SpanStyle(color = AppColors.textSecondary)) { append(mark) }
            },
            style = detailText.copy(color = color),
        )
        if (value != null) {
            Spacer(Modifier.width(Spacing.md))
            Text(value, style = detailText.copy(color = color))
        }
    }
}

/** 두 칸 줄(C-a 시·고, 종·저). 칸마다 이름 왼쪽·값 오른쪽 */
@Composable
fun DetailPair(
    left: @Composable (Modifier) -> Unit,
    right: @Composable (Modifier) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        left(Modifier.weight(1f))
        right(Modifier.weight(1f))
    }
}

/**
 * C-a·C-c 기간 칩 한 줄(RN `PeriodChips`, screens.md C-a 기간과 제스처). 칩이 줄 너비를 똑같이 나눠 스크롤 없이 다 보인다.
 * [selected]는 제스처로 범위를 바꿨으면 null, [nearest]는 핀치 뒤 보이는 범위와 가장 가까운 기간(테두리).
 * 가로 모드에서는 숨긴다(기간은 [⟲]로 세로로 돌아가서 고른다, D-103)
 */
@Composable
fun PeriodChips(
    selected: ChartPeriod?,
    nearest: ChartPeriod?,
    onSelect: (ChartPeriod) -> Unit,
) {
    if (isLandscape()) return
    val haptic = rememberTapHaptic()
    val label = stringResource(R.string.chart_periods_label)
    Row(
        Modifier
            .fillMaxWidth()
            .height(Size.touchTarget)
            .padding(horizontal = Spacing.xs)
            .semantics { contentDescription = label }
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChartPeriod.entries.forEach { period ->
            val isSelected = period == selected
            val shape = RoundedCornerShape(Radius.md)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (isSelected) Modifier.background(AppColors.surfaceSelected, shape) else Modifier)
                    .then(
                        if (!isSelected &&
                            period == nearest
                        ) {
                            Modifier.border(1.dp, AppColors.surfaceSelected, shape)
                        } else {
                            Modifier
                        },
                    ).selectable(isSelected, role = Role.RadioButton) {
                        if (!isSelected) haptic()
                        onSelect(period)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    period.label,
                    color = if (isSelected) AppColors.text else AppColors.textSecondary,
                    fontSize = FontSize.body,
                    fontWeight = if (isSelected) FontWeight.SemiBold else null,
                )
            }
        }
    }
}

private const val SKELETON_GRID_LINES = 5
private const val SKELETON_CHIPS = 6

/**
 * 차트 탭 첫 조회 중 화면(RN `ChartSkeleton`). 차트 격자와 기간 칩 자리를 그리고 차트 자리 가운데에 스피너를 겹친다.
 * 가로 모드에서는 칩 자리를 그리지 않는다(D-103)
 */
@Composable
fun ChartSkeleton(modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.common_loading)
    Column(
        modifier
            .fillMaxSize()
            .background(AppColors.background)
            .semantics(mergeDescendants = true) {
                contentDescription = loading
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
                repeat(SKELETON_GRID_LINES) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ChartColors.grid))
                }
            }
            CenterSpinner()
        }
        if (!isLandscape()) SkeletonChips()
    }
}

@Composable
private fun SkeletonChips() {
    Row(
        Modifier.fillMaxWidth().height(Size.touchTarget),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(SKELETON_CHIPS) {
            Box(Modifier.size(40.dp, 24.dp).background(AppColors.surface, RoundedCornerShape(Spacing.xs)))
        }
    }
}

/** 이전 3년을 받아 붙일 때까지 차트 왼쪽 가운데에 띄우는 로딩 표시(RN `OlderDataIndicator`, D-104) */
@Composable
fun OlderDataIndicator(modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.common_loading)
    Box(modifier.fillMaxSize().padding(start = Spacing.lg), contentAlignment = Alignment.CenterStart) {
        Box(
            Modifier
                .background(AppColors.overlay, RoundedCornerShape(Spacing.lg))
                .padding(Spacing.sm)
                .semantics {
                    contentDescription = loading
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                },
        ) {
            CircularProgressIndicator(Modifier.size(24.dp), color = AppColors.text, strokeWidth = 2.dp)
        }
    }
}

/** 이전 3년 받기 실패·시간 초과 공통 Alert(D-139). [확인]은 닫기만 한다 */
@Composable
fun OlderFailedAlert(
    failed: Boolean,
    onDismiss: () -> Unit,
) {
    if (!failed) return
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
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
