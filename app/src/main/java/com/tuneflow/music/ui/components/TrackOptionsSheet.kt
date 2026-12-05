package com.tuneflow.music.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tuneflow.music.model.DownloadState
import com.tuneflow.music.model.Track
import com.tuneflow.music.ui.theme.SpotifyDarkGray
import com.tuneflow.music.ui.theme.SpotifyError
import com.tuneflow.music.ui.theme.SpotifyGreen
import com.tuneflow.music.ui.theme.SpotifySurface
import com.tuneflow.music.ui.theme.SpotifyWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    downloadState: DownloadState,
    onDismiss: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit,
    onDeleteDownload: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotifySurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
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

            HorizontalDivider(color = SpotifyDarkGray.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(6.dp))

            OptionSheetRow(
                icon = if (track.isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                iconTint = if (track.isLiked) SpotifyGreen else SpotifyWhite,
                title = if (track.isLiked) "Hapus dari Lagu yang Disukai" else "Tambahkan ke Lagu yang Disukai",
                onClick = {
                    onToggleLike()
                    onDismiss()
                }
            )

            OptionSheetRow(
                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                title = "Tambahkan ke Playlist",
                onClick = {
                    onDismiss()
                    onAddToPlaylist()
                }
            )

            OptionSheetRow(
                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                title = "Putar Berikutnya",
                onClick = {
                    onPlayNext()
                    onDismiss()
                }
            )

            OptionSheetRow(
                icon = Icons.AutoMirrored.Filled.QueueMusic,
                title = "Tambahkan ke Antrean",
                onClick = {
                    onAddToQueue()
                    onDismiss()
                }
            )

            if (track.isOfflineAvailable || downloadState is DownloadState.Completed) {
                OptionSheetRow(
                    icon = Icons.Filled.DeleteOutline,
                    iconTint = SpotifyError,
                    title = "Hapus File Offline",
                    onClick = {
                        onDeleteDownload()
                        onDismiss()
                    }
                )
            } else if (downloadState is DownloadState.Downloading) {
                OptionSheetRow(
                    icon = Icons.Filled.DownloadForOffline,
                    iconTint = SpotifyGreen,
                    title = "Mengunduh (${(downloadState.progress * 100).toInt()}%)...",
                    onClick = onDismiss
                )
            } else {
                OptionSheetRow(
                    icon = Icons.Filled.DownloadForOffline,
                    title = "Download Offline (.m4a)",
                    onClick = {
                        onDownload()
                        onDismiss()
                    }
                )
            }

            if (onRemoveFromPlaylist != null) {
                OptionSheetRow(
                    icon = Icons.Filled.DeleteOutline,
                    iconTint = SpotifyError,
                    title = "Hapus dari Playlist Ini",
                    onClick = {
                        onRemoveFromPlaylist()
                        onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun OptionSheetRow(
    icon: ImageVector,
    title: String,
    iconTint: Color = SpotifyWhite,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}
