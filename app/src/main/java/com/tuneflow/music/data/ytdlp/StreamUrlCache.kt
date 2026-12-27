package com.tuneflow.music.data.ytdlp

/**
 * Bounded access-ordered cache for signed stream URLs.
 * Uses a monotonic clock supplied by the caller so wall-clock changes do not affect expiry.
 */
internal class StreamUrlCache(
    private val ttlMillis: Long = DEFAULT_TTL_MILLIS,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val clock: () -> Long
) {
    private data class Entry(val value: String, val cachedAt: Long)

    private val entries = LinkedHashMap<String, Entry>(16, 0.75f, true)

    init {
        require(ttlMillis > 0L)
        require(maxEntries > 0)
    }

    @Synchronized
    fun get(key: String): String? {
        val entry = entries[key] ?: return null
        if (clock() - entry.cachedAt >= ttlMillis) {
            entries.remove(key)
            return null
        }
        return entry.value
    }

    @Synchronized
    fun put(key: String, value: String) {
        entries[key] = Entry(value, clock())
        while (entries.size > maxEntries) {
            val eldestKey = entries.entries.iterator().next().key
            entries.remove(eldestKey)
        }
    }

    @Synchronized
    fun remove(key: String) {
        entries.remove(key)
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    internal fun size(): Int = entries.size

    companion object {
        const val DEFAULT_TTL_MILLIS = 3L * 60L * 60L * 1000L
        const val DEFAULT_MAX_ENTRIES = 64
    }
}
