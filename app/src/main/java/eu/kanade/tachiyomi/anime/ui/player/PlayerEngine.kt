package eu.kanade.tachiyomi.anime.ui.player

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.animesource.model.Video
import kotlinx.coroutines.flow.StateFlow

@Immutable
data class TrackOption(
    val id: String,
    val label: String,
    val language: String = "",
    val isExternal: Boolean = false,
)

@Immutable
data class EngineState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isReady: Boolean = false,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val selectedAudioId: String? = null,
    val selectedSubtitleId: String? = null,
    val subtitleDelaySeconds: Float = 0f,
    val subtitleScale: Float = 1f,
    val supportsSubtitleTiming: Boolean = false,
    val error: String? = null,
    val ended: Boolean = false,
)

/**
 * Common playback contract shared by the libmpv and ExoPlayer engines.
 *
 * Position and buffer progress are exposed on their own flows so the rest of the player UI can
 * stay idle while playback advances. [state] only changes when control-relevant data changes.
 */
interface VideoPlayerEngine {
    val state: StateFlow<EngineState>
    val positionMs: StateFlow<Long>
    val bufferedMs: StateFlow<Long>

    fun load(video: Video, startPositionMs: Long)
    fun play()
    fun pause()
    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun seekBy(deltaMs: Long)
    fun setSpeed(speed: Float)
    fun setVolume(volume: Float)
    fun setSubtitleDelay(seconds: Float)
    fun setSubtitleScale(scale: Float)
    fun selectAudioTrack(id: String?)
    fun selectSubtitleTrack(id: String?)
    fun release()
}

internal fun formatTrackLabel(title: String, language: String, fallback: String): String {
    val cleanTitle = title.trim()
    val cleanLang = language.trim()
    return when {
        cleanTitle.isNotEmpty() && cleanLang.isNotEmpty() -> "$cleanTitle (${cleanLang.uppercase()})"
        cleanTitle.isNotEmpty() -> cleanTitle
        cleanLang.isNotEmpty() -> cleanLang.uppercase()
        else -> fallback
    }
}
