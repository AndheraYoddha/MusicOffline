package com.musicoffline.app

import com.musicoffline.app.audio.DspSignalProcessor
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class DspSignalProcessorTest {

    @Test
    fun extractsTempoAndNormalizedFeaturesFromPulseTrack() {
        val sampleRate = 22_050
        val seconds = 12
        val targetBpm = 120f
        val beatPeriodSamples = (sampleRate * 60f / targetBpm)
        val samples = FloatArray(sampleRate * seconds)

        for (i in samples.indices) {
            val posInBeat = (i % beatPeriodSamples) / sampleRate
            val kickEnv = exp(-posInBeat * 18f)
            val carrier = sin(2.0 * PI * 220.0 * i / sampleRate).toFloat()
            val sparkle = 0.25f * sin(2.0 * PI * 2400.0 * i / sampleRate).toFloat()
            samples[i] = ((carrier + sparkle) * kickEnv * 0.85f).coerceIn(-1f, 1f)
        }

        val features = DspSignalProcessor.computeFeatures(samples, sampleRate)
        assertTrue("Expected BPM near 120 but got ${features.bpm}", features.bpm in 114f..126f)
        assertTrue("Energy out of range: ${features.energy}", features.energy in 0f..1f)
        assertTrue("Brightness out of range: ${features.brightness}", features.brightness in 0f..1f)
        assertTrue("Dynamics out of range: ${features.dynamics}", features.dynamics in 0f..1f)
        assertTrue("Mood tag should not be blank", features.moodTag.isNotBlank())
    }

    @Test
    fun handlesSilenceSafely() {
        val silent = FloatArray(22_050 * 4)
        val features = DspSignalProcessor.computeFeatures(silent, 22_050)
        assertTrue(features.bpm in 60f..180f)
        assertTrue(features.energy < 0.2f)
    }
}
