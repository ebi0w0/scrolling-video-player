package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Lightweight, zero-dependency thumbnail loader with a bounded in-memory LruCache
 * and a small JPEG disk cache under cacheDir/thumbs.
 */
class ThumbnailLoader(private val context: Context) {
    private val cacheDir = File(context.cacheDir, "thumbs").apply { mkdirs() }

    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    private val cacheSizeKb = (maxMemoryKb / 10).coerceIn(4 * 1024, 16 * 1024)

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int =
            (bitmap.byteCount / 1024).coerceAtLeast(1)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val loadDispatcher = Dispatchers.IO.limitedParallelism(3)

    fun getFromMemory(uri: String): Bitmap? = memoryCache.get(uri)

    suspend fun load(
        uri: String,
        targetWidth: Int = 360,
        targetHeight: Int = 480,
    ): Bitmap? {
        memoryCache.get(uri)?.let { return it }

        return withContext(loadDispatcher) {
            memoryCache.get(uri)?.let { return@withContext it }

            val diskFile = diskCacheFile(uri)
            if (diskFile.exists() && diskFile.length() > 0L) {
                runCatching {
                    BitmapFactory.decodeFile(diskFile.absolutePath)
                }.getOrNull()?.let { decoded ->
                    memoryCache.put(uri, decoded)
                    return@withContext decoded
                }
            }

            val parsedUri = runCatching { Uri.parse(uri) }.getOrNull() ?: return@withContext null
            val bitmap = decodeSystemThumbnail(parsedUri, targetWidth, targetHeight)
                ?: decodeFallbackFrame(parsedUri)

            if (bitmap != null) {
                memoryCache.put(uri, bitmap)
                persistToDisk(diskFile, bitmap)
            }
            bitmap
        }
    }

    suspend fun clearDiskCache(): Long = withContext(Dispatchers.IO) {
        memoryCache.evictAll()
        val files = cacheDir.listFiles().orEmpty()
        files.forEach { runCatching { it.delete() } }
        calculateDiskCacheSizeBytes()
    }

    suspend fun calculateDiskCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun trimMemory() {
        memoryCache.trimToSize(cacheSizeKb / 2)
    }

    private fun decodeSystemThumbnail(uri: Uri, width: Int, height: Int): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                context.contentResolver.loadThumbnail(uri, Size(width, height), null)
            }.getOrNull()
        } else {
            null
        }
    }

    private fun decodeFallbackFrame(uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    0L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    480,
                    480,
                )
            } else {
                val raw = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: return null
                scaleDownIfNeeded(raw, 480)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun persistToDisk(file: File, bitmap: Bitmap) {
        runCatching {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 76, out)
            }
        }
    }

    private fun diskCacheFile(key: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        val hex = buildString(24) {
            for (i in 0 until 12) {
                val v = digest[i].toInt() and 0xFF
                append(HEX_CHARS[v ushr 4])
                append(HEX_CHARS[v and 0x0F])
            }
        }
        return File(cacheDir, "$hex.jpg")
    }

    companion object {
        private const val HEX_CHARS = "0123456789abcdef"
    }
}
