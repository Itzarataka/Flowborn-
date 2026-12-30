package com.example.data.backup

import android.content.Context
import android.net.Uri
import com.example.data.local.HistoryEntity
import com.example.data.local.LibraryEntity
import com.example.data.local.LibraryRepository
import com.example.data.local.SettingsPreferences
import com.example.data.local.UserSettings
import com.example.domain.model.ApiProvider
import com.example.domain.model.DataSaverMode
import com.example.domain.model.DualPageMode
import com.example.domain.model.NovelReaderTheme
import com.example.domain.model.ReaderDirection
import com.example.domain.model.ReaderLayout
import com.example.domain.model.ReaderMode
import com.example.domain.model.ReaderSettings
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class BackupSummary(
    val libraryCount: Int,
    val historyCount: Int,
    val exportedAtMs: Long,
)

/**
 * Offline, user-authorized backup via Android's Storage Access Framework.
 * Nothing is uploaded and account tokens are deliberately excluded.
 */
class LocalBackupManager(
    private val context: Context,
    private val libraryRepository: LibraryRepository,
    private val settingsPreferences: SettingsPreferences,
) {
    suspend fun exportToUri(uri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val library = libraryRepository.getAllLibrarySnapshot()
            val history = libraryRepository.getAllHistorySnapshot()
            val settings = settingsPreferences.settingsFlowSnapshot()
            val payload = FlowbornBackup(
                format = BACKUP_FORMAT,
                version = BACKUP_VERSION,
                exportedAtMs = System.currentTimeMillis(),
                library = library.map { it.toBackup() },
                history = history.map { it.toBackup() },
                settings = settings.toBackup(),
            )
            val json = encodeBackup(payload)
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: error("Unable to open the selected backup file for writing")
            stream.use { out -> out.write(json.toByteArray(Charsets.UTF_8)) }
            BackupSummary(payload.library.size, payload.history.size, payload.exportedAtMs)
        }
    }

    suspend fun importFromUri(uri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Unable to open the selected backup file")
            val raw = stream.use { it.readBytes().toString(Charsets.UTF_8) }
            val payload = decodeBackup(raw)
            var importedLibrary = 0
            payload.library.forEach { item ->
                val entity = item.toLibraryEntity()
                if (libraryRepository.mergeTrackerEntry(entity)) importedLibrary++
            }
            var importedHistory = 0
            payload.history.forEach { item ->
                val entity = item.toHistoryEntity()
                libraryRepository.mergeRemoteHistory(entity)
                importedHistory++
            }
            payload.settings?.toUserSettings()?.let { settingsPreferences.applyBackupSettings(it) }
            BackupSummary(importedLibrary, importedHistory, payload.exportedAtMs)
        }
    }

    companion object {
        const val BACKUP_FORMAT = "flowborn-backup"
        const val BACKUP_VERSION = 1
        const val MIME_TYPE = "application/json"

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }

        fun encodeBackup(payload: FlowbornBackup): String = json.encodeToString(payload)

        fun decodeBackup(raw: String): FlowbornBackup {
            val payload = json.decodeFromString<FlowbornBackup>(raw)
            require(payload.format == BACKUP_FORMAT) { "This file is not a Flowborn backup" }
            require(payload.version in 1..BACKUP_VERSION) {
                "This backup was created by a newer version of Flowborn"
            }
            return payload
        }
    }
}

@Serializable
data class FlowbornBackup(
    val format: String,
    val version: Int,
    val exportedAtMs: Long,
    val library: List<BackupLibraryItem> = emptyList(),
    val history: List<BackupHistoryItem> = emptyList(),
    val settings: BackupSettings? = null,
)

