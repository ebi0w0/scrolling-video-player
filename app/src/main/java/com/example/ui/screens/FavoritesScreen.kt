package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.media.ThumbnailLoader
import com.example.ui.components.EmptyState
import com.example.ui.components.VideoThumbnail
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.PureBlack
import com.example.ui.theme.ScrimBlack
import com.example.ui.theme.SecondaryGray
import com.example.ui.viewmodel.FavoritesViewModel
import com.example.util.Formatters

@Composable
fun FavoritesScreen(
    viewModel: FavoritesViewModel,
    thumbnailLoader: ThumbnailLoader,
    modifier: Modifier = Modifier,
) {
    val favorites by viewModel.favoriteVideos.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .statusBarsPadding()
            .displayCutoutPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.favorites_title),
                style = MaterialTheme.typography.titleLarge,
                color = PrimaryWhite,
                modifier = Modifier.weight(1f),
            )
            if (favorites.isNotEmpty()) {
                IconButton(
                    onClick = { viewModel.openPlayer(0) },
                    modifier = Modifier.testTag("favorites_play_all_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(R.string.favorites_watch_all),
                        tint = SecondaryGray,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = HairlineDivider)

        if (favorites.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.FavoriteBorder,
                title = stringResource(R.string.empty_favorites_title),
                body = stringResource(R.string.empty_favorites_body),
            )
        } else {
            val gridState = rememberLazyGridState()
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                state = gridState,
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("favorites_grid"),
            ) {
                itemsIndexed(
                    items = favorites,
                    key = { _, item -> item.uri },
                ) { index, video ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(9f / 14f)
                            .clickable { viewModel.openPlayer(index) }
                            .testTag("favorite_item_$index"),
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
                }
            }
        }
    }
}
