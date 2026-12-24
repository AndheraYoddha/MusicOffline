package com.musicoffline.app.audio

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * v1 strictly offline DSP audio analyzer.
 * Decodes up to ~15 seconds from the middle of a track via Android's built-in
 * MediaExtractor + MediaCodec, downmixes PCM to mono, and extracts BPM, Energy,
 * Brightness, Dynamics, and a readable mood tag.
 */
class DspAudioAnalyzer : AudioAnalyzer {

    override val version: Int = ANALYZER_VERSION

    override suspend fun analyze(
        context: Context,
        contentUri: Uri,
        durationMs: Long
    ): AudioFeatures = withContext(Dispatchers.Default) {
        try {
            val decoded = decodeMiddleSlice(context, contentUri, durationMs)
                ?: return@withContext AudioFeatures.DEFAULT
            DspSignalProcessor.computeFeatures(decoded.samples, decoded.sampleRate)
        } catch (_: Exception) {
            // Corrupt or unsupported codecs should never interrupt background library scans.
            AudioFeatures.DEFAULT
        }
    }

    private suspend fun decodeMiddleSlice(
        context: Context,
        contentUri: Uri,
        durationMs: Long
    ): DecodedAudio? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, contentUri, null)
            val audioTrackIndex = findAudioTrackIndex(extractor)
            if (audioTrackIndex < 0) return null

            extractor.selectTrack(audioTrackIndex)
            val inputFormat = extractor.getTrackFormat(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null

            var sampleRate = inputFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44100)
            var channelCount = inputFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1).coerceAtLeast(1)
            var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

            val formatDurationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                durationMs * 1_000L
            }

            // Seek to the middle window so intros/outros do not skew tempo or energy.
            val startUs = if (formatDurationUs > TARGET_SLICE_US + 2_000_000L) {
                (formatDurationUs - TARGET_SLICE_US) / 2L
            } else {
                0L
            }
            if (startUs > 0L) {
                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val maxSamples = sampleRate * TARGET_SLICE_SECONDS
            var collected = FloatArray(min(maxSamples, 48_000 * TARGET_SLICE_SECONDS))
            var sampleCount = 0
            var inputDone = false
            var outputDone = false
            var iterations = 0

            while (!outputDone && sampleCount < maxSamples && iterations < MAX_DECODE_ITERATIONS) {
                currentCoroutineContext().ensureActive()
                iterations++

                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        if (inputBuffer != null) {
                            val readSize = extractor.readSampleData(inputBuffer, 0)
                            if (readSize < 0) {
                                codec.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val sampleTimeUs = extractor.sampleTime
                                codec.queueInputBuffer(inputIndex, 0, readSize, sampleTimeUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, CODEC_TIMEOUT_US)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        sampleRate = outFmt.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                            .coerceIn(8_000, 192_000)
                        channelCount = outFmt.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, channelCount)
                            .coerceIn(1, 8)
                        pcmEncoding = outFmt.getIntegerOrDefault(
                            MediaFormat.KEY_PCM_ENCODING,
                            AudioFormat.ENCODING_PCM_16BIT
                        )
                    }

                    outputIndex >= 0 -> {
                        val outputBuffer = codec.getOutputBuffer(outputIndex)
                        if (outputBuffer != null && bufferInfo.size > 0) {
                            outputBuffer.position(bufferInfo.offset)
                            outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val chunk = pcmBufferToMonoFloats(
                                buffer = outputBuffer,
                                channelCount = channelCount,
                                pcmEncoding = pcmEncoding
                            )
                            val remaining = collected.size - sampleCount
                            val copyLen = min(remaining, chunk.size)
                            if (copyLen > 0) {
                                System.arraycopy(chunk, 0, collected, sampleCount, copyLen)
                                sampleCount += copyLen
                            }
                        }
                        val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        codec.releaseOutputBuffer(outputIndex, false)
                        if (isEos) outputDone = true
                    }
                }
            }

            if (sampleCount < sampleRate) {
                return null
            }

            val trimmed = if (sampleCount < collected.size) collected.copyOf(sampleCount) else collected
            return DecodedAudio(trimmed, sampleRate)
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            try {
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }

    private fun MediaFormat.getIntegerOrDefault(key: String, defaultValue: Int): Int {
        return if (containsKey(key)) getInteger(key) else defaultValue
    }

    private fun pcmBufferToMonoFloats(
        buffer: java.nio.ByteBuffer,
        channelCount: Int,
        pcmEncoding: Int
    ): FloatArray {
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        val channels = max(1, channelCount)
        return when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val floatBuf = buffer.asFloatBuffer()
                val totalFloats = floatBuf.remaining()
                val frames = totalFloats / channels
                val mono = FloatArray(frames)
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        sum += floatBuf.get(f * channels + c)
                    }
                    mono[f] = (sum / channels).coerceIn(-1f, 1f)
                }
                mono
            }

            AudioFormat.ENCODING_PCM_8BIT -> {
                val totalBytes = buffer.remaining()
                val frames = totalBytes / channels
                val mono = FloatArray(frames)
                val base = buffer.position()
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        val unsigned = buffer.get(base + f * channels + c).toInt() and 0xFF
                        sum += (unsigned - 128) / 128f
                    }
                    mono[f] = (sum / channels).coerceIn(-1f, 1f)
                }
                mono
            }

            else -> {
                val shortBuf = buffer.asShortBuffer()
                val totalShorts = shortBuf.remaining()
                val frames = totalShorts / channels
                val mono = FloatArray(frames)
                for (f in 0 until frames) {
                    var sum = 0f
                    for (c in 0 until channels) {
                        sum += shortBuf.get(f * channels + c) / 32768f
                    }
                    mono[f] = (sum / channels).coerceIn(-1f, 1f)
                }
                mono
            }
        }
    }

    private class DecodedAudio(val samples: FloatArray, val sampleRate: Int)

    companion object {
        const val ANALYZER_VERSION = 1
        private const val TARGET_SLICE_SECONDS = 15
        private const val TARGET_SLICE_US = TARGET_SLICE_SECONDS * 1_000_000L
        private const val CODEC_TIMEOUT_US = 10_000L
        private const val MAX_DECODE_ITERATIONS = 4_000
    }
}

