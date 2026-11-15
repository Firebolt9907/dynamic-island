package com.island.dynamicisland.ui.island

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.ceil

/**
 * The island's soft halo, blurred at reduced resolution.
 *
 * A 32 dp Gaussian over a display-wide layer was re-filtered on every morph frame. The halo has
 * no detail finer than its blur, so drawing it into a layer [FACTOR] times smaller per axis and
 * scaling that layer back up is visually identical while filtering ~1/16 of the pixels. The
 * reduced blur radius is chosen so the effective Gaussian sigma matches the full-size one.
 */
internal object IslandShadow {
    const val FACTOR = 4f

    /** Android's RenderEffect blur maps a radius to sigma = 0.57735 r + 0.5 (in px). */
    fun sigmaForRadius(radiusPx: Float): Float = if (radiusPx > 0f) .57735f * radiusPx + .5f else 0f

    /** Radius inside the reduced layer whose sigma, once scaled up by [factor], equals the full one. */
    fun reducedRadius(fullRadiusPx: Float, factor: Float = FACTOR): Float {
        val target = sigmaForRadius(fullRadiusPx) / factor
        return ((target - .5f) / .57735f).coerceAtLeast(0f)
    }

    /** Reduced layer extent that still covers [fullPx] once scaled by [factor]. */
    fun reducedExtent(fullPx: Int, factor: Float = FACTOR): Int = ceil(fullPx / factor).toInt().coerceAtLeast(1)

    private var cachedRadius = Float.NaN
    private var cachedEffect: RenderEffect? = null

    /** Main thread only; the radius only changes with density. */
    fun effect(fullRadiusPx: Float): RenderEffect? {
        if (fullRadiusPx != cachedRadius) {
            cachedRadius = fullRadiusPx
            val radius = reducedRadius(fullRadiusPx)
            cachedEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Decal) else null
        }
        return cachedEffect
    }
}

/**
 * Measure the content [IslandShadow.FACTOR] times smaller, blur it there, and scale the layer up to
 * fill the incoming constraints. Content draws in its own reduced coordinates; see [IslandShadow].
 */
internal fun Modifier.reducedResolutionBlur(fullRadiusPx: () -> Float): Modifier = layout { measurable, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val height = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
    val reduced = measurable.measure(Constraints.fixed(IslandShadow.reducedExtent(width),
        IslandShadow.reducedExtent(height)))
    layout(width, height) {
        reduced.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = IslandShadow.FACTOR
            scaleY = IslandShadow.FACTOR
            renderEffect = IslandShadow.effect(fullRadiusPx())
            clip = false
        }
    }
}
