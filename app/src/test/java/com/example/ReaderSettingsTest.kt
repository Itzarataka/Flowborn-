package com.example

import com.example.domain.model.DataSaverMode
import com.example.domain.model.DualPageMode
import com.example.domain.model.ReaderDirection
import com.example.domain.model.ReaderLayout
import com.example.domain.model.ReaderMode
import com.example.domain.model.ReaderSettings
import com.example.ui.screens.readerTapPageDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderSettingsTest {

    @Test
    fun defaultsMatchReaderSpec() {
        val settings = ReaderSettings()
        assertEquals(ReaderLayout.CONTINUOUS_STRIP, settings.layout)
        assertEquals(ReaderDirection.TOP_TO_BOTTOM, settings.direction)
        assertEquals(DualPageMode.NONE, settings.dualPage)
        assertTrue(settings.overScrollChapter)
        assertTrue(settings.trueColors)
        assertFalse(settings.cropBorders)
        assertFalse(settings.spacedPages)
        assertFalse(settings.hidePage)
        assertTrue(settings.horizontalSize)
        assertFalse(settings.keepScreenOn)
        assertFalse(settings.volumeButtons)
        assertFalse(settings.tapToTurnPage)
        assertFalse(settings.wrapImages)
        assertTrue(settings.manualZoom)
        assertEquals(DataSaverMode.DISABLED, settings.dataSaverMode)
        assertEquals(100, settings.imageQuality)
        assertFalse(settings.skipJpeg)
    }

    @Test
    fun normalizedRoundsQualityToStepAndClampsRange() {
        assertEquals(95, ReaderSettings(imageQuality = 97).normalized().imageQuality)
        assertEquals(10, ReaderSettings(imageQuality = 8).normalized().imageQuality)
        assertEquals(100, ReaderSettings(imageQuality = 250).normalized().imageQuality)
        assertEquals(100, ReaderSettings(imageQuality = 100).normalized().imageQuality)
    }

    @Test
    fun normalizedKeepsDirectionCompatibleWithLayout() {
        assertEquals(
            ReaderDirection.TOP_TO_BOTTOM,
            ReaderSettings(
                layout = ReaderLayout.CONTINUOUS_STRIP,
                direction = ReaderDirection.RIGHT_TO_LEFT,
            ).normalized().direction,
        )
        assertEquals(
            ReaderDirection.RIGHT_TO_LEFT,
            ReaderSettings(
                layout = ReaderLayout.DUAL_PAGE,
                direction = ReaderDirection.RIGHT_TO_LEFT,
            ).normalized().direction,
        )
    }

    @Test
    fun legacyReaderModeFollowsDirectionAndLayout() {
        assertEquals(
            ReaderMode.RTL_MANGA,
            ReaderSettings(
                direction = ReaderDirection.RIGHT_TO_LEFT,
                layout = ReaderLayout.VERTICAL_PAGE,
            ).toLegacyReaderMode(),
        )
        assertEquals(
            ReaderMode.LTR_PAGED,
            ReaderSettings(
                direction = ReaderDirection.LEFT_TO_RIGHT,
                layout = ReaderLayout.VERTICAL_PAGE,
            ).toLegacyReaderMode(),
        )
        assertEquals(
            ReaderMode.LTR_PAGED,
            ReaderSettings(
                direction = ReaderDirection.TOP_TO_BOTTOM,
                layout = ReaderLayout.DUAL_PAGE,
            ).toLegacyReaderMode(),
        )
        assertEquals(
            ReaderMode.WEBTOON,
            ReaderSettings(
                direction = ReaderDirection.TOP_TO_BOTTOM,
                layout = ReaderLayout.CONTINUOUS_STRIP,
            ).toLegacyReaderMode(),
        )
    }

    @Test
    fun continuousStripStaysWebtoonEvenWithPagedDirection() {
        assertEquals(
            ReaderMode.WEBTOON,
            ReaderSettings(
                direction = ReaderDirection.RIGHT_TO_LEFT,
                layout = ReaderLayout.CONTINUOUS_STRIP,
            ).toLegacyReaderMode(),
        )
    }

    @Test
    fun enumFromKeyFallsBackToDefaults() {
        assertEquals(ReaderLayout.CONTINUOUS_STRIP, ReaderLayout.fromKey(null))
        assertEquals(ReaderLayout.DUAL_PAGE, ReaderLayout.fromKey("dual_page"))
        assertEquals(ReaderDirection.RIGHT_TO_LEFT, ReaderDirection.fromKey("right_to_left"))
        assertEquals(ReaderDirection.TOP_TO_BOTTOM, ReaderDirection.fromKey("bogus"))
        assertEquals(DualPageMode.OPEN_BOOK, DualPageMode.fromKey("open_book"))
        assertEquals(DataSaverMode.AUTOMATIC, DataSaverMode.fromKey("automatic"))
        assertEquals(DataSaverMode.DISABLED, DataSaverMode.fromKey("bogus"))
    }

    @Test
    fun tapNavigationUsesLayoutAndReadingDirection() {
        val vertical = ReaderSettings()
        assertEquals(-1, readerTapPageDelta(vertical, 0.5f, 0.1f))
        assertEquals(1, readerTapPageDelta(vertical, 0.5f, 0.9f))
        assertNull(readerTapPageDelta(vertical, 0.5f, 0.5f))
        assertEquals(
            1,
            readerTapPageDelta(
                vertical.copy(direction = ReaderDirection.BOTTOM_TO_TOP),
                0.5f,
                0.1f,
            ),
        )

        val rtlPaged = ReaderSettings(
            layout = ReaderLayout.DUAL_PAGE,
            direction = ReaderDirection.RIGHT_TO_LEFT,
        )
        assertEquals(1, readerTapPageDelta(rtlPaged, 0.1f, 0.5f))
        assertEquals(-1, readerTapPageDelta(rtlPaged, 0.9f, 0.5f))
    }
}
