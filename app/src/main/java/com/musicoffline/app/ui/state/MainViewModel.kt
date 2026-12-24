package com.musicoffline.app.ui.state

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.musicoffline.app.MusicOfflineApp
import com.musicoffline.app.data.db.SmartPlaylistEntity
import com.musicoffline.app.data.db.TrackEntity
import com.musicoffline.app.data.media.AlbumArtLoader
import com.musicoffline.app.domain.RecommendationEngine
import com.musicoffline.app.domain.SmartPreset
import com.musicoffline.app.playback.PlaybackController
import com.musicoffline.app.playback.PlaybackUiState
import com.musicoffline.app.ui.theme.PrimaryPeriwinkle
import com.musicoffline.app.work.LibraryScanWorker
import com.musicoffline.app.work.ScanProgressBus
import com.musicoffline.app.work.ScanProgressState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    HOME("Home"),
    LIBRARY("Library"),
    PLAYLISTS("Playlists")
}

enum class LibrarySort(val label: String) {
    TITLE("Title"),
    BPM("BPM"),
    ENERGY("Energy"),
    BRIGHTNESS("Brightness"),
    MOST_PLAYED("Most Played")
}

sealed interface PlaylistDetailTarget {
    data class Preset(val preset: SmartPreset) : PlaylistDetailTarget
    data class Custom(val playlistId: Long) : PlaylistDetailTarget
}

