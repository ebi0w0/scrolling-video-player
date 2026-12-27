package com.example.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.AppContainer
import com.example.data.prefs.AppTab
import com.example.ui.components.BottomNavBar
import com.example.ui.components.PermissionPrompt
import com.example.ui.components.VerticalVideoFeed
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PureBlack
import com.example.ui.viewmodel.FavoritesViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.StoragePermissions

@OptIn(UnstableApi::class)
@Composable
fun FrameRoot(
    container: AppContainer,
    mainViewModel: MainViewModel,
    homeViewModel: HomeViewModel,
    libraryViewModel: LibraryViewModel,
    favoritesViewModel: FavoritesViewModel,
    settingsViewModel: SettingsViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val saveableStateHolder = rememberSaveableStateHolder()

    val initialized by mainViewModel.hasInitializedStartupTab.collectAsStateWithLifecycle()
    val currentTab by mainViewModel.currentTab.collectAsStateWithLifecycle()
    val settings by mainViewModel.settings.collectAsStateWithLifecycle()
    val accessState by mainViewModel.accessState.collectAsStateWithLifecycle()
    val askedOnce by mainViewModel.permissionAskedOnce.collectAsStateWithLifecycle()
    val sessionMuted by mainViewModel.sessionMuted.collectAsStateWithLifecycle()
    val favoriteUris by mainViewModel.favoriteUris.collectAsStateWithLifecycle()
    val isSyncing by mainViewModel.isSyncing.collectAsStateWithLifecycle()
    val syncVersion by mainViewModel.syncVersion.collectAsStateWithLifecycle()

    val folderContents by libraryViewModel.folderContents.collectAsStateWithLifecycle()
    val favoriteVideos by favoritesViewModel.favoriteVideos.collectAsStateWithLifecycle()
    val favoritesPlayerIndex by favoritesViewModel.playingStartIndex.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        mainViewModel.onPermissionResult()
    }

    // Re-check permissions if user returned from system app settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainViewModel.refreshAccessState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasAccess = StoragePermissions.hasAnyAccess(accessState)
    val folderPlayerIndex = folderContents.playingStartIndex
    val openFolderId = folderContents.folder?.folderId
    val isLibraryPlayerActive =
        currentTab == AppTab.LIBRARY && folderPlayerIndex != null && folderContents.videos.isNotEmpty()
    val favStartIndex = favoritesPlayerIndex
    val isFavoritesPlayerActive =
        currentTab == AppTab.FAVORITES && favStartIndex != null && favoriteVideos.isNotEmpty()
    val isOverlayPlayerActive = isLibraryPlayerActive || isFavoritesPlayerActive

    // Pause only non-active feeds when switching to non-video tabs
    LaunchedEffect(currentTab, isOverlayPlayerActive) {
        if (currentTab != AppTab.HOME && !isOverlayPlayerActive) {
            container.playerManager.pauseForLifecycle()
        }
    }

    if (!initialized) {
        Box(modifier = Modifier.fillMaxSize().background(PureBlack))
        return
    }

    val openAppSettings = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
        runCatching { context.startActivity(intent) }
        Unit
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                // SaveableStateHolder retains every tab's scroll positions, pager state, and UI state
                Crossfade(
                    targetState = currentTab,
                    animationSpec = tween(durationMillis = 120),
                    label = "tab_crossfade",
                ) { tab ->
                    saveableStateHolder.SaveableStateProvider(key = tab.name) {
                        when (tab) {
                            AppTab.HOME -> {
                                if (!hasAccess) {
                                    PermissionPrompt(
                                        permanentlyDenied = askedOnce,
                                        onRequestPermission = {
                                            permissionLauncher.launch(StoragePermissions.requiredPermissions())
                                        },
                                        onOpenSettings = openAppSettings,
                                    )
                                } else {
                                    HomeScreen(
                                        viewModel = homeViewModel,
                                        settings = settings,
                                        syncVersion = syncVersion,
                                        favoriteUris = favoriteUris,
                                        playerManager = container.playerManager,
                                        thumbnailLoader = container.thumbnailLoader,
                                        isMuted = sessionMuted,
                                        isVisible = currentTab == AppTab.HOME && !isOverlayPlayerActive,
                                        onToggleMute = mainViewModel::toggleMute,
                                        onToggleFavorite = mainViewModel::toggleFavorite,
                                        onFileUnavailable = mainViewModel::markVideoUnavailable,
                                    )
                                }
                            }

                            AppTab.LIBRARY -> {
                                if (!hasAccess) {
                                    PermissionPrompt(
                                        permanentlyDenied = askedOnce,
                                        onRequestPermission = {
                                            permissionLauncher.launch(StoragePermissions.requiredPermissions())
                                        },
                                        onOpenSettings = openAppSettings,
                                    )
                                } else {
                                    LibraryScreen(
                                        viewModel = libraryViewModel,
                                        thumbnailLoader = container.thumbnailLoader,
                                        sortOrder = settings.sortOrder,
                                        isSyncing = isSyncing,
                                        onRefresh = mainViewModel::triggerIncrementalSync,
                                    )
                                }
                            }

                            AppTab.FAVORITES -> {
                                if (!hasAccess) {
                                    PermissionPrompt(
                                        permanentlyDenied = askedOnce,
                                        onRequestPermission = {
                                            permissionLauncher.launch(StoragePermissions.requiredPermissions())
                                        },
                                        onOpenSettings = openAppSettings,
                                    )
                                } else {
                                    FavoritesScreen(
                                        viewModel = favoritesViewModel,
                                        thumbnailLoader = container.thumbnailLoader,
                                    )
                                }
                            }

                            AppTab.SETTINGS -> {
                                SettingsScreen(
                                    viewModel = settingsViewModel,
                                    settings = settings,
                                    accessState = accessState,
                                    onRequestMoreMedia = {
                                        permissionLauncher.launch(StoragePermissions.requiredPermissions())
                                    },
                                    onLibraryUpdated = mainViewModel::notifyLibraryChanged,
                                )
                            }
                        }
                    }
                }
            }

            BottomNavBar(
                currentTab = currentTab,
                onTabSelected = { target ->
                    if (target == currentTab && target == AppTab.LIBRARY) {
                        libraryViewModel.handleBack()
                    } else {
                        mainViewModel.selectTab(target)
                    }
                },
            )
        }

        // Full-screen isolated vertical player for a selected Library folder
        if (isLibraryPlayerActive && folderPlayerIndex != null && openFolderId != null) {
            BackHandler {
                libraryViewModel.closeVideoPlayer()
            }
            VerticalVideoFeed(
                feedKey = "library:$openFolderId",
                videos = folderContents.videos,
                favoriteUris = favoriteUris,
                playerManager = container.playerManager,
                thumbnailLoader = container.thumbnailLoader,
                autoplay = settings.autoplay,
                isMuted = sessionMuted,
                scalingMode = settings.scalingMode,
                isLooping = false,
                isVisible = true,
                applyBottomNavInset = true,
                initialIndex = folderPlayerIndex,
                showBackButton = true,
                onBack = { libraryViewModel.closeVideoPlayer() },
                onPageSettled = { index, _ -> libraryViewModel.openVideoPlayer(index) },
                onToggleMute = mainViewModel::toggleMute,
                onToggleFavorite = mainViewModel::toggleFavorite,
                onLoadMore = libraryViewModel::loadMoreFolderVideos,
                onFileUnavailable = mainViewModel::markVideoUnavailable,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Full-screen isolated vertical player for Favorites
        if (isFavoritesPlayerActive && favStartIndex != null) {
            BackHandler {
                favoritesViewModel.closePlayer()
            }
            VerticalVideoFeed(
                feedKey = "favorites",
                videos = favoriteVideos,
                favoriteUris = favoriteUris,
                playerManager = container.playerManager,
                thumbnailLoader = container.thumbnailLoader,
                autoplay = settings.autoplay,
                isMuted = sessionMuted,
                scalingMode = settings.scalingMode,
                isLooping = false,
                isVisible = true,
                applyBottomNavInset = true,
                initialIndex = favStartIndex,
                showBackButton = true,
                onBack = { favoritesViewModel.closePlayer() },
                onPageSettled = { index, _ -> favoritesViewModel.openPlayer(index) },
                onToggleMute = mainViewModel::toggleMute,
                onToggleFavorite = mainViewModel::toggleFavorite,
                onFileUnavailable = mainViewModel::markVideoUnavailable,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
