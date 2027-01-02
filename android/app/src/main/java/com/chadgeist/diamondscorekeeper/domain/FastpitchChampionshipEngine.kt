package com.chadgeist.diamondscorekeeper.domain

import java.util.Locale
import kotlin.math.roundToInt

// =============================================================================
// EPOCH 3 FASTPITCH CHAMPIONSHIP ENGINE (WAVES 11–14 • v29.1.0 -> v29.4.0)
// - Wave 11: DP/FLEX Link & Decouple Wizard, Never-In-Game CR, Illegal Pitch,
//            Look-Back Circle Rule, Obstruction/Interference & Multi-Inning ITB
// - Wave 12: 5-Style Slap Classification, 5-Zone Short-Game Heat Triangle,
//            Charge Stopwatch, 1st-&-3rd Library, Sac/Squeeze & Threat Alert
// - Wave 13: 6-Plane Windmill Spin Lab, High-Ladder vs Knee-Drop Split,
//            35/40/43-ft Equivalent MPH, Weekend Circle Load & Spinner Drills
// - Wave 14: Drop-Dead Revert vs Finish-Inning Auditor, 60-ft Catcher Pop-Time
//            Card, Showcase Fence PDF & Weekend Family Digest
// =============================================================================

data class DpFlexWizardOption(
    val actionCode: String, // "FLEX_BATS_FOR_DP" | "DP_DEFENDS_FOR_FLEX" | "DP_CO_DEFENDS_10" | "RESTORE_10_SLOT"
    val title: String,
    val badgeAfter: String, // "9 PLAYING (LINKED)" | "10 PLAYING (DECOUPLED)"
    val isAvailableNow: Boolean,
    val ruleCitation: String,
    val explanation: String,
)

data class FastpitchCourtesyCandidate(
    val slot: LineupSlot,
    val isEligibleUnderStrictFp: Boolean,
    val isLastBattedOutFallback: Boolean,
    val statusBadge: String,
    val ruleNote: String,
)

enum class FastpitchIllegalPitchRuleMode(val label: String, val rulebookNote: String) {
    MODERN_BALL_ONLY(
        "Modern Ball-Only (NFHS 2024+ / USA / NCAA)",
        "Leap/airborne push-off legal if pivot foot doesn't replant (no crow-hop). Illegal pitch awards 1 Ball to batter (delayed dead ball; runners do NOT auto-advance).",
    ),
    LEGACY_BALL_PLUS_ADVANCE(
        "Legacy Ball + Runner Advance",
        "Older youth/local bylaws: awards 1 Ball to batter AND advances all base runners 1 base without liability.",
    ),
}

data class FastpitchObstructionRuling(
    val isDefensiveObstruction: Boolean,
    val headlineCall: String,
    val ballStatusBadge: String, // "DELAYED DEAD BALL" | "IMMEDIATE DEAD BALL"
    val rulingExplanation: String,
    val recommendedEvent: GameEvent?,
)

data class ItbInningAuditEntry(
    val inning: Int,
    val half: String,
    val teamShort: String,
    val placedRunnerName: String,
    val placedRunnerScored: Boolean,
    val halfTotalRuns: Int,
    val pitcherEarnedRuns: Int,
    val unearnedGhostRuns: Int,
)

data class ShortGameFiveZoneCell(
    val zoneCode: String, // "3B_LINE" | "HOLE_56" | "CIRCLE" | "1B_LINE" | "CUT_2B"
    val zoneLabel: String,
    val attempts: Int,
    val hitsOrSafe: Int,
    val outs: Int,
    val successPctText: String,
    val canvasNormX: Float,
    val canvasNormY: Float,
)

data class SlapHitterAnalyticsRow(
    val playerId: String,
    val number: String,
    val name: String,
    val bats: String,
    val totalShortGamePa: Int,
    val shortGameHits: Int,
    val baOnShortGameText: String,
    val primaryStyleLabel: String,
    val bestHomeToFirstSecText: String,
)

data class FirstAndThirdPlayTemplate(
    val code: String,
    val title: String,
    val signalCue: String,
    val executionSteps: String,
    val timesRun: Int,
    val outsRecorded: Int,
    val r3HeldOrOutCount: Int,
)

data class SacBuntSqueezeScorecard(
    val totalBuntAttempts: Int,
    val successfulAdvancesOrScores: Int,
    val buntBaseHits: Int,
    val poppedUpBuntOuts: Int,
    val executionPctText: String,
    val popUpAvoidedPctText: String,
)

data class LiveShortGameThreatAlert(
    val isThreatActive: Boolean,
    val batterNumber: String,
    val batterName: String,
    val priorShortGameCount: Int,
    val dominantZoneLabel: String,
    val bannerHeadline: String,
)

data class WindmillSpinPlaneDef(
    val code: String,
    val title: String,
    val spinClockAxis: String, // e.g. "6 → 12 Backspin"
    val targetZoneCue: String,
    val hitterVisualCue: String,
)

data class WindmillVerticalSplitReport(
    val highLadderPitches: Int,
    val highLadderWhiffs: Int,
    val highLadderWhiffPctText: String,
    val lowKneeDropPitches: Int,
    val lowKneeStrikesAndGrounders: Int,
    val lowKneeSuccessPctText: String,
    val coachingSummary: String,
)

data class FastpitchEquivalentVelocityResult(
    val actualMph: Double,
    val rubberDistanceFt: Int,
    val ballSizeInches: Int,
    val reactionWindowSec: Double,
    val equivalentBaseball60Ft6Mph: Double,
    val comparisonBadge: String,
)

