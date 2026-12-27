package com.tuneflow.music.data.ytdlp

import com.tuneflow.music.model.Track
import java.util.Locale

/**
 * Small in-memory LRU cache for yt-dlp search results.
 *
 * Only remote Track metadata is cached. Local liked/downloaded/play state is merged by
 * MusicRepository on every read, so cached results never freeze user-owned metadata.
 */
internal class SearchResultCache(
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private data class Entry(
        val tracks: List<Track>,
        val cachedAtMillis: Long
    )

    private val entries = LinkedHashMap<String, Entry>(16, 0.75f, true)

    init {
        require(ttlMillis > 0L) { "ttlMillis must be positive" }
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    @Synchronized
    fun get(query: String, limit: Int): List<Track>? {
        val key = cacheKey(query, limit)
        val entry = entries[key] ?: return null
        if (clock() - entry.cachedAtMillis >= ttlMillis) {
            entries.remove(key)
            return null
        }
        return entry.tracks.toList()
    }

    @Synchronized
    fun put(query: String, limit: Int, tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val key = cacheKey(query, limit)
        entries[key] = Entry(tracks.toList(), clock())
        while (entries.size > maxEntries) {
            val eldestKey = entries.entries.iterator().next().key
            entries.remove(eldestKey)
        }
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    private fun cacheKey(query: String, limit: Int): String {
        val normalized = query.trim()
            .replace(WHITESPACE_REGEX, " ")
            .lowercase(Locale.ROOT)
        return "$limit:$normalized"
    }

    companion object {
        const val DEFAULT_TTL_MILLIS = 3 * 60 * 1000L
        const val DEFAULT_MAX_ENTRIES = 24
        private val WHITESPACE_REGEX = Regex("\\s+")
    }
}
