package eu.kanade.tachiyomi.ui.browse.discover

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
import eu.kanade.tachiyomi.anime.data.AnimeWatchTarget
import eu.kanade.tachiyomi.data.discover.AniListDiscoverRepository
import eu.kanade.tachiyomi.data.discover.AniListMediaDetails
import eu.kanade.tachiyomi.data.discover.DiscoverMediaType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@AssistedInject
class AniListDetailsViewModel(
    @Assisted val mediaId: Int,
    @Assisted private val initialTitle: String,
    @Assisted private val initialCoverUrl: String,
    @Assisted private val isAnime: Boolean,
    private val repository: AniListDiscoverRepository,
    private val animeRepository: AnimeRepository,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            mediaId: Int,
            initialTitle: String,
            initialCoverUrl: String,
            isAnime: Boolean,
        ): AniListDetailsViewModel
    }

    private val _state = MutableStateFlow(
        State(
            fallbackTitle = initialTitle,
            fallbackCoverUrl = initialCoverUrl,
            isAnime = isAnime,
        ),
    )
    val state: StateFlow<State> = _state.asStateFlow()

    init {
        loadDetails(forceRefresh = false)
    }

    fun refresh() {
        loadDetails(forceRefresh = true)
    }

    private fun loadDetails(forceRefresh: Boolean) {
        viewModelScope.launch {
            val hasDetails = _state.value.details != null
            _state.update {
                it.copy(
                    isLoading = !hasDetails,
                    isRefreshing = hasDetails && forceRefresh,
                    error = null,
                )
            }
            try {
                val details = repository.getMediaDetails(
                    mediaId = mediaId,
                    mediaType = if (isAnime) DiscoverMediaType.ANIME else DiscoverMediaType.MANGA,
                    forceRefresh = forceRefresh,
                )
                _state.update {
                    it.copy(
                        details = details,
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Unable to load title details from AniList.",
                    )
                }
            }
        }
    }

    fun watchAnime(titles: List<String>) {
        if (_state.value.isLoadingPlayback) return
        val searchTitles = titles.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (searchTitles.isEmpty()) {
            _state.update { it.copy(watchError = "No title was available to search.") }
            return
        }
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoadingPlayback = true,
                    watchError = null,
                    watchTarget = null,
                )
            }
            try {
                val target = animeRepository.findPlayableAnime(searchTitles)
                _state.update {
                    it.copy(
                        isLoadingPlayback = false,
                        watchTarget = target,
                        watchError = if (target == null) {
                            "No matching anime was found in your installed extensions. Install or update an anime extension in the Anime tab, then try again."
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
                        isLoadingPlayback = false,
                        watchError = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Unable to search your installed anime extensions.",
                    )
                }
            }
        }
    }

    fun consumeWatchTarget() {
        _state.update { it.copy(watchTarget = null) }
    }

    @Immutable
    data class State(
        val fallbackTitle: String = "",
        val fallbackCoverUrl: String = "",
        val details: AniListMediaDetails? = null,
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val error: String? = null,
        val isAnime: Boolean = false,
        val isLoadingPlayback: Boolean = false,
        val watchError: String? = null,
        val watchTarget: AnimeWatchTarget? = null,
    )
}
