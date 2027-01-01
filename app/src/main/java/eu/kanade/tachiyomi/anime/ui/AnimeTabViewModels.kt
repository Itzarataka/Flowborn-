package eu.kanade.tachiyomi.anime.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.tachiyomi.anime.data.AnimeEntry
import eu.kanade.tachiyomi.anime.data.AnimeRepository
import eu.kanade.tachiyomi.anime.data.RecentlyWatched
import eu.kanade.tachiyomi.anime.extension.AnimeAvailableExtension
import eu.kanade.tachiyomi.anime.extension.AnimeExtension
import eu.kanade.tachiyomi.anime.extension.AnimeExtensionManager
import eu.kanade.tachiyomi.anime.extension.AnimeRepoState
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.AnimeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class AnimeWatchlistState(
    val favorites: List<AnimeEntry> = emptyList(),
    val recentlyWatched: List<RecentlyWatched> = emptyList(),
    val isLoading: Boolean = true,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class AnimeWatchlistViewModel(
    private val repository: AnimeRepository,
) : ViewModel() {
    val state: StateFlow<AnimeWatchlistState> = combine(
        repository.favorites,
        repository.recentlyWatched,
    ) { favorites, recent ->
        AnimeWatchlistState(
            favorites = favorites,
            recentlyWatched = recent,
            isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnimeWatchlistState())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            repository.refreshLibrary()
        }
    }

    fun removeFavorite(animeId: Long) {
        viewModelScope.launch {
            repository.setFavorite(animeId, false)
        }
    }
}

@Immutable
data class AnimeSourceItem(
    val source: AnimeSource,
    val extensionName: String,
    val supportsLatest: Boolean,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class AnimeSourcesViewModel(
    extensionManager: AnimeExtensionManager,
) : ViewModel() {
    val state: StateFlow<List<AnimeSourceItem>> = extensionManager.loaded
        .combine(extensionManager.notLoaded) { loaded, _ ->
            loaded.flatMap { extension ->
                extension.sources.map { source ->
                    AnimeSourceItem(
                        source = source,
                        extensionName = extension.name,
                        supportsLatest = (source as? AnimeCatalogueSource)?.supportsLatest == true,
                    )
                }
            }.sortedWith(compareBy<AnimeSourceItem> { it.source.name.lowercase() }.thenBy { it.source.id })
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@Immutable
data class AnimeExtensionsState(
    val loaded: List<AnimeExtension.Loaded> = emptyList(),
    val notLoaded: List<AnimeExtension.NotLoaded> = emptyList(),
    val available: List<AnimeAvailableExtension> = emptyList(),
    val repos: List<AnimeRepoState> = emptyList(),
    val isRefreshing: Boolean = false,
    val busyPackages: Set<String> = emptySet(),
    val message: String? = null,
)

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class AnimeExtensionsViewModel(
    private val extensionManager: AnimeExtensionManager,
) : ViewModel() {
    private val busyPackages = MutableStateFlow<Set<String>>(emptySet())
    private val message = MutableStateFlow<String?>(null)

    private data class Extras(
        val repos: List<AnimeRepoState>,
        val isRefreshing: Boolean,
        val busyPackages: Set<String>,
        val message: String?,
    )

    val state: StateFlow<AnimeExtensionsState> = combine(
        combine(
            extensionManager.repos,
            extensionManager.isRefreshing,
            busyPackages,
            message,
        ) { repos, isRefreshing, busy, msg ->
            Extras(repos = repos, isRefreshing = isRefreshing, busyPackages = busy, message = msg)
        },
        extensionManager.loaded,
        extensionManager.notLoaded,
        extensionManager.available,
    ) { extras, loaded, notLoaded, available ->
        AnimeExtensionsState(
            loaded = loaded.sortedBy { it.name.lowercase() },
            notLoaded = notLoaded.sortedBy { it.name.lowercase() },
            available = available,
            repos = extras.repos,
            isRefreshing = extras.isRefreshing,
            busyPackages = extras.busyPackages,
            message = extras.message,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnimeExtensionsState())

    fun refresh() {
        viewModelScope.launch {
            extensionManager.refreshAvailable(silent = false)
        }
    }

    fun addRepo(url: String) {
        viewModelScope.launch {
            extensionManager.addRepo(url).onFailure { error ->
                message.value = error.message ?: "Unable to add repository"
            }
        }
    }

    fun removeRepo(url: String) {
        viewModelScope.launch {
            extensionManager.removeRepo(url)
        }
    }

    fun install(extension: AnimeAvailableExtension) {
        runPackageTask(extension.pkgName) {
            extensionManager.installExtension(extension).onFailure { error ->
                message.value = "Failed to install ${extension.name}: ${error.message.orEmpty()}"
            }
        }
    }

    fun update(extension: AnimeAvailableExtension) = install(extension)

    fun uninstall(pkgName: String) {
        runPackageTask(pkgName) {
            extensionManager.uninstallExtension(pkgName)
        }
    }

    fun trust(extension: AnimeExtension.NotLoaded) {
        runPackageTask(extension.pkgName) {
            extensionManager.trustExtension(extension)
        }
    }

    fun clearMessage() {
        message.value = null
    }

    private fun runPackageTask(pkgName: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            busyPackages.update { it + pkgName }
            try {
                block()
            } finally {
                busyPackages.update { it - pkgName }
            }
        }
    }
}
