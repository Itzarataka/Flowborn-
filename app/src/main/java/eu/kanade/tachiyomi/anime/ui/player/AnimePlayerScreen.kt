package eu.kanade.tachiyomi.anime.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.tachiyomi.anime.data.AnimeEpisode
import eu.kanade.tachiyomi.animesource.model.ChapterType
import eu.kanade.tachiyomi.animesource.model.TimeStamp
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import mihon.app.di.appGraph
import mihon.core.navigation.AnimePlayerRoute
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Brightness6
import mihon.icons.materialsymbols.rounded.Error
import mihon.icons.materialsymbols.rounded.LockOpen
import mihon.icons.materialsymbols.rounded.VolumeOff
import mihon.icons.materialsymbols.rounded.VolumeUp
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun AnimePlayerScreen(
    animeId: Long,
    episodeUrl: String,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val viewModel = assistedMetroViewModel<AnimePlayerViewModel, AnimePlayerViewModel.Factory> {
        create(animeId = animeId, episodeUrl = episodeUrl)
    }
    val viewState by viewModel.state.collectAsStateWithLifecycle()
    val activity = remember(context) { context.findActivity() }
    val prefs = remember(context) { AnimePlayerPreferences(context) }

    // Immersive landscape playback session shared safely across episode replacements.
    DisposableEffect(activity) {
        PlayerUiSession.enter(activity)
        onDispose { PlayerUiSession.exit(activity) }
    }

    var engineType by remember { mutableStateOf(prefs.engine) }
    var autoNext by remember { mutableStateOf(prefs.autoNext) }
    var autoSkipIntro by remember { mutableStateOf(prefs.autoSkipIntro) }
    var speed by remember { mutableStateOf(prefs.speed) }
    var subtitleScale by remember { mutableStateOf(prefs.subtitleScale) }
    var subtitleDelay by remember { mutableStateOf(prefs.subtitleDelay) }
    var volumeLevel by remember { mutableFloatStateOf(1f) }
    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f,
        )
    }

    val engineCreation: Pair<VideoPlayerEngine, String?> = remember(engineType) {
        if (engineType == AnimePlayerPreferences.ENGINE_MPV) {
            try {
                Pair<VideoPlayerEngine, String?>(
                    MpvPlayerEngine(context, context.appGraph.networkHelper.defaultUserAgentProvider()),
                    null,
                )
            } catch (_: Throwable) {
                Pair<VideoPlayerEngine, String?>(
                    ExoPlayerEngine(context),
                    "MPV could not start on this device. Using ExoPlayer instead.",
                )
            }
        } else {
            Pair<VideoPlayerEngine, String?>(ExoPlayerEngine(context), null)
        }
    }
    val engine = engineCreation.first
    val engineFallbackMessage = engineCreation.second
    val isMpvEngine = engine is MpvPlayerEngine

    LaunchedEffect(engineFallbackMessage) {
        engineFallbackMessage?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    DisposableEffect(engine) {
        onDispose { engine.release() }
    }

    val engineState by engine.state.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionCounter by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    var lockedHintVisible by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf<PlayerSheet?>(null) }
    var pendingResumeMs by remember { mutableStateOf<Long?>(null) }
    var gestureOverlay by remember { mutableStateOf<GestureOverlay?>(null) }
    var doubleTapHint by remember { mutableStateOf<String?>(null) }

    fun bumpInteraction() {
        interactionCounter++
        controlsVisible = true
    }

    fun saveCurrentProgress(seen: Boolean = false) {
        val st = engine.state.value
        val duration = st.durationMs
        val position = engine.positionMs.value
        if (duration > 0L && (position > 0L || seen)) {
            viewModel.saveProgress(
                positionMs = if (seen) duration else position,
                durationMs = duration,
                seen = seen,
            )
        }
    }

    fun switchEpisode(url: String) {
        saveCurrentProgress()
        engine.pause()
        navigator.replace(AnimePlayerRoute(animeId = animeId, episodeUrl = url))
    }

    fun switchEngine(newType: String) {
        if (newType == engineType) return
        saveCurrentProgress()
        val position = engine.positionMs.value
        if (engine.state.value.durationMs > 0L && position > 0L) {
            pendingResumeMs = position
        }
        prefs.engine = newType
        engineType = newType
    }

    // Apply player preferences before a video is loaded on a fresh engine.
    LaunchedEffect(engine, speed) {
        engine.setSpeed(speed)
    }
    LaunchedEffect(engine, subtitleScale, subtitleDelay) {
        if (engine.state.value.supportsSubtitleTiming) {
            engine.setSubtitleScale(subtitleScale)
            engine.setSubtitleDelay(subtitleDelay)
        }
    }
    LaunchedEffect(engine, volumeLevel) {
        engine.setVolume(volumeLevel)
    }

    val video = viewState.selectedVideo
    LaunchedEffect(video?.videoUrl, engine) {
        val current = video
        if (current == null) {
            engine.pause()
            return@LaunchedEffect
        }
        val resumeAt = pendingResumeMs ?: run {
            val resume = viewState.resumePositionMs
            val duration = viewState.durationMs
            if (resume > 0L && duration > 0L && resume >= duration * 0.95) 0L else resume
        }
        pendingResumeMs = null
        engine.load(current, resumeAt.coerceAtLeast(0L))
    }

    // Periodic progress persistence (throttled to keep the UI and disk writes light).
    LaunchedEffect(engine, video?.videoUrl) {
        while (true) {
            delay(10_000L)
            val st = engine.state.value
            val position = engine.positionMs.value
            if (st.durationMs > 0L && st.isPlaying && position > 0L) {
                viewModel.saveProgress(position, st.durationMs, seen = false)
            }
        }
    }

    DisposableEffect(engine, video?.videoUrl) {
        onDispose {
            val st = engine.state.value
            val position = engine.positionMs.value
            if (video != null && st.durationMs > 0L && position > 0L) {
                viewModel.saveProgress(position, st.durationMs, seen = false)
            }
        }
    }

    // Auto next episode when playback ends.
    LaunchedEffect(engineState.ended, video?.videoUrl, autoNext) {
        if (!engineState.ended) return@LaunchedEffect
        val duration = engine.state.value.durationMs
        if (duration > 0L) viewModel.saveProgress(duration, duration, seen = true)
        if (autoNext) {
            val nextUrl = viewState.nextEpisodeUrl() ?: return@LaunchedEffect
            delay(1_400L)
            if (engine.state.value.ended) {
                engine.pause()
                navigator.replace(AnimePlayerRoute(animeId = animeId, episodeUrl = nextUrl))
            }
        }
    }

    // Automatic intro skipping based on extension provided timestamps.
    val timestamps = video?.timestamps.orEmpty()
    LaunchedEffect(engine, video?.videoUrl, autoSkipIntro, timestamps) {
        if (!autoSkipIntro || timestamps.isEmpty()) return@LaunchedEffect
        val skipped = mutableSetOf<Int>()
        engine.positionMs.collect { position ->
            if (!autoSkipIntro) return@collect
            val index = timestamps.indexOfFirst { stamp ->
                isOpening(stamp) &&
                    position >= (stamp.start * 1000.0).toLong() &&
                    position <= (stamp.start * 1000.0).toLong() + 2_500L
            }
            if (index >= 0 && skipped.add(index)) {
                engine.seekTo((timestamps[index].end * 1000.0).toLong())
            }
        }
    }

    LaunchedEffect(controlsVisible, interactionCounter, activeSheet, locked, engineState.isPlaying) {
        if (!controlsVisible || activeSheet != null || locked || !engineState.isPlaying) {
            return@LaunchedEffect
        }
        delay(4_000L)
        controlsVisible = false
    }

    LaunchedEffect(doubleTapHint) {
        if (doubleTapHint != null) {
            delay(700L)
            doubleTapHint = null
        }
    }

    LaunchedEffect(lockedHintVisible, locked) {
        if (locked && lockedHintVisible) {
            delay(2_500L)
            lockedHintVisible = false
        }
    }

    BackHandler(enabled = activeSheet == null) {
        if (locked) {
            lockedHintVisible = true
        } else {
            saveCurrentProgress()
            navigator.pop()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when (engine) {
            is MpvPlayerEngine -> {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx -> MpvSurfaceView(ctx, engine) },
                )
            }
            is ExoPlayerEngine -> {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            keepScreenOn = true
                            setShutterBackgroundColor(android.graphics.Color.BLACK)
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { view -> view.player = engine.exoPlayer },
                )
            }
        }

        // Gesture layer sits above the video surface and below the controls.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(locked) {
                    if (locked) {
                        detectTapGestures { lockedHintVisible = true }
                    } else {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                                if (controlsVisible) interactionCounter++
                            },
                            onDoubleTap = { offset ->
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                val delta = when {
                                    offset.x < width * 0.35f -> -10_000L
                                    offset.x > width * 0.65f -> 10_000L
                                    else -> 0L
                                }
                                if (delta != 0L) {
                                    engine.seekBy(delta)
                                    doubleTapHint = if (delta < 0) "−10s" else "+10s"
                                } else {
                                    engine.togglePlayPause()
                                }
                                controlsVisible = true
                                interactionCounter++
                            },
                        )
                    }
                }
                .pointerInput(locked, engine) {
                    if (locked) return@pointerInput
                    val layerWidth = size.width.toFloat().coerceAtLeast(1f)
                    val layerHeight = size.height.toFloat().coerceAtLeast(1f)
                    val slop = viewConfiguration.touchSlop * 2
                    var mode = 0
                    var startX = 0f
                    var totalDx = 0f
                    var totalDy = 0f
                    var startPos = 0L
                    var startVolume = 1f
                    var startBrightness = 0.5f
                    var targetPos = 0L
                    detectDragGestures(
                        onDragStart = { offset ->
                            mode = 0
                            startX = offset.x
                            totalDx = 0f
                            totalDy = 0f
                            startPos = engine.positionMs.value
                            startVolume = volumeLevel
                            startBrightness = brightness
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            totalDx += dragAmount.x
                            totalDy += dragAmount.y
                            if (mode == 0) {
                                if (abs(totalDx) > slop || abs(totalDy) > slop) {
                                    mode = when {
                                        abs(totalDx) > abs(totalDy) -> 1
                                        startX < layerWidth / 2f -> 2
                                        else -> 3
                                    }
                                }
                            }
                            when (mode) {
                                1 -> {
                                    val duration = engine.state.value.durationMs.takeIf { it > 0L } ?: 1L
                                    val deltaMs = (totalDx / layerWidth * duration * 1.25).toLong()
                                    targetPos = (startPos + deltaMs).coerceIn(0L, duration)
                                    gestureOverlay = GestureOverlay.Seek(targetPos, targetPos - startPos)
                                }
                                2 -> {
                                    val value = (startBrightness - totalDy / layerHeight).coerceIn(0.02f, 1f)
                                    brightness = value
                                    applyWindowBrightness(activity, value)
                                    gestureOverlay = GestureOverlay.Brightness(value)
                                }
                                3 -> {
                                    val value = (startVolume - totalDy / layerHeight).coerceIn(0f, 1f)
                                    volumeLevel = value
                                    engine.setVolume(value)
                                    gestureOverlay = GestureOverlay.Volume(value)
                                }
                            }
                        },
                        onDragEnd = {
                            if (mode == 1) engine.seekTo(targetPos)
                            mode = 0
                            gestureOverlay = null
                            controlsVisible = true
                            interactionCounter++
                        },
                        onDragCancel = {
                            mode = 0
                            gestureOverlay = null
                        },
                    )
                },
        )

        val showLoading = viewState.isLoading ||
            viewState.isLoadingVideos ||
            (video != null && engineState.isBuffering && engineState.error == null)

        if (showLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(color = Color.White)
                    if (viewState.isLoading || viewState.isLoadingVideos) {
                        Text(
                            text = stringResource(MR.strings.anime_player_loading),
                            color = Color.White,
                        )
                    }
                }
            }
        }

        val errorMessage = engineState.error ?: viewState.error
        if (errorMessage != null && !viewState.isLoading && !viewState.isLoadingVideos) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Error,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(38.dp),
                    )
                    Text(
                        text = errorMessage,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                if (engineState.error != null && video != null) {
                                    engine.load(video, engine.positionMs.value.coerceAtLeast(0L))
                                } else {
                                    viewModel.retry()
                                }
                            },
                        ) {
                            Text(stringResource(MR.strings.action_retry))
                        }
                        if (engineState.error != null && video != null) {
                            OutlinedButton(
                                onClick = {
                                    switchEngine(
                                        if (isMpvEngine) {
                                            AnimePlayerPreferences.ENGINE_EXO
                                        } else {
                                            AnimePlayerPreferences.ENGINE_MPV
                                        },
                                    )
                                },
                            ) {
                                Text(if (isMpvEngine) "Use ExoPlayer" else "Use MPV")
                            }
                        }
                        if (viewState.hosters.size > 1 && engineState.error == null) {
                            OutlinedButton(onClick = { activeSheet = PlayerSheet.Hosters }) {
                                Text(stringResource(MR.strings.anime_select_hoster))
                            }
                        }
                    }
                }
            }
        }

        if (!locked && timestamps.isNotEmpty()) {
            SkipIntroChip(
                timestamps = timestamps,
                positionFlow = engine.positionMs,
                onSkip = { target ->
                    engine.seekTo(target)
                    bumpInteraction()
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 118.dp),
            )
        }

        if (engineState.ended && autoNext && viewState.nextEpisodeUrl() != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 128.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Text(
                    text = "Up next: ${viewState.episodes.getOrNull(viewState.currentEpisodeIndex + 1)?.name.orEmpty()}",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        gestureOverlay?.let { overlay ->
            GestureOverlayIndicator(overlay)
        }

        doubleTapHint?.let { hint ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.7f),
                ) {
                    Text(
                        text = hint,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && !locked,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            PlayerControls(
                viewState = viewState,
                engineState = engineState,
                engine = engine,
                hasNext = viewState.nextEpisodeUrl() != null,
                hasPrevious = viewState.previousEpisodeUrl() != null,
                onInteraction = ::bumpInteraction,
                onBack = {
                    saveCurrentProgress()
                    navigator.pop()
                },
                onLock = {
                    locked = true
                    controlsVisible = false
                    lockedHintVisible = false
                },
                onTogglePlay = {
                    bumpInteraction()
                    engine.togglePlayPause()
                },
                onPrevious = {
                    viewState.previousEpisodeUrl()?.let(::switchEpisode)
                },
                onNext = {
                    viewState.nextEpisodeUrl()?.let(::switchEpisode)
                },
                onOpenSheet = { sheet ->
                    bumpInteraction()
                    activeSheet = sheet
                },
            )
        }

        if (locked && lockedHintVisible) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.CenterStart,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    modifier = Modifier.padding(start = 24.dp),
                ) {
                    IconButton(
                        onClick = {
                            locked = false
                            lockedHintVisible = false
                            controlsVisible = true
                            interactionCounter++
                        },
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.LockOpen,
                            contentDescription = "Unlock controls",
                            tint = Color.White,
                        )
                    }
                }
            }
        }

        activeSheet?.let { sheet ->
            ModalBottomSheet(
                onDismissRequest = {
                    activeSheet = null
                    interactionCounter++
                },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            ) {
                when (sheet) {
                    PlayerSheet.Episodes -> EpisodesSheet(
                        episodes = viewState.episodes,
                        currentUrl = viewState.episode?.url,
                        onSelect = { episode ->
                            activeSheet = null
                            if (episode.url != viewState.episode?.url) {
                                switchEpisode(episode.url)
                            }
                        },
                    )
                    PlayerSheet.Hosters -> HostersSheet(
                        viewState = viewState,
                        selectedIndex = viewState.selectedHosterIndex,
                        onSelect = { index ->
                            activeSheet = null
                            saveCurrentProgress()
                            pendingResumeMs = engine.positionMs.value.takeIf { it > 0L }
                            viewModel.selectHoster(index)
                        },
                    )
                    PlayerSheet.Quality -> QualitySheet(
                        videos = viewState.videos,
                        selectedIndex = viewState.selectedVideoIndex,
                        onSelect = { index ->
                            activeSheet = null
                            if (index != viewState.selectedVideoIndex) {
                                saveCurrentProgress()
                                pendingResumeMs = engine.positionMs.value.takeIf { it > 0L }
                                viewModel.selectVideo(index)
                            }
                        },
                    )
                    PlayerSheet.Audio -> AudioSheet(
                        tracks = engineState.audioTracks,
                        selectedId = engineState.selectedAudioId,
                        onSelect = { id ->
                            engine.selectAudioTrack(id)
                            activeSheet = null
                        },
                    )
                    PlayerSheet.Subtitles -> SubtitlesSheet(
                        tracks = engineState.subtitleTracks,
                        selectedId = engineState.selectedSubtitleId,
                        supportsTiming = engineState.supportsSubtitleTiming,
                        scale = subtitleScale,
                        delaySeconds = subtitleDelay,
                        onSelect = { id ->
                            engine.selectSubtitleTrack(id)
                            activeSheet = null
                        },
                        onScaleChange = { value ->
                            subtitleScale = value
                            engine.setSubtitleScale(value)
                        },
                        onScaleChangeFinished = { prefs.subtitleScale = subtitleScale },
                        onDelayChange = { value ->
                            subtitleDelay = value
                            engine.setSubtitleDelay(value)
                            prefs.subtitleDelay = value
                        },
                    )
                    PlayerSheet.Speed -> SpeedSheet(
                        currentSpeed = speed,
                        onSelect = { value ->
                            speed = value
                            prefs.speed = value
                            engine.setSpeed(value)
                            activeSheet = null
                        },
                    )
                    PlayerSheet.Settings -> SettingsSheet(
                        activeIsMpv = isMpvEngine,
                        fallbackMessage = engineFallbackMessage,
                        autoNext = autoNext,
                        autoSkipIntro = autoSkipIntro,
                        onSelectEngine = { type ->
                            activeSheet = null
                            switchEngine(type)
                        },
                        onAutoNextChange = { value ->
                            autoNext = value
                            prefs.autoNext = value
                        },
                        onAutoSkipIntroChange = { value ->
                            autoSkipIntro = value
                            prefs.autoSkipIntro = value
                        },
                    )
                }
            }
        }
    }
}

