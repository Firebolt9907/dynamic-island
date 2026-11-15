package com.island.dynamicisland.ui.island

import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontWeight
import com.island.dynamicisland.ui.theme.IslandFontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.derivedStateOf
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.island.dynamicisland.live.compactLiveStatus
import com.island.dynamicisland.live.LiveUpdate
import com.island.dynamicisland.live.SportsScore
import com.island.dynamicisland.media.NowPlaying

internal const val compactLiveIconFraction = .72f

private val sportsExpandedInset = 20.dp

internal val LocalLiveAccent = androidx.compose.runtime.staticCompositionLocalOf { Color(0xFFDADAE0) }
private val liveAccent: Color
    @Composable get() = LocalLiveAccent.current

@Composable
internal fun IslandArtwork(np: NowPlaying?, live: LiveUpdate?, size: Dp, corner: Dp, modifier: Modifier, insetFraction: () -> Float = { 0f }, innerCorner: (() -> Dp)? = null, liveIconInset: () -> Float = { .12f }, expandedArtwork: Boolean = false, artworkExpansion: () -> Float = { 1f }) {
    if (live?.isCall == true) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Call,
                "Ongoing call", Modifier.size(size * .65f), tint = Color(0xFF34C759))
        }
    } else if (live?.isHotspot == true) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.WifiTethering,
                "Mobile hotspot", Modifier.size(size * .65f), tint = Color(live.accentColor))
        }
    } else if (live?.transfer != null) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(when (live.transfer.direction) {
                com.island.dynamicisland.live.TransferDirection.UPLOAD -> androidx.compose.material.icons.Icons.Default.FileUpload
                com.island.dynamicisland.live.TransferDirection.DOWNLOAD -> androidx.compose.material.icons.Icons.Default.FileDownload
                com.island.dynamicisland.live.TransferDirection.SYNC -> androidx.compose.material.icons.Icons.Default.Sync
            }, live.transfer.label, Modifier.size(size * .7f), tint = Color(live.accentColor))
        }
    } else if (live?.screenCapture != null) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            CaptureSymbol(live, size * .55f)
        }
    } else if (live?.isNavigation == true && live.maneuver != null) {
        // Like Maps' Live Activity: the next maneuver, rather than the app's logo.
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            ManeuverGlyph(live.maneuver, Color(live.accentColor), size = size * .78f)
        }
    } else if (live?.category == com.island.dynamicisland.live.ActivityCategory.RECORDING && live.customParts == null) {
        // A recording reads as a red dot, matching screen recording.
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Box(Modifier.size(size * .42f).background(Color(0xFFFF453A), androidx.compose.foundation.shape.CircleShape))
        }
    } else if (live == null) AlbumArt(np, size, corner, modifier, insetFraction, innerCorner, expandedArtwork, artworkExpansion) else Box(
        modifier.size(size), contentAlignment = Alignment.Center,
    ) {
        val isEspn = live.packageName.contains("espn", ignoreCase = true)
        val teamLogo = live.sportsScore?.teamOneLogo
        val bitmap = teamLogo ?: (if (isEspn) null else live.icon)
        // live.icon is the notification small icon, which Android treats as an
        // alpha mask and always tints. Some apps (e.g. ChatGPT) draw it in black,
        // so rendering it raw on the black island makes it invisible.
        val iconTint = if (teamLogo == null) androidx.compose.ui.graphics.ColorFilter.tint(Color(live.accentColor)) else null
        bitmap?.let { Image(it.asImageBitmap(), live.appName, Modifier.fillMaxSize().padding(size * liveIconInset())
            .then(live.sportsScore?.let { score -> Modifier.sportsPossession(score, 1, logo = true) } ?: Modifier), colorFilter = iconTint) }
            ?: Text(if (isEspn) "" else live.appName.take(1), color = Color(live.accentColor), fontSize = 22.sp)
    }
}

internal fun indicatorStyle(live: LiveUpdate) = TextStyle(
    fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold,
    fontFamily = IslandFontFamily,
    fontFeatureSettings = "tnum",
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
)

@Composable
internal fun sportsScoreLeadingWidth(score: SportsScore, height: Dp, scoresOnly: Boolean = false): Dp {
    val logoSize = height * .62f
    if (score.scoreOne.isBlank()) return logoSize
    val style = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = IslandFontFamily,
        fontFeatureSettings = "tnum",
    )
    val measured = rememberTextMeasurer().measure(score.scoreOne, style, maxLines = 1, softWrap = false)
    return (if (scoresOnly) 0.dp else logoSize + 6.dp) + with(LocalDensity.current) { measured.size.width.toDp() }
}

@Composable
internal fun sportsScoreTrailingWidth(score: SportsScore, height: Dp, scoresOnly: Boolean = false): Dp {
    val logoSize = height * .62f
    if (score.scoreTwo.isBlank()) return logoSize
    val style = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = IslandFontFamily,
        fontFeatureSettings = "tnum",
    )
    val measured = rememberTextMeasurer().measure(score.scoreTwo, style, maxLines = 1, softWrap = false)
    return (if (scoresOnly) 0.dp else logoSize + 6.dp) + with(LocalDensity.current) { measured.size.width.toDp() }
}

@Composable
internal fun compactLeadingWidth(live: LiveUpdate?, height: Dp, scoresOnly: Boolean = false,
                                 grouped: Boolean = false, secondary: Boolean = false): Dp {
    agentCompactParts(live?.agents, grouped, secondary)?.let {
        return agentSegmentsWidth(it.leading, indicatorStyle(live!!), trailingPad = false, showCounts = it.showCounts)
    }
    if (live?.sportsScore != null) {
        return sportsScoreLeadingWidth(live.sportsScore, height, scoresOnly)
    }
    return height * if (live == null) CompactArtworkFraction + CompactArtworkLeadingInset + CompactArtworkTrailingGap else compactLiveIconFraction
}

/** Only a plain status word becomes a glyph; timers, navigation, transfers and scores keep their own indicators. */
private fun statusGlyph(live: LiveUpdate): com.island.dynamicisland.live.CompactStatusGlyph? =
    if (live.agents != null || live.countdown != null || live.stopwatch != null || live.isNavigation || live.transfer != null ||
        live.customParts != null || live.sportsScore != null || live.screenCapture != null || live.isCall ||
        live.keyValue != null) null
    else com.island.dynamicisland.live.compactStatusGlyph(live.status)

@Composable
private fun indicatorLabel(live: LiveUpdate): String = live.countdown?.let { countdownTime(it) } ?: live.stopwatch?.let { stopwatchTime(it) }
    ?: if (live.isNavigation) live.turnDistance ?: live.keyValue?.value?.let(::compactValue) ?: "Next turn"
    else if (live.transfer?.paused == true) "Paused"
    else live.keyValue?.value?.let(::compactValue) ?: compactLiveStatus(live.status, live.progress, live.text, live.details)

/** The compact trailing slot fits a short value; longer text ends with an ellipsis rather than widening the island. */
internal fun compactValue(value: String, max: Int = 9): String =
    value.trim().let { if (it.length <= max) it else it.take(max - 1).trimEnd() + "…" }

