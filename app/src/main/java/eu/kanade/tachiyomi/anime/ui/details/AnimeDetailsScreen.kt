package eu.kanade.tachiyomi.anime.ui.details

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.tachiyomi.anime.data.AnimeEntry
import eu.kanade.tachiyomi.anime.data.AnimeEpisode
import eu.kanade.tachiyomi.animesource.model.SAnime
import mihon.core.navigation.AnimePlayerRoute
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Check
import mihon.icons.materialsymbols.rounded.Favorite as FavoriteOutline
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.roundedfilled.Favorite as FavoriteFilled
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnimeDetailsScreen(animeId: Long) {
    val navigator = LocalNavigator.current
    val viewModel = assistedMetroViewModel<AnimeDetailsViewModel, AnimeDetailsViewModel.Factory> {
        create(animeId = animeId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val anime = state.anime

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = anime?.title.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = navigator::pop) {
                        Icon(MaterialSymbols.AutoMirroredRounded.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    if (anime != null) {
                        IconButton(onClick = viewModel::toggleFavorite) {
                            Icon(
                                imageVector = if (anime.favorite) {
                                    MaterialSymbols.RoundedFilled.FavoriteFilled
                                } else {
                                    MaterialSymbols.Rounded.FavoriteOutline
                                },
                                contentDescription = stringResource(
                                    if (anime.favorite) {
                                        MR.strings.anime_remove_from_watchlist
                                    } else {
                                        MR.strings.anime_add_to_watchlist
                                    },
                                ),
                            )
                        }
                    }
                    IconButton(onClick = viewModel::refresh) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(MaterialSymbols.Rounded.Refresh, contentDescription = stringResource(MR.strings.anime_refresh))
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (state.isLoading && anime == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            if (anime != null) {
                item(key = "header") {
                    AnimeHeader(anime = anime, sourceName = state.sourceName)
                }
            }

            if (!state.error.isNullOrBlank()) {
                item(key = "error") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = state.error.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = viewModel::refresh) {
                            Text(stringResource(MR.strings.action_retry))
                        }
                    }
                }
            }

            item(key = "episodes_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(MR.strings.anime_episodes),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.episodes.isNotEmpty()) {
                        Text(
                            text = state.episodes.size.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (state.episodes.isEmpty()) {
                item(key = "episodes_empty") {
                    Text(
                        text = if (state.isRefreshing) {
                            stringResource(MR.strings.loading)
                        } else {
                            stringResource(MR.strings.anime_no_episodes)
                        },
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(state.episodes, key = { it.url }) { episode ->
                    AnimeEpisodeRow(
                        episode = episode,
                        onClick = {
                            navigator.push(AnimePlayerRoute(animeId = animeId, episodeUrl = episode.url))
                        },
                        onLongClick = { viewModel.toggleSeen(episode) },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun AnimeHeader(anime: AnimeEntry, sourceName: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(12.dp)),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                if (!anime.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = anime.thumbnailUrl,
                        contentDescription = anime.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(anime.title.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = anime.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                if (sourceName.isNotBlank()) {
                    Text(
                        text = sourceName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = statusLabel(anime.status),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (anime.genres.isNotEmpty()) {
                    Text(
                        text = anime.genres.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!anime.author.isNullOrBlank()) {
                    Text(
                        text = anime.author.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (!anime.description.isNullOrBlank()) {
            Text(
                text = anime.description.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AnimeEpisodeRow(
    episode: AnimeEpisode,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (episode.seen) {
                        MaterialSymbols.Rounded.Check
                    } else {
                        MaterialSymbols.RoundedFilled.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = episode.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!episode.summary.isNullOrBlank()) {
                Text(
                    text = episode.summary.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (episode.durationMs > 0L && episode.lastPositionMs > 0L && !episode.seen) {
                val progress = (episode.lastPositionMs.toFloat() / episode.durationMs.toFloat())
                    .coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
                Text(
                    text = "${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (episode.lastWatchedAt > 0L && !episode.seen) {
            Text(
                text = stringResource(MR.strings.anime_continue),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun statusLabel(status: Int): String = when (status) {
    SAnime.ONGOING -> stringResource(MR.strings.anime_status_ongoing)
    SAnime.COMPLETED -> stringResource(MR.strings.anime_status_completed)
    SAnime.LICENSED -> stringResource(MR.strings.anime_status_completed)
    SAnime.PUBLISHING_FINISHED -> stringResource(MR.strings.anime_status_completed)
    SAnime.CANCELLED -> stringResource(MR.strings.anime_status_cancelled)
    SAnime.ON_HIATUS -> stringResource(MR.strings.anime_status_hiatus)
    SAnime.UPCOMING -> stringResource(MR.strings.anime_status_upcoming)
    else -> stringResource(MR.strings.anime_status_unknown)
}
