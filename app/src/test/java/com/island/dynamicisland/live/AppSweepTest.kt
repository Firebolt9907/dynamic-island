package com.island.dynamicisland.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fixtures shaped like specific apps' ongoing notifications (title, text, flags, actions),
 * covering both what should become a Live Activity and what must stay out.
 */
class AppSweepTest {
    private fun classify(pkg: String, title: String, text: String = "", category: String? = null, fgs: Boolean = true,
                         chronometer: Boolean = false, progress: Boolean = false, critical: String = "",
                         actions: List<String> = emptyList()) =
        classifyOngoingActivity(OngoingNotificationSignals(packageName = pkg, category = category, title = title, text = text,
            criticalText = critical, foregroundService = fgs, chronometer = chronometer, hasProgress = progress, actions = actions))

    private fun eligible(ongoing: Boolean = true, summary: Boolean = false, media: Boolean = false, autoCancel: Boolean = false) =
        isLiveActivityNotification(ongoing = ongoing, groupSummary = summary, mediaSession = media, autoCancel = autoCancel)

    @Test fun googleMapsWalkingAndTransitDirections() {
        val maps = "com.google.android.apps.maps"
        assertEquals(ActivityCategory.NAVIGATION, classify(maps, "Head north on Pine St", "200 ft · 4 min · 6:42 PM", category = "navigation"))
        assertEquals(NavigationManeuver.STRAIGHT, navigationManeuver("Head north on Pine St"))
        // Transit steps have no turn distance; the wait or ride time is the trailing value.
        assertEquals(ActivityCategory.NAVIGATION, classify(maps, "Board 38 Geary toward Ocean Beach", "Departs in 4 min", category = "navigation"))
        assertEquals(ActivityKeyValue("4 min"), activityKeyValue(ActivityCategory.NAVIGATION,
            "Board 38 Geary toward Ocean Beach", "Departs in 4 min", "", ""))
        assertNull(navigationManeuver("Board 38 Geary toward Ocean Beach"))
        // A distance still wins for turn-by-turn steps.
        assertEquals(ActivityKeyValue("200 ft"), activityKeyValue(ActivityCategory.NAVIGATION,
            "Head north on Pine St", "200 ft · 4 min · 6:42 PM", "", ""))
    }

    @Test fun uberEatsGroupedOrderChildIsADeliveryAndItsSummaryIsNot() {
        assertFalse(eligible(summary = true))
        assertTrue(eligible())
        val child = classify("com.ubercab.eats", "Preparing your order", "Arriving at 7:40 PM")
        assertEquals(ActivityCategory.DELIVERY, child)
        assertEquals(1, activityStepIndex(child, "Preparing your order", "", "Arriving at 7:40 PM"))
        assertEquals(ActivityCategory.DELIVERY, classify("com.ubercab.eats", "Courier is heading your way", "Arriving in 8 min"))
    }

    @Test fun amazonOutForDeliveryIsNotOngoingSoStaysOut() {
        // Amazon posts tracking as ordinary, dismissible notifications.
        assertFalse(eligible(ongoing = false))
        assertFalse(eligible(ongoing = false, autoCancel = true))
        // If a shipper does make it ongoing, the text is a delivery on its way.
        val shipped = classify("com.amazon.mShop.android.shopping", "Out for delivery", "Your package arrives today by 9 PM", fgs = false)
        assertEquals(ActivityCategory.DELIVERY, shipped)
        assertEquals(2, activityStepIndex(shipped, "Out for delivery", "", ""))
    }

    @Test fun mediaPlayersAreExcluded() {
        // Spotify and YouTube attach a media session; music has its own presentation.
        assertFalse(eligible(media = true))
        assertNull(classify("com.spotify.music", "Blinding Lights", "The Weeknd"))
        assertNull(classify("com.google.android.youtube", "Lo-fi beats to study to", "Lofi Girl · 1:02:13"))
    }

