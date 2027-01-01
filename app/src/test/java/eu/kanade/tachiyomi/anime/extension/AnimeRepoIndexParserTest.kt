package eu.kanade.tachiyomi.anime.extension

import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AnimeRepoIndexParserTest {

    @Test
    fun `normalizeRepoUrls handles index json, repo json, and base url`() {
        val fromIndex = AnimeRepoIndexParser.normalizeRepoUrls(
            "https://example.com/repo/index.min.json",
        )
        fromIndex.baseUrl shouldBe "https://example.com/repo"
        fromIndex.indexUrl shouldBe "https://example.com/repo/index.min.json"
        fromIndex.repoMetaUrl shouldBe "https://example.com/repo/repo.json"

        val fromRepo = AnimeRepoIndexParser.normalizeRepoUrls(
            "https://example.com/repo/repo.json",
        )
        fromRepo.baseUrl shouldBe "https://example.com/repo"
        fromRepo.indexUrl shouldBe "https://example.com/repo/index.min.json"

        val fromBase = AnimeRepoIndexParser.normalizeRepoUrls(
            "https://example.com/repo/",
        )
        fromBase.baseUrl shouldBe "https://example.com/repo"
        fromBase.indexUrl shouldBe "https://example.com/repo/index.min.json"
    }

    @Test
    fun `parseIndex decodes string and numeric source ids and strips prefix`() {
        val repoMetaJson = """
            {
              "meta": {
                "name": "Community Repo",
                "website": "https://example.com",
                "signingKeyFingerprint": "abcdef123456"
              }
            }
        """.trimIndent()
        val indexJson = """
            [
              {
                "name": "Aniyomi: Sample Source",
                "pkg": "eu.kanade.tachiyomi.animeextension.en.sample",
                "apk": "aniyomi-en.sample-v14.5.apk",
                "lang": "en",
                "code": 5,
                "version": "14.5",
                "nsfw": 0,
                "sources": [
                  {
                    "name": "Sample",
                    "lang": "en",
                    "id": "4222017068256633289",
                    "baseUrl": "https://sample.test"
                  }
                ]
              },
              {
                "name": "Tachiyomi: Numeric ID Source",
                "pkg": "eu.kanade.tachiyomi.animeextension.all.numeric",
                "apk": "numeric-v16.1.apk",
                "lang": "all",
                "code": 1,
                "version": "16.1",
                "nsfw": 1,
                "sources": [
                  {
                    "name": "Numeric",
                    "lang": "all",
                    "id": 987654321,
                    "baseUrl": "https://numeric.test"
                  }
                ]
              }
            ]
        """.trimIndent()

        val meta = AnimeRepoIndexParser.parseRepoMeta(repoMetaJson)
        meta?.name shouldBe "Community Repo"
        meta?.signingKeyFingerprint shouldBe "abcdef123456"

        val parsed = AnimeRepoIndexParser.parseIndex(
            indexJson = indexJson,
            baseUrl = "https://example.com/repo",
            repoName = meta?.name ?: "Community Repo",
            signingKeyFingerprint = meta?.signingKeyFingerprint,
        )

        parsed shouldHaveSize 2
        parsed[0].name shouldBe "Sample Source"
        parsed[0].libVersion shouldBe 14.0
        parsed[0].apkUrl shouldBe "https://example.com/repo/apk/aniyomi-en.sample-v14.5.apk"
        parsed[0].iconUrl shouldBe "https://example.com/repo/icon/eu.kanade.tachiyomi.animeextension.en.sample.png"
        parsed[0].sources.single().id shouldBe 4222017068256633289L
        parsed[0].nsfw shouldBe false

        parsed[1].name shouldBe "Numeric ID Source"
        parsed[1].libVersion shouldBe 16.0
        parsed[1].sources.single().id shouldBe 987654321L
        parsed[1].nsfw shouldBe true
    }
}
