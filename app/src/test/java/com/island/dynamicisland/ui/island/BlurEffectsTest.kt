package com.island.dynamicisland.ui.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BlurEffectsTest {
    @Test fun quantizationStaysWithinAnEighthOfAPixel() {
        var radius = 0f
        while (radius < 40f) {
            assertTrue(abs(BlurEffects.quantize(radius) - radius) <= .125f + 1e-4f)
            radius += .037f
        }
        assertEquals(0f, BlurEffects.quantize(-3f), 0f)
        assertEquals(0f, BlurEffects.quantize(Float.NaN), 0f)
    }

    @Test fun nearlyEqualRadiiShareOneEffectAndTinyRadiiDisableBlur() {
        assertNull(BlurEffects.decal(0f))
        assertNull(BlurEffects.decal(.1f))
        assertSame(BlurEffects.decal(6.01f), BlurEffects.decal(6.04f))
    }
}