data class FastpitchWeekendCircleWorkloadRow(
    val pitcherName: String,
    val teamShort: String,
    val appearances7d: Int,
    val totalPitches7d: Int,
    val highStressInnings7d: Int,
    val workloadTier: String, // "FRESH" | "STEADY" | "HEAVY_WEEKEND"
    val advisoryNote: String,
)

data class DropDeadRevertAuditReport(
    val liveAwayRuns: Int,
    val liveHomeRuns: Int,
    val lastCompletedFullInning: Int,
    val revertedAwayRuns: Int,
    val revertedHomeRuns: Int,
    val finishInningHeadline: String,
    val dropDeadRevertHeadline: String,
    val revertChangesScore: Boolean,
    val rulebookExplanation: String,
)

data class Fastpitch60FtPopTimeReport(
    val popTimeSec: Double,
    val runnerStealSec: Double,
    val netTagMarginSec: Double,
    val benchmarkTier: String,
    val framingAndFootworkCue: String,
)

object FastpitchChampionshipEngine {

    // -------------------------------------------------------------------------
    // WAVE 11: DP/FLEX WIZARD, COURTESY RUNNER, ILLEGAL PITCH, CIRCLE & ITB
    // -------------------------------------------------------------------------

    fun buildDpFlexWizardOptions(status: DpFlexLinkageStatus): List<DpFlexWizardOption> {
        if (!status.isDpFlexGame) return emptyList()
        val dpName = status.originalDp?.name ?: "DP"
        val flexName = status.originalFlex?.name ?: "FLEX (${status.flexDefensivePos})"
        return listOf(
            DpFlexWizardOption(
                actionCode = "FLEX_BATS_FOR_DP",
                title = "Link: $flexName Bats in DP Slot (#${status.dpSlotIdx + 1})",
                badgeAfter = "9 PLAYING (LINKED)",
                isAvailableNow = status.canFlexBatForDp,
                ruleCitation = "NFHS 3-3-6 / USA 4-3-D",
                explanation = "FLEX enters the batting order in the DP's spot; DP temporarily leaves the game (counts as 1 sub on DP; DP retains 1 re-entry).",
            ),
            DpFlexWizardOption(
                actionCode = "DP_DEFENDS_FOR_FLEX",
                title = "Link: $dpName Plays Defense for FLEX (${status.flexDefensivePos})",
                badgeAfter = "9 PLAYING (LINKED)",
                isAvailableNow = status.canDpDefendForFlex,
                ruleCitation = "NFHS 3-3-6e / USA 4-3-E",
                explanation = "DP takes FLEX's defensive position and FLEX leaves the game temporarily (lineup drops from 10 to 9; FLEX retains 1 re-entry).",
            ),
            DpFlexWizardOption(
                actionCode = "DP_CO_DEFENDS_10",
                title = "10 Active: $dpName Plays Defense for Another Starter (Not FLEX)",
                badgeAfter = "10 PLAYING (BOTH IN)",
                isAvailableNow = !status.isCompressedToNine,
                ruleCitation = "NFHS 3-3-6d / USA 4-3-C",
                explanation = "DP may play defense for any non-FLEX batter without that batter leaving the lineup — all 10 stay active!",
            ),
            DpFlexWizardOption(
                actionCode = "RESTORE_10_SLOT",
                title = "Decouple: Re-Enter Original DP & FLEX (Restore 10 Playing)",
                badgeAfter = "10 PLAYING (DECOUPLED)",
                isAvailableNow = status.canRestoreTenSlot,
                ruleCitation = "NFHS 3-3-6 / USA 4-3-F",
                explanation = "Separates DP (offense-only) and FLEX (10th-slot defense-only) back to the full 10-player card.",
            ),
        )
    }

    fun evaluateFastpitchCourtesyRunners(
        game: GameModel,
        st: DerivedGameState,
        sideKey: String, // "away" | "home"
        runnerDefensiveRole: String, // "P" | "C"
        usedCrIdsThisHalfInning: Set<String> = emptySet(),
    ): List<FastpitchCourtesyCandidate> {
        val side = if (sideKey == "away") st.away else st.home
        val setup = if (sideKey == "away") game.away else game.home
        val activeLineupIds = side.lineup.map { it.playerId }.toSet()
        // Anyone who has recorded a PA or pitched in this game has participated
        val participatedIds = buildSet {
            addAll(activeLineupIds)
            side.batterStats.forEach { (pid, bs) -> if (bs.ab + bs.bb + bs.hbp + bs.sac + bs.sf > 0) add(pid) }
            side.pitcherStats.forEach { (pid, ps) -> if (ps.pitches > 0 || ps.outsRecorded > 0) add(pid) }
            side.defense.values.forEach { if (it.isNotBlank()) add(it) }
        }

        val lastOutBatterId = st.playLog.lastOrNull {
            val isAwayOff = it.half == "top"
            ((sideKey == "away" && isAwayOff) || (sideKey == "home" && !isAwayOff)) && it.playCode in setOf("K", "KC", "GO", "FO", "LO", "PO", "IFF", "DP")
        }?.batterPlayerId.orEmpty()

        val isContinuous = game.rules.lineupMode == "continuous"
        val batteryOk = runnerDefensiveRole in setOf("P", "C")

        return setup.roster.map { pl ->
            val usedThisHalf = pl.playerId in usedCrIdsThisHalfInning
            val neverInGame = pl.playerId !in participatedIds
            val isLastOut = pl.playerId == lastOutBatterId && pl.playerId.isNotBlank()

            when {
                !batteryOk -> FastpitchCourtesyCandidate(
                    slot = pl,
                    isEligibleUnderStrictFp = false,
                    isLastBattedOutFallback = false,
                    statusBadge = "P/C ONLY",
                    ruleNote = "Fastpitch courtesy runners are restricted to the Pitcher or Catcher of record.",
                )
                usedThisHalf -> FastpitchCourtesyCandidate(
                    slot = pl,
                    isEligibleUnderStrictFp = false,
                    isLastBattedOutFallback = false,
                    statusBadge = "LOCKED (SAME HALF)",
                    ruleNote = "NFHS 8-9-5 / USA 8-10: Same courtesy runner cannot run for both P and C in the same half-inning.",
                )
                neverInGame -> FastpitchCourtesyCandidate(
                    slot = pl,
                    isEligibleUnderStrictFp = true,
                    isLastBattedOutFallback = false,
                    statusBadge = "✓ ELIGIBLE (NEVER IN GAME)",
                    ruleNote = "Eligible under strict NFHS / USA Softball DP-FLEX rules (has not participated in game).",
                )
                isContinuous && isLastOut -> FastpitchCourtesyCandidate(
                    slot = pl,
                    isEligibleUnderStrictFp = false,
                    isLastBattedOutFallback = true,
                    statusBadge = "✓ SHOWCASE LAST-OUT CR",
                    ruleNote = "Continuous Showcase Pool rule: last batted out runs for Pitcher/Catcher.",
                )
                else -> FastpitchCourtesyCandidate(
                    slot = pl,
                    isEligibleUnderStrictFp = false,
                    isLastBattedOutFallback = false,
                    statusBadge = "IN LINEUP / USED",
                    ruleNote = "Already in active lineup or previously entered game.",
                )
            }
        }.sortedWith(
            compareByDescending<FastpitchCourtesyCandidate> { it.isEligibleUnderStrictFp }
                .thenByDescending { it.isLastBattedOutFallback }
                .thenBy { it.slot.number.toIntOrNull() ?: 99 }
        )
    }

