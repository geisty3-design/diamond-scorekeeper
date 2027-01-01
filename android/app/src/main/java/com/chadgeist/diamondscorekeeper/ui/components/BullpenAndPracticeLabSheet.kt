package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.BullpenSessionLog
import com.chadgeist.diamondscorekeeper.domain.CageHittingSessionLog
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PracticePlanScript
import com.chadgeist.diamondscorekeeper.domain.PracticeStationBlock
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.BallparkDjController
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

private data class LiveBullpenPitch(
    val isStrike: Boolean,
    val pitchType: String,
    val mph: Int,
    val targetSpot: String = "", // "" = Free Throw, or "Up-In", "Up-Away", "Low-In", "Low-Away", "Back-Foot", "Heart"
    val hitTarget: Boolean = false,
)

/**
 * v12.0.0: 100% Real-Data Bullpen Session Logger & Timed Practice Plan Builder with Bluetooth Horn Timer:
 * - Zero pre-seeded sessions or calendar clutter — everything starts clean until you record a real session
 * - Bullpen pitches track separately from official game ERA/W-L while combining with real 7-day game workload
 * - Practice station timer automatically fires the stadium horn over a Bluetooth dugout speaker when blocks rotate
 */
@Composable
fun BullpenAndPracticeLabSheet(
    teams: List<TeamModel>,
    games: List<GameModel>,
    bullpenLogs: List<BullpenSessionLog>,
    cageLogs: List<CageHittingSessionLog> = emptyList(),
    practicePlans: List<PracticePlanScript>,
    initialTab: String = "bullpen", // "bullpen" | "poptime" | "speed" | "cage" | "practice"
    initialTeamId: String = "",
    onSaveBullpen: (BullpenSessionLog) -> Unit,
    onDeleteBullpen: (String) -> Unit,
    onSaveCage: (CageHittingSessionLog) -> Unit = {},
    onDeleteCage: (String) -> Unit = {},
    onRecordPlayerPopTime: (teamId: String?, playerId: String, popTimeSec: Double) -> Unit = { _, _, _ -> },
    onRecordPlayerSlideStep: (teamId: String?, playerId: String, slideStepSec: Double) -> Unit = { _, _, _ -> },
    onRecordPlayerBaseRunningSplit: (teamId: String?, playerId: String, splitKind: String, splitSec: Double, alsoLogToClinic: Boolean) -> Unit = { _, _, _, _, _ -> },
    onSavePracticePlan: (PracticePlanScript) -> Unit,
    onDeletePracticePlan: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by remember(initialTab) { mutableStateOf(initialTab) }

    ProBottomSheet(
        title = "Bullpen, Battery, Speed & Practice Lab",
        subtitle = "Target-Spot Bullpen, Pop-Time, Base-Running Splits, Cage BP & Horn Practice Timer",
        onDismiss = onDismiss,
    ) {
        SegmentedPillRow(
            options = listOf(
                "bullpen" to "Bullpen",
                "poptime" to "Pop",
                "speed" to "Speed",
                "cage" to "Cage",
                "practice" to "Practice",
            ),
            selected = tab,
            onSelect = { tab = it },
        )

        when (tab) {
            "bullpen" -> BullpenLoggerTabBody(
                teams = teams,
                games = games,
                bullpenLogs = bullpenLogs,
                initialTeamId = initialTeamId,
                onSaveBullpen = onSaveBullpen,
                onDeleteBullpen = onDeleteBullpen,
            )
            "poptime" -> CatcherPopTimeStopwatchTabBody(
                teams = teams,
                initialTeamId = initialTeamId,
                onRecordPlayerPopTime = onRecordPlayerPopTime,
                onRecordPlayerSlideStep = onRecordPlayerSlideStep,
            )
            "speed" -> BaseRunningStopwatchTabBody(
                teams = teams,
                initialTeamId = initialTeamId,
                onRecordPlayerBaseRunningSplit = onRecordPlayerBaseRunningSplit,
            )
            "cage" -> CageHittingLoggerTabBody(
                teams = teams,
                cageLogs = cageLogs,
                initialTeamId = initialTeamId,
                onSaveCage = onSaveCage,
                onDeleteCage = onDeleteCage,
            )
            else -> PracticeTimerAndBuilderTabBody(
                practicePlans = practicePlans,
                onSavePracticePlan = onSavePracticePlan,
                onDeletePracticePlan = onDeletePracticePlan,
            )
        }
    }
}

