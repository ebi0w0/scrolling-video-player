package com.example.ui.components

import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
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
import com.example.util.VideoScreenshotHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun VerticalVideoFeed(
    feedKey: String,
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
    onPageSettled: (realIndex: Int, uri: String) -> Unit = { _, _ -> },
    onToggleMute: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onLoadMore: () -> Unit = {},
    onFileUnavailable: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (videos.isEmpty()) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playbackState by playerManager.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    // Keep looping playlists endless without duplicating lists in memory
    val virtualCount = remember(videos.size, isLooping) {
        if (isLooping && videos.size > 1) Int.MAX_VALUE else videos.size
    }
    val startPage = remember(feedKey, isLooping) {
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

    // Pinch-to-zoom state (smooth spring return on release)
    val zoomScale = remember { Animatable(1f) }
    val zoomOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var isPinching by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    // Keep a reference to the active PlayerView for zero-latency frame screenshots
    var activePlayerView by remember { mutableStateOf<PlayerView?>(null) }

    // Screenshot feedback state
    var isSavingScreenshot by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var screenshotFeedbackText by remember { mutableStateOf<String?>(null) }
    var screenshotFeedbackTrigger by remember { mutableIntStateOf(0) }
    val screenshotSavedMsg = stringResource(R.string.screenshot_saved)
    val screenshotFailedMsg = stringResource(R.string.screenshot_failed)

    // Overlay feedback states (brief, subtle, monochrome)
    var heartBurstTrigger by remember { mutableIntStateOf(0) }
    var heartBurstIsAdding by remember { mutableStateOf(true) }
    var showHeartBurst by remember { mutableStateOf(false) }

    var playPauseFlashTrigger by remember { mutableIntStateOf(0) }
    var lastFlashPlaying by remember { mutableStateOf(true) }
    var showPlayPauseFlash by remember { mutableStateOf(false) }

    // Track whether this mount should restore the feed's saved play/pause intent
    var shouldRestoreFeedIntent by remember(feedKey) { mutableStateOf(true) }

    LaunchedEffect(heartBurstTrigger) {
        if (heartBurstTrigger > 0) {
            showHeartBurst = true
            delay(500L)
            showHeartBurst = false
        }
    }

    LaunchedEffect(playPauseFlashTrigger) {
        if (playPauseFlashTrigger > 0) {
            showPlayPauseFlash = true
            delay(420L)
            showPlayPauseFlash = false
        }
    }

    LaunchedEffect(screenshotFeedbackTrigger) {
        if (screenshotFeedbackTrigger > 0) {
            showShutterFlash = true
            delay(140L)
            showShutterFlash = false
            delay(1_050L)
            screenshotFeedbackText = null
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
            playerManager.onFileError = null
        }
    }

    // Pause and save exact position on background or tab switch (never pause another active feed)
    DisposableEffect(lifecycleOwner, feedKey, isVisible) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    playerManager.pauseForLifecycle()
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (isVisible) {
                        playerManager.resumeIfDesiredForFeed(feedKey)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            playerManager.pauseIfActiveFeed(feedKey)
        }
    }

    // Immediately pause & snapshot when user starts scrolling so no stale frame lingers
    LaunchedEffect(pagerState.isScrollInProgress, feedKey) {
        if (pagerState.isScrollInProgress) {
            playerManager.onScrollStarted(feedKey)
            activePlayerView = null
            // Reset zoom if page starts changing
            if (zoomScale.value != 1f || zoomOffset.value != Offset.Zero) {
                zoomScale.snapTo(1f)
                zoomOffset.snapTo(Offset.Zero)
            }
        }
    }

    val currentRealIndex = (pagerState.currentPage % videos.size + videos.size) % videos.size
    val currentVideo = videos.getOrNull(currentRealIndex)

    // Activate only the currently visible settled video on the single shared ExoPlayer
    LaunchedEffect(currentVideo?.uri, currentRealIndex, isVisible, autoplay, pagerState.isScrollInProgress, feedKey) {
        if (!isVisible) {
            playerManager.pauseIfActiveFeed(feedKey)
            return@LaunchedEffect
        }
        val video = currentVideo ?: return@LaunchedEffect
        if (!pagerState.isScrollInProgress) {
            onPageSettled(currentRealIndex, video.uri)
            val restoreIntent = shouldRestoreFeedIntent
            shouldRestoreFeedIntent = false
            playerManager.loadForFeed(
                feedKey = feedKey,
                uri = video.uri,
                autoplay = autoplay,
                restoreFeedIntent = restoreIntent,
            )
        }
    }

    // Silently warm adjacent thumbnails in memory cache so swiping never flashes a stale/blank frame
    LaunchedEffect(currentRealIndex, videos.size) {
        if (currentRealIndex >= videos.size - 5) {
            onLoadMore()
        }
        if (videos.size > 1) {
            val nextIdx = (currentRealIndex + 1) % videos.size
            val prevIdx = (currentRealIndex - 1 + videos.size) % videos.size
            thumbnailLoader.load(videos[nextIdx].uri, targetWidth = 540, targetHeight = 960)
            thumbnailLoader.load(videos[prevIdx].uri, targetWidth = 540, targetHeight = 960)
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

    val controlsAlpha by animateFloatAsState(
        targetValue = if (isPinching) 0f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "controls_alpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .onSizeChanged { containerSize = it },
    ) {
        VerticalPager(
            state = pagerState,
            userScrollEnabled = !isPinching,
            beyondViewportPageCount = 0,
            key = { page ->
                val idx = (page % videos.size + videos.size) % videos.size
                "${feedKey}_${videos[idx].uri}_$page"
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    // Intercept ONLY when 2+ fingers are pressed (pinch-to-zoom);
                    // single-finger scrolling and taps pass straight through untouched.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var zooming = false
                        do {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                if (!zooming) {
                                    zooming = true
                                    isPinching = true
                                }
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val newScale = (zoomScale.value * zoomChange).coerceIn(1f, 3.5f)
                                val maxOffsetX = (containerSize.width * (newScale - 1f)) / 2f
                                val maxOffsetY = (containerSize.height * (newScale - 1f)) / 2f
                                val newOffset = Offset(
                                    x = (zoomOffset.value.x + panChange.x).coerceIn(-maxOffsetX, maxOffsetX),
                                    y = (zoomOffset.value.y + panChange.y).coerceIn(-maxOffsetY, maxOffsetY),
                                )
                                scope.launch {
                                    zoomScale.snapTo(newScale)
                                    zoomOffset.snapTo(newOffset)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })

                        if (zooming) {
                            isPinching = false
                            val springSpec = spring<Float>(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMediumLow,
                            )
                            val offsetSpringSpec = spring<Offset>(
                                dampingRatio = 0.78f,
                                stiffness = Spring.StiffnessMediumLow,
                            )
                            scope.launch {
                                zoomScale.animateTo(1f, animationSpec = springSpec)
                            }
                            scope.launch {
                                zoomOffset.animateTo(Offset.Zero, animationSpec = offsetSpringSpec)
                            }
                        }
                    }
                }
                .testTag("video_vertical_pager"),
        ) { page ->
            val realIdx = (page % videos.size + videos.size) % videos.size
            val video = videos[realIdx]
            val isActivePage = page == pagerState.currentPage && !pagerState.isScrollInProgress
            val isThisLoaded = playbackState.activeFeedKey == feedKey &&
                playbackState.activeUri == video.uri
            val hasFrame = isThisLoaded && playbackState.hasRenderedFirstFrame
            val hasError = isThisLoaded && playbackState.errorUri == video.uri
            val isUserPaused = isThisLoaded && !playbackState.playWhenReady
            val isFavorited = video.uri in favoriteUris

            val currentActive by rememberUpdatedState(isActivePage)
            val currentHasError by rememberUpdatedState(hasError)
            val currentIsFavorited by rememberUpdatedState(isFavorited)
            val currentUri by rememberUpdatedState(video.uri)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PureBlack)
                    .pointerInput(video.uri) {
                        detectTapGestures(
                            onTap = {
                                if (currentActive && !currentHasError) {
                                    val nowPlaying = playerManager.togglePlayPause()
                                    lastFlashPlaying = nowPlaying
                                    playPauseFlashTrigger++
                                }
                            },
                            onDoubleTap = {
                                val nextFav = !currentIsFavorited
                                onToggleFavorite(currentUri)
                                heartBurstIsAdding = nextFav
                                heartBurstTrigger++
                            },
                        )
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isActivePage) {
                                Modifier.graphicsLayer {
                                    scaleX = zoomScale.value
                                    scaleY = zoomScale.value
                                    translationX = zoomOffset.value.x
                                    translationY = zoomOffset.value.y
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    // Own thumbnail stays underneath strictly until THIS video renders its first frame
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

                    // Attach single shared PlayerView ONLY when THIS video is actively loaded & settled
                    if (isActivePage && isVisible && isThisLoaded && !hasError) {
                        AndroidView(
                            factory = { ctx ->
                                (LayoutInflater.from(ctx)
                                    .inflate(R.layout.player_view_texture, null, false) as PlayerView)
                                    .apply {
                                        this.resizeMode = resizeMode
                                        this.player = playerManager.getOrCreatePlayer()
                                        activePlayerView = this
                                    }
                            },
                            update = { view ->
                                view.resizeMode = resizeMode
                                val shared = playerManager.getOrCreatePlayer()
                                if (view.player !== shared) {
                                    view.player = shared
                                }
                                activePlayerView = view
                            },
                            onRelease = { view ->
                                if (activePlayerView === view) {
                                    activePlayerView = null
                                }
                                view.player = null
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = if (hasFrame) 1f else 0f
                                },
                        )
                    }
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

                // Persistent subtle paused indicator only when explicitly paused by the user
                if (isActivePage && hasFrame && isUserPaused && !showPlayPauseFlash && !hasError) {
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

        // Brief white shutter flash when taking a screenshot
        AnimatedVisibility(
            visible = showShutterFlash,
            enter = fadeIn(tween(40)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.28f)),
            )
        }

        // Brief monochrome play/pause tap confirmation
        AnimatedVisibility(
            visible = showPlayPauseFlash,
            enter = fadeIn(tween(90)),
            exit = fadeOut(tween(220)),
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
            exit = fadeOut(tween(240)),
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

        // Subtle screenshot saved/failed toast pill
        AnimatedVisibility(
            visible = screenshotFeedbackText != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (applyBottomNavInset) Modifier.navigationBarsPadding() else Modifier,
                )
                .padding(bottom = 20.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(ScrimBlack)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = screenshotFeedbackText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = PrimaryWhite,
                )
            }
        }

        // Optional back button when launched inside Library or Favorites player
        if (showBackButton) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(start = 6.dp, top = 6.dp)
                    .graphicsLayer { alpha = controlsAlpha }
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

        // Small screenshot button on the top right
        IconButton(
            onClick = {
                val video = currentVideo ?: return@IconButton
                if (isSavingScreenshot) return@IconButton
                isSavingScreenshot = true
                scope.launch {
                    val saved = VideoScreenshotHelper.captureAndSave(
                        context = context,
                        playerView = activePlayerView,
                        videoUri = video.uri,
                        positionMs = playerManager.getCurrentPositionMs(),
                    )
                    screenshotFeedbackText = if (saved) screenshotSavedMsg else screenshotFailedMsg
                    screenshotFeedbackTrigger++
                    isSavingScreenshot = false
                }
            },
            enabled = !isSavingScreenshot,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(end = 10.dp, top = 6.dp)
                .graphicsLayer { alpha = controlsAlpha }
                .testTag("player_screenshot_button"),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(ScrimBlack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoCamera,
                    contentDescription = stringResource(R.string.cd_screenshot),
                    tint = PrimaryWhite,
                    modifier = Modifier.size(17.dp),
                )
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
                .graphicsLayer { alpha = controlsAlpha }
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