    fun buildFastpitchIllegalPitchEvents(
        mode: FastpitchIllegalPitchRuleMode,
        currentBases: Map<Int, BaseOccupant?>,
        violationTag: String = "Crow-Hop / Replant",
    ): List<GameEvent> {
        val out = mutableListOf<GameEvent>()
        if (mode == FastpitchIllegalPitchRuleMode.LEGACY_BALL_PLUS_ADVANCE) {
            val moves = mutableListOf<RunnerMove>()
            listOf(3, 2, 1).forEach { base ->
                val occ = currentBases[base]
                if (occ != null) {
                    val dest = (base + 1).coerceAtMost(4)
                    moves.add(RunnerMove(from = base, to = dest, scored = dest == 4))
                }
            }
            if (moves.isNotEmpty()) {
                out.add(
                    GameEvent(
                        type = "RUNNER_EVENT",
                        action = "IP",
                        runnerMoves = moves,
                        note = "ILLEGAL_PITCH_ADV ($violationTag)",
                    )
                )
            }
        }
        out.add(
            GameEvent(
                type = "PITCH",
                call = "BALL",
                note = "ILLEGAL_PITCH ($violationTag • ${mode.name})",
            )
        )
        return out
    }

    fun buildLookBackViolationOutEvent(
        runnerBase: Int,
        runnerId: String = "",
    ): GameEvent = GameEvent(
        type = "RUNNER_EVENT",
        action = "CS",
        runnerMoves = listOf(RunnerMove(from = runnerBase, to = runnerBase, out = true)),
        note = "LOOK_BACK_OUT (Circle Rule Violation @ ${runnerBase}B${if (runnerId.isNotBlank()) " • $runnerId" else ""})",
    )

    fun adjudicateObstructionOrInterference(
        isDefensiveObstruction: Boolean,
        runnerBase: Int,
        runnerId: String,
        awardedBase: Int = (runnerBase + 1).coerceIn(1, 4),
    ): FastpitchObstructionRuling = if (isDefensiveObstruction) {
        val ev = if (runnerId.isNotBlank()) {
            GameEvent(
                type = "RUNNER_EVENT",
                action = "WP",
                runnerMoves = listOf(RunnerMove(from = runnerBase, to = awardedBase, scored = awardedBase >= 4)),
                note = "OBSTRUCTION_AWARD (${runnerBase}B -> ${if (awardedBase >= 4) "HOME" else "${awardedBase}B"})",
            )
        } else null
        FastpitchObstructionRuling(
            isDefensiveObstruction = true,
            headlineCall = "Defensive Obstruction — Delayed Dead Ball (Extend Left Arm Signal)",
            ballStatusBadge = "DELAYED DEAD BALL",
            rulingExplanation = "NFHS 8-4-3b / USA 8-5-B: Fielder without the ball (and not in the immediate act of fielding a batted ball) impeded the runner. Let play finish; protect obstructed runner to at least ${if (awardedBase >= 4) "Home" else "${awardedBase}B"}.",
            recommendedEvent = ev,
        )
    } else {
        val ev = if (runnerId.isNotBlank()) {
            GameEvent(
                type = "RUNNER_EVENT",
                action = "CS",
                runnerMoves = listOf(RunnerMove(from = runnerBase, to = runnerBase, out = true)),
                note = "RUNNER_INTERFERENCE_OUT (@ ${runnerBase}B — Dead Ball)",
            )
        } else null
        FastpitchObstructionRuling(
            isDefensiveObstruction = false,
            headlineCall = "Offensive Interference — Immediate Dead Ball ('Time!')",
            ballStatusBadge = "IMMEDIATE DEAD BALL",
            rulingExplanation = "NFHS 8-6 / USA 8-7: Runner hindered a fielder attempting to field a batted ball or make a throw. Ball is dead immediately; interfering runner is OUT and other runners return to last base legally touched at time of interference.",
            recommendedEvent = ev,
        )
    }

