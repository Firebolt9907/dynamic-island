package com.island.dynamicisland.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalizedActivityTest {
    private fun classify(title: String, text: String = "", pkg: String = "", fgs: Boolean = true,
                         chronometer: Boolean = false, progress: Boolean = false) =
        classifyOngoingActivity(OngoingNotificationSignals(packageName = pkg, title = title, text = text,
            foregroundService = fgs, chronometer = chronometer, hasProgress = progress))

    @Test fun deliveriesInSupportedLanguages() {
        assertEquals(ActivityCategory.DELIVERY, classify("Tu pedido está en camino", "Llega en 12 minutos"))
        assertEquals(ActivityCategory.DELIVERY, classify("Votre commande est en préparation", "Arrivée vers 19:40"))
        assertEquals(ActivityCategory.DELIVERY, classify("Deine Bestellung ist unterwegs", "Ankunft in 9 Min."))
        assertEquals(ActivityCategory.DELIVERY, classify("Seu pedido está a caminho", "Chega em 15 min"))
        assertEquals(ActivityCategory.DELIVERY, classify("आपका ऑर्डर रास्ते में है", "10 मिनट में पहुँचेगा"))
        // A courier is a delivery, never a ride.
        assertEquals(ActivityCategory.DELIVERY, classify("Tu repartidor está llegando", "2 min"))
    }

    @Test fun ridesInSupportedLanguages() {
        assertEquals(ActivityCategory.RIDE, classify("Tu conductor está llegando", "Toyota Corolla gris · ABC123"))
        assertEquals(ActivityCategory.RIDE, classify("Ihr Fahrer ist unterwegs", "In 4 Min. da"))
        assertEquals(ActivityCategory.RIDE, classify("Seu motorista chegou", "Honda Civic prata"))
        assertEquals(ActivityCategory.RIDE, classify("आपका ड्राइवर पहुँच रहा है", "3 मिनट"))
    }

    @Test fun localizedWordsStillNeedASubjectAndLiveValue() {
        // A translated stage word with no order/driver subject is not an activity.
        assertNull(classify("Estamos en camino", "Gracias por elegirnos"))
        // Marketing still vetoes, and an order noun alone has no stage or value.
        assertNull(classify("Commande maintenant", "Profitez de nos offres"))
        assertNull(classify("Mis pedidos", "Revisa tu historial"))
        // Words embedded in longer words don't match ("pedidos" isn't "pedido", "desconectado" not "conectado").
        assertNull(classify("Tus pedidos anteriores", "Ver todo"))
        // Sticky boilerplate in any language with English service phrasing stays out.
        assertNull(classify("Uber is running in the background", "Tu conductor"))
    }

    @Test fun localizedTimersRecordingsAndGates() {
        assertEquals(ActivityCategory.TIMER, classify("Temporizador", "04:59"))
        assertEquals(ActivityCategory.TIMER, classify("Minuteur", chronometer = true))
        assertNull(classify("Temporizador terminado", "00:00"))
        assertEquals(ActivityCategory.RECORDING, classify("Grabando", "00:42"))
        assertEquals(ActivityCategory.RECORDING, classify("Aufnahme", chronometer = true))
        assertNull(classify("Aufnahme gespeichert", "Interview · 12:04"))
        assertEquals(ActivityCategory.FLIGHT, classify("Vuelo IB 3170", "Embarque 18:05 · Puerta K42", pkg = "com.iberia.android"))
        assertEquals(ActivityKeyValue("K42", "Gate"),
            activityKeyValue(ActivityCategory.FLIGHT, "Vuelo IB 3170", "Embarque 18:05 · Puerta K42", "", ""))
        assertEquals(ActivityKeyValue("A7", "Gate"),
            activityKeyValue(ActivityCategory.FLIGHT, "LH 400", "Flugsteig A7 · Boarding 18:05", "", ""))
    }

    @Test fun localizedDurationsShorten() {
        assertEquals("12 min", shortDuration("Llega en 12 minutos"))
        assertEquals("9 min", shortDuration("Ankunft in 9 Min."))
        assertEquals("2 hr", shortDuration("Noch 2 Stunden"))
        assertEquals("1 hr", shortDuration("Chega em 1 hora"))
        assertEquals("30 sec", shortDuration("30 segundos"))
        assertEquals("10 min", shortDuration("10 मिनट में"))
        // Words that merely start like a unit are not units.
        assertNull(shortDuration("5 minuterie"))
    }

    @Test fun heartRateMonitoringDoesNotRejectARunningWorkout() {
        assertEquals(ActivityCategory.WORKOUT,
            classify("Outdoor run", "3.2 km · 18:42 · Heart rate monitoring", pkg = "com.google.android.apps.fitness"))
        assertEquals(ActivityCategory.WORKOUT,
            classify("Workout", "142 bpm · Heart rate monitoring on", chronometer = true))
        // Without a running session, monitoring is still sticky boilerplate.
        assertNull(classify("Fitness", "Heart rate monitoring · 72 bpm", pkg = "com.google.android.apps.fitness"))
        assertNull(classify("Monitoring your location", "Family sharing · 2.1 km away"))
        assertNull(classify("Device monitoring", "Scanning 12:04"))
    }
}
