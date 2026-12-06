package com.example

import androidx.compose.ui.geometry.Offset
import com.example.ui.screens.ReaderZoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderZoomTest {

    @Test
    fun clampScaleEnforcesMinAndMax() {
        assertEquals(ReaderZoom.MIN_SCALE, ReaderZoom.clampScale(0.2f), 0.0001f)
        assertEquals(ReaderZoom.MAX_SCALE, ReaderZoom.clampScale(12f), 0.0001f)
        assertEquals(2.5f, ReaderZoom.clampScale(2.5f), 0.0001f)
    }

    @Test
    fun maxOffsetIsZeroAtUnitScaleAndGrowsWithScale() {
        assertEquals(Offset.Zero, ReaderZoom.maxOffset(400f, 800f, 1f))
        assertEquals(Offset(200f, 400f), ReaderZoom.maxOffset(400f, 800f, 2f))
    }

    @Test
    fun clampOffsetKeepsContentInsideViewportBounds() {
        val clamped = ReaderZoom.clampOffset(Offset(999f, -999f), 400f, 800f, 2f)
        assertEquals(200f, clamped.x, 0.0001f)
        assertEquals(-400f, clamped.y, 0.0001f)
    }

    @Test
    fun transformZoomsAroundFocalCentroidAndClamps() {
        val (scale, offset) = ReaderZoom.transform(
            scale = 1f,
            offset = Offset.Zero,
            centroid = Offset(100f, 100f),
            pan = Offset.Zero,
            zoom = 2f,
            viewportWidth = 400f,
            viewportHeight = 800f,
        )
        assertEquals(2f, scale, 0.0001f)
        assertEquals(-100f, offset.x, 0.0001f)
        assertEquals(-100f, offset.y, 0.0001f)
    }

    @Test
    fun transformNeverExceedsMaxScaleAndClampsOffset() {
        val (scale, offset) = ReaderZoom.transform(
            scale = 3f,
            offset = Offset(500f, 500f),
            centroid = Offset.Zero,
            pan = Offset(400f, 400f),
            zoom = 4f,
            viewportWidth = 400f,
            viewportHeight = 800f,
        )
        assertEquals(ReaderZoom.MAX_SCALE, scale, 0.0001f)
        assertTrue(offset.x <= 600f && offset.x >= -600f)
        assertTrue(offset.y <= 1200f && offset.y >= -1200f)
    }

    @Test
    fun panIsIgnoredAtUnitScaleAndMovesWhenZoomed() {
        assertEquals(
            Offset.Zero,
            ReaderZoom.pan(Offset.Zero, Offset(30f, 30f), 1f, 400f, 800f),
        )
        val panned = ReaderZoom.pan(Offset.Zero, Offset(30f, -30f), 2f, 400f, 800f)
        assertEquals(30f, panned.x, 0.0001f)
        assertEquals(-30f, panned.y, 0.0001f)
    }

    @Test
    fun panStopsAtBoundaryInsteadOfOverscrolling() {
        val atEdge = ReaderZoom.pan(Offset(200f, 400f), Offset(100f, 100f), 2f, 400f, 800f)
        assertEquals(200f, atEdge.x, 0.0001f)
        assertEquals(400f, atEdge.y, 0.0001f)
    }
}
