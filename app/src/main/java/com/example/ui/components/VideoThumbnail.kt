package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.ThumbnailLoader
import com.example.ui.theme.MutedGray
import com.example.ui.theme.SurfaceDark

@Composable
fun VideoThumbnail(
    uri: String,
    thumbnailLoader: ThumbnailLoader,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    targetWidth: Int = 360,
    targetHeight: Int = 480,
    showPlaceholderIcon: Boolean = true,
) {
    var bitmap by remember(uri) {
        mutableStateOf<Bitmap?>(thumbnailLoader.getFromMemory(uri))
    }

    LaunchedEffect(uri, targetWidth, targetHeight) {
        if (bitmap == null) {
            bitmap = thumbnailLoader.load(
                uri = uri,
                targetWidth = targetWidth,
                targetHeight = targetHeight,
            )
        }
    }

    Box(
        modifier = modifier.background(SurfaceDark),
        contentAlignment = Alignment.Center,
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null && !currentBitmap.isRecycled) {
            Image(
                bitmap = currentBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_video_thumbnail),
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (showPlaceholderIcon) {
            Icon(
                imageVector = Icons.Outlined.Videocam,
                contentDescription = null,
                tint = MutedGray,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
