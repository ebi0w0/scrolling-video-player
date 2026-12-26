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
        lastSortOrder = sortOrder
        lastSyncVersion = syncVersion
        reload(sortOrder)
    }

    private fun reload(sortOrder: VideoSortOrder) {
        viewModelScope.launch {
            loadedOffset = 0
            val firstPage = repository.getVideosPage(
                sortOrder = sortOrder,
                limit = PAGE_SIZE,
                offset = 0,
            )
            loadedOffset = firstPage.size
            _uiState.value = HomeUiState(
                videos = firstPage,
                isLoadingInitial = false,
                isLoadingMore = false,
                hasMore = firstPage.size == PAGE_SIZE,
                currentSortOrder = sortOrder,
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
