package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.prefs.AppTab
import com.example.data.prefs.UserSettings
import com.example.data.repository.VideoRepository
import com.example.player.SharedPlayerManager
import com.example.util.MediaAccessState
import com.example.util.StoragePermissions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@androidx.media3.common.util.UnstableApi
class MainViewModel(
    private val context: Context,
    private val repository: VideoRepository,
    val playerManager: SharedPlayerManager,
) : ViewModel() {

    val settings: StateFlow<UserSettings> = repository.preferences.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = UserSettings(),
        )

    val favoriteUris: StateFlow<Set<String>> = repository.favoriteUriSet
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet(),
        )

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    val currentTab: StateFlow<AppTab> = _currentTab.asStateFlow()

    private val _hasInitializedStartupTab = MutableStateFlow(false)
    val hasInitializedStartupTab: StateFlow<Boolean> = _hasInitializedStartupTab.asStateFlow()

    private val _accessState = MutableStateFlow(StoragePermissions.checkAccessState(context))
    val accessState: StateFlow<MediaAccessState> = _accessState.asStateFlow()

    private val _permissionAskedOnce = MutableStateFlow(false)
    val permissionAskedOnce: StateFlow<Boolean> = _permissionAskedOnce.asStateFlow()

    private val _sessionMuted = MutableStateFlow(false)
    val sessionMuted: StateFlow<Boolean> = _sessionMuted.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncVersion = MutableStateFlow(0)
    val syncVersion: StateFlow<Int> = _syncVersion.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = repository.preferences.settingsFlow.first()
            _currentTab.value = saved.startupTab
            _sessionMuted.value = if (saved.rememberMute) saved.isMuted else false
            playerManager.setMuted(_sessionMuted.value)
            _hasInitializedStartupTab.value = true

            if (StoragePermissions.hasAnyAccess(_accessState.value)) {
                runIncrementalSyncIfNeeded(saved.lastIndexedMs)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _currentTab.value = tab
    }

    fun onPermissionResult() {
        _permissionAskedOnce.value = true
        val newState = StoragePermissions.checkAccessState(context)
        val wasDenied = !StoragePermissions.hasAnyAccess(_accessState.value)
        _accessState.value = newState
        if (StoragePermissions.hasAnyAccess(newState) && wasDenied) {
            triggerIncrementalSync()
        } else if (StoragePermissions.hasAnyAccess(newState)) {
            triggerIncrementalSync()
        }
    }

    fun refreshAccessState() {
        val prev = _accessState.value
        val updated = StoragePermissions.checkAccessState(context)
        _accessState.value = updated
        if (!StoragePermissions.hasAnyAccess(prev) && StoragePermissions.hasAnyAccess(updated)) {
            triggerIncrementalSync()
        }
    }

    fun toggleMute() {
        val next = !_sessionMuted.value
        _sessionMuted.value = next
        playerManager.setMuted(next)
        viewModelScope.launch {
            if (settings.value.rememberMute) {
                repository.preferences.setMuted(next)
            }
        }
    }

    fun toggleFavorite(uri: String) {
        viewModelScope.launch {
            repository.toggleFavorite(uri)
        }
    }

    fun markVideoUnavailable(uri: String) {
        viewModelScope.launch {
            repository.markUnavailable(uri)
            _syncVersion.value++
        }
    }

    fun triggerIncrementalSync() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            runCatching {
                repository.syncIncremental()
            }.onSuccess { result ->
                if (result.inserted > 0 || result.updated > 0 || result.deleted > 0) {
                    _syncVersion.value++
                }
            }
            _isSyncing.value = false
        }
    }

    fun notifyLibraryChanged() {
        _syncVersion.value++
    }

    private fun runIncrementalSyncIfNeeded(lastIndexedMs: Long) {
        // Load previously cached Room records immediately; sync incrementally in background
        // only when never indexed or stale (> 15s) to keep startup instantaneous.
        val now = System.currentTimeMillis()
        if (lastIndexedMs == 0L || now - lastIndexedMs > 15_000L) {
            triggerIncrementalSync()
        }
    }

    override fun onCleared() {
        super.onCleared()
        playerManager.release()
    }
}
