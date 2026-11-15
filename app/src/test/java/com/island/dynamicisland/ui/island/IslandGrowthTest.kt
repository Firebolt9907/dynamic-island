package com.island.dynamicisland.ui.island

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.VectorConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandGrowthTest {
    @Test fun silhouetteWidensAheadOfHeightAlongAMonotonicCurve() {
        var lastWidth = -1f
        var lastHeight = -1f
        for (step in 0..100) {
            val p = step / 100f
            val width = IslandGrowth.widthFraction(p)
            val height = IslandGrowth.heightFraction(p)
            assertTrue(width > lastWidth && height > lastHeight)
            assertTrue(width in p..1f && height in 0f..p)
            lastWidth = width
            lastHeight = height
        }
        assertEquals(0f, IslandGrowth.widthFraction(0f), 0f)
        assertEquals(0f, IslandGrowth.heightFraction(0f), 0f)
        assertEquals(1f, lastWidth, 0f)
        assertEquals(1f, lastHeight, 0f)
    }

    @Test fun tertiaryVisualizerDoesNotDetourAsItsCardMovesBackToTheRight() {
        val compact = 340f
        val expanded = 365f
        var previous = expanded + 1f
        for (step in 100 downTo 0) {
            val p = step / 100f
            val width = 40f + 360f * IslandGrowth.widthFraction(p)
            val cardLeft = 200f + 140f * (1f - p) - width / 2f
            val local = MusicElementMorph.travellingElementLeft(compact, expanded, cardLeft, p)
            val screen = cardLeft + local
            assertTrue(screen <= previous)
            assertTrue(screen in compact..expanded)
            previous = screen
        }
    }

    @Test fun sharedIconsBowDownwardWithoutMovingTheirEndpoints() {
        assertEquals(0f, MusicElementMorph.downwardArcDp(0f), 0f)
        assertEquals(8f, MusicElementMorph.downwardArcDp(.5f), 0f)
        assertEquals(0f, MusicElementMorph.downwardArcDp(1f), 0f)
        assertEquals(MusicElementMorph.downwardArcDp(.25f), MusicElementMorph.downwardArcDp(.75f), 0f)
    }

    @Test fun growthRisesSmoothlyThenSettlesWithOneSmallIosLikeBounce() {
        val duration = IslandGrowth.durationForHold(500L)
        val spec = IslandGrowth.spec(duration).vectorize(Float.VectorConverter)
        val initial = AnimationVector1D(0f)
        val target = AnimationVector1D(1f)
        val velocity = AnimationVector1D(0f)
        var previous = -1f
        var peak = 0f
        var peaked = false
        for (ms in 0..1_200 step 5) {
            val value = spec.getValueFromNanos(ms * 1_000_000L, initial, target, velocity).value
            if (!peaked) {
                if (value < previous) peaked = true
                else assertTrue("No intermediate plateau at ${ms}ms", value > previous || value >= 1f)
            }
            peak = maxOf(peak, value)
            assertTrue(value >= 0f)
            previous = value
        }
        // A visible but restrained bounce, well inside what the silhouette may follow.
        assertTrue("peak $peak", peak > 1.005f && peak < 1.03f)
        assertTrue(peak - 1f < IslandGrowth.maxSilhouetteOvershoot)
        assertEquals(1f, spec.getValueFromNanos(duration * 1_000_000L, initial, target, velocity).value, .003f)
        val early = spec.getVelocityFromNanos(1_000_000, initial, target, velocity).value
        val accelerating = spec.getVelocityFromNanos(65_000_000, initial, target, velocity).value
        assertTrue(accelerating > early * 5f)
    }

    @Test fun collapseIsSnappierThanExpansionAndNeverDipsBelowThePill() {
        val collapse = IslandGrowth.collapse.vectorize(Float.VectorConverter)
        val expand = IslandGrowth.spec(IslandGrowth.durationForHold(500L)).vectorize(Float.VectorConverter)
        val zero = AnimationVector1D(0f)
        val one = AnimationVector1D(1f)
        for (ms in 0..1_000 step 5) {
            val value = collapse.getValueFromNanos(ms * 1_000_000L, one, zero, zero).value
            assertTrue(value >= -1e-4f && value <= 1f)
        }
        // Halfway sooner than the expansion reaches halfway from the other end.
        fun halfway(spec: androidx.compose.animation.core.VectorizedAnimationSpec<AnimationVector1D>,
                    from: AnimationVector1D, to: AnimationVector1D): Int =
            (0..1_000).first { ms ->
                val v = spec.getValueFromNanos(ms * 1_000_000L, from, to, zero).value
                kotlin.math.abs(v - from.value) >= .5f
            }
        val collapseHalf = halfway(collapse, one, zero)
        assertTrue(collapseHalf in 60..160)
        assertTrue(collapse.getValueFromNanos(450_000_000L, one, zero, zero).value < .01f)
        assertTrue(halfway(expand, zero, one) > 0)
    }

    @Test fun interruptedCollapseRetargetsFromCurrentValueAndVelocity() {
        // A reversal continues the moving silhouette: no value jump and the same initial slope.
        val collapse = IslandGrowth.collapse.vectorize(Float.VectorConverter)
        val expand = IslandGrowth.spec(700).vectorize(Float.VectorConverter)
        val zero = AnimationVector1D(0f)
        val one = AnimationVector1D(1f)
        val t = 90_000_000L
        val value = collapse.getValueFromNanos(t, one, zero, zero).value
        val velocity = collapse.getVelocityFromNanos(t, one, zero, zero).value
        val start = AnimationVector1D(value)
        val v0 = AnimationVector1D(velocity)
        assertEquals(value, expand.getValueFromNanos(0L, start, one, v0).value, 1e-5f)
        assertEquals(velocity, expand.getVelocityFromNanos(0L, start, one, v0).value, kotlin.math.abs(velocity) * .02f)
        // Still moving down briefly, then turning back toward full size.
        assertTrue(expand.getValueFromNanos(8_000_000L, start, one, v0).value < value)
        assertEquals(1f, expand.getValueFromNanos(1_200_000_000L, start, one, v0).value, .003f)
    }

    @Test fun silhouetteFollowsOvershootSmoothlyAndCornerNeverOutgrowsHalfTheHeight() {
        // Continuous through 1: the extended curve matches the clamped one below it.
        for (step in 0..100) {
            val p = step / 100f
            assertEquals(IslandGrowth.widthFraction(p), IslandGrowth.silhouetteWidthFraction(p), 1e-6f)
            assertEquals(IslandGrowth.heightFraction(p), IslandGrowth.silhouetteHeightFraction(p), 1e-6f)
        }
        assertTrue(IslandGrowth.silhouetteWidthFraction(1.02f) > 1f)
        assertTrue(IslandGrowth.silhouetteHeightFraction(1.02f) > 1f)
        assertEquals(IslandGrowth.silhouetteWidthFraction(1f + IslandGrowth.maxSilhouetteOvershoot),
            IslandGrowth.silhouetteWidthFraction(2f), 0f)
        assertEquals(0f, IslandGrowth.silhouetteHeightFraction(-.2f), 0f)
        assertEquals(0f, IslandGrowth.silhouetteWidthFraction(Float.NaN), 0f)
        // Typical geometry: 36 dp pill (radius 18) to a 180 dp card with a 44 dp corner.
        val compactHeight = 36f
        val expandedHeight = 180f
        val expandedCorner = 44f
        var previousCorner = compactHeight / 2f
        for (step in 0..106) {
            val raw = step / 100f
            val height = compactHeight + (expandedHeight - compactHeight) * IslandGrowth.silhouetteHeightFraction(raw)
            val corner = compactHeight / 2f + (expandedCorner - compactHeight / 2f) * IslandGrowth.cornerFraction(raw)
            assertTrue("corner $corner exceeds half of $height at $raw", corner <= height / 2f + 1e-4f)
            assertTrue(corner >= previousCorner - 1e-4f)
            previousCorner = corner
        }
    }

    @Test fun restartingFromAnIntermediateSizeHasNoValueJumpAndStillReachesFullSize() {
        val from = 0.25f
        val spec = IslandGrowth.spec(800).vectorize(Float.VectorConverter)
        val initial = AnimationVector1D(from)
        val target = AnimationVector1D(1f)
        val velocity = AnimationVector1D(0f)
        assertEquals(from, spec.getValueFromNanos(0L, initial, target, velocity).value, 0f)
        assertEquals(1f, spec.getValueFromNanos(spec.getDurationNanos(initial, target, velocity), initial, target, velocity).value, 0.002f)
    }

    @Test fun growthContinuesBeyondCustomLongPressTimeouts() {
        for (timeout in listOf(400L, 500L, 1000L, 1500L)) {
            assertTrue(IslandGrowth.durationForHold(timeout) > timeout)
        }
        assertTrue(IslandGrowth.hapticProgress > 0.5f && IslandGrowth.hapticProgress < 1f)
    }
}
