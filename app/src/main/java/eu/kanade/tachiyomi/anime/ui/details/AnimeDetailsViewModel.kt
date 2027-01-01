package eu.kanade.tachiyomi.anime.ui.details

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
import eu.kanade.tachiyomi.anime.data.AnimeEntry
import eu.kanade.tachiyomi.anime.data.AnimeEpisode
import eu.kanade.tachiyomi.anime.data.AnimeRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class AnimeDetailsState(
    val anime: AnimeEntry? = null,
    val sourceName: String = "",
    val episodes: List<AnimeEpisode> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
)

@AssistedInject
class AnimeDetailsViewModel(
    @Assisted private val animeId: Long,
    private val repository: AnimeRepository,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(animeId: Long): AnimeDetailsViewModel
    }

    private val _state = MutableStateFlow(AnimeDetailsState())
    val state: StateFlow<AnimeDetailsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val entry = repository.getAnime(animeId)
            if (entry == null) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = "Anime entry was not found in your library.",
                    )
                }
                return@launch
            }
            val storedEpisodes = repository.getEpisodes(animeId)
            val sourceName = repository.getSource(entry.sourceId)?.name.orEmpty()
            _state.value = AnimeDetailsState(
                anime = entry,
                sourceName = sourceName,
                episodes = storedEpisodes,
                isLoading = storedEpisodes.isEmpty() && entry.description.isNullOrBlank(),
            )
            refreshFromSource(entry)
        }
    }

    fun refresh() {
        if (_state.value.isRefreshing) return
        viewModelScope.launch {
            val entry = _state.value.anime ?: repository.getAnime(animeId) ?: return@launch
            refreshFromSource(entry)
        }
    }

    private suspend fun refreshFromSource(entry: AnimeEntry) {
        if (_state.value.isRefreshing) return
        val source = repository.getSource(entry.sourceId)
        _state.update {
            it.copy(
                isRefreshing = true,
                error = if (source == null) "Source is unavailable. Install or enable its extension." else null,
            )
        }
        if (source == null) {
            val episodes = repository.getEpisodes(animeId)
            _state.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    anime = it.anime ?: entry,
                    episodes = episodes,
                )
            }
            return
        }
        try {
            val (updated, syncedEpisodes) = withContext(Dispatchers.IO) {
                val baseAnime = repository.toSAnimeEntry(entry)
                val details = repository.loadDetails(entry.sourceId, baseAnime)
                val updatedEntry = repository.upsertFromSource(entry.sourceId, details)
                // Keep the previously synced episodes if fetching failed instead of wiping progress.
                repository.loadEpisodes(entry.sourceId, details)?.let { sourceEpisodes ->
                    if (sourceEpisodes.isNotEmpty() || repository.getEpisodes(animeId).isEmpty()) {
                        repository.syncEpisodes(updatedEntry.id, sourceEpisodes)
                    }
                }
                updatedEntry to repository.getEpisodes(animeId)
            }
            _state.update {
                it.copy(
                    anime = updated,
                    sourceName = source.name,
                    episodes = syncedEpisodes,
                    isLoading = false,
                    isRefreshing = false,
                    error = null,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val fallbackEpisodes = repository.getEpisodes(animeId)
            _state.update {
                it.copy(
                    anime = it.anime ?: entry,
                    sourceName = source.name,
                    episodes = if (it.episodes.isEmpty()) fallbackEpisodes else it.episodes,
                    isLoading = false,
                    isRefreshing = false,
                    error = e.message?.takeIf(String::isNotBlank) ?: "Unable to refresh anime details",
                )
            }
        }
    }

    fun toggleFavorite() {
        val anime = _state.value.anime ?: return
        viewModelScope.launch {
            val updated = repository.setFavorite(anime.id, !anime.favorite)
            if (updated != null) {
                _state.update { it.copy(anime = updated) }
            }
        }
    }

    fun toggleSeen(episode: AnimeEpisode) {
        viewModelScope.launch {
            repository.markEpisodeSeen(animeId, episode.url, !episode.seen)
            _state.update { it.copy(episodes = repository.getEpisodes(animeId)) }
        }
    }
}
