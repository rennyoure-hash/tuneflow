package com.tuneflow.music

import com.tuneflow.music.data.ytdlp.YtDlpParser
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpParserTest {

    @Test
    fun `isDirectUrl detects http and https urls`() {
        assertTrue(YtDlpParser.isDirectUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(YtDlpParser.isDirectUrl("  http://example.com/audio  "))
        assertFalse(YtDlpParser.isDirectUrl("lofi hip hop radio"))
        assertFalse(YtDlpParser.isDirectUrl(""))
    }

    @Test
    fun `parseFlatPlaylistJson parses entries and skips deleted videos`() {
        val sampleJson = """
            {
              "id": "ytsearch2:lofi",
              "entries": [
                {
                  "id": "jfKfPfyJRdk",
                  "title": "lofi hip hop radio - beats to relax/study to",
                  "uploader": "Lofi Girl",
                  "duration": 3600.0,
                  "thumbnails": [
                    {"url": "https://i.ytimg.com/vi/jfKfPfyJRdk/default.jpg"},
                    {"url": "https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg"}
                  ]
                },
                {
                  "id": "deleted1234",
                  "title": "[Deleted video]"
                },
                {
                  "id": "5qap5aO4i9A",
                  "title": "Chill Beats",
                  "channel": "Chillhop",
                  "duration": 215
                }
              ]
            }
        """.trimIndent()

        val tracks = YtDlpParser.parseFlatPlaylistJson(sampleJson)
        assertEquals(2, tracks.size)

        val first = tracks[0]
        assertEquals("jfKfPfyJRdk", first.id)
        assertEquals("Lofi Girl", first.artist)
        assertEquals(3600L, first.durationSeconds)
        assertEquals("https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg", first.thumbnailUrl)
        assertEquals("https://www.youtube.com/watch?v=jfKfPfyJRdk", first.sourceUrl)

        val second = tracks[1]
        assertEquals("5qap5aO4i9A", second.id)
        assertEquals("Chillhop", second.artist)
        assertEquals(215L, second.durationSeconds)
        assertEquals("https://i.ytimg.com/vi/5qap5aO4i9A/hqdefault.jpg", second.thumbnailUrl)
    }

    @Test
    fun `parseFlatPlaylistJson parses single video object and ignores malformed json`() {
        val singleJson = """
            {
              "id": "abc123def45",
              "title": "Acoustic Session",
              "artist": "Indie Artist",
              "duration": 185,
              "webpage_url": "https://example.org/track/1",
              "thumbnail": "https://example.org/thumb.jpg"
            }
        """.trimIndent()

        val tracks = YtDlpParser.parseFlatPlaylistJson(singleJson)
        assertEquals(1, tracks.size)
        assertEquals("Acoustic Session", tracks[0].title)
        assertEquals("https://example.org/track/1", tracks[0].sourceUrl)
        assertEquals("https://example.org/thumb.jpg", tracks[0].thumbnailUrl)

        assertTrue(YtDlpParser.parseFlatPlaylistJson("not valid json").isEmpty())
        assertTrue(YtDlpParser.parseFlatPlaylistJson("").isEmpty())
    }

    @Test
    fun `parser rejects argument-like and non-HTTPS extractor source URLs`() {
        val payload = """{"id":"not-youtube-id","title":"Unsafe source","webpage_url":"--exec=touch /tmp/pwned"}"""
        val tracks = YtDlpParser.parseFlatPlaylistJson(payload)
        assertEquals(1, tracks.size)
        assertEquals("", tracks.single().sourceUrl)
    }

    @Test
    fun `yt dlp request terminator keeps option-like input in the URL position`() {
        val optionLikeInput = "--exec=touch /tmp/tuneflow-should-not-run"
        val command = com.yausername.youtubedl_android.YoutubeDLRequest(optionLikeInput)
            .apply { addCommands(listOf("--")) }
            .buildCommand()

        assertEquals(listOf("--", optionLikeInput), command.takeLast(2))
    }

    @Test
    fun `parser rejects untrusted thumbnail URLs`() {
        val payload = """
            {
              "id": "unsafe-track",
              "title": "Untrusted thumbnail",
              "webpage_url": "https://example.com/track",
              "thumbnail": "file:///data/data/com.example.secret"
            }
        """.trimIndent()

        val tracks = YtDlpParser.parseFlatPlaylistJson(payload)
        assertEquals(1, tracks.size)
        assertEquals("", tracks.single().thumbnailUrl)
    }

    @Test
    fun `strict parser surfaces malformed JSON for engine diagnostics`() {
        assertThrows(SerializationException::class.java) {
            YtDlpParser.parseFlatPlaylistJsonOrThrow("""{"entries":[{"id":""")
        }
    }

    @Test
    fun `parseFlatPlaylistJson strips surrounding warnings skips live entries and deduplicates`() {
        val noisyJson = """
            WARNING: some deprecation warning
            {
              "id": "ytsearch4:lofi",
              "entries": [
                {
                  "id": "live1234567",
                  "title": "Lofi Radio Live",
                  "live_status": "is_live",
                  "uploader": "Lofi Girl"
                },
                {
                  "id": "soon1234567",
                  "title": "Upcoming Premiere",
                  "live_status": "is_upcoming",
                  "uploader": "Channel"
                },
                {
                  "id": "waslive1234",
                  "title": "Recorded Session",
                  "live_status": "was_live",
                  "uploader": "Chillhop",
                  "duration": 1800
                },
                {
                  "id": "waslive1234",
                  "title": "Recorded Session Duplicate",
                  "live_status": "was_live",
                  "uploader": "Chillhop",
                  "duration": 1800
                }
              ]
            }
            trailing diagnostic line
        """.trimIndent()

        val tracks = YtDlpParser.parseFlatPlaylistJson(noisyJson)
        assertEquals(1, tracks.size)
        assertEquals("waslive1234", tracks[0].id)
        assertEquals("Recorded Session", tracks[0].title)
    }

    @Test
    fun `clean and noisy JSON preserve the same parsed results`() {
        val clean = """{"entries":[{"id":"abcdefghijk","title":"Track","duration":123}]}"""
        val noisy = "diagnostic\n$clean\ntrailing diagnostic"
        val cleanTracks = YtDlpParser.parseFlatPlaylistJson(clean)
            .map { it.copy(addedAt = 0L) }
        val noisyTracks = YtDlpParser.parseFlatPlaylistJson(noisy)
            .map { it.copy(addedAt = 0L) }
        assertEquals(cleanTracks, noisyTracks)
    }

    @Test
    fun `formatDuration and formatFileSize format accurately`() {
        assertEquals("0:00", YtDlpParser.formatDuration(0))
        assertEquals("3:05", YtDlpParser.formatDuration(185))
        assertEquals("1:02:03", YtDlpParser.formatDuration(3723))
        assertEquals("0 MB", YtDlpParser.formatFileSize(0))
        assertEquals("1.5 MB", YtDlpParser.formatFileSize(1_572_864))
    }
}
