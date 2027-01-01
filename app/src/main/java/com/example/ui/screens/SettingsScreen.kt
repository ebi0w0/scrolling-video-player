package com.example.ui.screens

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
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.prefs.AppTab
import com.example.data.prefs.UserSettings
import com.example.data.prefs.VideoScalingMode
import com.example.data.prefs.VideoSortOrder
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.glassPressScale
import com.example.ui.theme.GlassFillElevated
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.PureBlack
import com.example.ui.theme.SecondaryGray
import com.example.ui.viewmodel.SettingsViewModel
import com.example.util.Formatters
import com.example.util.MediaAccessState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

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
    hazeState: HazeState,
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

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dockClearance = navBottom + 96.dp

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSizes()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 84.dp,
                bottom = dockClearance,
            ),
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .statusBarsPadding()
                .displayCutoutPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .testTag("settings_list"),
        ) {
            item(key = "sec_playback") {
                SectionHeader(stringResource(R.string.settings_section_playback))
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 14.dp,
                    enableBlur = false,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        SettingsValueRow(
                            title = stringResource(R.string.settings_startup_tab),
                            value = tabLabel(settings.startupTab),
                            onClick = { dialog = ActiveSettingsDialog.STARTUP_TAB },
                            testTag = "setting_startup_tab",
                        )
                        RowDivider()
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_all_videos),
                            subtitle = stringResource(R.string.settings_all_videos_desc),
                            checked = settings.allVideosEnabled,
                            onCheckedChange = viewModel::setAllVideosEnabled,
                            testTag = "setting_all_videos",
                        )
                        RowDivider()
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_autoplay),
                            subtitle = stringResource(R.string.settings_autoplay_desc),
                            checked = settings.autoplay,
                            onCheckedChange = viewModel::setAutoplay,
                            testTag = "setting_autoplay",
                        )
                        RowDivider()
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_remember_mute),
                            subtitle = stringResource(R.string.settings_remember_mute_desc),
                            checked = settings.rememberMute,
                            onCheckedChange = viewModel::setRememberMute,
                            testTag = "setting_remember_mute",
                        )
                        RowDivider()
                        SettingsValueRow(
                            title = stringResource(R.string.settings_scaling_mode),
                            value = scalingLabel(settings.scalingMode),
                            onClick = { dialog = ActiveSettingsDialog.SCALING_MODE },
                            testTag = "setting_scaling_mode",
                        )
                    }
                }
            }

            item(key = "sec_library") {
                SectionHeader(stringResource(R.string.settings_section_library))
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 14.dp,
                    enableBlur = false,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        SettingsValueRow(
                            title = stringResource(R.string.settings_sort_order),
                            value = sortLabel(settings.sortOrder),
                            onClick = { dialog = ActiveSettingsDialog.SORT_ORDER },
                            testTag = "setting_sort_order",
                        )
                        if (accessState == MediaAccessState.GRANTED_PARTIAL) {
                            RowDivider()
                            SettingsValueRow(
                                title = stringResource(R.string.settings_permission_partial),
                                value = stringResource(R.string.settings_permission_grant_more),
                                onClick = onRequestMoreMedia,
                                testTag = "setting_manage_access",
                            )
                        }
                        RowDivider()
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
                        RowDivider()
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
                }
            }

            item(key = "sec_storage") {
                SectionHeader(stringResource(R.string.settings_section_storage))
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 14.dp,
                    enableBlur = false,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        InfoRow(
                            label = stringResource(R.string.settings_indexed_videos),
                            value = "$indexedCount · ${Formatters.formatBytes(totalMediaBytes)}",
                        )
                        RowDivider()
                        InfoRow(
                            label = stringResource(R.string.settings_favorites_count),
                            value = favoriteCount.toString(),
                        )
                        RowDivider()
                        InfoRow(
                            label = stringResource(R.string.settings_db_size),
                            value = Formatters.formatBytes(cacheStats.databaseSizeBytes),
                        )
                        RowDivider()
                        InfoRow(
                            label = stringResource(R.string.settings_thumb_cache),
                            value = Formatters.formatBytes(cacheStats.thumbnailCacheBytes),
                        )
                        RowDivider()
                        InfoRow(
                            label = stringResource(R.string.settings_last_sync),
                            value = Formatters.formatTimestamp(
                                settings.lastIndexedMs,
                                stringResource(R.string.settings_never),
                            ),
                        )
                        RowDivider()
                        SettingsActionRow(
                            title = stringResource(R.string.settings_clear_thumbs),
                            subtitle = null,
                            isLoading = false,
                            onClick = { viewModel.clearThumbnailCache(thumbsClearedLabel) },
                            testTag = "setting_clear_thumbs",
                        )
                    }
                }
            }
        }

        // Single blurred floating glass header
        LiquidGlassSurface(
            shape = CircleShape,
            hazeState = hazeState,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .heightIn(min = 54.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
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
        }
    }

    when (dialog) {
        ActiveSettingsDialog.STARTUP_TAB -> {
            SingleChoiceGlassDialog(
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
            SingleChoiceGlassDialog(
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
            SingleChoiceGlassDialog(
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
        color = SecondaryGray.copy(alpha = 0.78f),
        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = HairlineDivider,
        modifier = Modifier.padding(horizontal = 16.dp),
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
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .glassPressScale(interaction, pressedScale = 0.985f)
            .clickable(interactionSource = interaction, indication = null) {
                onCheckedChange(!checked)
            }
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
                checkedTrackColor = PrimaryWhite.copy(alpha = 0.90f),
                uncheckedThumbColor = SecondaryGray,
                uncheckedTrackColor = GlassFillElevated,
                uncheckedBorderColor = Color.White.copy(alpha = 0.20f),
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
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .glassPressScale(interaction, pressedScale = 0.985f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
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
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .glassPressScale(interaction, pressedScale = 0.985f)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 11.dp)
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
                color = PrimaryWhite,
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
private fun <T> SingleChoiceGlassDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassSurface(
            shape = RoundedCornerShape(24.dp),
            shadowElevation = 24.dp,
            fillAlpha = 0.12f,
            enableBlur = false,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 340.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = PrimaryWhite,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                options.forEach { option ->
                    val interaction = remember { MutableInteractionSource() }
                    val isSelected = option == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .glassPressScale(interaction, pressedScale = 0.96f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                            ) { onSelect(option) }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            ),
                            color = if (isSelected) PrimaryWhite else SecondaryGray,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = PrimaryWhite,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 44.dp)
                        .glassPressScale(closeInteraction, pressedScale = 0.94f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            onClick = onDismiss,
                        )
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.cd_back),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SecondaryGray,
                    )
                }
            }
        }
    }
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
