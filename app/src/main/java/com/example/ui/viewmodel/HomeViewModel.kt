package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.VideoEntity
import com.example.data.prefs.VideoSortOrder
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val videos: List<VideoEntity> = emptyList(),
    val isLoadingInitial: Boolean = true,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val currentSortOrder: VideoSortOrder = VideoSortOrder.NEWEST,
    val lastPlayedIndex: Int = 0,
    val lastPlayedUri: String? = null,
)

class HomeViewModel(
    private val repository: VideoRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var loadedOffset = 0
    private var lastSortOrder: VideoSortOrder? = null
    private var lastSyncVersion = -1

    fun ensureLoaded(sortOrder: VideoSortOrder, syncVersion: Int) {
        if (sortOrder == lastSortOrder && syncVersion == lastSyncVersion && !_uiState.value.isLoadingInitial) {
            return
        }
        val previousUri = _uiState.value.lastPlayedUri
        lastSortOrder = sortOrder
        lastSyncVersion = syncVersion
        reload(sortOrder, previousUri)
    }

    fun updateLastPlayed(realIndex: Int, uri: String) {
        val current = _uiState.value
        if (current.lastPlayedIndex != realIndex || current.lastPlayedUri != uri) {
            _uiState.value = current.copy(
                lastPlayedIndex = realIndex,
                lastPlayedUri = uri,
            )
        }
    }

    private fun reload(sortOrder: VideoSortOrder, previousUri: String?) {
        viewModelScope.launch {
            loadedOffset = 0
            val firstPage = repository.getVideosPage(
                sortOrder = sortOrder,
                limit = PAGE_SIZE,
                offset = 0,
            )
            loadedOffset = firstPage.size
            val restoredIndex = if (previousUri != null) {
                firstPage.indexOfFirst { it.uri == previousUri }.takeIf { it >= 0 } ?: 0
            } else {
                0
            }
            _uiState.value = HomeUiState(
                videos = firstPage,
                isLoadingInitial = false,
                isLoadingMore = false,
                hasMore = firstPage.size == PAGE_SIZE,
                currentSortOrder = sortOrder,
                lastPlayedIndex = restoredIndex,
                lastPlayedUri = firstPage.getOrNull(restoredIndex)?.uri,
            )
        }
    }

    fun loadMore() {
        val current = _uiState.value
        if (current.isLoadingInitial || current.isLoadingMore || !current.hasMore) return

        viewModelScope.launch {
            _uiState.value = current.copy(isLoadingMore = true)
            val nextPage = repository.getVideosPage(
                sortOrder = current.currentSortOrder,
                limit = PAGE_SIZE,
                offset = loadedOffset,
            )
            loadedOffset += nextPage.size
            _uiState.value = _uiState.value.copy(
                videos = _uiState.value.videos + nextPage,
                isLoadingMore = false,
                hasMore = nextPage.size == PAGE_SIZE,
            )
        }
    }

    companion object {
        private const val PAGE_SIZE = 40
    }
}