    fun auditFastpitchItbInnings(
        game: GameModel,
        st: DerivedGameState,
    ): List<ItbInningAuditEntry> {
        val reg = game.rules.innings.coerceAtLeast(1)
        if (!game.rules.tiebreakerRunnerOn2nd || st.maxInning <= reg) return emptyList()
        val entries = mutableListOf<ItbInningAuditEntry>()
        for (inn in (reg + 1)..st.maxInning) {
            listOf("top" to st.away, "bottom" to st.home).forEach { (half, side) ->
                val halfRuns = side.inningRuns[inn] ?: 0
                if (halfRuns > 0 || inn < st.inning || (inn == st.inning && (half == "top" || st.half == "bottom"))) {
                    // Placed R2 is the first runner eligible to score in ITB; any run by the placed ghost runner is Unearned (0 ER)!
                    val ghostScored = halfRuns >= 1
                    val unearnedGhost = if (ghostScored) 1 else 0
                    val earned = (halfRuns - unearnedGhost).coerceAtLeast(0)
                    val placedName = side.lineup.firstOrNull()?.name ?: "Placed ITB Runner (R2)"
                    entries.add(
                        ItbInningAuditEntry(
                            inning = inn,
                            half = half,
                            teamShort = side.shortName,
                            placedRunnerName = placedName,
                            placedRunnerScored = ghostScored,
                            halfTotalRuns = halfRuns,
                            pitcherEarnedRuns = earned,
                            unearnedGhostRuns = unearnedGhost,
                        )
                    )
                }
            }
        }
        return entries
    }

    // -------------------------------------------------------------------------
    // WAVE 12: 5-STYLE SLAP ANALYTICS, 5-ZONE SHORT-GAME HEAT TRIANGLE,
    //          1ST-&-3RD PLAY LIBRARY, SAC/SQUEEZE & LIVE THREAT BANNER
    // -------------------------------------------------------------------------

    private fun isShortGamePlay(ev: GameEvent): Boolean =
        ev.shortGameStyle.isNotBlank() || ev.code in setOf("BUNT1B", "SAC") ||
            ev.notation.startsWith("SAC", ignoreCase = true)

    fun computeShortGameFiveZoneTriangle(
        games: List<GameModel>,
        filterTeamId: String? = null,
        filterBatterId: String? = null,
    ): List<ShortGameFiveZoneCell> {
        // 5 infield short-game pressure zones
        val zoneDefs = listOf(
            Triple("3B_LINE", "3B Chalk Line", 0.24f to 0.62f),
            Triple("HOLE_56", "5-6 Slap Hole", 0.34f to 0.44f),
            Triple("CIRCLE", "Pitcher Circle", 0.50f to 0.58f),
            Triple("1B_LINE", "1B Drag Line", 0.76f to 0.62f),
            Triple("CUT_2B", "2B / 4-3 Cut", 0.66f to 0.44f),
        )
        val attemptsMap = zoneDefs.associate { it.first to 0 }.toMutableMap()
        val hitsMap = zoneDefs.associate { it.first to 0 }.toMutableMap()

        games.forEach { g ->
            val st = ScoreEngine.deriveGameState(g)
            st.playLog.forEach { pl ->
                val rawEv = g.events.getOrNull(pl.evIndex) ?: return@forEach
                if (!isShortGamePlay(rawEv)) return@forEach
                val offTeamId = if (pl.half == "top") g.away.teamId else g.home.teamId
                if (!filterTeamId.isNullOrBlank() && offTeamId != filterTeamId) return@forEach
                if (!filterBatterId.isNullOrBlank() && pl.batterPlayerId != filterBatterId) return@forEach

                val hitLoc = rawEv.location
                val zKey = when {
                    hitLoc.equals("3B", true) || rawEv.notation.contains("5-") -> "3B_LINE"
                    hitLoc.equals("SS", true) || hitLoc.equals("LF", true) || rawEv.notation.contains("6-") -> "HOLE_56"
                    hitLoc.equals("1B", true) || rawEv.notation.contains("3U") || rawEv.notation.contains("2-3") || rawEv.notation.contains("2-4") -> "1B_LINE"
                    hitLoc.equals("2B", true) || hitLoc.equals("RF", true) || rawEv.notation.contains("4-") -> "CUT_2B"
                    pl.sprayX != null -> when {
                        pl.sprayX < 0.34f -> "3B_LINE"
                        pl.sprayX < 0.45f -> "HOLE_56"
                        pl.sprayX > 0.66f -> "1B_LINE"
                        pl.sprayX > 0.56f -> "CUT_2B"
                        else -> "CIRCLE"
                    }
                    else -> "CIRCLE"
                }
                attemptsMap[zKey] = (attemptsMap[zKey] ?: 0) + 1
                val isHit = pl.playCode in setOf("1B", "2B", "3B", "HR", "BUNT1B")
                if (isHit || pl.playCode in setOf("ROE", "FC")) {
                    hitsMap[zKey] = (hitsMap[zKey] ?: 0) + 1
                }
            }
        }

        return zoneDefs.map { (code, label, coords) ->
            val att = attemptsMap[code] ?: 0
            val hits = hitsMap[code] ?: 0
            val outs = (att - hits).coerceAtLeast(0)
            val pct = if (att > 0) "${(hits * 100) / att}%" else "—"
            ShortGameFiveZoneCell(
                zoneCode = code,
                zoneLabel = label,
                attempts = att,
                hitsOrSafe = hits,
                outs = outs,
                successPctText = pct,
                canvasNormX = coords.first,
                canvasNormY = coords.second,
            )
        }
    }

