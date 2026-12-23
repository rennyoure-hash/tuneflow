package com.tuneflow.music.data.ytdlp

import android.content.Context
import com.tuneflow.music.model.AudioQuality
import com.tuneflow.music.model.EngineInitState
import com.tuneflow.music.model.Track
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDL.UpdateChannel
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

class YtDlpService(private val context: Context) {

    private data class CachedStream(
        val url: String,
        val cachedAtMs: Long
    )

    private val initMutex = Mutex()
    private val binaryLock = ReentrantReadWriteLock()
    private val streamCache = ConcurrentHashMap<String, CachedStream>()

    private val _initState = MutableStateFlow<EngineInitState>(EngineInitState.Initializing)
    val initState: StateFlow<EngineInitState> = _initState.asStateFlow()

    private val _lastDiagnostic = MutableStateFlow<String?>(null)
    val lastDiagnostic: StateFlow<String?> = _lastDiagnostic.asStateFlow()

    @Volatile
    private var initialized = false

    @Volatile
    private var ffmpegReady = false

    private fun formatError(err: Throwable): String {
        val parts = listOfNotNull(
            err.message?.trim()?.takeIf { it.isNotEmpty() },
            err.cause?.message?.trim()?.takeIf { it.isNotEmpty() }
        ).distinct()
        val combined = if (parts.isEmpty()) {
            err::class.java.simpleName
        } else {
            parts.joinToString(" | ")
        }
        val truncated = combined.take(400)
        _lastDiagnostic.value = truncated
        return truncated
    }

    suspend fun ensureInitialized(forceRetry: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        if (!forceRetry && initialized) return@withContext Result.success(Unit)
        initMutex.withLock {
            if (forceRetry) {
                initialized = false
            }
            if (initialized) return@withContext Result.success(Unit)
            _initState.value = EngineInitState.Initializing
            return@withContext runCatching {
                YoutubeDL.getInstance().init(context)
                val ffResult = runCatching { FFmpeg.getInstance().init(context) }
                ffmpegReady = ffResult.isSuccess
                ffResult.exceptionOrNull()?.let { ffErr ->
                    _lastDiagnostic.value = "FFmpeg warning: ${formatError(ffErr)}"
                }
                initialized = true
                val ver = runCatching {
                    YoutubeDL.getInstance().version(context)
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "2025.11.12 (bawaan)"
                _initState.value = EngineInitState.Ready(ver)
            }.onFailure { err ->
                val msg = formatError(err)
                _initState.value = EngineInitState.Error(msg)
            }
        }
    }

    suspend fun autoUpdateIfBundled() = withContext(Dispatchers.IO) {
        ensureInitialized().getOrElse { return@withContext }
        val prefs = context.getSharedPreferences("tuneflow_engine", Context.MODE_PRIVATE)
        val lastCheck = prefs.getLong("yt_dlp_last_update_check", 0L)
        val now = System.currentTimeMillis()
        if (now - lastCheck < AUTO_UPDATE_CHECK_INTERVAL_MS) return@withContext

        prefs.edit().putLong("yt_dlp_last_update_check", now).apply()
        val result = updateBinary("STABLE")
        if (result.isFailure) {
            // Retry at the next app launch if the update could not be checked.
            prefs.edit().putLong("yt_dlp_last_update_check", 0L).apply()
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
                    addOption("--no-update")
                    addOption("--ignore-errors")
                    addOption("--skip-download")
                }
                val response = binaryLock.read {
                    YoutubeDL.getInstance().execute(request)
                }
                val tracks = YtDlpParser.parseFlatPlaylistJson(response.out)
                if (tracks.isEmpty() && response.err.isNotBlank()) {
                    val errText = response.err.trim().take(300)
                    _lastDiagnostic.value = errText
                    throw IllegalStateException(errText)
                }
                tracks
            }.onFailure { err ->
                formatError(err)
            }
        }

    suspend fun resolveAudioStreamUrl(
        sourceUrl: String,
        quality: AudioQuality,
        forceRefresh: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        val cacheKey = "${sourceUrl}|${quality.name}"
        val now = System.currentTimeMillis()
        if (forceRefresh) streamCache.remove(cacheKey)
        streamCache[cacheKey]?.let { cached ->
            if (now - cached.cachedAtMs < STREAM_CACHE_TTL_MS) {
                return@withContext Result.success(cached.url)
            }
        }

        ensureInitialized().getOrElse { return@withContext Result.failure(it) }
        runCatching {
            val primaryAttempt = runCatching {
                executeGetUrl(sourceUrl, quality.formatSelector, extractorArgs = null)
            }
            val resolvedUrl = primaryAttempt.getOrNull() ?: executeGetUrl(
                sourceUrl = sourceUrl,
                formatSelector = "bestaudio/best",
                extractorArgs = "youtube:player_client=android_vr,tv,web"
            )

            streamCache[cacheKey] = CachedStream(resolvedUrl, System.currentTimeMillis())
            resolvedUrl
        }.onFailure { err ->
            formatError(err)
        }
    }

