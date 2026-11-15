package com.island.dynamicisland.live

private const val hourUnit = "h|hrs?|hours?|horas?|heures?|stunden?|std\\.?|घंटे|घंटा"
private const val minuteUnit = "m|mins?\\.?|minutes?|minutos?|minuten?|मिनट"
private const val secondUnit = "s|secs?|seconds?|segundos?|secondes?|sekunden?|sek\\.?|सेकंड"
private const val notLetter = "(?![\\p{L}\\p{M}])"

/** "1h 30m", "5 min", "90 sec": one compound duration, with each part optional. */
private val statedDuration = Regex(
    "(?<![\\p{L}\\p{N}:.,])(?=\\d)(?:(\\d{1,2})\\s*(?:$hourUnit)$notLetter\\s*)?(?:(\\d{1,3})\\s*(?:$minuteUnit)$notLetter\\s*)?" +
        "(?:(\\d{1,4})\\s*(?:$secondUnit)$notLetter)?(?!\\s*(?:left|remaining|restantes?|restant|übrig|बाकी))",
    RegexOption.IGNORE_CASE,
)
internal fun mentionsTimer(text: CharSequence?): Boolean = text != null && timerWord.containsMatchIn(text)

private val timerWord = Regex("\\btimers?\\b|" + LocalizedTerms.words(LocalizedTerms.timer), RegexOption.IGNORE_CASE)

/**
 * The full length a timer was set for, when its text states it ("5 min timer",
 * "Temporizador de 10 min", "1h 30m timer"). Remaining-time phrasing ("5 min left") and
 * text that doesn't name a timer are ignored, so this never mistakes an ETA for a total.
 */
internal fun statedTimerDurationMs(texts: List<String>): Long? {
    for (text in texts) {
        if (!timerWord.containsMatchIn(text)) continue
        for (match in statedDuration.findAll(text)) {
            val (h, m, s) = match.destructured
            if (h.isEmpty() && m.isEmpty() && s.isEmpty()) continue
            val ms = ((h.toLongOrNull() ?: 0L) * 3600 + (m.toLongOrNull() ?: 0L) * 60 + (s.toLongOrNull() ?: 0L)) * 1000
            if (ms > 0L) return ms
        }
    }
    return null
}

/**
 * The ring's full length: the stated duration or the total remembered from earlier posts
 * of the same timer, never less than what currently remains (added time grows it). A timer
 * first seen without a stated duration starts full from its remaining time, like iOS.
 */
internal fun countdownTotalMs(statedMs: Long?, rememberedMs: Long?, remainingMs: Long): Long? =
    maxOf(statedMs ?: 0L, rememberedMs ?: 0L, remainingMs).takeIf { it > 0L }
