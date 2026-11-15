package com.island.dynamicisland.ui.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** Deliberate acceleration and a long settling tail for detached activity travel. */
internal object ActivityBubbleMotion {
    private val travelEasing = CubicBezierEasing(.42f, 0f, .18f, 1f)
    val merge = tween<Float>(380, easing = travelEasing)
    val departure = tween<Float>(460, easing = travelEasing)

    /** Scale a bubble (or its content) has while fully faded out. */
    const val FADED_SCALE = .7f

    /** Scale paired with a fade, so entering bubbles grow from 70% as they appear and leaving ones shrink back. */
    fun fadeScale(alpha: Float): Float = FADED_SCALE + (1f - FADED_SCALE) * alpha.coerceIn(0f, 1f)
}

/**
 * [alpha] is the silhouette's opacity; [presence] is the opacity of what is drawn inside it. They
 * differ for a droplet: an emerging bubble is opaque black from the start (it is hidden under the
 * pill it splits from) while its content only appears once it has separated.
 */
internal data class ActivityPlacement(val center: Float, val width: Float, val alpha: Float, val detail: Float,
                                      val grouping: Float = 0f, val presence: Float = 1f) {
    fun towards(other: ActivityPlacement, progress: Float): ActivityPlacement {
        val p = progress.coerceIn(0f, 1f)
        if (p == 0f) return this
        if (p == 1f) return other
        fun mix(a: Float, b: Float) = a + (b - a) * p
        return ActivityPlacement(mix(center, other.center), mix(width, other.width),
            mix(alpha, other.alpha), mix(detail, other.detail), mix(grouping, other.grouping),
            mix(presence, other.presence))
    }

    internal fun component(index: Int): Float = when (index) {
        0 -> center
        1 -> width
        2 -> alpha
        3 -> detail
        4 -> grouping
        else -> presence
    }

    internal companion object {
        const val COMPONENTS = 6
        fun of(values: FloatArray) = ActivityPlacement(values[0], values[1], values[2], values[3], values[4], values[5])
    }
}

/**
 * Membership changes can reflow through the camera instead of gliding between slots:
 * every activity is absorbed into the lens, the layout swaps while nothing is visible,
 * and the new set emerges. One absorption value drives both directions, so an
 * interrupted collapse or emergence reverses from exactly where it is.
 */
internal class CameraReflowMotion {
    /**
     * 0 = every activity at its slot, 1 = every activity inside the camera. The entrance
     * spring briefly overshoots below 0, stretching the activities past their slots.
     */
    val absorption = Animatable(0f)
    var running by mutableStateOf(false)
        private set
    /** Keys that trail the primary, so side bubbles are absorbed first and emerge last. */
    private var trailing by mutableStateOf(emptySet<String>())
    /** Cancellation discards an Animatable's velocity; keep it for the reversing spring. */
    private var handoffVelocity = 0f

    /** Every activity is invisible from here on; the layout may be swapped. */
    val hidden get() = absorption.value >= HIDDEN
    val active get() = running || absorption.value != 0f
    /** True while the new layout grows out of the lens, until it settles or is reversed. */
    var emerging by mutableStateOf(false)
        private set
    /**
     * Touches may land once an entrance has mostly grown out; waiting for the overshoot to
     * settle makes rapid taps miss. An absorption in progress is never pressable.
     */
    val pressable get() = !active || (emerging && absorption.value <= PRESSABLE)

    /** How far [key] has been drawn into the camera. */
    fun absorption(key: String?): Float {
        val a = absorption.value
        return if (key in trailing) minOf(1f, a / (1f - TRAIL)) else a
    }

    /** Time-based content opacity, so the fade reads even while the springs move quickly. */
    val contentVisibility = Animatable(1f)

    /**
     * Opacity of what is drawn inside [key]'s silhouette. A timed fade leads the shrink on
     * the way in and accompanies the growth on the way out; a geometric gate additionally
     * keeps content off a bubble small enough to clip it, and holds trailing bubbles back.
     */
    fun contentAlpha(key: String?): Float {
        val p = ((absorption(key) - CONTENT_GATE_START) / (CONTENT_GATE_END - CONTENT_GATE_START)).coerceIn(0f, 1f)
        return contentVisibility.value * (1f - p * p * (3f - 2f * p))
    }

