package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.prefs.AppTab
import com.example.data.prefs.UserSettings
import com.example.data.prefs.VideoScalingMode
import com.example.data.prefs.VideoSortOrder
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SecondaryGray
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.Formatters
import com.example.util.MediaAccessState

private enum class ActiveSettingsDialog {
    STARTUP_TAB,
    SORT_ORDER,
    SCALING_MODE,
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    settings: UserSettings,
    accessState: MediaAccessState,
    onRequestMoreMedia: () -> Unit,
    onLibraryUpdated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val indexedCount by viewModel.indexedVideoCount.collectAsStateWithLifecycle()
    val favoriteCount by viewModel.favoriteCount.collectAsStateWithLifecycle()
    val totalMediaBytes by viewModel.totalMediaBytes.collectAsStateWithLifecycle()
    val cacheStats by viewModel.cacheStats.collectAsStateWithLifecycle()

    var dialog by rememberSaveable { mutableStateOf<ActiveSettingsDialog?>(null) }
    val listState = rememberLazyListState()

    val refreshCompleteLabel = stringResource(R.string.settings_refresh_complete)
    val thumbsClearedLabel = stringResource(R.string.settings_thumbs_cleared)

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSizes()
    }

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
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = PrimaryWhite,
            )
            if (cacheStats.statusMessage != null) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = cacheStats.statusMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryGray,
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = HairlineDivider)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally)
                .testTag("settings_list"),
        ) {
            item(key = "sec_playback") {
                SectionHeader(stringResource(R.string.settings_section_playback))
            }

            item(key = "startup_tab") {
                SettingsValueRow(
                    title = stringResource(R.string.settings_startup_tab),
                    value = tabLabel(settings.startupTab),
                    onClick = { dialog = ActiveSettingsDialog.STARTUP_TAB },
                    testTag = "setting_startup_tab",
                )
            }

            item(key = "all_videos") {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_all_videos),
                    subtitle = stringResource(R.string.settings_all_videos_desc),
                    checked = settings.allVideosEnabled,
                    onCheckedChange = viewModel::setAllVideosEnabled,
                    testTag = "setting_all_videos",
                )
            }

            item(key = "autoplay") {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_autoplay),
                    subtitle = stringResource(R.string.settings_autoplay_desc),
                    checked = settings.autoplay,
                    onCheckedChange = viewModel::setAutoplay,
                    testTag = "setting_autoplay",
                )
            }

            item(key = "remember_mute") {
                SettingsToggleRow(
                    title = stringResource(R.string.settings_remember_mute),
                    subtitle = stringResource(R.string.settings_remember_mute_desc),
                    checked = settings.rememberMute,
                    onCheckedChange = viewModel::setRememberMute,
                    testTag = "setting_remember_mute",
                )
            }

            item(key = "scaling_mode") {
                SettingsValueRow(
                    title = stringResource(R.string.settings_scaling_mode),
                    value = scalingLabel(settings.scalingMode),
                    onClick = { dialog = ActiveSettingsDialog.SCALING_MODE },
                    testTag = "setting_scaling_mode",
                )
            }

            item(key = "sec_library") {
                SectionDivider()
                SectionHeader(stringResource(R.string.settings_section_library))
            }

            item(key = "sort_order") {
                SettingsValueRow(
                    title = stringResource(R.string.settings_sort_order),
                    value = sortLabel(settings.sortOrder),
                    onClick = { dialog = ActiveSettingsDialog.SORT_ORDER },
                    testTag = "setting_sort_order",
                )
            }

            if (accessState == MediaAccessState.GRANTED_PARTIAL) {
                item(key = "partial_access") {
                    SettingsValueRow(
                        title = stringResource(R.string.settings_permission_partial),
                        value = stringResource(R.string.settings_permission_grant_more),
                        onClick = onRequestMoreMedia,
                        testTag = "setting_manage_access",
                    )
                }
            }

            item(key = "refresh_library") {
                SettingsActionRow(
                    title = stringResource(R.string.settings_refresh_library),
                    subtitle = if (cacheStats.isRefreshing) {
                        stringResource(R.string.settings_refreshing)
                    } else {
                        stringResource(R.string.settings_refresh_library_desc)
                    },
                    isLoading = cacheStats.isRefreshing,
                    onClick = {
                        viewModel.manualRefresh(
                            fullReindex = false,
                            onLibraryUpdated = onLibraryUpdated,
                            doneMessage = refreshCompleteLabel,
                        )
                    },
                    testTag = "setting_refresh_library",
                )
            }

            item(key = "full_reindex") {
                SettingsActionRow(
                    title = stringResource(R.string.settings_full_reindex),
                    subtitle = stringResource(R.string.settings_full_reindex_desc),
                    isLoading = false,
                    enabled = !cacheStats.isRefreshing,
                    onClick = {
                        viewModel.manualRefresh(
                            fullReindex = true,
                            onLibraryUpdated = onLibraryUpdated,
                            doneMessage = refreshCompleteLabel,
                        )
                    },
                    testTag = "setting_full_reindex",
                )
            }

            item(key = "sec_storage") {
                SectionDivider()
                SectionHeader(stringResource(R.string.settings_section_storage))
            }

            item(key = "info_videos") {
                InfoRow(
                    label = stringResource(R.string.settings_indexed_videos),
                    value = "$indexedCount · ${Formatters.formatBytes(totalMediaBytes)}",
                )
            }

            item(key = "info_favorites") {
                InfoRow(
                    label = stringResource(R.string.settings_favorites_count),
                    value = favoriteCount.toString(),
                )
            }

            item(key = "info_db") {
                InfoRow(
                    label = stringResource(R.string.settings_db_size),
                    value = Formatters.formatBytes(cacheStats.databaseSizeBytes),
                )
            }

            item(key = "info_thumbs") {
                InfoRow(
                    label = stringResource(R.string.settings_thumb_cache),
                    value = Formatters.formatBytes(cacheStats.thumbnailCacheBytes),
                )
            }

            item(key = "info_last_sync") {
                InfoRow(
                    label = stringResource(R.string.settings_last_sync),
                    value = Formatters.formatTimestamp(
                        settings.lastIndexedMs,
                        stringResource(R.string.settings_never),
                    ),
                )
            }

            item(key = "clear_thumbs") {
                SettingsActionRow(
                    title = stringResource(R.string.settings_clear_thumbs),
                    subtitle = null,
                    isLoading = false,
                    onClick = { viewModel.clearThumbnailCache(thumbsClearedLabel) },
                    testTag = "setting_clear_thumbs",
                )
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    when (dialog) {
        ActiveSettingsDialog.STARTUP_TAB -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_startup_tab),
                options = AppTab.entries,
                selected = settings.startupTab,
                labelOf = { tabLabel(it) },
                onSelect = {
                    viewModel.setStartupTab(it)
                    dialog = null
                },
                onDismiss = { dialog = null },
            )
        }
        ActiveSettingsDialog.SORT_ORDER -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_sort_order),
                options = VideoSortOrder.entries,
                selected = settings.sortOrder,
                labelOf = { sortLabel(it) },
                onSelect = {
                    viewModel.setSortOrder(it)
                    dialog = null
                },
                onDismiss = { dialog = null },
            )
        }
        ActiveSettingsDialog.SCALING_MODE -> {
            SingleChoiceDialog(
                title = stringResource(R.string.settings_scaling_mode),
                options = VideoScalingMode.entries,
                selected = settings.scalingMode,
                labelOf = { scalingLabel(it) },
                onSelect = {
                    viewModel.setScalingMode(it)
                    dialog = null
                },
                onDismiss = { dialog = null },
            )
        }
        null -> Unit
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MutedGray,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = HairlineDivider,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = PrimaryWhite,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MutedGray,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureBlack,
                checkedTrackColor = PrimaryWhite,
                uncheckedThumbColor = SecondaryGray,
                uncheckedTrackColor = SurfaceElevated,
                uncheckedBorderColor = MutedGray,
            ),
        )
    }
}

