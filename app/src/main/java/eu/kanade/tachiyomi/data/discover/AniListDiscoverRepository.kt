package eu.kanade.tachiyomi.data.discover

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.apollographql.apollo.network.okHttpClient
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.BuildConfig
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.dataOrElse
import eu.kanade.tachiyomi.network.interceptor.reallyApplyRateLimit
import eu.kanade.tachiyomi.util.lang.htmlDecode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import mihon.graphql.anilist.AniListDiscoverDetailsQuery
import mihon.graphql.anilist.AniListDiscoverFeedQuery
import mihon.graphql.anilist.AniListDiscoverSearchQuery
import mihon.graphql.anilist.fragment.DiscoverMediaFragment
import mihon.graphql.anilist.type.MediaFormat
import mihon.graphql.anilist.type.MediaRankType
import mihon.graphql.anilist.type.MediaRelation
import mihon.graphql.anilist.type.MediaSort
import mihon.graphql.anilist.type.MediaStatus
import mihon.graphql.anilist.type.MediaType
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@Inject
@SingleIn(AppScope::class)
class AniListDiscoverRepository(
    networkHelper: NetworkHelper,
) {
    private val httpClient = networkHelper.client.newBuilder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Flowborn v${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})")
                .build()
            chain.proceed(request)
        }
        .reallyApplyRateLimit(permits = 25, period = 1.minutes)
        .build()

    private val graphQlClient by lazy {
        ApolloClient.Builder()
            .serverUrl("https://graphql.anilist.co")
            .okHttpClient(httpClient)
            .dispatcher(Dispatchers.IO)
            .httpExposeErrorBody(true)
            .build()
    }

    private val cacheMutex = Mutex()
    private val cachedFeeds = mutableMapOf<DiscoverMediaType, AniListDiscoverFeed>()
    private val detailsCache = object : LinkedHashMap<Pair<DiscoverMediaType, Int>, AniListMediaDetails>(
        MAX_DETAILS_CACHE,
        0.75f,
        true,
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<Pair<DiscoverMediaType, Int>, AniListMediaDetails>?,
        ): Boolean {
            return size > MAX_DETAILS_CACHE
        }
    }

    suspend fun getDiscoverFeed(
        mediaType: DiscoverMediaType = DiscoverMediaType.MANGA,
        forceRefresh: Boolean = false,
    ): AniListDiscoverFeed {
        if (!forceRefresh) {
            cacheMutex.withLock {
                cachedFeeds[mediaType]?.let { return it }
            }
        }

        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        val year = now.year
        val month = now.month.number
        val seasonStartMonth = ((month - 1) / 3) * 3 + 1
        val seasonStartDate = LocalDate(year, seasonStartMonth, 1)
        val seasonName = when (seasonStartMonth) {
            1 -> "Winter $year"
            4 -> "Spring $year"
            7 -> "Summer $year"
            else -> "Fall $year"
        }
        // AniList's startDate_greater/lesser bounds are strict, so widen them by one day on each end.
        val seasonStartBound = seasonStartDate.minus(1, DateTimeUnit.DAY).toFuzzyDateInt()
        val seasonEndBound = seasonStartDate.plus(3, DateTimeUnit.MONTH).toFuzzyDateInt()
        val yearStartBound = LocalDate(year, 1, 1).minus(1, DateTimeUnit.DAY).toFuzzyDateInt()

        val response = graphQlClient
            .query(
                AniListDiscoverFeedQuery(
                    seasonStart = seasonStartBound,
                    seasonEnd = seasonEndBound,
                    yearStart = yearStartBound,
                    mediaType = mediaType.toGraphQlMediaType(),
                ),
            )
            .execute()

        val feed = response.dataOrElse(
            errorLog = "AniList Discover: Failed to fetch feed",
            default = { null },
            allowPartialData = true,
        ) { data ->
            val trending = data.trending?.media.orEmpty()
                .mapNotNull { it?.discoverMediaFragment?.toAniListMedia(mediaType) }
            val seasonalRaw = data.seasonal?.media.orEmpty()
                .mapNotNull { it?.discoverMediaFragment?.toAniListMedia(mediaType) }
            val recentYear = data.recentYear?.media.orEmpty()
                .mapNotNull { it?.discoverMediaFragment?.toAniListMedia(mediaType) }
            val popular = data.popular?.media.orEmpty()
                .mapNotNull { it?.discoverMediaFragment?.toAniListMedia(mediaType) }
            val topRated = data.topRated?.media.orEmpty()
                .mapNotNull { it?.discoverMediaFragment?.toAniListMedia(mediaType) }

            val useSeasonal = seasonalRaw.size >= 6
            AniListDiscoverFeed(
                trending = trending,
                seasonal = if (useSeasonal) seasonalRaw else recentYear,
                seasonalTitle = if (useSeasonal) "Popular $seasonName" else "New in $year",
                popular = popular,
                topRated = topRated,
                newThisYear = recentYear,
            )
        } ?: throw IllegalStateException("Could not load AniList discover feed")

        if (feed.trending.isEmpty() && feed.popular.isEmpty() && feed.topRated.isEmpty()) {
            throw IllegalStateException("AniList returned no results")
        }

        cacheMutex.withLock {
            cachedFeeds[mediaType] = feed
        }
        return feed
    }

    suspend fun searchMedia(
        query: String?,
        genre: String?,
        sort: AniListSortOption,
        page: Int = 1,
        perPage: Int = 24,
        mediaType: DiscoverMediaType = DiscoverMediaType.MANGA,
    ): AniListSearchPage {
        val trimmedQuery = query?.trim()?.takeIf { it.isNotEmpty() }
        val trimmedGenre = genre?.trim()?.takeIf { it.isNotEmpty() }
        val sortArgs = when {
            trimmedQuery != null && sort == AniListSortOption.TRENDING -> {
                listOf(MediaSort.SEARCH_MATCH, MediaSort.POPULARITY_DESC)
            }
            else -> when (sort) {
                AniListSortOption.TRENDING -> listOf(MediaSort.TRENDING_DESC, MediaSort.POPULARITY_DESC)
                AniListSortOption.POPULAR -> listOf(MediaSort.POPULARITY_DESC)
                AniListSortOption.TOP_RATED -> listOf(MediaSort.SCORE_DESC, MediaSort.POPULARITY_DESC)
                AniListSortOption.NEWEST -> listOf(MediaSort.START_DATE_DESC, MediaSort.POPULARITY_DESC)
            }
        }

        val response = graphQlClient
            .query(
                AniListDiscoverSearchQuery(
                    page = page,
                    perPage = perPage,
                    search = Optional.presentIfNotNull(trimmedQuery),
                    genre = Optional.presentIfNotNull(trimmedGenre),
                    sort = Optional.present(sortArgs),
                    mediaType = mediaType.toGraphQlMediaType(),
                ),
            )
            .execute()

        return response.dataOrElse(
            errorLog = "AniList Discover: Search failed",
            default = { null },
        ) { data ->
            val pageNode = data.Page
            val items = pageNode?.media.orEmpty()
                .mapNotNull { it?.discoverMediaFragment?.toAniListMedia(mediaType) }
            AniListSearchPage(
                items = items,
                currentPage = pageNode?.pageInfo?.currentPage ?: page,
                hasNextPage = pageNode?.pageInfo?.hasNextPage ?: false,
            )
        } ?: throw IllegalStateException("Could not load search results from AniList")
    }

    suspend fun getMediaDetails(
        mediaId: Int,
        mediaType: DiscoverMediaType = DiscoverMediaType.MANGA,
        forceRefresh: Boolean = false,
    ): AniListMediaDetails {
        val cacheKey = mediaType to mediaId
        if (!forceRefresh) {
            cacheMutex.withLock {
                detailsCache[cacheKey]?.let { return it }
            }
        }

        val response = graphQlClient
            .query(
                AniListDiscoverDetailsQuery(
                    mediaId = mediaId,
                    mediaType = mediaType.toGraphQlMediaType(),
                ),
            )
            .execute()

        val details = response.dataOrElse(
            errorLog = "AniList Discover: Failed to load details for $mediaId",
            default = { null },
        ) { data ->
            data.Media?.toAniListMediaDetails(mediaType)
        } ?: throw IllegalStateException("Could not load title details from AniList")

        cacheMutex.withLock {
            detailsCache[cacheKey] = details
        }
        return details
    }

    private fun DiscoverMediaFragment.toAniListMedia(mediaType: DiscoverMediaType): AniListMedia {
        return AniListMedia(
            id = id,
            title = title?.userPreferred?.takeIf { it.isNotBlank() }
                ?: title?.english?.takeIf { it.isNotBlank() }
                ?: title?.romaji?.takeIf { it.isNotBlank() }
                ?: "Untitled",
            englishTitle = title?.english,
            romajiTitle = title?.romaji,
            nativeTitle = title?.native,
            coverUrl = coverImage?.extraLarge?.takeIf { it.isNotBlank() }
                ?: coverImage?.large.orEmpty(),
            coverSmallUrl = coverImage?.large?.takeIf { it.isNotBlank() },
            bannerUrl = bannerImage?.takeIf { it.isNotBlank() },
            accentColorHex = coverImage?.color?.takeIf { it.isNotBlank() },
            mediaType = mediaType,
            formatLabel = formatLabel(format, countryOfOrigin),
            statusLabel = statusLabel(status),
            statusKey = status?.rawValue ?: "UNKNOWN",
            chapters = chapters?.takeIf { it > 0 },
            volumes = volumes?.takeIf { it > 0 },
            episodes = episodes?.takeIf { it > 0 },
            duration = duration?.takeIf { it > 0 },
            averageScore = averageScore?.takeIf { it > 0 },
            popularity = popularity?.takeIf { it > 0 },
            genres = genres.orEmpty().filterNotNull().filter { it.isNotBlank() },
            description = description?.cleanDescription().orEmpty(),
            startYear = startDate?.year,
        )
    }

    private fun AniListDiscoverDetailsQuery.Media.toAniListMediaDetails(
        mediaType: DiscoverMediaType,
    ): AniListMediaDetails {
        val cleanRanks = rankings.orEmpty()
            .filterNotNull()
            .sortedWith(compareByDescending<AniListDiscoverDetailsQuery.Ranking> { it.allTime == true }.thenBy { it.rank })
            .take(4)
            .map { ranking ->
                val prefix = when (ranking.type) {
                    MediaRankType.RATED -> "Rated"
                    MediaRankType.POPULAR -> "Popular"
                    else -> ranking.context.replaceFirstChar { it.titlecase(Locale.ROOT) }
                }
                val scope = if (ranking.allTime == true) "All Time" else ranking.context.replaceFirstChar { it.titlecase(Locale.ROOT) }
                AniListRank(
                    rank = ranking.rank,
                    label = if (ranking.allTime == true) "$prefix • $scope" else scope,
                    isAllTime = ranking.allTime == true,
                )
            }

        val cleanTags = tags.orEmpty()
            .filterNotNull()
            .filter { it.isMediaSpoiler != true }
            .sortedByDescending { it.rank ?: 0 }
            .map { it.name }
            .distinct()
            .take(12)

        val cleanStaff = staff?.edges.orEmpty()
            .filterNotNull()
            .mapNotNull { edge ->
                val name = edge.node?.name?.userPreferred?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val role = edge.role?.takeIf { it.isNotBlank() } ?: "Staff"
                AniListStaff(name = name, role = role)
            }
            .distinctBy { "${it.name}:${it.role}" }
            .take(10)

        val cleanRelations = relations?.edges.orEmpty()
            .filterNotNull()
            .mapNotNull { edge ->
                val node = edge.node ?: return@mapNotNull null
                val nodeTitle = node.title?.userPreferred?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val isManga = node.type == MediaType.MANGA && node.format != MediaFormat.NOVEL
                AniListRelation(
                    id = node.id,
                    title = nodeTitle,
                    coverUrl = node.coverImage?.extraLarge?.takeIf { it.isNotBlank() }
                        ?: node.coverImage?.large.orEmpty(),
                    relationLabel = relationLabel(edge.relationType),
                    formatLabel = formatLabel(node.format, null),
                    isManga = isManga,
                    isAnime = node.type == MediaType.ANIME,
                    siteUrl = node.siteUrl?.takeIf { it.isNotBlank() }
                        ?: if (node.type == MediaType.ANIME) {
                            "https://anilist.co/anime/${node.id}"
                        } else {
                            "https://anilist.co/manga/${node.id}"
                        },
                    averageScore = node.averageScore?.takeIf { it > 0 },
                )
            }

        val expectedType = mediaType.toGraphQlMediaType()
        val cleanRecommendations = recommendations?.nodes.orEmpty()
            .filterNotNull()
            .mapNotNull { node ->
                val rec = node.mediaRecommendation ?: return@mapNotNull null
                if (rec.type != expectedType) return@mapNotNull null
                if (mediaType == DiscoverMediaType.MANGA && rec.format == MediaFormat.NOVEL) {
                    return@mapNotNull null
                }
                val recTitle = rec.title?.userPreferred?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                AniListRecommendation(
                    id = rec.id,
                    title = recTitle,
                    coverUrl = rec.coverImage?.extraLarge?.takeIf { it.isNotBlank() }
                        ?: rec.coverImage?.large.orEmpty(),
                    formatLabel = formatLabel(rec.format, null),
                    isAnime = rec.type == MediaType.ANIME,
                    averageScore = rec.averageScore?.takeIf { it > 0 },
                    rating = node.rating,
                )
            }

        return AniListMediaDetails(
            id = id,
            idMal = idMal,
            title = title?.userPreferred?.takeIf { it.isNotBlank() }
                ?: title?.english?.takeIf { it.isNotBlank() }
                ?: title?.romaji?.takeIf { it.isNotBlank() }
                ?: "Untitled",
            englishTitle = title?.english?.takeIf { it.isNotBlank() },
            romajiTitle = title?.romaji?.takeIf { it.isNotBlank() },
            nativeTitle = title?.native?.takeIf { it.isNotBlank() },
            synonyms = synonyms.orEmpty().filterNotNull().filter { it.isNotBlank() }.distinct(),
            coverUrl = coverImage?.extraLarge?.takeIf { it.isNotBlank() }
                ?: coverImage?.large.orEmpty(),
            bannerUrl = bannerImage?.takeIf { it.isNotBlank() },
            accentColorHex = coverImage?.color?.takeIf { it.isNotBlank() },
            description = description?.cleanDescription().orEmpty(),
            formatLabel = formatLabel(format, countryOfOrigin),
            statusLabel = statusLabel(status),
            statusKey = status?.rawValue ?: "UNKNOWN",
            countryCode = countryOfOrigin,
            mediaType = mediaType,
            chapters = chapters?.takeIf { it > 0 },
            volumes = volumes?.takeIf { it > 0 },
            episodes = episodes?.takeIf { it > 0 },
            duration = duration?.takeIf { it > 0 },
            averageScore = averageScore?.takeIf { it > 0 },
            meanScore = meanScore?.takeIf { it > 0 },
            popularity = popularity?.takeIf { it > 0 },
            favourites = favourites?.takeIf { it > 0 },
            siteUrl = siteUrl?.takeIf { it.isNotBlank() }
                ?: "https://anilist.co/${if (mediaType == DiscoverMediaType.ANIME) "anime" else "manga"}/$id",
            genres = genres.orEmpty().filterNotNull().filter { it.isNotBlank() },
            startDate = formatFuzzyDate(startDate?.year, startDate?.month, startDate?.day),
            endDate = formatFuzzyDate(endDate?.year, endDate?.month, endDate?.day),
            rankings = cleanRanks,
            tags = cleanTags,
            staff = cleanStaff,
            relations = cleanRelations,
            recommendations = cleanRecommendations,
        )
    }

    private fun String.cleanDescription(): String {
        return this
            .htmlDecode()
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun DiscoverMediaType.toGraphQlMediaType(): MediaType = when (this) {
        DiscoverMediaType.MANGA -> MediaType.MANGA
        DiscoverMediaType.ANIME -> MediaType.ANIME
    }

    private fun LocalDate.toFuzzyDateInt(): Int = year * 10000 + month.number * 100 + day

    private fun formatLabel(format: MediaFormat?, countryOfOrigin: String?): String = when (format) {
        MediaFormat.ONE_SHOT -> "One-shot"
        MediaFormat.NOVEL -> "Light Novel"
        MediaFormat.MANGA -> when (countryOfOrigin) {
            "KR" -> "Manhwa"
            "CN", "TW" -> "Manhua"
            else -> "Manga"
        }
        MediaFormat.TV -> "Anime"
        MediaFormat.TV_SHORT -> "TV Short"
        MediaFormat.MOVIE -> "Movie"
        MediaFormat.OVA -> "OVA"
        MediaFormat.ONA -> "ONA"
        MediaFormat.SPECIAL -> "Special"
        else -> format?.rawValue
            ?.replace('_', ' ')
            ?.lowercase(Locale.ROOT)
            ?.replaceFirstChar { it.titlecase(Locale.ROOT) }
            ?: "Manga"
    }

    private fun statusLabel(status: MediaStatus?): String = when (status) {
        MediaStatus.RELEASING -> "Releasing"
        MediaStatus.FINISHED -> "Finished"
        MediaStatus.NOT_YET_RELEASED -> "Upcoming"
        MediaStatus.CANCELLED -> "Cancelled"
        MediaStatus.HIATUS -> "Hiatus"
        else -> "Unknown"
    }

    private fun relationLabel(relation: MediaRelation?): String = when (relation) {
        MediaRelation.ADAPTATION -> "Adaptation"
        MediaRelation.PREQUEL -> "Prequel"
        MediaRelation.SEQUEL -> "Sequel"
        MediaRelation.PARENT -> "Parent"
        MediaRelation.SIDE_STORY -> "Side Story"
        MediaRelation.CHARACTER -> "Character"
        MediaRelation.SUMMARY -> "Summary"
        MediaRelation.ALTERNATIVE -> "Alternative"
        MediaRelation.SPIN_OFF -> "Spin-off"
        MediaRelation.OTHER -> "Other"
        MediaRelation.SOURCE -> "Source"
        MediaRelation.COMPILATION -> "Compilation"
        MediaRelation.CONTAINS -> "Contains"
        else -> "Related"
    }

    private fun formatFuzzyDate(year: Int?, month: Int?, day: Int?): String? {
        if (year == null) return null
        if (month == null) return year.toString()
        val monthName = MONTH_NAMES.getOrNull(month - 1) ?: return year.toString()
        return if (day != null) "$monthName $day, $year" else "$monthName $year"
    }

    companion object {
        private const val MAX_DETAILS_CACHE = 40
        private val MONTH_NAMES = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
        )
    }
}
