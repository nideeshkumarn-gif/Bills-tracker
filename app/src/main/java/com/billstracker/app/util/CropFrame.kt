package com.billstracker.app.util

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Where an image sits in the square crop frame. The frame is 1 × 1 with (0, 0) at its centre;
 * [x], [y] is the centre of the image and [scale] is frame units per image pixel.
 * Free of Android types so it can be unit tested on the JVM.
 */
data class CropFrame(val imageWidth: Int, val imageHeight: Int, val scale: Float, val x: Float = 0f, val y: Float = 0f) {
    val width: Float get() = imageWidth * scale
    val height: Float get() = imageHeight * scale

    /** Left and top edge of the image, measured from the frame's top left corner. */
    val left: Float get() = 0.5f + x - width / 2
    val top: Float get() = 0.5f + y - height / 2

    /** The whole image is visible at [minScale], with empty bands if it isn't square. */
    val minScale: Float get() = 1f / max(imageWidth, imageHeight)
    val maxScale: Float get() = MAX_ZOOM / min(imageWidth, imageHeight)

    /** Zooms around ([centerX], [centerY]), then moves by ([panX], [panY]). */
    fun transform(zoom: Float, centerX: Float = 0f, centerY: Float = 0f, panX: Float = 0f, panY: Float = 0f): CropFrame {
        val newScale = (scale * zoom).coerceIn(minScale, maxScale)
        val k = newScale / scale
        return copy(
            scale = newScale,
            x = centerX + (x - centerX) * k + panX,
            y = centerY + (y - centerY) * k + panY,
        ).clamped()
    }

    /** Never lets the image leave the frame, or a gap open on a side it can cover. */
    private fun clamped(): CropFrame {
        val maxX = abs(width - 1) / 2
        val maxY = abs(height - 1) / 2
        return copy(x = x.coerceIn(-maxX, maxX), y = y.coerceIn(-maxY, maxY))
    }

    companion object {
        private const val MAX_ZOOM = 6f

        /** Starts centred and filling the frame. */
        fun cover(imageWidth: Int, imageHeight: Int) = CropFrame(imageWidth, imageHeight, 1f / min(imageWidth, imageHeight))
    }
}
