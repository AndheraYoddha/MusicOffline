package com.musicoffline.app.util

import java.util.Locale
import kotlin.math.roundToInt

object Formatters {
    fun duration(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun bpmLabel(bpm: Float): String = "${bpm.roundToInt()} BPM"

    fun percentLabel(value: Float): String = "${(value.coerceIn(0f, 1f) * 100f).roundToInt()}%"
}
