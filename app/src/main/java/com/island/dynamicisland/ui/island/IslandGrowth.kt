package com.island.dynamicisland.ui.island

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/** One interruptible physical trajectory; recognition never restarts the spring. */
internal object IslandGrowth {
    const val hapticProgress = 0.58f

    /**
     * Expansion at or beyond this counts as settled for composition-level switches (stopping
     * compact-only tickers). Below 1 so a spring's sub-percent tail cannot toggle them again.
     */
    const val settledProgress = 0.995f

    // Width leads height along a bowed path; reversal follows the identical silhouette.
    fun widthFraction(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return p + .36f * p * (1f - p)
    }

    fun heightFraction(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return p - .24f * p * (1f - p)
    }

    fun durationForHold(longPressTimeoutMs: Long): Int =
        maxOf(700L, longPressTimeoutMs + 180L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    /** iOS-like expansion: a light bounce (about 1.5% overshoot) rather than a dead stop. */
    const val expandDampingRatio = 0.8f

    /** Long-press expansion keeps its original critically damped timing. */
    const val holdDampingRatio = 1f

    /** Collapse is snappier and critically damped, so the card never dips below the pill. */
    const val collapseResponseSeconds = 0.36f

    /** How far the silhouette may follow a spring past full size; content never does. */
    const val maxSilhouetteOvershoot = 0.06f

    fun stiffnessForResponse(responseSeconds: Float): Float {
        val angularFrequency = (2f * Math.PI.toFloat()) / responseSeconds
        return angularFrequency * angularFrequency
    }

    fun spec(fullDurationMs: Int, dampingRatio: Float = expandDampingRatio): SpringSpec<Float> {
        // SwiftUI-style response/dampingFraction mapping. Scale the response with
        // accessibility's hold timeout, never with distance: a reversal must inherit its
        // actual velocity rather than restart an easing curve.
        val responseSeconds = fullDurationMs / 1000f * 0.6f
        return spring(dampingRatio = dampingRatio, stiffness = stiffnessForResponse(responseSeconds),
            visibilityThreshold = 0.001f)
    }

    val collapse: SpringSpec<Float> = spring(dampingRatio = 1f,
        stiffness = stiffnessForResponse(collapseResponseSeconds), visibilityThreshold = 0.001f)

    /** Raw spring value admitted by the silhouette: never below compact, slightly past full. */
    fun silhouetteProgress(progress: Float): Float =
        if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f + maxSilhouetteOvershoot)

    // The same bowed polynomials extended past 1, so an overshoot keeps their velocity.
    fun silhouetteWidthFraction(progress: Float): Float {
        val p = silhouetteProgress(progress)
        return p + .36f * p * (1f - p)
    }

    fun silhouetteHeightFraction(progress: Float): Float {
        val p = silhouetteProgress(progress)
        return p - .24f * p * (1f - p)
    }

    /**
     * Corner radius follows the height, the dimension that bounds it. With an expanded radius no
     * larger than half the expanded height, the radius can then never exceed half the current
     * height, so it is never clamped mid-morph and the outline cannot kink or pop.
     */
    fun cornerFraction(progress: Float): Float = silhouetteHeightFraction(progress)
}