    /**
     * Fade the content, then pull everything into the camera. Like an interruptible iOS
     * spring, a reversal keeps the current velocity. Returns once nothing is visible,
     * without waiting for the spring's asymptotic tail inside the lens.
     */
    suspend fun collapse(trailingKeys: Set<String>) = coroutineScope {
        val fresh = !running && absorption.value == 0f
        running = true
        emerging = false
        trailing = trailingKeys
        launch { contentVisibility.animateTo(0f, ActivityReflowSpecs.contentOut) }
        if (hidden) return@coroutineScope
        // Let the fade get going before the silhouette starts closing over it.
        if (fresh) awaitFrameTime(ActivityReflowSpecs.CONTENT_LEAD_MS)
        try {
            absorption.animateTo(1f, ActivityReflowSpecs.collapse, handoffVelocity) {
                handoffVelocity = velocity
                if (value >= HIDDEN) throw ReachedHidden()
            }
        } catch (_: ReachedHidden) {
            currentCoroutineContext().ensureActive()
        }
        // The new layout starts from rest rather than carrying inward momentum.
        handoffVelocity = 0f
    }

    /** The new layout grows out of the lens from rest, overshoots slightly, and settles. */
    suspend fun emerge(trailingKeys: Set<String>) {
        trailing = trailingKeys
        emerging = true
        try {
            coroutineScope {
                // No extra wait: the geometric gate already withholds content until the
                // bubble is large enough not to clip it.
                launch { contentVisibility.animateTo(1f, ActivityReflowSpecs.contentIn) }
                absorption.animateTo(0f, ActivityReflowSpecs.emergence, handoffVelocity) { handoffVelocity = velocity }
                handoffVelocity = 0f
            }
        } finally {
            emerging = false
            if (absorption.value == 0f && contentVisibility.value == 1f) running = false
        }
    }

    /** Start already inside the lens, e.g. after something else carried the island there. */
    suspend fun hide() {
        running = true
        emerging = false
        handoffVelocity = 0f
        absorption.snapTo(1f)
        contentVisibility.snapTo(0f)
    }

    suspend fun reset() {
        absorption.snapTo(0f)
        contentVisibility.snapTo(1f)
        handoffVelocity = 0f
        emerging = false
        running = false
    }

    internal companion object {
        /** Trailing activities reach the lens this much earlier and leave it this much later. */
        const val TRAIL = .16f
        const val HIDDEN = .92f
        /** Below this absorption an emerging layout is large enough to take a tap. */
        const val PRESSABLE = .35f
        /** Content is withheld across this absorption range, well before the silhouette fades. */
        const val CONTENT_GATE_START = .15f
        const val CONTENT_GATE_END = .55f
    }
}

/** Wait on the animation frame clock, keeping phase offsets in step with the springs. */
private suspend fun awaitFrameTime(millis: Long) {
    val start = withFrameNanos { it }
    while (withFrameNanos { it } - start < millis * 1_000_000L) Unit
}

/**
 * Ends the collapse spring once nothing is visible. Animatable only resets its running
 * state for cancellations, so this is one; the caller re-checks its own cancellation.
 */
private class ReachedHidden : kotlinx.coroutines.CancellationException("reflow hidden")

/**
 * SwiftUI-style springs, converted with stiffness = (2π / response)² for unit mass.
 * iOS animates island geometry with springs rather than fixed curves: the collapse is
 * critically damped, the entrance has a small bounce.
 */
internal object ActivityReflowSpecs {
    private fun stiffness(responseSeconds: Float): Float =
        (2f * kotlin.math.PI.toFloat() / responseSeconds).let { it * it }

    /** response .32 s, no bounce. */
    val collapse = spring(dampingRatio = 1f, stiffness = stiffness(.32f), visibilityThreshold = .001f)
    /** Content leads the collapse and trails the entrance, slow enough to read as a fade. */
    const val CONTENT_LEAD_MS = 90L
    val contentOut = tween<Float>(200, easing = LinearOutSlowInEasing)
    /** Starts with the growth and is nearly opaque as the entrance spring reaches the slot. */
    val contentIn = tween<Float>(280, easing = LinearOutSlowInEasing)

