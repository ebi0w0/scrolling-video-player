package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.prefs.AppTab
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.MutedGray
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.PureBlack

@Composable
fun BottomNavBar(
    currentTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PureBlack)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = HairlineDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavIconItem(
                selected = currentTab == AppTab.HOME,
                contentDescription = stringResource(R.string.nav_home),
                testTag = "nav_home",
                onClick = { onTabSelected(AppTab.HOME) },
            ) {
                Icon(
                    imageVector = if (currentTab == AppTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                    contentDescription = null,
                    tint = if (currentTab == AppTab.HOME) PrimaryWhite else MutedGray,
                    modifier = Modifier.size(24.dp),
                )
            }
            NavIconItem(
                selected = currentTab == AppTab.LIBRARY,
                contentDescription = stringResource(R.string.nav_library),
                testTag = "nav_library",
                onClick = { onTabSelected(AppTab.LIBRARY) },
            ) {
                Icon(
                    imageVector = if (currentTab == AppTab.LIBRARY) Icons.Filled.Folder else Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = if (currentTab == AppTab.LIBRARY) PrimaryWhite else MutedGray,
                    modifier = Modifier.size(24.dp),
                )
            }
            NavIconItem(
                selected = currentTab == AppTab.FAVORITES,
                contentDescription = stringResource(R.string.nav_favorites),
                testTag = "nav_favorites",
                onClick = { onTabSelected(AppTab.FAVORITES) },
            ) {
                Icon(
                    imageVector = if (currentTab == AppTab.FAVORITES) {
                        Icons.Filled.Favorite
                    } else {
                        Icons.Outlined.FavoriteBorder
                    },
                    contentDescription = null,
                    tint = if (currentTab == AppTab.FAVORITES) PrimaryWhite else MutedGray,
                    modifier = Modifier.size(22.dp),
                )
            }
            NavIconItem(
                selected = currentTab == AppTab.SETTINGS,
                contentDescription = stringResource(R.string.nav_settings),
                testTag = "nav_settings",
                onClick = { onTabSelected(AppTab.SETTINGS) },
            ) {
                Icon(
                    imageVector = if (currentTab == AppTab.SETTINGS) {
                        Icons.Filled.Settings
                    } else {
                        Icons.Outlined.Settings
                    },
                    contentDescription = null,
                    tint = if (currentTab == AppTab.SETTINGS) PrimaryWhite else MutedGray,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun NavIconItem(
    selected: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .semantics {
                this.contentDescription = contentDescription
                this.selected = selected
            }
            .testTag(testTag),
    ) {
        icon()
    }
}