data class LibraryUiState(
    val allTracks: List<TrackEntity> = emptyList(),
    val filteredTracks: List<TrackEntity> = emptyList(),
    val recentlyPlayed: List<TrackEntity> = emptyList(),
    val suggestedTracks: List<TrackEntity> = emptyList(),
    val customPlaylists: List<SmartPlaylistEntity> = emptyList(),
    val presetTracks: Map<SmartPreset, List<TrackEntity>> = emptyMap(),
    val customPlaylistTracks: Map<Long, List<TrackEntity>> = emptyMap(),
    val analyzedCount: Int = 0,
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val sortOrder: LibrarySort = LibrarySort.TITLE,
    val scanProgress: ScanProgressState = ScanProgressState()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MusicOfflineApp
    private val trackDao = app.database.trackDao()
    private val playlistDao = app.database.smartPlaylistDao()

    val playbackController = PlaybackController(app, trackDao)
    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    private val _sortOrder = MutableStateFlow(LibrarySort.TITLE)

    private val _detailTarget = MutableStateFlow<PlaylistDetailTarget?>(null)
    val detailTarget: StateFlow<PlaylistDetailTarget?> = _detailTarget.asStateFlow()

    private val _nowPlayingExpanded = MutableStateFlow(false)
    val nowPlayingExpanded: StateFlow<Boolean> = _nowPlayingExpanded.asStateFlow()

    private val _queueVisible = MutableStateFlow(false)
    val queueVisible: StateFlow<Boolean> = _queueVisible.asStateFlow()

    private val _editingPlaylist = MutableStateFlow<SmartPlaylistEntity?>(null)
    val editingPlaylist: StateFlow<SmartPlaylistEntity?> = _editingPlaylist.asStateFlow()

    private val _showEditorSheet = MutableStateFlow(false)
    val showEditorSheet: StateFlow<Boolean> = _showEditorSheet.asStateFlow()

    private val _dynamicAccent = MutableStateFlow(PrimaryPeriwinkle)
    val dynamicAccent: StateFlow<Color> = _dynamicAccent.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _workManagerScanning = MutableStateFlow(false)

    private val combinedScanProgress: StateFlow<ScanProgressState> = combine(
        ScanProgressBus.state,
        _workManagerScanning
    ) { bus, wmRunning ->
        if (bus.isScanning) {
            bus
        } else if (wmRunning) {
            bus.copy(isScanning = true, phase = bus.phase.ifBlank { "Scanning library" })
        } else {
            bus
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScanProgressState())

    val uiState: StateFlow<LibraryUiState> = combine(
        trackDao.observeAllTracks(),
        trackDao.observeRecentlyPlayed(limit = 12),
        playlistDao.observeAll(),
        combine(_searchQuery, _sortOrder) { q, s -> q to s },
        combinedScanProgress
    ) { tracks, recent, customPlaylists, queryAndSort, scan ->
        val (query, sort) = queryAndSort
        val filtered = filterAndSort(tracks, query, sort)
        val presets = SmartPreset.entries.associateWith { preset ->
            RecommendationEngine.filterByPreset(tracks, preset)
        }
        val customMatches = customPlaylists.associate { rule ->
            rule.id to RecommendationEngine.filterByCustomRule(tracks, rule)
        }
        val suggested = RecommendationEngine.getSuggestedForYou(tracks, limit = 12)
        val analyzedCount = tracks.count { it.isAnalyzed }

        LibraryUiState(
            allTracks = tracks,
            filteredTracks = filtered,
            recentlyPlayed = recent,
            suggestedTracks = suggested,
            customPlaylists = customPlaylists,
            presetTracks = presets,
            customPlaylistTracks = customMatches,
            analyzedCount = analyzedCount,
            totalCount = tracks.size,
            searchQuery = query,
            sortOrder = sort,
            scanProgress = scan
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    init {
        playbackController.connect()

        // Keep MediaController catalog synchronized with Room score updates & stats.
        viewModelScope.launch {
            trackDao.observeAllTracks().collect { tracks ->
                playbackController.updateCatalog(tracks)
            }
        }

        // Observe WorkManager scan state so relaunching mid-scan still reflects progress.
        viewModelScope.launch {
            WorkManager.getInstance(app)
                .getWorkInfosForUniqueWorkFlow(LibraryScanWorker.UNIQUE_WORK_NAME)
                .collect { infos ->
                    val running = infos.any {
                        it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED
                    }
                    _workManagerScanning.value = running
                }
        }

        // Extract dynamic accent color from the currently playing track's album art.
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { track ->
                    if (track == null) {
                        _dynamicAccent.value = PrimaryPeriwinkle
                    } else {
                        val color = AlbumArtLoader.loadAccentColor(
                            context = app,
                            albumArtUri = track.albumArtUri,
                            contentUri = track.contentUri,
                            fallback = PrimaryPeriwinkle
                        )
                        _dynamicAccent.value = color
                    }
                }
        }
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSortOrder(sort: LibrarySort) {
        _sortOrder.value = sort
    }

    fun openPresetDetail(preset: SmartPreset) {
        _detailTarget.value = PlaylistDetailTarget.Preset(preset)
    }

    fun openCustomPlaylistDetail(playlistId: Long) {
        _detailTarget.value = PlaylistDetailTarget.Custom(playlistId)
    }

    fun closePlaylistDetail() {
        _detailTarget.value = null
    }

    fun openNowPlaying() {
        if (playbackState.value.currentTrack != null) {
            _nowPlayingExpanded.value = true
        }
    }

    fun closeNowPlaying() {
        _nowPlayingExpanded.value = false
        _queueVisible.value = false
    }

    fun setQueueVisible(visible: Boolean) {
        _queueVisible.value = visible
    }

    fun openNewPlaylistEditor() {
        _editingPlaylist.value = null
        _showEditorSheet.value = true
    }

    fun openEditPlaylistEditor(playlist: SmartPlaylistEntity) {
        _editingPlaylist.value = playlist
        _showEditorSheet.value = true
    }

    fun closePlaylistEditor() {
        _showEditorSheet.value = false
        _editingPlaylist.value = null
    }

    fun startLibraryScan(forceReanalyze: Boolean = false) {
        LibraryScanWorker.enqueue(app, forceReanalyze = forceReanalyze)
        _messages.tryEmit(
            if (forceReanalyze) "Re-analyzing audio library in background…"
            else "Scanning local audio library…"
        )
    }

    fun cancelLibraryScan() {
        LibraryScanWorker.cancel(app)
        _messages.tryEmit("Library scan cancelled")
    }

    fun playTrackFromList(track: TrackEntity, contextQueue: List<TrackEntity>, shuffle: Boolean = false) {
        val index = contextQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playQueue(contextQueue, startIndex = index, shuffle = shuffle)
    }

    fun playAll(tracks: List<TrackEntity>, shuffle: Boolean = false) {
        if (tracks.isEmpty()) {
            _messages.tryEmit("No tracks match this playlist yet")
            return
        }
        val startIndex = if (shuffle) tracks.indices.random() else 0
        playbackController.playQueue(tracks, startIndex = startIndex, shuffle = shuffle)
    }

    fun playSimilar(seed: TrackEntity) {
        val all = uiState.value.allTracks
        val similar = RecommendationEngine.findSimilarTracks(seed, all, limit = 24)
        playbackController.playSimilar(seed, similar)
        _messages.tryEmit("Playing tracks similar to \"${seed.title}\"")
    }

    fun playNext(track: TrackEntity) {
        playbackController.playNext(track)
        _messages.tryEmit("Queued \"${track.title}\" to play next")
    }

    fun saveCustomPlaylist(
        existingId: Long?,
        name: String,
        description: String,
        minBpm: Float,
        maxBpm: Float,
        minEnergy: Float,
        maxEnergy: Float,
        minBrightness: Float,
        maxBrightness: Float,
        keyword: String
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            _messages.tryEmit("Please enter a playlist name")
            return
        }
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            if (existingId != null && existingId > 0L) {
                val existing = playlistDao.getById(existingId)
                playlistDao.update(
                    SmartPlaylistEntity(
                        id = existingId,
                        name = trimmedName,
                        description = description.trim(),
                        minBpm = minBpm,
                        maxBpm = maxBpm,
                        minEnergy = minEnergy,
                        maxEnergy = maxEnergy,
                        minBrightness = minBrightness,
                        maxBrightness = maxBrightness,
                        keyword = keyword.trim(),
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
                _messages.tryEmit("Updated \"$trimmedName\"")
            } else {
                playlistDao.insert(
                    SmartPlaylistEntity(
                        name = trimmedName,
                        description = description.trim(),
                        minBpm = minBpm,
                        maxBpm = maxBpm,
                        minEnergy = minEnergy,
                        maxEnergy = maxEnergy,
                        minBrightness = minBrightness,
                        maxBrightness = maxBrightness,
                        keyword = keyword.trim(),
                        createdAt = now,
                        updatedAt = now
                    )
                )
                _messages.tryEmit("Created \"$trimmedName\"")
            }
            closePlaylistEditor()
        }
    }

    fun deleteCustomPlaylist(playlist: SmartPlaylistEntity) {
        viewModelScope.launch {
            playlistDao.delete(playlist)
            val currentDetail = _detailTarget.value
            if (currentDetail is PlaylistDetailTarget.Custom && currentDetail.playlistId == playlist.id) {
                _detailTarget.value = null
            }
            closePlaylistEditor()
            _messages.tryEmit("Deleted \"${playlist.name}\"")
        }
    }

    fun previewCustomMatchCount(rule: SmartPlaylistEntity): Int {
        return RecommendationEngine.filterByCustomRule(uiState.value.allTracks, rule).size
    }

    private fun filterAndSort(
        tracks: List<TrackEntity>,
        query: String,
        sort: LibrarySort
    ): List<TrackEntity> {
        val q = query.trim().lowercase()
        val matched = if (q.isEmpty()) {
            tracks
        } else {
            tracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q) ||
                    it.genre.lowercase().contains(q) ||
                    it.moodTag.lowercase().contains(q)
            }
        }
        return when (sort) {
            LibrarySort.TITLE -> matched.sortedBy { it.title.lowercase() }
            LibrarySort.BPM -> matched.sortedByDescending { if (it.isAnalyzed) it.bpm else -1f }
            LibrarySort.ENERGY -> matched.sortedByDescending { if (it.isAnalyzed) it.energy else -1f }
            LibrarySort.BRIGHTNESS -> matched.sortedByDescending { if (it.isAnalyzed) it.brightness else -1f }
            LibrarySort.MOST_PLAYED -> matched.sortedWith(
                compareByDescending<TrackEntity> { it.playCount }.thenByDescending { it.lastPlayedAt }
            )
        }
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
