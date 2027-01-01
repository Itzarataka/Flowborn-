package eu.kanade.presentation.browse

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.data.discover.AniListMediaDetails
import eu.kanade.tachiyomi.data.discover.AniListRecommendation
import eu.kanade.tachiyomi.data.discover.AniListRelation
import eu.kanade.tachiyomi.ui.browse.discover.AniListDetailsViewModel
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.automirroredrounded.OpenInNew
import mihon.icons.materialsymbols.rounded.ContentCopy
import mihon.icons.materialsymbols.rounded.KeyboardArrowDown
import mihon.icons.materialsymbols.rounded.KeyboardArrowUp
import mihon.icons.materialsymbols.rounded.Share
import mihon.icons.materialsymbols.rounded.TravelExplore
import tachiyomi.presentation.core.components.material.PullRefresh
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AniListDetailsScreen(
    state: AniListDetailsViewModel.State,
    navigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onFindSources: (String) -> Unit,
    onWatchAnime: (List<String>) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onCopyTitle: (String) -> Unit,
    onShare: (title: String, url: String) -> Unit,
    onClickGenre: (String) -> Unit,
    onOpenRelatedMedia: (mediaId: Int, title: String, coverUrl: String, isAnime: Boolean) -> Unit,
) {
    val details = state.details
    val displayTitle = details?.title ?: state.fallbackTitle.ifBlank { "Details" }
    val displayCover = details?.coverUrl?.takeIf { it.isNotBlank() } ?: state.fallbackCoverUrl
    val displayBanner = details?.bannerUrl ?: displayCover
    val siteUrl = details?.siteUrl.orEmpty()
    val isAnime = details?.isAnime ?: state.isAnime
    val watchTitles = buildList {
        details?.let { info ->
            add(info.title)
            info.englishTitle?.let(::add)
            info.romajiTitle?.let(::add)
            info.nativeTitle?.let(::add)
            addAll(info.synonyms)
        }
        if (isEmpty() && state.fallbackTitle.isNotBlank()) add(state.fallbackTitle)
    }.distinct()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        PullRefresh(
            refreshing = state.isRefreshing,
            enabled = details != null,
            onRefresh = onRefresh,
            indicatorPadding = PaddingValues(top = 64.dp),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp,
                ),
            ) {
                item(key = "hero") {
                    DetailsHeroHeader(
                        title = displayTitle,
                        englishSubtitle = details?.englishTitle?.takeIf { !it.equals(displayTitle, ignoreCase = true) }
                            ?: details?.nativeTitle?.takeIf { !it.equals(displayTitle, ignoreCase = true) },
                        coverUrl = displayCover,
                        bannerUrl = displayBanner,
                        formatLabel = details?.formatLabel,
                        statusLabel = details?.statusLabel,
                        statusKey = details?.statusKey,
                        canShare = siteUrl.isNotBlank(),
                        onBack = navigateUp,
                        onOpenExternal = { if (siteUrl.isNotBlank()) onOpenExternalUrl(siteUrl) },
                        onShare = { if (siteUrl.isNotBlank()) onShare(displayTitle, siteUrl) },
                    )
                }

                if (details == null && state.isLoading) {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    return@LazyColumn
                }

                if (details == null && state.error != null) {
                    item(key = "error") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = state.error,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (state.fallbackTitle.isNotBlank()) {
                                    if (state.isAnime) {
                                        Button(
                                            onClick = { onWatchAnime(listOf(state.fallbackTitle)) },
                                            enabled = !state.isLoadingPlayback,
                                        ) {
                                            Text(if (state.isLoadingPlayback) "Finding anime…" else "Watch Now")
                                        }
                                    } else {
                                        Button(onClick = { onFindSources(state.fallbackTitle) }) {
                                            Text("Find Sources")
                                        }
                                    }
                                }
                                TextButton(onClick = onRefresh) {
                                    Text("Retry")
                                }
                            }
                            if (state.watchError != null) {
                                Text(
                                    text = state.watchError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    return@LazyColumn
                }

                if (details != null) {
                    item(key = "stats") {
                        DetailsStatsCard(
                            details = details,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 16.dp),
                        )
                    }

                    if (details.rankings.isNotEmpty()) {
                        item(key = "rankings") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                itemsIndexed(
                                    items = details.rankings,
                                    key = { index, ranking -> "ranking_${ranking.rank}_${ranking.label}_$index" },
                                ) { _, ranking ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (ranking.isAllTime) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                    ) {
                                        Text(
                                            text = "#${ranking.rank} ${ranking.label}",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (ranking.isAllTime) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "actions") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = if (details.rankings.isEmpty()) 16.dp else 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (isAnime) {
                                        onWatchAnime(watchTitles)
                                    } else {
                                        onFindSources(details.searchQuery)
                                    }
                                },
                                enabled = !(isAnime && state.isLoadingPlayback),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                if (isAnime && state.isLoadingPlayback) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = MaterialSymbols.Rounded.TravelExplore,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        !isAnime -> "Find Sources & Read"
                                        state.isLoadingPlayback -> "Finding anime…"
                                        else -> "Watch Now"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            if (isAnime && !state.watchError.isNullOrBlank()) {
                                Text(
                                    text = state.watchError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SecondaryActionButton(
                                    label = "Copy Title",
                                    icon = MaterialSymbols.Rounded.ContentCopy,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onCopyTitle(details.title) },
                                )
                                SecondaryActionButton(
                                    label = "AniList",
                                    icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onOpenExternalUrl(details.siteUrl) },
                                )
                                SecondaryActionButton(
                                    label = "Share",
                                    icon = MaterialSymbols.Rounded.Share,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onShare(details.title, details.siteUrl) },
                                )
                            }
                        }
                    }

                    if (details.description.isNotBlank()) {
                        item(key = "synopsis") {
                            ExpandableSynopsis(
                                text = details.description,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 20.dp),
                            )
                        }
                    }

                    if (details.genres.isNotEmpty()) {
                        item(key = "genres") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Genres",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    details.genres.forEach { genre ->
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            onClick = { onClickGenre(genre) },
                                        ) {
                                            Text(
                                                text = genre,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "info") {
                        DetailsInfoCard(
                            details = details,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(top = 20.dp),
                        )
                    }

                    if (details.staff.isNotEmpty()) {
                        item(key = "staff") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Creators",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    itemsIndexed(
                                        items = details.staff,
                                        key = { index, person -> "${person.name}:${person.role}:$index" },
                                    ) { _, person ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            ) {
                                                Text(
                                                    text = person.name,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = person.role,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (details.tags.isNotEmpty()) {
                        item(key = "tags") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Tags",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    details.tags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.border(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(10.dp),
                                            ),
                                        ) {
                                            Text(
                                                text = tag,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (details.relations.isNotEmpty()) {
                        item(key = "relations") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Relations",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(
                                        items = details.relations,
                                        key = { "${it.id}_${it.relationLabel}" },
                                    ) { rel ->
                                        RelationCard(
                                            relation = rel,
                                            onClick = {
                                                if (rel.isAnime) {
                                                    onOpenRelatedMedia(rel.id, rel.title, rel.coverUrl, true)
                                                } else if (rel.isManga) {
                                                    onOpenRelatedMedia(rel.id, rel.title, rel.coverUrl, false)
                                                } else {
                                                    onOpenExternalUrl(rel.siteUrl)
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (details.recommendations.isNotEmpty()) {
                        item(key = "recommendations") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "You Might Also Like",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(
                                        items = details.recommendations,
                                        key = { it.id },
                                    ) { rec ->
                                        RecommendationCard(
                                            recommendation = rec,
                                            onClick = {
                                                onOpenRelatedMedia(rec.id, rec.title, rec.coverUrl, rec.isAnime)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val altTitles = buildList {
                        details.romajiTitle?.takeIf { !it.equals(displayTitle, ignoreCase = true) }?.let(::add)
                        details.englishTitle?.takeIf { !it.equals(displayTitle, ignoreCase = true) }?.let(::add)
                        details.nativeTitle?.takeIf { !it.equals(displayTitle, ignoreCase = true) }?.let(::add)
                        addAll(details.synonyms.filterNot { it.equals(displayTitle, ignoreCase = true) })
                    }.distinct().take(8)

                    if (altTitles.isNotEmpty()) {
                        item(key = "alt_titles") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(top = 22.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Alternative Titles",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        altTitles.forEach { alt ->
                                            Text(
                                                text = alt,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsHeroHeader(
    title: String,
    englishSubtitle: String?,
    coverUrl: String,
    bannerUrl: String,
    formatLabel: String?,
    statusLabel: String?,
    statusKey: String?,
    canShare: Boolean,
    onBack: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp + statusBarTop),
        ) {
            if (bannerUrl.isNotBlank()) {
                AsyncImage(
                    model = bannerUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                )
            }

            // Top scrim for controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent),
                        ),
                    ),
            )

            // Bottom blend into page background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                backgroundColor.copy(alpha = 0.7f),
                                backgroundColor,
                            ),
                        ),
                    ),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OverlayIconButton(
                    icon = MaterialSymbols.AutoMirroredRounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                )
                if (canShare) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OverlayIconButton(
                            icon = MaterialSymbols.AutoMirroredRounded.OpenInNew,
                            contentDescription = "Open on AniList",
                            onClick = onOpenExternal,
                        )
                        OverlayIconButton(
                            icon = MaterialSymbols.Rounded.Share,
                            contentDescription = "Share",
                            onClick = onShare,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 132.dp + statusBarTop, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(114.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(14.dp),
                    ),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                if (!englishSubtitle.isNullOrBlank()) {
                    Text(
                        text = englishSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (formatLabel != null || statusLabel != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (formatLabel != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = formatLabel,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                        if (statusLabel != null) {
                            val dotColor = when (statusKey) {
                                "RELEASING" -> Color(0xFF4CAF50)
                                "FINISHED" -> MaterialTheme.colorScheme.primary
                                "HIATUS" -> Color(0xFFFFB300)
                                "CANCELLED" -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlayIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.45f),
        onClick = onClick,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier
                .padding(10.dp)
                .size(20.dp),
        )
    }
}

@Composable
private fun DetailsStatsCard(
    details: AniListMediaDetails,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatColumn(
                value = details.averageScore?.let { "★ $it%" } ?: "—",
                label = "Score",
                modifier = Modifier.weight(1f),
            )
            StatColumn(
                value = details.popularity?.let(::formatCompactNumber) ?: "—",
                label = "Popular",
                modifier = Modifier.weight(1f),
            )
            if (details.isAnime) {
                StatColumn(
                    value = details.episodes?.toString() ?: "—",
                    label = "Episodes",
                    modifier = Modifier.weight(1f),
                )
                StatColumn(
                    value = details.duration?.let { "${it}m" } ?: "—",
                    label = "Duration",
                    modifier = Modifier.weight(1f),
                )
            } else {
                StatColumn(
                    value = details.chapters?.toString() ?: "—",
                    label = "Chapters",
                    modifier = Modifier.weight(1f),
                )
                StatColumn(
                    value = details.volumes?.toString() ?: "—",
                    label = "Volumes",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SecondaryActionButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExpandableSynopsis(
    text: String,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var hasOverflow by remember(text) { mutableStateOf(false) }
    Column(
        modifier = modifier
            .animateContentSize()
            .clickable { expanded = !expanded },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Synopsis",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 5,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 21.sp,
            onTextLayout = { result ->
                if (!expanded) hasOverflow = result.hasVisualOverflow
            },
        )
        if (hasOverflow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (expanded) "Show less" else "Read more",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = if (expanded) {
                        MaterialSymbols.Rounded.KeyboardArrowUp
                    } else {
                        MaterialSymbols.Rounded.KeyboardArrowDown
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun DetailsInfoCard(
    details: AniListMediaDetails,
    modifier: Modifier = Modifier,
) {
    val rows = buildList {
        details.startDate?.let { add("Started" to it) }
        details.endDate?.let { add("Ended" to it) }
        details.countryCode?.takeIf { it.isNotBlank() }?.let { add("Origin" to it) }
        details.meanScore?.let { add("Mean Score" to "$it%") }
        details.favourites?.let { add("Favorites" to formatCompactNumber(it)) }
        details.idMal?.let { add("MAL ID" to it.toString()) }
    }
    if (rows.isEmpty()) return

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, (label, value) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun RelationCard(
    relation: AniListRelation,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = relation.coverUrl,
                contentDescription = relation.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp),
                shape = RoundedCornerShape(6.dp),
                color = Color.Black.copy(alpha = 0.72f),
            ) {
                Text(
                    text = relation.relationLabel,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Text(
            text = relation.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = relation.formatLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecommendationCard(
    recommendation: AniListRecommendation,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AsyncImage(
                model = recommendation.coverUrl,
                contentDescription = recommendation.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (recommendation.averageScore != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.68f),
                ) {
                    Text(
                        text = "★ ${recommendation.averageScore}",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFFD54F),
                    )
                }
            }
        }
        Text(
            text = recommendation.title,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = recommendation.formatLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun formatCompactNumber(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
    value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
    else -> value.toString()
}
