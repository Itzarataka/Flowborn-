package eu.kanade.tachiyomi.anime.ui.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Surface
import dev.jdtech.mpv.MPVLib
import eu.kanade.tachiyomi.animesource.model.Track
import eu.kanade.tachiyomi.animesource.model.Video
import java.util.Locale
import kotlin.math.roundToInt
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

/**
 * libmpv backed engine. The bundled MPVLib exposes a single process-wide mpv instance, so
 * [MpvSession] makes sure only one engine owns it at a time and stale instances never touch the
 * native handle after it has been destroyed.
 */
class MpvPlayerEngine(
    context: Context,
    private val defaultUserAgent: String,
) : VideoPlayerEngine {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(
        EngineState(supportsSubtitleTiming = true, subtitleDelaySeconds = 0f, subtitleScale = 1f),
    )
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    override val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _bufferedMs = MutableStateFlow(0L)
    override val bufferedMs: StateFlow<Long> = _bufferedMs.asStateFlow()

    private val generation: Int = MpvSession.start(appContext) { configureOptions() }

    @Volatile
    private var released = false

    @Volatile
    private var loaded = false
    private var loadRequested = false
    private var loadStartedAt = 0L
    private var errorReported = false
    private var lastTrackCount = -1
    private var autoSubtitleDone = false
    private var attachedSurface: Surface? = null

    private var currentVideo: Video? = null
    private var pendingSubtitles: List<Track> = emptyList()

    private var tickerJob: Job? = null

    private val eventObserver = object : MPVLib.EventObserver {
        override fun eventProperty(property: String) = Unit
        override fun eventProperty(property: String, value: Long) = Unit
        override fun eventProperty(property: String, value: Double) = Unit
        override fun eventProperty(property: String, value: Boolean) = Unit
        override fun eventProperty(property: String, value: String) = Unit

        override fun event(eventId: Int) {
            if (released || !MpvSession.isCurrent(generation)) return
            when (eventId) {
                MPVLib.MPV_EVENT_FILE_LOADED -> mainHandler.post { handleFileLoaded() }
                MPVLib.MPV_EVENT_END_FILE -> mainHandler.post { handleEndFile() }
            }
        }
    }

    private val logObserver = MPVLib.LogObserver { _, level, text ->
        if (released || level > MPVLib.MPV_LOG_LEVEL_ERROR) return@LogObserver
        if (!loadRequested || loaded || errorReported) return@LogObserver
        val lower = text.lowercase(Locale.ROOT)
        val fatal = lower.contains("failed to open") ||
            lower.contains("failed to recognize file format") ||
            lower.contains("failed to resolve") ||
            lower.contains("failed to initialize") ||
            lower.contains("can not open") ||
            lower.contains("cannot open") ||
            lower.contains("could not open") ||
            lower.contains("failed to load")
        if (fatal) {
            mainHandler.post { reportPlaybackError(cleanLogMessage(text)) }
        }
    }

    init {
        try {
            MPVLib.addObserver(eventObserver)
            MPVLib.addLogObserver(logObserver)
            MPVLib.setOptionString("force-window", "no")
            MPVLib.setOptionString("idle", "once")
            MPVLib.setOptionString("save-position-on-quit", "no")
            scope.launch {
                while (isActive) {
                    tick()
                    delay(TICK_INTERVAL_MS)
                }
            }.also { tickerJob = it }
        } catch (t: Throwable) {
            release()
            throw t
        }
    }

    private fun configureOptions() {
        MPVLib.setOptionString("config", "no")
        MPVLib.setOptionString("profile", "fast")
        MPVLib.setOptionString("gpu-shader-cache-dir", appContext.cacheDir.path)
        MPVLib.setOptionString("icc-cache-dir", appContext.cacheDir.path)
        MPVLib.setOptionString("vo", "gpu")
        MPVLib.setOptionString("gpu-context", "android")
        MPVLib.setOptionString("opengl-es", "yes")
        MPVLib.setOptionString("hwdec", "mediacodec,mediacodec-copy")
        MPVLib.setOptionString("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1")
        MPVLib.setOptionString("ao", "audiotrack,opensles")
        MPVLib.setOptionString("audio-set-media-role", "yes")
        MPVLib.setOptionString("tls-verify", "yes")
        MPVLib.setOptionString("cache", "yes")
        MPVLib.setOptionString("cache-on-disk", "no")
        MPVLib.setOptionString("demuxer-readahead-secs", "20")
        MPVLib.setOptionString("demuxer-max-bytes", (64L * 1024 * 1024).toString())
        MPVLib.setOptionString("demuxer-max-back-bytes", (32L * 1024 * 1024).toString())
        MPVLib.setOptionString("network-timeout", "30")
        MPVLib.setOptionString("autosync", "30")
        MPVLib.setOptionString("af", "scaletempo2=max-speed=8")
        MPVLib.setOptionString("osc", "no")
        MPVLib.setOptionString("osd-level", "0")
        MPVLib.setOptionString("input-default-bindings", "no")
        MPVLib.setOptionString("input-vo-keyboard", "no")
        MPVLib.setOptionString("sub-auto", "no")
        MPVLib.setOptionString("sub-ass-override", "scale")
        MPVLib.setOptionString("sub-scale-with-window", "yes")
        MPVLib.setOptionString("keep-open", "no")
        MPVLib.setOptionString("force-window", "no")
        MPVLib.setOptionString("user-agent", defaultUserAgent)
        MPVLib.setOptionString("slang", "en,eng,english")
        MPVLib.setOptionString("alang", "jpn,ja,japanese,en,eng,english")
    }

    fun attachSurface(surface: Surface) {
        if (released || !MpvSession.isCurrent(generation)) return
        runCatching {
            attachedSurface = surface
            MPVLib.attachSurface(surface)
            MPVLib.setOptionString("force-window", "yes")
            MPVLib.setPropertyString("vo", "gpu")
        }
    }

    fun resizeSurface(width: Int, height: Int) {
        if (released || !MpvSession.isCurrent(generation) || width <= 0 || height <= 0) return
        runCatching {
            MPVLib.setPropertyString("android-surface-size", "${width}x$height")
        }
    }

    fun detachSurface() {
        if (!released && MpvSession.isCurrent(generation)) {
            runCatching {
                MPVLib.setPropertyString("vo", "null")
                MPVLib.setPropertyString("force-window", "no")
                MPVLib.detachSurface()
            }
        }
        attachedSurface = null
    }

    override fun load(video: Video, startPositionMs: Long) {
        if (released || !MpvSession.isCurrent(generation)) return
        if (video.videoUrl.isBlank()) {
            reportPlaybackError("Video link is empty")
            return
        }
        currentVideo = video
        pendingSubtitles = video.subtitleTracks
        loaded = false
        loadRequested = true
        loadStartedAt = SystemClock.elapsedRealtime()
        errorReported = false
        lastTrackCount = -1
        autoSubtitleDone = false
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
        runCatching {
            val headerFields = buildHeaderFields(video.headers)
            MPVLib.setOptionString("http-header-fields", headerFields)
            video.mpvArgs.forEach { (key, value) ->
                val name = key.trim().removePrefix("--")
                if (name.isNotEmpty()) {
                    runCatching { MPVLib.setOptionString(name, value) }
                }
            }
            if (startPositionMs > 0L) {
                MPVLib.setOptionString("start", formatSeconds(startPositionMs / 1000.0))
            } else {
                MPVLib.setOptionString("start", "none")
            }
            MPVLib.setPropertyBoolean("pause", false)
            MPVLib.setPropertyDouble("speed", _state.value.speed.toDouble())
            MPVLib.setPropertyDouble("volume", (_state.value.volume * 100.0).toDouble())
            MPVLib.command(arrayOf("loadfile", video.videoUrl, "replace"))
        }.onFailure {
            reportPlaybackError("Unable to start libmpv: ${it.message.orEmpty()}".trim())
        }
    }

    private fun buildHeaderFields(headers: okhttp3.Headers?): String {
        val result = mutableListOf<String>()
        var hasUserAgent = false
        headers?.forEach { (name, value) ->
            if (name.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
            val sanitized = value.replace('\n', ' ').replace('\r', ' ').trim()
            if (sanitized.isNotEmpty()) result += "$name: $sanitized"
        }
        if (!hasUserAgent && defaultUserAgent.isNotBlank()) {
            result += "User-Agent: $defaultUserAgent"
        }
        return result.joinToString(",")
    }

    private fun handleFileLoaded() {
        if (released || !MpvSession.isCurrent(generation) || !loadRequested) return
        loaded = true
        autoSubtitleDone = false
        runCatching {
            MPVLib.setOptionString("start", "none")
            MPVLib.setPropertyDouble("speed", _state.value.speed.toDouble())
            MPVLib.setPropertyDouble("volume", (_state.value.volume * 100.0).toDouble())
            applySubtitleSettings()
        }
        addPendingSubtitles()
        refreshTracks()
        val durationMs = readDurationMs()
        _state.update {
            it.copy(
                isReady = true,
                isBuffering = false,
                ended = false,
                error = null,
                durationMs = durationMs,
            )
        }
        mainHandler.postDelayed({
            if (!released && !autoSubtitleDone) chooseDefaultSubtitle()
        }, DEFAULT_SUBTITLE_DELAY_MS)
    }

    private fun handleEndFile() {
        if (released || !MpvSession.isCurrent(generation) || !loaded || !loadRequested) return
        val eof = runCatching { MPVLib.getPropertyBoolean("eof-reached") }.getOrNull() ?: true
        val duration = _state.value.durationMs
        val nearEnd = duration > 0L && _positionMs.value >= duration - 1_500L
        loaded = false
        if (eof || nearEnd) {
            loadRequested = false
            if (duration > 0L) _positionMs.value = duration
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    ended = true,
                )
            }
        } else {
            reportPlaybackError("Playback stopped unexpectedly")
        }
    }

    private fun addPendingSubtitles() {
        if (pendingSubtitles.isEmpty()) return
        pendingSubtitles.forEachIndexed { index, track ->
            val title = track.lang.ifBlank { "Subtitle ${index + 1}" }
            val language = normalizeLanguage(track.lang)
            runCatching {
                MPVLib.command(arrayOf("sub-add", track.url, "auto", title, language))
            }
        }
        pendingSubtitles = emptyList()
    }

    private fun chooseDefaultSubtitle() {
        if (released || autoSubtitleDone) return
        refreshTracks()
        val tracks = _state.value.subtitleTracks
        if (tracks.isEmpty()) return
        autoSubtitleDone = true
        val preferred = tracks.firstOrNull { isEnglishTrack(it) }
            ?: tracks.firstOrNull { it.id == _state.value.selectedSubtitleId }
            ?: tracks.first()
        if (_state.value.selectedSubtitleId != preferred.id) {
            runCatching { MPVLib.setPropertyString("sid", preferred.id) }
            _state.update { it.copy(selectedSubtitleId = preferred.id) }
        }
    }

    private fun isEnglishTrack(track: TrackOption): Boolean {
        val lang = track.language.lowercase(Locale.ROOT)
        if (lang.startsWith("en") || lang == "eng") return true
        val label = track.label.lowercase(Locale.ROOT)
        return label.startsWith("english") || label.startsWith("eng ") || label == "eng"
    }

    private fun applySubtitleSettings() {
        val current = _state.value
        runCatching {
            MPVLib.setPropertyDouble("sub-delay", current.subtitleDelaySeconds.toDouble())
            MPVLib.setPropertyDouble("sub-scale", current.subtitleScale.coerceIn(0.5f, 2.0f).toDouble())
            MPVLib.setPropertyDouble("sub-font-size", (55f * current.subtitleScale).coerceIn(20f, 160f).toDouble())
        }
    }

    private fun tick() {
        if (released || !MpvSession.isCurrent(generation)) return
        if (!loaded && !loadRequested) return
        val currentState = _state.value
        val durationMs = readDurationMs()
        val timePos = readDouble("time-pos")
        val paused = readBoolean("pause") ?: false
        val pausedForCache = readBoolean("paused-for-cache") ?: false
        val seeking = readBoolean("seeking") ?: false
        val eof = readBoolean("eof-reached") ?: false
        val cacheTime = readDouble("demuxer-cache-time")

        if (loadRequested && !loaded && !errorReported &&
            SystemClock.elapsedRealtime() - loadStartedAt > LOAD_TIMEOUT_MS
        ) {
            reportPlaybackError("Timed out while loading video")
            return
        }

        // When mpv unloads a finished file, time-pos/duration become unavailable even if the
        // end-file event was missed.
        val unloaded = loaded && timePos == null && durationMs == 0L &&
            SystemClock.elapsedRealtime() - loadStartedAt > 2_000L
        val endedNow = loaded && (eof || unloaded)

        if (loaded && !endedNow) {
            timePos?.let { seconds ->
                val ms = (seconds * 1000.0).toLong().coerceAtLeast(0L)
                if (_positionMs.value != ms) _positionMs.value = ms
            }
            cacheTime?.let { seconds ->
                val ms = (seconds * 1000.0).toLong().coerceAtLeast(_positionMs.value)
                if (_bufferedMs.value != ms) _bufferedMs.value = ms
            }
        }

        val trackCount = runCatching { MPVLib.getPropertyInt("track-list/count") }.getOrNull() ?: -1
        if (trackCount != lastTrackCount) {
            lastTrackCount = trackCount
            refreshTracks()
        }
        if (loaded && !autoSubtitleDone && SystemClock.elapsedRealtime() - loadStartedAt > DEFAULT_SUBTITLE_DELAY_MS) {
            chooseDefaultSubtitle()
        }

        val isBuffering = when {
            loaded -> pausedForCache || seeking
            endedNow || currentState.ended -> false
            else -> loadRequested && !errorReported
        }
        val isPlaying = loaded && !paused && !pausedForCache && !seeking && !endedNow
        val volume = readDouble("volume")?.div(100.0)?.toFloat() ?: currentState.volume
        val speed = readDouble("speed")?.toFloat() ?: currentState.speed

        if (endedNow) {
            loaded = false
            loadRequested = false
            if (currentState.durationMs > 0L) _positionMs.value = currentState.durationMs
        }

        val newState = currentState.copy(
            isPlaying = isPlaying && !endedNow,
            isBuffering = isBuffering && !endedNow,
            durationMs = if (durationMs > 0L) durationMs else currentState.durationMs,
            volume = volume.coerceIn(0f, 1f),
            speed = speed,
            ended = currentState.ended || endedNow,
        )
        if (newState != currentState) {
            _state.value = newState
        }
    }

    private fun refreshTracks() {
        if (released || !MpvSession.isCurrent(generation)) return
        val count = runCatching { MPVLib.getPropertyInt("track-list/count") }.getOrNull() ?: return
        val audio = mutableListOf<TrackOption>()
        val subtitles = mutableListOf<TrackOption>()
        var selectedAudio: String? = null
        var selectedSubtitle: String? = null
        var audioIndex = 0
        var subtitleIndex = 0
        for (index in 0 until count) {
            val type = readString("track-list/$index/type") ?: continue
            val id = runCatching { MPVLib.getPropertyInt("track-list/$index/id") }.getOrNull() ?: continue
            val title = readString("track-list/$index/title").orEmpty()
            val lang = readString("track-list/$index/lang").orEmpty()
            val external = readBoolean("track-list/$index/external") ?: false
            val selected = readBoolean("track-list/$index/selected") ?: false
            when (type) {
                "audio" -> {
                    audioIndex += 1
                    val idString = id.toString()
                    audio += TrackOption(
                        id = idString,
                        label = formatTrackLabel(title, lang, "Audio $audioIndex"),
                        language = lang,
                        isExternal = external,
                    )
                    if (selected) selectedAudio = idString
                }
                "sub" -> {
                    subtitleIndex += 1
                    val idString = id.toString()
                    subtitles += TrackOption(
                        id = idString,
                        label = formatTrackLabel(title, lang, "Subtitle $subtitleIndex"),
                        language = lang,
                        isExternal = external,
                    )
                    if (selected) selectedSubtitle = idString
                }
            }
        }
        _state.update { state ->
            state.copy(
                audioTracks = audio,
                subtitleTracks = subtitles,
                selectedAudioId = selectedAudio ?: state.selectedAudioId?.takeIf { id -> audio.any { it.id == id } },
                selectedSubtitleId = selectedSubtitle ?: state.selectedSubtitleId?.takeIf { id -> subtitles.any { it.id == id } },
            )
        }
    }

    private fun readDurationMs(): Long {
        val seconds = readDouble("duration/full") ?: readDouble("duration") ?: return 0L
        if (seconds.isNaN() || seconds <= 0.0) return 0L
        return (seconds * 1000.0).toLong()
    }

    private fun readDouble(property: String): Double? {
        return runCatching { MPVLib.getPropertyDouble(property) }.getOrNull()?.takeIf { !it.isNaN() }
    }

    private fun readBoolean(property: String): Boolean? {
        return runCatching { MPVLib.getPropertyBoolean(property) }.getOrNull()
    }

    private fun readString(property: String): String? {
        return runCatching { MPVLib.getPropertyString(property) }.getOrNull()
    }

    private fun reportPlaybackError(message: String) {
        if (released) return
        errorReported = true
        loadRequested = false
        loaded = false
        runCatching { MPVLib.command(arrayOf("stop")) }
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isReady = false,
                ended = false,
                error = message.takeIf(String::isNotBlank) ?: "Unable to play this video",
            )
        }
    }

    override fun play() {
        if (released) return
        if (_state.value.ended) {
            currentVideo?.let { load(it, 0L) }
            return
        }
        runCatching { MPVLib.setPropertyBoolean("pause", false) }
        _state.update { it.copy(isPlaying = true) }
    }

    override fun pause() {
        if (released) return
        runCatching { MPVLib.setPropertyBoolean("pause", true) }
        _state.update { it.copy(isPlaying = false) }
    }

    override fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else play()
    }

    override fun seekTo(positionMs: Long) {
        if (released) return
        val target = positionMs.coerceAtLeast(0L)
        if (_state.value.ended) {
            currentVideo?.let { load(it, target) }
            return
        }
        val duration = _state.value.durationMs
        val clamped = if (duration > 0L) target.coerceAtMost(duration) else target
        _positionMs.value = clamped
        runCatching {
            MPVLib.command(arrayOf("seek", formatSeconds(clamped / 1000.0), "absolute"))
        }
    }

    override fun seekBy(deltaMs: Long) {
        seekTo(_positionMs.value + deltaMs)
    }

    override fun setSpeed(speed: Float) {
        if (released) return
        val clamped = speed.coerceIn(0.25f, 4f)
        runCatching { MPVLib.setPropertyDouble("speed", clamped.toDouble()) }
        _state.update { it.copy(speed = clamped) }
    }

    override fun setVolume(volume: Float) {
        if (released) return
        val clamped = volume.coerceIn(0f, 1f)
        runCatching { MPVLib.setPropertyDouble("volume", (clamped * 100.0).toDouble()) }
        _state.update { it.copy(volume = clamped) }
    }

    override fun setSubtitleDelay(seconds: Float) {
        if (released) return
        runCatching { MPVLib.setPropertyDouble("sub-delay", seconds.toDouble()) }
        _state.update { it.copy(subtitleDelaySeconds = seconds) }
    }

    override fun setSubtitleScale(scale: Float) {
        if (released) return
        val clamped = scale.coerceIn(0.5f, 2f)
        runCatching {
            MPVLib.setPropertyDouble("sub-scale", clamped.toDouble())
            MPVLib.setPropertyDouble("sub-font-size", (55f * clamped).coerceIn(20f, 160f).toDouble())
        }
        _state.update { it.copy(subtitleScale = clamped) }
    }

    override fun selectAudioTrack(id: String?) {
        if (released) return
        val value = id ?: "auto"
        runCatching { MPVLib.setPropertyString("aid", value) }
        _state.update { it.copy(selectedAudioId = id) }
        mainHandler.postDelayed({
            if (!released) refreshTracks()
        }, 150)
    }

    override fun selectSubtitleTrack(id: String?) {
        if (released) return
        autoSubtitleDone = true
        val value = id ?: "no"
        runCatching { MPVLib.setPropertyString("sid", value) }
        _state.update { it.copy(selectedSubtitleId = id) }
        mainHandler.postDelayed({
            if (!released) refreshTracks()
        }, 150)
    }

    fun executeCommand(vararg args: String) {
        if (released) return
        runCatching { MPVLib.command(arrayOf(*args)) }
    }

    override fun release() {
        if (released) return
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        tickerJob?.cancel()
        scope.cancel()
        runCatching { MPVLib.removeObserver(eventObserver) }
        runCatching { MPVLib.removeLogObserver(logObserver) }
        if (attachedSurface != null) {
            if (MpvSession.isCurrent(generation)) {
                runCatching {
                    MPVLib.setPropertyString("vo", "null")
                    MPVLib.setPropertyString("force-window", "no")
                    MPVLib.detachSurface()
                }
            }
            attachedSurface = null
        }
        MpvSession.release(generation)
    }

    private fun cleanLogMessage(text: String): String {
        return text.lineSequence().firstOrNull()?.trim()?.take(180)
            ?.takeIf { it.isNotEmpty() }
            ?: "Unable to play this video"
    }

    private fun normalizeLanguage(lang: String): String {
        val value = lang.trim()
        if (value.isEmpty()) return ""
        // mpv expects ISO 639-1/2 tags. Map common full names from extensions.
        return when (value.lowercase(Locale.ROOT)) {
            "english" -> "en"
            "japanese" -> "ja"
            "indonesian" -> "id"
            "spanish" -> "es"
            "french" -> "fr"
            "german" -> "de"
            "portuguese" -> "pt"
            "russian" -> "ru"
            "arabic" -> "ar"
            "hindi" -> "hi"
            "korean" -> "ko"
            "chinese" -> "zh"
            "italian" -> "it"
            else -> if (value.length <= 8) value else ""
        }
    }

    private fun formatSeconds(seconds: Double): String =
        String.format(Locale.US, "%.3f", seconds.coerceAtLeast(0.0))

    companion object {
        private const val TICK_INTERVAL_MS = 200L
        private const val LOAD_TIMEOUT_MS = 25_000L
        private const val DEFAULT_SUBTITLE_DELAY_MS = 350L
    }
}

/**
 * Owns the single process-wide libmpv instance exposed by MPVLib.
 */
private object MpvSession {
    private val lock = Any()
    private var generation = 0
    private var initialized = false

    fun start(context: Context, configure: () -> Unit): Int = synchronized(lock) {
        if (initialized) {
            runCatching { MPVLib.destroy() }
            initialized = false
        }
        generation += 1
        val current = generation
        try {
            MPVLib.create(context)
            configure()
            MPVLib.init()
            initialized = true
            current
        } catch (t: Throwable) {
            runCatching { MPVLib.destroy() }
            throw t
        }
    }

    fun release(generation: Int) = synchronized(lock) {
        if (initialized && this.generation == generation) {
            initialized = false
            runCatching { MPVLib.destroy() }
        }
    }

    fun isCurrent(generation: Int): Boolean = synchronized(lock) {
        initialized && this.generation == generation
    }
}
