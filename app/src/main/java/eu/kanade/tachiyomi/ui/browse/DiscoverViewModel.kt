package eu.kanade.tachiyomi.ui.browse

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.anime.data.AnimeRepository
import eu.kanade.tachiyomi.anime.data.AnimeWatchTarget
import eu.kanade.tachiyomi.anime.data.RecentlyWatched
import eu.kanade.tachiyomi.data.discover.AniListDiscoverFeed
import eu.kanade.tachiyomi.data.discover.AniListDiscoverRepository
import eu.kanade.tachiyomi.data.discover.AniListMedia
import eu.kanade.tachiyomi.data.discover.AniListSortOption
import eu.kanade.tachiyomi.data.discover.DiscoverMediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Inject
@ViewModelKey
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
class DiscoverViewModel(
    private val repository: AniListDiscoverRepository,
    sourcePreferences: SourcePreferences,
    private val animeRepository: AnimeRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var feedJob: Job? = null
    private var searchJob: Job? = null
    private var debounceJob: Job? = null
    private var playbackJob: Job? = null

    init {
        loadFeed(forceRefresh = false)
        viewModelScope.launch {
            sourcePreferences.extensionUpdatesCount.changes()
                .collectLatest { count ->
                    _state.update { it.copy(extensionUpdatesCount = count) }
                }
        }
        viewModelScope.launch {
            animeRepository.recentlyWatched.collectLatest { list ->
                _state.update { it.copy(continueWatching = list.take(12)) }
            }
        }
    }

    fun watchAnimeFromInstalledSources(query: String) {
        val title = query.trim()
        if (title.isEmpty()) {
            _state.update {
                it.copy(sourceSearchError = "Type an anime title to search your installed extensions.")
            }
            return
        }
        if (_state.value.isFindingPlayback) return
        playbackJob?.cancel()
        playbackJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isFindingPlayback = true,
                    sourceSearchError = null,
                    playTarget = null,
                )
            }
            try {
                val target = animeRepository.findPlayableAnime(listOf(title))
                _state.update {
                    it.copy(
                        isFindingPlayback = false,
                        playTarget = target,
                        sourceSearchError = if (target == null) {
                            "No matching anime was found in your installed extensions."
                        } else {
                            null
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isFindingPlayback = false,
                        sourceSearchError = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Unable to search your installed anime extensions.",
                    )
                }
            }
        }
    }

    fun consumePlayTarget() {
        _state.update { it.copy(playTarget = null) }
    }

    fun setMediaType(mediaType: DiscoverMediaType) {
        if (_state.value.mediaType == mediaType) return
        debounceJob?.cancel()
        searchJob?.cancel()
        feedJob?.cancel()
        playbackJob?.cancel()
        _state.update {
            it.copy(
                mediaType = mediaType,
                feed = null,
                isLoadingFeed = true,
                isRefreshing = false,
                feedError = null,
                searchResults = emptyList(),
                searchError = null,
                isSearching = false,
                isLoadingMore = false,
                currentPage = 1,
                hasNextPage = false,
                browseAllSort = null,
                isFindingPlayback = false,
                sourceSearchError = null,
            )
        }
        if (_state.value.isFilterActive) {
            executeSearch(page = 1, append = false)
        } else {
            loadFeed(forceRefresh = false)
        }
    }

    fun openSeeAll(sort: AniListSortOption) {
        debounceJob?.cancel()
        searchJob?.cancel()
        playbackJob?.cancel()
        _state.update {
            it.copy(
                browseAllSort = sort,
                sort = sort,
                searchQuery = "",
                selectedGenre = null,
                searchResults = emptyList(),
                searchError = null,
                isSearching = false,
                isLoadingMore = false,
                isRefreshing = false,
                currentPage = 1,
                hasNextPage = false,
                isFindingPlayback = false,
                sourceSearchError = null,
            )
        }
        executeSearch(page = 1, append = false)
    }

    fun refresh() {
        val current = _state.value
        if (current.isFilterActive) {
            executeSearch(page = 1, append = false, isRefresh = true)
        } else {
            loadFeed(forceRefresh = true)
        }
    }

    fun retry() {
        val current = _state.value
        if (current.isFilterActive) {
            executeSearch(page = 1, append = false)
        } else {
            loadFeed(forceRefresh = true)
        }
    }

    fun updateSearchQuery(query: String) {
        val previous = _state.value.searchQuery
        if (previous == query) return

        _state.update {
            it.copy(
                searchQuery = query,
                sourceSearchError = null,
                browseAllSort = null,
            )
        }
        debounceJob?.cancel()

        val stateNow = _state.value
        if (!stateNow.isFilterActive) {
            searchJob?.cancel()
            _state.update {
                it.copy(
                    searchResults = emptyList(),
                    searchError = null,
                    isSearching = false,
                    isRefreshing = false,
                    isLoadingMore = false,
                    currentPage = 1,
                    hasNextPage = false,
                )
            }
            return
        }

        debounceJob = viewModelScope.launch {
            delay(350)
            executeSearch(page = 1, append = false)
        }
    }

    fun submitSearch() {
        debounceJob?.cancel()
        if (_state.value.isFilterActive) {
            executeSearch(page = 1, append = false)
        }
    }

    fun selectGenre(genre: String?) {
        val normalized = genre?.takeIf { it != _state.value.selectedGenre }
        debounceJob?.cancel()
        _state.update {
            it.copy(selectedGenre = normalized, browseAllSort = null)
        }

        if (_state.value.isFilterActive) {
            executeSearch(page = 1, append = false)
        } else {
            searchJob?.cancel()
            _state.update {
                it.copy(
                    searchResults = emptyList(),
                    searchError = null,
                    isSearching = false,
                    isRefreshing = false,
                    isLoadingMore = false,
                    currentPage = 1,
                    hasNextPage = false,
                )
            }
        }
    }

    fun applyGenre(genre: String) {
        debounceJob?.cancel()
        _state.update {
            it.copy(selectedGenre = genre, searchQuery = "")
        }
        executeSearch(page = 1, append = false)
    }

    fun selectSort(sort: AniListSortOption) {
        if (_state.value.sort == sort) return
        _state.update {
            it.copy(
                sort = sort,
                browseAllSort = if (it.browseAllSort != null) sort else it.browseAllSort,
            )
        }
        if (_state.value.isFilterActive) {
            executeSearch(page = 1, append = false)
        }
    }

    fun clearFilters() {
        debounceJob?.cancel()
        searchJob?.cancel()
        _state.update {
            it.copy(
                searchQuery = "",
                selectedGenre = null,
                sort = AniListSortOption.TRENDING,
                browseAllSort = null,
                searchResults = emptyList(),
                searchError = null,
                isSearching = false,
                isRefreshing = false,
                isLoadingMore = false,
                currentPage = 1,
                hasNextPage = false,
            )
        }
    }

    fun loadNextPage() {
        val current = _state.value
        if (!current.isFilterActive || current.isSearching || current.isLoadingMore || !current.hasNextPage) {
            return
        }
        executeSearch(page = current.currentPage + 1, append = true)
    }

    private fun loadFeed(forceRefresh: Boolean) {
        feedJob?.cancel()
        val mediaType = _state.value.mediaType
        feedJob = viewModelScope.launch {
            val hasExisting = _state.value.feed != null
            _state.update {
                it.copy(
                    isLoadingFeed = !hasExisting,
                    isRefreshing = hasExisting && forceRefresh,
                    feedError = null,
                )
            }
            try {
                val feed = repository.getDiscoverFeed(
                    mediaType = mediaType,
                    forceRefresh = forceRefresh,
                )
                if (_state.value.mediaType != mediaType) return@launch
                _state.update {
                    it.copy(
                        feed = feed,
                        isLoadingFeed = false,
                        isRefreshing = false,
                        feedError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value.mediaType != mediaType) return@launch
                _state.update {
                    it.copy(
                        isLoadingFeed = false,
                        isRefreshing = false,
                        feedError = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Unable to load AniList data. Check your connection.",
                    )
                }
            }
        }
    }

    private fun executeSearch(page: Int, append: Boolean, isRefresh: Boolean = false) {
        searchJob?.cancel()
        val snapshot = _state.value
        searchJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isSearching = !append,
                    isLoadingMore = append,
                    isRefreshing = isRefresh,
                    searchError = if (!append) null else it.searchError,
                )
            }
            try {
                val result = repository.searchMedia(
                    query = snapshot.searchQuery,
                    genre = snapshot.selectedGenre,
                    sort = snapshot.sort,
                    page = page,
                    mediaType = snapshot.mediaType,
                )
                _state.update { current ->
                    if (current.mediaType != snapshot.mediaType) return@update current
                    val merged = if (append) {
                        (current.searchResults + result.items).distinctBy { it.id }
                    } else {
                        result.items
                    }
                    current.copy(
                        searchResults = merged,
                        currentPage = result.currentPage,
                        hasNextPage = result.hasNextPage,
                        isSearching = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        searchError = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_state.value.mediaType != snapshot.mediaType) return@launch
                _state.update {
                    it.copy(
                        isSearching = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        searchError = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Search failed. Please try again.",
                    )
                }
            }
        }
    }

    @Immutable
    data class State(
        val mediaType: DiscoverMediaType = DiscoverMediaType.MANGA,
        val feed: AniListDiscoverFeed? = null,
        val isLoadingFeed: Boolean = true,
        val isRefreshing: Boolean = false,
        val feedError: String? = null,
        val searchQuery: String = "",
        val selectedGenre: String? = null,
        val sort: AniListSortOption = AniListSortOption.TRENDING,
        val searchResults: List<AniListMedia> = emptyList(),
        val isSearching: Boolean = false,
        val isLoadingMore: Boolean = false,
        val searchError: String? = null,
        val currentPage: Int = 1,
        val hasNextPage: Boolean = false,
        val extensionUpdatesCount: Int = 0,
        val isFindingPlayback: Boolean = false,
        val sourceSearchError: String? = null,
        val playTarget: AnimeWatchTarget? = null,
        val browseAllSort: AniListSortOption? = null,
        val continueWatching: List<RecentlyWatched> = emptyList(),
    ) {
        val isFilterActive: Boolean
            get() = searchQuery.isNotBlank() || selectedGenre != null || browseAllSort != null
    }
}
