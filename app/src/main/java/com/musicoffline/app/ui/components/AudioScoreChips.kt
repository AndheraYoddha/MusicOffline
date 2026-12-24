package com.musicoffline.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.musicoffline.app.data.db.TrackEntity
import com.musicoffline.app.ui.theme.AccentAmber
import com.musicoffline.app.ui.theme.AccentCoral
import com.musicoffline.app.ui.theme.AccentLavender
import com.musicoffline.app.ui.theme.PrimaryPeriwinkle
import com.musicoffline.app.ui.theme.SecondaryMint
import com.musicoffline.app.ui.theme.TextSecondary
import com.musicoffline.app.util.Formatters

fun moodColor(moodTag: String): Color = when (moodTag) {
    "High Energy" -> AccentCoral
    "Upbeat" -> AccentAmber
    "Focus" -> SecondaryMint
    "Chill" -> PrimaryPeriwinkle
    "Warm Acoustic" -> AccentLavender
    "Bright Indie" -> AccentAmber
    "Bold & Deep" -> Color(0xFF9E8CFF)
    else -> PrimaryPeriwinkle
}

@Composable
fun ScoreChip(
    text: String,
    accent: Color = PrimaryPeriwinkle,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun TrackScoreSummaryChip(
    track: TrackEntity,
    modifier: Modifier = Modifier
) {
    if (!track.isAnalyzed) {
        ScoreChip(text = "Pending scan", accent = TextSecondary, modifier = modifier)
    } else {
        ScoreChip(
            text = "${Formatters.bpmLabel(track.bpm)} • ${track.moodTag}",
            accent = moodColor(track.moodTag),
            modifier = modifier
        )
    }
}

@Composable
fun AudioMetricBar(
    label: String,
    value: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val clamped = value.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 450),
        label = "metric_$label"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = Formatters.percentLabel(clamped),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(50))
                    .background(accent)
            )
        }
    }
}
