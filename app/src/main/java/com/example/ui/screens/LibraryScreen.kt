package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.db.FolderSummary
import com.example.data.db.StorageVolumeSummary
import com.example.data.media.ThumbnailLoader
import com.example.data.prefs.VideoSortOrder
import com.example.ui.components.EmptyState
import com.example.ui.components.VideoThumbnail
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.PureBlack
import com.example.ui.theme.ScrimBlack
import com.example.ui.theme.SecondaryGray
import com.example.ui.viewmodel.LibraryViewModel
import com.example.util.Formatters

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    thumbnailLoader: ThumbnailLoader,
    sortOrder: VideoSortOrder,
    isSyncing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val volumes by viewModel.storageVolumes.collectAsStateWithLifecycle()
    val selectedVolume by viewModel.selectedVolume.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val folderContents by viewModel.folderContents.collectAsStateWithLifecycle()

    LaunchedEffect(sortOrder) {
        viewModel.refreshFolderIfOpen(sortOrder)
    }

    val openFolder = folderContents.folder
    if (openFolder != null) {
        BackHandler {
            viewModel.closeFolder()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .displayCutoutPadding(),
    ) {
        // Minimal top header — back button appears ONLY inside a folder
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = if (openFolder != null) 4.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (openFolder != null) {
                IconButton(
                    onClick = { viewModel.closeFolder() },
                    modifier = Modifier.testTag("library_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = PrimaryWhite,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Text(
                text = openFolder?.folderName ?: stringResource(R.string.library_title),
                style = MaterialTheme.typography.titleLarge,
                color = PrimaryWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (openFolder == null) {
                IconButton(
                    onClick = onRefresh,
                    enabled = !isSyncing,
                    modifier = Modifier.testTag("library_refresh_button"),
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            color = SecondaryGray,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.cd_refresh),
                            tint = SecondaryGray,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = HairlineDivider)

        if (openFolder == null) {
            // Storage volume filter appears only when multiple volumes (e.g. internal + SD card) exist
            if (volumes.size > 1) {
                VolumeSelectorRow(
                    volumes = volumes,
                    selectedVolume = selectedVolume,
                    onSelectVolume = viewModel::selectVolume,
                )
                HorizontalDivider(thickness = 0.5.dp, color = HairlineDivider)
            }

            if (folders.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.Folder,
                    title = stringResource(R.string.empty_library_title),
                    body = stringResource(R.string.empty_library_body),
                )
            } else {
                val folderListState = rememberLazyListState()
                LazyColumn(
                    state = folderListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("library_folder_list"),
                ) {
                    items(items = folders, key = { it.folderId }) { folder ->
                        FolderRow(
                            folder = folder,
                            thumbnailLoader = thumbnailLoader,
                            onClick = { viewModel.openFolder(folder, sortOrder) },
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = HairlineDivider,
                            modifier = Modifier.padding(start = 84.dp),
                        )
                    }
                }
            }
        } else {
            val gridState = rememberLazyGridState()
            val shouldLoadMore by remember {
                derivedStateOf {
                    val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    lastVisible >= folderContents.videos.size - 9
                }
            }
            LaunchedEffect(shouldLoadMore, folderContents.videos.size, folderContents.hasMore) {
                if (shouldLoadMore && folderContents.hasMore) {
                    viewModel.loadMoreFolderVideos()
                }
            }

            when {
                folderContents.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MutedGray, strokeWidth = 1.5.dp)
                    }
                }
                folderContents.videos.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Outlined.Folder,
                        title = stringResource(R.string.empty_home_title),
                        body = stringResource(R.string.empty_home_body),
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = gridState,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("library_folder_videos_grid"),
                    ) {
                        itemsIndexed(
                            items = folderContents.videos,
                            key = { _, item -> item.uri },
                        ) { index, video ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.openVideoPlayer(index) }
                                    .testTag("folder_video_item_$index"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(9f / 14f)
                                        .clip(RoundedCornerShape(4.dp)),
                                ) {
                                    VideoThumbnail(
                                        uri = video.uri,
                                        thumbnailLoader = thumbnailLoader,
                                        targetWidth = 280,
                                        targetHeight = 420,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    if (video.durationMs > 0L) {
                                        Text(
                                            text = Formatters.formatDuration(video.durationMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PrimaryWhite,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(ScrimBlack)
                                                .padding(horizontal = 4.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = video.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeSelectorRow(
    volumes: List<StorageVolumeSummary>,
    selectedVolume: String?,
    onSelectVolume: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "all_volumes") {
            VolumeTab(
                label = "All",
                selected = selectedVolume == null,
                onClick = { onSelectVolume(null) },
                testTag = "volume_all",
            )
        }
        items(items = volumes, key = { it.volumeName }) { volume ->
            val label = if (volume.isRemovable) {
                stringResource(R.string.library_sd_card)
            } else {
                stringResource(R.string.library_internal_storage)
            }
            VolumeTab(
                label = label,
                selected = selectedVolume == volume.volumeName,
                onClick = { onSelectVolume(volume.volumeName) },
                testTag = "volume_${volume.volumeName}",
            )
        }
    }
}

@Composable
private fun VolumeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) PrimaryWhite else MutedGray,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(1.5.dp)
                    .background(if (selected) PrimaryWhite else PureBlack),
            )
        }
    }
}

@Composable
private fun FolderRow(
    folder: FolderSummary,
    thumbnailLoader: ThumbnailLoader,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("folder_row_${folder.folderName}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumbnail(
            uri = folder.previewUri,
            thumbnailLoader = thumbnailLoader,
            targetWidth = 180,
            targetHeight = 180,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.folderName,
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val countText = if (folder.videoCount == 1) {
                    stringResource(R.string.library_folder_count_one, folder.videoCount)
                } else {
                    stringResource(R.string.library_folder_count_other, folder.videoCount)
                }
                Text(
                    text = countText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (folder.isRemovable) {
                        Icons.Outlined.SdStorage
                    } else {
                        Icons.Outlined.Smartphone
                    },
                    contentDescription = stringResource(R.string.cd_storage),
                    tint = MutedGray,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MutedGray,
            modifier = Modifier.size(20.dp),
        )
    }
}
