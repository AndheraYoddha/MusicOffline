package com.musicoffline.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.musicoffline.app.ui.theme.PrimaryPeriwinkle
import com.musicoffline.app.ui.theme.SecondaryMint
import com.musicoffline.app.ui.theme.SlateCardElevated

@Composable
fun PermissionBanner(
    hasAudioPermission: Boolean,
    needsNotificationPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onScanLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (hasAudioPermission && !needsNotificationPermission) return

    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        SlateCardElevated,
                        PrimaryPeriwinkle.copy(alpha = 0.14f)
                    )
                )
            )
            .border(1.dp, PrimaryPeriwinkle.copy(alpha = 0.25f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (!hasAudioPermission) Icons.Rounded.LibraryMusic else Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = PrimaryPeriwinkle,
                modifier = Modifier.size(28.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (!hasAudioPermission) {
                        "Grant Audio Access"
                    } else {
                        "Enable Playback Controls"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (!hasAudioPermission) {
                        "MusicOffline stays 100% offline. Allow access to discover your songs and build on-device smart playlists."
                    } else {
                        "Optional: allow notifications so lock-screen and shade playback controls appear cleanly."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onRequestPermissions,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryPeriwinkle,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(if (!hasAudioPermission) "Allow Access" else "Enable Notifications")
            }

            if (hasAudioPermission) {
                OutlinedButton(onClick = onScanLibrary) {
                    Text("Scan Library", color = SecondaryMint)
                }
            }
        }
    }
}
