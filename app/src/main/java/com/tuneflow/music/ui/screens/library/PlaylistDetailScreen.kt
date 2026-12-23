package com.tuneflow.music.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tuneflow.music.model.DownloadState
import com.tuneflow.music.model.Track
import com.tuneflow.music.ui.components.TrackRow
import com.tuneflow.music.ui.theme.SpotifyBlack
import com.tuneflow.music.ui.theme.SpotifyElevated
import com.tuneflow.music.ui.theme.SpotifyGray
import com.tuneflow.music.ui.theme.SpotifyGreen
import com.tuneflow.music.ui.theme.SpotifyWhite
import com.tuneflow.music.ui.theme.rememberDominantColor

enum class CollectionMode {
    LIKED,
    DOWNLOADS,
    CUSTOM
}

@Composable
fun PlaylistDetailScreen(
    title: String,
    subtitle: String,
    mode: CollectionMode,
    tracks: List<Track>,
    currentTrack: Track?,
    downloadStates: Map<String, DownloadState>,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>, String) -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    bottomPadding: PaddingValues
) {
    val coverUrl = tracks.firstOrNull()?.thumbnailUrl
    val fallbackAccent = when (mode) {
        CollectionMode.LIKED -> Color(0xFF450AF5)
        CollectionMode.DOWNLOADS -> Color(0xFF006450)
        CollectionMode.CUSTOM -> Color(0xFF2E2E2E)
    }
    val headerColor = rememberDominantColor(coverUrl, fallback = fallbackAccent)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyBlack),
        contentPadding = PaddingValues(
            bottom = bottomPadding.calculateBottomPadding() + 24.dp
        )
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(headerColor, SpotifyBlack)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali",
                        tint = SpotifyWhite
                    )
                }

                Box(
                    modifier = Modifier
                        .size(190.dp)
                        .align(Alignment.CenterHorizontally)
                        .shadow(16.dp, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            when (mode) {
                                CollectionMode.LIKED -> Brush.linearGradient(
                                    listOf(Color(0xFF450AF5), Color(0xFFC4EFD9))
                                )
                                CollectionMode.DOWNLOADS -> Brush.linearGradient(
                                    listOf(Color(0xFF006450), Color(0xFF8B3DFF))
                                )
                                CollectionMode.CUSTOM -> Brush.linearGradient(
                                    listOf(SpotifyElevated, SpotifyElevated)
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (mode == CollectionMode.CUSTOM && !coverUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = coverUrl,
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val icon = when (mode) {
                            CollectionMode.LIKED -> Icons.Filled.Favorite
                            CollectionMode.DOWNLOADS -> Icons.Filled.DownloadDone
                            CollectionMode.CUSTOM -> Icons.Filled.LibraryMusic
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = SpotifyWhite,
                            modifier = Modifier.size(68.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$subtitle • ${tracks.size} lagu",
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(
                        onClick = onShufflePlay,
                        enabled = tracks.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Putar acak",
                            tint = if (tracks.isNotEmpty()) SpotifyGreen else SpotifyGray,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(if (tracks.isNotEmpty()) SpotifyGreen else SpotifyElevated)
                            .clickable(enabled = tracks.isNotEmpty(), onClick = onPlayAll),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Putar semua",
                            tint = SpotifyBlack,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            item {
                Text(
                    text = "Belum ada lagu di koleksi ini.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            items(tracks, key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    isCurrentTrack = currentTrack?.id == track.id,
                    downloadState = downloadStates[track.id] ?: DownloadState.Idle,
                    onClick = { onPlayTrack(track, tracks, title) },
                    onMoreClick = { onTrackMoreClick(track) }
                )
            }
        }
    }
}
