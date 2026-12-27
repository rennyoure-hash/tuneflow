package com.tuneflow.music.data.repository

import android.content.Context
import com.tuneflow.music.data.local.MusicDao
import com.tuneflow.music.data.local.TrackEntity
import com.tuneflow.music.data.ytdlp.YtDlpService
import com.tuneflow.music.model.DownloadState
import com.tuneflow.music.model.Track
import com.yausername.youtubedl_android.YoutubeDL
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
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DownloadManager(
    private val context: Context,
    private val dao: MusicDao,
    private val ytDlpService: YtDlpService
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeProcessIds = ConcurrentHashMap<String, String>()

    private val _downloadStates = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadState>> = _downloadStates.asStateFlow()

    private val _downloadEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val downloadEvents: SharedFlow<String> = _downloadEvents.asSharedFlow()

    fun startDownload(track: Track) {
        if (activeJobs.containsKey(track.id)) return
        val processId = "dl_${UUID.randomUUID()}"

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
                    if (err is YoutubeDL.CanceledException) {
                        _downloadStates.update { it - track.id }
                        return@onFailure
                    }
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
                activeProcessIds.remove(track.id, processId)
            }
        }

        if (activeJobs.putIfAbsent(track.id, job) != null) {
            job.cancel()
            return
        }
        activeProcessIds[track.id] = processId
        job.start()
    }

    fun cancelDownload(trackId: String) {
        val job = activeJobs.remove(trackId)
        val processId = activeProcessIds.remove(trackId)
        job?.cancel()
        processId?.let(ytDlpService::cancelDownload)
        _downloadStates.update { it - trackId }
    }

    fun deleteDownload(track: Track) {
        scope.launch {
            val job = activeJobs.remove(track.id)
            val processId = activeProcessIds.remove(track.id)
            job?.cancel()
            processId?.let(ytDlpService::cancelDownload)
            job?.join()

            val storedPath = dao.getTrackById(track.id)?.localFilePath ?: track.localFilePath
            DownloadFilePolicy.deleteManagedFile(context, storedPath)
            DownloadFilePolicy.cleanupTrackFiles(
                DownloadFilePolicy.directory(context),
                DownloadFilePolicy.trackKey(track.id)
            )
            dao.updateLocalFilePath(track.id, null)
            _downloadStates.update { it - track.id }
        }
    }

    fun getDownloadedStorageBytes(): Long {
        val dir = DownloadFilePolicy.directory(context)
        if (!dir.exists()) return 0L
        return dir.listFiles()?.filter { it.isFile && it.length() > 0L }?.sumOf { it.length() } ?: 0L
    }
}
