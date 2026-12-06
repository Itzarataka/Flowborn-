package com.example.ui.screens

import androidx.compose.ui.geometry.Offset
import kotlin.math.max

object ReaderZoom {
    const val MIN_SCALE = 1f
    const val MAX_SCALE = 4f

    fun clampScale(scale: Float): Float = scale.coerceIn(MIN_SCALE, MAX_SCALE)

    fun maxOffset(viewportWidth: Float, viewportHeight: Float, scale: Float): Offset {
        val clamped = clampScale(scale)
        return Offset(
            x = max(0f, viewportWidth * (clamped - 1f) / 2f),
            y = max(0f, viewportHeight * (clamped - 1f) / 2f),
        )
    }

    fun clampOffset(offset: Offset, viewportWidth: Float, viewportHeight: Float, scale: Float): Offset {
        val bounds = maxOffset(viewportWidth, viewportHeight, scale)
        return Offset(
            x = offset.x.coerceIn(-bounds.x, bounds.x),
            y = offset.y.coerceIn(-bounds.y, bounds.y),
        )
    }

    fun transform(
        scale: Float,
        offset: Offset,
        centroid: Offset,
        pan: Offset,
        zoom: Float,
        viewportWidth: Float,
        viewportHeight: Float,
    ): Pair<Float, Offset> {
        val newScale = clampScale(scale * zoom)
        val growth = if (scale <= 0f) 1f else newScale / scale
        val focal = offset + (offset - centroid) * (growth - 1f) + pan
        return newScale to clampOffset(focal, viewportWidth, viewportHeight, newScale)
    }

    fun pan(
        offset: Offset,
        pan: Offset,
        scale: Float,
        viewportWidth: Float,
        viewportHeight: Float,
    ): Offset {
        if (scale <= MIN_SCALE) return Offset.Zero
        return clampOffset(offset + pan, viewportWidth, viewportHeight, scale)
    }
}
