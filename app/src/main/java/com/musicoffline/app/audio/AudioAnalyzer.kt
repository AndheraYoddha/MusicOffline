package com.musicoffline.app.audio

import android.content.Context
import android.net.Uri

/**
 * Clean abstraction for on-device audio analysis.
 * v1 uses [DspAudioAnalyzer] (pure MediaExtractor + MediaCodec DSP).
 * A LiteRT / `.tflite` classifier can be plugged in later as v2 without changing callers.
 */
interface AudioAnalyzer {
    val version: Int

    suspend fun analyze(
        context: Context,
        contentUri: Uri,
        durationMs: Long
    ): AudioFeatures
}
