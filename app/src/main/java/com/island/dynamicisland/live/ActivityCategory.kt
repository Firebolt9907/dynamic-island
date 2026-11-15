package com.island.dynamicisland.live

/**
 * Semantic category of an ongoing notification, used for presentation and ordering.
 * Calls, sports, agents, hotspot, transfers and screen capture keep their dedicated
 * flags; these cover the remaining common Live Activity shapes.
 */
enum class ActivityCategory { NAVIGATION, RIDE, DELIVERY, FLIGHT, TIMER, WORKOUT, RECORDING, VPN }

/**
 * Plain data read from a notification, so the classifier can be tested without Android.
 * [chronometer] is EXTRA_SHOW_CHRONOMETER; [chronometerCountDown] only counts with a future `when`.
 */
internal data class OngoingNotificationSignals(
    val packageName: String = "",
    val category: String? = null,
    val title: String = "",
    val text: String = "",
    val bigText: String = "",
    val subText: String = "",
    val lines: List<String> = emptyList(),
    val criticalText: String = "",
    val appName: String = "",
    val foregroundService: Boolean = false,
    val chronometer: Boolean = false,
    val chronometerCountDown: Boolean = false,
    val hasProgress: Boolean = false,
    val customCountdown: Boolean = false,
    val actions: List<String> = emptyList(),
) {
    val texts: List<String> get() = listOf(title, text, bigText, subText, criticalText) + lines
    internal val joined: String by lazy { texts.filter { it.isNotBlank() }.joinToString("\n") }
}