    /** response .5 s, damping .7: roughly a 4-5% overshoot past the slot. */
    val emergence = spring(dampingRatio = .7f, stiffness = stiffness(.5f), visibilityThreshold = .001f)
}

/** An activity drawn [absorption] of the way into a camera lens of [lensWidth]. */
internal fun ActivityPlacement.absorbed(cameraCenter: Float, lensWidth: Float, absorption: Float): ActivityPlacement {
    val a = absorption.coerceAtMost(1f)
    if (a == 0f) return this
    // Negative absorption is the entrance overshoot: geometry stretches past the slot,
    // while opacity and content detail simply stay full.
    fun mix(from: Float, to: Float) = from + (to - from) * a
    val inward = a.coerceAtLeast(0f)
    // Content gives way first, the black silhouette disappears only once it is lens-sized.
    val detailFade = (1f - inward / .45f).coerceIn(0f, 1f)
    val vanish = ((inward - .62f) / (CameraReflowMotion.HIDDEN - .62f)).coerceIn(0f, 1f)
    return ActivityPlacement(mix(center, cameraCenter), mix(width, minOf(width, lensWidth)),
        alpha * (1f - vanish * vanish * (3f - 2f * vanish)), detail * detailFade, grouping * detailFade, presence)
}

/**
 * Liquid split/merge geometry. A bubble buds off the primary pill's end cap: it starts as a
 * circle exactly covering that cap (the pill draws above it, so nothing is visible), springs out
 * to its slot and widens, and only then shows its content. A leaving bubble does the reverse.
 */
internal object ActivityDroplet {
    /** The circle hidden in [primary]'s end cap on the side of [towardCenter], for pills of [height]. */
    fun tucked(primary: ActivityPlacement, towardCenter: Float, height: Float): ActivityPlacement {
        val side = if (towardCenter < primary.center) -1f else 1f
        val size = minOf(height, primary.width)
        val cap = primary.center + side * (primary.width - size) / 2f
        return ActivityPlacement(cap, size, 1f, 0f, 0f, 0f)
    }

    /**
     * Content opacity for a droplet's [presence]: nothing while it is still mostly inside the
     * pill, then a fade that completes as it reaches its slot.
     */
    fun contentAlpha(presence: Float): Float {
        val p = ((presence - CONTENT_START) / (1f - CONTENT_START)).coerceIn(0f, 1f)
        return p * p * (3f - 2f * p)
    }

    const val CONTENT_START = .45f

    /** Edge-to-edge gap (dp) at which the neck pinches off; resting bubbles sit 6 dp away. */
    const val NECK_BREAK_DP = 4.5f
    /** Attachment angle on each end cap (from the facing point) while the caps overlap... */
    private const val ATTACH_OVERLAP = .7853982f // 45°
    /** ...sliding toward the facing points as the neck thins, as a real pinch-off does. */
    private const val ATTACH_PINCH = .31415927f // 18°

