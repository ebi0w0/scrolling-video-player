package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.prefs.AppTab
import com.example.ui.theme.PrimaryWhite

private val NavBarSurface = Color(0xFF0C0C0C)
private val NavBarDivider = Color(0xFF1A1A1A)
private val NavPillActive = Color(0xFF222222)
private val NavIconInactive = Color(0xFF737373)

@Composable
fun BottomNavBar(
    currentTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(NavBarSurface)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = NavBarDivider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavPillItem(
                selected = currentTab == AppTab.HOME,
                contentDescription = stringResource(R.string.nav_home),
                testTag = "nav_home",
                onClick = { onTabSelected(AppTab.HOME) },
            ) { tint ->
                Icon(
                    imageVector = if (currentTab == AppTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
            NavPillItem(
                selected = currentTab == AppTab.LIBRARY,
                contentDescription = stringResource(R.string.nav_library),
                testTag = "nav_library",
                onClick = { onTabSelected(AppTab.LIBRARY) },
            ) { tint ->
                Icon(
                    imageVector = if (currentTab == AppTab.LIBRARY) Icons.Filled.Folder else Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp),
                )
            }
            NavPillItem(
                selected = currentTab == AppTab.FAVORITES,
                contentDescription = stringResource(R.string.nav_favorites),
                testTag = "nav_favorites",
                onClick = { onTabSelected(AppTab.FAVORITES) },
            ) { tint ->
                Icon(
                    imageVector = if (currentTab == AppTab.FAVORITES) {
                        Icons.Filled.Favorite
                    } else {
                        Icons.Outlined.FavoriteBorder
                    },
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
            NavPillItem(
                selected = currentTab == AppTab.SETTINGS,
                contentDescription = stringResource(R.string.nav_settings),
                testTag = "nav_settings",
                onClick = { onTabSelected(AppTab.SETTINGS) },
            ) { tint ->
                Icon(
                    imageVector = if (currentTab == AppTab.SETTINGS) {
                        Icons.Filled.Settings
                    } else {
                        Icons.Outlined.Settings
                    },
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun NavPillItem(
    selected: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val pillColor by animateColorAsState(
        targetValue = if (selected) NavPillActive else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "nav_pill_color",
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) PrimaryWhite else NavIconInactive,
        animationSpec = tween(durationMillis = 180),
        label = "nav_icon_tint",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "nav_icon_scale",
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .width(64.dp)
            .height(48.dp)
            .semantics {
                this.contentDescription = contentDescription
                this.selected = selected
            }
            .testTag(testTag)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = PrimaryWhite.copy(alpha = 0.14f)),
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(pillColor),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                },
            ) {
                icon(iconTint)
            }
        }
    }
}
