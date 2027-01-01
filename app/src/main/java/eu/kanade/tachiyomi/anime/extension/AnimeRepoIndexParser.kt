package eu.kanade.tachiyomi.anime.extension

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

data class AnimeRepoUrls(
    val baseUrl: String,
    val indexUrl: String,
    val repoMetaUrl: String,
)

data class AnimeRepoMeta(
    val name: String? = null,
    val website: String? = null,
    val signingKeyFingerprint: String? = null,
)

data class AnimeExtensionSourceInfo(
    val id: Long,
    val name: String,
    val lang: String,
    val baseUrl: String? = null,
)

data class AnimeAvailableExtension(
    val name: String,
    val pkgName: String,
    val apkName: String,
    val apkUrl: String,
    val iconUrl: String,
    val versionName: String,
    val versionCode: Long,
    val libVersion: Double,
    val lang: String,
    val nsfw: Boolean,
    val sources: List<AnimeExtensionSourceInfo>,
    val repoName: String,
    val repoBaseUrl: String,
    val signingKeyFingerprint: String? = null,
)

object AnimeRepoIndexParser {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val prefixRegex = Regex(
        "^(?:Aniyomi|Tachiyomi|Mihon|Flowborn|Komikku|Yokai)\\s*:\\s*",
        RegexOption.IGNORE_CASE,
    )

    fun normalizeRepoUrls(input: String): AnimeRepoUrls {
        val trimmed = input.trim().trimEnd('/')
        return when {
            trimmed.endsWith("/index.min.json", ignoreCase = true) ||
                trimmed.endsWith("/index.json", ignoreCase = true) -> {
                val base = trimmed.substringBeforeLast('/')
                AnimeRepoUrls(
                    baseUrl = base,
                    indexUrl = trimmed,
                    repoMetaUrl = "$base/repo.json",
                )
            }

            trimmed.endsWith("/repo.json", ignoreCase = true) -> {
                val base = trimmed.substringBeforeLast('/')
                AnimeRepoUrls(
                    baseUrl = base,
                    indexUrl = "$base/index.min.json",
                    repoMetaUrl = trimmed,
                )
            }

            else -> AnimeRepoUrls(
                baseUrl = trimmed,
                indexUrl = "$trimmed/index.min.json",
                repoMetaUrl = "$trimmed/repo.json",
            )
        }
    }

    fun parseRepoMeta(raw: String): AnimeRepoMeta? {
        return runCatching {
            val root = json.parseToJsonElement(raw).jsonObject
            val meta = (root["meta"] as? JsonObject) ?: root
            AnimeRepoMeta(
                name = meta["name"].stringOrNull(),
                website = meta["website"].stringOrNull(),
                signingKeyFingerprint = meta["signingKeyFingerprint"].stringOrNull(),
            )
        }.getOrNull()
    }

    fun parseIndex(
        indexJson: String,
        baseUrl: String,
        repoName: String,
        signingKeyFingerprint: String? = null,
    ): List<AnimeAvailableExtension> {
        val root = runCatching { json.parseToJsonElement(indexJson) }.getOrNull() ?: return emptyList()
        val entries: List<JsonObject> = when (root) {
            is JsonArray -> root.mapNotNull { it as? JsonObject }
            is JsonObject -> {
                // Some repositories wrap the array in an object.
                val array = root["extensions"] ?: root["list"] ?: root["data"]
                (array as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            }
            else -> emptyList()
        }

        val normalizedBase = baseUrl.trimEnd('/')
        return entries.mapNotNull { obj ->
            val pkg = obj["pkg"].stringOrNull()
                ?: obj["packageName"].stringOrNull()
                ?: return@mapNotNull null
            val apk = obj["apk"].stringOrNull() ?: obj["apkName"].stringOrNull() ?: "$pkg.apk"
            val rawName = obj["name"].stringOrNull() ?: pkg
            val cleanName = rawName.replace(prefixRegex, "").ifBlank { pkg }
            val versionName = obj["version"].stringOrNull() ?: ""
            val versionCode = obj["code"].longOrNull() ?: 0L
            val libVersion = parseLibVersion(versionName)
            val lang = obj["lang"].stringOrNull() ?: "all"
            val nsfw = obj["nsfw"].toBooleanFlag()
            val sources = (obj["sources"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.map { source ->
                    AnimeExtensionSourceInfo(
                        id = source["id"].longOrNull() ?: 0L,
                        name = source["name"].stringOrNull() ?: cleanName,
                        lang = source["lang"].stringOrNull() ?: lang,
                        baseUrl = source["baseUrl"].stringOrNull(),
                    )
                }
                .orEmpty()
            val apkUrl = when {
                apk.startsWith("http://") || apk.startsWith("https://") -> apk
                apk.contains('/') -> "$normalizedBase/${apk.trimStart('/')}"
                else -> "$normalizedBase/apk/${apk.trimStart('/')}"
            }
            val iconUrl = "$normalizedBase/icon/$pkg.png"
            AnimeAvailableExtension(
                name = cleanName,
                pkgName = pkg,
                apkName = apk,
                apkUrl = apkUrl,
                iconUrl = iconUrl,
                versionName = versionName,
                versionCode = versionCode,
                libVersion = libVersion,
                lang = lang,
                nsfw = nsfw,
                sources = sources,
                repoName = repoName,
                repoBaseUrl = normalizedBase,
                signingKeyFingerprint = signingKeyFingerprint,
            )
        }
    }

    private fun parseLibVersion(versionName: String): Double {
        return versionName.substringBefore('.').trim().toDoubleOrNull() ?: 0.0
    }

    private fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonElement?.longOrNull(): Long? {
        val primitive = this as? JsonPrimitive ?: return null
        return primitive.longOrNull
            ?: primitive.floatOrNull?.toLong()
            ?: primitive.contentOrNull?.substringBefore('.')?.toLongOrNull()
    }

    private fun JsonElement?.intOrNull(): Int? {
        val primitive = this as? JsonPrimitive ?: return null
        return primitive.intOrNull
            ?: primitive.floatOrNull?.toInt()
            ?: primitive.contentOrNull?.substringBefore('.')?.toIntOrNull()
    }

    private fun JsonElement?.toBooleanFlag(): Boolean {
        val primitive = this as? JsonPrimitive ?: return false
        return primitive.booleanOrNull
            ?: when (primitive.contentOrNull?.lowercase()) {
                "1", "true", "yes" -> true
                else -> (primitive.intOrNull ?: 0) != 0
            }
    }
}