@Composable
private fun BullpenLoggerTabBody(
    teams: List<TeamModel>,
    games: List<GameModel>,
    bullpenLogs: List<BullpenSessionLog>,
    initialTeamId: String,
    onSaveBullpen: (BullpenSessionLog) -> Unit,
    onDeleteBullpen: (String) -> Unit,
) {
    var selectedTeamId by remember(teams) {
        mutableStateOf(
            teams.find { it.id == initialTeamId }?.id
                ?: teams.firstOrNull { it.mlbId == 0 }?.id
                ?: teams.firstOrNull()?.id
                ?: ""
        )
    }
    val activeTeam = teams.find { it.id == selectedTeamId }
    var selectedPitcherId by remember(activeTeam) {
        mutableStateOf(
            activeTeam?.players?.firstOrNull { it.primaryPos == "P" || it.secondaryPos.contains("P") }?.id
                ?: activeTeam?.players?.firstOrNull()?.id
                ?: ""
        )
    }
    val activePitcher = activeTeam?.players?.find { it.id == selectedPitcherId }

    var activePitchType by remember {
        mutableStateOf(if (activeTeam?.sport == "softball") "FAST" else "4SFB")
    }
    var moundDistFt by remember(activeTeam) {
        mutableIntStateOf(if (activeTeam?.sport == "softball") 43 else if (activeTeam?.mlbId ?: 0 > 0) 60 else 46)
    }
    var radarReleaseNano by remember { mutableLongStateOf(0L) }
    var lastRadarMph by remember { mutableIntStateOf(0) }
    var activeTargetSpot by remember { mutableStateOf("Low-Away") } // "" = Free Throw, or called catcher spot
    var bullpenDate by remember { mutableStateOf(ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())) }
    var sessionNotes by remember { mutableStateOf("") }
    val livePitches = remember { mutableStateListOf<LiveBullpenPitch>() }

    // Club & Pitcher selector
    if (teams.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            teams.forEach { tm ->
                FilterChip(
                    selected = tm.id == selectedTeamId,
                    onClick = { selectedTeamId = tm.id },
                    label = { Text(tm.shortName) },
                )
            }
        }
    }

    if (activeTeam != null && activeTeam.players.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            activeTeam.players.forEach { pl ->
                FilterChip(
                    selected = pl.id == selectedPitcherId,
                    onClick = { selectedPitcherId = pl.id },
                    label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}") },
                )
            }
        }
    }

    // Compute real 7-day game + bullpen throwing workload for selected pitcher
    val sevenDayCutoff = remember { LocalDate.now().minusDays(7).toString() }
    val gamePitches7d = remember(selectedPitcherId, games) {
        if (selectedPitcherId.isBlank()) 0
        else games.filter { it.date >= sevenDayCutoff }.sumOf { g ->
            val st = ScoreEngine.deriveGameState(g)
            (st.away.pitcherStats[selectedPitcherId]?.pitches ?: 0) +
                (st.home.pitcherStats[selectedPitcherId]?.pitches ?: 0)
        }
    }
    val bullpenPitches7d = remember(selectedPitcherId, bullpenLogs) {
        if (selectedPitcherId.isBlank()) 0
        else bullpenLogs.filter { it.pitcherId == selectedPitcherId && it.date >= sevenDayCutoff }.sumOf { it.pitches }
    }

    val totalCount = livePitches.size
    val strikeCount = livePitches.count { it.isStrike }
    val ballCount = totalCount - strikeCount
    val strikePct = if (totalCount > 0) (strikeCount * 100) / totalCount else 0
    val peakMph = livePitches.maxOfOrNull { it.mph } ?: 0
    val targetAttemptsCount = livePitches.count { it.targetSpot.isNotBlank() }
    val targetHitsCount = livePitches.count { it.targetSpot.isNotBlank() && it.hitTarget }
    val liveSpotAccText = if (targetAttemptsCount > 0) {
        "${((targetHitsCount * 100.0) / targetAttemptsCount).roundToInt()}% ($targetHitsCount/$targetAttemptsCount)"
    } else "—"
    val seasonCommand = remember(selectedPitcherId, bullpenLogs) {
        ScoreEngine.aggregateSeasonBullpenCommand(selectedPitcherId, bullpenLogs)
    }

    // Live Bullpen Scoreboard Banner
    ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusCapsule(
                    text = "PRACTICE BULLPEN • DOES NOT AFFECT GAME ERA",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = activePitcher?.let { "#${it.number} ${it.name}" } ?: "Select Pitcher",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "7-Day Real Workload: ${gamePitches7d}G + ${bullpenPitches7d + totalCount}BP = ${gamePitches7d + bullpenPitches7d + totalCount}P",
                    style = MaterialTheme.typography.labelSmall,
                    color = Turf100,
                )
                Text(
                    text = "Spot Command Today: $liveSpotAccText  •  Season: ${seasonCommand.commandAccuracyPctText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$totalCount P",
                    fontSize = 28.sp,
                    color = Gold400,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = "${strikeCount}S - ${ballCount}B ($strikePct%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = BallEmerald,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    DatePickerPillField(
        label = "Bullpen Session Date (Auto-skips Protected Wed/Thu/Fri/Sun)",
        dateIso = bullpenDate,
        onDateSelected = { picked ->
            bullpenDate = ScoreEngine.nextOpenPracticeDate(picked)
        },
        modifier = Modifier.fillMaxWidth(),
    )

    // Pitch Type & Optional Tap-Tap Pocket Radar Row
    TonalListTile {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val types = if (activeTeam?.sport == "softball") {
                Presets.SOFTBALL_PITCH_TYPES
            } else {
                Presets.BASEBALL_PITCH_TYPES
            }
            types.forEach { pt ->
                FilterChip(
                    selected = activePitchType == pt,
                    onClick = { activePitchType = pt },
                    label = { Text(pt) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(46 to "46ft", 50 to "50ft", 60 to "60.5ft", 43 to "43ft").forEach { (ft, lbl) ->
                    SmallActionPill(
                        text = lbl,
                        containerColor = if (moundDistFt == ft) Gold400 else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (moundDistFt == ft) Turf950 else MaterialTheme.colorScheme.onSurface,
                        onClick = { moundDistFt = ft },
                    )
                }
            }
            SmallActionPill(
                text = when {
                    radarReleaseNano > 0L -> "Tap Glove!"
                    lastRadarMph > 0 -> "${lastRadarMph} MPH"
                    else -> "Radar"
                },
                icon = Icons.Rounded.Speed,
                containerColor = if (radarReleaseNano > 0L) OutCrimson else BallEmerald.copy(alpha = 0.25f),
                contentColor = if (radarReleaseNano > 0L) Color.White else MaterialTheme.colorScheme.onSurface,
                onClick = {
                    if (radarReleaseNano == 0L) {
                        radarReleaseNano = System.nanoTime()
                    } else {
                        val sec = (System.nanoTime() - radarReleaseNano) / 1_000_000_000.0
                        radarReleaseNano = 0L
                        val exactDist = if (moundDistFt == 60) 60.5 else moundDistFt.toDouble()
                        if (sec in 0.22..1.60) {
                            lastRadarMph = ((exactDist / sec) * 0.681818 * 1.07).roundToInt().coerceIn(25, 105)
                        }
                    }
                },
            )
        }

        // Wave 6: Target-Spot Bullpen Command Grader (Call Spot -> Hit / Miss Accuracy %)
        Text(
            text = "Target-Spot Command Grader (Call Catcher Target):",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "Low-Away" to "Low-Away",
                "Low-In" to "Low-In",
                "Up-In" to "Up-In",
                "Up-Away" to "Up-Away",
                "Back-Foot" to "Back-Foot",
                "Heart" to "Middle",
                "" to "No Target (Free)",
            ).forEach { (key, lbl) ->
                FilterChip(
                    selected = activeTargetSpot == key,
                    onClick = { activeTargetSpot = key },
                    label = { Text(lbl) },
                )
            }
        }

        if (activeTargetSpot.isNotBlank()) {
            // 3-Button Target Command Grader: Hit Spot (Strike), Missed Spot (Strike), Missed Spot (Ball)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressivePrimaryButton(
                    text = "🎯 HIT $activeTargetSpot",
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1.25f),
                    onClick = {
                        livePitches.add(
                            LiveBullpenPitch(
                                isStrike = true,
                                pitchType = activePitchType,
                                mph = lastRadarMph,
                                targetSpot = activeTargetSpot,
                                hitTarget = true,
                            )
                        )
                        lastRadarMph = 0
                    },
                )
                SmallActionPill(
                    text = "Miss (Strike)",
                    containerColor = Gold400,
                    contentColor = Turf950,
                    onClick = {
                        livePitches.add(
                            LiveBullpenPitch(
                                isStrike = true,
                                pitchType = activePitchType,
                                mph = lastRadarMph,
                                targetSpot = activeTargetSpot,
                                hitTarget = false,
                            )
                        )
                        lastRadarMph = 0
                    },
                )
                SmallActionPill(
                    text = "Miss (Ball)",
                    containerColor = OutCrimson.copy(alpha = 0.22f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = {
                        livePitches.add(
                            LiveBullpenPitch(
                                isStrike = false,
                                pitchType = activePitchType,
                                mph = lastRadarMph,
                                targetSpot = activeTargetSpot,
                                hitTarget = false,
                            )
                        )
                        lastRadarMph = 0
                    },
                )
            }
        } else {
            // Classic Free-Throw STRIKE / BALL Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExpressivePrimaryButton(
                    text = "STRIKE (+1)",
                    containerColor = Gold400,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        livePitches.add(LiveBullpenPitch(true, activePitchType, lastRadarMph))
                        lastRadarMph = 0
                    },
                )
                ExpressivePrimaryButton(
                    text = "BALL (+1)",
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        livePitches.add(LiveBullpenPitch(false, activePitchType, lastRadarMph))
                        lastRadarMph = 0
                    },
                )
            }
        }

        ModernTextField(
            value = sessionNotes,
            onValueChange = { sessionNotes = it },
            label = "Coaching notes (optional, e.g. outer-half fastball command)",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmallActionPill(
                text = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = livePitches.isNotEmpty(),
                onClick = { if (livePitches.isNotEmpty()) livePitches.removeAt(livePitches.lastIndex) },
            )
            ExpressivePrimaryButton(
                text = "Save Bullpen Session ($totalCount P)",
                icon = Icons.Rounded.Check,
                enabled = activePitcher != null && totalCount > 0,
                modifier = Modifier.weight(1f),
                onClick = {
                    val p = activePitcher ?: return@ExpressivePrimaryButton
                    val tm = activeTeam ?: return@ExpressivePrimaryButton
                    val mix = livePitches.groupingBy { it.pitchType }.eachCount()
                        .entries.joinToString(" • ") { "${it.key}: ${it.value}" }
                    val spotSummary = livePitches.filter { it.targetSpot.isNotBlank() }
                        .groupBy { "${it.targetSpot} ${it.pitchType}" }
                        .entries
                        .joinToString(" • ") { (lbl, list) ->
                            val h = list.count { it.hitTarget }
                            val pct = ((h * 100.0) / list.size).roundToInt()
                            "$lbl $h/${list.size} ($pct%)"
                        }
                    onSaveBullpen(
                        BullpenSessionLog(
                            id = "bp_${System.currentTimeMillis()}",
                            date = bullpenDate,
                            teamId = tm.id,
                            teamShort = tm.shortName,
                            pitcherId = p.id,
                            pitcherNumber = p.number,
                            pitcherName = p.name,
                            pitches = totalCount,
                            strikes = strikeCount,
                            balls = ballCount,
                            peakMph = peakMph,
                            pitchMixSummary = mix,
                            notes = sessionNotes.trim(),
                            targetAttempts = targetAttemptsCount,
                            targetHits = targetHitsCount,
                            spotBreakdownSummary = spotSummary,
                        )
                    )
                    livePitches.clear()
                    sessionNotes = ""
                },
            )
        }
    }

    // Logged Bullpen History (100% Real Recorded Sessions Only)
    Text("Recorded Bullpen History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
    if (bullpenLogs.isEmpty()) {
        TonalListTile {
            Text(
                text = "No bullpen sessions logged yet — call a target spot or tap STRIKE / BALL above during your next bullpen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        bullpenLogs.forEach { log ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${log.date} • [${log.teamShort}] #${log.pitcherNumber} ${log.pitcherName}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        val mphTag = if (log.peakMph > 0) " • Peak ${log.peakMph} MPH" else ""
                        val spotTag = if (log.targetAttempts > 0) " • Spot Acc ${log.commandAccuracyPctText} (${log.targetHits}/${log.targetAttempts})" else ""
                        Text(
                            text = "${log.pitches} P (${log.strikes}S - ${log.balls}B • ${log.strikePct}% strikes)$spotTag$mphTag",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (log.spotBreakdownSummary.isNotBlank()) {
                            Text(
                                text = "🎯 ${log.spotBreakdownSummary}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (log.pitchMixSummary.isNotBlank()) {
                            Text(log.pitchMixSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (log.notes.isNotBlank()) {
                            Text(log.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    SmallActionPill(
                        text = "Del",
                        icon = Icons.Rounded.Delete,
                        onClick = { onDeleteBullpen(log.id) },
                    )
                }
            }
        }
    }
}

private data class ZonedCageSwing(
    val zone: Int,
    val outcome: String, // "LD" | "GB" | "POP" | "WHIFF"
)

@Composable
private fun CageHittingLoggerTabBody(
    teams: List<TeamModel>,
    cageLogs: List<CageHittingSessionLog>,
    initialTeamId: String,
    onSaveCage: (CageHittingSessionLog) -> Unit,
    onDeleteCage: (String) -> Unit,
) {
    var selectedTeamId by remember(teams) {
        mutableStateOf(
            teams.find { it.id == initialTeamId }?.id
                ?: teams.firstOrNull { it.mlbId == 0 }?.id
                ?: teams.firstOrNull()?.id
                ?: ""
        )
    }
    val activeTeam = teams.find { it.id == selectedTeamId }
    var selectedBatterId by remember(activeTeam) {
        mutableStateOf(activeTeam?.players?.firstOrNull()?.id ?: "")
    }
    val activeBatter = activeTeam?.players?.find { it.id == selectedBatterId }

    var sessionDate by remember {
        mutableStateOf(ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso()))
    }
    var protectedShiftNotice by remember { mutableStateOf("") }
    var drillMode by remember { mutableStateOf("Front Toss") }
    var targetZone by remember { mutableIntStateOf(5) } // 0 = All Zones, 1..9 = 9-Zone Target Pad
    var peakExitInput by remember { mutableStateOf("") }
    var roundNotes by remember { mutableStateOf("") }
    val swingEvents = remember { mutableStateListOf<ZonedCageSwing>() }

    if (teams.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            teams.forEach { tm ->
                FilterChip(
                    selected = tm.id == selectedTeamId,
                    onClick = { selectedTeamId = tm.id },
                    label = { Text(tm.shortName) },
                )
            }
        }
    }

    if (activeTeam != null && activeTeam.players.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            activeTeam.players.forEach { pl ->
                FilterChip(
                    selected = pl.id == selectedBatterId,
                    onClick = { selectedBatterId = pl.id },
                    label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}") },
                )
            }
        }
    }

    val totalSwings = swingEvents.size
    val ldCount = swingEvents.count { it.outcome == "LD" }
    val gbCount = swingEvents.count { it.outcome == "GB" }
    val popCount = swingEvents.count { it.outcome == "POP" }
    val whiffCount = swingEvents.count { it.outcome == "WHIFF" }
    val ldPct = if (totalSwings > 0) (ldCount * 100) / totalSwings else 0
    val hardPct = if (totalSwings > 0) ((ldCount + gbCount) * 100) / totalSwings else 0
    val targetLabel = if (targetZone in 1..9) {
        "Z$targetZone ${ScoreEngine.STRIKE_ZONE_9_LABELS[targetZone]}"
    } else {
        "All Zones"
    }

    ExpressiveHeroCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                StatusCapsule(
                    text = "9-ZONE CAGE & BP • SEPARATE FROM GAME AVG",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = activeBatter?.let { "#${it.number} ${it.name}" } ?: "Select Hitter",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "$drillMode • Target: $targetLabel • LD: $ldCount ($ldPct%) • Hard: $hardPct%",
                    style = MaterialTheme.typography.labelSmall,
                    color = Turf100,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("$totalSwings", fontSize = 28.sp, color = Gold400, fontWeight = FontWeight.Black)
                Text("Swings", style = MaterialTheme.typography.labelSmall, color = BallEmerald, fontWeight = FontWeight.Bold)
            }
        }
    }

    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DatePickerPillField(
                label = "Open Cage Session Date (Mon/Tue/Sat)",
                dateIso = sessionDate,
                onDateSelected = { picked ->
                    val safeDate = ScoreEngine.nextOpenPracticeDate(picked)
                    protectedShiftNotice = if (safeDate != picked) {
                        "Protected Wed/Thu/Fri/Sun day — shifted to open day $safeDate"
                    } else {
                        ""
                    }
                    sessionDate = safeDate
                },
                modifier = Modifier.weight(1f),
            )
            StatusCapsule(
                text = "OPEN DAYS ONLY",
                containerColor = BallEmerald,
                contentColor = Turf950,
            )
        }
        if (protectedShiftNotice.isNotBlank()) {
            Text(
                text = protectedShiftNotice,
                style = MaterialTheme.typography.labelSmall,
                color = Gold400,
                fontWeight = FontWeight.Bold,
            )
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("Tee Work", "Front Toss", "Machine BP", "Live BP").forEach { mode ->
                FilterChip(
                    selected = drillMode == mode,
                    onClick = { drillMode = mode },
                    label = { Text(mode) },
                )
            }
        }

        // 9-Zone Tee & Front-Toss Target Pad
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "9-Zone Target Pad ($targetLabel)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            FilterChip(
                selected = targetZone == 0,
                onClick = { targetZone = 0 },
                label = { Text("All Zones (Unzoned)") },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Turf950)
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (rowIdx in 0..2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (colIdx in 0..2) {
                        val z = rowIdx * 3 + colIdx + 1
                        val zSwings = swingEvents.count { it.zone == z }
                        val zBarrels = swingEvents.count { it.zone == z && it.outcome == "LD" }
                        val isSelected = targetZone == z
                        val cellBg = when {
                            isSelected -> Gold400.copy(alpha = 0.28f)
                            zSwings > 0 && zBarrels * 2 >= zSwings -> BallEmerald.copy(alpha = 0.22f)
                            zSwings > 0 -> Color.White.copy(alpha = 0.09f)
                            else -> Color.White.copy(alpha = 0.04f)
                        }
                        val borderCol = if (isSelected) Gold400 else Color.White.copy(alpha = 0.24f)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(cellBg)
                                .border(if (isSelected) 2.dp else 1.dp, borderCol, RoundedCornerShape(10.dp))
                                .clickable { targetZone = z }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Z$z • ${ScoreEngine.STRIKE_ZONE_9_LABELS[z]}",
                                    fontSize = 10.sp,
                                    color = if (isSelected) Gold400 else Turf100,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (zSwings > 0) "$zBarrels/$zSwings LD" else "Tap",
                                    fontSize = 12.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpressivePrimaryButton(
                text = "🔥 Line Drive ($ldCount)",
                containerColor = Gold400,
                contentColor = Turf950,
                modifier = Modifier.weight(1f),
                onClick = { swingEvents.add(ZonedCageSwing(targetZone, "LD")) },
            )
            ExpressivePrimaryButton(
                text = "⚡ Hard GB ($gbCount)",
                containerColor = BallEmerald,
                contentColor = Turf950,
                modifier = Modifier.weight(1f),
                onClick = { swingEvents.add(ZonedCageSwing(targetZone, "GB")) },
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExpressivePrimaryButton(
                text = "☁️ Pop/Roll ($popCount)",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                onClick = { swingEvents.add(ZonedCageSwing(targetZone, "POP")) },
            )
            ExpressivePrimaryButton(
                text = "💨 Whiff ($whiffCount)",
                containerColor = OutCrimson.copy(alpha = 0.85f),
                contentColor = Color.White,
                modifier = Modifier.weight(1f),
                onClick = { swingEvents.add(ZonedCageSwing(targetZone, "WHIFF")) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModernTextField(
                value = peakExitInput,
                onValueChange = { peakExitInput = it.filter(Char::isDigit).take(3) },
                label = "Peak Exit MPH (opt)",
                modifier = Modifier.width(150.dp),
            )
            ModernTextField(
                value = roundNotes,
                onValueChange = { roundNotes = it },
                label = "Cage cue (e.g. staying inside outer pitch)",
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmallActionPill(
                text = "Undo",
                icon = Icons.Rounded.Undo,
                enabled = swingEvents.isNotEmpty(),
                onClick = { if (swingEvents.isNotEmpty()) swingEvents.removeAt(swingEvents.lastIndex) },
            )
            ExpressivePrimaryButton(
                text = "Save Cage Round ($totalSwings Swings)",
                icon = Icons.Rounded.Check,
                enabled = activeBatter != null && totalSwings > 0,
                modifier = Modifier.weight(1f),
                onClick = {
                    val b = activeBatter ?: return@ExpressivePrimaryButton
                    val tm = activeTeam ?: return@ExpressivePrimaryButton
                    val zSwingsMap = (1..9).mapNotNull { z ->
                        val cnt = swingEvents.count { it.zone == z }
                        if (cnt > 0) z to cnt else null
                    }.toMap()
                    val zBarrelsMap = (1..9).mapNotNull { z ->
                        val cnt = swingEvents.count { it.zone == z && it.outcome == "LD" }
                        if (cnt > 0) z to cnt else null
                    }.toMap()
                    onSaveCage(
                        CageHittingSessionLog(
                            id = "cage_${System.currentTimeMillis()}",
                            date = ScoreEngine.nextOpenPracticeDate(sessionDate),
                            teamId = tm.id,
                            teamShort = tm.shortName,
                            batterId = b.id,
                            batterNumber = b.number,
                            batterName = b.name,
                            totalSwings = totalSwings,
                            lineDrivesBarrels = ldCount,
                            hardGrounders = gbCount,
                            popUpsRollOvers = popCount,
                            whiffs = whiffCount,
                            peakExitMph = peakExitInput.toIntOrNull() ?: 0,
                            drillMode = drillMode,
                            notes = roundNotes.trim(),
                            targetZone = targetZone,
                            zoneSwings = zSwingsMap,
                            zoneBarrels = zBarrelsMap,
                        )
                    )
                    swingEvents.clear()
                    peakExitInput = ""
                    roundNotes = ""
                },
            )
        }
    }

    Text("Recorded Cage & BP History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
    if (cageLogs.isEmpty()) {
        TonalListTile {
            Text(
                text = "No batting-cage rounds logged yet — tap a strike zone (Z1–Z9) and log Line Drive / Hard GB above.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        cageLogs.forEach { log ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val targetBadge = if (log.targetZone in 1..9) {
                            " • Target Z${log.targetZone} (${ScoreEngine.STRIKE_ZONE_9_LABELS[log.targetZone]})"
                        } else ""
                        Text(
                            text = "${log.date} • [${log.teamShort}] #${log.batterNumber} ${log.batterName} (${log.drillMode}$targetBadge)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        val evTag = if (log.peakExitMph > 0) " • Peak ${log.peakExitMph} MPH EV" else ""
                        Text(
                            text = "${log.totalSwings} Swings • ${log.lineDrivePct}% Line Drives (${log.lineDrivesBarrels} LD, ${log.hardGrounders} GB, ${log.popUpsRollOvers} Pop, ${log.whiffs} Whiff)$evTag",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (log.zoneSwings.isNotEmpty()) {
                            val zSummary = log.zoneSwings.entries
                                .sortedBy { it.key }
                                .joinToString("  •  ") { (z, sw) ->
                                    "Z$z ${log.zoneBarrels[z] ?: 0}/$sw LD"
                                }
                            Text(
                                text = "9-Zone Breakdown: $zSummary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (log.notes.isNotBlank()) {
                            Text(log.notes, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    SmallActionPill(
                        text = "Del",
                        icon = Icons.Rounded.Delete,
                        onClick = { onDeleteCage(log.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PracticeTimerAndBuilderTabBody(
    practicePlans: List<PracticePlanScript>,
    onSavePracticePlan: (PracticePlanScript) -> Unit,
    onDeletePracticePlan: (String) -> Unit,
) {
    val context = LocalContext.current

    // Live Station Countdown State
    var runningPlan by remember { mutableStateOf<PracticePlanScript?>(null) }
    var currentBlockIdx by remember { mutableIntStateOf(0) }
    var remainingSec by remember { mutableIntStateOf(0) }
    var timerPaused by remember { mutableStateOf(true) }

    LaunchedEffect(runningPlan, currentBlockIdx, timerPaused) {
        val plan = runningPlan ?: return@LaunchedEffect
        if (timerPaused || plan.blocks.isEmpty()) return@LaunchedEffect
        while (!timerPaused && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
            if (remainingSec == 60) {
                // 1-minute station wrap-up alert chime
                BallparkDjController.playStinger(context, "charge", "⏱ 1 MINUTE LEFT IN STATION!")
            } else if (remainingSec == 0) {
                // Blast stadium horn over Bluetooth dugout speaker on station rotation!
                BallparkDjController.playStinger(context, "hr_horn", "🚨 ROTATE STATIONS!")
                if (currentBlockIdx + 1 < plan.blocks.size) {
                    currentBlockIdx += 1
                    remainingSec = plan.blocks[currentBlockIdx].durationMin * 60
                } else {
                    timerPaused = true
                }
            }
        }
    }

    // 1. Live On-Field Bluetooth Horn Countdown Card (when a plan is loaded)
    runningPlan?.let { active ->
        val curBlk = active.blocks.getOrNull(currentBlockIdx)
        val nextBlk = active.blocks.getOrNull(currentBlockIdx + 1)
        ExpressiveHeroCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusCapsule(
                    text = "STATION ${currentBlockIdx + 1} OF ${active.blocks.size}",
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
                SmallActionPill(
                    text = "🔊 Horn",
                    containerColor = Color.White.copy(alpha = 0.18f),
                    contentColor = Color.White,
                    onClick = { BallparkDjController.playStinger(context, "hr_horn", "🚨 ROTATE STATIONS!") },
                )
            }
            Text(
                text = curBlk?.title ?: active.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "%02d:%02d".format(remainingSec / 60, remainingSec % 60),
                fontSize = 44.sp,
                color = Gold400,
                fontWeight = FontWeight.Black,
            )
            if (nextBlk != null) {
                Text(
                    text = "On Deck: ${nextBlk.title} (${nextBlk.durationMin}m)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Turf100,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallActionPill(
                    text = if (timerPaused) "Start Clock" else "Pause",
                    icon = if (timerPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    containerColor = BallEmerald,
                    contentColor = Turf950,
                    onClick = { timerPaused = !timerPaused },
                )
                SmallActionPill(
                    text = "+1m",
                    containerColor = Color.White.copy(alpha = 0.16f),
                    contentColor = Color.White,
                    onClick = { remainingSec += 60 },
                )
                if (nextBlk != null) {
                    SmallActionPill(
                        text = "Next Station",
                        icon = Icons.Rounded.SkipNext,
                        containerColor = Gold400,
                        contentColor = Turf950,
                        onClick = {
                            BallparkDjController.playStinger(context, "hr_horn", "🚨 ROTATE STATIONS!")
                            currentBlockIdx += 1
                            remainingSec = nextBlk.durationMin * 60
                        },
                    )
                }
            }
        }
    }

    // 2. Manual Practice Plan Builder
    var planTitle by remember { mutableStateOf("") }
    var planDate by remember { mutableStateOf(ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())) }
    var stationName by remember { mutableStateOf("") }
    var stationMin by remember { mutableStateOf("15") }
    var stationFocus by remember { mutableStateOf("") }
    val draftBlocks = remember { mutableStateListOf<PracticeStationBlock>() }

    val protectedDayNote = remember(planDate) { ScoreEngine.isProtectedScheduleDay(planDate) }

    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Protected-Day Practice Script Builder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
            StatusCapsule(text = "MON • TUE • SAT", containerColor = BallEmerald, contentColor = Turf950)
        }

        // Wave 9: 1-Tap 60-Min & 90-Min Multi-Station Preset Scripts
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "60_INFIELD_CUTOFFS" to "⚡ 60m IF & Cutoffs",
                "90_FOUR_STATION" to "⚡ 90m 4-Station Script",
                "60_FASTPITCH_SHORT" to "⚡ 60m Fastpitch Slap/Def",
            ).forEach { (tplCode, tplLbl) ->
                SmallActionPill(
                    text = tplLbl,
                    containerColor = Gold400.copy(alpha = 0.25f),
                    onClick = {
                        val tpl = ScoreEngine.buildPresetPracticeScript(tplCode, planDate)
                        planTitle = tpl.title
                        planDate = tpl.date
                        draftBlocks.clear()
                        draftBlocks.addAll(tpl.blocks)
                    },
                )
            }
        }

        ModernTextField(
            value = planTitle,
            onValueChange = { planTitle = it },
            label = "Practice Title (e.g. Saturday 90-Min Infield & Situational)",
            modifier = Modifier.fillMaxWidth(),
        )
        DatePickerPillField(
            label = "Practice Date (Auto-skips Protected Wed/Thu/Fri/Sun)",
            dateIso = planDate,
            onDateSelected = { picked -> planDate = ScoreEngine.nextOpenPracticeDate(picked) },
        )
        if (protectedDayNote != null) {
            Text(
                text = "Protected Day Reminder: $protectedDayNote — shifted to ${ScoreEngine.nextOpenPracticeDate(planDate)}.",
                style = MaterialTheme.typography.labelSmall,
                color = OutCrimson,
                fontWeight = FontWeight.Bold,
            )
        }

        // Optional 1-tap drill block adders (only added when explicitly tapped!)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                Triple("Dynamic Warmup & Bands", 10, "High knees, hip openers, arm circles"),
                Triple("Throwing Progression & Long Toss", 12, "4-seam grip, chest-high relay targets"),
                Triple("3-Station IF / OF / Cage Rotation", 30, "10m per station • Quick horn transitions"),
                Triple("1st & 3rd + Bunt Coverage Live", 18, "Cut-off communication & P backing up Home"),
                Triple("2-Out Situational Baserunning", 10, "Home-to-1B & Dirt-Ball Reads"),
            ).forEach { (t, mins, note) ->
                SmallActionPill(
                    text = "+ ${t.take(16)} (${mins}m)",
                    onClick = {
                        draftBlocks.add(
                            PracticeStationBlock("blk_${System.nanoTime()}", t, mins, note)
                        )
                    },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ModernTextField(
                value = stationName,
                onValueChange = { stationName = it },
                label = "Custom Station",
                modifier = Modifier.weight(1.5f),
            )
            ModernTextField(
                value = stationMin,
                onValueChange = { stationMin = it.filter(Char::isDigit).take(2) },
                label = "Min",
                modifier = Modifier.width(68.dp),
            )
            SmallActionPill(
                text = "Add",
                icon = Icons.Rounded.Add,
                containerColor = Gold400,
                contentColor = Turf950,
                enabled = stationName.isNotBlank(),
                onClick = {
                    draftBlocks.add(
                        PracticeStationBlock(
                            id = "blk_${System.nanoTime()}",
                            title = stationName.trim(),
                            durationMin = (stationMin.toIntOrNull() ?: 12).coerceIn(1, 90),
                            focusNotes = stationFocus.trim(),
                        )
                    )
                    stationName = ""
                    stationFocus = ""
                },
            )
        }

        draftBlocks.forEachIndexed { idx, blk ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${idx + 1}. ${blk.title} (${blk.durationMin}m)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                SmallActionPill(text = "×", onClick = { draftBlocks.removeAt(idx) })
            }
        }

        ExpressivePrimaryButton(
            text = "Save Practice Script (${draftBlocks.sumOf { it.durationMin }} Min)",
            icon = Icons.Rounded.Check,
            enabled = draftBlocks.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val saved = PracticePlanScript(
                    id = "prac_${System.currentTimeMillis()}",
                    title = planTitle.trim().ifBlank { "Practice Plan (${draftBlocks.sumOf { it.durationMin }}m)" },
                    date = planDate,
                    blocks = draftBlocks.toList(),
                )
                onSavePracticePlan(saved)
                runningPlan = saved
                currentBlockIdx = 0
                remainingSec = (saved.blocks.firstOrNull()?.durationMin ?: 10) * 60
                timerPaused = true
                draftBlocks.clear()
                planTitle = ""
            },
        )
    }

    // 3. Saved Practice Plans
    if (practicePlans.isNotEmpty()) {
        Text("Saved Practice Plans", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        practicePlans.forEach { p ->
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = "${p.date} • ${p.blocks.size} Stations • ${p.totalMinutes} Min Total",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SmallActionPill(
                            text = "Timer",
                            icon = Icons.Rounded.PlayArrow,
                            containerColor = BallEmerald,
                            contentColor = Turf950,
                            onClick = {
                                runningPlan = p
                                currentBlockIdx = 0
                                remainingSec = (p.blocks.firstOrNull()?.durationMin ?: 10) * 60
                                timerPaused = false
                            },
                        )
                        SmallActionPill(
                            text = "PDF",
                            icon = Icons.Rounded.PictureAsPdf,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = { sharePracticePlanPdf(context, p) },
                        )
                        SmallActionPill(
                            text = "×",
                            onClick = { onDeletePracticePlan(p.id) },
                        )
                    }
                }
            }
        }
    }
}

private fun sharePracticePlanPdf(context: Context, plan: PracticePlanScript) {
    runCatching {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(612, 792, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas
        c.drawColor(AndroidColor.WHITE)

        val hdrBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(11, 38, 27) }
        c.drawRoundRect(RectF(28f, 24f, 584f, 96f), 12f, 12f, hdrBg)

        val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(243, 190, 88)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 11f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 20f
        }
        c.drawText("ASSISTANT COACH PRACTICE STATION SHEET  •  ${plan.date}", 44f, 48f, goldPaint)
        c.drawText("${plan.title} (${plan.totalMinutes} Min)", 44f, 76f, titlePaint)

        var y = 132f
        var elapsed = 0
        val rowBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(15, 23, 42)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 13.5f
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(71, 85, 105)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 11.5f
        }

        plan.blocks.forEachIndexed { idx, blk ->
            val window = "%02d:%02d – %02d:%02d".format(
                elapsed / 60,
                elapsed % 60,
                (elapsed + blk.durationMin) / 60,
                (elapsed + blk.durationMin) % 60,
            )
            elapsed += blk.durationMin

            c.drawRoundRect(
                RectF(28f, y - 18f, 584f, y + 36f),
                10f,
                10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.rgb(241, 245, 249) },
            )
            c.drawText("STATION ${idx + 1} (${blk.durationMin}m • $window):  ${blk.title}", 42f, y + 2f, rowBold)
            if (blk.focusNotes.isNotBlank()) {
                c.drawText("Focus: ${blk.focusNotes}", 42f, y + 22f, subPaint)
            }
            y += 66f
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "PracticePlan_${plan.date}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, plan.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share Assistant Coach Practice PDF"))
    }
}

/**
 * v23.0.0 Wave 6: Catcher Pop-Time Dual-Tap Stopwatch (`Glove-to-Tag` Split Timer).
 * Tap 1 when pitch pops the catcher's mitt -> Tap 2 when the tag hits 2B (or 3B),
 * saving real `2.08s`-style pop times directly onto the catcher's player profile!
 */
@Composable
fun CatcherPopTimeQuickSheet(
    teams: List<TeamModel>,
    initialTeamId: String = "",
    initialCatcherId: String = "",
    initialPitcherId: String = "",
    onRecordPlayerPopTime: (teamId: String?, playerId: String, popTimeSec: Double) -> Unit,
    onRecordPlayerSlideStep: (teamId: String?, playerId: String, slideStepSec: Double) -> Unit = { _, _, _ -> },
    onDismiss: () -> Unit,
) {
    ProBottomSheet(
        title = "Battery Pop-Time & Slide-Step Stopwatch",
        subtitle = "Time Catcher Mitt→2B Tag & Pitcher 1st-Move→Mitt Delivery • Saves to Player Profiles",
        onDismiss = onDismiss,
    ) {
        CatcherPopTimeStopwatchTabBody(
            teams = teams,
            initialTeamId = initialTeamId,
            initialCatcherId = initialCatcherId,
            initialPitcherId = initialPitcherId,
            onRecordPlayerPopTime = onRecordPlayerPopTime,
            onRecordPlayerSlideStep = onRecordPlayerSlideStep,
        )
    }
}

@Composable
private fun CatcherPopTimeStopwatchTabBody(
    teams: List<TeamModel>,
    initialTeamId: String,
    initialCatcherId: String = "",
    initialPitcherId: String = "",
    onRecordPlayerPopTime: (teamId: String?, playerId: String, popTimeSec: Double) -> Unit,
    onRecordPlayerSlideStep: (teamId: String?, playerId: String, slideStepSec: Double) -> Unit = { _, _, _ -> },
) {
    var timerRole by remember { mutableStateOf("POP") } // "POP" (Catcher Mitt->Bag) | "SLIDE" (Pitcher Move->Mitt)
    var selectedTeamId by remember(teams, initialTeamId) {
        mutableStateOf(
            teams.find { it.id == initialTeamId }?.id
                ?: teams.firstOrNull { it.mlbId == 0 }?.id
                ?: teams.firstOrNull()?.id
                ?: ""
        )
    }
    val activeTeam = teams.find { it.id == selectedTeamId }
    val catchersFirst = remember(activeTeam) {
        activeTeam?.players?.sortedBy {
            if (it.primaryPos == "C" || it.secondaryPos.contains("C")) 0 else 1
        }.orEmpty()
    }
    val pitchersFirst = remember(activeTeam) {
        activeTeam?.players?.sortedBy {
            if (it.primaryPos == "P" || it.secondaryPos.contains("P")) 0 else 1
        }.orEmpty()
    }
    var selectedCatcherId by remember(activeTeam, initialCatcherId) {
        mutableStateOf(
            catchersFirst.find { it.id == initialCatcherId }?.id
                ?: catchersFirst.firstOrNull()?.id
                ?: ""
        )
    }
    var selectedPitcherId by remember(activeTeam, initialPitcherId) {
        mutableStateOf(
            pitchersFirst.find { it.id == initialPitcherId }?.id
                ?: pitchersFirst.firstOrNull()?.id
                ?: ""
        )
    }
    val activeCatcher = catchersFirst.find { it.id == selectedCatcherId }
    val activePitcher = pitchersFirst.find { it.id == selectedPitcherId }
    val activeAthlete = if (timerRole == "SLIDE") activePitcher else activeCatcher

    var targetBase by remember { mutableStateOf("2B") } // "2B" | "3B"
    var running by remember { mutableStateOf(false) }
    var mittPopNano by remember { mutableLongStateOf(0L) }
    var liveElapsedMs by remember { mutableLongStateOf(0L) }
    var lastSplitSec by remember { mutableDoubleStateOf(0.0) }
    val sessionReps = remember { mutableStateListOf<Pair<String, Double>>() } // (label, seconds)

    LaunchedEffect(running) {
        while (running) {
            liveElapsedMs = (System.nanoTime() - mittPopNano) / 1_000_000L
            delay(20L)
        }
    }

    SegmentedPillRow(
        options = listOf(
            "POP" to "Catcher Pop Time",
            "SLIDE" to "Pitcher Slide-Step",
        ),
        selected = timerRole,
        onSelect = {
            running = false
            lastSplitSec = 0.0
            timerRole = it
        },
    )

    if (teams.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            teams.forEach { tm ->
                FilterChip(
                    selected = tm.id == selectedTeamId,
                    onClick = { selectedTeamId = tm.id },
                    label = { Text(tm.shortName) },
                )
            }
        }
    }

    val roleRoster = if (timerRole == "SLIDE") pitchersFirst else catchersFirst
    if (roleRoster.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            roleRoster.forEach { pl ->
                val isSel = if (timerRole == "SLIDE") pl.id == selectedPitcherId else pl.id == selectedCatcherId
                val badge = if (timerRole == "SLIDE") {
                    if (pl.primaryPos == "P" || pl.secondaryPos.contains("P")) " (P)" else ""
                } else {
                    if (pl.primaryPos == "C" || pl.secondaryPos.contains("C")) " (C)" else ""
                }
                FilterChip(
                    selected = isSel,
                    onClick = {
                        if (timerRole == "SLIDE") selectedPitcherId = pl.id else selectedCatcherId = pl.id
                    },
                    label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}$badge") },
                )
            }
        }
    }

    if (timerRole == "POP") {
        SegmentedPillRow(
            options = listOf(
                "2B" to "Throw to 2B",
                "3B" to "Throw to 3B",
            ),
            selected = targetBase,
            onSelect = { targetBase = it },
        )
    }

    // Combined Battery Steal-Defense Window (100% real measured times; "—" until both are timed!)
    val bestSlideVal = activePitcher?.bestSlideStepSec ?: 0.0
    val bestPopVal = activeCatcher?.bestPopTimeSec ?: 0.0
    TonalListTile {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Combined Battery Steal-Defense Window", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                val slideTxt = if (bestSlideVal > 0.0) String.format(Locale.US, "%.2fs", bestSlideVal) else "—"
                val popTxt = if (bestPopVal > 0.0) String.format(Locale.US, "%.2fs", bestPopVal) else "—"
                Text(
                    text = "Slide-Step ($slideTxt) + Catcher Pop ($popTxt)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val totalWindow = if (bestSlideVal > 0.0 && bestPopVal > 0.0) bestSlideVal + bestPopVal else 0.0
            StatusCapsule(
                text = if (totalWindow > 0.0) String.format(Locale.US, "%.2fs TOTAL", totalWindow) else "—",
                containerColor = when {
                    totalWindow <= 0.0 -> MaterialTheme.colorScheme.surfaceContainerHighest
                    totalWindow <= 3.35 -> BallEmerald
                    totalWindow <= 3.60 -> Gold400
                    else -> OutCrimson
                },
                contentColor = if (totalWindow > 3.60) Color.White else if (totalWindow > 0.0) Turf950 else MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    val displaySec = if (running) liveElapsedMs / 1000.0 else lastSplitSec
    val bestProfileText = if (timerRole == "SLIDE") {
        bestSlideVal.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.2fs", it) } ?: "—"
    } else {
        bestPopVal.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.2fs", it) } ?: "—"
    }
    val sessionAvgText = if (sessionReps.isNotEmpty()) {
        String.format(Locale.US, "%.2fs", sessionReps.map { it.second }.average())
    } else "—"

    // Giant Blind-Thumb Dual-Tap Pad
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (running) OutCrimson else Turf950)
            .clickable {
                if (!running) {
                    mittPopNano = System.nanoTime()
                    liveElapsedMs = 0L
                    running = true
                } else {
                    val sec = ((System.nanoTime() - mittPopNano) / 1_000_000_000.0)
                    running = false
                    val minValid = if (timerRole == "SLIDE") 0.55 else 0.80
                    if (sec in minValid..6.50) {
                        lastSplitSec = sec
                        val repTag = if (timerRole == "SLIDE") "Slide" else targetBase
                        sessionReps.add(0, repTag to sec)
                    }
                }
            }
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusCapsule(
                text = when {
                    running && timerRole == "SLIDE" -> "TAP 2 ON CATCHER MITT POP!"
                    running -> "TAP 2 WHEN TAG HITS $targetBase!"
                    timerRole == "SLIDE" -> "TAP 1 ON PITCHER 1ST MOVE"
                    else -> "TAP 1 ON MITT POP"
                },
                containerColor = if (running) Color.White else Gold400,
                contentColor = Turf950,
            )
            Text(
                text = if (displaySec > 0.0 || running) String.format(Locale.US, "%.2fs", displaySec) else "0.00s",
                fontSize = 42.sp,
                color = Color.White,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = "${activeAthlete?.let { "#${it.number} ${it.name}" } ?: "Select Athlete"}  •  Profile Best: $bestProfileText  •  Session Avg: $sessionAvgText",
                style = MaterialTheme.typography.labelSmall,
                color = Turf100,
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExpressivePrimaryButton(
            text = if (lastSplitSec > 0.0 && activeAthlete != null) {
                val kindLbl = if (timerRole == "SLIDE") "Slide-Step" else "Pop"
                "Save ${String.format(Locale.US, "%.2fs", lastSplitSec)} $kindLbl to #${activeAthlete.number} ${activeAthlete.name.substringAfterLast(' ')}"
            } else {
                "Time a Rep Above to Save"
            },
            icon = Icons.Rounded.Check,
            enabled = !running && lastSplitSec > 0.0 && activeAthlete != null,
            containerColor = BallEmerald,
            contentColor = Turf950,
            modifier = Modifier.weight(1f),
            onClick = {
                val pl = activeAthlete ?: return@ExpressivePrimaryButton
                if (timerRole == "SLIDE") {
                    onRecordPlayerSlideStep(activeTeam?.id, pl.id, lastSplitSec)
                } else {
                    onRecordPlayerPopTime(activeTeam?.id, pl.id, lastSplitSec)
                }
            },
        )
        if (lastSplitSec > 0.0 || sessionReps.isNotEmpty()) {
            SmallActionPill(
                text = "Reset",
                icon = Icons.Rounded.Undo,
                onClick = {
                    running = false
                    lastSplitSec = 0.0
                    sessionReps.clear()
                },
            )
        }
    }

    if (sessionReps.isNotEmpty()) {
        TonalListTile {
            Text(
                text = "Session Throws (${sessionReps.size} Reps • Best ${String.format(Locale.US, "%.2fs", sessionReps.minOf { it.second })})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sessionReps.take(10).forEachIndexed { idx, (b, sec) ->
                    StatusCapsule(
                        text = "#${sessionReps.size - idx} → $b: ${String.format(Locale.US, "%.2fs", sec)}",
                        containerColor = if (sec <= 2.15) BallEmerald.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

/**
 * v26.0.0 Wave 9: Multi-Split Base-Running Stopwatch Lab (`Home→1B`, `1B→3B`, `Home→Home`, `60-Yd`).
 * Logs real sprint personal bests onto the athlete's PlayerModel AND Youth Diamond / Merit Badge Clinic!
 */
@Composable
private fun BaseRunningStopwatchTabBody(
    teams: List<TeamModel>,
    initialTeamId: String,
    onRecordPlayerBaseRunningSplit: (teamId: String?, playerId: String, splitKind: String, splitSec: Double, alsoLogToClinic: Boolean) -> Unit,
) {
    var selectedTeamId by remember(teams, initialTeamId) {
        mutableStateOf(
            teams.find { it.id == initialTeamId }?.id
                ?: teams.firstOrNull { it.mlbId == 0 }?.id
                ?: teams.firstOrNull()?.id
                ?: ""
        )
    }
    val activeTeam = teams.find { it.id == selectedTeamId }
    var selectedPlayerId by remember(activeTeam) {
        mutableStateOf(activeTeam?.players?.firstOrNull()?.id ?: "")
    }
    val activePlayer = activeTeam?.players?.find { it.id == selectedPlayerId }

    var splitKind by remember { mutableStateOf("H2F") } // "H2F" | "1B_3B" | "H2H" | "60YD"
    var alsoLogToClinic by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var startNano by remember { mutableLongStateOf(0L) }
    var liveElapsedMs by remember { mutableLongStateOf(0L) }
    var lastSplitSec by remember { mutableDoubleStateOf(0.0) }
    val sessionReps = remember { mutableStateListOf<Pair<String, Double>>() }

    LaunchedEffect(running) {
        while (running) {
            liveElapsedMs = (System.nanoTime() - startNano) / 1_000_000L
            delay(20L)
        }
    }

    if (teams.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            teams.forEach { tm ->
                FilterChip(
                    selected = tm.id == selectedTeamId,
                    onClick = { selectedTeamId = tm.id },
                    label = { Text(tm.shortName) },
                )
            }
        }
    }

    if (activeTeam != null && activeTeam.players.isNotEmpty()) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            activeTeam.players.forEach { pl ->
                FilterChip(
                    selected = pl.id == selectedPlayerId,
                    onClick = { selectedPlayerId = pl.id },
                    label = { Text("#${pl.number} ${pl.name.substringAfterLast(' ')}") },
                )
            }
        }
    }

    SegmentedPillRow(
        options = listOf(
            "H2F" to "Home→1B",
            "1B_3B" to "1B→3B",
            "H2H" to "Home→Home",
            "60YD" to "60-Yd",
        ),
        selected = splitKind,
        onSelect = {
            splitKind = it
            lastSplitSec = 0.0
        },
    )

    val currentBestVal = when (splitKind) {
        "1B_3B" -> activePlayer?.bestFirstToThirdSec ?: 0.0
        "H2H" -> activePlayer?.bestHomeToHomeSec ?: 0.0
        "60YD" -> activePlayer?.bestSixtyYdSec ?: 0.0
        else -> activePlayer?.bestHomeToFirstSec ?: 0.0
    }
    val bestText = if (currentBestVal > 0.0) String.format(Locale.US, "%.2fs", currentBestVal) else "—"
    val displaySec = if (running) liveElapsedMs / 1000.0 else lastSplitSec
    val splitTitle = when (splitKind) {
        "1B_3B" -> "1B → 3B"
        "H2H" -> "HOME → HOME"
        "60YD" -> "60-YD DASH"
        else -> "HOME → 1B"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(if (running) OutCrimson else Turf950)
            .clickable {
                if (!running) {
                    startNano = System.nanoTime()
                    liveElapsedMs = 0L
                    running = true
                } else {
                    val sec = (System.nanoTime() - startNano) / 1_000_000_000.0
                    running = false
                    if (sec in 1.50..30.0) {
                        lastSplitSec = sec
                        sessionReps.add(0, splitTitle to sec)
                    }
                }
            }
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusCapsule(
                text = if (running) "TAP 2 ON $splitTitle BAG TOUCH!" else "TAP 1 ON CONTACT / FIRST MOVE ($splitTitle)",
                containerColor = if (running) Color.White else Gold400,
                contentColor = Turf950,
            )
            Text(
                text = if (displaySec > 0.0 || running) String.format(Locale.US, "%.2fs", displaySec) else "0.00s",
                fontSize = 42.sp,
                color = Color.White,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = "${activePlayer?.let { "#${it.number} ${it.name}" } ?: "Select Runner"}  •  Profile Personal Best: $bestText",
                style = MaterialTheme.typography.labelSmall,
                color = Turf100,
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
                Text("Sync Split to Merit Badge / Youth Clinic Skill Log", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text("Automatically updates Baseline → Current sprint progress on open days.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = alsoLogToClinic, onCheckedChange = { alsoLogToClinic = it })
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ExpressivePrimaryButton(
            text = if (lastSplitSec > 0.0 && activePlayer != null) {
                "Save ${String.format(Locale.US, "%.2fs", lastSplitSec)} to #${activePlayer.number} ${activePlayer.name.substringAfterLast(' ')}"
            } else {
                "Time a Sprint Split Above to Save"
            },
            icon = Icons.Rounded.Check,
            enabled = !running && lastSplitSec > 0.0 && activePlayer != null,
            containerColor = BallEmerald,
            contentColor = Turf950,
            modifier = Modifier.weight(1f),
            onClick = {
                val p = activePlayer ?: return@ExpressivePrimaryButton
                onRecordPlayerBaseRunningSplit(activeTeam?.id, p.id, splitKind, lastSplitSec, alsoLogToClinic)
            },
        )
        if (lastSplitSec > 0.0 || sessionReps.isNotEmpty()) {
            SmallActionPill(
                text = "Reset",
                icon = Icons.Rounded.Undo,
                onClick = {
                    running = false
                    lastSplitSec = 0.0
                    sessionReps.clear()
                },
            )
        }
    }

    if (sessionReps.isNotEmpty()) {
        TonalListTile {
            Text(
                text = "Session Sprints (${sessionReps.size} Reps • Best ${String.format(Locale.US, "%.2fs", sessionReps.minOf { it.second })})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sessionReps.take(10).forEachIndexed { idx, (lbl, sec) ->
                    StatusCapsule(
                        text = "#${sessionReps.size - idx} $lbl: ${String.format(Locale.US, "%.2fs", sec)}",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
