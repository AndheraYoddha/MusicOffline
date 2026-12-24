package com.musicoffline.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.musicoffline.app.data.db.SmartPlaylistEntity
import com.musicoffline.app.domain.SmartPreset
import com.musicoffline.app.ui.components.ScoreChip
import com.musicoffline.app.ui.state.LibraryUiState
import com.musicoffline.app.ui.theme.AccentAmber
import com.musicoffline.app.ui.theme.AccentCoral
import com.musicoffline.app.ui.theme.PrimaryPeriwinkle
import com.musicoffline.app.ui.theme.SecondaryMint
import com.musicoffline.app.ui.theme.SlateSurfaceVariant
import kotlin.math.roundToInt

@Composable
fun PlaylistsScreen(
    uiState: LibraryUiState,
    accentColor: Color,
    onNewSmartPlaylist: () -> Unit,
    onOpenPreset: (SmartPreset) -> Unit,
    onPlayPreset: (SmartPreset) -> Unit,
    onOpenCustom: (SmartPlaylistEntity) -> Unit,
    onPlayCustom: (SmartPlaylistEntity) -> Unit,
    onEditCustom: (SmartPlaylistEntity) -> Unit,
    onDeleteCustom: (SmartPlaylistEntity) -> Unit,
    bottomPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 16.dp,
            bottom = bottomPadding.calculateBottomPadding() + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Playlists",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Button(
                    onClick = onNewSmartPlaylist,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentColor,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" New Smart Playlist")
                }
            }
        }

        // Built-in presets
        item {
            Text(
                text = "Built-In Smart Presets",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        items(SmartPreset.entries, key = { it.id }) { preset ->
            val count = uiState.presetTracks[preset]?.size ?: 0
            val color = Color(preset.accentHex)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                color.copy(alpha = 0.20f),
                                SlateSurfaceVariant
                            )
                        )
                    )
                    .clickable { onOpenPreset(preset) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(color.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = presetIcon(preset),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = preset.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = preset.ruleSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$count matching tracks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onPlayPreset(preset) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play ${preset.title}",
                        tint = Color.White
                    )
                }
            }
        }

        // Custom Smart Playlists
        item {
            Text(
                text = "Custom Smart Playlists",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        if (uiState.customPlaylists.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SlateSurfaceVariant)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = SecondaryMint
                        )
                        Text(
                            text = "No custom rules yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Create dynamic playlists with custom BPM, energy, brightness, and genre filters that auto-update as new songs arrive.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(uiState.customPlaylists, key = { "custom_${it.id}" }) { playlist ->
                val count = uiState.customPlaylistTracks[playlist.id]?.size ?: 0
                CustomPlaylistCard(
                    playlist = playlist,
                    trackCount = count,
                    onOpen = { onOpenCustom(playlist) },
                    onPlay = { onPlayCustom(playlist) },
                    onEdit = { onEditCustom(playlist) },
                    onDelete = { onDeleteCustom(playlist) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomPlaylistCard(
    playlist: SmartPlaylistEntity,
    trackCount: Int,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SlateSurfaceVariant)
            .clickable(onClick = onOpen)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (playlist.description.isNotBlank()) {
                        "${playlist.description} • $trackCount tracks"
                    } else {
                        "$trackCount matching tracks"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onPlay) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = SecondaryMint)
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = PrimaryPeriwinkle)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = AccentCoral)
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ScoreChip(
                text = "${playlist.minBpm.roundToInt()}–${playlist.maxBpm.roundToInt()} BPM",
                accent = PrimaryPeriwinkle
            )
            ScoreChip(
                text = "E ${(playlist.minEnergy * 100).roundToInt()}–${(playlist.maxEnergy * 100).roundToInt()}%",
                accent = AccentCoral
            )
            ScoreChip(
                text = "B ${(playlist.minBrightness * 100).roundToInt()}–${(playlist.maxBrightness * 100).roundToInt()}%",
                accent = AccentAmber
            )
            if (playlist.keyword.isNotBlank()) {
                ScoreChip(text = playlist.keyword, accent = SecondaryMint)
            }
        }
    }
}
