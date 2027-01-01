package eu.kanade.tachiyomi.anime.data

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class AnimeEntry(
    val id: Long,
    val sourceId: Long,
    val url: String,
    val title: String,
    val thumbnailUrl: String? = null,
    val backgroundUrl: String? = null,
    val description: String? = null,
    val genres: List<String> = emptyList(),
    val status: Int = SAnime.UNKNOWN,
    val author: String? = null,
    val artist: String? = null,
    val favorite: Boolean = false,
    val addedAt: Long = 0L,
    val lastUpdatedAt: Long = 0L,
)

@Serializable
data class AnimeEpisode(
    val animeId: Long,
    val url: String,
    val name: String,
    val episodeNumber: Float = -1f,
    val filler: Boolean = false,
    val scanlator: String? = null,
    val dateUpload: Long = 0L,
    val summary: String? = null,
    val thumbnailUrl: String? = null,
    val lastPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val seen: Boolean = false,
    val lastWatchedAt: Long = 0L,
)

data class RecentlyWatched(
    val anime: AnimeEntry,
    val episode: AnimeEpisode,
)

@Serializable
private data class AnimeStoreData(
    val nextId: Long = 1L,
    val animes: List<AnimeEntry> = emptyList(),
    val episodes: List<AnimeEpisode> = emptyList(),
)

/**
 * Persistent, JSON-backed store for the anime watchlist, episode metadata and playback progress.
 *
 * The store is deliberately free of Android dependencies so it can be unit tested on the JVM.
 * All reads and writes are serialized through a mutex and persisted with an atomic temp-file
 * rename so a crash during a write cannot corrupt the library.
 */
