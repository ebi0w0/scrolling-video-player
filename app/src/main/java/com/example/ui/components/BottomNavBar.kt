package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.prefs.AppTab
import com.example.ui.theme.GlassFillElevated
import com.example.ui.theme.GlassInnerShadow
import com.example.ui.theme.PrimaryWhite
import com.example.ui.theme.SecondaryGray
import dev.chrisbanes.haze.HazeState

private val DockShape = RoundedCornerShape(percent = 50)
private val DockHeight = 62.dp
private val DockHorizontalPadding = 6.dp
private val DockVerticalPadding = 6.dp

/**
 * Floating Apple-style Liquid Glass bottom dock.
 *
 * - Selected tab renders inside a sunken higher-opacity glass pill with an inner shadow,
 *   sliding smoothly with a spring animation.
 * - Home shows icon only when selected; Library, Favorites, and Settings show icon + label.
 * - Uses real static backdrop blur (Haze) only on static tabs on Android 12+, and falls back
 *   to a dark translucent tint over playing video or on older Android versions.
 */
@Composable
fun BottomNavBar(
    currentTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    hazeState: HazeState?,
    overVideo: Boolean,
    modifier: Modifier = Modifier,
) {
    val tabs = AppTab.entries
    val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(DockHeight),
            shape = DockShape,
            hazeState = hazeState,
            overVideo = overVideo,
            shadowElevation = 18.dp,
            borderWidth = 0.9.dp,
            fillAlpha = if (overVideo) 0.11f else 0.09f,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = DockHorizontalPadding, vertical = DockVerticalPadding),
            ) {
                val totalWidth = maxWidth
                val selectedSlotExtra = if (currentTab == AppTab.HOME) 0.dp else 44.dp
                val remainingWidth = (totalWidth - selectedSlotExtra).coerceAtLeast(0.dp)
                val baseSlotWidth = remainingWidth / tabs.size

                val pillWidthTarget = baseSlotWidth + selectedSlotExtra
                val pillOffsetTarget = baseSlotWidth * selectedIndex

                val pillSpring = remember {
                    spring<androidx.compose.ui.unit.Dp>(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                }
                val animatedPillOffset by animateDpAsState(
                    targetValue = pillOffsetTarget,
                    animationSpec = pillSpring,
                    label = "dock_pill_offset",
                )
                val animatedPillWidth by animateDpAsState(
                    targetValue = pillWidthTarget,
                    animationSpec = pillSpring,
                    label = "dock_pill_width",
                )

                // Sunken higher-opacity sliding pill with inner shadow & bottom catch-light
                Box(
                    modifier = Modifier
                        .offset(x = animatedPillOffset)
                        .width(animatedPillWidth)
                        .fillMaxHeight()
                        .clip(DockShape)
                        .background(GlassFillElevated)
                        .drawBehind {
                            val corner = CornerRadius(size.height / 2f, size.height / 2f)
                            // Top inner shadow for recessed/sunken glass effect
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    0f to GlassInnerShadow,
                                    0.42f to Color.Transparent,
                                ),
                                cornerRadius = corner,
                            )
                            // Subtle dark inset stroke along top-left edge
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.42f),
                                    0.6f to Color.Transparent,
                                    1f to Color.White.copy(alpha = 0.22f),
                                ),
                                topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
                                size = Size(size.width - 1.dp.toPx(), size.height - 1.dp.toPx()),
                                cornerRadius = corner,
                                style = Stroke(width = 1.dp.toPx()),
                            )
                        }
                        .border(
                            width = 0.5.dp,
                            color = Color.White.copy(alpha = 0.14f),
                            shape = DockShape,
                        ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        val isSelected = tab == currentTab
                        val slotWidth = if (isSelected && tab != AppTab.HOME) {
                            pillWidthTarget
                        } else {
                            baseSlotWidth
                        }
                        DockTabItem(
                            tab = tab,
                            selected = isSelected,
                            showLabelWhenSelected = tab != AppTab.HOME,
                            slotWidth = slotWidth,
                            onClick = { onTabSelected(tab) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: AppTab,
    selected: Boolean,
    showLabelWhenSelected: Boolean,
    slotWidth: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val labelText = when (tab) {
        AppTab.HOME -> stringResource(R.string.nav_home)
        AppTab.LIBRARY -> stringResource(R.string.nav_library)
        AppTab.FAVORITES -> stringResource(R.string.nav_favorites)
        AppTab.SETTINGS -> stringResource(R.string.nav_settings)
    }
    val testTag = when (tab) {
        AppTab.HOME -> "nav_home"
        AppTab.LIBRARY -> "nav_library"
        AppTab.FAVORITES -> "nav_favorites"
        AppTab.SETTINGS -> "nav_settings"
    }
    val icon = when (tab) {
        AppTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        AppTab.LIBRARY -> if (selected) Icons.Filled.Folder else Icons.Outlined.Folder
        AppTab.FAVORITES -> if (selected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder
        AppTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    }

    val iconTint by animateColorAsState(
        targetValue = if (selected) PrimaryWhite else SecondaryGray.copy(alpha = 0.78f),
        animationSpec = tween(durationMillis = 180),
        label = "dock_icon_tint",
    )

    val animatedSlotWidth by animateDpAsState(
        targetValue = slotWidth,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "dock_slot_width",
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .width(animatedSlotWidth)
            .fillMaxHeight()
            .glassPressScale(interactionSource, pressedScale = 0.92f)
            .semantics {
                this.contentDescription = labelText
                this.selected = selected
            }
            .testTag(testTag)
            .clip(DockShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(if (tab == AppTab.HOME || tab == AppTab.LIBRARY) 21.dp else 19.dp),
            )
            AnimatedVisibility(
                visible = selected && showLabelWhenSelected,
                enter = fadeIn(tween(150)) + expandHorizontally(
                    spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
                ),
                exit = fadeOut(tween(100)) + shrinkHorizontally(tween(140)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = labelText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            letterSpacing = 0.1.sp,
                        ),
                        color = PrimaryWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
