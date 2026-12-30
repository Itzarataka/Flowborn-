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
import eu.kanade.tachiyomi.data.discover.AniListDiscoverRepository
import eu.kanade.tachiyomi.data.discover.AniListMediaDetails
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
    private val repository: AniListDiscoverRepository,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(
            mediaId: Int,
            initialTitle: String,
            initialCoverUrl: String,
        ): AniListDetailsViewModel
    }

    private val _state = MutableStateFlow(
        State(
            fallbackTitle = initialTitle,
            fallbackCoverUrl = initialCoverUrl,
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
                val details = repository.getMediaDetails(mediaId = mediaId, forceRefresh = forceRefresh)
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

    @Immutable
    data class State(
        val fallbackTitle: String = "",
        val fallbackCoverUrl: String = "",
        val details: AniListMediaDetails? = null,
        val isLoading: Boolean = true,
        val isRefreshing: Boolean = false,
        val error: String? = null,
    )
}