@Composable
private fun SettingsValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = PrimaryWhite,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryGray,
        )
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String?,
    isLoading: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(enabled = enabled && !isLoading, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) PrimaryWhite else MutedGray,
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedGray,
                )
            }
        }
        if (isLoading) {
            CircularProgressIndicator(
                color = SecondaryGray,
                strokeWidth = 1.5.dp,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryGray,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = PrimaryWhite,
        )
    }
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        titleContentColor = PrimaryWhite,
        textContentColor = SecondaryGray,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelect(option) }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (option == selected) PrimaryWhite else SecondaryGray,
                            modifier = Modifier.weight(1f),
                        )
                        if (option == selected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = PrimaryWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cd_back), color = SecondaryGray)
            }
        },
    )
}

@Composable
private fun tabLabel(tab: AppTab): String = when (tab) {
    AppTab.HOME -> stringResource(R.string.nav_home)
    AppTab.LIBRARY -> stringResource(R.string.nav_library)
    AppTab.FAVORITES -> stringResource(R.string.nav_favorites)
    AppTab.SETTINGS -> stringResource(R.string.nav_settings)
}

@Composable
private fun sortLabel(order: VideoSortOrder): String = when (order) {
    VideoSortOrder.NEWEST -> stringResource(R.string.settings_sort_newest)
    VideoSortOrder.OLDEST -> stringResource(R.string.settings_sort_oldest)
    VideoSortOrder.NAME -> stringResource(R.string.settings_sort_name)
    VideoSortOrder.SIZE -> stringResource(R.string.settings_sort_size)
}

@Composable
private fun scalingLabel(mode: VideoScalingMode): String = when (mode) {
    VideoScalingMode.FIT -> stringResource(R.string.settings_scaling_fit)
    VideoScalingMode.FILL -> stringResource(R.string.settings_scaling_fill)
}
