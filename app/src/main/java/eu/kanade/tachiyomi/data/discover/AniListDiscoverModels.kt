package eu.kanade.tachiyomi.data.discover

import androidx.compose.runtime.Immutable

@Immutable
enum class DiscoverMediaType(val label: String) {
    MANGA("Manga"),
    ANIME("Anime"),
}

@Immutable
data class AniListMedia(
    val id: Int,
    val title: String,
    val englishTitle: String? = null,
    val romajiTitle: String? = null,
    val nativeTitle: String? = null,
    val coverUrl: String,
    val coverSmallUrl: String? = null,
    val bannerUrl: String? = null,
    val accentColorHex: String? = null,
    val formatLabel: String,
    val statusLabel: String,
    val statusKey: String,
    val mediaType: DiscoverMediaType = DiscoverMediaType.MANGA,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val episodes: Int? = null,
    val duration: Int? = null,
    val averageScore: Int? = null,
    val popularity: Int? = null,
    val genres: List<String> = emptyList(),
    val description: String = "",
    val startYear: Int? = null,
) {
    val isAnime: Boolean
        get() = mediaType == DiscoverMediaType.ANIME
    val searchQuery: String
        get() = englishTitle?.takeIf { it.isNotBlank() } ?: title
}

@Immutable
data class AniListMediaDetails(
    val id: Int,
    val idMal: Int? = null,
    val title: String,
    val englishTitle: String? = null,
    val romajiTitle: String? = null,
    val nativeTitle: String? = null,
    val synonyms: List<String> = emptyList(),
    val coverUrl: String,
    val bannerUrl: String? = null,
    val accentColorHex: String? = null,
    val description: String = "",
    val formatLabel: String,
    val statusLabel: String,
    val statusKey: String,
    val countryCode: String? = null,
    val mediaType: DiscoverMediaType = DiscoverMediaType.MANGA,
    val chapters: Int? = null,
    val volumes: Int? = null,
    val episodes: Int? = null,
    val duration: Int? = null,
    val averageScore: Int? = null,
    val meanScore: Int? = null,
    val popularity: Int? = null,
    val favourites: Int? = null,
    val siteUrl: String,
    val genres: List<String> = emptyList(),
    val startDate: String? = null,
    val endDate: String? = null,
    val rankings: List<AniListRank> = emptyList(),
    val tags: List<String> = emptyList(),
    val staff: List<AniListStaff> = emptyList(),
    val relations: List<AniListRelation> = emptyList(),
    val recommendations: List<AniListRecommendation> = emptyList(),
) {
    val isAnime: Boolean
        get() = mediaType == DiscoverMediaType.ANIME
    val searchQuery: String
        get() = englishTitle?.takeIf { it.isNotBlank() } ?: title
}

@Immutable
data class AniListRank(
    val rank: Int,
    val label: String,
    val isAllTime: Boolean,
)

@Immutable
data class AniListStaff(
    val name: String,
    val role: String,
)

@Immutable
data class AniListRelation(
    val id: Int,
    val title: String,
    val coverUrl: String,
    val relationLabel: String,
    val formatLabel: String,
    val isManga: Boolean,
    val isAnime: Boolean = false,
    val siteUrl: String,
    val averageScore: Int? = null,
)

@Immutable
data class AniListRecommendation(
    val id: Int,
    val title: String,
    val coverUrl: String,
    val formatLabel: String,
    val isAnime: Boolean = false,
    val averageScore: Int? = null,
    val rating: Int? = null,
)

@Immutable
data class AniListDiscoverFeed(
    val trending: List<AniListMedia>,
    val seasonal: List<AniListMedia>,
    val seasonalTitle: String,
    val popular: List<AniListMedia>,
    val topRated: List<AniListMedia>,
    val newThisYear: List<AniListMedia> = emptyList(),
)

@Immutable
data class AniListSearchPage(
    val items: List<AniListMedia>,
    val currentPage: Int,
    val hasNextPage: Boolean,
)

enum class AniListSortOption(val label: String) {
    TRENDING("Trending"),
    POPULAR("Popular"),
    TOP_RATED("Top Rated"),
    NEWEST("Newest"),
}

val ANILIST_DISCOVER_GENRES: List<String> = listOf(
    "Action",
    "Adventure",
    "Comedy",
    "Drama",
    "Fantasy",
    "Horror",
    "Mystery",
    "Psychological",
    "Romance",
    "Sci-Fi",
    "Slice of Life",
    "Sports",
    "Supernatural",
    "Thriller",
)
