package eu.kanade.tachiyomi.anime.data

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.anime.extension.AnimeExtensionManager
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import mihon.core.metro.AppCoroutineScope
import java.io.File

data class AnimeWatchTarget(
    val animeId: Long,
    val episodeUrl: String?,
)

/**
 * High-level access to anime metadata, the watchlist, episode progress and source operations.
 */
@Inject
@SingleIn(AppScope::class)
class AnimeRepository(
    @AppCoroutineScope private val scope: CoroutineScope,
    context: Context,
    json: Json,
    private val extensionManager: AnimeExtensionManager,
) {
    private val store = AnimeStore(File(context.filesDir, "anime/anime_store.json"), json)

    private val _favorites = MutableStateFlow<List<AnimeEntry>>(emptyList())
    val favorites: StateFlow<List<AnimeEntry>> = _favorites.asStateFlow()

    private val _recentlyWatched = MutableStateFlow<List<RecentlyWatched>>(emptyList())
    val recentlyWatched: StateFlow<List<RecentlyWatched>> = _recentlyWatched.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            refreshLibrary()
        }
    }

    suspend fun refreshLibrary() {
        _favorites.value = store.getFavorites()
        _recentlyWatched.value = store.getRecentlyWatched()
    }

    suspend fun getAnime(id: Long): AnimeEntry? = store.getAnime(id)

    suspend fun getAllAnime(): List<AnimeEntry> = store.getAllAnime()

    suspend fun getFavorites(): List<AnimeEntry> = store.getFavorites()

    suspend fun upsertFromSource(sourceId: Long, sAnime: SAnime): AnimeEntry =
        store.upsertFromSource(sourceId, sAnime)

    suspend fun setFavorite(id: Long, favorite: Boolean): AnimeEntry? {
        val entry = store.setFavorite(id, favorite)
        refreshLibrary()
        return entry
    }

    suspend fun removeAnime(id: Long) {
        store.removeAnime(id)
        refreshLibrary()
    }

    suspend fun syncEpisodes(animeId: Long, episodes: List<SEpisode>): List<AnimeEpisode> =
        store.syncEpisodes(animeId, episodes)

    suspend fun getEpisodes(animeId: Long): List<AnimeEpisode> = store.getEpisodes(animeId)

    suspend fun getEpisode(animeId: Long, url: String): AnimeEpisode? = store.getEpisode(animeId, url)

    suspend fun updateEpisodeProgress(
        animeId: Long,
        episodeUrl: String,
        positionMs: Long,
        durationMs: Long,
        seen: Boolean,
        watchedAt: Long = System.currentTimeMillis(),
    ): AnimeEpisode? {
        val updated = store.updateEpisodeProgress(
            animeId = animeId,
            episodeUrl = episodeUrl,
            positionMs = positionMs,
            durationMs = durationMs,
            seen = seen,
            watchedAt = watchedAt,
        )
        _recentlyWatched.value = store.getRecentlyWatched()
        return updated
    }

    suspend fun markEpisodeSeen(animeId: Long, episodeUrl: String, seen: Boolean) {
        store.markEpisodeSeen(animeId, episodeUrl, seen)
        refreshLibrary()
    }

    suspend fun getRecentlyWatched(): List<RecentlyWatched> = store.getRecentlyWatched()

    fun getSource(sourceId: Long): AnimeSource? = extensionManager.getSource(sourceId)

    /**
     * Searches installed anime extensions for a matching title, prepares the first playable
     * episode and returns it so Discover can jump straight into playback.
     */
    suspend fun findPlayableAnime(titles: List<String>): AnimeWatchTarget? = withContext(Dispatchers.IO) {
        val queries = titles
            .mapNotNull { it.trim().takeIf(String::isNotBlank) }
            .distinct()
            .take(5)
        val sources = extensionManager.sources.value
        if (queries.isEmpty() || sources.isEmpty()) return@withContext null

        var candidates = searchAnimeCandidates(sources, queries.first(), queries)
        if (candidates.isEmpty() && queries.size > 1) {
            candidates = searchAnimeCandidates(sources, queries[1], queries)
        }
        if (candidates.isEmpty()) return@withContext null

        var fallback: AnimeWatchTarget? = null
        for (candidate in candidates.sortedByDescending { it.score }.take(6)) {
            try {
                val source = candidate.source
                val details = runCatching {
                    source.getAnimeEpisodeUpdate(
                        anime = candidate.anime,
                        episodes = emptyList(),
                        fetchDetails = true,
                        fetchEpisodes = false,
                    ).anime
                }.getOrDefault(candidate.anime)
                val entry = upsertFromSource(source.id, details)
                val episodes = runCatching {
                    source.getAnimeEpisodeUpdate(
                        anime = details,
                        episodes = emptyList(),
                        fetchDetails = false,
                        fetchEpisodes = true,
                    ).episodes
                }.getOrNull().orEmpty()
                if (episodes.isNotEmpty()) {
                    syncEpisodes(entry.id, episodes)
                    val storedEpisodes = getEpisodes(entry.id)
                    val episode = selectPlayableEpisode(storedEpisodes)
                    if (episode != null) {
                        return@withContext AnimeWatchTarget(entry.id, episode.url)
                    }
                }
                if (fallback == null) fallback = AnimeWatchTarget(entry.id, null)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Try the next matching source.
            }
        }
        fallback
    }

    private data class AnimeCandidate(
        val source: AnimeSource,
        val anime: SAnime,
        val score: Int,
    )

    private suspend fun searchAnimeCandidates(
        sources: List<AnimeSource>,
        query: String,
        titles: List<String>,
    ): List<AnimeCandidate> = coroutineScope {
        val semaphore = Semaphore(6)
        sources.map { source ->
            async {
                semaphore.withPermit {
                    val result = withTimeoutOrNull(12_000L) {
                        runCatching {
                            val filters = runCatching { source.getFilterList() }.getOrDefault(AnimeFilterList())
                            source.getSearchAnime(1, query, filters).animes
                        }.getOrNull()
                    }.orEmpty()
                    result
                        .map { anime ->
                            AnimeCandidate(
                                source = source,
                                anime = anime,
                                score = titleMatchScore(titles, anime.title),
                            )
                        }
                        .filter { it.score > 0 }
                        .maxByOrNull { it.score }
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun titleMatchScore(titles: List<String>, candidateTitle: String): Int {
        val candidate = normalizeTitle(candidateTitle)
        if (candidate.isEmpty()) return 0
        return titles.maxOfOrNull { title ->
            val query = normalizeTitle(title)
            when {
                query.isEmpty() -> 0
                query == candidate -> 1_000
                candidate.startsWith(query) || query.startsWith(candidate) -> {
                    800 - kotlin.math.abs(candidate.length - query.length).coerceAtMost(100)
                }
                candidate.contains(query) || query.contains(candidate) -> {
                    600 - kotlin.math.abs(candidate.length - query.length).coerceAtMost(100)
                }
                else -> 0
            }
        } ?: 0
    }

    private fun normalizeTitle(value: String): String =
        value.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private fun selectPlayableEpisode(episodes: List<AnimeEpisode>): AnimeEpisode? {
        if (episodes.isEmpty()) return null
        episodes.firstOrNull { it.lastWatchedAt > 0L && !it.seen }?.let { return it }
        val lastSeenIndex = episodes.indexOfLast { it.seen }
        if (lastSeenIndex >= 0) {
            episodes.getOrNull(lastSeenIndex + 1)?.let { return it }
        }
        return episodes.firstOrNull { !it.seen } ?: episodes.first()
    }

    suspend fun loadDetails(sourceId: Long, sAnime: SAnime): SAnime {
        val source = extensionManager.getSource(sourceId) ?: return sAnime
        return runCatching {
            source.getAnimeEpisodeUpdate(
                anime = sAnime,
                episodes = emptyList(),
                fetchDetails = true,
                fetchEpisodes = false,
            ).anime
        }.getOrElse { sAnime }
    }

    suspend fun loadEpisodes(sourceId: Long, sAnime: SAnime): List<SEpisode>? {
        val source = extensionManager.getSource(sourceId) ?: return null
        return runCatching {
            source.getAnimeEpisodeUpdate(
                anime = sAnime,
                episodes = emptyList(),
                fetchDetails = false,
                fetchEpisodes = true,
            ).episodes
        }.getOrNull()
    }

    suspend fun loadHosters(sourceId: Long, episode: SEpisode): List<Hoster> {
        val source = extensionManager.getSource(sourceId) ?: return emptyList()
        val hosters = runCatching { source.getHosterList(episode) }.getOrNull().orEmpty()
        if (hosters.isNotEmpty()) return hosters

        // Older extensions only implement the deprecated video list API.
        val legacyVideos = runCatching { source.getVideoList(episode) }.getOrNull().orEmpty()
        if (legacyVideos.isNotEmpty()) {
            return listOf(
                Hoster(
                    hosterUrl = "",
                    hosterName = Hoster.NO_HOSTER_LIST,
                    videoList = legacyVideos,
                ),
            )
        }
        return emptyList()
    }

    suspend fun loadVideos(sourceId: Long, hoster: Hoster): List<Video> {
        hoster.videoList?.takeIf { it.isNotEmpty() }?.let { return it }
        val source = extensionManager.getSource(sourceId) ?: return emptyList()
        return runCatching { source.getVideoList(hoster) }.getOrNull().orEmpty()
    }

    fun toSAnimeEntry(entry: AnimeEntry): SAnime = SAnime.create().apply {
        url = entry.url
        title = entry.title
        thumbnail_url = entry.thumbnailUrl
        background_url = entry.backgroundUrl
        description = entry.description
        genre = entry.genres.joinToString(", ")
        status = entry.status
        author = entry.author
        artist = entry.artist
    }
}
