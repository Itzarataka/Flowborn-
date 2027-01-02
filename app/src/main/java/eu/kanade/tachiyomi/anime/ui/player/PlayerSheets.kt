package eu.kanade.tachiyomi.anime.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.kanade.tachiyomi.anime.data.AnimeEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import java.util.Locale
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Check

internal enum class PlayerSheet {
    Episodes,
    Hosters,
    Quality,
    Audio,
    Subtitles,
    Speed,
    Settings,
}

@Composable
internal fun EpisodesSheet(
    episodes: List<AnimeEpisode>,
    currentUrl: String?,
    onSelect: (AnimeEpisode) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
    ) {
        SheetTitle("Episodes", "${episodes.size} episodes")
        if (episodes.isEmpty()) {
            Text(
                text = "No episodes available.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
            ) {
                items(episodes, key = { it.url }) { episode ->
                    val isCurrent = episode.url == currentUrl
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isCurrent) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                } else {
                                    androidx.compose.ui.graphics.Color.Transparent
                                },
                            )
                            .clickable { onSelect(episode) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (episode.seen) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (episode.seen) {
                                Icon(
                                    imageVector = MaterialSymbols.Rounded.Check,
                                    contentDescription = "Seen",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Text(
                                    text = episodeNumberLabel(episode),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = episode.name.ifBlank { "Episode ${episodeNumberLabel(episode)}" },
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!episode.seen && episode.lastPositionMs > 0L && episode.durationMs > 0L) {
                                val progress = (episode.lastPositionMs.toFloat() / episode.durationMs.toFloat())
                                    .coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .height(3.dp),
                                )
                            }
                        }
                        if (isCurrent) {
                            Text(
                                text = "Playing",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun episodeNumberLabel(episode: AnimeEpisode): String {
    val number = episode.episodeNumber
    if (number <= 0f) return "•"
    return if (number == number.toInt().toFloat()) {
        number.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", number)
    }
}

@Composable
internal fun HostersSheet(
    viewState: AnimePlayerState,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
    ) {
        SheetTitle("Hosters", "${viewState.hosters.size} available")
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
        ) {
            items(viewState.hosters.size) { index ->
                val hoster = viewState.hosters[index]
                SheetOptionRow(
                    title = hoster.hosterName.ifBlank { "Hoster ${index + 1}" },
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

@Composable
internal fun QualitySheet(
    videos: List<Video>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
    ) {
        SheetTitle("Quality", "${videos.size} sources")
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
        ) {
            items(videos.size) { index ->
                val video = videos[index]
                val details = buildList {
                    video.resolution?.takeIf { it > 0 }?.let { add("${it}p") }
                    video.bitrate?.takeIf { it > 0 }?.let { add("${it / 1000} kbps") }
                    if (video.subtitleTracks.isNotEmpty()) add("${video.subtitleTracks.size} subtitles")
                }.joinToString(" • ").takeIf { it.isNotBlank() }
                SheetOptionRow(
                    title = video.displayLabel(),
                    subtitle = details,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

@Composable
internal fun AudioSheet(
    tracks: List<TrackOption>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
    ) {
        SheetTitle("Audio", if (tracks.isEmpty()) "No audio tracks found" else "${tracks.size} tracks")
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
        ) {
            items(tracks, key = { it.id }) { track ->
                SheetOptionRow(
                    title = track.label,
                    subtitle = if (track.isExternal) "External" else "Embedded",
                    selected = track.id == selectedId,
                    onClick = { onSelect(track.id) },
                )
            }
        }
    }
}

@Composable
internal fun SubtitlesSheet(
    tracks: List<TrackOption>,
    selectedId: String?,
    supportsTiming: Boolean,
    scale: Float,
    delaySeconds: Float,
    onSelect: (String?) -> Unit,
    onScaleChange: (Float) -> Unit,
    onScaleChangeFinished: () -> Unit,
    onDelayChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
    ) {
        SheetTitle(
            title = "Subtitles",
            subtitle = if (tracks.isEmpty()) "No subtitle tracks found" else "${tracks.size} tracks",
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 250.dp),
        ) {
            item(key = "off") {
                SheetOptionRow(
                    title = "Off",
                    selected = selectedId == null,
                    onClick = { onSelect(null) },
                )
            }
            items(tracks, key = { it.id }) { track ->
                SheetOptionRow(
                    title = track.label,
                    subtitle = if (track.isExternal) "External" else "Embedded",
                    selected = track.id == selectedId,
                    onClick = { onSelect(track.id) },
                )
            }
        }

        if (supportsTiming) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Subtitle size",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "A",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Slider(
                    value = scale,
                    onValueChange = onScaleChange,
                    onValueChangeFinished = onScaleChangeFinished,
                    valueRange = 0.5f..2f,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
                Text(
                    text = "A",
                    fontSize = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Subtitle delay",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Positive values show subtitles later",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(
                    onClick = { onDelayChange((delaySeconds - 0.5f).coerceIn(-10f, 10f)) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = formatSubtitleDelay(delaySeconds),
                    modifier = Modifier.widthIn(min = 56.dp),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                )
                FilledTonalIconButton(
                    onClick = { onDelayChange((delaySeconds + 0.5f).coerceIn(-10f, 10f)) },
                    modifier = Modifier.size(36.dp),
                ) {
                    Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (delaySeconds != 0f) {
                TextButton(
                    onClick = { onDelayChange(0f) },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Reset delay")
                }
            }
        } else {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Subtitle size and delay controls are available with the MPV engine.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatSubtitleDelay(seconds: Float): String {
    val sign = if (seconds > 0f) "+" else if (seconds < 0f) "−" else ""
    return String.format(Locale.US, "%s%.1fs", sign, kotlin.math.abs(seconds))
}

@Composable
internal fun SpeedSheet(
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
) {
    val speeds = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
    ) {
        SheetTitle("Playback speed", "Current: ${formatPlayerSpeed(currentSpeed)}")
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
        ) {
            items(speeds, key = { it }) { value ->
                SheetOptionRow(
                    title = formatPlayerSpeed(value),
                    subtitle = if (value == 1f) "Normal" else null,
                    selected = kotlin.math.abs(currentSpeed - value) < 0.01f,
                    onClick = { onSelect(value) },
                )
            }
        }
    }
}

@Composable
internal fun SettingsSheet(
    activeIsMpv: Boolean,
    fallbackMessage: String?,
    autoNext: Boolean,
    autoSkipIntro: Boolean,
    onSelectEngine: (String) -> Unit,
    onAutoNextChange: (Boolean) -> Unit,
    onAutoSkipIntroChange: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp),
    ) {
        SheetTitle("Player settings")
        Text(
            text = "Playback engine",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        SheetOptionRow(
            title = "MPV (libmpv)",
            subtitle = "Best codec, subtitle and performance support",
            badge = "Recommended",
            selected = activeIsMpv,
            onClick = { onSelectEngine(AnimePlayerPreferences.ENGINE_MPV) },
        )
        SheetOptionRow(
            title = "ExoPlayer",
            subtitle = "Media3 fallback engine",
            selected = !activeIsMpv,
            onClick = { onSelectEngine(AnimePlayerPreferences.ENGINE_EXO) },
        )
        if (fallbackMessage != null) {
            Text(
                text = fallbackMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        SwitchRow(
            title = "Autoplay next episode",
            subtitle = "Start the next episode when this one ends",
            checked = autoNext,
            onCheckedChange = onAutoNextChange,
        )
        SwitchRow(
            title = "Skip intro automatically",
            subtitle = "Jump over opening sequences when timestamps are available",
            checked = autoSkipIntro,
            onCheckedChange = onAutoSkipIntroChange,
        )
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun SheetTitle(
    title: String,
    subtitle: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SheetOptionRow(
    title: String,
    subtitle: String? = null,
    badge: String? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                } else {
                    androidx.compose.ui.graphics.Color.Transparent
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (badge != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = badge,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = MaterialSymbols.Rounded.Check,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
