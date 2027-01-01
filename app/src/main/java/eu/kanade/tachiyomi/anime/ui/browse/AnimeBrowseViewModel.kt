package eu.kanade.tachiyomi.anime.ui.browse

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.anime.data.AnimeRepository
import eu.kanade.tachiyomi.anime.extension.AnimeExtensionManager
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.SAnime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AnimeBrowseMode { Popular, Latest }

@Immutable
data class AnimeBrowseState(
    val sourceId: Long,
    val sourceName: String = "",
    val mode: AnimeBrowseMode = AnimeBrowseMode.Popular,
    val query: String = "",
    val submittedQuery: String = "",
    val items: List<SAnime> = emptyList(),
    val page: Int = 0,
    val hasNextPage: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
)

@AssistedInject
class AnimeBrowseViewModel(
    @Assisted private val sourceId: Long,
    private val repository: AnimeRepository,
    private val extensionManager: AnimeExtensionManager,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(sourceId: Long): AnimeBrowseViewModel
    }

    private val _state = MutableStateFlow(AnimeBrowseState(sourceId = sourceId))
    val state: StateFlow<AnimeBrowseState> = _state.asStateFlow()

    private val source: AnimeCatalogueSource? = extensionManager.getSource(sourceId) as? AnimeCatalogueSource
    private var loadJob: Job? = null

    init {
        val name = extensionManager.getSource(sourceId)?.name.orEmpty()
        _state.update { it.copy(sourceName = name) }
        if (source == null) {
            _state.update {
                it.copy(
                    isLoading = false,
                    error = "This anime source is not available. Install or enable its extension first.",
                )
            }
        } else {
            loadFirstPage()
        }
    }

    fun setMode(mode: AnimeBrowseMode) {
        if (_state.value.mode == mode && _state.value.submittedQuery.isBlank()) return
        _state.update {
            it.copy(
                mode = mode,
                query = "",
                submittedQuery = "",
                items = emptyList(),
                page = 0,
                hasNextPage = false,
            )
        }
        loadFirstPage()
    }

    fun submitSearch(query: String) {
        val trimmed = query.trim()
        _state.update { it.copy(submittedQuery = trimmed, items = emptyList(), page = 0, hasNextPage = false) }
        loadFirstPage()
    }

    fun updateQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun retry() {
        if (_state.value.items.isEmpty()) loadFirstPage() else loadNextPage()
    }

    fun loadNextPage() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || !current.hasNextPage) return
        val catalogue = source ?: return
        val nextPage = current.page + 1
        _state.update { it.copy(isLoadingMore = true, error = null) }
        loadJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    fetchPage(catalogue, nextPage, current.submittedQuery, current.mode)
                }
                _state.update {
                    it.copy(
                        items = it.items + result.animes,
                        page = nextPage,
                        hasNextPage = result.hasNextPage,
                        isLoadingMore = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        isLoadingMore = false,
                        error = e.message?.takeIf(String::isNotBlank) ?: "Unable to load anime",
                    )
                }
            }
        }
    }

    private fun loadFirstPage() {
        val catalogue = source ?: return
        loadJob?.cancel()
        val snapshot = _state.value
        _state.update { it.copy(isLoading = true, error = null, isLoadingMore = false) }
        loadJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    fetchPage(catalogue, 1, snapshot.submittedQuery, snapshot.mode)
                }
                _state.update {
                    it.copy(
                        items = result.animes,
                        page = 1,
                        hasNextPage = result.hasNextPage,
                        isLoading = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update {
                    it.copy(
                        items = emptyList(),
                        isLoading = false,
                        error = e.message?.takeIf(String::isNotBlank) ?: "Unable to load anime",
                    )
                }
            }
        }
    }

    private suspend fun fetchPage(
        catalogue: AnimeCatalogueSource,
        page: Int,
        query: String,
        mode: AnimeBrowseMode,
    ) = if (query.isNotBlank()) {
        catalogue.getSearchAnime(page, query, catalogue.getFilterList().ifEmptyFilters())
    } else {
        when (mode) {
            AnimeBrowseMode.Popular -> catalogue.getPopularAnime(page)
            AnimeBrowseMode.Latest -> if (catalogue.supportsLatest) {
                catalogue.getLatestUpdates(page)
            } else {
                catalogue.getPopularAnime(page)
            }
        }
    }

    private fun AnimeFilterList.ifEmptyFilters(): AnimeFilterList = this

    fun openAnime(sAnime: SAnime, onOpened: (Long) -> Unit) {
        viewModelScope.launch {
            val entry = repository.upsertFromSource(sourceId, sAnime)
            onOpened(entry.id)
        }
    }
}
