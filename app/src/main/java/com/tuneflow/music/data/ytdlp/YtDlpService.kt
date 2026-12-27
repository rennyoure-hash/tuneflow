package com.tuneflow.music.data.ytdlp

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.tuneflow.music.data.security.ExternalUrlValidator
import com.tuneflow.music.data.repository.DownloadFilePolicy
import com.tuneflow.music.model.AudioQuality
import com.tuneflow.music.model.EngineInitState
import com.tuneflow.music.model.Track
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDL.UpdateChannel
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.InternalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

class YtDlpService(private val context: Context) {

    private val initMutex = Mutex()
    // Keep native yt-dlp process count bounded under rapid searches and downloads.
    private val ytDlpProcessSemaphore = Semaphore(MAX_CONCURRENT_YTDLP_PROCESSES)
    private val binaryLock = ReentrantReadWriteLock()
    private val streamCache = StreamUrlCache(clock = { SystemClock.elapsedRealtime() })
    // elapsedRealtime is monotonic, so wall-clock changes cannot expire the cache early/late.
    private val searchResultCache = SearchResultCache(clock = { SystemClock.elapsedRealtime() })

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

    suspend fun autoUpdateIfBundled(channelName: String = "STABLE") = withContext(Dispatchers.IO) {
        ensureInitialized().getOrElse { return@withContext }
        val prefs = context.getSharedPreferences("tuneflow_engine", Context.MODE_PRIVATE)
        val lastCheck = prefs.getLong("yt_dlp_last_update_check", 0L)
        val now = System.currentTimeMillis()
        if (now - lastCheck < AUTO_UPDATE_CHECK_INTERVAL_MS) return@withContext

        prefs.edit().putLong("yt_dlp_last_update_check", now).apply()
        val result = updateBinary(channelName)
        if (result.isFailure) {
            // Retry at the next app launch if the update could not be checked.
            prefs.edit().putLong("yt_dlp_last_update_check", 0L).apply()
        }
    }

