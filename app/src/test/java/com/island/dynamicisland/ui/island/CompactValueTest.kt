package com.island.dynamicisland.ui.island

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactValueTest {
    @Test fun shortValuesAreUntouchedAndLongOnesEllipsize() {
        assertEquals("6:42 PM", compactValue("6:42 PM"))
        assertEquals("2.31 km", compactValue(" 2.31 km "))
        assertEquals("Arriving", compactValue("Arriving"))
        assertEquals("Picking …".replace(" …", "…"), compactValue("Picking up order"))
        assertEquals(9, compactValue("Connected to Chicago").length)
    }
}
