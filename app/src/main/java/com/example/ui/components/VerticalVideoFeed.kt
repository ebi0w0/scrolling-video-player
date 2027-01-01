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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

    // Keep a reference to the single reusable PlayerView for zero-latency frame screenshots
    var activePlayerView by remember { mutableStateOf<PlayerView?>(null) }

    // Screenshot feedback state
    var isSavingScreenshot by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var screenshotFeedbackText by remember { mutableStateOf<String?>(null) }
    var screenshotFeedbackTrigger by remember { mutableIntStateOf(0) }
    val screenshotSavedMsg = stringResource(R.string.screenshot_saved)
    val screenshotFailedMsg = stringResource(R.string.screenshot_failed)

    // Overlay feedback states
    var heartBurstTrigger by remember { mutableIntStateOf(0) }
    var heartBurstIsAdding by remember { mutableStateOf(true) }
    var showHeartBurst by remember { mutableStateOf(false) }

    var playPauseFlashTrigger by remember { mutableIntStateOf(0) }
    var lastFlashPlaying by remember { mutableStateOf(true) }
    var showPlayPauseFlash by remember { mutableStateOf(false) }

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

    LaunchedEffect(pagerState.isScrollInProgress, feedKey) {
        if (pagerState.isScrollInProgress) {
            playerManager.onScrollStarted(feedKey)
            if (zoomScale.value != 1f || zoomOffset.value != Offset.Zero) {
                zoomScale.snapTo(1f)
                zoomOffset.snapTo(Offset.Zero)
            }
        }
    }

    val currentRealIndex = (pagerState.currentPage % videos.size + videos.size) % videos.size
    val currentVideo = videos.getOrNull(currentRealIndex)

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

    val currentIsLoaded = currentVideo != null &&
        playbackState.activeFeedKey == feedKey &&
        playbackState.activeUri == currentVideo.uri
    val currentHasFrame = currentIsLoaded && playbackState.hasRenderedFirstFrame
    val currentHasError = currentIsLoaded && playbackState.errorUri == currentVideo.uri
    val showVideoSurface = isVisible &&
        !pagerState.isScrollInProgress &&
        currentHasFrame &&
        !currentHasError

    // Floating dock occupies ~82dp above nav bar on Home tab; clear it cleanly
    val bottomControlsPadding = if (applyBottomNavInset) 12.dp else 86.dp

    val displayTitle = remember(currentVideo?.displayName) {
        cleanVideoTitle(currentVideo?.displayName.orEmpty())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .onSizeChanged { containerSize = it },
    ) {
        // Single reusable PlayerView kept alive across all swipes to avoid TextureView/View churn.
        // Hidden until the newly settled video renders its first frame so stale frames never show.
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
                    alpha = if (showVideoSurface) 1f else 0f
                    scaleX = zoomScale.value
                    scaleY = zoomScale.value
                    translationX = zoomOffset.value.x
                    translationY = zoomOffset.value.y
                },
        )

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
            val revealUnderlyingVideo = isActivePage && showVideoSurface && hasFrame && !hasError

            val currentActive by rememberUpdatedState(isActivePage)
            val currentHasError by rememberUpdatedState(hasError)
            val currentIsFavorited by rememberUpdatedState(isFavorited)
            val currentUri by rememberUpdatedState(video.uri)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (revealUnderlyingVideo) Color.Transparent else PureBlack)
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
                if (!revealUnderlyingVideo && !hasError) {
                    VideoThumbnail(
                        uri = video.uri,
                        thumbnailLoader = thumbnailLoader,
                        contentScale = thumbScale,
                        targetWidth = 540,
                        targetHeight = 960,
                        showPlaceholderIcon = false,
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
                    )
                }

                // Glass error card for corrupted/missing/unsupported files
                if (hasError) {
                    LiquidGlassSurface(
                        modifier = Modifier.align(Alignment.Center),
                        shape = RoundedCornerShape(22.dp),
                        overVideo = true,
                        enableBlur = false,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BrokenImage,
                                contentDescription = null,
                                tint = SecondaryGray,
                                modifier = Modifier.size(30.dp),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.video_load_error),
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrimaryWhite,
                            )
                        }
                    }
                }

                // Glass paused glyph (translucent dark tint, no blur over video)
                if (isActivePage && hasFrame && isUserPaused && !showPlayPauseFlash && !hasError) {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(62.dp),
                        shape = CircleShape,
                        overVideo = true,
                        shadowElevation = 12.dp,
                        enableBlur = false,
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play),
                            tint = PrimaryWhite,
                            modifier = Modifier.size(32.dp),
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

        // Brief glass play/pause tap confirmation
        AnimatedVisibility(
            visible = showPlayPauseFlash,
            enter = fadeIn(tween(90)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            LiquidGlassSurface(
                modifier = Modifier.size(62.dp),
                shape = CircleShape,
                overVideo = true,
                shadowElevation = 12.dp,
                enableBlur = false,
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (lastFlashPlaying) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = null,
                    tint = PrimaryWhite,
                    modifier = Modifier.size(30.dp),
                )
            }
        }

        // Subtle heart animation on double-tap favorite toggle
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
                tint = PrimaryWhite.copy(alpha = 0.94f),
                modifier = Modifier
                    .size(78.dp)
                    .graphicsLayer {
                        scaleX = heartScale
                        scaleY = heartScale
                    },
            )
        }

        // Screenshot saved/failed glass toast capsule
        AnimatedVisibility(
            visible = screenshotFeedbackText != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(240)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = bottomControlsPadding + 52.dp),
        ) {
            LiquidGlassSurface(
                shape = CircleShape,
                overVideo = true,
                shadowElevation = 10.dp,
                enableBlur = false,
            ) {
                Text(
                    text = screenshotFeedbackText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = PrimaryWhite,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // Optional top-left floating glass back button (Library/Favorites player)
        if (showBackButton) {
            LiquidGlassIconButton(
                onClick = onBack,
                visualSize = 38.dp,
                overVideo = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(start = 10.dp, top = 8.dp)
                    .graphicsLayer { alpha = controlsAlpha }
                    .testTag("player_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = PrimaryWhite,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        // Top-right small floating glass screenshot button (dark tint, no blur over video)
        LiquidGlassIconButton(
            onClick = {
                val video = currentVideo ?: return@LiquidGlassIconButton
                if (isSavingScreenshot) return@LiquidGlassIconButton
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
            visualSize = 38.dp,
            enabled = !isSavingScreenshot,
            overVideo = true,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(end = 10.dp, top = 8.dp)
                .graphicsLayer { alpha = controlsAlpha }
                .testTag("player_screenshot_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoCamera,
                contentDescription = stringResource(R.string.cd_screenshot),
                tint = PrimaryWhite,
                modifier = Modifier.size(18.dp),
            )
        }

        // Bottom bar of subtle floating glass title capsule + mute/unmute glass button
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 10.dp, bottom = bottomControlsPadding)
                .graphicsLayer { alpha = controlsAlpha },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (displayTitle.isNotBlank()) {
                LiquidGlassSurface(
                    shape = CircleShape,
                    overVideo = true,
                    shadowElevation = 8.dp,
                    enableBlur = false,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 260.dp)
                        .padding(end = 10.dp)
                        .testTag("player_title_capsule"),
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.65f),
                                offset = Offset(0f, 1f),
                                blurRadius = 3f,
                            ),
                        ),
                        color = PrimaryWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            LiquidGlassIconButton(
                onClick = onToggleMute,
                visualSize = 38.dp,
                overVideo = true,
                modifier = Modifier.testTag("player_mute_button"),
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

private fun cleanVideoTitle(displayName: String): String {
    val trimmed = displayName.trim()
    val dot = trimmed.lastIndexOf('.')
    return if (dot > 0 && trimmed.length - dot <= 5) {
        trimmed.substring(0, dot)
    } else {
        trimmed
    }
}
