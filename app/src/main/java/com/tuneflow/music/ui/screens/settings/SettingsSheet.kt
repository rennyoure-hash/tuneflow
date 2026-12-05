package com.tuneflow.music.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuneflow.music.data.ytdlp.YtDlpParser
import com.tuneflow.music.model.AudioQuality
import com.tuneflow.music.model.EngineInitState
import com.tuneflow.music.ui.theme.SpotifyBlack
import com.tuneflow.music.ui.theme.SpotifyDarkGray
import com.tuneflow.music.ui.theme.SpotifyElevated
import com.tuneflow.music.ui.theme.SpotifyGray
import com.tuneflow.music.ui.theme.SpotifyGreen
import com.tuneflow.music.ui.theme.SpotifySurface
import com.tuneflow.music.ui.theme.SpotifyWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    engineState: EngineInitState,
    audioQuality: AudioQuality,
    updateChannel: String,
    isUpdatingYtDlp: Boolean,
    updateStatus: String?,
    downloadedBytes: Long,
    onSelectQuality: (AudioQuality) -> Unit,
    onSelectChannel: (String) -> Unit,
    onUpdateYtDlp: () -> Unit,
    onClearStreamCache: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val storageLabel = remember(downloadedBytes) {
        YtDlpParser.formatFileSize(downloadedBytes)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SpotifySurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Pengaturan TuneFlow",
                style = MaterialTheme.typography.headlineMedium
            )

            // yt-dlp engine card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(SpotifyElevated)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Engine yt-dlp (Tanpa Iklan)",
                    style = MaterialTheme.typography.titleMedium
                )
                val statusText = when (engineState) {
                    is EngineInitState.Initializing -> "Sedang menginisialisasi binary..."
                    is EngineInitState.Ready -> "Aktif • Versi ${engineState.version}"
                    is EngineInitState.Error -> "Error: ${engineState.message}"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("STABLE", "NIGHTLY").forEach { channel ->
                        val selected = updateChannel.equals(channel, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) SpotifyGreen else SpotifySurface)
                                .clickable { onSelectChannel(channel) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = channel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (selected) SpotifyBlack else SpotifyWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                Button(
                    onClick = onUpdateYtDlp,
                    enabled = !isUpdatingYtDlp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotifyGreen,
                        contentColor = SpotifyBlack
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isUpdatingYtDlp) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = SpotifyBlack,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Memperbarui yt-dlp...", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Update yt-dlp Sekarang", fontWeight = FontWeight.Bold)
                    }
                }

                if (!updateStatus.isNullOrBlank()) {
                    Text(
                        text = updateStatus,
                        style = MaterialTheme.typography.labelMedium.copy(color = SpotifyGreen)
                    )
                }
            }

            HorizontalDivider(color = SpotifyDarkGray.copy(alpha = 0.4f))

            Text(
                text = "Kualitas Audio Streaming",
                style = MaterialTheme.typography.titleMedium
            )

            Column {
                AudioQuality.entries.forEach { quality ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectQuality(quality) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = audioQuality == quality,
                            onClick = { onSelectQuality(quality) },
                            colors = RadioButtonDefaults.colors(selectedColor = SpotifyGreen)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = quality.label,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = quality.subtitle,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = SpotifyDarkGray.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Penyimpanan Offline", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Total terpakai: $storageLabel",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                OutlinedButton(onClick = onClearStreamCache) {
                    Text("Hapus Cache URL", color = SpotifyWhite)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "TuneFlow hanya mendukung ekstraksi media publik non-DRM.",
                style = MaterialTheme.typography.labelSmall.copy(color = SpotifyGray)
            )
        }
    }
}
