package eu.kanade.tachiyomi.data.discord

data class DiscordPresenceContent(
    val details: String,
    val state: String?,
    val reading: Boolean,
)

object DiscordPresenceFormatter {
    const val LOGO_URL =
        "https://raw.githubusercontent.com/Itzarataka/Flowborn-/main/docs/flowborn-discord-logo.png"
    const val LOGO_TEXT = "Flowborn"
    const val WEBSITE_URL = "https://github.com/Itzarataka/Flowborn-"

    private const val MAX_FIELD_LENGTH = 128
    private const val UNKNOWN_TITLE = "Flowborn"
    private const val OPENING_CHAPTER = "Opening chapter"
    private val WHITESPACE = Regex("\\s+")

    fun reading(
        title: String?,
        chapterName: String?,
        chapterNumber: String?,
    ): DiscordPresenceContent {
        val cleanTitle = normalize(title).ifBlank { UNKNOWN_TITLE }
        val chapterLabel = normalize(chapterName).ifBlank {
            normalize(chapterNumber).takeIf { it.isNotBlank() }?.let { "Chapter $it" }.orEmpty()
        }
        val state = when {
            chapterLabel.isBlank() -> OPENING_CHAPTER
            codePointCount(chapterLabel) < 2 -> "Ch. $chapterLabel"
            else -> chapterLabel
        }

        return DiscordPresenceContent(
            details = truncate("Reading $cleanTitle"),
            state = truncate(state),
            reading = true,
        )
    }

    fun browsing(): DiscordPresenceContent = DiscordPresenceContent(
        details = "Browsing Flowborn",
        state = null,
        reading = false,
    )

    private fun normalize(value: String?): String {
        return value.orEmpty().replace(WHITESPACE, " ").trim()
    }

    private fun codePointCount(value: String): Int = value.codePointCount(0, value.length)

    private fun truncate(value: String): String {
        if (codePointCount(value) <= MAX_FIELD_LENGTH) return value
        val endIndex = value.offsetByCodePoints(0, MAX_FIELD_LENGTH)
        return value.substring(0, endIndex)
    }
}
