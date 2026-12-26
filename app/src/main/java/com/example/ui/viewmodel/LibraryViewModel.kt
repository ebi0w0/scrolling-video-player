package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.FolderSummary
import com.example.data.db.StorageVolumeSummary
import com.example.data.db.VideoEntity
import com.example.data.prefs.VideoSortOrder
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FolderContentsState(
    val folder: FolderSummary? = null,
    val videos: List<VideoEntity> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val playingStartIndex: Int? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val repository: VideoRepository,
) : ViewModel() {

    val storageVolumes: StateFlow<List<StorageVolumeSummary>> = repository.storageVolumes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _selectedVolume = MutableStateFlow<String?>(null)
    val selectedVolume: StateFlow<String?> = _selectedVolume.asStateFlow()

    val folders: StateFlow<List<FolderSummary>> = _selectedVolume
        .flatMapLatest { volume -> repository.observeFolders(volume) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _folderContents = MutableStateFlow(FolderContentsState())
    val folderContents: StateFlow<FolderContentsState> = _folderContents.asStateFlow()

    private var loadedOffset = 0
    private var currentSortOrder: VideoSortOrder = VideoSortOrder.NEWEST

    fun selectVolume(volumeName: String?) {
        _selectedVolume.value = volumeName
    }

    fun openFolder(folder: FolderSummary, sortOrder: VideoSortOrder) {
        currentSortOrder = sortOrder
        loadedOffset = 0
        _folderContents.value = FolderContentsState(
            folder = folder,
            videos = emptyList(),
            isLoading = true,
            hasMore = true,
            playingStartIndex = null,
        )
        viewModelScope.launch {
            val firstPage = repository.getFolderVideosPage(
                folderId = folder.folderId,
                sortOrder = sortOrder,
                limit = PAGE_SIZE,
                offset = 0,
            )
            loadedOffset = firstPage.size
            _folderContents.value = _folderContents.value.copy(
                videos = firstPage,
                isLoading = false,
                hasMore = firstPage.size == PAGE_SIZE,
            )
        }
    }

    fun refreshFolderIfOpen(sortOrder: VideoSortOrder) {
        val openFolder = _folderContents.value.folder ?: return
        if (sortOrder != currentSortOrder) {
            openFolder(openFolder, sortOrder)
        }
    }

    fun loadMoreFolderVideos() {
        val state = _folderContents.value
        val folder = state.folder ?: return
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return

        viewModelScope.launch {
            _folderContents.value = state.copy(isLoadingMore = true)
            val nextPage = repository.getFolderVideosPage(
                folderId = folder.folderId,
                sortOrder = currentSortOrder,
                limit = PAGE_SIZE,
                offset = loadedOffset,
            )
            loadedOffset += nextPage.size
            _folderContents.value = _folderContents.value.copy(
                videos = _folderContents.value.videos + nextPage,
                isLoadingMore = false,
                hasMore = nextPage.size == PAGE_SIZE,
            )
        }
    }

    fun openVideoPlayer(index: Int) {
        _folderContents.value = _folderContents.value.copy(playingStartIndex = index)
    }

    fun closeVideoPlayer() {
        _folderContents.value = _folderContents.value.copy(playingStartIndex = null)
    }

    fun closeFolder() {
        loadedOffset = 0
        _folderContents.value = FolderContentsState()
    }

    fun handleBack(): Boolean {
        val state = _folderContents.value
        return when {
            state.playingStartIndex != null -> {
                closeVideoPlayer()
                true
            }
            state.folder != null -> {
                closeFolder()
                true
            }
            else -> false
        }
    }

    companion object {
        private const val PAGE_SIZE = 40
    }
}
