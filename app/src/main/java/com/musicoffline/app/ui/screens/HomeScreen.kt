package com.musicoffline.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.musicoffline.app.data.db.TrackEntity
import com.musicoffline.app.domain.SmartPreset
import com.musicoffline.app.ui.components.AlbumArtImage
import com.musicoffline.app.ui.components.PermissionBanner
import com.musicoffline.app.ui.components.ScanProgressCard
import com.musicoffline.app.ui.components.ScoreChip
import com.musicoffline.app.ui.components.TrackRow
import com.musicoffline.app.ui.components.moodColor
import com.musicoffline.app.ui.state.LibraryUiState
import com.musicoffline.app.ui.theme.PrimaryPeriwinkle
import com.musicoffline.app.ui.theme.SecondaryMint
import com.musicoffline.app.ui.theme.SlateSurfaceVariant

fun presetIcon(preset: SmartPreset): ImageVector = when (preset) {
    SmartPreset.WORKOUT -> Icons.Rounded.FitnessCenter
    SmartPreset.CHILL_LATE_NIGHT -> Icons.Rounded.Bedtime
    SmartPreset.FOCUS_FLOW -> Icons.Rounded.Headphones
    SmartPreset.UPBEAT_DRIVE -> Icons.Rounded.DirectionsCar
    SmartPreset.FRESH_DISCOVERY -> Icons.Rounded.Explore
}

@Composable
fun HomeScreen(
    uiState: LibraryUiState,
    currentTrackId: Long?,
    accentColor: Color,
    hasAudioPermission: Boolean,
    needsNotificationPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onScanLibrary: () -> Unit,
    onCancelScan: () -> Unit,
    onOpenPreset: (SmartPreset) -> Unit,
    onPlayPreset: (SmartPreset) -> Unit,
    onPlayTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onPlaySimilar: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    bottomPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = 16.dp,
            bottom = bottomPadding.calculateBottomPadding() + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "MusicOffline",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (uiState.totalCount > 0) {
                            "100% offline • ${uiState.analyzedCount}/${uiState.totalCount} analyzed"
                        } else {
                            "100% offline • on-device AI mixes"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (hasAudioPermission) {
                    IconButton(
                        onClick = onScanLibrary,
                        enabled = !uiState.scanProgress.isScanning
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Scan library",
                            tint = if (uiState.scanProgress.isScanning) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                SecondaryMint
                            }
                        )
                    }
                }
            }
        }

        // Permission prompt
        if (!hasAudioPermission || needsNotificationPermission) {
            item {
                PermissionBanner(
                    hasAudioPermission = hasAudioPermission,
                    needsNotificationPermission = needsNotificationPermission,
                    onRequestPermissions = onRequestPermissions,
                    onScanLibrary = onScanLibrary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Active scan progress
        if (uiState.scanProgress.isScanning) {
            item {
                ScanProgressCard(
                    progress = uiState.scanProgress,
                    onCancel = onCancelScan,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Empty library callout
        if (hasAudioPermission && uiState.allTracks.isEmpty() && !uiState.scanProgress.isScanning) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(SlateSurfaceVariant)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = PrimaryPeriwinkle,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Your offline library is empty",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Add MP3, FLAC, M4A, WAV, or OGG files to your device and scan them to generate on-device mood scorecards.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(onClick = onScanLibrary) {
                        Text("Scan Library")
                    }
                }
            }
        }

        // Suggested For You horizontal carousel
        if (uiState.suggestedTracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Suggested For You",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.suggestedTracks, key = { it.id }) { track ->
                            SuggestedTrackCard(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                accentColor = accentColor,
                                onClick = { onPlayTrack(track, uiState.suggestedTracks) }
                            )
                        }
                    }
                }
            }
        }

        // 5 built-in Smart Presets quick-launch grid
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Smart Presets",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                val presets = SmartPreset.entries
                val rows = presets.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowPresets.forEach { preset ->
                                val count = uiState.presetTracks[preset]?.size ?: 0
                                PresetQuickCard(
                                    preset = preset,
                                    trackCount = count,
                                    onOpen = { onOpenPreset(preset) },
                                    onQuickPlay = { onPlayPreset(preset) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowPresets.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Recently Played
        if (uiState.recentlyPlayed.isNotEmpty()) {
            item {
                Text(
                    text = "Recently Played",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(uiState.recentlyPlayed, key = { "recent_${it.id}" }) { track ->
                TrackRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    accentColor = accentColor,
                    onClick = { onPlayTrack(track, uiState.recentlyPlayed) },
                    onPlaySimilar = { onPlaySimilar(track) },
                    onPlayNext = { onPlayNext(track) },
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SuggestedTrackCard(
    track: TrackEntity,
    isCurrent: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(SlateSurfaceVariant)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AlbumArtImage(
                track = track,
                cornerRadius = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${track.title}",
                    tint = if (isCurrent) accentColor else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) accentColor else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (track.isAnalyzed) {
                ScoreChip(
                    text = track.moodTag,
                    accent = moodColor(track.moodTag)
                )
            }
        }
    }
}

@Composable
private fun PresetQuickCard(
    preset: SmartPreset,
    trackCount: Int,
    onOpen: () -> Unit,
    onQuickPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val presetColor = Color(preset.accentHex)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        presetColor.copy(alpha = 0.24f),
                        SlateSurfaceVariant
                    )
                )
            )
            .clickable(onClick = onOpen)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(presetColor.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = presetIcon(preset),
                        contentDescription = null,
                        tint = presetColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .clickable(onClick = onQuickPlay),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play ${preset.title}",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$trackCount tracks",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
