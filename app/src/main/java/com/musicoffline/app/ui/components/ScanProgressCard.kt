package com.musicoffline.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.musicoffline.app.ui.theme.SecondaryMint
import com.musicoffline.app.ui.theme.SlateCardElevated
import com.musicoffline.app.work.ScanProgressState

@Composable
fun ScanProgressCard(
    progress: ScanProgressState,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!progress.isScanning) return

    val shape = RoundedCornerShape(18.dp)
    val headline = if (progress.total > 0) {
        "Analyzing ${progress.current} / ${progress.total} tracks..."
    } else {
        "${progress.phase.ifBlank { "Scanning library" }}..."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SlateCardElevated)
            .border(1.dp, SecondaryMint.copy(alpha = 0.25f), shape)
            .padding(start = 14.dp, top = 12.dp, end = 6.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = SecondaryMint,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (progress.currentTitle.isNotBlank()) {
                        Text(
                            text = progress.currentTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Cancel scan",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (progress.total > 0) {
            LinearProgressIndicator(
                progress = { progress.fraction },
                color = SecondaryMint,
                trackColor = SecondaryMint.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
            )
        } else {
            LinearProgressIndicator(
                color = SecondaryMint,
                trackColor = SecondaryMint.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}
