package com.musicoffline.app.playback

import com.musicoffline.app.data.db.TrackDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Persists lightweight behavioral signals to Room:
 * - Increments [playCount] and updates [lastPlayedAt] once playback passes 60%.
 * - Increments [skipCount] if the user skips away within the first 25% of playback.
 */
class PlaybackTracker(
    private val trackDao: TrackDao,
    private val scope: CoroutineScope
) {
    private var activeTrackId: Long? = null
    private var activeDurationMs: Long = 0L
    private var maxPositionMs: Long = 0L
    private var playCountedForSession: Boolean = false

    fun onTrackStarted(trackId: Long, durationMs: Long) {
        activeTrackId = trackId
        activeDurationMs = durationMs.coerceAtLeast(0L)
        maxPositionMs = 0L
        playCountedForSession = false

        scope.launch {
            trackDao.updateLastPlayedAt(trackId, System.currentTimeMillis())
        }
    }

    fun onProgress(trackId: Long, positionMs: Long, durationMs: Long) {
        if (activeTrackId != trackId) {
            onTrackStarted(trackId, durationMs)
        }
        if (durationMs > 0L) activeDurationMs = durationMs
        if (positionMs > maxPositionMs) maxPositionMs = positionMs

        if (!playCountedForSession && activeDurationMs >= MIN_TRACK_DURATION_FOR_STATS_MS) {
            val ratio = positionMs.toFloat() / activeDurationMs.toFloat()
            if (ratio >= PLAY_THRESHOLD_RATIO) {
                playCountedForSession = true
                scope.launch {
                    trackDao.incrementPlayCount(trackId, System.currentTimeMillis())
                }
            }
        }
    }

    fun onUserSkippedTrack(outgoingTrackId: Long, positionMs: Long, durationMs: Long) {
        val effectiveDuration = if (durationMs > 0L) durationMs else activeDurationMs
        val effectivePosition = if (activeTrackId == outgoingTrackId) {
            maxOf(positionMs, maxPositionMs)
        } else {
            positionMs
        }

        if (effectiveDuration >= MIN_TRACK_DURATION_FOR_STATS_MS && !playCountedForSession) {
            val ratio = effectivePosition.toFloat() / effectiveDuration.toFloat()
            if (ratio in 0f..SKIP_THRESHOLD_RATIO) {
                scope.launch {
                    trackDao.incrementSkipCount(outgoingTrackId)
                }
            }
        }
    }

    fun onTrackEndedNaturally(trackId: Long) {
        if (!playCountedForSession) {
            playCountedForSession = true
            scope.launch {
                trackDao.incrementPlayCount(trackId, System.currentTimeMillis())
            }
        }
    }

    companion object {
        const val PLAY_THRESHOLD_RATIO = 0.60f
        const val SKIP_THRESHOLD_RATIO = 0.25f
        private const val MIN_TRACK_DURATION_FOR_STATS_MS = 5_000L
    }
}
