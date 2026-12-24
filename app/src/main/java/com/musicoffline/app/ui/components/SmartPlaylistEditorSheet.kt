package com.musicoffline.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.musicoffline.app.data.db.SmartPlaylistEntity
import com.musicoffline.app.ui.theme.AccentAmber
import com.musicoffline.app.ui.theme.AccentCoral
import com.musicoffline.app.ui.theme.MidnightSurface
import com.musicoffline.app.ui.theme.PrimaryPeriwinkle
import com.musicoffline.app.ui.theme.SecondaryMint
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartPlaylistEditorSheet(
    existing: SmartPlaylistEntity?,
    previewMatchCount: (SmartPlaylistEntity) -> Int,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        name: String,
        description: String,
        minBpm: Float,
        maxBpm: Float,
        minEnergy: Float,
        maxEnergy: Float,
        minBrightness: Float,
        maxBrightness: Float,
        keyword: String
    ) -> Unit,
    onDelete: (SmartPlaylistEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }
    var bpmRange by remember(existing) {
        mutableStateOf((existing?.minBpm ?: 60f)..(existing?.maxBpm ?: 180f))
    }
    var energyRange by remember(existing) {
        mutableStateOf((existing?.minEnergy ?: 0f)..(existing?.maxEnergy ?: 1f))
    }
    var brightnessRange by remember(existing) {
        mutableStateOf((existing?.minBrightness ?: 0f)..(existing?.maxBrightness ?: 1f))
    }
    var keyword by remember(existing) { mutableStateOf(existing?.keyword.orEmpty()) }

    val draftRule = SmartPlaylistEntity(
        id = existing?.id ?: 0L,
        name = name,
        description = description,
        minBpm = bpmRange.start,
        maxBpm = bpmRange.endInclusive,
        minEnergy = energyRange.start,
        maxEnergy = energyRange.endInclusive,
        minBrightness = brightnessRange.start,
        maxBrightness = brightnessRange.endInclusive,
        keyword = keyword
    )
    val matchCount = previewMatchCount(draftRule)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MidnightSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "New Smart Playlist" else "Edit Smart Playlist",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                ScoreChip(
                    text = "$matchCount matches",
                    accent = SecondaryMint
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Playlist Name") },
                placeholder = { Text("e.g., Sunset Run, Indie Focus") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // BPM range slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tempo (BPM)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${bpmRange.start.roundToInt()} – ${bpmRange.endInclusive.roundToInt()} BPM",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryPeriwinkle
                    )
                }
                RangeSlider(
                    value = bpmRange,
                    onValueChange = { bpmRange = it },
                    valueRange = 60f..180f,
                    colors = SliderDefaults.colors(
                        thumbColor = PrimaryPeriwinkle,
                        activeTrackColor = PrimaryPeriwinkle
                    )
                )
            }

            // Energy range slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Energy", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${(energyRange.start * 100).roundToInt()}% – ${(energyRange.endInclusive * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentCoral
                    )
                }
                RangeSlider(
                    value = energyRange,
                    onValueChange = { energyRange = it },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = AccentCoral,
                        activeTrackColor = AccentCoral
                    )
                )
            }

            // Brightness range slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Brightness", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${(brightnessRange.start * 100).roundToInt()}% – ${(brightnessRange.endInclusive * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentAmber
                    )
                }
                RangeSlider(
                    value = brightnessRange,
                    onValueChange = { brightnessRange = it },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = AccentAmber,
                        activeTrackColor = AccentAmber
                    )
                )
            }

            OutlinedTextField(
                value = keyword,
                onValueChange = { keyword = it },
                label = { Text("Keyword / Genre Filter (optional)") },
                placeholder = { Text("e.g., Rock, Lo-fi, Piano, Artist") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing != null) {
                    OutlinedButton(
                        onClick = { onDelete(existing) },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentCoral),
                        modifier = Modifier.weight(0.45f)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Text(" Delete")
                    }
                }

                Button(
                    onClick = {
                        onSave(
                            existing?.id,
                            name,
                            description,
                            bpmRange.start,
                            bpmRange.endInclusive,
                            energyRange.start,
                            energyRange.endInclusive,
                            brightnessRange.start,
                            brightnessRange.endInclusive,
                            keyword
                        )
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryPeriwinkle,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (existing == null) "Create Playlist" else "Save Changes")
                }
            }
        }
    }
}
