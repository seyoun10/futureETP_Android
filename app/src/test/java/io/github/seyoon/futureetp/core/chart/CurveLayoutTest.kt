package io.github.seyoon.futureetp.core.chart

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// RN `curveLayout.test.ts`와 같은 사례
class CurveLayoutTest {
    private val bounds = PctLabelBounds(height = 10f, gap = 4f, minY = 0f, maxY = 200f)

    private fun label(
        x: Float,
        anchor: Float,
        below: Boolean = false,
        top: Float = 100f,
        bottom: Float = 110f,
    ) = PctLabelInput(x, anchor, width = 30f, top = top, bottom = bottom, below = below)

    @Test
    fun labelStrideSkipsWhenSlotsAreNarrowerThanLabels() {
        assertEquals(1, labelStride(40f, 30f))
        assertEquals(3, labelStride(14f, 30f))
    }

    @Test
    fun nearestSlotClampsToTheEnds() {
        assertEquals(0, nearestSlot(45f, 40f, 20f, 3))
        assertEquals(2, nearestSlot(99f, 40f, 20f, 3))
        assertEquals(0, nearestSlot(39f, 40f, 20f, 3))
        assertEquals(2, nearestSlot(100f, 40f, 20f, 3))
        assertNull(nearestSlot(50f, 40f, 20f, 0))
    }

    @Test
    fun labelsSitAbovePointsWhenTheyDoNotOverlap() {
        assertEquals(listOf(96f, 96f), placePctLabels(listOf(label(0f, 15f), label(40f, 55f)), bounds).map { it.y })
    }

    @Test
    fun overlappingLabelsArePushedOutwardOnTheSameSide() {
        assertEquals(
            listOf(96f, 82f, 68f),
            placePctLabels(listOf(label(0f, 15f), label(20f, 35f), label(10f, 25f)), bounds).map { it.y },
        )
    }

    @Test
    fun fallingLabelsSitBelowAndArePushedFurtherDown() {
        assertEquals(
            listOf(124f, 96f, 138f),
            placePctLabels(listOf(label(0f, 15f, below = true), label(40f, 55f), label(20f, 35f, below = true)), bounds)
                .map { it.y },
        )
    }

    @Test
    fun labelsAboveAndBelowDoNotPushEachOther() {
        assertEquals(
            listOf(96f, 124f),
            placePctLabels(listOf(label(0f, 15f), label(10f, 25f, below = true)), bounds).map { it.y },
        )
    }

    @Test
    fun labelsPushedOutOfRangeStickToTheEdge() {
        val tight = bounds.copy(minY = 80f, maxY = 120f)
        assertEquals(listOf(96f, 90f), placePctLabels(listOf(label(0f, 15f), label(10f, 25f)), tight).map { it.y })
    }

    @Test
    fun labelsOnALineSidestepTheLeastWhileKeepingThePointInside() {
        // 점(15, 100)에서 오른쪽 위로 오르는 선: 위 라벨은 왼쪽으로 비킨다
        val segments = listOf(Segment(15f, 100f, 45f, 70f))
        val p =
            placePctLabels(listOf(label(0f, 15f, top = 97f, bottom = 103f)), bounds.copy(minX = -100f), segments)
                .single()
        assertEquals(93f, p.y)
        assertTrue(p.x < 0f)
        assertTrue(p.x >= -15f)
    }

    @Test
    fun labelsStayWhenThereIsNoFreeSpot() {
        // 점 양쪽으로 가파르게 오르는 골짜기
        val segments = listOf(Segment(-15f, 0f, 15f, 100f), Segment(15f, 100f, 45f, 0f))
        assertEquals(
            listOf(LabelPosition(0f, 93f)),
            placePctLabels(listOf(label(0f, 15f, top = 97f, bottom = 103f)), bounds.copy(minX = -100f), segments),
        )
    }

    @Test
    fun labelsAreNotPushedPastTheLeftEdge() {
        val segments = listOf(Segment(15f, 100f, 45f, 70f))
        assertEquals(
            listOf(LabelPosition(0f, 93f)),
            placePctLabels(listOf(label(0f, 15f, top = 97f, bottom = 103f)), bounds.copy(minX = 0f), segments),
        )
    }

    @Test
    fun segmentHitsBoxUsesTheSegmentSpanInsideTheBox() {
        val s = Segment(0f, 0f, 10f, 10f)
        assertTrue(segmentHitsBox(s, 4f, 6f, 3f, 7f))
        assertEquals(false, segmentHitsBox(s, 4f, 6f, 7f, 9f))
        assertEquals(false, segmentHitsBox(s, 11f, 20f, 0f, 10f))
    }
}