    /**
     * The liquid bridge between [pill] and a [bubble] splitting from or merging into it, or null
     * when they are apart (or the bubble is still hidden inside the pill). It leaves each end cap
     * along the cap's tangent and narrows to a pinch exactly as the gap reaches [NECK_BREAK_DP],
     * so it never pops. Attachments stay outside the compact content's 0.2 h inset.
     */
    fun neck(pill: ActivityPlacement, bubble: ActivityPlacement, height: Float): DropletNeck? {
        if (!(height > 0f)) return null
        val side = if (bubble.center < pill.center) -1f else 1f
        val pillEdge = pill.center + side * pill.width / 2f
        val bubbleEdge = bubble.center - side * bubble.width / 2f
        val gap = side * (bubbleEdge - pillEdge)
        if (gap >= NECK_BREAK_DP) return null
        val radius = minOf(height, pill.width, bubble.width) / 2f
        // The neck exists once the 45° attachment points have passed each other.
        val firstGap = -2f * radius * (1f - kotlin.math.cos(ATTACH_OVERLAP))
        // Thinning: 0 when the neck first appears, 1 at the break.
        val t = ((gap - firstGap) / (NECK_BREAK_DP - firstGap)).coerceIn(0f, 1f)
        val pinch = t * t * (3f - 2f * t)
        // Attachments hold at 45° while the caps overlap, then slide toward the facing points.
        val apart = (gap / NECK_BREAK_DP).coerceIn(0f, 1f)
        val angle = ATTACH_OVERLAP + (ATTACH_PINCH - ATTACH_OVERLAP) * apart
        val cos = kotlin.math.cos(angle)
        val sin = kotlin.math.sin(angle)
        val start = pillEdge - side * radius * (1f - cos)
        val end = bubbleEdge + side * radius * (1f - cos)
        val span = side * (end - start)
        if (span <= 0f) return null
        val halfHeight = radius * sin
        val waist = halfHeight * (1f - pinch)
        // A cubic's midpoint sits 3/4 of the controls' common vertical offset toward them.
        val dy = (halfHeight - waist) / .75f
        // Along each cap's tangent (slope cot(angle)); never past the middle, so it cannot loop.
        val dx = minOf(dy * sin / cos, span / 2f)
        return DropletNeck(side, start, end, halfHeight, dx, dy)
    }

    /** Fill (closed) or rim (the two open curves only) of [neck], in px about [centerY]. */
    fun neckPath(neck: DropletNeck, path: androidx.compose.ui.graphics.Path, originX: Float,
                 pxPerDp: Float, centerY: Float, closed: Boolean) {
        path.reset()
        val x0 = originX + neck.start * pxPerDp
        val x1 = originX + neck.end * pxPerDp
        val e = neck.halfHeight * pxPerDp
        val dx = neck.side * neck.controlX * pxPerDp
        val dy = neck.controlY * pxPerDp
        path.moveTo(x0, centerY - e)
        path.cubicTo(x0 + dx, centerY - e + dy, x1 - dx, centerY - e + dy, x1, centerY - e)
        if (closed) path.lineTo(x1, centerY + e) else path.moveTo(x1, centerY + e)
        path.cubicTo(x1 - dx, centerY + e - dy, x0 + dx, centerY + e - dy, x0, centerY + e)
        if (closed) path.close()
    }
}

/** See [ActivityDroplet.neck]; positions in the placements' dp space, [side] toward the bubble. */
internal data class DropletNeck(val side: Float, val start: Float, val end: Float,
                                val halfHeight: Float, val controlX: Float, val controlY: Float) {
    /** Half-height at the neck's middle. */
    val waist: Float get() = halfHeight - .75f * controlY
}

/**
 * SwiftUI-style springs for compact placement (stiffness = (2π / response)², unit mass).
 * Every placement component follows its own spring, so retargeting mid-flight keeps both the
 * position and the velocity it had; nothing restarts from rest.
 */
internal object ActivityPlacementSprings {
    private fun stiffness(responseSeconds: Float): Float =
        (2f * kotlin.math.PI.toFloat() / responseSeconds).let { it * it }

    /** Slot travel and resizing: no bounce, so the pill never dips past its new size. */
    val travel = FloatSpringSpec(dampingRatio = 1f, stiffness = stiffness(.5f), visibilityThreshold = .01f)
    /** A detached bubble pops out with a slight liquid overshoot (about 2%). */
    val split = FloatSpringSpec(dampingRatio = .78f, stiffness = stiffness(.5f), visibilityThreshold = .01f)
    /** Merging back is a little quicker and does not bounce out of the pill again. */
    val merge = FloatSpringSpec(dampingRatio = 1f, stiffness = stiffness(.4f), visibilityThreshold = .01f)
}

