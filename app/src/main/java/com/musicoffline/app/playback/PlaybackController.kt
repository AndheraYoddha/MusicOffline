package com.musicoffline.app.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.musicoffline.app.data.db.TrackDao
import com.musicoffline.app.data.db.TrackEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val currentTrack: TrackEntity? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<TrackEntity> = emptyList(),
    val currentIndex: Int = -1
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * UI-facing bridge managing MediaController connection to [MusicPlaybackService],
 * reactive queue/position state, and explicit skip tracking for recommendations.
 */
class PlaybackController(
    private val context: Context,
    private val trackDao: TrackDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val trackerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tracker = PlaybackTracker(trackDao, trackerScope)

    private var mediaController: MediaController? = null
    private var positionJob: Job? = null
    private var trackCatalog: Map<Long, TrackEntity> = emptyMap()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromPlayer(player)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startPositionPolling() else stopPositionPolling()
        }
    }

    fun connect() {
        if (mediaController != null) return
        scope.launch {
            try {
                val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
                val controller = MediaController.Builder(context, token).buildAsync().await()
                mediaController = controller
                controller.addListener(playerListener)
                _state.update { it.copy(isConnected = true) }
                syncFromPlayer(controller)
                if (controller.isPlaying) startPositionPolling()
            } catch (_: Exception) {
                _state.update { it.copy(isConnected = false) }
            }
        }
    }

    fun updateCatalog(tracks: List<TrackEntity>) {
        trackCatalog = tracks.associateBy { it.id }
        val controller = mediaController
        if (controller != null) {
            syncFromPlayer(controller)
        } else {
            val current = _state.value.currentTrack?.let { trackCatalog[it.id] ?: it }
            _state.update { s ->
                s.copy(
                    currentTrack = current,
                    queue = s.queue.map { trackCatalog[it.id] ?: it }
                )
            }
        }
    }

    fun playQueue(tracks: List<TrackEntity>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val controller = mediaController ?: run {
            connect()
            return
        }
        recordSkipIfNeeded(controller)

        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val orderedTracks = if (shuffle && tracks.size > 1) {
            val startTrack = tracks[safeIndex]
            val rest = tracks.filterIndexed { i, _ -> i != safeIndex }.shuffled()
            listOf(startTrack) + rest
        } else {
            tracks
        }

        trackCatalog = trackCatalog + orderedTracks.associateBy { it.id }
        val items = orderedTracks.map(MediaItemMapper::toMediaItem)
        controller.shuffleModeEnabled = shuffle
        controller.setMediaItems(items, 0, 0L)
        if (!shuffle && safeIndex > 0) {
            controller.seekTo(safeIndex, 0L)
        }
        controller.prepare()
        controller.play()

        val activeIndex = if (shuffle) 0 else safeIndex
        val activeTrack = orderedTracks[activeIndex]
        tracker.onTrackStarted(activeTrack.id, activeTrack.durationMs)
        _state.update {
            it.copy(
                currentTrack = activeTrack,
                queue = orderedTracks,
                currentIndex = activeIndex,
                positionMs = 0L,
                durationMs = activeTrack.durationMs,
                shuffleEnabled = shuffle,
                isPlaying = true
            )
        }
    }

    fun playSimilar(seed: TrackEntity, similarTracks: List<TrackEntity>) {
        val queue = listOf(seed) + similarTracks.filter { it.id != seed.id }
        playQueue(queue, startIndex = 0, shuffle = false)
    }

    fun playNext(track: TrackEntity) {
        val controller = mediaController ?: return
        val item = MediaItemMapper.toMediaItem(track)
        if (controller.mediaItemCount == 0) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, item)
        syncFromPlayer(controller)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.mediaItemCount > 0) {
                controller.play()
            }
        }
    }

    fun skipToNext() {
        val controller = mediaController ?: return
        recordSkipIfNeeded(controller)
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0, 0L)
        }
        controller.play()
    }

    fun skipToPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3_000L) {
            controller.seekTo(0L)
            return
        }
        recordSkipIfNeeded(controller)
        if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
        controller.play()
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceIn(0L, controller.duration.coerceAtLeast(0L))
        controller.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        _state.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = next
        _state.update { it.copy(repeatMode = next) }
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        if (index != controller.currentMediaItemIndex) {
            recordSkipIfNeeded(controller)
        }
        controller.seekTo(index, 0L)
        controller.play()
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index !in 0 until controller.mediaItemCount) return
        controller.removeMediaItem(index)
        syncFromPlayer(controller)
    }

    fun release() {
        stopPositionPolling()
        mediaController?.removeListener(playerListener)
        mediaController?.release()
        mediaController = null
        scope.cancel()
        trackerScope.cancel()
    }

    private fun recordSkipIfNeeded(controller: MediaController) {
        val currentId = MediaItemMapper.mediaItemToTrackId(controller.currentMediaItem) ?: return
        val duration = controller.duration.takeIf { it > 0L }
            ?: trackCatalog[currentId]?.durationMs
            ?: 0L
        tracker.onUserSkippedTrack(
            outgoingTrackId = currentId,
            positionMs = controller.currentPosition.coerceAtLeast(0L),
            durationMs = duration
        )
    }

    private fun syncFromPlayer(player: Player) {
        val queue = buildList(player.mediaItemCount) {
            for (i in 0 until player.mediaItemCount) {
                val item = player.getMediaItemAt(i)
                val id = MediaItemMapper.mediaItemToTrackId(item)
                val track = id?.let { trackCatalog[it] } ?: item.toFallbackTrack(id ?: i.toLong())
                add(track)
            }
        }
        val currentIndex = player.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentTrack = if (currentIndex >= 0) queue[currentIndex] else null
        val duration = player.duration.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L

        _state.update {
            it.copy(
                currentTrack = currentTrack,
                queue = queue,
                currentIndex = currentIndex,
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode
            )
        }
    }

    private fun startPositionPolling() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: _state.value.currentTrack?.durationMs
                        ?: 0L
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    val trackId = MediaItemMapper.mediaItemToTrackId(controller.currentMediaItem)
                    if (trackId != null && controller.isPlaying) {
                        tracker.onProgress(trackId, pos, dur)
                    }
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionPolling() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun MediaItem.toFallbackTrack(id: Long): TrackEntity {
        val md = mediaMetadata
        return TrackEntity(
            id = id,
            title = md.title?.toString().orEmpty().ifBlank { "Untitled Track" },
            artist = md.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
            album = md.albumTitle?.toString().orEmpty().ifBlank { "Unknown Album" },
            genre = md.genre?.toString().orEmpty(),
            durationMs = 0L,
            contentUri = localConfiguration?.uri?.toString().orEmpty(),
            albumArtUri = md.artworkUri?.toString().orEmpty(),
            dateAdded = 0L
        )
    }
}
