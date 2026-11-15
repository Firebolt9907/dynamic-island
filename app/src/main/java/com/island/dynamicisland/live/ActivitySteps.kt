package com.island.dynamicisland.live

/**
 * An ordered stage tracker for the expanded bottom region, like Live Activities' segmented
 * order/ride trackers. Steps before [current] are complete; [current] is in progress, or
 * complete too when [finished]. [labels] may be empty when only a source's progress points
 * describe the stages.
 */
data class ActivitySteps(val count: Int, val current: Int, val labels: List<String> = emptyList(),
                         val finished: Boolean = false, val caption: String? = labels.getOrNull(current)) {
    /** Reached fraction for a minimal ring: completed steps plus the one in progress. */
    val fraction: Float get() = if (finished) 1f else ((current + 1).toFloat() / count.coerceAtLeast(1)).coerceIn(0f, 1f)
}

internal val deliverySteps = listOf("Ordered", "Preparing", "On the way", "Arriving", "Delivered")
internal val rideSteps = listOf("Requested", "En route", "Pickup", "On trip", "Arrived")

private fun stage(english: String, localized: List<String> = emptyList()): Regex = Regex(
    "\\b(?:$english)\\b" + if (localized.isEmpty()) "" else "|" + LocalizedTerms.words(localized),
    RegexOption.IGNORE_CASE,
)

/** Most advanced first, so "picked up · arriving soon" reads as the later stage. */
private val deliveryPatterns = listOf(
    4 to stage("delivered|has been delivered|order (?:is )?complete|enjoy your (?:meal|order|food)|left at (?:your )?door",
        LocalizedTerms.delivered),
    3 to stage("arriving (?:now|soon|shortly)|almost (?:there|here)|nearby|around the corner|is here|has arrived|" +
        "at your (?:door|location|address|building)|dropping off|approaching|\\d+\\s*(?:minutes?|mins?) away",
        LocalizedTerms.arriving + LocalizedTerms.arrived),
    2 to stage("on (?:the|its|their|his|her) way|out for delivery|picked up|heading (?:to you|your way|to your)|en route|" +
        "arriving in|has your order|is delivering|on route", LocalizedTerms.onTheWay),
    1 to stage("preparing|being prepared|being made|in the kitchen|is shopping|shopping for|checking out|" +
        "picking up|at the (?:store|restaurant)|waiting for (?:your )?order", LocalizedTerms.preparing),
    0 to stage("order (?:placed|confirmed|received|accepted|sent)|confirming (?:your )?order|got your order|" +
        "sent to the (?:restaurant|store)|waiting for the (?:restaurant|store)",
        listOf("pedido confirmado", "pedido recibido", "commande confirmée", "bestellung bestätigt", "pedido recebido")),
)

private val ridePatterns = listOf(
    4 to stage("you(?:'ve| have)? arrived|you'?re here|trip (?:complete|completed|ended|finished)|dropped off|thanks for riding"),
    3 to stage("on your way|heading to(?! you\\b| your (?:location|pickup))|en route to|on (?:your |the )?trip|enjoy your (?:ride|trip)|drop-?off in|" +
        "arrive by|you'?ll arrive"),
    2 to stage("is here|has arrived|arrived at (?:the )?pickup|waiting (?:for you|at|outside)|meet (?:your driver|at)|" +
        "at (?:the )?pickup|is outside", LocalizedTerms.arrived),
    1 to stage("\\d+\\s*(?:minutes?|mins?) away|on (?:the|their|his|her) way|en route|arriving|approaching|" +
        "heading (?:to you|your way)|picking you up|almost there|driver (?:is )?(?:assigned|confirmed|found)",
        LocalizedTerms.onTheWay + LocalizedTerms.arriving),
    0 to stage("finding (?:you )?(?:a |your )?(?:driver|ride)|looking for (?:a )?driver|requesting|matching you|connecting you"),
)

/** Negated or future statements aren't observations ("will be delivered", "not picked up yet"). */
private val hedged = Regex("\\b(?:not|never|will|when|once|until|if)\\b", RegexOption.IGNORE_CASE)

/**
 * The stage named by the most authoritative field (title, then the app's short status, then
 * the first body line). Unknown wording returns null; the caller then shows no tracker.
 */
internal fun activityStepIndex(category: ActivityCategory?, title: String, status: String, text: String): Int? {
    val patterns = when (category) {
        ActivityCategory.DELIVERY -> deliveryPatterns
        ActivityCategory.RIDE -> ridePatterns
        else -> return null
    }
    for (field in listOf(title, status, text.lineSequence().firstOrNull().orEmpty())) {
        if (field.isBlank() || hedged.containsMatchIn(field)) continue
        patterns.firstOrNull { (_, words) -> words.containsMatchIn(field) }?.let { return it.first }
    }
    return null
}

/**
 * Prefer the source's own stages: Android 16 ProgressStyle points partition the track, so
 * the current step is the number of points already reached. Text stages label them only
 * when the counts agree. Otherwise the text alone places the activity on a fixed ladder.
 */
internal fun activitySteps(category: ActivityCategory?, title: String, status: String, text: String,
                           progress: Float? = null, pointFractions: List<Float> = emptyList()): ActivitySteps? {
    val labels = when (category) {
        ActivityCategory.DELIVERY -> deliverySteps
        ActivityCategory.RIDE -> rideSteps
        else -> return null
    }
    val textIndex = activityStepIndex(category, title, status, text)
    val points = pointFractions.filter { it > 0f && it < 1f }.sorted()
    if (points.isNotEmpty() && progress != null) {
        val count = points.size + 1
        val reached = points.count { progress >= it - 1e-4f }
        val finished = progress >= 1f
        val current = reached.coerceAtMost(count - 1)
        val matched = count == labels.size
        return ActivitySteps(count, current, if (matched) labels else emptyList(), finished,
            caption = textIndex?.let(labels::get) ?: labels[current].takeIf { matched })
    }
    textIndex ?: return null
    return ActivitySteps(labels.size, textIndex, labels, finished = textIndex == labels.lastIndex)
}