    fun buildSlapHitterLeaderboard(
        team: TeamModel,
        games: List<GameModel>,
        tryoutCandidates: List<TryoutCandidateEntry> = emptyList(),
    ): List<SlapHitterAnalyticsRow> {
        return team.players.mapNotNull { pl ->
            var pa = 0
            var hits = 0
            val styleCounts = mutableMapOf<String, Int>()
            val timedH2f = mutableListOf<Double>()

            games.forEach { g ->
                val st = ScoreEngine.deriveGameState(g)
                st.playLog.filter { it.batterPlayerId == pl.id }.forEach { logItem ->
                    val ev = g.events.getOrNull(logItem.evIndex) ?: return@forEach
                    if (ev.homeToFirstSec > 0.5) timedH2f.add(ev.homeToFirstSec)
                    if (isShortGamePlay(ev)) {
                        pa += 1
                        if (logItem.playCode in setOf("1B", "2B", "3B", "HR", "BUNT1B")) hits += 1
                        val stCode = ev.shortGameStyle.ifBlank { if (ev.code == "SAC") "PUSH_BUNT" else "DRAG" }
                        styleCounts[stCode] = (styleCounts[stCode] ?: 0) + 1
                    }
                }
            }

            tryoutCandidates.firstOrNull { it.name.equals(pl.name, ignoreCase = true) && it.homeToFirstSec > 0.5 }
                ?.let { timedH2f.add(it.homeToFirstSec) }

            if (pa == 0 && pl.bats != "L") return@mapNotNull null

            val domStyleCode = styleCounts.maxByOrNull { it.value }?.key.orEmpty()
            val domLabel = Presets.SHORT_GAME_STYLES.firstOrNull { it.first == domStyleCode }?.second
                ?: if (pa > 0) "Short Game" else "—"
            val bestH2f = timedH2f.minOrNull()?.let { String.format(Locale.US, "%.2fs", it) } ?: "—"

            SlapHitterAnalyticsRow(
                playerId = pl.id,
                number = pl.number,
                name = pl.name,
                bats = pl.bats,
                totalShortGamePa = pa,
                shortGameHits = hits,
                baOnShortGameText = if (pa > 0) {
                    if (hits >= pa) "1.000" else String.format(Locale.US, ".%03d", ((hits * 1000.0) / pa).roundToInt())
                } else "—",
                primaryStyleLabel = domLabel,
                bestHomeToFirstSecText = bestH2f,
            )
        }.sortedByDescending { it.totalShortGamePa }
    }

    fun buildFirstAndThirdDefensiveLibrary(games: List<GameModel>): List<FirstAndThirdPlayTemplate> {
        val counts = mutableMapOf<String, Triple<Int, Int, Int>>() // code -> (run, outs, r3Held)
        games.forEach { g ->
            g.events.forEach { ev ->
                if (ev.note.startsWith("1ST3RD:", ignoreCase = true)) {
                    val code = ev.note.removePrefix("1ST3RD:").substringBefore(" ").trim()
                    val prev = counts[code] ?: Triple(0, 0, 0)
                    val outsAdd = ev.runnerMoves.count { it.out } + (if (ev.batterOut) 1 else 0)
                    val r3Scored = ev.runnerMoves.any { it.from == 3 && (it.scored || it.to == 4) }
                    counts[code] = Triple(prev.first + 1, prev.second + outsAdd, prev.third + if (!r3Scored) 1 else 0)
                }
            }
        }
        val templates = listOf(
            Triple("FAKE_2B_SNAP_3B", "Catcher Pump-Fake 2B → Snap Throw 3B", "Wristband #21 • 3B holds inside bag for back-pick on aggressive R3 lead"),
            Triple("SS_CIRCLE_CUT", "Throw Through to SS at Back of Circle", "Wristband #24 • SS cuts at 46 ft; reads R3 break Home vs tag at 2B"),
            Triple("2B_SHORT_CUT", "2B Short Cut Inside Baseline", "Wristband #31 • SS covers 2B bag while 2B cuts 15 ft behind pitcher"),
            Triple("STRAIGHT_THROUGH_2B", "Gun Straight Through to 2B (2 Outs)", "Wristband #34 • Take guaranteed 3rd out at 2B before R3 crosses Home"),
            Triple("CIRCLE_LOOK_BACK_LOCK", "Quick Return to Pitcher Circle (Look-Back Lock)", "Wristband #12 • Freeze R1 & R3 immediately under Circle Look-Back Rule"),
        )
        return templates.map { (code, title, steps) ->
            val c = counts[code] ?: Triple(0, 0, 0)
            FirstAndThirdPlayTemplate(
                code = code,
                title = title,
                signalCue = steps.substringBefore("•").trim(),
                executionSteps = steps.substringAfter("•").trim(),
                timesRun = c.first,
                outsRecorded = c.second,
                r3HeldOrOutCount = c.third,
            )
        }
    }

    fun computeSacBuntAndSqueezeScorecard(
        games: List<GameModel>,
        filterTeamId: String? = null,
    ): SacBuntSqueezeScorecard {
        var attempts = 0
        var advances = 0
        var buntHits = 0
        var popOuts = 0

        games.forEach { g ->
            val st = ScoreEngine.deriveGameState(g)
            st.playLog.forEach { pl ->
                val ev = g.events.getOrNull(pl.evIndex) ?: return@forEach
                val offTeamId = if (pl.half == "top") g.away.teamId else g.home.teamId
                if (!filterTeamId.isNullOrBlank() && offTeamId != filterTeamId) return@forEach
                val isBunt = ev.code in setOf("SAC", "BUNT1B") ||
                    ev.shortGameStyle in setOf("DRAG", "PUSH_BUNT") ||
                    (ev.code == "PO" && ev.shortGameStyle.isNotBlank())
                if (isBunt) {
                    attempts += 1
                    if (ev.code == "BUNT1B") {
                        buntHits += 1
                        advances += 1
                    } else if (ev.code == "SAC" || ev.runnerMoves.any { it.scored || (!it.out && it.to > it.from) }) {
                        advances += 1
                    } else if (ev.code == "PO" || ev.notation.startsWith("P")) {
                        popOuts += 1
                    }
                }
            }
        }

        return SacBuntSqueezeScorecard(
            totalBuntAttempts = attempts,
            successfulAdvancesOrScores = advances,
            buntBaseHits = buntHits,
            poppedUpBuntOuts = popOuts,
            executionPctText = if (attempts > 0) "${(advances * 100) / attempts}%" else "—",
            popUpAvoidedPctText = if (attempts > 0) "${((attempts - popOuts) * 100) / attempts}%" else "—",
        )
    }