@Composable
internal fun compactIndicatorWidth(live: LiveUpdate?, height: Dp = 36.dp, scoresOnly: Boolean = false,
                                   grouped: Boolean = false, secondary: Boolean = false): Dp {
    if (live == null) return 24.dp
    agentCompactParts(live.agents, grouped, secondary)?.let {
        // A secondary bubble has no logo, so its content needs no extra edge padding beyond the pill's own.
        return agentSegmentsWidth(it.trailing, indicatorStyle(live), trailingPad = !secondary, showCounts = it.showCounts)
    }
    if (live.sportsScore != null) {
        return sportsScoreTrailingWidth(live.sportsScore, height, scoresOnly)
    }
    if (live.transfer != null) return 20.dp
    live.agents?.let { return agentIndicatorWidth(it, indicatorStyle(live)) }
    if (statusGlyph(live) != null) return CompactStatusGlyphWidth
    live.customParts?.let { parts ->
        // Reserve enough digits at hour boundaries without imposing a fixed empty slot.
        // The original widget still owns the actual displayed running/paused value.
        val elapsed = stopwatchTime(com.island.dynamicisland.live.Stopwatch(parts.timerBase))
        val sample = if (elapsed.length > parts.timerText.length) elapsed else parts.timerText
        val measured = rememberTextMeasurer().measure(sample, indicatorStyle(live), maxLines = 1, softWrap = false)
        return with(LocalDensity.current) { measured.size.width.toDp() } + 2.dp
    }
    val label = indicatorLabel(live)
    if (label.isEmpty()) return 0.dp
    val measured = rememberTextMeasurer().measure(label, indicatorStyle(live),
        maxLines = 1, softWrap = false)
    return with(LocalDensity.current) { measured.size.width.toDp() } + 2.dp
}

@Composable
internal fun IslandIndicator(np: NowPlaying?, live: LiveUpdate?, color: Color, modifier: Modifier, active: Boolean = true,
                             grouped: Boolean = false, secondary: Boolean = false) {
    val agentParts = agentCompactParts(live?.agents, grouped, secondary)
    if (agentParts != null) {
        AgentSegmentsRow(agentParts.trailing, Color(live!!.accentColor), indicatorStyle(live), active,
            modifier.size(compactIndicatorWidth(live, grouped = grouped, secondary = secondary), 20.dp), trailingPad = !secondary, showCounts = agentParts.showCounts)
    }
    else if (live == null) Equalizer(color, playing = np?.isPlaying == true, modifier = modifier)
    else if (live.transfer != null) {
        val tint = Color(live.accentColor)
        val progress = rememberLiveProgress(live.progress ?: 0f, active && !live.transfer.paused)
        val ring = modifier.size(20.dp)
        if (live.indeterminate && !live.transfer.paused && active &&
            !com.island.dynamicisland.power.LocalPowerSaveMode.current) {
            CircularProgressIndicator(modifier = ring, color = tint, strokeWidth = 3.dp,
                trackColor = tint.copy(alpha = .35f))
        } else {
            CircularProgressIndicator(progress = { progress.value }, modifier = ring,
                color = tint.copy(alpha = if (live.transfer.paused) .65f else 1f),
                strokeWidth = 3.dp, trackColor = tint.copy(alpha = .35f), gapSize = 0.dp)
        }
    }
    else if (live.customParts != null && live.customContent != null) {
        CustomNotificationContent(live.customContent, live.key, false, active,
            modifier.size(compactIndicatorWidth(live), 20.dp), live.customParts, timerOnly = true, compactTimer = true,
            accentColor = live.accentColor)
    }
    else if (live.agents != null) {
        AgentSummaryIndicator(live.agents, Color(live.accentColor), indicatorStyle(live), active,
            modifier.size(compactIndicatorWidth(live), 20.dp))
    }
    else if (statusGlyph(live) != null) {
        CompactStatusGlyphView(statusGlyph(live)!!, live.status.trim(), Color(live.accentColor), active, modifier)
    }
    else Box(modifier.size(compactIndicatorWidth(live), 20.dp), contentAlignment = Alignment.Center) {
        val label = indicatorLabel(live)
        val tint = if (live.screenCapture == com.island.dynamicisland.live.ScreenCaptureKind.RECORDING)
            Color(0xFFFF554B) else if (live.screenCapture != null) Color(0xFF34C759) else Color(live.accentColor)
        NumericTickerText(label, color = tint, style = indicatorStyle(live), enabled = active, compact = true)
    }
}

/** Measure an untransformed wrapper so each row's travel reflects its own depth. */
@Composable
internal fun LiveActivityReveal(appear: () -> Float, order: Int, compactHeight: Dp,
                               topPadding: Dp, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    var centerY by remember { mutableFloatStateOf(topPadding.value) }
    Box(Modifier.fillMaxWidth().onPlaced { coordinates ->
        centerY = topPadding.value + with(density) {
            (coordinates.positionInParent().y + coordinates.size.height / 2f).toDp().value
        }
    }) {
        Box(Modifier.fillMaxWidth().expandedContentEntrance(appear, order, centerY, compactHeight.value)) { content() }
    }
}

@Composable
internal fun ExpandedLiveUpdate(live: LiveUpdate, appear: () -> Float, interactive: Boolean,
                                headerHeight: Dp, topPadding: Dp, islandCorner: Dp,
                                stopwatchActive: Boolean, onOpenSource: () -> Unit, compactHeight: Dp = 36.dp, cameraSafeTop: Dp = 32.dp,
                                replacementKeys: Map<String, Int> = emptyMap(),
                                cornerSmoothing: Float = Squircle.SMOOTHING) {
    androidx.compose.runtime.CompositionLocalProvider(LocalLiveAccent provides Color(live.accentColor),
        LocalIslandCornerSmoothing provides cornerSmoothing) {
        ExpandedLiveUpdateContent(live, appear, interactive, headerHeight, topPadding, islandCorner,
            stopwatchActive, onOpenSource, compactHeight, cameraSafeTop, replacementKeys)
    }
}

