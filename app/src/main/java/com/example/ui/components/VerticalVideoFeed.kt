package com.example.ui.components

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.db.VideoEntity
import com.example.data.media.ThumbnailLoader
import com.example.data.prefs.VideoScalingMode
import com.example.player.SharedPlayerManager
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.PureBlack
import com.example.ui.theme.ScrimBlack
import com.example.ui.theme.SecondaryGray
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VerticalVideoFeed(
    videos: List<VideoEntity>,
    favoriteUris: Set<String>,
    playerManager: SharedPlayerManager,
    thumbnailLoader: ThumbnailLoader,
    autoplay: Boolean,
    isMuted: Boolean,
    scalingMode: VideoScalingMode,
    isLooping: Boolean,
    isVisible: Boolean,
    applyBottomNavInset: Boolean,
    initialIndex: Int = 0,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onToggleMute: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onLoadMore: () -> Unit = {},
    onFileUnavailable: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (videos.isEmpty()) return

    val playbackState by playerManager.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep looping playlists endless without duplicating lists in memory
    val virtualCount = remember(videos.size, isLooping) {
        if (isLooping && videos.size > 1) Int.MAX_VALUE else videos.size
    }
    val startPage = remember(videos.size, isLooping, initialIndex) {
        val safeInitial = initialIndex.coerceIn(0, (videos.size - 1).coerceAtLeast(0))
        if (isLooping && videos.size > 1) {
            val mid = Int.MAX_VALUE / 2
            mid - (mid % videos.size) + safeInitial
        } else {
            safeInitial
        }
    }

    val pagerState = rememberPagerState(
        initialPage = startPage,
        pageCount = { virtualCount },
    )

    // Overlay feedback states (brief, subtle, monochrome)
    var heartBurstTrigger by remember { mutableIntStateOf(0) }
    var heartBurstIsAdding by remember { mutableStateOf(true) }
    var showHeartBurst by remember { mutableStateOf(false) }

    var playPauseFlashTrigger by remember { mutableIntStateOf(0) }
    var lastFlashPlaying by remember { mutableStateOf(true) }
    var showPlayPauseFlash by remember { mutableStateOf(false) }
    var lastInteractionId by remember { mutableLongStateOf(0L) }

    LaunchedEffect(heartBurstTrigger) {
        if (heartBurstTrigger > 0) {
            showHeartBurst = true
            delay(520L)
            showHeartBurst = false
        }
    }

    LaunchedEffect(playPauseFlashTrigger) {
        if (playPauseFlashTrigger > 0) {
            showPlayPauseFlash = true
            delay(460L)
            showPlayPauseFlash = false
        }
    }

    LaunchedEffect(isMuted) {
        playerManager.setMuted(isMuted)
    }

    DisposableEffect(playerManager, onFileUnavailable) {
        playerManager.onFileError = { failedUri ->
            onFileUnavailable(failedUri)
        }
        onDispose {
            if (playerManager.onFileError != null) {
                playerManager.onFileError = null
            }
        }
    }

    // Pause when screen/app goes to background, release decoder when tab hidden
    DisposableEffect(lifecycleOwner, isVisible) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> playerManager.pause()
                Lifecycle.Event.ON_RESUME -> if (isVisible && autoplay) playerManager.resumeIfDesired()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playerManager.pause()
        }
    }

    // Activate only the currently visible settled video on the shared single ExoPlayer
    val currentRealIndex = (pagerState.currentPage % videos.size + videos.size) % videos.size
    val currentVideo = videos.getOrNull(currentRealIndex)

    LaunchedEffect(currentVideo?.uri, isVisible, autoplay, pagerState.isScrollInProgress) {
        if (!isVisible) {
            playerManager.pause()
            return@LaunchedEffect
        }
        val video = currentVideo ?: return@LaunchedEffect
        if (!pagerState.isScrollInProgress) {
            playerManager.loadAndMaybePlay(video.uri, autoplay = autoplay)
        }
    }

    // Prefetch next page from Room when approaching end of loaded window
    LaunchedEffect(currentRealIndex, videos.size) {
        if (currentRealIndex >= videos.size - 5) {
            onLoadMore()
        }
    }

    val resizeMode = when (scalingMode) {
        VideoScalingMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        VideoScalingMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    }
    val thumbScale = when (scalingMode) {
        VideoScalingMode.FIT -> ContentScale.Fit
        VideoScalingMode.FILL -> ContentScale.Crop
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        VerticalPager(
            state = pagerState,
            beyondViewportPageCount = 0,
            key = { page ->
                val idx = (page % videos.size + videos.size) % videos.size
                "${videos[idx].uri}_$page"
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("video_vertical_pager"),
        ) { page ->
            val realIdx = (page % videos.size + videos.size) % videos.size
            val video = videos[realIdx]
            val isActivePage = page == pagerState.currentPage && !pagerState.isScrollInProgress
            val isThisPlaying = playbackState.activeUri == video.uri && playbackState.isPlaying
            val hasFrame = playbackState.activeUri == video.uri && playbackState.hasRenderedFirstFrame
            val hasError = playbackState.errorUri == video.uri
            val isFavorited = video.uri in favoriteUris

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PureBlack)
                    .pointerInput(video.uri, isFavorited) {
                        detectTapGestures(
                            onTap = {
                                if (isActivePage && !hasError) {
                                    val willBePlaying = !playbackState.isPlaying
                                    playerManager.togglePlayPause()
                                    lastFlashPlaying = willBePlaying
                                    lastInteractionId++
                                    playPauseFlashTrigger++
                                }
                            },
                            onDoubleTap = {
                                val nextFav = !isFavorited
                                onToggleFavorite(video.uri)
                                heartBurstIsAdding = nextFav
                                heartBurstTrigger++
                            },
                        )
                    },
            ) {
                // Lightweight thumbnail stays underneath until ExoPlayer renders first frame
                if (!hasFrame && !hasError) {
                    VideoThumbnail(
                        uri = video.uri,
                        thumbnailLoader = thumbnailLoader,
                        contentScale = thumbScale,
                        targetWidth = 540,
                        targetHeight = 960,
                        showPlaceholderIcon = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Single shared PlayerView attached ONLY to the active settled page
                if (isActivePage && isVisible && !hasError) {
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx)
                                .inflate(R.layout.player_view_texture, null, false) as PlayerView)
                                .apply {
                                    this.resizeMode = resizeMode
                                    this.player = playerManager.getOrCreatePlayer()
                                }
                        },
                        update = { view ->
                            view.resizeMode = resizeMode
                            val shared = playerManager.getOrCreatePlayer()
                            if (view.player !== shared) {
                                view.player = shared
                            }
                        },
                        onRelease = { view ->
                            view.player = null
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = if (hasFrame) 1f else 0f
                            },
                    )
                }

                // Graceful error state for deleted, corrupted, or unsupported video files
                if (hasError) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BrokenImage,
                            contentDescription = null,
                            tint = SecondaryGray,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.video_load_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryGray,
                        )
                    }
                }

                // Persistent subtle paused indicator only when user paused active video
                if (isActivePage && hasFrame && !isThisPlaying && !showPlayPauseFlash && !hasError) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(ScrimBlack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play),
                            tint = PrimaryWhite,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }

        // Brief monochrome play/pause tap confirmation
        AnimatedVisibility(
            visible = showPlayPauseFlash,
            enter = fadeIn(tween(110)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ScrimBlack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (lastFlashPlaying) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = null,
                    tint = PrimaryWhite,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        // Subtle temporary heart animation on double-tap favorite toggle
        val heartScale by animateFloatAsState(
            targetValue = if (showHeartBurst) 1f else 0.72f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "favorite_heart_scale",
        )
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = fadeIn(tween(90)),
            exit = fadeOut(tween(260)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Icon(
                imageVector = if (heartBurstIsAdding) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = null,
                tint = PrimaryWhite.copy(alpha = 0.92f),
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                    },
            )
        }

        // Optional back button when launched inside Library or Favorites player
        if (showBackButton) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 6.dp, top = 6.dp)
                    .testTag("player_back_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ScrimBlack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = PrimaryWhite,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Small mute/unmute button in bottom-right corner above navigation bar
        IconButton(
            onClick = onToggleMute,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(
                    if (applyBottomNavInset) Modifier.navigationBarsPadding() else Modifier,
                )
                .padding(end = 10.dp, bottom = 10.dp)
                .testTag("player_mute_button"),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ScrimBlack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Outlined.VolumeOff
                    } else {
                        Icons.AutoMirrored.Outlined.VolumeUp
                    },
                    contentDescription = stringResource(
                        if (isMuted) R.string.cd_unmute else R.string.cd_mute,
                    ),
                    tint = PrimaryWhite,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