private class MpvSurfaceView(
    context: Context,
    private val engine: MpvPlayerEngine,
) : SurfaceView(context), SurfaceHolder.Callback {
    init {
        holder.addCallback(this)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        engine.attachSurface(holder.surface)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        engine.resizeSurface(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        engine.detachSurface()
    }
}

private sealed interface GestureOverlay {
    data class Seek(val targetMs: Long, val deltaMs: Long) : GestureOverlay
    data class Brightness(val value: Float) : GestureOverlay
    data class Volume(val value: Float) : GestureOverlay
}

@Composable
private fun GestureOverlayIndicator(overlay: GestureOverlay) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.Black.copy(alpha = 0.72f),
        ) {
            when (overlay) {
                is GestureOverlay.Seek -> Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formatPlayerTime(overlay.targetMs),
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    val sign = if (overlay.deltaMs >= 0) "+" else "−"
                    Text(
                        text = "$sign${formatPlayerTime(abs(overlay.deltaMs))}",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                is GestureOverlay.Brightness -> Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Brightness6,
                        contentDescription = null,
                        tint = Color.White,
                    )
                    Text(
                        text = "${(overlay.value * 100f).roundToInt()}%",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                is GestureOverlay.Volume -> Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (overlay.value <= 0.001f) {
                            MaterialSymbols.Rounded.VolumeOff
                        } else {
                            MaterialSymbols.Rounded.VolumeUp
                        },
                        contentDescription = null,
                        tint = Color.White,
                    )
                    Text(
                        text = "${(overlay.value * 100f).roundToInt()}%",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SkipIntroChip(
    timestamps: List<TimeStamp>,
    positionFlow: StateFlow<Long>,
    onSkip: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val position by positionFlow.collectAsStateWithLifecycle()
    val opening = timestamps.firstOrNull { stamp ->
        isOpening(stamp) &&
            position >= (stamp.start * 1000.0).toLong() &&
            position < (stamp.end * 1000.0).toLong()
    }
    if (opening != null) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(20.dp),
            color = Color.Black.copy(alpha = 0.72f),
            onClick = { onSkip((opening.end * 1000.0).toLong()) },
        ) {
            Text(
                text = "Skip Intro  ⏭",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }
    }
}

internal fun isOpening(stamp: TimeStamp): Boolean =
    stamp.type == ChapterType.Opening || stamp.type == ChapterType.MixedOp

internal fun applyWindowBrightness(activity: Activity?, value: Float) {
    val window = activity?.window ?: return
    val attrs = window.attributes
    attrs.screenBrightness = value.coerceIn(0.01f, 1f)
    window.attributes = attrs
}

internal fun formatPlayerTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

internal fun formatPlayerSpeed(speed: Float): String {
    val rounded = (speed * 100f).roundToInt() / 100f
    return if (rounded == rounded.toInt().toFloat()) {
        "${rounded.toInt()}x"
    } else {
        "${rounded}x"
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Keeps orientation, immersive mode and keep-screen-on stable when the player route is replaced
 * by the next episode (old and new screens can briefly overlap).
 */
private object PlayerUiSession {
    private var depth = 0
    private var previousOrientation: Int? = null
    private var previousBrightness: Float? = null

    fun enter(activity: Activity?) {
        val window = activity?.window ?: return
        if (depth == 0) {
            previousOrientation = activity.requestedOrientation
            previousBrightness = window.attributes.screenBrightness
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        depth++
    }

    fun exit(activity: Activity?) {
        if (depth <= 0) return
        depth--
        if (depth > 0) return
        val window = activity?.window
        window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        activity?.requestedOrientation =
            previousOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (window != null) {
            val attrs = window.attributes
            attrs.screenBrightness =
                previousBrightness ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = attrs
            WindowCompat.getInsetsController(window, window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
        previousOrientation = null
        previousBrightness = null
    }
}
