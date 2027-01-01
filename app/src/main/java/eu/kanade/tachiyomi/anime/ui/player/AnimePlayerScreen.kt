package eu.kanade.tachiyomi.anime.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.media3.ui.PlayerView
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.tachiyomi.animesource.model.Video
import kotlinx.coroutines.delay
import mihon.app.di.appGraph
import mihon.core.navigation.AnimePlayerRoute
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.SkipNext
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
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = remember(context) { context.findActivity() }

    // Landscape + immersive while the player is open, restore afterwards.
    DisposableEffect(activity) {
        val activityRef = activity
        val previousOrientation = activityRef?.requestedOrientation
        val window = activityRef?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        activityRef?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            activityRef?.requestedOrientation =
                previousOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }
    var controlsVisible by remember { mutableStateOf(true) }
    val playerViewHolder = remember { arrayOfNulls<PlayerView>(1) }
    val overlayInteractionSource = remember { MutableInteractionSource() }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = error.message ?: "Playback error"
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    val duration = exoPlayer.duration
                    if (duration > 0L) {
                        viewModel.saveProgress(exoPlayer.currentPosition, duration, seen = true)
                    }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            val duration = exoPlayer.duration
            if (duration > 0L) {
                viewModel.saveProgress(exoPlayer.currentPosition, duration, seen = false)
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    val video = state.selectedVideo

    LaunchedEffect(video?.videoUrl) {
        val currentVideo = video
        if (currentVideo == null) {
            exoPlayer.stop()
            return@LaunchedEffect
        }
        playbackError = null
        val headerMap = currentVideo.headers
            ?.toMultimap()
            ?.mapValues { (_, values) -> values.joinToString(",") }
            .orEmpty()
        val dataSourceFactory = OkHttpDataSource.Factory(context.appGraph.networkHelper.client)
            .setDefaultRequestProperties(headerMap)
            .setUserAgent(context.appGraph.networkHelper.defaultUserAgentProvider())
        val mediaSource = DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(
            currentVideo.toMediaItem(),
        )
        val resumeAt = if (exoPlayer.currentMediaItem != null && exoPlayer.currentPosition > 0L) {
            exoPlayer.currentPosition
        } else {
            state.resumePositionMs
        }
        exoPlayer.setMediaSource(mediaSource)
        if (resumeAt > 0L) exoPlayer.seekTo(resumeAt)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(exoPlayer, video?.videoUrl) {
        while (true) {
            delay(5_000L)
            val duration = exoPlayer.duration
            if (duration > 0L && exoPlayer.isPlaying) {
                viewModel.saveProgress(exoPlayer.currentPosition, duration, seen = false)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = true
                    keepScreenOn = true
                    controllerShowTimeoutMs = 4_000
                    controllerHideOnTouch = true
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { visibility ->
                            controlsVisible = visibility == View.VISIBLE
                        },
                    )
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    playerViewHolder[0] = this
                    post { showController() }
                }
            },
        )

        if (controlsVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = overlayInteractionSource,
                        indication = null,
                    ) {
                        playerViewHolder[0]?.hideController()
                    }
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = navigator::pop) {
                    Icon(
                        imageVector = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.anime?.title.orEmpty(),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!state.episode?.name.isNullOrBlank()) {
                        Text(
                            text = state.episode?.name.orEmpty(),
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (state.hosters.size > 1) {
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { expanded = true }) {
                            Text(
                                text = state.selectedHoster?.hosterName ?: stringResource(MR.strings.anime_select_hoster),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            state.hosters.forEachIndexed { index, hoster ->
                                DropdownMenuItem(
                                    text = { Text(hoster.hosterName.ifBlank { "Hoster ${index + 1}" }) },
                                    onClick = {
                                        expanded = false
                                        viewModel.selectHoster(index)
                                    },
                                )
                            }
                        }
                    }
                }

                if (state.videos.size > 1) {
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        TextButton(onClick = { expanded = true }) {
                            Text(
                                text = video?.displayLabel() ?: stringResource(MR.strings.anime_select_quality),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            state.videos.forEachIndexed { index, item ->
                                DropdownMenuItem(
                                    text = { Text(item.displayLabel()) },
                                    onClick = {
                                        expanded = false
                                        viewModel.selectVideo(index)
                                    },
                                )
                            }
                        }
                    }
                }

                val audioGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                if (audioGroups.size > 1) {
                    var expanded by remember { mutableStateOf(false) }
                    val selectedLabel = audioGroups.firstOrNull { it.isSelected }
                        ?.mediaTrackGroup?.takeIf { it.length > 0 }
                        ?.getFormat(0)
                        ?.let { it.label ?: it.language }
                        ?: "Audio"
                    Box {
                        TextButton(onClick = { expanded = true }) {
                            Text(text = selectedLabel, color = Color.White, maxLines = 1)
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            audioGroups.forEachIndexed { index, group ->
                                val format = group.mediaTrackGroup.takeIf { it.length > 0 }?.getFormat(0)
                                val label = format?.label ?: format?.language ?: "Audio ${index + 1}"
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        expanded = false
                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                            .buildUpon()
                                            .setOverrideForType(
                                                TrackSelectionOverride(group.mediaTrackGroup, 0),
                                            )
                                            .build()
                                    },
                                )
                            }
                        }
                    }
                }

                val textGroups = currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                if (textGroups.isNotEmpty()) {
                    var expanded by remember { mutableStateOf(false) }
                    val selectedLabel = textGroups.firstOrNull { it.isSelected }
                        ?.mediaTrackGroup?.takeIf { it.length > 0 }
                        ?.getFormat(0)
                        ?.let { it.label ?: it.language }
                        ?: "CC"
                    Box {
                        TextButton(onClick = { expanded = true }) {
                            Text(text = selectedLabel, color = Color.White, maxLines = 1)
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Off") },
                                onClick = {
                                    expanded = false
                                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                        .buildUpon()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                                        .build()
                                },
                            )
                            textGroups.forEachIndexed { index, group ->
                                val format = group.mediaTrackGroup.takeIf { it.length > 0 }?.getFormat(0)
                                val label = format?.label ?: format?.language ?: "Subtitle ${index + 1}"
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        expanded = false
                                        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                                            .buildUpon()
                                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                            .setOverrideForType(
                                                TrackSelectionOverride(group.mediaTrackGroup, 0),
                                            )
                                            .build()
                                    },
                                )
                            }
                        }
                    }
                }

                val nextEpisodeUrl = state.nextEpisodeUrl()
                IconButton(
                    onClick = {
                        if (nextEpisodeUrl != null) {
                            exoPlayer.pause()
                            navigator.replace(AnimePlayerRoute(animeId = animeId, episodeUrl = nextEpisodeUrl))
                        }
                    },
                    enabled = nextEpisodeUrl != null,
                ) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.SkipNext,
                        contentDescription = stringResource(MR.strings.anime_next_episode),
                        tint = if (nextEpisodeUrl != null) Color.White else Color.White.copy(alpha = 0.35f),
                    )
                }
            }
        }

        if (state.isLoading || state.isLoadingVideos) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CircularProgressIndicator(color = Color.White)
                Text(
                    text = stringResource(MR.strings.anime_player_loading),
                    color = Color.White,
                )
            }
        }

        val errorMessage = playbackError ?: state.error
        if (errorMessage != null && !state.isLoading && !state.isLoadingVideos) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = errorMessage,
                    color = Color.White,
                )
                Button(
                    onClick = {
                        playbackError = null
                        viewModel.retry()
                    },
                ) {
                    Text(stringResource(MR.strings.action_retry))
                }
            }
        }
    }
}

private fun Video.toMediaItem(): MediaItem {
    val builder = MediaItem.Builder().setUri(videoUrl)
    if (subtitleTracks.isNotEmpty()) {
        builder.setSubtitleConfigurations(
            subtitleTracks.map { track ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(track.url))
                    .setMimeType(subtitleMimeType(track.url))
                    .setLanguage(track.lang)
                    .setLabel(track.lang.ifBlank { track.url.substringAfterLast('/') })
                    .build()
            },
        )
    }
    return builder.build()
}

private fun subtitleMimeType(url: String): String {
    val path = url.substringBefore('?').lowercase()
    return when {
        path.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
        path.endsWith(".ass") || path.endsWith(".ssa") -> "text/x-ssa"
        path.endsWith(".ttml") || path.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
        else -> MimeTypes.TEXT_VTT
    }
}

private fun Video.displayLabel(): String {
    return videoTitle.ifBlank {
        resolution?.let { "${it}p" } ?: "Video"
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
