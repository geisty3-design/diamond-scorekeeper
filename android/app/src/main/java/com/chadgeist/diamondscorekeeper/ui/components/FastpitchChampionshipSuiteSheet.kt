package com.chadgeist.diamondscorekeeper.ui.components

import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine
import com.chadgeist.diamondscorekeeper.domain.FastpitchIllegalPitchRuleMode
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.ui.DiamondUiState
import com.chadgeist.diamondscorekeeper.ui.DiamondViewModel
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.util.BallparkDjController
import com.chadgeist.diamondscorekeeper.util.Epoch2PdfExporters
import java.util.Locale

/**
 * Epoch 3 Fastpitch Championship & Showcase Suite (Waves 11–14 • v29.1.0 -> v29.4.0):
 * - Tab 1 (Wave 11): DP/FLEX Link/Decouple Wizard, Never-In-Game CR, Illegal Pitch, Circle Rule, Obstruction & ITB Audit
 * - Tab 2 (Wave 12): 5-Zone Short-Game Heat Triangle, Slap Leaderboard, Charge Stopwatch, 1st-&-3rd Library & Sac/Squeeze
 * - Tab 3 (Wave 13): 6-Plane Windmill Spin Lab, High-Ladder vs Knee-Drop Split, 35/40/43-ft Equivalent MPH & Spinner Drills
 * - Tab 4 (Wave 14): College Coach Showcase Fence PDF, Drop-Dead Revert Score Auditor, 60-ft Catcher Pop-Time & Spirit Drums
 */
