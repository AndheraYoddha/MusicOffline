package com.musicoffline.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "smart_playlists")
data class SmartPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val minBpm: Float = 60f,
    val maxBpm: Float = 180f,
    val minEnergy: Float = 0f,
    val maxEnergy: Float = 1f,
    val minBrightness: Float = 0f,
    val maxBrightness: Float = 1f,
    val keyword: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