private fun rx(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

/** Sticky service boilerplate: a permanent status is not a Live Activity. */
private val boilerplate = rx(
    "\\b(?:is|are|keeps?|still) running\\b|\\brunning in (?:the )?background\\b|\\b(?:active|working) in (?:the )?background\\b|" +
        "\\bservice (?:is )?(?:running|active|enabled)\\b|\\btap (?:here )?(?:to|for) (?:more|learn|see|view|manage|stop|hide|" +
        "turn off|disable|change|configure|open settings)\\b|\\bbattery (?:optimi[sz]ation|saver|usage)\\b|\\busing battery\\b|" +
        "\\bdisplaying over other apps\\b|\\bchecking for (?:new )?(?:messages|mail|updates|notifications)\\b|" +
        "\\blistening for\\b|\\bprotection (?:is )?(?:on|active|enabled)\\b|\\bscanning\\b|" +
        "\\bwaiting for (?:network|connection|wi-?fi)\\b|\\bnotification (?:service|listener)\\b|\\bsync(?:ing)? (?:is )?(?:on|enabled)\\b"
)

/**
 * "Monitoring" is boilerplate for most services, but a workout reports "heart rate monitoring"
 * beside its running clock. It only vetoes text that isn't an active workout session.
 */
private val softBoilerplate = rx("\\bmonitoring\\b")

/** Advertising copy can mention food, minutes and orders without describing an order. */
private val marketing = rx("\\b(?:\\d+ ?% off|deals?|promo(?:tion)?s?|discount|coupon|offers?|sale|order now|try (?:it|now)|free delivery on|limited time)\\b")

private val durationEta = rx("(?<![\\p{L}\\p{N}.,])\\d+(?:[.,]\\d+)?\\s*(?:minutes?|mins?|hours?|hrs?|h\\b|" +
    (LocalizedTerms.minutes + LocalizedTerms.hours).joinToString("|") + ")(?![\\p{L}\\p{M}])(?!\\s*(?:ago|left of))")
private val clockTime = rx("\\b(?:[01]?\\d|2[0-3]):[0-5]\\d(?:\\s*[ap]\\.?\\s?m\\.?)?(?![\\d:])")
private val minAway = rx("\\b\\d+\\s*(?:minutes?|mins?)\\s+away\\b")

private val deliveryNoun = rx("\\b(?:your )?(?:order|delivery|courier|dasher|shopper|groceries|grocery|food|meal|parcel|package)\\b|" +
    LocalizedTerms.words(LocalizedTerms.order + LocalizedTerms.courier))
private val deliveryStage = rx(
    "\\b(?:preparing|being prepared|picked up|picking up|on (?:the|its|their|his|her) way|out for delivery|arriving|almost (?:there|here)|" +
        "nearby|heading (?:to you|your way|to your)|shopping|checking out|ready for pickup|dropping off|is here|has arrived|" +
        "arrives?|estimated|eta|order (?:confirmed|received|accepted))\\b|" +
        LocalizedTerms.words(LocalizedTerms.onTheWay + LocalizedTerms.arriving + LocalizedTerms.arrived + LocalizedTerms.preparing)
)
private val rideNoun = rx(
    "\\b(?:driver|your ride|your trip|trip to|pickup|pick-up|pick up|picking you up|drop-?off|your car|vehicle|cab|taxi|rider)\\b|" +
        LocalizedTerms.words(LocalizedTerms.driver)
)
private val rideStage = rx(
    "\\b(?:arriving|on (?:the|their|his|her) way|is here|has arrived|en route|heading to|almost there|arrives?|arrival|" +
        "eta|meet (?:your driver|at)|finding (?:your|a) (?:driver|ride))\\b|" +
        LocalizedTerms.words(LocalizedTerms.onTheWay + LocalizedTerms.arriving + LocalizedTerms.arrived)
)
private val gateWord = "(?:gate|" + LocalizedTerms.gate.joinToString("|") + ")"
private val flightNoun = rx("\\bflight\\b|\\bboarding (?:pass|now|begins|starts|at|in|soon)\\b|(?<![\\p{L}])$gateWord\\s+[A-Z]?\\d{1,3}[A-Z]?\\b")
private val gate = rx("(?<![\\p{L}])$gateWord\\s+[A-Z]?\\d{1,3}[A-Z]?\\b")
private val flightState = rx("\\b(?:on time|delayed|cancell?ed|boarding|departs?|departing|departure|takes? off|lands?|landing)\\b")
/** IATA flight numbers are uppercase; matching case-sensitively keeps "in 25" from qualifying. */
private val flightNumber = Regex("\\b(?:[A-Z]{2}|[A-Z]\\d|\\d[A-Z])\\s?\\d{1,4}\\b")
private val elapsedClock = Regex("(?<![\\d:])\\d{1,2}:[0-5]\\d(?::[0-5]\\d)?(?![\\d:])")
private val maneuverPhrase = rx(
    "\\b(?:turn (?:left|right)|(?:slight|sharp|bear|keep) (?:left|right)|make a u-?turn|u-?turn|merge|take (?:the )?exit|" +
        "exit \\d+|roundabout|traffic circle|head (?:north|south|east|west|northeast|northwest|southeast|southwest)|" +
        "continue (?:on|onto|straight)|go straight|destination (?:will be )?on (?:the|your) (?:left|right))\\b"
)
private val workoutNoun = rx(
    "\\b(?:workout|run|running|walk|walking|hike|hiking|ride|cycling|bike|biking|swim|swimming|activity|exercise|" +
        "training|session|jog|jogging|yoga|strength|cardio|row(?:ing)?)\\b"
)
private val workoutMetric = rx(
    "\\bpace\\b|/\\s?(?:km|mi)\\b|\\bbpm\\b|\\bkcal\\b|\\bcalories\\b|\\bheart rate\\b|" +
        "(?<![\\p{L}\\p{N}.,])\\d+(?:[.,]\\d+)?\\s*(?:km|mi|miles?|kilomet(?:er|re)s?)\\b"
)
private val recordingWords = rx("\\b(?:recording|recorder)\\b|" + LocalizedTerms.words(LocalizedTerms.recording))
private val recordingTerminal = rx("\\b(?:saved|stopped|finished|complete(?:d)?|transcrib(?:ed|ing)|ready to play|discarded)\\b" + "|" +
    LocalizedTerms.words(LocalizedTerms.recordingDone))
private val screenWords = rx("\\bscreen\\b")
private val vpnWords = rx("\\bvpn\\b|\\btailnet\\b|\\bwireguard\\b")
private val vpnConnected = rx("\\b(?:connected|protected|secured|is on|active|connecting)\\b")
private val vpnDisconnected = rx("\\b(?:disconnected|not connected|not protected|paused|is off|turned off|failed|error|expired)\\b")
private val timerWords = rx("\\btimers?\\b|" + LocalizedTerms.words(LocalizedTerms.timer))
private val timerTerminal = rx("\\b(?:time'?s up|expired|finished|done)\\b" + "|" + LocalizedTerms.words(LocalizedTerms.timerDone))

/** Package names are a tiebreaker only: they never qualify a notification without its content. */
private val rideHints = listOf("com.ubercab", "me.lyft", "com.lyft", "com.bolt", "ee.mtakso", "com.grabtaxi", "com.didi",
    "com.olacabs", "com.cabify", "com.gett", "com.freenow", "taxi.android")
private val deliveryHints = listOf("com.ubercab.eats", "com.dd.doordash", "com.instacart", "com.grubhub",
    "com.postmates", "com.deliveroo", "com.global.foodpanda", "in.swiggy", "com.application.zomato", "com.gopuff",
    "com.wolt", "com.justeat", "com.seamless", "com.caviar", "com.shipt", "com.dominos", "com.starbucks")
private val navigationHints = listOf("com.google.android.apps.maps", "com.waze", "com.here.app", "com.sygic", "com.mapquest",
    "net.osmand", "app.organicmaps", "com.apple.maps", "com.tomtom", "com.citymapper")
private val workoutHints = listOf("com.strava", "com.google.android.apps.fitness", "com.sec.android.app.shealth",
    "com.nike.plusgps", "com.garmin", "com.runtastic", "com.adidas", "de.komoot", "com.fitbit", "com.mapmyrun", "com.endomondo",
    "com.peloton", "com.wahoofitness", "com.polar", "com.coros", "com.samsung.android.wear.shealth")
private val vpnHints = listOf("com.nordvpn", "com.expressvpn", "ch.protonvpn", "net.mullvad", "com.wireguard",
    "com.cloudflare.onedotonedotone", "com.tailscale", "com.surfshark", "com.privateinternetaccess", "hotspotshield",
    "com.tunnelbear", "com.windscribe", "org.strongswan", "de.blinkt.openvpn", "net.openvpn")
private val flightHints = listOf("com.united", "com.delta", "com.aa.android", "com.southwest", "com.alaskaair",
    "com.jetblue", "com.tripit", "com.flightaware", "com.flightradar24", "com.ryanair", "com.easyjet", "com.lufthansa",
    "com.britishairways", "com.aircanada", "com.emirates", "com.qantas", "com.flighty")
private val timerHints = listOf("com.google.android.deskclock", "com.sec.android.app.clockpackage", "com.android.deskclock",
    "com.oneplus.deskclock", "com.coloros.alarmclock", "com.miui.clock", "com.huawei.deskclock")
private val recorderHints = listOf("com.google.android.apps.recorder", "com.sec.android.app.voicenote",
    "com.android.soundrecorder", "com.coloros.soundrecorder", "com.miui.soundrecorder", "com.oneplus.soundrecorder")

private fun String.hinted(hints: List<String>) = hints.any { startsWith(it, ignoreCase = true) || contains(it, ignoreCase = true) }

internal fun isBoilerplateOngoing(texts: List<String>, activeWorkout: Boolean = false): Boolean =
    texts.any { boilerplate.containsMatchIn(it) || (!activeWorkout && softBoilerplate.containsMatchIn(it)) }

private fun hasEta(text: String) = durationEta.containsMatchIn(text) || clockTime.containsMatchIn(text) || minAway.containsMatchIn(text)

/**
 * Classify an eligible (ongoing, non-summary, non-media) notification. Structured
 * signals (category, chronometer, progress) come first; English text needs both a
 * subject and a concrete live value. Returns null for unrecognized or boilerplate text.
 */
internal fun classifyOngoingActivity(s: OngoingNotificationSignals): ActivityCategory? {
    val text = s.joined
    // Driver/courier apps publish "you're online" shift status, not a trip the user awaits.
    val pkg = s.packageName.takeUnless { it.contains("driver", ignoreCase = true) || it.contains("dasher", ignoreCase = true) }.orEmpty()
    // A structured category is authoritative.
    when (s.category) {
        "navigation" -> return ActivityCategory.NAVIGATION
        "workout" -> return ActivityCategory.WORKOUT
    }
    // An active session has a running clock; a daily step counter does not.
    val elapsedText = elapsedClock.containsMatchIn(text)
    val session = s.chronometer || elapsedText
    val workout = (workoutNoun.containsMatchIn(text) || pkg.hinted(workoutHints)) && workoutMetric.containsMatchIn(text) && session
    val boiler = isBoilerplateOngoing(s.texts, activeWorkout = workout)
    val countdown = (s.chronometer && s.chronometerCountDown) || s.customCountdown

    if (!marketing.containsMatchIn(text) && !boiler) {
        val live = hasEta(text) || s.hasProgress || countdown
        // Delivery nouns win over ride nouns ("your driver is picking up your order").
        val deliveryHint = pkg.hinted(deliveryHints)
        val deliveryText = deliveryNoun.containsMatchIn(text)
        if ((deliveryText || deliveryHint) && (deliveryStage.containsMatchIn(text) || (live && deliveryText))) {
            return ActivityCategory.DELIVERY
        }
        val rideHint = !deliveryHint && pkg.hinted(rideHints)
        val rideText = rideNoun.containsMatchIn(text) || minAway.containsMatchIn(text)
        if ((rideText || rideHint) && (rideStage.containsMatchIn(text) || live)) return ActivityCategory.RIDE

        val flightSubject = flightNoun.containsMatchIn(text) || (pkg.hinted(flightHints) && flightNumber.containsMatchIn(text))
        if (flightSubject && (hasEta(text) || gate.containsMatchIn(text) || flightState.containsMatchIn(text))) {
            return ActivityCategory.FLIGHT
        }
        if (maneuverPhrase.containsMatchIn(text) && nextTurnDistance(*s.texts.toTypedArray()) != null &&
            (pkg.hinted(navigationHints) || s.foregroundService || s.criticalText.isNotBlank())) {
            return ActivityCategory.NAVIGATION
        }
    }

    // Clocks.
    if (countdown && !timerTerminal.containsMatchIn(s.title)) return ActivityCategory.TIMER
    if (boiler) return null
    if (timerWords.containsMatchIn(text) && !timerTerminal.containsMatchIn(text) &&
        (elapsedText || s.chronometer || (pkg.hinted(timerHints) && s.foregroundService))) return ActivityCategory.TIMER

    if (workout) return ActivityCategory.WORKOUT
    if (recordingWords.containsMatchIn(text) && !screenWords.containsMatchIn(text) && !recordingTerminal.containsMatchIn(text) &&
        (session || pkg.hinted(recorderHints))) {
        return ActivityCategory.RECORDING
    }
    val vpnSubject = vpnWords.containsMatchIn(text) || vpnWords.containsMatchIn(s.appName) || pkg.hinted(vpnHints)
    if (vpnSubject && vpnConnected.containsMatchIn(text) && !vpnDisconnected.containsMatchIn(text)) return ActivityCategory.VPN
    return null
}

/** Ambient status shouldn't outrank anything the user is actively waiting on. */
internal val ActivityCategory.isAmbient: Boolean get() = this == ActivityCategory.VPN
