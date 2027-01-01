package eu.kanade.tachiyomi.anime.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.TabContent
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.tachiyomi.anime.data.AnimeEntry
import eu.kanade.tachiyomi.anime.data.AnimeEpisode
import eu.kanade.tachiyomi.anime.data.RecentlyWatched
import eu.kanade.tachiyomi.anime.extension.AnimeAvailableExtension
import eu.kanade.tachiyomi.anime.extension.AnimeExtension
import eu.kanade.tachiyomi.anime.ui.browse.AnimeGridCard
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
import mihon.core.navigation.AnimeBrowseRoute
import mihon.core.navigation.AnimeDetailsRoute
import mihon.core.navigation.AnimePlayerRoute
import mihon.core.navigation.LocalNavigator
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.TravelExplore
import mihon.icons.materialsymbols.roundedfilled.Extension
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.EmptyScreen
import tachiyomi.presentation.core.screens.EmptyScreenAction
import tachiyomi.presentation.core.screens.LoadingScreen

@Composable
fun AnimeTab() {
    val pagerState = rememberPagerState(initialPage = 0) { 3 }
    val scope = rememberCoroutineScope()
    val extensionsViewModel = metroViewModel<AnimeExtensionsViewModel>()
    val extensionsState by extensionsViewModel.state.collectAsStateWithLifecycle()
    val tabs = listOf(
        animeWatchlistTab(
            onOpenBrowse = {
                scope.launch { pagerState.animateScrollToPage(1) }
            },
        ),
        animeSourcesTab(
            onOpenExtensions = {
                scope.launch { pagerState.animateScrollToPage(2) }
            },
        ),
        animeExtensionsTab(extensionsViewModel),
    )

    BackHandler(
        enabled = pagerState.currentPage == 2 && extensionsState.searchQuery != null,
    ) {
        extensionsViewModel.search(null)
    }

    TabbedScreen(
        titleRes = MR.strings.label_anime,
        tabs = tabs,
        state = pagerState,
        searchQuery = extensionsState.searchQuery,
        onChangeSearchQuery = extensionsViewModel::search,
    )
}

