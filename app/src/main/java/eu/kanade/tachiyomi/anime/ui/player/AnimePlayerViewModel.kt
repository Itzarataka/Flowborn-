package eu.kanade.tachiyomi.anime.ui.player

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
import eu.kanade.tachiyomi.animesource.model.Hoster
import eu.kanade.tachiyomi.animesource.model.SEpisode
import eu.kanade.tachiyomi.animesource.model.Video
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import mihon.core.metro.AppCoroutineScope

data class AnimePlayerState(
    val anime: AnimeEntry? = null,
    val episode: AnimeEpisode? = null,
    val episodes: List<AnimeEpisode> = emptyList(),
    val hosters: List<Hoster> = emptyList(),
    val selectedHosterIndex: Int = -1,
    val videos: List<Video> = emptyList(),
    val selectedVideoIndex: Int = -1,
    val isLoading: Boolean = true,
    val isLoadingVideos: Boolean = false,
    val error: String? = null,
    val resumePositionMs: Long = 0L,
    val durationMs: Long = 0L,
) {
    val selectedHoster: Hoster? get() = hosters.getOrNull(selectedHosterIndex)
    val selectedVideo: Video? get() = videos.getOrNull(selectedVideoIndex)

    fun nextEpisodeUrl(): String? {
        val index = episodes.indexOfFirst { it.url == episode?.url }
        if (index < 0 || index + 1 >= episodes.size) return null
        return episodes[index + 1].url
    }
}

@AssistedInject
class AnimePlayerViewModel(
    @Assisted private val animeId: Long,
    @Assisted private val episodeUrl: String,
    private val repository: AnimeRepository,
    @AppCoroutineScope private val appScope: CoroutineScope,
) : ViewModel() {

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(animeId: Long, episodeUrl: String): AnimePlayerViewModel
    }

    private val _state = MutableStateFlow(AnimePlayerState())
    val state: StateFlow<AnimePlayerState> = _state.asStateFlow()

    private var hosterJob: Job? = null
    private var lastSavedPosition = -10_000L

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val anime = repository.getAnime(animeId)
            val episode = repository.getEpisode(animeId, episodeUrl)
            if (anime == null || episode == null) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = "Episode not found in your library.",
                    )
                }
                return@launch
            }
            val episodes = repository.getEpisodes(animeId)
            _state.update {
                it.copy(
                    anime = anime,
                    episode = episode,
                    episodes = episodes,
                    isLoading = true,
                    resumePositionMs = episode.lastPositionMs,
                    durationMs = episode.durationMs,
                    error = null,
                )
            }
            loadHosters(anime, episode)
        }
    }

    private suspend fun loadHosters(anime: AnimeEntry, episode: AnimeEpisode) {
        val hosters = withContext(Dispatchers.IO) {
            val sEpisode = SEpisode.create().apply {
                url = episode.url
                name = episode.name
                episode_number = episode.episodeNumber
                fillermark = episode.filler
                scanlator = episode.scanlator
                date_upload = episode.dateUpload
                summary = episode.summary
                preview_url = episode.thumbnailUrl
            }
            repository.loadHosters(anime.sourceId, sEpisode)
        }
        if (hosters.isEmpty()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    isLoadingVideos = false,
                    error = "No video hosters found for this episode.",
                )
            }
            return
        }
        _state.update {
            it.copy(
                hosters = hosters,
                isLoading = false,
                error = null,
            )
        }
        selectHoster(0)
    }

    fun selectHoster(index: Int) {
        val current = _state.value
        val hoster = current.hosters.getOrNull(index) ?: return
        hosterJob?.cancel()
        _state.update {
            it.copy(
                selectedHosterIndex = index,
                videos = emptyList(),
                selectedVideoIndex = -1,
                isLoadingVideos = true,
                error = null,
            )
        }
        hosterJob = viewModelScope.launch {
            try {
                val sourceId = current.anime?.sourceId ?: return@launch
                val videos = withContext(Dispatchers.IO) {
                    repository.loadVideos(sourceId, hoster)
                }
                if (_state.value.selectedHosterIndex != index) return@launch
                if (videos.isEmpty()) {
                    _state.update {
                        it.copy(
                            isLoadingVideos = false,
                            error = "No playable videos found for ${hoster.hosterName}.",
                        )
                    }
                    return@launch
                }
                val bestIndex = videos.indexOfFirst { it.preferred }
                    .takeIf { it >= 0 }
                    ?: videos.indices.maxByOrNull { videos[it].resolution ?: 0 }!!
                _state.update {
                    it.copy(
                        videos = videos,
                        selectedVideoIndex = bestIndex,
                        isLoadingVideos = false,
                        error = null,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (_state.value.selectedHosterIndex == index) {
                    _state.update {
                        it.copy(
                            isLoadingVideos = false,
                            error = e.message?.takeIf(String::isNotBlank) ?: "Unable to load video links.",
                        )
                    }
                }
            }
        }
    }

    fun selectVideo(index: Int) {
        if (index !in _state.value.videos.indices) return
        _state.update { it.copy(selectedVideoIndex = index, error = null) }
    }

    fun retry() {
        val current = _state.value
        if (current.hosters.isEmpty()) {
            load()
        } else {
            selectHoster(current.selectedHosterIndex.coerceAtLeast(0))
        }
    }

    fun saveProgress(positionMs: Long, durationMs: Long, seen: Boolean = false) {
        val position = positionMs.coerceAtLeast(0L)
        val duration = durationMs.coerceAtLeast(0L)
        if (duration <= 0L) return
        val completed = seen || position >= duration * 0.92
        if (!completed && kotlin.math.abs(position - lastSavedPosition) < 1_000L) return
        lastSavedPosition = position
        // Use the app scope so the final save on player disposal survives ViewModel clearing.
        appScope.launch {
            repository.updateEpisodeProgress(
                animeId = animeId,
                episodeUrl = episodeUrl,
                positionMs = if (completed) duration else position,
                durationMs = duration,
                seen = completed,
            )
            _state.update {
                it.copy(
                    resumePositionMs = if (completed) duration else position,
                    durationMs = duration,
                    episode = it.episode?.copy(
                        lastPositionMs = if (completed) duration else position,
                        durationMs = duration,
                        seen = completed,
                    ),
                )
            }
        }
    }

    fun reportPlaybackError(message: String) {
        _state.update { it.copy(error = message) }
    }
}
