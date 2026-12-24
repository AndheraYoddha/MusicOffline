package com.musicoffline.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.musicoffline.app.data.db.TrackEntity
import com.musicoffline.app.data.media.AlbumArtLoader
import kotlin.math.abs

@Composable
fun AlbumArtImage(
    track: TrackEntity,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    large: Boolean = false
) {
    val context = LocalContext.current
    val bitmapState = produceState<ImageBitmap?>(
        initialValue = null,
        key1 = track.albumArtUri,
        key2 = track.contentUri,
        key3 = large
    ) {
        value = AlbumArtLoader.loadArtwork(
            context = context,
            albumArtUri = track.albumArtUri,
            contentUri = track.contentUri,
            large = large
        )
    }

    val shape = RoundedCornerShape(cornerRadius)
    val image = bitmapState.value

    Box(
        modifier = modifier
            .clip(shape)
            .background(fallbackGradientFor(track)),
        contentAlignment = Alignment.Center
    ) {
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = "${track.title} album art",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(if (large) 72.dp else 24.dp)
            )
        }
    }
}

private fun fallbackGradientFor(track: TrackEntity): Brush {
    val palettes = listOf(
        listOf(Color(0xFF283593), Color(0xFF00838F)),
        listOf(Color(0xFF5E35B1), Color(0xFFD81B60)),
        listOf(Color(0xFF00695C), Color(0xFF2E7D32)),
        listOf(Color(0xFF3949AB), Color(0xFF5C6BC0)),
        listOf(Color(0xFFE65100), Color(0xFFAD1457)),
        listOf(Color(0xFF1E3C72), Color(0xFF2A5298)),
        listOf(Color(0xFF373B44), Color(0xFF4286F4))
    )
    val hash = abs((track.title + track.artist + track.moodTag).hashCode())
    val colors = palettes[hash % palettes.size]
    return Brush.linearGradient(colors)
}
