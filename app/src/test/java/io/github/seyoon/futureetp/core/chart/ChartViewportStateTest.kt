package io.github.seyoon.futureetp.core.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartViewportStateTest {
    private fun state(count: Int = 756): ChartViewportState =
        ChartViewportState().apply {
            plotWidth = 1000f
            showPeriod(252)
            setData(count)
        }

    @Test
    fun firstDataFitsThePeriod() {
        assertEquals(BarWindow(504.0, 252.0), state().window)
    }

    @Test
    fun prependedBarsKeepTheViewAfterAGesture() {
        val s = state()
        s.beginGesture(ChartGesture.PAN)
        s.pan(1000f) // 화면 폭만큼 과거로
        s.endGesture()
        val seen = s.window
        s.setData(1512, prepended = 756)
        assertEquals(seen.first + 756, s.window.first, 1e-9)
        assertEquals(seen.span, s.window.span, 1e-9)
    }

    @Test
    fun refreshInPeriodRefitsToTheLatestBars() {
        val s = state()
        s.setData(757)
        assertEquals(periodWindow(757, 252), s.window)
    }

    @Test
    fun dataChangeClearsTheCrosshair() {
        val s = state()
        s.pressAt(500f)
        assertEquals(504 + 126, s.crosshair)
        s.setData(1512, prepended = 756)
        assertNull(s.crosshair)
    }

    @Test
    fun crosshairSnapsOncePerBar() {
        val s = state()
        val snaps = mutableListOf<Int>()
        s.onSnap = { snaps += it }
        s.pressAt(500f)
        s.pressAt(501f)
        s.pressAt(510f)
        assertEquals(listOf(630, 632), snaps)
    }

    @Test
    fun pinchInTouchBlocksTheCrosshair() {
        val s = state()
        s.beginGesture(ChartGesture.ZOOM)
        s.pinch(2f, 500f, 500f)
        s.endGesture()
        // 핀치한 터치에서 한 손가락으로 멈춰도 십자선을 켜지 않는다
        s.pressAt(500f)
        assertNull(s.crosshair)
        // 새 터치(제스처가 pinchedInTouch를 끈다)에서는 켠다
        s.pinchedInTouch = false
        s.pressAt(500f)
        assertTrue(s.crosshair != null)
    }

    @Test
    fun gesturesReportLeavingThePeriod() {
        val s = state()
        val changes = mutableListOf<ChartGesture?>()
        s.onViewChange = { changes += it }
        s.beginGesture(ChartGesture.PAN)
        s.pan(100f)
        s.pan(-100f)
        s.endGesture()
        assertEquals(listOf(ChartGesture.PAN, null), changes)
    }

    @Test
    fun panIsIgnoredAtFullView() {
        val s = state()
        s.showPeriod(756)
        assertFalse(s.zoomed)
    }

    @Test
    fun gestureEndReportsTheSameRangeAgain() {
        val s = state()
        val ranges = mutableListOf<IntRange>()
        s.onVisibleRange = { ranges += it }
        s.beginGesture(ChartGesture.PAN)
        s.endGesture()
        assertEquals(listOf(504..755), ranges)
    }
}
