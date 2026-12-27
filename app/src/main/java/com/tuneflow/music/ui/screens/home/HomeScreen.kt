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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tuneflow.music.model.BrowseCategory
import com.tuneflow.music.model.DefaultCategories
import com.tuneflow.music.model.EngineInitState
import com.tuneflow.music.model.Track
import com.tuneflow.music.ui.theme.SpotifyBlack
import com.tuneflow.music.ui.theme.SpotifyElevated
import com.tuneflow.music.ui.theme.SpotifyGray
import com.tuneflow.music.ui.theme.SpotifyGreen
import com.tuneflow.music.ui.theme.SpotifyGreenBright
import com.tuneflow.music.ui.theme.SpotifySurface
import com.tuneflow.music.ui.theme.SpotifyWhite
import java.util.Calendar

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
    val featuredTrack = recentTracks.firstOrNull()
        ?: currentTrack
        ?: likedTracks.firstOrNull()
        ?: downloadedTracks.firstOrNull()
    val moodTracks = (recentTracks + likedTracks + downloadedTracks)
        .distinctBy { it.id }
        .take(4)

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
                    .background(SpotifyBlack)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(top = 10.dp, bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(SpotifyGreen),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = null,
                            tint = SpotifyBlack,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "TuneFlow",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = SpotifyWhite
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Pengaturan",
                            tint = SpotifyWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = timeGreeting(),
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Temukan lagu untuk menemani harimu",
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SpotifyElevated)
                        .clickable(onClick = onNavigateToSearch)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = SpotifyWhite,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(modifier = Modifier.width(11.dp))
                    Text(
                        text = "Cari lagu, artis, album",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = SpotifyGray,
                            fontWeight = FontWeight.Normal
                        )
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = SpotifyGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                FeaturedBanner(
                    track = featuredTrack,
                    onClick = onNavigateToSearch
                )

                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = "Made for your mood",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (moodTracks.isNotEmpty()) {
                    moodTracks.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            pair.forEach { track ->
                                QuickPickCard(
                                    track = track,
                                    isActive = currentTrack?.id == track.id,
                                    onClick = {
                                        onPlayTrack(track, moodTracks, "Pilihan Mood")
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(9.dp))
                    }
                } else {
                    Text(
                        text = "Cari lagu pertama kamu untuk mulai mengisi beranda.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        if (recentTracks.isNotEmpty()) {
            item {
                CarouselSection(
                    title = "Recently played",
                    tracks = recentTracks,
                    currentTrack = currentTrack,
                    onPlayTrack = { track ->
                        onPlayTrack(track, recentTracks, "Baru Diputar")
                    },
                    onMoreClick = onTrackMoreClick
                )
            }
        }

        if (likedTracks.isNotEmpty()) {
            item {
                CarouselSection(
                    title = "Lagu favorit",
                    tracks = likedTracks,
                    currentTrack = currentTrack,
                    onPlayTrack = { track ->
                        onPlayTrack(track, likedTracks, "Lagu Favorit")
                    },
                    onMoreClick = onTrackMoreClick
                )
            }
        }

        if (downloadedTracks.isNotEmpty()) {
            item {
                CarouselSection(
                    title = "Tersimpan offline",
                    tracks = downloadedTracks,
                    currentTrack = currentTrack,
                    onPlayTrack = { track ->
                        onPlayTrack(track, downloadedTracks, "Download Offline")
                    },
                    onMoreClick = onTrackMoreClick
                )
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp)
            ) {
                Text(
                    text = "Jelajahi genre",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(DefaultCategories.items, key = { it.title }) { category ->
                        CategoryCard(
                            category = category,
                            onClick = { onCategoryClick(category) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturedBanner(
    track: Track?,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF183B32), Color(0xFF101B18), SpotifySurface)
                )
            )
            .clickable(onClick = onClick)
    ) {
        if (!track?.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
                model = track?.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            SpotifyBlack.copy(alpha = 0.88f),
                            SpotifyBlack.copy(alpha = 0.48f),
                            SpotifyBlack.copy(alpha = 0.16f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Your sound,",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 24.sp,
                    color = SpotifyWhite
                )
            )
            Text(
                text = "your flow",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 24.sp,
                    color = SpotifyGreenBright
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Discover. Play. Repeat.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = SpotifyWhite.copy(alpha = 0.76f)
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (track == null) "Explore now  ›" else "Discover more  ›",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = SpotifyGreenBright,
                    fontWeight = FontWeight.SemiBold
                )
            )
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
            .height(62.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(SpotifySurface)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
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
                    tint = SpotifyGray
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (isActive) SpotifyGreen else SpotifyWhite,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = "Putar",
            tint = if (isActive) SpotifyGreen else SpotifyGray,
            modifier = Modifier.padding(end = 8.dp).size(19.dp)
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
            .padding(top = 10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(tracks, key = { it.id }) { track ->
                val isCurrent = currentTrack?.id == track.id
                Column(modifier = Modifier.width(116.dp)) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(SpotifyElevated)
                            .clickable { onPlayTrack(track) },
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
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(7.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(SpotifyGreen)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (isCurrent) SpotifyGreen else SpotifyWhite,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onMoreClick(track) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Opsi lagu",
                                tint = SpotifyGray,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: BrowseCategory,
    onClick: () -> Unit
) {
    val accent = Color(category.colorStartHex)
    Row(
        modifier = Modifier
            .width(154.dp)
            .height(76.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(SpotifySurface)
            .clickable(onClick = onClick)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(42.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.88f))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = category.title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun timeGreeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 4..10 -> "Good morning"
        in 11..14 -> "Good afternoon"
        else -> "Good evening"
    }
}