    fun checkLiveBatterShortGameThreat(
        batter: LineupSlot?,
        activeGame: GameModel?,
        allGames: List<GameModel>,
    ): LiveShortGameThreatAlert {
        if (batter == null) {
            return LiveShortGameThreatAlert(false, "", "", 0, "", "")
        }
        val pool = buildList {
            activeGame?.let { add(it) }
            allGames.filter { it.id != activeGame?.id }.forEach { add(it) }
        }
        var count = 0
        val zoneHits = mutableMapOf<String, Int>()
        pool.forEach { g ->
            val st = ScoreEngine.deriveGameState(g)
            val allRoster = (g.away.roster + g.home.roster).associateBy { it.playerId }
            st.playLog.filter { pl ->
                val slot = allRoster[pl.batterPlayerId]
                pl.batterPlayerId == batter.playerId ||
                    (slot != null && slot.name.equals(batter.name, ignoreCase = true) && slot.number == batter.number)
            }.forEach { pl ->
                val ev = g.events.getOrNull(pl.evIndex) ?: return@forEach
                if (isShortGamePlay(ev)) {
                    count += 1
                    val zk = ev.location.ifBlank { "3B/Circle" }
                    zoneHits[zk] = (zoneHits[zk] ?: 0) + 1
                }
            }
        }
        val domZone = zoneHits.maxByOrNull { it.value }?.key ?: "3B/5-6 Hole"
        val isThreat = count >= 2
        val headline = if (isThreat) {
            "⚡ SHORT-GAME THREAT: #${batter.number} ${batter.name} has $count charted bunt/slap attempts (favors $domZone) — Pull Corners In!"
        } else ""

        return LiveShortGameThreatAlert(
            isThreatActive = isThreat,
            batterNumber = batter.number,
            batterName = batter.name,
            priorShortGameCount = count,
            dominantZoneLabel = domZone,
            bannerHeadline = headline,
        )
    }

    // -------------------------------------------------------------------------
    // WAVE 13: 6-PLANE WINDMILL SPIN LAB, HIGH-LADDER VS KNEE-CAP DROP SPLIT,
    //          35/40/43-FT REACTION MPH, WEEKEND CIRCLE LOAD & SPINNER DRILLS
    // -------------------------------------------------------------------------

    val WINDMILL_SPIN_PLANES: List<WindmillSpinPlaneDef> = listOf(
        WindmillSpinPlaneDef("RISE", "6-12 Backspin Riseball", "6 → 12 Backspin (4-Seam)", "Letters to Eye-Level Ladder (Zones 1–3, 10)", "Late vertical hop above barrel plane"),
        WindmillSpinPlaneDef("PEEL", "12-6 Peel Drop", "12 → 6 True Topspin", "Front Knee-Cap Edge (Zones 7–9, 11)", "Fastball tunnel that falls off table late"),
        WindmillSpinPlaneDef("ROLLOVER", "1-7 Rollover Drop", "1 → 7 Wrist-Rollover Topspin", "Back-Foot / Low Corner (Zones 7 & 9)", "Heavy ground-ball rollover into infield"),
        WindmillSpinPlaneDef("SCREW", "3-9 Inside Screwball", "3 → 9 Bullet/Sidespin", "RHB Hands / Inside River (Zone 4/12)", "Jams hands & freezes inside-out slappers"),
        WindmillSpinPlaneDef("CURVE", "9-3 Sweeping Curve", "9 → 3 Horizontal Spin", "Outside Black + 1 Ball Off (Zone 6/13)", "Sweeps away from barrel reach"),
        WindmillSpinPlaneDef("CHANGE", "Flip / Circle Palm Change-Off", "Dead-Spin / 12–14 mph Off", "Below Knees Tunnel (Zones 8 & 11)", "Disrupts front-foot timing before high Rise"),
    )

    fun computeWindmillVerticalLadderSplit(
        games: List<GameModel>,
        pitcherIdFilter: String? = null,
    ): WindmillVerticalSplitReport {
        var highPitches = 0
        var highWhiffs = 0
        var lowPitches = 0
        var lowSuccess = 0

        games.forEach { g ->
            g.events.forEach { ev ->
                if (ev.type == "PITCH" && ev.pitchZone > 0) {
                    if (ev.pitchZone in setOf(1, 2, 3, 10) || ev.pitchType.equals("RISE", true)) {
                        highPitches += 1
                        if (ev.call == "SWINGING_STRIKE") highWhiffs += 1
                    } else if (ev.pitchZone in setOf(7, 8, 9, 11) || ev.pitchType in setOf("DROP", "PEEL", "ROLLOVER")) {
                        lowPitches += 1
                        if (ev.call in setOf("CALLED_STRIKE", "SWINGING_STRIKE")) lowSuccess += 1
                    }
                } else if (ev.type == "PLAY" && ev.pitchZone in setOf(7, 8, 9, 11)) {
                    lowPitches += 1
                    if (ev.code in setOf("GO", "DP", "K", "KC")) lowSuccess += 1
                }
            }
        }

        val _unused = pitcherIdFilter
        val highPct = if (highPitches > 0) "${(highWhiffs * 100) / highPitches}%" else "—"
        val lowPct = if (lowPitches > 0) "${(lowSuccess * 100) / lowPitches}%" else "—"
        val summary = if (highPitches == 0 && lowPitches == 0) {
            "— (Tag pitch zones 1–3/10 for Eye-Level Rise Chase & zones 7–9/11 for Knee-Cap Drop Rollovers)"
        } else {
            "High Ladder Whiff Rate: $highPct ($highWhiffs/$highPitches) • Low Drop Strike/GB Rate: $lowPct ($lowSuccess/$lowPitches)"
        }

        return WindmillVerticalSplitReport(
            highLadderPitches = highPitches,
            highLadderWhiffs = highWhiffs,
            highLadderWhiffPctText = highPct,
            lowKneeDropPitches = lowPitches,
            lowKneeStrikesAndGrounders = lowSuccess,
            lowKneeSuccessPctText = lowPct,
            coachingSummary = summary,
        )
    }

