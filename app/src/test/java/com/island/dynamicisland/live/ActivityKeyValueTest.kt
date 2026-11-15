package com.island.dynamicisland.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActivityKeyValueTest {
    private fun key(category: ActivityCategory?, title: String, text: String = "", details: String = "", status: String = "") =
        activityKeyValue(category, title, text, details, status)

    @Test fun ridesAndDeliveriesPreferShortEtas() {
        assertEquals(ActivityKeyValue("4 min", "ETA"), key(ActivityCategory.RIDE, "Alex is 4 minutes away", "Gray Camry"))
        assertEquals(ActivityKeyValue("6:42 PM", "Arrives"), key(ActivityCategory.RIDE, "On your way", "Arrive by 6:42 pm"))
        assertEquals(ActivityKeyValue("1h 20m", "ETA"), key(ActivityCategory.DELIVERY, "On the way", "Arrives in 1 hr 20 min"))
        // The app's own short critical text is authoritative.
        assertEquals(ActivityKeyValue("2 min", "ETA"), key(ActivityCategory.RIDE, "Alex is 4 min away", status = "2 min"))
        assertEquals(ActivityKeyValue("Arriving"), key(ActivityCategory.DELIVERY, "Your order", status = "Arriving"))
    }

    @Test fun flightsPreferTheGateThenBoardingTime() {
        assertEquals(ActivityKeyValue("B12", "Gate"), key(ActivityCategory.FLIGHT, "UA 1234 to SFO", "Boarding 5:55 PM · Gate b12"))
        assertEquals(ActivityKeyValue("5:55 PM", "Boards"), key(ActivityCategory.FLIGHT, "UA 1234 to SFO", "Boarding at 5:55 PM"))
        assertEquals(ActivityKeyValue("9:20 AM", "Departs"), key(ActivityCategory.FLIGHT, "DL 88", "Departs 9:20 AM"))
    }

    @Test fun workoutsShowDistanceAndPace() {
        assertEquals(ActivityKeyValue("2.31 km", "Distance"), key(ActivityCategory.WORKOUT, "Morning Run", "2.31 km · 12:03"))
        assertEquals(ActivityKeyValue("1.2 mi", "Distance"), key(ActivityCategory.WORKOUT, "Walk", "1.2 miles"))
        assertEquals(ActivityKeyValue("5'42\"/km", "Pace"), activitySecondaryValue(ActivityCategory.WORKOUT, "Run", "2.31 km · 5'42\"/km", ""))
        assertEquals(ActivityKeyValue("8:15/mi", "Pace"), activitySecondaryValue(ActivityCategory.WORKOUT, "Run", "Pace 8:15 /mi", ""))
    }

    @Test fun textClocksAndAmbientStatus() {
        assertEquals(ActivityKeyValue("04:59"), key(ActivityCategory.TIMER, "Timer", "04:59"))
        assertEquals(ActivityKeyValue("1:02:03"), key(ActivityCategory.RECORDING, "Recording", "1:02:03"))
        assertEquals(ActivityKeyValue("On"), key(ActivityCategory.VPN, "Connected to Chicago", "Since 9:00"))
        assertEquals(ActivityKeyValue("Arrival 6:42 PM".substringAfter(' '), "Arrival"),
            activitySecondaryValue(ActivityCategory.NAVIGATION, "Turn left", "12 min · 6:42 PM", ""))
    }

    @Test fun uncategorizedActivitiesUseTheExistingCompactStatus() {
        assertNull(key(null, "Sync task", "Connected"))
    }

    @Test fun durationsDoNotMisreadPastTimesOrMeters() {
        assertEquals("5 min", shortDuration("Arrives in 5 minutes"))
        assertNull(shortDuration("Updated 5 minutes ago"))
        assertNull(shortDuration("In 500 m turn right"))
    }

    @Test fun maneuversPreferSpecificPhrases() {
        assertEquals(NavigationManeuver.SLIGHT_RIGHT, navigationManeuver("Slight right onto I-280 S"))
        assertEquals(NavigationManeuver.RIGHT, navigationManeuver("Turn right onto Market St"))
        assertEquals(NavigationManeuver.LEFT, navigationManeuver("Turn left at the 2nd light"))
        assertEquals(NavigationManeuver.U_TURN, navigationManeuver("Make a U-turn"))
        assertEquals(NavigationManeuver.ROUNDABOUT, navigationManeuver("At the roundabout, take the 2nd exit"))
        assertEquals(NavigationManeuver.EXIT, navigationManeuver("Take exit 23 toward Palo Alto"))
        assertEquals(NavigationManeuver.ARRIVE, navigationManeuver("Your destination is on the right"))
        assertEquals(NavigationManeuver.STRAIGHT, navigationManeuver("Continue on Main St"))
        assertNull(navigationManeuver("Rerouting…"))
    }

    @Test fun housekeepingActionsYieldToTaskControls() {
        assertEquals(listOf(1, 2), primaryActionIndices(listOf("Dismiss", "Contact", "Share status")))
        assertEquals(listOf(0, 1), primaryActionIndices(listOf("Pause", "+1:00", "Reset")))
        assertEquals(listOf(0), primaryActionIndices(listOf("Settings")))
        assertEquals(listOf(0, 2), primaryActionIndices(listOf("Stop", "Settings", "Pause")))
    }
}

