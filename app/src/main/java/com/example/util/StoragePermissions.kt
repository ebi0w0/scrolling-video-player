package com.example.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

enum class MediaAccessState {
    GRANTED_FULL,
    GRANTED_PARTIAL,
    DENIED,
}

object StoragePermissions {
    fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
        )
        else -> arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
        )
    }

    fun checkAccessState(context: Context): MediaAccessState {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val hasFull = isGranted(context, Manifest.permission.READ_MEDIA_VIDEO)
                val hasPartial = isGranted(
                    context,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
                )
                when {
                    hasFull -> MediaAccessState.GRANTED_FULL
                    hasPartial -> MediaAccessState.GRANTED_PARTIAL
                    else -> MediaAccessState.DENIED
                }
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                if (isGranted(context, Manifest.permission.READ_MEDIA_VIDEO)) {
                    MediaAccessState.GRANTED_FULL
                } else {
                    MediaAccessState.DENIED
                }
            }
            else -> {
                if (isGranted(context, Manifest.permission.READ_EXTERNAL_STORAGE)) {
                    MediaAccessState.GRANTED_FULL
                } else {
                    MediaAccessState.DENIED
                }
            }
        }
    }

    fun hasAnyAccess(state: MediaAccessState): Boolean =
        state == MediaAccessState.GRANTED_FULL || state == MediaAccessState.GRANTED_PARTIAL

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
