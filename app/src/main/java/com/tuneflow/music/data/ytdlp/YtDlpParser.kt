package com.tuneflow.music.data.ytdlp

import com.tuneflow.music.data.security.ExternalUrlValidator
import com.tuneflow.music.model.Track
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.math.roundToLong

object YtDlpParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val youtubeIdRegex = Regex("^[a-zA-Z0-9_-]{11}$")

    fun isDirectUrl(input: String): Boolean {
        val trimmed = input.trim()
        return trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    fun parseFlatPlaylistJson(jsonString: String): List<Track> {
        return runCatching { parseFlatPlaylistJsonOrThrow(jsonString) }
            .getOrElse { emptyList() }
    }

    fun parseFlatPlaylistJsonOrThrow(jsonString: String): List<Track> {
        // Avoid trim() + substring() allocations for the common clean-JSON response.
        // yt-dlp can still emit diagnostics around the JSON, so isolate the JSON object
        // only when there is actually non-JSON content around it.
        val start = jsonString.indexOf('{')
        val end = jsonString.lastIndexOf('}')
        if (start < 0 || end <= start) {
            throw SerializationException("No JSON object found in yt-dlp output")
        }

        val jsonSlice = if (start == 0 && end == jsonString.lastIndex) {
            jsonString
        } else {
            jsonString.substring(start, end + 1)
        }
        val root = json.parseToJsonElement(jsonSlice).jsonObject
        val entriesElement = root["entries"]
        return if (entriesElement is JsonArray) {
            entriesElement.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val liveStatus = obj.stringOrNull("live_status")
                if (liveStatus == "is_live" || liveStatus == "is_upcoming") {
                    return@mapNotNull null
                }
                parseTrackObject(obj)
            }.distinctBy { it.id }
        } else {
            listOfNotNull(parseTrackObject(root))
        }
    }

    private fun parseTrackObject(obj: JsonObject): Track? {
        val title = obj.stringOrNull("title")?.takeIf { it.isNotBlank() } ?: return null
        if (title == "[Deleted video]" || title == "[Private video]") return null

        val rawUrl = obj.stringOrNull("webpage_url")
            ?: obj.stringOrNull("url")
            ?: obj.stringOrNull("original_url")
        val rawId = obj.stringOrNull("id")
            ?: rawUrl?.hashCode()?.toString()
            ?: return null

        val sourceUrl = buildSourceUrl(rawId = rawId, rawUrl = rawUrl)
        val artist = obj.stringOrNull("artist")
            ?: obj.stringOrNull("uploader")
            ?: obj.stringOrNull("channel")
            ?: obj.stringOrNull("creator")
            ?: "Unknown Artist"

        val durationSeconds = obj.durationSecondsOrZero()
        val thumbnailUrl = extractBestThumbnail(obj, rawId)

        return Track(
            id = rawId,
            title = title,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            sourceUrl = sourceUrl,
            durationSeconds = durationSeconds
        )
    }

    private fun buildSourceUrl(rawId: String, rawUrl: String?): String {
        // yt-dlp metadata is untrusted: only retain syntactically valid HTTPS URLs.
        val validatedUrl = rawUrl
            ?.let { ExternalUrlValidator.validateHttpsUrlSyntax(it).getOrNull() }
        if (validatedUrl != null) return validatedUrl

        // For YouTube IDs, construct a canonical URL instead of forwarding arbitrary text.
        return if (youtubeIdRegex.matches(rawId)) {
            "https://www.youtube.com/watch?v=$rawId"
        } else {
            ""
        }
    }

    private fun extractBestThumbnail(obj: JsonObject, rawId: String): String {
        // Thumbnail metadata is remote input too. Never expose arbitrary HTTP, file,
        // credential-bearing, IP-literal or malformed URLs to the image loader.
        val direct = obj.stringOrNull("thumbnail")
            ?.let { ExternalUrlValidator.validateHttpsUrlSyntax(it).getOrNull() }
        if (direct != null) return direct

        val thumbnails = obj["thumbnails"] as? JsonArray
        val bestSafeThumbnail = thumbnails
            ?.mapNotNull { it as? JsonObject }
            ?.mapNotNull { thumbnail ->
                thumbnail.stringOrNull("url")
                    ?.let { ExternalUrlValidator.validateHttpsUrlSyntax(it).getOrNull() }
            }
            ?.lastOrNull()
        if (bestSafeThumbnail != null) return bestSafeThumbnail

        return if (youtubeIdRegex.matches(rawId)) {
            "https://i.ytimg.com/vi/$rawId/hqdefault.jpg"
        } else {
            ""
        }
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JsonObject.durationSecondsOrZero(): Long {
        val primitive = this["duration"]?.jsonPrimitive ?: return 0L
        return primitive.longOrNull
            ?: primitive.doubleOrNull?.roundToLong()
            ?: 0L
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "0:00"
        val hrs = seconds / 3600
        val mins = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hrs > 0) {
            "%d:%02d:%02d".format(hrs, mins, secs)
        } else {
            "%d:%02d".format(mins, secs)
        }
    }

    fun formatMillis(millis: Long): String {
        return formatDuration((millis / 1000L).coerceAtLeast(0L))
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> "%.2f GB".format(gb)
            mb >= 1.0 -> "%.1f MB".format(mb)
            else -> "%.0f KB".format(kb.coerceAtLeast(1.0))
        }
    }
}
