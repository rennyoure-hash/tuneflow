package com.tuneflow.music.data.repository

import com.tuneflow.music.data.local.TrackEntity
import com.tuneflow.music.model.Track

internal object TrackMetadataMerger {
    fun merge(tracks: List<Track>, savedTracks: List<TrackEntity>): List<Track> {
        if (tracks.isEmpty() || savedTracks.isEmpty()) return tracks
        val savedById = savedTracks.associateBy { it.id }
        return tracks.map { track ->
            val saved = savedById[track.id] ?: return@map track
            track.copy(
                isLiked = saved.isLiked,
                localFilePath = saved.localFilePath,
                lastPlayedAt = saved.lastPlayedAt,
                playCount = saved.playCount
            )
        }
    }
}
