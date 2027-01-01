package eu.kanade.tachiyomi.anime.extension

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.animesource.AnimeSource
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import tachiyomi.core.common.util.system.logcat
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException

@Inject
@SingleIn(AppScope::class)
class AnimeExtensionManager(
    @AppCoroutineScope private val scope: CoroutineScope,
    private val context: Context,
    private val preferences: SourcePreferences,
    private val networkHelper: NetworkHelper,
) {
    private val loadMutex = Mutex()
    private val refreshMutex = Mutex()

    private val _loaded = MutableStateFlow<List<AnimeExtension.Loaded>>(emptyList())
    val loaded: StateFlow<List<AnimeExtension.Loaded>> = _loaded.asStateFlow()

    private val _notLoaded = MutableStateFlow<List<AnimeExtension.NotLoaded>>(emptyList())
    val notLoaded: StateFlow<List<AnimeExtension.NotLoaded>> = _notLoaded.asStateFlow()

    private val _available = MutableStateFlow<List<AnimeAvailableExtension>>(emptyList())
    val available: StateFlow<List<AnimeAvailableExtension>> = _available.asStateFlow()

    private val _repos = MutableStateFlow<List<AnimeRepoState>>(emptyList())
    val repos: StateFlow<List<AnimeRepoState>> = _repos.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val sourcesMap = ConcurrentHashMap<Long, AnimeSource>()
    private val _sources = MutableStateFlow<List<AnimeSource>>(emptyList())
    val sources: StateFlow<List<AnimeSource>> = _sources.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            loadInstalledExtensions()
            refreshAvailable(silent = true)
        }
    }

    suspend fun loadInstalledExtensions() = loadMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val trusted = buildTrustedSet()
                val result = AnimeExtensionLoader.loadExtensions(
                    context = context,
                    trustedSignatures = trusted,
                    alreadyLoaded = _loaded.value.associateBy { it.pkgName },
                )
                val loaded = result.filterIsInstance<AnimeExtension.Loaded>()
                val notLoaded = result.filterIsInstance<AnimeExtension.NotLoaded>()
                _loaded.value = loaded
                _notLoaded.value = notLoaded
                sourcesMap.clear()
                loaded.forEach { extension ->
                    extension.sources.forEach { source -> sourcesMap[source.id] = source }
                }
                _sources.value = loaded.flatMap { it.sources }
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e) { "Failed to load anime extensions" }
            }
        }
    }

    private fun buildTrustedSet(): Set<String> {
        return preferences.trustedAnimeExtensions.get().toMutableSet()
    }

    fun getSource(id: Long): AnimeSource? = sourcesMap[id]

    fun getSourceOrStub(id: Long): AnimeSource {
        return sourcesMap[id] ?: StubAnimeSource(id = id, name = "Unavailable source")
    }

    fun findExtensionForSource(id: Long): AnimeExtension.Loaded? {
        return _loaded.value.firstOrNull { extension -> extension.sources.any { it.id == id } }
    }

    fun getAvailableForPackage(pkgName: String): AnimeAvailableExtension? =
        _available.value.firstOrNull { it.pkgName == pkgName }

    suspend fun refreshAvailable(silent: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        refreshMutex.withLock {
            _isRefreshing.value = true
            if (!silent) _lastError.value = null
            try {
                val repoUrls = preferences.animeExtensionRepos.get().toList()
                val allAvailable = mutableListOf<AnimeAvailableExtension>()
                val states = mutableListOf<AnimeRepoState>()
                val trusted = preferences.trustedAnimeExtensions.get().toMutableSet()
                var firstError: String? = null

                for (repoUrl in repoUrls) {
                    val urls = AnimeRepoIndexParser.normalizeRepoUrls(repoUrl)
                    try {
                        val metaText = runCatching {
                            networkHelper.client.newCall(GET(urls.repoMetaUrl))
                                .awaitSuccess()
                                .body.source().use { it.readUtf8() }
                        }.getOrNull()
                        val meta = metaText?.let(AnimeRepoIndexParser::parseRepoMeta)
                        meta?.signingKeyFingerprint?.takeIf { it.isNotBlank() }?.let { trusted += it }

                        val indexText = networkHelper.client.newCall(GET(urls.indexUrl))
                            .awaitSuccess()
                            .body.source().use { it.readUtf8() }
                        val repoName = meta?.name?.takeIf { it.isNotBlank() }
                            ?: urls.baseUrl.substringAfterLast('/').ifBlank { "Anime repository" }
                        val parsed = AnimeRepoIndexParser.parseIndex(
                            indexJson = indexText,
                            baseUrl = urls.baseUrl,
                            repoName = repoName,
                            signingKeyFingerprint = meta?.signingKeyFingerprint,
                        )
                        allAvailable += parsed
                        states += AnimeRepoState(
                            url = repoUrl,
                            name = repoName,
                            indexUrl = urls.indexUrl,
                            signingKeyFingerprint = meta?.signingKeyFingerprint,
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        logcat(LogPriority.ERROR, e) { "Failed to fetch anime repository $repoUrl" }
                        val message = e.message?.takeIf { it.isNotBlank() } ?: "Unable to reach repository"
                        if (firstError == null) firstError = message
                        states += AnimeRepoState(url = repoUrl, error = message)
                    }
                }

                preferences.trustedAnimeExtensions.set(trusted)
                _repos.value = states
                val installedSignatures = buildMap<String, Set<String>> {
                    _loaded.value.forEach { put(it.pkgName, it.signatures.toSet()) }
                    _notLoaded.value.forEach { putIfAbsent(it.pkgName, it.signatures.toSet()) }
                }
                _available.value = allAvailable
                    .groupBy { it.pkgName }
                    .map { (pkgName, candidates) ->
                        val installed = installedSignatures[pkgName].orEmpty()
                        candidates.firstOrNull { it.signingKeyFingerprint != null && it.signingKeyFingerprint in installed }
                            ?: candidates.first()
                    }
                    .sortedWith(compareBy<AnimeAvailableExtension> { it.name.lowercase() }.thenBy { it.pkgName })
                if (!silent) _lastError.value = firstError
                loadInstalledExtensions()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e) { "Failed to refresh anime repositories" }
                if (!silent) _lastError.value = e.message ?: "Unable to refresh repositories"
                Result.failure(e)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    suspend fun addRepo(url: String): Result<Unit> {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Repository URL cannot be empty"))
        val current = preferences.animeExtensionRepos.get().toMutableSet()
        val normalized = AnimeRepoIndexParser.normalizeRepoUrls(trimmed)
        val candidate = if (trimmed.endsWith(".json", ignoreCase = true)) trimmed else normalized.indexUrl
        current += candidate
        preferences.animeExtensionRepos.set(current)
        return refreshAvailable()
    }

    suspend fun removeRepo(url: String) {
        val current = preferences.animeExtensionRepos.get().toMutableSet()
        current.remove(url)
        preferences.animeExtensionRepos.set(current)
        refreshAvailable(silent = true)
    }

    suspend fun installExtension(extension: AnimeAvailableExtension): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = networkHelper.client.newCall(GET(extension.apkUrl)).awaitSuccess()
            val dir = AnimeExtensionLoader.getPrivateExtensionDir(context)
            val temp = File(dir, "${extension.pkgName}.download")
            try {
                response.body.byteStream().use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                val archiveInfo = AnimeExtensionLoader.getArchivePackageInfo(context, temp)
                    ?: error("Downloaded file is not a valid extension package")
                if (archiveInfo.packageName != extension.pkgName) {
                    error("Downloaded package does not match ${extension.pkgName}")
                }
                if (!AnimeExtensionLoader.isPackageAnAnimeExtension(archiveInfo)) {
                    error("Downloaded package is not an anime extension")
                }
                val newSignatures = AnimeExtensionLoader.getSignatures(archiveInfo).orEmpty()
                if (newSignatures.isEmpty()) {
                    error("Downloaded extension is not signed")
                }
                val existingFile = AnimeExtensionLoader.getPrivateExtensionFile(context, extension.pkgName)
                if (existingFile.isFile) {
                    val existingInfo = AnimeExtensionLoader.getArchivePackageInfo(context, existingFile)
                    if (existingInfo != null) {
                        val oldSignatures = AnimeExtensionLoader.getSignatures(existingInfo).orEmpty()
                        if (oldSignatures.isNotEmpty() && !newSignatures.containsAll(oldSignatures)) {
                            error("Downloaded package is not signed with the same key as the installed extension")
                        }
                    }
                }
                AnimeExtensionLoader.installPrivateExtensionFile(context, temp, extension.pkgName)
            } finally {
                if (temp.exists()) temp.delete()
            }
            loadInstalledExtensions()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            logcat(LogPriority.ERROR, e) { "Failed to install anime extension ${extension.pkgName}" }
            Result.failure(e)
        }
    }

    suspend fun updateExtension(extension: AnimeAvailableExtension): Result<Unit> =
        installExtension(extension)

    suspend fun uninstallExtension(pkgName: String) {
        withContext(Dispatchers.IO) {
            AnimeExtensionLoader.uninstallPrivateExtension(context, pkgName)
            loadInstalledExtensions()
        }
    }

    suspend fun trustExtension(extension: AnimeExtension.NotLoaded) {
        val current = preferences.trustedAnimeExtensions.get().toMutableSet()
        current += extension.signatures
        preferences.trustedAnimeExtensions.set(current)
        loadInstalledExtensions()
    }

    fun isPrivateInstalled(pkgName: String): Boolean =
        AnimeExtensionLoader.isPrivateExtensionInstalled(context, pkgName)

    fun installedVersionCode(pkgName: String): Long? {
        val loaded = _loaded.value.firstOrNull { it.pkgName == pkgName }
        val notLoaded = _notLoaded.value.firstOrNull { it.pkgName == pkgName }
        return loaded?.versionCode ?: notLoaded?.versionCode
    }
}
