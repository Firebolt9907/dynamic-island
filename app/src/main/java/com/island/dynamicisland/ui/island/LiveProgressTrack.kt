package com.island.dynamicisland.ui.island

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import android.os.SystemClock
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import com.island.dynamicisland.live.ActivitySteps
import com.island.dynamicisland.live.Countdown
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.island.dynamicisland.live.LiveProgressSegment
import com.island.dynamicisland.live.LiveProgressStyle

/** Preserve the source's stages and moving marker rather than a generic download bar. */
@Composable
internal fun LiveProgressTrack(style: LiveProgressStyle, progress: Float, accent: Color, active: Boolean = true) {
    val fraction = rememberLiveProgress(progress, active)
    // Resolved once per style, not on every frame of the progress animation.
    val segments = androidx.compose.runtime.remember(style) { style.segments.ifEmpty { listOf(LiveProgressSegment(1f, 0)) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        style.startIcon?.let { Image(it.asImageBitmap(), null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        BoxWithConstraints(Modifier.weight(1f).height(24.dp)) {
            val markerSize = 20.dp
            val markerInset = if (style.tracker != null) markerSize / 2 else 2.dp
            Canvas(Modifier.fillMaxSize()) {
                val start = markerInset.toPx()
                val width = (size.width - start * 2).coerceAtLeast(0f)
                val y = size.height / 2
                val gap = 3.dp.toPx()
                fun sourceColor(value: Int) = if (value ushr 24 == 0) accent else
                    Color(com.island.dynamicisland.live.readableTeamColor(value))
                fun line(from: Float, to: Float, color: Color, thickness: Float) {
                    // Keep round caps inside the segment so they cannot bridge a partition.
                    val radius = minOf(thickness / 2, (to - from) / 2)
                    if (radius > 0f) drawLine(color, Offset(from + radius, y), Offset(to - radius, y),
                        radius * 2, StrokeCap.Round)
                }
                var position = 0f
                for (index in segments.indices) {
                    val segment = segments[index]
                    val end = (position + segment.fraction).coerceIn(0f, 1f)
                    val left = start + position * width + if (index > 0) gap / 2 else 0f
                    val right = start + end * width - if (index < segments.lastIndex) gap / 2 else 0f
                    val color = sourceColor(segment.color)
                    line(left, right, color.copy(alpha = if (style.styledByProgress) .3f else 1f), 2.dp.toPx())
                    if (style.styledByProgress) line(left, (start + fraction.value * width).coerceAtMost(right), color, 4.dp.toPx())
                    position = end
                }
                for (pointIndex in style.points.indices) {
                    val point = style.points[pointIndex]
                    drawCircle(sourceColor(point.color).copy(alpha =
                        if (style.styledByProgress && point.fraction > fraction.value) .4f else 1f),
                        3.dp.toPx(), Offset(start + point.fraction * width, y))
                }
            }
            style.tracker?.let { icon ->
                val travel = with(LocalDensity.current) { (maxWidth - markerSize).coerceAtLeast(0.dp).toPx() }
                Image(icon.asImageBitmap(), "Progress marker", Modifier
                    .offset { IntOffset((travel * fraction.value).roundToInt(), 0) }
                    .align(Alignment.CenterStart).size(markerSize))
            }
        }
        style.endIcon?.let { Spacer(Modifier.width(6.dp)); Image(it.asImageBitmap(), null, Modifier.size(18.dp)) }
    }
}

private val stepDoneLabel = Color(0xFFA5A5AD)
private val stepFutureLabel = Color(0xFF636366)

/**
 * Segmented order/ride tracker, like a Live Activity's bottom region: reached stages are
 * solid in the app's tint, later ones dim, and the current stage's label is emphasized.
 * Drawing uses only value types, so redraws allocate nothing.
 */
@Composable
internal fun ActivityStepTracker(steps: ActivitySteps, accent: Color, modifier: Modifier = Modifier) {
    val count = steps.count.coerceAtLeast(1)
    val description = listOfNotNull("Step ${steps.current + 1} of $count", steps.caption).joinToString(": ")
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp).semantics(mergeDescendants = true) {
        contentDescription = description
    }) {
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            val gap = 4.dp.toPx()
            val width = ((size.width - gap * (count - 1)) / count).coerceAtLeast(0f)
            val radius = CornerRadius(size.height / 2f)
            for (index in 0 until count) {
                val reached = index <= steps.current || steps.finished
                drawRoundRect(if (reached) accent else accent.copy(alpha = .22f),
                    Offset(index * (width + gap), 0f), Size(width, size.height), radius)
            }
        }
        if (steps.labels.size == count) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                steps.labels.forEachIndexed { index, label ->
                    val current = index == steps.current
                    Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = when {
                            current -> Color.White
                            index < steps.current || steps.finished -> stepDoneLabel
                            else -> stepFutureLabel
                        },
                        fontSize = 10.sp, lineHeight = 13.sp,
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = when (index) {
                            0 -> TextAlign.Start
                            count - 1 -> TextAlign.End
                            else -> TextAlign.Center
                        })
                }
            }
        } else steps.caption?.let { StepCaption(it) }
    }
}

/** The current stage under a source-styled ProgressStyle track, whose own stages are unlabeled. */
@Composable
internal fun StepCaption(caption: String, modifier: Modifier = Modifier) {
    Text(caption, modifier.padding(top = 6.dp), color = Color.White, fontSize = 11.sp, lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/**
 * A timer's remaining share of its full length, for draw-phase readers. Updates about once
 * per degree of a ring (at most once a second), and not at all while paused or [active] is off.
 */
@Composable
internal fun rememberCountdownFraction(countdown: Countdown?, active: Boolean = true): State<Float> =
    produceState(countdown?.remainingFractionAt(SystemClock.elapsedRealtime()) ?: 0f, countdown, active) {
        val clock = countdown ?: return@produceState
        val step = ((clock.totalMs ?: 0L) / 360L).coerceIn(100L, 1000L)
        value = clock.remainingFractionAt(SystemClock.elapsedRealtime()) ?: 0f
        while (active && clock.pausedRemainingMs == null && isActive && clock.remainingAt(SystemClock.elapsedRealtime()) > 0L) {
            delay(step)
            value = clock.remainingFractionAt(SystemClock.elapsedRealtime()) ?: 0f
        }
    }
