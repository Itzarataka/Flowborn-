package com.example.data.provider

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.BuildConfig
import com.example.data.local.SettingsPreferences
import com.example.data.local.UserSettings
import com.example.data.remote.NetworkClient
import com.example.domain.model.AccountProvider
import com.example.domain.model.ApiProvider
import com.example.domain.model.ProviderAuthState
import com.example.domain.model.ProviderProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
private data class OAuthTokenResponse(
    val access_token: String = "",
    val refresh_token: String? = null,
    val expires_in: Long = 3600L,
    val token_type: String? = null,
    val error: String? = null,
    val error_description: String? = null,
)

class ProviderSettingsManager(
    private val context: Context,
    private val settingsPreferences: SettingsPreferences,
    private val httpClient: OkHttpClient,
) {
    private val prefs = context.getSharedPreferences("flowborn_provider_secure_prefs", Context.MODE_PRIVATE)
    private val json = NetworkClient.json

    val settingsFlow: Flow<UserSettings> = settingsPreferences.settingsFlow

    private val _authStateMap = MutableStateFlow(loadInitialAuthStates())
    val authStateMap: StateFlow<Map<ApiProvider, ProviderAuthState>> = _authStateMap.asStateFlow()

    private val _discordAuthState = MutableStateFlow(loadDiscordAuthState())
    val discordAuthState: StateFlow<ProviderAuthState> = _discordAuthState.asStateFlow()

    suspend fun setActiveProvider(provider: ApiProvider) = settingsPreferences.setActiveProvider(provider)
    suspend fun setPreferredProvider(provider: ApiProvider) = settingsPreferences.setPreferredProvider(provider)
    suspend fun setAutoFallbackEnabled(enabled: Boolean) = settingsPreferences.setAutoFallbackEnabled(enabled)

    fun getAccessToken(provider: ApiProvider): String? {
        val expiresAt = prefs.getLong("${provider.id}_expires", 0L)
        if (expiresAt in 1 until System.currentTimeMillis()) {
            return null
        }
        return decrypt(prefs.getString("${provider.id}_access", null))
    }

    fun hasStoredCredentials(provider: ApiProvider): Boolean {
        if (!getAccessToken(provider).isNullOrBlank()) return true
        return !decrypt(prefs.getString("${provider.id}_refresh", null)).isNullOrBlank()
    }

    fun getProviderUserId(provider: ApiProvider): String? =
        prefs.getString("${provider.id}_user_id", null)?.takeIf { it.isNotBlank() }

    fun getProviderAvatarUrl(provider: ApiProvider): String? =
        prefs.getString("${provider.id}_avatar", null)?.takeIf { it.isNotBlank() }

    fun getProviderLastSyncMs(provider: ApiProvider): Long =
        prefs.getLong("${provider.id}_last_sync", 0L)

    fun markProviderSynced(provider: ApiProvider, atMs: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("${provider.id}_last_sync", atMs).apply()
        _authStateMap.update { states ->
            val current = states[provider] ?: defaultAuthStateFor(provider)
            states + (provider to current.copy(lastSyncMs = atMs))
        }
    }

    fun saveProviderUserId(provider: ApiProvider, userId: String) {
        if (userId.isNotBlank()) {
            prefs.edit().putString("${provider.id}_user_id", userId).apply()
        }
    }

    fun getEffectiveClientId(provider: ApiProvider): String {
        val runtime = prefs.getString("${provider.id}_client_id", null)?.trim().orEmpty()
        if (runtime.isNotBlank()) return runtime
        return when (provider) {
            ApiProvider.ANILIST -> BuildConfig.ANILIST_CLIENT_ID.trim()
            ApiProvider.MAL -> BuildConfig.MAL_CLIENT_ID.trim()
            ApiProvider.KITSU -> BuildConfig.KITSU_CLIENT_ID.trim()
        }
    }

    fun setManualClientId(provider: ApiProvider, clientId: String) {
        val clean = clientId.trim()
        prefs.edit().apply {
            if (clean.isBlank()) remove("${provider.id}_client_id")
            else putString("${provider.id}_client_id", clean)
        }.apply()
    }

    fun hasDiscordOAuthConfig(): Boolean = BuildConfig.DISCORD_CLIENT_ID.isNotBlank()

    fun signInUnavailableReason(provider: ApiProvider): String? = when (provider) {
        ApiProvider.ANILIST, ApiProvider.MAL -> if (getEffectiveClientId(provider).isBlank()) {
            "Add your ${provider.displayName} public Client ID below to enable official sign-in."
        } else {
            null
        }
        ApiProvider.KITSU -> null
    }

    /**
     * Kitsu's public OAuth 2 password grant. No client secret is required for
     * mobile clients; tokens are stored encrypted in the Android keystore.
     */
    suspend fun signInKitsu(usernameOrEmail: String, password: String): Result<ProviderAuthState> =
        withContext(Dispatchers.IO) {
            runCatching {
                val username = usernameOrEmail.trim()
                require(username.isNotBlank()) { "Enter your Kitsu email or username" }
                require(password.isNotBlank()) { "Enter your Kitsu password" }
                val raw = exchangeKitsuPasswordGrant(username, password)
                val token = decodeTokenResponse(raw, "Kitsu sign-in failed")
                require(token.access_token.isNotBlank()) { "Kitsu returned no access token" }
                val profile = fetchKitsuViewerProfile(token.access_token)
                val displayName = profile?.username
                    ?: username.substringBefore('@').ifBlank { "Kitsu Member" }
                prefs.edit().putString("KITSU_username", displayName).apply()
                saveToken(
                    provider = ApiProvider.KITSU,
                    access = token.access_token,
                    refresh = token.refresh_token,
                    expiresInSec = token.expires_in,
                    username = displayName,
                    avatarUrl = profile?.avatarUrl,
                    methodLabel = "Kitsu Sign-In",
                    userId = profile?.userId,
                )
                _authStateMap.value[ApiProvider.KITSU] ?: defaultAuthStateFor(ApiProvider.KITSU)
            }
        }

    private fun kitsuClientId(): String =
        BuildConfig.KITSU_CLIENT_ID.trim().takeIf { it.isNotBlank() }
            ?: prefs.getString("KITSU_client_id", null)?.trim()?.takeIf { it.isNotBlank() }
            ?: KITSU_PUBLIC_CLIENT_ID

    private fun kitsuClientSecret(): String =
        BuildConfig.KITSU_CLIENT_SECRET.trim().takeIf { it.isNotBlank() }
            ?: KITSU_PUBLIC_CLIENT_SECRET

    private fun exchangeKitsuPasswordGrant(username: String, password: String): String {
        val clientId = kitsuClientId()
        val clientSecret = kitsuClientSecret()
        val endpoints = listOf(
            "https://kitsu.io/api/oauth/token",
        )
        var lastError: Throwable? = null
        for (endpoint in endpoints) {
            val form = FormBody.Builder()
                .add("grant_type", "password")
                .add("username", username)
                .add("password", password)
                .apply {
                    add("client_id", clientId)
                    add("client_secret", clientSecret)
                }
                .build()
            val request = Request.Builder()
                .url(endpoint)
                .header("Accept", "application/json")
                .post(form)
                .build()
            val attempt = runCatching { executeOAuthTokenRequest(request) }
            if (attempt.isSuccess) return attempt.getOrThrow()
            lastError = attempt.exceptionOrNull()
        }
        throw lastError ?: IllegalStateException("Kitsu sign-in failed")
    }

    fun discordSignInUnavailableReason(): String? = if (hasDiscordOAuthConfig()) {
        null
    } else {
        "Discord sign-in is not configured in this build."
    }

    fun getKitsuUsername(): String = prefs.getString("KITSU_username", "").orEmpty()

    fun hasMalOfficialConfig(): Boolean =
        getEffectiveClientId(ApiProvider.MAL).isNotBlank() || !getAccessToken(ApiProvider.MAL).isNullOrBlank()

    fun buildAniListOAuthUrl(): String? =
        getEffectiveClientId(ApiProvider.ANILIST).takeIf { it.isNotBlank() }?.let(::buildAniListOAuthUrl)

    internal fun buildAniListOAuthUrl(clientId: String): String {
        val state = generateOAuthState()
        prefs.edit().putString(pendingStateKey(ApiProvider.ANILIST), state).apply()
        return Uri.Builder()
            .scheme("https")
            .authority("anilist.co")
            .appendEncodedPath("api/v2/oauth/authorize")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("response_type", "token")
            .appendQueryParameter("state", state)
            .build()
            .toString()
    }

    fun buildMalPkceAuthUrl(): String? =
        getEffectiveClientId(ApiProvider.MAL).takeIf { it.isNotBlank() }?.let(::buildMalPkceAuthUrl)

    internal fun buildMalPkceAuthUrl(clientId: String): String {
        val verifier = generatePkceVerifier()
        val challenge = verifier
        val state = generateOAuthState()
        prefs.edit()
            .putString(pendingVerifierKey(ApiProvider.MAL), verifier)
            .putString(pendingStateKey(ApiProvider.MAL), state)
            .apply()
        return Uri.Builder()
            .scheme("https")
            .authority("myanimelist.net")
            .appendEncodedPath("v1/oauth2/authorize")
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "plain")
            .appendQueryParameter("redirect_uri", OAUTH_REDIRECT_URI)
            .appendQueryParameter("state", state)
            .build()
            .toString()
    }

    fun buildDiscordOAuthUrl(): String? =
        BuildConfig.DISCORD_CLIENT_ID.takeIf { it.isNotBlank() }?.let(::buildDiscordOAuthUrl)

    internal fun buildDiscordOAuthUrl(clientId: String): String {
        val verifier = generatePkceVerifier()
        val challenge = generatePkceChallenge(verifier, "S256")
        val state = generateOAuthState()
        prefs.edit()
            .putString(DISCORD_PENDING_VERIFIER, verifier)
            .putString(DISCORD_PENDING_STATE, state)
            .apply()
        return Uri.Builder()
            .scheme("https")
            .authority("discord.com")
            .appendEncodedPath("oauth2/authorize")
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", OAUTH_REDIRECT_URI)
            .appendQueryParameter("scope", "identify")
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .build()
            .toString()
    }

    suspend fun handleOAuthRedirect(uri: Uri): Result<AccountProvider> = withContext(Dispatchers.IO) {
        runCatching {
            val fragmentParams = parseFragmentParams(uri.fragment.orEmpty())
            val providerError = uri.getQueryParameter("error")
                ?: fragmentParams["error"]
            if (!providerError.isNullOrBlank()) {
                val description = uri.getQueryParameter("error_description")
                    ?: fragmentParams["error_description"]
                error("Authentication cancelled (${providerError}${description?.let { ": $it" }.orEmpty()})")
            }

            // AniList implicit grant returns #access_token=...
            val rawAccessToken = if (fragmentParams.containsKey("access_token")) {
                fragmentParams["access_token"].orEmpty()
            } else {
                uri.getQueryParameter("access_token").orEmpty()
            }
            if (rawAccessToken.isNotBlank()) {
                val returnedState = fragmentParams["state"] ?: uri.getQueryParameter("state")
                validateOAuthState(ApiProvider.ANILIST, returnedState, strict = true)
                val expiresIn = fragmentParams["expires_in"]?.toLongOrNull() ?: 31_536_000L
                val profile = fetchAniListViewerProfile(rawAccessToken)
                saveToken(
                    provider = ApiProvider.ANILIST,
                    access = rawAccessToken,
                    refresh = null,
                    expiresInSec = expiresIn,
                    username = profile?.username ?: "AniList Member",
                    avatarUrl = profile?.avatarUrl,
                    methodLabel = "OAuth2 Connected",
                    userId = profile?.userId,
                )
                clearPendingOAuth(ApiProvider.ANILIST)
                return@runCatching AccountProvider.ANILIST
            }

            val code = uri.getQueryParameter("code")
            if (!code.isNullOrBlank()) {
                val state = uri.getQueryParameter("state")
                if (discordPendingStateMatches(state)) {
                    validateDiscordIssuer(uri)
                    validateDiscordState(state)
                    val verifier = prefs.getString(DISCORD_PENDING_VERIFIER, null)
                        ?: error("PKCE session expired; please start Discord sign-in again")
                    val tokenRes = exchangeDiscordCode(code, verifier)
                    require(tokenRes.access_token.isNotBlank()) { "Discord token exchange failed" }
                    val profile = fetchDiscordProfile(tokenRes.access_token)
                        ?: error("Discord profile lookup failed")
                    saveDiscordToken(tokenRes, profile)
                    clearPendingDiscord()
                    return@runCatching AccountProvider.DISCORD
                }

                val provider = when {
                    pendingStateMatches(ApiProvider.MAL, state) -> ApiProvider.MAL
                    else -> error("OAuth session expired; please start sign-in again")
                }
                validateOAuthState(provider, state, strict = true)
                val verifier = prefs.getString(pendingVerifierKey(provider), null)
                    ?: error("PKCE session expired; please start ${provider.displayName} sign-in again")
                val clientId = getEffectiveClientId(provider)
                require(clientId.isNotBlank()) {
                    "${provider.displayName} OAuth is not configured for this build"
                }
                val tokenRes = exchangeAuthorizationCode(provider, clientId, code, verifier)
                require(tokenRes.access_token.isNotBlank()) {
                    "${provider.displayName} token exchange failed"
                }
                val profile = fetchMalViewerProfile(tokenRes.access_token)
                saveToken(
                    provider = provider,
                    access = tokenRes.access_token,
                    refresh = tokenRes.refresh_token,
                    expiresInSec = tokenRes.expires_in,
                    username = profile?.username ?: "MAL User",
                    avatarUrl = profile?.avatarUrl,
                    methodLabel = "OAuth2 PKCE",
                    userId = profile?.userId,
                )
                clearPendingOAuth(provider)
                return@runCatching AccountProvider.entries.first { it.trackerProvider == provider }
            }

            error("Unrecognized OAuth callback")
        }
    }

    private fun parseFragmentParams(fragment: String): Map<String, String> =
        fragment.split('&').associate { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) pair.substring(0, idx) to Uri.decode(pair.substring(idx + 1)) else pair to ""
        }

    private fun pendingStateMatches(provider: ApiProvider, returnedState: String?): Boolean {
        if (returnedState.isNullOrBlank()) return false
        val expected = prefs.getString(pendingStateKey(provider), null)
        if (expected.isNullOrBlank()) return false
        return MessageDigest.isEqual(expected.toByteArray(), returnedState.toByteArray())
    }

    private fun exchangeAuthorizationCode(
        provider: ApiProvider,
        clientId: String,
        code: String,
        verifier: String,
    ): OAuthTokenResponse {
        val form = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("client_id", clientId)
            .add("code", code)
            .add("code_verifier", verifier)
            .add("redirect_uri", OAUTH_REDIRECT_URI)
            .build()
        val builder = Request.Builder().header("Accept", "application/json")
        when (provider) {
            ApiProvider.MAL -> builder.url("https://myanimelist.net/v1/oauth2/token")
            else -> error("${provider.displayName} does not support authorization code sign-in")
        }
        val raw = executeOAuthTokenRequest(builder.post(form).build())
        return decodeTokenResponse(raw, "${provider.displayName} token exchange failed")
    }

    private fun exchangeDiscordCode(code: String, verifier: String): OAuthTokenResponse {
        val clientId = BuildConfig.DISCORD_CLIENT_ID
        require(clientId.isNotBlank()) { "Discord OAuth is not configured for this build" }
        val form = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("client_id", clientId)
            .add("code", code)
            .add("code_verifier", verifier)
            .add("redirect_uri", OAUTH_REDIRECT_URI)
            .build()
        val request = Request.Builder()
            .url("https://discord.com/api/oauth2/token")
            .header("Accept", "application/json")
            .post(form)
            .build()
        val raw = executeOAuthTokenRequest(request)
        return decodeTokenResponse(raw, "Discord token exchange failed")
    }

    private fun discordPendingStateMatches(returnedState: String?): Boolean {
        if (returnedState.isNullOrBlank()) return false
        val expected = prefs.getString(DISCORD_PENDING_STATE, null)
        if (expected.isNullOrBlank()) return false
        return MessageDigest.isEqual(expected.toByteArray(), returnedState.toByteArray())
    }

    private fun validateDiscordState(returnedState: String?) {
        val expected = prefs.getString(DISCORD_PENDING_STATE, null)
            ?: error("OAuth session expired; please start Discord sign-in again")
        val matches = returnedState != null &&
            MessageDigest.isEqual(expected.toByteArray(), returnedState.toByteArray())
        if (!matches) error("OAuth state mismatch; sign-in was rejected for your security")
    }

    private fun validateDiscordIssuer(uri: Uri) {
        val issuer = uri.getQueryParameter("iss") ?: return
        if (issuer != "discord.com" && issuer != "https://discord.com") {
            error("Unexpected identity provider response")
        }
    }

    private fun clearPendingDiscord() {
        prefs.edit()
            .remove(DISCORD_PENDING_STATE)
            .remove(DISCORD_PENDING_VERIFIER)
            .apply()
    }

    private fun validateOAuthState(provider: ApiProvider, returnedState: String?, strict: Boolean) {
        if (!strict && returnedState.isNullOrBlank()) return
        val expected = prefs.getString(pendingStateKey(provider), null)
        if (expected.isNullOrBlank()) {
            if (strict) error("OAuth session expired; please start sign-in again")
            return
        }
        val matches = returnedState != null &&
            MessageDigest.isEqual(expected.toByteArray(), returnedState.toByteArray())
        if (!matches) error("OAuth state mismatch; sign-in was rejected for your security")
    }

    private fun clearPendingOAuth(provider: ApiProvider) {
        prefs.edit()
            .remove(pendingStateKey(provider))
            .remove(pendingVerifierKey(provider))
            .apply()
    }

    suspend fun fetchAniListViewerProfile(token: String): ProviderProfile? = withContext(Dispatchers.IO) {
        runCatching {
            val body = buildJsonObject {
                put("query", JsonPrimitive("query { Viewer { id name avatar { large medium } } }"))
            }.toString()
            val req = Request.Builder()
                .url("https://graphql.anilist.co")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            val (raw, _) = ProviderHttpHelper.executeProviderRequest(httpClient, req, maxRetries = 0)
            val viewer = json.parseToJsonElement(raw).jsonObject["data"]?.jsonObject?.get("Viewer")?.jsonObject
                ?: return@runCatching null
            val id = viewer["id"]?.jsonPrimitive?.intOrNull?.toString() ?: return@runCatching null
            val name = viewer["name"]?.jsonPrimitive?.contentOrNull ?: "AniList User"
            val avatar = viewer["avatar"]?.jsonObject
            val avatarUrl = avatar?.get("large")?.jsonPrimitive?.contentOrNull
                ?: avatar?.get("medium")?.jsonPrimitive?.contentOrNull
            ProviderProfile(id, name, avatarUrl)
        }.getOrNull()
    }

    suspend fun fetchMalViewerProfile(token: String): ProviderProfile? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.myanimelist.net/v2/users/@me?fields=id,name,picture")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .get()
                .build()
            val (raw, _) = ProviderHttpHelper.executeProviderRequest(httpClient, req, maxRetries = 0)
            val obj = json.parseToJsonElement(raw).jsonObject
            val id = obj["id"]?.jsonPrimitive?.intOrNull?.toString() ?: return@runCatching null
            val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: "MAL User"
            val avatarUrl = obj["picture"]?.jsonPrimitive?.contentOrNull
            ProviderProfile(id, name, avatarUrl)
        }.getOrNull()
    }

    suspend fun fetchKitsuViewerProfile(token: String): ProviderProfile? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://kitsu.io/api/edge/users?filter[self]=true&fields[users]=name,slug,avatar")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.api+json")
                .get()
                .build()
            val (raw, _) = ProviderHttpHelper.executeProviderRequest(httpClient, req, maxRetries = 0)
            val dataArr = json.parseToJsonElement(raw).jsonObject["data"] as? JsonArray ?: return@runCatching null
            val first = dataArr.firstOrNull() as? JsonObject ?: return@runCatching null
            val id = first["id"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null
            val attributes = first["attributes"]?.jsonObject
            val name = attributes?.get("name")?.jsonPrimitive?.contentOrNull
                ?: attributes?.get("slug")?.jsonPrimitive?.contentOrNull
                ?: "Kitsu User"
            val avatar = attributes?.get("avatar")?.jsonObject
            val avatarUrl = avatar?.get("small")?.jsonPrimitive?.contentOrNull
                ?: avatar?.get("medium")?.jsonPrimitive?.contentOrNull
                ?: avatar?.get("original")?.jsonPrimitive?.contentOrNull
            ProviderProfile(id, name, avatarUrl)
        }.getOrNull()
    }

    suspend fun fetchDiscordProfile(token: String): ProviderProfile? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://discord.com/api/users/@me")
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .get()
                .build()
            val (raw, _) = ProviderHttpHelper.executeProviderRequest(httpClient, req, maxRetries = 0)
            val obj = json.parseToJsonElement(raw).jsonObject
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@runCatching null
            val name = obj["global_name"]?.jsonPrimitive?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: obj["username"]?.jsonPrimitive?.contentOrNull
                ?: "Discord User"
            val avatarHash = obj["avatar"]?.jsonPrimitive?.contentOrNull
            val avatarUrl = if (!avatarHash.isNullOrBlank()) {
                "https://cdn.discordapp.com/avatars/$id/$avatarHash.png?size=128"
            } else {
                null
            }
            ProviderProfile(id, name, avatarUrl)
        }.getOrNull()
    }

    private fun saveDiscordToken(tokenRes: OAuthTokenResponse, profile: ProviderProfile) {
        val expiresAt = System.currentTimeMillis() + (tokenRes.expires_in * 1000L)
        prefs.edit()
            .putString("DISCORD_access", encrypt(tokenRes.access_token))
            .apply {
                if (!tokenRes.refresh_token.isNullOrBlank()) {
                    putString("DISCORD_refresh", encrypt(tokenRes.refresh_token))
                }
                putString("DISCORD_user_id", profile.userId)
                if (!profile.avatarUrl.isNullOrBlank()) putString("DISCORD_avatar", profile.avatarUrl)
            }
            .putLong("DISCORD_expires", expiresAt)
            .putString("DISCORD_user", profile.username)
            .apply()
        _discordAuthState.value = ProviderAuthState(
            isAuthenticated = true,
            username = profile.username,
            avatarUrl = profile.avatarUrl,
            expiresAtMs = expiresAt,
            authMethodLabel = "OAuth2 PKCE",
        )
    }

    private fun loadDiscordAuthState(): ProviderAuthState {
        val hasSession = !decrypt(prefs.getString("DISCORD_access", null)).isNullOrBlank() ||
            !decrypt(prefs.getString("DISCORD_refresh", null)).isNullOrBlank()
        return if (hasSession) {
            ProviderAuthState(
                isAuthenticated = true,
                username = prefs.getString("DISCORD_user", null)?.takeIf { it.isNotBlank() } ?: "Discord User",
                avatarUrl = prefs.getString("DISCORD_avatar", null),
                expiresAtMs = prefs.getLong("DISCORD_expires", 0L),
                authMethodLabel = "OAuth2 PKCE",
            )
        } else {
            ProviderAuthState(isAuthenticated = false, authMethodLabel = "Not connected")
        }
    }

    suspend fun refreshDiscordTokenIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        val refresh = decrypt(prefs.getString("DISCORD_refresh", null)) ?: return@withContext false
        val clientId = BuildConfig.DISCORD_CLIENT_ID
        if (clientId.isBlank()) return@withContext false
        runCatching {
            val form = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refresh)
                .add("client_id", clientId)
                .build()
            val req = Request.Builder()
                .url("https://discord.com/api/oauth2/token")
                .header("Accept", "application/json")
                .post(form)
                .build()
            val raw = executeOAuthTokenRequest(req)
            val res = decodeTokenResponse(raw, "Discord session refresh failed")
            if (res.access_token.isNotBlank()) {
                val profile = ProviderProfile(
                    userId = prefs.getString("DISCORD_user_id", null).orEmpty(),
                    username = prefs.getString("DISCORD_user", null).orEmpty().ifBlank { "Discord User" },
                    avatarUrl = prefs.getString("DISCORD_avatar", null),
                )
                saveDiscordToken(res.copy(refresh_token = res.refresh_token ?: refresh), profile)
                true
            } else false
        }.getOrDefault(false)
    }

    fun disconnectDiscord() {
        prefs.edit()
            .remove("DISCORD_access")
            .remove("DISCORD_refresh")
            .remove("DISCORD_expires")
            .remove("DISCORD_user")
            .remove("DISCORD_user_id")
            .remove("DISCORD_avatar")
            .remove(DISCORD_PENDING_STATE)
            .remove(DISCORD_PENDING_VERIFIER)
            .apply()
        _discordAuthState.value = ProviderAuthState(isAuthenticated = false, authMethodLabel = "Not connected")
    }


    suspend fun refreshKitsuTokenIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        val refresh = decrypt(prefs.getString("KITSU_refresh", null)) ?: return@withContext false
        val clientId = getEffectiveClientId(ApiProvider.KITSU)
        runCatching {
            val clientSecret = kitsuClientSecret()
            val form = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refresh)
                .apply {
                    add("client_id", clientId.ifBlank { kitsuClientId() })
                    add("client_secret", clientSecret)
                }
                .build()
            val req = Request.Builder()
                .url("https://kitsu.io/api/oauth/token")
                .header("Accept", "application/json")
                .post(form)
                .build()
            val raw = executeOAuthTokenRequest(req)
            val res = decodeTokenResponse(raw, "Kitsu session refresh failed")
            if (res.access_token.isNotBlank()) {
                saveToken(
                    provider = ApiProvider.KITSU,
                    access = res.access_token,
                    refresh = res.refresh_token ?: refresh,
                    expiresInSec = res.expires_in,
                    username = getKitsuUsername().ifBlank { "Kitsu Member" },
                    avatarUrl = getProviderAvatarUrl(ApiProvider.KITSU),
                    methodLabel = "Kitsu Sign-In",
                    userId = getProviderUserId(ApiProvider.KITSU),
                )
                true
            } else false
        }.getOrDefault(false)
    }

    suspend fun refreshMalTokenIfNeeded(): Boolean = withContext(Dispatchers.IO) {
        val refresh = decrypt(prefs.getString("MAL_refresh", null)) ?: return@withContext false
        runCatching {
            val clientId = getEffectiveClientId(ApiProvider.MAL)
            if (clientId.isBlank()) return@runCatching false
            val form = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refresh)
                .add("client_id", clientId)
                .build()
            val req = Request.Builder()
                .url("https://myanimelist.net/v1/oauth2/token")
                .header("Accept", "application/json")
                .post(form)
                .build()
            val raw = executeOAuthTokenRequest(req)
            val res = decodeTokenResponse(raw, "MyAnimeList session refresh failed")
            if (res.access_token.isNotBlank()) {
                saveToken(
                    provider = ApiProvider.MAL,
                    access = res.access_token,
                    refresh = res.refresh_token ?: refresh,
                    expiresInSec = res.expires_in,
                    username = prefs.getString("MAL_user", null).orEmpty().ifBlank { "MAL User" },
                    avatarUrl = getProviderAvatarUrl(ApiProvider.MAL),
                    methodLabel = "OAuth2 PKCE",
                    userId = getProviderUserId(ApiProvider.MAL),
                )
                true
            } else false
        }.getOrDefault(false)
    }

    /**
     * Returns a usable access token for [provider], refreshing it first when a refresh token is available.
     */
    suspend fun ensureValidToken(provider: ApiProvider): String? {
        getAccessToken(provider)?.let { return it }
        val refreshed = when (provider) {
            ApiProvider.MAL -> refreshMalTokenIfNeeded()
            ApiProvider.KITSU -> refreshKitsuTokenIfNeeded()
            ApiProvider.ANILIST -> false
        }
        return if (refreshed) getAccessToken(provider) else null
    }

    fun disconnectProviderAuth(provider: ApiProvider) {
        prefs.edit()
            .remove("${provider.id}_access")
            .remove("${provider.id}_refresh")
            .remove("${provider.id}_expires")
            .remove("${provider.id}_user")
            .remove("${provider.id}_user_id")
            .remove("${provider.id}_avatar")
            .remove("${provider.id}_last_sync")
            .remove(pendingStateKey(provider))
            .remove(pendingVerifierKey(provider))
            .apply()
        if (provider == ApiProvider.KITSU) {
            prefs.edit().remove("KITSU_username").apply()
        }
        _authStateMap.update { it + (provider to defaultAuthStateFor(provider)) }
    }

    private fun saveToken(
        provider: ApiProvider,
        access: String,
        refresh: String?,
        expiresInSec: Long,
        username: String,
        methodLabel: String,
        userId: String? = null,
        avatarUrl: String? = null,
    ) {
        val expiresAt = System.currentTimeMillis() + (expiresInSec * 1000L)
        prefs.edit()
            .putString("${provider.id}_access", encrypt(access))
            .apply {
                if (!refresh.isNullOrBlank()) putString("${provider.id}_refresh", encrypt(refresh))
                if (!userId.isNullOrBlank()) putString("${provider.id}_user_id", userId)
                if (!avatarUrl.isNullOrBlank()) putString("${provider.id}_avatar", avatarUrl)
            }
            .putLong("${provider.id}_expires", expiresAt)
            .putString("${provider.id}_user", username)
            .apply()

        _authStateMap.update {
            val existing = it[provider]
            it + (provider to ProviderAuthState(
                isAuthenticated = true,
                username = username,
                avatarUrl = avatarUrl ?: existing?.avatarUrl ?: getProviderAvatarUrl(provider),
                expiresAtMs = expiresAt,
                lastSyncMs = getProviderLastSyncMs(provider),
                authMethodLabel = methodLabel,
            ))
        }
    }

    private fun loadInitialAuthStates(): Map<ApiProvider, ProviderAuthState> =
        ApiProvider.entries.associateWith { provider ->
            val hasSession = hasStoredCredentials(provider)
            if (hasSession) {
                ProviderAuthState(
                    isAuthenticated = true,
                    username = prefs.getString("${provider.id}_user", "${provider.displayName} User"),
                    avatarUrl = getProviderAvatarUrl(provider),
                    expiresAtMs = prefs.getLong("${provider.id}_expires", 0L),
                    lastSyncMs = getProviderLastSyncMs(provider),
                    authMethodLabel = defaultMethodLabel(provider),
                )
            } else {
                defaultAuthStateFor(provider)
            }
        }

    private fun defaultMethodLabel(provider: ApiProvider): String = when (provider) {
        ApiProvider.ANILIST -> "OAuth2 Connected"
        ApiProvider.MAL -> "OAuth2 PKCE"
        ApiProvider.KITSU -> "Kitsu Sign-In"
    }

    private fun defaultAuthStateFor(provider: ApiProvider): ProviderAuthState = when (provider) {
        ApiProvider.ANILIST -> ProviderAuthState(
            isAuthenticated = false,
            authMethodLabel = "Not connected",
        )
        ApiProvider.MAL -> ProviderAuthState(
            isAuthenticated = false,
            authMethodLabel = "Not connected",
        )
        ApiProvider.KITSU -> ProviderAuthState(
            isAuthenticated = false,
            authMethodLabel = "Not connected",
        )
    }

    private fun pendingStateKey(provider: ApiProvider): String = "${provider.id}_pending_state"

    private fun pendingVerifierKey(provider: ApiProvider): String = "${provider.id}_pending_verifier"

    private fun generateOAuthState(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generatePkceVerifier(): String {
        val bytes = ByteArray(48)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generatePkceChallenge(verifier: String, method: String): String {
        if (method.equals("plain", ignoreCase = true)) return verifier
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun executeOAuthTokenRequest(request: Request): String {
        httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error(oauthErrorMessage(body, "Provider sign-in failed (HTTP ${response.code})"))
            }
            if (body.isBlank()) error("Provider returned an empty token response")
            return body
        }
    }

    private fun decodeTokenResponse(raw: String, fallback: String): OAuthTokenResponse =
        runCatching { json.decodeFromString<OAuthTokenResponse>(raw) }
            .getOrElse { error(oauthErrorMessage(raw, fallback)) }

    private fun oauthErrorMessage(raw: String, fallback: String): String {
        val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull()
        val detail = obj?.get("error_description")?.jsonPrimitive?.contentOrNull
            ?: obj?.get("error")?.jsonPrimitive?.contentOrNull
            ?: obj?.get("message")?.jsonPrimitive?.contentOrNull
        return if (detail.isNullOrBlank()) fallback else "$fallback: $detail"
    }

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        gen.generateKey()
    }.getOrNull()

    private fun encrypt(plain: String): String {
        val key = getOrCreateKey() ?: error("Secure token storage is unavailable on this device")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val enc = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(enc, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String?): String? {
        if (encoded.isNullOrBlank()) return null
        return runCatching {
            val parts = encoded.split(':')
            if (parts.size != 2) return null
            val key = getOrCreateKey() ?: return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    companion object {
        // Public client credentials published in Kitsu's OAuth API documentation.
        // App registration is not yet open, so these are the documented defaults.
        private const val KITSU_PUBLIC_CLIENT_ID =
            "dd031b32d2f56c990b1425efe6c42ad847e7fe3ab46bf1299f05ecd856bdb7dd"
        private const val KITSU_PUBLIC_CLIENT_SECRET =
            "54d7307928f63414defd96399fc31ba847961ceaecef3a5fd93144e960c0e151"

        const val OAUTH_REDIRECT_URI = "flowborn://oauth/callback"
        private const val KEY_ALIAS = "flowborn_oauth_aes_key"
        private const val DISCORD_PENDING_STATE = "DISCORD_pending_state"
        private const val DISCORD_PENDING_VERIFIER = "DISCORD_pending_verifier"
    }
}
