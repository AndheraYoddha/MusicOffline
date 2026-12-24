package com.musicoffline.app.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.musicoffline.app.data.db.TrackEntity

object MediaItemMapper {

    private const val EXTRA_TRACK_ID = "track_id"
    private const val EXTRA_DURATION_MS = "duration_ms"

    fun toMediaItem(track: TrackEntity): MediaItem {
        val extras = Bundle().apply {
            putLong(EXTRA_TRACK_ID, track.id)
            putLong(EXTRA_DURATION_MS, track.durationMs)
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setGenre(track.genre.ifBlank { null })
            .setArtworkUri(track.albumArtUri.takeIf { it.isNotBlank() }?.let(Uri::parse))
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(Uri.parse(track.contentUri))
            .setMediaMetadata(metadata)
            .build()
    }

    fun mediaItemToTrackId(mediaItem: MediaItem?): Long? {
        if (mediaItem == null) return null
        return mediaItem.mediaId.toLongOrNull()
            ?: mediaItem.mediaMetadata.extras?.getLong(EXTRA_TRACK_ID, -1L)?.takeIf { it > 0L }
    }
}
