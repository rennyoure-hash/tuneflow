package com.tuneflow.music.data.repository

import android.content.Context
import com.tuneflow.music.data.local.MusicDao
import com.tuneflow.music.data.local.TrackEntity
import com.tuneflow.music.data.ytdlp.YtDlpService
import com.tuneflow.music.model.DownloadState
import com.tuneflow.music.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class DownloadManager(
    private val context: Context,
    private val dao: MusicDao,
    private val ytDlpService: YtDlpService
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _downloadStates = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadState>> = _downloadStates.asStateFlow()

    private val _downloadEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val downloadEvents: SharedFlow<String> = _downloadEvents.asSharedFlow()

    fun startDownload(track: Track) {
        if (activeJobs.containsKey(track.id)) return
        val processId = "dl_${track.id}"

        // Register the job before it can run, preventing two rapid taps from
        // starting duplicate yt-dlp processes for the same track.
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val thisJob = currentCoroutineContext().job
            try {
                _downloadStates.update {
                    it + (track.id to DownloadState.Downloading(0f, 0L))
                }

                val existing = dao.getTrackById(track.id)
                if (existing == null) {
                    dao.upsertTrack(TrackEntity.fromDomain(track))
                }

                val result = ytDlpService.downloadAudio(track, processId) { progress, eta ->
                    _downloadStates.update {
                        it + (track.id to DownloadState.Downloading(progress, eta))
                    }
                }

                result.onSuccess { file ->
                    dao.updateLocalFilePath(track.id, file.absolutePath)
                    _downloadStates.update {
                        it + (track.id to DownloadState.Completed(file.absolutePath))
                    }
                    _downloadEvents.tryEmit("Tersimpan offline: ${track.title}")
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    val msg = err.message ?: "Error tidak diketahui"
                    _downloadStates.update {
                        it + (track.id to DownloadState.Failed(msg))
                    }
                    _downloadEvents.tryEmit("Download gagal (${track.title}): $msg")
                }
            } catch (cancelled: CancellationException) {
                ytDlpService.cancelDownload(processId)
                _downloadStates.update { it - track.id }
                throw cancelled
            } catch (err: Exception) {
                val msg = err.message ?: "Error tidak diketahui"
                _downloadStates.update {
                    it + (track.id to DownloadState.Failed(msg))
                }
                _downloadEvents.tryEmit("Download gagal (${track.title}): $msg")
            } finally {
                activeJobs.remove(track.id, thisJob)
            }
        }

        if (activeJobs.putIfAbsent(track.id, job) != null) {
            job.cancel()
            return
        }
        job.start()
    }

    fun cancelDownload(trackId: String) {
        val job = activeJobs.remove(trackId)
        job?.cancel()
        ytDlpService.cancelDownload("dl_$trackId")
        _downloadStates.update { it - trackId }
    }

    fun deleteDownload(track: Track) {
        scope.launch {
            cancelDownload(track.id)
            track.localFilePath?.let { path ->
                runCatching { File(path).delete() }
            }
            dao.updateLocalFilePath(track.id, null)
            _downloadStates.update { it - track.id }
        }
    }

    fun getDownloadedStorageBytes(): Long {
        val dir = File(context.filesDir, "downloads")
        if (!dir.exists()) return 0L
        return dir.listFiles()?.sumOf { it.length() } ?: 0L
    }
}
