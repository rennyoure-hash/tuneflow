package com.tuneflow.music.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tuneflow.music.data.local.SettingsStore
import com.tuneflow.music.data.repository.DownloadManager
import com.tuneflow.music.data.repository.MusicRepository
import com.tuneflow.music.data.ytdlp.YtDlpService
import com.tuneflow.music.di.AppContainer
import com.tuneflow.music.model.AudioQuality
import com.tuneflow.music.model.DownloadState
import com.tuneflow.music.model.EngineInitState
import com.tuneflow.music.model.PlaylistWithTracksUi
import com.tuneflow.music.model.SleepTimerOption
import com.tuneflow.music.model.Track
import com.tuneflow.music.player.PlaybackUiState
import com.tuneflow.music.player.PlayerController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: List<Track> = emptyList(),
    val error: String? = null,
    val hasSearched: Boolean = false
)

class TuneFlowViewModel(
    private val repository: MusicRepository,
    private val downloadManager: DownloadManager,
    private val playerController: PlayerController,
    private val settingsStore: SettingsStore,
    private val ytDlpService: YtDlpService
) : ViewModel() {

    val playbackState: StateFlow<PlaybackUiState> = playerController.state
    val downloadStates: StateFlow<Map<String, DownloadState>> = downloadManager.downloadStates
    val downloadEvents = downloadManager.downloadEvents
    val engineInitState: StateFlow<EngineInitState> = ytDlpService.initState
    val lastDiagnostic: StateFlow<String?> = ytDlpService.lastDiagnostic

    val recentTracks: StateFlow<List<Track>> = repository.recentTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedTracks: StateFlow<List<Track>> = repository.likedTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedTracks: StateFlow<List<Track>> = repository.downloadedTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistWithTracksUi>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<String>> = repository.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioQuality: StateFlow<AudioQuality> = settingsStore.audioQuality
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AudioQuality.BEST)

    val updateChannel: StateFlow<String> = settingsStore.updateChannel
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "STABLE")

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _ytDlpUpdateStatus = MutableStateFlow<String?>(null)
    val ytDlpUpdateStatus: StateFlow<String?> = _ytDlpUpdateStatus.asStateFlow()

    private val _isUpdatingYtDlp = MutableStateFlow(false)
    val isUpdatingYtDlp: StateFlow<Boolean> = _isUpdatingYtDlp.asStateFlow()

    private val _isTestingYtDlp = MutableStateFlow(false)
    val isTestingYtDlp: StateFlow<Boolean> = _isTestingYtDlp.asStateFlow()

    private val _ytDlpTestResult = MutableStateFlow<String?>(null)
    val ytDlpTestResult: StateFlow<String?> = _ytDlpTestResult.asStateFlow()

    private var searchJob: Job? = null
    private var searchGeneration: Long = 0L

    fun observePlaylist(playlistId: Long) = repository.observePlaylist(playlistId)

    fun updateSearchQuery(query: String) {
        if (query != _searchState.value.query) {
            searchGeneration += 1L
            searchJob?.cancel()
            searchJob = null
        }
        _searchState.update { state ->
            when {
                query.isBlank() -> state.copy(
                    query = query,
                    isSearching = false,
                    results = emptyList(),
                    error = null,
                    hasSearched = false
                )
                query != state.query -> state.copy(
                    query = query,
                    isSearching = false,
                    results = emptyList(),
                    error = null,
                    hasSearched = false
                )
                else -> state.copy(query = query)
            }
        }
    }

    fun submitSearch(queryOverride: String? = null) {
        val targetQuery = (queryOverride ?: _searchState.value.query).trim()
        if (targetQuery.isEmpty()) return

        searchGeneration += 1L
        val generation = searchGeneration
        searchJob?.cancel()

        // Persist search history independently so a Room write cannot delay the
        // network-bound yt-dlp request. History failures must not fail a search.
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.recordSearchHistory(targetQuery) }
        }

        searchJob = viewModelScope.launch {
            _searchState.update {
                it.copy(
                    query = targetQuery,
                    isSearching = true,
                    results = emptyList(),
                    error = null,
                    hasSearched = true
                )
            }

            try {
                val result = repository.searchTracks(targetQuery)
                result.onSuccess { tracks ->
                    if (generation != searchGeneration) return@onSuccess
                    val uniqueTracks = tracks.distinctBy { it.id }
                    _searchState.update {
                        it.copy(
                            isSearching = false,
                            results = uniqueTracks,
                            error = if (uniqueTracks.isEmpty()) {
                                "Tidak ada lagu ditemukan untuk \"$targetQuery\""
                            } else {
                                null
                            }
                        )
                    }
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    if (generation != searchGeneration) return@onFailure
                    _searchState.update {
                        it.copy(
                            isSearching = false,
                            error = err.message ?: "Gagal mencari lagu"
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (err: Exception) {
                if (generation == searchGeneration) {
                    _searchState.update {
                        it.copy(
                            isSearching = false,
                            error = err.message ?: "Gagal mencari lagu"
                        )
                    }
                }
            } finally {
                if (generation == searchGeneration) searchJob = null
            }
        }
    }

    fun playTrack(
        track: Track,
        queue: List<Track> = listOf(track),
        sourceLabel: String = "TuneFlow"
    ) {
        val index = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playerController.playTrack(
            track = track,
            queue = queue,
            startIndex = index,
            sourceLabel = sourceLabel
        )
    }

    fun playShuffled(tracks: List<Track>, sourceLabel: String) {
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        playerController.playTrack(
            track = shuffled.first(),
            queue = shuffled,
            startIndex = 0,
            sourceLabel = sourceLabel
        )
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun seekTo(ms: Long) = playerController.seekTo(ms)
    fun skipNext() = playerController.skipNext()
    fun skipPrevious() = playerController.skipPrevious()
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun addToQueue(track: Track) = playerController.addToQueue(track)
    fun playNext(track: Track) = playerController.playNext(track)
    fun playFromQueue(index: Int) = playerController.playFromQueue(index)
    fun removeFromQueue(index: Int) = playerController.removeFromQueue(index)
    fun setSleepTimer(option: SleepTimerOption) = playerController.setSleepTimer(option)
    fun clearPlaybackError() = playerController.clearError()

    fun toggleLike(track: Track) {
        viewModelScope.launch {
            val newLiked = repository.toggleLike(track)
            if (playbackState.value.currentTrack?.id == track.id) {
                playerController.updateCurrentTrackLiked(newLiked)
            }
            _searchState.update { state ->
                state.copy(
                    results = state.results.map {
                        if (it.id == track.id) it.copy(isLiked = newLiked) else it
                    }
                )
            }
        }
    }

    fun startDownload(track: Track) = downloadManager.startDownload(track)
    fun cancelDownload(trackId: String) = downloadManager.cancelDownload(trackId)
    fun deleteDownload(track: Track) = downloadManager.deleteDownload(track)
    fun getDownloadedStorageBytes(): Long = downloadManager.getDownloadedStorageBytes()

    fun createPlaylist(name: String, description: String = "", initialTrack: Track? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name, description)
            if (initialTrack != null) {
                repository.addTrackToPlaylist(id, initialTrack)
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch { repository.addTrackToPlaylist(playlistId, track) }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun deleteSearchHistoryItem(query: String) {
        viewModelScope.launch { repository.deleteSearchHistoryItem(query) }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }

    fun setAudioQuality(quality: AudioQuality) {
        viewModelScope.launch {
            settingsStore.setAudioQuality(quality)
            ytDlpService.clearStreamCache()
        }
    }

    fun setUpdateChannel(channel: String) {
        viewModelScope.launch { settingsStore.setUpdateChannel(channel) }
    }

    fun updateYtDlp() {
        if (_isUpdatingYtDlp.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isUpdatingYtDlp.value = true
            _ytDlpUpdateStatus.value = "Memeriksa pembaruan yt-dlp..."
            val result = ytDlpService.updateBinary(updateChannel.value)
            result.onSuccess { msg ->
                _ytDlpUpdateStatus.value = msg
            }.onFailure { err ->
                _ytDlpUpdateStatus.value = "Gagal update: ${err.message ?: "Error jaringan"}"
            }
            _isUpdatingYtDlp.value = false
        }
    }

    fun clearStreamCache() {
        ytDlpService.clearStreamCache()
        _ytDlpUpdateStatus.value = "Cache stream dibersihkan"
    }

    fun retryInitEngine() {
        viewModelScope.launch(Dispatchers.IO) {
            ytDlpService.ensureInitialized(forceRetry = true)
        }
    }

    fun testYtDlp() {
        if (_isTestingYtDlp.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isTestingYtDlp.value = true
            _ytDlpTestResult.value = "Menjalankan tes pencarian yt-dlp..."
            val result = ytDlpService.runSelfTest()
            result.onSuccess { msg ->
                _ytDlpTestResult.value = msg
            }.onFailure { err ->
                _ytDlpTestResult.value = "Tes gagal: ${err.message ?: "Error tidak diketahui"}"
            }
            _isTestingYtDlp.value = false
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TuneFlowViewModel(
                repository = container.musicRepository,
                downloadManager = container.downloadManager,
                playerController = container.playerController,
                settingsStore = container.settingsStore,
                ytDlpService = container.ytDlpService
            ) as T
        }
    }
}
