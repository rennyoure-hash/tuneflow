package com.tuneflow.music.model

import java.io.File

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val sourceUrl: String,
    val durationSeconds: Long = 0L,
    val isLiked: Boolean = false,
    val localFilePath: String? = null,
    val lastPlayedAt: Long = 0L,
    val playCount: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
) {
    val isOfflineAvailable: Boolean
        get() = !localFilePath.isNullOrBlank() && File(localFilePath).let { it.isFile && it.length() > 0L }
}

data class Playlist(
    val id: Long,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class PlaylistWithTracksUi(
    val playlist: Playlist,
    val tracks: List<Track>
)

enum class AudioQuality(
    val label: String,
    val subtitle: String,
    val formatSelector: String
) {
    BEST(
        label = "Sangat Tinggi",
        subtitle = "Bitrate audio terbaik (M4A/Opus)",
        formatSelector = "bestaudio[ext=m4a]/bestaudio/best"
    ),
    HIGH(
        label = "Tinggi",
        subtitle = "Hingga ~192 kbps (seimbang)",
        formatSelector = "bestaudio[abr<=192]/bestaudio[ext=m4a]/bestaudio/best"
    ),
    MEDIUM(
        label = "Normal",
        subtitle = "Hingga ~128 kbps (hemat kuota)",
        formatSelector = "bestaudio[abr<=128]/bestaudio/best"
    ),
    LOW(
        label = "Hemat Data",
        subtitle = "Hingga ~70 kbps (jaringan lambat)",
        formatSelector = "bestaudio[abr<=70]/worstaudio/bestaudio/best"
    )
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Mati", null),
    MIN_15("15 menit", 15),
    MIN_30("30 menit", 30),
    MIN_45("45 menit", 45),
    MIN_60("60 menit", 60),
    END_OF_TRACK("Akhir lagu ini", -1)
}

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(
        val progress: Float = 0f,
        val etaSeconds: Long = 0L
    ) : DownloadState

    data class Completed(val filePath: String) : DownloadState
    data class Failed(val message: String) : DownloadState
}

sealed interface EngineInitState {
    data object Initializing : EngineInitState
    data class Ready(val version: String) : EngineInitState
    data class Error(val message: String) : EngineInitState
}

data class BrowseCategory(
    val title: String,
    val query: String,
    val colorStartHex: Long,
    val colorEndHex: Long
)

object DefaultCategories {
    val items = listOf(
        BrowseCategory("Indo Hits", "lagu indonesia hits terbaru", 0xFFE13300, 0xFF8C1D00),
        BrowseCategory("Pop", "pop music top hits", 0xFF148A08, 0xFF0A4D04),
        BrowseCategory("Lo-Fi Chill", "lofi hip hop beats study", 0xFF503750, 0xFF281928),
        BrowseCategory("Indie", "indie music chill mix", 0xFF0D73EC, 0xFF063D7D),
        BrowseCategory("Acoustic", "acoustic cover songs", 0xFF8D67AB, 0xFF4C3361),
        BrowseCategory("Hip-Hop", "hip hop rap hits", 0xFFBA5D07, 0xFF663102),
        BrowseCategory("Rock", "rock classics hits", 0xFFE8115B, 0xFF7D062F),
        BrowseCategory("EDM & Dance", "electronic dance music mix", 0xFF1E3264, 0xFF0F1936),
        BrowseCategory("Jazz & Soul", "smooth jazz chill", 0xFF477D95, 0xFF234250),
        BrowseCategory("K-Pop", "kpop top songs", 0xFFD84000, 0xFF752200)
    )
}