/**
 * Pure JVM-testable DSP math for tempo, energy, brightness, and dynamics extraction.
 */
internal object DspSignalProcessor {

    fun computeFeatures(samples: FloatArray, sampleRate: Int): AudioFeatures {
        if (samples.size < max(1024, sampleRate / 2) || sampleRate <= 0) {
            return AudioFeatures.DEFAULT
        }

        var sumSq = 0.0
        var peak = 0f
        var zeroCrossings = 0
        var diffSumSq = 0.0
        var prev = samples[0]

        for (i in samples.indices) {
            val s = samples[i]
            val absS = abs(s)
            if (absS > peak) peak = absS
            sumSq += s * s
            if (i > 0) {
                if ((s >= 0f && prev < 0f) || (s < 0f && prev >= 0f)) {
                    zeroCrossings++
                }
                val diff = s - prev
                diffSumSq += diff * diff
                prev = s
            }
        }

        val rms = sqrt(sumSq / samples.size).toFloat()
        if (rms < 1e-4f) {
            return AudioFeatures(
                bpm = 90f,
                energy = 0.05f,
                brightness = 0.15f,
                dynamics = 0.15f,
                moodTag = MoodClassifier.classify(90f, 0.05f, 0.15f, 0.15f)
            )
        }

        // 1. Normalized RMS energy via perceptual dBFS window [-38 dBFS, -6 dBFS].
        val dbfs = 20f * log10(rms + 1e-6f)
        val energy = ((dbfs + 38f) / 32f).coerceIn(0f, 1f)

        // 2. Brightness from zero-crossing frequency + first-difference high-freq energy ratio.
        val zcrPerSecond = zeroCrossings.toFloat() * sampleRate / samples.size.toFloat()
        val zcrNorm = ((zcrPerSecond - 350f) / 3_600f).coerceIn(0f, 1f)
        val diffRms = sqrt(diffSumSq / max(1, samples.size - 1)).toFloat()
        val hfRatio = diffRms / (rms + 1e-6f)
        val hfNorm = ((hfRatio - 0.10f) / 0.85f).coerceIn(0f, 1f)
        val brightness = (0.5f * zcrNorm + 0.5f * hfNorm).coerceIn(0f, 1f)

        // 3. Envelope frames (~50 Hz) used for both BPM and short-term dynamics.
        val hopSize = max(1, sampleRate / ENVELOPE_FPS)
        val frameCount = samples.size / hopSize
        val envelope = FloatArray(frameCount)
        var envSum = 0f
        var activeCrestSum = 0f
        var activeFrames = 0

        for (f in 0 until frameCount) {
            val start = f * hopSize
            var fSumSq = 0.0
            var fPeak = 0f
            for (j in 0 until hopSize) {
                val s = samples[start + j]
                val a = abs(s)
                if (a > fPeak) fPeak = a
                fSumSq += s * s
            }
            val fRms = sqrt(fSumSq / hopSize).toFloat()
            envelope[f] = fRms
            envSum += fRms
            if (fRms > rms * 0.25f) {
                activeCrestSum += (fPeak / (fRms + 1e-6f))
                activeFrames++
            }
        }

        // 4. Dynamics: blend crest factor (punch) and envelope coefficient of variation.
        val meanEnv = envSum / max(1, frameCount)
        var envVar = 0.0
        for (e in envelope) {
            val d = e - meanEnv
            envVar += d * d
        }
        val envStd = sqrt(envVar / max(1, frameCount)).toFloat()
        val cov = envStd / (meanEnv + 1e-6f)
        val globalCrest = peak / (rms + 1e-6f)
        val avgFrameCrest = if (activeFrames > 0) activeCrestSum / activeFrames else globalCrest
        val blendedCrest = 0.65f * avgFrameCrest + 0.35f * globalCrest
        val crestNorm = ((blendedCrest - 1.8f) / 6.5f).coerceIn(0f, 1f)
        val covNorm = ((cov - 0.12f) / 0.80f).coerceIn(0f, 1f)
        val dynamics = (0.55f * crestNorm + 0.45f * covNorm).coerceIn(0f, 1f)

        // 5. BPM via onset energy flux + local-mean subtraction + weighted autocorrelation.
        val bpm = estimateBpm(envelope, sampleRate.toFloat() / hopSize.toFloat())

        val roundedBpm = ((bpm * 10f).toInt() / 10f).coerceIn(60f, 180f)
        val moodTag = MoodClassifier.classify(roundedBpm, energy, brightness, dynamics)
        return AudioFeatures(
            bpm = roundedBpm,
            energy = energy,
            brightness = brightness,
            dynamics = dynamics,
            moodTag = moodTag
        )
    }

