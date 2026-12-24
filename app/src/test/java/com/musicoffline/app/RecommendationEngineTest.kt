package com.musicoffline.app

import com.musicoffline.app.data.db.SmartPlaylistEntity
import com.musicoffline.app.data.db.TrackEntity
import com.musicoffline.app.domain.RecommendationEngine
import com.musicoffline.app.domain.SmartPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationEngineTest {

    private val workoutTrack = track(
        id = 1,
        title = "Sprint",
        artist = "Pulse",
        genre = "Electronic",
        bpm = 132f,
        energy = 0.85f,
        brightness = 0.72f,
        dynamics = 0.40f,
        moodTag = "High Energy",
        playCount = 3
    )

    private val chillTrack = track(
        id = 2,
        title = "Midnight Tea",
        artist = "Nocturne",
        genre = "Ambient",
        bpm = 82f,
        energy = 0.25f,
        brightness = 0.35f,
        dynamics = 0.58f,
        moodTag = "Chill",
        playCount = 0
    )

    private val focusTrack = track(
        id = 3,
        title = "Deep Code",
        artist = "Mono",
        genre = "Instrumental",
        bpm = 96f,
        energy = 0.48f,
        brightness = 0.42f,
        dynamics = 0.32f,
        moodTag = "Focus",
        playCount = 1
    )

    private val upbeatTrack = track(
        id = 4,
        title = "Highway Sun",
        artist = "Sol",
        genre = "Pop",
        bpm = 118f,
        energy = 0.68f,
        brightness = 0.80f,
        dynamics = 0.48f,
        moodTag = "Upbeat",
        playCount = 1
    )

    private val skippedFastTrack = track(
        id = 5,
        title = "Skip Me",
        artist = "Noise",
        genre = "Electronic",
        bpm = 130f,
        energy = 0.82f,
        brightness = 0.70f,
        dynamics = 0.42f,
        moodTag = "High Energy",
        playCount = 0,
        skipCount = 5
    )

    private val all = listOf(workoutTrack, chillTrack, focusTrack, upbeatTrack, skippedFastTrack)

    @Test
    fun presetFiltersMatchThresholds() {
        val workoutIds = RecommendationEngine.filterByPreset(all, SmartPreset.WORKOUT).map { it.id }
        assertTrue(workoutTrack.id in workoutIds)
        assertTrue(upbeatTrack.id in workoutIds)
        assertFalse(chillTrack.id in workoutIds)

        val chillIds = RecommendationEngine.filterByPreset(all, SmartPreset.CHILL_LATE_NIGHT).map { it.id }
        assertEquals(listOf(chillTrack.id), chillIds)

        val focusIds = RecommendationEngine.filterByPreset(all, SmartPreset.FOCUS_FLOW).map { it.id }
        assertTrue(focusTrack.id in focusIds)
        assertFalse(workoutTrack.id in focusIds)

        val upbeatIds = RecommendationEngine.filterByPreset(all, SmartPreset.UPBEAT_DRIVE).map { it.id }
        assertTrue(upbeatTrack.id in upbeatIds)
        assertTrue(workoutTrack.id in upbeatIds)
        assertFalse(chillTrack.id in upbeatIds)

        val freshIds = RecommendationEngine.filterByPreset(all, SmartPreset.FRESH_DISCOVERY).map { it.id }
        assertFalse(workoutTrack.id in freshIds)
        assertTrue(chillTrack.id in freshIds)
        assertTrue(focusTrack.id in freshIds)
        assertTrue(upbeatTrack.id in freshIds)
    }

    @Test
    fun customRuleFiltersBySlidersAndKeyword() {
        val rule = SmartPlaylistEntity(
            id = 10,
            name = "Fast Electronic",
            minBpm = 120f,
            maxBpm = 150f,
            minEnergy = 0.70f,
            maxEnergy = 1.0f,
            minBrightness = 0.50f,
            maxBrightness = 1.0f,
            keyword = "electronic"
        )
        val matches = RecommendationEngine.filterByCustomRule(all, rule)
        assertEquals(listOf(workoutTrack.id, skippedFastTrack.id), matches.map { it.id })
    }

    @Test
    fun findSimilarPrefersAcousticMatchAndPenalizesSkips() {
        val similar = RecommendationEngine.findSimilarTracks(workoutTrack, all)
        assertFalse(similar.any { it.id == workoutTrack.id })
        // Upbeat track has high similarity with no skips; skippedFastTrack is heavily penalized.
        assertEquals(upbeatTrack.id, similar.first().id)
    }

    private fun track(
        id: Long,
        title: String,
        artist: String,
        genre: String,
        bpm: Float,
        energy: Float,
        brightness: Float,
        dynamics: Float,
        moodTag: String,
        playCount: Int,
        skipCount: Int = 0
    ) = TrackEntity(
        id = id,
        title = title,
        artist = artist,
        album = "Album",
        genre = genre,
        durationMs = 200_000L,
        contentUri = "content://media/external/audio/media/$id",
        albumArtUri = "",
        dateAdded = 1000L + id,
        bpm = bpm,
        energy = energy,
        brightness = brightness,
        dynamics = dynamics,
        moodTag = moodTag,
        isAnalyzed = true,
        analysisVersion = 1,
        playCount = playCount,
        skipCount = skipCount
    )
}
