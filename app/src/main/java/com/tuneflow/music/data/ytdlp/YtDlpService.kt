package com.tuneflow.music.data.ytdlp

import android.content.Context
import com.tuneflow.music.model.AudioQuality
import com.tuneflow.music.model.EngineInitState
import com.tuneflow.music.model.Track
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDL.UpdateChannel
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class YtDlpService(private val context: Context) {

    private data class CachedStream(
        val url: String,
        val cachedAtMs: Long
    )

    private val initMutex = Mutex()
    private val streamCache = ConcurrentHashMap<String, CachedStream>()

    private val _initState = MutableStateFlow<EngineInitState>(EngineInitState.Initializing)
    val initState: StateFlow<EngineInitState> = _initState.asStateFlow()

    @Volatile
    private var initialized = false

    suspend fun ensureInitialized(): Result<Unit> = withContext(Dispatchers.IO) {
        if (initialized) return@withContext Result.success(Unit)
        initMutex.withLock {
            if (initialized) return@withContext Result.success(Unit)
            _initState.value = EngineInitState.Initializing
            return@withContext runCatching {
                YoutubeDL.getInstance().init(context)
                FFmpeg.getInstance().init(context)
                initialized = true
                val ver = runCatching { YoutubeDL.getInstance().version(context) }.getOrNull() ?: "Ready"
                _initState.value = EngineInitState.Ready(ver)
            }.onFailure { err ->
                _initState.value = EngineInitState.Error(err.message ?: "Gagal memuat yt-dlp")
            }
        }
    }

    suspend fun searchTracks(query: String, limit: Int = 15): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            ensureInitialized().getOrElse { return@withContext Result.failure(it) }
            runCatching {
                val cleanQuery = query.trim()
                val target = if (YtDlpParser.isDirectUrl(cleanQuery)) {
                    cleanQuery
                } else {
                    "ytsearch$limit:$cleanQuery"
                }
                val request = YoutubeDLRequest(target).apply {
                    addOption("--flat-playlist")
                    addOption("--dump-single-json")
                    addOption("--no-warnings")
                    addOption("--skip-download")
                }
                val response = YoutubeDL.getInstance().execute(request)
                YtDlpParser.parseFlatPlaylistJson(response.out)
            }
        }

    suspend fun resolveAudioStreamUrl(
        sourceUrl: String,
        quality: AudioQuality
    ): Result<String> = withContext(Dispatchers.IO) {
        val cacheKey = "${sourceUrl}|${quality.name}"
        val now = System.currentTimeMillis()
        streamCache[cacheKey]?.let { cached ->
            if (now - cached.cachedAtMs < STREAM_CACHE_TTL_MS) {
                return@withContext Result.success(cached.url)
            }
        }

        ensureInitialized().getOrElse { return@withContext Result.failure(it) }
        runCatching {
            val request = YoutubeDLRequest(sourceUrl).apply {
                addOption("-f", quality.formatSelector)
                addOption("--get-url")
                addOption("--no-playlist")
                addOption("--no-warnings")
            }
            val response = YoutubeDL.getInstance().execute(request)
            val resolvedUrl = response.out
                .lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith("http://") || it.startsWith("https://") }
                ?: error("Stream audio tidak ditemukan untuk URL ini")

            streamCache[cacheKey] = CachedStream(resolvedUrl, System.currentTimeMillis())
            resolvedUrl
        }
    }

    suspend fun downloadAudio(
        track: Track,
        processId: String,
        onProgress: (Float, Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        ensureInitialized().getOrElse { return@withContext Result.failure(it) }
        runCatching {
            val downloadDir = File(context.filesDir, "downloads").apply { mkdirs() }
            val safeId = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val targetFile = File(downloadDir, "$safeId.m4a")
            if (targetFile.exists() && targetFile.length() > 0L) {
                return@runCatching targetFile
            }

            val outputTemplate = File(downloadDir, "$safeId.%(ext)s").absolutePath
            val request = YoutubeDLRequest(track.sourceUrl).apply {
                addOption("-f", "bestaudio/best")
                addOption("-x")
                addOption("--audio-format", "m4a")
                addOption("--embed-thumbnail")
                addOption("--add-metadata")
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("-o", outputTemplate)
            }

            YoutubeDL.getInstance().execute(request, processId) { progress: Float, etaInSeconds: Long, _: String ->
                onProgress(progress.coerceIn(0f, 100f) / 100f, etaInSeconds)
            }

            if (!targetFile.exists() || targetFile.length() == 0L) {
                val fallbackFile = downloadDir.listFiles()?.firstOrNull {
                    it.nameWithoutExtension == safeId && it.length() > 0L
                }
                fallbackFile ?: error("File hasil download tidak ditemukan")
            } else {
                targetFile
            }
        }
    }

    fun cancelDownload(processId: String) {
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }
    }

    suspend fun updateBinary(channelName: String): Result<String> = withContext(Dispatchers.IO) {
        ensureInitialized().getOrElse { return@withContext Result.failure(it) }
        runCatching {
            val channel = if (channelName.equals("NIGHTLY", ignoreCase = true)) {
                UpdateChannel.NIGHTLY
            } else {
                UpdateChannel.STABLE
            }
            val status = YoutubeDL.getInstance().updateYoutubeDL(context, channel)
            val version = YoutubeDL.getInstance().version(context) ?: "Unknown"
            _initState.value = EngineInitState.Ready(version)
            when (status) {
                YoutubeDL.UpdateStatus.DONE -> "Berhasil diperbarui ke $version"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "Sudah versi terbaru ($version)"
                else -> "Status update: $version"
            }
        }
    }

    suspend fun getVersion(): String = withContext(Dispatchers.IO) {
        runCatching { YoutubeDL.getInstance().version(context) }.getOrNull() ?: "-"
    }

    fun clearStreamCache() {
        streamCache.clear()
    }

    companion object {
        private const val STREAM_CACHE_TTL_MS = 3L * 60L * 60L * 1000L
    }
}
