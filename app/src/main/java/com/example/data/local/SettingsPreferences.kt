package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "flowborn_settings")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.FLOWBORN_DARK,
    val accentPreset: AccentPreset = AccentPreset.LAVENDER,
    val useDynamicColor: Boolean = false,
    val readerMode: ReaderMode = ReaderMode.WEBTOON,
    val dataSaver: Boolean = false,
    val preferredLanguage: String = "en",
    val disabledSources: Set<String> = emptySet(),
    val preferredProvider: ApiProvider = ApiProvider.ANILIST,
    val activeProvider: ApiProvider = ApiProvider.ANILIST,
    val autoFallbackEnabled: Boolean = true,
    val autoTrackerSync: Boolean = true,
    val discordRichPresenceEnabled: Boolean = true,
    val lastTrackerSyncMs: Long = 0L,
    val novelFontSizeSp: Float = 17f,
    val novelSerif: Boolean = true,
    val novelTheme: NovelReaderTheme = NovelReaderTheme.DARK,
    val reader: ReaderSettings = ReaderSettings(),
)

class SettingsPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val READER_MODE = stringPreferencesKey("reader_mode")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val DISABLED_SOURCES = stringSetPreferencesKey("disabled_sources")
        val PREFERRED_PROVIDER = stringPreferencesKey("preferred_api_provider")
        val ACTIVE_PROVIDER = stringPreferencesKey("active_api_provider")
        val AUTO_FALLBACK = booleanPreferencesKey("auto_fallback_enabled")
        val AUTO_TRACKER_SYNC = booleanPreferencesKey("auto_tracker_sync")
        val DISCORD_RPC_ENABLED = booleanPreferencesKey("discord_rpc_enabled")
        val LAST_TRACKER_SYNC_MS = longPreferencesKey("last_tracker_sync_ms")
        val NOVEL_FONT_SIZE = floatPreferencesKey("novel_font_size_sp")
        val NOVEL_SERIF = booleanPreferencesKey("novel_serif")
        val NOVEL_THEME = stringPreferencesKey("novel_reader_theme")

        val READER_LAYOUT = stringPreferencesKey("reader_layout")
        val READER_DIRECTION = stringPreferencesKey("reader_direction")
        val READER_DUAL_PAGE = stringPreferencesKey("reader_dual_page")
        val READER_OVER_SCROLL = booleanPreferencesKey("reader_over_scroll_chapter")
        val READER_TRUE_COLORS = booleanPreferencesKey("reader_true_colors")
        val READER_CROP_BORDERS = booleanPreferencesKey("reader_crop_borders")
        val READER_SPACED_PAGES = booleanPreferencesKey("reader_spaced_pages")
        val READER_HIDE_PAGE = booleanPreferencesKey("reader_hide_page")
        val READER_HORIZONTAL_SIZE = booleanPreferencesKey("reader_horizontal_size")
        val READER_KEEP_SCREEN_ON = booleanPreferencesKey("reader_keep_screen_on")
        val READER_VOLUME_BUTTONS = booleanPreferencesKey("reader_volume_buttons")
        val READER_TAP_TO_TURN_PAGE = booleanPreferencesKey("reader_tap_to_turn_page")
        val READER_WRAP_IMAGES = booleanPreferencesKey("reader_wrap_images")
        val READER_MANUAL_ZOOM = booleanPreferencesKey("reader_manual_zoom")
        val READER_DATA_SAVER_MODE = stringPreferencesKey("reader_data_saver_mode")
        val READER_IMAGE_QUALITY = intPreferencesKey("reader_image_quality")
        val READER_SKIP_JPEG = booleanPreferencesKey("reader_skip_jpeg")
    }

    suspend fun settingsFlowSnapshot(): UserSettings = settingsFlow.first()

    suspend fun applyBackupSettings(settings: UserSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = settings.themeMode.key
            prefs[Keys.ACCENT_PRESET] = settings.accentPreset.key
            prefs[Keys.DYNAMIC_COLOR] = settings.useDynamicColor
            prefs[Keys.READER_MODE] = settings.readerMode.key
            prefs[Keys.DATA_SAVER] = settings.dataSaver
            prefs[Keys.PREFERRED_LANGUAGE] = settings.preferredLanguage
            prefs[Keys.DISABLED_SOURCES] = settings.disabledSources
            prefs[Keys.PREFERRED_PROVIDER] = settings.preferredProvider.id
            prefs[Keys.ACTIVE_PROVIDER] = settings.activeProvider.id
            prefs[Keys.AUTO_FALLBACK] = settings.autoFallbackEnabled
            prefs[Keys.AUTO_TRACKER_SYNC] = settings.autoTrackerSync
            prefs[Keys.DISCORD_RPC_ENABLED] = settings.discordRichPresenceEnabled
            prefs[Keys.NOVEL_FONT_SIZE] = settings.novelFontSizeSp.coerceIn(13f, 26f)
            prefs[Keys.NOVEL_SERIF] = settings.novelSerif
            prefs[Keys.NOVEL_THEME] = settings.novelTheme.key
            prefs.writeReaderSettings(settings.reader)
        }
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val reader = readerSettingsFrom(prefs)
        UserSettings(
            themeMode = ThemeMode.entries.firstOrNull { it.key == prefs[Keys.THEME_MODE] }
                ?: ThemeMode.FLOWBORN_DARK,
            accentPreset = AccentPreset.entries.firstOrNull { it.key == prefs[Keys.ACCENT_PRESET] }
                ?: AccentPreset.LAVENDER,
            useDynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            readerMode = ReaderMode.fromKey(prefs[Keys.READER_MODE]),
            dataSaver = reader.dataSaverMode != DataSaverMode.DISABLED,
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "en",
            disabledSources = prefs[Keys.DISABLED_SOURCES] ?: emptySet(),
            preferredProvider = ApiProvider.fromId(prefs[Keys.PREFERRED_PROVIDER]),
            activeProvider = ApiProvider.fromId(
                prefs[Keys.ACTIVE_PROVIDER] ?: prefs[Keys.PREFERRED_PROVIDER]
            ),
            autoFallbackEnabled = prefs[Keys.AUTO_FALLBACK] ?: true,
            autoTrackerSync = prefs[Keys.AUTO_TRACKER_SYNC] ?: true,
            discordRichPresenceEnabled = prefs[Keys.DISCORD_RPC_ENABLED] ?: true,
            lastTrackerSyncMs = prefs[Keys.LAST_TRACKER_SYNC_MS] ?: 0L,
            novelFontSizeSp = (prefs[Keys.NOVEL_FONT_SIZE] ?: 17f).coerceIn(13f, 26f),
            novelSerif = prefs[Keys.NOVEL_SERIF] ?: true,
            novelTheme = NovelReaderTheme.fromKey(prefs[Keys.NOVEL_THEME]),
            reader = reader,
        )
    }

    private fun readerSettingsFrom(prefs: Preferences): ReaderSettings {
        val legacyMode = ReaderMode.fromKey(prefs[Keys.READER_MODE])
        val layout = prefs[Keys.READER_LAYOUT]?.let { stored ->
            ReaderLayout.entries.firstOrNull { it.key == stored }
        } ?: when (legacyMode) {
            ReaderMode.WEBTOON -> ReaderLayout.CONTINUOUS_STRIP
            ReaderMode.RTL_MANGA, ReaderMode.LTR_PAGED -> ReaderLayout.DUAL_PAGE
        }
        val direction = prefs[Keys.READER_DIRECTION]?.let { stored ->
            ReaderDirection.entries.firstOrNull { it.key == stored }
        } ?: when (legacyMode) {
            ReaderMode.RTL_MANGA -> ReaderDirection.RIGHT_TO_LEFT
            ReaderMode.LTR_PAGED -> ReaderDirection.LEFT_TO_RIGHT
            ReaderMode.WEBTOON -> ReaderDirection.TOP_TO_BOTTOM
        }
        val dataSaverMode = prefs[Keys.READER_DATA_SAVER_MODE]?.let { stored ->
            DataSaverMode.entries.firstOrNull { it.key == stored }
        } ?: if (prefs[Keys.DATA_SAVER] == true) DataSaverMode.AUTOMATIC else DataSaverMode.DISABLED

        return ReaderSettings(
            layout = layout,
            direction = direction,
            dualPage = DualPageMode.fromKey(prefs[Keys.READER_DUAL_PAGE]),
            overScrollChapter = prefs[Keys.READER_OVER_SCROLL] ?: true,
            trueColors = prefs[Keys.READER_TRUE_COLORS] ?: true,
            cropBorders = prefs[Keys.READER_CROP_BORDERS] ?: false,
            spacedPages = prefs[Keys.READER_SPACED_PAGES] ?: false,
            hidePage = prefs[Keys.READER_HIDE_PAGE] ?: false,
            horizontalSize = prefs[Keys.READER_HORIZONTAL_SIZE] ?: true,
            keepScreenOn = prefs[Keys.READER_KEEP_SCREEN_ON] ?: false,
            volumeButtons = prefs[Keys.READER_VOLUME_BUTTONS] ?: false,
            tapToTurnPage = prefs[Keys.READER_TAP_TO_TURN_PAGE] ?: false,
            wrapImages = prefs[Keys.READER_WRAP_IMAGES] ?: false,
            manualZoom = prefs[Keys.READER_MANUAL_ZOOM] ?: true,
            dataSaverMode = dataSaverMode,
            imageQuality = (prefs[Keys.READER_IMAGE_QUALITY] ?: 100)
                .coerceIn(ReaderSettings.MIN_QUALITY, ReaderSettings.MAX_QUALITY),
            skipJpeg = prefs[Keys.READER_SKIP_JPEG] ?: false,
        ).normalized()
    }

    private fun MutablePreferences.writeReaderSettings(settings: ReaderSettings) {
        val normalized = settings.normalized()
        this[Keys.READER_LAYOUT] = normalized.layout.key
        this[Keys.READER_DIRECTION] = normalized.direction.key
        this[Keys.READER_DUAL_PAGE] = normalized.dualPage.key
        this[Keys.READER_OVER_SCROLL] = normalized.overScrollChapter
        this[Keys.READER_TRUE_COLORS] = normalized.trueColors
        this[Keys.READER_CROP_BORDERS] = normalized.cropBorders
        this[Keys.READER_SPACED_PAGES] = normalized.spacedPages
        this[Keys.READER_HIDE_PAGE] = normalized.hidePage
        this[Keys.READER_HORIZONTAL_SIZE] = normalized.horizontalSize
        this[Keys.READER_KEEP_SCREEN_ON] = normalized.keepScreenOn
        this[Keys.READER_VOLUME_BUTTONS] = normalized.volumeButtons
        this[Keys.READER_TAP_TO_TURN_PAGE] = normalized.tapToTurnPage
        this[Keys.READER_WRAP_IMAGES] = normalized.wrapImages
        this[Keys.READER_MANUAL_ZOOM] = normalized.manualZoom
        this[Keys.READER_DATA_SAVER_MODE] = normalized.dataSaverMode.key
        this[Keys.READER_IMAGE_QUALITY] = normalized.imageQuality
        this[Keys.READER_SKIP_JPEG] = normalized.skipJpeg
        this[Keys.READER_MODE] = normalized.toLegacyReaderMode().key
        this[Keys.DATA_SAVER] = normalized.dataSaverMode != DataSaverMode.DISABLED
    }

    suspend fun updateReaderSettings(transform: (ReaderSettings) -> ReaderSettings) {
        context.dataStore.edit { prefs ->
            prefs.writeReaderSettings(transform(readerSettingsFrom(prefs)))
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.dataStore.edit { it[Keys.ACCENT_PRESET] = preset.key }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setReaderMode(mode: ReaderMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.READER_MODE] = mode.key
            val current = readerSettingsFrom(prefs)
            prefs[Keys.READER_LAYOUT] = when (mode) {
                ReaderMode.WEBTOON -> ReaderLayout.CONTINUOUS_STRIP
                ReaderMode.RTL_MANGA, ReaderMode.LTR_PAGED -> ReaderLayout.DUAL_PAGE
            }.key
            prefs[Keys.READER_DIRECTION] = when (mode) {
                ReaderMode.RTL_MANGA -> ReaderDirection.RIGHT_TO_LEFT
                ReaderMode.LTR_PAGED -> ReaderDirection.LEFT_TO_RIGHT
                ReaderMode.WEBTOON -> current.direction
            }.key
        }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DATA_SAVER] = enabled
            prefs[Keys.READER_DATA_SAVER_MODE] =
                if (enabled) DataSaverMode.AUTOMATIC.key else DataSaverMode.DISABLED.key
        }
    }

    suspend fun setPreferredLanguage(lang: String) {
        context.dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = lang }
    }

    suspend fun setPreferredProvider(provider: ApiProvider) {
        context.dataStore.edit { it[Keys.PREFERRED_PROVIDER] = provider.id }
    }

    suspend fun setActiveProvider(provider: ApiProvider) {
        context.dataStore.edit { it[Keys.ACTIVE_PROVIDER] = provider.id }
    }

    suspend fun setAutoFallbackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_FALLBACK] = enabled }
    }

    suspend fun setAutoTrackerSync(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_TRACKER_SYNC] = enabled }
    }

    suspend fun setDiscordRichPresenceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DISCORD_RPC_ENABLED] = enabled }
    }

    suspend fun setLastTrackerSyncMs(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_TRACKER_SYNC_MS] = timestampMs }
    }

    suspend fun setNovelFontSize(sizeSp: Float) {
        context.dataStore.edit { it[Keys.NOVEL_FONT_SIZE] = sizeSp.coerceIn(13f, 26f) }
    }

    suspend fun setNovelSerif(serif: Boolean) {
        context.dataStore.edit { it[Keys.NOVEL_SERIF] = serif }
    }

    suspend fun setNovelTheme(theme: NovelReaderTheme) {
        context.dataStore.edit { it[Keys.NOVEL_THEME] = theme.key }
    }

    suspend fun toggleSource(sourceId: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DISABLED_SOURCES] ?: emptySet()
            prefs[Keys.DISABLED_SOURCES] = if (enabled) current - sourceId else current + sourceId
        }
    }
}