/** Stable activity identities retain their on-screen position when a slot assignment changes. */
internal class ActivityPlacementMotion(initial: Map<String, ActivityPlacement>, private val lensWidth: Float,
                                       private val trace: (String) -> Unit = {},
                                       private val reflow: CameraReflowMotion? = null) {
    /** One key's spring segment: per-component start value and velocity toward [to]. */
    private class Track(val from: FloatArray, val velocity: FloatArray, val to: ActivityPlacement,
                        val spec: FloatSpringSpec, val durationNanos: Long) {
        fun value(elapsed: Long): ActivityPlacement {
            if (elapsed >= durationNanos) return to
            val values = FloatArray(ActivityPlacement.COMPONENTS) { index ->
                spec.getValueFromNanos(elapsed, from[index], to.component(index), velocity[index])
            }
            return ActivityPlacement.of(values)
        }

        fun velocity(elapsed: Long): FloatArray = FloatArray(ActivityPlacement.COMPONENTS) { index ->
            if (elapsed >= durationNanos) 0f
            else spec.getVelocityFromNanos(elapsed, from[index], to.component(index), velocity[index])
        }

        companion object {
            fun at(rest: ActivityPlacement) = Track(FloatArray(ActivityPlacement.COMPONENTS) { rest.component(it) },
                FloatArray(ActivityPlacement.COMPONENTS), rest, ActivityPlacementSprings.travel, 0L)

            fun spring(from: ActivityPlacement, velocity: FloatArray, to: ActivityPlacement,
                       spec: FloatSpringSpec): Track {
                val start = FloatArray(ActivityPlacement.COMPONENTS) { from.component(it) }
                var duration = 0L
                for (index in 0 until ActivityPlacement.COMPONENTS) {
                    if (start[index] == to.component(index) && velocity[index] == 0f) continue
                    duration = maxOf(duration, spec.getDurationNanos(start[index], to.component(index), velocity[index]))
                }
                return Track(start, velocity, to, spec, duration)
            }
        }
    }

    private var tracks by mutableStateOf(initial.mapValues { Track.at(it.value) })
    /** Nanoseconds into the current segment; every key's spring shares this clock. */
    private var elapsed by mutableLongStateOf(0L)
    private var lastFrameNanos = Long.MIN_VALUE
    var running by mutableStateOf(false)
        private set
    private var destinations by mutableStateOf(initial)
    /** Stationary per-key bounds of each spring's complete path, including any overshoot. */
    private var envelopes by mutableStateOf(initial)
    /** Activities no longer in the layout that are still merging back into the pill. */
    var departingKeys by mutableStateOf(emptySet<String>())
        private set
    var cameraCenter by mutableStateOf(0f)
    /** Compact pill height; a droplet buds off as a circle of this diameter. */
    var compactHeight by mutableStateOf(lensWidth * 2.5f)
    val destinationKeys: Set<String> get() = destinations.keys

    /** True once every slot is within a point of its destination (touch targets can follow). */
    val nearlySettled: Boolean get() {
        if (!running) return true
        val time = elapsed
        return destinations.all { (key, destination) ->
            val now = tracks[key]?.value(time) ?: return@all true
            kotlin.math.abs(now.center - destination.center) < 1f && kotlin.math.abs(now.width - destination.width) < 1f
        }
    }

    /** Spring position without any camera reflow applied. */
    private fun raw(key: String): ActivityPlacement? {
        val track = tracks[key] ?: return null
        return if (running) track.value(elapsed) else track.to
    }

    fun frame(key: String?, fallback: ActivityPlacement): ActivityPlacement {
        if (key == null) return fallback
        val placed = raw(key) ?: return arrival()
        return reflow?.let { placed.absorbed(cameraCenter, lensWidth, it.absorption(key)) } ?: placed
    }

    /**
     * How much the entrance overshoot has stretched [key] past its slot, so its content can
     * swell with it. Exactly 1 at rest, while collapsing, and during ordinary slot travel.
     */
    fun overshootScale(key: String?): Float {
        val absorption = reflow?.absorption(key) ?: return 1f
        if (key == null || absorption >= 0f || key !in destinations) return 1f
        val placed = raw(key) ?: return 1f
        if (placed.width <= 0f) return 1f
        return (placed.absorbed(cameraCenter, lensWidth, absorption).width / placed.width).coerceAtLeast(1f)
    }

    /** Jump to [next] while it cannot be seen, e.g. inside the camera during a reflow. */
    suspend fun snap(next: Map<String, ActivityPlacement>) {
        tracks = next.mapValues { Track.at(it.value) }
        destinations = next
        envelopes = next
        departingKeys = emptySet()
        elapsed = 0L
        running = false
        trace("placement snap count=${next.size}")
    }

    /** A stationary native input window covers the visual's complete compact travel. */
    fun touchEnvelope(key: String?, fallback: ActivityPlacement): ActivityPlacement {
        val destination = destinations[key] ?: fallback
        if (!running) return destination
        return envelopes[key] ?: destination
    }

    private fun arrival() = ActivityPlacement(cameraCenter, lensWidth, 0f, 0f, 0f, 1f)

    /**
     * Retarget every activity from where it is, at the velocity it has. [primary] is the central
     * pill (by default the first key, as [activityPlacements] orders them): new side activities
     * bud off its end cap, removed ones merge back into it, and a new primary inherits the old
     * primary's silhouette instead of blinking out and regrowing from the camera.
     */
    suspend fun retarget(next: Map<String, ActivityPlacement>, primary: String? = next.keys.firstOrNull()) {
        if (next == destinations && departingKeys.isEmpty()) {
            // Same layout: an interrupted segment resumes on its own clock instead of freezing.
            if (running) runClock(resume = true)
            return
        }
        val time = elapsed
        val wasRunning = running
        fun current(key: String) = tracks[key]?.let { if (wasRunning) it.value(time) else it.to }
        fun velocity(key: String) = tracks[key]?.takeIf { wasRunning }?.velocity(time)
            ?: FloatArray(ActivityPlacement.COMPONENTS)
        val previous = destinations
        val previousPrimary = currentPrimary?.takeIf { it in previous } ?: previous.keys.firstOrNull()
        val inheritsPrimary = primary != null && primary !in tracks && previousPrimary != null &&
            previousPrimary !in next
        // Where the primary pill is now: droplets start in its current end cap.
        val primaryNow = primary?.let { current(it) }
            ?: previousPrimary?.takeIf { inheritsPrimary }?.let { current(it) }
        val primaryTarget = primary?.let { next[it] }
        val updated = HashMap<String, Track>()
        next.forEach { (key, target) ->
            val existing = current(key)
            updated[key] = when {
                existing != null -> Track.spring(existing, velocity(key), target, ActivityPlacementSprings.travel)
                key == primary && inheritsPrimary -> Track.spring(current(previousPrimary!!)!!.copy(presence = 1f),
                    velocity(previousPrimary), target, ActivityPlacementSprings.travel)
                key != primary && primaryNow != null -> Track.spring(
                    ActivityDroplet.tucked(primaryNow, target.center, compactHeight),
                    FloatArray(ActivityPlacement.COMPONENTS), target, ActivityPlacementSprings.split)
                else -> Track.spring(arrival(), FloatArray(ActivityPlacement.COMPONENTS), target, ActivityPlacementSprings.travel)
            }
        }
        val leaving = (previous.keys + departingKeys).filter { it !in next && !(inheritsPrimary && it == previousPrimary) }
        leaving.forEach { key ->
            val now = current(key) ?: return@forEach
            val target = if (primaryTarget != null) ActivityDroplet.tucked(primaryTarget, now.center, compactHeight)
                else arrival().copy(presence = 0f)
            updated[key] = Track.spring(now, velocity(key), target, ActivityPlacementSprings.merge)
        }
        tracks = updated
        destinations = next
        departingKeys = leaving.filter { it in updated }.toSet()
        currentPrimary = primary
        envelopes = updated.mapValues { (_, track) -> envelope(track) }
        elapsed = 0L
        running = true
        trace("placement start count=${next.size} departing=${departingKeys.size} targets=${next.values}")
        // An interrupted segment continues on the same clock; an idle one starts on its first frame.
        runClock(resume = wasRunning)
    }

    /** Advance the shared segment clock until every spring, including departures, has settled. */
    private suspend fun runClock(resume: Boolean) {
        val duration = tracks.values.maxOfOrNull { it.durationNanos } ?: 0L
        val resumedAt = elapsed
        var start = 0L
        var frames = 0
        var longestGap = 0L
        var completed = false
        try {
            while (true) {
                val now = withFrameNanos { it }
                if (frames == 0) {
                    // Continue from the last rendered instant; after a long pause, start afresh.
                    val continuous = resume && lastFrameNanos != Long.MIN_VALUE &&
                        now - lastFrameNanos in 0L..STALE_FRAME_NANOS
                    start = (if (continuous) lastFrameNanos else now) - resumedAt
                } else longestGap = maxOf(longestGap, now - lastFrameNanos)
                lastFrameNanos = now
                frames++
                elapsed = now - start
                if (elapsed >= duration) break
            }
            val settled = destinations
            tracks = settled.mapValues { Track.at(it.value) }
            envelopes = settled
            departingKeys = emptySet()
            running = false
            completed = true
        } finally {
            trace("placement end completed=$completed frames=$frames maxGapMs=${longestGap / 1_000_000} durationMs=${duration / 1_000_000}")
        }
    }

    private var currentPrimary: String? = initial.keys.firstOrNull()

    /** Union of [track]'s whole path, sampled finely enough to include a spring's overshoot. */
    private fun envelope(track: Track): ActivityPlacement {
        var left = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        val samples = 48
        for (step in 0..samples) {
            val at = track.value(track.durationNanos * step / samples)
            left = minOf(left, at.center - at.width / 2f)
            right = maxOf(right, at.center + at.width / 2f)
        }
        return track.to.copy(center = (left + right) / 2f, width = right - left)
    }

    private companion object {
        /** A retarget after the motion sat idle this long starts its clock afresh. */
        const val STALE_FRAME_NANOS = 100_000_000L
    }
}

