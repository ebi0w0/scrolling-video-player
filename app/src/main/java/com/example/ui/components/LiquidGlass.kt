package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmbientIndigo
import com.example.ui.theme.AmbientTeal
import com.example.ui.theme.AmbientViolet
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBottomRim
import com.example.ui.theme.GlassFill
import com.example.ui.theme.GlassTintFallback
import com.example.ui.theme.GlassTintOverVideo
import com.example.ui.theme.GlassTopHighlight
import com.example.ui.theme.PureBlack
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Shared static blur style (never animated, never applied to individual list rows).
 */
private val StaticGlassBlurStyle = HazeBlurStyle {
    blurRadius(22.dp)
}

/**
 * Near-black #07070B background with soft, dim violet and teal radial ambient glows.
 * Rendered purely with lightweight GPU gradient brushes (zero bitmap or blur cost).
 */
@Composable
fun AmbientBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .background(PureBlack)
            .drawBehind {
                val w = size.width
                val h = size.height
                val violetRadius = maxOf(w, h) * 0.62f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AmbientViolet.copy(alpha = 0.16f),
                            AmbientViolet.copy(alpha = 0.05f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.14f, h * 0.10f),
                        radius = violetRadius,
                    ),
                    center = Offset(w * 0.14f, h * 0.10f),
                    radius = violetRadius,
                )

                val tealRadius = maxOf(w, h) * 0.58f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AmbientTeal.copy(alpha = 0.13f),
                            AmbientTeal.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.90f, h * 0.86f),
                        radius = tealRadius,
                    ),
                    center = Offset(w * 0.90f, h * 0.86f),
                    radius = tealRadius,
                )

                val indigoRadius = maxOf(w, h) * 0.48f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AmbientIndigo.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.72f, h * 0.28f),
                        radius = indigoRadius,
                    ),
                    center = Offset(w * 0.72f, h * 0.28f),
                    radius = indigoRadius,
                )
            },
        content = content,
    )
}

/**
 * Reusable spring press-scale animation for glass controls and cards.
 */
@Composable
fun Modifier.glassPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.95f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glass_press_scale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Single reusable Liquid Glass modifier.
 *
 * - Over static Compose content on Android 12+ with [hazeState]: applies real static backdrop blur.
 * - Over video ([overVideo] == true) or on Android < 12: uses a dark translucent tint without blur.
 * - Always renders 9% white glass surface, 14% thin white border, bright top-edge specular
 *   highlight, and soft ambient shadow.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    hazeState: HazeState? = null,
    overVideo: Boolean = false,
    shadowElevation: Dp = 10.dp,
    borderWidth: Dp = 0.85.dp,
    fillAlpha: Float = 0.09f,
    enableBlur: Boolean = true,
): Modifier {
    val useRealBlur = enableBlur &&
        !overVideo &&
        hazeState != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseTint = when {
        overVideo -> GlassTintOverVideo
        useRealBlur -> Color(0xFF0A0A12).copy(alpha = 0.42f)
        else -> GlassTintFallback
    }

    val glassSheenBrush = remember(fillAlpha) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = (fillAlpha * 1.9f).coerceAtMost(0.24f)),
            0.28f to Color.White.copy(alpha = fillAlpha),
            1f to Color.White.copy(alpha = (fillAlpha * 0.55f).coerceAtLeast(0.03f)),
        )
    }

    val rimBorderBrush = remember {
        Brush.verticalGradient(
            0f to GlassTopHighlight,
            0.35f to GlassBorder,
            1f to GlassBottomRim,
        )
    }

    return this
        .then(
            if (shadowElevation > 0.dp) {
                Modifier.shadow(
                    elevation = shadowElevation,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.55f),
                )
            } else {
                Modifier
            },
        )
        .clip(shape)
        .then(
            if (useRealBlur) {
                Modifier.hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = StaticGlassBlurStyle,
                )
            } else {
                Modifier
            },
        )
        .background(baseTint)
        .background(glassSheenBrush)
        .border(
            width = borderWidth,
            brush = rimBorderBrush,
            shape = shape,
        )
}

/**
 * Reusable Liquid Glass container built on [Modifier.liquidGlass].
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    hazeState: HazeState? = null,
    overVideo: Boolean = false,
    shadowElevation: Dp = 10.dp,
    borderWidth: Dp = 0.85.dp,
    fillAlpha: Float = 0.09f,
    enableBlur: Boolean = true,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.liquidGlass(
            shape = shape,
            hazeState = hazeState,
            overVideo = overVideo,
            shadowElevation = shadowElevation,
            borderWidth = borderWidth,
            fillAlpha = fillAlpha,
            enableBlur = enableBlur,
        ),
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * Circular floating glass button with >= 48dp accessible touch target and gentle press-scale.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 40.dp,
    enabled: Boolean = true,
    hazeState: HazeState? = null,
    overVideo: Boolean = false,
    shadowElevation: Dp = 8.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .glassPressScale(interactionSource, pressedScale = 0.90f)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassSurface(
            modifier = Modifier.size(visualSize),
            shape = CircleShape,
            hazeState = hazeState,
            overVideo = overVideo,
            shadowElevation = shadowElevation,
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}
