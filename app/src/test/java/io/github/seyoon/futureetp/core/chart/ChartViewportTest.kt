package io.github.seyoon.futureetp.core.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartViewportTest {
    private val delta = 1e-9

    @Test
    fun periodWindowShowsTheLastBars() {
        assertEquals(BarWindow(504.0, 252.0), periodWindow(756, 252))
        // 봉이 기간보다 적으면 전체
        assertEquals(BarWindow(0.0, 100.0), periodWindow(100, 252))
    }

    @Test
    fun clampWindowLimitsZoomAndPan() {
        assertEquals(MIN_VISIBLE_BARS.toDouble(), clampWindow(756, BarWindow(100.0, 5.0)).span, delta)
        assertEquals(BarWindow(0.0, 756.0), clampWindow(756, BarWindow(-50.0, 2000.0)))
        assertEquals(BarWindow(656.0, 100.0), clampWindow(756, BarWindow(700.0, 100.0)))
        // 최소 봉 수보다 적으면 확대하지 않는다
        assertEquals(BarWindow(0.0, 10.0), clampWindow(10, BarWindow(2.0, 3.0)))
    }

    @Test
    fun pinchKeepsTheBarUnderTheFingers() {
        val start = BarWindow(500.0, 200.0)
        val anchor = start.barAt(0.25)
        val next = pinchWindow(756, start, zoom = 2.0, fromFraction = 0.25, toFraction = 0.25)
        assertEquals(100.0, next.span, delta)
        assertEquals(anchor, next.barAt(0.25), delta)
    }

    @Test
    fun pinchFollowsMovingFingers() {
        val start = BarWindow(500.0, 200.0)
        val anchor = start.barAt(0.5)
        val next = pinchWindow(756, start, zoom = 1.0, fromFraction = 0.5, toFraction = 0.6)
        assertEquals(anchor, next.barAt(0.6), delta)
    }

    @Test
    fun pinchAtMaxZoomDoesNotShiftTheView() {
        val max = BarWindow(500.0, MIN_VISIBLE_BARS.toDouble())
        assertEquals(max, pinchWindow(756, max, zoom = 3.0, fromFraction = 0.1, toFraction = 0.1))
    }

    @Test
    fun panMovesByScreenFraction() {
        // 오른쪽으로 화면 폭의 절반을 끌면 과거 쪽으로 봉 50개
        assertEquals(BarWindow(450.0, 100.0), panWindow(756, BarWindow(500.0, 100.0), 0.5))
        assertEquals(BarWindow(0.0, 100.0), panWindow(756, BarWindow(10.0, 100.0), 0.5))
    }

    @Test
    fun prependKeepsTheSameDates() {
        // 앞에 756봉이 붙으면 같은 봉(날짜)이 같은 자리에 온다(D-104)
        val before = BarWindow(3.5, 120.0)
        val after = shiftedWindow(1512, before, 756)
        assertEquals(before.barAt(0.3) + 756, after.barAt(0.3), delta)
        assertEquals(before.span, after.span, delta)
    }

    @Test
    fun visibleRangeIncludesPartlyShownBars() {
        assertEquals(504..755, visibleRange(756, BarWindow(504.0, 252.0)))
        assertEquals(10..30, visibleRange(756, BarWindow(10.5, 20.0)))
        assertNull(visibleRange(0, BarWindow(0.0, 1.0)))
    }

    @Test
    fun barIndexAtSnapsToTheBarUnderTheFinger() {
        val w = BarWindow(100.0, 20.0)
        assertEquals(100, barIndexAt(756, w, 0.0))
        assertEquals(110, barIndexAt(756, w, 0.52))
        assertEquals(755, barIndexAt(756, BarWindow(736.0, 20.0), 1.0))
    }

    @Test
    fun nextAwayReportsLeavingAndReturning() {
        val home = periodWindow(756, 252)
        val panned = BarWindow(400.0, 252.0)
        val zoomed = BarWindow(400.0, 100.0)
        assertEquals(AwayChange.To(ChartGesture.PAN), nextAway(panned, home, ChartGesture.PAN, null))
        assertEquals(AwayChange.None, nextAway(panned, home, ChartGesture.PAN, ChartGesture.PAN))
        assertEquals(AwayChange.To(ChartGesture.ZOOM), nextAway(zoomed, home, ChartGesture.ZOOM, ChartGesture.PAN))
        assertEquals(AwayChange.To(null), nextAway(home, home, ChartGesture.PAN, ChartGesture.PAN))
        assertEquals(AwayChange.None, nextAway(home, home, ChartGesture.PAN, null))
    }

    @Test
    fun logScaleMapsTheRangeInsidePadding() {
        val scale = LogYScale(50.0, 200.0, 0f, 100f)
        assertEquals(6f, scale.y(200.0), 1e-3f)
        assertEquals(94f, scale.y(50.0), 1e-3f)
        // log 축이라 기하평균이 가운데
        assertEquals(50f, scale.y(100.0), 1e-3f)
        assertEquals(100.0, scale.price(50f), 1e-6)
    }

    @Test
    fun lineSampleSkipsToOnePointPerPixel() {
        // 봉 4,000개를 400px에: 봉 간격 0.1px → 8봉 간격(2의 거듭제곱), 시작은 간격의 배수
        val sample = lineSample(4000, BarWindow(0.0, 4000.0), 400f)!!
        assertEquals(8, sample.step)
        assertEquals(0, sample.first % sample.step)
        val zoomed = lineSample(4000, BarWindow(1000.5, 100.0), 400f)!!
        assertEquals(LineSample(999, 1101, 1), zoomed)
        assertTrue(lineSample(0, BarWindow(0.0, 1.0), 400f) == null)
    }
}
