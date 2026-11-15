package com.island.dynamicisland.ui.island

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Independent reversible vertical travel, softness, scale and opacity for each content row. Rows
 * begin once the silhouette is well under way and resolve from slightly blurred and 94% scale.
 */
internal fun Modifier.expandedContentEntrance(appear: () -> Float, order: Int,
    centerY: Float, compactHeight: Float): Modifier = graphicsLayer {
    val expansion = appear()
    val reveal = ExpandedContentMotion.rowReveal(expansion, order)
    alpha = reveal
    translationY = ExpandedContentMotion.translationYDp(expansion, centerY,
        size.height / density, compactHeight).dp.toPx()
    transformOrigin = RowRevealOrigin
    scaleX = ExpandedContentMotion.rowScale(reveal)
    scaleY = scaleX
    renderEffect = if (reveal > 0f) BlurEffects.decal(ExpandedContentMotion.rowBlurDp(reveal).dp.toPx()) else null
    clip = false
}

/** Rows grow away from the camera above them rather than about their own centers. */
private val RowRevealOrigin = TransformOrigin(.5f, 0f)
