package com.island.dynamicisland.ui.island

internal object CompactIslandGeometry {
    /** Keep equal outer insets and a centered pill; shrink until the tighter side reaches the cutout. */
    fun width(
        height: Float,
        cameraRadius: Float,
        cameraOffset: Float,
        indicatorWidth: Float,
        grouped: Boolean = false,
        leadingWidth: Float = height * .6f,
    ): Float {
        val padding = height * .2f
        if (grouped) return maxOf(height,
            cameraRadius * 2f + leadingWidth + 6f + indicatorWidth + padding)
        return maxOf(height, 2f * maxOf(padding + leadingWidth + cameraRadius - cameraOffset,
            padding + indicatorWidth + cameraRadius + cameraOffset))
    }

    fun centerFromCameraLeft(width: Float, cameraRadius: Float, cameraOffset: Float): Float =
        cameraOffset - cameraRadius + width / 2f
}

/** Put spare room on the camera side of a grouped pill, never between its teams. */
internal fun sportsCameraSideSpace(width: Float, edge: Float, teamsWidth: Float, expansion: Float): Float =
    (width - 2f * edge - teamsWidth - 6f).coerceAtLeast(0f) * (1f - expansion.coerceIn(0f, 1f))

/** Preserve standard score typography and the same outer inset as other compact pills. */
internal fun compactSportsScoresWidth(height: Float, firstWidth: Float, secondWidth: Float): Float =
    maxOf(height, height * .64f + firstWidth + 6f + secondWidth)


/**
 * A sports score grows from compact to expanded type. At rest it is typeset at its own size;
 * while it moves it stays typeset at the expanded size and is scaled, so frames never re-measure.
 */
internal object SportsScoreType {
    const val COMPACT_SP = 13f
    const val EXPANDED_SP = 30f

    /** The size a score is typeset at: the compact size at compact rest, else the expanded one. */
    fun baseSp(moving: Boolean): Float = if (moving) EXPANDED_SP else COMPACT_SP

    /** Visual score size at [expansion]. */
    fun sizeSp(expansion: Float): Float =
        COMPACT_SP + (EXPANDED_SP - COMPACT_SP) * expansion.coerceIn(0f, 1f)

    /** Scale applied to text typeset at [baseSp] so it renders at [sizeSp]. */
    fun scale(expansion: Float, baseSp: Float): Float = sizeSp(expansion) / baseSp
}