@Serializable
data class BackupLibraryItem(
    val mediaId: Int,
    val title: String,
    val cover: String = "",
    val banner: String = "",
    val kind: String = "MANGA",
    val format: String = "",
    val status: String = "Unknown",
    val readingStatus: String = "plan_to_read",
    val chaptersTotal: Int? = null,
    val averageScore: Int? = null,
    val savedAt: Long = 0L,
    val canonicalKey: String = "",
    val aniListId: Int? = null,
    val malId: Int? = null,
    val kitsuId: String? = null,
    val chaptersRead: Int = 0,
) {
    fun toLibraryEntity() = LibraryEntity(
        mediaId = mediaId,
        title = title,
        cover = cover,
        banner = banner,
        kind = kind,
        format = format,
        status = status,
        readingStatus = readingStatus,
        chaptersTotal = chaptersTotal,
        averageScore = averageScore,
        savedAt = savedAt,
        canonicalKey = canonicalKey,
        aniListId = aniListId,
        malId = malId,
        kitsuId = kitsuId,
        chaptersRead = chaptersRead,
    )
}

@Serializable
data class BackupHistoryItem(
    val mediaId: Int,
    val title: String,
    val cover: String = "",
    val itemId: String = "",
    val chapterLabel: String = "",
    val sourceId: String = "",
    val pageIndex: Int = 0,
    val totalPages: Int = 0,
    val updatedAt: Long = 0L,
    val canonicalKey: String = "",
    val chapterNumber: String = "",
    val aniListId: Int? = null,
    val malId: Int? = null,
    val kitsuId: String? = null,
) {
    fun toHistoryEntity() = HistoryEntity(
        mediaId = mediaId,
        title = title,
        cover = cover,
        itemId = itemId,
        chapterLabel = chapterLabel,
        sourceId = sourceId,
        pageIndex = pageIndex,
        totalPages = totalPages,
        updatedAt = updatedAt,
        canonicalKey = canonicalKey,
        chapterNumber = chapterNumber,
        aniListId = aniListId,
        malId = malId,
        kitsuId = kitsuId,
    )
}

@Serializable
data class BackupReaderSettings(
    val layout: String = ReaderLayout.CONTINUOUS_STRIP.key,
    val direction: String = ReaderDirection.TOP_TO_BOTTOM.key,
    val dualPage: String = DualPageMode.NONE.key,
    val overScrollChapter: Boolean = true,
    val trueColors: Boolean = true,
    val cropBorders: Boolean = false,
    val spacedPages: Boolean = false,
    val hidePage: Boolean = false,
    val horizontalSize: Boolean = true,
    val keepScreenOn: Boolean = false,
    val volumeButtons: Boolean = false,
    val wrapImages: Boolean = false,
    val manualZoom: Boolean = true,
    val dataSaverMode: String = DataSaverMode.DISABLED.key,
    val imageQuality: Int = 100,
    val skipJpeg: Boolean = false,
)

@Serializable
data class BackupSettings(
    val themeMode: String = ThemeMode.FLOWBORN_DARK.key,
    val accentPreset: String = AccentPreset.LAVENDER.key,
    val useDynamicColor: Boolean = false,
    val preferredLanguage: String = "en",
    val disabledSources: List<String> = emptyList(),
    val preferredProvider: String = ApiProvider.ANILIST.id,
    val activeProvider: String = ApiProvider.ANILIST.id,
    val autoFallbackEnabled: Boolean = true,
    val autoTrackerSync: Boolean = true,
    val discordRichPresenceEnabled: Boolean = true,
    val novelFontSizeSp: Float = 17f,
    val novelSerif: Boolean = true,
    val novelTheme: String = NovelReaderTheme.DARK.key,
    val reader: BackupReaderSettings = BackupReaderSettings(),
)

private fun LibraryEntity.toBackup() = BackupLibraryItem(
    mediaId = mediaId,
    title = title,
    cover = cover,
    banner = banner,
    kind = kind,
    format = format,
    status = status,
    readingStatus = readingStatus,
    chaptersTotal = chaptersTotal,
    averageScore = averageScore,
    savedAt = savedAt,
    canonicalKey = canonicalKey,
    aniListId = aniListId,
    malId = malId,
    kitsuId = kitsuId,
    chaptersRead = chaptersRead,
)

