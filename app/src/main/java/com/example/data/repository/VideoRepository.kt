package com.example.data.repository

import android.content.Context
import com.example.data.db.AppDatabase
import com.example.data.db.FavoriteEntity
import com.example.data.db.FolderSummary
import com.example.data.db.StorageVolumeSummary
import com.example.data.db.VideoDao
import com.example.data.db.VideoEntity
import com.example.data.media.MediaStoreIndexer
import com.example.data.media.SyncResult
import com.example.data.media.ThumbnailLoader
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.VideoSortOrder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class VideoRepository(
    private val context: Context,
    private val videoDao: VideoDao,
    private val indexer: MediaStoreIndexer,
    val preferences: UserPreferences,
    val thumbnailLoader: ThumbnailLoader,
) {
    val availableVideoCount: Flow<Int> = videoDao.observeAvailableVideoCount()
    val availableFavoriteCount: Flow<Int> = videoDao.observeAvailableFavoriteCount()
    val totalMediaSizeBytes: Flow<Long> = videoDao.observeTotalMediaSizeBytes()
    val storageVolumes: Flow<List<StorageVolumeSummary>> = videoDao.observeStorageVolumes()
    val favoriteVideos: Flow<List<VideoEntity>> = videoDao.observeFavoriteVideos()
    val favoriteUriSet: Flow<Set<String>> = videoDao.observeFavoriteUris().map { it.toSet() }

    fun observeFolders(volumeName: String?): Flow<List<FolderSummary>> =
        videoDao.observeFolders(volumeName)

    suspend fun getVideosPage(
        sortOrder: VideoSortOrder,
        limit: Int,
        offset: Int,
    ): List<VideoEntity> = withContext(Dispatchers.IO) {
        when (sortOrder) {
            VideoSortOrder.NEWEST -> videoDao.getVideosNewest(limit, offset)
            VideoSortOrder.OLDEST -> videoDao.getVideosOldest(limit, offset)
            VideoSortOrder.NAME -> videoDao.getVideosByName(limit, offset)
            VideoSortOrder.SIZE -> videoDao.getVideosBySize(limit, offset)
        }
    }

    suspend fun getFolderVideosPage(
        folderId: String,
        sortOrder: VideoSortOrder,
        limit: Int,
        offset: Int,
    ): List<VideoEntity> = withContext(Dispatchers.IO) {
        when (sortOrder) {
            VideoSortOrder.NEWEST -> videoDao.getFolderVideosNewest(folderId, limit, offset)
            VideoSortOrder.OLDEST -> videoDao.getFolderVideosOldest(folderId, limit, offset)
            VideoSortOrder.NAME -> videoDao.getFolderVideosByName(folderId, limit, offset)
            VideoSortOrder.SIZE -> videoDao.getFolderVideosBySize(folderId, limit, offset)
        }
    }

    suspend fun toggleFavorite(uri: String): Boolean = withContext(Dispatchers.IO) {
        val currentlyFav = videoDao.isFavorite(uri)
        if (currentlyFav) {
            videoDao.deleteFavorite(uri)
            false
        } else {
            videoDao.insertFavorite(FavoriteEntity(videoUri = uri))
            true
        }
    }

    suspend fun markUnavailable(uri: String) = withContext(Dispatchers.IO) {
        videoDao.markVideoUnavailable(uri)
    }

    suspend fun syncIncremental(): SyncResult {
        val result = indexer.sync(fullReindex = false)
        preferences.setLastIndexedMs(System.currentTimeMillis())
        return result
    }

    suspend fun fullReindex(): SyncResult {
        val result = indexer.sync(fullReindex = true)
        preferences.setLastIndexedMs(System.currentTimeMillis())
        return result
    }

    suspend fun getDatabaseSizeBytes(): Long = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
        val walFile = File(dbFile.path + "-wal")
        val shmFile = File(dbFile.path + "-shm")
        listOf(dbFile, walFile, shmFile).sumOf { if (it.exists()) it.length() else 0L }
    }

    suspend fun getThumbnailCacheSizeBytes(): Long =
        thumbnailLoader.calculateDiskCacheSizeBytes()

    suspend fun clearThumbnailCache(): Long =
        thumbnailLoader.clearDiskCache()
}
