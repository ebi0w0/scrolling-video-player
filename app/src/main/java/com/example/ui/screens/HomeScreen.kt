package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.example.data.media.ThumbnailLoader
import com.example.data.prefs.UserSettings
import com.example.player.SharedPlayerManager
import com.example.ui.components.EmptyState
import com.example.ui.components.VerticalVideoFeed
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PureBlack
import com.example.ui.viewmodel.HomeViewModel

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    settings: UserSettings,
    syncVersion: Int,
    favoriteUris: Set<String>,
    playerManager: SharedPlayerManager,
    thumbnailLoader: ThumbnailLoader,
    isMuted: Boolean,
    isVisible: Boolean,
    onToggleMute: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onFileUnavailable: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(settings.sortOrder, syncVersion) {
        viewModel.ensureLoaded(settings.sortOrder, syncVersion)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        when {
            !settings.allVideosEnabled -> {
                EmptyState(
                    icon = Icons.Outlined.SlowMotionVideo,
                    title = stringResource(R.string.empty_all_videos_disabled_title),
                    body = stringResource(R.string.empty_all_videos_disabled_body),
                )
            }
            state.isLoadingInitial -> {
                CircularProgressIndicator(
                    color = MutedGray,
                    strokeWidth = 1.5.dp,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            state.videos.isEmpty() -> {
                EmptyState(
                    icon = Icons.Outlined.VideoLibrary,
                    title = stringResource(R.string.empty_home_title),
                    body = stringResource(R.string.empty_home_body),
                )
            }
            else -> {
                VerticalVideoFeed(
                    feedKey = "home",
                    videos = state.videos,
                    favoriteUris = favoriteUris,
                    playerManager = playerManager,
                    thumbnailLoader = thumbnailLoader,
                    autoplay = settings.autoplay,
                    isMuted = isMuted,
                    scalingMode = settings.scalingMode,
                    isLooping = !state.hasMore,
                    isVisible = isVisible,
                    applyBottomNavInset = false,
                    initialIndex = state.lastPlayedIndex,
                    showBackButton = false,
                    onPageSettled = viewModel::updateLastPlayed,
                    onToggleMute = onToggleMute,
                    onToggleFavorite = onToggleFavorite,
                    onLoadMore = viewModel::loadMore,
                    onFileUnavailable = onFileUnavailable,
                )
            }
        }
    }
}
