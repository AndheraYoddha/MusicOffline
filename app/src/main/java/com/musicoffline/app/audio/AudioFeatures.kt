package com.musicoffline.app.audio

data class AudioFeatures(
    val bpm: Float,
    val energy: Float,
    val brightness: Float,
    val dynamics: Float,
    val moodTag: String
) {
    companion object {
        val DEFAULT = AudioFeatures(
            bpm = 108f,
            energy = 0.45f,
            brightness = 0.45f,
            dynamics = 0.45f,
            moodTag = "Warm Acoustic"
        )
    }
}

object MoodClassifier {
    fun classify(
        bpm: Float,
        energy: Float,
        brightness: Float,
        dynamics: Float
    ): String = when {
        energy >= 0.65f && bpm >= 115f -> "High Energy"
        energy >= 0.55f && brightness >= 0.55f && bpm >= 100f -> "Upbeat"
        energy <= 0.42f && bpm <= 102f && brightness <= 0.52f -> "Chill"
        energy in 0.30f..0.65f && dynamics <= 0.52f -> "Focus"
        brightness <= 0.45f && dynamics >= 0.52f -> "Warm Acoustic"
        energy >= 0.60f && brightness < 0.45f -> "Bold & Deep"
        brightness >= 0.62f -> "Bright Indie"
        bpm <= 96f -> "Laid-Back"
        else -> "Balanced Groove"
    }
}
