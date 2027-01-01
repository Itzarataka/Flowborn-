package eu.kanade.tachiyomi.anime.extension

import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage

sealed interface AnimeExtension {
    val name: String
    val pkgName: String
    val versionName: String
    val versionCode: Long

    data class Loaded(
        override val name: String,
        override val pkgName: String,
        override val versionName: String,
        override val versionCode: Long,
        val libVersion: Double,
        val lang: String,
        val sources: List<AnimeSource>,
        val isShared: Boolean,
        val signatures: List<String>,
        val repoName: String? = null,
    ) : AnimeExtension

    data class NotLoaded(
        override val name: String,
        override val pkgName: String,
        override val versionName: String,
        override val versionCode: Long,
        val isShared: Boolean,
        val signatures: List<String>,
        val libVersion: Double? = null,
        val reason: Reason,
    ) : AnimeExtension {
        enum class Reason {
            Malformed,
            UnsupportedLibVersion,
            Unsigned,
            Untrusted,
            Failed,
        }
    }
}

data class AnimeRepoState(
    val url: String,
    val name: String? = null,
    val indexUrl: String? = null,
    val signingKeyFingerprint: String? = null,
    val error: String? = null,
)

/**
 * Placeholder source used when an anime source can no longer be loaded.
 */
class StubAnimeSource(
    override val id: Long,
    override val name: String,
    override val lang: String = "",
) : AnimeSource {
    override val supportsLatest: Boolean = false

    override suspend fun getPopularAnime(page: Int): AnimesPage = AnimesPage(emptyList(), false)

    override suspend fun getLatestUpdates(page: Int): AnimesPage = AnimesPage(emptyList(), false)

    override suspend fun getSearchAnime(page: Int, query: String, filters: AnimeFilterList): AnimesPage =
        AnimesPage(emptyList(), false)

    override fun equals(other: Any?): Boolean = other is StubAnimeSource && other.id == id

    override fun hashCode(): Int = id.hashCode()
}
