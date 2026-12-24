package com.musicoffline.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {

    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllTracks(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :trackId LIMIT 1")
    suspend fun getTrackById(trackId: Long): TrackEntity?

    @Query("SELECT * FROM tracks WHERE isAnalyzed = 0 OR analysisVersion < :minVersion ORDER BY dateAdded DESC")
    suspend fun getUnanalyzedTracks(minVersion: Int): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 15): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM tracks")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tracks WHERE isAnalyzed = 1")
    fun observeAnalyzedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNewTracks(tracks: List<TrackEntity>)

    @Query(
        """
        UPDATE tracks SET
            title = :title,
            artist = :artist,
            album = :album,
            genre = :genre,
            durationMs = :durationMs,
            contentUri = :contentUri,
            albumArtUri = :albumArtUri,
            dateAdded = :dateAdded
        WHERE id = :id
        """
    )
    suspend fun updateMetadataPreserveStats(
        id: Long,
        title: String,
        artist: String,
        album: String,
        genre: String,
        durationMs: Long,
        contentUri: String,
        albumArtUri: String,
        dateAdded: Long
    )

    @Query(
        """
        UPDATE tracks SET
            bpm = :bpm,
            energy = :energy,
            brightness = :brightness,
            dynamics = :dynamics,
            moodTag = :moodTag,
            isAnalyzed = 1,
            analysisVersion = :version
        WHERE id = :id
        """
    )
    suspend fun updateAnalysisScore(
        id: Long,
        bpm: Float,
        energy: Float,
        brightness: Float,
        dynamics: Float,
        moodTag: String,
        version: Int
    )

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :playedAt WHERE id = :id")
    suspend fun incrementPlayCount(id: Long, playedAt: Long)

    @Query("UPDATE tracks SET skipCount = skipCount + 1 WHERE id = :id")
    suspend fun incrementSkipCount(id: Long)

    @Query("UPDATE tracks SET lastPlayedAt = :playedAt WHERE id = :id")
    suspend fun updateLastPlayedAt(id: Long, playedAt: Long)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM tracks")
    suspend fun deleteAll()
}
