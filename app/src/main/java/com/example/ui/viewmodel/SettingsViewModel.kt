package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.prefs.AppTab
import com.example.data.prefs.VideoScalingMode
import com.example.data.prefs.VideoSortOrder
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CacheStats(
    val databaseSizeBytes: Long = 0L,
    val thumbnailCacheBytes: Long = 0L,
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null,
)

class SettingsViewModel(
    private val repository: VideoRepository,
) : ViewModel() {

    val indexedVideoCount: StateFlow<Int> = repository.availableVideoCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val favoriteCount: StateFlow<Int> = repository.availableFavoriteCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val totalMediaBytes: StateFlow<Long> = repository.totalMediaSizeBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _cacheStats = MutableStateFlow(CacheStats())
    val cacheStats: StateFlow<CacheStats> = _cacheStats.asStateFlow()

    init {
        refreshCacheSizes()
    }

    fun refreshCacheSizes() {
        viewModelScope.launch {
            val dbBytes = repository.getDatabaseSizeBytes()
            val thumbBytes = repository.getThumbnailCacheSizeBytes()
            _cacheStats.value = _cacheStats.value.copy(
                databaseSizeBytes = dbBytes,
                thumbnailCacheBytes = thumbBytes,
            )
        }
    }

    fun setStartupTab(tab: AppTab) {
        viewModelScope.launch { repository.preferences.setStartupTab(tab) }
    }

    fun setAllVideosEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setAllVideosEnabled(enabled) }
    }

    fun setAutoplay(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setAutoplay(enabled) }
    }

    fun setRememberMute(remember: Boolean) {
        viewModelScope.launch { repository.preferences.setRememberMute(remember) }
    }

    fun setSortOrder(order: VideoSortOrder) {
        viewModelScope.launch { repository.preferences.setSortOrder(order) }
    }

    fun setScalingMode(mode: VideoScalingMode) {
        viewModelScope.launch { repository.preferences.setScalingMode(mode) }
    }

    fun manualRefresh(fullReindex: Boolean, onLibraryUpdated: () -> Unit, doneMessage: String) {
        if (_cacheStats.value.isRefreshing) return
        viewModelScope.launch {
            _cacheStats.value = _cacheStats.value.copy(isRefreshing = true, statusMessage = null)
            runCatching {
                if (fullReindex) repository.fullReindex() else repository.syncIncremental()
            }
            val dbBytes = repository.getDatabaseSizeBytes()
            val thumbBytes = repository.getThumbnailCacheSizeBytes()
            _cacheStats.value = CacheStats(
                databaseSizeBytes = dbBytes,
                thumbnailCacheBytes = thumbBytes,
                isRefreshing = false,
                statusMessage = doneMessage,
            )
            onLibraryUpdated()
        }
    }

    fun clearThumbnailCache(doneMessage: String) {
        viewModelScope.launch {
            val remaining = repository.clearThumbnailCache()
            _cacheStats.value = _cacheStats.value.copy(
                thumbnailCacheBytes = remaining,
                statusMessage = doneMessage,
            )
        }
    }

    fun consumeStatusMessage() {
        _cacheStats.value = _cacheStats.value.copy(statusMessage = null)
    }
}
