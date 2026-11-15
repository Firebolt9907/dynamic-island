package com.island.dynamicisland.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerDurationTest {
    private fun stated(vararg texts: String) = statedTimerDurationMs(texts.toList())

    @Test fun clockTimerNamesStateTheirLength() {
        assertEquals(5 * 60_000L, stated("5 min timer"))
        assertEquals(5 * 60_000L, stated("5m timer"))
        assertEquals(10 * 60_000L, stated("Timer", "10 minute timer"))
        assertEquals(90 * 60_000L, stated("1h 30m timer"))
        assertEquals(90_000L, stated("90 sec timer"))
        assertEquals(3_723_000L, stated("1 hr 2 min 3 sec timer"))
    }

    @Test fun localizedTimerNames() {
        assertEquals(10 * 60_000L, stated("Temporizador de 10 min"))
        assertEquals(15 * 60_000L, stated("Minuteur 15 minutes"))
        assertEquals(2 * 3_600_000L, stated("Timer 2 Std."))
        assertEquals(3 * 60_000L, stated("3 मिनट टाइमर"))
    }

    @Test fun remainingTimeEtasAndClocksAreNotTotals() {
        assertNull(stated("Timer · 5 min left"))
        assertNull(stated("Timer", "04:59"))
        assertNull(stated("+1:00"))
        // A duration without a timer word is an ETA, not a timer length.
        assertNull(stated("Arrives in 12 min"))
        assertNull(stated("2 timers"))
        assertNull(stated("Temporizador · 3 minutos restantes"))
    }

    @Test fun totalNeverShrinksBelowWhatRemains() {
        // Stated length wins over a shorter remaining time.
        assertEquals(300_000L, countdownTotalMs(300_000L, null, 240_000L))
        // First sight without a stated length starts full.
        assertEquals(240_000L, countdownTotalMs(null, null, 240_000L))
        // Later posts keep the remembered total as the timer runs down.
        assertEquals(240_000L, countdownTotalMs(null, 240_000L, 120_000L))
        // Added time (+1:00) grows the total rather than overflowing the ring.
        assertEquals(330_000L, countdownTotalMs(300_000L, 300_000L, 330_000L))
        assertEquals(330_000L, countdownTotalMs(300_000L, 330_000L, 320_000L))
        assertNull(countdownTotalMs(null, null, 0L))
    }

    @Test fun remainingFractionEmptiesLikeAnIosTimer() {
        val timer = Countdown(deadlineElapsedMs = 400_000L, totalMs = 300_000L)
        assertEquals(1f, timer.remainingFractionAt(100_000L)!!, 1e-4f)
        assertEquals(.5f, timer.remainingFractionAt(250_000L)!!, 1e-4f)
        assertEquals(0f, timer.remainingFractionAt(500_000L)!!, 0f)
        assertEquals(.2f, Countdown(0L, pausedRemainingMs = 60_000L, totalMs = 300_000L).remainingFractionAt(9_999_999L)!!, 1e-4f)
        assertNull(Countdown(400_000L).remainingFractionAt(0L))
    }

    @Test fun timerMentionsGateClocksCustomCountdownInAnyLanguage() {
        listOf("Timer", "5 min timer", "Temporizador", "Minuteur", "टाइमर").forEach { assertEquals(it, true, mentionsTimer(it)) }
        listOf("Timeline", "Stopwatch", null, "Countdown to launch").forEach { assertEquals(it, false, mentionsTimer(it)) }
    }

    @Test fun compactStatusDurationsAreLocalizedToo() {
        assertEquals("12 min", compactLiveStatus("", null, "Llega en 12 minutos", ""))
        assertEquals("9 min", compactLiveStatus("", null, "Ankunft in 9 Min.", ""))
    }
}
