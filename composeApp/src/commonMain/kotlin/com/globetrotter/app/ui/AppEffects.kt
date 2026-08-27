package com.globetrotter.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Shared interactive polish for every screen:
 *  - [DangerIcon]: an icon button whose tint turns red and whose background fades in as a
 *    solid circle on hover (great for delete / trash / remove actions).
 *  - [DangerTextButton]: a [TextButton] whose label turns red on hover — for dismiss / clear /
 *    cancel style actions.
 *  - [hoverableScale]: gently scales (and raises) any hoverable element.
 *  - [GlowLayer]: a slowly drifting, animated-tinted gradient background.
 *  - [PulseDot]: a softly "breathing" dot for the live-clock headers.
 *
 * Hovering only exists on pointer devices (desktop / web with a mouse); on touch the
 * clickable still works as usual, now with a satisfying scale-instead-of-nothing feel.
 */

/** A text-style button (Dismiss / Clear / Back to now / Cancel) that turns error-red on hover. */
@Composable
fun DangerTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    confirmation: Boolean = true,
    content: @Composable (Color) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val tint = when {
        hovered && confirmation -> MaterialTheme.colorScheme.error
        hovered -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.primary
    }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        interactionSource = source,
    ) {
        content(tint)
    }
}

/** An icon button that lifts, tints its background, and turns `error`-red when hovered. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DangerIcon(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    danger: Boolean = true,
    baseTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    icon: @Composable (tint: Color) -> Unit,
) {
    // InteractionSource drives BOTH the hover state and the click, so the scale/tint react
    // to pointer-over while the tap keeps working on touch screens.
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()

    val scale by animateFloatAsState(
        targetValue = if (hovered) 1.18f else 1f,
        animationSpec = tween(140),
        label = "dangerIconScale",
    )
    val bgAlpha by animateFloatAsState(
        targetValue = if (hovered) 1f else 0f,
        animationSpec = tween(160),
        label = "dangerIconBg",
    )
    val elevation by animateDpAsState(
        targetValue = if (hovered) 10.dp else 0.dp,
        animationSpec = tween(160),
        label = "dangerIconElev",
    )
    val tint = when {
        hovered && danger -> MaterialTheme.colorScheme.error
        hovered -> MaterialTheme.colorScheme.primary
        else -> baseTint
    }

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
            .shadow(elevation, CircleShape, clip = false)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .background(
                color = if (danger) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = bgAlpha)
                } else {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = bgAlpha)
                },
                shape = CircleShape,
            )
            .clickable(
                interactionSource = source,
                indication = null,
                onClick = onClick,
            )
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        icon(tint)
    }
}
/**
 * Scales the receiver — a card, chip or button — when the pointer hovers it, and softly
 * raises it with a shadow. Safe to chain onto a Modifier that already carries its own
 * [Modifier.clickable].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.hoverableScale(targetScale: Float = 1.035f): Modifier {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (hovered) targetScale else 1f,
        animationSpec = tween(160),
        label = "hoverableScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (hovered) 14.dp else 0.dp,
        animationSpec = tween(180),
        label = "hoverableElev",
    )
    return this
        .shadow(elevation, RoundedCornerShape(12.dp), clip = false)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .hoverable(source)
}

/** A small breathing dot to mark "live" data (current time, live rates, freshness). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseDot(
    color: Color = MaterialTheme.colorScheme.primary,
    size: Int = 8,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val outerScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Restart),
        label = "pulseOuterScale",
    )
    val outerAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Restart),
        label = "pulseOuterAlpha",
    )
    Box(modifier = modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size.dp)
                .graphicsLayer {
                    scaleX = outerScale
                    scaleY = outerScale
                    alpha = outerAlpha
                }
                .background(color, CircleShape),
        )
        Box(
            modifier = Modifier
                .size(size.dp)
                .background(color, CircleShape),
        )
    }
}

/**
 * A full-size Canvas that paints the theme background with two large, slowly-drifting radial
 * "glow" blobs tinted with [colorA] and [colorB]. Place it behind a transparent Scaffold so the
 * whole app has a subtle, living backdrop that matches the day/night theme.
 */
@Composable
fun GlowLayer(
    background: Color,
    colorA: Color,
    colorB: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "glowLayer")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse),
        label = "glowDrift",
    )
    val crossFade by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse),
        label = "glowCrossfade",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(background)

        // Blob A — primary tint, eases from top-left slowly toward the centre-right.
        val aCenter = Offset(
            x = w * (0.15f + 0.55f * drift),
            y = h * (0.2f + 0.35f * drift),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colorA.copy(alpha = 0.08f + 0.10f * crossFade),
                    Color.Transparent,
                ),
            ),
            radius = w * 1.1f,
            center = aCenter,
        )

        // Blob B — secondary tint, drifting from the lower-right toward the left; it grows
        // brighter while Blob A dims, and vice-versa, so the backdrop subtly breathes.
        val bCenter = Offset(
            x = w * (0.85f - 0.5f * drift),
            y = h * (0.8f - 0.35f * drift),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    colorB.copy(alpha = 0.08f + 0.10f * (1f - crossFade)),
                    Color.Transparent,
                ),
            ),
            radius = w * 1.2f,
            center = bCenter,
        )
    }
}