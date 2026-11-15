package com.island.dynamicisland.live

import java.util.Locale

/**
 * The single most important value of an activity, like an ActivityKit trailing region:
 * an ETA, a gate, a distance. [label] is a short caption for the expanded view.
 */
data class ActivityKeyValue(val value: String, val label: String = "")

/** Next maneuver, for a meaningful leading glyph instead of the navigation app's logo. */
enum class NavigationManeuver { STRAIGHT, LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, SHARP_LEFT, SHARP_RIGHT, U_TURN, MERGE, EXIT, ROUNDABOUT, ARRIVE }

private fun rx(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

private val hoursMinutes = rx("(?<![\\p{L}\\p{N}.,])(\\d{1,2})\\s*(?:h|hr|hrs|hours?)\\s*(\\d{1,2})\\s*(?:m|min|mins|minutes?)\\b")
private val hourUnits = listOf("hours?", "hrs?") + LocalizedTerms.hours
private val secondUnits = listOf("seconds?", "secs?") + LocalizedTerms.seconds
private val durationUnits = (hourUnits + secondUnits + listOf("minutes?", "mins?") + LocalizedTerms.minutes).joinToString("|")
private val singleDuration = rx("(?<![\\p{L}\\p{N}.,])(\\d+(?:[.,]\\d+)?)\\s*($durationUnits)(?![\\p{L}\\p{M}])(?!\\s*ago)")
private val hourUnit = Regex("^(?:${hourUnits.joinToString("|")})$", RegexOption.IGNORE_CASE)
private val secondUnit = Regex("^(?:${secondUnits.joinToString("|")})$", RegexOption.IGNORE_CASE)
private val clockOfDay = rx("(?<![\\d:])((?:[01]?\\d|2[0-3]):[0-5]\\d)(?:\\s*([ap])\\.?\\s?m\\.?)?(?![\\d:])")
private val elapsedOrRemaining = Regex("(?<![\\d:])(\\d{1,2}:[0-5]\\d(?::[0-5]\\d)?)(?![\\d:])")
private val distance = rx("(?<![\\p{L}\\p{N}.,])(\\d+(?:[.,]\\d+)?)\\s*(km|kilomet(?:er|re)s?|mi|miles?)\\b")
private val pace = rx("(?<![\\d:'])(\\d{1,2}(?::|')[0-5]\\d\"?)\\s*/\\s*(km|mi)\\b")
private val gateValue = rx("(?<![\\p{L}])(?:gate|${LocalizedTerms.gate.joinToString("|")})\\s+([A-Z]?\\d{1,3}[A-Z]?)\\b")
private val boardingTime = rx("\\bboard(?:s|ing)?(?: (?:at|begins|starts))?\\s+((?:[01]?\\d|2[0-3]):[0-5]\\d(?:\\s*[ap]\\.?\\s?m\\.?)?)")
private val departTime = rx("\\bdepart(?:s|ure|ing)?(?: (?:at|time))?:?\\s+((?:[01]?\\d|2[0-3]):[0-5]\\d(?:\\s*[ap]\\.?\\s?m\\.?)?)")

/** "5 minutes" -> "5 min"; "1 hour 20 minutes" -> "1h 20m". Never invents a value. */
internal fun shortDuration(text: String): String? {
    hoursMinutes.find(text)?.let { return "${it.groupValues[1]}h ${it.groupValues[2]}m" }
    val match = singleDuration.find(text) ?: return null
    val unit = when {
        hourUnit.matches(match.groupValues[2]) -> "hr"
        secondUnit.matches(match.groupValues[2]) -> "sec"
        else -> "min"
    }
    return "${match.groupValues[1]} $unit"
}

/** "6:42 PM" / "18:42", preserving the source's 12/24-hour choice. */
internal fun clockOfDayValue(text: String): String? {
    val match = clockOfDay.find(text) ?: return null
    val meridiem = match.groupValues[2].takeIf { it.isNotEmpty() }?.let { " ${it.uppercase(Locale.ROOT)}M" }.orEmpty()
    return match.groupValues[1] + meridiem
}

internal fun shortDistance(text: String): String? {
    val match = distance.find(text) ?: return null
    val unit = if (match.groupValues[2].startsWith("k", ignoreCase = true)) "km" else "mi"
    return "${match.groupValues[1]} $unit"
}

internal fun workoutPace(text: String): String? = pace.find(text)?.let { "${it.groupValues[1]}/${it.groupValues[2].lowercase(Locale.ROOT)}" }

/**
 * Choose the compact trailing value. The app's own short critical text wins; otherwise
 * extract a category-appropriate value, preferring short numbers ("5 min", "1.2 mi", "B12").
 */
internal fun activityKeyValue(category: ActivityCategory?, title: String, text: String, details: String,
                              status: String): ActivityKeyValue? {
    val critical = status.trim().replace(Regex("\\s+"), " ")
    val all = listOf(critical, title, text, details).filter { it.isNotBlank() }.joinToString("\n")
    fun eta(): ActivityKeyValue? {
        // "3 min away" or "arrives in 12 minutes" beats a clock time; a clock time beats nothing.
        shortDuration(all)?.let { return ActivityKeyValue(it, "ETA") }
        return clockOfDayValue(all)?.let { ActivityKeyValue(it, "Arrives") }
    }
    val fallback = critical.takeIf { it.isNotEmpty() && it.length <= 12 }?.let { ActivityKeyValue(it) }
    return when (category) {
        ActivityCategory.RIDE, ActivityCategory.DELIVERY -> fallback?.copy(label = if (shortDuration(critical) != null) "ETA" else "")
            ?: eta()
        ActivityCategory.FLIGHT -> gateValue.find(all)?.let { ActivityKeyValue(it.groupValues[1].uppercase(Locale.ROOT), "Gate") }
            ?: boardingTime.find(all)?.let { ActivityKeyValue(clockOfDayValue(it.groupValues[1]) ?: it.groupValues[1], "Boards") }
            ?: departTime.find(all)?.let { ActivityKeyValue(clockOfDayValue(it.groupValues[1]) ?: it.groupValues[1], "Departs") }
            ?: fallback ?: clockOfDayValue(all)?.let { ActivityKeyValue(it) }
        ActivityCategory.WORKOUT -> shortDistance(all)?.let { ActivityKeyValue(it, "Distance") }
            ?: fallback ?: elapsedOrRemaining.find(all)?.let { ActivityKeyValue(it.groupValues[1], "Time") }
        ActivityCategory.TIMER, ActivityCategory.RECORDING -> fallback
            ?: elapsedOrRemaining.find(all)?.let { ActivityKeyValue(it.groupValues[1]) }
        ActivityCategory.VPN -> fallback ?: ActivityKeyValue("On")
        // Transit and walking steps without a turn distance show the wait or ride time instead.
        ActivityCategory.NAVIGATION -> fallback ?: nextTurnDistance(critical, title, text, details)?.let { ActivityKeyValue(it) }
            ?: shortDuration(all)?.let { ActivityKeyValue(it) }
        null -> null
    }
}

/** Secondary expanded value (e.g. arrival time for navigation, pace for a workout). */
internal fun activitySecondaryValue(category: ActivityCategory?, title: String, text: String, details: String): ActivityKeyValue? {
    val all = listOf(title, text, details).filter { it.isNotBlank() }.joinToString("\n")
    return when (category) {
        ActivityCategory.NAVIGATION -> clockOfDayValue(all)?.let { ActivityKeyValue(it, "Arrival") }
            ?: shortDuration(all)?.let { ActivityKeyValue(it, "Remaining") }
        ActivityCategory.WORKOUT -> workoutPace(all)?.let { ActivityKeyValue(it, "Pace") }
        else -> null
    }
}

/** Specific phrases first ("slight right" before "right"); unknown text keeps the app icon. */
internal fun navigationManeuver(vararg sources: String): NavigationManeuver? {
    val patterns = listOf(
        NavigationManeuver.U_TURN to "u-?turn",
        NavigationManeuver.ROUNDABOUT to "roundabout|traffic circle|rotary",
        NavigationManeuver.ARRIVE to "arriv(?:e|ing|ed) at|destination (?:will be )?on|you have arrived|your destination",
        NavigationManeuver.SLIGHT_LEFT to "slight left|bear left|keep left",
        NavigationManeuver.SLIGHT_RIGHT to "slight right|bear right|keep right",
        NavigationManeuver.SHARP_LEFT to "sharp left",
        NavigationManeuver.SHARP_RIGHT to "sharp right",
        NavigationManeuver.EXIT to "take (?:the )?exit|exit \\d+|take the ramp|off-?ramp",
        NavigationManeuver.MERGE to "merge|on-?ramp",
        NavigationManeuver.LEFT to "turn left|left onto|left on|left at|left toward",
        NavigationManeuver.RIGHT to "turn right|right onto|right on|right at|right toward",
        NavigationManeuver.STRAIGHT to "continue|go straight|head (?:north|south|east|west)|straight ahead",
    )
    for (source in sources) {
        if (source.isBlank()) continue
        patterns.firstOrNull { (_, words) -> rx("\\b(?:$words)\\b").containsMatchIn(source) }?.let { return it.first }
    }
    return null
}

private val lowValueAction = rx(
    "^(?:dismiss|hide|close|clear|settings|preferences|notification settings|turn off notifications|mute notifications|" +
        "manage|more|options|learn more|feedback|don'?t show again|snooze notifications)$"
)

/**
 * Keep at most [limit] actions in source order, preferring task controls over housekeeping
 * ("Dismiss", "Settings"), like ActivityKit's up-to-two buttons.
 */
internal fun primaryActionIndices(titles: List<String>, limit: Int = 2): List<Int> {
    val useful = titles.indices.filter { !lowValueAction.matches(titles[it].trim()) }
    val rest = titles.indices.filter { it !in useful }
    return (useful + rest).take(limit).sorted()
}
