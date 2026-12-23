package com.tuneflow.music.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.tuneflow.music.data.repository.MusicRepository
import com.tuneflow.music.model.RepeatMode
import com.tuneflow.music.model.SleepTimerOption
import com.tuneflow.music.model.Track
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isResolvingStream: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingMs: Long = 0L,
    val playbackError: String? = null,
    val playingFromLabel: String = "TuneFlow"
)

class PlayerController(
    private val context: Context,
    private val repository: MusicRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var mediaController: MediaController? = null
    private val controllerReady = CompletableDeferred<MediaController>()
    private var playJob: Job? = null
    private var preloadJob: Job? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var streamRetryTrackId: String? = null
    private var streamRetryCount = 0

    init {
        connectController()
    }

    private fun connectController() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    mediaController = controller
                    controller.addListener(playerListener)
                    controllerReady.complete(controller)
                    startProgressTicker()
                }.onFailure { error ->
                    controllerReady.completeExceptionally(error)
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController
            val durationFromPlayer = controller?.duration?.takeIf { it > 0L }
            val fallbackDuration = _state.value.currentTrack?.durationSeconds?.times(1000L) ?: 0L
            _state.update { current ->
                current.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = durationFromPlayer ?: fallbackDuration
                )
            }
            if (playbackState == Player.STATE_ENDED) {
                handleTrackEnded()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val track = _state.value.currentTrack
            if (track != null && (streamRetryTrackId != track.id || streamRetryCount == 0)) {
                retryCurrentStream(track, error)
            } else {
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isResolvingStream = false,
                        playbackError = "Gagal memutar lagu: ${error.localizedMessage ?: "Error stream"}"
                    )
                }
            }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && _state.value.currentTrack != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: (_state.value.currentTrack?.durationSeconds?.times(1000L) ?: 0L)
                    _state.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = controller.isPlaying
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    fun playTrack(
        track: Track,
        queue: List<Track> = listOf(track),
        startIndex: Int = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0),
        sourceLabel: String = "TuneFlow"
    ) {
        val safeQueue = if (queue.isEmpty()) listOf(track) else queue
        val safeIndex = startIndex.coerceIn(0, safeQueue.lastIndex)
        _state.update {
            it.copy(
                currentTrack = safeQueue[safeIndex],
                queue = safeQueue,
                currentIndex = safeIndex,
                positionMs = 0L,
                durationMs = safeQueue[safeIndex].durationSeconds * 1000L,
                playbackError = null,
                playingFromLabel = sourceLabel
            )
        }
        loadAndPlayIndex(safeIndex)
    }

    fun playFromQueue(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices) return
        _state.update {
            it.copy(
                currentTrack = queue[index],
                currentIndex = index,
                positionMs = 0L,
                durationMs = queue[index].durationSeconds * 1000L,
                playbackError = null
            )
        }
        loadAndPlayIndex(index)
    }

    private fun loadAndPlayIndex(index: Int) {
        val track = _state.value.queue.getOrNull(index) ?: return
        if (streamRetryTrackId != track.id) {
            streamRetryTrackId = track.id
            streamRetryCount = 0
        }
        playJob?.cancel()
        preloadJob?.cancel()

        playJob = scope.launch {
            _state.update {
                it.copy(
                    isResolvingStream = true,
                    isBuffering = true,
                    playbackError = null
                )
            }

            val uriResult = repository.resolvePlayableUri(track)
            uriResult.onSuccess { uri ->
                val controller = mediaController ?: withTimeoutOrNull(15_000L) {
                    runCatching { controllerReady.await() }.getOrNull()
                }
                if (controller == null) {
                    _state.update {
                        it.copy(
                            isResolvingStream = false,
                            isBuffering = false,
                            playbackError = "Koneksi pemutar gagal. Coba buka ulang aplikasi."
                        )
                    }
                    return@onSuccess
                }

                val metadata = MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setArtworkUri(
                        track.thumbnailUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                    )
                    .build()

                val mediaItem = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(uri)
                    .setMediaMetadata(metadata)
                    .build()

                controller.setMediaItem(mediaItem)
                controller.prepare()
                controller.play()

                _state.update { it.copy(isResolvingStream = false) }
                launch(Dispatchers.IO) { repository.recordPlay(track) }
                preloadNextTrack(index)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isResolvingStream = false,
                        isBuffering = false,
                        isPlaying = false,
                        playbackError = err.message ?: "Gagal mengambil stream audio"
                    )
                }
            }
        }
    }


    private fun retryCurrentStream(track: Track, originalError: PlaybackException) {
        if (streamRetryTrackId != track.id) {
            streamRetryTrackId = track.id
            streamRetryCount = 0
        }
        if (streamRetryCount >= 1) {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isResolvingStream = false,
                    playbackError = "Gagal memutar lagu: ${originalError.localizedMessage ?: "Error stream"}"
                )
            }
            return
        }

        streamRetryCount += 1
        playJob?.cancel()
        playJob = scope.launch {
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = true,
                    isResolvingStream = true,
                    playbackError = null
                )
            }
            val refreshed = repository.resolvePlayableUri(track, forceRefresh = true)
            refreshed.onSuccess { uri ->
                val controller = mediaController
                if (controller == null) {
                    _state.update {
                        it.copy(
                            isBuffering = false,
                            isResolvingStream = false,
                            playbackError = "Pemutar belum siap, silakan coba lagi"
                        )
                    }
                    return@onSuccess
                }
                val metadata = MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setArtworkUri(
                        track.thumbnailUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
                    )
                    .build()
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(uri)
                    .setMediaMetadata(metadata)
                    .build()
                controller.setMediaItem(item)
                controller.prepare()
                controller.play()
                _state.update { it.copy(isResolvingStream = false, playbackError = null) }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isResolvingStream = false,
                        playbackError = err.message ?: "Gagal memperbarui URL stream"
                    )
                }
            }
        }
    }

    private fun preloadNextTrack(currentIndex: Int) {
        val queue = _state.value.queue
        if (queue.size <= 1) return
        val nextIndex = computeNextIndex(currentIndex, queue.size, manual = false) ?: return
        val nextTrack = queue.getOrNull(nextIndex) ?: return
        if (nextTrack.isOfflineAvailable) return

        preloadJob = scope.launch(Dispatchers.IO) {
            repository.resolvePlayableUri(nextTrack)
        }
    }

    private fun handleTrackEnded() {
        val current = _state.value
        if (current.sleepTimerOption == SleepTimerOption.END_OF_TRACK) {
            setSleepTimer(SleepTimerOption.OFF)
            mediaController?.pause()
            mediaController?.seekTo(0L)
            return
        }

        if (current.repeatMode == RepeatMode.ONE) {
            mediaController?.seekTo(0L)
            mediaController?.play()
            return
        }

        val nextIdx = computeNextIndex(
            currentIndex = current.currentIndex,
            queueSize = current.queue.size,
            manual = false
        )
        if (nextIdx != null) {
            playFromQueue(nextIdx)
        } else {
            _state.update { it.copy(isPlaying = false, positionMs = it.durationMs) }
        }
    }

    private fun computeNextIndex(
        currentIndex: Int,
        queueSize: Int,
        manual: Boolean
    ): Int? {
        if (queueSize == 0) return null
        val stateVal = _state.value
        if (stateVal.shuffleEnabled && queueSize > 1) {
            val candidates = (0 until queueSize).filter { it != currentIndex }
            return candidates.random()
        }
        val next = currentIndex + 1
        return when {
            next < queueSize -> next
            stateVal.repeatMode == RepeatMode.ALL || (manual && queueSize > 1) -> 0
            else -> null
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.playbackState == Player.STATE_IDLE && _state.value.currentTrack != null) {
            loadAndPlayIndex(_state.value.currentIndex.coerceAtLeast(0))
            return
        }
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val current = _state.value
        val nextIdx = computeNextIndex(current.currentIndex, current.queue.size, manual = true)
            ?: return
        playFromQueue(nextIdx)
    }

    fun skipPrevious() {
        val controller = mediaController
        val current = _state.value
        if ((controller?.currentPosition ?: 0L) > 3500L) {
            seekTo(0L)
            return
        }
        if (current.queue.isEmpty()) return
        val prevIdx = if (current.currentIndex > 0) {
            current.currentIndex - 1
        } else {
            current.queue.lastIndex
        }
        playFromQueue(prevIdx)
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _state.update { stateVal ->
            val next = when (stateVal.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            stateVal.copy(repeatMode = next)
        }
    }

    fun addToQueue(track: Track) {
        val current = _state.value
        if (current.currentTrack == null) {
            playTrack(track)
            return
        }
        _state.update { it.copy(queue = it.queue + track) }
    }

    fun playNext(track: Track) {
        val current = _state.value
        if (current.currentTrack == null) {
            playTrack(track)
            return
        }
        val mutable = current.queue.toMutableList()
        val insertIndex = (current.currentIndex + 1).coerceIn(0, mutable.size)
        mutable.add(insertIndex, track)
        _state.update { it.copy(queue = mutable) }
    }

    fun removeFromQueue(index: Int) {
        val current = _state.value
        if (index !in current.queue.indices || index == current.currentIndex) return
        val mutable = current.queue.toMutableList()
        mutable.removeAt(index)
        val adjustedCurrent = if (index < current.currentIndex) {
            current.currentIndex - 1
        } else {
            current.currentIndex
        }
        _state.update { it.copy(queue = mutable, currentIndex = adjustedCurrent) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        if (option == SleepTimerOption.OFF) {
            _state.update {
                it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepTimerRemainingMs = 0L)
            }
            return
        }
        if (option == SleepTimerOption.END_OF_TRACK) {
            _state.update {
                it.copy(
                    sleepTimerOption = SleepTimerOption.END_OF_TRACK,
                    sleepTimerRemainingMs = 0L
                )
            }
            return
        }

        val totalMs = (option.minutes ?: 0) * 60_000L
        _state.update {
            it.copy(sleepTimerOption = option, sleepTimerRemainingMs = totalMs)
        }
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L && isActive) {
                delay(1000L)
                remaining -= 1000L
                _state.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            if (isActive) {
                mediaController?.pause()
                _state.update {
                    it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepTimerRemainingMs = 0L)
                }
            }
        }
    }

    fun updateCurrentTrackLiked(isLiked: Boolean) {
        _state.update { stateVal ->
            val updatedCurrent = stateVal.currentTrack?.copy(isLiked = isLiked)
            val updatedQueue = stateVal.queue.map { item ->
                if (item.id == updatedCurrent?.id) item.copy(isLiked = isLiked) else item
            }
            stateVal.copy(currentTrack = updatedCurrent, queue = updatedQueue)
        }
    }

    fun clearError() {
        _state.update { it.copy(playbackError = null) }
    }
}
