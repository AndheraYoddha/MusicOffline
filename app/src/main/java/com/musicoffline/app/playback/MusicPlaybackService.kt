package com.musicoffline.app.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.musicoffline.app.MainActivity
import com.musicoffline.app.MusicOfflineApp
import com.musicoffline.app.R
import com.musicoffline.app.data.db.MusicDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Media3 foreground MediaSessionService for reliable offline audio playback
 * with screen-off support, lock-screen controls, and notification controls.
 */
class MusicPlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val trackerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var tracker: PlaybackTracker

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val db = MusicDatabase.getInstance(this)
        tracker = PlaybackTracker(db.trackDao(), trackerScope)

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(MusicOfflineApp.PLAYBACK_CHANNEL_ID)
            .setChannelName(R.string.playback_channel_name)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_music_note_notification)
        setMediaNotificationProvider(notificationProvider)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NONE)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val trackId = MediaItemMapper.mediaItemToTrackId(mediaItem) ?: return
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    val prevIdx = exoPlayer.previousMediaItemIndex
                    if (prevIdx != C.INDEX_UNSET && prevIdx in 0 until exoPlayer.mediaItemCount) {
                        val prevId = MediaItemMapper.mediaItemToTrackId(exoPlayer.getMediaItemAt(prevIdx))
                        if (prevId != null && prevId != trackId) {
                            tracker.onTrackEndedNaturally(prevId)
                        }
                    }
                }
                tracker.onTrackStarted(trackId, exoPlayer.duration.coerceAtLeast(0L))
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    val trackId = MediaItemMapper.mediaItemToTrackId(exoPlayer.currentMediaItem)
                    if (trackId != null) {
                        tracker.onTrackEndedNaturally(trackId)
                    }
                }
            }
        })

        player = exoPlayer

        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        // Poll active playback position while playing to detect 60% play completion.
        serviceScope.launch {
            while (isActive) {
                val current = player
                if (current != null && current.isPlaying) {
                    val trackId = MediaItemMapper.mediaItemToTrackId(current.currentMediaItem)
                    if (trackId != null) {
                        tracker.onProgress(
                            trackId = trackId,
                            positionMs = current.currentPosition.coerceAtLeast(0L),
                            durationMs = current.duration.coerceAtLeast(0L)
                        )
                    }
                }
                delay(1_000L)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        trackerScope.cancel()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }
}
