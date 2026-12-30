package com.example

import com.example.data.local.HistoryDao
import com.example.data.local.HistoryEntity
import com.example.data.local.LibraryDao
import com.example.data.local.LibraryEntity
import com.example.data.local.LibraryRepository
import com.example.data.provider.MediaDataNormalizer
import com.example.data.remote.AniListDetailsResponse
import com.example.data.remote.EverythingMoeRepository
import com.example.data.remote.NetworkClient
import com.example.domain.model.ApiProvider
import com.example.domain.model.ExternalProviderIds
import com.example.domain.model.MangaMedia
import com.example.domain.model.MangaRelation
import com.example.domain.model.MangaTrailer
import com.example.domain.model.MediaKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun mediaKindClassifiesMangaManhwaManhuaAndLightNovelsStrictly() {
        assertEquals(MediaKind.MANGA, MediaKind.fromApi("MANGA", "JP"))
        assertEquals(MediaKind.MANGA, MediaKind.fromApi("ONE_SHOT", "JP"))
        assertEquals(MediaKind.MANHWA, MediaKind.fromApi("MANGA", "KR"))
        assertEquals(MediaKind.MANHUA, MediaKind.fromApi("MANGA", "CN"))
        assertEquals(MediaKind.MANHUA, MediaKind.fromApi("MANGA", "TW"))
        assertEquals(MediaKind.LIGHT_NOVEL, MediaKind.fromApi("NOVEL", "JP"))
        assertEquals(MediaKind.LIGHT_NOVEL, MediaKind.fromApi("NOVEL", "KR"))
    }

    @Test
    fun trailerGeneratesYoutubeThumbnailAndEmbedUrls() {
        val trailer = MangaTrailer(id = "abc123XYZ", site = "youtube", thumbnailUrl = null)
        assertEquals("https://img.youtube.com/vi/abc123XYZ/hqdefault.jpg", trailer.bestThumbnail)
        assertEquals("https://www.youtube.com/watch?v=abc123XYZ", trailer.watchUrl)
        assertEquals("https://www.youtube.com/embed/abc123XYZ?autoplay=1&rel=0", trailer.embedUrl)
    }

    @Test
    fun continuationsAndRelationsSeparateSequelsCleanly() {
        val sequel = MangaRelation(
            id = 200,
            title = "Solo Leveling: Ragnarok",
            coverUrl = "https://example.com/rag.jpg",
            kind = MediaKind.MANHWA,
            relationType = "SEQUEL",
        )
        val prequel = MangaRelation(
            id = 100,
            title = "Solo Leveling Side Story",
            coverUrl = "https://example.com/side.jpg",
            kind = MediaKind.MANHWA,
            relationType = "SIDE_STORY",
        )
        val media = MangaMedia(
            id = 150,
            titleEnglish = "Solo Leveling",
            format = "MANGA",
            countryOfOrigin = "KR",
            relations = listOf(sequel, prequel),
        )

        assertEquals(1, media.continuations.size)
        assertEquals("Solo Leveling: Ragnarok", media.continuations.first().title)
        assertEquals("Continuation", media.continuations.first().relationLabel)
        assertEquals(1, media.otherRelations.size)
        assertEquals("Side Story", media.otherRelations.first().relationLabel)
    }

    @Test
    fun aniListDetailsParserIgnoresUnknownFieldsAndHandlesNullsGracefully() {
        val raw = """
            {
              "data": {
                "Media": {
                  "id": 105398,
                  "type": "MANGA",
                  "format": "MANGA",
                  "countryOfOrigin": "KR",
                  "status": "FINISHED",
                  "chapters": 201,
                  "averageScore": 86,
                  "title": { "romaji": "Na Honjaman Level Up", "english": "Solo Leveling", "native": null },
                  "coverImage": { "large": "https://img/l.jpg", "extraLarge": null },
                  "trailer": null,
                  "relations": {
                    "edges": [
                      {
                        "relationType": "ADAPTATION",
                        "node": { "id": 151807, "type": "ANIME", "format": "TV" }
                      },
                      {
                        "relationType": "SEQUEL",
                        "node": { "id": 162000, "type": "MANGA", "format": "MANGA", "countryOfOrigin": "KR", "title": { "english": "Solo Leveling: Ragnarok" } }
                      }
                    ]
                  }
                }
              }
            }
        """.trimIndent()

        val decoded = NetworkClient.json.decodeFromString<AniListDetailsResponse>(raw)
        val dto = decoded.data?.media
        assertEquals(105398, dto?.id)
        assertNull(dto?.trailer)
        val mangaOnlyRelations = dto?.relations?.edges.orEmpty().filter {
            it.node?.type.equals("MANGA", ignoreCase = true)
        }
        assertEquals(1, mangaOnlyRelations.size)
        assertTrue(mangaOnlyRelations.first().node?.id == 162000)
    }

    @Test
    fun everythingMoeRootScraperExtractsMangaManhwaNovelsAndExcludesOfficialPaywallAndAnime() {
        val sampleRootHtml = """
            <div id="sec-manga">
              <div data-rank="1" data-filter="Best" class="section-item">
                <a href="/s/mangadex" data-link="https://mangadex.org">MangaDex</a>
              </div>
              <div data-rank="2" data-filter="Licensed" class="section-item">
                <a href="/s/mangaplus" data-link="https://mangaplus.shueisha.co.jp">MangaPlus</a>
              </div>
              <div data-rank="3" data-filter="Best" class="section-item">
                <a href="/s/mangapill" data-link="https://mangapill.com">MangaPill</a>
              </div>
            </div>
            <div id="sec-manhwa">
              <div data-rank="1" data-filter="Fast" class="section-item">
                <a href="/s/asura" data-link="https://asuracomic.net">AsuraScans</a>
              </div>
              <div data-rank="2" data-filter="Licensed" class="section-item">
                <a href="/s/webtoon" data-link="https://www.webtoons.com">Webtoons</a>
              </div>
            </div>
            <div id="sec-novel">
              <div data-rank="1" data-filter="Community" class="section-item">
                <a href="/s/novelupdates" data-link="https://www.novelupdates.com">NovelUpdates</a>
              </div>
            </div>
            <div id="sec-anime">
              <div data-rank="1" data-filter="Stream" class="section-item">
                <a href="/s/hianime" data-link="https://hianime.to">HiAnime</a>
              </div>
            </div>
        """.trimIndent()

        val repo = EverythingMoeRepository(
            OkHttpClient(),
            object : com.example.data.local.FeedCacheDao {
                override suspend fun get(key: String) = null
                override suspend fun upsert(entry: com.example.data.local.FeedCacheEntity) {}
                override suspend fun clearAll() {}
            },
        )

        val parsed = repo.parseRootDirectory(sampleRootHtml)
        assertEquals(4, parsed.size)
        assertTrue(parsed.any { it.name == "MangaDex" && MediaKind.MANGA in it.supportedKinds })
        assertTrue(parsed.any { it.name == "MangaPill" && MediaKind.MANGA in it.supportedKinds })
        assertTrue(parsed.any { it.name == "AsuraScans" && MediaKind.MANHWA in it.supportedKinds })
        assertTrue(parsed.any { it.name == "NovelUpdates" && MediaKind.LIGHT_NOVEL in it.supportedKinds })
        assertTrue(parsed.none { it.name.contains("MangaPlus", ignoreCase = true) })
        assertTrue(parsed.none { it.name.contains("Webtoons", ignoreCase = true) })
        assertTrue(parsed.none { it.name.contains("HiAnime", ignoreCase = true) })
        assertTrue(repo.buildSearchUrl(parsed.first { it.name == "MangaPill" }, "Solo Leveling").contains("mangapill.com/search?q=Solo+Leveling"))
    }

    @Test
    fun mediaHelpersExposeThumbCoverFormattedRatingAndCleanHtmlDescription() {
        val media = MangaMedia(
            id = 42,
            titleEnglish = "Omniscient Reader",
            coverLarge = "https://img/large.jpg",
            coverExtraLarge = "https://img/xl.jpg",
            averageScore = 88,
            description = "<p>Only I know the <b>end</b> of this world.&nbsp;Stay alive.</p>",
        )
        assertEquals("https://img/large.jpg", media.bestThumbCover)
        assertEquals("https://img/xl.jpg", media.bestCover)
        assertEquals("8.8", media.formattedRating)
        assertEquals("Only I know the end of this world. Stay alive.", media.cleanDescription)
    }

    @Test
    fun lightNovelExtractorParsesProseParagraphsIllustrationsAndFiltersNoise() {
        val sampleChapterHtml = """
            <html>
              <head><title>Chapter 12</title></head>
              <body>
                <h1 class="chr-title">Chapter 12: The Hidden Floor</h1>
                <div id="chr-content">
                  <img src="/uploads/illust_01.jpg" />
                  <img src="/assets/avatar_user.png" />
                  <p>The obsidian staircase descended far beneath the academy courtyard.</p>
                  <p>Previous Chapter</p>
                  <p>&ldquo;Watch your step,&rdquo; Elena whispered, raising her silver lantern into the mist.</p>
                  <p>Please enable javascript to view comments.</p>
                  <p>Rows of ancient rune tablets hummed quietly along the damp stone walls.</p>
                </div>
                <div class="chr-nav"><a href="/ch-13">Next Chapter</a></div>
              </body>
            </html>
        """.trimIndent()

        val extractor = com.example.data.remote.LightNovelAndMirrorExtractors(OkHttpClient())
        val parsed = extractor.extractNovelChapterContent(
            html = sampleChapterHtml,
            chapterUrl = "https://novelbin.com/b/example-novel/chapter-12",
        )

        assertEquals(com.example.domain.model.ReaderContentType.NOVEL_TEXT, parsed.contentType)
        assertEquals("Chapter 12: The Hidden Floor", parsed.chapterTitle)
        assertEquals(3, parsed.novelParagraphs.size)
        assertTrue(parsed.novelParagraphs[0].contains("obsidian staircase"))
        assertEquals("\"Watch your step,\" Elena whispered, raising her silver lantern into the mist.", parsed.novelParagraphs[1])
        assertTrue(parsed.novelParagraphs.none { it.contains("Previous Chapter") || it.contains("javascript", true) })
        assertEquals(listOf("https://novelbin.com/uploads/illust_01.jpg"), parsed.novelImages)
        assertTrue(parsed.estimatedMinutes >= 1)
    }

    @Test
    fun multiSourceAndEverythingMoeSupportVisualAndLightNovelExtractorsInApp() {
        val client = OkHttpClient()
        val multi = com.example.data.remote.MultiSourceMangaRepository(
            client = client,
            mangaDexRepository = com.example.data.remote.MangaDexRepository(client),
        )
        val ids = multi.nativeSources.map { it.id }.toSet()
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_MANGAPILL in ids)
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_WEEBCENTRAL in ids)
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_ASURA in ids)
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_BATO in ids)
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_NOVELBIN in ids)
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_FREEWEBNOVEL in ids)
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_NOVELBUDDY in ids)
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_ROYALROAD in ids)
        assertTrue(com.example.data.remote.MultiSourceMangaRepository.SOURCE_WTRLAB in ids)
        assertTrue(multi.isNovelSource(com.example.data.remote.MultiSourceMangaRepository.SOURCE_NOVELBIN))
        assertFalse(multi.isNovelSource(com.example.data.remote.MultiSourceMangaRepository.SOURCE_MANGADEX))

        val emRepo = EverythingMoeRepository(
            client,
            object : com.example.data.local.FeedCacheDao {
                override suspend fun get(key: String) = null
                override suspend fun upsert(entry: com.example.data.local.FeedCacheEntity) {}
                override suspend fun clearAll() {}
            },
        )
        assertEquals(
            com.example.data.remote.MultiSourceMangaRepository.SOURCE_ASURA,
            emRepo.resolveNativeExtractorIdForHost("https://asuracomic.net"),
        )
        assertEquals(
            com.example.data.remote.MultiSourceMangaRepository.SOURCE_NOVELBIN,
            emRepo.resolveNativeExtractorIdForHost("https://novelbin.com"),
        )
    }

    @Test
    fun mediaDataNormalizerKeepsAniListIdsStable() {
        val aniId = MediaDataNormalizer.computeAppMediaId(ApiProvider.ANILIST, "30013")
        assertEquals(30013, aniId)
        assertEquals(ApiProvider.ANILIST to "30013", MediaDataNormalizer.inferProviderAndOriginalId(aniId))
    }

    @Test
    fun readingProgressPersistsAcrossLocalLibraryAndHistory() = runTest {
        val repo = LibraryRepository(InMemoryLibraryDao(), InMemoryHistoryDao())
        val solo = MangaMedia(
            id = 105398,
            titleEnglish = "Solo Leveling",
            format = "MANGA",
            countryOfOrigin = "KR",
            provider = ApiProvider.ANILIST,
            originalId = "105398",
            externalIds = ExternalProviderIds(aniListId = 105398),
        )
        repo.toggleSave(solo)
        repo.saveReadingProgress(
            mediaId = solo.id,
            title = solo.displayTitle,
            cover = "",
            chapterId = "ch-42",
            chapterLabel = "Ch. 42",
            sourceId = "mangadex",
            pageIndex = 7,
            totalPages = 22,
            canonicalKey = solo.resolvedCanonicalKey,
            chapterNumber = "42",
            aniListId = 105398,
        )

        val matchedBookmark = repo.observeEntryForMedia(solo).first()
        val matchedHistory = repo.observeHistoryForMedia(solo).first()
        assertNotNull(matchedBookmark)
        assertNotNull(matchedHistory)
        assertEquals(42, matchedBookmark?.chaptersRead)
        assertEquals("Ch. 42", matchedHistory?.chapterLabel)
        assertEquals(7, matchedHistory?.pageIndex)
        assertFalse(matchedHistory?.sourceId.isNullOrBlank())
    }

    private class InMemoryLibraryDao : LibraryDao {
        private val store = MutableStateFlow<List<LibraryEntity>>(emptyList())
        override fun observeAll(): Flow<List<LibraryEntity>> = store
        override fun observeById(mediaId: Int): Flow<LibraryEntity?> = store.map { list -> list.firstOrNull { it.mediaId == mediaId } }
        override fun observeMatching(mediaId: Int, canonicalKey: String, aniListId: Int?, malId: Int?, kitsuId: String?) =
            store.map { list -> findIn(list, mediaId, canonicalKey, aniListId, malId, kitsuId) }
        override suspend fun getAllSnapshot(): List<LibraryEntity> = store.value
        override suspend fun getById(mediaId: Int) = store.value.firstOrNull { it.mediaId == mediaId }
        override suspend fun findMatching(mediaId: Int, canonicalKey: String, aniListId: Int?, malId: Int?, kitsuId: String?) =
            findIn(store.value, mediaId, canonicalKey, aniListId, malId, kitsuId)
        override suspend fun upsert(item: LibraryEntity) {
            store.value = store.value.filterNot { it.mediaId == item.mediaId } + item
        }
        override suspend fun deleteById(mediaId: Int) {
            store.value = store.value.filterNot { it.mediaId == mediaId }
        }
        override suspend fun deleteMatching(mediaId: Int, canonicalKey: String) {
            store.value = store.value.filterNot { it.mediaId == mediaId || (canonicalKey.isNotBlank() && it.canonicalKey == canonicalKey) }
        }
        override suspend fun clearAll() {
            store.value = emptyList()
        }
        private fun findIn(
            list: List<LibraryEntity>,
            mediaId: Int,
            canonicalKey: String,
            aniListId: Int?,
            malId: Int?,
            kitsuId: String?,
        ): LibraryEntity? =
            list.firstOrNull {
                it.mediaId == mediaId ||
                    (canonicalKey.isNotBlank() && it.canonicalKey == canonicalKey) ||
                    (aniListId != null && it.aniListId == aniListId) ||
                    (malId != null && it.malId == malId) ||
                    (!kitsuId.isNullOrBlank() && it.kitsuId == kitsuId)
            }
    }

    private class InMemoryHistoryDao : HistoryDao {
        private val store = MutableStateFlow<List<HistoryEntity>>(emptyList())
        override fun observeAll(): Flow<List<HistoryEntity>> = store
        override fun observeByMediaId(mediaId: Int): Flow<HistoryEntity?> = store.map { list -> list.firstOrNull { it.mediaId == mediaId } }
        override fun observeMatching(mediaId: Int, canonicalKey: String, aniListId: Int?, malId: Int?, kitsuId: String?) =
            store.map { list -> findIn(list, mediaId, canonicalKey, aniListId, malId, kitsuId) }
        override suspend fun findMatching(mediaId: Int, canonicalKey: String, aniListId: Int?, malId: Int?, kitsuId: String?) =
            findIn(store.value, mediaId, canonicalKey, aniListId, malId, kitsuId)
        override suspend fun getAllSnapshot(): List<HistoryEntity> = store.value
        override suspend fun getByMediaId(mediaId: Int) = store.value.firstOrNull { it.mediaId == mediaId }
        override suspend fun deleteByMediaId(mediaId: Int) {
            store.value = store.value.filterNot { it.mediaId == mediaId }
        }
        override suspend fun upsert(item: HistoryEntity) {
            store.value = store.value.filterNot { it.mediaId == item.mediaId } + item
        }
        override suspend fun clearAll() {
            store.value = emptyList()
        }
        private fun findIn(
            list: List<HistoryEntity>,
            mediaId: Int,
            canonicalKey: String,
            aniListId: Int?,
            malId: Int?,
            kitsuId: String?,
        ): HistoryEntity? =
            list.firstOrNull {
                it.mediaId == mediaId ||
                    (canonicalKey.isNotBlank() && it.canonicalKey == canonicalKey) ||
                    (aniListId != null && it.aniListId == aniListId) ||
                    (malId != null && it.malId == malId) ||
                    (!kitsuId.isNullOrBlank() && it.kitsuId == kitsuId)
            }
    }
}
