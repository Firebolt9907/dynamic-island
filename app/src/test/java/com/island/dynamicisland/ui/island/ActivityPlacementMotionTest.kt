package com.island.dynamicisland.ui.island

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ActivityPlacementMotionTest {
    @Test fun primaryGroupingTracksItsBackgroundOnArrivalsAndRemovals() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        fun layout(count: Int) = activityPlacements(IslandActivities("espn",
            listOf("music", "ride").take(count - 1)), 140f + count * 20f, 40f)
        var previous = layout(1)
        val motion = ActivityPlacementMotion(previous, 16f)
        for (count in listOf(2, 3, 2, 1)) {
            val next = layout(count)
            val before = motion.frame("espn", previous.getValue("espn"))
            scope.launch { motion.retarget(next) }
            frames.step(this, 1)
            assertEquals(before, motion.frame("espn", next.getValue("espn")))
            frames.step(this, 240)
            val during = motion.frame("espn", next.getValue("espn"))
            val destination = next.getValue("espn")
            val geometryProgress = (during.width - before.width) / (destination.width - before.width)
            assertTrue(geometryProgress > 0f && geometryProgress < 1f)
            assertEquals(before.grouping + (destination.grouping - before.grouping) * geometryProgress,
                during.grouping, .0001f)
            frames.step(this, 1000)
            assertEquals(destination, motion.frame("espn", destination))
            previous = next
        }
    }

    @Test fun bubbleTravelHasDistinctAccelerationAndDeceleration() {
        val easing = ActivityBubbleMotion.merge.easing
        val earlyDistance = easing.transform(.15f) - easing.transform(0f)
        val middleDistance = easing.transform(.5f) - easing.transform(.35f)
        val lateDistance = easing.transform(1f) - easing.transform(.85f)
        assertTrue(middleDistance > earlyDistance * 2f)
        assertTrue(middleDistance > lateDistance * 4f)
        assertTrue(ActivityBubbleMotion.departure.durationMillis > ActivityBubbleMotion.merge.durationMillis)
    }

    @Test fun placementInterpolationUsesExactEndpointsAcrossTheCamera() {
        val left = ActivityPlacement(-91.347f, 67.6f, .6f, .7f)
        val right = ActivityPlacement(80f, 40f, 1f, 0f)
        assertEquals(left, left.towards(right, 0f))
        assertEquals(right, left.towards(right, 1f))
    }

    @Test fun stopwatchPairShowsMeasuredChronometerAlongsideItsIcon() {
        val slots = IslandActivities("sharing", listOf("stopwatch"))
        val placements = activityPlacements(slots, 96f, 40f, 40f, secondaryIndicatorWidth = 44f)
        val stopwatch = placements.getValue("stopwatch")
        assertEquals(90f, stopwatch.width, .001f)
        assertEquals(1f, stopwatch.detail, 0f)
        assertEquals(6f, (40f - 48f) - (stopwatch.center + stopwatch.width / 2f), .001f)
        val triple = activityPlacements(IslandActivities("sharing", listOf("stopwatch", "ride")),
            96f, 40f, secondaryIndicatorWidth = 44f)
        assertEquals(40f, triple.getValue("stopwatch").width, 0f)
        assertEquals(0f, triple.getValue("stopwatch").detail, 0f)
    }

    @Test fun musicPairReservesArtworkAndVisualizerWhileTripleKeepsCircles() {
        val pair = activityPlacements(IslandActivities("share", listOf("music")), 90f, 40f, 39f)
        val music = pair.getValue("music")
        assertEquals(67.6f, music.width, .001f)
        assertEquals(1f, music.detail, 0f)
        assertEquals(6f, (39f - 45f) - (music.center + music.width / 2f), .001f)
        val triple = activityPlacements(IslandActivities("share", listOf("timer", "music")), 90f, 40f)
        assertEquals(40f, triple.getValue("music").width, 0f)
        assertEquals(0f, triple.getValue("music").detail, 0f)
    }

    @Test fun eitherSideOwnsTheMergeAndPrimaryTravelsTowardIt() {
        val placements = activityPlacements(IslandActivities("primary", listOf("left", "right")), 100f, 40f)
        for (key in listOf("left", "right")) {
            val selected = placements.getValue(key)
            val primary = placements.getValue("primary")
            assertEquals(primary, mergingActivityPlacement(primary, selected, 0f))
            val halfway = mergingActivityPlacement(primary, selected, .5f)
            assertEquals((primary.center + selected.center) / 2f, halfway.center, .001f)
            assertEquals(selected.center, mergingActivityPlacement(primary, selected, 1f).center, .001f)
            assertEquals(selected, mergingActivityPlacement(selected, selected, .5f))
        }
    }

    @Test fun returningCompanionsStartAtCameraAndFinishAtTheirOwnSlots() {
        val placements = activityPlacements(IslandActivities("primary", listOf("left", "right")), 100f, 40f)
        for (key in listOf("primary", "left", "right")) {
            val destination = placements.getValue(key)
            val hidden = returningActivityPlacement(destination, 7f, 16f, 1f)
            assertEquals(7f, hidden.center, .001f)
            assertEquals(16f, hidden.width, .001f)
            val halfway = returningActivityPlacement(destination, 7f, 16f, .5f)
            assertEquals((destination.center + 7f) / 2f, halfway.center, .001f)
            assertEquals(destination, returningActivityPlacement(destination, 7f, 16f, 0f))
        }
    }

    @Test fun musicMovesFromItsExistingCenterIntoTheSideBubble() = runTest {
        val frames = MotionTestFrames()
        val initial = activityPlacements(IslandActivities("music", emptyList()), 160f, 40f)
        val target = activityPlacements(IslandActivities("ride", listOf("music")), 108f, 40f)
        val motion = ActivityPlacementMotion(initial, 14f)
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        scope.launch { motion.retarget(target) }
        frames.step(this, 1)
        assertEquals(initial.getValue("music"), motion.frame("music", target.getValue("music")))
        assertEquals(0f, motion.frame("ride", target.getValue("ride")).alpha, 0f)
        frames.step(this, 280)
        val music = motion.frame("music", target.getValue("music"))
        assertTrue(music.center < 0f && music.center > target.getValue("music").center)
        assertTrue(music.width in 41f..159f)
        assertTrue(motion.frame("ride", target.getValue("ride")).alpha in .01f.. .99f)
        // Allow the eased placement animation to finish.
        frames.step(this, 1000)
        assertEquals(target.getValue("music"), motion.frame("music", target.getValue("music")))
        assertEquals(target.getValue("ride"), motion.frame("ride", target.getValue("ride")))
    }

    @Test fun anotherArrivalContinuesFromTheCurrentPosition() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        val first = activityPlacements(IslandActivities("music", emptyList()), 160f, 40f)
        val second = activityPlacements(IslandActivities("ride", listOf("music")), 108f, 40f)
        val third = activityPlacements(IslandActivities("ride", listOf("delivery", "music")), 108f, 40f)
        val motion = ActivityPlacementMotion(first, 14f)
        val job = scope.launch { motion.retarget(second) }
        frames.step(this, 1)
        frames.step(this, 180)
        val before = motion.frame("music", second.getValue("music"))
        job.cancel()
        scope.launch { motion.retarget(third) }
        frames.step(this, 1)
        // One millisecond later on the same clock, at the velocity it already had.
        val after = motion.frame("music", third.getValue("music"))
        assertEquals(before.center, after.center, .5f)
        assertEquals(before.width, after.width, .5f)
        // Allow the eased placement animation to finish.
        frames.step(this, 1000)
        assertEquals(third.getValue("music"), motion.frame("music", third.getValue("music")))
    }
    @Test fun compactInputEnvelopeStaysFixedThroughoutAppSwitchTravel() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        val first = activityPlacements(IslandActivities("ride", listOf("music")), 108f, 40f)
        val next = activityPlacements(IslandActivities("music", emptyList()), 160f, 40f)
        val target = next.getValue("music")
        val motion = ActivityPlacementMotion(first, 14f)
        scope.launch { motion.retarget(next) }
        frames.step(this, 1)
        val envelope = motion.touchEnvelope("music", target)
        repeat(30) {
            frames.step(this, 16)
            val visual = motion.frame("music", target)
            assertEquals(envelope, motion.touchEnvelope("music", target))
            assertTrue(visual.center - visual.width / 2f >= envelope.center - envelope.width / 2f - .001f)
            assertTrue(visual.center + visual.width / 2f <= envelope.center + envelope.width / 2f + .001f)
        }
        frames.step(this, 1000)
        assertEquals(target, motion.touchEnvelope("music", target))
    }

    @Test fun retargetingMidFlightKeepsVelocity() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        val first = activityPlacements(IslandActivities("music", emptyList()), 160f, 40f)
        val second = activityPlacements(IslandActivities("ride", listOf("music")), 108f, 40f)
        val third = activityPlacements(IslandActivities("ride", listOf("delivery", "music")), 108f, 40f)
        val motion = ActivityPlacementMotion(first, 14f)
        val job = scope.launch { motion.retarget(second) }
        frames.step(this, 1)
        repeat(9) { frames.step(this, 16) }
        frames.step(this, 1)
        val a = motion.frame("music", second.getValue("music"))
        frames.step(this, 1)
        val b = motion.frame("music", second.getValue("music"))
        val velocityBefore = b.center - a.center
        job.cancel()
        // The new layout moves music to the other side; its pull changes the velocity only
        // gradually, from the value it had.
        scope.launch { motion.retarget(third) }
        frames.step(this, 1)
        val c = motion.frame("music", third.getValue("music"))
        val velocityAfter = c.center - b.center
        assertTrue(kotlin.math.abs(velocityBefore) > .05f)
        // A restarted easing curve would drop to zero velocity here; a spring keeps it.
        assertEquals(velocityBefore, velocityAfter, kotlin.math.abs(velocityBefore) * .25f)
        frames.step(this, 2000)
        assertEquals(third.getValue("music"), motion.frame("music", third.getValue("music")))
        assertFalse(motion.running)
    }

    @Test fun dropletIsTuckedInsideThePillsEndCapOnTheBubblesSide() {
        val pill = ActivityPlacement(10f, 120f, 1f, 1f)
        val right = ActivityDroplet.tucked(pill, 200f, 36f)
        assertEquals(36f, right.width, 0f)
        assertEquals(pill.center + pill.width / 2f, right.center + right.width / 2f, .001f)
        assertEquals(1f, right.alpha, 0f)
        assertEquals(0f, right.presence, 0f)
        val left = ActivityDroplet.tucked(pill, -200f, 36f)
        assertEquals(pill.center - pill.width / 2f, left.center - left.width / 2f, .001f)
        // A pill narrower than it is tall is covered entirely.
        val narrow = ActivityDroplet.tucked(ActivityPlacement(0f, 30f, 1f, 1f), 50f, 36f)
        assertEquals(30f, narrow.width, 0f)
        assertEquals(0f, narrow.center, .001f)
        assertEquals(0f, ActivityDroplet.contentAlpha(0f), 0f)
        assertEquals(0f, ActivityDroplet.contentAlpha(ActivityDroplet.CONTENT_START), 0f)
        assertEquals(1f, ActivityDroplet.contentAlpha(1f), 0f)
        assertEquals(1f, ActivityDroplet.contentAlpha(1.03f), 0f)
    }

    @Test fun newSideActivitySplitsOffThePillEdgeAndShowsContentOnlyOnceSeparated() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        val alone = activityPlacements(IslandActivities("ride", emptyList()), 120f, 36f)
        val pair = activityPlacements(IslandActivities("ride", listOf("timer")), 110f, 36f)
        val motion = ActivityPlacementMotion(alone, 14f).apply { compactHeight = 36f }
        scope.launch { motion.retarget(pair) }
        frames.step(this, 1)
        val pill = motion.frame("ride", pair.getValue("ride"))
        val start = motion.frame("timer", pair.getValue("timer"))
        // Opaque black but entirely under the pill, so the first frame shows nothing new.
        assertEquals(1f, start.alpha, 0f)
        assertEquals(0f, ActivityDroplet.contentAlpha(start.presence), 0f)
        assertTrue(start.center - start.width / 2f >= pill.center - pill.width / 2f - .001f)
        assertTrue(start.center + start.width / 2f <= pill.center + pill.width / 2f + .001f)
        val slot = pair.getValue("timer")
        val side = if (slot.center < pill.center) -1f else 1f
        var previousOutward = -Float.MAX_VALUE
        repeat(60) {
            frames.step(this, 16)
            val ride = motion.frame("ride", pair.getValue("ride"))
            val timer = motion.frame("timer", slot)
            val pillEdge = ride.center + side * ride.width / 2f
            // Outer edge of the droplet, measured outward from the pill's edge.
            val outward = side * (timer.center + side * timer.width / 2f - pillEdge)
            if (it < 15) assertTrue(outward >= previousOutward - .5f)
            previousOutward = outward
            // Content waits until the droplet is mostly clear of the pill.
            if (ActivityDroplet.contentAlpha(timer.presence) > 0f) {
                val innerEdge = timer.center - side * timer.width / 2f
                assertTrue(side * (innerEdge - pillEdge) > -timer.width * .6f)
            }
        }
        frames.step(this, 2000)
        assertEquals(slot, motion.frame("timer", slot))
        assertEquals(1f, ActivityDroplet.contentAlpha(motion.frame("timer", slot).presence), 0f)
        assertTrue(motion.departingKeys.isEmpty())
    }

    @Test fun removedSideActivityMergesBackIntoTheEndCapBeforeDisappearing() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        val pair = activityPlacements(IslandActivities("ride", listOf("timer")), 110f, 36f)
        val alone = activityPlacements(IslandActivities("ride", emptyList()), 120f, 36f)
        val motion = ActivityPlacementMotion(pair, 14f).apply { compactHeight = 36f }
        scope.launch { motion.retarget(alone) }
        frames.step(this, 1)
        assertEquals(setOf("timer"), motion.departingKeys)
        assertEquals(alone.keys, motion.destinationKeys)
        // Still exactly where it was on the first frame.
        assertEquals(pair.getValue("timer"), motion.frame("timer", pair.getValue("timer")))
        var presence = 1f
        repeat(40) {
            frames.step(this, 16)
            val timer = motion.frame("timer", pair.getValue("timer"))
            assertTrue(timer.presence <= presence + .001f)
            presence = timer.presence
            assertEquals(1f, timer.alpha, .001f)
        }
        assertTrue(presence < .05f)
        val tucked = motion.frame("timer", pair.getValue("timer"))
        val ride = alone.getValue("ride")
        assertTrue(tucked.center - tucked.width / 2f >= ride.center - ride.width / 2f - 1f)
        assertTrue(tucked.center + tucked.width / 2f <= ride.center + ride.width / 2f + 1f)
        frames.step(this, 2000)
        assertTrue(motion.departingKeys.isEmpty())
        assertEquals(0f, motion.frame("timer", pair.getValue("timer")).alpha, 0f)
    }

    @Test fun reArrivingDuringItsMergeContinuesFromWhereItIs() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        val pair = activityPlacements(IslandActivities("ride", listOf("timer")), 110f, 36f)
        val alone = activityPlacements(IslandActivities("ride", emptyList()), 120f, 36f)
        val motion = ActivityPlacementMotion(pair, 14f).apply { compactHeight = 36f }
        val job = scope.launch { motion.retarget(alone) }
        frames.step(this, 1)
        repeat(6) { frames.step(this, 16) }
        val merging = motion.frame("timer", pair.getValue("timer"))
        job.cancel()
        scope.launch { motion.retarget(pair) }
        frames.step(this, 1)
        val back = motion.frame("timer", pair.getValue("timer"))
        assertEquals(merging.center, back.center, 1f)
        assertEquals(merging.width, back.width, 1f)
        assertTrue(motion.departingKeys.isEmpty())
        frames.step(this, 2000)
        assertEquals(pair.getValue("timer"), motion.frame("timer", pair.getValue("timer")))
    }

    @Test fun replacementPrimaryMorphsFromTheOldPillInsteadOfBlinking() = runTest {
        val frames = MotionTestFrames()
        val scope = CoroutineScope(backgroundScope.coroutineContext + frames.clock)
        val before = activityPlacements(IslandActivities("ride", emptyList()), 140f, 36f)
        val after = activityPlacements(IslandActivities("timer", emptyList()), 100f, 36f)
        val motion = ActivityPlacementMotion(before, 14f).apply { compactHeight = 36f }
        scope.launch { motion.retarget(after) }
        frames.step(this, 1)
        val start = motion.frame("timer", after.getValue("timer"))
        assertEquals(before.getValue("ride").center, start.center, .001f)
        assertEquals(before.getValue("ride").width, start.width, .001f)
        assertEquals(1f, start.alpha, 0f)
        assertTrue(motion.departingKeys.isEmpty())
        frames.step(this, 2000)
        assertEquals(after.getValue("timer"), motion.frame("timer", after.getValue("timer")))
    }

    @Test fun neckBridgesASplittingDropletAndPinchesOffBeforeItsSlot() {
        val height = 36f
        val pill = ActivityPlacement(0f, 120f, 1f, 1f)
        val edge = pill.center + pill.width / 2f
        fun bubbleAt(gap: Float) = ActivityPlacement(edge + gap + 20f, 40f, 1f, 0f)
        // Hidden inside the pill, and at the 6 dp resting gap: no neck.
        assertNull(ActivityDroplet.neck(pill, ActivityDroplet.tucked(pill, 100f, height), height))
        assertNull(ActivityDroplet.neck(pill, bubbleAt(6f), height))
        assertNull(ActivityDroplet.neck(pill, bubbleAt(ActivityDroplet.NECK_BREAK_DP), height))
        var previousWaist = Float.MAX_VALUE
        var seen = 0
        var gap = -height
        while (gap < ActivityDroplet.NECK_BREAK_DP) {
            val neck = ActivityDroplet.neck(pill, bubbleAt(gap), height)
            if (neck != null) {
                seen++
                // Attachments stay outside the compact content inset (0.2 h from each edge).
                assertTrue(neck.start > edge - height * .2f)
                assertTrue(neck.end < edge + gap + height * .2f)
                assertTrue(neck.end > neck.start)
                // Control points never cross, so the outline cannot loop.
                assertTrue(2f * neck.controlX <= neck.end - neck.start + .001f)
                assertTrue(neck.waist >= -.001f && neck.waist <= neck.halfHeight + .001f)
                assertTrue(neck.waist <= previousWaist + .001f)
                previousWaist = neck.waist
            }
            gap += .25f
        }
        assertTrue(seen > 40)
        // Nearly pinched just before the break.
        val last = ActivityDroplet.neck(pill, bubbleAt(ActivityDroplet.NECK_BREAK_DP - .05f), height)!!
        assertTrue(last.waist < last.halfHeight * .05f)
    }

    @Test fun neckMirrorsForBubblesOnTheLeft() {
        val height = 36f
        val pill = ActivityPlacement(10f, 100f, 1f, 1f)
        val right = ActivityDroplet.neck(pill, ActivityPlacement(10f + 50f + 1f + 20f, 40f, 1f, 0f), height)!!
        val left = ActivityDroplet.neck(pill, ActivityPlacement(10f - 50f - 1f - 20f, 40f, 1f, 0f), height)!!
        assertEquals(1f, right.side, 0f)
        assertEquals(-1f, left.side, 0f)
        assertEquals(right.start - 10f, 10f - left.start, .001f)
        assertEquals(right.end - 10f, 10f - left.end, .001f)
        assertEquals(right.waist, left.waist, .001f)
    }
}
