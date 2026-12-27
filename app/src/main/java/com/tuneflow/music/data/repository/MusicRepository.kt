package com.tuneflow.music.data.repository

import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.tuneflow.music.data.local.MusicDao
import com.tuneflow.music.data.local.PlaylistEntity
import com.tuneflow.music.data.local.PlaylistTrackCrossRef
import com.tuneflow.music.data.local.SearchHistoryEntity
import com.tuneflow.music.data.local.SettingsStore
import com.tuneflow.music.data.local.TrackEntity
import com.tuneflow.music.data.ytdlp.YtDlpParser
import com.tuneflow.music.data.ytdlp.YtDlpService
import com.tuneflow.music.model.PlaylistWithTracksUi
import com.tuneflow.music.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class MusicRepository(
    private val dao: MusicDao,
    private val ytDlpService: YtDlpService,
    private val settingsStore: SettingsStore
) {
    val recentTracks: Flow<List<Track>> = dao.observeRecentTracks()
        .map { list -> list.map { it.toDomain() } }

    val likedTracks: Flow<List<Track>> = dao.observeLikedTracks()
        .map { list -> list.map { it.toDomain() } }

    val downloadedTracks: Flow<List<Track>> = dao.observeDownloadedTracks()
        .map { list -> list.map { it.toDomain() }.filter { it.isOfflineAvailable } }

    val playlists: Flow<List<PlaylistWithTracksUi>> = dao.observeAllPlaylistsWithTracks()
        .map { list -> list.map { it.toDomain() } }

    val searchHistory: Flow<List<String>> = dao.observeSearchHistory()
        .map { list -> list.map { it.query } }

    fun observePlaylist(playlistId: Long): Flow<PlaylistWithTracksUi?> =
        dao.observePlaylistWithTracks(playlistId).map { it?.toDomain() }

    suspend fun searchTracks(query: String): Result<List<Track>> {
        val clean = query.trim()
        if (clean.isEmpty()) return Result.success(emptyList())

        val searchStartedAt = SystemClock.elapsedRealtime()
        return ytDlpService.searchTracks(clean).map { tracks ->
            if (tracks.isEmpty()) {
                Log.d(
                    "TuneFlowSearch",
                    "repository complete • total=${SystemClock.elapsedRealtime() - searchStartedAt}ms • results=0"
                )
                return@map emptyList()
            }
            val lookupStartedAt = SystemClock.elapsedRealtime()
            val savedTracks = dao.getTracksByIds(tracks.map { it.id })
            val merged = TrackMetadataMerger.merge(tracks, savedTracks)
            val lookupMillis = SystemClock.elapsedRealtime() - lookupStartedAt
            val totalMillis = SystemClock.elapsedRealtime() - searchStartedAt
            Log.d(
                "TuneFlowSearch",
                "repository complete • total=${totalMillis}ms • local=${lookupMillis}ms • " +
                    "results=${tracks.size} • saved=${savedTracks.size}"
            )
            merged
        }
    }

    suspend fun recordSearchHistory(query: String) = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isNotEmpty() && !YtDlpParser.isDirectUrl(clean)) {
            dao.insertSearchHistory(SearchHistoryEntity(clean))
        }
    }

    suspend fun resolvePlayableUri(
        track: Track,
        forceRefresh: Boolean = false
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val saved = dao.getTrackById(track.id)
        val localPath = saved?.localFilePath ?: track.localFilePath
        if (!forceRefresh && !localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (file.exists() && file.length() > 0L) {
                return@withContext Result.success(Uri.fromFile(file))
            }
        }
        val quality = settingsStore.audioQuality.first()
        ytDlpService.resolveAudioStreamUrl(
            track.sourceUrl,
            quality,
            forceRefresh = forceRefresh
        ).map { Uri.parse(it) }
    }

    suspend fun recordPlay(track: Track) = withContext(Dispatchers.IO) {
        val existing = dao.getTrackById(track.id)
        val now = System.currentTimeMillis()
        if (existing == null) {
            dao.upsertTrack(
                TrackEntity.fromDomain(track).copy(
                    lastPlayedAt = now,
                    playCount = 1
                )
            )
        } else {
            dao.markPlayed(track.id, now)
        }
    }

    suspend fun toggleLike(track: Track): Boolean = withContext(Dispatchers.IO) {
        val existing = dao.getTrackById(track.id)
        val newLiked = !(existing?.isLiked ?: track.isLiked)
        if (existing == null) {
            dao.upsertTrack(TrackEntity.fromDomain(track).copy(isLiked = newLiked))
        } else {
            dao.setLiked(track.id, newLiked)
        }
        newLiked
    }

    suspend fun createPlaylist(name: String, description: String = ""): Long =
        withContext(Dispatchers.IO) {
            dao.insertPlaylist(PlaylistEntity(name = name.trim(), description = description.trim()))
        }

    suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.clearPlaylistRefs(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, track: Track) = withContext(Dispatchers.IO) {
        if (dao.getTrackById(track.id) == null) {
            dao.upsertTrack(TrackEntity.fromDomain(track))
        }
        dao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = playlistId, trackId = track.id))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) =
        withContext(Dispatchers.IO) {
            dao.removeTrackFromPlaylist(playlistId, trackId)
        }

    suspend fun deleteSearchHistoryItem(query: String) = withContext(Dispatchers.IO) {
        dao.deleteSearchHistory(query)
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        dao.clearSearchHistory()
    }
}