private fun HistoryEntity.toBackup() = BackupHistoryItem(
    mediaId = mediaId,
    title = title,
    cover = cover,
    itemId = itemId,
    chapterLabel = chapterLabel,
    sourceId = sourceId,
    pageIndex = pageIndex,
    totalPages = totalPages,
    updatedAt = updatedAt,
    canonicalKey = canonicalKey,
    chapterNumber = chapterNumber,
    aniListId = aniListId,
    malId = malId,
    kitsuId = kitsuId,
)

private fun ReaderSettings.toBackup() = BackupReaderSettings(
    layout = layout.key,
    direction = direction.key,
    dualPage = dualPage.key,
    overScrollChapter = overScrollChapter,
    trueColors = trueColors,
    cropBorders = cropBorders,
    spacedPages = spacedPages,
    hidePage = hidePage,
    horizontalSize = horizontalSize,
    keepScreenOn = keepScreenOn,
    volumeButtons = volumeButtons,
    wrapImages = wrapImages,
    manualZoom = manualZoom,
    dataSaverMode = dataSaverMode.key,
    imageQuality = imageQuality,
    skipJpeg = skipJpeg,
)

private fun UserSettings.toBackup() = BackupSettings(
    themeMode = themeMode.key,
    accentPreset = accentPreset.key,
    useDynamicColor = useDynamicColor,
    preferredLanguage = preferredLanguage,
    disabledSources = disabledSources.sorted(),
    preferredProvider = preferredProvider.id,
    activeProvider = activeProvider.id,
    autoFallbackEnabled = autoFallbackEnabled,
    autoTrackerSync = autoTrackerSync,
    discordRichPresenceEnabled = discordRichPresenceEnabled,
    novelFontSizeSp = novelFontSizeSp,
    novelSerif = novelSerif,
    novelTheme = novelTheme.key,
    reader = reader.toBackup(),
)

private fun BackupReaderSettings.toReaderSettings(): ReaderSettings = ReaderSettings(
    layout = ReaderLayout.entries.firstOrNull { it.key == layout } ?: ReaderLayout.CONTINUOUS_STRIP,
    direction = ReaderDirection.entries.firstOrNull { it.key == direction } ?: ReaderDirection.TOP_TO_BOTTOM,
    dualPage = DualPageMode.entries.firstOrNull { it.key == dualPage } ?: DualPageMode.NONE,
    overScrollChapter = overScrollChapter,
    trueColors = trueColors,
    cropBorders = cropBorders,
    spacedPages = spacedPages,
    hidePage = hidePage,
    horizontalSize = horizontalSize,
    keepScreenOn = keepScreenOn,
    volumeButtons = volumeButtons,
    wrapImages = wrapImages,
    manualZoom = manualZoom,
    dataSaverMode = DataSaverMode.entries.firstOrNull { it.key == dataSaverMode } ?: DataSaverMode.DISABLED,
    imageQuality = imageQuality.coerceIn(ReaderSettings.MIN_QUALITY, ReaderSettings.MAX_QUALITY),
    skipJpeg = skipJpeg,
).normalized()

private fun BackupSettings.toUserSettings(): UserSettings {
    val readerSettings = reader.toReaderSettings()
    return UserSettings(
        themeMode = ThemeMode.entries.firstOrNull { it.key == themeMode } ?: ThemeMode.FLOWBORN_DARK,
        accentPreset = AccentPreset.entries.firstOrNull { it.key == accentPreset } ?: AccentPreset.LAVENDER,
        useDynamicColor = useDynamicColor,
        readerMode = readerSettings.toLegacyReaderMode(),
        dataSaver = readerSettings.dataSaverMode != DataSaverMode.DISABLED,
        preferredLanguage = preferredLanguage,
        disabledSources = disabledSources.toSet(),
        preferredProvider = ApiProvider.fromId(preferredProvider),
        activeProvider = ApiProvider.fromId(activeProvider),
        autoFallbackEnabled = autoFallbackEnabled,
        autoTrackerSync = autoTrackerSync,
        discordRichPresenceEnabled = discordRichPresenceEnabled,
        novelFontSizeSp = novelFontSizeSp.coerceIn(13f, 26f),
        novelSerif = novelSerif,
        novelTheme = NovelReaderTheme.fromKey(novelTheme),
        reader = readerSettings,
    )
}
