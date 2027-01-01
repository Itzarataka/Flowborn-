package eu.kanade.tachiyomi.ui.browse.discover

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.result.LocalResultEventBus
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import eu.kanade.presentation.browse.AniListDetailsScreen
import eu.kanade.tachiyomi.ui.browse.DiscoverSelectGenreEvent
import eu.kanade.tachiyomi.util.system.copyToClipboard
import eu.kanade.tachiyomi.util.system.openInBrowser
import eu.kanade.tachiyomi.util.system.startActivityOrToast
import mihon.core.navigation.AniListDetailsRoute
import mihon.core.navigation.AnimeDetailsRoute
import mihon.core.navigation.AnimePlayerRoute
import mihon.core.navigation.GlobalSearchRoute
import mihon.core.navigation.LocalNavigator

@Composable
fun AniListDetailsScreen(
    mediaId: Int,
    initialTitle: String,
    initialCoverUrl: String,
    isAnime: Boolean = false,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val resultEventBus = LocalResultEventBus.current

    val viewModel = assistedMetroViewModel<AniListDetailsViewModel, AniListDetailsViewModel.Factory> {
        create(
            mediaId = mediaId,
            initialTitle = initialTitle,
            initialCoverUrl = initialCoverUrl,
            isAnime = isAnime,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.watchTarget) {
        val target = state.watchTarget ?: return@LaunchedEffect
        viewModel.consumeWatchTarget()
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

    AniListDetailsScreen(
        state = state,
        navigateUp = navigator::pop,
        onRefresh = viewModel::refresh,
        onFindSources = { query ->
            navigator.push(GlobalSearchRoute(searchQuery = query))
        },
        onWatchAnime = viewModel::watchAnime,
        onOpenExternalUrl = { url ->
            context.openInBrowser(url)
        },
        onCopyTitle = { title ->
            context.copyToClipboard(title, title)
        },
        onShare = { title, url ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "$title\n$url")
            }
            context.startActivityOrToast(Intent.createChooser(shareIntent, title))
        },
        onClickGenre = { genre ->
            resultEventBus.sendResult(DiscoverSelectGenreEvent(genre))
            navigator.popToRoot()
        },
        onOpenRelatedMedia = { relatedId, title, coverUrl, relatedIsAnime ->
            navigator.push(
                AniListDetailsRoute(
                    mediaId = relatedId,
                    title = title,
                    coverUrl = coverUrl,
                    isAnime = relatedIsAnime,
                ),
            )
        },
    )
}
