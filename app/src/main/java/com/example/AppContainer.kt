package com.example

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.example.data.db.AppDatabase
import com.example.data.media.MediaStoreIndexer
import com.example.data.media.ThumbnailLoader
import com.example.data.prefs.UserPreferences
import com.example.data.repository.VideoRepository
import com.example.player.SharedPlayerManager

@OptIn(UnstableApi::class)
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase = AppDatabase.create(appContext)
    val preferences: UserPreferences = UserPreferences(appContext)
    val thumbnailLoader: ThumbnailLoader = ThumbnailLoader(appContext)
    val indexer: MediaStoreIndexer = MediaStoreIndexer(appContext, database.videoDao())
    val repository: VideoRepository = VideoRepository(
        context = appContext,
        videoDao = database.videoDao(),
        indexer = indexer,
        preferences = preferences,
        thumbnailLoader = thumbnailLoader,
    )
    val playerManager: SharedPlayerManager = SharedPlayerManager(appContext)
}
