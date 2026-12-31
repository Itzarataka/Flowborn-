package eu.kanade.tachiyomi.data.discord

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test
import java.net.URI
import java.net.URLDecoder

class DiscordOAuthTest {

    @Test
    fun `pkce challenge matches rfc 7636 vector`() {
        DiscordOAuth.codeChallengeS256("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk") shouldBe
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
    }

    @Test
    fun `generated verifier and state are url safe`() {
        DiscordOAuth.generateCodeVerifier() shouldMatch Regex("[A-Za-z0-9_-]{86}")
        DiscordOAuth.generateState() shouldMatch Regex("[A-Za-z0-9_-]{43}")
    }

    @Test
    fun `generated values are unique`() {
        DiscordOAuth.generateCodeVerifier() shouldNotBe DiscordOAuth.generateCodeVerifier()
        DiscordOAuth.generateState() shouldNotBe DiscordOAuth.generateState()
    }

    @Test
    fun `authorization url requests discord code flow with pkce`() {
        val url = DiscordOAuth.buildAuthorizationUrl(
            clientId = "1579747890220498996",
            state = "test-state",
            codeChallenge = "test-challenge",
        )
        val query = URI(url).rawQuery
            .split("&")
            .associate {
                val (key, value) = it.split("=", limit = 2)
                key to URLDecoder.decode(value, Charsets.UTF_8.name())
            }

        query["response_type"] shouldBe "code"
        query["client_id"] shouldBe "1579747890220498996"
        query["redirect_uri"] shouldBe "flowborn://oauth/callback"
        query["scope"] shouldBe "identify"
        query["state"] shouldBe "test-state"
        query["code_challenge"] shouldBe "test-challenge"
        query["code_challenge_method"] shouldBe "S256"
    }

    @Test
    fun `state comparison requires an exact match`() {
        DiscordOAuth.stateMatches("expected", "expected") shouldBe true
        DiscordOAuth.stateMatches("expected", "different") shouldBe false
        DiscordOAuth.stateMatches(null, "expected") shouldBe false
        DiscordOAuth.stateMatches("expected", null) shouldBe false
        DiscordOAuth.stateMatches("", "") shouldBe false
    }

    @Test
    fun `avatar url uses gif for animated avatars`() {
        DiscordOAuth.avatarUrl("123", "a_hash") shouldBe
            "https://cdn.discordapp.com/avatars/123/a_hash.gif?size=128"
        DiscordOAuth.avatarUrl("123", "hash") shouldBe
            "https://cdn.discordapp.com/avatars/123/hash.png?size=128"
        DiscordOAuth.avatarUrl("123", null) shouldBe null
    }
}
