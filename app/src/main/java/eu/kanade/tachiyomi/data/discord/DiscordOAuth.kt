package eu.kanade.tachiyomi.data.discord

import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

object DiscordOAuth {
    const val REDIRECT_URI = "flowborn://oauth/callback"
    const val SCOPE = "identify"

    private const val AUTHORIZE_ENDPOINT = "https://discord.com/oauth2/authorize"
    private const val BASE64_URL_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    fun generateCodeVerifier(random: SecureRandom = SecureRandom()): String =
        base64Url(randomBytes(64, random))

    fun codeChallengeS256(verifier: String): String =
        base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    fun generateState(random: SecureRandom = SecureRandom()): String =
        base64Url(randomBytes(32, random))

    fun buildAuthorizationUrl(
        clientId: String,
        state: String,
        codeChallenge: String,
    ): String = buildString {
        append(AUTHORIZE_ENDPOINT)
        append("?response_type=code")
        append("&client_id=")
        append(encodeQuery(clientId))
        append("&redirect_uri=")
        append(encodeQuery(REDIRECT_URI))
        append("&scope=")
        append(encodeQuery(SCOPE))
        append("&state=")
        append(encodeQuery(state))
        append("&code_challenge=")
        append(encodeQuery(codeChallenge))
        append("&code_challenge_method=S256")
    }

    fun stateMatches(expected: String?, returned: String?): Boolean {
        if (expected.isNullOrEmpty() || returned.isNullOrEmpty()) return false
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            returned.toByteArray(Charsets.UTF_8),
        )
    }

    fun avatarUrl(userId: String, avatarHash: String?): String? {
        if (avatarHash.isNullOrBlank()) return null
        val extension = if (avatarHash.startsWith("a_")) "gif" else "png"
        return "https://cdn.discordapp.com/avatars/$userId/$avatarHash.$extension?size=128"
    }

    internal fun base64Url(bytes: ByteArray): String {
        val output = StringBuilder((bytes.size + 2) / 3 * 4)
        var index = 0
        while (index + 2 < bytes.size) {
            val value = ((bytes[index].toInt() and 0xFF) shl 16) or
                ((bytes[index + 1].toInt() and 0xFF) shl 8) or
                (bytes[index + 2].toInt() and 0xFF)
            output.append(BASE64_URL_ALPHABET[(value ushr 18) and 0x3F])
            output.append(BASE64_URL_ALPHABET[(value ushr 12) and 0x3F])
            output.append(BASE64_URL_ALPHABET[(value ushr 6) and 0x3F])
            output.append(BASE64_URL_ALPHABET[value and 0x3F])
            index += 3
        }
        when (bytes.size - index) {
            1 -> {
                val value = (bytes[index].toInt() and 0xFF) shl 16
                output.append(BASE64_URL_ALPHABET[(value ushr 18) and 0x3F])
                output.append(BASE64_URL_ALPHABET[(value ushr 12) and 0x3F])
            }
            2 -> {
                val value = ((bytes[index].toInt() and 0xFF) shl 16) or
                    ((bytes[index + 1].toInt() and 0xFF) shl 8)
                output.append(BASE64_URL_ALPHABET[(value ushr 18) and 0x3F])
                output.append(BASE64_URL_ALPHABET[(value ushr 12) and 0x3F])
                output.append(BASE64_URL_ALPHABET[(value ushr 6) and 0x3F])
            }
        }
        return output.toString()
    }

    private fun randomBytes(size: Int, random: SecureRandom): ByteArray =
        ByteArray(size).also(random::nextBytes)

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())
}