class AnimeStore(
    private val file: File,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        prettyPrint = false
    },
) {
    private val mutex = Mutex()
    private var data: AnimeStoreData? = null

    private fun readFromDisk(): AnimeStoreData {
        return try {
            if (file.isFile && file.length() > 0L) {
                json.decodeFromString<AnimeStoreData>(file.readText())
            } else {
                AnimeStoreData()
            }
        } catch (_: Throwable) {
            // A corrupted store should not make the Anime tab unusable. Keep the damaged
            // file around for inspection and start from an empty library.
            runCatching {
                if (file.isFile) {
                    file.copyTo(File(file.parentFile, "${file.name}.corrupt"), overwrite = true)
                }
            }
            AnimeStoreData()
        }
    }

    private suspend fun <T> withData(block: (AnimeStoreData) -> Pair<AnimeStoreData, T>): T = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = data ?: readFromDisk().also { data = it }
            val (next, result) = block(current)
            if (next !== current) {
                data = next
                persist(next)
            }
            result
        }
    }

    private fun persist(value: AnimeStoreData) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeText(json.encodeToString(value))
        if (!temp.renameTo(file)) {
            // Some file systems (notably older Android storage layers) refuse to rename over
            // an existing file. Fall back to a direct write after the rename fails.
            file.writeText(temp.readText())
            temp.delete()
        }
    }

    private fun SAnime.toEntry(
        id: Long,
        previous: AnimeEntry?,
        now: Long,
    ) = AnimeEntry(
        id = id,
        sourceId = previous?.sourceId ?: 0L,
        url = url,
        title = title,
        thumbnailUrl = thumbnail_url,
        backgroundUrl = background_url,
        description = description,
        genres = getGenres().orEmpty(),
        status = status,
        author = author,
        artist = artist,
        favorite = previous?.favorite ?: false,
        addedAt = previous?.addedAt ?: now,
        lastUpdatedAt = now,
    )

    /**
     * Inserts a new anime or updates the metadata of an existing one. User state such as the
     * favorite flag and episode progress is always preserved.
     */
    suspend fun upsertFromSource(
        sourceId: Long,
        sAnime: SAnime,
        now: Long = System.currentTimeMillis(),
    ): AnimeEntry = withData { current ->
        val existing = current.animes.firstOrNull { it.sourceId == sourceId && it.url == sAnime.url }
        val id = existing?.id ?: current.nextId
        val entry = sAnime.toEntry(id, existing, now).copy(sourceId = sourceId)
        val animes = if (existing == null) {
            current.animes + entry
        } else {
            current.animes.map { if (it.id == id) entry else it }
        }
        current.copy(
            nextId = if (existing == null) current.nextId + 1 else current.nextId,
            animes = animes,
        ) to entry
    }

    suspend fun getAnime(id: Long): AnimeEntry? = withData { current ->
        current to current.animes.firstOrNull { it.id == id }
    }

    suspend fun getAllAnime(): List<AnimeEntry> = withData { current ->
        current to current.animes
    }

    suspend fun setFavorite(id: Long, favorite: Boolean): AnimeEntry? = withData { current ->
        var updated: AnimeEntry? = null
        val animes = current.animes.map {
            if (it.id == id) {
                it.copy(favorite = favorite).also { entry -> updated = entry }
            } else {
                it
            }
        }
        if (updated == null) current to null else current.copy(animes = animes) to updated
    }

    suspend fun getFavorites(): List<AnimeEntry> = withData { current ->
        current to current.animes
            .filter { it.favorite }
            .sortedWith(compareBy<AnimeEntry> { it.title.lowercase() }.thenBy { it.id })
    }

    suspend fun removeAnime(id: Long) {
        withData { current ->
            val remaining = current.animes.filterNot { it.id == id }
            if (remaining.size == current.animes.size) {
                current to Unit
            } else {
                current.copy(
                    animes = remaining,
                    episodes = current.episodes.filterNot { it.animeId == id },
                ) to Unit
            }
        }
    }

    /**
     * Replaces the episode list for [animeId] while preserving playback progress, seen flags and
     * watch history for episodes whose URL is still present.
     */
    suspend fun syncEpisodes(animeId: Long, episodes: List<SEpisode>): List<AnimeEpisode> = withData { current ->
        val previousByUrl = current.episodes
            .filter { it.animeId == animeId }
            .associateBy { it.url }

        val synced = episodes.map { episode ->
            val previous = previousByUrl[episode.url]
            AnimeEpisode(
                animeId = animeId,
                url = episode.url,
                name = episode.name,
                episodeNumber = episode.episode_number,
                filler = episode.fillermark,
                scanlator = episode.scanlator,
                dateUpload = episode.date_upload,
                summary = episode.summary,
                thumbnailUrl = episode.preview_url,
                lastPositionMs = previous?.lastPositionMs ?: 0L,
                durationMs = previous?.durationMs ?: 0L,
                seen = previous?.seen ?: false,
                lastWatchedAt = previous?.lastWatchedAt ?: 0L,
            )
        }

        val others = current.episodes.filterNot { it.animeId == animeId }
        current.copy(episodes = others + synced) to synced
    }

    suspend fun getEpisodes(animeId: Long): List<AnimeEpisode> = withData { current ->
        current to current.episodes
            .filter { it.animeId == animeId }
            .sortedWith(
                compareBy<AnimeEpisode> { if (it.episodeNumber > 0f) it.episodeNumber else Float.MAX_VALUE }
                    .thenBy { it.name.lowercase() },
            )
    }

    suspend fun getEpisode(animeId: Long, episodeUrl: String): AnimeEpisode? = withData { current ->
        current to current.episodes.firstOrNull { it.animeId == animeId && it.url == episodeUrl }
    }

    suspend fun updateEpisodeProgress(
        animeId: Long,
        episodeUrl: String,
        positionMs: Long,
        durationMs: Long,
        seen: Boolean,
        watchedAt: Long = System.currentTimeMillis(),
    ): AnimeEpisode? = withData { current ->
        var updated: AnimeEpisode? = null
        val episodes = current.episodes.map { episode ->
            if (episode.animeId == animeId && episode.url == episodeUrl) {
                episode.copy(
                    lastPositionMs = positionMs.coerceAtLeast(0L),
                    durationMs = durationMs.coerceAtLeast(0L),
                    seen = seen,
                    lastWatchedAt = watchedAt,
                ).also { updated = it }
            } else {
                episode
            }
        }
        if (updated == null) current to null else current.copy(episodes = episodes) to updated
    }

    suspend fun markEpisodeSeen(
        animeId: Long,
        episodeUrl: String,
        seen: Boolean,
        watchedAt: Long = System.currentTimeMillis(),
    ): AnimeEpisode? {
        val existing = getEpisode(animeId, episodeUrl) ?: return null
        return updateEpisodeProgress(
            animeId = animeId,
            episodeUrl = episodeUrl,
            positionMs = if (seen) existing.durationMs else 0L,
            durationMs = existing.durationMs,
            seen = seen,
            watchedAt = watchedAt,
        )
    }

    suspend fun getRecentlyWatched(limit: Int = 50): List<RecentlyWatched> = withData { current ->
        val animesById = current.animes.associateBy { it.id }
        val history = current.episodes
            .asSequence()
            .filter { it.lastWatchedAt > 0L }
            .sortedByDescending { it.lastWatchedAt }
            .distinctBy { it.animeId }
            .mapNotNull { episode ->
                animesById[episode.animeId]?.let { RecentlyWatched(it, episode) }
            }
            .take(limit)
            .toList()
        current to history
    }
}