    /**
     * 13.3 Computes real plate reaction time (accounting for ~3.5 ft fastpitch stride release extension
     * vs ~55.0 ft MLB 60'6" stride release extension) so parents, players & college scouts see exact MLB-equivalent MPH!
     */
    fun computeFastpitchReactionEquivalentMph(
        rawMph: Double,
        rubberDistanceFt: Int, // 35 (10U), 40 (12U), 43 (14U / HS / College)
        ballSizeInches: Int = 12,
    ): FastpitchEquivalentVelocityResult {
        val cleanMph = rawMph.coerceIn(25.0, 85.0)
        val fpStrideFt = when {
            rubberDistanceFt <= 35 -> 3.0
            rubberDistanceFt <= 40 -> 3.4
            else -> 3.8
        }
        val fpFlightFt = (rubberDistanceFt - fpStrideFt).coerceAtLeast(28.0)
        val fps = cleanMph * 1.46667
        val dragFactor = if (ballSizeInches == 11) 1.03 else 1.045
        val reactionSec = (fpFlightFt / fps) * dragFactor

        // MLB 60'6" mound minus ~5.5 ft extension = 55.0 ft flight with ~1.04 drag factor
        val mlbFlightFt = 55.0 * 1.04
        val equivFps = mlbFlightFt / reactionSec.coerceAtLeast(0.20)
        val equivMph = equivFps / 1.46667

        val badge = when {
            equivMph >= 95.0 -> "Power D1 / Pro Reaction Tier"
            equivMph >= 88.0 -> "Varsity / National Showcase Tier"
            equivMph >= 80.0 -> "Competitive Travel Tier"
            else -> "Developing Command Tier"
        }

        return FastpitchEquivalentVelocityResult(
            actualMph = cleanMph,
            rubberDistanceFt = rubberDistanceFt,
            ballSizeInches = ballSizeInches,
            reactionWindowSec = (reactionSec * 1000.0).roundToInt() / 1000.0,
            equivalentBaseball60Ft6Mph = (equivMph * 10.0).roundToInt() / 10.0,
            comparisonBadge = badge,
        )
    }

    fun computeFastpitchWeekendCircleWorkload(
        games: List<GameModel>,
        referenceDateIso: String = ScoreEngine.todayIso(),
    ): List<FastpitchWeekendCircleWorkloadRow> {
        val cutoffIso = runCatching {
            java.time.LocalDate.parse(referenceDateIso).minusDays(6).toString()
        }.getOrDefault(referenceDateIso)
        data class Acc(
            val name: String,
            val teamShort: String,
            var apps: Int = 0,
            var pitches: Int = 0,
            var stressInnings: Int = 0,
        )
        val map = linkedMapOf<String, Acc>()

        games.filter { it.sport == "softball" && it.date >= cutoffIso && it.date <= referenceDateIso }.forEach { g ->
            val st = ScoreEngine.deriveGameState(g)
            listOf(g.away to st.away, g.home to st.home).forEach { (setup, side) ->
                side.pitcherStats.forEach { (pid, ps) ->
                    val pc = ps.pitches
                    if (pc > 0) {
                        val slot = setup.roster.firstOrNull { it.playerId == pid }
                        val name = slot?.name ?: ps.name.ifBlank { pid }
                        val key = "${name.lowercase()}_${setup.shortName}"
                        val acc = map.getOrPut(key) { Acc(name, setup.shortName) }
                        acc.apps += 1
                        acc.pitches += pc
                        acc.stressInnings += (pc / 22)
                    }
                }
            }
        }

        return map.values.map { a ->
            val (tier, note) = when {
                a.pitches >= 260 || a.apps >= 5 -> "HEAVY_WEEKEND" to "${a.pitches} windmill pitches across ${a.apps} games in 7d — rotate #2/#3 circle arm & prioritize active recovery."
                a.pitches >= 150 || a.apps >= 3 -> "STEADY" to "${a.pitches} pitches across ${a.apps} games — monitor leg drive & wrist snap sharpness."
                else -> "FRESH" to "${a.pitches} pitches across ${a.apps} game(s) — fresh circle availability."
            }
            FastpitchWeekendCircleWorkloadRow(
                pitcherName = a.name,
                teamShort = a.teamShort,
                appearances7d = a.apps,
                totalPitches7d = a.pitches,
                highStressInnings7d = a.stressInnings,
                workloadTier = tier,
                advisoryNote = note,
            )
        }.sortedByDescending { it.totalPitches7d }
    }

