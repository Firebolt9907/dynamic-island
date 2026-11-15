package com.island.dynamicisland.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityStepsTest {
    private fun delivery(title: String, text: String = "", status: String = "") =
        activityStepIndex(ActivityCategory.DELIVERY, title, status, text)
    private fun ride(title: String, text: String = "", status: String = "") =
        activityStepIndex(ActivityCategory.RIDE, title, status, text)

    @Test fun deliveryStagesFollowTheOrderLadder() {
        assertEquals(0, delivery("Order confirmed", "Grubhub · ETA 35 min"))
        assertEquals(1, delivery("Your order is being prepared", "Arriving 7:05–7:15 PM"))
        assertEquals(1, delivery("Maria is shopping", "Your groceries · 14 of 22 items"))
        assertEquals(1, delivery("Picking up your order", "Your driver is at Chipotle"))
        assertEquals(2, delivery("Your Dasher is on the way", "Arrives in 9 min"))
        assertEquals(2, delivery("Out for delivery", "Arriving today by 9 PM"))
        assertEquals(3, delivery("Your Dasher is nearby", "Arriving in 2 min"))
        assertEquals(3, delivery("Sam is arriving now"))
        assertEquals(4, delivery("Your order was delivered", "Enjoy!"))
    }

    @Test fun titleOutranksBodyAndHedgesAreIgnored() {
        // A body ETA ("Arriving 7:05") doesn't advance a preparing order.
        assertEquals(1, delivery("Preparing your order", "Arriving soon"))
        // Future/negated phrasing is not an observation; the body decides instead.
        assertEquals(2, delivery("Your order will be delivered by 7:15", "Out for delivery"))
        assertNull(delivery("Your order has not been picked up yet"))
        assertNull(delivery("Thanks for ordering", "We'll keep you posted"))
    }

    @Test fun localizedDeliveryStages() {
        assertEquals(2, delivery("Tu pedido está en camino"))
        assertEquals(1, delivery("Votre commande est en préparation"))
        assertEquals(4, delivery("Deine Bestellung wurde zugestellt"))
        assertEquals(3, delivery("Seu pedido está chegando"))
        assertEquals(2, delivery("आपका ऑर्डर रास्ते में है"))
    }

    @Test fun rideStagesFollowTheTripLadder() {
        assertEquals(0, ride("Finding you a driver"))
        assertEquals(1, ride("Alex is 4 min away", "Gray Toyota Camry · 7ABC123"))
        assertEquals(1, ride("Your driver is arriving", "Meet at the north entrance"))
        assertEquals(1, ride("Alex is heading to you"))
        assertEquals(2, ride("Alex has arrived", "Gray Toyota Camry"))
        assertEquals(2, ride("Your driver is here"))
        assertEquals(3, ride("On your way", "Arrive by 6:42 PM"))
        assertEquals(3, ride("Heading to 500 Market St", "Your trip · arrives in 12 min"))
        assertEquals(4, ride("You've arrived", "Rate your trip"))
        assertEquals(1, ride("Tu conductor está en camino"))
    }

    @Test fun onlyRidesAndDeliveriesHaveSteps() {
        assertNull(activityStepIndex(ActivityCategory.FLIGHT, "Boarding", "", "Gate B12"))
        assertNull(activitySteps(ActivityCategory.TIMER, "Timer", "", "On the way"))
        assertNull(activitySteps(null, "Your order is on the way", "", ""))
    }

    @Test fun textStepsUseTheFixedLadder() {
        val steps = activitySteps(ActivityCategory.DELIVERY, "Your Dasher is on the way", "", "Arrives in 9 min")!!
        assertEquals(5, steps.count)
        assertEquals(2, steps.current)
        assertEquals("On the way", steps.caption)
        assertFalse(steps.finished)
        assertEquals(.6f, steps.fraction, 1e-4f)
        val done = activitySteps(ActivityCategory.DELIVERY, "Delivered", "", "")!!
        assertTrue(done.finished)
        assertEquals(1f, done.fraction, 0f)
        assertNull(activitySteps(ActivityCategory.DELIVERY, "DoorDash", "", "Tap to view"))
    }

    @Test fun progressStylePointsDefineTheSourcesOwnStages() {
        // Three points partition four stages; progress past two of them is the third stage.
        val steps = activitySteps(ActivityCategory.DELIVERY, "Your order is on the way", "", "", progress = .6f,
            pointFractions = listOf(.25f, .5f, .75f))!!
        assertEquals(4, steps.count)
        assertEquals(2, steps.current)
        // Counts disagree with the five-stage ladder, so stages stay unlabeled but the text captions them.
        assertTrue(steps.labels.isEmpty())
        assertEquals("On the way", steps.caption)
        // A point exactly reached counts; endpoints are not stages.
        val exact = activitySteps(ActivityCategory.RIDE, "", "", "", progress = .5f, pointFractions = listOf(0f, .5f, 1f))!!
        assertEquals(2, exact.count)
        assertEquals(1, exact.current)
        assertNull(exact.caption)
        val labeled = activitySteps(ActivityCategory.RIDE, "", "", "", progress = 1f, pointFractions = listOf(.2f, .4f, .6f, .8f))!!
        assertEquals(rideSteps, labeled.labels)
        assertTrue(labeled.finished)
        assertEquals("Arrived", labeled.caption)
    }

    @Test fun stageChangesReopenButEtaChangesWithinAStageDoNot() {
        fun update(title: String, text: String, status: String = "") = LiveUpdate("order", "DoorDash", title, text, "",
            status, null, null, false, null, emptyList(), category = ActivityCategory.DELIVERY)
        val tracker = SignificantLiveUpdateTracker()
        assertEquals("order", tracker.changedActivity(listOf(update("Your Dasher is on the way", "Arrives in 9 min"))))
        assertNull(tracker.changedActivity(listOf(update("Your Dasher is on the way", "Arrives in 7 min"))))
        // Rewording within the same stage stays quiet.
        assertNull(tracker.changedActivity(listOf(update("Sam is heading your way", "Arrives in 6 min"))))
        assertEquals("order", tracker.changedActivity(listOf(update("Your Dasher is nearby", "Arriving in 2 min"))))
        assertEquals("order", tracker.changedActivity(listOf(update("Your order was delivered", ""))))
    }
}
