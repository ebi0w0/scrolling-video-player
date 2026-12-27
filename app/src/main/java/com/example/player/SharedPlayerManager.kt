package com.example.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FeedPlaybackSnapshot(
    val uri: String,
    val positionMs: Long,
    val shouldPlay: Boolean,
)

data class ActivePlaybackState(
    val activeFeedKey: String? = null,
    val activeUri: String? = null,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val isBuffering: Boolean = false,
    val hasRenderedFirstFrame: Boolean = false,
    val errorUri: String? = null,
    val isMuted: Boolean = false,
)

/**
 * Manages a single reusable ExoPlayer instance across the entire application to keep
 * memory consumption minimal and avoid hardware decoder exhaustion on low-end devices.
 *
 * Also tracks per-feed playback snapshots (URI, exact position, play/pause intent) so
 * switching between tabs restores the exact video and playback position seamlessly.
 */
@UnstableApi
class SharedPlayerManager(private val context: Context) {
    private var exoPlayer: ExoPlayer? = null
    private var activeFeedKey: String? = null
    private var currentUri: String? = null
    private var desiredPlayWhenReady: Boolean = false
    private var pendingSeekPositionMs: Long? = null

    // Per-feed saved snapshot (home, library:<folderId>, favorites)
    private val feedSnapshots = HashMap<String, FeedPlaybackSnapshot>()