@Composable
fun FastpitchChampionshipSuiteSheet(
    state: DiamondUiState,
    vm: DiamondViewModel,
    initialTab: String = "dpflex", // "dpflex" | "slap" | "windmill" | "showcase"
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(initialTab) }

    val activeGame = state.activeGame
    val activeDerived = state.activeDerived
    val selectedTeam = state.teams.firstOrNull { it.sport == "softball" }
        ?: state.teams.firstOrNull { it.mlbId <= 0 }
        ?: state.teams.firstOrNull()

    // Wave 11 interactive states
    var dpFlexSide by remember { mutableStateOf("home") }
    var illegalPitchMode by remember { mutableStateOf(FastpitchIllegalPitchRuleMode.MODERN_BALL_ONLY) }
    var isObstructionCall by remember { mutableStateOf(true) }
    var targetRunnerBase by remember { mutableIntStateOf(1) }

    // Wave 12 Charge-Time Stopwatch state
    var chargeStartNs by remember { mutableLongStateOf(0L) }
    var latestChargeSec by remember { mutableStateOf<Double?>(null) }

    // Wave 13 Equivalent MPH state
    var fpMphInput by remember { mutableStateOf("61") }
    var rubberFt by remember { mutableIntStateOf(43) }
    var ballInches by remember { mutableIntStateOf(12) }

    // Wave 14 60-ft Pop-Time state
    var popTimeInput by remember { mutableStateOf("1.86") }
    var gradYearMapText by remember { mutableStateOf("") }

    ProBottomSheet(
        title = "Fastpitch Championship & Showcase Lab",
        subtitle = "Waves 11–14 • DP/FLEX, Slap Triangle, Windmill Spin & Showcase Ops",
        onDismiss = onDismiss,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "dpflex" to "🥎 DP/FLEX & Rules",
                "slap" to "⚡ Slap & Short Game",
                "windmill" to "🌀 Windmill Spin Lab",
                "showcase" to "🎓 Showcase & Revert",
            ).forEach { (key, label) ->
                FilterChip(
                    selected = activeTab == key,
                    onClick = { activeTab = key },
                    label = { Text(label, fontWeight = FontWeight.Bold) },
                )
            }
        }

        when (activeTab) {
            "dpflex" -> {
                if (activeGame != null && activeDerived != null) {
                    SegmentedPillRow(
                        options = listOf(
                            "away" to "${activeDerived.away.shortName} Card",
                            "home" to "${activeDerived.home.shortName} Card",
                        ),
                        selected = dpFlexSide,
                        onSelect = { dpFlexSide = it },
                    )
                    val dpStatus = remember(activeGame, activeDerived, dpFlexSide) {
                        ScoreEngine.computeDpFlexLinkageStatus(activeGame, activeDerived, dpFlexSide)
                    }
                    TonalListTile {
                        Text(
                            text = "DP/FLEX Link & Decouple Board (${dpStatus.activeCountBadge})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Gold400,
                        )
                        Text(
                            text = dpStatus.ruleSummaryNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val options = remember(dpStatus) {
                            FastpitchChampionshipEngine.buildDpFlexWizardOptions(dpStatus)
                        }
                        if (options.isEmpty()) {
                            Text(
                                text = "Current game uses '${activeGame.rules.lineupMode}' mode. Choose a Fastpitch DP/FLEX preset (USA/USSSA 12U+, PGF, NFHS, NCAA) when starting a 10-slot DP/FLEX game.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        } else {
                            options.forEach { opt ->
                                TonalListTile {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(opt.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold)
                                            Text("${opt.ruleCitation} • ${opt.explanation}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusCapsule(
                                            text = if (opt.isAvailableNow) opt.badgeAfter else "ACTIVE / N/A",
                                            containerColor = (if (opt.isAvailableNow) BallEmerald else Gold400).copy(alpha = 0.18f),
                                            contentColor = if (opt.isAvailableNow) BallEmerald else Gold400,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 11.2 Fastpitch Never-In-Game Courtesy Runner Eligibility
                    val crList = remember(activeGame, activeDerived, dpFlexSide) {
                        FastpitchChampionshipEngine.evaluateFastpitchCourtesyRunners(
                            game = activeGame,
                            st = activeDerived,
                            sideKey = dpFlexSide,
                            runnerDefensiveRole = "P",
                        )
                    }
                    TonalListTile {
                        Text(
                            text = "Fastpitch Pitcher/Catcher Courtesy-Runner Guardrail",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Gold400,
                        )
                        crList.take(5).forEach { cand ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "#${cand.slot.number} ${cand.slot.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                StatusCapsule(
                                    text = cand.statusBadge,
                                    containerColor = (if (cand.isEligibleUnderStrictFp || cand.isLastBattedOutFallback) BallEmerald else StrikeAmber).copy(alpha = 0.18f),
                                    contentColor = if (cand.isEligibleUnderStrictFp || cand.isLastBattedOutFallback) BallEmerald else StrikeAmber,
                                )
                            }
                        }
                    }

                    // 11.3 Illegal Pitch, 11.4 Look-Back Circle Rule & 11.5 Obstruction/Interference
                    TonalListTile {
                        Text(
                            text = "Illegal Pitch, Circle Look-Back & Obstruction/Interference",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Gold400,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FastpitchIllegalPitchRuleMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = illegalPitchMode == mode,
                                    onClick = { illegalPitchMode = mode },
                                    label = { Text(mode.label.substringBefore(" (")) },
                                )
                            }
                        }
                        Text(
                            text = illegalPitchMode.rulebookNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        val occupiedEntry = activeDerived.bases.entries.firstOrNull { it.value != null }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SmallActionPill(
                                text = "Log Illegal Pitch",
                                containerColor = Gold400,
                                contentColor = Turf950,
                                onClick = {
                                    val evs = FastpitchChampionshipEngine.buildFastpitchIllegalPitchEvents(
                                        mode = illegalPitchMode,
                                        currentBases = activeDerived.bases,
                                    )
                                    evs.forEach { vm.appendLiveGameEvent(it) }
                                    vm.showToast("Logged Illegal Pitch (${illegalPitchMode.label.substringBefore(" (")})")
                                },
                            )
                            SmallActionPill(
                                text = "Circle Look-Back Out",
                                containerColor = OutCrimson,
                                contentColor = Color.White,
                                enabled = occupiedEntry != null,
                                onClick = {
                                    occupiedEntry?.let { (base, occ) ->
                                        vm.appendLiveGameEvent(
                                            FastpitchChampionshipEngine.buildLookBackViolationOutEvent(base, occ?.playerId.orEmpty())
                                        )
                                        vm.showToast("Logged Look-Back Circle Rule Out at ${base}B")
                                    }
                                },
                            )
                        }

                        SegmentedPillRow(
                            options = listOf(
                                "OBS" to "Defensive Obstruction",
                                "INT" to "Offensive Interference",
                            ),
                            selected = if (isObstructionCall) "OBS" else "INT",
                            onSelect = { isObstructionCall = (it == "OBS") },
                        )
                        val ruling = remember(isObstructionCall, occupiedEntry, targetRunnerBase) {
                            FastpitchChampionshipEngine.adjudicateObstructionOrInterference(
                                isDefensiveObstruction = isObstructionCall,
                                runnerBase = occupiedEntry?.key ?: targetRunnerBase,
                                runnerId = occupiedEntry?.value?.playerId.orEmpty(),
                            )
                        }
                        Text(ruling.headlineCall, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, color = if (isObstructionCall) BallEmerald else OutCrimson)
                        Text(ruling.rulingExplanation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (ruling.recommendedEvent != null) {
                            SmallActionPill(
                                text = if (isObstructionCall) "Award Obstruction Base" else "Record Interference Out",
                                containerColor = if (isObstructionCall) BallEmerald else OutCrimson,
                                contentColor = Turf950,
                                onClick = {
                                    vm.appendLiveGameEvent(ruling.recommendedEvent)
                                    vm.showToast(ruling.headlineCall)
                                },
                            )
                        }
                    }

                    // 11.6 Multi-Inning ITB Ghost-Runner Audit
                    val itbRows = remember(activeGame, activeDerived) {
                        FastpitchChampionshipEngine.auditFastpitchItbInnings(activeGame, activeDerived)
                    }
                    TonalListTile {
                        Text(
                            text = "International Tiebreaker (ITB) Ghost-Runner ERA Audit",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Gold400,
                        )
                        if (itbRows.isEmpty()) {
                            Text(
                                text = "— (No extra-inning ITB ghost-runner frames played in this game yet; placed R2 runs auto-flag as 0 ER Unearned)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            itbRows.forEach { r ->
                                Text(
                                    text = "Inn ${r.inning} (${r.teamShort}): ${r.halfTotalRuns} R (${r.pitcherEarnedRuns} ER / ${r.unearnedGhostRuns} Unearned ITB Ghost R)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                } else {
                    TonalListTile {
                        Text("Open or start a game to use live DP/FLEX transitions, Look-Back Rule logging, and ITB ERA auditing.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            "slap" -> {
                val triangle = remember(state.games, selectedTeam?.id) {
                    FastpitchChampionshipEngine.computeShortGameFiveZoneTriangle(state.games)
                }
                val labelPaint = remember {
                    AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textSize = 24f
                        setShadowLayer(4f, 0f, 1f, android.graphics.Color.BLACK)
                    }
                }

                // 12.2 5-Zone Infield Short-Game Heat Triangle Canvas
                TonalListTile {
                    Text(
                        text = "5-Zone Infield Short-Game Heat Triangle",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF071B12))
                            .border(1.dp, Gold400.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val diamond = Path().apply {
                                moveTo(w * 0.50f, h * 0.90f) // Home
                                lineTo(w * 0.16f, h * 0.48f) // 3B
                                lineTo(w * 0.50f, h * 0.16f) // 2B
                                lineTo(w * 0.84f, h * 0.48f) // 1B
                                close()
                            }
                            drawPath(diamond, color = Color(0xFF1A3A2A))
                            drawPath(diamond, color = Gold400.copy(alpha = 0.55f), style = Stroke(width = 3f))

                            triangle.forEach { cell ->
                                val cx = cell.canvasNormX * w
                                val cy = cell.canvasNormY * h
                                val heatColor = when {
                                    cell.attempts == 0 -> Color(0xFF475569)
                                    cell.hitsOrSafe * 2 >= cell.attempts -> Gold400
                                    else -> BallEmerald
                                }
                                drawCircle(heatColor.copy(alpha = 0.30f), radius = 32f, center = Offset(cx, cy))
                                drawCircle(heatColor, radius = 12f, center = Offset(cx, cy))
                                drawContext.canvas.nativeCanvas.drawText(
                                    "${cell.zoneLabel.substringBefore(" ")}: ${cell.hitsOrSafe}/${cell.attempts} (${cell.successPctText})",
                                    (cx - 58f).coerceAtLeast(8f),
                                    cy - 16f,
                                    labelPaint,
                                )
                            }
                        }
                    }
                }

                // 12.3 Corner-Infielder & Catcher Charge-Time Stopwatch (Contact-to-1B Release)
                TonalListTile {
                    Text(
                        text = "Corner & Catcher Charge-Time Stopwatch (Contact → Throw Release)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SmallActionPill(
                            text = if (chargeStartNs == 0L) "▶ Tap on Bat Contact" else "⏹ Tap on 1B Throw Release",
                            icon = Icons.Rounded.Timer,
                            containerColor = if (chargeStartNs == 0L) Gold400 else OutCrimson,
                            contentColor = if (chargeStartNs == 0L) Turf950 else Color.White,
                            onClick = {
                                if (chargeStartNs == 0L) {
                                    chargeStartNs = System.nanoTime()
                                } else {
                                    val sec = (System.nanoTime() - chargeStartNs) / 1_000_000_000.0
                                    latestChargeSec = sec
                                    chargeStartNs = 0L
                                }
                            },
                        )
                        Text(
                            text = latestChargeSec?.let { s ->
                                val beats = if (s <= 2.15) "✓ Beats 2.80s Slapper!" else "⚠ Tight vs 2.80s Slapper"
                                String.format(Locale.US, "%.2fs (%s)", s, beats)
                            } ?: "—",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = BallEmerald,
                        )
                    }
                }

                // 12.5 Sac Bunt & Squeeze Scorecard + 12.1 Slap Leaderboard
                val sacCard = remember(state.games) {
                    FastpitchChampionshipEngine.computeSacBuntAndSqueezeScorecard(state.games)
                }
                TonalListTile {
                    Text(
                        text = "Sacrifice Bunt & Squeeze Scorecard",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Text(
                        text = "Attempts: ${sacCard.totalBuntAttempts} • Execution Rate: ${sacCard.executionPctText} • Pop-Up Avoided: ${sacCard.popUpAvoidedPctText} • Bunt Hits: ${sacCard.buntBaseHits}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (selectedTeam != null) {
                    val slapRows = remember(selectedTeam, state.games, state.tryoutCandidates) {
                        FastpitchChampionshipEngine.buildSlapHitterLeaderboard(selectedTeam, state.games, state.tryoutCandidates)
                    }
                    if (slapRows.isNotEmpty()) {
                        TonalListTile {
                            Text("Left-Box Slapper & Drag-Bunt Speed Pairing (${selectedTeam.shortName})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Gold400)
                            slapRows.take(6).forEach { r ->
                                Text(
                                    text = "#${r.number} ${r.name} (${r.bats}) • Short-Game BA ${r.baOnShortGameText} (${r.shortGameHits}/${r.totalShortGamePa}) • ${r.primaryStyleLabel} • Best H→1B: ${r.bestHomeToFirstSecText}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                // 12.4 1st-and-3rd Defensive Play Library
                val plays13 = remember(state.games) {
                    FastpitchChampionshipEngine.buildFirstAndThirdDefensiveLibrary(state.games)
                }
                TonalListTile {
                    Text("1st-and-3rd Defensive Play Call Library", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Gold400)
                    plays13.forEach { pl ->
                        Text("• ${pl.title} (${pl.signalCue}) — ${pl.executionSteps}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            "windmill" -> {
                // 13.3 35/40/43-ft Equivalent MPH Calibrator
                val eqRes = remember(fpMphInput, rubberFt, ballInches) {
                    FastpitchChampionshipEngine.computeFastpitchReactionEquivalentMph(
                        rawMph = fpMphInput.toDoubleOrNull() ?: 60.0,
                        rubberDistanceFt = rubberFt,
                        ballSizeInches = ballInches,
                    )
                }
                TonalListTile {
                    Text(
                        text = "35' / 40' / 43' Windmill Reaction-Time Equivalent MPH",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Gold400,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(35 to "35 ft (10U)", 40 to "40 ft (12U)", 43 to "43 ft (14U/HS/Col)").forEach { (ft, lbl) ->
                            FilterChip(
                                selected = rubberFt == ft,
                                onClick = {
                                    rubberFt = ft
                                    ballInches = if (ft == 35) 11 else 12
                                },
                                label = { Text(lbl) },
                            )
                        }
                    }
                    ModernTextField(
                        value = fpMphInput,
                        onValueChange = { fpMphInput = it },
                        label = "Radar Velocity (mph)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "⚡ ${eqRes.actualMph} mph @ ${eqRes.rubberDistanceFt}' (${eqRes.ballSizeInches}\" ball) = ${eqRes.reactionWindowSec}s reaction window ≈ ${eqRes.equivalentBaseball60Ft6Mph} mph from 60'6\"!",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = BallEmerald,
                    )
                    Text(eqRes.comparisonBadge, style = MaterialTheme.typography.labelSmall, color = Gold400, fontWeight = FontWeight.Bold)
                }

                // 13.1 6-Plane Spin Reference & 13.2 High-Ladder vs Knee-Drop Split
                val vertSplit = remember(state.games) {
                    FastpitchChampionshipEngine.computeWindmillVerticalLadderSplit(state.games)
                }
                TonalListTile {
                    Text("Vertical Ladder (Rise Chase) vs. Knee-Cap (Drop Rollover) Split", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Gold400)
                    Text(vertSplit.coachingSummary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    FastpitchChampionshipEngine.WINDMILL_SPIN_PLANES.forEach { sp ->
                        Text("• ${sp.title} [${sp.spinClockAxis}]: ${sp.targetZoneCue}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // 13.4 Weekend Circle Workload + 13.6 Protected-Day-Safe Spinner Drill Card
                val circleLoads = remember(state.games) {
                    FastpitchChampionshipEngine.computeFastpitchWeekendCircleWorkload(state.games)
                }
                if (circleLoads.isNotEmpty()) {
                    TonalListTile {
                        Text("7-Day Tournament Circle Workload", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Gold400)
                        circleLoads.forEach { cl ->
                            Text("• ${cl.pitcherName} (${cl.teamShort}): ${cl.advisoryNote}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                val (safeDrillDate, spinnerDrills) = remember {
                    FastpitchChampionshipEngine.buildProtectedDaySafeSpinnerDrillCard()
                }
                TonalListTile {
                    Text("Open-Day Spinner & Wrist-Snap Bullpen Card (Next Open Day: $safeDrillDate)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Gold400)
                    Text("Protected Days Clear (Wed/Thu/Fri/Sun Never Scheduled)", style = MaterialTheme.typography.labelSmall, color = BallEmerald)
                    spinnerDrills.forEach { d ->
                        Text(d, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            "showcase" -> {
                // 14.1 College Coach Showcase Fence Banner (.PDF)
                if (selectedTeam != null) {
                    TonalListTile {
                        Text(
                            text = "PGF / Alliance / USSSA College Coach Fence Banner (.PDF)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Gold400,
                        )
                        Text(
                            text = "Generates a weather-ready backstop fence roster table for ${selectedTeam.name} with Jersey #, Name, Pos, B/T, Grad Year, GPA, and verified real multi-game stats.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SmallActionPill(
                            text = "Export College Coach Fence Banner .PDF",
                            icon = Icons.Rounded.PictureAsPdf,
                            containerColor = Gold400,
                            contentColor = Turf950,
                            onClick = {
                                val _unused = gradYearMapText
                                Epoch2PdfExporters.generateAndShareShowcaseFenceBannerPdf(
                                    context = context,
                                    team = selectedTeam,
                                    allGames = state.games,
                                    dossiersByPlayerId = state.recruitingDossiersByPlayerId,
                                ).onSuccess {
                                    vm.showToast("Exported College Coach Showcase Fence Banner (.PDF)!")
                                }.onFailure { err ->
                                    vm.showToast("PDF error: ${err.message}")
                                }
                            },
                        )
                    }
                }

                // 14.2 Timed Showcase Drop-Dead Revert vs Finish-the-Inning Auditor
                if (activeGame != null && activeDerived != null) {
                    val revertAudit = remember(activeGame, activeDerived) {
                        FastpitchChampionshipEngine.computeDropDeadRevertScoreAudit(activeGame, activeDerived)
                    }
                    TonalListTile {
                        Text(
                            text = "Timed Showcase Drop-Dead Revert vs. Finish-Inning Auditor",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Gold400,
                        )
                        Text(revertAudit.finishInningHeadline, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, color = BallEmerald)
                        Text(revertAudit.dropDeadRevertHeadline, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, color = if (revertAudit.revertChangesScore) StrikeAmber else Gold400)
                        Text(revertAudit.rulebookExplanation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // 14.4 60-ft Catcher Pop-Time & Knee-Throw Framing Card
                val popRep = remember(popTimeInput) {
                    FastpitchChampionshipEngine.evaluateFastpitch60FtPopTime(popTimeInput.toDoubleOrNull() ?: 1.88)
                }
                TonalListTile {
                    Text("Fastpitch 60-ft Catcher Pop-Time & Framing Card", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Gold400)
                    ModernTextField(
                        value = popTimeInput,
                        onValueChange = { popTimeInput = it },
                        label = "Catcher Glove-to-2B Tag Pop Time (sec)",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(popRep.benchmarkTier, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, color = BallEmerald)
                    Text(popRep.framingAndFootworkCue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // 14.5 Clean Team-Spirit Percussion & Rhythm Stingers (Auto-Cut on Pitch)
                TonalListTile {
                    Text("Clean Team-Spirit Dugout Percussion Stingers (Auto-Cut on Pitch)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Gold400)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "spirit_clap_pulse" to "🥁 Clap Pulse",
                            "drumline_two_out" to "🥁 2-Out Drums",
                            "showcase_rally_stomp" to "⚡ Stomp-Clap",
                        ).forEach { (key, lbl) ->
                            SmallActionPill(
                                text = lbl,
                                icon = Icons.Rounded.MusicNote,
                                containerColor = Gold400,
                                contentColor = Turf950,
                                onClick = { BallparkDjController.playStinger(context, key) },
                            )
                        }
                    }
                }

                // 14.6 Post-Weekend Travel Tournament Family Recap Digest (.PDF)
                if (selectedTeam != null) {
                    TonalListTile {
                        Text("Post-Weekend Travel Tournament Family Recap Digest (.PDF)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Gold400)
                        SmallActionPill(
                            text = "Export Weekend Family Digest .PDF",
                            icon = Icons.Rounded.Share,
                            containerColor = BallEmerald,
                            contentColor = Turf950,
                            onClick = {
                                val clubGames = state.games.filter { it.away.teamId == selectedTeam.id || it.home.teamId == selectedTeam.id }
                                val summary = ScoreEngine.aggregateTeamSeasonStats(selectedTeam, clubGames)
                                val nextOpenIso = ScoreEngine.nextOpenPracticeDate(ScoreEngine.todayIso())
                                val digestLines = buildList {
                                    add("=== WEEKEND RECORD & RUNS ===")
                                    add("Record: ${summary.record} (${summary.gamesCount} Games) • Runs For: ${summary.runsFor} • Runs Against: ${summary.runsAgainst}")
                                    add("=== GAME-BY-GAME RESULTS ===")
                                    if (clubGames.isEmpty()) {
                                        add("No scored games recorded yet for ${selectedTeam.name}.")
                                    } else {
                                        clubGames.take(8).forEach { gm ->
                                            val st = ScoreEngine.deriveGameState(gm)
                                            add("• ${gm.date}: ${st.away.name} ${st.away.runs}, ${st.home.name} ${st.home.runs} (${gm.location.ifBlank { "Ballpark" }})")
                                        }
                                    }
                                    add("=== TOP PERFORMERS ===")
                                    summary.battingRows.filter { it.pa > 0 }.take(5).forEach { br ->
                                        add("• #${br.number} ${br.name}: ${br.h}-for-${br.ab} (${br.avg} AVG / ${br.ops} OPS • ${br.rbi} RBI • ${br.sb} SB)")
                                    }
                                    summary.pitchingRows.filter { it.app > 0 }.take(4).forEach { pr ->
                                        add("• #${pr.number} ${pr.name}: ${pr.ip} IP • ${pr.k} K • ${pr.era} ERA (${pr.pitches} Pitches)")
                                    }
                                    add("=== NEXT OPEN PRACTICE WINDOW (PROTECTED DAYS CLEAR) ===")
                                    add("Next Open Practice / Recovery Window: $nextOpenIso (Wed/Thu/Fri/Sun Protected Days Respected)")
                                }
                                Epoch2PdfExporters.generateAndShareWeekendFamilyDigestPdf(
                                    context = context,
                                    teamName = selectedTeam.name,
                                    digestHeadline = "Record ${summary.record} • Next Open Day $nextOpenIso",
                                    digestBodyLines = digestLines,
                                ).onSuccess {
                                    vm.showToast("Exported Weekend Family Recap Digest (.PDF)!")
                                }.onFailure { err ->
                                    vm.showToast("Digest PDF error: ${err.message}")
                                }
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
