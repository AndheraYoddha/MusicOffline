package com.musicoffline.app.work

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.musicoffline.app.audio.DspAudioAnalyzer
import com.musicoffline.app.data.db.MusicDatabase
import com.musicoffline.app.data.media.AlbumArtLoader
import com.musicoffline.app.data.media.MediaStoreScanner
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScanProgressState(
    val isScanning: Boolean = false,
    val phase: String = "",
    val current: Int = 0,
    val total: Int = 0,
    val currentTitle: String = "",
    val lastCompletedAt: Long = 0L
) {
    val fraction: Float
        get() = if (total > 0) (current.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Live bridge so the UI shows smooth per-track scan updates even between
 * WorkManager progress emissions.
 */
object ScanProgressBus {
    private val _state = MutableStateFlow(ScanProgressState())
    val state: StateFlow<ScanProgressState> = _state.asStateFlow()

    fun update(state: ScanProgressState) {
        _state.value = state
    }

    fun markFinished() {
        _state.value = ScanProgressState(
            isScanning = false,
            lastCompletedAt = System.currentTimeMillis()
        )
    }
}

class LibraryScanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val forceReanalyze = inputData.getBoolean(KEY_FORCE_REANALYZE, false)
        val db = MusicDatabase.getInstance(applicationContext)
        val trackDao = db.trackDao()
        val scanner = MediaStoreScanner(applicationContext)
        val analyzer = DspAudioAnalyzer()

        return try {
            AlbumArtLoader.clearMissingCache()
            emitProgress(phase = "Scanning library", current = 0, total = 0, currentTitle = "")

            val discovered = scanner.scanLocalAudio()
            if (discovered.isEmpty()) {
                trackDao.deleteAll()
                ScanProgressBus.markFinished()
                return Result.success(workDataOf(KEY_TOTAL to 0, KEY_CURRENT to 0))
            }

            // Insert new tracks and update metadata for existing tracks without wiping scores/stats.
            val existingIds = trackDao.getAllTracks().map { it.id }.toSet()
            val newTracks = discovered.filter { it.id !in existingIds }
            if (newTracks.isNotEmpty()) {
                trackDao.insertNewTracks(newTracks)
            }
            for (track in discovered) {
                if (track.id in existingIds) {
                    trackDao.updateMetadataPreserveStats(
                        id = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        genre = track.genre,
                        durationMs = track.durationMs,
                        contentUri = track.contentUri,
                        albumArtUri = track.albumArtUri,
                        dateAdded = track.dateAdded
                    )
                }
            }

            val validIds = discovered.map { it.id }.toSet()
            val staleIds = existingIds.filter { it !in validIds }
            if (staleIds.isNotEmpty()) {
                staleIds.chunked(500).forEach { chunk ->
                    trackDao.deleteByIds(chunk)
                }
            }

            val targets = if (forceReanalyze) {
                trackDao.getAllTracks()
            } else {
                trackDao.getUnanalyzedTracks(analyzer.version)
            }

            val total = targets.size
            if (total == 0) {
                ScanProgressBus.markFinished()
                return Result.success(workDataOf(KEY_TOTAL to 0, KEY_CURRENT to 0))
            }

            for ((index, track) in targets.withIndex()) {
                currentCoroutineContext().ensureActive()
                val step = index + 1
                emitProgress(
                    phase = "Analyzing",
                    current = step,
                    total = total,
                    currentTitle = track.title
                )

                val features = analyzer.analyze(
                    context = applicationContext,
                    contentUri = Uri.parse(track.contentUri),
                    durationMs = track.durationMs
                )

                trackDao.updateAnalysisScore(
                    id = track.id,
                    bpm = features.bpm,
                    energy = features.energy,
                    brightness = features.brightness,
                    dynamics = features.dynamics,
                    moodTag = features.moodTag,
                    version = analyzer.version
                )
            }

            ScanProgressBus.markFinished()
            Result.success(workDataOf(KEY_TOTAL to total, KEY_CURRENT to total))
        } catch (e: kotlinx.coroutines.CancellationException) {
            ScanProgressBus.markFinished()
            throw e
        } catch (_: Exception) {
            ScanProgressBus.markFinished()
            Result.retry()
        }
    }

    private suspend fun emitProgress(
        phase: String,
        current: Int,
        total: Int,
        currentTitle: String
    ) {
        ScanProgressBus.update(
            ScanProgressState(
                isScanning = true,
                phase = phase,
                current = current,
                total = total,
                currentTitle = currentTitle
            )
        )
        setProgress(
            workDataOf(
                KEY_PHASE to phase,
                KEY_CURRENT to current,
                KEY_TOTAL to total,
                KEY_CURRENT_TITLE to currentTitle
            )
        )
    }

    companion object {
        const val UNIQUE_WORK_NAME = "musicoffline_library_scan"
        const val KEY_FORCE_REANALYZE = "force_reanalyze"
        const val KEY_PHASE = "phase"
        const val KEY_CURRENT = "current"
        const val KEY_TOTAL = "total"
        const val KEY_CURRENT_TITLE = "current_title"

        fun enqueue(context: Context, forceReanalyze: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<LibraryScanWorker>()
                .setInputData(workDataOf(KEY_FORCE_REANALYZE to forceReanalyze))
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                if (forceReanalyze) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
            ScanProgressBus.markFinished()
        }
    }
}
