package eu.kanade.presentation.browse

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.data.discover.ANILIST_DISCOVER_GENRES
import eu.kanade.tachiyomi.data.discover.AniListDiscoverFeed
import eu.kanade.tachiyomi.data.discover.AniListMedia
import eu.kanade.tachiyomi.data.discover.AniListSortOption
import eu.kanade.tachiyomi.data.discover.DiscoverMediaType
import eu.kanade.tachiyomi.ui.browse.DiscoverViewModel
import kotlinx.coroutines.delay
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowForward
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.Public
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.rounded.Search
import mihon.icons.materialsymbols.rounded.SwapCalls
import mihon.icons.materialsymbols.rounded.TravelExplore
import tachiyomi.presentation.core.components.material.PullRefresh

@Composable
fun DiscoverScreen(
    state: DiscoverViewModel.State,
    feedListState: LazyListState,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSelectMediaType: (DiscoverMediaType) -> Unit,
    onSelectGenre: (String?) -> Unit,
    onSelectSort: (AniListSortOption) -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onClickMedia: (AniListMedia) -> Unit,
    onOpenSources: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenMigrate: () -> Unit,
    onOpenGlobalSearch: (String) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyGridState()

    BackHandler(enabled = state.isFilterActive) {
        onClearFilters()
    }

    LaunchedEffect(state.searchQuery, state.selectedGenre, state.sort) {
        gridState.scrollToItem(0)
    }

    val shouldLoadMore by remember(state.searchResults.size, state.hasNextPage, state.isLoadingMore, state.isSearching) {
        derivedStateOf {
            if (!state.hasNextPage || state.isLoadingMore || state.isSearching) return@derivedStateOf false
            val layoutInfo = gridState.layoutInfo
            val total = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 6
        }
    }

    LaunchedEffect(shouldLoadMore, state.currentPage) {
        if (shouldLoadMore) onLoadMore()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        PullRefresh(
            refreshing = state.isRefreshing,
            enabled = !state.isLoadingFeed,
            onRefresh = onRefresh,
            indicatorPadding = PaddingValues(top = 64.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                DiscoverHeader(
                    mediaType = state.mediaType,
                    searchQuery = state.searchQuery,
                    onSearchQueryChange = onSearchQueryChange,
                    onSelectMediaType = onSelectMediaType,
                    onSearchSubmit = {
                        focusManager.clearFocus()
                        onSearchSubmit()
                    },
                    onClearSearch = {
                        onSearchQueryChange("")
                        focusManager.clearFocus()
                    },
                    onOpenGlobalSearch = {
                        onOpenGlobalSearch(state.searchQuery.trim())
                    },
                )

                if (state.isFindingPlayback) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (!state.sourceSearchError.isNullOrBlank()) {
                    Text(
                        text = state.sourceSearchError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }

                if (state.isFilterActive) {
                    DiscoverFilterBar(
                        selectedGenre = state.selectedGenre,
                        sort = state.sort,
                        onSelectGenre = onSelectGenre,
                        onSelectSort = onSelectSort,
                        onClearFilters = onClearFilters,
                    )

                    SearchResultsContent(
                        state = state,
                        gridState = gridState,
                        onClickMedia = onClickMedia,
                        onRetry = onRetry,
                        onClearFilters = onClearFilters,
                        onOpenGlobalSearch = { onOpenGlobalSearch(state.searchQuery.trim()) },
                    )
                } else {
                    DiscoverFeedContent(
                        state = state,
                        listState = feedListState,
                        onSelectGenre = onSelectGenre,
                        onClickMedia = onClickMedia,
                        onRetry = onRetry,
                        onOpenSources = onOpenSources,
                        onOpenExtensions = onOpenExtensions,
                        onOpenMigrate = onOpenMigrate,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverHeader(
    mediaType: DiscoverMediaType,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectMediaType: (DiscoverMediaType) -> Unit,
    onSearchSubmit: () -> Unit,
    onClearSearch: () -> Unit,
    onOpenGlobalSearch: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Discover",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "AniList",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                onClick = onOpenGlobalSearch,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.TravelExplore,
                    contentDescription = "Global search",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DiscoverMediaType.entries.forEach { type ->
                FilterChip(
                    selected = mediaType == type,
                    onClick = { onSelectMediaType(type) },
                    label = { Text(type.label) },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MaterialSymbols.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (mediaType == DiscoverMediaType.ANIME) {
                                "Search anime…"
                            } else {
                                "Search manga, manhwa, manhua…"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = MaterialSymbols.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickToolsRow(
    extensionUpdatesCount: Int,
    onOpenSources: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenMigrate: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickToolChip(
            label = "Sources",
            icon = MaterialSymbols.Rounded.Public,
            modifier = Modifier.weight(1f),
            onClick = onOpenSources,
        )
        QuickToolChip(
            label = "Extensions",
            icon = MaterialSymbols.Rounded.Download,
            badgeCount = extensionUpdatesCount,
            modifier = Modifier.weight(1f),
            onClick = onOpenExtensions,
        )
        QuickToolChip(
            label = "Migrate",
            icon = MaterialSymbols.Rounded.SwapCalls,
            modifier = Modifier.weight(1f),
            onClick = onOpenMigrate,
        )
    }
}

@Composable
private fun QuickToolChip(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.height(44.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 8.dp, y = (-8).dp)
                            .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                            .padding(horizontal = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onError,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DiscoverFeedContent(
    state: DiscoverViewModel.State,
    listState: LazyListState,
    onSelectGenre: (String?) -> Unit,
    onClickMedia: (AniListMedia) -> Unit,
    onRetry: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenMigrate: () -> Unit,
) {
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp
    when {
        state.isLoadingFeed && state.feed == null -> {
            DiscoverLoadingSkeleton(
                extensionUpdatesCount = state.extensionUpdatesCount,
                onOpenSources = onOpenSources,
                onOpenExtensions = onOpenExtensions,
                onOpenMigrate = onOpenMigrate,
            )
        }
        state.feedError != null && state.feed == null -> {
            Column(modifier = Modifier.fillMaxSize()) {
                Spacer(modifier = Modifier.height(6.dp))
                QuickToolsRow(
                    extensionUpdatesCount = state.extensionUpdatesCount,
                    onOpenSources = onOpenSources,
                    onOpenExtensions = onOpenExtensions,
                    onOpenMigrate = onOpenMigrate,
                )
                DiscoverErrorState(
                    message = state.feedError,
                    onRetry = onRetry,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        state.feed != null -> {
            val feed = state.feed
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item(key = "quick_tools") {
                    QuickToolsRow(
                        extensionUpdatesCount = state.extensionUpdatesCount,
                        onOpenSources = onOpenSources,
                        onOpenExtensions = onOpenExtensions,
                        onOpenMigrate = onOpenMigrate,
                    )
                }

                val spotlight = feed.trending.take(6)
                if (spotlight.isNotEmpty()) {
                    item(key = "spotlight") {
                        SpotlightCarousel(
                            items = spotlight,
                            onClickMedia = onClickMedia,
                        )
                    }
                }

                item(key = "genres") {
                    GenreChipRow(
                        selectedGenre = state.selectedGenre,
                        onSelectGenre = onSelectGenre,
                    )
                }

                val moreTrending = feed.trending.drop(spotlight.size)
                if (moreTrending.isNotEmpty()) {
                    item(key = "trending") {
                        MediaCarouselSection(
                            title = "Trending Now",
                            subtitle = "More trending picks from AniList",
                            items = moreTrending,
                            showRank = true,
                            rankOffset = spotlight.size,
                            onClickMedia = onClickMedia,
                        )
                    }
                }

                if (feed.seasonal.isNotEmpty()) {
                    item(key = "seasonal") {
                        MediaCarouselSection(
                            title = feed.seasonalTitle,
                            subtitle = "Fresh releases gaining traction",
                            items = feed.seasonal,
                            onClickMedia = onClickMedia,
                        )
                    }
                }

                if (feed.popular.isNotEmpty()) {
                    item(key = "popular") {
                        MediaCarouselSection(
                            title = "All-Time Popular",
                            subtitle = "Fan favorites across AniList",
                            items = feed.popular,
                            onClickMedia = onClickMedia,
                        )
                    }
                }

                if (feed.topRated.isNotEmpty()) {
                    item(key = "top_rated") {
                        MediaCarouselSection(
                            title = "Top Rated",
                            subtitle = "Highest average community scores",
                            items = feed.topRated,
                            onClickMedia = onClickMedia,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotlightCarousel(
    items: List<AniListMedia>,
    onClickMedia: (AniListMedia) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(pagerState, items.size) {
        if (items.size <= 1) return@LaunchedEffect
        while (true) {
            delay(6_000)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val media = items[page]
            SpotlightCard(
                media = media,
                rank = page + 1,
                onClick = { onClickMedia(media) },
            )
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.indices.forEach { index ->
                    val isSelected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (isSelected) 22.dp else 6.dp,
                        label = "indicator_width",
                    )
                    val color by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        },
                        label = "indicator_color",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpotlightCard(
    media: AniListMedia,
    rank: Int,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(
            model = media.bannerUrl ?: media.coverUrl,
            contentDescription = media.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.15f),
                            Color.Black.copy(alpha = 0.45f),
                            Color.Black.copy(alpha = 0.88f),
                        ),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AsyncImage(
                model = media.coverUrl,
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.25f)),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                    ) {
                        Text(
                            text = "#$rank TRENDING",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            letterSpacing = 0.4.sp,
                        )
                    }
                    if (media.averageScore != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                        ) {
                            Text(
                                text = "★ ${media.averageScore}%",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFFFD54F),
                            )
                        }
                    }
                }

                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                val metaText = buildList {
                    add(media.formatLabel)
                    if (media.startYear != null) add(media.startYear.toString())
                    media.genres.take(2).forEach { add(it) }
                }.joinToString(" • ")

                if (metaText.isNotEmpty()) {
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.18f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        Icon(
                            imageVector = MaterialSymbols.AutoMirroredRounded.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GenreChipRow(
    selectedGenre: String?,
    onSelectGenre: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "genre_all") {
            FilterChip(
                selected = selectedGenre == null,
                onClick = { onSelectGenre(null) },
                label = { Text("All") },
                shape = RoundedCornerShape(20.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        }
        items(items = ANILIST_DISCOVER_GENRES, key = { "genre_$it" }) { genre ->
            FilterChip(
                selected = selectedGenre == genre,
                onClick = { onSelectGenre(genre) },
                label = { Text(genre) },
                shape = RoundedCornerShape(20.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        }
    }
}

@Composable
private fun DiscoverFilterBar(
    selectedGenre: String?,
    sort: AniListSortOption,
    onSelectGenre: (String?) -> Unit,
    onSelectSort: (AniListSortOption) -> Unit,
    onClearFilters: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(bottom = 8.dp),
    ) {
        GenreChipRow(
            selectedGenre = selectedGenre,
            onSelectGenre = onSelectGenre,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(items = AniListSortOption.entries, key = { it.name }) { option ->
                FilterChip(
                    selected = sort == option,
                    onClick = { onSelectSort(option) },
                    label = { Text(option.label) },
                    shape = RoundedCornerShape(12.dp),
                )
            }
            item(key = "clear_filters") {
                TextButton(onClick = onClearFilters) {
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
private fun MediaCarouselSection(
    title: String,
    subtitle: String,
    items: List<AniListMedia>,
    showRank: Boolean = false,
    rankOffset: Int = 0,
    onClickMedia: (AniListMedia) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = items,
                key = { _, media -> "${title}_${media.id}" },
            ) { index, media ->
                DiscoverPosterCard(
                    media = media,
                    rank = if (showRank) index + 1 + rankOffset else null,
                    modifier = Modifier.width(132.dp),
                    onClick = { onClickMedia(media) },
                )
            }
        }
    }
}

@Composable
private fun DiscoverPosterCard(
    media: AniListMedia,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rank: Int? = null,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = media.coverUrl,
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent),
                        ),
                    ),
            )

            if (rank != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(7.dp),
                    color = if (rank <= 3) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Black.copy(alpha = 0.65f)
                    },
                ) {
                    Text(
                        text = "#$rank",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (rank <= 3) MaterialTheme.colorScheme.onPrimary else Color.White,
                    )
                }
            }

            if (media.averageScore != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    shape = RoundedCornerShape(7.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                ) {
                    Text(
                        text = "★ ${media.averageScore}",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFFD54F),
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = media.title,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp,
            )
            val meta = buildList {
                add(media.formatLabel)
                if (media.startYear != null) add(media.startYear.toString())
            }.joinToString(" • ")
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SearchResultsContent(
    state: DiscoverViewModel.State,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    onClickMedia: (AniListMedia) -> Unit,
    onRetry: () -> Unit,
    onClearFilters: () -> Unit,
    onOpenGlobalSearch: () -> Unit,
) {
    val bottomContentPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp
    when {
        state.isSearching && state.searchResults.isEmpty() -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }
        state.searchError != null && state.searchResults.isEmpty() -> {
            DiscoverErrorState(
                message = state.searchError,
                onRetry = onRetry,
                modifier = Modifier.fillMaxSize(),
            )
        }
        state.searchResults.isEmpty() -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "No matches on AniList",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Try a different title, clear the genre filter, or search your installed sources directly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.searchQuery.isNotBlank()) {
                        Button(onClick = onOpenGlobalSearch) {
                            Text("Search Sources")
                        }
                    }
                    TextButton(onClick = onClearFilters) {
                        Text("Clear")
                    }
                }
            }
        }
        else -> {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = bottomContentPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = state.searchResults,
                        key = { it.id },
                    ) { media ->
                        DiscoverPosterCard(
                            media = media,
                            onClick = { onClickMedia(media) },
                        )
                    }

                    if (state.isLoadingMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                }

                if (state.isSearching && !state.isRefreshing) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter),
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverLoadingSkeleton(
    extensionUpdatesCount: Int,
    onOpenSources: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenMigrate: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeleton_alpha",
    )
    val shimmerColor = MaterialTheme.colorScheme.surfaceContainerHighest

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 4.dp,
            bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        userScrollEnabled = false,
    ) {
        item {
            QuickToolsRow(
                extensionUpdatesCount = extensionUpdatesCount,
                onOpenSources = onOpenSources,
                onOpenExtensions = onOpenExtensions,
                onOpenMigrate = onOpenMigrate,
            )
        }
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(216.dp)
                    .alpha(alpha)
                    .clip(RoundedCornerShape(22.dp))
                    .background(shimmerColor),
            )
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .width(78.dp)
                            .height(34.dp)
                            .alpha(alpha)
                            .clip(RoundedCornerShape(20.dp))
                            .background(shimmerColor),
                    )
                }
            }
        }
        repeat(2) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .width(150.dp)
                            .height(22.dp)
                            .alpha(alpha)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerColor),
                    )
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        repeat(3) {
                            Box(
                                modifier = Modifier
                                    .width(126.dp)
                                    .aspectRatio(2f / 3f)
                                    .alpha(alpha)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(shimmerColor),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = MaterialSymbols.Rounded.Refresh,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(40.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Couldn't load AniList",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text("Retry")
        }
    }
}
