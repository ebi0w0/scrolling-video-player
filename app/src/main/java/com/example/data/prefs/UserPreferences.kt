package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.frameDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "frame_settings",
)

enum class AppTab {
    HOME,
    LIBRARY,
    FAVORITES,
    SETTINGS,
}

enum class VideoSortOrder {
    NEWEST,
    OLDEST,
    NAME,
    SIZE,
}

enum class VideoScalingMode {
    FIT,
    FILL,
}

data class UserSettings(
    val startupTab: AppTab = AppTab.HOME,
    val allVideosEnabled: Boolean = true,
    val autoplay: Boolean = true,
    val rememberMute: Boolean = true,
    val isMuted: Boolean = false,
    val sortOrder: VideoSortOrder = VideoSortOrder.NEWEST,
    val scalingMode: VideoScalingMode = VideoScalingMode.FILL,
    val lastIndexedMs: Long = 0L,
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val STARTUP_TAB = stringPreferencesKey("startup_tab")
        val ALL_VIDEOS_ENABLED = booleanPreferencesKey("all_videos_enabled")
        val AUTOPLAY = booleanPreferencesKey("autoplay")
        val REMEMBER_MUTE = booleanPreferencesKey("remember_mute")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SCALING_MODE = stringPreferencesKey("scaling_mode")
        val LAST_INDEXED_MS = longPreferencesKey("last_indexed_ms")
    }

    val settingsFlow: Flow<UserSettings> = context.frameDataStore.data.map { prefs ->
        UserSettings(
            startupTab = prefs[Keys.STARTUP_TAB]?.let {
                runCatching { AppTab.valueOf(it) }.getOrNull()
            } ?: AppTab.HOME,
            allVideosEnabled = prefs[Keys.ALL_VIDEOS_ENABLED] ?: true,
            autoplay = prefs[Keys.AUTOPLAY] ?: true,
            rememberMute = prefs[Keys.REMEMBER_MUTE] ?: true,
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            sortOrder = prefs[Keys.SORT_ORDER]?.let {
                runCatching { VideoSortOrder.valueOf(it) }.getOrNull()
            } ?: VideoSortOrder.NEWEST,
            scalingMode = prefs[Keys.SCALING_MODE]?.let {
                runCatching { VideoScalingMode.valueOf(it) }.getOrNull()
            } ?: VideoScalingMode.FILL,
            lastIndexedMs = prefs[Keys.LAST_INDEXED_MS] ?: 0L,
        )
    }

    suspend fun setStartupTab(tab: AppTab) {
        context.frameDataStore.edit { it[Keys.STARTUP_TAB] = tab.name }
    }

    suspend fun setAllVideosEnabled(enabled: Boolean) {
        context.frameDataStore.edit { it[Keys.ALL_VIDEOS_ENABLED] = enabled }
    }

    suspend fun setAutoplay(enabled: Boolean) {
        context.frameDataStore.edit { it[Keys.AUTOPLAY] = enabled }
    }

    suspend fun setRememberMute(remember: Boolean) {
        context.frameDataStore.edit { it[Keys.REMEMBER_MUTE] = remember }
    }

    suspend fun setMuted(muted: Boolean) {
        context.frameDataStore.edit { it[Keys.IS_MUTED] = muted }
    }

    suspend fun setSortOrder(order: VideoSortOrder) {
        context.frameDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setScalingMode(mode: VideoScalingMode) {
        context.frameDataStore.edit { it[Keys.SCALING_MODE] = mode.name }
    }

    suspend fun setLastIndexedMs(timestampMs: Long) {
        context.frameDataStore.edit { it[Keys.LAST_INDEXED_MS] = timestampMs }
    }
}
