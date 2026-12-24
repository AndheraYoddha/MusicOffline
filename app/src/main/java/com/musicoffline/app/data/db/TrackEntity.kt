package com.musicoffline.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val contentUri: String,
    val albumArtUri: String,
    val dateAdded: Long,
    // On-device audio scorecard
    val bpm: Float = 0f,
    val energy: Float = 0f,
    val brightness: Float = 0f,
    val dynamics: Float = 0f,
    val moodTag: String = "Unanalyzed",
    val isAnalyzed: Boolean = false,
    val analysisVersion: Int = 0,
    // Lightweight behavioral stats
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAt: Long = 0L
)
