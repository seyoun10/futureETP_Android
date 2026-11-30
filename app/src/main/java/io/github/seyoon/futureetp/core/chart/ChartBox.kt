package io.github.seyoon.futureetp.core.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.seyoon.futureetp.R
import io.github.seyoon.futureetp.core.theme.AppColors
import io.github.seyoon.futureetp.core.theme.Spacing

// C-a·C-c 차트 틀(RN `ChartOverlay`·`ChartResetButton`·`useDetailPlacement`): 캔버스 위 정보 줄, [↻], 상세 박스

/** 가이드 점선(십자선·현재가·대표월물 전환일)의 선·빈칸 길이(RN `GUIDE_DASH`) */
private val GUIDE_DASH = 2.dp

/** 이웃 월 라벨 사이 최소 여백(RN `TICK_GAP`) */
internal val TICK_GAP = 8.dp

private val RESET_SIZE = 40.dp

internal fun DrawScope.guideDash(): PathEffect =
    PathEffect.dashPathEffect(floatArrayOf(GUIDE_DASH.toPx(), GUIDE_DASH.toPx()))

/**
 * 차트 캔버스([canvas])에 겹치는 것들.
 * - [overlayTop]: 차트 안 위쪽에 겹치는 정보 줄(반투명 배경). y 맞춤은 그 아래에 봉·선을 넣는다. 높이는 [canvas]에 넘긴다
 * - [onResetView]: 있으면 x축 라벨 위 가운데에 [↻]을 띄운다. 누르면 십자선을 지우고 부른다
 * - [detail]: 십자선 상세 박스 내용. [marksAt]이 알리는 봉·선을 가장 적게 가리는 귀퉁이에 둔다
 */
@Suppress("LongParameterList")
@Composable
internal fun ChartBox(
    state: ChartViewportState,
    geometry: ChartGeometry,
    count: Int,
    modifier: Modifier,
    overlayTop: (@Composable () -> Unit)?,
    onResetView: (() -> Unit)?,
    marksAt: (frame: ChartFrame, index: Int, visit: (Float, Float) -> Unit) -> Unit,
    canvas: @Composable (dataTop: () -> Float) -> Unit,
    detail: @Composable (Int) -> Unit,
) {
    var dataTop by remember { mutableFloatStateOf(0f) }
    Box(modifier) {
        canvas { dataTop }
        overlayTop?.let { content ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(AppColors.overlay)
                    .onSizeChanged { dataTop = it.height.toFloat() },
            ) { content() }
        }
        onResetView?.let { reset ->
            ChartResetButton(
                stringResource(R.string.chart_reset_view),
                Modifier.align(Alignment.BottomCenter).padding(bottom = X_LABEL_HEIGHT + Spacing.sm),
            ) {
                state.hideCrosshair()
                reset()
            }
        }
        state.crosshair?.let { index ->
            if (index < count) {
                DetailBoxPlacement(state, geometry, count, index, { dataTop }, marksAt) { detail(index) }
            }
        }
    }
}

/** 차트 캔버스 공통 앞부분: 프레임을 정하고 제스처가 쓸 그림 영역 폭을 알린다. 그릴 수 없으면 null */
internal fun DrawScope.beginFrame(
    state: ChartViewportState,
    geometry: ChartGeometry,
    dataTop: Float,
): ChartFrame? {
    val frame = geometry.frame(size.width, size.height, state.window, dataTop) ?: return null
    state.plotLeft = 0f
    state.plotWidth = frame.plotWidth
    return frame
}

/** 십자선 교차점. 가로선은 [priceAt] 가격을 따른다 */
internal fun crosshairPoint(
    state: ChartViewportState,
    frame: ChartFrame,
    count: Int,
    priceAt: (Int) -> Double,
): Offset? = state.crosshair?.takeIf { it < count }?.let { Offset(frame.x(it), frame.scale.y(priceAt(it))) }

/**
 * 차트 하단 가운데 [↻](restore 아이콘, RN `ChartResetButton`). C-a·C-c는 드래그·핀치로 바꾼 범위를 선택한 기간의 최근 위치로,
 * C-b는 기준일을 D-1로 되돌린다. x축 라벨 바로 위에 띄운다
 */
@Composable
internal fun ChartResetButton(
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .size(RESET_SIZE)
            .background(AppColors.surface, CircleShape)
            .border(1.dp, AppColors.separator, CircleShape)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_restore),
            contentDescription = contentDescription,
            tint = AppColors.text,
        )
    }
}

/** 상세 박스를 재고 귀퉁이에 놓는다. 창·정보 줄 높이는 배치 단계에서 읽어 십자선이 움직여도 다시 그리기만 한다 */
@Suppress("LongParameterList")
@Composable
private fun BoxScope.DetailBoxPlacement(
    state: ChartViewportState,
    geometry: ChartGeometry,
    count: Int,
    index: Int,
    dataTop: () -> Float,
    marksAt: (frame: ChartFrame, index: Int, visit: (Float, Float) -> Unit) -> Unit,
    content: @Composable () -> Unit,
) {
    val inset = with(LocalDensity.current) { Spacing.sm.toPx() }
    Layout(content, Modifier.matchParentSize()) { measurables, constraints ->
        val box = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val frame =
                geometry.frame(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), state.window, dataTop())
                    ?: return@layout
            box.place(
                detailOffset(
                    frame,
                    count,
                    index,
                    box.width,
                    box.height,
                    inset,
                ) { i, visit -> marksAt(frame, i, visit) },
            )
        }
    }
}

/** 선마다 굵기(px). 상세 박스 배치에 쓴다 */
@Composable
internal fun rememberLineWidths(lines: List<ChartLine>): FloatArray {
    val density = LocalDensity.current.density
    return remember(lines, density) { FloatArray(lines.size) { lines[it].widthDp * density } }
}