    @OptIn(InternalCoroutinesApi::class)
    suspend fun searchTracks(query: String, limit: Int = 15): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) return@withContext Result.success(emptyList())
            if (cleanQuery.length > MAX_SEARCH_QUERY_LENGTH || cleanQuery.any(Char::isISOControl)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Kueri terlalu panjang atau tidak valid")
                )
            }
            require(limit in 1..MAX_SEARCH_RESULTS) { "Search limit must be between 1 and $MAX_SEARCH_RESULTS" }

            val isDirectUrl = YtDlpParser.isDirectUrl(cleanQuery)
            val validatedDirectUrl = if (isDirectUrl) {
                ExternalUrlValidator.validatePublicHttpsUrl(cleanQuery).getOrElse {
                    return@withContext Result.failure(it)
                }
            } else {
                null
            }
            if (!isDirectUrl) {
                searchResultCache.get(cleanQuery, limit)?.let { cachedTracks ->
                    _lastDiagnostic.value = "Search cache • ${cachedTracks.size}/$limit hasil"
                    Log.d(TAG, "search cache hit • results=${cachedTracks.size} • limit=$limit")
                    return@withContext Result.success(cachedTracks)
                }
            }

            val initResult = ensureInitialized()
            val initError = initResult.exceptionOrNull()
            if (initError != null) {
                if (initError is CancellationException) throw initError
                return@withContext Result.failure(initError)
            }

            val target = validatedDirectUrl ?: "ytsearch$limit:$cleanQuery"
            val request = YoutubeDLRequest(target).apply {
                addOption("--flat-playlist")
                addOption("--playlist-end", limit.toString())
                addOption("--dump-single-json")
                addOption("--no-warnings")
                addOption("--no-update")
                addOption("--ignore-errors")
                addOption("--skip-download")
                // Search is metadata-only; progress and ANSI rendering add no useful output.
                addOption("--no-progress")
                addOption("--no-color")
                addOption("--socket-timeout", REQUEST_SOCKET_TIMEOUT_SECONDS)
                addOption("--retries", MAX_YTDLP_RETRIES)
                addOption("--extractor-retries", MAX_YTDLP_RETRIES)
                // Ensure the input URL/query is never parsed as an additional yt-dlp option.
                addCommands(listOf("--"))
            }

            val processId = "search_${UUID.randomUUID()}"
            val coroutineContext = currentCoroutineContext()
            val cancellationHandle = coroutineContext.job.invokeOnCompletion(
                onCancelling = true,
                invokeImmediately = true
            ) { cause ->
                if (cause is CancellationException) cancelSearch(processId)
            }

            val startedAt = SystemClock.elapsedRealtime()
            try {
                coroutineContext.ensureActive()
                val response = ytDlpProcessSemaphore.withPermit {
                    binaryLock.read {
                        // Re-check after acquiring the lock: a binary update may have held it
                        // while this search was waiting, and the caller may have cancelled.
                        coroutineContext.ensureActive()
                        YoutubeDL.getInstance().execute(request, processId) { _, _, _ -> }
                    }
                }
                coroutineContext.ensureActive()

                val parsedAt = SystemClock.elapsedRealtime()
                // Keep the strict parser here so malformed engine output is reported as an
                // engine error instead of being mistaken for a valid zero-result search.
                val tracks = YtDlpParser.parseFlatPlaylistJsonOrThrow(response.out)
                coroutineContext.ensureActive()
                val finishedAt = SystemClock.elapsedRealtime()
                if (tracks.isEmpty() && response.err.isNotBlank()) {
                    val errText = response.err.trim().take(300)
                    _lastDiagnostic.value = errText
                    throw IllegalStateException(errText)
                }

                if (!isDirectUrl && tracks.isNotEmpty()) {
                    searchResultCache.put(cleanQuery, limit, tracks)
                }

                val ytDlpMillis = parsedAt - startedAt
                val parseMillis = finishedAt - parsedAt
                val totalMillis = finishedAt - startedAt
                _lastDiagnostic.value =
                    "yt-dlp ${ytDlpMillis}ms • parse ${parseMillis}ms • ${tracks.size}/$limit hasil"
                Log.d(
                    TAG,
                    "search complete • total=${totalMillis}ms • yt-dlp=${ytDlpMillis}ms • " +
                        "parse=${parseMillis}ms • results=${tracks.size} • limit=$limit • directUrl=$isDirectUrl"
                )
                Result.success(tracks)
            } catch (cancelled: CancellationException) {
                cancelSearch(processId)
                throw cancelled
            } catch (err: Exception) {
                formatError(err)
                Result.failure(err)
            } finally {
                cancellationHandle.dispose()
            }
        }

    fun cancelSearch(processId: String) {
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }
    }

    fun clearSearchCache() {
        searchResultCache.clear()
    }

    @OptIn(InternalCoroutinesApi::class)
    suspend fun resolveAudioStreamUrl(
        sourceUrl: String,
        quality: AudioQuality,
        forceRefresh: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        val validatedSource = ExternalUrlValidator.validatePublicHttpsUrl(sourceUrl)
            .getOrElse { return@withContext Result.failure(it) }
        val cacheKey = validatedSource + "|" + quality.name
        if (forceRefresh) streamCache.remove(cacheKey)
        streamCache.get(cacheKey)?.let { cachedUrl ->
            return@withContext Result.success(cachedUrl)
        }

        ensureInitialized().getOrElse { return@withContext Result.failure(it) }

        val primaryProcessId = "stream_" + UUID.randomUUID()
        val fallbackProcessId = "stream_fallback_" + UUID.randomUUID()
        val processIds = listOf(primaryProcessId, fallbackProcessId)
        val coroutineContext = currentCoroutineContext()
        val cancellationHandle = coroutineContext.job.invokeOnCompletion(
            onCancelling = true,
            invokeImmediately = true
        ) { cause ->
            if (cause is CancellationException) {
                processIds.forEach { cancelStreamResolution(it) }
            }
        }

        try {
            coroutineContext.ensureActive()
            val primaryUrl = try {
                executeGetUrl(
                    sourceUrl = validatedSource,
                    formatSelector = quality.formatSelector,
                    extractorArgs = null,
                    processId = primaryProcessId
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (cancelled: YoutubeDL.CanceledException) {
                coroutineContext.ensureActive()
                throw cancelled
            } catch (_: Exception) {
                null
            }
            coroutineContext.ensureActive()

            val resolvedUrl = primaryUrl ?: executeGetUrl(
                sourceUrl = validatedSource,
                formatSelector = "bestaudio/best",
                extractorArgs = "youtube:player_client=android_vr,tv,web",
                processId = fallbackProcessId
            )
            coroutineContext.ensureActive()

            val safeStreamUrl = ExternalUrlValidator.validatePublicHttpsUrl(resolvedUrl)
                .getOrElse { throw it }
            streamCache.put(cacheKey, safeStreamUrl)
            Result.success(safeStreamUrl)
        } catch (cancelled: CancellationException) {
            processIds.forEach { cancelStreamResolution(it) }
            throw cancelled
        } catch (err: Exception) {
            formatError(err)
            Result.failure(err)
        } finally {
            cancellationHandle.dispose()
        }
    }

    private fun cancelStreamResolution(processId: String) {
        runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }
    }

    private suspend fun executeGetUrl(
        sourceUrl: String,
        formatSelector: String,
        extractorArgs: String?,
        processId: String
    ): String {
        val request = YoutubeDLRequest(sourceUrl).apply {
            addOption("-f", formatSelector)
            addOption("--get-url")
            addOption("--no-playlist")
            addOption("--no-warnings")
            addOption("--no-update")
            addOption("--socket-timeout", REQUEST_SOCKET_TIMEOUT_SECONDS)
            addOption("--retries", MAX_YTDLP_RETRIES)
            addOption("--extractor-retries", MAX_YTDLP_RETRIES)
            addCommands(listOf("--"))
            if (!extractorArgs.isNullOrBlank()) {
                addOption("--extractor-args", extractorArgs)
            }
        }
        val response = ytDlpProcessSemaphore.withPermit {
            binaryLock.read {
                YoutubeDL.getInstance().execute(request, processId) { _, _, _ -> }
            }
        }
        return response.out
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("https://", ignoreCase = true) }
            ?: error(
                response.err.trim().takeIf { it.isNotEmpty() }?.take(300)
                    ?: "Stream HTTPS audio tidak ditemukan untuk URL ini"
            )
    }

    suspend fun downloadAudio(
        track: Track,
        processId: String,
        onProgress: (Float, Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val downloadDir = DownloadFilePolicy.directory(context)
        if ((!downloadDir.exists() && !downloadDir.mkdirs()) || !downloadDir.isDirectory) {
            return@withContext Result.failure(
                IllegalStateException("Folder download tidak dapat dibuat")
            )
        }

        // Preserve already-downloaded files from the previous filename scheme and allow
        // offline re-download requests to resolve without initializing yt-dlp or network.
        track.localFilePath?.let(::File)?.takeIf {
            DownloadFilePolicy.isManagedFile(context, it) &&
                DownloadFilePolicy.isCompletedAudioFile(it)
        }?.let {
            return@withContext Result.success(it)
        }

        val fileKey = DownloadFilePolicy.trackKey(track.id)
        DownloadFilePolicy.completedFiles(downloadDir, fileKey).firstOrNull()?.let {
            return@withContext Result.success(it)
        }

        ensureInitialized().getOrElse { return@withContext Result.failure(it) }
        val validatedSource = ExternalUrlValidator.validatePublicHttpsUrl(track.sourceUrl)
            .getOrElse { return@withContext Result.failure(it) }

        val outputTemplate = File(downloadDir, fileKey + ".%(ext)s").absolutePath
        try {
            if (ffmpegReady) {
                try {
                    executeDownloadRequest(
                        sourceUrl = validatedSource,
                        outputTemplate = outputTemplate,
                        processId = processId,
                        useFfmpegConvert = true,
                        embedThumbnail = true,
                        onProgress = onProgress
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (cancelled: YoutubeDL.CanceledException) {
                    currentCoroutineContext().ensureActive()
                    throw cancelled
                } catch (_: Exception) {
                    currentCoroutineContext().ensureActive()
                    // Retry without thumbnail embedding, cleaning incomplete output first.
                    DownloadFilePolicy.cleanupTrackFiles(downloadDir, fileKey)
                    executeDownloadRequest(
                        sourceUrl = validatedSource,
                        outputTemplate = outputTemplate,
                        processId = processId,
                        useFfmpegConvert = true,
                        embedThumbnail = false,
                        onProgress = onProgress
                    )
                }
            } else {
                executeDownloadRequest(
                    sourceUrl = validatedSource,
                    outputTemplate = outputTemplate,
                    processId = processId,
                    useFfmpegConvert = false,
                    embedThumbnail = false,
                    onProgress = onProgress
                )
            }

            val completedFile = DownloadFilePolicy.completedFiles(downloadDir, fileKey).firstOrNull()
                ?: error("File audio hasil download tidak valid atau tidak ditemukan")
            Result.success(completedFile)
        } catch (cancelled: CancellationException) {
            DownloadFilePolicy.cleanupTrackFiles(downloadDir, fileKey)
            throw cancelled
        } catch (err: Exception) {
            // Also clean up after native yt-dlp cancellation exceptions.
            DownloadFilePolicy.cleanupTrackFiles(downloadDir, fileKey)
            formatError(err)
            Result.failure(err)
        }
    }

    private suspend fun executeDownloadRequest(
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
            addOption("--max-downloads", 1)
            addOption("--no-warnings")
            addOption("--no-update")
            addOption("--socket-timeout", REQUEST_SOCKET_TIMEOUT_SECONDS)
            addOption("--retries", MAX_YTDLP_RETRIES)
            addOption("--extractor-retries", MAX_YTDLP_RETRIES)
            addOption("-o", outputTemplate)
            addCommands(listOf("--"))
        }

        ytDlpProcessSemaphore.withPermit {
            binaryLock.read {
                YoutubeDL.getInstance().execute(request, processId) { progress: Float, etaInSeconds: Long, _: String ->
                    onProgress(progress.coerceIn(0f, 100f) / 100f, etaInSeconds)
                }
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
            searchResultCache.clear()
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
                addOption("--socket-timeout", REQUEST_SOCKET_TIMEOUT_SECONDS)
                addOption("--retries", MAX_YTDLP_RETRIES)
                addCommands(listOf("--"))
            }
            val response = ytDlpProcessSemaphore.withPermit {
                binaryLock.read {
                    YoutubeDL.getInstance().execute(request)
                }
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
        streamCache.remove(sourceUrl + "|" + quality.name)
    }

    fun clearStreamCache() {
        streamCache.clear()
    }

    companion object {
        private const val TAG = "TuneFlowSearch"
        private const val MAX_SEARCH_QUERY_LENGTH = 2_048
        private const val MAX_SEARCH_RESULTS = 50
        private const val MAX_CONCURRENT_YTDLP_PROCESSES = 2
        private const val REQUEST_SOCKET_TIMEOUT_SECONDS = 15
        private const val MAX_YTDLP_RETRIES = 2
        private const val AUTO_UPDATE_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L
    }
}