@Composable
private fun animeWatchlistTab(
    onOpenBrowse: () -> Unit,
): TabContent {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<AnimeWatchlistViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var removeTarget by remember { mutableStateOf<AnimeEntry?>(null) }

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    return TabContent(
        titleRes = MR.strings.anime_watchlist,
        content = { contentPadding, _ ->
            when {
                state.isLoading && state.favorites.isEmpty() && state.recentlyWatched.isEmpty() -> {
                    LoadingScreen(Modifier.fillMaxSize())
                }

                state.favorites.isEmpty() && state.recentlyWatched.isEmpty() -> {
                    EmptyScreen(
                        stringRes = MR.strings.anime_empty_watchlist,
                        modifier = Modifier.padding(
                            bottom = contentPadding.calculateBottomPadding(),
                        ),
                        actions = listOf(
                            EmptyScreenAction(
                                stringRes = MR.strings.browse,
                                icon = MaterialSymbols.Rounded.TravelExplore,
                                onClick = onOpenBrowse,
                            ),
                        ),
                    )
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(130.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 8.dp,
                            bottom = contentPadding.calculateBottomPadding() + 16.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (state.recentlyWatched.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "continue_header") {
                                Text(
                                    text = stringResource(MR.strings.anime_continue_watching),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            item(span = { GridItemSpan(maxLineSpan) }, key = "continue_row") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(state.recentlyWatched, key = { "${it.anime.id}:${it.episode.url}" }) { item ->
                                        ContinueWatchingCard(
                                            item = item,
                                            onClick = {
                                                navigator.push(
                                                    AnimePlayerRoute(
                                                        animeId = item.anime.id,
                                                        episodeUrl = item.episode.url,
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        item(span = { GridItemSpan(maxLineSpan) }, key = "watchlist_header") {
                            Text(
                                text = stringResource(MR.strings.anime_watchlist),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        if (state.favorites.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "watchlist_empty") {
                                Text(
                                    text = stringResource(MR.strings.anime_empty_watchlist),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(state.favorites, key = { it.id }) { entry ->
                                WatchlistCard(
                                    entry = entry,
                                    onClick = { navigator.push(AnimeDetailsRoute(entry.id)) },
                                    onLongClick = { removeTarget = entry },
                                )
                            }
                        }
                    }
                }
            }

            removeTarget?.let { target ->
                AlertDialog(
                    onDismissRequest = { removeTarget = null },
                    title = { Text(stringResource(MR.strings.anime_watchlist_remove_title)) },
                    text = {
                        Text(
                            stringResource(MR.strings.anime_watchlist_remove_message, target.title),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                viewModel.removeFavorite(target.id)
                                removeTarget = null
                            },
                        ) {
                            Text(stringResource(MR.strings.action_remove))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { removeTarget = null }) {
                            Text(stringResource(MR.strings.action_cancel))
                        }
                    },
                )
            }
        },
    )
}

@Composable
private fun WatchlistCard(
    entry: AnimeEntry,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp)),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            if (!entry.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = entry.thumbnailUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(entry.title.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
        Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun ContinueWatchingCard(
    item: RecentlyWatched,
    onClick: () -> Unit,
) {
    val episode = item.episode
    Surface(
        modifier = Modifier
            .width(230.dp)
            .clip(RoundedCornerShape(12.dp)),
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier
                    .width(64.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(8.dp)),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                if (!item.anime.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.anime.thumbnailUrl,
                        contentDescription = item.anime.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = item.anime.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = episode.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (episode.durationMs > 0L) {
                    val progress = (episode.lastPositionMs.toFloat() / episode.durationMs.toFloat())
                        .coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun animeSourcesTab(
    onOpenExtensions: () -> Unit,
): TabContent {
    val navigator = LocalNavigator.current
    val viewModel = metroViewModel<AnimeSourcesViewModel>()
    val sources by viewModel.state.collectAsStateWithLifecycle()

    return TabContent(
        titleRes = MR.strings.anime_browse_sources,
        content = { contentPadding, _ ->
            if (sources.isEmpty()) {
                EmptyScreen(
                    stringRes = MR.strings.anime_empty_sources,
                    modifier = Modifier.padding(
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                    actions = listOf(
                        EmptyScreenAction(
                            stringRes = MR.strings.anime_extensions,
                            icon = MaterialSymbols.RoundedFilled.Extension,
                            onClick = onOpenExtensions,
                        ),
                    ),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 8.dp,
                        bottom = contentPadding.calculateBottomPadding() + 16.dp,
                    ),
                ) {
                    items(sources, key = { it.source.id }) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = { navigator.push(AnimeBrowseRoute(item.source.id)) },
                                ),
                            color = MaterialTheme.colorScheme.surface,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = MaterialSymbols.RoundedFilled.Extension,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.source.name,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = buildString {
                                            append(item.extensionName)
                                            if (item.source.lang.isNotBlank()) {
                                                append(" • ")
                                                append(item.source.lang)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun animeExtensionsTab(
    viewModel: AnimeExtensionsViewModel,
): TabContent {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showAddRepo by remember { mutableStateOf(false) }

    return TabContent(
        titleRes = MR.strings.label_extensions,
        searchEnabled = true,
        content = { contentPadding, snackbarHostState ->
            LaunchedEffect(state.message) {
                val message = state.message
                if (message != null) {
                    snackbarHostState.showSnackbar(message)
                    viewModel.clearMessage()
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (state.searchQuery == null) {
                    item(key = "actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(onClick = { showAddRepo = true }) {
                                Icon(MaterialSymbols.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(MR.strings.anime_add_repository))
                            }
                            OutlinedButton(onClick = viewModel::refresh) {
                                if (state.isRefreshing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(MaterialSymbols.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(MR.strings.anime_refresh))
                            }
                        }
                    }

                    item(key = "repos_header") {
                        SectionHeader(stringResource(MR.strings.anime_repositories))
                    }
                    if (state.repos.isEmpty()) {
                        item(key = "repos_empty") {
                            Text(
                                text = stringResource(MR.strings.anime_no_repositories),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(state.repos, key = { it.url }) { repo ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = repo.name ?: repo.url,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = repo.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!repo.error.isNullOrBlank()) {
                                        Text(
                                            text = "${stringResource(MR.strings.anime_repository_failed)}: ${repo.error}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.removeRepo(repo.url) }) {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.Delete,
                                        contentDescription = stringResource(MR.strings.anime_remove_repository),
                                    )
                                }
                            }
                        }
                    }
                }

                val isSearching = state.searchQuery != null
                val hasExtensionResults = state.loaded.isNotEmpty() ||
                    state.notLoaded.isNotEmpty() ||
                    state.available.isNotEmpty()
                if (isSearching && !hasExtensionResults && !state.isRefreshing) {
                    item(key = "search_empty") {
                        Text(
                            text = stringResource(MR.strings.no_results_found),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }

                if (!isSearching || hasExtensionResults) {
                    if (state.notLoaded.isNotEmpty()) {
                        item(key = "not_loaded_header") {
                            SectionHeader(stringResource(MR.strings.anime_not_loaded_extensions))
                        }
                        items(state.notLoaded, key = { it.pkgName }) { extension ->
                            NotLoadedRow(
                                extension = extension,
                                busy = extension.pkgName in state.busyPackages,
                                onTrust = { viewModel.trust(extension) },
                            )
                        }
                    }

                    if (state.loaded.isNotEmpty()) {
                        item(key = "installed_header") {
                            SectionHeader(stringResource(MR.strings.anime_installed_extensions))
                        }
                        items(state.loaded, key = { it.pkgName }) { extension ->
                            InstalledRow(
                                extension = extension,
                                busy = extension.pkgName in state.busyPackages,
                                onUninstall = { viewModel.uninstall(extension.pkgName) },
                            )
                        }
                    }

                    if (!isSearching || state.available.isNotEmpty()) {
                        item(key = "available_header") {
                            SectionHeader(stringResource(MR.strings.anime_available_extensions))
                        }
                        if (state.available.isEmpty() && !state.isRefreshing) {
                            item(key = "available_empty") {
                                Text(
                                    text = stringResource(MR.strings.anime_no_results),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            items(state.available, key = { it.pkgName }) { extension ->
                                val installedVersion = state.loaded.firstOrNull { it.pkgName == extension.pkgName }?.versionCode
                                    ?: state.notLoaded.firstOrNull { it.pkgName == extension.pkgName }?.versionCode
                                AvailableRow(
                                    extension = extension,
                                    installedVersionCode = installedVersion,
                                    busy = extension.pkgName in state.busyPackages,
                                    onInstall = { viewModel.install(extension) },
                                    onUpdate = { viewModel.update(extension) },
                                )
                            }
                        }
                    }
                }
            }

            if (showAddRepo) {
                var url by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showAddRepo = false },
                    title = { Text(stringResource(MR.strings.anime_add_repository)) },
                    text = {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            singleLine = true,
                            label = { Text(stringResource(MR.strings.anime_repository_url)) },
                            placeholder = { Text(stringResource(MR.strings.anime_add_repository_hint)) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (url.isNotBlank()) {
                                    viewModel.addRepo(url)
                                    showAddRepo = false
                                }
                            },
                            enabled = url.isNotBlank(),
                        ) {
                            Text(stringResource(MR.strings.action_add))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddRepo = false }) {
                            Text(stringResource(MR.strings.action_cancel))
                        }
                    },
                )
            }
        },
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun NotLoadedRow(
    extension: AnimeExtension.NotLoaded,
    busy: Boolean,
    onTrust: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(extension.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "${stringResource(MR.strings.anime_version, extension.versionName)} • ${notLoadedReason(extension.reason)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (extension.reason == AnimeExtension.NotLoaded.Reason.Untrusted) {
            FilledTonalButton(onClick = onTrust, enabled = !busy) {
                Text(stringResource(MR.strings.anime_trust))
            }
        }
    }
}

@Composable
private fun notLoadedReason(reason: AnimeExtension.NotLoaded.Reason): String = when (reason) {
    AnimeExtension.NotLoaded.Reason.Untrusted -> stringResource(MR.strings.anime_extension_untrusted_reason)
    AnimeExtension.NotLoaded.Reason.UnsupportedLibVersion -> stringResource(MR.strings.anime_extension_unsupported_reason)
    AnimeExtension.NotLoaded.Reason.Unsigned -> stringResource(MR.strings.anime_extension_unsigned_reason)
    AnimeExtension.NotLoaded.Reason.Malformed -> stringResource(MR.strings.anime_extension_malformed_reason)
    AnimeExtension.NotLoaded.Reason.Failed -> stringResource(MR.strings.anime_extension_failed_reason)
}

@Composable
private fun InstalledRow(
    extension: AnimeExtension.Loaded,
    busy: Boolean,
    onUninstall: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(extension.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "${stringResource(MR.strings.anime_version, extension.versionName)} • " +
                    extension.sources.joinToString(", ") { it.name }.take(80),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (extension.isShared) {
            Text(
                text = stringResource(MR.strings.anime_shared_extension),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            TextButton(onClick = onUninstall, enabled = !busy) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(MR.strings.anime_uninstall))
                }
            }
        }
    }
}

@Composable
private fun AvailableRow(
    extension: AnimeAvailableExtension,
    installedVersionCode: Long?,
    busy: Boolean,
    onInstall: () -> Unit,
    onUpdate: () -> Unit,
) {
    val isInstalled = installedVersionCode != null
    val hasUpdate = installedVersionCode != null && extension.versionCode > installedVersionCode
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(extension.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = buildString {
                    append(stringResource(MR.strings.anime_version, extension.versionName))
                    append(" • ")
                    append(extension.lang)
                    append(" • ")
                    append(extension.sources.size)
                    append(" ")
                    append(stringResource(MR.strings.anime_sources).lowercase())
                    if (extension.nsfw) {
                        append(" • ")
                        append(stringResource(MR.strings.anime_extension_nsfw))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            busy -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            !isInstalled -> {
                Button(onClick = onInstall) {
                    Text(stringResource(MR.strings.anime_install))
                }
            }

            hasUpdate -> {
                Button(onClick = onUpdate) {
                    Text(stringResource(MR.strings.anime_update))
                }
            }

            else -> {
                Text(
                    text = stringResource(MR.strings.anime_installed),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
