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

data class ActivePlaybackState(
    val activeUri: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasRenderedFirstFrame: Boolean = false,
    val errorUri: String? = null,
    val isMuted: Boolean = false,
)

/**
 * Manages a single reusable ExoPlayer instance across the entire application to keep
 * memory consumption minimal and avoid hardware decoder exhaustion on low-end devices.
 */
@UnstableApi
class SharedPlayerManager(private val context: Context) {
    private var exoPlayer: ExoPlayer? = null
    private var currentUri: String? = null
    private var desiredPlayWhenReady: Boolean = false

    private val _state = MutableStateFlow(ActivePlaybackState())
    val state: StateFlow<ActivePlaybackState> = _state.asStateFlow()

    var onFileError: ((String) -> Unit)? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(isPlaying = isPlaying)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.value = _state.value.copy(
                isBuffering = playbackState == Player.STATE_BUFFERING,
            )
        }

        override fun onRenderedFirstFrame() {
            _state.value = _state.value.copy(
                hasRenderedFirstFrame = true,
                errorUri = null,
            )
        }

        override fun onPlayerError(error: PlaybackException) {
            val failedUri = currentUri
            _state.value = _state.value.copy(
                isPlaying = false,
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

    fun loadAndMaybePlay(uri: String, autoplay: Boolean) {
        val player = getOrCreatePlayer()
        if (currentUri == uri && _state.value.errorUri == null) {
            if (autoplay && !player.isPlaying) {
                player.playWhenReady = true
            }
            return
        }

        currentUri = uri
        desiredPlayWhenReady = autoplay
        _state.value = _state.value.copy(
            activeUri = uri,
            hasRenderedFirstFrame = false,
            errorUri = null,
            isBuffering = true,
            isPlaying = false,
        )

        runCatching {
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(MediaItem.fromUri(Uri.parse(uri)))
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.playWhenReady = autoplay
            player.prepare()
        }.onFailure {
            _state.value = _state.value.copy(
                errorUri = uri,
                isBuffering = false,
                isPlaying = false,
            )
            onFileError?.invoke(uri)
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (_state.value.errorUri != null) return
        if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) {
            desiredPlayWhenReady = false
            player.playWhenReady = false
        } else {
            desiredPlayWhenReady = true
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.playWhenReady = true
        }
    }

    fun pause() {
        exoPlayer?.playWhenReady = false
    }

    fun resumeIfDesired() {
        if (desiredPlayWhenReady && _state.value.errorUri == null) {
            exoPlayer?.playWhenReady = true
        }
    }

    fun setMuted(muted: Boolean) {
        _state.value = _state.value.copy(isMuted = muted)
        exoPlayer?.volume = if (muted) 0f else 1f
    }

    fun stopAndDetach() {
        currentUri = null
        desiredPlayWhenReady = false
        exoPlayer?.apply {
            playWhenReady = false
            stop()
            clearMediaItems()
        }
        _state.value = _state.value.copy(
            activeUri = null,
            isPlaying = false,
            isBuffering = false,
            hasRenderedFirstFrame = false,
            errorUri = null,
        )
    }

    fun release() {
        exoPlayer?.removeListener(listener)
        exoPlayer?.release()
        exoPlayer = null
        currentUri = null
        desiredPlayWhenReady = false
        _state.value = ActivePlaybackState(isMuted = _state.value.isMuted)
    }
}