@Composable
private fun ExpandedLiveUpdateContent(live: LiveUpdate, appear: () -> Float, interactive: Boolean,
                                headerHeight: Dp, topPadding: Dp, islandCorner: Dp,
                                stopwatchActive: Boolean, onOpenSource: () -> Unit, compactHeight: Dp, cameraSafeTop: Dp,
                                replacementKeys: Map<String, Int>) {
    if (live.isCall) {
        CallCard(live, appear, interactive, stopwatchActive, topPadding, cameraSafeTop, compactHeight, onOpenSource)
        return
    }
    if (live.screenCapture != null) {
        ScreenCaptureCard(live, appear, interactive, stopwatchActive, compactHeight, onOpenSource)
        return
    }
    live.sportsScore?.let { score ->
        var statsExpanded by rememberSaveable(live.key) { mutableStateOf(true) }
        val isStatsSection = com.island.dynamicisland.live.isSportsStatsSection(score.notes.firstOrNull(), score.players.isNotEmpty())
        // The persistent team layer owns the header; no duplicate app attribution.
        Column(Modifier.fillMaxWidth().padding(horizontal = sportsExpandedInset)
            .padding(top = topPadding, bottom = if (isStatsSection && !statsExpanded) 4.dp else 12.dp)) {
            LiveActivityReveal(appear, 0, compactHeight, topPadding) {
                Box(Modifier.fillMaxWidth().heightIn(min = 110.dp)
                    .padding(start = 82.dp, end = 82.dp,
                        top = (cameraSafeTop - topPadding).coerceAtLeast(0.dp),
                        bottom = if (score.scoreOne.isBlank() && score.scoreTwo.isBlank()) 16.dp else 0.dp),
                    contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val field = com.island.dynamicisland.live.footballFieldPosition(score)
                        val sourceClock = score.gameClockId?.takeIf { live.customContent != null }
                        val contextStatus = score.gameStatus.lines()
                            .filterNot { (field != null && it.trim() == field.sourceText) ||
                                (sourceClock != null && it.trim() == score.gameClockText) }.joinToString("\n")
                        if (sourceClock != null) SportsGameClockView(live.customContent!!, sourceClock, score.gameClockText.orEmpty(),
                            active = interactive && stopwatchActive)
                        if (contextStatus.isNotBlank() || sourceClock == null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                (contextStatus.takeIf { it.isNotBlank() } ?: live.text).lines().forEach { line ->
                                    NumericTickerText(line, color = Color.White, fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold, fontFamily = IslandFontFamily,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 21.sp,
                                        enabled = interactive && stopwatchActive)
                                }
                            }
                        }
                        androidx.compose.runtime.key(live.key, score.teamOne, score.teamTwo) {
                            SportsGameContextView(score, active = interactive && stopwatchActive)
                        }
                        if (live.packageName.equals("com.espn.score_center", ignoreCase = true)) {
                            Text("ESPN", color = Color(0xFF8E8E93), fontSize = 10.sp, lineHeight = 12.sp,
                                fontWeight = FontWeight.SemiBold, letterSpacing = .6.sp,
                                modifier = Modifier.padding(top = 1.dp)
                                    .then(if (interactive) Modifier.clickable(
                                        role = androidx.compose.ui.semantics.Role.Button,
                                        onClickLabel = "Open ESPN", onClick = onOpenSource) else Modifier))
                        }
                    }
                }
            }
            if (!isStatsSection && (score.notes.isNotEmpty() || score.players.isNotEmpty())) {
                LiveActivityReveal(appear, 1, compactHeight, topPadding) {
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
                        score.notes.forEachIndexed { index, detail ->
                            Text(detail.trim().removeSurrounding("(", ")"),
                                modifier = Modifier.fillMaxWidth().padding(top = if (index == 0) 10.dp else 4.dp),
                                color = if (index == 0) Color.White else Color(0xFFDADAE0),
                                fontSize = if (index == 0) 13.sp else 11.sp,
                                fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                        score.players.forEach { detail ->
                            Row(Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (detail.portrait != null) SportsPlayerPortrait(detail, 24.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(detail.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(detail.stats, color = Color(0xFFDADAE0), fontSize = 11.sp, lineHeight = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (isStatsSection) {
            val animateStats = !com.island.dynamicisland.power.LocalPowerSaveMode.current &&
                com.island.dynamicisland.power.LocalInteractionMotionAllowed.current
            val statsArrow by animateFloatAsState(if (statsExpanded) 180f else 0f,
                animationSpec = if (animateStats) tween(180) else androidx.compose.animation.core.snap(),
                label = "sportsStatsArrow")
            val sectionTitle = score.notes.firstOrNull()?.let { com.island.dynamicisland.live.sportsSectionTitle(it) }.orEmpty()
            if (score.notes.isNotEmpty() || score.players.isNotEmpty()) {
                LiveActivityReveal(appear, 1, compactHeight, topPadding) {
                    Box(Modifier.fillMaxWidth().padding(top = if (statsExpanded) 12.dp else 6.dp, bottom = 0.dp),
                        contentAlignment = Alignment.Center) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .12f)))
                        Row(Modifier.background(Color.Black)
                            .semantics { stateDescription = if (statsExpanded) "Expanded" else "Collapsed" }
                            .clickable(enabled = interactive, role = androidx.compose.ui.semantics.Role.Button,
                                onClickLabel = if (statsExpanded) "Collapse stats" else "Expand stats") {
                                statsExpanded = !statsExpanded
                            }
                            .heightIn(min = 28.dp).padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            ContentUpdateText(sectionTitle.ifBlank { "Stats" }, replacementKey = 0,
                                style = TextStyle(color = Color(0xFFDADAE0), fontSize = 11.sp, lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            androidx.compose.material3.Icon(Icons.Default.ExpandMore, contentDescription = null,
                                tint = Color(0xFFDADAE0), modifier = Modifier.padding(start = 4.dp)
                                    .size(16.dp).graphicsLayer { rotationZ = statsArrow })
                        }
                    }
                }
            }
            AnimatedVisibility(statsExpanded,
                enter = if (animateStats) expandVertically() + fadeIn() else androidx.compose.animation.EnterTransition.None,
                exit = if (animateStats) shrinkVertically() + fadeOut() else androidx.compose.animation.ExitTransition.None) {
                Column {
                    score.notes.drop(1).forEachIndexed { index, note ->
                        LiveActivityReveal(appear, index + 2, compactHeight, topPadding) {
                            ContentUpdateText(note, replacementKey = 0, style = TextStyle(color = Color(0xFFDADAE0), fontSize = 11.sp, lineHeight = 14.sp),
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp), maxLines = 3,
                                contentAlignment = Alignment.CenterStart)
                        }
                    }
                    val sidedPlayers = score.players.isNotEmpty() && score.players.all { it.teamSide in 1..2 }
                    if (sidedPlayers) {
                        LiveActivityReveal(appear, score.notes.size + 1, compactHeight, topPadding) {
                            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                for (side in 1..2) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        score.players.filter { it.teamSide == side }.forEach { player ->
                                            SportsPlayerSummary(player, trailing = side == 2)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        score.players.forEachIndexed { index, player ->
                            LiveActivityReveal(appear, score.notes.size + index + 1, compactHeight, topPadding) {
                                Row(Modifier.fillMaxWidth().padding(top = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SportsPlayerPortrait(player, 24.dp)
                                    ContentUpdateText(player.name, replacementKey = 0, modifier = Modifier.weight(1f),
                                        style = TextStyle(color = Color.White, fontSize = 11.sp, lineHeight = 14.sp,
                                            fontWeight = FontWeight.SemiBold), contentAlignment = Alignment.CenterStart,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    BoxWithConstraints(Modifier.weight(1.8f)) {
                                        val style = TextStyle(fontSize = 10.sp, lineHeight = 13.sp)
                                        val width = rememberTextMeasurer().measure(player.stats, style,
                                            maxLines = 1, softWrap = false).size.width
                                        val available = with(LocalDensity.current) { maxWidth.toPx() } - 1f
                                        val fit = if (width > 0) (available / width).coerceIn(.01f, 1f) else 1f
                                        ContentUpdateText(player.stats, replacementKey = 0, style = style.copy(fontSize = 10.sp * fit,
                                            color = Color(0xFFDADAE0), textAlign = androidx.compose.ui.text.style.TextAlign.End),
                                            modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd, fillWidth = true, maxLines = 1)
                                    }
                                }
                            }
                        }

                    }
                }
            }
            }
        }

        return
    }
    if (live.customParts != null && live.customContent != null) {
        CompactTimedLiveUpdate(live, appear, interactive, headerHeight, topPadding, islandCorner, stopwatchActive, onOpenSource, compactHeight, cameraSafeTop)
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val edgeInset = 12.dp
    // Concentric with the card: its corner less the gap between the card and button edges.
    val buttonCorner = (islandCorner - edgeInset).coerceAtLeast(0.dp)
    val secondaryClock = live.text.isNotBlank() || live.details.isNotBlank()
    val isSports = live.sportsScore != null
    val headline = com.island.dynamicisland.live.activityHeadline(live)
    val cameraInset = com.island.dynamicisland.live.activityCameraInset(cameraSafeTop.value, topPadding.value).dp
    Column(Modifier.fillMaxWidth().padding(horizontal = edgeInset).padding(top = topPadding, bottom = edgeInset)) {
        LiveActivityReveal(appear, 0, compactHeight, topPadding) {
            Row(Modifier.heightIn(min = if (live.transfer != null) cameraInset + 22.dp else headerHeight).fillMaxWidth()
                .then(if (interactive) Modifier.clickable(
                    role = androidx.compose.ui.semantics.Role.Button,
                    onClickLabel = "Open ${live.appName}", onClick = onOpenSource) else Modifier),
                verticalAlignment = Alignment.Top) {
                Spacer(Modifier.width(if (live.isNavigation) 60.dp else 44.dp))
                Column(Modifier.weight(1f).padding(end = if (live.transfer != null) 40.dp else 8.dp)) {
                    // Attribution and elapsed time sit beside the camera. Only the
                    // full-width headline needs to clear its lower edge.
                    Row(Modifier.fillMaxWidth().heightIn(min = 17.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(live.appName, color = Color(0xFF8E8E93), fontSize = 10.sp, lineHeight = 13.sp,
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (secondaryClock && live.stopwatch != null) live.stopwatch.let { clock ->
                            NumericTickerText(stopwatchTime(clock, active = stopwatchActive), enabled = stopwatchActive, color = Color(0xFFA5A5AD),
                                fontSize = 13.sp, lineHeight = 17.sp, fontFamily = IslandFontFamily)
                        } else live.secondaryValue?.let { value ->
                            // Arrival time beside navigation, pace beside a workout.
                            NumericTickerText(listOf(value.label, value.value).filter { it.isNotBlank() }.joinToString(" "),
                                enabled = stopwatchActive, color = Color(0xFFA5A5AD),
                                fontSize = 13.sp, lineHeight = 17.sp, fontFamily = IslandFontFamily)
                        }
                    }
                    val labelGap = (cameraInset - 17.dp).coerceAtLeast(3.dp)
                    Spacer(Modifier.height(labelGap))
                    if (live.isNavigation) {
                        ContentUpdateText(live.turnDistance ?: live.keyValue?.value ?: "Next turn", replacementKey = 0,
                            style = TextStyle(color = liveAccent, fontSize = 22.sp, lineHeight = 26.sp,
                                fontWeight = FontWeight.Bold), contentAlignment = Alignment.CenterStart,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    // Agent state counts share the headline's first line rather than the small label row,
                    // so their larger glyphs neither crowd the island's top edge nor push the headline down.
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        ContentUpdateText(headline, replacementKey = replacementKeys["headline"] ?: 0, style = TextStyle(color = Color.White,
                            fontSize = if (live.isNavigation) 15.sp else 18.sp,
                            lineHeight = if (live.isNavigation) 19.sp else 22.sp,
                            fontWeight = FontWeight.SemiBold), contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        live.agents?.let { agents ->
                            // Centre the 26dp glyphs on the label-plus-headline block rather than the headline alone,
                            // so they sit level with the whole header without changing its layout.
                            AgentSummaryIndicator(agents, Color(live.accentColor), indicatorStyle(live), stopwatchActive,
                                Modifier.padding(start = 8.dp).offset(y = (22.dp - 17.dp - labelGap) / 2 - 13.dp), expanded = true)
                        }
                    }
                }
                live.countdown?.let { clock ->
                    NumericTickerText(countdownTime(clock, active = stopwatchActive), enabled = stopwatchActive, color = liveAccent,
                        fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium,
                        fontFamily = IslandFontFamily, style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.align(Alignment.CenterVertically).padding(start = 4.dp, end = 8.dp))
                }
                // ActivityKit-style trailing region: the key value large in the app's tint, its caption small.
                if (live.countdown == null && live.transfer == null && !live.isNavigation && live.agents == null) {
                    live.keyValue?.let { value -> ExpandedKeyValue(value, stopwatchActive,
                        Modifier.align(Alignment.CenterVertically).padding(start = 8.dp, end = 8.dp)) }
                }
            }
        }
        if (live.customContent != null && !isSports) {
            LiveActivityReveal(appear, 1, compactHeight, topPadding) {
                CustomNotificationContent(live.customContent, live.key, interactive, stopwatchActive,
                    Modifier.fillMaxWidth()
                        .then(if (interactive) Modifier.clickable(onClick = onOpenSource) else Modifier)
                        .padding(top = 8.dp))
            }
        }
        if (!secondaryClock && !isSports) live.stopwatch?.let { clock ->
            LiveActivityClock(clock, appear, compactHeight, topPadding, stopwatchActive, interactive, onOpenSource)
        }
        if (live.transfer != null) {
            LiveActivityReveal(appear, 1, compactHeight, topPadding) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (live.text.isNotBlank() && !live.text.equals(headline, ignoreCase = true)) {
                            ContentUpdateText(live.text, replacementKey = replacementKeys["text"] ?: 0,
                                style = TextStyle(color = Color(0xFFDADAE0), fontSize = 16.sp, lineHeight = 22.sp),
                                contentAlignment = Alignment.CenterStart, maxLines = 3, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.then(if (interactive) Modifier.clickable(onClick = onOpenSource) else Modifier))
                        }
                        if (live.details.isNotBlank() && !live.details.equals(live.text, ignoreCase = true) &&
                            !live.details.equals(headline, ignoreCase = true)) {
                            ContentUpdateText(live.details, replacementKey = 0,
                                style = TextStyle(color = Color(0xFFA5A5AD), fontSize = 14.sp, lineHeight = 20.sp),
                                contentAlignment = Alignment.CenterStart, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    live.progress?.let { progress ->
                        // Let each percentage roll finish while the bars follow every source update.
                        val percentage = rememberTransferPercentage(progress, stopwatchActive)
                        NumericTickerText("${percentage.value}%",
                            enabled = stopwatchActive,
                            color = liveAccent, fontSize = 32.sp, lineHeight = 38.sp,
                            fontWeight = FontWeight.SemiBold, fontFamily = IslandFontFamily, compact = false)
                    }
                }
            }
        } else if (!live.agents?.threads.isNullOrEmpty()) {
            // Agent summaries: a styled thread list replaces the raw status lines, and the
            // "N active" detail is dropped since the headline and counts already say it.
            LiveActivityReveal(appear, 1, compactHeight, topPadding) {
                AgentThreadList(live.agents!!.threads, Color(live.accentColor), stopwatchActive, Modifier
                    .then(if (interactive) Modifier.clickable(onClick = onOpenSource) else Modifier)
                    .padding(horizontal = 8.dp).padding(top = 12.dp))
            }
        } else {
            if (live.text.isNotBlank() && !live.text.equals(headline, ignoreCase = true) && !isSports) LiveActivityReveal(appear, 1, compactHeight, topPadding) {
                ContentUpdateText(live.text, replacementKey = replacementKeys["text"] ?: 0,
                    style = TextStyle(color = Color(0xFFDADAE0), fontSize = 16.sp, lineHeight = 22.sp),
                    contentAlignment = Alignment.CenterStart, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier
                        .then(if (interactive) Modifier.clickable(onClick = onOpenSource) else Modifier)
                        .padding(horizontal = 8.dp).padding(top = 12.dp))
            }
            if (live.details.isNotBlank() && !live.details.equals(live.text, ignoreCase = true) && !live.details.equals(live.title, ignoreCase = true) && !isSports) LiveActivityReveal(appear, 2, compactHeight, topPadding) {
                ContentUpdateText(live.details, replacementKey = 0,
                    style = TextStyle(color = Color(0xFFA5A5AD), fontSize = 14.sp, lineHeight = 20.sp),
                    contentAlignment = Alignment.CenterStart, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier
                        .then(if (interactive) Modifier.clickable(onClick = onOpenSource) else Modifier)
                        .padding(horizontal = 8.dp).padding(top = if (live.text.isNotBlank()) 6.dp else 12.dp))
            }
        }
        live.transfer?.let { transfer ->
            if (!com.island.dynamicisland.live.transferStatusIsRedundant(
                    transfer.label, headline, live.text, live.details)) {
                LiveActivityReveal(appear, 2, compactHeight, topPadding) {
                    Text(transfer.label, color = Color(0xFFA5A5AD), fontSize = 12.sp, lineHeight = 16.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(top = 4.dp))
                }
            }
        }
        // Without source progress, order/ride stages fill the bottom region. A source's own bar
        // (a driver's approach, a styled ProgressStyle) is kept, captioned with the stage.
        val steps = live.steps?.takeIf { live.progressStyle == null && live.progress == null }
        if (!live.isNavigation && !isSports && steps != null) {
            Spacer(Modifier.height(12.dp))
            LiveActivityReveal(appear, 2, compactHeight, topPadding) { ActivityStepTracker(steps, liveAccent) }
        } else if (!live.isNavigation && !isSports && (live.indeterminate || live.progress != null)) {
            Spacer(Modifier.height(if (live.transfer != null) 6.dp else 12.dp))
            LiveActivityReveal(appear, 2, compactHeight, topPadding) {
                if (live.indeterminate && live.transfer?.paused != true) LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(4.dp), color = liveAccent)
                else live.progress?.let { progress ->
                    if (live.progressStyle != null) Column {
                        LiveProgressTrack(live.progressStyle, progress, liveAccent, active = stopwatchActive)
                        live.steps?.caption?.let { StepCaption(it, Modifier.padding(horizontal = 8.dp)) }
                    }
                    else Column {
                        val displayedProgress = rememberLiveProgress(progress, active = stopwatchActive)
                        LinearProgressIndicator(progress = { displayedProgress.value },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(4.dp),
                            color = liveAccent, trackColor = liveAccent.copy(alpha = .18f),
                            gapSize = 0.dp, drawStopIndicator = {})
                        live.steps?.caption?.let { StepCaption(it, Modifier.padding(horizontal = 8.dp)) }
                    }
                }
            }
        }
        if (live.actions.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            LiveActivityReveal(appear, 3, compactHeight, topPadding) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    live.actions.forEach { action ->
                        LiveActivityActionButton(action.title, interactive, buttonCorner, edgeInset,
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)) {
                            sendLiveActivityIntent(context, action.intent)
                        }
                    }
                }
            }
        }
    }
}

/** One row: source, elapsed time, then the source notification's original controls. */
@Composable
private fun CompactTimedLiveUpdate(live: LiveUpdate, appear: () -> Float, interactive: Boolean,
                                   headerHeight: Dp, topPadding: Dp, islandCorner: Dp, active: Boolean,
                                   onOpenSource: () -> Unit, compactHeight: Dp, cameraSafeTop: Dp) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hasInlineControls = live.actions.isEmpty() && live.customParts!!.controlIds.isNotEmpty()
    var lastInline by remember(live.key) { mutableStateOf(live) }
    var lastActions by remember(live.key) { mutableStateOf(live.actions) }
    SideEffect {
        if (hasInlineControls) lastInline = live
        if (live.actions.isNotEmpty()) lastActions = live.actions
    }
    val inline = if (hasInlineControls) live else lastInline
    val displayedActions = live.actions.ifEmpty { lastActions }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = topPadding, bottom = 12.dp)) {
        LiveActivityReveal(appear, 0, compactHeight, topPadding) {
            Row(Modifier.fillMaxWidth().heightIn(min = headerHeight.coerceAtLeast(48.dp)),
                verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(44.dp))
                Column(Modifier.weight(1f).then(if (interactive) Modifier.clickable(
                    onClickLabel = "Open ${live.appName}", onClick = onOpenSource) else Modifier)) {
                    val headline = com.island.dynamicisland.live.activityHeadline(live)
                    Text(live.appName, color = Color(0xFF8E8E93), fontSize = 10.sp, lineHeight = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height((com.island.dynamicisland.live.activityCameraInset(
                        cameraSafeTop.value, topPadding.value).dp - 13.dp).coerceAtLeast(3.dp)))
                    Text(headline, color = Color.White, fontSize = 15.sp, lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                // Paused Recorder publishes Resume/Save as standard actions instead
                // of buttons inside its custom layout. Never drop them on this path.
                // Keep the timer host mounted while the control slot expands/contracts.
                CustomNotificationContent(live.customContent!!, live.key, interactive, active,
                    Modifier.width(96.dp).height(48.dp)
                        .then(if (interactive) Modifier.clickable(onClick = onOpenSource) else Modifier),
                    live.customParts, timerOnly = true)
                AnimatedVisibility(hasInlineControls,
                    enter = expandHorizontally(tween(320), expandFrom = Alignment.End) + fadeIn(tween(240)),
                    exit = shrinkHorizontally(tween(320), shrinkTowards = Alignment.End) + fadeOut(tween(180))) {
                    CustomNotificationContent(inline.customContent!!, live.key,
                        interactive && hasInlineControls, active,
                        Modifier.width((inline.customParts!!.controlIds.size * 54).dp).height(48.dp),
                        inline.customParts, controlsOnly = true)
                }
            }
        }
        AnimatedVisibility(live.actions.isNotEmpty(),
            enter = expandVertically(tween(320), expandFrom = Alignment.Top) + fadeIn(tween(240)),
            exit = shrinkVertically(tween(320), shrinkTowards = Alignment.Top) + fadeOut(tween(180))) {
            Column {
              Spacer(Modifier.height(8.dp))
              LiveActivityReveal(appear, 1, compactHeight, topPadding) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayedActions.forEach { action ->
                        LiveActivityActionButton(action.title, interactive && live.actions.isNotEmpty(), (islandCorner - 12.dp).coerceAtLeast(0.dp), 12.dp,
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)) {
                            sendLiveActivityIntent(context, action.intent)
                        }
                    }
                }
              }
            }
        }
    }
}


/** Leader rotations are routine updates; only score changes trigger expansion. */
@Composable
private fun SportsPlayerPortrait(player: com.island.dynamicisland.live.SportsPlayer, size: Dp) {
    ContentUpdateCrossfade(player, modifier = Modifier.size(size),
        stateKey = { 0 }) { value ->
        value.portrait?.let {
            Image(it.asImageBitmap(), null, Modifier.size(size), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
        } ?: Box(Modifier.size(size))
    }
}

/** Team-aligned, compact leader summary with the portrait preserved. */
@Composable
private fun SportsPlayerSummary(player: com.island.dynamicisland.live.SportsPlayer, trailing: Boolean) {
    val alignment = if (trailing) Alignment.End else Alignment.Start
    val textAlign = if (trailing) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start
    Column(Modifier.fillMaxWidth(), horizontalAlignment = alignment, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!trailing) SportsPlayerPortrait(player, 18.dp)
            ContentUpdateText(player.name, replacementKey = 0, modifier = Modifier.weight(1f),
                style = TextStyle(color = Color.White, fontSize = 11.sp, lineHeight = 14.sp,
                    fontWeight = FontWeight.SemiBold, textAlign = textAlign),
                contentAlignment = if (trailing) Alignment.CenterEnd else Alignment.CenterStart, fillWidth = true,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (trailing) SportsPlayerPortrait(player, 18.dp)
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val style = TextStyle(fontSize = 10.sp, lineHeight = 13.sp)
            val measured = rememberTextMeasurer().measure(player.stats, style, maxLines = 1, softWrap = false).size.width
            val available = with(LocalDensity.current) { maxWidth.toPx() } - 1f
            val fit = if (measured > 0) (available / measured).coerceIn(.01f, 1f) else 1f
            ContentUpdateText(player.stats, replacementKey = 0, style = style.copy(fontSize = 10.sp * fit,
                color = Color(0xFFA5A5AD), textAlign = textAlign), modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (trailing) Alignment.CenterEnd else Alignment.CenterStart, fillWidth = true, maxLines = 1)
        }
    }
}

@Composable
private fun LiveActivityClock(clock: com.island.dynamicisland.live.Stopwatch,
                              appear: () -> Float, compactHeight: Dp, topPadding: Dp, active: Boolean,
                              interactive: Boolean, onOpenSource: () -> Unit) {
    LiveActivityReveal(appear, 1, compactHeight, topPadding) {
        NumericTickerText(stopwatchTime(clock, precise = true, active = active), enabled = active, fractionalTime = true, color = liveAccent,
            fontSize = 40.sp, lineHeight = 50.sp, fontWeight = FontWeight.Light,
            fontFamily = IslandFontFamily,
            modifier = Modifier.fillMaxWidth()
                .then(if (interactive) Modifier.clickable(onClick = onOpenSource) else Modifier)
                .padding(top = 8.dp, bottom = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun ExpandedKeyValue(value: com.island.dynamicisland.live.ActivityKeyValue, active: Boolean, modifier: Modifier) {
    Column(modifier.widthIn(max = 132.dp), horizontalAlignment = Alignment.End) {
        if (value.label.isNotBlank()) Text(value.label.uppercase(), color = Color(0xFF8E8E93), fontSize = 10.sp,
            lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .5.sp, maxLines = 1)
        // Shrink long values rather than wrapping the trailing region.
        val size = when {
            value.value.length <= 6 -> 28.sp
            value.value.length <= 9 -> 22.sp
            else -> 17.sp
        }
        NumericTickerText(value.value, enabled = active, color = liveAccent, fontSize = size,
            lineHeight = size * 1.2f, fontWeight = FontWeight.SemiBold, fontFamily = IslandFontFamily,
            style = TextStyle(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun LiveActivityActionButton(title: String, interactive: Boolean, corner: Dp, inset: Dp,
                                     modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && interactive) .94f else 1f,
        spring(dampingRatio = .65f, stiffness = 650f), label = "liveActionPress")
    val background by animateColorAsState(if (pressed && interactive) liveAccent.copy(alpha = .30f) else liveAccent.copy(alpha = .12f),
        label = "liveActionHighlight")
    // Capsule buttons, like ActivityKit's.
    Box(modifier.graphicsLayer { scaleX = scale; scaleY = scale }
        // The press highlight animates in the draw phase, without recomposing the button.
        .clip(RoundedCornerShape(percent = 50)).drawBehind { drawRect(background) }
        // Hidden controls must not intercept the compact island's hold gesture.
        .then(if (interactive) Modifier.clickable(interactionSource = interaction,
            indication = ripple(color = liveAccent), role = androidx.compose.ui.semantics.Role.Button,
            onClick = onClick) else Modifier)
        .padding(horizontal = inset + 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(title, color = liveAccent, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TeamLogo(bitmap: android.graphics.Bitmap?, name: String?) {
    // Sized by its parent's layout, so a growing logo is re-measured, not recomposed.
    if (bitmap != null) {
        Image(
            bitmap.asImageBitmap(),
            contentDescription = name,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(percent = 20)),
            contentScale = androidx.compose.ui.layout.ContentScale.Fit
        )
    } else {
        Text(
            name?.take(3)?.uppercase() ?: "",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = IslandFontFamily
        )
    }
}

/** Logo badges sit at the inner corner; score-only markers center beneath the number. */
private fun Modifier.sportsPossession(score: SportsScore, side: Int, logo: Boolean = false,
                                      opacity: () -> Float = { 1f }): Modifier {
    val possession = score.possession?.takeIf { it.team == side } ?: return this
    val team = if (side == 1) score.teamOne else score.teamTwo
    val staleOpacity = if (score.possessionStale) .55f else 1f
    return this
        .semantics { contentDescription = "${team.orEmpty()}: " +
            (if (score.possessionStale) "Last known " else "") + possession.label }
        .drawWithContent {
            drawContent()
            // Read in the draw phase so a fading marker only redraws.
            val indicatorOpacity = opacity() * staleOpacity
            if (indicatorOpacity > 0f && size.width > 0f && size.height > 0f) {
                val radius = if (logo) minOf(5.dp.toPx(), size.minDimension * .17f) else 1.6.dp.toPx()
                val x = if (logo) {
                    if (side == 1) size.width - radius * .65f else radius * .65f
                } else size.width / 2f
                val y = if (logo) size.height - radius * .65f else size.height - 1.5.dp.toPx()
                val center = androidx.compose.ui.geometry.Offset(x, y)
                if (logo) drawCircle(Color.Black.copy(alpha = indicatorOpacity), radius + 1.2.dp.toPx(), center)
                drawCircle(Color.White.copy(alpha = indicatorOpacity), radius, center)
            }
        }
}

/** The same two team groups stay mounted from camera pill to expanded corners. */
@Composable
internal fun CompactSportsLiveActivity(score: SportsScore, height: Dp, grouped: Boolean = false,
                                      expansion: () -> Float = { 0f }, celebration: SportsScoreChange? = null,
                                      grouping: () -> Float = if (grouped) { { 1f } } else { { 0f } },
                                      scoresOnly: Boolean = false, cameraSplit: Boolean = true) {
    // Interpolation is read only in layout, layer and draw blocks: expansion and grouping frames
    // re-place and redraw these teams without recomposing them.
    fun p() = expansion().coerceIn(0f, 1f)
    val hideCompactLogos = scoresOnly && score.scoreOne.isNotBlank() && score.scoreTwo.isNotBlank()
    fun logoSize(p: Float) = androidx.compose.ui.unit.lerp(if (hideCompactLogos) 0.dp else height * .62f, 44.dp, p)
    fun edge(p: Float) = androidx.compose.ui.unit.lerp(height * (if (hideCompactLogos) .32f else .20f), 40.dp, p)
    fun teamHeight(p: Float) = androidx.compose.ui.unit.lerp(height, 104.dp, p)
    val compactTeamsWidth = sportsScoreLeadingWidth(score, height, hideCompactLogos) + sportsScoreTrailingWidth(score, height, hideCompactLogos)
    // Genuine endpoint switches only: the ticker's compact clock, and which size the score is
    // typeset at (native compact type at rest, expanded type scaled down while it moves).
    val moving by remember(expansion) { derivedStateOf { p() > 0f } }
    val compactTicker by remember(expansion) { derivedStateOf { p() < .99f } }
    val scoreBaseSp = SportsScoreType.baseSp(moving)
    Box(Modifier.fillMaxSize()) {
        androidx.compose.ui.layout.Layout(modifier = Modifier.fillMaxWidth()
            .layout { measurable, constraints ->
                // Height(teamHeight), resolved per frame in the layout phase.
                val h = constraints.constrainHeight(teamHeight(p()).roundToPx())
                val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                layout(placeable.width, placeable.height) { placeable.place(0, 0) }
            }
            .offset { IntOffset(0, (sportsExpandedInset * p()).roundToPx()) }, content = {
            @Composable fun Team(leading: Boolean) {
                val name = if (leading) score.teamOne else score.teamTwo
                // A shared layout moves from a horizontal compact pair to a
                // vertical logo/score stack without ever crossing the center status.
                val logo = if (leading) score.teamOneLogo else score.teamTwoLogo
                val value = if (leading) score.scoreOne else score.scoreTwo
                val teamColor = Color(com.island.dynamicisland.live.readableTeamColor(
                    if (leading) score.teamOneColor else score.teamTwoColor))
                androidx.compose.ui.layout.Layout(content = {
                    Box(Modifier.graphicsLayer { alpha = if (hideCompactLogos) p() else 1f }
                        .sportsPossession(score, if (leading) 1 else 2, logo = true)) {
                        TeamLogo(logo, name)
                    }
                    NumericTickerText(value, modifier = (if (hideCompactLogos) Modifier.sportsPossession(score,
                        if (leading) 1 else 2, opacity = { 1f - p() }) else Modifier)
                        .scaledText { SportsScoreType.scale(p(), scoreBaseSp) },
                        color = teamColor, fontSize = scoreBaseSp.sp,
                        fontWeight = FontWeight.Bold, fontFamily = IslandFontFamily,
                        compact = compactTicker)
                    Text(name.orEmpty(), color = teamColor, fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1,
                        // Reveals with the expanded rows (the status beside it is row 0) instead of
                        // ahead of them. This layer already travels with its team, so only the
                        // row's opacity, softness and scale apply, not its vertical travel.
                        modifier = Modifier.graphicsLayer {
                            val reveal = ExpandedContentMotion.rowReveal(p(), 0)
                            alpha = reveal
                            transformOrigin = TeamNameRevealOrigin
                            scaleX = ExpandedContentMotion.rowScale(reveal)
                            scaleY = scaleX
                            renderEffect = if (reveal > 0f) BlurEffects.decal(ExpandedContentMotion.rowBlurDp(reveal).dp.toPx()) else null
                            clip = false
                        })
                    val delta = if (leading) celebration?.deltaOne ?: 0 else celebration?.deltaTwo ?: 0
                    Text(if (delta > 0) "+$delta" else "", fontSize = 15.sp, lineHeight = 18.sp,
                        fontWeight = FontWeight.Bold, color = teamColor,
                        modifier = Modifier.graphicsLayer {
                            val t = celebration?.progress?.value ?: 0f
                            alpha = if (p() < .99f) 0f else
                                (t / .18f).coerceIn(0f, 1f) * ((1f - t) / .3f).coerceIn(0f, 1f)
                            translationY = -10.dp.toPx() * t
                            scaleX = .8f + .2f * (t / .2f).coerceIn(0f, 1f)
                            scaleY = scaleX
                        })
                }) { items, constraints ->
                    val p = p()
                    val teamHeight = teamHeight(p)
                    val loose = constraints.copy(minWidth = 0, minHeight = 0)
                    val logoPx = logoSize(p).roundToPx()
                    val image = items[0].measure(loose.constrain(Constraints.fixed(logoPx, logoPx)))
                    val points = items[1].measure(loose)
                    val label = items[2].measure(loose)
                    val badge = items[3].measure(loose)
                    val gap = if (value.isBlank()) 0f else 6.dp.toPx() * (if (hideCompactLogos) p else 1f)
                    val pointsHeight = if (value.isBlank()) 0 else points.height
                    val horizontalWidth = image.width + gap + points.width
                    val verticalWidth = maxOf(image.width, points.width, label.width).toFloat()
                    val w = (horizontalWidth + (verticalWidth - horizontalWidth) * p).toInt()
                    val h = (maxOf(image.height, pointsHeight) +
                        (image.height + pointsHeight + label.height + 4.dp.toPx() - maxOf(image.height, pointsHeight)) * p).toInt()
                    fun mix(start: Float, end: Float) = (start + (end - start) * p).toInt()
                    // Compact content stays vertically centered; expanded logos
                    // stay anchored to their expanded top inset.
                    val stackTop = (((teamHeight.toPx() - h) / 2f) *
                        (if (value.isBlank()) 1f else 1f - p)).toInt()
                    layout(w, teamHeight.roundToPx()) {
                        image.place(mix(if (leading) 0f else points.width + gap, (w - image.width) / 2f),
                            stackTop + mix((h - image.height) / 2f, 0f))
                        points.place(mix(if (leading) image.width + gap else 0f, (w - points.width) / 2f),
                            stackTop + mix((h - points.height) / 2f, image.height + 4.dp.toPx()))
                        label.place((w - label.width) / 2, stackTop + h - label.height)
                        badge.place(if (leading) -badge.width - 4.dp.roundToPx() else w + 4.dp.roundToPx(),
                            stackTop + image.height + 4.dp.roundToPx())
                    }
                }
            }
            Team(true)
            Team(false)
            Box(Modifier.size(width = 4.dp, height = 1.5.dp)
                .background(Color.White.copy(alpha = .45f), RoundedCornerShape(1.dp)))
        }) { items, constraints ->
            val p = p()
            val edge = edge(p)
            val teamHeight = teamHeight(p)
            val cameraSideSpace = (sportsCameraSideSpace(constraints.maxWidth.toDp().value, edge.value,
                compactTeamsWidth.value, p) * grouping().coerceIn(0f, 1f)).dp
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val first = items[0].measure(loose)
            val second = items[1].measure(loose)
            val separator = items[2].measure(loose)
            val compactEdge = if (hideCompactLogos && !cameraSplit) {
                val centeredEdge = (constraints.maxWidth - first.width - second.width - 6.dp.toPx()) / 2f
                edge.toPx() + (centeredEdge - edge.toPx()) * (1f - p)
            } else edge.toPx()
            val firstX = compactEdge + cameraSideSpace.toPx()
            val secondX = constraints.maxWidth - compactEdge - second.width
            layout(constraints.maxWidth, teamHeight.roundToPx()) {
                fun placeTeam(team: androidx.compose.ui.layout.Placeable, x: Float) {
                    team.place(x.toInt(), ((teamHeight.toPx() - team.height) / 2f).toInt())
                }
                placeTeam(first, firstX)
                placeTeam(second, secondX)
                val separatorX = (firstX + first.width + secondX - separator.width) / 2f
                val separatorY = (height.toPx() - separator.height) / 2f
                separator.placeWithLayer(separatorX.toInt(), separatorY.toInt()) {
                    alpha = if (score.scoreOne.isBlank() && score.scoreTwo.isBlank()) 0f
                        else (if (hideCompactLogos && !cameraSplit) 1f else grouping().coerceIn(0f, 1f)) *
                            (1f - p() * 3f).coerceIn(0f, 1f)
                }
            }
        }
    }
}

/** Team names grow away from the logo and score above them, like expanded rows. */
private val TeamNameRevealOrigin = TransformOrigin(.5f, 0f)

/**
 * Lays out text typeset at a fixed size at [scale] of that size, scaled about its top-left, so a
 * size animation re-places and redraws the text instead of re-measuring and recomposing it.
 */
private fun Modifier.scaledText(scale: () -> Float): Modifier = layout { measurable, _ ->
    val placeable = measurable.measure(Constraints())
    val s = scale()
    layout((placeable.width * s).roundToInt(), (placeable.height * s).roundToInt()) {
        placeable.placeWithLayer(0, 0) {
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = s
            scaleY = s
        }
    }
}

@Composable
internal fun CompactLiveActivity(live: LiveUpdate, height: Dp, grouped: Boolean = false,
                                 grouping: () -> Float = if (grouped) { { 1f } } else { { 0f } },
                                 scoresOnly: Boolean = false) {
    if (live.sportsScore != null) {
        CompactSportsLiveActivity(live.sportsScore, height, grouped, grouping = grouping, scoresOnly = scoresOnly)
        return
    }
    val agentParts = agentCompactParts(live.agents, grouped)
    Row(Modifier.fillMaxSize().padding(horizontal = height * .2f), verticalAlignment = Alignment.CenterVertically) {
        if (grouped) Spacer(Modifier.weight(1f))
        if (agentParts == null) IslandArtwork(null, live, height * compactLiveIconFraction, 0.dp, Modifier, liveIconInset = { 0f })
        else AgentSegmentsRow(agentParts.leading, Color(live.accentColor), indicatorStyle(live), true, Modifier, trailingPad = false, showCounts = agentParts.showCounts)
        if (grouped) Spacer(Modifier.width(6.dp)) else Spacer(Modifier.weight(1f))
        IslandIndicator(null, live, liveAccent, Modifier, grouped = grouped)
    }
}

/** One continuously placed layer carries the secondary's contents into the camera pill and back. */
@Composable
internal fun SecondaryActivityContent(np: NowPlaying?, live: LiveUpdate?, music: Boolean,
                                      height: Dp, transfer: () -> Float, scoresOnly: Boolean = false) {
    if (!music && live?.agents != null) {
        SecondaryAgentContent(live, height)
        return
    }
    val liveIndicatorWidth = compactIndicatorWidth(live, height)
    live?.sportsScore?.takeIf { !music }?.let { score ->
        if (scoresOnly && score.scoreOne.isNotBlank() && score.scoreTwo.isNotBlank()) {
            Row(Modifier.fillMaxSize().padding(horizontal = height * .32f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                NumericTickerText(score.scoreOne, modifier = Modifier.sportsPossession(score, 1), color = Color(com.island.dynamicisland.live.readableTeamColor(score.teamOneColor)),
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = IslandFontFamily, compact = true)
                Box(Modifier.width(6.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(width = 4.dp, height = 1.5.dp)
                        .background(Color.White.copy(alpha = .45f), RoundedCornerShape(1.dp)))
                }
                NumericTickerText(score.scoreTwo, modifier = Modifier.sportsPossession(score, 2), color = Color(com.island.dynamicisland.live.readableTeamColor(score.teamTwoColor)),
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = IslandFontFamily, compact = true)
            }
            return
        }
        Box(Modifier.fillMaxSize()) {
            IslandArtwork(null, live, height * .6f, 0.dp,
                Modifier.align(Alignment.Center).graphicsLayer { alpha = 1f - transfer().coerceIn(0f, 1f) })
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = transfer().coerceIn(0f, 1f) }) {
                CompactSportsLiveActivity(score, height, grouped = true)
            }
        }
        return
    }
    val ring = rememberMinimalRingProgress(live.takeUnless { music })
    androidx.compose.ui.layout.Layout(content = {
        IslandArtwork(np, if (music) null else live, height * (if (music) CompactArtworkFraction else compactLiveIconFraction), height * CompactArtworkFraction * CompactArtworkCornerFraction,
            Modifier.graphicsLayer { alpha = if (music) transfer() else 1f }
                .then(if (ring != null && live != null) Modifier.minimalProgressRing(ring, Color(live.accentColor), transfer)
                    else Modifier), liveIconInset = { 0f })
        if (music) Equalizer(np?.let { Color(it.staticArtworkAccentColor).brightAccent() } ?: Color.White,
            np?.isPlaying == true, modifier = Modifier.size(height * CompactVisualizerWidthFraction, height * CompactVisualizerHeightFraction))
        else IslandIndicator(null, live, liveAccent, Modifier.graphicsLayer { alpha = transfer() })
    }) { measurables, constraints ->
        val artSize = (height * (if (music) CompactArtworkFraction else compactLiveIconFraction)).roundToPx()
        val art = measurables[0].measure(androidx.compose.ui.unit.Constraints.fixed(artSize, artSize))
        val indicatorWidth = if (music) (height * CompactVisualizerWidthFraction).roundToPx() else liveIndicatorWidth.roundToPx()
        val indicatorHeight = if (music) (height * CompactVisualizerHeightFraction).roundToPx() else 20.dp.roundToPx()
        val indicator = measurables[1].measure(androidx.compose.ui.unit.Constraints.fixed(indicatorWidth, indicatorHeight))
        val t = transfer().coerceIn(0f, 1f)
        val h = height.roundToPx()
        val pad = (height * .2f).toPx()
        val minimalWidth = minOf(h, constraints.maxWidth)
        val artX = (minimalWidth - artSize) / 2f * (1f - t) + (pad + if (music) (height * CompactArtworkLeadingInset).toPx() else 0f) * t
        val endX = if (music) constraints.maxWidth - pad - (height * CompactVisualizerTrailingInset).toPx() - indicatorWidth else constraints.maxWidth - indicatorWidth - pad
        val indicatorX = (minimalWidth - indicatorWidth) / 2f * (1f - t) + endX * t
        layout(constraints.maxWidth, h) {
            art.place(artX.toInt(), (h - artSize) / 2)
            indicator.place(indicatorX.toInt(), (h - indicatorHeight) / 2)
        }
    }
}

/**
 * What the minimal ring shows: the source's progress, a timer's remaining share of its full
 * length (emptying like an iOS timer), or the share of order/ride stages reached.
 */
@Composable
private fun rememberMinimalRingProgress(live: LiveUpdate?): (() -> Float)? {
    val timer = live?.countdown?.takeIf { it.totalMs != null && live.progress == null }
    val remaining = rememberCountdownFraction(timer)
    return when {
        live == null -> null
        live.progress != null -> { val value = live.progress; { value } }
        timer != null -> { { remaining.value } }
        live.steps != null && !live.indeterminate -> { val value = live.steps.fraction; { value } }
        else -> null
    }
}

/**
 * iOS's minimal presentation wraps the glyph in its progress. The ring fades out as the
 * bubble widens into its compact layout, where the trailing indicator carries the value.
 * Geometry and strokes are cached per size; animation frames only read [transfer] and [progress].
 */
private fun Modifier.minimalProgressRing(progress: () -> Float, tint: Color, transfer: () -> Float): Modifier = drawWithCache {
    val stroke = 2.dp.toPx()
    val trackStroke = androidx.compose.ui.graphics.drawscope.Stroke(stroke)
    val arcStroke = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    val radius = size.minDimension / 2f + 3.dp.toPx() - stroke / 2f
    val topLeft = androidx.compose.ui.geometry.Offset(size.width / 2f - radius, size.height / 2f - radius)
    val arcSize = androidx.compose.ui.geometry.Size(radius * 2, radius * 2)
    onDrawWithContent {
        // Shrink the glyph inside the ring so the two never touch.
        val ring = (1f - transfer().coerceIn(0f, 1f))
        if (ring <= 0f) { drawContent(); return@onDrawWithContent }
        val glyphScale = 1f - .22f * ring
        drawContext.transform.scale(glyphScale, glyphScale, center)
        drawContent()
        drawContext.transform.scale(1f / glyphScale, 1f / glyphScale, center)
        drawArc(tint.copy(alpha = .28f * ring), 0f, 360f, false, topLeft, arcSize, style = trackStroke)
        drawArc(tint.copy(alpha = ring), -90f, 360f * progress().coerceIn(0f, 1f), false, topLeft, arcSize, style = arcStroke)
    }
}

/** A secondary agent bubble drops the logo: its counts alone, or just the leading glyph in a round bubble. */
@Composable
private fun SecondaryAgentContent(live: LiveUpdate, height: Dp) {
    val parts = agentCompactParts(live.agents, secondary = true) ?: return
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val round = maxWidth <= height + 1.dp
        val segments = if (round) parts.trailing.take(1).map { it.first to 1 } else parts.trailing
        AgentSegmentsRow(segments, Color(live.accentColor), indicatorStyle(live), true, Modifier,
            trailingPad = false, arrangement = Arrangement.Center)
    }
}
