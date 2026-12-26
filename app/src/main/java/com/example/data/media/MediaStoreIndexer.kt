package com.example.data.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.MediaStore
import com.example.data.db.VideoDao
import com.example.data.db.VideoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SyncResult(
    val inserted: Int,
    val updated: Int,
    val deleted: Int,
    val totalIndexed: Int,
)

class MediaStoreIndexer(
    private val context: Context,
    private val videoDao: VideoDao,
) {
    /**
     * Performs a lightweight incremental sync against MediaStore across internal storage
     * and any mounted removable SD cards. Only rows that are new, modified, or removed
     * are written to Room. When [fullReindex] is true, the entire videos table is rebuilt
     * while keeping the separate favorites table intact.
     */
    suspend fun sync(fullReindex: Boolean = false): SyncResult = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val volumes = discoverVolumeNames()
        val storageManager = context.getSystemService(StorageManager::class.java)

        val discovered = ArrayList<VideoEntity>(256)
        val seenUris = HashSet<String>(256)

        for (volumeName in volumes) {
            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(volumeName)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val isRemovableVolume = isVolumeRemovable(storageManager, collectionUri, volumeName)
            queryVolume(
                resolver = resolver,
                collectionUri = collectionUri,
                volumeName = volumeName,
                defaultRemovable = isRemovableVolume,
                outList = discovered,
                seenUris = seenUris,
            )
        }

        if (fullReindex) {
            videoDao.replaceAllVideos(discovered)
            videoDao.pruneUnavailableFavorites()
            return@withContext SyncResult(
                inserted = discovered.size,
                updated = 0,
                deleted = 0,
                totalIndexed = discovered.size,
            )
        }

        val existingStamps = videoDao.getAllSyncStamps().associateBy { it.uri }
        val toUpsert = ArrayList<VideoEntity>()
        var insertedCount = 0
        var updatedCount = 0

        for (video in discovered) {
            val stamp = existingStamps[video.uri]
            when {
                stamp == null -> {
                    toUpsert.add(video)
                    insertedCount++
                }
                stamp.dateModifiedSec != video.dateModifiedSec ||
                    stamp.sizeBytes != video.sizeBytes ||
                    !stamp.isAvailable -> {
                    toUpsert.add(video)
                    updatedCount++
                }
            }
        }

        val toDelete = existingStamps.keys.filter { it !in seenUris }

        if (toUpsert.isNotEmpty()) {
            // Chunk writes so huge libraries stay fast and well within SQLite variable limits
            toUpsert.chunked(250).forEach { chunk ->
                videoDao.upsertVideos(chunk)
            }
        }
        if (toDelete.isNotEmpty()) {
            toDelete.chunked(250).forEach { chunk ->
                videoDao.deleteVideosByUris(chunk)
            }
        }
        videoDao.pruneUnavailableFavorites()

        SyncResult(
            inserted = insertedCount,
            updated = updatedCount,
            deleted = toDelete.size,
            totalIndexed = discovered.size,
        )
    }

    private fun discoverVolumeNames(): List<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { MediaStore.getExternalVolumeNames(context).toList() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            listOf(VOLUME_EXTERNAL_LEGACY)
        }
    }

    private fun isVolumeRemovable(
        storageManager: StorageManager?,
        collectionUri: Uri,
        volumeName: String,
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (volumeName == MediaStore.VOLUME_EXTERNAL_PRIMARY) return false
            val fromManager = runCatching {
                storageManager?.getStorageVolume(collectionUri)?.isRemovable
            }.getOrNull()
            return fromManager ?: true
        }
        return false
    }

    private fun queryVolume(
        resolver: android.content.ContentResolver,
        collectionUri: Uri,
        volumeName: String,
        defaultRemovable: Boolean,
        outList: MutableList<VideoEntity>,
        seenUris: MutableSet<String>,
    ) {
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.MIME_TYPE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Video.Media.DATA)
            }
        }.toTypedArray()

        val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "${MediaStore.Video.Media.IS_PENDING} = 0 AND ${MediaStore.Video.Media.SIZE} > 0"
        } else {
            "${MediaStore.Video.Media.SIZE} > 0"
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            resolver.query(collectionUri, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val bucketIdCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val durationCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
                val dateModCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
                val dateAddCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val widthCol = cursor.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndex(MediaStore.Video.Media.MIME_TYPE)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collectionUri, id).toString()
                    if (!seenUris.add(contentUri)) continue

                    val rawName = cursor.getString(nameCol).orEmpty().ifBlank { "Video $id" }
                    val rawPath = if (relPathCol >= 0) cursor.getString(relPathCol).orEmpty() else ""
                    val relativePath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawPath.trim('/')
                    } else {
                        extractLegacyFolderPath(rawPath)
                    }

                    val bucketId = if (bucketIdCol >= 0) {
                        cursor.getString(bucketIdCol).orEmpty()
                    } else {
                        relativePath
                    }.ifBlank { "root" }

                    val folderName = if (bucketNameCol >= 0) {
                        cursor.getString(bucketNameCol).orEmpty()
                    } else {
                        ""
                    }.ifBlank {
                        relativePath.substringAfterLast('/').ifBlank { "Storage" }
                    }

                    val duration = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                    val dateMod = if (dateModCol >= 0) cursor.getLong(dateModCol).coerceAtLeast(0L) else 0L
                    val dateAdd = if (dateAddCol >= 0) cursor.getLong(dateAddCol).coerceAtLeast(0L) else 0L
                    val width = if (widthCol >= 0) cursor.getInt(widthCol).coerceAtLeast(0) else 0
                    val height = if (heightCol >= 0) cursor.getInt(heightCol).coerceAtLeast(0) else 0
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else "video/*"

                    // Include volumeName in folderId so identical folder names on internal vs SD card stay isolated
                    val isolatedFolderId = "$volumeName:$bucketId"

                    outList.add(
                        VideoEntity(
                            uri = contentUri,
                            mediaStoreId = id,
                            displayName = rawName,
                            folderId = isolatedFolderId,
                            folderName = folderName,
                            relativePath = relativePath,
                            volumeName = volumeName,
                            isRemovable = defaultRemovable,
                            durationMs = duration,
                            sizeBytes = size,
                            dateModifiedSec = dateMod,
                            dateAddedSec = dateAdd,
                            width = width,
                            height = height,
                            mimeType = mime,
                            isAvailable = true,
                        ),
                    )
                }
            }
        }
    }

    private fun extractLegacyFolderPath(fullPath: String): String {
        val lastSlash = fullPath.lastIndexOf('/')
        if (lastSlash <= 0) return ""
        return fullPath.substring(0, lastSlash).trim('/')
    }

    companion object {
        const val VOLUME_EXTERNAL_LEGACY = "external"
    }
}
