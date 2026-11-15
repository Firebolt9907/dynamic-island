package com.island.dynamicisland.ui.island

import org.junit.Assert.*
import org.junit.Test

class ExpandedContentMotionTest {
    @Test fun movingEnvelopeKeepsRowsContainedWithoutReservingTheirVacatedSpace() {
        val fullHeight = 220f
        val maxHeight = 78f
        for (step in 0..1000) {
            val p = step / 1000f
            val envelope = ExpandedContentMotion.envelopeHeight(p, fullHeight, maxHeight, 36f)
            assertTrue(envelope <= fullHeight + .001f)
            for (rowHeight in listOf(14f, 40f, 78f)) {
                for (rowTop in listOf(12f, 70f, fullHeight - 12f - rowHeight)) {
                    val center = rowTop + rowHeight / 2f
                    val shift = ExpandedContentMotion.translationYDp(p, center, rowHeight, 36f)
                    assertTrue(rowTop + shift >= 12f - .001f)
                    assertTrue(rowTop + rowHeight + shift <= envelope - 12f + .001f)
                }
            }
        }
        assertTrue(ExpandedContentMotion.envelopeHeight(.5f, fullHeight, maxHeight, 36f) < 190f)
        assertEquals(fullHeight, ExpandedContentMotion.envelopeHeight(1f, fullHeight, maxHeight, 36f), .001f)
    }

    @Test fun verticalTravelIsProportionalToEachElementsDepth() {
        val upper = ExpandedContentMotion.translationYDp(.5f, 50f, 20f, 36f)
        val lower = ExpandedContentMotion.translationYDp(.5f, 150f, 48f, 36f)
        assertTrue(lower < upper)
        assertEquals(upper / (50f - 18f), lower / (150f - 18f), .001f)
        for (center in listOf(50f, 90f, 150f)) {
            for (step in 0..1000) {
                val p = step / 1000f
                val offset = ExpandedContentMotion.translationYDp(p, center, 20f, 36f)
                assertTrue(center - 10f + offset >= 12f - .001f)
                assertTrue(offset <= 0f)
            }
            assertEquals(0f, ExpandedContentMotion.translationYDp(1f, center, 20f, 36f), 0f)
        }
    }

    @Test fun blurReturnsContinuouslyOnCollapseAndClearsAtRest() {
        assertEquals(0f, ExpandedContentMotion.blurRadiusDp(1f), 0f)
        var previous = 0f
        for (step in 1000 downTo 0) {
            val blur = ExpandedContentMotion.blurRadiusDp(step / 1000f)
            assertTrue(blur >= previous)
            assertTrue(blur - previous < .1f)
            previous = blur
        }
        assertEquals(12f, previous, 0f)
    }

    @Test fun everyElementIsHiddenAtRestAndSettledWhenFullyExpanded() {
        for (order in 0..4) {
            assertEquals(0f, ExpandedContentMotion.fraction(0f, order), 0f)
            assertEquals(1f, ExpandedContentMotion.fraction(1f, order), 0f)
            assertEquals(0f, ExpandedContentMotion.fraction(-0.1f, order), 0f)
            assertEquals(1f, ExpandedContentMotion.fraction(1.1f, order), 0f)
        }
    }

    @Test fun titleArtistTimelineControlsAndLyricsArriveInOrder() {
        val amounts = (0..4).map { ExpandedContentMotion.fraction(0.5f, it) }
        amounts.zipWithNext().forEach { (earlier, later) -> assertTrue(earlier > later) }
        assertTrue(amounts.all { it > 0f && it < 1f })
    }

    @Test fun revealIsContinuousAndNeverOvershoots() {
        for (order in 0..4) {
            var previous = 0f
            for (step in 0..100) {
                val amount = ExpandedContentMotion.fraction(step / 100f, order)
                assertTrue(amount in previous..1f)
                assertTrue(amount - previous < 0.04f)
                previous = amount
            }
        }
    }

    /** Unit-mass spring from rest, integrated finely: the island's actual expansion trajectory. */
    private fun expansionAt(seconds: Float, response: Float = .42f, damping: Float = .8f): Float {
        val omega = 2f * Math.PI.toFloat() / response
        var x = 0f
        var v = 0f
        val dt = 1f / 2000f
        var t = 0f
        while (t < seconds) {
            v += (omega * omega * (1f - x) - 2f * damping * omega * v) * dt
            x += v * dt
            t += dt
        }
        return x
    }

    private fun firstTimeReaching(predicate: (Float) -> Boolean): Float {
        var t = 0f
        while (t < 1f && !predicate(expansionAt(t))) t += .002f
        return t
    }

    @Test fun silhouetteLeadsRowsAndContentStartsAThirdIntoTheMorph() {
        // The morph's visible duration: until the spring first comes within 1% of full size.
        val morph = firstTimeReaching { it >= .99f }
        val firstRow = firstTimeReaching { ExpandedContentMotion.rowReveal(it, 0) >= .02f }
        val lastRow = firstTimeReaching { ExpandedContentMotion.rowReveal(it, 4) >= .02f }
        assertTrue("first row at ${firstRow / morph}", firstRow / morph in .30f..0.42f)
        assertTrue("last row at ${lastRow / morph}", lastRow / morph in .38f..0.55f)
        // At the moment the silhouette is half grown, nothing is legible yet.
        for (order in 0..4) assertTrue(ExpandedContentMotion.rowReveal(.45f, order) == 0f)
    }

    @Test fun rowsAreSharpOpaqueAndFullSizeWhenTheSpringFirstReachesFull() {
        for (order in 0..4) {
            assertEquals(1f, ExpandedContentMotion.rowReveal(1f, order), 0f)
            assertEquals(1f, ExpandedContentMotion.rowReveal(1.06f, order), 0f)
            assertEquals(0f, ExpandedContentMotion.rowReveal(0f, order), 0f)
            assertEquals(0f, ExpandedContentMotion.rowReveal(Float.NaN, order), 0f)
            val reveal = ExpandedContentMotion.rowReveal(1f, order)
            assertEquals(0f, ExpandedContentMotion.rowBlurDp(reveal), 0f)
            assertEquals(1f, ExpandedContentMotion.rowScale(reveal), 0f)
        }
        assertEquals(.94f, ExpandedContentMotion.rowScale(0f), 1e-6f)
        assertEquals(ExpandedContentMotion.ROW_BLUR_DP, ExpandedContentMotion.rowBlurDp(0f), 0f)
    }

    @Test fun rowsArriveInOrderWithContinuousMonotonicReveal() {
        val amounts = (0..4).map { ExpandedContentMotion.rowReveal(.75f, it) }
        amounts.zipWithNext().forEach { (earlier, later) -> assertTrue(earlier > later) }
        assertTrue(amounts.all { it > 0f && it < 1f })
        for (order in 0..4) {
            var previous = 0f
            for (step in 0..1000) {
                val amount = ExpandedContentMotion.rowReveal(step / 1000f, order)
                assertTrue(amount >= previous && amount <= 1f)
                // Narrower windows, but still no visible step per 1/1000 of progress.
                assertTrue(amount - previous < .006f)
                previous = amount
            }
        }
    }
}