class CategorySignificanceTest {
    private fun activity(title: String, text: String = "", category: ActivityCategory? = null) = LiveUpdate(
        "task", "App", title, text, "", "", null, null, false, null, emptyList(), category = category)

    @Test fun workoutTelemetryDoesNotReopenButPausingDoes() {
        val tracker = SignificantLiveUpdateTracker()
        tracker.changedActivity(listOf(activity("Morning Run", "2.31 km · 5'42\"/km", ActivityCategory.WORKOUT)))
        assertNull(tracker.changedActivity(listOf(activity("Morning Run", "2.40 km · 5'38\"/km", ActivityCategory.WORKOUT))))
        assertEquals("task", tracker.changedActivity(listOf(activity("Run paused", "2.40 km", ActivityCategory.WORKOUT))))
    }

    @Test fun vpnServerLoadAndTimerTicksStayQuiet() {
        val tracker = SignificantLiveUpdateTracker()
        tracker.changedActivity(listOf(activity("Connected to US #4821", "Load 31%", ActivityCategory.VPN)))
        assertNull(tracker.changedActivity(listOf(activity("Connected to US #4822", "Load 44%", ActivityCategory.VPN))))
        val timer = activity("Timer", "04:59", ActivityCategory.TIMER).copy(countdown = Countdown(10_000L))
        val other = SignificantLiveUpdateTracker()
        other.changedActivity(listOf(timer))
        assertNull(other.changedActivity(listOf(timer.copy(text = "04:58"))))
        assertEquals("task", other.changedActivity(listOf(timer.copy(countdown = Countdown(0L, 5_000L)))))
    }

    @Test fun gateChangesReopenFlights() {
        val tracker = SignificantLiveUpdateTracker()
        tracker.changedActivity(listOf(activity("UA 1234 to SFO", "Gate B12 · Boards 5:55 PM", ActivityCategory.FLIGHT)))
        assertNull(tracker.changedActivity(listOf(activity("UA 1234 to SFO", "Gate B12 · Boards 5:55 PM", ActivityCategory.FLIGHT))))
        assertEquals("task", tracker.changedActivity(listOf(activity("UA 1234 to SFO", "Gate C3 · Boards 5:55 PM", ActivityCategory.FLIGHT))))
    }
}

class CustomCountdownTest {
    @Test fun pauseStateComesFromTheSourceControls() {
        assertEquals(false, countdownPausedByActions(listOf("Pause", "+1:00")))
        assertEquals(true, countdownPausedByActions(listOf("Resume", "Reset")))
        assertEquals(true, countdownPausedByActions(listOf("Start", "Delete")))
        assertEquals(false, countdownPausedByActions(emptyList()))
    }

    @Test fun pausedCountdownKeepsItsPostedRemainingTime() {
        assertEquals(Countdown(50_000L), customCountdownClock(50_000L, 20_000L, paused = false))
        val paused = customCountdownClock(50_000L, 20_000L, paused = true)
        assertEquals(30_000L, paused.remainingAt(999_999L))
    }
}

class CategoryOrderingTest {
    @org.junit.After fun cleanup() = LiveUpdateRepository.clear()
    private fun update(key: String, category: ActivityCategory? = null) = LiveUpdate(
        key, "App", key, "", "", "", null, null, false, null, emptyList(), category = category)

    @Test fun awaitedActivitiesLeadAndAmbientStatusTrails() {
        LiveUpdateRepository.put("vpn", update("vpn", ActivityCategory.VPN))
        LiveUpdateRepository.put("watch", update("watch").copy(stopwatch = Stopwatch(1000L)))
        LiveUpdateRepository.put("generic", update("generic"))
        LiveUpdateRepository.put("workout", update("workout", ActivityCategory.WORKOUT).copy(stopwatch = Stopwatch(1000L)))
        LiveUpdateRepository.put("ride", update("ride", ActivityCategory.RIDE))
        LiveUpdateRepository.put("nav", update("nav", ActivityCategory.NAVIGATION).copy(isNavigation = true))
        assertEquals(listOf("nav", "ride", "workout", "generic", "watch", "vpn"),
            LiveUpdateRepository.activities.value.map { it.key })
    }
}
