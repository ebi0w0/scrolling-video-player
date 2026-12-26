package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.VideoEntity
import com.example.data.repository.VideoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

class FavoritesViewModel(
    private val repository: VideoRepository,
) : ViewModel() {

    val favoriteVideos: StateFlow<List<VideoEntity>> = repository.favoriteVideos
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    private val _playingStartIndex = MutableStateFlow<Int?>(null)
    val playingStartIndex: StateFlow<Int?> = _playingStartIndex.asStateFlow()

    fun openPlayer(index: Int) {
        _playingStartIndex.value = index
    }

    fun closePlayer() {
        _playingStartIndex.value = null
    }
}