    // Per-video-URI position memory inside each feed (bounded LRU to stay tiny)
    private val perVideoPositions = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
            size > MAX_SAVED_POSITIONS
    }

    private val _state = MutableStateFlow(ActivePlaybackState())
    val state: StateFlow<ActivePlaybackState> = _state.asStateFlow()

    var onFileError: ((String) -> Unit)? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(isPlaying = isPlaying)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            _state.value = _state.value.copy(playWhenReady = playWhenReady)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer
            if (playbackState == Player.STATE_READY && player != null) {
                val seekTarget = pendingSeekPositionMs
                if (seekTarget != null && seekTarget > 0L && player.currentMediaItem?.mediaId == currentUri) {
                    val safeSeek = if (player.duration != C.TIME_UNSET && player.duration > 0L) {
                        seekTarget.coerceIn(0L, (player.duration - 150L).coerceAtLeast(0L))
                    } else {
                        seekTarget
                    }
                    player.seekTo(safeSeek)
                    pendingSeekPositionMs = null
                }
            }
            _state.value = _state.value.copy(
                isBuffering = playbackState == Player.STATE_BUFFERING,
            )
        }

        override fun onRenderedFirstFrame() {
            val renderedMediaId = exoPlayer?.currentMediaItem?.mediaId
            // Strictly ignore stale frames belonging to a previous video during rapid scrolling
            if (currentUri != null && renderedMediaId == currentUri) {
                _state.value = _state.value.copy(
                    hasRenderedFirstFrame = true,
                    errorUri = null,
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val failedUri = currentUri
            _state.value = _state.value.copy(
                isPlaying = false,
                playWhenReady = false,
                isBuffering = false,
                errorUri = failedUri,
            )
            if (failedUri != null) {
                onFileError?.invoke(failedUri)
            }
        }
    }

    fun getOrCreatePlayer(): ExoPlayer {
        exoPlayer?.let { return it }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 1_500,
                /* maxBufferMs = */ 6_000,
                /* bufferForPlaybackMs = */ 350,
                /* bufferForPlaybackAfterRebufferMs = */ 750,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val player = ExoPlayer.Builder(context.applicationContext)
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true)
                setHandleAudioBecomingNoisy(true)
                repeatMode = Player.REPEAT_MODE_ONE
                volume = if (_state.value.isMuted) 0f else 1f
                addListener(listener)
            }

        exoPlayer = player
        return player
    }

    fun getSavedFeedSnapshot(feedKey: String): FeedPlaybackSnapshot? = feedSnapshots[feedKey]

    fun getCurrentPositionMs(): Long = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun isFeedActive(feedKey: String): Boolean = activeFeedKey == feedKey

    /**
     * Loads [uri] for [feedKey], saving the previous video's exact position first.
     * If returning to the same video within [feedKey], restores its exact saved position
     * and play/pause intent (if [restoreFeedIntent] is true).
     */
    fun loadForFeed(
        feedKey: String,
        uri: String,
        autoplay: Boolean,
        restoreFeedIntent: Boolean = false,
    ) {
        val player = getOrCreatePlayer()

        // Same feed & same video already prepared and error-free -> just apply play/pause state
        if (activeFeedKey == feedKey && currentUri == uri && _state.value.errorUri == null) {
            val saved = feedSnapshots[feedKey]
            val targetPlay = if (restoreFeedIntent && saved?.uri == uri) {
                saved.shouldPlay
            } else {
                desiredPlayWhenReady
            }
            desiredPlayWhenReady = targetPlay
            player.playWhenReady = targetPlay
            _state.value = _state.value.copy(playWhenReady = targetPlay)
            return
        }

        // Save outgoing video's exact position before switching media items
        saveCurrentSnapshot()

        val feedSnapshot = feedSnapshots[feedKey]
        val positionKey = positionKey(feedKey, uri)
        val savedPosition = when {
            restoreFeedIntent && feedSnapshot?.uri == uri -> feedSnapshot.positionMs
            else -> perVideoPositions[positionKey] ?: 0L
        }
        val targetPlay = if (restoreFeedIntent && feedSnapshot?.uri == uri) {
            feedSnapshot.shouldPlay
        } else {
            autoplay
        }

        activeFeedKey = feedKey
        currentUri = uri
        desiredPlayWhenReady = targetPlay
        pendingSeekPositionMs = if (savedPosition > 0L) savedPosition else null

        _state.value = _state.value.copy(
            activeFeedKey = feedKey,
            activeUri = uri,
            hasRenderedFirstFrame = false,
            errorUri = null,
            isBuffering = true,
            isPlaying = false,
            playWhenReady = targetPlay,
        )

        val mediaItem = MediaItem.Builder()
            .setMediaId(uri)
            .setUri(Uri.parse(uri))
            .build()

        runCatching {
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(mediaItem, savedPosition.coerceAtLeast(0L))
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.playWhenReady = targetPlay
            player.prepare()
        }.onFailure {
            pendingSeekPositionMs = null
            _state.value = _state.value.copy(
                errorUri = uri,
                isBuffering = false,
                isPlaying = false,
                playWhenReady = false,
            )
            onFileError?.invoke(uri)
        }
    }

    /**
     * Toggles play/pause synchronously using the authoritative [desiredPlayWhenReady]
     * state and returns the new intended playing state.
     */
    fun togglePlayPause(): Boolean {
        val player = exoPlayer ?: return false
        if (_state.value.errorUri != null) return false

        val nextPlay = !desiredPlayWhenReady
        desiredPlayWhenReady = nextPlay
        if (nextPlay) {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.playWhenReady = true
            player.play()
        } else {
            player.playWhenReady = false
            player.pause()
        }
        saveCurrentSnapshot()
        _state.value = _state.value.copy(playWhenReady = nextPlay)
        return nextPlay
    }

    fun pauseIfActiveFeed(feedKey: String) {
        if (activeFeedKey == feedKey) {
            saveCurrentSnapshot()
            exoPlayer?.playWhenReady = false
            exoPlayer?.pause()
        }
    }

    fun pauseForLifecycle() {
        saveCurrentSnapshot()
        exoPlayer?.playWhenReady = false
        exoPlayer?.pause()
    }

    fun resumeIfDesiredForFeed(feedKey: String) {
        if (activeFeedKey == feedKey && desiredPlayWhenReady && _state.value.errorUri == null) {
            exoPlayer?.playWhenReady = true
            exoPlayer?.play()
        }
    }

    fun setMuted(muted: Boolean) {
        _state.value = _state.value.copy(isMuted = muted)
        exoPlayer?.volume = if (muted) 0f else 1f
    }

    /**
     * Clears the current playback state when scrolling begins so a previous video's
     * frame cannot flash onto the incoming page. Saves the outgoing video's position first.
     */
    fun onScrollStarted(feedKey: String) {
        if (activeFeedKey != feedKey) return
        saveCurrentSnapshot()
        exoPlayer?.pause()
    }

    fun release() {
        saveCurrentSnapshot()
        exoPlayer?.removeListener(listener)
        exoPlayer?.release()
        exoPlayer = null
        activeFeedKey = null
        currentUri = null
        desiredPlayWhenReady = false
        pendingSeekPositionMs = null
        _state.value = ActivePlaybackState(isMuted = _state.value.isMuted)
    }

    private fun saveCurrentSnapshot() {
        val feed = activeFeedKey ?: return
        val uri = currentUri ?: return
        val player = exoPlayer ?: return
        val pos = if (player.currentMediaItem?.mediaId == uri) {
            player.currentPosition.coerceAtLeast(0L)
        } else {
            perVideoPositions[positionKey(feed, uri)] ?: 0L
        }
        perVideoPositions[positionKey(feed, uri)] = pos
        feedSnapshots[feed] = FeedPlaybackSnapshot(
            uri = uri,
            positionMs = pos,
            shouldPlay = desiredPlayWhenReady,
        )
    }

    private fun positionKey(feedKey: String, uri: String): String = "$feedKey::$uri"

    companion object {
        private const val MAX_SAVED_POSITIONS = 200
    }
}
