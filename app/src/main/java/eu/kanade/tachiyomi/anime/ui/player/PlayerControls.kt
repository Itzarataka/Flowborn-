package eu.kanade.tachiyomi.anime.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eu.kanade.tachiyomi.animesource.model.Video
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Audiotrack
import mihon.icons.materialsymbols.rounded.Hd
import mihon.icons.materialsymbols.rounded.Lock
import mihon.icons.materialsymbols.rounded.Pause
import mihon.icons.materialsymbols.rounded.PlayArrow
import mihon.icons.materialsymbols.rounded.PlaylistPlay
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.Replay
import mihon.icons.materialsymbols.rounded.Settings
import mihon.icons.materialsymbols.rounded.SkipNext
import mihon.icons.materialsymbols.rounded.SkipPrevious
import mihon.icons.materialsymbols.rounded.Speed
import mihon.icons.materialsymbols.rounded.Subtitles
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@Composable
internal fun PlayerControls(
    viewState: AnimePlayerState,
    engineState: EngineState,
    engine: VideoPlayerEngine,
    hasNext: Boolean,
    hasPrevious: Boolean,
    onInteraction: () -> Unit,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenSheet: (PlayerSheet) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Transparent,
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.86f),
                    ),
                ),
            ),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .displayCutoutPadding()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp),
                ) {
                    Text(
                        text = viewState.anime?.title.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!viewState.episode?.name.isNullOrBlank()) {
                        Text(
                            text = viewState.episode?.name.orEmpty(),
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = onLock) {
                    Icon(
                        imageVector = MaterialSymbols.Rounded.Lock,
                        contentDescription = "Lock controls",
                        tint = Color.White,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .size(72.dp)
                        .background(Color.Black.copy(alpha = 0.42f), CircleShape),
                ) {
                    Icon(
                        imageVector = when {
                            engineState.ended -> MaterialSymbols.Rounded.Replay
                            engineState.isPlaying -> MaterialSymbols.Rounded.Pause
                            else -> MaterialSymbols.Rounded.PlayArrow
                        },
                        contentDescription = if (engineState.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PlayerSeekBar(
                    engine = engine,
                    durationMs = engineState.durationMs,
                )

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        PlayerActionButton(
                            icon = MaterialSymbols.Rounded.SkipPrevious,
                            label = stringResource(MR.strings.anime_previous_episode),
                            enabled = hasPrevious,
                            onClick = {
                                onInteraction()
                                onPrevious()
                            },
                        )
                        PlayerActionButton(
                            icon = MaterialSymbols.Rounded.PlaylistPlay,
                            label = stringResource(MR.strings.anime_episodes),
                            onClick = {
                                onInteraction()
                                onOpenSheet(PlayerSheet.Episodes)
                            },
                        )
                        if (viewState.hosters.size > 1) {
                            PlayerActionButton(
                                icon = MaterialSymbols.Rounded.Public,
                                label = viewState.selectedHoster?.hosterName
                                    ?.takeIf { it.isNotBlank() }
                                    ?: stringResource(MR.strings.anime_select_hoster),
                                onClick = {
                                    onInteraction()
                                    onOpenSheet(PlayerSheet.Hosters)
                                },
                            )
                        }
                        if (viewState.videos.size > 1) {
                            PlayerActionButton(
                                icon = MaterialSymbols.Rounded.Hd,
                                label = viewState.selectedVideo?.displayLabel()
                                    ?: stringResource(MR.strings.anime_select_quality),
                                onClick = {
                                    onInteraction()
                                    onOpenSheet(PlayerSheet.Quality)
                                },
                            )
                        }
                        if (engineState.audioTracks.size > 1) {
                            PlayerActionButton(
                                icon = MaterialSymbols.Rounded.Audiotrack,
                                label = "Audio",
                                onClick = {
                                    onInteraction()
                                    onOpenSheet(PlayerSheet.Audio)
                                },
                            )
                        }
                        PlayerActionButton(
                            icon = MaterialSymbols.Rounded.Subtitles,
                            label = if (engineState.selectedSubtitleId == null) "Subs Off" else "Subtitles",
                            selected = engineState.selectedSubtitleId != null,
                            onClick = {
                                onInteraction()
                                onOpenSheet(PlayerSheet.Subtitles)
                            },
                        )
                        PlayerActionButton(
                            icon = MaterialSymbols.Rounded.Speed,
                            label = formatPlayerSpeed(engineState.speed),
                            onClick = {
                                onInteraction()
                                onOpenSheet(PlayerSheet.Speed)
                            },
                        )
                        PlayerActionButton(
                            icon = MaterialSymbols.Rounded.Settings,
                            label = "Settings",
                            onClick = {
                                onInteraction()
                                onOpenSheet(PlayerSheet.Settings)
                            },
                        )
                        PlayerActionButton(
                            icon = MaterialSymbols.Rounded.SkipNext,
                            label = stringResource(MR.strings.anime_next_episode),
                            enabled = hasNext,
                            onClick = {
                                onInteraction()
                                onNext()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerSeekBar(
    engine: VideoPlayerEngine,
    durationMs: Long,
) {
    val position by engine.positionMs.collectAsStateWithLifecycle()
    val buffered by engine.bufferedMs.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val displayedPosition = if (dragging) (dragFraction * safeDuration).toLong() else position
    val playedFraction = if (dragging) {
        dragFraction
    } else {
        (position.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }
    val bufferedFraction = (buffered.toFloat() / safeDuration.toFloat()).coerceIn(playedFraction, 1f)
    val primary = MaterialTheme.colorScheme.primary

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatPlayerTime(displayedPosition),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = formatPlayerTime(durationMs),
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp,
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .pointerInput(engine, safeDuration) {
                    detectTapGestures { offset ->
                        val fraction = (offset.x / size.width.toFloat().coerceAtLeast(1f))
                            .coerceIn(0f, 1f)
                        engine.seekTo((fraction * safeDuration).toLong())
                    }
                }
                .pointerInput(engine, safeDuration) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            dragFraction = (offset.x / size.width.toFloat().coerceAtLeast(1f))
                                .coerceIn(0f, 1f)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.toFloat().coerceAtLeast(1f))
                                .coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val target = (dragFraction * safeDuration).toLong()
                            dragging = false
                            engine.seekTo(target)
                        },
                        onDragCancel = {
                            dragging = false
                        },
                    )
                },
        ) {
            val cy = size.height / 2f
            val trackHeight = 4.dp.toPx()
            val radius = trackHeight / 2f
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, cy - radius),
                size = Size(size.width, trackHeight),
                cornerRadius = CornerRadius(radius, radius),
            )
            if (bufferedFraction > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.42f),
                    topLeft = Offset(0f, cy - radius),
                    size = Size(size.width * bufferedFraction, trackHeight),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
            if (playedFraction > 0f) {
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(0f, cy - radius),
                    size = Size(size.width * playedFraction, trackHeight),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
            val thumbRadius = 7.dp.toPx()
            val thumbX = (size.width * playedFraction)
                .coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            drawCircle(
                color = Color.White,
                radius = thumbRadius,
                center = Offset(thumbX, cy),
            )
            drawCircle(
                color = primary,
                radius = thumbRadius * 0.55f,
                center = Offset(thumbX, cy),
            )
        }
    }
}

@Composable
private fun PlayerActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    val tint = when {
        !enabled -> Color.White.copy(alpha = 0.3f)
        selected -> MaterialTheme.colorScheme.primary
        else -> Color.White
    }
    Column(
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            color = if (enabled) tint.copy(alpha = 0.92f) else tint,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

internal fun Video.displayLabel(): String {
    return videoTitle.ifBlank {
        resolution?.let { "${it}p" } ?: "Video"
    }
}
