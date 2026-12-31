package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.FieldOpsReference
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.ClayDirt
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val GEAR_PREFS = "diamond_field_ops_prefs"
private val ProSapphireCol = Color(0xFF2563EB)

/**
 * v13.0.0: 100% Offline Field Ops, Plate Meeting & Umpire Toolkit Sheet:
 * 1) Home-Plate Umpire Meeting, Ground-Rules Card, Pool-Play Coin Flip & Tournament Time-Limit Stamp
 * 2) Side-by-Side Offline Rulebook & Dispute Solver (MLB vs Little League vs USSSA vs NFHS vs Fastpitch)
 * 3) Bat-Stamp Legality Checker (USABat vs USSSA 1.15 vs BBCOR -3 vs Wood vs Fastpitch)
 * 4) Interactive Cut-Off & Relay Teaching Whiteboard (with live coach chalk drawing!)
 * 5) Coach's Bucket & Medical First-Aid Bag Checklist
 */
@Composable
fun FieldOpsToolkitSheet(
    initialTab: String = "rules", // "plate" | "delay" | "rules" | "bats" | "whiteboard" | "bag"
    currentNoNewInningMin: Int = 0,
    currentDropDeadMin: Int = 0,
    firstPitchEpochMs: Long = 0L,
    activeGame: GameModel? = null,
    activeDerived: DerivedGameState? = null,
    onTriggerGameLightningDelay: ((clear: Boolean) -> Unit)? = null,
    onApplyTimeLimitsAndStamp: ((noNewInningMin: Int, dropDeadMin: Int, resetFirstPitch: Boolean) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var tab by remember { mutableStateOf(initialTab) }

    ProBottomSheet(
        title = "Field Ops, Lightning Safety & Rules",
        subtitle = "Plate Ground Rules, 30:00 Lightning Timer & Suspended Game, Rulebook & Bats",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "plate" to "Plate",
                "delay" to "⚡ Delay",
                "rules" to "Rules",
                "bats" to "Bats",
                "whiteboard" to "Relays",
                "bag" to "Bag",
            ),
            selected = tab,
            onSelect = { tab = it },
        )

        when (tab) {
            "plate" -> PlateMeetingAndClockTab(
                activeGame = activeGame,
                currentNoNewInningMin = currentNoNewInningMin,
                currentDropDeadMin = currentDropDeadMin,
                firstPitchEpochMs = firstPitchEpochMs,
                onApplyTimeLimitsAndStamp = onApplyTimeLimitsAndStamp,
            )
            "delay" -> LightningSafetyAndSuspendedGameTab(
                activeGame = activeGame,
                activeDerived = activeDerived,
                onTriggerGameLightningDelay = onTriggerGameLightningDelay,
            )
            "rules" -> OfflineRulebookTab()
            "bats" -> BatLegalityCheckerTab()
            "whiteboard" -> RelayCutWhiteboardTab()
            "bag" -> CoachGearAndMedBagTab()
        }
    }
}

