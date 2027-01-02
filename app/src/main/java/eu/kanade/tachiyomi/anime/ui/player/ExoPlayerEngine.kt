package eu.kanade.tachiyomi.anime.ui.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import eu.kanade.tachiyomi.animesource.model.Video
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mihon.app.di.appGraph

/**
 * Media3 ExoPlayer fallback engine. Used when libmpv cannot be loaded on a device or when the
 * user prefers ExoPlayer.
 */
class ExoPlayerEngine(
    context: Context,
) : VideoPlayerEngine, Player.Listener {

    private val appContext = context.applicationContext
    private val networkHelper = appContext.appGraph.networkHelper
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(appContext)
        .setSeekBackIncrementMs(10_000L)
        .setSeekForwardIncrementMs(10_000L)
        .build()

    private val _state = MutableStateFlow(
        EngineState(supportsSubtitleTiming = false, isBuffering = true),
    )
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    override val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _bufferedMs = MutableStateFlow(0L)
    override val bufferedMs: StateFlow<Long> = _bufferedMs.asStateFlow()

    private var released = false
    private var loadRequested = false
    private var subtitleUserChoice = false
    private var subtitleOverrideApplied = false
    private var audioGroups: List<Tracks.Group> = emptyList()
    private var subtitleGroups: List<Tracks.Group> = emptyList()
    private var tickerJob: Job? = null

    init {
        exoPlayer.addListener(this)
        exoPlayer.playWhenReady = true
        tickerJob = scope.launch {
            while (isActive) {
                pollPosition()
                delay(TICK_INTERVAL_MS)
            }
        }
    }

    override fun load(video: Video, startPositionMs: Long) {
        if (released) return
        if (video.videoUrl.isBlank()) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isReady = false,
                    error = "Video link is empty",
                )
            }
            return
        }
        loadRequested = true
        subtitleUserChoice = false
        subtitleOverrideApplied = false
        audioGroups = emptyList()
        subtitleGroups = emptyList()
        _positionMs.value = startPositionMs.coerceAtLeast(0L)
        _bufferedMs.value = 0L
        _state.update {
            it.copy(
                isReady = false,
                isPlaying = false,
                isBuffering = true,
                ended = false,
                error = null,
                audioTracks = emptyList(),
                subtitleTracks = emptyList(),
                selectedAudioId = null,
                selectedSubtitleId = null,
                durationMs = 0L,
            )
        }
        try {
            val headerMap = video.headers
                ?.toMultimap()
                ?.mapValues { (_, values) -> values.joinToString(",") }
                .orEmpty()
            val userAgent = video.headers?.get("User-Agent")
                ?.takeIf { it.isNotBlank() }
                ?: networkHelper.defaultUserAgentProvider()
            val dataSourceFactory = OkHttpDataSource.Factory(networkHelper.client)
                .setDefaultRequestProperties(headerMap)
                .setUserAgent(userAgent)
            val mediaSource = DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(
                video.toMediaItem(),
            )
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setPreferredTextLanguage("en")
                .build()
            exoPlayer.setMediaSource(mediaSource, startPositionMs.coerceAtLeast(0L))
            exoPlayer.setPlaybackSpeed(_state.value.speed)
            exoPlayer.volume = _state.value.volume
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } catch (t: Throwable) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isReady = false,
                    error = t.message?.takeIf(String::isNotBlank) ?: "Unable to play this video",
                )
            }
        }
    }

    private fun Video.toMediaItem(): MediaItem {
        val builder = MediaItem.Builder().setUri(videoUrl)
        if (subtitleTracks.isNotEmpty()) {
            builder.setSubtitleConfigurations(
                subtitleTracks.mapIndexed { index, track ->
                    val configBuilder = MediaItem.SubtitleConfiguration.Builder(Uri.parse(track.url))
                        .setMimeType(subtitleMimeType(track.url))
                        .setLabel(track.lang.ifBlank { "Subtitle ${index + 1}" })
                    val language = track.lang.trim()
                    if (language.isNotEmpty()) configBuilder.setLanguage(language)
                    configBuilder.build()
                },
            )
        }
        return builder.build()
    }

    private fun subtitleMimeType(url: String): String {
        val path = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        return when {
            path.endsWith(".srt") || path.endsWith(".sub") -> MimeTypes.APPLICATION_SUBRIP
            path.endsWith(".ass") || path.endsWith(".ssa") -> "text/x-ssa"
            path.endsWith(".ttml") || path.endsWith(".xml") || path.endsWith(".dfxp") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.TEXT_VTT
        }
    }

    private fun pollPosition() {
        if (released) return
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        if (_positionMs.value != pos) _positionMs.value = pos
        val buffered = exoPlayer.bufferedPosition.coerceAtLeast(pos)
        if (_bufferedMs.value != buffered) _bufferedMs.value = buffered
        val duration = exoPlayer.duration
        if (duration > 0L && duration != C.TIME_UNSET && duration != _state.value.durationMs) {
            _state.update { it.copy(durationMs = duration) }
        }
        if (loadRequested && exoPlayer.playbackState == Player.STATE_READY && !_state.value.isReady) {
            _state.update { it.copy(isReady = true) }
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (released) return
        val ended = playbackState == Player.STATE_ENDED
        val ready = playbackState == Player.STATE_READY || ended
        val buffering = playbackState == Player.STATE_BUFFERING ||
            (playbackState == Player.STATE_IDLE && loadRequested && _state.value.error == null && !ended)
        val playerDuration = exoPlayer.duration
        val durationMs = if (playerDuration > 0L && playerDuration != C.TIME_UNSET) {
            playerDuration
        } else {
            _state.value.durationMs
        }
        _state.update {
            it.copy(
                isReady = ready,
                isBuffering = buffering && !ended,
                ended = ended,
                isPlaying = if (ended) false else it.isPlaying,
                durationMs = durationMs,
            )
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (released) return
        _state.update { state ->
            state.copy(isPlaying = isPlaying && !state.ended)
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        if (released) return
        loadRequested = false
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isReady = false,
                ended = false,
                error = error.message?.takeIf(String::isNotBlank) ?: "Playback error",
            )
        }
    }

    override fun onTracksChanged(tracks: Tracks) {
        if (released) return
        val audioGroupList = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        val subtitleGroupList = tracks.groups.filter {
            it.type == C.TRACK_TYPE_TEXT || it.type == C.TRACK_TYPE_IMAGE
        }
        audioGroups = audioGroupList
        subtitleGroups = subtitleGroupList

        val audioTracks = audioGroupList.mapIndexed { index, group ->
            val format = formatOf(group)
            TrackOption(
                id = "a:$index",
                label = format?.let { trackFormatLabel(it, "Audio ${index + 1}") } ?: "Audio ${index + 1}",
                language = format?.language.orEmpty(),
            )
        }
        val subtitleTracks = subtitleGroupList.mapIndexed { index, group ->
            val format = formatOf(group)
            TrackOption(
                id = "s:$index",
                label = format?.let { trackFormatLabel(it, "Subtitle ${index + 1}") } ?: "Subtitle ${index + 1}",
                language = format?.language.orEmpty(),
            )
        }
        val selectedAudio = audioGroupList.indexOfFirst { it.isSelected }
            .takeIf { it >= 0 }
            ?.let { "a:$it" }
        val selectedSubtitle = subtitleGroupList.indexOfFirst { it.isSelected }
            .takeIf { it >= 0 }
            ?.let { "s:$it" }

        _state.update { state ->
            state.copy(
                audioTracks = audioTracks,
                subtitleTracks = subtitleTracks,
                selectedAudioId = selectedAudio ?: state.selectedAudioId?.takeIf { id -> audioTracks.any { it.id == id } },
                // When subtitles are disabled no group is selected, which maps to null ("Off").
                selectedSubtitleId = if (subtitleUserChoice) {
                    state.selectedSubtitleId?.takeIf { id -> subtitleTracks.any { it.id == id } }
                } else {
                    selectedSubtitle
                },
            )
        }

        if (!subtitleUserChoice && !subtitleOverrideApplied && subtitleGroupList.isNotEmpty()) {
            val hasSelected = subtitleGroupList.any { it.isSelected }
            val englishIndex = subtitleGroupList.indexOfFirst { group ->
                val format = formatOf(group) ?: return@indexOfFirst false
                isEnglishFormat(format)
            }
            val selectedIndex = subtitleGroupList.indexOfFirst { it.isSelected }
            val targetIndex = when {
                englishIndex >= 0 && (!hasSelected || selectedIndex != englishIndex) -> englishIndex
                !hasSelected -> 0
                else -> -1
            }
            if (targetIndex >= 0) {
                subtitleOverrideApplied = true
                applySubtitleOverride(targetIndex)
            }
        }
    }

    private fun formatOf(group: Tracks.Group) = group.mediaTrackGroup.takeIf { it.length > 0 }?.getFormat(0)

    private fun trackFormatLabel(format: androidx.media3.common.Format, fallback: String): String {
        val label = format.label?.trim().orEmpty()
        val language = format.language?.trim().orEmpty()
        return formatTrackLabel(label, language, fallback)
    }

    private fun isEnglishFormat(format: androidx.media3.common.Format): Boolean {
        val lang = format.language.orEmpty().lowercase(Locale.ROOT)
        if (lang.startsWith("en") || lang == "eng") return true
        val label = format.label.orEmpty().lowercase(Locale.ROOT)
        return label.startsWith("english") || label.startsWith("eng ") || label == "eng"
    }

    private fun applySubtitleOverride(index: Int) {
        val group = subtitleGroups.getOrNull(index) ?: return
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
        _state.update { it.copy(selectedSubtitleId = "s:$index") }
    }

    override fun play() {
        if (released) return
        if (_state.value.ended) {
            exoPlayer.seekTo(0L)
            _state.update { it.copy(ended = false) }
        }
        exoPlayer.playWhenReady = true
    }

    override fun pause() {
        if (released) return
        exoPlayer.playWhenReady = false
    }

    override fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else play()
    }

    override fun seekTo(positionMs: Long) {
        if (released) return
        val target = positionMs.coerceAtLeast(0L)
        val duration = _state.value.durationMs
        val clamped = if (duration > 0L) target.coerceAtMost(duration) else target
        _positionMs.value = clamped
        val wasEnded = _state.value.ended
        exoPlayer.seekTo(clamped)
        if (wasEnded) {
            exoPlayer.playWhenReady = true
            _state.update { it.copy(ended = false) }
        }
    }

    override fun seekBy(deltaMs: Long) {
        seekTo(_positionMs.value + deltaMs)
    }

    override fun setSpeed(speed: Float) {
        if (released) return
        val clamped = speed.coerceIn(0.25f, 4f)
        exoPlayer.setPlaybackSpeed(clamped)
        _state.update { it.copy(speed = clamped) }
    }

    override fun setVolume(volume: Float) {
        if (released) return
        val clamped = volume.coerceIn(0f, 1f)
        exoPlayer.volume = clamped
        _state.update { it.copy(volume = clamped) }
    }

    override fun setSubtitleDelay(seconds: Float) {
        _state.update { it.copy(subtitleDelaySeconds = seconds) }
    }

    override fun setSubtitleScale(scale: Float) {
        _state.update { it.copy(subtitleScale = scale.coerceIn(0.5f, 2f)) }
    }

    override fun selectAudioTrack(id: String?) {
        if (released) return
        val index = id?.removePrefix("a:")?.toIntOrNull()
        val group = index?.let { audioGroups.getOrNull(it) }
        if (group != null) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
                .build()
        }
        _state.update { it.copy(selectedAudioId = id) }
    }

    override fun selectSubtitleTrack(id: String?) {
        if (released) return
        subtitleUserChoice = true
        subtitleOverrideApplied = true
        if (id == null) {
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                .buildUpon()
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                .build()
            _state.update { it.copy(selectedSubtitleId = null) }
            return
        }
        val index = id.removePrefix("s:").toIntOrNull() ?: return
        val group = subtitleGroups.getOrNull(index) ?: return
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            .build()
        _state.update { it.copy(selectedSubtitleId = id) }
    }

    override fun release() {
        if (released) return
        released = true
        tickerJob?.cancel()
        scope.cancel()
        runCatching {
            exoPlayer.removeListener(this)
            exoPlayer.release()
        }
    }

    companion object {
        private const val TICK_INTERVAL_MS = 200L
    }
}
