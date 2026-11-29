package com.island.dynamicisland.ui.island

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppSwitchMotionTest {
    private val primary = ActivityPlacement(8f, 110f, 1f, 1f)
    private val side = ActivityPlacement(-75f, 36f, 1f, 1f)

    @Test fun slotHandoffKeepsTheSameOpaqueCapsule() {
        val merged = AppSwitchFrame(1f)
        val before = merged.primary(primary, 3f, 94f)
        val after = merged.primary(side.copy(alpha = 0f), 3f, 94f)
        assertEquals(before, after)
        assertEquals(3f, before.center, .001f)
        assertEquals(94f, before.width, .001f)
        assertEquals(1f, before.alpha, 0f)
        assertEquals(0f, merged.contentAlpha, 0f)
        assertEquals(0f, merged.secondary(side, 3f).alpha, 0f)
    }

    @Test fun rapidSwitchRetucksFromTheCurrentFrameAndSettles() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        val motion = AppSwitchMotion()
        var handoffs = 0
        val opening = scope.launch { motion.play(returningHome = false) { handoffs++ } }
        frames.step(this, 1)
        repeat(18) { frames.step(this, 16) }
        assertEquals(1, handoffs)
        val partway = motion.frame.primary(primary, 0f, 94f)
        assertTrue(partway.width != primary.width && partway.width != 94f)

        opening.cancel()
        runCurrent()
        scope.launch {
            motion.play(returningHome = true) {
                assertTrue(motion.merged)
                handoffs++
            }
        }
        frames.step(this, 1)
        assertEquals(partway, motion.frame.primary(primary, 0f, 94f))

        repeat(70) {
            testScheduler.advanceTimeBy(16)
            frames.step(this, 16)
        }
        assertEquals(2, handoffs)
        assertEquals(primary, motion.frame.primary(primary, 0f, 94f))
        assertEquals(side, motion.frame.secondary(side, 0f))
        assertFalse(motion.active)
    }
}
