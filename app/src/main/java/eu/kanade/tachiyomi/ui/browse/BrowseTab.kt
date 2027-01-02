package eu.kanade.tachiyomi.ui.browse

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.ResultEffect
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.browse.DiscoverScreen
import eu.kanade.tachiyomi.data.discover.DiscoverMediaType
import eu.kanade.tachiyomi.ui.home.TopLevelRoute
import eu.kanade.tachiyomi.ui.main.MainActivity
import mihon.core.navigation.AniListDetailsRoute
import mihon.core.navigation.AnimeDetailsRoute
import mihon.core.navigation.AnimePlayerRoute
import mihon.core.navigation.BrowseHubRoute
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.LocalNavigator

@Composable
fun BrowseTab() {
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<DiscoverViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val feedListState = rememberLazyListState()

    DiscoverScreen(
        state = state,
        feedListState = feedListState,
        onSearchQueryChange = viewModel::updateSearchQuery,
        onSearchSubmit = viewModel::submitSearch,
        onSelectMediaType = viewModel::setMediaType,
        onSelectGenre = viewModel::selectGenre,
        onSelectSort = viewModel::selectSort,
        onClearFilters = viewModel::clearFilters,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
        onLoadMore = viewModel::loadNextPage,
        onClickMedia = { media ->
            navigator.push(
                AniListDetailsRoute(
                    mediaId = media.id,
                    title = media.title,
                    coverUrl = media.coverUrl,
                    isAnime = media.isAnime,
                ),
            )
        },
        onOpenSources = { navigator.push(BrowseHubRoute(initialTab = 0)) },
        onOpenExtensions = { navigator.push(BrowseHubRoute(initialTab = 1)) },
        onOpenMigrate = { navigator.push(BrowseHubRoute(initialTab = 2)) },
        onOpenGlobalSearch = { query ->
            if (state.mediaType == DiscoverMediaType.ANIME) {
                viewModel.watchAnimeFromInstalledSources(query)
            } else {
                navigator.push(GlobalSearchRoute(searchQuery = query))
            }
        },
        onContinueWatchingClick = { recent ->
            navigator.push(
                AnimePlayerRoute(
                    animeId = recent.anime.id,
                    episodeUrl = recent.episode.url,
                ),
            )
        },
        onOpenSeeAll = viewModel::openSeeAll,
    )

    LaunchedEffect(state.playTarget) {
        val target = state.playTarget ?: return@LaunchedEffect
        viewModel.consumePlayTarget()
        val episodeUrl = target.episodeUrl
        if (episodeUrl != null) {
            navigator.push(
                AnimePlayerRoute(
                    animeId = target.animeId,
                    episodeUrl = episodeUrl,
                ),
            )
        } else {
            navigator.push(AnimeDetailsRoute(target.animeId))
        }
    }

    LaunchedEffect(Unit) {
        (context as? MainActivity)?.ready = true
    }

    ResultEffect<BrowseShowExtensionsEvent> {
        navigator.push(BrowseHubRoute(initialTab = 1))
    }

    ResultEffect<DiscoverSelectGenreEvent> { event ->
        viewModel.applyGenre(event.genre)
    }

    ResultEffect<Unit>(resultKey = TopLevelRoute.Browse.reselectEventKey) {
        if (state.isFilterActive) {
            viewModel.clearFilters()
        } else {
            feedListState.animateScrollToItem(0)
        }
    }
}

data object BrowseShowExtensionsEvent

data class DiscoverSelectGenreEvent(val genre: String)
