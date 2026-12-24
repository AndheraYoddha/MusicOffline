package com.musicoffline.app.domain

import com.musicoffline.app.data.db.SmartPlaylistEntity
import com.musicoffline.app.data.db.TrackEntity
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Pure on-device smart playlist filtering and recommendation engine.
 * Combines normalized acoustic distance (BPM, energy, brightness, dynamics)
 * with lightweight behavioral signals (playCount boost, skipCount penalty).
 */
object RecommendationEngine {

    fun filterByPreset(tracks: List<TrackEntity>, preset: SmartPreset): List<TrackEntity> {
        return when (preset) {
            SmartPreset.WORKOUT -> tracks
                .filter { it.isAnalyzed && it.energy >= 0.65f && it.bpm >= 115f }
                .sortedByDescending { it.energy * 0.6f + normalizeBpm(it.bpm) * 0.4f }

            SmartPreset.CHILL_LATE_NIGHT -> tracks
                .filter {
                    it.isAnalyzed &&
                        it.energy <= 0.45f &&
                        it.bpm <= 105f &&
                        it.brightness <= 0.55f
                }
                .sortedBy { it.energy * 0.5f + normalizeBpm(it.bpm) * 0.3f + it.brightness * 0.2f }

            SmartPreset.FOCUS_FLOW -> tracks
                .filter {
                    it.isAnalyzed &&
                        it.energy in 0.30f..0.65f &&
                        it.dynamics <= 0.55f
                }
                .sortedBy { it.dynamics * 0.7f + kotlin.math.abs(it.energy - 0.48f) * 0.3f }

            SmartPreset.UPBEAT_DRIVE -> tracks
                .filter {
                    it.isAnalyzed &&
                        it.brightness >= 0.55f &&
                        it.energy >= 0.55f &&
                        it.bpm >= 100f
                }
                .sortedByDescending {
                    it.brightness * 0.35f + it.energy * 0.40f + normalizeBpm(it.bpm) * 0.25f
                }

            SmartPreset.FRESH_DISCOVERY -> orderByVariety(
                tracks.filter { it.playCount <= 1 }
            )
        }
    }

    fun filterByCustomRule(
        tracks: List<TrackEntity>,
        rule: SmartPlaylistEntity
    ): List<TrackEntity> {
        val keyword = rule.keyword.trim().lowercase()
        val minBpm = rule.minBpm
        val maxBpm = rule.maxBpm
        val minEnergy = rule.minEnergy
        val maxEnergy = rule.maxEnergy
        val minBrightness = rule.minBrightness
        val maxBrightness = rule.maxBrightness

        return tracks.filter { track ->
            val audioMatches = if (track.isAnalyzed) {
                track.bpm in minBpm..maxBpm &&
                    track.energy in minEnergy..maxEnergy &&
                    track.brightness in minBrightness..maxBrightness
            } else {
                // Only include unanalyzed songs when the user hasn't narrowed numeric sliders.
                minBpm <= 60.5f &&
                    maxBpm >= 179.5f &&
                    minEnergy <= 0.01f &&
                    maxEnergy >= 0.99f &&
                    minBrightness <= 0.01f &&
                    maxBrightness >= 0.99f
            }

            if (!audioMatches) return@filter false
            if (keyword.isEmpty()) return@filter true

            track.title.lowercase().contains(keyword) ||
                track.artist.lowercase().contains(keyword) ||
                track.album.lowercase().contains(keyword) ||
                track.genre.lowercase().contains(keyword) ||
                track.moodTag.lowercase().contains(keyword)
        }.sortedByDescending { behavioralWeight(it) + it.energy * 0.1f }
    }

