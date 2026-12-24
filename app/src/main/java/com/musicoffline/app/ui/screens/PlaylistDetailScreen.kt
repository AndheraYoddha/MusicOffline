package com.musicoffline.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.musicoffline.app.data.db.TrackEntity
import com.musicoffline.app.ui.components.ScoreChip
import com.musicoffline.app.ui.components.TrackRow
import com.musicoffline.app.ui.theme.AccentCoral
import com.musicoffline.app.ui.theme.ObsidianBg

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistDetailScreen(
    title: String,
    subtitle: String,
    ruleChips: List<String>,
    tracks: List<TrackEntity>,
    headerAccent: Color,
    currentTrackId: Long?,
    isCustom: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffleAll: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    onPlayTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onPlaySimilar: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    bottomPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(
            bottom = bottomPadding.calculateBottomPadding() + 24.dp
        )
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                headerAccent.copy(alpha = 0.28f),
                                ObsidianBg
                            )
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    if (isCustom) {
                        Row {
                            if (onEdit != null) {
                                IconButton(onClick = onEdit) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit playlist")
                                }
                            }
                            if (onDelete != null) {
                                IconButton(onClick = onDelete) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete playlist",
                                        tint = AccentCoral
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$subtitle • ${tracks.size} tracks",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        ruleChips.forEach { chip ->
                            ScoreChip(text = chip, accent = headerAccent)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onPlayAll,
                        enabled = tracks.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = headerAccent,
                            contentColor = ObsidianBg
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Text(" Play All")
                    }

                    OutlinedButton(
                        onClick = onShuffleAll,
                        enabled = tracks.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null)
                        Text(" Shuffle")
                    }
                }
            }
        }

        if (tracks.isEmpty()) {
            item {
                Text(
                    text = "No analyzed tracks match these rules yet. Scan your library or relax the playlist sliders.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            items(tracks, key = { "detail_${it.id}" }) { track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    accentColor = headerAccent,
                    onClick = { onPlayTrack(track, tracks) },
                    onPlaySimilar = { onPlaySimilar(track) },
                    onPlayNext = { onPlayNext(track) },
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}
