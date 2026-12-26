package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    // --- Sync & indexing helpers ---

    @Query("SELECT uri, dateModifiedSec, sizeBytes, isAvailable FROM videos")
    suspend fun getAllSyncStamps(): List<VideoSyncStamp>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideos(videos: List<VideoEntity>)

    @Query("DELETE FROM videos WHERE uri IN (:uris)")
    suspend fun deleteVideosByUris(uris: List<String>)

    @Query("UPDATE videos SET isAvailable = 0 WHERE uri = :uri")
    suspend fun markVideoUnavailable(uri: String)

    @Query("DELETE FROM videos")
    suspend fun clearAllVideos()

    @Transaction
    suspend fun replaceAllVideos(videos: List<VideoEntity>) {
        clearAllVideos()
        if (videos.isNotEmpty()) {
            upsertVideos(videos)
        }
    }

    // --- Counts & stats ---

    @Query("SELECT COUNT(*) FROM videos WHERE isAvailable = 1")
    fun observeAvailableVideoCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM videos WHERE isAvailable = 1 AND folderId = :folderId")
    fun observeFolderVideoCount(folderId: String): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM favorites f
        INNER JOIN videos v ON f.videoUri = v.uri
        WHERE v.isAvailable = 1
        """
    )
    fun observeAvailableFavoriteCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM videos WHERE isAvailable = 1")
    fun observeTotalMediaSizeBytes(): Flow<Long>

    // --- Paginated queries for Home ---

    @Query(
        """
        SELECT * FROM videos
        WHERE isAvailable = 1
        ORDER BY dateAddedSec DESC, dateModifiedSec DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getVideosNewest(limit: Int, offset: Int): List<VideoEntity>

    @Query(
        """
        SELECT * FROM videos
        WHERE isAvailable = 1
        ORDER BY dateAddedSec ASC, dateModifiedSec ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getVideosOldest(limit: Int, offset: Int): List<VideoEntity>

    @Query(
        """
        SELECT * FROM videos
        WHERE isAvailable = 1
        ORDER BY displayName COLLATE NOCASE ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getVideosByName(limit: Int, offset: Int): List<VideoEntity>

    @Query(
        """
        SELECT * FROM videos
        WHERE isAvailable = 1
        ORDER BY sizeBytes DESC, displayName COLLATE NOCASE ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getVideosBySize(limit: Int, offset: Int): List<VideoEntity>

    // --- Reactive Library volumes & folders ---

    @Query(
        """
        SELECT volumeName, isRemovable, COUNT(*) AS videoCount
        FROM videos
        WHERE isAvailable = 1
        GROUP BY volumeName, isRemovable
        ORDER BY isRemovable ASC, volumeName ASC
        """
    )
    fun observeStorageVolumes(): Flow<List<StorageVolumeSummary>>

    @Query(
        """
        SELECT
            v.folderId,
            v.folderName,
            v.relativePath,
            v.volumeName,
            v.isRemovable,
            COUNT(*) AS videoCount,
            (
                SELECT v2.uri FROM videos v2
                WHERE v2.folderId = v.folderId AND v2.isAvailable = 1
                ORDER BY v2.dateModifiedSec DESC
                LIMIT 1
            ) AS previewUri,
            MAX(v.dateModifiedSec) AS latestDateModified
        FROM videos v
        WHERE v.isAvailable = 1
          AND (:volumeName IS NULL OR v.volumeName = :volumeName)
        GROUP BY v.folderId
        ORDER BY v.isRemovable ASC, v.folderName COLLATE NOCASE ASC
        """
    )
    fun observeFolders(volumeName: String?): Flow<List<FolderSummary>>

    // --- Paginated queries inside a single folder (strictly isolated) ---

    @Query(
        """
        SELECT * FROM videos
        WHERE isAvailable = 1 AND folderId = :folderId
        ORDER BY dateAddedSec DESC, dateModifiedSec DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getFolderVideosNewest(folderId: String, limit: Int, offset: Int): List<VideoEntity>

    @Query(
        """
        SELECT * FROM videos
        WHERE isAvailable = 1 AND folderId = :folderId
        ORDER BY dateAddedSec ASC, dateModifiedSec ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getFolderVideosOldest(folderId: String, limit: Int, offset: Int): List<VideoEntity>

    @Query(
        """
        SELECT * FROM videos
        WHERE isAvailable = 1 AND folderId = :folderId
        ORDER BY displayName COLLATE NOCASE ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getFolderVideosByName(folderId: String, limit: Int, offset: Int): List<VideoEntity>

    @Query(
        """
        SELECT * FROM videos
        WHERE isAvailable = 1 AND folderId = :folderId
        ORDER BY sizeBytes DESC, displayName COLLATE NOCASE ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getFolderVideosBySize(folderId: String, limit: Int, offset: Int): List<VideoEntity>

    // --- Favorites ---

    @Query("SELECT videoUri FROM favorites")
    fun observeFavoriteUris(): Flow<List<String>>

    @Query(
        """
        SELECT v.* FROM videos v
        INNER JOIN favorites f ON v.uri = f.videoUri
        WHERE v.isAvailable = 1
        ORDER BY f.addedAtMs DESC
        """
    )
    fun observeFavoriteVideos(): Flow<List<VideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE videoUri = :uri")
    suspend fun deleteFavorite(uri: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE videoUri = :uri)")
    suspend fun isFavorite(uri: String): Boolean

    @Query(
        """
        DELETE FROM favorites
        WHERE videoUri NOT IN (SELECT uri FROM videos WHERE isAvailable = 1)
        """
    )
    suspend fun pruneUnavailableFavorites()
}
