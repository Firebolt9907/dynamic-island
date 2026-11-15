package com.island.dynamicisland.ui.island

import org.junit.Assert.*
import org.junit.Test

class IslandShadowTest {
    @Test fun reducedBlurKeepsTheFullSizeGaussian() {
        for (density in listOf(2f, 2.625f, 3f, 3.5f)) {
            val full = 32f * density
            val reduced = IslandShadow.reducedRadius(full)
            assertTrue(reduced > 0f && reduced < full / 3f)
            // The reduced layer is scaled up by FACTOR, and with it the Gaussian's sigma.
            assertEquals(IslandShadow.sigmaForRadius(full),
                IslandShadow.sigmaForRadius(reduced) * IslandShadow.FACTOR, .001f)
        }
        assertEquals(0f, IslandShadow.reducedRadius(0f), 0f)
    }

    @Test fun reducedLayerCoversTheFullLayerAndFiltersAboutASixteenth() {
        for (extent in listOf(1, 3, 1080, 1081, 1083, 1344, 2400)) {
            val reduced = IslandShadow.reducedExtent(extent)
            assertTrue(reduced * IslandShadow.FACTOR >= extent)
            assertTrue((reduced - 1) * IslandShadow.FACTOR < extent)
        }
        val pixels = IslandShadow.reducedExtent(1080).toLong() * IslandShadow.reducedExtent(900)
        assertTrue(pixels * 16 <= 1080L * 900 + 16 * (1080 + 900))
    }
}
