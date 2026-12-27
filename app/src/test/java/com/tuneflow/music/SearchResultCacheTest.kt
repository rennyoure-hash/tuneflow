package com.tuneflow.music

import com.tuneflow.music.data.ytdlp.SearchResultCache
import com.tuneflow.music.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class SearchResultCacheTest {
    private fun track(id: String) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        thumbnailUrl = "",
        sourceUrl = "https://www.youtube.com/watch?v=$id"
    )

    @Test
    fun `cache normalizes query and returns same results for same limit`() {
        var now = 1_000L
        val cache = SearchResultCache(ttlMillis = 10_000L, clock = { now })
        cache.put("  LoFi   Beats ", 15, listOf(track("one"), track("two")))

        assertEquals(listOf("one", "two"), cache.get("lofi beats", 15)?.map { it.id })
        assertNull(cache.get("lofi beats", 10))
        now += 1_000L
        assertEquals(listOf("one", "two"), cache.get("LOFI BEATS", 15)?.map { it.id })
    }

    @Test
    fun `cache expires entries after ttl`() {
        var now = 5_000L
        val cache = SearchResultCache(ttlMillis = 100L, clock = { now })
        cache.put("ambient", 15, listOf(track("one")))

        assertNotNull(cache.get("ambient", 15))
        now += 100L
        assertNull(cache.get("ambient", 15))
    }

    @Test
    fun `cache evicts least recently used entries when capacity is exceeded`() {
        val cache = SearchResultCache(ttlMillis = 10_000L, maxEntries = 2)
        cache.put("one", 15, listOf(track("1")))
        cache.put("two", 15, listOf(track("2")))
        cache.get("one", 15)
        cache.put("three", 15, listOf(track("3")))

        assertNotNull(cache.get("one", 15))
        assertNull(cache.get("two", 15))
        assertNotNull(cache.get("three", 15))
    }
}
