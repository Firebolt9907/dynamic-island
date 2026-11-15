package com.island.dynamicisland.live

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.RemoteViews

data class CustomActivityParts(val timerId: Int, val controlIds: List<Int>, val timerText: String, val timerBase: Long)

/** Inspect only the public, inflated hierarchy. Keep the original timer and listeners. */
internal fun readCustomActivityParts(context: Context, content: RemoteViews): CustomActivityParts? = runCatching {
    val root = content.apply(context, FrameLayout(context))
    var timerId: Int? = null
    var timerText = ""
    var timerBase = 0L
    val controls = mutableListOf<Int>()
    fun visit(view: View, insideControl: Boolean = false) {
        if (view.visibility != View.VISIBLE) return
        if (view is Chronometer && !view.isCountDown && view.id != View.NO_ID) {
            timerId = view.id
            timerText = view.text.toString()
            timerBase = view.base
        }
        val control = view.hasOnClickListeners() && view.id != View.NO_ID
        if (control && !insideControl) controls += view.id
        if (view is ViewGroup) for (i in 0 until view.childCount) visit(view.getChildAt(i), insideControl || control)
    }
    visit(root)
    timerId?.let { CustomActivityParts(it, controls.take(3), timerText, timerBase) }
}.getOrNull()

/** A countdown Chronometer in a custom layout (Clock's timer), plus its visible label. */
data class CustomCountdown(val deadlineElapsedMs: Long, val label: String)

/** Same public-hierarchy inspection as [readCustomActivityParts], for count-down chronometers. */
internal fun readCustomCountdown(context: Context, content: RemoteViews): CustomCountdown? = runCatching {
    val root = content.apply(context, FrameLayout(context))
    var base: Long? = null
    var label = ""
    fun visit(view: View) {
        if (view.visibility != View.VISIBLE) return
        if (view is Chronometer) {
            if (view.isCountDown && base == null) base = view.base
        } else if (view is android.widget.TextView && label.isBlank()) {
            label = view.text?.toString()?.trim().orEmpty()
        }
        if (view is ViewGroup) for (i in 0 until view.childCount) visit(view.getChildAt(i))
    }
    visit(root)
    base?.let { CustomCountdown(it, label) }
}.getOrNull()

/** Resume/Start without Pause means the source clock is stopped at its posted value. */
internal fun countdownPausedByActions(titles: List<String>): Boolean {
    val labels = titles.map { it.trim().lowercase(java.util.Locale.ROOT) }
    return labels.none { it == "pause" || it == "stop" } && labels.any { it == "resume" || it == "start" || it == "continue" }
}

/** A paused custom countdown keeps the remaining time it had when posted. */
internal fun customCountdownClock(deadlineElapsedMs: Long, postedElapsedMs: Long, paused: Boolean): Countdown =
    if (paused) Countdown(0L, (deadlineElapsedMs - postedElapsedMs).coerceAtLeast(0L)) else Countdown(deadlineElapsedMs)
