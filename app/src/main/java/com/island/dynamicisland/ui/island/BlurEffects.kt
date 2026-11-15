package com.island.dynamicisland.ui.island

import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import kotlin.math.roundToInt

/**
 * Shared, quantized blur effects for per-frame reveal/replacement animations.
 *
 * A fresh [BlurEffect] every frame forces a new platform RenderEffect on each layer. Quarter-pixel
 * steps are visually continuous, and equal radii reuse one instance, so a layer whose radius has
 * not moved a step keeps its effect untouched.
 */
internal object BlurEffects {
    private const val STEPS_PER_PX = 4
    private var decal = arrayOfNulls<RenderEffect>(0)

    /** Quantized radius in px; 0 means no blur. */
    fun quantize(radiusPx: Float): Float =
        if (!(radiusPx > 0f)) 0f else (radiusPx * STEPS_PER_PX).roundToInt() / STEPS_PER_PX.toFloat()

    /** Decal-edged blur, or null when the radius rounds to nothing. Main thread only. */
    fun decal(radiusPx: Float): RenderEffect? {
        if (!(radiusPx > 0f)) return null
        val index = (radiusPx * STEPS_PER_PX).roundToInt()
        if (index <= 0) return null
        if (index >= decal.size) decal = decal.copyOf(index + 32)
        return decal[index] ?: (index / STEPS_PER_PX.toFloat()).let {
            BlurEffect(it, it, TileMode.Decal)
        }.also { decal[index] = it }
    }
}
