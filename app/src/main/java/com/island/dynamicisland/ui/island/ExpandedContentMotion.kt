package com.island.dynamicisland.ui.island

/** Independent reveal windows for title, artist, timeline, and transport controls, and lyrics. */
internal object ExpandedContentMotion {
    private val starts = floatArrayOf(0.08f, 0.10f, 0.14f, 0.18f, 0.24f)
    private val ends = floatArrayOf(0.78f, 0.80f, 0.86f, 0.90f, 0.96f)

    /*
     * Expanded island rows: the silhouette clearly leads. The expansion spring (response 0.42 s,
     * damping 0.8) passes 0.45 at about 0.09 s and 0.66 at about 0.13 s of a ~0.3 s morph, so the
     * first row starts ~35% into the morph and the last one ~45%, as on iOS. Ends stay below or
     * at 1 so every row is sharp and opaque when the spring first reaches full size.
     */
    private val rowStarts = floatArrayOf(0.45f, 0.50f, 0.55f, 0.60f, 0.66f)
    private val rowEnds = floatArrayOf(0.92f, 0.94f, 0.96f, 0.985f, 1f)
    /** A row starts this soft and this small, then sharpens and grows to rest with its reveal. */
    const val ROW_BLUR_DP = 8f
    const val ROW_SCALE = .94f

    /** Opacity of expanded-island row [order]; 0 at compact, exactly 1 from full size on. */
    fun rowReveal(expansion: Float, order: Int): Float {
        if (expansion.isNaN()) return 0f
        val index = order.coerceIn(rowStarts.indices)
        val t = ((expansion - rowStarts[index]) / (rowEnds[index] - rowStarts[index])).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Blur of a row at [reveal]; reaches 0 exactly as the row becomes fully opaque. */
    fun rowBlurDp(reveal: Float): Float = ROW_BLUR_DP * (1f - reveal.coerceIn(0f, 1f))

    /** Scale of a row at [reveal], about its top center so it grows away from the camera. */
    fun rowScale(reveal: Float): Float = ROW_SCALE + (1f - ROW_SCALE) * reveal.coerceIn(0f, 1f)

    fun blurRadiusDp(expansion: Float): Float {
        val p = expansion.coerceIn(0f, 1f)
        val delayed = p * p
        return 12f * (1f - delayed * delayed * (3f - 2f * delayed))
    }

    fun translationYDp(expansion: Float, centerY: Float, elementHeight: Float,
                       compactHeight: Float, topInset: Float = 12f): Float {
        val travel = (compactHeight / 2f - centerY) * (1f - IslandGrowth.heightFraction(expansion))
        // Each element travels independently; stop its upper edge inside the content envelope.
        return maxOf(travel, topInset - centerY + elementHeight / 2f).coerceAtMost(0f)
    }

    /** Conservative lower edge after independent row travel, including the outer padding. */
    fun envelopeHeight(expansion: Float, fullHeight: Float, maxRowHeight: Float, compactHeight: Float): Float {
        val growth = IslandGrowth.heightFraction(expansion)
        val row = maxRowHeight.coerceAtMost((fullHeight - 24f).coerceAtLeast(0f))
        val bottom = (fullHeight - 12f) * growth +
            (compactHeight / 2f + row / 2f) * (1f - growth)
        return maxOf(bottom, 12f + row) + 12f
    }

    /** Duration of the expanded content's own exit on collapse (iOS ~0.15 s). */
    const val exitDurationMs = 150
    private const val EXIT_SCALE = .94f

    /** Outgoing content shrinks slightly toward the camera as it fades. */
    fun exitScale(presence: Float): Float = EXIT_SCALE + (1f - EXIT_SCALE) * presence.coerceIn(0f, 1f)

    /** Keeps a layer scaled about its top-left horizontally centered, i.e. anchored top-center. */
    fun exitTranslationX(scaledWidth: Float, presence: Float): Float =
        scaledWidth * (1f - exitScale(presence)) / 2f

    /** The earlier, wider windows, still used by the Bluetooth banner's own silhouette. */
    fun fraction(expansion: Float, order: Int): Float {
        val index = order.coerceIn(starts.indices)
        val t = ((expansion - starts[index]) / (ends[index] - starts[index])).coerceIn(0f, 1f)
        // Smooth velocity at both ends; collapse follows the same path in reverse.
        return t * t * (3f - 2f * t)
    }
}
