package com.musicoffline.app.data.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.musicoffline.app.data.db.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreScanner(private val context: Context) {

    suspend fun scanLocalAudio(): List<TrackEntity> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val legacyGenreMap = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            loadLegacyGenreMap()
        } else {
            emptyMap()
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(MIN_DURATION_MS.toString())
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val results = mutableListOf<TrackEntity>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

        try {
            resolver.query(collection, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol).orEmpty() else ""
                    if (!isSupportedFormat(mime, displayName)) continue

                    val id = cursor.getLong(idCol)
                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "Untitled Track" }
                    val title = rawTitle.ifBlank { fallbackTitle }

                    val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist

                    val rawAlbum = cursor.getString(albumCol).orEmpty().trim()
                    val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "Unknown Album" else rawAlbum

                    val albumId = cursor.getLong(albumIdCol)
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val dateAdded = cursor.getLong(dateAddedCol)

                    val genre = when {
                        genreCol >= 0 -> cursor.getString(genreCol).orEmpty().trim()
                        else -> legacyGenreMap[id].orEmpty()
                    }

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val albumArtUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId).toString()
                    } else {
                        ""
                    }

                    results.add(
                        TrackEntity(
                            id = id,
                            title = title,
                            artist = artist,
                            album = album,
                            genre = genre,
                            durationMs = durationMs,
                            contentUri = contentUri.toString(),
                            albumArtUri = albumArtUri,
                            dateAdded = dateAdded
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        } catch (_: Exception) {
            return@withContext results
        }

        results
    }

    private fun isSupportedFormat(mimeType: String, displayName: String): Boolean {
        val ext = displayName.substringAfterLast('.', "").lowercase()
        if (ext in SUPPORTED_EXTENSIONS) return true
        val lowerMime = mimeType.lowercase()
        if (lowerMime in SUPPORTED_MIME_TYPES) return true
        return false
    }

    private fun loadLegacyGenreMap(): Map<Long, String> {
        val map = mutableMapOf<Long, String>()
        val resolver = context.contentResolver
        try {
            val genreProjection = arrayOf(
                MediaStore.Audio.Genres._ID,
                MediaStore.Audio.Genres.NAME
            )
            resolver.query(
                MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                genreProjection,
                null,
                null,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
                while (cursor.moveToNext()) {
                    val genreId = cursor.getLong(idCol)
                    val genreName = cursor.getString(nameCol).orEmpty().trim()
                    if (genreName.isBlank()) continue
                    val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                    resolver.query(
                        membersUri,
                        arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID),
                        null,
                        null,
                        null
                    )?.use { membersCursor ->
                        val audioIdCol = membersCursor.getColumnIndex(MediaStore.Audio.Genres.Members.AUDIO_ID)
                        if (audioIdCol >= 0) {
                            while (membersCursor.moveToNext()) {
                                map.putIfAbsent(membersCursor.getLong(audioIdCol), genreName)
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Genre lookup is optional metadata; ignore OEM provider quirks.
        }
        return map
    }

    companion object {
        private const val MIN_DURATION_MS = 5_000L

        private val SUPPORTED_EXTENSIONS = setOf("mp3", "flac", "m4a", "wav", "ogg")

        private val SUPPORTED_MIME_TYPES = setOf(
            "audio/mpeg",
            "audio/mp3",
            "audio/flac",
            "audio/x-flac",
            "audio/mp4",
            "audio/m4a",
            "audio/x-m4a",
            "audio/mp4a-latm",
            "audio/aac",
            "audio/wav",
            "audio/x-wav",
            "audio/wave",
            "audio/vnd.wave",
            "audio/ogg",
            "application/ogg",
            "audio/vorbis",
            "audio/opus"
        )
    }
}