    fun buildProtectedDaySafeSpinnerDrillCard(referenceDateIso: String = ScoreEngine.todayIso()): Pair<String, List<String>> {
        val safeOpenDate = ScoreEngine.nextOpenPracticeDate(referenceDateIso)
        val drills = listOf(
            "1. Close-Range Spinner Puck Snap (3 min • 12 ft): Confirm pure 6-12 Rise & 12-6 Peel axis with zero wobble on the flat puck.",
            "2. Knee-Isolation Figure-8 Wrist Snap (4 min • 22 ft): Tall posture, brush-trigger at back hip, loose fingertips.",
            "3. Stride-Line Resistance Drive (5 min • Full Rubber): Explosive front-leg block & drag-toe contact without crow-hop replant.",
            "4. 7-Spot Vertical Ladder & Knee-Drop Tunnel (5 min): Pair 1 below-knee Flip Change followed immediately by an eye-level Rise.",
            "5. 1st-and-3rd Circle Look-Back Finish (3 min): Receive hard catcher return in circle, scan R3/R1 shoulders, lock runners.",
        )
        return safeOpenDate to drills
    }

    // -------------------------------------------------------------------------
    // WAVE 14: TIMED SHOWCASE DROP-DEAD REVERT SCORE AUDITOR & 60-FT POP TIME
    // -------------------------------------------------------------------------

    fun computeDropDeadRevertScoreAudit(
        game: GameModel,
        st: DerivedGameState,
    ): DropDeadRevertAuditReport {
        val liveAway = st.away.runs
        val liveHome = st.home.runs

        // Determine the last FULLY completed inning:
        // If game is over cleanly after bottom half or still in top half of inning N (N > 1), last full inning is N - 1.
        // Exception under USA/USSSA Drop-Dead Rule: if in Bottom of Inning N and Home team has tied or taken the lead
        // in Bottom N, or if Top N completed and Home was ALREADY ahead entering Bottom N, examine completed innings!
        val lastFullInn = when {
            st.isOver && st.inning >= 1 && st.half == "bottom" && st.outs >= 3 -> st.inning
            st.inning <= 1 -> 0
            else -> st.inning - 1
        }

        var revAway = 0
        var revHome = 0
        for (i in 1..lastFullInn) {
            revAway += st.away.inningRuns[i] ?: 0
            revHome += st.home.inningRuns[i] ?: 0
        }

        // Standard USSSA / USA Showcase Drop-Dead exception: if in Bottom of current inning and Home team
        // already scored enough in Bottom N to TIE or LEAD, OR Home was already leading after Top N:
        val inBottomIncomplete = !st.isOver && st.half == "bottom" && st.inning >= 1
        val topCurrentAway = revAway + (st.away.inningRuns[st.inning] ?: 0)
        val explanation: String
        if (lastFullInn == 0) {
            revAway = liveAway
            revHome = liveHome
            explanation = "Inning 1 is not yet complete — showcase pool score stands at current live tally ($liveAway–$liveHome)."
        } else if (inBottomIncomplete && liveHome >= topCurrentAway && revHome >= topCurrentAway) {
            revAway = topCurrentAway
            explanation = "Bottom ${st.inning} in progress with Home (${st.home.shortName}) already ahead of Visitor's Top-${st.inning} total — Home victory stands without reverting!"
        } else {
            explanation = "Under strict Drop-Dead Revert rules, an incomplete inning (${if (st.half == "top") "Top" else "Bottom"} ${st.inning}) reverts to the score at the end of the last completed full inning (End of Inning $lastFullInn: ${st.away.shortName} $revAway, ${st.home.shortName} $revHome)."
        }

        val differs = revAway != liveAway || revHome != liveHome
        return DropDeadRevertAuditReport(
            liveAwayRuns = liveAway,
            liveHomeRuns = liveHome,
            lastCompletedFullInning = lastFullInn,
            revertedAwayRuns = revAway,
            revertedHomeRuns = revHome,
            finishInningHeadline = "Finish-the-Inning / Live: ${st.away.shortName} $liveAway — ${st.home.shortName} $liveHome",
            dropDeadRevertHeadline = "Drop-Dead Revert (End Inn $lastFullInn): ${st.away.shortName} $revAway — ${st.home.shortName} $revHome",
            revertChangesScore = differs,
            rulebookExplanation = explanation,
        )
    }

    fun evaluateFastpitch60FtPopTime(
        popTimeSec: Double,
        runner60FtStealSec: Double = 3.05,
        pitchDeliveryToGloveSec: Double = 0.44,
    ): Fastpitch60FtPopTimeReport {
        val cleanPop = popTimeSec.coerceIn(1.30, 3.20)
        val totalBatterySec = pitchDeliveryToGloveSec + cleanPop
        val margin = runner60FtStealSec - totalBatterySec
        val tier = when {
            cleanPop <= 1.78 -> "Elite College Showcase (<1.78s on 60-ft Diamond)"
            cleanPop <= 1.92 -> "Plus Varsity / National Travel (1.79–1.92s)"
            cleanPop <= 2.08 -> "Solid Travel Starter (1.93–2.08s)"
            else -> "Developing Exchange (>2.08s — Focus Glove-to-Ear Transfer)"
        }
        val cue = if (margin >= 0.08) {
            String.format(Locale.US, "Beats %.2fs 60-ft runner by +%.2fs! Keep low athletic knee/jab-step posture & stick low-rise borderline pitches.", runner60FtStealSec, margin)
        } else {
            String.format(Locale.US, "Tight margin (%+.2fs vs %.2fs slapper steal) — shorten glove-to-ear transfer & clear batter's box lane fast.", margin, runner60FtStealSec)
        }
        return Fastpitch60FtPopTimeReport(
            popTimeSec = (cleanPop * 100.0).roundToInt() / 100.0,
            runnerStealSec = runner60FtStealSec,
            netTagMarginSec = (margin * 100.0).roundToInt() / 100.0,
            benchmarkTier = tier,
            framingAndFootworkCue = cue,
        )
    }
}
