package com.island.dynamicisland.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActivityCategoryTest {
    private fun classify(title: String, text: String = "", pkg: String = "", category: String? = null,
                         critical: String = "", fgs: Boolean = true, chronometer: Boolean = false,
                         countDown: Boolean = false, progress: Boolean = false, sub: String = "",
                         app: String = "", customCountdown: Boolean = false) =
        classifyOngoingActivity(OngoingNotificationSignals(packageName = pkg, category = category, title = title,
            text = text, subText = sub, criticalText = critical, appName = app, foregroundService = fgs,
            chronometer = chronometer, chronometerCountDown = countDown, hasProgress = progress,
            customCountdown = customCountdown))

    @Test fun rideShareTripsAreRecognizedFromContent() {
        assertEquals(ActivityCategory.RIDE, classify("Alex is 4 min away", "Gray Toyota Camry · 7ABC123"))
        assertEquals(ActivityCategory.RIDE, classify("Your driver is arriving", "Meet at the north entrance", pkg = "me.lyft.android"))
        assertEquals(ActivityCategory.RIDE, classify("On your way", "Arrive by 6:42 PM", pkg = "com.ubercab"))
        assertEquals(ActivityCategory.RIDE, classify("Heading to 500 Market St", "Your trip · arrives in 12 min"))
    }

    @Test fun foodAndGroceryOrdersAreDeliveries() {
        assertEquals(ActivityCategory.DELIVERY, classify("Your order is being prepared", "Arriving 7:05–7:15 PM", pkg = "com.dd.doordash"))
        assertEquals(ActivityCategory.DELIVERY, classify("Dasher is on the way", "Estimated arrival 12 min"))
        assertEquals(ActivityCategory.DELIVERY, classify("Picking up your order", "Your driver is at Chipotle", pkg = "com.ubercab.eats"))
        assertEquals(ActivityCategory.DELIVERY, classify("Maria is shopping", "Your groceries · 14 of 22 items", pkg = "com.instacart.client"))
        assertEquals(ActivityCategory.DELIVERY, classify("Order confirmed", "Grubhub · ETA 35 min"))
    }

    @Test fun marketingAndDriverShiftsAreNotTrips() {
        assertNull(classify("Hungry? 40% off your next order", "Get food delivered in 20 minutes", pkg = "com.dd.doordash"))
        assertNull(classify("You're online", "Finding trips near you", pkg = "com.ubercab.driver"))
        assertNull(classify("Uber is running in the background", "Tap to learn more", pkg = "com.ubercab"))
    }

    @Test fun navigationFromCategoryOrManeuverAndDistance() {
        assertEquals(ActivityCategory.NAVIGATION, classify("Head north", category = "navigation"))
        assertEquals(ActivityCategory.NAVIGATION, classify("Turn left onto Pine St", "800 ft · 12 min · 6:42 PM", pkg = "com.waze"))
        // A maneuver without a distance is a settings tip, not guidance.
        assertNull(classify("Keep right for the best route", "Waze is running", pkg = "com.waze"))
    }

    @Test fun flightsNeedAFlightSubjectAndAConcreteValue() {
        assertEquals(ActivityCategory.FLIGHT, classify("UA 1234 to SFO", "Boarding at 5:55 PM · Gate B12", pkg = "com.united.mobile.android"))
        assertEquals(ActivityCategory.FLIGHT, classify("Flight DL 88 is on time", "Departs 9:20 AM from Terminal 4"))
        assertNull(classify("Boarding school newsletter", "Read more"))
    }

    @Test fun countdownChronometersAndTimersAreTimers() {
        assertEquals(ActivityCategory.TIMER, classify("Timer", chronometer = true, countDown = true))
        assertEquals(ActivityCategory.TIMER, classify("", customCountdown = true, pkg = "com.google.android.deskclock"))
        assertEquals(ActivityCategory.TIMER, classify("Timer", "04:59", pkg = "com.sec.android.app.clockpackage"))
        assertNull(classify("Timer expired", "Dismiss"))
    }

    @Test fun workoutsNeedARunningSessionNotADailyCounter() {
        assertEquals(ActivityCategory.WORKOUT, classify("Morning Run", "2.31 km · 5'42\"/km", pkg = "com.strava", chronometer = true))
        assertEquals(ActivityCategory.WORKOUT, classify("Outdoor walk", "1.2 mi · 22:15 · 112 bpm"))
        assertEquals(ActivityCategory.WORKOUT, classify("Cycling", category = "workout"))
        assertNull(classify("4,321 steps", "Goal 6,000 · 2.8 km today", pkg = "com.sec.android.app.shealth"))
    }

    @Test fun voiceRecordingsWithAClockAreRecordings() {
        assertEquals(ActivityCategory.RECORDING, classify("Recording", "00:42", pkg = "com.sec.android.app.voicenote"))
        assertEquals(ActivityCategory.RECORDING, classify("Recorder", "Recording…", chronometer = true))
        assertNull(classify("Recording saved", "Interview 3 · 12:04"))
        // Screen recording belongs to the dedicated screen capture presentation.
        assertNull(classify("Screen recording", "00:12"))
    }

    @Test fun vpnNeedsAConnectedState() {
        assertEquals(ActivityCategory.VPN, classify("Connected to United States #4821", pkg = "com.nordvpn.android"))
        assertEquals(ActivityCategory.VPN, classify("VPN is on", "Your connection is private", app = "1.1.1.1"))
        assertNull(classify("Disconnected", "Tap to reconnect", pkg = "com.nordvpn.android"))
        assertNull(classify("VPN protection is on", "Monitoring threats", pkg = "com.example.antivirus"))
    }

    @Test fun stickyServiceNotificationsAreNotActivities() {
        listOf(
            "Messenger is running" to "Tap for more information",
            "Syncing is on" to "Your account is up to date",
            "Running in the background" to "Battery optimization is off",
            "Bluetooth scanning" to "Looking for devices",
            "Checking for new messages" to "",
            "Connected" to "Displaying over other apps",
            "Smart Lock is active" to "Unlocked by trusted device",
            "Weather" to "72° · Partly cloudy",
        ).forEach { (title, text) -> assertNull("$title / $text", classify(title, text)) }
    }

    /** The debug showcase posts under this app's package, so its fixtures must classify without hints. */
    @Test fun showcaseFixturesClassifyWithoutPackageHints() {
        assertEquals(ActivityCategory.DELIVERY, classify("Your order is being prepared", "Sam will pick it up soon · Arrives 7:12 PM", progress = true, fgs = false))
        assertEquals(ActivityCategory.DELIVERY, classify("Your Dasher is nearby", "Arriving in 2 min", progress = true, fgs = false))
        assertEquals(ActivityCategory.FLIGHT, classify("UA 1234 to SFO", "Boarding 5:55 PM · Gate C3", sub = "Gate changed · Departs 6:25 PM", fgs = false))
        assertEquals(ActivityCategory.WORKOUT, classify("Morning Run", "2.31 km · 5'42\"/km", chronometer = true))
        assertEquals(ActivityCategory.RECORDING, classify("Recording", "Interview 3", chronometer = true))
        assertEquals(ActivityCategory.NAVIGATION, classify("Slight right onto I-280 S", "0.8 mi · 11 min · 6:42 PM"))
        assertEquals(ActivityCategory.VPN, classify("Connected to United States #4821", "VPN · Your connection is protected"))
        assertEquals(ActivityCategory.RIDE, classify("Alex is 2 min away", "Gray Toyota Camry · 7ABC123", progress = true, fgs = false))
    }

    @Test fun sportsStatLinesAreNotRecordingsOrWorkouts() {
        assertNull(classify("HAWK vs BEAR", "2:15 - 4th · D. Staley 5 REC, 50 YDS"))
        assertNull(classify("NYY 3 - 2 BOS", "Bottom 9th · 2-run homer"))
    }
}
