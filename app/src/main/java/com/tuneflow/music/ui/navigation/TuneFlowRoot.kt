package com.tuneflow.music.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tuneflow.music.data.security.ExternalUrlValidator
import com.tuneflow.music.model.DownloadState
import com.tuneflow.music.model.Track
import com.tuneflow.music.ui.components.AddToPlaylistSheet
import com.tuneflow.music.ui.components.CreatePlaylistDialog
import com.tuneflow.music.ui.components.MiniPlayer
import com.tuneflow.music.ui.components.NowPlayingSheet
import com.tuneflow.music.ui.components.QueueSheet
import com.tuneflow.music.ui.components.TrackOptionsSheet
import com.tuneflow.music.ui.theme.SpotifyGreenBright
import com.tuneflow.music.ui.screens.home.HomeScreen
import com.tuneflow.music.ui.screens.library.CollectionMode
import com.tuneflow.music.ui.screens.library.LibraryScreen
import com.tuneflow.music.ui.screens.library.PlaylistDetailScreen
import com.tuneflow.music.ui.screens.search.SearchScreen
import com.tuneflow.music.ui.screens.settings.SettingsSheet
import com.tuneflow.music.ui.theme.SpotifyBlack
import com.tuneflow.music.ui.theme.SpotifyGray
import com.tuneflow.music.ui.theme.SpotifyWhite
import com.tuneflow.music.ui.viewmodel.TuneFlowViewModel

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Beranda", Icons.Filled.Home, Icons.Outlined.Home),
    SEARCH("Cari", Icons.Filled.Search, Icons.Outlined.Search),
    LIBRARY("Koleksi", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic)
}

private sealed interface DetailRoute {
    data object Liked : DetailRoute
    data object Downloads : DetailRoute
    data class Playlist(val playlistId: Long) : DetailRoute
}

