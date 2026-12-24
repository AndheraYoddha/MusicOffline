package com.musicoffline.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicoffline.app.ui.components.MiniPlayerBar
import com.musicoffline.app.ui.components.QueueDrawerSheet
import com.musicoffline.app.ui.components.SmartPlaylistEditorSheet
import com.musicoffline.app.ui.screens.HomeScreen
import com.musicoffline.app.ui.screens.LibraryScreen
import com.musicoffline.app.ui.screens.NowPlayingSheet
import com.musicoffline.app.ui.screens.PlaylistDetailScreen
import com.musicoffline.app.ui.screens.PlaylistsScreen
import com.musicoffline.app.ui.state.AppTab
import com.musicoffline.app.ui.state.MainViewModel
import com.musicoffline.app.ui.state.PlaylistDetailTarget
import com.musicoffline.app.ui.theme.MidnightSurface
import com.musicoffline.app.ui.theme.MusicOfflineTheme
import com.musicoffline.app.ui.theme.ObsidianBg
import com.musicoffline.app.ui.theme.PrimaryPeriwinkle
import com.musicoffline.app.ui.theme.TextSecondary
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            MusicOfflineRoot(viewModel = viewModel)
        }
    }
}

private fun audioPermissionName(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

@Composable
private fun MusicOfflineRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val detailTarget by viewModel.detailTarget.collectAsStateWithLifecycle()
    val nowPlayingExpanded by viewModel.nowPlayingExpanded.collectAsStateWithLifecycle()
    val queueVisible by viewModel.queueVisible.collectAsStateWithLifecycle()
    val showEditorSheet by viewModel.showEditorSheet.collectAsStateWithLifecycle()
    val editingPlaylist by viewModel.editingPlaylist.collectAsStateWithLifecycle()
    val dynamicAccent by viewModel.dynamicAccent.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermissionName()) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioGranted = grants[audioPermissionName()] == true ||
            ContextCompat.checkSelfPermission(context, audioPermissionName()) ==
            PackageManager.PERMISSION_GRANTED
        val wasAudioGranted = hasAudioPermission
        hasAudioPermission = audioGranted

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasNotificationPermission = grants[Manifest.permission.POST_NOTIFICATIONS] == true ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }

        if (audioGranted && !wasAudioGranted) {
            viewModel.startLibraryScan(forceReanalyze = false)
        }
    }

    val requestPermissions = {
        val requested = buildList {
            if (!hasAudioPermission) add(audioPermissionName())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        if (requested.isNotEmpty()) {
            permissionLauncher.launch(requested)
        }
    }

    // Trigger an incremental scan on first launch if permission is already granted and library is empty.
    LaunchedEffect(Unit) {
        if (hasAudioPermission && uiState.totalCount == 0 && !uiState.scanProgress.isScanning) {
            viewModel.startLibraryScan(forceReanalyze = false)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = nowPlayingExpanded) {
        viewModel.closeNowPlaying()
    }
    BackHandler(enabled = !nowPlayingExpanded && detailTarget != null) {
        viewModel.closePlaylistDetail()
    }

    MusicOfflineTheme(dynamicAccent = dynamicAccent) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = ObsidianBg,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                    ) {
                        AnimatedVisibility(
                            visible = playbackState.currentTrack != null,
                            enter = fadeIn() + slideInVertically { it },
                            exit = fadeOut() + slideOutVertically { it }
                        ) {
                            MiniPlayerBar(
                                playbackState = playbackState,
                                accentColor = dynamicAccent,
                                onExpand = viewModel::openNowPlaying,
                                onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                                onNext = viewModel.playbackController::skipToNext
                            )
                        }

                        NavigationBar(
                            containerColor = MidnightSurface,
                            tonalElevation = 0.dp
                        ) {
                            AppTab.entries.forEach { tab ->
                                val icon = when (tab) {
                                    AppTab.HOME -> Icons.Rounded.Home
                                    AppTab.LIBRARY -> Icons.Rounded.LibraryMusic
                                    AppTab.PLAYLISTS -> Icons.AutoMirrored.Rounded.QueueMusic
                                }
                                NavigationBarItem(
                                    selected = selectedTab == tab && detailTarget == null,
                                    onClick = {
                                        viewModel.closePlaylistDetail()
                                        viewModel.selectTab(tab)
                                    },
                                    icon = { Icon(icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = dynamicAccent,
                                        selectedTextColor = dynamicAccent,
                                        indicatorColor = dynamicAccent.copy(alpha = 0.16f),
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                val contentPadding = PaddingValues(
                    bottom = innerPadding.calculateBottomPadding()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    val activeDetail = detailTarget
                    if (activeDetail != null) {
                        when (activeDetail) {
                            is PlaylistDetailTarget.Preset -> {
                                val preset = activeDetail.preset
                                val tracks = uiState.presetTracks[preset].orEmpty()
                                PlaylistDetailScreen(
                                    title = preset.title,
                                    subtitle = preset.subtitle,
                                    ruleChips = listOf(preset.ruleSummary),
                                    tracks = tracks,
                                    headerAccent = Color(preset.accentHex),
                                    currentTrackId = playbackState.currentTrack?.id,
                                    isCustom = false,
                                    onBack = viewModel::closePlaylistDetail,
                                    onPlayAll = { viewModel.playAll(tracks, shuffle = false) },
                                    onShuffleAll = { viewModel.playAll(tracks, shuffle = true) },
                                    onEdit = null,
                                    onDelete = null,
                                    onPlayTrack = viewModel::playTrackFromList,
                                    onPlaySimilar = viewModel::playSimilar,
                                    onPlayNext = viewModel::playNext,
                                    bottomPadding = contentPadding
                                )
                            }

                            is PlaylistDetailTarget.Custom -> {
                                val custom = uiState.customPlaylists.firstOrNull { it.id == activeDetail.playlistId }
                                if (custom != null) {
                                    val tracks = uiState.customPlaylistTracks[custom.id].orEmpty()
                                    val chips = buildList {
                                        add("${custom.minBpm.roundToInt()}–${custom.maxBpm.roundToInt()} BPM")
                                        add("Energy ${(custom.minEnergy * 100).roundToInt()}–${(custom.maxEnergy * 100).roundToInt()}%")
                                        add("Bright ${(custom.minBrightness * 100).roundToInt()}–${(custom.maxBrightness * 100).roundToInt()}%")
                                        if (custom.keyword.isNotBlank()) add(custom.keyword)
                                    }
                                    PlaylistDetailScreen(
                                        title = custom.name,
                                        subtitle = custom.description.ifBlank { "Custom Smart Playlist" },
                                        ruleChips = chips,
                                        tracks = tracks,
                                        headerAccent = PrimaryPeriwinkle,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isCustom = true,
                                        onBack = viewModel::closePlaylistDetail,
                                        onPlayAll = { viewModel.playAll(tracks, shuffle = false) },
                                        onShuffleAll = { viewModel.playAll(tracks, shuffle = true) },
                                        onEdit = { viewModel.openEditPlaylistEditor(custom) },
                                        onDelete = { viewModel.deleteCustomPlaylist(custom) },
                                        onPlayTrack = viewModel::playTrackFromList,
                                        onPlaySimilar = viewModel::playSimilar,
                                        onPlayNext = viewModel::playNext,
                                        bottomPadding = contentPadding
                                    )
                                }
                            }
                        }
                    } else {
                        Crossfade(targetState = selectedTab, label = "tab_crossfade") { tab ->
                            when (tab) {
                                AppTab.HOME -> HomeScreen(
                                    uiState = uiState,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    accentColor = dynamicAccent,
                                    hasAudioPermission = hasAudioPermission,
                                    needsNotificationPermission =
                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !hasNotificationPermission,
                                    onRequestPermissions = requestPermissions,
                                    onScanLibrary = { viewModel.startLibraryScan(forceReanalyze = false) },
                                    onCancelScan = viewModel::cancelLibraryScan,
                                    onOpenPreset = viewModel::openPresetDetail,
                                    onPlayPreset = { preset ->
                                        viewModel.playAll(uiState.presetTracks[preset].orEmpty())
                                    },
                                    onPlayTrack = viewModel::playTrackFromList,
                                    onPlaySimilar = viewModel::playSimilar,
                                    onPlayNext = viewModel::playNext,
                                    bottomPadding = contentPadding
                                )

                                AppTab.LIBRARY -> LibraryScreen(
                                    uiState = uiState,
                                    currentTrackId = playbackState.currentTrack?.id,
                                    accentColor = dynamicAccent,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onSortChange = viewModel::updateSortOrder,
                                    onRescan = { force ->
                                        if (hasAudioPermission) {
                                            viewModel.startLibraryScan(forceReanalyze = force)
                                        } else {
                                            requestPermissions()
                                        }
                                    },
                                    onCancelScan = viewModel::cancelLibraryScan,
                                    onPlayTrack = viewModel::playTrackFromList,
                                    onPlaySimilar = viewModel::playSimilar,
                                    onPlayNext = viewModel::playNext,
                                    bottomPadding = contentPadding
                                )

                                AppTab.PLAYLISTS -> PlaylistsScreen(
                                    uiState = uiState,
                                    accentColor = dynamicAccent,
                                    onNewSmartPlaylist = viewModel::openNewPlaylistEditor,
                                    onOpenPreset = viewModel::openPresetDetail,
                                    onPlayPreset = { preset ->
                                        viewModel.playAll(uiState.presetTracks[preset].orEmpty())
                                    },
                                    onOpenCustom = { viewModel.openCustomPlaylistDetail(it.id) },
                                    onPlayCustom = { custom ->
                                        viewModel.playAll(uiState.customPlaylistTracks[custom.id].orEmpty())
                                    },
                                    onEditCustom = viewModel::openEditPlaylistEditor,
                                    onDeleteCustom = viewModel::deleteCustomPlaylist,
                                    bottomPadding = contentPadding
                                )
                            }
                        }
                    }
                }
            }

            // Full-Screen Now Playing Sheet
            AnimatedVisibility(
                visible = nowPlayingExpanded && playbackState.currentTrack != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    accentColor = dynamicAccent,
                    onDismiss = viewModel::closeNowPlaying,
                    onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                    onNext = viewModel.playbackController::skipToNext,
                    onPrevious = viewModel.playbackController::skipToPrevious,
                    onSeekTo = viewModel.playbackController::seekTo,
                    onToggleShuffle = viewModel.playbackController::toggleShuffle,
                    onCycleRepeat = viewModel.playbackController::cycleRepeatMode,
                    onPlaySimilar = {
                        playbackState.currentTrack?.let(viewModel::playSimilar)
                    },
                    onOpenQueue = { viewModel.setQueueVisible(true) }
                )
            }

            // Queue Drawer Sheet
            if (queueVisible) {
                QueueDrawerSheet(
                    queue = playbackState.queue,
                    currentIndex = playbackState.currentIndex,
                    accentColor = dynamicAccent,
                    onDismiss = { viewModel.setQueueVisible(false) },
                    onJumpToIndex = viewModel.playbackController::jumpToQueueIndex,
                    onRemoveIndex = viewModel.playbackController::removeFromQueue
                )
            }

            // Custom Smart Playlist Editor Sheet
            if (showEditorSheet) {
                SmartPlaylistEditorSheet(
                    existing = editingPlaylist,
                    previewMatchCount = viewModel::previewCustomMatchCount,
                    onDismiss = viewModel::closePlaylistEditor,
                    onSave = viewModel::saveCustomPlaylist,
                    onDelete = viewModel::deleteCustomPlaylist
                )
            }
        }
    }
}