@Composable
private fun LightningSafetyAndSuspendedGameTab(
    activeGame: GameModel?,
    activeDerived: DerivedGameState?,
    onTriggerGameLightningDelay: ((clear: Boolean) -> Unit)?,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(GEAR_PREFS, Context.MODE_PRIVATE) }
    var standaloneStrikeEpochMs by remember {
        mutableLongStateOf(prefs.getLong("lightning_strike_epoch_ms", 0L))
    }
    val effectiveStartMs = if ((activeDerived?.lightningDelayEpochMs ?: 0L) > 0L) {
        activeDerived!!.lightningDelayEpochMs
    } else {
        standaloneStrikeEpochMs
    }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(effectiveStartMs) {
        while (effectiveStartMs > 0L) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val totalSec = 30 * 60
    val elapsedSec = if (effectiveStartMs > 0L) ((nowMs - effectiveStartMs).coerceAtLeast(0L) / 1000L).toInt() else 0
    val remSec = (totalSec - elapsedSec).coerceAtLeast(0)
    val safeResumeClock = remember(effectiveStartMs) {
        if (effectiveStartMs > 0L) {
            SimpleDateFormat("h:mm a", Locale.US).format(Date(effectiveStartMs + 30L * 60_000L))
        } else ""
    }

    ExpressiveHeroCard {
        StatusCapsule(
            text = when {
                effectiveStartMs == 0L -> "NFHS / LITTLE LEAGUE 30-MINUTE RULE"
                remSec == 0 -> "✓ 30:00 ALL-CLEAR REACHED"
                else -> "⚡ ACTIVE LIGHTNING HOLD • RESUME AT $safeResumeClock"
            },
            containerColor = when {
                effectiveStartMs == 0L -> Gold400
                remSec == 0 -> BallEmerald
                else -> OutCrimson
            },
            contentColor = if (effectiveStartMs > 0L && remSec > 0) Color.White else Turf950,
        )
        Text(
            text = if (effectiveStartMs == 0L) {
                "30:00 Thunder & Lightning Safety Clock"
            } else {
                "%02d:%02d Remaining (All-Clear: %s)".format(remSec / 60, remSec % 60, safeResumeClock)
            },
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "Every new lightning flash or clap of thunder resets the mandatory 30-minute clear-field timer.",
            style = MaterialTheme.typography.bodySmall,
            color = Turf100,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpressivePrimaryButton(
                text = if (effectiveStartMs == 0L) "⚡ Flash / Thunder Seen (Start 30:00)" else "⚡ New Flash (Reset 30:00)",
                icon = Icons.Rounded.Bolt,
                containerColor = StrikeAmber,
                contentColor = Turf950,
                modifier = Modifier.weight(1f),
                onClick = {
                    val stamp = System.currentTimeMillis()
                    standaloneStrikeEpochMs = stamp
                    prefs.edit().putLong("lightning_strike_epoch_ms", stamp).apply()
                    onTriggerGameLightningDelay?.invoke(false)
                },
            )
            if (effectiveStartMs > 0L) {
                SmallActionPill(
                    text = "Clear Hold",
                    icon = Icons.Rounded.CheckCircle,
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    onClick = {
                        standaloneStrikeEpochMs = 0L
                        prefs.edit().putLong("lightning_strike_epoch_ms", 0L).apply()
                        onTriggerGameLightningDelay?.invoke(true)
                    },
                )
            }
        }
    }

    if (activeGame != null && activeDerived != null) {
        val bookmark = remember(activeGame, activeDerived) {
            ScoreEngine.buildSuspendedGameBookmark(activeGame, activeDerived)
        }
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Official Suspended-Game Snapshot (OBR 7.02)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                StatusCapsule(
                    text = bookmark.inningHalfLabel,
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
            }
            Text(
                text = "${bookmark.awayName} ${bookmark.awayRuns} @ ${bookmark.homeName} ${bookmark.homeRuns}  •  ${bookmark.countAndOutsLabel}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Runners: ${bookmark.runnersSummary}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "At Bat: ${bookmark.currentBatterLabel}  •  ${bookmark.elapsedClockLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            bookmark.pitchingLedgerLines.forEach { pLine ->
                Text(
                    text = "• $pLine",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            ExpressivePrimaryButton(
                text = "Share Official Suspended-Game Record",
                icon = Icons.Rounded.Share,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Suspended Game Record: ${bookmark.awayName} @ ${bookmark.homeName}")
                        putExtra(Intent.EXTRA_TEXT, bookmark.shareableOfficialText)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Official Suspended-Game Record"))
                },
            )
        }
    }
}

@Composable
private fun PlateMeetingAndClockTab(
    activeGame: GameModel? = null,
    currentNoNewInningMin: Int,
    currentDropDeadMin: Int,
    firstPitchEpochMs: Long,
    onApplyTimeLimitsAndStamp: ((Int, Int, Boolean) -> Unit)?,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(GEAR_PREFS, Context.MODE_PRIVATE) }
    val rng = remember { SecureRandom() }

    var coinResult by remember { mutableStateOf("") }
    var coinStamp by remember { mutableStateOf("") }
    var flipCount by remember { mutableIntStateOf(0) }

    var nniMin by remember(currentNoNewInningMin) { mutableIntStateOf(currentNoNewInningMin) }
    var dropMin by remember(currentDropDeadMin) { mutableIntStateOf(currentDropDeadMin) }

    var plateChecked by remember {
        mutableStateOf(prefs.getStringSet("plate_checked_ids", emptySet())?.toSet() ?: emptySet())
    }
    var groundRulesNotes by remember {
        mutableStateOf(prefs.getString("plate_ground_notes", "").orEmpty())
    }
    val ballKeySuffix = activeGame?.id ?: "global"
    var gameBallsIssued by remember(ballKeySuffix) {
        mutableIntStateOf(prefs.getInt("balls_issued_$ballKeySuffix", 2))
    }
    var foulsOutPending by remember(ballKeySuffix) {
        mutableIntStateOf(prefs.getInt("fouls_pending_$ballKeySuffix", 0))
    }

    // 1. Cryptographic Pool-Play Coin Flip Card
    ExpressiveHeroCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusCapsule(
                text = if (flipCount == 0) "POOL-PLAY HOME / VISITOR TOSS" else "FLIP #$flipCount • $coinStamp",
                containerColor = Gold400,
                contentColor = Turf950,
            )
            SmallActionPill(
                text = if (flipCount == 0) "Flip Coin" else "Flip Again",
                icon = Icons.Rounded.Casino,
                containerColor = BallEmerald,
                contentColor = Turf950,
                onClick = {
                    val heads = rng.nextBoolean()
                    flipCount += 1
                    coinResult = if (heads) "HEADS" else "TAILS"
                    coinStamp = SimpleDateFormat("h:mm:ss a", Locale.US).format(Date())
                },
            )
        }
        Text(
            text = if (coinResult.isBlank()) "Tap Flip Coin at Home Plate" else "🪙 $coinResult",
            style = MaterialTheme.typography.headlineSmall,
            color = if (coinResult == "HEADS") Gold400 else Color.White,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "True cryptographic SecureRandom toss for tournament pool-play Home vs. Visitor choice.",
            style = MaterialTheme.typography.labelSmall,
            color = Turf100,
        )
    }

    // 2. Live Game Tournament Time-Limit & Official First-Pitch Clock Controls (when active game exists)
    if (onApplyTimeLimitsAndStamp != null) {
        TonalListTile {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Tournament Time-Limit Clock", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                if (firstPitchEpochMs > 0L) {
                    val stampedAt = remember(firstPitchEpochMs) {
                        SimpleDateFormat("h:mm a", Locale.US).format(Date(firstPitchEpochMs))
                    }
                    StatusCapsule(
                        text = "FIRST PITCH $stampedAt",
                        containerColor = BallEmerald,
                        contentColor = Turf950,
                    )
                }
            }

            Text("No New Inning Limit", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    0 to "Untimed",
                    75 to "1h 15m",
                    90 to "1h 30m",
                    100 to "1h 40m",
                    105 to "1h 45m",
                    110 to "1h 50m",
                    120 to "2h 00m",
                ).forEach { (mins, lbl) ->
                    FilterChip(
                        selected = nniMin == mins,
                        onClick = { nniMin = mins },
                        label = { Text(lbl) },
                    )
                }
            }

            Text("Drop-Dead Hard Stop (Optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    0 to "None",
                    90 to "1h 30m",
                    105 to "1h 45m",
                    115 to "1h 55m",
                    120 to "2h 00m",
                    135 to "2h 15m",
                ).forEach { (mins, lbl) ->
                    FilterChip(
                        selected = dropMin == mins,
                        onClick = { dropMin = mins },
                        label = { Text(lbl) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePrimaryButton(
                    text = if (firstPitchEpochMs > 0L) "Save Time Limits" else "Stamp First Pitch & Start Clock",
                    icon = if (firstPitchEpochMs > 0L) Icons.Rounded.Check else Icons.Rounded.Timer,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = { onApplyTimeLimitsAndStamp(nniMin, dropMin, false) },
                )
                if (firstPitchEpochMs > 0L) {
                    SmallActionPill(
                        text = "Re-Stamp Now",
                        icon = Icons.Rounded.Refresh,
                        onClick = { onApplyTimeLimitsAndStamp(nniMin, dropMin, true) },
                    )
                }
            }
        }
    }

    // 3. Home-Plate Ground-Rules & Umpire Meeting Checklist
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Plate Meeting Checklist (${plateChecked.size}/${FieldOpsReference.PLATE_MEETING_GROUND_RULES_CHECKLIST.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        SmallActionPill(
            text = "Reset",
            icon = Icons.Rounded.Refresh,
            onClick = {
                plateChecked = emptySet()
                prefs.edit().putStringSet("plate_checked_ids", emptySet()).apply()
            },
        )
    }

    FieldOpsReference.PLATE_MEETING_GROUND_RULES_CHECKLIST.forEach { (id, label) ->
        val on = id in plateChecked
        TonalListTile(
            onClick = {
                val next = if (on) plateChecked - id else plateChecked + id
                plateChecked = next
                prefs.edit().putStringSet("plate_checked_ids", next).apply()
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = on,
                    onCheckedChange = { checked ->
                        val next = if (checked) plateChecked + id else plateChecked - id
                        plateChecked = next
                        prefs.edit().putStringSet("plate_checked_ids", next).apply()
                    },
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (on) FontWeight.Normal else FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    ModernTextField(
        value = groundRulesNotes,
        onValueChange = {
            groundRulesNotes = it
            prefs.edit().putString("plate_ground_notes", it).apply()
        },
        label = "Field-Specific Ground Rules (e.g., Field 3 open dugout = 1 base, tree overhang = foul)",
        modifier = Modifier.fillMaxWidth(),
    )

    // 4. Phase II Wave 1: Active Game Rule Flip Card & Home-Team Game-Ball / Foul-Ball Tracker
    if (activeGame != null) {
        val r = activeGame.rules
        TonalListTile {
            Text(
                text = "Active Game Plate-Meeting Flip Card (${activeGame.away.shortName} @ ${activeGame.home.shortName})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            val mercyTxt = if (r.mercyRules.isEmpty()) "None" else r.mercyRules.joinToString(", ") { "${it.diff} after ${it.inning}" }
            val capTxt = if (r.runCapPerInning > 0) "${r.runCapPerInning} R/inn${if (r.uncappedFinalInning) " (Final open)" else ""}" else "Uncapped"
            Text(
                text = "• Format: ${r.innings} Innings • Lineup: ${r.lineupMode.uppercase()} • Re-Entry: ${if (r.allowReEntry) "Yes" else "No"}\n" +
                    "• Run Cap: $capTxt • Mercy: $mercyTxt\n" +
                    "• Courtesy Runner: ${if (r.courtesyRunner) "P/C Allowed" else "Off"} • Pitch Smart Limits: ${if (r.trackPitchLimits) "Active" else "Off"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Game-Ball & Out-of-Play Foul Counter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text(
                    text = "Track leather pearls handed to the plate umpire and foul balls still out of play.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusCapsule(
                text = "$gameBallsIssued PEARLS • $foulsOutPending OUT",
                containerColor = if (foulsOutPending > 0) StrikeAmber else BallEmerald,
                contentColor = Turf950,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmallActionPill(
                text = "+1 New Pearl",
                icon = Icons.Rounded.Add,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = {
                    gameBallsIssued += 1
                    prefs.edit().putInt("balls_issued_$ballKeySuffix", gameBallsIssued).apply()
                },
            )
            SmallActionPill(
                text = "+1 Foul Out of Play",
                containerColor = OutCrimson.copy(alpha = 0.2f),
                contentColor = OutCrimson,
                onClick = {
                    foulsOutPending += 1
                    prefs.edit().putInt("fouls_pending_$ballKeySuffix", foulsOutPending).apply()
                },
            )
            SmallActionPill(
                text = "✓ Foul Returned",
                enabled = foulsOutPending > 0,
                containerColor = BallEmerald.copy(alpha = 0.22f),
                onClick = {
                    foulsOutPending = (foulsOutPending - 1).coerceAtLeast(0)
                    prefs.edit().putInt("fouls_pending_$ballKeySuffix", foulsOutPending).apply()
                },
            )
            SmallActionPill(
                text = "Reset",
                onClick = {
                    gameBallsIssued = 2
                    foulsOutPending = 0
                    prefs.edit()
                        .putInt("balls_issued_$ballKeySuffix", 2)
                        .putInt("fouls_pending_$ballKeySuffix", 0)
                        .apply()
                },
            )
        }
    }
}

@Composable
private fun OfflineRulebookTab() {
    var query by remember { mutableStateOf("") }
    var codeFilter by remember { mutableStateOf("ALL") } // "ALL" | "MLB" | "LL" | "USSSA" | "NFHS" | "FP"
    var expandedId by remember { mutableStateOf(FieldOpsReference.RULE_TOPICS.first().id) }

    ModernTextField(
        value = query,
        onValueChange = { query = it },
        label = "Search dispute (e.g., infield fly, balk, catcher, 3rd strike, obstruction)",
        modifier = Modifier.fillMaxWidth(),
    )

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "ALL" to "Compare All",
            "LL" to "Little League",
            "USSSA" to "USSSA Travel",
            "NFHS" to "NFHS HS",
            "MLB" to "MLB / OBR",
            "FP" to "Fastpitch",
        ).forEach { (code, lbl) ->
            FilterChip(
                selected = codeFilter == code,
                onClick = { codeFilter = code },
                label = { Text(lbl) },
            )
        }
    }

    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) FieldOpsReference.RULE_TOPICS
        else FieldOpsReference.RULE_TOPICS.filter { t ->
            t.title.lowercase().contains(q) ||
                t.category.lowercase().contains(q) ||
                t.situationSummary.lowercase().contains(q) ||
                t.mlbRuling.lowercase().contains(q) ||
                t.littleLeagueRuling.lowercase().contains(q) ||
                t.nfhsHighSchoolRuling.lowercase().contains(q)
        }
    }

    filtered.forEach { topic ->
        val open = expandedId == topic.id || filtered.size == 1
        TonalListTile(onClick = { expandedId = if (expandedId == topic.id) "" else topic.id }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = topic.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                StatusCapsule(
                    text = topic.category,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = topic.situationSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (open) {
                Spacer(Modifier.height(6.dp))
                val rows = buildList {
                    if (codeFilter in listOf("ALL", "LL")) add("LITTLE LEAGUE" to topic.littleLeagueRuling)
                    if (codeFilter in listOf("ALL", "USSSA")) add("USSSA TRAVEL" to topic.usssaTravelRuling)
                    if (codeFilter in listOf("ALL", "NFHS")) add("NFHS HIGH SCHOOL" to topic.nfhsHighSchoolRuling)
                    if (codeFilter in listOf("ALL", "MLB")) add("MLB / MiLB (OBR)" to topic.mlbRuling)
                    if (codeFilter in listOf("ALL", "FP")) add("FASTPITCH" to topic.fastpitchRuling)
                }
                rows.forEach { (badge, text) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(text = text, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun BatLegalityCheckerTab() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(GEAR_PREFS, Context.MODE_PRIVATE) }
    var league by remember { mutableStateOf("LL_MAJORS") }
    var stamp by remember { mutableStateOf("USABAT") }
    var drop by remember { mutableIntStateOf(-10) }
    var barrel by remember { mutableStateOf("2_5_8") }
    var safetyChecked by remember {
        mutableStateOf(prefs.getStringSet("safety_checked_ids", emptySet())?.toSet() ?: emptySet())
    }

    val res = remember(league, stamp, drop, barrel) {
        FieldOpsReference.checkBatLegality(league, stamp, drop, barrel)
    }

    Text("1. League / Tournament Ruleset", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "LL_MAJORS" to "Little League (46/60)",
            "CAL_RIPKEN" to "Cal Ripken / Babe Ruth",
            "LL_5070_JR" to "LL 50/70 & Junior",
            "PONY" to "PONY (13U/14U)",
            "USSSA" to "USSSA Travel",
            "NFHS_HS" to "NFHS High School",
            "WOOD_ONLY" to "Wood-Bat Tourney",
            "FASTPITCH" to "Fastpitch Softball",
        ).forEach { (code, lbl) ->
            FilterChip(
                selected = league == code,
                onClick = {
                    league = code
                    if (code == "FASTPITCH") barrel = "2_1_4"
                },
                label = { Text(lbl) },
            )
        }
    }

    Text("2. Barrel Certification Stamp", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "USABAT" to "USA Baseball (USABat)",
            "USSSA_115" to "USSSA 1.15 BPF",
            "BBCOR" to "BBCOR .50",
            "WOOD" to "1-Piece Wood",
            "FP_120" to "Fastpitch 1.20 / USA",
        ).forEach { (code, lbl) ->
            FilterChip(selected = stamp == code, onClick = { stamp = code }, label = { Text(lbl) })
        }
    }

    Text("3. Barrel Diameter & Length-to-Weight Drop", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        listOf(
            "2_1_4" to "2 1/4\" Barrel",
            "2_5_8" to "2 5/8\" Standard",
            "2_3_4" to "2 3/4\" Big Barrel",
        ).forEach { (bCode, lbl) ->
            FilterChip(selected = barrel == bCode, onClick = { barrel = bCode }, label = { Text(lbl) })
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(-12, -10, -8, -5, -3).forEach { d ->
            FilterChip(selected = drop == d, onClick = { drop = d }, label = { Text("$d") })
        }
    }

    ExpressiveHeroCard {
        StatusCapsule(
            text = if (res.isLegal) "APPROVED FOR GAME PLAY" else "DO NOT STEP INTO BOX",
            containerColor = if (res.isLegal) BallEmerald else OutCrimson,
            contentColor = if (res.isLegal) Turf950 else Color.White,
        )
        Text(
            text = res.headline,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = res.explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = Turf100,
        )
        if (res.penaltyIfIllegal.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = res.penaltyIfIllegal,
                style = MaterialTheme.typography.labelMedium,
                color = Gold400,
                fontWeight = FontWeight.Bold,
            )
        }
    }

    // 4. Pre-Game Equipment & Dugout Safety Inspection Card
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Pre-Game Gear & Field Safety (${safetyChecked.size}/${FieldOpsReference.PRE_GAME_EQUIPMENT_SAFETY_CHECKLIST.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallActionPill(
                text = "Reset",
                icon = Icons.Rounded.Refresh,
                onClick = {
                    safetyChecked = emptySet()
                    prefs.edit().putStringSet("safety_checked_ids", emptySet()).apply()
                },
            )
            SmallActionPill(
                text = "Share Sign-Off",
                icon = Icons.Rounded.Share,
                containerColor = Gold400,
                contentColor = Turf950,
                onClick = {
                    val txt = buildString {
                        appendLine("🛡️ PRE-GAME EQUIPMENT & DUGOUT SAFETY INSPECTION (${safetyChecked.size}/${FieldOpsReference.PRE_GAME_EQUIPMENT_SAFETY_CHECKLIST.size} VERIFIED)")
                        FieldOpsReference.PRE_GAME_EQUIPMENT_SAFETY_CHECKLIST.forEach { (id, lbl) ->
                            appendLine("${if (id in safetyChecked) "[✓]" else "[ ]"} $lbl")
                        }
                    }.trim()
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, txt)
                    }
                    context.startActivity(Intent.createChooser(send, "Share Safety Inspection Sign-Off"))
                },
            )
        }
    }

    FieldOpsReference.PRE_GAME_EQUIPMENT_SAFETY_CHECKLIST.forEach { (id, label) ->
        val checked = id in safetyChecked
        TonalListTile(
            onClick = {
                val next = if (checked) safetyChecked - id else safetyChecked + id
                safetyChecked = next
                prefs.edit().putStringSet("safety_checked_ids", next).apply()
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { on ->
                        val next = if (on) safetyChecked + id else safetyChecked - id
                        safetyChecked = next
                        prefs.edit().putStringSet("safety_checked_ids", next).apply()
                    },
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (checked) FontWeight.Normal else FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun RelayCutWhiteboardTab() {
    var scenarioIdx by remember { mutableIntStateOf(0) }
    val scenario = FieldOpsReference.RELAY_SCENARIOS[scenarioIdx]
    val chalkPaths = remember { mutableStateListOf<List<Offset>>() }
    val activeChalk = remember { mutableStateListOf<Offset>() }
    val animProgress = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    fun lerpOffset(a: Offset, b: Offset, t: Float): Offset {
        val c = t.coerceIn(0f, 1f)
        return Offset(a.x + (b.x - a.x) * c, a.y + (b.y - a.y) * c)
    }

    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FieldOpsReference.RELAY_SCENARIOS.forEachIndexed { idx, sc ->
            FilterChip(
                selected = scenarioIdx == idx,
                onClick = {
                    scenarioIdx = idx
                    chalkPaths.clear()
                    scope.launch {
                        animProgress.snapTo(0f)
                        animProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 3200, easing = LinearEasing),
                        )
                    }
                },
                label = { Text(sc.title) },
            )
        }
    }

    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = scenario.coachingCue,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallActionPill(
                    text = if (animProgress.isRunning) "Animating..." else "▶ Animate 9",
                    icon = Icons.Rounded.PlayArrow,
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = {
                        scope.launch {
                            animProgress.snapTo(0f)
                            animProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 3200, easing = LinearEasing),
                            )
                        }
                    },
                )
                if (chalkPaths.isNotEmpty()) {
                    SmallActionPill(
                        text = "Erase",
                        icon = Icons.Rounded.Delete,
                        onClick = { chalkPaths.clear() },
                    )
                }
            }
        }

        val posTextPaint = remember {
            AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(7, 22, 16)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 24f
                textAlign = AndroidPaint.Align.CENTER
            }
        }
        val runnerTextPaint = remember {
            AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 19f
                textAlign = AndroidPaint.Align.CENTER
            }
        }

        val prog = animProgress.value.coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(276.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Turf900),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(scenario.id) {
                        detectDragGestures(
                            onDragStart = { pt ->
                                activeChalk.clear()
                                activeChalk.add(Offset(pt.x / size.width, pt.y / size.height))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                activeChalk.add(Offset(change.position.x / size.width, change.position.y / size.height))
                            },
                            onDragEnd = {
                                if (activeChalk.size > 1) chalkPaths.add(activeChalk.toList())
                                activeChalk.clear()
                            },
                        )
                    },
            ) {
                val w = size.width
                val h = size.height
                val home = Offset(w * 0.50f, h * 0.86f)
                val first = Offset(w * 0.70f, h * 0.58f)
                val second = Offset(w * 0.50f, h * 0.36f)
                val third = Offset(w * 0.30f, h * 0.58f)

                // Outfield fence arc + foul lines
                drawLine(Color.White.copy(alpha = 0.45f), home, Offset(w * 0.05f, h * 0.24f), strokeWidth = 2.5f)
                drawLine(Color.White.copy(alpha = 0.45f), home, Offset(w * 0.95f, h * 0.24f), strokeWidth = 2.5f)

                val infield = Path().apply {
                    moveTo(home.x, home.y)
                    lineTo(first.x, first.y)
                    lineTo(second.x, second.y)
                    lineTo(third.x, third.y)
                    close()
                }
                drawPath(infield, ClayDirt.copy(alpha = 0.55f))
                drawPath(infield, Color.White.copy(alpha = 0.6f), style = Stroke(width = 2f))

                val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                val sprintDash = PathEffect.dashPathEffect(floatArrayOf(7f, 7f), 0f)

                // Phase 1 (0..0.44): Ball travels off bat & all 9 defenders sprint to their cutoff/backup spots
                // Phase 2 (0.44..1.0): Throw travels through cutoff/relay chain
                val defenderT = (prog / 0.58f).coerceIn(0f, 1f)

                // Throw vector dotted relay chain (drawn progressively during throw phase)
                if (prog >= 0.36f && scenario.throwChain.size >= 2) {
                    for (i in 1 until scenario.throwChain.size) {
                        val a = Offset(scenario.throwChain[i - 1].x * w, scenario.throwChain[i - 1].y * h)
                        val b = Offset(scenario.throwChain[i].x * w, scenario.throwChain[i].y * h)
                        drawLine(Gold400.copy(alpha = 0.85f), a, b, strokeWidth = 4.5f, pathEffect = dash)
                    }
                }

                // Animated Base Runners (R)
                scenario.runnerRoutes.forEach { (rStart, rEnd) ->
                    val rNow = lerpOffset(rStart, rEnd, prog)
                    val rPt = Offset(rNow.x * w, rNow.y * h)
                    drawCircle(ProSapphireCol, radius = 14f, center = rPt)
                    drawContext.canvas.nativeCanvas.drawText("R", rPt.x, rPt.y + 6.5f, runnerTextPaint)
                }

                // Animated 9 Fielders sprinting from Pre-Pitch alignment -> Cutoff/Backup spot
                scenario.defenderPositions.forEach { (posCode, pair) ->
                    val baseStart = FieldOpsReference.BASE_DEFENSIVE_ALIGNMENT[posCode] ?: pair.first
                    val curNorm = lerpOffset(baseStart, pair.first, defenderT)
                    val startPt = Offset(baseStart.x * w, baseStart.y * h)
                    val pt = Offset(curNorm.x * w, curNorm.y * h)
                    // Draw defender sprint trail
                    drawLine(
                        color = Color.White.copy(alpha = 0.32f),
                        start = startPt,
                        end = pt,
                        strokeWidth = 2.5f,
                        pathEffect = sprintDash,
                    )
                    val isRelay = pair.second.contains("CUT", ignoreCase = true) ||
                        pair.second.contains("RELAY", ignoreCase = true) ||
                        pair.second.contains("COVER", ignoreCase = true) ||
                        pair.second.contains("WHEEL", ignoreCase = true)
                    drawCircle(Color.White, radius = 21f, center = pt)
                    drawCircle(if (isRelay) Gold400 else BallEmerald, radius = 18.5f, center = pt)
                    drawContext.canvas.nativeCanvas.drawText(posCode, pt.x, pt.y + 8f, posTextPaint)
                }

                // Animated Live Baseball Location (Hit phase -> Relay throw chain)
                val liveBallNorm = if (prog < 0.42f) {
                    val hitT = (prog / 0.42f).coerceIn(0f, 1f)
                    val origin = if (scenario.isBuntOrStealOrigin) Offset(0.50f, 0.85f) else Offset(0.50f, 0.86f)
                    lerpOffset(origin, scenario.ballPos, hitT)
                } else if (scenario.throwChain.size >= 2) {
                    val throwT = ((prog - 0.42f) / 0.58f).coerceIn(0f, 1f)
                    val segCount = scenario.throwChain.size - 1
                    val scaled = throwT * segCount
                    val segIdx = scaled.toInt().coerceIn(0, segCount - 1)
                    val localT = (scaled - segIdx).coerceIn(0f, 1f)
                    lerpOffset(scenario.throwChain[segIdx], scenario.throwChain[segIdx + 1], localT)
                } else {
                    scenario.ballPos
                }
                val ball = Offset(liveBallNorm.x * w, liveBallNorm.y * h)
                drawCircle(OutCrimson, radius = 12.5f, center = ball)
                drawCircle(Color.White, radius = 8.5f, center = ball)

                // Freehand coach chalk lines
                (chalkPaths + listOf(activeChalk)).forEach { pts ->
                    if (pts.size > 1) {
                        val p = Path().apply {
                            moveTo(pts.first().x * w, pts.first().y * h)
                            pts.drop(1).forEach { lineTo(it.x * w, it.y * h) }
                        }
                        drawPath(p, Color.Cyan, style = Stroke(width = 5.5f, cap = StrokeCap.Round))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Scrub:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Slider(
                value = prog,
                onValueChange = { v -> scope.launch { animProgress.snapTo(v) } },
                valueRange = 0f..1f,
                modifier = Modifier.weight(1f),
            )
            Text("${(prog * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold)
        }

        Text(
            text = "Tap ▶ Animate 9 to watch every defender sprint & back up, or draw chalk lines with your finger.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        scenario.defenderPositions.entries.forEach { (pos, pair) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = pos,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.width(30.dp),
                )
                Text(text = pair.second, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CoachGearAndMedBagTab() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(GEAR_PREFS, Context.MODE_PRIVATE) }
    var checkedSet by remember {
        mutableStateOf(prefs.getStringSet("checked_ids", emptySet())?.toSet() ?: emptySet())
    }
    var customRaw by remember {
        mutableStateOf(prefs.getString("custom_items", "").orEmpty())
    }
    var newItemInput by remember { mutableStateOf("") }

    val customItems = remember(customRaw) {
        customRaw.lines().map { it.trim() }.filter { it.isNotBlank() }.mapIndexed { idx, txt ->
            "custom_$idx" to txt
        }
    }
    val allItems = FieldOpsReference.DEFAULT_COACH_GEAR_CHECKLIST + customItems

    fun saveChecked(next: Set<String>) {
        checkedSet = next
        prefs.edit().putStringSet("checked_ids", next).apply()
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${checkedSet.count { id -> allItems.any { it.first == id } }} / ${allItems.size} Packed & Ready",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
        )
        SmallActionPill(
            text = "Reset for Next Game",
            icon = Icons.Rounded.Refresh,
            onClick = { saveChecked(emptySet()) },
        )
    }

    allItems.forEach { (id, label) ->
        val isChecked = id in checkedSet
        TonalListTile(
            onClick = {
                val next = if (isChecked) checkedSet - id else checkedSet + id
                saveChecked(next)
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = { on ->
                        saveChecked(if (on) checkedSet + id else checkedSet - id)
                    },
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isChecked) FontWeight.Normal else FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModernTextField(
            value = newItemInput,
            onValueChange = { newItemInput = it },
            label = "Add custom bag item",
            modifier = Modifier.weight(1f),
        )
        SmallActionPill(
            text = "Add",
            icon = Icons.Rounded.Add,
            containerColor = Gold400,
            contentColor = Turf950,
            enabled = newItemInput.isNotBlank(),
            onClick = {
                val clean = newItemInput.trim()
                if (clean.isNotBlank()) {
                    val updated = if (customRaw.isBlank()) clean else "$customRaw\n$clean"
                    customRaw = updated
                    prefs.edit().putString("custom_items", updated).apply()
                    newItemInput = ""
                }
            },
        )
    }
}
