package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.db.FolderSummary
import com.example.data.db.StorageVolumeSummary
import com.example.data.media.ThumbnailLoader
import com.example.data.prefs.VideoSortOrder
import com.example.ui.components.EmptyState
import com.example.ui.components.LiquidGlassIconButton
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.VideoThumbnail
import com.example.ui.components.glassPressScale
import com.example.ui.theme.GlassFillElevated
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondaryGray
import com.example.ui.viewmodel.LibraryViewModel
import com.example.util.Formatters
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    thumbnailLoader: ThumbnailLoader,
    sortOrder: VideoSortOrder,
    isSyncing: Boolean,
    hazeState: HazeState,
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

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dockClearance = navBottom + 96.dp

    Box(modifier = modifier.fillMaxSize()) {
        // Scrollable static content marked as Haze source for the blurred header & floating dock
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
        ) {
            if (openFolder == null) {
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
                        contentPadding = PaddingValues(
                            start = 14.dp,
                            end = 14.dp,
                            top = if (volumes.size > 1) 142.dp else 88.dp,
                            bottom = dockClearance,
                        ),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .displayCutoutPadding()
                            .testTag("library_folder_list"),
                    ) {
                        item(key = "folders_glass_card") {
                            // Group folders in one crisp 22dp Liquid Glass card (no per-item blur)
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(22.dp),
                                shadowElevation = 14.dp,
                                enableBlur = false,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    folders.forEachIndexed { idx, folder ->
                                        FolderRow(
                                            folder = folder,
                                            thumbnailLoader = thumbnailLoader,
                                            onClick = { viewModel.openFolder(folder, sortOrder) },
                                        )
                                        if (idx < folders.lastIndex) {
                                            HorizontalDivider(
                                                thickness = 0.5.dp,
                                                color = HairlineDivider,
                                                modifier = Modifier.padding(start = 84.dp, end = 16.dp),
                                            )
                                        }
                                    }
                                }
                            }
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
                            CircularProgressIndicator(color = SecondaryGray, strokeWidth = 1.5.dp)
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
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 84.dp,
                                bottom = dockClearance,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .displayCutoutPadding()
                                .testTag("library_folder_videos_grid"),
                        ) {
                            itemsIndexed(
                                items = folderContents.videos,
                                key = { _, item -> item.uri },
                            ) { index, video ->
                                val interaction = remember { MutableInteractionSource() }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glassPressScale(interaction, pressedScale = 0.95f)
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = null,
                                        ) { viewModel.openVideoPlayer(index) }
                                        .testTag("folder_video_item_$index"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(9f / 14f)
                                            .clip(RoundedCornerShape(14.dp)),
                                    ) {
                                        VideoThumbnail(
                                            uri = video.uri,
                                            thumbnailLoader = thumbnailLoader,
                                            targetWidth = 280,
                                            targetHeight = 420,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (video.durationMs > 0L) {
                                            LiquidGlassSurface(
                                                shape = CircleShape,
                                                overVideo = true,
                                                shadowElevation = 0.dp,
                                                enableBlur = false,
                                                borderWidth = 0.5.dp,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(6.dp),
                                            ) {
                                                Text(
                                                    text = Formatters.formatDuration(video.durationMs),
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.Medium,
                                                    ),
                                                    color = PrimaryWhite,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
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

        // Single blurred floating glass header over scrolling content
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            LiquidGlassSurface(
                shape = CircleShape,
                hazeState = hazeState,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (openFolder != null) 4.dp else 18.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (openFolder != null) {
                        LiquidGlassIconButton(
                            onClick = { viewModel.closeFolder() },
                            visualSize = 38.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.testTag("library_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = PrimaryWhite,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = openFolder?.folderName ?: stringResource(R.string.library_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = PrimaryWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (openFolder == null) {
                        LiquidGlassIconButton(
                            onClick = onRefresh,
                            enabled = !isSyncing,
                            visualSize = 38.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.testTag("library_refresh_button"),
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = PrimaryWhite,
                                    strokeWidth = 1.5.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                    tint = PrimaryWhite,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (openFolder == null && volumes.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                VolumeSelectorRow(
                    volumes = volumes,
                    selectedVolume = selectedVolume,
                    onSelectVolume = viewModel::selectVolume,
                )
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
    LiquidGlassSurface(
        shape = CircleShape,
        shadowElevation = 6.dp,
        enableBlur = false,
        modifier = Modifier.padding(horizontal = 2.dp),
    ) {
        LazyRow(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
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
}

@Composable
private fun VolumeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .glassPressScale(interaction, pressedScale = 0.94f)
            .clip(CircleShape)
            .background(if (selected) GlassFillElevated else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            ),
            color = if (selected) PrimaryWhite else SecondaryGray,
        )
    }
}

@Composable
private fun FolderRow(
    folder: FolderSummary,
    thumbnailLoader: ThumbnailLoader,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 74.dp)
            .glassPressScale(interaction, pressedScale = 0.98f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp)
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
                .clip(RoundedCornerShape(12.dp)),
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
                    color = SecondaryGray,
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
            tint = SecondaryGray,
            modifier = Modifier.size(20.dp),
        )
    }
}