@Composable
fun TuneFlowRoot(
    viewModel: TuneFlowViewModel,
    sharedUrlInput: String?,
    onConsumedSharedUrl: () -> Unit
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val engineState by viewModel.engineInitState.collectAsStateWithLifecycle()
    val recentTracks by viewModel.recentTracks.collectAsStateWithLifecycle()
    val likedTracks by viewModel.likedTracks.collectAsStateWithLifecycle()
    val downloadedTracks by viewModel.downloadedTracks.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val audioQuality by viewModel.audioQuality.collectAsStateWithLifecycle()
    val updateChannel by viewModel.updateChannel.collectAsStateWithLifecycle()
    val isUpdatingYtDlp by viewModel.isUpdatingYtDlp.collectAsStateWithLifecycle()
    val ytDlpUpdateStatus by viewModel.ytDlpUpdateStatus.collectAsStateWithLifecycle()
    val isTestingYtDlp by viewModel.isTestingYtDlp.collectAsStateWithLifecycle()
    val ytDlpTestResult by viewModel.ytDlpTestResult.collectAsStateWithLifecycle()
    val lastDiagnostic by viewModel.lastDiagnostic.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var detailRoute by remember { mutableStateOf<DetailRoute?>(null) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingTrackForNewPlaylist by remember { mutableStateOf<Track?>(null) }
    var selectedTrackForOptions by remember { mutableStateOf<Track?>(null) }
    var selectedTrackForPlaylistPicker by remember { mutableStateOf<Track?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(sharedUrlInput) {
        if (!sharedUrlInput.isNullOrBlank()) {
            // Defense in depth: the share payload is re-sanitized at the search boundary.
            val safeInput = ExternalUrlValidator.sanitizeSharedInputForSearch(sharedUrlInput)
            if (!safeInput.isNullOrBlank()) {
                currentTab = MainTab.SEARCH
                detailRoute = null
                viewModel.submitSearch(safeInput)
            }
            onConsumedSharedUrl()
        }
    }

    LaunchedEffect(playbackState.playbackError) {
        val err = playbackState.playbackError
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearPlaybackError()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.downloadEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyBlack)
    ) {
        Scaffold(
            containerColor = SpotifyBlack,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    SpotifyBlack.copy(alpha = 0.92f),
                                    SpotifyBlack
                                )
                            )
                        )
                        .navigationBarsPadding()
                ) {
                    if (playbackState.currentTrack != null) {
                        MiniPlayer(
                            playbackState = playbackState,
                            onClick = { showNowPlaying = true },
                            onTogglePlayPause = { viewModel.togglePlayPause() },
                            onToggleLike = {
                                playbackState.currentTrack?.let { viewModel.toggleLike(it) }
                            },
                            onSkipNext = { viewModel.skipNext() },
                            onSkipPrevious = { viewModel.skipPrevious() }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab && detailRoute == null
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        currentTab = tab
                                        detailRoute = null
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = if (selected) SpotifyGreenBright else SpotifyGray,
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (selected) SpotifyGreenBright else SpotifyGray,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            val contentBottomPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
            val activeDetail = detailRoute

            if (activeDetail != null) {
                when (activeDetail) {
                    DetailRoute.Liked -> {
                        PlaylistDetailScreen(
                            title = "Lagu yang Disukai",
                            subtitle = "Koleksi favoritmu",
                            mode = CollectionMode.LIKED,
                            tracks = likedTracks,
                            currentTrack = playbackState.currentTrack,
                            downloadStates = downloadStates,
                            onBack = { detailRoute = null },
                            onPlayTrack = { track, queue, label ->
                                viewModel.playTrack(track, queue, label)
                            },
                            onPlayAll = {
                                likedTracks.firstOrNull()?.let {
                                    viewModel.playTrack(it, likedTracks, "Lagu yang Disukai")
                                }
                            },
                            onShufflePlay = {
                                viewModel.playShuffled(likedTracks, "Lagu yang Disukai")
                            },
                            onTrackMoreClick = { selectedTrackForOptions = it },
                            bottomPadding = contentBottomPadding
                        )
                    }

                    DetailRoute.Downloads -> {
                        PlaylistDetailScreen(
                            title = "Download Offline",
                            subtitle = "Tersimpan di perangkat",
                            mode = CollectionMode.DOWNLOADS,
                            tracks = downloadedTracks,
                            currentTrack = playbackState.currentTrack,
                            downloadStates = downloadStates,
                            onBack = { detailRoute = null },
                            onPlayTrack = { track, queue, label ->
                                viewModel.playTrack(track, queue, label)
                            },
                            onPlayAll = {
                                downloadedTracks.firstOrNull()?.let {
                                    viewModel.playTrack(it, downloadedTracks, "Download Offline")
                                }
                            },
                            onShufflePlay = {
                                viewModel.playShuffled(downloadedTracks, "Download Offline")
                            },
                            onTrackMoreClick = { selectedTrackForOptions = it },
                            bottomPadding = contentBottomPadding
                        )
                    }

                    is DetailRoute.Playlist -> {
                        val playlistData by viewModel.observePlaylist(activeDetail.playlistId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val title = playlistData?.playlist?.name ?: "Playlist"
                        val tracks = playlistData?.tracks ?: emptyList()
                        PlaylistDetailScreen(
                            title = title,
                            subtitle = "Playlist pribadi",
                            mode = CollectionMode.CUSTOM,
                            tracks = tracks,
                            currentTrack = playbackState.currentTrack,
                            downloadStates = downloadStates,
                            onBack = { detailRoute = null },
                            onPlayTrack = { track, queue, label ->
                                viewModel.playTrack(track, queue, label)
                            },
                            onPlayAll = {
                                tracks.firstOrNull()?.let {
                                    viewModel.playTrack(it, tracks, title)
                                }
                            },
                            onShufflePlay = {
                                viewModel.playShuffled(tracks, title)
                            },
                            onTrackMoreClick = { selectedTrackForOptions = it },
                            bottomPadding = contentBottomPadding
                        )
                    }
                }
            } else {
                when (currentTab) {
                    MainTab.HOME -> HomeScreen(
                        recentTracks = recentTracks,
                        likedTracks = likedTracks,
                        downloadedTracks = downloadedTracks,
                        currentTrack = playbackState.currentTrack,
                        engineState = engineState,
                        onPlayTrack = { track, queue, label ->
                            viewModel.playTrack(track, queue, label)
                        },
                        onCategoryClick = { category ->
                            currentTab = MainTab.SEARCH
                            viewModel.submitSearch(category.query)
                        },
                        onNavigateToSearch = { currentTab = MainTab.SEARCH },
                        onOpenSettings = { showSettingsSheet = true },
                        onTrackMoreClick = { selectedTrackForOptions = it },
                        bottomPadding = contentBottomPadding
                    )

                    MainTab.SEARCH -> SearchScreen(
                        searchState = searchState,
                        searchHistory = searchHistory,
                        currentTrack = playbackState.currentTrack,
                        downloadStates = downloadStates,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        onSubmitSearch = { viewModel.submitSearch(it) },
                        onPlayTrack = { track, results ->
                            viewModel.playTrack(track, results, "Hasil Pencarian")
                        },
                        onTrackMoreClick = { selectedTrackForOptions = it },
                        onDeleteHistoryItem = { viewModel.deleteSearchHistoryItem(it) },
                        onClearHistory = { viewModel.clearSearchHistory() },
                        bottomPadding = contentBottomPadding
                    )

                    MainTab.LIBRARY -> LibraryScreen(
                        likedTracks = likedTracks,
                        downloadedTracks = downloadedTracks,
                        playlists = playlists,
                        onOpenLiked = { detailRoute = DetailRoute.Liked },
                        onOpenDownloads = { detailRoute = DetailRoute.Downloads },
                        onOpenPlaylist = { id -> detailRoute = DetailRoute.Playlist(id) },
                        onCreatePlaylistClick = {
                            pendingTrackForNewPlaylist = null
                            showCreatePlaylistDialog = true
                        },
                        onDeletePlaylist = { viewModel.deletePlaylist(it) },
                        bottomPadding = contentBottomPadding
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showNowPlaying && playbackState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            val activeTrack = playbackState.currentTrack
            NowPlayingSheet(
                playbackState = playbackState,
                downloadState = activeTrack?.let { downloadStates[it.id] } ?: DownloadState.Idle,
                onCollapse = { showNowPlaying = false },
                onTogglePlayPause = { viewModel.togglePlayPause() },
                onSeekTo = { viewModel.seekTo(it) },
                onSkipNext = { viewModel.skipNext() },
                onSkipPrevious = { viewModel.skipPrevious() },
                onToggleShuffle = { viewModel.toggleShuffle() },
                onCycleRepeat = { viewModel.cycleRepeatMode() },
                onToggleLike = { viewModel.toggleLike(it) },
                onDownloadClick = { track ->
                    if (!track.isOfflineAvailable) {
                        viewModel.startDownload(track)
                    }
                },
                onOpenQueue = { showQueueSheet = true },
                onOpenOptions = { selectedTrackForOptions = it },
                onSelectSleepTimer = { viewModel.setSleepTimer(it) }
            )
        }
    }

    if (showQueueSheet) {
        QueueSheet(
            playbackState = playbackState,
            onDismiss = { showQueueSheet = false },
            onPlayFromQueue = { viewModel.playFromQueue(it) },
            onRemoveFromQueue = { viewModel.removeFromQueue(it) }
        )
    }

    selectedTrackForOptions?.let { track ->
        val activePlaylistId = (detailRoute as? DetailRoute.Playlist)?.playlistId
        TrackOptionsSheet(
            track = track,
            downloadState = downloadStates[track.id] ?: DownloadState.Idle,
            onDismiss = { selectedTrackForOptions = null },
            onToggleLike = { viewModel.toggleLike(track) },
            onPlayNext = { viewModel.playNext(track) },
            onAddToQueue = { viewModel.addToQueue(track) },
            onAddToPlaylist = { selectedTrackForPlaylistPicker = track },
            onDownload = { viewModel.startDownload(track) },
            onDeleteDownload = { viewModel.deleteDownload(track) },
            onRemoveFromPlaylist = activePlaylistId?.let { pid ->
                { viewModel.removeTrackFromPlaylist(pid, track.id) }
            }
        )
    }

    selectedTrackForPlaylistPicker?.let { track ->
        AddToPlaylistSheet(
            playlists = playlists,
            onDismiss = { selectedTrackForPlaylistPicker = null },
            onSelectPlaylist = { playlistId ->
                viewModel.addTrackToPlaylist(playlistId, track)
            },
            onCreateNewPlaylist = {
                pendingTrackForNewPlaylist = track
                showCreatePlaylistDialog = true
            }
        )
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = {
                showCreatePlaylistDialog = false
                pendingTrackForNewPlaylist = null
            },
            onCreate = { name ->
                viewModel.createPlaylist(
                    name = name,
                    initialTrack = pendingTrackForNewPlaylist
                )
                pendingTrackForNewPlaylist = null
            }
        )
    }

    if (showSettingsSheet) {
        SettingsSheet(
            engineState = engineState,
            audioQuality = audioQuality,
            updateChannel = updateChannel,
            isUpdatingYtDlp = isUpdatingYtDlp,
            updateStatus = ytDlpUpdateStatus,
            isTestingYtDlp = isTestingYtDlp,
            testResult = ytDlpTestResult,
            lastDiagnostic = lastDiagnostic,
            downloadedBytes = viewModel.getDownloadedStorageBytes(),
            onSelectQuality = { viewModel.setAudioQuality(it) },
            onSelectChannel = { viewModel.setUpdateChannel(it) },
            onUpdateYtDlp = { viewModel.updateYtDlp() },
            onRetryInit = { viewModel.retryInitEngine() },
            onTestYtDlp = { viewModel.testYtDlp() },
            onClearStreamCache = { viewModel.clearStreamCache() },
            onDismiss = { showSettingsSheet = false }
        )
    }
}
