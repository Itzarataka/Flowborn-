package eu.kanade.tachiyomi.data.discord

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DiscordPresenceFormatterTest {

    @Test
    fun `reading presence includes title and chapter`() {
        val presence = DiscordPresenceFormatter.reading(
            title = "Solo Leveling",
            chapterName = "Chapter 179",
            chapterNumber = "179",
        )

        presence shouldBe DiscordPresenceContent(
            details = "Reading Solo Leveling",
            state = "Chapter 179",
            reading = true,
        )
    }

    @Test
    fun `reading presence falls back to chapter number when name is blank`() {
        val presence = DiscordPresenceFormatter.reading(
            title = "Omniscient Reader",
            chapterName = " ",
            chapterNumber = "42",
        )

        presence.state shouldBe "Chapter 42"
    }

    @Test
    fun `reading presence normalizes whitespace`() {
        val presence = DiscordPresenceFormatter.reading(
            title = "  The\nBeginning   After The End ",
            chapterName = "\tChapter   3  ",
            chapterNumber = null,
        )

        presence shouldBe DiscordPresenceContent(
            details = "Reading The Beginning After The End",
            state = "Chapter 3",
            reading = true,
        )
    }

    @Test
    fun `reading presence fills missing title and chapter`() {
        val presence = DiscordPresenceFormatter.reading(
            title = " ",
            chapterName = null,
            chapterNumber = null,
        )

        presence shouldBe DiscordPresenceContent(
            details = "Reading Flowborn",
            state = "Opening chapter",
            reading = true,
        )
    }

    @Test
    fun `reading presence keeps chapter state at least two characters`() {
        val presence = DiscordPresenceFormatter.reading(
            title = "Manga",
            chapterName = "5",
            chapterNumber = "5",
        )

        presence.state shouldBe "Ch. 5"
    }

    @Test
    fun `reading presence truncates long fields to Discord limit`() {
        val presence = DiscordPresenceFormatter.reading(
            title = "A".repeat(200),
            chapterName = "B".repeat(200),
            chapterNumber = null,
        )

        presence.details.length shouldBe 128
        presence.state?.length shouldBe 128
        presence.details.startsWith("Reading ") shouldBe true
    }

    @Test
    fun `browsing presence uses Flowborn label without chapter`() {
        DiscordPresenceFormatter.browsing() shouldBe DiscordPresenceContent(
            details = "Browsing Flowborn",
            state = null,
            reading = false,
        )
    }
}
