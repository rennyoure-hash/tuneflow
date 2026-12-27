package com.tuneflow.music

import com.tuneflow.music.data.ytdlp.StreamUrlCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUrlCacheTest {

    @Test
    fun `expires entries using monotonic clock`() {
        var now = 100L
        val cache = StreamUrlCache(ttlMillis = 50L, maxEntries = 4, clock = { now })
        cache.put("track-a", "https://cdn.example/a")
        assertEquals("https://cdn.example/a", cache.get("track-a"))
        now = 150L
        assertNull(cache.get("track-a"))
    }

    @Test
    fun `evicts least recently used entries when bounded size is reached`() {
        var now = 0L
        val cache = StreamUrlCache(ttlMillis = 1_000L, maxEntries = 2, clock = { now++ })
        cache.put("a", "url-a")
        cache.put("b", "url-b")
        assertEquals("url-a", cache.get("a")) // Promote a to most recently used.
        cache.put("c", "url-c")
        assertEquals(2, cache.size())
        assertEquals("url-a", cache.get("a"))
        assertNull(cache.get("b"))
        assertTrue(cache.get("c") != null)
    }
}
