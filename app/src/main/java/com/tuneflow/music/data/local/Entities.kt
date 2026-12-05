package com.tuneflow.music.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.tuneflow.music.model.Playlist
import com.tuneflow.music.model.PlaylistWithTracksUi
import com.tuneflow.music.model.Track

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val sourceUrl: String,
    val durationSeconds: Long,
    val isLiked: Boolean = false,
    val localFilePath: String? = null,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        sourceUrl = sourceUrl,
        durationSeconds = durationSeconds,
        isLiked = isLiked,
        localFilePath = localFilePath,
        lastPlayedAt = lastPlayedAt,
        playCount = playCount,
        addedAt = addedAt
    )

    companion object {
        fun fromDomain(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            thumbnailUrl = track.thumbnailUrl,
            sourceUrl = track.sourceUrl,
            durationSeconds = track.durationSeconds,
            isLiked = track.isLiked,
            localFilePath = track.localFilePath,
            lastPlayedAt = track.lastPlayedAt,
            playCount = track.playCount,
            addedAt = track.addedAt
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): Playlist = Playlist(
        id = id,
        name = name,
        description = description,
        createdAt = createdAt
    )
}

@Entity(
    tableName = "playlist_track_cross_ref",
    primaryKeys = ["playlistId", "trackId"],
    indices = [Index(value = ["trackId"])]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithTracks(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistTrackCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "trackId"
        )
    )
    val tracks: List<TrackEntity>
) {
    fun toDomain(): PlaylistWithTracksUi = PlaylistWithTracksUi(
        playlist = playlist.toDomain(),
        tracks = tracks.map { it.toDomain() }
    )
}

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis()
)
