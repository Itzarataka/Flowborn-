package eu.kanade.tachiyomi.anime.data

import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

class AnimeStoreTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `upsert anime, toggle favorite, and reload from disk`() = runTest {
        val file = tempDir.resolve("anime_store.json").toFile()
        val store = AnimeStore(file)

        val anime = store.upsertFromSource(
            sourceId = 42L,
            sAnime = SAnime.create().apply {
                url = "/anime/test-show"
                title = "Test Show"
                thumbnail_url = "https://example.com/poster.jpg"
                description = "A test description"
                genre = "Action, Adventure"
                status = SAnime.ONGOING
            },
        )

        anime.favorite shouldBe false
        anime.title shouldBe "Test Show"

        val updated = store.setFavorite(anime.id, true)
        updated?.favorite shouldBe true

        val reloaded = AnimeStore(File(file.absolutePath))
        val favorites = reloaded.getFavorites()
        favorites shouldHaveSize 1
        favorites.first().id shouldBe anime.id
        favorites.first().title shouldBe "Test Show"
        favorites.first().genres shouldBe listOf("Action", "Adventure")
    }

    @Test
    fun `sync episodes preserves progress and history orders by lastWatchedAt`() = runTest {
        val file = tempDir.resolve("anime_store.json").toFile()
        val store = AnimeStore(file)

        val anime = store.upsertFromSource(
            sourceId = 99L,
            sAnime = SAnime.create().apply {
                url = "/anime/series"
                title = "Series"
            },
        )

        val ep1 = SEpisode.create().apply {
            url = "/ep/1"
            name = "Episode 1"
            episode_number = 1f
        }
        val ep2 = SEpisode.create().apply {
            url = "/ep/2"
            name = "Episode 2"
            episode_number = 2f
        }

        val synced = store.syncEpisodes(anime.id, listOf(ep1, ep2))
        synced shouldHaveSize 2

        store.updateEpisodeProgress(
            animeId = anime.id,
            episodeUrl = "/ep/1",
            positionMs = 120_000L,
            durationMs = 1_440_000L,
            seen = false,
            watchedAt = 1000L,
        )
        store.updateEpisodeProgress(
            animeId = anime.id,
            episodeUrl = "/ep/2",
            positionMs = 1_400_000L,
            durationMs = 1_440_000L,
            seen = true,
            watchedAt = 2000L,
        )

        // Re-syncing from source keeps user progress and seen flags
        val resynced = store.syncEpisodes(
            anime.id,
            listOf(
                SEpisode.create().apply {
                    url = "/ep/1"
                    name = "Episode 1 (HD)"
                    episode_number = 1f
                },
                ep2,
            ),
        )
        resynced.first { it.url == "/ep/1" }.apply {
            name shouldBe "Episode 1 (HD)"
            lastPositionMs shouldBe 120_000L
            seen shouldBe false
        }
        resynced.first { it.url == "/ep/2" }.apply {
            seen shouldBe true
            lastPositionMs shouldBe 1_400_000L
        }

        val history = AnimeStore(file).getRecentlyWatched()
        history shouldHaveSize 1
        history.first().anime.id shouldBe anime.id
        history.first().episode.url shouldBe "/ep/2"
    }
}
