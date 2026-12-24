package com.musicoffline.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Strictly offline album-art and palette accent cache.
 * Never performs network access; uses ContentResolver.loadThumbnail (API 29+)
 * and falls back to MediaMetadataRetriever embedded artwork.
 */
object AlbumArtLoader {

    private const val MAX_BITMAP_CACHE_KB = 24 * 1024 // 24 MB
    private const val THUMB_SIZE_PX = 256
    private const val LARGE_SIZE_PX = 640

    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_BITMAP_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val imageBitmapCache = LruCache<String, ImageBitmap>(120)
    private val accentCache = LruCache<String, Color>(160)
    private val missingKeys = mutableSetOf<String>()

    suspend fun loadArtwork(
        context: Context,
        albumArtUri: String,
        contentUri: String,
        large: Boolean = false
    ): ImageBitmap? {
        val targetSize = if (large) LARGE_SIZE_PX else THUMB_SIZE_PX
        val key = "$albumArtUri|$contentUri|$targetSize"

        imageBitmapCache.get(key)?.let { return it }
        synchronized(missingKeys) {
            if (key in missingKeys) return null
        }

        val bitmap = withContext(Dispatchers.IO) {
            decodeBitmap(context, albumArtUri, contentUri, targetSize)
        }

        if (bitmap == null) {
            synchronized(missingKeys) {
                missingKeys.add(key)
            }
            return null
        }

        bitmapCache.put(key, bitmap)
        val imageBitmap = bitmap.asImageBitmap()
        imageBitmapCache.put(key, imageBitmap)
        return imageBitmap
    }

    suspend fun loadAccentColor(
        context: Context,
        albumArtUri: String,
        contentUri: String,
        fallback: Color
    ): Color {
        val cacheKey = "$albumArtUri|$contentUri"
        accentCache.get(cacheKey)?.let { return it }

        val thumbKey = "$albumArtUri|$contentUri|$THUMB_SIZE_PX"
        val bitmap = bitmapCache.get(thumbKey) ?: withContext(Dispatchers.IO) {
            decodeBitmap(context, albumArtUri, contentUri, THUMB_SIZE_PX)
        } ?: return fallback

        val extracted = withContext(Dispatchers.Default) {
            val palette = Palette.from(bitmap).maximumColorCount(12).generate()
            val argb = palette.getVibrantColor(
                palette.getLightVibrantColor(
                    palette.getMutedColor(
                        palette.getDominantColor(0)
                    )
                )
            )
            if (argb != 0) ensureReadableOnDark(Color(argb)) else fallback
        }

        accentCache.put(cacheKey, extracted)
        return extracted
    }

    fun clearMissingCache() {
        synchronized(missingKeys) {
            missingKeys.clear()
        }
    }

    private fun decodeBitmap(
        context: Context,
        albumArtUri: String,
        contentUri: String,
        targetSize: Int
    ): Bitmap? {
        val resolver = context.contentResolver

        // 1. Try MediaStore content thumbnail (works cleanly with scoped storage on API 29+).
        if (contentUri.isNotBlank()) {
            try {
                return resolver.loadThumbnail(
                    Uri.parse(contentUri),
                    Size(targetSize, targetSize),
                    null
                )
            } catch (_: Exception) {
                // Fallback below.
            }
        }

        // 2. Try album art content URI directly.
        if (albumArtUri.isNotBlank()) {
            try {
                return resolver.loadThumbnail(
                    Uri.parse(albumArtUri),
                    Size(targetSize, targetSize),
                    null
                )
            } catch (_: Exception) {
                try {
                    resolver.openInputStream(Uri.parse(albumArtUri))?.use { stream ->
                        return decodeSampledBytes(stream.readBytes(), targetSize)
                    }
                } catch (_: Exception) {
                    // Fallback below.
                }
            }
        }

        // 3. Fallback to embedded ID3/MP4/FLAC cover art via MediaMetadataRetriever.
        if (contentUri.isNotBlank()) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(contentUri))
                val picture = retriever.embeddedPicture ?: return null
                return decodeSampledBytes(picture, targetSize)
            } catch (_: Exception) {
                return null
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

        return null
    }

    private fun decodeSampledBytes(bytes: ByteArray, reqSize: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var inSampleSize = 1
        while ((bounds.outHeight / inSampleSize) > reqSize * 2 &&
            (bounds.outWidth / inSampleSize) > reqSize * 2
        ) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun ensureReadableOnDark(color: Color): Color {
        val luminance = 0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
        return if (luminance < 0.28f) {
            val lift = 0.36f
            Color(
                red = (color.red + (1f - color.red) * lift).coerceIn(0f, 1f),
                green = (color.green + (1f - color.green) * lift).coerceIn(0f, 1f),
                blue = (color.blue + (1f - color.blue) * lift).coerceIn(0f, 1f),
                alpha = 1f
            )
        } else if (luminance > 0.88f) {
            Color(
                red = (color.red * 0.85f).coerceIn(0f, 1f),
                green = (color.green * 0.85f).coerceIn(0f, 1f),
                blue = (color.blue * 0.85f).coerceIn(0f, 1f),
                alpha = 1f
            )
        } else {
            color
        }
    }
}
