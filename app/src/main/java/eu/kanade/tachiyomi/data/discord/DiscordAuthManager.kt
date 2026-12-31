package eu.kanade.tachiyomi.data.discord

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import logcat.LogPriority
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import tachiyomi.core.common.util.system.logcat
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.time.Duration.Companion.seconds

data class DiscordAccount(
    val userId: String,
    val username: String,
    val displayName: String?,
    val avatarUrl: String?,
    val expiresAtMs: Long,
) {
    val label: String
        get() = displayName?.takeIf { it.isNotBlank() } ?: username
}

@Inject
@SingleIn(AppScope::class)
class DiscordAuthManager(
    context: Context,
    private val json: Json,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15.seconds)
        .readTimeout(15.seconds)
        .callTimeout(30.seconds)
        .build()

    private val _account = MutableStateFlow(loadStoredAccount())
    val account: StateFlow<DiscordAccount?> = _account.asStateFlow()

    val isConnected: Boolean
        get() = _account.value != null

    @Synchronized
    fun buildAuthorizationUrl(): String? {
        val clientId = discordClientId() ?: return null
        val verifier = DiscordOAuth.generateCodeVerifier()
        val challenge = DiscordOAuth.codeChallengeS256(verifier)
        val state = DiscordOAuth.generateState()
        prefs.edit()
            .putString(KEY_PENDING_VERIFIER, verifier)
            .putString(KEY_PENDING_STATE, state)
            .commit()
        return DiscordOAuth.buildAuthorizationUrl(
            clientId = clientId,
            state = state,
            codeChallenge = challenge,
        )
    }

    suspend fun completeAuthorization(uri: Uri): Result<DiscordAccount> = withContext(Dispatchers.IO) {
        runCatching {
            if (uri.scheme != "flowborn" || uri.host != "oauth" || uri.path?.startsWith("/callback") != true) {
                error("Unexpected Discord sign-in redirect")
            }

            val expectedState = prefs.getString(KEY_PENDING_STATE, null)
            val verifier = prefs.getString(KEY_PENDING_VERIFIER, null)
            val returnedState = uri.getQueryParameter("state")
            if (!DiscordOAuth.stateMatches(expectedState, returnedState)) {
                error("Sign-in session expired or state did not match; please try again")
            }
            clearPendingAuthorization()

            val providerError = uri.getQueryParameter("error")
            if (!providerError.isNullOrBlank()) {
                if (providerError == "access_denied") {
                    error("Sign-in was cancelled")
                }
                val description = uri.getQueryParameter("error_description")
                error(description?.takeIf { it.isNotBlank() } ?: providerError)
            }

            val code = uri.getQueryParameter("code")
            if (code.isNullOrBlank()) {
                error("Discord did not return an authorization code")
            }
            if (verifier.isNullOrBlank()) {
                error("Sign-in session expired; please try again")
            }

            val clientId = discordClientId() ?: error("Discord sign-in is not configured in this build")
            val token = requestToken(
                FormBody.Builder()
                    .add("grant_type", "authorization_code")
                    .add("client_id", clientId)
                    .add("code", code)
                    .add("code_verifier", verifier)
                    .add("redirect_uri", DiscordOAuth.REDIRECT_URI)
                    .build(),
            )
            val profile = fetchProfile(token.accessToken)
            storeSession(token, profile, fallbackRefreshToken = null)
        }
    }

    suspend fun refreshSessionIfNeeded() {
        val session = _account.value ?: return
        if (session.expiresAtMs > System.currentTimeMillis() + REFRESH_WINDOW_MS) return

        val clientId = discordClientId() ?: return
        val refreshToken = decrypt(prefs.getString(KEY_REFRESH_TOKEN, null)) ?: return

        withContext(Dispatchers.IO) {
            runCatching {
                val token = requestToken(
                    FormBody.Builder()
                        .add("grant_type", "refresh_token")
                        .add("refresh_token", refreshToken)
                        .add("client_id", clientId)
                        .build(),
                )
                val profile = fetchProfile(token.accessToken)
                storeSession(token, profile, fallbackRefreshToken = refreshToken)
            }.onFailure { error ->
                logcat(LogPriority.WARN, error) { "Failed to refresh Discord account session" }
                if (error is DiscordOAuthException && error.invalidGrant) {
                    clearSession()
                }
            }
        }
    }

    fun disconnect() {
        clearPendingAuthorization()
        clearSession()
    }

    private fun requestToken(form: FormBody): TokenResponse {
        val request = Request.Builder()
            .url(TOKEN_ENDPOINT)
            .header("Accept", "application/json")
            .post(form)
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) {
                throw DiscordOAuthException(
                    message = parseDiscordError(body, "Discord token request failed (${response.code})"),
                    invalidGrant = response.code == 400 && body.contains("invalid_grant"),
                )
            }
            return json.decodeFromString<TokenResponse>(body).also {
                if (it.accessToken.isBlank()) {
                    error("Discord token response did not include an access token")
                }
            }
        }
    }

    private fun fetchProfile(accessToken: String): DiscordProfile {
        val request = Request.Builder()
            .url(PROFILE_ENDPOINT)
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            val body = response.body.string()
            if (!response.isSuccessful) {
                throw DiscordOAuthException(
                    parseDiscordError(body, "Discord profile request failed (${response.code})"),
                )
            }
            val user = json.decodeFromString<UserResponse>(body)
            if (user.id.isBlank() || user.username.isBlank()) {
                error("Discord profile response was incomplete")
            }
            return DiscordProfile(
                userId = user.id,
                username = user.username,
                displayName = user.globalName?.takeIf { it.isNotBlank() },
                avatarUrl = DiscordOAuth.avatarUrl(user.id, user.avatar),
            )
        }
    }

    private fun storeSession(
        token: TokenResponse,
        profile: DiscordProfile,
        fallbackRefreshToken: String?,
    ): DiscordAccount {
        val now = System.currentTimeMillis()
        val ttlMs = if (token.expiresIn > 0) {
            token.expiresIn * 1000L
        } else {
            DEFAULT_TOKEN_TTL_MS
        }
        val expiresAt = now + ttlMs
        val refreshToken = token.refreshToken?.takeIf { it.isNotBlank() } ?: fallbackRefreshToken
        val account = DiscordAccount(
            userId = profile.userId,
            username = profile.username,
            displayName = profile.displayName,
            avatarUrl = profile.avatarUrl,
            expiresAtMs = expiresAt,
        )

        val encryptedAccess = encrypt(token.accessToken)
        val encryptedRefresh = refreshToken?.let(::encrypt)
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, encryptedAccess)
            .apply {
                if (encryptedRefresh != null) {
                    putString(KEY_REFRESH_TOKEN, encryptedRefresh)
                } else {
                    remove(KEY_REFRESH_TOKEN)
                }
            }
            .putString(KEY_USER_ID, profile.userId)
            .putString(KEY_USERNAME, profile.username)
            .putString(KEY_DISPLAY_NAME, profile.displayName)
            .putString(KEY_AVATAR_URL, profile.avatarUrl)
            .putLong(KEY_EXPIRES_AT, expiresAt)
            .apply()
        _account.value = account
        return account
    }

    private fun loadStoredAccount(): DiscordAccount? {
        val userId = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val username = prefs.getString(KEY_USERNAME, null)?.takeIf { it.isNotBlank() } ?: return null
        val hasSession = !decrypt(prefs.getString(KEY_ACCESS_TOKEN, null)).isNullOrBlank() ||
            !decrypt(prefs.getString(KEY_REFRESH_TOKEN, null)).isNullOrBlank()
        if (!hasSession) return null
        return DiscordAccount(
            userId = userId,
            username = username,
            displayName = prefs.getString(KEY_DISPLAY_NAME, null)?.takeIf { it.isNotBlank() },
            avatarUrl = prefs.getString(KEY_AVATAR_URL, null)?.takeIf { it.isNotBlank() },
            expiresAtMs = prefs.getLong(KEY_EXPIRES_AT, 0L),
        )
    }

    private fun clearSession() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USERNAME)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_AVATAR_URL)
            .remove(KEY_EXPIRES_AT)
            .apply()
        _account.value = null
    }

    private fun clearPendingAuthorization() {
        prefs.edit()
            .remove(KEY_PENDING_STATE)
            .remove(KEY_PENDING_VERIFIER)
            .apply()
    }

    private fun discordClientId(): String? =
        BuildConfig.DISCORD_CLIENT_ID.trim().takeIf { it.isNotEmpty() && it.toLongOrNull() != null }

    private fun parseDiscordError(body: String, fallback: String): String {
        val payload = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            ?: return fallback
        return payload["error_description"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: payload["message"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: payload["error"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: fallback
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String?): String? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val parts = encoded.split(':')
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return keyGenerator.generateKey()
    }

    @Serializable
    private data class TokenResponse(
        @SerialName("access_token") val accessToken: String = "",
        @SerialName("refresh_token") val refreshToken: String? = null,
        @SerialName("expires_in") val expiresIn: Long = 0,
    )

    @Serializable
    private data class UserResponse(
        val id: String = "",
        val username: String = "",
        @SerialName("global_name") val globalName: String? = null,
        val avatar: String? = null,
    )

    private data class DiscordProfile(
        val userId: String,
        val username: String,
        val displayName: String?,
        val avatarUrl: String?,
    )

    private class DiscordOAuthException(
        message: String,
        val invalidGrant: Boolean = false,
    ) : Exception(message)

    companion object {
        private const val TOKEN_ENDPOINT = "https://discord.com/api/oauth2/token"
        private const val PROFILE_ENDPOINT = "https://discord.com/api/users/@me"
        private const val PREFS_NAME = "flowborn_discord_auth"
        private const val KEY_ALIAS = "flowborn_discord_oauth_aes_key"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_AVATAR_URL = "avatar_url"
        private const val KEY_EXPIRES_AT = "expires_at"
        private const val KEY_PENDING_STATE = "pending_state"
        private const val KEY_PENDING_VERIFIER = "pending_verifier"
        private const val REFRESH_WINDOW_MS = 24 * 60 * 60 * 1000L
        private const val DEFAULT_TOKEN_TTL_MS = 7 * 24 * 60 * 60 * 1000L
    }
}
