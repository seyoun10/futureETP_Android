package io.github.seyoon.futureetp.core.chart

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange

// C-b 커브 차트 터치(RN `CurveChart`의 pan·tap 제스처). 확대·이동은 없고 십자선만 다룬다

/**
 * 커브 십자선 터치. 십자선이 없으면 [LONG_PRESS_MS] 동안 움직이지 않을 때 켜고 끄는 대로 따라온다.
 * 십자선이 있으면 끌면 바로 따라오고, 그냥 떼면(탭) 사라진다. 그 밖의 끌기는 아무것도 안 한다
 */
internal fun Modifier.curveGestures(
    hasCrosshair: () -> Boolean,
    snapTo: (Float) -> Unit,
    hide: () -> Unit,
): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val slop = viewConfiguration.touchSlop
            if (hasCrosshair()) {
                dragOrTap(down, slop, snapTo, hide)
            } else {
                val at = awaitLongPress(down, slop)
                if (at != null) {
                    snapTo(at)
                    follow(down, snapTo)
                }
            }
        }
    }

/** 길게 누르면 그때 손가락 x, 그 전에 떼거나 움직이면 null */
private suspend fun AwaitPointerEventScope.awaitLongPress(
    down: PointerInputChange,
    slop: Float,
): Float? {
    var moved = Offset.Zero
    var x = down.position.x
    val ended =
        withTimeoutOrNull(LONG_PRESS_MS) {
            var done = false
            while (!done) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                moved += c?.positionChange() ?: Offset.Zero
                x = c?.position?.x ?: x
                done = c == null || !c.pressed || moved.getDistance() > slop
            }
        }
    return if (ended == null) x else null
}

private suspend fun AwaitPointerEventScope.follow(
    down: PointerInputChange,
    snapTo: (Float) -> Unit,
) {
    while (true) {
        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return
        if (!c.pressed) return
        snapTo(c.position.x)
        c.consume()
    }
}

private suspend fun AwaitPointerEventScope.dragOrTap(
    down: PointerInputChange,
    slop: Float,
    snapTo: (Float) -> Unit,
    hide: () -> Unit,
) {
    var moved = Offset.Zero
    var dragging = false
    while (true) {
        val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return
        if (!c.pressed) {
            if (!dragging) hide()
            return
        }
        moved += c.positionChange()
        if (!dragging && moved.getDistance() > slop) dragging = true
        if (dragging) {
            snapTo(c.position.x)
            c.consume()
        }
    }
}