    internal fun estimateBpm(envelope: FloatArray, framesPerSecond: Float): Float {
        if (envelope.size < 40 || framesPerSecond <= 1f) return 108f

        // Positive first-order onset flux.
        val flux = FloatArray(envelope.size)
        for (i in 1 until envelope.size) {
            val delta = envelope[i] - envelope[i - 1]
            flux[i] = if (delta > 0f) delta else 0f
        }

        // Subtract local moving average (~0.4s) and half-wave rectify to isolate transients.
        val radius = max(2, (framesPerSecond * 0.2f).toInt())
        val onsets = FloatArray(flux.size)
        var maxOnset = 0f
        for (i in flux.indices) {
            val lo = max(0, i - radius)
            val hi = min(flux.lastIndex, i + radius)
            var localSum = 0f
            for (k in lo..hi) localSum += flux[k]
            val localMean = localSum / (hi - lo + 1)
            val v = max(0f, flux[i] - localMean * 0.9f)
            onsets[i] = v
            if (v > maxOnset) maxOnset = v
        }
        if (maxOnset < 1e-6f) return 108f

        // Autocorrelation over lag range corresponding to 60..180 BPM.
        val minLag = max(2, (framesPerSecond * 60f / MAX_BPM).toInt())
        val maxLag = min(onsets.size / 2, (framesPerSecond * 60f / MIN_BPM).toInt())
        if (maxLag <= minLag) return 108f

        val scores = FloatArray(maxLag - minLag + 1)
        var bestIdx = 0
        var bestScore = -1f

        for (lag in minLag..maxLag) {
            var corr = 0.0
            val count = onsets.size - lag
            for (i in 0 until count) {
                corr += onsets[i] * onsets[i + lag]
            }
            val normalized = (corr / count).toFloat()
            val candidateBpm = (framesPerSecond * 60f) / lag.toFloat()
            // Gentle log-normal prior centered around 118 BPM reduces half/double-time errors.
            val logDist = ln(candidateBpm / 118f)
            val prior = exp(-(logDist * logDist) / (2.0 * 0.55 * 0.55)).toFloat()
            val weighted = normalized * (0.65f + 0.35f * prior)

            val idx = lag - minLag
            scores[idx] = weighted
            if (weighted > bestScore) {
                bestScore = weighted
                bestIdx = idx
            }
        }

        if (bestScore <= 1e-8f) return 108f

        // Parabolic interpolation around peak lag for smoother BPM estimate.
        var refinedLag = (minLag + bestIdx).toFloat()
        if (bestIdx in 1 until scores.lastIndex) {
            val y0 = scores[bestIdx - 1]
            val y1 = scores[bestIdx]
            val y2 = scores[bestIdx + 1]
            val denom = (y0 - 2f * y1 + y2)
            if (abs(denom) > 1e-8f) {
                val shift = 0.5f * (y0 - y2) / denom
                refinedLag += shift.coerceIn(-0.5f, 0.5f)
            }
        }

        return ((framesPerSecond * 60f) / refinedLag).coerceIn(MIN_BPM, MAX_BPM)
    }

    private const val ENVELOPE_FPS = 50
    private const val MIN_BPM = 60f
    private const val MAX_BPM = 180f
}
