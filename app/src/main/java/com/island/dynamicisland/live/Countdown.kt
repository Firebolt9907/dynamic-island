package com.island.dynamicisland.live

import java.util.Locale

/** Monotonic deadline, or a fixed remaining duration supplied by a paused timer. */
data class Countdown(val deadlineElapsedMs: Long, val pausedRemainingMs: Long? = null, val totalMs: Long? = null) {
    fun remainingAt(nowElapsedMs: Long): Long = (pausedRemainingMs ?: (deadlineElapsedMs - nowElapsedMs)).coerceAtLeast(0L)

    /** Remaining share of the full length, for a ring that empties like an iOS timer; null without a total. */
    fun remainingFractionAt(nowElapsedMs: Long): Float? =
        totalMs?.takeIf { it > 0L }?.let { (remainingAt(nowElapsedMs).toFloat() / it).coerceIn(0f, 1f) }

    fun format(nowElapsedMs: Long): String {
        // Round up so a positive fraction of a second never reads as expired.
        val remaining = remainingAt(nowElapsedMs)
        val seconds = remaining / 1000 + if (remaining % 1000 > 0) 1 else 0
        return if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
        else String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
    }

    internal fun nextTickDelay(nowElapsedMs: Long): Long =
        (remainingAt(nowElapsedMs) % 1000).takeIf { it > 0 } ?: 1000L
}