    private fun executeGetUrl(
        sourceUrl: String,
        formatSelector: String,
        extractorArgs: String?
    ): String {
        val request = YoutubeDLRequest(sourceUrl).apply {
            addOption("-f", formatSelector)
            addOption("--get-url")
            addOption("--no-playlist")
            addOption("--no-warnings")
            addOption("--no-update")
            if (!extractorArgs.isNullOrBlank()) {
                addOption("--extractor-args", extractorArgs)
            }
        }
        val response = binaryLock.read {
            YoutubeDL.getInstance().execute(request)
        }
        return response.out
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("http://") || it.startsWith("https://") }
            ?: error(
                response.err.trim().takeIf { it.isNotEmpty() }?.take(300)
                    ?: "Stream audio tidak ditemukan untuk URL ini"
            )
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
            if (ffmpegReady) {
                val primaryResult = runCatching {
                    executeDownloadRequest(
                        sourceUrl = track.sourceUrl,
                        outputTemplate = outputTemplate,
                        processId = processId,
                        useFfmpegConvert = true,
                        embedThumbnail = true,
                        onProgress = onProgress
                    )
                }
                val primaryErr = primaryResult.exceptionOrNull()
                if (primaryErr != null) {
                    if (primaryErr is CancellationException || primaryErr is YoutubeDL.CanceledException) {
                        throw primaryErr
                    }
                    // Remove incomplete output from the first attempt before retrying.
                    downloadDir.listFiles()
                        ?.filter { it.nameWithoutExtension == safeId }
                        ?.forEach { it.delete() }
                    executeDownloadRequest(
                        sourceUrl = track.sourceUrl,
                        outputTemplate = outputTemplate,
                        processId = processId,
                        useFfmpegConvert = true,
                        embedThumbnail = false,
                        onProgress = onProgress
                    )
                }
            } else {
                executeDownloadRequest(
                    sourceUrl = track.sourceUrl,
                    outputTemplate = outputTemplate,
                    processId = processId,
                    useFfmpegConvert = false,
                    embedThumbnail = false,
                    onProgress = onProgress
                )
            }

            if (!targetFile.exists() || targetFile.length() == 0L) {
                val fallbackFile = downloadDir.listFiles()?.firstOrNull {
                    it.nameWithoutExtension == safeId && it.length() > 0L
                }
                fallbackFile ?: error("File hasil download tidak ditemukan")
            } else {
                targetFile
            }
        }.onFailure { err ->
            if (err is CancellationException) {
                // A cancelled process must not leave a partial file that looks
                // like a completed offline download on the next attempt.
                val safeId = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                File(context.filesDir, "downloads").listFiles()
                    ?.filter { it.nameWithoutExtension == safeId }
                    ?.forEach { it.delete() }
                throw err
            }
            if (err !is YoutubeDL.CanceledException) {
                formatError(err)
            }
        }
    }

    private fun executeDownloadRequest(
        sourceUrl: String,
        outputTemplate: String,
        processId: String,
        useFfmpegConvert: Boolean,
        embedThumbnail: Boolean,
        onProgress: (Float, Long) -> Unit
    ) {
        val request = YoutubeDLRequest(sourceUrl).apply {
            if (useFfmpegConvert) {
                addOption("-f", "bestaudio/best")
                addOption("-x")
                addOption("--audio-format", "m4a")
                if (embedThumbnail) {
                    addOption("--embed-thumbnail")
                }
                addOption("--add-metadata")
            } else {
                addOption("-f", "bestaudio[ext=m4a]/bestaudio/best")
            }
            addOption("--no-playlist")
            addOption("--no-warnings")
            addOption("--no-update")
            addOption("-o", outputTemplate)
        }

        binaryLock.read {
            YoutubeDL.getInstance().execute(request, processId) { progress: Float, etaInSeconds: Long, _: String ->
                onProgress(progress.coerceIn(0f, 100f) / 100f, etaInSeconds)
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
            val status = binaryLock.write {
                YoutubeDL.getInstance().updateYoutubeDL(context, channel)
            }
            val version = YoutubeDL.getInstance().version(context)
                ?.takeIf { it.isNotBlank() } ?: "2025.11.12 (bawaan)"
            _initState.value = EngineInitState.Ready(version)
            val message = when (status) {
                YoutubeDL.UpdateStatus.DONE -> "Berhasil diperbarui ke $version"
                YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "Sudah versi terbaru ($version)"
                else -> "Status update: $version"
            }
            _lastDiagnostic.value = message
            message
        }.onFailure { err ->
            formatError(err)
        }
    }

    suspend fun runSelfTest(): Result<String> = withContext(Dispatchers.IO) {
        ensureInitialized(forceRetry = !initialized).getOrElse {
            return@withContext Result.failure(it)
        }
        runCatching {
            val startMs = System.currentTimeMillis()
            val request = YoutubeDLRequest("ytsearch1:lofi").apply {
                addOption("--no-update")
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("--no-warnings")
                addOption("--skip-download")
            }
            val response = binaryLock.read {
                YoutubeDL.getInstance().execute(request)
            }
            val elapsedMs = System.currentTimeMillis() - startMs
            val tracks = YtDlpParser.parseFlatPlaylistJson(response.out)
            if (tracks.isEmpty()) {
                val errDetail = response.err.trim().takeIf { it.isNotEmpty() }?.take(300)
                    ?: "Hasil pencarian kosong"
                error(errDetail)
            }
            val ver = YoutubeDL.getInstance().version(context)
                ?.takeIf { it.isNotBlank() } ?: "2025.11.12 (bawaan)"
            val summary = "OK • versi $ver • ${elapsedMs}ms • ditemukan: ${tracks.first().title}"
            _lastDiagnostic.value = summary
            summary
        }.onFailure { err ->
            formatError(err)
        }
    }

    suspend fun getVersion(): String = withContext(Dispatchers.IO) {
        runCatching { YoutubeDL.getInstance().version(context) }
            .getOrNull()?.takeIf { it.isNotBlank() } ?: "2025.11.12 (bawaan)"
    }

    fun invalidateStreamCache(sourceUrl: String, quality: AudioQuality) {
        streamCache.remove("${sourceUrl}|${quality.name}")
    }

    fun clearStreamCache() {
        streamCache.clear()
    }

    companion object {
        private const val STREAM_CACHE_TTL_MS = 3L * 60L * 60L * 1000L
        private const val AUTO_UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }
}
