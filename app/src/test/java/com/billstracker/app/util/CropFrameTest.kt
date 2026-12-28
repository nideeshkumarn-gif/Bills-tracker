package com.billstracker.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class CropFrameTest {
    private val wide = CropFrame.cover(200, 100)

    @Test fun startsCentredAndFillingTheFrame() {
        assertEquals(2f, wide.width, 0.001f)
        assertEquals(1f, wide.height, 0.001f)
        assertEquals(-0.5f, wide.left, 0.001f)
        assertEquals(0f, wide.top, 0.001f)
    }

    @Test fun draggingStopsAtTheEdges() {
        val moved = wide.transform(1f, panX = 5f, panY = 5f)
        assertEquals(0f, moved.left, 0.001f)
        assertEquals(0f, moved.top, 0.001f)
    }

    @Test fun zoomingOutStopsWithTheWholeImageInside() {
        val out = wide.transform(0.01f)
        assertEquals(1f, out.width, 0.001f)
        assertEquals(0.5f, out.height, 0.001f)
        assertEquals(0f, out.left, 0.001f)
        assertEquals(0.25f, out.top, 0.001f)
    }

    @Test fun zoomingKeepsThePointUnderTheFingersStill() {
        fun CropFrame.imageXAt(frameX: Float) = (frameX + 0.5f - left) / scale
        val zoomed = wide.transform(2f, centerX = 0.2f, centerY = 0.1f)
        assertEquals(wide.imageXAt(0.2f), zoomed.imageXAt(0.2f), 0.01f)
    }
}