    @Test fun androidAutoProjectionIsAmbientServiceStatus() {
        val auto = "com.google.android.projection.gearhead"
        assertNull(classify(auto, "Android Auto is running", "Tap to exit"))
        assertNull(classify(auto, "Connected to your car", "Android Auto"))
        assertNull(classify(auto, "Android Auto", "Connected to Pixel's car · 12:30"))
    }

    @Test fun voiceRecorders() {
        assertEquals(ActivityCategory.RECORDING, classify("com.google.android.apps.recorder", "Recording", "00:15", chronometer = true))
        assertEquals(ActivityCategory.RECORDING, classify("com.google.android.apps.recorder", "Recording paused", "Recorder"))
        assertNull(classify("com.google.android.apps.recorder", "Recording saved", "Tap to view transcript"))
        assertEquals(ActivityCategory.RECORDING, classify("com.sec.android.app.voicenote", "Voice Recorder", "Recording 00:00:15"))
        assertEquals(ActivityCategory.RECORDING, classify("com.sec.android.app.voicenote", "Voice 004", "Recording", chronometer = true))
    }

    @Test fun pixelScreenRecordingUsesTheDedicatedCapturePresentation() {
        assertTrue(isScreenCaptureNotification("com.android.systemui", "screen_record", listOf("Screen recording", "00:08")))
        // The generic classifier leaves screen capture to the dedicated path.
        assertNull(classify("com.android.systemui", "Screen recording", "00:08", chronometer = true))
    }

    @Test fun conferencingAppsRouteToCallHandling() {
        fun call(texts: List<String>, labels: List<String>, fgs: Boolean = true, categoryCall: Boolean = false) =
            isOngoingCallNotification(ongoing = true, foregroundService = fgs, categoryCall = categoryCall,
                texts = texts, actions = labels.map { callControl(it) })
        // Meet and WhatsApp publish CallStyle.
        assertTrue(isOngoingCallNotification(callType = 2, ongoing = true))
        // Discord voice channels.
        assertTrue(call(listOf("Voice Connected", "Study Room 2"), listOf("Disconnect", "Mute", "Deafen")))
        // Zoom: a meeting in progress with a Leave control.
        assertTrue(call(listOf("Zoom", "Meeting in progress"), listOf("Leave")))
        assertTrue(call(listOf("Zoom Meeting", "Tap to return to meeting"), listOf("Leave meeting")))
        assertEquals(CallControlKind.END, callControl("Leave").kind)
        // Teams-style "in a meeting" with mute and hang-up controls.
        assertTrue(call(listOf("Weekly sync", "In a meeting"), listOf("Mute", "Hang up")))
        // A Leave control without call evidence is not a call (e.g. a group or download).
        assertFalse(call(listOf("Book club", "3 new posts"), listOf("Leave")))
        assertFalse(call(listOf("Zoom", "Meeting in progress"), listOf("Leave"), fgs = false))
        // Scheduled meetings aren't ongoing calls.
        assertFalse(call(listOf("Zoom", "Meeting starts in 5 min"), listOf("Join")))
    }

    /** Round-2 showcase fixtures post under this app's package, so they must qualify without hints. */
    @Test fun showcaseStepAndTimerFixturesClassifyWithoutPackageHints() {
        listOf(
            Triple("Order confirmed", "Sent to Tacos El Gordo · Arrives 7:40 PM", 0),
            Triple("Preparing your order", "Arrives 7:40 PM", 1),
            Triple("Courier is heading your way", "Arriving in 8 min", 2),
            Triple("Your courier is nearby", "Arriving in 2 min", 3),
            Triple("Your order is on the way", "Arrives 7:12 PM", 2),
            Triple("Your Dasher is nearby", "Arrives 7:12 PM", 3),
        ).forEach { (title, text, step) ->
            val category = classify("", title, text, fgs = false)
            assertEquals(title, ActivityCategory.DELIVERY, category)
            assertEquals(title, step, activityStepIndex(category, title, "", text))
        }
        assertEquals(60_000L, statedTimerDurationMs(listOf("1 min timer")))
    }
}
