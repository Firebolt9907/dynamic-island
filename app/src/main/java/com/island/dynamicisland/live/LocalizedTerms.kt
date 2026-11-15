package com.island.dynamicisland.live

/**
 * A deliberately small vocabulary of the highest-value Live Activity terms in Spanish,
 * French, German, Portuguese and Hindi. These only widen the *wording* the classifier and
 * extractors accept; every category still needs the same subject + live-value evidence as
 * English, so a translated word never qualifies a notification on its own.
 *
 * Alternatives are regex fragments. Boundaries are Unicode-aware lookarounds rather than
 * `\b`, which splits Devanagari words at their vowel signs.
 */
internal object LocalizedTerms {
    val minutes = listOf("minutos?", "minuten?", "minutes?", "mins?\\.?", "मिनट")
    val hours = listOf("horas?", "heures?", "stunden?", "std\\.?", "घंटे", "घंटा")
    val seconds = listOf("segundos?", "secondes?", "sekunden?", "sek\\.?", "seg\\.?", "सेकंड")

    val onTheWay = listOf("en camino", "de camino", "va en camino", "en route", "en chemin", "unterwegs",
        "auf dem weg", "a caminho", "em rota", "रास्ते में")
    val arriving = listOf("llegando", "está llegando", "llega pronto", "arrive bientôt", "arrive dans", "arrivée imminente",
        "kommt gleich", "trifft gleich ein", "chegando", "está chegando", "पहुँच रहा", "पहुंच रहा", "पहुँच रही", "पहुंच रही")
    val arrived = listOf("ha llegado", "llegó", "est arrivée?", "ist da", "ist angekommen", "chegou", "पहुँच गया", "पहुंच गया")
    val preparing = listOf("preparando", "en preparación", "en préparation", "wird zubereitet", "in zubereitung",
        "em preparação", "sendo preparad[oa]", "तैयार किया जा रहा", "तैयार हो रहा")
    val delivered = listOf("entregado", "livrée?", "zugestellt", "geliefert", "entregue", "डिलीवर हो गया", "डिलीवर किया गया")
    val order = listOf("pedido", "tu pedido", "commande", "votre commande", "bestellung", "deine bestellung",
        "ihre bestellung", "encomenda", "seu pedido", "ऑर्डर")
    /** Ride drivers; couriers are [courier], so a translated delivery never reads as a ride. */
    val driver = listOf("conductor", "conductora", "chofer", "chauffeur", "fahrer", "fahrerin", "motorista", "ड्राइवर")
    val courier = listOf("repartidor", "repartidora", "livreur", "livreuse", "entregador", "entregadora",
        "lieferant(?:in)?", "डिलीवरी पार्टनर", "livraison", "lieferung", "entrega")
    val gate = listOf("puerta", "porte", "flugsteig", "portão", "गेट")
    val timer = listOf("temporizador", "minuteur", "minuterie", "टाइमर")
    /** Terminal states, so a translated positive word can't keep a finished task alive. */
    val timerDone = listOf("terminado", "tiempo agotado", "terminé", "temps écoulé", "abgelaufen", "zeit abgelaufen",
        "concluído", "tempo esgotado", "समाप्त", "पूरा हुआ")
    val recordingDone = listOf("guardad[oa]", "detenid[oa]", "enregistré", "arrêté", "gespeichert", "beendet", "salv[oa]",
        "parad[oa]", "सेव किया गया", "रुका")
    val recording = listOf("grabando", "grabación", "enregistrement", "aufnahme", "gravando", "gravação", "रिकॉर्डिंग")

    /** `(?<!letter)(?:a|b)(?!letter)`, matching whole words in any script. */
    fun words(terms: List<String>): String =
        "(?<![\\p{L}\\p{M}\\p{N}])(?:${terms.joinToString("|")})(?![\\p{L}\\p{M}\\p{N}])"

    fun regex(terms: List<String>) = Regex(words(terms), setOf(RegexOption.IGNORE_CASE))
}