internal fun activityPlacements(slots: IslandActivities, primaryWidth: Float, bubbleSize: Float,
                                primaryCenter: Float = 0f, secondaryIndicatorWidth: Float = bubbleSize * .54f,
                                secondaryLeadingWidth: Float = bubbleSize * .6f,
                                secondaryWidths: Map<String, Float> = emptyMap()): Map<String, ActivityPlacement> = buildMap {
    slots.primary?.let { put(it, ActivityPlacement(primaryCenter, primaryWidth, 1f, 1f, if (slots.secondaries.size == 1) 1f else 0f)) }
    slots.secondaries.forEachIndexed { index, key ->
        val detailed = slots.secondaries.size == 1
        val width = secondaryWidths[key] ?: if (detailed) compactActivityPillWidth(bubbleSize, secondaryIndicatorWidth, secondaryLeadingWidth) else bubbleSize
        val position = activityBubblePosition(index, primaryCenter - primaryWidth / 2f, primaryWidth, width)
        put(key, ActivityPlacement(position.left + width / 2f, width, 1f, if (detailed) 1f else 0f))
    }
}

internal fun compactMusicPillWidth(height: Float): Float = height * (0.4f + CompactArtworkLeadingInset + CompactArtworkTrailingGap + CompactArtworkFraction + CompactVisualizerWidthFraction + CompactVisualizerTrailingInset) + 6f

