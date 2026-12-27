package com.tuneflow.music

import com.tuneflow.music.data.local.TrackEntity
import com.tuneflow.music.data.repository.TrackMetadataMerger
import com.tuneflow.music.model.Track
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackMetadataMergerTest {
    @Test
    fun `merges local metadata without overwriting remote search fields`() {
        val remote = Track(
            id = "track-1",
            title = "Fresh YouTube title",
            artist = "Fresh channel",
            thumbnailUrl = "https://example.com/new.jpg",
            sourceUrl = "https://www.youtube.com/watch?v=track-1",
            durationSeconds = 220L
        )
        val saved = TrackEntity(
            id = "track-1",
            title = "Old title",
            artist = "Old artist",
            thumbnailUrl = "old.jpg",
            sourceUrl = "old-url",
            durationSeconds = 180L,
            isLiked = true,
            localFilePath = "/offline/track.m4a",
            lastPlayedAt = 1234L,
            playCount = 7
        )

        val result = TrackMetadataMerger.merge(listOf(remote), listOf(saved)).single()

        assertEquals("Fresh YouTube title", result.title)
        assertEquals("Fresh channel", result.artist)
        assertEquals("https://example.com/new.jpg", result.thumbnailUrl)
        assertEquals(220L, result.durationSeconds)
        assertEquals(true, result.isLiked)
        assertEquals("/offline/track.m4a", result.localFilePath)
        assertEquals(1234L, result.lastPlayedAt)
        assertEquals(7, result.playCount)
    }

    @Test
    fun `leaves remote track unchanged when it has no local row`() {
        val remote = Track(
            id = "track-2",
            title = "Remote",
            artist = "Artist",
            thumbnailUrl = "",
            sourceUrl = "https://example.com/audio"
        )

        assertEquals(listOf(remote), TrackMetadataMerger.merge(listOf(remote), emptyList()))
    }
}
