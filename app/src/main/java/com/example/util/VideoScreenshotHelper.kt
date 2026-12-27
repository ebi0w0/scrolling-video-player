package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object VideoScreenshotHelper {
    /**
     * Captures the current displayed video frame instantly from [playerView]'s TextureView
     * if available, otherwise falls back to MediaMetadataRetriever at [positionMs].
     * Saves directly to Pictures/Frame via scoped MediaStore (zero extra permissions on API 29+).
     */
    suspend fun captureAndSave(
        context: Context,
        playerView: PlayerView?,
        videoUri: String,
        positionMs: Long,
    ): Boolean {
        val textureBitmap = tryCaptureTextureView(playerView)
        return withContext(Dispatchers.IO) {
            val bitmap = textureBitmap ?: decodeFrameAt(context, videoUri, positionMs)
                ?: return@withContext false
            try {
                saveBitmap(context, bitmap)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    private fun tryCaptureTextureView(playerView: PlayerView?): Bitmap? {
        if (playerView == null) return null
        val surface = playerView.videoSurfaceView ?: findTextureView(playerView)
        val textureView = surface as? TextureView ?: return null
        if (!textureView.isAvailable) return null
        return runCatching { textureView.bitmap }.getOrNull()
    }

    private fun findTextureView(group: ViewGroup): TextureView? {
        for (i in 0 until group.childCount) {
            val child: View = group.getChildAt(i)
            if (child is TextureView) return child
            if (child is ViewGroup) {
                val found = findTextureView(child)
                if (found != null) return found
            }
        }
        return null
    }

    private fun decodeFrameAt(context: Context, uriString: String, positionMs: Long): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uriString))
            retriever.getFrameAtTime(
                (positionMs.coerceAtLeast(0L)) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST,
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveBitmap(context: Context, bitmap: Bitmap): Boolean {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val fileName = "Frame_$timestamp.jpg"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Frame")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false
            val saved = runCatching {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
                } ?: false
            }.getOrDefault(false)

            if (saved) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                resolver.delete(uri, null, null)
                false
            }
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                "Frame",
            ).apply { mkdirs() }
            val file = File(dir, fileName)
            runCatching {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
                }
            }.getOrDefault(false)
        }
    }
}
