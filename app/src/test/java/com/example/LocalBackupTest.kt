package com.example

import com.example.data.backup.BackupHistoryItem
import com.example.data.backup.BackupLibraryItem
import com.example.data.backup.BackupReaderSettings
import com.example.data.backup.BackupSettings
import com.example.data.backup.FlowbornBackup
import com.example.data.backup.LocalBackupManager
import com.example.domain.model.ApiProvider
import com.example.domain.model.DataSaverMode
import com.example.domain.model.ReaderDirection
import com.example.domain.model.ReaderLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalBackupTest {

    @Test
    fun backupRoundTripPreservesLibraryHistoryAndSettings() {
        val original = FlowbornBackup(
            format = LocalBackupManager.BACKUP_FORMAT,
            version = LocalBackupManager.BACKUP_VERSION,
            exportedAtMs = 1_780_000_000_000L,
            library = listOf(
                BackupLibraryItem(
                    mediaId = 1_000_000_123,
                    title = "Provider Title",
                    cover = "https://example.com/cover.jpg",
                    banner = "https://example.com/banner.jpg",
                    kind = "MANGA",
                    format = "MANGA",
                    status = "RELEASING",
                    readingStatus = "reading",
                    chaptersTotal = 120,
                    averageScore = 87,
                    savedAt = 123456789L,
                    canonicalKey = "provider title",
                    aniListId = null,
                    malId = 123,
                    kitsuId = "456",
                    chaptersRead = 42,
                ),
            ),
            history = listOf(
                BackupHistoryItem(
                    mediaId = 1_000_000_123,
                    title = "Provider Title",
                    cover = "https://example.com/cover.jpg",
                    itemId = "chapter-42",
                    chapterLabel = "Chapter 42",
                    sourceId = "mangadex",
                    pageIndex = 7,
                    totalPages = 24,
                    updatedAt = 987654321L,
                    canonicalKey = "provider title",
                    chapterNumber = "42",
                    malId = 123,
                    kitsuId = "456",
                ),
            ),
            settings = BackupSettings(
                themeMode = "light",
                accentPreset = "coral",
                useDynamicColor = true,
                preferredLanguage = "ja",
                disabledSources = listOf("source-b", "source-a"),
                preferredProvider = ApiProvider.MAL.id,
                activeProvider = ApiProvider.KITSU.id,
                autoFallbackEnabled = false,
                autoTrackerSync = false,
                discordRichPresenceEnabled = false,
                novelFontSizeSp = 20f,
                reader = BackupReaderSettings(
                    layout = ReaderLayout.DUAL_PAGE.key,
                    direction = ReaderDirection.RIGHT_TO_LEFT.key,
                    dataSaverMode = DataSaverMode.AUTOMATIC.key,
                    imageQuality = 80,
                ),
            ),
        )

        val encoded = LocalBackupManager.encodeBackup(original)
        val decoded = LocalBackupManager.decodeBackup(encoded)

        assertEquals(original, decoded)
        assertEquals(123, decoded.library.single().malId)
        assertEquals("456", decoded.library.single().kitsuId)
        assertEquals("chapter-42", decoded.history.single().itemId)
        assertEquals(ApiProvider.KITSU.id, decoded.settings?.activeProvider)
        assertNull(decoded.library.single().aniListId)
    }

    @Test
    fun backupRejectsUnknownFileFormat() {
        try {
            LocalBackupManager.decodeBackup("""{"format":"other","version":1,"exportedAtMs":0}""")
            org.junit.Assert.fail("Expected invalid backup format to be rejected")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.contains("not a Flowborn backup"))
        }
    }

    @Test
    fun backupAllowsMissingOptionalCollections() {
        val decoded = LocalBackupManager.decodeBackup(
            """{"format":"flowborn-backup","version":1,"exportedAtMs":5}"""
        )
        assertTrue(decoded.library.isEmpty())
        assertTrue(decoded.history.isEmpty())
        assertNull(decoded.settings)
    }
}