    /**
     * Finds the closest acoustic matches to [seed] using blended Euclidean and cosine
     * similarity over (bpm, energy, brightness, dynamics), adjusted by play/skip history.
     */
    fun findSimilarTracks(
        seed: TrackEntity,
        allTracks: List<TrackEntity>,
        limit: Int = 20
    ): List<TrackEntity> {
        val candidates = allTracks.filter { it.id != seed.id }
        if (candidates.isEmpty()) return emptyList()

        val seedVec = featureVector(seed)
        return candidates
            .map { candidate ->
                val similarity = if (seed.isAnalyzed && candidate.isAnalyzed) {
                    vectorSimilarity(seedVec, featureVector(candidate))
                } else {
                    // Metadata fallback when tracks are not yet analyzed.
                    val artistBonus = if (candidate.artist.equals(seed.artist, true)) 0.25f else 0f
                    val genreBonus = if (seed.genre.isNotBlank() && candidate.genre.equals(seed.genre, true)) 0.2f else 0f
                    0.45f + artistBonus + genreBonus
                }
                val score = similarity + behavioralWeight(candidate)
                candidate to score
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    /**
     * Generates the "Suggested For You" shelf.
     * When listening history exists, builds a preference centroid from favored tracks
     * (weighted by playCount minus skipCount); otherwise selects diverse analyzed picks.
     */
    fun getSuggestedForYou(
        allTracks: List<TrackEntity>,
        limit: Int = 12
    ): List<TrackEntity> {
        if (allTracks.isEmpty()) return emptyList()
        val analyzed = allTracks.filter { it.isAnalyzed }
        val pool = analyzed.ifEmpty { allTracks }

        val favoriteSeeds = pool.filter { it.playCount > it.skipCount }
        if (favoriteSeeds.isEmpty()) {
            return orderByVariety(pool).take(limit)
        }

        // Compute weighted acoustic centroid of liked/played tracks.
        var totalWeight = 0f
        var sumBpm = 0f
        var sumEnergy = 0f
        var sumBrightness = 0f
        var sumDynamics = 0f

        for (track in favoriteSeeds) {
            val w = (track.playCount - track.skipCount).coerceAtLeast(1).toFloat()
            sumBpm += normalizeBpm(track.bpm) * w
            sumEnergy += track.energy * w
            sumBrightness += track.brightness * w
            sumDynamics += track.dynamics * w
            totalWeight += w
        }

        val centroid = floatArrayOf(
            sumBpm / totalWeight,
            sumEnergy / totalWeight,
            sumBrightness / totalWeight,
            sumDynamics / totalWeight
        )

        val now = System.currentTimeMillis()
        return pool
            .map { track ->
                val similarity = if (track.isAnalyzed) {
                    vectorSimilarity(centroid, featureVector(track))
                } else {
                    0.4f
                }
                val hoursSincePlayed = if (track.lastPlayedAt > 0L) {
                    ((now - track.lastPlayedAt).coerceAtLeast(0L) / 3_600_000f)
                } else {
                    72f
                }
                val freshnessBoost = (hoursSincePlayed / 72f).coerceIn(0f, 1f) * 0.14f
                val totalScore = similarity * 0.78f + behavioralWeight(track) + freshnessBoost
                track to totalScore
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    internal fun orderByVariety(tracks: List<TrackEntity>): List<TrackEntity> {
        if (tracks.size <= 2) return tracks

        // Bucket by artist/mood so consecutive songs differ in artist and vibe.
        val buckets = tracks
            .sortedWith(compareBy<TrackEntity> { it.playCount }.thenBy { it.skipCount }.thenByDescending { it.dateAdded })
            .groupBy { "${it.artist.lowercase()}|${it.moodTag.lowercase()}" }
            .values
            .map { it.toMutableList() }
            .toMutableList()

        val result = mutableListOf<TrackEntity>()
        var lastArtist = ""
        while (buckets.isNotEmpty()) {
            var pickedBucketIdx = buckets.indexOfFirst {
                it.first().artist.lowercase() != lastArtist
            }
            if (pickedBucketIdx < 0) pickedBucketIdx = 0
            val bucket = buckets[pickedBucketIdx]
            val track = bucket.removeAt(0)
            result.add(track)
            lastArtist = track.artist.lowercase()
            if (bucket.isEmpty()) {
                buckets.removeAt(pickedBucketIdx)
            }
        }
        return result
    }

    internal fun vectorSimilarity(a: FloatArray, b: FloatArray): Float {
        var sqDist = 0f
        var dot = 0f
        var magA = 0f
        var magB = 0f
        for (i in 0 until 4) {
            val d = a[i] - b[i]
            sqDist += d * d
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val euclideanSim = (1f - (sqrt(sqDist) / 2f)).coerceIn(0f, 1f)
        val cosineSim = if (magA > 1e-6f && magB > 1e-6f) {
            (dot / (sqrt(magA) * sqrt(magB))).coerceIn(0f, 1f)
        } else {
            0.5f
        }
        return 0.65f * euclideanSim + 0.35f * cosineSim
    }

    internal fun behavioralWeight(track: TrackEntity): Float {
        val playBoost = (ln(1f + track.playCount.toFloat()) * 0.055f).coerceAtMost(0.18f)
        val skipPenalty = (track.skipCount * 0.085f).coerceAtMost(0.30f)
        return playBoost - skipPenalty
    }

    private fun featureVector(track: TrackEntity): FloatArray = floatArrayOf(
        normalizeBpm(track.bpm),
        track.energy.coerceIn(0f, 1f),
        track.brightness.coerceIn(0f, 1f),
        track.dynamics.coerceIn(0f, 1f)
    )

    private fun normalizeBpm(bpm: Float): Float = ((bpm - 60f) / 120f).coerceIn(0f, 1f)
}
