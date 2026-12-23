package com.tuneflow.music.ui.screens.home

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tuneflow.music.model.BrowseCategory
import com.tuneflow.music.model.DefaultCategories
import com.tuneflow.music.model.EngineInitState
import com.tuneflow.music.model.Track
import com.tuneflow.music.ui.theme.SpotifyBlack
import com.tuneflow.music.ui.theme.SpotifyElevated
import com.tuneflow.music.ui.theme.SpotifyGray
import com.tuneflow.music.ui.theme.SpotifyGreen
import com.tuneflow.music.ui.theme.SpotifySurface
import com.tuneflow.music.ui.theme.SpotifyWhite
import com.tuneflow.music.ui.theme.rememberDominantColor
import java.util.Calendar

private enum class HomeFilter(val label: String) {
    ALL("Semua"),
    MUSIC("Musik"),
    OFFLINE("Offline")
}

@Composable
fun HomeScreen(
    recentTracks: List<Track>,
    likedTracks: List<Track>,
    downloadedTracks: List<Track>,
    currentTrack: Track?,
    engineState: EngineInitState,
    onPlayTrack: (Track, List<Track>, String) -> Unit,
    onCategoryClick: (BrowseCategory) -> Unit,
    onNavigateToSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    bottomPadding: PaddingValues
) {
    var selectedFilter by remember { mutableStateOf(HomeFilter.ALL) }
    val headerAccent = rememberDominantColor(
        imageUrl = recentTracks.firstOrNull()?.thumbnailUrl ?: currentTrack?.thumbnailUrl,
        fallback = Color(0xFF32165F)
    )

    val quickPickSource = when (selectedFilter) {
        HomeFilter.OFFLINE -> downloadedTracks
        HomeFilter.ALL, HomeFilter.MUSIC -> (recentTracks + likedTracks).distinctBy { it.id }
    }
    val quickPicks = quickPickSource.take(6)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyBlack),
        contentPadding = PaddingValues(
            top = 0.dp,
            bottom = bottomPadding.calculateBottomPadding() + 24.dp
        )
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(headerAccent.copy(alpha = 0.72f), SpotifyBlack)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = timeGreeting(),
                                style = MaterialTheme.typography.headlineMedium
                            )
                            val engineLabel = when (engineState) {
                                is EngineInitState.Initializing -> "Menyiapkan engine yt-dlp..."
                                is EngineInitState.Ready -> "Bebas iklan • yt-dlp ${engineState.version}"
                                is EngineInitState.Error -> "Engine offline • Cek Pengaturan"
                            }
                            Text(
                                text = engineLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = SpotifyGray
                                )
                            )
                        }

                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Pengaturan",
                                tint = SpotifyWhite
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeFilter.entries.forEach { filter ->
                            val selected = selectedFilter == filter
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(if (selected) SpotifyGreen else SpotifyElevated)
                                    .clickable { selectedFilter = filter }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (selected) SpotifyBlack else SpotifyWhite,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        if (quickPicks.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickPicks.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { track ->
                                QuickPickCard(
                                    track = track,
                                    isActive = currentTrack?.id == track.id,
                                    onClick = { onPlayTrack(track, quickPickSource, "Pilihan Cepat") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else {
            item {
                EmptyHomeWelcomeCard(
                    onNavigateToSearch = onNavigateToSearch,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        if (recentTracks.isNotEmpty() && selectedFilter != HomeFilter.OFFLINE) {
            item {
                CarouselSection(
                    title = "Baru Diputar",
                    tracks = recentTracks,
                    currentTrack = currentTrack,
                    onPlayTrack = { track -> onPlayTrack(track, recentTracks, "Baru Diputar") },
                    onMoreClick = onTrackMoreClick
                )
            }
        }

        if (likedTracks.isNotEmpty() && selectedFilter != HomeFilter.OFFLINE) {
            item {
                CarouselSection(
                    title = "Lagu Favoritmu",
                    tracks = likedTracks,
                    currentTrack = currentTrack,
                    onPlayTrack = { track -> onPlayTrack(track, likedTracks, "Lagu Favorit") },
                    onMoreClick = onTrackMoreClick
                )
            }
        }

        if (downloadedTracks.isNotEmpty()) {
            item {
                CarouselSection(
                    title = "Tersimpan Offline",
                    tracks = downloadedTracks,
                    currentTrack = currentTrack,
                    onPlayTrack = { track -> onPlayTrack(track, downloadedTracks, "Download Offline") },
                    onMoreClick = onTrackMoreClick
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
            ) {
                Text(
                    text = "Jelajahi Mood & Genre",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(DefaultCategories.items, key = { it.title }) { category ->
                        Box(
                            modifier = Modifier
                                .size(width = 148.dp, height = 96.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(category.colorStartHex),
                                            Color(category.colorEndHex)
                                        )
                                    )
                                )
                                .clickable { onCategoryClick(category) }
                                .padding(12.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Text(
                                text = category.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = SpotifyWhite
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickPickCard(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(SpotifyElevated)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(SpotifySurface),
            contentAlignment = Alignment.Center
        ) {
            if (track.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = SpotifyGray
                )
            }
        }
        Text(
            text = track.title,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (isActive) SpotifyGreen else SpotifyWhite,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )
    }
}

@Composable
private fun CarouselSection(
    title: String,
    tracks: List<Track>,
    currentTrack: Track?,
    onPlayTrack: (Track) -> Unit,
    onMoreClick: (Track) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 22.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(tracks, key = { it.id }) { track ->
                val isCurrent = currentTrack?.id == track.id
                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .clickable { onPlayTrack(track) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(142.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SpotifyElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (track.thumbnailUrl.isNotBlank()) {
                            AsyncImage(
                                model = track.thumbnailUrl,
                                contentDescription = track.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = SpotifyGray,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = if (isCurrent) SpotifyGreen else SpotifyWhite,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHomeWelcomeCard(
    onNavigateToSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SpotifySurface)
            .padding(20.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(SpotifyGreen.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.GraphicEq,
                contentDescription = null,
                tint = SpotifyGreen
            )
        }
        Text(
            text = "Mulai Dengarkan Musik Bebas Iklan",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "Cari judul lagu apa saja atau tempel link video/musik langsung lewat tab Cari untuk streaming dan simpan offline.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = onNavigateToSearch,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = SpotifyGreen,
                contentColor = SpotifyBlack
            )
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Cari Lagu Sekarang", fontWeight = FontWeight.Bold)
        }
    }
}

private fun timeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 4..10 -> "Selamat Pagi"
        in 11..14 -> "Selamat Siang"
        in 15..17 -> "Selamat Sore"
        else -> "Selamat Malam"
    }
}
