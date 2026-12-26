package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "videos",
    indices = [
        Index(value = ["folderId"]),
        Index(value = ["volumeName"]),
        Index(value = ["isAvailable"]),
        Index(value = ["dateModifiedSec"]),
        Index(value = ["dateAddedSec"]),
        Index(value = ["sizeBytes"]),
    ],
)
data class VideoEntity(
    @PrimaryKey val uri: String,
    val mediaStoreId: Long,
    val displayName: String,
    val folderId: String,
    val folderName: String,
    val relativePath: String,
    val volumeName: String,
    val isRemovable: Boolean,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateModifiedSec: Long,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val isAvailable: Boolean = true,
)