internal fun compactActivityPillWidth(height: Float, indicatorWidth: Float,
                                      leadingWidth: Float = height * .6f): Float =
    if (indicatorWidth > 0f && leadingWidth <= 0f) maxOf(height, height * .4f + indicatorWidth) // No leading icon, so no gap.
    else if (indicatorWidth > 0f) height * .4f + leadingWidth + 6f + indicatorWidth else height

/** Crossfade late in the merge, with zero endpoint velocity on opening and reversal. */
internal fun activityHandoffFraction(transfer: Float): Float {
    val p = ((transfer - .55f) / .45f).coerceIn(0f, 1f)
    return p * p * (3f - 2f * p)
}

/** Companions converge on the selected activity; they never become the expanding card. */
internal fun mergingActivityPlacement(origin: ActivityPlacement, selected: ActivityPlacement,
                                      transfer: Float): ActivityPlacement =
    origin.towards(origin.copy(center = selected.center), transfer)

/** Fully absorbed companions emerge from the lens on a secondary card's dismissal. */
internal fun returningActivityPlacement(destination: ActivityPlacement, cameraCenter: Float,
                                        lensWidth: Float, transfer: Float): ActivityPlacement =
    destination.towards(destination.copy(center = cameraCenter, width = lensWidth), transfer)
