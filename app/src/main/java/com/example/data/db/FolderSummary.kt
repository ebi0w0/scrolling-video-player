package com.example.data.db

data class FolderSummary(
    val folderId: String,
    val folderName: String,
    val relativePath: String,
    val volumeName: String,
    val isRemovable: Boolean,
    val videoCount: Int,
    val previewUri: String,
    val latestDateModified: Long,
)

data class StorageVolumeSummary(
    val volumeName: String,
    val isRemovable: Boolean,
    val videoCount: Int,
)

data class VideoSyncStamp(
    val uri: String,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
    val isAvailable: Boolean,
)
