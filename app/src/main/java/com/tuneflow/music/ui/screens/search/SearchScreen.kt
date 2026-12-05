package com.tuneflow.music.ui.screens.search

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.tuneflow.music.data.ytdlp.YtDlpParser
import com.tuneflow.music.model.BrowseCategory
import com.tuneflow.music.model.DefaultCategories
import com.tuneflow.music.model.DownloadState
import com.tuneflow.music.model.Track
import com.tuneflow.music.ui.components.TrackRow
import com.tuneflow.music.ui.theme.SpotifyBlack
import com.tuneflow.music.ui.theme.SpotifyElevated
import com.tuneflow.music.ui.theme.SpotifyGray
import com.tuneflow.music.ui.theme.SpotifyGreen
import com.tuneflow.music.ui.theme.SpotifySurface
import com.tuneflow.music.ui.theme.SpotifyWhite
import com.tuneflow.music.ui.viewmodel.SearchUiState

@Composable
fun SearchScreen(
    searchState: SearchUiState,
    searchHistory: List<String>,
    currentTrack: Track?,
    downloadStates: Map<String, DownloadState>,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String?) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onClearHistory: () -> Unit,
    bottomPadding: PaddingValues
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboardManager = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyBlack)
            .statusBarsPadding()
    ) {
        Text(
            text = "Cari",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        // Spotify-style white high-contrast search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(SpotifyWhite)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = Color(0xFF121212),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (searchState.query.isEmpty()) {
                    Text(
                        text = "Judul lagu, artis, atau tempel URL",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = Color(0xFF555555)
                        ),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = searchState.query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = Color(0xFF121212),
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(SpotifyGreen),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboardController?.hide()
                            onSubmitSearch(null)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (searchState.query.isNotEmpty()) {
                IconButton(
                    onClick = {
                        keyboardController?.hide()
                        onSubmitSearch(null)
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Cari",
                        tint = SpotifyGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Hapus",
                        tint = Color(0xFF121212),
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        val pasted = clipboardManager.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotEmpty()) {
                            onQueryChange(pasted)
                            onSubmitSearch(pasted)
                        }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentPaste,
                        contentDescription = "Tempel dari clipboard",
                        tint = Color(0xFF121212),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (YtDlpParser.isDirectUrl(searchState.query)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = {
                        keyboardController?.hide()
                        onSubmitSearch(searchState.query)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SpotifyGreen,
                        contentColor = SpotifyBlack
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text("Ambil Audio dari Link", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = bottomPadding.calculateBottomPadding() + 24.dp
            )
        ) {
            if (searchState.isSearching) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = SpotifyGreen)
                        Text(
                            text = "Mencari via yt-dlp...",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else if (searchState.error != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = searchState.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Button(
                            onClick = { onSubmitSearch(null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SpotifyGreen,
                                contentColor = SpotifyBlack
                            )
                        ) {
                            Text("Coba Lagi", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (searchState.hasSearched && searchState.results.isNotEmpty()) {
                item {
                    Text(
                        text = "Hasil Pencarian (${searchState.results.size})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                items(searchState.results, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isCurrentTrack = currentTrack?.id == track.id,
                        downloadState = downloadStates[track.id] ?: DownloadState.Idle,
                        onClick = { onPlayTrack(track, searchState.results) },
                        onMoreClick = { onTrackMoreClick(track) }
                    )
                }
            } else {
                // Recent searches + Browse categories grid
                if (searchHistory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Pencarian Terakhir",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = onClearHistory) {
                                Text("Hapus semua", color = SpotifyGray)
                            }
                        }
                    }
                    items(searchHistory, key = { it }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    keyboardController?.hide()
                                    onSubmitSearch(item)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = SpotifyGray,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteHistoryItem(item) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Hapus riwayat",
                                    tint = SpotifyGray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Telusuri Semua",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp,
                            bottom = 12.dp
                        )
                    )
                }

                items(DefaultCategories.items.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { category ->
                            CategoryTile(
                                category = category,
                                onClick = {
                                    keyboardController?.hide()
                                    onSubmitSearch(category.query)
                                },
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
    }
}

@Composable
private fun CategoryTile(
    category: BrowseCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(98.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(category.colorStartHex), Color(category.colorEndHex))
                )
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Text(
            text = category.title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                color = SpotifyWhite
            ),
            modifier = Modifier.align(Alignment.TopStart)
        )

        Box(
            modifier = Modifier
                .size(52.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 12.dp, y = 12.dp)
                .rotate(24f)
                .clip(RoundedCornerShape(6.dp))
                .background(SpotifySurface.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = SpotifyWhite.copy(alpha = 0.85f),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
