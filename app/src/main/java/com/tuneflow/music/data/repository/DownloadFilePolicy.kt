package com.tuneflow.music.data.repository

import android.content.Context
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * All offline audio is owned by TuneFlow's private files/downloads directory.
 * Hash-based names avoid collisions when different source IDs sanitize to the same filename.
 */
internal object DownloadFilePolicy {

    private const val MIN_AUDIO_BYTES = 512L
    private val allowedExtensions = setOf("m4a", "mp3", "opus", "webm", "aac", "ogg", "oga", "mka", "flac", "wav")

    fun trackKey(trackId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(trackId.toByteArray(Charsets.UTF_8))
        return digest.take(16).joinToString("") {
            "%02x".format(Locale.ROOT, it.toInt() and 0xFF)
        }
    }

    fun directory(context: Context): File =
        File(context.filesDir, "downloads").canonicalFile

    fun isManagedFile(context: Context, file: File): Boolean {
        return runCatching {
            val root = directory(context)
            val target = file.canonicalFile
            target.parentFile == root && target.isFile
        }.getOrDefault(false)
    }

    fun deleteManagedFile(context: Context, path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val target = runCatching { File(path) }.getOrNull() ?: return false
        return isManagedFile(context, target) &&
            runCatching { target.canonicalFile.delete() }.getOrDefault(false)
    }

    fun isCompletedAudioFile(file: File): Boolean {
        return file.isFile &&
            file.length() >= MIN_AUDIO_BYTES &&
            file.extension.lowercase(Locale.ROOT) in allowedExtensions
    }

    fun completedFiles(directory: File, trackKey: String): List<File> {
        val prefix = "$trackKey."
        return directory.listFiles()
            ?.filter { it.name.startsWith(prefix) && isCompletedAudioFile(it) }
            .orEmpty()
            .sortedByDescending { it.extension.equals("m4a", ignoreCase = true) }
    }

    fun cleanupTrackFiles(directory: File, trackKey: String) {
        val prefix = "$trackKey."
        directory.listFiles()
            ?.filter { it.name.startsWith(prefix) }
            ?.forEach { runCatching { it.delete() } }
    }
}
