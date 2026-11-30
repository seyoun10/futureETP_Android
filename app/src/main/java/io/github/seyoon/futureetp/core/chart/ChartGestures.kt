package io.github.seyoon.futureetp.core.chart

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

/** 길게 누르기 십자선 시작 시간(RN `LONG_PRESS_MS`) */
const val LONG_PRESS_MS = 300L

private enum class TouchMode { UNDECIDED, CROSSHAIR, PAN, PINCH, IGNORED }

/**
 * 차트 터치(D-056, D-087). 한 터치 안에서 처음 정해진 동작만 한다.
 * - 두 손가락: 핀치(손가락 가운데 고정 확대·축소와 이동). 이 터치에서는 손가락을 하나 떼도 십자선을 켜지 않는다
 * - 한 손가락을 [LONG_PRESS_MS] 동안 움직이지 않음: 십자선을 켜고 끄는 대로 따라온다
 * - 십자선이 있을 때: 끌면 길게 누르기 없이 십자선이 따라오고, 그냥 떼면(탭) 십자선이 사라진다. 드래그는 꺼진다
 * - 그 밖에 끌기: 확대돼 있으면 드래그(이동), '전체'면 아무것도 안 한다
 * - 과거 데이터를 받는 동안(locked) 새 터치를 받지 않고, 진행 중인 핀치·드래그를 멈춘다(D-108)
 */
fun Modifier.chartGestures(state: ChartViewportState): Modifier =
    pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            if (state.locked) {
                consumeUntilUp()
                return@awaitEachGesture
            }
            val touch = ChartTouch(state, down, viewConfiguration.touchSlop)
            do {
                val more = touch.handle(nextEvent(touch, down.uptimeMillis))
            } while (more)
        }
    }

/** 길게 누르기를 기다리는 동안은 남은 시간까지만 기다린다. 시간이 다 되면 null */
private suspend fun AwaitPointerEventScope.nextEvent(
    touch: ChartTouch,
    downAt: Long,
): PointerEvent? {
    if (!touch.waitingLongPress) return awaitPointerEvent()
    val elapsed = currentEvent.changes.first().uptimeMillis - downAt
    return withTimeoutOrNull((LONG_PRESS_MS - elapsed).coerceAtLeast(0L)) { awaitPointerEvent() }
}

/** 터치 하나(첫 손가락을 댈 때부터 모두 뗄 때까지)의 동작 */
private class ChartTouch(
    private val state: ChartViewportState,
    down: PointerInputChange,
    private val slop: Float,
) {
    private val crosshairAtStart = state.crosshair != null
    private var mode = TouchMode.UNDECIDED
    private var moved = Offset.Zero
    private var position = down.position

    init {
        state.pinchedInTouch = false
    }

    val waitingLongPress: Boolean get() = mode == TouchMode.UNDECIDED && !crosshairAtStart

    /** 이벤트 하나를 처리한다. 터치가 끝났으면 false. [event]가 null이면 길게 누르기 시간이 다 됐다 */
    fun handle(event: PointerEvent?): Boolean {
        val pressed = event?.changes?.filter { it.pressed }
        return when {
            state.locked && (mode == TouchMode.PAN || mode == TouchMode.PINCH) -> {
                state.endGesture()
                mode = TouchMode.IGNORED
                event?.changes?.forEach { it.consume() }
                pressed?.isNotEmpty() ?: true
            }
            event == null -> {
                mode = TouchMode.CROSSHAIR
                state.pressAt(position.x)
                true
            }
            pressed.isNullOrEmpty() -> {
                finish()
                false
            }
            pressed.size >= 2 && mode != TouchMode.CROSSHAIR -> {
                pinch(event)
                true
            }
            else -> {
                move(pressed.first())
                true
            }
        }
    }

    private fun finish() {
        when (mode) {
            TouchMode.UNDECIDED -> if (crosshairAtStart) state.hideCrosshair()
            TouchMode.PAN, TouchMode.PINCH -> state.endGesture()
            else -> Unit
        }
    }

    private fun pinch(event: PointerEvent) {
        if (mode == TouchMode.IGNORED) return
        if (mode != TouchMode.PINCH) {
            if (mode == TouchMode.PAN) state.endGesture()
            mode = TouchMode.PINCH
            state.beginGesture(ChartGesture.ZOOM)
        }
        val from = event.calculateCentroid(useCurrent = false)
        val to = event.calculateCentroid(useCurrent = true)
        if (from != Offset.Unspecified && to != Offset.Unspecified) state.pinch(event.calculateZoom(), from.x, to.x)
        event.changes.forEach { it.consume() }
    }

    private fun move(change: PointerInputChange) {
        position = change.position
        when (mode) {
            TouchMode.UNDECIDED -> decide(change)
            TouchMode.CROSSHAIR -> {
                state.pressAt(position.x)
                change.consume()
            }
            TouchMode.PAN -> {
                state.pan(change.positionChange().x)
                change.consume()
            }
            // 핀치 뒤 남은 한 손가락은 무시한다
            TouchMode.PINCH -> change.consume()
            TouchMode.IGNORED -> Unit
        }
    }

    /** 슬롭을 넘게 움직이면 십자선 끌기·드래그·무시 중 하나로 정한다 */
    private fun decide(change: PointerInputChange) {
        moved += change.positionChange()
        val distance = moved.getDistance()
        if (distance <= slop) return
        mode =
            when {
                crosshairAtStart -> TouchMode.CROSSHAIR
                state.zoomed -> TouchMode.PAN
                else -> TouchMode.IGNORED
            }
        when (mode) {
            TouchMode.CROSSHAIR -> state.pressAt(position.x)
            TouchMode.PAN -> {
                state.beginGesture(ChartGesture.PAN)
                // 슬롭을 넘은 만큼은 바로 옮긴다(빠른 스와이프는 이벤트가 몇 개 안 된다)
                state.pan(moved.x * (1 - slop / distance))
            }
            else -> return
        }
        change.consume()
    }
}

private suspend fun AwaitPointerEventScope.consumeUntilUp() {
    do {
        val event = awaitPointerEvent()
        event.changes.forEach { it.consume() }
    } while (event.changes.any { it.pressed })
}
