package com.island.dynamicisland.ui.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay

/** The compact island briefly becomes one capsule while the foreground app changes. */
internal class AppSwitchMotion {
    private val progress = Animatable(0f)
    private var switching by mutableStateOf(false)
    var merged by mutableStateOf(false)
        private set

    val active get() = switching || progress.value != 0f
    val pressable get() = !active || (!merged && progress.targetValue == 0f && progress.value <= .10f)
    val frame get() = AppSwitchFrame(progress.value)

    suspend fun play(returningHome: Boolean, updateSlots: suspend () -> Unit) {
        switching = true
        try {
            progress.animateTo(1f, if (returningHome) closeApp else openApp)
            merged = true
            updateSlots()
            if (returningHome) delay(85)
            merged = false
            progress.animateTo(0f, settle)
        } finally {
            merged = false
            switching = false
        }
    }

    suspend fun reset() = progress.snapTo(0f)

    companion object {
        private val tuck = CubicBezierEasing(.27f, 0f, .20f, 1f)
        private val openApp = tween<Float>(175, easing = tuck)
        private val closeApp = tween<Float>(215, easing = tuck)
        private val settle = spring(dampingRatio = .68f, stiffness = 280f, visibilityThreshold = .001f)

        // A sole activity can leave no capsule to draw while its source app is open.
        val sourceHide = tween<Float>(220, easing = tuck)
        val sourceReveal = spring(dampingRatio = 1f, stiffness = 330f, visibilityThreshold = .001f)
    }
}

@JvmInline
internal value class AppSwitchFrame(private val progress: Float) {
    private val merge get() = phase(0f, .82f)
    val contentAlpha get() = 1f - phase(.08f, .67f)
    val heightScale get() = 1f + .35f * phase(.28f, 1f)

    fun primary(atRest: ActivityPlacement, camera: Float, capsuleWidth: Float): ActivityPlacement {
        if (progress == 0f) return atRest
        val pull = merge
        val stretch = 1f + .12f * pull + (-progress * .7f).coerceIn(0f, .05f)
        val tuck = phase(.25f, 1f)
        return atRest.copy(
            center = lerp(atRest.center, camera, pull),
            width = lerp(atRest.width * stretch, capsuleWidth, tuck),
            // The merged silhouette also covers the frame before new placements are applied.
            alpha = lerp(atRest.alpha, 1f, tuck),
        )
    }

    fun secondary(atRest: ActivityPlacement, camera: Float): ActivityPlacement {
        if (progress == 0f) return atRest
        return atRest.copy(
            center = lerp(atRest.center, camera, progress.coerceIn(-.045f, 1f)),
            alpha = atRest.alpha * (1f - phase(.50f, .86f)),
        )
    }

    private fun phase(start: Float, end: Float): Float {
        val fraction = ((progress - start) / (end - start)).coerceIn(0f, 1f)
        return fraction * fraction * (3f - 2f * fraction)
    }
}
