package com.chadgeist.diamondscorekeeper.domain

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class SmartPlayDefaults(
    val batterTo: Int,
    val batterOut: Boolean,
    val moves: List<RunnerMove>,
)

object ScoreEngine {

    fun todayIso(): String = LocalDate.now().toString()

    fun formatIp(outsRecorded: Int): String = "${outsRecorded / 3}.${outsRecorded % 3}"

    fun fmtRate(num: Double, den: Double): String {
        if (den <= 0.0) return ".000"
        val v = num / den
        val raw = String.format(Locale.US, "%.3f", v)
        return if (v >= 1.0) raw else raw.removePrefix("0")
    }

    private class MutableSideRuntime(setup: GameSideSetup, rules: GameRules) {
        private val isCoachPitchMode: Boolean = rules.coachPitch
        val teamId: String? = setup.teamId
        val name: String = setup.name
        val shortName: String = setup.shortName
        val colorHex: String = setup.colorHex
        val lineup: MutableList<LineupSlot> = setup.lineup.toMutableList()
        val roster: MutableList<LineupSlot> = (if (setup.roster.isNotEmpty()) setup.roster else setup.lineup).toMutableList()
        val defense: MutableMap<String, String> = setup.defense.toMutableMap()

        var runs: Int = 0
        var hits: Int = 0
        var errors: Int = 0
        val inningRuns: MutableMap<Int, Int> = mutableMapOf()
        var batterIdx: Int = 0
        val batterStats: MutableMap<String, BatterStats> = linkedMapOf()
        val pitcherStats: MutableMap<String, PitcherStats> = linkedMapOf()
        val pitcherOrder: MutableList<String> = mutableListOf()
        val fairPlay: MutableMap<String, FairPlayStats> = linkedMapOf()
        val scorebook: MutableMap<Int, MutableMap<Int, MutableList<ScorebookCell>>> = mutableMapOf()
        val burnedIds: MutableSet<String> = mutableSetOf()
        val burnedPitcherIds: MutableSet<String> = mutableSetOf()
        var stintBF: Int = 0
        var stintCompletedHalf: Boolean = false
        var moundVisitsLeft: Int = rules.moundVisitLimit
        var moundVisitsUsed: Int = 0
        var absChallengesLeft: Int = rules.absChallengeLimit
        var replayChallengesLeft: Int = rules.replayChallengeLimit

        init {
            lineup.forEachIndexed { idx, p ->
                batterStats[p.playerId] = BatterStats(p.playerId, p.number, p.name)
                fairPlay[p.playerId] = FairPlayStats()
                scorebook[idx] = mutableMapOf()
            }
            roster.forEach { p ->
                if (!fairPlay.containsKey(p.playerId)) fairPlay[p.playerId] = FairPlayStats()
            }
            ensureCurrentPitcherRegistered()
            advancePastFlexIfNeeded()
        }

        fun findPlayer(pid: String?): LineupSlot? {
            if (pid.isNullOrBlank()) return null
            return lineup.find { it.playerId == pid } ?: roster.find { it.playerId == pid }
        }

        fun ensureCurrentPitcherRegistered() {
            if (isCoachPitchMode) return
            val pid = defense["P"] ?: return
            if (pid.isBlank()) return
            if (!pitcherStats.containsKey(pid)) {
                val pl = findPlayer(pid) ?: LineupSlot(pid, "?", "Pitcher", 25, "R", "R", "P")
                pitcherStats[pid] = PitcherStats(pl.playerId, pl.number, pl.name, pl.age, pl.throwsHand)
                pitcherOrder.add(pid)
            }
        }

        fun advancePastFlexIfNeeded() {
            if (lineup.isEmpty()) return
            var guard = 0
            while (lineup[batterIdx].isFlexOnly && guard < lineup.size) {
                batterIdx = (batterIdx + 1) % lineup.size
                guard++
            }
        }

        fun pushCell(slotIdx: Int, inn: Int, cell: ScorebookCell) {
            val slotMap = scorebook.getOrPut(slotIdx) { mutableMapOf() }
            val list = slotMap.getOrPut(inn) { mutableListOf() }
            list.add(cell)
        }

        fun markCellBase(slotIdx: Int, inn: Int, baseNum: Int, scored: Boolean) {
            val list = scorebook[slotIdx]?.get(inn) ?: return
            val last = list.lastOrNull() ?: return
            last.maxBase = max(last.maxBase, baseNum)
            if (scored) last.scored = true
        }

        fun markCellOut(slotIdx: Int, inn: Int, outNum: Int) {
            val list = scorebook[slotIdx]?.get(inn) ?: return
            val last = list.lastOrNull() ?: return
            last.outNum = outNum
        }

        fun toImmutable(): SideDerivedState = SideDerivedState(
            teamId = teamId,
            name = name,
            shortName = shortName,
            colorHex = colorHex,
            lineup = lineup.toList(),
            roster = roster.toList(),
            defense = defense.toMap(),
            runs = runs,
            hits = hits,
            errors = errors,
            inningRuns = inningRuns.toMap(),
            batterIdx = batterIdx,
            batterStats = batterStats.toMap(),
            pitcherStats = pitcherStats.toMap(),
            pitcherOrder = pitcherOrder.toList(),
            fairPlay = fairPlay.toMap(),
            scorebook = scorebook.mapValues { (_, m) -> m.mapValues { (_, l) -> l.toList() } },
            burnedIds = burnedIds.toSet(),
            burnedPitcherIds = burnedPitcherIds.toSet(),
            moundVisitsLeft = moundVisitsLeft,
            moundVisitsUsed = moundVisitsUsed,
            absChallengesLeft = absChallengesLeft,
            replayChallengesLeft = replayChallengesLeft,
        )
    }

    fun deriveGameState(game: GameModel): DerivedGameState {
        val rules = game.rules
        val regInnings = max(1, rules.innings)

        val away = MutableSideRuntime(game.away, rules)
        val home = MutableSideRuntime(game.home, rules)

        var inning = 1
        var half = "top"
        var outs = 0
        var balls = 0
        var strikes = 0
        var halfRuns = 0
        var disengagements = 0
        var paPitches = 0
        val currentPaPitchDots = mutableListOf<PaPitchDot>()
        var firstPitchEpochMs = 0L
        var lightningDelayEpochMs = 0L
        val pitcherCallHistory = mutableMapOf<String, MutableList<Boolean>>()
        val pitcherFirstInningMap = mutableMapOf<String, Int>()
        val pitcherVeloByInning = mutableMapOf<String, MutableList<Pair<Int, Int>>>() // (inning, mph)
        val pitcherFirstPitchTotals = mutableMapOf<String, Int>()
        val pitcherTwoStrikeZones = mutableMapOf<String, MutableMap<Int, Int>>()
        val pitcherTwoStrikeTypes = mutableMapOf<String, MutableMap<String, Int>>()
        // IntArray(4): [ab, h, k, bb]
        val pitcherVsLeft = mutableMapOf<String, IntArray>()
        val pitcherVsRight = mutableMapOf<String, IntArray>()
        val isSummaryBoxImport = game.rules.seasonTag == "Imported Box Score" ||
            game.id.startsWith("imp_") ||
            game.id.startsWith("gm_imp_")
        var isOver = isSummaryBoxImport && game.status == "final"
        var endReason = if (isOver) "Final" else ""

        val fairPlayCredited = mutableSetOf<String>()
        val extraResourcesGranted = mutableSetOf<Int>()
        var bases = mutableMapOf<Int, BaseOccupant?>(1 to null, 2 to null, 3 to null)
        val playLog = mutableListOf<PlayLogEntry>()

        fun offSide() = if (half == "top") away else home
        fun defSide() = if (half == "top") home else away
        fun offKey() = if (half == "top") "away" else "home"
        fun defKey() = if (half == "top") "home" else "away"

        fun ensureInningBucket(s: MutableSideRuntime, inn: Int) {
            if (!s.inningRuns.containsKey(inn)) s.inningRuns[inn] = 0
        }

        fun creditFairPlay() {
            val key = "${inning}_$half"
            if (!fairPlayCredited.add(key)) return
            val def = defSide()
            val posByPlayer = mutableMapOf<String, String>()
            def.defense.forEach { (pos, pid) -> if (pid.isNotBlank()) posByPlayer[pid] = pos }
            def.lineup.forEach { p ->
                val fp = def.fairPlay.getOrPut(p.playerId) { FairPlayStats() }
                val pos = posByPlayer[p.playerId]
                if (pos != null) {
                    fp.positions[pos] = (fp.positions[pos] ?: 0) + 1
                    if (pos in setOf("LF", "CF", "RF", "SF")) fp.outfieldInnings++ else fp.infieldInnings++
                } else {
                    fp.benchInnings++
                }
            }
        }

        fun placeTiebreakerRunnerIfNeeded() {
            if (!rules.tiebreakerRunnerOn2nd || inning <= regInnings) return
            val off = offSide()
            if (off.lineup.isEmpty()) return
            var prevIdx = (off.batterIdx - 1 + off.lineup.size) % off.lineup.size
            if (off.lineup[prevIdx].isFlexOnly && off.lineup.size > 1) {
                prevIdx = (prevIdx - 1 + off.lineup.size) % off.lineup.size
            }
            val runner = off.lineup[prevIdx]
            bases[2] = BaseOccupant(
                playerId = runner.playerId,
                slotIdx = prevIdx,
                pitcherId = defSide().defense["P"],
                earnedPossible = false,
            )
            off.pushCell(prevIdx, inning, ScorebookCell("ITB", "ITB 2B", maxBase = 2))
        }

        fun grantExtraResources(inn: Int) {
            if (inn <= regInnings || !extraResourcesGranted.add(inn)) return
            if (rules.moundVisitLimit > 0) {
                away.moundVisitsLeft += 1
                home.moundVisitsLeft += 1
            }
            if (rules.replayChallengeLimit > 0) {
                if (away.replayChallengesLeft == 0) away.replayChallengesLeft = 1
                if (home.replayChallengesLeft == 0) home.replayChallengesLeft = 1
            }
        }

        fun transitionHalfInning() {
            creditFairPlay()
            defSide().stintCompletedHalf = true
            outs = 0
            balls = 0
            strikes = 0
            halfRuns = 0
            disengagements = 0
            paPitches = 0
            currentPaPitchDots.clear()
            bases = mutableMapOf(1 to null, 2 to null, 3 to null)

            val completedInningForHome = if (half == "top") inning - 1 else inning
            for (mr in rules.mercyRules) {
                if (half == "top" && inning >= mr.inning && (home.runs - away.runs) >= mr.diff) {
                    isOver = true
                    endReason = "Mercy Rule (${mr.diff} after ${mr.inning})"
                    return
                }
                if (half == "bottom" && completedInningForHome >= mr.inning && abs(home.runs - away.runs) >= mr.diff) {
                    isOver = true
                    endReason = "Mercy Rule (${mr.diff} after $inning)"
                    return
                }
            }

            if (half == "top") {
                if (inning >= regInnings && home.runs > away.runs) {
                    isOver = true
                    endReason = "Final"
                    return
                }
                half = "bottom"
                ensureInningBucket(home, inning)
                placeTiebreakerRunnerIfNeeded()
            } else {
                if (inning >= regInnings && home.runs != away.runs) {
                    isOver = true
                    endReason = "Final"
                    return
                }
                inning += 1
                half = "top"
                grantExtraResources(inning)
                ensureInningBucket(away, inning)
                placeTiebreakerRunnerIfNeeded()
            }
        }

        fun addRunForRunner(occ: BaseOccupant, isEarned: Boolean, rbiBatterId: String?): Boolean {
            val off = offSide()
            val def = defSide()
            ensureInningBucket(off, inning)

            val capActive = rules.runCapPerInning > 0 && !(rules.uncappedFinalInning && inning >= regInnings)
            if (capActive && halfRuns >= rules.runCapPerInning) return false

            off.runs += 1
            off.inningRuns[inning] = (off.inningRuns[inning] ?: 0) + 1
            halfRuns += 1

            val rPlayer = off.findPlayer(occ.playerId)
            val rStats = off.batterStats.getOrPut(occ.playerId) {
                BatterStats(occ.playerId, rPlayer?.number ?: "?", rPlayer?.name ?: "Runner")
            }
            rStats.r += 1
            off.markCellBase(occ.slotIdx, inning, 4, true)

            val respPid = occ.pitcherId ?: def.defense["P"]
            if (!rules.coachPitch && !respPid.isNullOrBlank()) {
                def.pitcherStats[respPid]?.let { ps ->
                    ps.r += 1
                    if (isEarned && occ.earnedPossible) ps.er += 1
                }
            }
            if (!rbiBatterId.isNullOrBlank()) {
                off.batterStats[rbiBatterId]?.let { it.rbi += 1 }
            }
            return true
        }

        fun advanceBatterPointer(off: MutableSideRuntime, def: MutableSideRuntime) {
            disengagements = 0
            paPitches = 0
            currentPaPitchDots.clear()
            def.stintBF += 1
            if (off.lineup.isEmpty()) return
            off.batterIdx = (off.batterIdx + 1) % off.lineup.size
            off.advancePastFlexIfNeeded()
        }

        fun recordPitchOnPitcher(
            def: MutableSideRuntime,
            isStrike: Boolean,
            bStats: BatterStats?,
            pitchType: String = "",
            velocityMph: Int = 0,
        ) {
            if (!rules.coachPitch) {
                val pid = def.defense["P"]
                if (!pid.isNullOrBlank()) {
                    def.ensureCurrentPitcherRegistered()
                    pitcherCallHistory.getOrPut(pid) { mutableListOf() }.add(isStrike)
                    if (paPitches == 0) {
                        pitcherFirstPitchTotals[pid] = (pitcherFirstPitchTotals[pid] ?: 0) + 1
                    }
                    def.pitcherStats[pid]?.let { ps ->
                        if (paPitches == 0 && isStrike) {
                            ps.firstPitchStrikes += 1
                        }
                        ps.pitches += 1
                        if (isStrike) ps.strikes += 1 else ps.balls += 1
                        if (pitchType.isNotBlank()) {
                            ps.pitchTypeCounts[pitchType] = (ps.pitchTypeCounts[pitchType] ?: 0) + 1
                        }
                        if (velocityMph > 0) {
                            ps.maxVelocityMph = max(ps.maxVelocityMph, velocityMph)
                            ps.veloSamples += 1
                            ps.veloSum += velocityMph
                            pitcherFirstInningMap.putIfAbsent(pid, inning)
                            pitcherVeloByInning.getOrPut(pid) { mutableListOf() }.add(inning to velocityMph)
                        }
                    }
                }
            }
            paPitches += 1
            bStats?.let { it.pitchesSeen += 1 }
        }

        fun checkAutoHalfEnd() {
            if (isOver) return
            if (half == "bottom" && inning >= regInnings && home.runs > away.runs) {
                isOver = true
                endReason = "Walk-off Final"
                return
            }
            val capActive = rules.runCapPerInning > 0 && !(rules.uncappedFinalInning && inning >= regInnings)
            if (outs >= 3 || (capActive && halfRuns >= rules.runCapPerInning)) {
                transitionHalfInning()
            }
        }

        fun applyForceWalkOrHbp(
            code: String,
            label: String,
            evIndex: Int,
            off: MutableSideRuntime,
            def: MutableSideRuntime,
            batter: LineupSlot,
            slotIdx: Int,
            bStats: BatterStats?,
            pStats: PitcherStats?,
            pitcherId: String?,
            srcEv: GameEvent? = null,
        ) {
            val startB = balls
            val startS = strikes
            bStats?.let {
                it.pa += 1
                it.qab += 1 // Walk / HBP always qualifies as a Quality At-Bat
                if (code == "BB") it.bb += 1
                if (code == "HBP") it.hbp += 1
            }
            pStats?.let {
                it.bf += 1
                if (code == "BB") it.bb += 1
                if (code == "HBP") it.hbp += 1
            }

            var runsScored = 0
            val nextBases = bases.toMutableMap()
            val b1 = bases[1]
            val b2 = bases[2]
            val b3 = bases[3]
            if (b1 != null && b2 != null && b3 != null) {
                if (addRunForRunner(b3, true, batter.playerId)) runsScored++
                nextBases[3] = b2; off.markCellBase(b2.slotIdx, inning, 3, false)
                nextBases[2] = b1; off.markCellBase(b1.slotIdx, inning, 2, false)
            } else if (b1 != null && b2 != null) {
                nextBases[3] = b2; off.markCellBase(b2.slotIdx, inning, 3, false)
                nextBases[2] = b1; off.markCellBase(b1.slotIdx, inning, 2, false)
            } else if (b1 != null) {
                nextBases[2] = b1; off.markCellBase(b1.slotIdx, inning, 2, false)
            }
            nextBases[1] = BaseOccupant(batter.playerId, slotIdx, pitcherId, true)
            bases = nextBases
            balls = 0
            strikes = 0

            off.pushCell(slotIdx, inning, ScorebookCell(code, code, maxBase = 1, balls = startB, strikes = startS))
            playLog.add(
                PlayLogEntry(
                    evIndex = evIndex,
                    inning = inning,
                    half = half,
                    summary = "#${batter.number} ${batter.name}: $label${if (runsScored > 0) " (1 R)" else ""}",
                    playCode = code,
                    notation = code,
                    batterTo = 1,
                    batterPlayerId = batter.playerId,
                    pitcherPlayerId = pitcherId.orEmpty(),
                    videoUri = srcEv?.videoUri.orEmpty(),
                    videoStartMs = srcEv?.videoStartMs ?: 0L,
                    videoEndMs = srcEv?.videoEndMs ?: 0L,
                )
            )
            advanceBatterPointer(off, def)
            checkAutoHalfEnd()
        }

        fun applySimpleStrikeout(
            code: String,
            evIndex: Int,
            off: MutableSideRuntime,
            def: MutableSideRuntime,
            batter: LineupSlot,
            slotIdx: Int,
            bStats: BatterStats?,
            pStats: PitcherStats?,
            customLabel: String = "",
            srcEv: GameEvent? = null,
        ) {
            val startB = balls
            val startS = strikes
            val curPid = def.defense["P"].orEmpty()
            bStats?.let {
                it.pa += 1
                it.ab += 1
                it.k += 1
                if (code == "KC") it.kc += 1
                if (paPitches >= 6) it.qab += 1 // 6+ pitch battle is a Quality At-Bat
            }
            pStats?.let {
                it.bf += 1
                it.k += 1
                it.outsRecorded += 1
            }
            outs += 1
            balls = 0
            strikes = 0

            off.pushCell(
                slotIdx,
                inning,
                ScorebookCell(code, if (code == "KC") "ꓘ" else "K", maxBase = 0, outNum = outs, balls = startB, strikes = startS),
            )
            val desc = customLabel.ifEmpty { "Strikeout (${if (code == "KC") "looking" else "swinging"})" }
            playLog.add(
                PlayLogEntry(
                    evIndex = evIndex,
                    inning = inning,
                    half = half,
                    summary = "#${batter.number} ${batter.name}: $desc [$outs out]",
                    playCode = code,
                    notation = if (code == "KC") "ꓘ" else "K",
                    batterTo = 0,
                    batterPlayerId = batter.playerId,
                    pitcherPlayerId = curPid,
                    videoUri = srcEv?.videoUri.orEmpty(),
                    videoStartMs = srcEv?.videoStartMs ?: 0L,
                    videoEndMs = srcEv?.videoEndMs ?: 0L,
                )
            )
            advanceBatterPointer(off, def)
            checkAutoHalfEnd()
        }

        ensureInningBucket(away, 1)

        game.events.forEachIndexed { evIndex, ev ->
            val off = offSide()
            val def = defSide()
            ensureInningBucket(off, inning)
            def.ensureCurrentPitcherRegistered()

            val slotIdx = off.batterIdx
            val batter = off.lineup.getOrNull(slotIdx) ?: LineupSlot("unk", "0", "Batter")
            val bStats = off.batterStats.getOrPut(batter.playerId) { BatterStats(batter.playerId, batter.number, batter.name) }
            val pitcherId = def.defense["P"]
            val pStats = if (!pitcherId.isNullOrBlank()) def.pitcherStats[pitcherId] else null

            when (ev.type) {
                "FIRST_PITCH_STAMP" -> {
                    firstPitchEpochMs = ev.epochMs
                    if (ev.epochMs > 0L) {
                        playLog.add(PlayLogEntry(evIndex, inning, half, "Official First Pitch clock stamped"))
                    }
                }

                "WEATHER_DELAY" -> {
                    lightningDelayEpochMs = ev.epochMs
                    if (ev.epochMs > 0L) {
                        playLog.add(PlayLogEntry(evIndex, inning, half, "⚡ 30:00 Lightning / Weather Delay started"))
                    } else {
                        playLog.add(PlayLogEntry(evIndex, inning, half, "All-Clear — Weather Delay resumed"))
                    }
                }

                "PITCH" -> {
                    creditFairPlay()
                    val isStrikeCall = ev.call != "BALL"
                    if (!rules.coachPitch && !pitcherId.isNullOrBlank() && strikes == 2) {
                        if (ev.pitchZone in 1..13) {
                            val zMap = pitcherTwoStrikeZones.getOrPut(pitcherId) { mutableMapOf() }
                            zMap[ev.pitchZone] = (zMap[ev.pitchZone] ?: 0) + 1
                        }
                        if (ev.pitchType.isNotBlank()) {
                            val tMap = pitcherTwoStrikeTypes.getOrPut(pitcherId) { mutableMapOf() }
                            tMap[ev.pitchType] = (tMap[ev.pitchType] ?: 0) + 1
                        }
                    }
                    currentPaPitchDots.add(
                        PaPitchDot(
                            seqNum = currentPaPitchDots.size + 1,
                            call = ev.call,
                            zone = ev.pitchZone,
                            pitchType = ev.pitchType,
                            velocityMph = ev.velocityMph,
                        )
                    )
                    recordPitchOnPitcher(def, isStrikeCall, bStats, ev.pitchType, ev.velocityMph)
                    val coachCap = max(3, rules.coachPitchMaxPitches)
                    val pStatsForPitch = if (rules.coachPitch) null else pStats
                    val pitchMeta = buildString {
                        if (ev.pitchType.isNotBlank()) append(" [${ev.pitchType}")
                        if (ev.velocityMph > 0) {
                            if (ev.pitchType.isNotBlank()) append(" ${ev.velocityMph}mph]") else append(" [${ev.velocityMph}mph]")
                        } else if (ev.pitchType.isNotBlank()) {
                            append("]")
                        }
                    }
                    when (ev.call) {
                        "BALL" -> {
                            balls += 1
                            if (rules.coachPitch) {
                                if (paPitches >= coachCap) {
                                    applySimpleStrikeout(
                                        "KC",
                                        evIndex,
                                        off,
                                        def,
                                        batter,
                                        slotIdx,
                                        bStats,
                                        null,
                                        customLabel = "Coach-Pitch $coachCap-Pitch Limit Out",
                                        srcEv = ev,
                                    )
                                } else {
                                    playLog.add(
                                        PlayLogEntry(
                                            evIndex,
                                            inning,
                                            half,
                                            "Coach Pitch $paPitches/$coachCap (No Swing) to #${batter.number} ${batter.name}",
                                        )
                                    )
                                }
                            } else if (balls >= 4 && rules.allowWalks) {
                                if (!pitcherId.isNullOrBlank()) {
                                    val pHand = def.findPlayer(pitcherId)?.throwsHand ?: "R"
                                    val batLeft = batter.bats == "L" || (batter.bats == "S" && pHand == "R")
                                    val splitArr = if (batLeft) pitcherVsLeft.getOrPut(pitcherId) { IntArray(4) } else pitcherVsRight.getOrPut(pitcherId) { IntArray(4) }
                                    splitArr[3] += 1
                                }
                                applyForceWalkOrHbp("BB", "Walk (4 Balls)", evIndex, off, def, batter, slotIdx, bStats, pStatsForPitch, pitcherId, ev)
                            } else {
                                playLog.add(PlayLogEntry(evIndex, inning, half, "Ball $balls$pitchMeta to #${batter.number} ${batter.name} ($balls-$strikes)"))
                            }
                        }
                        "FOUL" -> {
                            if (strikes < 2) strikes += 1
                            val coachFoulNote = if (rules.coachPitch && paPitches >= coachCap) {
                                " [Coach Pitch $paPitches/$coachCap — Foul stays alive]"
                            } else if (rules.coachPitch) {
                                " [Coach Pitch $paPitches/$coachCap]"
                            } else ""
                            playLog.add(PlayLogEntry(evIndex, inning, half, "Foul$pitchMeta by #${batter.number} ${batter.name} ($balls-$strikes)$coachFoulNote"))
                        }
                        else -> {
                            strikes += 1
                            if (strikes >= 3 || (rules.coachPitch && paPitches >= coachCap)) {
                                if (!rules.coachPitch && !pitcherId.isNullOrBlank()) {
                                    val pHand = def.findPlayer(pitcherId)?.throwsHand ?: "R"
                                    val batLeft = batter.bats == "L" || (batter.bats == "S" && pHand == "R")
                                    val splitArr = if (batLeft) pitcherVsLeft.getOrPut(pitcherId) { IntArray(4) } else pitcherVsRight.getOrPut(pitcherId) { IntArray(4) }
                                    splitArr[0] += 1
                                    splitArr[2] += 1
                                }
                                val kCode = if (ev.call == "CALLED_STRIKE") "KC" else "K"
                                val capLabel = if (rules.coachPitch && strikes < 3 && paPitches >= coachCap) {
                                    "Coach-Pitch $coachCap-Pitch Limit Out"
                                } else ""
                                applySimpleStrikeout(kCode, evIndex, off, def, batter, slotIdx, bStats, pStatsForPitch, customLabel = capLabel, srcEv = ev)
                            } else {
                                val cName = if (ev.call == "CALLED_STRIKE") "Called strike" else "Swinging strike"
                                val coachTag = if (rules.coachPitch) " [Coach Pitch $paPitches/$coachCap]" else ""
                                playLog.add(PlayLogEntry(evIndex, inning, half, "$cName$pitchMeta on #${batter.number} ${batter.name} ($balls-$strikes)$coachTag"))
                            }
                        }
                    }
                }

                "DISENGAGEMENT" -> {
                    creditFairPlay()
                    disengagements += 1
                    val limit = rules.disengagementLimit
                    val anyRunners = bases.values.any { it != null }
                    if (limit > 0 && disengagements > limit && anyRunners) {
                        pStats?.let { it.bk += 1 }
                        val nextBases = mutableMapOf<Int, BaseOccupant?>(1 to null, 2 to null, 3 to null)
                        var runsAdded = 0
                        for (bNum in listOf(3, 2, 1)) {
                            val occ = bases[bNum] ?: continue
                            if (bNum == 3) {
                                if (addRunForRunner(occ, true, null)) runsAdded++
                            } else {
                                nextBases[bNum + 1] = occ
                                off.markCellBase(occ.slotIdx, inning, bNum + 1, false)
                            }
                        }
                        bases = nextBases
                        disengagements = 0
                        playLog.add(PlayLogEntry(evIndex, inning, half, "3rd Disengagement Violation — Balk!${if (runsAdded > 0) " ($runsAdded R)" else ""}"))
                        checkAutoHalfEnd()
                    } else {
                        playLog.add(PlayLogEntry(evIndex, inning, half, "Pitcher disengagement ($disengagements${if (limit > 0) "/$limit" else ""})"))
                    }
                }

                "PRO_EVENT" -> {
                    when (ev.action) {
                        "MOUND_VISIT" -> {
                            val target = if (ev.side == "away") away else if (ev.side == "home") home else def
                            target.moundVisitsUsed += 1
                            target.moundVisitsLeft = max(0, target.moundVisitsLeft - 1)
                            playLog.add(PlayLogEntry(evIndex, inning, half, "Mound visit by ${target.shortName} (${target.moundVisitsLeft} left)"))
                        }
                        "ABS_CHALLENGE" -> {
                            val target = if (ev.side == "away") away else if (ev.side == "home") home else off
                            if (!ev.overturned) target.absChallengesLeft = max(0, target.absChallengesLeft - 1)
                            playLog.add(
                                PlayLogEntry(
                                    evIndex,
                                    inning,
                                    half,
                                    "ABS (${target.shortName}): ${if (ev.overturned) "OVERTURNED — Kept" else "UPHELD — ${target.absChallengesLeft} left"}",
                                )
                            )
                        }
                        "REPLAY_CHALLENGE" -> {
                            val target = if (ev.side == "away") away else if (ev.side == "home") home else off
                            if (!ev.overturned) target.replayChallengesLeft = max(0, target.replayChallengesLeft - 1)
                            playLog.add(
                                PlayLogEntry(
                                    evIndex,
                                    inning,
                                    half,
                                    "Replay (${target.shortName}): ${if (ev.overturned) "OVERTURNED — Kept" else "STANDS — ${target.replayChallengesLeft} left"}",
                                )
                            )
                        }
                        "PITCH_CLOCK_VIOLATION" -> {
                            creditFairPlay()
                            if (ev.violator == "pitcher") {
                                balls += 1
                                if (balls >= 4 && rules.allowWalks && !rules.coachPitch) {
                                    applyForceWalkOrHbp("BB", "Walk (Pitch Clock Violation)", evIndex, off, def, batter, slotIdx, bStats, if (rules.coachPitch) null else pStats, pitcherId)
                                } else {
                                    playLog.add(PlayLogEntry(evIndex, inning, half, "Pitch Clock Violation (Pitcher) — Auto Ball $balls ($balls-$strikes)"))
                                }
                            } else {
                                strikes += 1
                                if (strikes >= 3) {
                                    applySimpleStrikeout("KC", evIndex, off, def, batter, slotIdx, bStats, if (rules.coachPitch) null else pStats, "Strikeout (Batter Clock Violation)")
                                } else {
                                    playLog.add(PlayLogEntry(evIndex, inning, half, "Pitch Clock Violation (Batter) — Auto Strike $strikes ($balls-$strikes)"))
                                }
                            }
                        }
                        "ILLEGAL_PITCH" -> {
                            // Wave 7: Fastpitch Illegal Pitch Ruling ("BALL_AND_ADVANCE" or "BALL_ONLY")
                            creditFairPlay()
                            val advanceRunners = ev.mode != "BALL_ONLY"
                            var runsAdded = 0
                            if (advanceRunners) {
                                val nextBases = mutableMapOf<Int, BaseOccupant?>(1 to null, 2 to null, 3 to null)
                                for (bNum in listOf(3, 2, 1)) {
                                    val occ = bases[bNum] ?: continue
                                    if (bNum == 3) {
                                        if (addRunForRunner(occ, true, null)) runsAdded++
                                    } else {
                                        nextBases[bNum + 1] = occ
                                        off.markCellBase(occ.slotIdx, inning, bNum + 1, false)
                                    }
                                }
                                bases = nextBases
                            }
                            balls += 1
                            if (balls >= 4 && rules.allowWalks && !rules.coachPitch) {
                                val label = if (advanceRunners) "Walk (Illegal Pitch + Runners Advance)" else "Walk (Illegal Pitch Ball 4)"
                                applyForceWalkOrHbp("BB", label, evIndex, off, def, batter, slotIdx, bStats, if (rules.coachPitch) null else pStats, pitcherId)
                            } else {
                                val advNote = if (advanceRunners && (runsAdded > 0 || bases.values.any { it != null })) {
                                    " + Runners Advance${if (runsAdded > 0) " ($runsAdded R)" else ""}"
                                } else ""
                                playLog.add(
                                    PlayLogEntry(
                                        evIndex,
                                        inning,
                                        half,
                                        "Illegal Pitch — Ball $balls$advNote ($balls-$strikes)",
                                        playCode = "ILLEGAL_PITCH",
                                        notation = "IP",
                                        pitcherPlayerId = pitcherId.orEmpty(),
                                    )
                                )
                                checkAutoHalfEnd()
                            }
                        }
                        "OFFICIAL_PROTEST" -> {
                            // Wave 8: Official OBR 7.04 / NFHS / LL Rule 4.19 Game-State Protest Stamp
                            val protestingTeam = when (ev.side) {
                                "away" -> away.shortName
                                "home" -> home.shortName
                                else -> off.shortName
                            }
                            val runnersDesc = listOf(1 to "1B", 2 to "2B", 3 to "3B").mapNotNull { (bNum, lbl) ->
                                bases[bNum]?.let { occ ->
                                    val pl = off.findPlayer(occ.playerId)
                                    "$lbl #${pl?.number ?: "?"}"
                                }
                            }.joinToString(", ").ifBlank { "Bases Empty" }
                            val halfTag = if (half == "top") "Top" else "Bot"
                            val reasonClean = ev.note.trim().ifBlank { "Rule interpretation protest" }
                            playLog.add(
                                PlayLogEntry(
                                    evIndex = evIndex,
                                    inning = inning,
                                    half = half,
                                    summary = "⚑ OFFICIAL PROTEST (OBR 7.04 • $protestingTeam): $halfTag $inning, $balls-$strikes, $outs Out [$runnersDesc] — $reasonClean",
                                    playCode = "PROTEST",
                                    notation = "PROTEST",
                                    batterPlayerId = batter.playerId,
                                    pitcherPlayerId = pitcherId.orEmpty(),
                                )
                            )
                        }
                    }
                }

                "FINISH_BATTER_LOCK" -> {
                    def.pitcherStats[ev.pitcherId]?.officialPitchOverride = ev.lockedCount
                    playLog.add(PlayLogEntry(evIndex, inning, half, "Pitch threshold locked at ${ev.lockedCount} pitches"))
                }

                "PLAY" -> {
                    creditFairPlay()
                    val code = ev.code
                    val zeroPitchIbb = code == "IBB" && rules.autoIBBZeroPitches
                    val pAdd = if (zeroPitchIbb) 0 else ev.pitchesAdded
                    val sAdd = if (zeroPitchIbb) 0 else ev.strikesAdded
                    for (i in 0 until pAdd) {
                        recordPitchOnPitcher(def, i < sAdd, bStats, if (i == pAdd - 1) ev.pitchType else "", if (i == pAdd - 1) ev.velocityMph else 0)
                    }
                    val totalPitchesThisPa = paPitches
                    val preRbi = bStats.rbi

                    val startB = balls
                    val startS = strikes
                    var outsOnPlay = 0
                    var runsOnPlay = 0

                    bStats.pa += 1
                    val isAbPlay = code !in setOf("BB", "IBB", "HBP", "CI", "SAC", "SF")
                    if (isAbPlay) bStats.ab += 1
                    val pStatsForPlay = if (rules.coachPitch) null else pStats
                    if (!rules.coachPitch && !pitcherId.isNullOrBlank()) {
                        val pHand = def.findPlayer(pitcherId)?.throwsHand ?: "R"
                        val batLeft = batter.bats == "L" || (batter.bats == "S" && pHand == "R")
                        val splitArr = if (batLeft) pitcherVsLeft.getOrPut(pitcherId) { IntArray(4) } else pitcherVsRight.getOrPut(pitcherId) { IntArray(4) }
                        if (isAbPlay) splitArr[0] += 1
                        if (code in setOf("1B", "BUNT1B", "2B", "3B", "HR")) splitArr[1] += 1
                        if (code in setOf("K", "KC", "D3K")) splitArr[2] += 1
                        if (code in setOf("BB", "IBB")) splitArr[3] += 1
                    }
                    when (code) {
                        "1B", "BUNT1B" -> { bStats.h++; bStats.singles++; off.hits++; pStatsForPlay?.let { it.h++ } }
                        "2B" -> { bStats.h++; bStats.doubles++; off.hits++; pStatsForPlay?.let { it.h++ } }
                        "3B" -> { bStats.h++; bStats.triples++; off.hits++; pStatsForPlay?.let { it.h++ } }
                        "HR" -> { bStats.h++; bStats.hr++; off.hits++; pStatsForPlay?.let { it.h++; it.hr++ } }
                        "BB", "IBB" -> {
                            bStats.bb++
                            if (code == "IBB") bStats.ibb++
                            pStatsForPlay?.let { it.bb++; if (code == "IBB") it.ibb++ }
                        }
                        "HBP" -> { bStats.hbp++; pStatsForPlay?.let { it.hbp++ } }
                        "K", "KC", "D3K" -> {
                            bStats.k++
                            if (code == "KC") bStats.kc++
                            pStatsForPlay?.let { it.k++ }
                        }
                        "SAC" -> bStats.sac++
                        "SF" -> bStats.sf++
                        "ROE" -> { bStats.roe++; def.errors += 1 }
                        "FC" -> bStats.fc++
                    }
                    pStatsForPlay?.let { it.bf++ }

                    val nextBases = mutableMapOf<Int, BaseOccupant?>(1 to null, 2 to null, 3 to null)
                    val movesMap = ev.runnerMoves.associateBy { it.from }

                    for (bNum in listOf(3, 2, 1)) {
                        val occ = bases[bNum] ?: continue
                        val mv = movesMap[bNum]
                        if (mv == null || (!mv.out && mv.to == bNum)) {
                            nextBases[bNum] = occ
                        } else if (mv.out) {
                            outsOnPlay++
                            pStatsForPlay?.let { it.outsRecorded++ }
                            off.markCellOut(occ.slotIdx, inning, outs + outsOnPlay)
                        } else if (mv.to == 4 || mv.scored) {
                            val giveRbi = mv.rbi && code !in setOf("ROE", "DP")
                            val isEarned = code != "ROE"
                            if (addRunForRunner(occ, isEarned, if (giveRbi) batter.playerId else null)) runsOnPlay++
                        } else if (mv.to in 1..3) {
                            nextBases[mv.to] = occ
                            off.markCellBase(occ.slotIdx, inning, mv.to, false)
                        }
                    }

                    var batterMaxBase = 0
                    var batterScored = false
                    var batterOutNum = 0

                    if (ev.batterOut) {
                        outsOnPlay++
                        batterOutNum = outs + outsOnPlay
                        pStatsForPlay?.let { it.outsRecorded++ }
                    } else {
                        when (ev.batterTo) {
                            4 -> {
                                batterMaxBase = 4
                                batterScored = true
                                val bOcc = BaseOccupant(batter.playerId, slotIdx, pitcherId, code != "ROE")
                                if (addRunForRunner(bOcc, code != "ROE", if (code != "ROE") batter.playerId else null)) runsOnPlay++
                            }
                            in 1..3 -> {
                                batterMaxBase = ev.batterTo
                                nextBases[ev.batterTo] = BaseOccupant(
                                    playerId = batter.playerId,
                                    slotIdx = slotIdx,
                                    pitcherId = pitcherId,
                                    earnedPossible = code != "ROE" && code != "CI",
                                )
                            }
                        }
                    }

                    bases = nextBases
                    outs += outsOnPlay
                    balls = 0
                    strikes = 0

                    off.pushCell(
                        slotIdx,
                        inning,
                        ScorebookCell(
                            code = if (code == "BUNT1B") "1B" else code,
                            notation = ev.notation.ifEmpty { code },
                            maxBase = batterMaxBase,
                            scored = batterScored,
                            outNum = batterOutNum,
                            balls = startB,
                            strikes = startS,
                        ),
                    )

                    val runNote = if (runsOnPlay > 0) " ($runsOnPlay R)" else ""
                    val outNote = if (outsOnPlay > 0) " [$outs out]" else ""
                    val locNote = if (ev.location.isNotBlank()) " to ${ev.location}" else ""
                    val shortGameNote = buildString {
                        val sgLabel = Presets.SHORT_GAME_STYLES.find { it.first == ev.shortGameStyle }?.second
                        if (sgLabel != null || ev.homeToFirstSec > 0.0) {
                            append(" [")
                            if (sgLabel != null) append(sgLabel)
                            if (sgLabel != null && ev.homeToFirstSec > 0.0) append(" • ")
                            if (ev.homeToFirstSec > 0.0) append(String.format(Locale.US, "%.2fs H→1B", ev.homeToFirstSec))
                            append("]")
                        }
                    }
                    val resolvedCoords = if (ev.sprayX != null && ev.sprayY != null) {
                        ev.sprayX to ev.sprayY
                    } else if (ev.location.isNotBlank()) {
                        defaultSprayCoordsForZone(ev.location, code in setOf("2B", "3B", "HR"))
                    } else null
                    playLog.add(
                        PlayLogEntry(
                            evIndex = evIndex,
                            inning = inning,
                            half = half,
                            summary = "#${batter.number} ${batter.name}: ${ev.notation.ifEmpty { code }}$locNote$shortGameNote$runNote$outNote",
                            playCode = code,
                            notation = ev.notation.ifEmpty { code },
                            sprayX = resolvedCoords?.first,
                            sprayY = resolvedCoords?.second,
                            batterTo = batterMaxBase,
                            batterPlayerId = batter.playerId,
                            pitcherPlayerId = pitcherId.orEmpty(),
                            videoUri = ev.videoUri,
                            videoStartMs = ev.videoStartMs,
                            videoEndMs = ev.videoEndMs,
                        )
                    )

                    // Credit Quality At-Bat (QAB): Hit, Walk/HBP, Sac, Hard Line-Out, RBI, or 6+ pitch battle!
                    val earnedQab = totalPitchesThisPa >= 6 ||
                        (bStats.rbi > preRbi) ||
                        code in setOf("1B", "BUNT1B", "2B", "3B", "HR", "BB", "HBP", "SAC", "SF", "LO")
                    if (earnedQab) bStats.qab += 1

                    advanceBatterPointer(off, def)
                    checkAutoHalfEnd()
                }

                "RUNNER_EVENT" -> {
                    creditFairPlay()
                    if (ev.action == "PICKOFF_SAFE") {
                        val pStatsForRunner = if (rules.coachPitch) null else pStats
                        pStatsForRunner?.let { it.pickoffAttempts += 1 }
                        val targetBase = if (ev.base in 1..3) ev.base else (ev.runnerMoves.firstOrNull()?.from ?: 1)
                        val limit = rules.disengagementLimit
                        if (limit > 0) {
                            disengagements += 1
                        }
                        if (limit > 0 && disengagements > limit) {
                            // MLB/MiLB 3rd unsuccessful pickoff/disengagement in same PA = automatic Balk!
                            pStatsForRunner?.let { it.bk += 1 }
                            val nextBases = mutableMapOf<Int, BaseOccupant?>(1 to null, 2 to null, 3 to null)
                            var runsAdded = 0
                            for (bNum in listOf(3, 2, 1)) {
                                val occ = bases[bNum] ?: continue
                                if (bNum == 3) {
                                    if (addRunForRunner(occ, true, null)) runsAdded++
                                } else {
                                    nextBases[bNum + 1] = occ
                                    off.markCellBase(occ.slotIdx, inning, bNum + 1, false)
                                }
                            }
                            bases = nextBases
                            disengagements = 0
                            playLog.add(
                                PlayLogEntry(
                                    evIndex,
                                    inning,
                                    half,
                                    "3rd Pickoff / Disengagement Violation — Balk!${if (runsAdded > 0) " ($runsAdded R)" else ""}",
                                    playCode = "BK",
                                    notation = "BK",
                                    pitcherPlayerId = if (rules.coachPitch) "" else pitcherId.orEmpty(),
                                )
                            )
                            checkAutoHalfEnd()
                        } else {
                            val disNote = if (limit > 0) " • Disengagement $disengagements/$limit" else ""
                            playLog.add(
                                PlayLogEntry(
                                    evIndex,
                                    inning,
                                    half,
                                    "Pickoff throw to ${targetBase}B — Safe (0 pitches$disNote)",
                                    playCode = "PICKOFF_SAFE",
                                    notation = ev.notation.ifBlank { "PK${targetBase}" },
                                    pitcherPlayerId = if (rules.coachPitch) "" else pitcherId.orEmpty(),
                                )
                            )
                        }
                    } else if (ev.action == "COURTESY_RUNNER" || ev.action == "PINCH_RUNNER") {
                        val occ = bases[ev.base]
                        val rep = off.findPlayer(ev.replacementPlayerId)
                        if (occ != null && rep != null) {
                            if (ev.action == "PINCH_RUNNER" && occ.slotIdx in off.lineup.indices) {
                                val oldPl = off.lineup[occ.slotIdx]
                                if (!rules.allowReEntry) off.burnedIds.add(oldPl.playerId)
                                off.lineup[occ.slotIdx] = rep.copy(startPos = oldPl.startPos)
                                off.batterStats.putIfAbsent(rep.playerId, BatterStats(rep.playerId, rep.number, rep.name))
                                off.defense.entries.forEach { entry ->
                                    if (entry.value == oldPl.playerId) off.defense[entry.key] = rep.playerId
                                }
                            }
                            bases[ev.base] = occ.copy(playerId = rep.playerId)
                            off.batterStats.putIfAbsent(rep.playerId, BatterStats(rep.playerId, rep.number, rep.name))
                            val tag = if (ev.action == "PINCH_RUNNER") "Pinch runner" else "Courtesy runner"
                            playLog.add(PlayLogEntry(evIndex, inning, half, "$tag #${rep.number} ${rep.name} on ${ev.base}B"))
                        }
                    } else {
                        val nextBases = bases.toMutableMap()
                        var outsAdded = 0
                        var runsAdded = 0
                        var anyAdv = false
                        val pStatsForRunner = if (rules.coachPitch) null else pStats

                        if (ev.action == "WP") pStatsForRunner?.let { it.wp++ }
                        if (ev.action == "BK") pStatsForRunner?.let { it.bk++ }
                        if (ev.action == "PO" || ev.action == "PICKOFF_OUT") {
                            pStatsForRunner?.let {
                                it.pickoffAttempts += 1
                                it.pickoffOuts += 1
                            }
                        }

                        ev.runnerMoves.sortedByDescending { it.from }.forEach { mv ->
                            val occ = nextBases[mv.from] ?: return@forEach
                            nextBases[mv.from] = null
                            val rStats = off.batterStats[occ.playerId]
                            if (ev.action == "SB" && !mv.out) rStats?.let { it.sb++ }
                            if (ev.action == "CS" && mv.out) rStats?.let { it.cs++ }

                            if (mv.out) {
                                outsAdded++
                                pStatsForRunner?.let { it.outsRecorded++ }
                                off.markCellOut(occ.slotIdx, inning, outs + outsAdded)
                            } else if (mv.to == 4 || mv.scored) {
                                anyAdv = true
                                if (addRunForRunner(occ, ev.action != "PB", null)) runsAdded++
                            } else if (mv.to in 1..3) {
                                if (mv.to > mv.from) anyAdv = true
                                nextBases[mv.to] = occ
                                off.markCellBase(occ.slotIdx, inning, mv.to, false)
                            }
                        }
                        if (anyAdv || (outsAdded > 0 && (ev.action == "PO" || ev.action == "PICKOFF_OUT"))) disengagements = 0
                        bases = nextBases
                        outs += outsAdded
                        val baseOutFrom = ev.runnerMoves.firstOrNull()?.from ?: ev.base
                        val defaultPoNotation = when (baseOutFrom) {
                            2 -> "1-6"
                            3 -> "1-5"
                            else -> "1-3"
                        }
                        val actionHeadline = when (ev.action) {
                            "LOOK_BACK_OUT" -> "Look-Back Rule Out on ${baseOutFrom}B"
                            "LEAVING_EARLY_OUT" -> "Left Base Early Out on ${baseOutFrom}B"
                            "PO", "PICKOFF_OUT" -> "Picked Off ${baseOutFrom}B (${ev.notation.ifBlank { defaultPoNotation }})"
                            else -> ev.action
                        }
                        playLog.add(
                            PlayLogEntry(
                                evIndex = evIndex,
                                inning = inning,
                                half = half,
                                summary = "$actionHeadline${if (runsAdded > 0) " ($runsAdded R)" else ""}${if (outsAdded > 0) " [$outs out]" else ""}",
                                playCode = if (ev.action == "PICKOFF_OUT") "PO" else ev.action,
                                notation = when (ev.action) {
                                    "LOOK_BACK_OUT" -> "LBR"
                                    "LEAVING_EARLY_OUT" -> "LBE"
                                    "PO", "PICKOFF_OUT" -> ev.notation.ifBlank { defaultPoNotation }
                                    else -> ev.action
                                },
                                batterTo = ev.runnerMoves.firstOrNull()?.to ?: 0,
                                pitcherPlayerId = if (rules.coachPitch) "" else pitcherId.orEmpty(),
                                videoUri = ev.videoUri,
                                videoStartMs = ev.videoStartMs,
                                videoEndMs = ev.videoEndMs,
                            )
                        )
                        checkAutoHalfEnd()
                    }
                }

                "DEF_SUB" -> {
                    val target = if (ev.side == "away") away else home
                    val prevP = target.defense["P"]
                    val nextP = ev.defenseMap["P"]
                    if (!prevP.isNullOrBlank() && !nextP.isNullOrBlank() && prevP != nextP) {
                        target.stintBF = 0
                        target.stintCompletedHalf = false
                        if (!rules.allowReEntry) {
                            target.burnedPitcherIds.add(prevP)
                            val isBattingDh = rules.twoWayDH && target.lineup.any { it.playerId == prevP }
                            if (!isBattingDh) target.burnedIds.add(prevP)
                        }
                    }
                    target.defense.putAll(ev.defenseMap)
                    target.ensureCurrentPitcherRegistered()
                    playLog.add(PlayLogEntry(evIndex, inning, half, "${target.shortName} defense updated${if (ev.note.isNotBlank()) ": ${ev.note}" else ""}"))
                }

                "LINEUP_SUB" -> {
                    val target = if (ev.side == "away") away else home
                    val incoming = ev.subPlayer
                    if (incoming != null) {
                        if (target.roster.none { it.playerId == incoming.playerId }) target.roster.add(incoming)
                        if (ev.mode == "add") {
                            val newIdx = target.lineup.size
                            target.lineup.add(incoming)
                            target.batterStats.putIfAbsent(incoming.playerId, BatterStats(incoming.playerId, incoming.number, incoming.name))
                            target.fairPlay.putIfAbsent(incoming.playerId, FairPlayStats())
                            target.scorebook[newIdx] = mutableMapOf()
                            playLog.add(PlayLogEntry(evIndex, inning, half, "Added #${incoming.number} ${incoming.name} to ${target.shortName}"))
                        } else if (ev.slotIdx in target.lineup.indices) {
                            val oldPl = target.lineup[ev.slotIdx]
                            if (!rules.allowReEntry) target.burnedIds.add(oldPl.playerId)
                            val newSlot = incoming.copy(startPos = incoming.startPos.ifEmpty { oldPl.startPos })
                            target.lineup[ev.slotIdx] = newSlot
                            target.batterStats.putIfAbsent(newSlot.playerId, BatterStats(newSlot.playerId, newSlot.number, newSlot.name))
                            target.fairPlay.putIfAbsent(newSlot.playerId, FairPlayStats())
                            target.defense.entries.forEach { entry ->
                                if (entry.value == oldPl.playerId) target.defense[entry.key] = newSlot.playerId
                            }
                            playLog.add(PlayLogEntry(evIndex, inning, half, "Sub (${target.shortName}): #${newSlot.number} ${newSlot.name} for #${oldPl.number} ${oldPl.name}"))
                        }
                    }
                }

                "DP_FLEX_ACTION" -> {
                    // Wave 7: Official USA / NFHS / NCAA Fastpitch 10-Slot DP/FLEX Linkage & Compression (10->9->10)
                    val target = if (ev.side == "away") away else home
                    val origSetup = if (ev.side == "away") game.away else game.home
                    val origDpIdx = origSetup.lineup.indexOfFirst { !it.isFlexOnly && it.startPos == "DP" }
                        .takeIf { it >= 0 }
                        ?: target.lineup.indexOfFirst { !it.isFlexOnly && it.startPos == "DP" }
                    val origFlexIdx = origSetup.lineup.indexOfFirst { it.isFlexOnly }
                        .takeIf { it >= 0 }
                        ?: target.lineup.indexOfFirst { it.isFlexOnly }
                    val origDpSlot = origDpIdx.takeIf { it in origSetup.lineup.indices }?.let { origSetup.lineup[it] }
                    val origFlexSlot = origFlexIdx.takeIf { it in origSetup.lineup.indices }?.let { origSetup.lineup[it] }

                    when (ev.mode) {
                        "FLEX_BATS_FOR_DP" -> {
                            // 10 -> 9 Compression: FLEX enters DP's batting slot; DP leaves game (starter re-entry preserved)
                            if (origDpIdx in target.lineup.indices && origFlexIdx in target.lineup.indices) {
                                val dpOut = target.lineup[origDpIdx]
                                val flexPl = target.lineup[origFlexIdx]
                                val flexPos = target.defense.entries.firstOrNull { it.value == flexPl.playerId }?.key
                                    ?: flexPl.startPos.ifBlank { "P" }
                                if (!rules.allowReEntry) target.burnedIds.add(dpOut.playerId)
                                target.lineup[origDpIdx] = flexPl.copy(startPos = flexPos, isFlexOnly = false)
                                // Keep slot #10 marked isFlexOnly = true so advancePastFlexIfNeeded() skips it (9 active batters!)
                                target.lineup[origFlexIdx] = flexPl.copy(startPos = "FLEX-INACTIVE", isFlexOnly = true)
                                target.batterStats.putIfAbsent(flexPl.playerId, BatterStats(flexPl.playerId, flexPl.number, flexPl.name))
                                target.advancePastFlexIfNeeded()
                                playLog.add(
                                    PlayLogEntry(
                                        evIndex,
                                        inning,
                                        half,
                                        "DP/FLEX (${target.shortName} 10→9): FLEX #${flexPl.number} ${flexPl.name} bats for DP #${dpOut.number} ${dpOut.name}",
                                    )
                                )
                            }
                        }
                        "DP_DEFENDS_FOR_FLEX" -> {
                            // 10 -> 9 Compression: DP takes FLEX's defensive position; FLEX leaves game
                            if (origDpIdx in target.lineup.indices && origFlexIdx in target.lineup.indices) {
                                val dpPl = target.lineup[origDpIdx]
                                val flexOut = target.lineup[origFlexIdx]
                                val flexPos = target.defense.entries.firstOrNull { it.value == flexOut.playerId }?.key
                                    ?: origFlexSlot?.startPos?.takeIf { it.isNotBlank() }
                                    ?: "P"
                                if (!rules.allowReEntry) target.burnedIds.add(flexOut.playerId)
                                target.defense[flexPos] = dpPl.playerId
                                target.lineup[origDpIdx] = dpPl.copy(startPos = flexPos, isFlexOnly = false)
                                target.lineup[origFlexIdx] = flexOut.copy(startPos = "FLEX-OUT", isFlexOnly = true)
                                target.ensureCurrentPitcherRegistered()
                                playLog.add(
                                    PlayLogEntry(
                                        evIndex,
                                        inning,
                                        half,
                                        "DP/FLEX (${target.shortName} 10→9): DP #${dpPl.number} ${dpPl.name} plays $flexPos for FLEX #${flexOut.number} ${flexOut.name}",
                                    )
                                )
                            }
                        }
                        "RESTORE_10_SLOT" -> {
                            // 9 -> 10 Restoration: Original DP returns to batting slot ("DP") & original FLEX returns to Slot #10 defense
                            if (origDpSlot != null && origFlexSlot != null &&
                                origDpIdx in target.lineup.indices && origFlexIdx in target.lineup.indices
                            ) {
                                val restorePos = origFlexSlot.startPos.takeIf { it.isNotBlank() && !it.startsWith("FLEX") }
                                    ?: origSetup.defense.entries.firstOrNull { it.value == origFlexSlot.playerId }?.key
                                    ?: "P"
                                target.lineup[origDpIdx] = origDpSlot.copy(startPos = "DP", isFlexOnly = false)
                                target.lineup[origFlexIdx] = origFlexSlot.copy(startPos = restorePos, isFlexOnly = true)
                                // Remove DP from defense if DP had been defending for FLEX, and put FLEX back at restorePos
                                target.defense.entries.removeIf { it.value == origDpSlot.playerId }
                                target.defense[restorePos] = origFlexSlot.playerId
                                target.ensureCurrentPitcherRegistered()
                                target.advancePastFlexIfNeeded()
                                playLog.add(
                                    PlayLogEntry(
                                        evIndex,
                                        inning,
                                        half,
                                        "DP/FLEX (${target.shortName} 9→10): Restored DP #${origDpSlot.number} ${origDpSlot.name} & FLEX #${origFlexSlot.number} ${origFlexSlot.name} ($restorePos)",
                                    )
                                )
                            }
                        }
                    }
                }

                "BOOTH_ADJUST" -> {
                    val d = ev.delta
                    when (ev.target) {
                        "BALL" -> balls = (balls + d).coerceIn(0, 3)
                        "STRIKE" -> strikes = (strikes + d).coerceIn(0, 2)
                        "OUT" -> {
                            outs = max(0, outs + d)
                            if (outs >= 3) transitionHalfInning()
                        }
                        "RESET_COUNT" -> { balls = 0; strikes = 0 }
                        "AWAY_RUN" -> {
                            ensureInningBucket(away, inning)
                            away.runs = max(0, away.runs + d)
                            away.inningRuns[inning] = max(0, (away.inningRuns[inning] ?: 0) + d)
                        }
                        "HOME_RUN" -> {
                            ensureInningBucket(home, inning)
                            home.runs = max(0, home.runs + d)
                            home.inningRuns[inning] = max(0, (home.inningRuns[inning] ?: 0) + d)
                        }
                        "AWAY_HIT" -> away.hits = max(0, away.hits + d)
                        "HOME_HIT" -> home.hits = max(0, home.hits + d)
                        "NEXT_HALF" -> transitionHalfInning()
                    }
                    playLog.add(PlayLogEntry(evIndex, inning, half, "Booth: ${ev.target}"))
                }

                "MANUAL_OVERRIDE" -> {
                    ev.overrideBalls?.let { balls = it.coerceIn(0, 3) }
                    ev.overrideStrikes?.let { strikes = it.coerceIn(0, 2) }
                    ev.overrideOuts?.let { outs = it.coerceIn(0, 2) }
                    ev.overrideBatterIdx?.let { if (it in off.lineup.indices) off.batterIdx = it }
                    ev.overrideBases?.let { ob ->
                        val reb = mutableMapOf<Int, BaseOccupant?>(1 to null, 2 to null, 3 to null)
                        for (b in 1..3) {
                            val pid = ob[b]
                            if (!pid.isNullOrBlank()) {
                                val sIdx = off.lineup.indexOfFirst { it.playerId == pid }.coerceAtLeast(0)
                                reb[b] = BaseOccupant(pid, sIdx, pitcherId, true)
                            }
                        }
                        bases = reb
                    }
                    if (ev.awayRunsDelta != 0) {
                        ensureInningBucket(away, inning)
                        away.runs = max(0, away.runs + ev.awayRunsDelta)
                        away.inningRuns[inning] = max(0, (away.inningRuns[inning] ?: 0) + ev.awayRunsDelta)
                    }
                    if (ev.homeRunsDelta != 0) {
                        ensureInningBucket(home, inning)
                        home.runs = max(0, home.runs + ev.homeRunsDelta)
                        home.inningRuns[inning] = max(0, (home.inningRuns[inning] ?: 0) + ev.homeRunsDelta)
                    }
                    playLog.add(PlayLogEntry(evIndex, inning, half, "Manual situation override"))
                }

                "END_HALF" -> {
                    playLog.add(PlayLogEntry(evIndex, inning, half, "End of ${if (half == "top") "Top" else "Bot"} $inning"))
                    transitionHalfInning()
                }

                "END_GAME" -> {
                    creditFairPlay()
                    isOver = true
                    endReason = ev.note.ifEmpty { "Final" }
                    playLog.add(PlayLogEntry(evIndex, inning, half, "Game Final ($endReason)"))
                }
            }
        }

        if (!isOver && game.status == "final") {
            isOver = true
            if (endReason.isBlank()) endReason = "Final"
        }

        val awayImm = away.toImmutable()
        val homeImm = home.toImmutable()
        val offImm = if (half == "top") awayImm else homeImm
        val defImm = if (half == "top") homeImm else awayImm

        val curBatter = offImm.lineup.getOrNull(offImm.batterIdx)
        val onDeck = if (offImm.lineup.isNotEmpty()) offImm.lineup[(offImm.batterIdx + 1) % offImm.lineup.size] else null
        val curPid = defImm.defense["P"]
        val curPitcher = defImm.findPlayer(curPid)
        val curPitcherStats = if (!curPid.isNullOrBlank()) defImm.pitcherStats[curPid] else null

        val maxInn = maxOf(
            regInnings,
            inning,
            awayImm.inningRuns.keys.maxOrNull() ?: 1,
            homeImm.inningRuns.keys.maxOrNull() ?: 1,
        )

        val tbm = if (rules.threeBatterMinimum) {
            val activeDef = defSide()
            ThreeBatterStatus(
                bf = activeDef.stintBF,
                completedHalf = activeDef.stintCompletedHalf,
                met = activeDef.stintBF >= 3 || activeDef.stintCompletedHalf,
            )
        } else null

        val iffActive = rules.infieldFly && outs < 2 && bases[1] != null && bases[2] != null
        val (awayWp, homeWp, highLev) = computeWinProbAndLeverage(
            regInnings = regInnings,
            inning = inning,
            half = half,
            outs = outs,
            bases = bases,
            awayRuns = awayImm.runs,
            homeRuns = homeImm.runs,
            isOver = isOver,
        )

        val scoutingReport = if (!curPid.isNullOrBlank() && curPitcherStats != null) {
            val hist = pitcherCallHistory[curPid].orEmpty()
            val totP = curPitcherStats.pitches
            val overallStr = if (totP > 0) ((curPitcherStats.strikes * 100.0) / totP).roundToInt() else 0
            val recentWindow = hist.takeLast(14) // Wave 6: last 12-15 pitches command window
            val recentStr = if (recentWindow.isNotEmpty()) {
                ((recentWindow.count { it } * 100.0) / recentWindow.size).roundToInt()
            } else overallStr
            val fpTot = max(pitcherFirstPitchTotals[curPid] ?: 0, curPitcherStats.firstPitchStrikes)
            val fpPct = if (fpTot > 0) ((curPitcherStats.firstPitchStrikes * 100.0) / fpTot).roundToInt() else 0
            val dropPts = overallStr - recentStr
            val commandDropping = totP >= 20 && recentWindow.size >= 12 && (dropPts >= 14 || recentStr <= 43)

            // Wave 6: Real-Data Velocity Drop-Off (>= 3.0 MPH dip from 1st-inning / opening baseline; "—" when untracked)
            val veloHistory = pitcherVeloByInning[curPid].orEmpty()
            val firstStintInn = pitcherFirstInningMap[curPid] ?: 1
            val firstInnSamples = veloHistory.filter { it.first == firstStintInn }.map { it.second }
                .ifEmpty { veloHistory.take(5).map { it.second } }
            val recentVeloSamples = if (veloHistory.size >= 6) veloHistory.takeLast(4).map { it.second } else emptyList()

            val firstInnAvgMph = if (firstInnSamples.isNotEmpty()) firstInnSamples.average() else 0.0
            val recentAvgMph = if (recentVeloSamples.isNotEmpty()) recentVeloSamples.average() else 0.0
            val hasVeloComparison = firstInnSamples.size >= 2 && veloHistory.size >= 6
            val veloDip = if (hasVeloComparison) firstInnAvgMph - recentAvgMph else 0.0
            val veloDropping = hasVeloComparison && veloDip >= 3.0

            val firstInnVeloTxt = if (firstInnSamples.isNotEmpty()) String.format(Locale.US, "%.1f mph", firstInnAvgMph) else "—"
            val recentVeloTxt = when {
                recentVeloSamples.isNotEmpty() -> String.format(Locale.US, "%.1f mph", recentAvgMph)
                veloHistory.isNotEmpty() -> String.format(Locale.US, "%.1f mph", veloHistory.map { it.second }.average())
                else -> "—"
            }
            val veloDeltaTxt = if (hasVeloComparison) {
                val signed = recentAvgMph - firstInnAvgMph
                String.format(Locale.US, "%+.1f mph", signed)
            } else "—"

            val fatiguing = commandDropping || veloDropping
            val headline = when {
                commandDropping && veloDropping ->
                    "Fatigue Alert: $recentStr% strikes (last ${recentWindow.size}P) & Velo down ${String.format(Locale.US, "%.1f", veloDip)} mph ($recentVeloTxt vs $firstInnVeloTxt)"
                veloDropping ->
                    "Velocity Drop Alert: $recentVeloTxt recent vs $firstInnVeloTxt 1st-inning (-${String.format(Locale.US, "%.1f", veloDip)} mph)"
                commandDropping ->
                    "Command Dropping: $recentStr% strikes over last ${recentWindow.size}P (down from $overallStr%)"
                totP >= 15 && recentStr >= 66 ->
                    "Locked In: $recentStr% strikes over last ${recentWindow.size}P${if (recentVeloTxt != "—") " • $recentVeloTxt" else ""}"
                totP > 0 ->
                    "Overall Command: $overallStr% strikes • First-Pitch Strike $fpPct%"
                else ->
                    "Warming up — 0 pitches charted yet"
            }
            val topOutPitch = pitcherTwoStrikeTypes[curPid]?.maxByOrNull { it.value }?.key
                ?: curPitcherStats.pitchTypeCounts.maxByOrNull { it.value }?.key
                ?: "—"
            val lArr = pitcherVsLeft[curPid] ?: IntArray(4)
            val rArr = pitcherVsRight[curPid] ?: IntArray(4)
            PitcherScoutingReport(
                pitcherId = curPid,
                pitcherName = curPitcher?.name ?: curPitcherStats.name,
                totalPitches = totP,
                overallStrikePct = overallStr,
                firstPitchStrikes = curPitcherStats.firstPitchStrikes,
                firstPitchTotal = fpTot,
                firstPitchStrikePct = fpPct,
                last15Count = recentWindow.size,
                last15StrikePct = recentStr,
                isFatiguing = fatiguing,
                isCommandDropping = commandDropping,
                isVelocityDropping = veloDropping,
                firstInningAvgMphText = firstInnVeloTxt,
                recentAvgMphText = recentVeloTxt,
                velocityDeltaMphText = veloDeltaTxt,
                fatigueHeadline = headline,
                twoStrikeZoneCounts = pitcherTwoStrikeZones[curPid]?.toMap().orEmpty(),
                topPutAwayPitch = topOutPitch,
                vsLeftLine = "${lArr[1]}-for-${lArr[0]} (${lArr[2]} K, ${lArr[3]} BB)",
                vsRightLine = "${rArr[1]}-for-${rArr[0]} (${rArr[2]} K, ${rArr[3]} BB)",
            )
        } else null

        val cleanCastCode = game.id.filter { it.isLetterOrDigit() }.takeLast(8).lowercase(Locale.US).ifBlank { "diamond1" }

        return DerivedGameState(
            sport = game.sport,
            rules = rules,
            regInnings = regInnings,
            maxInning = maxInn,
            inning = inning,
            half = half,
            outs = outs,
            balls = balls,
            strikes = strikes,
            halfRuns = halfRuns,
            disengagements = disengagements,
            bases = bases.toMap(),
            isOver = isOver,
            endReason = endReason,
            d3kEligible = rules.droppedThirdStrike && (bases[1] == null || outs == 2),
            infieldFlyActive = iffActive,
            awayWinProbPct = awayWp,
            homeWinProbPct = homeWp,
            isHighLeverage = highLev,
            threeBatterStatus = tbm,
            away = awayImm,
            home = homeImm,
            offenseKey = offKey(),
            defenseKey = defKey(),
            offense = offImm,
            defense = defImm,
            currentBatter = curBatter,
            onDeckBatter = onDeck,
            currentPitcher = curPitcher,
            currentPitcherStats = curPitcherStats,
            currentPaPitches = currentPaPitchDots.toList(),
            coachPitchCountInPa = if (rules.coachPitch) paPitches else 0,
            firstPitchEpochMs = firstPitchEpochMs,
            lightningDelayEpochMs = lightningDelayEpochMs,
            liveCastId = cleanCastCode,
            pitcherScouting = scoutingReport,
            playLog = playLog,
        )
    }

    fun getSmartRunnerDefaults(code: String, bases: Map<Int, BaseOccupant?>, outs: Int): SmartPlayDefaults {
        val moves = mutableListOf<RunnerMove>()
        var batterTo = 0
        var batterOut = false

        when (code) {
            "K", "KC", "FO", "LO", "PO", "IFF" -> {
                batterOut = true
                for (b in listOf(3, 2, 1)) if (bases[b] != null) moves.add(RunnerMove(b, b))
            }
            "GO" -> {
                batterOut = true
                for (b in listOf(3, 2, 1)) {
                    if (bases[b] != null) {
                        val dest = if (outs < 2) min(4, b + 1) else b
                        moves.add(RunnerMove(b, dest, scored = dest == 4, rbi = outs < 2 && dest == 4))
                    }
                }
            }
            "SAC" -> {
                batterOut = true
                for (b in listOf(3, 2, 1)) {
                    if (bases[b] != null) {
                        val dest = min(4, b + 1)
                        moves.add(RunnerMove(b, dest, scored = dest == 4, rbi = dest == 4))
                    }
                }
            }
            "SF" -> {
                batterOut = true
                for (b in listOf(3, 2, 1)) {
                    if (bases[b] != null) {
                        val dest = if (b == 3) 4 else b
                        moves.add(RunnerMove(b, dest, scored = dest == 4, rbi = b == 3))
                    }
                }
            }
            "DP" -> {
                batterOut = true
                var leadOutDone = false
                for (b in listOf(1, 2, 3)) {
                    if (bases[b] != null) {
                        if (!leadOutDone) {
                            moves.add(RunnerMove(b, b + 1, out = true))
                            leadOutDone = true
                        } else {
                            moves.add(RunnerMove(b, b))
                        }
                    }
                }
            }
            "BB", "IBB", "HBP", "CI" -> {
                batterTo = 1
                val f2 = bases[1] != null
                val f3 = bases[1] != null && bases[2] != null
                val f4 = bases[1] != null && bases[2] != null && bases[3] != null
                if (bases[3] != null) moves.add(RunnerMove(3, if (f4) 4 else 3, scored = f4, rbi = f4))
                if (bases[2] != null) moves.add(RunnerMove(2, if (f3) 3 else 2))
                if (bases[1] != null) moves.add(RunnerMove(1, if (f2) 2 else 1))
            }
            "1B", "BUNT1B", "ROE", "D3K" -> {
                batterTo = 1
                val giveRbi = code !in setOf("ROE", "D3K")
                for (b in listOf(3, 2, 1)) {
                    if (bases[b] != null) {
                        val dest = min(4, b + 1)
                        moves.add(RunnerMove(b, dest, scored = dest == 4, rbi = giveRbi && dest == 4))
                    }
                }
            }
            "FC" -> {
                batterTo = 1
                var outDone = false
                for (b in listOf(1, 2, 3)) {
                    if (bases[b] != null) {
                        if (!outDone) {
                            moves.add(RunnerMove(b, b + 1, out = true))
                            outDone = true
                        } else {
                            val dest = min(4, b + 1)
                            moves.add(RunnerMove(b, dest, scored = dest == 4, rbi = dest == 4))
                        }
                    }
                }
            }
            "2B" -> {
                batterTo = 2
                for (b in listOf(3, 2, 1)) {
                    if (bases[b] != null) {
                        val dest = min(4, b + 2)
                        moves.add(RunnerMove(b, dest, scored = dest == 4, rbi = dest == 4))
                    }
                }
            }
            "3B" -> {
                batterTo = 3
                for (b in listOf(3, 2, 1)) if (bases[b] != null) moves.add(RunnerMove(b, 4, scored = true, rbi = true))
            }
            "HR" -> {
                batterTo = 4
                for (b in listOf(3, 2, 1)) if (bases[b] != null) moves.add(RunnerMove(b, 4, scored = true, rbi = true))
            }
        }
        return SmartPlayDefaults(batterTo, batterOut, moves.sortedByDescending { it.from })
    }

    fun computePitchStatus(
        pitches: Int,
        leagueAge: Int = 11,
        config: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
        officialOverride: Int? = null,
    ): PitchLimitStatus {
        val eff = officialOverride ?: pitches
        val ageRow = config.ageMaxes.find { leagueAge in it.minAge..it.maxAge }
            ?: AgePitchMax(6, 99, 85, "Age $leagueAge")
        val curTier = config.restTiers.find { eff in it.min..it.max } ?: PitchRestTier(0, 20, 0)
        val nextTier = config.restTiers.find { it.min > eff }
        val remToMax = max(0, ageRow.maxPitches - pitches)
        val remToNext = nextTier?.let { max(0, it.min - pitches) }

        var level = "ok"
        var text = "${curTier.restDays}d rest"

        if (pitches >= ageRow.maxPitches) {
            level = "danger"
            text = "MAX REACHED (${ageRow.maxPitches}) — Finish batter"
        } else if (remToMax <= config.warnBuffer) {
            level = "danger"
            text = "$remToMax P to Daily Max (${ageRow.maxPitches})"
        } else if (remToNext != null && remToNext <= config.warnBuffer) {
            level = "warn"
            text = "$remToNext P to ${nextTier.restDays}d rest (${nextTier.min})"
        }

        return PitchLimitStatus(
            pitches = pitches,
            effectiveForRest = eff,
            maxPitches = ageRow.maxPitches,
            restDays = curTier.restDays,
            currentTierMax = curTier.max,
            level = level,
            alertText = text,
        )
    }

    fun calculateEligibleReturnDate(gameDateStr: String, restDays: Int): String {
        return runCatching {
            val dt = LocalDate.parse(gameDateStr)
            val addDays = if (restDays <= 0) 1L else (restDays + 1).toLong()
            dt.plusDays(addDays).toString()
        }.getOrDefault(gameDateStr)
    }

    fun buildPitcherRestBoard(
        games: List<GameModel>,
        config: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
        todayStr: String = todayIso(),
    ): List<PitcherRestRow> {
        val latest = linkedMapOf<String, PitcherRestRow>()
        games.sortedBy { it.date }.forEach { g ->
            if (g.sport != "baseball" && !g.rules.trackPitchLimits) return@forEach
            val st = deriveGameState(g)
            listOf(st.away, st.home).forEach { side ->
                side.pitcherOrder.forEach { pid ->
                    val ps = side.pitcherStats[pid] ?: return@forEach
                    if (ps.pitches <= 0) return@forEach
                    val status = computePitchStatus(ps.pitches, ps.age, config, ps.officialPitchOverride)
                    val elig = calculateEligibleReturnDate(g.date, status.restDays)
                    latest["${side.teamId ?: side.name}_$pid"] = PitcherRestRow(
                        pitcherId = pid,
                        number = ps.number,
                        name = ps.name,
                        age = ps.age,
                        teamName = side.name,
                        gameDate = g.date,
                        actualPitches = ps.pitches,
                        officialPitches = status.effectiveForRest,
                        restDays = status.restDays,
                        eligibleDate = elig,
                        isEligibleToday = todayStr >= elig,
                    )
                }
            }
        }
        return latest.values.sortedByDescending { it.eligibleDate }
    }

    fun aggregateTeamSeasonStats(team: TeamModel, allGames: List<GameModel>): TeamSeasonSummary {
        val bAcc = linkedMapOf<String, BatterStats>()
        val gpMap = mutableMapOf<String, Int>()
        val rispAbMap = mutableMapOf<String, Int>()
        val rispHitsMap = mutableMapOf<String, Int>()
        // Wave 6: Real Batted-Ball Contact Quality accumulators (zero fallback — "—" when 0 tagged!)
        val batterTaggedBip = mutableMapOf<String, Int>()
        val batterHardHits = mutableMapOf<String, Int>()
        val batterLiners = mutableMapOf<String, Int>()
        // Wave 7: Fastpitch Short-Game / Slap-Hitting & Home-to-1B Beat-Time accumulators
        val batterShortGameAb = mutableMapOf<String, Int>()
        val batterShortGameHits = mutableMapOf<String, Int>()
        val batterHomeToFirstSamples = mutableMapOf<String, MutableList<Double>>()
        val pitcherTaggedBip = mutableMapOf<String, Int>()
        val pitcherHardAgainst = mutableMapOf<String, Int>()
        val pitcherSoftForced = mutableMapOf<String, Int>()
        val pitcherSfAgainst = mutableMapOf<String, Int>()
        val pitcherAbAgainst = mutableMapOf<String, Int>()
        val pAcc = linkedMapOf<String, PitcherStats>()
        val appMap = mutableMapOf<String, Int>()
        val fpAcc = linkedMapOf<String, FairPlayStats>()
        val namesMap = linkedMapOf<String, Pair<String, String>>()

        class CatcherAcc(
            val playerId: String,
            var innings: Int = 0,
            var sbAllowed: Int = 0,
            var csRecorded: Int = 0,
            var pbCount: Int = 0,
            var frameStrikes: Int = 0,
            var frameOpps: Int = 0,
        )
        val cAcc = linkedMapOf<String, CatcherAcc>()

        team.players.forEach { p ->
            bAcc[p.id] = BatterStats(p.id, p.number, p.name)
            gpMap[p.id] = 0
            pAcc[p.id] = PitcherStats(p.id, p.number, p.name, p.age, p.throwsHand)
            appMap[p.id] = 0
            fpAcc[p.id] = FairPlayStats()
            namesMap[p.id] = p.number to p.name
        }

        var wins = 0; var losses = 0; var ties = 0; var rf = 0; var ra = 0; var gamesCnt = 0
        var eraBase = if (team.sport == "softball") 7 else 6

        allGames.forEach { g ->
            val isAway = g.away.teamId == team.id
            val isHome = g.home.teamId == team.id
            if (!isAway && !isHome) return@forEach

            val st = deriveGameState(g)
            eraBase = st.regInnings
            val mySide = if (isAway) st.away else st.home
            val oppSide = if (isAway) st.home else st.away
            gamesCnt++
            rf += mySide.runs
            ra += oppSide.runs
            if (st.isOver || g.status == "final") {
                if (mySide.runs > oppSide.runs) wins++
                else if (mySide.runs < oppSide.runs) losses++
                else ties++
            }

            mySide.batterStats.forEach { (pid, bs) ->
                namesMap.putIfAbsent(pid, bs.number to bs.name)
                val dst = bAcc.getOrPut(pid) { BatterStats(pid, bs.number, bs.name) }
                gpMap[pid] = (gpMap[pid] ?: 0) + 1
                dst.pa += bs.pa; dst.ab += bs.ab; dst.r += bs.r; dst.h += bs.h
                dst.singles += bs.singles; dst.doubles += bs.doubles; dst.triples += bs.triples; dst.hr += bs.hr
                dst.rbi += bs.rbi; dst.bb += bs.bb; dst.hbp += bs.hbp; dst.k += bs.k; dst.sf += bs.sf; dst.sb += bs.sb
                dst.qab += bs.qab
            }

            mySide.pitcherStats.forEach { (pid, ps) ->
                if (ps.pitches == 0 && ps.bf == 0 && ps.outsRecorded == 0) return@forEach
                namesMap.putIfAbsent(pid, ps.number to ps.name)
                val dst = pAcc.getOrPut(pid) { PitcherStats(pid, ps.number, ps.name, ps.age, ps.throwsHand) }
                appMap[pid] = (appMap[pid] ?: 0) + 1
                dst.outsRecorded += ps.outsRecorded; dst.bf += ps.bf; dst.pitches += ps.pitches; dst.strikes += ps.strikes
                dst.h += ps.h; dst.r += ps.r; dst.er += ps.er; dst.bb += ps.bb; dst.hbp += ps.hbp; dst.k += ps.k; dst.hr += ps.hr
                dst.firstPitchStrikes += ps.firstPitchStrikes
                dst.maxVelocityMph = max(dst.maxVelocityMph, ps.maxVelocityMph)
            }

            mySide.fairPlay.forEach { (pid, fp) ->
                val pl = mySide.findPlayer(pid)
                if (pl != null) namesMap.putIfAbsent(pid, pl.number to pl.name)
                val dst = fpAcc.getOrPut(pid) { FairPlayStats() }
                dst.infieldInnings += fp.infieldInnings
                dst.outfieldInnings += fp.outfieldInnings
                dst.benchInnings += fp.benchInnings
                fp.positions.forEach { (pos, cnt) -> dst.positions[pos] = (dst.positions[pos] ?: 0) + cnt }
                val caughtInn = fp.positions["C"] ?: 0
                if (caughtInn > 0) {
                    cAcc.getOrPut(pid) { CatcherAcc(pid) }.innings += caughtInn
                }
            }

            // Event-level RISP batting + Catcher CS% / PB / Borderline Framing scan
            var prefix = emptyList<GameEvent>()
            g.events.forEach { ev ->
                val snap = deriveGameState(g.copy(events = prefix))
                val myIsOffense = (isAway && snap.offenseKey == "away") || (isHome && snap.offenseKey == "home")
                if (myIsOffense && ev.type == "PLAY") {
                    val hasRisp = snap.bases[2] != null || snap.bases[3] != null
                    val bId = snap.currentBatter?.playerId
                    val isAb = ev.code !in setOf("BB", "IBB", "HBP", "CI", "SAC", "SF")
                    if (hasRisp && !bId.isNullOrBlank() && isAb) {
                        rispAbMap[bId] = (rispAbMap[bId] ?: 0) + 1
                        if (ev.code in setOf("1B", "BUNT1B", "2B", "3B", "HR")) {
                            rispHitsMap[bId] = (rispHitsMap[bId] ?: 0) + 1
                        }
                    }
                    val cq = ev.contactQuality.uppercase()
                    if (!bId.isNullOrBlank() && cq in setOf("BARREL", "LINER", "MEDIUM", "SOFT")) {
                        batterTaggedBip[bId] = (batterTaggedBip[bId] ?: 0) + 1
                        if (cq == "BARREL" || cq == "LINER") {
                            batterHardHits[bId] = (batterHardHits[bId] ?: 0) + 1
                        }
                        if (cq == "LINER") {
                            batterLiners[bId] = (batterLiners[bId] ?: 0) + 1
                        }
                    }
                    // Wave 7: Short-Game / Slap-Hitting & Home-to-1B stopwatch samples (100% real data!)
                    val isShortGamePlay = ev.shortGameStyle.isNotBlank() || ev.code == "BUNT1B"
                    if (!bId.isNullOrBlank() && isShortGamePlay && isAb) {
                        batterShortGameAb[bId] = (batterShortGameAb[bId] ?: 0) + 1
                        if (ev.code in setOf("1B", "BUNT1B", "2B", "3B", "HR")) {
                            batterShortGameHits[bId] = (batterShortGameHits[bId] ?: 0) + 1
                        }
                    }
                    if (!bId.isNullOrBlank() && ev.homeToFirstSec > 0.0) {
                        batterHomeToFirstSamples.getOrPut(bId) { mutableListOf() }.add(ev.homeToFirstSec)
                    }
                } else if (!myIsOffense) {
                    val activePid = snap.defense.defense["P"]
                    if (!activePid.isNullOrBlank() && ev.type == "PLAY") {
                        if (ev.code == "SF") {
                            pitcherSfAgainst[activePid] = (pitcherSfAgainst[activePid] ?: 0) + 1
                        } else if (ev.code !in setOf("BB", "IBB", "HBP", "CI", "SAC")) {
                            pitcherAbAgainst[activePid] = (pitcherAbAgainst[activePid] ?: 0) + 1
                        }
                        val cq = ev.contactQuality.uppercase()
                        if (cq in setOf("BARREL", "LINER", "MEDIUM", "SOFT")) {
                            pitcherTaggedBip[activePid] = (pitcherTaggedBip[activePid] ?: 0) + 1
                            if (cq == "BARREL" || cq == "LINER") {
                                pitcherHardAgainst[activePid] = (pitcherHardAgainst[activePid] ?: 0) + 1
                            }
                            if (cq == "SOFT") {
                                pitcherSoftForced[activePid] = (pitcherSoftForced[activePid] ?: 0) + 1
                            }
                        }
                    }
                    val catcherId = snap.defense.defense["C"]
                    if (!catcherId.isNullOrBlank()) {
                        val ca = cAcc.getOrPut(catcherId) { CatcherAcc(catcherId) }
                        if (ev.type == "RUNNER_EVENT") {
                            when (ev.action) {
                                "SB" -> ca.sbAllowed += ev.runnerMoves.count { !it.out }
                                "CS" -> ca.csRecorded += ev.runnerMoves.count { it.out }
                                "PB" -> ca.pbCount += 1
                            }
                        } else if (ev.type == "PITCH") {
                            // Borderline / Shadow zones: outer chase (10..13) or corner boxes (1, 3, 7, 9) on taken pitches
                            val isShadow = ev.pitchZone in setOf(1, 3, 7, 9, 10, 11, 12, 13)
                            val isTaken = ev.call == "BALL" || ev.call == "CALLED_STRIKE"
                            if (isShadow && isTaken) {
                                ca.frameOpps += 1
                                if (ev.call == "CALLED_STRIKE") ca.frameStrikes += 1
                            }
                        }
                    }
                }
                prefix = prefix + ev
            }
        }

        val battingRows = bAcc.values.map { b ->
            val tb = b.singles + 2 * b.doubles + 3 * b.triples + 4 * b.hr
            val obpDen = (b.ab + b.bb + b.hbp + b.sf).toDouble()
            val obpVal = if (obpDen > 0) (b.h + b.bb + b.hbp) / obpDen else 0.0
            val slgVal = if (b.ab > 0) tb.toDouble() / b.ab else 0.0
            val uBb = max(0, b.bb - b.ibb)
            val wobaDen = (b.ab + uBb + b.sf + b.hbp).toDouble()
            val wobaNum = 0.69 * uBb + 0.72 * b.hbp + 0.89 * b.singles + 1.27 * b.doubles + 1.62 * b.triples + 2.10 * b.hr
            val babipDen = (b.ab - b.k - b.hr + b.sf).toDouble()
            val babipNum = max(0, b.h - b.hr).toDouble()
            val rAb = rispAbMap[b.playerId] ?: 0
            val rH = rispHitsMap[b.playerId] ?: 0
            val tagBip = batterTaggedBip[b.playerId] ?: 0
            val hardCnt = batterHardHits[b.playerId] ?: 0
            val ldCnt = batterLiners[b.playerId] ?: 0
            val sgAb = batterShortGameAb[b.playerId] ?: 0
            val sgH = batterShortGameHits[b.playerId] ?: 0
            val sgSummary = if (sgAb > 0) "$sgH-$sgAb (${fmtRate(sgH.toDouble(), sgAb.toDouble())})" else "—"
            val h2fList = batterHomeToFirstSamples[b.playerId].orEmpty()
            val plBestH2f = team.players.find { it.id == b.playerId }?.bestHomeToFirstSec ?: 0.0
            val avgH2fTxt = when {
                h2fList.isNotEmpty() -> String.format(Locale.US, "%.2fs", h2fList.average())
                plBestH2f > 0.0 -> String.format(Locale.US, "%.2fs", plBestH2f)
                else -> "—"
            }
            SeasonBatterRow(
                playerId = b.playerId,
                number = b.number,
                name = b.name,
                gp = gpMap[b.playerId] ?: 0,
                pa = b.pa, ab = b.ab, r = b.r, h = b.h,
                doubles = b.doubles, triples = b.triples, hr = b.hr,
                rbi = b.rbi, bb = b.bb, k = b.k, sb = b.sb,
                avg = fmtRate(b.h.toDouble(), b.ab.toDouble()),
                obp = fmtRate((b.h + b.bb + b.hbp).toDouble(), obpDen),
                slg = fmtRate(tb.toDouble(), b.ab.toDouble()),
                ops = fmtRate(obpVal + slgVal, 1.0),
                qab = b.qab,
                qabPct = if (b.pa > 0) "${((b.qab * 100.0) / b.pa).roundToInt()}%" else "0%",
                woba = fmtRate(wobaNum, wobaDen),
                babip = if (babipDen > 0.0) fmtRate(babipNum, babipDen) else "—",
                rispAvg = if (rAb > 0) fmtRate(rH.toDouble(), rAb.toDouble()) else "—",
                hardHitPct = if (tagBip > 0) "${((hardCnt * 100.0) / tagBip).roundToInt()}%" else "—",
                lineDrivePct = if (tagBip > 0) "${((ldCnt * 100.0) / tagBip).roundToInt()}%" else "—",
                taggedBipCount = tagBip,
                shortGameAb = sgAb,
                shortGameHits = sgH,
                shortGameSummary = sgSummary,
                avgHomeToFirstText = avgH2fTxt,
            )
        }

        val pitchingRows = pAcc.values.filter { (appMap[it.playerId] ?: 0) > 0 }.map { p ->
            val ipF = p.outsRecorded / 3.0
            val era = if (ipF > 0) String.format(Locale.US, "%.2f", (p.er * eraBase) / ipF) else "0.00"
            val whip = if (ipF > 0) String.format(Locale.US, "%.2f", (p.bb + p.h) / ipF) else "0.00"
            val fipVal = if (ipF > 0) (((13.0 * p.hr + 3.0 * (p.bb + p.hbp) - 2.0 * p.k) / ipF) + 3.15).coerceAtLeast(0.0) else 0.0
            val fipStr = if (ipF > 0) String.format(Locale.US, "%.2f", fipVal) else "0.00"
            val kMinusBb = if (p.bf > 0) "${(((p.k - p.bb) * 100.0) / p.bf).roundToInt()}%" else "0%"
            val strPct = if (p.pitches > 0) "${((p.strikes * 100.0) / p.pitches).roundToInt()}%" else "—"
            val fpsPct = if (p.bf > 0) "${((p.firstPitchStrikes * 100.0) / p.bf).roundToInt()}%" else "—"
            val pAb = pitcherAbAgainst[p.playerId] ?: max(0, p.bf - p.bb - p.hbp)
            val pSf = pitcherSfAgainst[p.playerId] ?: 0
            val pBabipDen = (pAb - p.k - p.hr + pSf).toDouble()
            val pBabipNum = max(0, p.h - p.hr).toDouble()
            val pTagBip = pitcherTaggedBip[p.playerId] ?: 0
            val pHard = pitcherHardAgainst[p.playerId] ?: 0
            val pSoft = pitcherSoftForced[p.playerId] ?: 0
            SeasonPitcherRow(
                playerId = p.playerId,
                number = p.number,
                name = p.name,
                app = appMap[p.playerId] ?: 0,
                ip = formatIp(p.outsRecorded),
                pitches = p.pitches,
                strikePct = strPct,
                h = p.h, r = p.r, er = p.er, bb = p.bb, k = p.k,
                era = era, whip = whip,
                fpsPct = fpsPct,
                maxMph = p.maxVelocityMph,
                fip = fipStr,
                kMinusBbPct = kMinusBb,
                hr = p.hr,
                babipAgainst = if (pBabipDen > 0.0) fmtRate(pBabipNum, pBabipDen) else "—",
                hardHitAgainstPct = if (pTagBip > 0) "${((pHard * 100.0) / pTagBip).roundToInt()}%" else "—",
                softContactPct = if (pTagBip > 0) "${((pSoft * 100.0) / pTagBip).roundToInt()}%" else "—",
            )
        }

        val catcherRows = cAcc.values
            .filter { it.innings > 0 || it.sbAllowed > 0 || it.csRecorded > 0 || it.pbCount > 0 || it.frameOpps > 0 }
            .map { ca ->
                val (num, nm) = namesMap[ca.playerId] ?: ("C" to "Catcher")
                val plModel = team.players.find { it.id == ca.playerId }
                val attempts = ca.sbAllowed + ca.csRecorded
                val csPct = if (attempts > 0) "${((ca.csRecorded * 100.0) / attempts).roundToInt()}%" else "—"
                val effInn = max(1, ca.innings)
                val pbFree = "${(((effInn - min(effInn, ca.pbCount)) * 100.0) / effInn).roundToInt()}%"
                val framePct = if (ca.frameOpps > 0) "${((ca.frameStrikes * 100.0) / ca.frameOpps).roundToInt()}%" else "—"
                SeasonCatcherRow(
                    playerId = ca.playerId,
                    number = num,
                    name = nm,
                    inningsCaught = ca.innings,
                    sbAllowed = ca.sbAllowed,
                    csRecorded = ca.csRecorded,
                    csPct = csPct,
                    passedBalls = ca.pbCount,
                    pbFreePct = pbFree,
                    framingStrikes = ca.frameStrikes,
                    framingOpportunities = ca.frameOpps,
                    framingPct = framePct,
                    bestPopTimeSec = plModel?.bestPopTimeSec ?: 0.0,
                )
            }
            .sortedByDescending { it.inningsCaught }

        val fpRows = fpAcc.entries.map { (pid, fp) ->
            val (num, nm) = namesMap[pid] ?: ("?" to "Player")
            val brk = fp.positions.entries.joinToString(", ") { "${it.key}:${it.value}" }.ifEmpty { "—" }
            SeasonFairPlayRow(pid, num, nm, fp.infieldInnings, fp.outfieldInnings, fp.benchInnings, brk)
        }

        val defRows = aggregateTeamDefensiveStats(team, allGames)

        return TeamSeasonSummary(
            record = "$wins-$losses${if (ties > 0) "-$ties" else ""}",
            gamesCount = gamesCnt,
            runsFor = rf,
            runsAgainst = ra,
            eraBaseInnings = eraBase,
            battingRows = battingRows,
            pitchingRows = pitchingRows,
            fairPlayRows = fpRows,
            catcherRows = catcherRows,
            defensiveRows = defRows,
        )
    }

    fun formatBandRecap(game: GameModel, st: DerivedGameState = deriveGameState(game)): String {
        val statusTag = if (st.isOver) "FINAL" else "LIVE (${if (st.half == "top") "Top" else "Bot"} ${st.inning})"
        val sb = StringBuilder()
        sb.appendLine("${st.away.name} ${st.away.runs}, ${st.home.name} ${st.home.runs} — $statusTag")
        sb.appendLine("Date: ${game.date}${if (game.location.isNotBlank()) " • ${game.location}" else ""}")
        sb.appendLine("R/H/E: ${st.away.shortName} ${st.away.runs}-${st.away.hits}-${st.away.errors} | ${st.home.shortName} ${st.home.runs}-${st.home.hits}-${st.home.errors}")
        sb.appendLine()

        listOf(st.away, st.home).forEach { side ->
            val topHitters = side.batterStats.values
                .filter { it.h > 0 || it.rbi > 0 || it.r > 0 }
                .sortedByDescending { it.h * 3 + it.rbi * 2 + it.r }
                .take(5)
                .map { b ->
                    val ex = mutableListOf<String>()
                    if (b.hr > 0) ex.add("${b.hr} HR")
                    if (b.triples > 0) ex.add("${b.triples} 3B")
                    if (b.doubles > 0) ex.add("${b.doubles} 2B")
                    if (b.rbi > 0) ex.add("${b.rbi} RBI")
                    if (b.r > 0) ex.add("${b.r} R")
                    if (b.sb > 0) ex.add("${b.sb} SB")
                    "• #${b.number} ${b.name}: ${b.h}-for-${b.ab}${if (ex.isNotEmpty()) " (${ex.joinToString(", ")})" else ""}"
                }

            val pitchers = side.pitcherOrder.mapNotNull { side.pitcherStats[it] }
                .filter { it.outsRecorded > 0 || it.pitches > 0 }
                .map { p -> "• #${p.number} ${p.name}: ${formatIp(p.outsRecorded)} IP, ${p.k} K, ${p.pitches} P (${p.strikes} S)" }

            if (topHitters.isNotEmpty() || pitchers.isNotEmpty()) {
                sb.appendLine("--- ${side.name} Highlights ---")
                topHitters.forEach { sb.appendLine(it) }
                if (pitchers.isNotEmpty()) {
                    sb.appendLine("Pitching:")
                    pitchers.forEach { sb.appendLine(it) }
                }
                sb.appendLine()
            }
        }
        return sb.toString().trim()
    }

    // =========================================================================
    // AUTOPILOT ENGINE HELPERS (v5.2.0)
    // =========================================================================

    /**
     * Returns true if [code] has zero baserunner judgment ambiguity in [st],
     * allowing 1-Tap Fast Scoring Autopilot to record the play immediately without a modal popup.
     */
    fun isRoutineOneTapPlay(code: String, st: DerivedGameState): Boolean {
        if (code in setOf("HR", "BB", "IBB", "HBP", "CI", "K", "KC")) return true
        if (code in setOf("DP", "FC", "ROE", "D3K")) return false

        val basesEmpty = st.bases[1] == null && st.bases[2] == null && st.bases[3] == null
        if (basesEmpty && code in setOf("1B", "BUNT1B", "2B", "3B", "GO", "FO", "LO", "PO", "IFF")) {
            return true
        }
        if (st.outs == 2 && code in setOf("GO", "FO", "LO", "PO", "IFF")) {
            return true
        }
        return false
    }

    fun buildAutoPlayEvent(
        code: String,
        st: DerivedGameState,
        fromQuickMode: Boolean,
    ): GameEvent {
        val defaults = getSmartRunnerDefaults(code, st.bases, st.outs)
        val notation = Presets.NOTATION_PRESETS[code]?.firstOrNull() ?: code
        val pAdd = when {
            code == "IBB" && st.rules.autoIBBZeroPitches -> 0
            !fromQuickMode -> 1
            code == "BB" -> 4
            code in setOf("K", "KC", "D3K") -> 3
            else -> 1
        }
        val sAdd = if (code in setOf("BB", "HBP", "IBB", "CI")) 0 else max(1, pAdd - 1)
        return GameEvent(
            type = "PLAY",
            code = code,
            notation = notation,
            fromQuickMode = fromQuickMode,
            pitchesAdded = pAdd,
            strikesAdded = sAdd,
            batterTo = defaults.batterTo,
            batterOut = defaults.batterOut,
            runnerMoves = defaults.moves,
        )
    }

    /**
     * Detects when a youth baseball pitcher crosses a Pitch Smart / Little League rest-day tier
     * threshold *during* an in-progress plate appearance (Regulation VI(c) "Finish Current Batter"),
     * returning `(pitcherId, lockedThresholdPitches)` so Autopilot can lock their rest tier automatically.
     */
    fun detectAutoPitchThresholdLock(
        prevState: DerivedGameState,
        nextState: DerivedGameState,
        config: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
    ): Pair<String, Int>? {
        if (!prevState.rules.trackPitchLimits || prevState.sport != "baseball") return null
        val pid = prevState.defense.defense["P"] ?: return null
        if (pid.isBlank()) return null

        val prevPs = prevState.defense.pitcherStats[pid]
        val prevPitches = prevPs?.pitches ?: 0
        if (prevPs?.officialPitchOverride != null) return null

        // Locate the same defense side in nextState (even if the play ended the half-inning!)
        val nextDefSide = if (prevState.defenseKey == "away") nextState.away else nextState.home
        val nextPs = nextDefSide.pitcherStats[pid] ?: return null
        val nextPitches = nextPs.pitches
        if (nextPitches <= prevPitches) return null

        val midAtBatAlready = prevState.balls > 0 || prevState.strikes > 0
        for (tier in config.restTiers) {
            if (tier.max >= 900) continue
            val crossedDuringThisBatter =
                (prevPitches < tier.max && nextPitches > tier.max) ||
                    (prevPitches == tier.max && midAtBatAlready && nextPitches > tier.max)
            if (crossedDuringThisBatter) {
                return pid to tier.max
            }
        }
        return null
    }

    /**
     * Auto-generates a balanced Fair-Play defensive assignment so no youth player sits the bench
     * twice before everyone sits once, and balances Infield vs Outfield innings across the roster.
     */
    fun buildFairPlayDefenseRotation(
        roster: List<LineupSlot>,
        currentDefense: Map<String, String>,
        fairPlayMap: Map<String, FairPlayStats>,
        fourOutfielders: Boolean = false,
        keepPitcher: Boolean = true,
        keepCatcher: Boolean = true,
    ): Map<String, String> {
        if (roster.isEmpty()) return currentDefense
        val nextDef = mutableMapOf<String, String>()
        val assignedIds = mutableSetOf<String>()

        val curP = currentDefense["P"]
        if (keepPitcher && !curP.isNullOrBlank() && roster.any { it.playerId == curP }) {
            nextDef["P"] = curP
            assignedIds.add(curP)
        } else {
            val bestP = roster.firstOrNull { it.primaryPos == "P" } ?: roster.first()
            nextDef["P"] = bestP.playerId
            assignedIds.add(bestP.playerId)
        }

        val curC = currentDefense["C"]
        if (keepCatcher && !curC.isNullOrBlank() && !assignedIds.contains(curC) && roster.any { it.playerId == curC }) {
            nextDef["C"] = curC
            assignedIds.add(curC)
        }

        val openInfield = buildList {
            if (!nextDef.containsKey("C")) add("C")
            addAll(listOf("1B", "2B", "3B", "SS"))
        }
        val openOutfield = if (fourOutfielders) {
            listOf("LF", "CF", "RF", "SF")
        } else {
            listOf("LF", "CF", "RF")
        }
        val totalSpotsNeeded = openInfield.size + openOutfield.size

        // Pick fielders first: fewest total played innings (or most bench innings) get priority on the field!
        val remaining = roster.filterNot { assignedIds.contains(it.playerId) }
        val chosenFielders = remaining.sortedWith(
            compareBy<LineupSlot> {
                val fp = fairPlayMap[it.playerId]
                (fp?.infieldInnings ?: 0) + (fp?.outfieldInnings ?: 0)
            }.thenByDescending {
                fairPlayMap[it.playerId]?.benchInnings ?: 0
            }
        ).take(totalSpotsNeeded)

        // Split chosen fielders between Infield and Outfield to balance IF vs OF exposure
        val forInfield = chosenFielders.sortedWith(
            compareBy<LineupSlot> {
                val fp = fairPlayMap[it.playerId]
                (fp?.infieldInnings ?: 0) - (fp?.outfieldInnings ?: 0)
            }.thenBy { slot ->
                if (slot.primaryPos in openInfield) 0 else 1
            }
        ).take(openInfield.size).toMutableList()

        val infieldIdSet = forInfield.map { it.playerId }.toSet()
        val forOutfield = chosenFielders.filterNot { infieldIdSet.contains(it.playerId) }.toMutableList()

        // Match primary positions first inside Infield
        val remInfieldPos = openInfield.toMutableList()
        val placedInfield = mutableSetOf<String>()
        openInfield.forEach { pos ->
            val match = forInfield.firstOrNull { !placedInfield.contains(it.playerId) && it.primaryPos == pos }
            if (match != null) {
                nextDef[pos] = match.playerId
                placedInfield.add(match.playerId)
                remInfieldPos.remove(pos)
            }
        }
        forInfield.filterNot { placedInfield.contains(it.playerId) }.forEach { pl ->
            val pos = remInfieldPos.removeFirstOrNull() ?: return@forEach
            nextDef[pos] = pl.playerId
        }

        // Match primary positions inside Outfield
        val remOutfieldPos = openOutfield.toMutableList()
        val placedOutfield = mutableSetOf<String>()
        openOutfield.forEach { pos ->
            val match = forOutfield.firstOrNull { !placedOutfield.contains(it.playerId) && it.primaryPos == pos }
            if (match != null) {
                nextDef[pos] = match.playerId
                placedOutfield.add(match.playerId)
                remOutfieldPos.remove(pos)
            }
        }
        forOutfield.filterNot { placedOutfield.contains(it.playerId) }.forEach { pl ->
            val pos = remOutfieldPos.removeFirstOrNull() ?: return@forEach
            nextDef[pos] = pl.playerId
        }

        return nextDef
    }

    // =========================================================================
    // v5.3.0: WIN PROBABILITY, SPRAY CHARTS & TOURNAMENT PITCH PLANNER
    // =========================================================================

    fun computeWinProbAndLeverage(
        regInnings: Int,
        inning: Int,
        half: String,
        outs: Int,
        bases: Map<Int, BaseOccupant?>,
        awayRuns: Int,
        homeRuns: Int,
        isOver: Boolean,
    ): Triple<Int, Int, Boolean> {
        if (isOver) {
            return when {
                homeRuns > awayRuns -> Triple(0, 100, false)
                awayRuns > homeRuns -> Triple(100, 0, false)
                else -> Triple(50, 50, false)
            }
        }
        val totalOutsReg = regInnings * 6
        val completedOuts = ((inning - 1) * 6 + (if (half == "bottom") 3 else 0) + outs).coerceAtMost(totalOutsReg - 1)
        val remFraction = ((totalOutsReg - completedOuts).toDouble() / totalOutsReg).coerceIn(0.08, 1.0)

        // Expected runs in current half-inning from base-out state
        val runnerCount = listOf(1, 2, 3).count { bases[it] != null }
        val rispBonus = (if (bases[2] != null) 0.35 else 0.0) + (if (bases[3] != null) 0.65 else 0.0)
        val outFactor = when (outs) {
            0 -> 1.0
            1 -> 0.65
            else -> 0.32
        }
        val liveRunThreat = (runnerCount * 0.28 + rispBonus) * outFactor
        val signedThreatForHome = if (half == "bottom") liveRunThreat else -liveRunThreat

        // Slight home-field last-ups edge (~0.18 runs)
        val effectiveHomeLead = (homeRuns - awayRuns) + signedThreatForHome + 0.18 * remFraction
        val scale = (1.55 * kotlin.math.sqrt(remFraction)).coerceAtLeast(0.45)
        val homeProb = (1.0 / (1.0 + exp(-effectiveHomeLead / scale)))
        val homePct = (homeProb * 100.0).roundToInt().coerceIn(2, 98)
        val awayPct = 100 - homePct

        // High Leverage ("CLUTCH") when late game or RISP with close score
        val runDiff = abs(homeRuns - awayRuns)
        val lateInning = inning >= max(3, regInnings - 2)
        val potentialTyingOrLeadAtPlate = runDiff <= (runnerCount + 1)
        val isHighLev = (lateInning && potentialTyingOrLeadAtPlate) || (runnerCount >= 2 && runDiff <= 3 && outs < 2)
        return Triple(awayPct, homePct, isHighLev)
    }

    fun zoneFromSprayCoords(x: Float, y: Float): String {
        // Home plate is at (0.50f, 0.86f)
        val dx = x - 0.50f
        val dy = 0.86f - y
        val dist = kotlin.math.hypot(dx, dy)
        if (dist < 0.16f) return "C"
        if (dist < 0.33f && abs(dx) < 0.10f) return "P"
        if (y > 0.45f) {
            return when {
                dx < -0.15f -> "3B"
                dx < 0.0f -> "SS"
                dx < 0.15f -> "2B"
                else -> "1B"
            }
        }
        return when {
            dx < -0.22f -> "LF"
            dx < -0.07f -> "LCF"
            dx <= 0.07f -> "CF"
            dx <= 0.22f -> "RCF"
            else -> "RF"
        }
    }

    fun defaultSprayCoordsForZone(zone: String, isExtraBase: Boolean = false): Pair<Float, Float>? {
        val deepY = if (isExtraBase) 0.16f else 0.27f
        return when (zone.uppercase()) {
            "LF" -> 0.20f to (deepY + 0.07f)
            "LCF" -> 0.34f to deepY
            "CF" -> 0.50f to (deepY - 0.03f)
            "RCF" -> 0.66f to deepY
            "RF" -> 0.80f to (deepY + 0.07f)
            "3B" -> 0.26f to 0.53f
            "SS" -> 0.39f to 0.41f
            "2B" -> 0.61f to 0.41f
            "1B" -> 0.74f to 0.53f
            "P" -> 0.50f to 0.54f
            "C" -> 0.50f to 0.77f
            else -> null
        }
    }

    /**
     * Collects all charted balls-in-play for [targetPlayerId] (or all batters if null) across [games]
     * to render live & season Spray Charts + defensive shift advice!
     */
    fun collectBatterSprayTendency(
        targetPlayerId: String?,
        games: List<GameModel>,
    ): SprayTendencySummary {
        val pts = mutableListOf<SprayPoint>()

        games.forEach { g ->
            val rules = g.rules
            val awayLineup = g.away.lineup.toMutableList()
            val homeLineup = g.home.lineup.toMutableList()
            var awayIdx = 0
            var homeIdx = 0
            var half = "top"
            var outs = 0
            var halfRuns = 0
            var inning = 1
            val regInnings = max(1, rules.innings)

            fun curLineup() = if (half == "top") awayLineup else homeLineup
            fun curIdx() = if (half == "top") awayIdx else homeIdx
            fun advIdx() {
                val l = curLineup()
                if (l.isEmpty()) return
                if (half == "top") {
                    awayIdx = (awayIdx + 1) % l.size
                } else {
                    homeIdx = (homeIdx + 1) % l.size
                }
            }
            fun flipHalf() {
                outs = 0
                halfRuns = 0
                if (half == "top") half = "bottom" else { half = "top"; inning++ }
            }

            g.events.forEach { ev ->
                when (ev.type) {
                    "PITCH" -> {
                        // Quick check for 4-ball walk or 3-strike K transitions is handled accurately via derive,
                        // here we track PLAY & lineup subs + inning flips cleanly:
                    }
                }
            }

            // Use exact event-by-event replay snapshots for 100% accuracy with walks/Ks/subs:
            var prefixEvents = emptyList<GameEvent>()
            g.events.forEach { ev ->
                if (ev.type == "PLAY") {
                    val snapBefore = deriveGameState(g.copy(events = prefixEvents))
                    val bId = snapBefore.currentBatter?.playerId
                    if (targetPlayerId == null || bId == targetPlayerId) {
                        val isHit = ev.code in setOf("1B", "BUNT1B", "2B", "3B", "HR")
                        val isXbh = ev.code in setOf("2B", "3B", "HR")
                        val coords = if (ev.sprayX != null && ev.sprayY != null) {
                            ev.sprayX to ev.sprayY
                        } else if (ev.location.isNotBlank()) {
                            defaultSprayCoordsForZone(ev.location, isXbh)
                        } else null

                        if (coords != null) {
                            val z = ev.location.ifBlank { zoneFromSprayCoords(coords.first, coords.second) }
                            pts.add(
                                SprayPoint(
                                    x = coords.first.coerceIn(0.05f, 0.95f),
                                    y = coords.second.coerceIn(0.05f, 0.92f),
                                    code = ev.code,
                                    isHit = isHit,
                                    isExtraBase = isXbh,
                                    zone = z,
                                )
                            )
                        }
                    }
                }
                prefixEvents = prefixEvents + ev
            }
        }

        if (pts.isEmpty()) {
            return SprayTendencySummary(emptyList(), 0, 0, 0, "No charted balls in play yet")
        }
        var leftCnt = 0
        var centerCnt = 0
        var rightCnt = 0
        pts.forEach { p ->
            when {
                p.x < 0.42f -> leftCnt++
                p.x > 0.58f -> rightCnt++
                else -> centerCnt++
            }
        }
        val tot = pts.size.toDouble()
        val lPct = ((leftCnt * 100.0) / tot).roundToInt()
        val cPct = ((centerCnt * 100.0) / tot).roundToInt()
        val rPct = (100 - lPct - cPct).coerceAtLeast(0)
        val advice = when {
            lPct >= 55 -> "$lPct% Left Side — Shade LF & 3B/SS hole"
            rPct >= 55 -> "$rPct% Right Side — Shade RF & 2B/1B gap"
            cPct >= 50 -> "$cPct% Up the Middle — Pinch CF & middle IF"
            else -> "Balanced All-Fields Hitter ($lPct% L / $cPct% C / $rPct% R)"
        }
        return SprayTendencySummary(pts, lPct, cPct, rPct, advice)
    }

    /**
     * Weekend Tournament Pitch-Budget Planner:
     * Shows every pitcher on [team] and how many pitches they can throw on [targetDateStr]
     * while staying eligible for tomorrow (0-day rest ceiling), 2 days out (1-day rest ceiling), or maxing out today.
     */
    fun buildTournamentPitchBudget(
        team: TeamModel,
        allGames: List<GameModel>,
        config: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
        targetDateStr: String = todayIso(),
    ): List<TournamentPitchBudgetRow> {
        val restBoard = buildPitcherRestBoard(allGames, config, targetDateStr)
        val restByPitcher = restBoard.filter { it.teamName == team.name }.associateBy { it.pitcherId }

        val zeroDayMax = config.restTiers.firstOrNull { it.restDays == 0 }?.max ?: 20
        val oneDayMax = config.restTiers.firstOrNull { it.restDays == 1 }?.max ?: 35

        val candidatePlayers = team.players.sortedBy {
            if (it.primaryPos == "P" || it.secondaryPos == "P") 0 else 1
        }

        return candidatePlayers.map { pl ->
            val ageMax = config.ageMaxes.find { pl.age in it.minAge..it.maxAge }?.maxPitches ?: 85
            val recent = restByPitcher[pl.id]
            val eligibleToday = recent == null || targetDateStr >= recent.eligibleDate
            val pitchedSameDay = recent != null && recent.gameDate == targetDateStr
            val alreadyToday = if (pitchedSameDay) (recent?.actualPitches ?: 0) else 0

            val remDaily = if (eligibleToday || pitchedSameDay) max(0, ageMax - alreadyToday) else 0
            val remZeroRest = if (eligibleToday || pitchedSameDay) max(0, min(ageMax, zeroDayMax) - alreadyToday) else 0
            val remOneRest = if (eligibleToday || pitchedSameDay) max(0, min(ageMax, oneDayMax) - alreadyToday) else 0

            val lastNote = when {
                recent == null -> "Fresh arm — 0 pitches logged"
                pitchedSameDay -> "Threw ${recent.actualPitches}P today"
                eligibleToday -> "Last: ${recent.actualPitches}P on ${recent.gameDate} (Rested ✓)"
                else -> "Resting (${recent.actualPitches}P on ${recent.gameDate}) -> Eligible ${recent.eligibleDate}"
            }

            TournamentPitchBudgetRow(
                playerId = pl.id,
                number = pl.number,
                name = pl.name,
                age = pl.age,
                eligibleToday = eligibleToday || pitchedSameDay,
                eligibleDate = recent?.eligibleDate ?: targetDateStr,
                zeroDayRestBudget = remZeroRest,
                oneDayRestBudget = remOneRest,
                dailyMaxBudget = remDaily,
                lastOutingSummary = lastNote,
            )
        }
    }

    // =========================================================================
    // v7.0.0: SMART LINEUP OPTIMIZER, TOURNAMENT STANDINGS & PLAYER CAREER CARDS
    // =========================================================================

    /**
     * Sabermetric 1-9+ Batting Order Optimizer:
     * Orders [team]'s roster using real season OBP, QAB%, OPS, SLG, and SB (with smart positional
     * fallback when a team is starting Game 1 of a new season).
     */
    fun optimizeLineupFromSeasonStats(
        team: TeamModel,
        allGames: List<GameModel>,
    ): List<PlayerModel> = buildExplainedLineupOptimization(team, allGames).slots.map { it.player }

    /**
     * v14.0.0: 100% Real-Stats Batting Order Optimizer with Slot-by-Slot Explanations & L/R Alternation.
     * STRICT REAL-DATA GUARANTEE: When a team has 0 recorded plate appearances, keeps their current roster
     * order completely untouched (`hasRealStats = false`) instead of guessing or shuffling by archetype.
     */
    fun buildExplainedLineupOptimization(
        team: TeamModel,
        allGames: List<GameModel>,
    ): LineupOptimizationReport {
        val summary = aggregateTeamSeasonStats(team, allGames)
        val rowById = summary.battingRows.associateBy { it.playerId }
        val totalPa = summary.battingRows.sumOf { it.pa }
        val hasReal = summary.battingRows.any { it.pa >= 1 }

        if (!hasReal || team.players.isEmpty()) {
            val unchanged = team.players.mapIndexed { idx, pl ->
                OptimizedSlotExplanation(
                    slotNumber = idx + 1,
                    player = pl,
                    roleTitle = "Current Order #${idx + 1}",
                    statBadge = "0 PA",
                    reason = "No real scored plate appearances yet — order kept unchanged (zero guessing).",
                )
            }
            return LineupOptimizationReport(
                teamName = team.name,
                hasRealStats = false,
                gamesSampled = summary.gamesCount,
                totalTeamPa = totalPa,
                slots = unchanged,
            )
        }

        fun parseRate(s: String): Double = s.toDoubleOrNull()
            ?: ("0$s").toDoubleOrNull()
            ?: 0.0

        fun handBonus(prevBats: String?, candBats: String): Double {
            if (prevBats == null) return 0.0
            if (candBats == "S" || prevBats == "S") return 0.025
            return if (candBats != prevBats) 0.038 else 0.0
        }

        val pool = team.players.toMutableList()
        val slots = mutableListOf<OptimizedSlotExplanation>()
        var prevHand: String? = null

        fun pickSlot(
            roleTitle: String,
            scoreFn: (PlayerModel, SeasonBatterRow?) -> Double,
            describeFn: (PlayerModel, SeasonBatterRow?) -> Pair<String, String>,
        ) {
            if (pool.isEmpty()) return
            val best = pool.maxByOrNull { p -> scoreFn(p, rowById[p.id]) } ?: return
            pool.remove(best)
            val r = rowById[best.id]
            val (badge, why) = describeFn(best, r)
            slots.add(
                OptimizedSlotExplanation(
                    slotNumber = slots.size + 1,
                    player = best,
                    roleTitle = roleTitle,
                    statBadge = badge,
                    reason = why,
                )
            )
            prevHand = best.bats
        }

        // #1 Leadoff Catalyst: OBP + Stolen Bases
        pickSlot(
            roleTitle = "#1 Leadoff Catalyst",
            scoreFn = { p, r ->
                val obp = if (r != null && r.pa > 0) parseRate(r.obp) else -0.1
                obp * 2.3 + (r?.sb ?: 0) * 0.04 + (r?.bb ?: 0) * 0.015
            },
            describeFn = { _, r ->
                if (r != null && r.pa > 0) {
                    "${r.obp} OBP • ${r.sb} SB" to "Top table-setter (${r.obp} OBP, ${r.bb} BB, ${r.sb} SB across ${r.pa} real PA)"
                } else {
                    "0 PA" to "Unscored roster spot"
                }
            },
        )

        // #2 Contact & QAB Table-Setter + L/R Alternation
        pickSlot(
            roleTitle = "#2 QAB & Contact Table-Setter",
            scoreFn = { p, r ->
                val obp = if (r != null && r.pa > 0) parseRate(r.obp) else -0.1
                val qab = if (r != null && r.pa > 0) r.qab.toDouble() / r.pa else 0.0
                val avg = if (r != null && r.pa > 0) parseRate(r.avg) else 0.0
                obp * 1.35 + qab * 0.95 + avg * 0.55 + handBonus(prevHand, p.bats)
            },
            describeFn = { p, r ->
                if (r != null && r.pa > 0) {
                    val alt = if (prevHand != null && p.bats != prevHand) " • ${prevHand}→${p.bats} split" else ""
                    "${r.avg} AVG • ${r.qabPct} QAB" to "Moves runners & works counts (${r.qab}/${r.pa} QAB, ${r.obp} OBP$alt)"
                } else {
                    "0 PA" to "Unscored roster spot"
                }
            },
        )

        // #3 Best Complete Hitter (OPS + wOBA)
        pickSlot(
            roleTitle = "#3 Best All-Around Hitter",
            scoreFn = { p, r ->
                val ops = if (r != null && r.pa > 0) parseRate(r.ops) else -0.1
                val woba = if (r != null && r.pa > 0) parseRate(r.woba) else 0.0
                ops * 1.4 + woba * 1.1 + handBonus(prevHand, p.bats)
            },
            describeFn = { _, r ->
                if (r != null && r.pa > 0) {
                    "${r.ops} OPS • ${r.woba} wOBA" to "Highest overall offensive value (${r.avg}/${r.obp}/${r.slg} slash in ${r.pa} PA)"
                } else {
                    "0 PA" to "Unscored roster spot"
                }
            },
        )

        // #4 Cleanup / RISP Run Producer (SLG + HR/XBH + RISP/RBI)
        pickSlot(
            roleTitle = "#4 Cleanup Power & RISP",
            scoreFn = { p, r ->
                if (r == null || r.pa == 0) -0.1
                else {
                    val slg = parseRate(r.slg)
                    val risp = if (r.rispAvg != "—") parseRate(r.rispAvg) * 0.45 else 0.0
                    slg * 1.85 + r.hr * 0.09 + (r.doubles + r.triples) * 0.035 + r.rbi * 0.025 + risp + handBonus(prevHand, p.bats)
                }
            },
            describeFn = { _, r ->
                if (r != null && r.pa > 0) {
                    "${r.slg} SLG • ${r.rbi} RBI" to "Drives in traffic (${r.hr} HR, ${r.doubles + r.triples} XBH, ${r.rbi} RBI, RISP ${r.rispAvg})"
                } else {
                    "0 PA" to "Unscored roster spot"
                }
            },
        )

        // #5 Cleanup Protection
        pickSlot(
            roleTitle = "#5 Lineup Protection",
            scoreFn = { p, r ->
                val ops = if (r != null && r.pa > 0) parseRate(r.ops) else -0.1
                ops * 1.35 + (r?.rbi ?: 0) * 0.025 + handBonus(prevHand, p.bats)
            },
            describeFn = { _, r ->
                if (r != null && r.pa > 0) {
                    "${r.ops} OPS • ${r.h} H" to "Protects #4 hitter (${r.h}-for-${r.ab}, ${r.rbi} RBI)"
                } else {
                    "0 PA" to "Unscored roster spot"
                }
            },
        )

        // Remaining slots (#6..N): OPS + L/R Handedness Alternation + Bottom-Slot Turnover OBP
        while (pool.isNotEmpty()) {
            val isFinalTurnover = pool.size == 1 && slots.size >= 8
            val title = if (isFinalTurnover) "#${slots.size + 1} Second-Leadoff Turnover" else "#${slots.size + 1} Balanced Depth"
            pickSlot(
                roleTitle = title,
                scoreFn = { p, r ->
                    if (r == null || r.pa == 0) -0.1 + handBonus(prevHand, p.bats) * 0.1
                    else if (isFinalTurnover) parseRate(r.obp) * 1.5 + r.sb * 0.03 + handBonus(prevHand, p.bats)
                    else parseRate(r.ops) * 1.2 + handBonus(prevHand, p.bats)
                },
                describeFn = { p, r ->
                    if (r != null && r.pa > 0) {
                        val alt = if (prevHand != null && p.bats != prevHand) "Alternates ${prevHand}→${p.bats} • " else ""
                        "${r.ops} OPS (${r.pa} PA)" to "${alt}Real season line: ${r.avg} AVG, ${r.obp} OBP"
                    } else {
                        "0 PA" to "No recorded plate appearances yet"
                    }
                },
            )
        }

        return LineupOptimizationReport(
            teamName = team.name,
            hasRealStats = true,
            gamesSampled = summary.gamesCount,
            totalTeamPa = totalPa,
            slots = slots,
        )
    }

    /**
     * Pool-Play & Season Standings Builder with Travel Tournament Tiebreakers
     * (Win% -> Runs Allowed -> Run Differential).
     */
    fun buildTournamentStandings(
        games: List<GameModel>,
        seasonFilter: String = "",
        maxRunDiffCap: Int = 8,
        poolOnly: Boolean = false,
    ): List<StandingsClubRow> {
        val seasonScoped = if (seasonFilter.isBlank()) {
            games
        } else {
            games.filter { it.rules.seasonTag.equals(seasonFilter, ignoreCase = true) }
        }
        val poolCandidates = if (poolOnly) {
            seasonScoped.filter { it.rules.bracketRound.isBlank() || it.rules.bracketRound.equals("POOL", ignoreCase = true) }
        } else {
            seasonScoped
        }
        val scoped = if (poolOnly && poolCandidates.isEmpty()) seasonScoped else poolCandidates
        if (scoped.isEmpty()) return emptyList()

        class ClubAcc(
            val key: String,
            var name: String,
            var shortName: String,
            var colorHex: String,
            var w: Int = 0,
            var l: Int = 0,
            var t: Int = 0,
            var gp: Int = 0,
            var rf: Int = 0,
            var ra: Int = 0,
            var cappedDiff: Int = 0,
            val h2hWinsAgainst: MutableMap<String, Int> = mutableMapOf(),
            val h2hGamesAgainst: MutableMap<String, Int> = mutableMapOf(),
        )

        val map = linkedMapOf<String, ClubAcc>()
        val cap = if (maxRunDiffCap > 0) maxRunDiffCap else Int.MAX_VALUE

        scoped.forEach { g ->
            val st = deriveGameState(g)
            val aKey = g.away.teamId?.takeIf { it.isNotBlank() } ?: g.away.name
            val hKey = g.home.teamId?.takeIf { it.isNotBlank() } ?: g.home.name
            val aAcc = map.getOrPut(aKey) { ClubAcc(aKey, st.away.name, st.away.shortName, st.away.colorHex) }
            val hAcc = map.getOrPut(hKey) { ClubAcc(hKey, st.home.name, st.home.shortName, st.home.colorHex) }

            aAcc.gp += 1
            hAcc.gp += 1
            aAcc.rf += st.away.runs
            aAcc.ra += st.home.runs
            hAcc.rf += st.home.runs
            hAcc.ra += st.away.runs

            val rawMargin = (st.away.runs - st.home.runs).coerceIn(-cap, cap)
            aAcc.cappedDiff += rawMargin
            hAcc.cappedDiff -= rawMargin

            if (st.isOver || g.status == "final") {
                aAcc.h2hGamesAgainst[hKey] = (aAcc.h2hGamesAgainst[hKey] ?: 0) + 1
                hAcc.h2hGamesAgainst[aKey] = (hAcc.h2hGamesAgainst[aKey] ?: 0) + 1
                when {
                    st.away.runs > st.home.runs -> {
                        aAcc.w++
                        hAcc.l++
                        aAcc.h2hWinsAgainst[hKey] = (aAcc.h2hWinsAgainst[hKey] ?: 0) + 1
                    }
                    st.home.runs > st.away.runs -> {
                        hAcc.w++
                        aAcc.l++
                        hAcc.h2hWinsAgainst[aKey] = (hAcc.h2hWinsAgainst[aKey] ?: 0) + 1
                    }
                    else -> {
                        aAcc.t++
                        hAcc.t++
                    }
                }
            }
        }

        data class RankedSeed(
            val acc: ClubAcc,
            val pctKey: Int,
        )

        val byRecordBucket = map.values.map { c ->
            val decisions = c.w + c.l + c.t
            val pctNum = if (decisions > 0) (c.w + 0.5 * c.t) / decisions else 0.0
            RankedSeed(c, (pctNum * 10000.0).roundToInt())
        }.groupBy { it.pctKey }
            .toSortedMap(compareByDescending { it })

        val orderedRows = mutableListOf<StandingsClubRow>()

        byRecordBucket.values.forEach { tiedGroup ->
            if (tiedGroup.size == 1) {
                val c = tiedGroup.first().acc
                val decisions = c.w + c.l + c.t
                val raPerG = if (c.gp > 0) String.format(Locale.US, "%.1f", c.ra.toDouble() / c.gp) else "0.0"
                orderedRows.add(
                    StandingsClubRow(
                        clubKey = c.key,
                        teamName = c.name,
                        shortName = c.shortName,
                        colorHex = c.colorHex,
                        wins = c.w,
                        losses = c.l,
                        ties = c.t,
                        gp = c.gp,
                        winPct = if (decisions > 0) fmtRate(c.w + 0.5 * c.t, decisions.toDouble()) else "—",
                        runsFor = c.rf,
                        runsAgainst = c.ra,
                        runDiff = c.rf - c.ra,
                        raPerGame = raPerG,
                        cappedRunDiff = c.cappedDiff,
                        tiebreakNote = "",
                    )
                )
            } else {
                val tiedKeys = tiedGroup.map { it.acc.key }.toSet()
                val sortedTied = if (tiedGroup.size == 2) {
                    val a = tiedGroup[0].acc
                    val b = tiedGroup[1].acc
                    val aWinsVsB = a.h2hWinsAgainst[b.key] ?: 0
                    val bWinsVsA = b.h2hWinsAgainst[a.key] ?: 0
                    when {
                        aWinsVsB > bWinsVsA -> listOf(a to "Won H2H vs. ${b.shortName}", b to "Lost H2H vs. ${a.shortName}")
                        bWinsVsA > aWinsVsB -> listOf(b to "Won H2H vs. ${a.shortName}", a to "Lost H2H vs. ${b.shortName}")
                        a.ra != b.ra -> if (a.ra < b.ra) {
                            listOf(a to "Tiebreak: ${a.ra} RA", b to "Tiebreak: ${b.ra} RA")
                        } else {
                            listOf(b to "Tiebreak: ${b.ra} RA", a to "Tiebreak: ${a.ra} RA")
                        }
                        a.cappedDiff != b.cappedDiff -> if (a.cappedDiff > b.cappedDiff) {
                            listOf(a to "Tiebreak: ±$maxRunDiffCap Diff (${if (a.cappedDiff >= 0) "+${a.cappedDiff}" else "${a.cappedDiff}"})", b to "")
                        } else {
                            listOf(b to "Tiebreak: ±$maxRunDiffCap Diff (${if (b.cappedDiff >= 0) "+${b.cappedDiff}" else "${b.cappedDiff}"})", a to "")
                        }
                        else -> listOf(a, b).sortedByDescending { it.rf }.map { it to "Tiebreak: ${it.rf} RS" }
                    }
                } else {
                    val sweeper = tiedGroup.map { it.acc }.firstOrNull { cand ->
                        val others = tiedKeys - cand.key
                        others.all { opp ->
                            (cand.h2hWinsAgainst[opp] ?: 0) > (map[opp]?.h2hWinsAgainst?.get(cand.key) ?: 0) &&
                                (cand.h2hGamesAgainst[opp] ?: 0) > 0
                        }
                    }
                    val remaining = tiedGroup.map { it.acc }.filter { it.key != sweeper?.key }
                        .sortedWith(
                            compareBy<ClubAcc> { it.ra }
                                .thenByDescending { it.cappedDiff }
                                .thenByDescending { it.rf }
                        )
                    buildList {
                        if (sweeper != null) add(sweeper to "Swept H2H Tiebreak")
                        remaining.forEachIndexed { idx, c ->
                            val note = if (idx == 0 && sweeper == null) "Tiebreak: ${c.ra} RA" else "Pool Tiebreak (${c.ra} RA)"
                            add(c to note)
                        }
                    }
                }

                sortedTied.forEach { (c, note) ->
                    val decisions = c.w + c.l + c.t
                    val raPerG = if (c.gp > 0) String.format(Locale.US, "%.1f", c.ra.toDouble() / c.gp) else "0.0"
                    orderedRows.add(
                        StandingsClubRow(
                            clubKey = c.key,
                            teamName = c.name,
                            shortName = c.shortName,
                            colorHex = c.colorHex,
                            wins = c.w,
                            losses = c.l,
                            ties = c.t,
                            gp = c.gp,
                            winPct = if (decisions > 0) fmtRate(c.w + 0.5 * c.t, decisions.toDouble()) else "—",
                            runsFor = c.rf,
                            runsAgainst = c.ra,
                            runDiff = c.rf - c.ra,
                            raPerGame = raPerG,
                            cappedRunDiff = c.cappedDiff,
                            tiebreakNote = note,
                        )
                    )
                }
            }
        }

        return orderedRows
    }

    /**
     * Builds a Baseball-Card style Player Career Profile with hit streaks, milestone badges, and spray tendency.
     */
    fun buildPlayerCareerCard(
        player: PlayerModel,
        team: TeamModel,
        allGames: List<GameModel>,
    ): PlayerCareerCard {
        val summary = aggregateTeamSeasonStats(team, allGames)
        val bRow = summary.battingRows.find { it.playerId == player.id }
        val pRow = summary.pitchingRows.find { it.playerId == player.id }
        val cRow = summary.catcherRows.find { it.playerId == player.id }
        val dRow = summary.defensiveRows.find { it.playerId == player.id }
        val spray = collectBatterSprayTendency(player.id, allGames)
        val clips = collectPlayerHighlightClips(player.id, allGames)

        // Compute active hitting streak & multi-hit count across chronological team games
        var hitStreak = 0
        var onBaseStreak = 0
        var multiHitGames = 0
        allGames.filter { it.away.teamId == team.id || it.home.teamId == team.id }
            .sortedBy { it.date }
            .forEach { g ->
                val st = deriveGameState(g)
                val side = if (g.away.teamId == team.id) st.away else st.home
                val bs = side.batterStats[player.id]
                if (bs != null && bs.pa > 0) {
                    if (bs.h >= 2) multiHitGames++
                    if (bs.h > 0) hitStreak++ else if (bs.ab > 0) hitStreak = 0
                    if (bs.h + bs.bb + bs.hbp > 0) onBaseStreak++ else onBaseStreak = 0
                }
            }

        val streakBadge = when {
            hitStreak >= 2 -> "🔥 $hitStreak-Game Hit Streak"
            onBaseStreak >= 3 -> "⚡ $onBaseStreak-Game On-Base Streak"
            (pRow?.k ?: 0) >= 5 -> "🎯 Strikeout Artist (${pRow?.k} K)"
            else -> "⚾ Ready for First Pitch"
        }

        val milestones = buildList {
            if ((bRow?.hr ?: 0) > 0) add("💣 ${bRow?.hr} Career HR")
            if (multiHitGames > 0) add("🔥 $multiHitGames Multi-Hit ${if (multiHitGames == 1) "Game" else "Games"}")
            if ((bRow?.sb ?: 0) >= 2) add("⚡ ${bRow?.sb} Stolen Bases")
            if ((bRow?.rbi ?: 0) >= 3) add("🏆 ${bRow?.rbi} Runs Batted In")
            if ((pRow?.k ?: 0) >= 3) add("🎯 ${pRow?.k} Pitching Strikeouts")
            if ((pRow?.maxMph ?: 0) > 0) add("🚀 Peak ${pRow?.maxMph} MPH")
            if ((dRow?.doublePlays ?: 0) > 0) add("🧤 ${dRow?.doublePlays} DP Turned")
            if ((dRow?.totalChances ?: 0) >= 5 && (dRow?.errors ?: 0) == 0) add("✨ 1.000 Clean Glove (${dRow?.totalChances} TC)")
            if (player.isTwoWay) add("⭐ Two-Way Player")
        }

        val posSummary = buildString {
            append(player.primaryPos.ifBlank { "UTIL" })
            if (player.secondaryPos.isNotBlank()) append(" / ${player.secondaryPos}")
        }

        return PlayerCareerCard(
            playerId = player.id,
            number = player.number,
            name = player.name,
            teamName = team.name,
            teamShort = team.shortName,
            colorHex = team.colorHex,
            posSummary = posSummary,
            batsThrows = "Bats ${player.bats} • Throws ${player.throwsHand}",
            age = player.age,
            gp = bRow?.gp ?: pRow?.app ?: 0,
            avg = bRow?.avg ?: ".000",
            obp = bRow?.obp ?: ".000",
            slg = bRow?.slg ?: ".000",
            ops = bRow?.ops ?: ".000",
            hits = bRow?.h ?: 0,
            hr = bRow?.hr ?: 0,
            rbi = bRow?.rbi ?: 0,
            runs = bRow?.r ?: 0,
            sb = bRow?.sb ?: 0,
            bb = bRow?.bb ?: 0,
            qabPct = bRow?.qabPct ?: "0%",
            pitchApp = pRow?.app ?: 0,
            ip = pRow?.ip ?: "0.0",
            era = pRow?.era ?: "0.00",
            whip = pRow?.whip ?: "0.00",
            pitchK = pRow?.k ?: 0,
            maxMph = pRow?.maxMph ?: 0,
            streakBadge = streakBadge,
            milestones = milestones,
            spray = spray,
            photoUri = player.photoUri,
            bestHomeToFirstSec = player.bestHomeToFirstSec,
            bestPopTimeSec = player.bestPopTimeSec,
            bestSixtyYdSec = player.bestSixtyYdSec,
            woba = bRow?.woba ?: ".000",
            babip = bRow?.babip ?: "—",
            rispAvg = bRow?.rispAvg ?: "—",
            hardHitPct = bRow?.hardHitPct ?: "—",
            lineDrivePct = bRow?.lineDrivePct ?: "—",
            fip = pRow?.fip ?: "0.00",
            catcherStats = cRow,
            defensiveStats = dRow,
            highlightClips = clips,
        )
    }

    // =========================================================================
    // v8.0.0: MOUND DISTANCE, POST-GAME VISUAL INSIGHTS, GAME BALLS & BRACKETS
    // =========================================================================

    fun moundDistanceFeet(sport: String, presetId: String): Double = when {
        sport == "softball" && (presetId.contains("8u") || presetId.contains("10u")) -> 35.0
        sport == "softball" && presetId == "sb-12u-rec" -> 40.0
        sport == "softball" -> 43.0
        presetId in setOf("bb-ll-majors", "bb-8u-coach", "bb-8u-cp", "bb-cal-ripken-4660") -> 46.0
        presetId.contains("5070") || presetId.contains("50") || presetId == "bb-pony-bronco" -> 50.0
        presetId == "bb-pony-14u" -> 54.0
        else -> 60.5
    }

    fun buildPostGameInsights(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
    ): PostGameInsights {
        val allPitchers = st.away.pitcherStats.values + st.home.pitcherStats.values
        val totBf = allPitchers.sumOf { it.bf }.coerceAtLeast(1)
        val totFps = allPitchers.sumOf { it.firstPitchStrikes }
        val fpsPct = ((totFps * 100.0) / totBf).roundToInt().coerceIn(0, 100)

        val allBatters = st.away.batterStats.values + st.home.batterStats.values
        val totPa = allBatters.sumOf { it.pa }.coerceAtLeast(1)
        val totQab = allBatters.sumOf { it.qab }
        val qabPct = ((totQab * 100.0) / totPa).roundToInt().coerceIn(0, 100)

        val totalOuts = (allPitchers.sumOf { it.outsRecorded }).coerceAtLeast(1)
        val totalErrors = st.away.errors + st.home.errors
        val cleanDefPct = (((totalOuts).toDouble() / (totalOuts + totalErrors)) * 100.0).roundToInt().coerceIn(0, 100)

        val drills = buildList {
            if (fpsPct < 56) {
                add(PracticeDrillFocus("BULLPEN", "$fpsPct% FPS", "0-0 Strike Competitive Bullpens (Goal 60%+)"))
            } else {
                add(PracticeDrillFocus("BULLPEN", "$fpsPct% FPS", "2-Strike Put-Away Chase Sequencing"))
            }
            if (qabPct < 50) {
                add(PracticeDrillFocus("APPROACH", "$qabPct% QAB", "2-Strike Choke-Up & Opposite-Field Rounds"))
            } else {
                add(PracticeDrillFocus("OFFENSE", "$qabPct% QAB", "Situational 1-Out Runner-on-3B Execution"))
            }
            if (totalErrors >= 2) {
                add(PracticeDrillFocus("DEFENSE", "$totalErrors ERR", "21-Out Rapid Infield Footwork & First-Step Transfers"))
            } else {
                add(PracticeDrillFocus("DEFENSE", "$cleanDefPct% CLEAN", "Cutoffs, Double-Cuts & 1st-and-3rd Situational Defense"))
            }
        }

        val awards = mutableListOf<GameBallAward>()
        val winningSide = if (st.away.runs >= st.home.runs) st.away else st.home
        val otherSide = if (winningSide === st.away) st.home else st.away

        // 1. Game Ball MVP
        val mvpBatter = (winningSide.batterStats.values + otherSide.batterStats.values)
            .filter { it.pa > 0 }
            .maxByOrNull { it.h * 4 + it.hr * 5 + it.rbi * 3 + it.r * 2 + it.bb + it.sb * 2 }
        if (mvpBatter != null) {
            val side = if (winningSide.batterStats.containsKey(mvpBatter.playerId)) winningSide else otherSide
            val slot = side.findPlayer(mvpBatter.playerId)
            val line = buildString {
                append("${mvpBatter.h}-${mvpBatter.ab}")
                if (mvpBatter.hr > 0) append(" • ${mvpBatter.hr} HR")
                if (mvpBatter.rbi > 0) append(" • ${mvpBatter.rbi} RBI")
                if (mvpBatter.r > 0) append(" • ${mvpBatter.r} R")
                if (mvpBatter.sb > 0) append(" • ${mvpBatter.sb} SB")
            }
            awards.add(
                GameBallAward(
                    awardTitle = "GAME BALL MVP",
                    playerId = mvpBatter.playerId,
                    number = mvpBatter.number,
                    name = mvpBatter.name,
                    teamName = side.name,
                    teamShort = side.shortName,
                    colorHex = side.colorHex,
                    photoUri = slot?.photoUri ?: "",
                    statLine = line,
                )
            )
        }

        // 2. Mound Ace
        val topArm = (winningSide.pitcherStats.values + otherSide.pitcherStats.values)
            .filter { it.outsRecorded > 0 || it.pitches >= 10 }
            .maxByOrNull { it.outsRecorded * 3 + it.k * 4 - it.er * 4 - it.bb * 2 }
        if (topArm != null) {
            val side = if (winningSide.pitcherStats.containsKey(topArm.playerId)) winningSide else otherSide
            val slot = side.findPlayer(topArm.playerId)
            awards.add(
                GameBallAward(
                    awardTitle = "MOUND ACE",
                    playerId = topArm.playerId,
                    number = topArm.number,
                    name = topArm.name,
                    teamName = side.name,
                    teamShort = side.shortName,
                    colorHex = side.colorHex,
                    photoUri = slot?.photoUri ?: "",
                    statLine = "${formatIp(topArm.outsRecorded)} IP • ${topArm.k} K • ${topArm.er} ER",
                )
            )
        }

        // 3. QAB Sparkplug
        val qabLeader = (winningSide.batterStats.values + otherSide.batterStats.values)
            .filter { it.qab > 0 && it.playerId != mvpBatter?.playerId }
            .maxByOrNull { it.qab * 3 + it.bb * 2 + it.pitchesSeen }
        if (qabLeader != null) {
            val side = if (winningSide.batterStats.containsKey(qabLeader.playerId)) winningSide else otherSide
            val slot = side.findPlayer(qabLeader.playerId)
            awards.add(
                GameBallAward(
                    awardTitle = "QAB SPARKPLUG",
                    playerId = qabLeader.playerId,
                    number = qabLeader.number,
                    name = qabLeader.name,
                    teamName = side.name,
                    teamShort = side.shortName,
                    colorHex = side.colorHex,
                    photoUri = slot?.photoUri ?: "",
                    statLine = "${qabLeader.qab} QAB • ${qabLeader.h + qabLeader.bb} On-Base",
                )
            )
        }

        return PostGameInsights(
            firstPitchStrikePct = fpsPct,
            qualityAtBatPct = qabPct,
            cleanDefensePct = cleanDefPct,
            drills = drills,
            awards = awards,
        )
    }

    /**
     * Auto-seeds a 4-Team Championship Bracket (#1 vs #4, #2 vs #3 -> Championship)
     * from Pool-Play Standings and links live/completed bracket games automatically!
     */
    fun buildChampionshipBracket(
        games: List<GameModel>,
        teams: List<TeamModel>,
        seasonFilter: String = "",
        maxRunDiffCap: Int = 8,
        includeConsolation: Boolean = false,
    ): List<BracketMatchupNode> {
        val standings = buildTournamentStandings(
            games = games,
            seasonFilter = seasonFilter,
            maxRunDiffCap = maxRunDiffCap,
            poolOnly = true,
        )
        // Strict 100% Real Data Rule: Only seed clubs that actually played in the scoped games!
        if (standings.size < 2) return emptyList()

        val seeds: List<BracketSeedClub> = standings.take(6).mapIndexed { idx, row ->
            val matchedTm = teams.find { it.id == row.clubKey || it.name == row.teamName }
            BracketSeedClub(idx + 1, matchedTm?.id, row.teamName, row.shortName, row.colorHex)
        }

        val scopedGames = if (seasonFilter.isBlank()) games else games.filter {
            it.rules.seasonTag.equals(seasonFilter, ignoreCase = true)
        }

        fun resolveNode(code: String, title: String, sTop: BracketSeedClub?, sBot: BracketSeedClub?): BracketMatchupNode {
            val g = scopedGames.firstOrNull { it.rules.bracketRound.equals(code, ignoreCase = true) }
            if (g == null) {
                return BracketMatchupNode(code, title, sTop, sBot)
            }
            val st = deriveGameState(g)
            val topIsAway = sTop == null || g.away.teamId == sTop.teamId || g.away.shortName == sTop.shortName
            val topRuns = if (topIsAway) st.away.runs else st.home.runs
            val botRuns = if (topIsAway) st.home.runs else st.away.runs
            val over = st.isOver || g.status == "final"
            val winClub = if (over && topRuns != botRuns) {
                if (topRuns > botRuns) sTop else sBot
            } else null
            return BracketMatchupNode(
                roundCode = code,
                roundTitle = title,
                topSeed = sTop,
                bottomSeed = sBot,
                linkedGameId = g.id,
                topScore = topRuns,
                bottomScore = botRuns,
                isFinal = over,
                isLive = !over,
                winner = winClub,
            )
        }

        return when {
            seeds.size == 2 -> {
                listOf(resolveNode("CHAMP", "CHAMPIONSHIP (#1 vs #2)", seeds[0], seeds[1]))
            }
            seeds.size == 3 -> {
                val sf = resolveNode("SF1", "SEMIFINAL (#2 vs #3 • #1 BYE)", seeds[1], seeds[2])
                val champ = resolveNode("CHAMP", "CHAMPIONSHIP", seeds[0], sf.winner)
                listOf(sf, champ)
            }
            else -> {
                val sf1 = resolveNode("SF1", "SEMIFINAL 1 (#1 vs #4)", seeds[0], seeds[3])
                val sf2 = resolveNode("SF2", "SEMIFINAL 2 (#2 vs #3)", seeds[1], seeds[2])
                val sf1Loser = if (sf1.isFinal && sf1.winner != null) {
                    if (sf1.winner == sf1.topSeed) sf1.bottomSeed else sf1.topSeed
                } else null
                val sf2Loser = if (sf2.isFinal && sf2.winner != null) {
                    if (sf2.winner == sf2.topSeed) sf2.bottomSeed else sf2.topSeed
                } else null
                val consol = if (includeConsolation || scopedGames.any { it.rules.bracketRound.equals("CONSOL", ignoreCase = true) }) {
                    resolveNode("CONSOL", "3RD-PLACE CONSOLATION", sf1Loser, sf2Loser)
                } else null
                val champ = resolveNode("CHAMP", "CHAMPIONSHIP", sf1.winner, sf2.winner)
                listOfNotNull(sf1, sf2, consol, champ)
            }
        }
    }

    // =========================================================================
    // v9.0.0: HIGHLIGHT CLIPS, OPPONENT SCOUTING MEMORY & WEEKEND ARM PLANNER
    // =========================================================================

    fun collectPlayerHighlightClips(
        targetPlayerId: String?,
        allGames: List<GameModel>,
    ): List<TaggedHighlightClip> {
        val out = mutableListOf<TaggedHighlightClip>()
        allGames.sortedByDescending { it.date }.forEach { g ->
            if (g.events.none { it.videoUri.isNotBlank() }) return@forEach
            val st = deriveGameState(g)
            val matchup = "${st.away.shortName} vs ${st.home.shortName}"
            st.playLog.forEach { entry ->
                if (entry.videoUri.isNotBlank()) {
                    val matches = targetPlayerId.isNullOrBlank() ||
                        entry.batterPlayerId == targetPlayerId ||
                        entry.pitcherPlayerId == targetPlayerId
                    if (matches) {
                        out.add(
                            TaggedHighlightClip(
                                gameId = g.id,
                                gameDate = g.date,
                                matchupLabel = matchup,
                                evIndex = entry.evIndex,
                                playCode = entry.playCode,
                                summary = entry.summary,
                                batterId = entry.batterPlayerId,
                                pitcherId = entry.pitcherPlayerId,
                                videoUri = entry.videoUri,
                                startMs = entry.videoStartMs,
                                endMs = entry.videoEndMs,
                            )
                        )
                    }
                }
            }
        }
        return out
    }

    /**
     * Cross-Game Opponent Scouting Dossier:
     * Matches the current batter & 1st-base runner across all scored games (by playerId OR normalized # + Name)
     * to surface instant defensive shade, chase-pitch, and steal-threat tactical alerts!
     */
    fun computeLiveOpponentScoutingCue(
        st: DerivedGameState,
        allGames: List<GameModel>,
    ): LiveOpponentScoutingCue {
        if (st.isOver) return LiveOpponentScoutingCue()
        val batter = st.currentBatter
        val runner1 = st.bases[1]?.let { st.offense.findPlayer(it.playerId) }

        fun normKey(num: String, name: String): String =
            "${num.trim()}_${name.trim().lowercase()}"

        var batAb = 0
        var batHits = 0
        var batXbh = 0
        var batK = 0
        var highWhiffs = 0
        var lowWhiffs = 0
        val matchingBatterIds = mutableSetOf<String>()

        var r1Sb = 0
        var r1Cs = 0

        if (batter != null) {
            matchingBatterIds.add(batter.playerId)
            val bKey = normKey(batter.number, batter.name)
            allGames.forEach { g ->
                (g.away.roster + g.home.roster + g.away.lineup + g.home.lineup).forEach { slot ->
                    if (slot.playerId == batter.playerId || normKey(slot.number, slot.name) == bKey) {
                        matchingBatterIds.add(slot.playerId)
                    }
                }
            }
        }

        val r1Ids = mutableSetOf<String>()
        if (runner1 != null && st.bases[2] == null) {
            r1Ids.add(runner1.playerId)
            val rKey = normKey(runner1.number, runner1.name)
            allGames.forEach { g ->
                (g.away.roster + g.home.roster + g.away.lineup + g.home.lineup).forEach { slot ->
                    if (slot.playerId == runner1.playerId || normKey(slot.number, slot.name) == rKey) {
                        r1Ids.add(slot.playerId)
                    }
                }
            }
        }

        allGames.forEach { g ->
            val gst = deriveGameState(g)
            listOf(gst.away, gst.home).forEach { side ->
                matchingBatterIds.forEach { pid ->
                    side.batterStats[pid]?.let { bs ->
                        batAb += bs.ab
                        batHits += bs.h
                        batXbh += bs.doubles + bs.triples + bs.hr
                        batK += bs.k
                    }
                }
                r1Ids.forEach { pid ->
                    side.batterStats[pid]?.let { bs ->
                        r1Sb += bs.sb
                        r1Cs += bs.cs
                    }
                }
            }
            if (matchingBatterIds.isNotEmpty()) {
                var prefix = emptyList<GameEvent>()
                g.events.forEach { ev ->
                    if (ev.type == "PITCH" && ev.call == "SWINGING_STRIKE") {
                        val snap = deriveGameState(g.copy(events = prefix))
                        if (snap.currentBatter?.playerId in matchingBatterIds) {
                            if (ev.pitchZone in setOf(1, 2, 3, 10)) highWhiffs++
                            if (ev.pitchZone in setOf(7, 8, 9, 11)) lowWhiffs++
                        }
                    }
                    prefix = prefix + ev
                }
            }
        }

        var batterCue = ""
        var isDanger = false
        if (batter != null && batAb >= 2) {
            val avgVal = batHits.toDouble() / batAb
            val spray = matchingBatterIds
                .map { collectBatterSprayTendency(it, allGames) }
                .maxByOrNull { it.points.size }
            val shadeShort = when {
                spray != null && spray.points.size >= 2 && spray.pullLeftPct >= 58 -> "${spray.pullLeftPct}% Left → Shade LF"
                spray != null && spray.points.size >= 2 && spray.rightPct >= 58 -> "${spray.rightPct}% Right → Shade RF"
                spray != null && spray.points.size >= 2 && spray.centerPct >= 52 -> "${spray.centerPct}% Middle → Pinch CF"
                else -> ""
            }
            isDanger = avgVal >= 0.450 || batXbh >= 2
            val prefixTag = if (isDanger) "DANGER BATTER" else "SCOUT"
            batterCue = buildString {
                append("$prefixTag: $batHits-$batAb (${fmtRate(batHits.toDouble(), batAb.toDouble())})")
                if (batXbh > 0) append(" • $batXbh XBH")
                if (shadeShort.isNotBlank()) append(" • $shadeShort")
            }
        }

        val pitchPlanCue = when {
            highWhiffs >= 2 && highWhiffs >= lowWhiffs -> "Pitch Plan: Chases High ($highWhiffs Whiffs) → Elevate 2-Strike"
            lowWhiffs >= 2 -> "Pitch Plan: Chases Low ($lowWhiffs Whiffs) → Bury Breaker"
            batAb >= 3 && batK >= 2 -> "Pitch Plan: $batK Ks in $batAb AB → Attack Zone Early"
            else -> ""
        }

        var stealCue = ""
        var highSteal = false
        if (runner1 != null && st.bases[2] == null && (r1Sb >= 2 || (r1Sb >= 1 && r1Cs == 0))) {
            highSteal = r1Sb >= 2
            stealCue = "1B #${runner1.number} ${runner1.name.substringAfterLast(' ')}: $r1Sb-for-${r1Sb + r1Cs} SB → Hold & Slide-Step"
        }

        return LiveOpponentScoutingCue(
            batterCue = batterCue,
            pitchPlanCue = pitchPlanCue,
            firstBaseStealCue = stealCue,
            isHighDangerBatter = isDanger,
            isHighStealThreat = highSteal,
        )
    }

    /**
     * Shifts any proposed practice/bullpen date off Chad's protected days
     * (Wednesdays Roundtable, Thursdays Scouts, Fridays Rest Day, Sundays Family Day).
     */
    fun nextOpenPracticeDate(fromIso: String = todayIso()): String = runCatching {
        val protectedDays = setOf(
            java.time.DayOfWeek.WEDNESDAY,
            java.time.DayOfWeek.THURSDAY,
            java.time.DayOfWeek.FRIDAY,
            java.time.DayOfWeek.SUNDAY,
        )
        var d = LocalDate.parse(fromIso)
        while (d.dayOfWeek in protectedDays) {
            d = d.plusDays(1)
        }
        d.toString()
    }.getOrDefault(fromIso)

    fun isProtectedScheduleDay(isoDate: String): String? = runCatching {
        when (LocalDate.parse(isoDate).dayOfWeek) {
            java.time.DayOfWeek.WEDNESDAY -> "Wednesday (Roundtable)"
            java.time.DayOfWeek.THURSDAY -> "Thursday (Scouts)"
            java.time.DayOfWeek.FRIDAY -> "Friday (Rest Day)"
            java.time.DayOfWeek.SUNDAY -> "Sunday (Family Day)"
            else -> null
        }
    }.getOrNull()

    /**
     * Simulates multi-game tournament pitching budgets chronologically across [scheduledEvents]
     * on top of real scored games, warning immediately if an assigned arm won't be eligible by first pitch!
     */
    fun projectWeekendArmPlan(
        scheduledEvents: List<ScheduledTeamEvent>,
        teams: List<TeamModel>,
        allGames: List<GameModel>,
        config: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
    ): List<WeekendArmPlanProjection> {
        val gameEvents = scheduledEvents
            .filter { it.kind == "game" && it.plannedPitcherId.isNotBlank() }
            .sortedWith(compareBy<ScheduledTeamEvent> { it.date }.thenBy { it.timeLabel })
        if (gameEvents.isEmpty()) return emptyList()

        // Seed eligibility map from real scored games
        val eligByPitcher = mutableMapOf<String, String>()
        buildPitcherRestBoard(allGames, config).forEach { row ->
            val cur = eligByPitcher[row.pitcherId]
            if (cur == null || row.eligibleDate > cur) {
                eligByPitcher[row.pitcherId] = row.eligibleDate
            }
        }

        val allPlayers = teams.flatMap { it.players }.associateBy { it.id }

        return gameEvents.map { ev ->
            val pl = allPlayers[ev.plannedPitcherId]
            val pName = pl?.let { "#${it.number} ${it.name}" } ?: "Assigned Pitcher"
            val pAge = pl?.age ?: 12
            val priorElig = eligByPitcher[ev.plannedPitcherId]
            val conflict = if (priorElig != null && ev.date < priorElig) {
                "Ineligible until $priorElig"
            } else ""

            val status = computePitchStatus(ev.plannedPitchBudget, pAge, config)
            val nextElig = calculateEligibleReturnDate(ev.date, status.restDays)
            eligByPitcher[ev.plannedPitcherId] = nextElig

            WeekendArmPlanProjection(
                eventId = ev.id,
                gameLabel = ev.title.ifBlank { "vs ${ev.opponentName}" },
                date = ev.date,
                pitcherId = ev.plannedPitcherId,
                pitcherName = pName,
                plannedPitches = ev.plannedPitchBudget,
                restDaysTriggered = status.restDays,
                nextEligibleDate = nextElig,
                conflictWarning = conflict,
            )
        }
    }

    // =========================================================================
    // v11.0.0: 6-INNING DEFENSIVE ROTATION OPTIMIZER, SAVANT 9-ZONE HEATMAPS,
    //          BEAT-WRITER SPORTS-PAGE RECAP & 3RD-BASE COACH WRIST TENDENCIES
    // =========================================================================

    private val INFIELD_SET = setOf("P", "C", "1B", "2B", "3B", "SS")

    /**
     * Generates a balanced 6-Inning (or [inningCount]-inning) defensive position matrix:
     * - Prevents back-to-back bench innings whenever roster size <= 2x field slots
     * - Balances total bench innings within <= 1 inning across all players
     * - Ensures every kid gets at least 1+ infield inning while respecting P/C spine safety
     * - Prevents Little League Catcher 4+ Innings -> Pitcher eligibility traps automatically
     */
    fun buildDefensiveRotationPlan(
        team: TeamModel,
        inningCount: Int = 6,
        fourOutfielders: Boolean = false,
        startingPitcherId: String? = null,
    ): DefensiveRotationPlan {
        val innings = inningCount.coerceIn(3, 9)
        val positions = if (fourOutfielders) {
            listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "LCF", "RCF", "RF")
        } else {
            listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF")
        }
        val players = team.players
        if (players.isEmpty()) {
            return DefensiveRotationPlan(
                teamName = team.name,
                shortName = team.shortName,
                inningCount = innings,
                positionsUsed = positions,
                rows = emptyList(),
                complianceAlerts = listOf("Add players to ${team.name} to generate a defensive rotation."),
                isRuleCompliant = false,
            )
        }

        val n = players.size
        val fieldCount = positions.size.coerceAtMost(n)
        val benchPerInning = (n - fieldCount).coerceAtLeast(0)

        // Track assignments: matrix[playerIdx][innIdx]
        val matrix = Array(n) { Array(innings) { "BN" } }
        val benchCounts = IntArray(n)
        val infieldCounts = IntArray(n)
        val catchCounts = IntArray(n)
        val pitchedAny = BooleanArray(n)

        // Eligible pitcher pool (starter first, then primary/secondary P or two-way, fallback to SS/CF)
        val pitcherPool = buildList {
            val spIdx = players.indexOfFirst { it.id == startingPitcherId }
            if (spIdx >= 0) add(spIdx)
            players.indices.forEach { idx ->
                val p = players[idx]
                if (idx !in this && (p.primaryPos == "P" || p.secondaryPos.contains("P") || p.isTwoWay)) {
                    add(idx)
                }
            }
            if (isEmpty()) add(0)
        }

        // Eligible catcher pool (distinct from primary pitchers when possible to avoid P<->C traps!)
        val catcherPool = buildList {
            players.indices.forEach { idx ->
                val p = players[idx]
                if (p.primaryPos == "C" || p.secondaryPos.contains("C")) add(idx)
            }
            players.indices.forEach { idx ->
                if (idx !in this && idx !in pitcherPool.take(2)) add(idx)
            }
            if (isEmpty()) add(players.lastIndex)
        }

        for (inn in 0 until innings) {
            // 1. Choose bench players for this inning: prioritize fewest bench innings & did NOT sit last inning!
            val sittingThisInning = mutableSetOf<Int>()
            if (benchPerInning > 0) {
                val benchCandidates = players.indices.sortedWith(
                    compareBy<Int> { idx ->
                        val satPrev = inn > 0 && matrix[idx][inn - 1] == "BN"
                        if (satPrev) 1 else 0
                    }
                        .thenBy { idx -> benchCounts[idx] }
                        .thenByDescending { idx -> idx } // Bottom of lineup sits slightly earlier on tie
                )
                // Keep scheduled pitcher active
                val plannedP = pitcherPool[(inn / 2) % pitcherPool.size]
                for (cand in benchCandidates) {
                    if (sittingThisInning.size >= benchPerInning) break
                    if (cand == plannedP && n > 1) continue
                    sittingThisInning.add(cand)
                }
                while (sittingThisInning.size < benchPerInning) {
                    val extra = players.indices.firstOrNull { it !in sittingThisInning } ?: break
                    sittingThisInning.add(extra)
                }
            }

            sittingThisInning.forEach { idx ->
                matrix[idx][inn] = "BN"
                benchCounts[idx]++
            }

            val active = players.indices.filter { it !in sittingThisInning }.toMutableList()
            val remainingPos = positions.take(active.size).toMutableList()

            fun assignPlayerToPos(pIdx: Int, pos: String) {
                matrix[pIdx][inn] = pos
                active.remove(pIdx)
                remainingPos.remove(pos)
                if (pos in INFIELD_SET) infieldCounts[pIdx]++
                if (pos == "C") catchCounts[pIdx]++
                if (pos == "P") pitchedAny[pIdx] = true
            }

            // 2. Assign Pitcher (2-inning stints, avoiding anyone with >= 3 innings caught!)
            if ("P" in remainingPos && active.isNotEmpty()) {
                val preferredP = pitcherPool[(inn / 2) % pitcherPool.size]
                val pChoice = when {
                    preferredP in active && catchCounts[preferredP] < 3 -> preferredP
                    else -> active.firstOrNull { it in pitcherPool && catchCounts[it] < 3 }
                        ?: active.firstOrNull { catchCounts[it] < 3 }
                        ?: active.first()
                }
                assignPlayerToPos(pChoice, "P")
            }

            // 3. Assign Catcher (cap at max 3 innings per catcher when possible so everyone stays pitching-eligible!)
            if ("C" in remainingPos && active.isNotEmpty()) {
                val cChoice = active
                    .sortedWith(
                        compareBy<Int> { if (pitchedAny[it]) 1 else 0 }
                            .thenBy { if (catchCounts[it] >= 3) 1 else 0 }
                            .thenBy { val idx = catcherPool.indexOf(it); if (idx >= 0) idx else 99 }
                    )
                    .first()
                assignPlayerToPos(cChoice, "C")
            }

            // 4. Fill remaining Infield spots, prioritizing players who haven't had an infield inning yet!
            val remInfield = remainingPos.filter { it in INFIELD_SET }.toList()
            for (ifPos in remInfield) {
                if (active.isEmpty()) break
                val bestIf = active.maxByOrNull { idx ->
                    val pl = players[idx]
                    val needInfieldBoost = if (infieldCounts[idx] == 0) 25 else if (infieldCounts[idx] == 1 && inn >= 3) 10 else 0
                    val posFit = when {
                        pl.primaryPos == ifPos -> 12
                        pl.secondaryPos.contains(ifPos) -> 8
                        pl.primaryPos in INFIELD_SET -> 4
                        else -> 1
                    }
                    val varietyBonus = if (inn > 0 && matrix[idx][inn - 1] != ifPos) 3 else 0
                    needInfieldBoost + posFit + varietyBonus - infieldCounts[idx] * 2
                } ?: active.first()
                assignPlayerToPos(bestIf, ifPos)
            }

            // 5. Fill remaining Outfield spots
            val remOutfield = remainingPos.toList()
            for (ofPos in remOutfield) {
                if (active.isEmpty()) break
                val bestOf = active.maxByOrNull { idx ->
                    val pl = players[idx]
                    val fit = when {
                        pl.primaryPos == ofPos -> 10
                        pl.secondaryPos.contains(ofPos) -> 7
                        else -> 2
                    }
                    val variety = if (inn > 0 && matrix[idx][inn - 1] != ofPos) 3 else 0
                    fit + variety
                } ?: active.first()
                assignPlayerToPos(bestOf, ofPos)
            }
        }

        val rows = players.mapIndexed { idx, p ->
            val innList = matrix[idx].toList()
            RotationPlayerRow(
                playerId = p.id,
                number = p.number,
                name = p.name,
                primaryPos = p.primaryPos.ifBlank { "UTIL" },
                innings = innList,
                benchInnings = innList.count { it == "BN" },
                infieldInnings = innList.count { it in INFIELD_SET },
            )
        }
        return auditDefensiveRotationRows(
            teamName = team.name,
            shortName = team.shortName,
            inningCount = innings,
            positionsUsed = positions,
            rows = rows,
        )
    }

    /**
     * Swaps two players' defensive assignments in [inningIdx] (0-based) and re-runs full rule compliance audit.
     */
    fun swapRotationInningAssignment(
        plan: DefensiveRotationPlan,
        inningIdx: Int,
        playerAId: String,
        playerBId: String,
    ): DefensiveRotationPlan {
        if (inningIdx !in 0 until plan.inningCount || playerAId == playerBId) return plan
        val rowA = plan.rows.find { it.playerId == playerAId } ?: return plan
        val rowB = plan.rows.find { it.playerId == playerBId } ?: return plan
        val posA = rowA.innings[inningIdx]
        val posB = rowB.innings[inningIdx]

        val updatedRows = plan.rows.map { r ->
            when (r.playerId) {
                playerAId -> {
                    val next = r.innings.toMutableList().also { it[inningIdx] = posB }
                    r.copy(
                        innings = next,
                        benchInnings = next.count { it == "BN" },
                        infieldInnings = next.count { it in INFIELD_SET },
                    )
                }
                playerBId -> {
                    val next = r.innings.toMutableList().also { it[inningIdx] = posA }
                    r.copy(
                        innings = next,
                        benchInnings = next.count { it == "BN" },
                        infieldInnings = next.count { it in INFIELD_SET },
                    )
                }
                else -> r
            }
        }
        return auditDefensiveRotationRows(
            teamName = plan.teamName,
            shortName = plan.shortName,
            inningCount = plan.inningCount,
            positionsUsed = plan.positionsUsed,
            rows = updatedRows,
        )
    }

    fun auditDefensiveRotationRows(
        teamName: String,
        shortName: String,
        inningCount: Int,
        positionsUsed: List<String>,
        rows: List<RotationPlayerRow>,
    ): DefensiveRotationPlan {
        val alerts = mutableListOf<String>()

        // 1. Check duplicate field positions in any inning
        for (inn in 0 until inningCount) {
            val assigned = rows.map { it.innings.getOrElse(inn) { "BN" } }.filter { it != "BN" }
            val dupes = assigned.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
            if (dupes.isNotEmpty()) {
                alerts.add("Inning ${inn + 1}: Duplicate position (${dupes.joinToString(", ")}).")
            }
        }

        // 2. Check player-level rules: back-to-back bench, 0 infield innings, and P <-> C eligibility traps!
        rows.forEach { r ->
            for (inn in 1 until r.innings.size) {
                if (r.innings[inn - 1] == "BN" && r.innings[inn] == "BN") {
                    alerts.add("#${r.number} ${r.name} sits back-to-back in Innings $inn & ${inn + 1}.")
                    break
                }
            }
            if (inningCount >= 4 && r.infieldInnings == 0 && rows.size <= 14) {
                alerts.add("#${r.number} ${r.name} has 0 infield innings scheduled.")
            }
            val caughtInns = r.innings.count { it == "C" }
            val pitchedInns = r.innings.count { it == "P" }
            if (caughtInns >= 4 && pitchedInns >= 1) {
                alerts.add("Eligibility Trap: #${r.number} ${r.name} catches $caughtInns inn AND pitches (LL 4-inn catcher rule).")
            } else if (caughtInns >= 1 && pitchedInns >= 2) {
                alerts.add("Arm Watch: #${r.number} ${r.name} both pitches ($pitchedInns inn) & catches ($caughtInns inn) — watch 41-pitch LL catcher threshold.")
            }
        }

        // 3. Bench spread fairness check
        if (rows.isNotEmpty()) {
            val maxBn = rows.maxOf { it.benchInnings }
            val minBn = rows.minOf { it.benchInnings }
            if (maxBn - minBn >= 2) {
                alerts.add("Bench spread is uneven ($minBn to $maxBn bench innings across roster).")
            }
        }

        val hardViolation = alerts.any {
            it.startsWith("Inning ") || it.startsWith("Eligibility Trap") || it.contains("back-to-back")
        }

        return DefensiveRotationPlan(
            teamName = teamName,
            shortName = shortName,
            inningCount = inningCount,
            positionsUsed = positionsUsed,
            rows = rows,
            complianceAlerts = alerts,
            isRuleCompliant = !hardViolation,
        )
    }

    /**
     * v11.0.0: Baseball Savant–Style 9-Zone (`1..9`) + 4-Shadow (`11..14`) Hot/Cold Heatmap for any Youth/HS/Pro Player.
     */
    fun buildYouthPlayerZoneHeatmap(
        player: PlayerModel,
        team: TeamModel,
        allGames: List<GameModel>,
        mode: String = "auto", // "auto" | "batting" | "pitching"
    ): SavantZoneHeatmap {
        val usePitching = when (mode) {
            "pitching" -> true
            "batting" -> false
            else -> player.primaryPos == "P" && !player.isTwoWay
        }

        val zoneAttempts = IntArray(15)
        val zoneSuccess = IntArray(15)
        var trackedCount = 0

        allGames.filter { it.away.teamId == team.id || it.home.teamId == team.id }.forEach { g ->
            // Replay quick pass tracking active batter & pitcher per event
            var runningEvents = mutableListOf<GameEvent>()
            g.events.forEach { ev ->
                val snap = deriveGameState(g.copy(events = runningEvents.toList()))
                val curBatterId = snap.currentBatter?.playerId.orEmpty()
                val curPitcherId = snap.currentPitcher?.playerId.orEmpty()

                val rawZ = ev.pitchZone
                val mappedZ = when (rawZ) {
                    in 1..9 -> rawZ
                    10 -> 11
                    11 -> 12
                    12 -> 13
                    13 -> 14
                    else -> 0
                }

                if (usePitching && curPitcherId == player.id && mappedZ > 0) {
                    if (ev.type == "PITCH") {
                        zoneAttempts[mappedZ]++
                        if (ev.call != "BALL") zoneSuccess[mappedZ]++
                        trackedCount++
                    } else if (ev.type == "PLAY") {
                        zoneAttempts[mappedZ]++
                        if (ev.batterOut || ev.code in setOf("K", "KC", "D3K")) zoneSuccess[mappedZ]++
                        trackedCount++
                    }
                } else if (!usePitching && curBatterId == player.id) {
                    val zForPlay = if (mappedZ > 0) mappedZ else when {
                        ev.type == "PLAY" && ev.sprayX != null -> {
                            val sx = ev.sprayX
                            if (sx < 0.38f) 4 else if (sx > 0.62f) 6 else 5
                        }
                        else -> 0
                    }
                    if (zForPlay > 0) {
                        if (ev.type == "PLAY" && ev.code !in setOf("BB", "IBB", "HBP", "CI")) {
                            zoneAttempts[zForPlay]++
                            if (ev.code in setOf("1B", "2B", "3B", "HR")) zoneSuccess[zForPlay]++
                            trackedCount++
                        } else if (ev.type == "PITCH" && ev.call in setOf("SWINGING_STRIKE", "FOUL")) {
                            zoneAttempts[zForPlay]++
                            if (ev.call == "FOUL") zoneSuccess[zForPlay]++
                            trackedCount++
                        }
                    }
                }
                runningEvents.add(ev)
            }
        }

        return if (usePitching) {
            val core = (1..9).map { z ->
                val tot = zoneAttempts[z]
                if (tot > 0) {
                    val pct = ((zoneSuccess[z].toFloat() / tot.toFloat()) * 100f).roundToInt()
                    val heat = ((pct - 35f) / 48f).coerceIn(0.08f, 0.96f)
                    SavantZoneCell(z, heat, "$pct%", tot)
                } else {
                    SavantZoneCell(z, 0.50f, "—", 0)
                }
            }
            val shadow = listOf(11, 12, 13, 14).map { z ->
                val tot = zoneAttempts[z]
                if (tot > 0) {
                    val pct = ((zoneSuccess[z].toFloat() / tot.toFloat()) * 100f).roundToInt()
                    val heat = ((pct - 20f) / 46f).coerceIn(0.06f, 0.92f)
                    SavantZoneCell(z, heat, "$pct%", tot)
                } else {
                    SavantZoneCell(z, 0.50f, "—", 0)
                }
            }
            SavantZoneHeatmap(
                title = "9-Zone + Shadow Pitch Command Map",
                subtitle = if (trackedCount > 0) "$trackedCount real tracked zone pitches • Strike & out %"
                else "0 tracked zone pitches yet — tap Strike-Zone locations while scoring to record",
                metricLabel = "COMMAND %",
                coreZones = core,
                shadowZones = shadow,
            )
        } else {
            val core = (1..9).map { z ->
                val tot = zoneAttempts[z]
                if (tot > 0) {
                    val avgVal = (zoneSuccess[z].toDouble() / tot.toDouble()).coerceIn(0.0, 1.0)
                    val heat = ((avgVal - 0.160) / 0.260).toFloat().coerceIn(0.06f, 0.97f)
                    val fmt = if (avgVal >= 1.0) "1.000" else String.format(Locale.US, ".%03d", (avgVal * 1000).roundToInt())
                    SavantZoneCell(z, heat, fmt, tot)
                } else {
                    SavantZoneCell(z, 0.50f, "—", 0)
                }
            }
            val shadow = listOf(11, 12, 13, 14).map { z ->
                val tot = zoneAttempts[z]
                if (tot > 0) {
                    val avgVal = (zoneSuccess[z].toDouble() / tot.toDouble()).coerceIn(0.0, 1.0)
                    val heat = ((avgVal - 0.140) / 0.240).toFloat().coerceIn(0.05f, 0.82f)
                    val fmt = if (avgVal >= 1.0) "1.000" else String.format(Locale.US, ".%03d", (avgVal * 1000).roundToInt())
                    SavantZoneCell(z, heat, fmt, tot)
                } else {
                    SavantZoneCell(z, 0.50f, "—", 0)
                }
            }
            SavantZoneHeatmap(
                title = "9-Zone + Shadow Hot/Cold Hitting Map",
                subtitle = if (trackedCount > 0) "$trackedCount real tracked zone swings • Hit rate"
                else "0 tracked zone swings yet — tap Strike-Zone locations while scoring to record",
                metricLabel = "ZONE AVG",
                coreZones = core,
                shadowZones = shadow,
            )
        }
    }

    /**
     * v11.0.0: Instant Sports-Page Beat-Writer Game Recap Story Generator.
     */
    fun buildBeatWriterGameRecap(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
    ): BeatWriterGameRecap {
        val awayWon = st.away.runs > st.home.runs
        val homeWon = st.home.runs > st.away.runs
        val isTie = st.away.runs == st.home.runs

        val winner = when {
            awayWon -> st.away
            homeWon -> st.home
            else -> st.home
        }
        val loser = if (winner === st.away) st.home else st.away
        val margin = kotlin.math.abs(st.away.runs - st.home.runs)

        val headline = when {
            isTie -> "${st.away.name} and ${st.home.name} Battle to ${st.away.runs}-${st.home.runs} Draw"
            margin == 1 && !awayWon && st.isOver -> "${winner.name} Walks Off ${loser.name}, ${winner.runs}-${loser.runs}, in Nail-Biter"
            margin == 1 -> "${winner.name} Holds Off ${loser.name}, ${winner.runs}-${loser.runs}, in One-Run Thriller"
            margin >= 8 -> "${winner.name} Offense Erupts in ${winner.runs}-${loser.runs} Statement Win Over ${loser.name}"
            loser.runs == 0 -> "${winner.name} Pitching Blanks ${loser.name}, ${winner.runs}-0"
            else -> "${winner.name} Tops ${loser.name}, ${winner.runs}-${loser.runs}, Behind Timely Hitting"
        }

        val statusTag = if (st.isOver) st.endReason.ifBlank { "Final" } else "${if (st.half == "top") "Top" else "Bottom"} ${st.inning}"
        val subheadline = "${st.away.shortName} (${st.away.runs} R, ${st.away.hits} H, ${st.away.errors} E)  •  ${st.home.shortName} (${st.home.runs} R, ${st.home.hits} H, ${st.home.errors} E)  •  $statusTag"
        val dateline = buildList {
            if (game.location.isNotBlank()) add(game.location.uppercase())
            add(game.date)
            if (game.rules.weatherSummary.isNotBlank()) add(game.rules.weatherSummary)
        }.joinToString(" — ")

        // Top offensive standouts
        val allBatters = (st.away.batterStats.values.map { st.away.name to it } +
            st.home.batterStats.values.map { st.home.name to it })
            .filter { (_, b) -> b.pa > 0 }
            .sortedByDescending { (_, b) -> b.hr * 10 + b.triples * 7 + b.doubles * 5 + b.h * 4 + b.rbi * 4 + b.r * 2 + b.qab }

        val mvpPair = allBatters.firstOrNull()
        val secondStar = allBatters.getOrNull(1)

        // Turning point play (last extra-base hit, HR, or multi-run scoring play)
        val clutchPlay = st.playLog.lastOrNull {
            it.playCode in setOf("HR", "3B", "2B") || it.summary.contains("scores", ignoreCase = true)
        } ?: st.playLog.lastOrNull()
        val turningPoint = clutchPlay?.let {
            "${if (it.half == "top") "Top" else "Bottom"} ${it.inning}: ${it.summary}"
        } ?: "Clean defensive execution and strike-zone discipline anchored the game from first pitch."

        // Pitching summary
        val winPitcher = winner.pitcherOrder.mapNotNull { winner.pitcherStats[it] }
            .maxByOrNull { it.outsRecorded * 3 + it.k * 2 }
        val losePitcher = loser.pitcherOrder.mapNotNull { loser.pitcherStats[it] }
            .maxByOrNull { it.outsRecorded }

        val pitchingLine = buildString {
            if (winPitcher != null && (winPitcher.outsRecorded > 0 || winPitcher.pitches > 0)) {
                val strikePct = if (winPitcher.pitches > 0) (winPitcher.strikes * 100) / winPitcher.pitches else 0
                append("${winner.shortName} P #${winPitcher.number} ${winPitcher.name}: ${formatIp(winPitcher.outsRecorded)} IP, ${winPitcher.h} H, ${winPitcher.er} ER, ${winPitcher.k} K (${winPitcher.pitches} P, $strikePct% strikes)")
                if (winPitcher.maxVelocityMph > 0) append(", topping ${winPitcher.maxVelocityMph} MPH")
            }
            if (losePitcher != null && (losePitcher.outsRecorded > 0 || losePitcher.pitches > 0)) {
                if (isNotEmpty()) append("  |  ")
                append("${loser.shortName} P #${losePitcher.number} ${losePitcher.name}: ${formatIp(losePitcher.outsRecorded)} IP, ${losePitcher.k} K")
            }
        }.ifBlank { "Pitching staffs battled through ${st.inning} innings." }

        val p1 = buildString {
            if (isTie) {
                append("${st.away.name} and ${st.home.name} matched each other pitch for pitch at ${game.location.ifBlank { "the ballpark" }}, finishing deadlocked at ${st.away.runs}-${st.home.runs} while combining for ${st.away.hits + st.home.hits} hits.")
            } else {
                append("${winner.name} set the tone at ${game.location.ifBlank { "the diamond" }}, collecting ${winner.hits} hits and capitalizing in key spots to secure a ${winner.runs}-${loser.runs} victory over ${loser.name}.")
            }
            if (mvpPair != null && (mvpPair.second.h > 0 || mvpPair.second.rbi > 0)) {
                val (tmName, b) = mvpPair
                append(" #${b.number} ${b.name} paced $tmName at the plate, going ${b.h}-for-${b.ab}")
                if (b.hr > 0) append(" with ${b.hr} home ${if (b.hr == 1) "run" else "runs"}")
                else if (b.doubles + b.triples > 0) append(" with ${b.doubles + b.triples} extra-base ${if (b.doubles + b.triples == 1) "hit" else "hits"}")
                if (b.rbi > 0) append(" and driving in ${b.rbi}")
                append(".")
            }
        }

        val p2 = buildString {
            append("The decisive momentum swing came when ")
            append(turningPoint.replaceFirstChar { it.lowercase(Locale.US) })
            if (!endsWith(".")) append(".")
            if (secondStar != null && (secondStar.second.h > 0 || secondStar.second.qab > 0)) {
                val (tm2, b2) = secondStar
                append(" #${b2.number} ${b2.name} ($tm2) added ${b2.h}-for-${b2.ab} production")
                if (b2.sb > 0) append(" plus ${b2.sb} stolen ${if (b2.sb == 1) "base" else "bases"}")
                if (b2.qab > 0) append(" with ${b2.qab} quality at-bats")
                append(".")
            }
        }

        val p3 = if (winPitcher != null && winPitcher.outsRecorded > 0) {
            "On the mound, #${winPitcher.number} ${winPitcher.name} anchored ${winner.name} across ${formatIp(winPitcher.outsRecorded)} innings, punching out ${winPitcher.k} while throwing ${winPitcher.strikes} strikes on ${winPitcher.pitches} total pitches."
        } else {
            "Both dugouts worked deep counts and stayed sharp defensively down the stretch."
        }

        val stars = allBatters.take(3).map { (tm, b) ->
            val extras = buildList {
                add("${b.h}-${b.ab}")
                if (b.hr > 0) add("${b.hr} HR")
                if (b.doubles > 0) add("${b.doubles} 2B")
                if (b.rbi > 0) add("${b.rbi} RBI")
                if (b.r > 0) add("${b.r} R")
                if (b.sb > 0) add("${b.sb} SB")
            }.joinToString(", ")
            "#${b.number} ${b.name} (${tm.take(12)}): $extras"
        }

        return BeatWriterGameRecap(
            headline = headline,
            subheadline = subheadline,
            dateline = dateline,
            paragraphs = listOf(p1, p2, p3),
            turningPoint = turningPoint,
            pitchingDecisionLine = pitchingLine,
            topStars = stars,
        )
    }

    /**
     * v11.0.0: Compact 3rd-Base / Dugout Coach Wrist Tendency Cue for Pixel Watch 4.
     */
    fun computeBatterWristTendencyCue(
        st: DerivedGameState?,
        allGames: List<GameModel>,
    ): Pair<String, String> {
        val batter = st?.currentBatter ?: return "Ready on Deck" to "Standard Depth • Attack Strike 1"
        val spray = collectBatterSprayTendency(batter.playerId, allGames)
        val scouting = computeLiveOpponentScoutingCue(st, allGames)

        val tendencyLine = when {
            scouting.batterCue.isNotBlank() -> scouting.batterCue
            spray.points.isNotEmpty() -> "LF ${spray.pullLeftPct}% • CF ${spray.centerPct}% • RF ${spray.rightPct}%"
            else -> "Bats ${batter.bats} • Pos ${batter.startPos.ifBlank { batter.primaryPos.ifBlank { "Hitter" } }}"
        }
        val defenseCue = buildString {
            if (scouting.pitchPlanCue.isNotBlank()) {
                append(scouting.pitchPlanCue)
            } else if (spray.shadeAdvice.isNotBlank() && spray.points.isNotEmpty()) {
                append(spray.shadeAdvice)
            } else if (batter.bats == "L") {
                append("Shade OF Right-Center • Watch 1B Pull Line")
            } else {
                append("Standard Depth • Work Outer Half Early")
            }
            if (scouting.firstBaseStealCue.isNotBlank()) {
                append(" • 🚨 ${scouting.firstBaseStealCue}")
            }
        }
        return tendencyLine to defenseCue
    }

    // =========================================================================
    // v12.0.0: 100% REAL-DATA OPPONENT POSITIONING & COUNT-LEVERAGE ANALYTICS
    // =========================================================================

    fun buildOpponentPositioningRows(
        opponent: TeamModel,
        allGames: List<GameModel>,
    ): List<OpponentPositioningRow> {
        fun normKey(num: String, nm: String) = "${num.trim()}|${nm.trim().lowercase(Locale.US)}"

        return opponent.players.map { pl ->
            val targetKey = normKey(pl.number, pl.name)
            val matchingIds = mutableSetOf(pl.id)

            allGames.forEach { g ->
                (g.away.roster + g.away.lineup + g.home.roster + g.home.lineup).forEach { sl ->
                    if (sl.playerId == pl.id || normKey(sl.number, sl.name) == targetKey) {
                        matchingIds.add(sl.playerId)
                    }
                }
            }

            var pa = 0
            var ab = 0
            var hits = 0
            var k = 0
            var bb = 0
            var sb = 0
            var cs = 0
            var leftBip = 0
            var centerBip = 0
            var rightBip = 0

            allGames.forEach { g ->
                val st = deriveGameState(g)
                listOf(st.away, st.home).forEach { side ->
                    matchingIds.forEach { pid ->
                        side.batterStats[pid]?.let { bs ->
                            pa += bs.pa
                            ab += bs.ab
                            hits += bs.h
                            k += bs.k
                            bb += bs.bb
                            sb += bs.sb
                            cs += bs.cs
                        }
                    }
                }
                st.playLog.forEach { entry ->
                    if (entry.batterPlayerId in matchingIds && entry.sprayX != null) {
                        when {
                            entry.sprayX < 0.38f -> leftBip++
                            entry.sprayX > 0.62f -> rightBip++
                            else -> centerBip++
                        }
                    }
                }
            }

            val bip = leftBip + centerBip + rightBip
            val note = when {
                pa == 0 && bip == 0 -> "No prior at-bats recorded"
                bip == 0 -> "$pa real PA recorded (no spray location logged)"
                bip >= 2 && leftBip * 100 / bip >= 55 -> "Shade LF / 3B Line ($leftBip/$bip BIP Left)"
                bip >= 2 && rightBip * 100 / bip >= 55 -> "Shade RF / 1B Line ($rightBip/$bip BIP Right)"
                bip >= 2 && centerBip * 100 / bip >= 52 -> "Pinch Up Middle ($centerBip/$bip BIP Center)"
                else -> "Balanced spray ($leftBip L / $centerBip C / $rightBip R) — standard depth"
            }.let { base ->
                if (sb >= 2) "$base • Steal Threat ($sb-${sb + cs} SB)" else base
            }

            OpponentPositioningRow(
                playerId = pl.id,
                number = pl.number,
                name = pl.name,
                bats = pl.bats,
                pa = pa,
                ab = ab,
                hits = hits,
                k = k,
                bb = bb,
                sb = sb,
                cs = cs,
                bipCount = bip,
                leftCount = leftBip,
                centerCount = centerBip,
                rightCount = rightBip,
                positioningNote = note,
            )
        }
    }

    /**
     * Computes 100% real pitch-by-pitch Count-Leverage & Pitch-Mix breakdown for [pitchingSideKey] ("away" | "home").
     * Zero estimated numbers — buckets with 0 recorded pitches render "—" cleanly.
     */
    fun buildCountLeverageReport(
        game: GameModel,
        pitchingSideKey: String,
    ): CountLeverageReport {
        class BucketAcc(
            val label: String,
            var pitches: Int = 0,
            var strikes: Int = 0,
            var abDone: Int = 0,
            var hits: Int = 0,
        )

        class MixAcc(
            var thrown: Int = 0,
            var strikes: Int = 0,
            var whiffs: Int = 0,
            var maxMph: Int = 0,
        )

        val bFirst = BucketAcc("First Pitch (0-0)")
        val bPitcherAhead = BucketAcc("Pitcher Ahead (0-1, 0-2, 1-2)")
        val bHitterAhead = BucketAcc("Hitter Ahead (1-0, 2-0, 2-1, 3-1)")
        val bTwoStrike = BucketAcc("2-Strike Putaway (0-2, 1-2, 2-2, 3-2)")
        val bFull = BucketAcc("Full Count (3-2)")

        val mixMap = linkedMapOf<String, MixAcc>()
        var totalTracked = 0
        var fps = 0
        var fpsOpp = 0

        val running = mutableListOf<GameEvent>()
        game.events.forEach { ev ->
            val snap = deriveGameState(game.copy(events = running.toList()))
            val defenseSide = if (snap.half == "top") "home" else "away"

            if (defenseSide == pitchingSideKey) {
                val b = snap.balls
                val s = snap.strikes
                val matchingBuckets = buildList {
                    if (b == 0 && s == 0) add(bFirst)
                    if ((b == 0 && s >= 1) || (b == 1 && s == 2)) add(bPitcherAhead)
                    if ((b >= 1 && s == 0) || (b == 2 && s == 1) || (b == 3 && s == 1)) add(bHitterAhead)
                    if (s == 2) add(bTwoStrike)
                    if (b == 3 && s == 2) add(bFull)
                }

                if (ev.type == "PITCH") {
                    totalTracked++
                    val isStr = ev.call != "BALL"
                    if (b == 0 && s == 0) {
                        fpsOpp++
                        if (isStr) fps++
                    }
                    matchingBuckets.forEach { acc ->
                        acc.pitches++
                        if (isStr) acc.strikes++
                    }
                    val pType = ev.pitchType.ifBlank { "UNSPECIFIED" }
                    val mAcc = mixMap.getOrPut(pType) { MixAcc() }
                    mAcc.thrown++
                    if (isStr) mAcc.strikes++
                    if (ev.call == "SWINGING_STRIKE") mAcc.whiffs++
                    if (ev.velocityMph > mAcc.maxMph) mAcc.maxMph = ev.velocityMph
                } else if (ev.type == "PLAY" && !ev.fromQuickMode) {
                    val isHit = ev.code in setOf("1B", "2B", "3B", "HR")
                    val isWalkOrSac = ev.code in setOf("BB", "IBB", "HBP", "SAC", "SF", "CI")
                    totalTracked++
                    if (b == 0 && s == 0) {
                        fpsOpp++
                        if (ev.code !in setOf("BB", "IBB", "HBP")) fps++
                    }
                    matchingBuckets.forEach { acc ->
                        acc.pitches++
                        if (ev.code != "BB" && ev.code != "HBP") acc.strikes++
                        if (!isWalkOrSac) {
                            acc.abDone++
                            if (isHit) acc.hits++
                        }
                    }
                    if (ev.pitchType.isNotBlank()) {
                        val mAcc = mixMap.getOrPut(ev.pitchType) { MixAcc() }
                        mAcc.thrown++
                        if (ev.code != "BB" && ev.code != "HBP") mAcc.strikes++
                        if (ev.code == "K" || ev.code == "D3K") mAcc.whiffs++
                        if (ev.velocityMph > mAcc.maxMph) mAcc.maxMph = ev.velocityMph
                    }
                }
            }
            running.add(ev)
        }

        val bucketRows = listOf(bFirst, bPitcherAhead, bHitterAhead, bTwoStrike, bFull).map { acc ->
            CountLeverageBucket(
                label = acc.label,
                pitchesTracked = acc.pitches,
                strikesTracked = acc.strikes,
                strikePctText = if (acc.pitches > 0) "${(acc.strikes * 100) / acc.pitches}%" else "—",
                ballsInPlayOrPa = acc.abDone,
                hitsAllowed = acc.hits,
                battingAvgAgainstText = if (acc.abDone > 0) fmtRate(acc.hits.toDouble(), acc.abDone.toDouble()) else "—",
            )
        }

        val mixRows = mixMap.entries
            .sortedByDescending { it.value.thrown }
            .map { (pt, m) ->
                PitchMixEffectivenessRow(
                    pitchType = pt,
                    totalThrown = m.thrown,
                    strikes = m.strikes,
                    whiffs = m.whiffs,
                    strikePctText = if (m.thrown > 0) "${(m.strikes * 100) / m.thrown}%" else "—",
                    peakMph = m.maxMph,
                )
            }

        return CountLeverageReport(
            totalTrackedPitches = totalTracked,
            firstPitchStrikes = fps,
            firstPitchOpportunities = fpsOpp,
            buckets = bucketRows,
            pitchMixRows = mixRows,
        )
    }

    /**
     * v13.0.0: 100% Real-Data Single-Game Catcher Defensive Command Scorecard.
     * Tracks actual innings caught, SB allowed, Caught Stealing (CS & CS%), Passed Balls (PB),
     * Wild Pitches on watch (WP), Shadow/Corner Called-Strike Framing, and real pitcher battery pairings.
     * Zero synthetic or estimated numbers — untracked ratios render "—".
     */
    fun buildGameCatcherScorecard(
        game: GameModel,
        teams: List<TeamModel> = emptyList(),
    ): List<GameCatcherScorecardRow> {
        class GameCatcherAcc(
            val sideKey: String,
            val playerId: String,
            var innings: Int = 0,
            var sbAllowed: Int = 0,
            var csRecorded: Int = 0,
            var pbCount: Int = 0,
            var wpCount: Int = 0,
            var shadowStrikes: Int = 0,
            var shadowOpps: Int = 0,
            val pitchers: LinkedHashSet<String> = linkedSetOf(),
        )

        val finalState = deriveGameState(game)
        val accMap = linkedMapOf<String, GameCatcherAcc>()

        fun ensureAcc(sideKey: String, pid: String): GameCatcherAcc =
            accMap.getOrPut("$sideKey:$pid") { GameCatcherAcc(sideKey, pid) }

        listOf("away" to finalState.away, "home" to finalState.home).forEach { (sKey, side) ->
            side.defense["C"]?.takeIf { it.isNotBlank() }?.let { startCid ->
                val acc = ensureAcc(sKey, startCid)
                side.defense["P"]?.takeIf { it.isNotBlank() }?.let { pid ->
                    side.findPlayer(pid)?.name?.let { pName -> acc.pitchers.add(pName.substringAfterLast(' ')) }
                }
            }
            side.fairPlay.forEach { (pid, fp) ->
                val cInn = fp.positions["C"] ?: 0
                if (cInn > 0) {
                    ensureAcc(sKey, pid).innings = cInn
                }
            }
        }

        val running = mutableListOf<GameEvent>()
        game.events.forEach { ev ->
            val snap = deriveGameState(game.copy(events = running.toList()))
            val defSideKey = snap.defenseKey
            val defSide = snap.defense
            val cid = defSide.defense["C"]
            if (!cid.isNullOrBlank()) {
                val acc = ensureAcc(defSideKey, cid)
                snap.currentPitcher?.name?.takeIf { it.isNotBlank() }?.let { pName ->
                    acc.pitchers.add(pName.substringAfterLast(' '))
                }
                if (ev.type == "RUNNER_EVENT") {
                    when (ev.action) {
                        "SB" -> acc.sbAllowed += ev.runnerMoves.count { !it.out }.coerceAtLeast(1)
                        "CS" -> acc.csRecorded += ev.runnerMoves.count { it.out }.coerceAtLeast(1)
                        "PB" -> acc.pbCount += 1
                        "WP" -> acc.wpCount += 1
                    }
                } else if (ev.type == "PITCH") {
                    val isShadow = ev.pitchZone in setOf(1, 3, 7, 9, 10, 11, 12, 13)
                    val isTaken = ev.call == "BALL" || ev.call == "CALLED_STRIKE"
                    if (isShadow && isTaken) {
                        acc.shadowOpps += 1
                        if (ev.call == "CALLED_STRIKE") acc.shadowStrikes += 1
                    }
                }
            }
            running.add(ev)
        }

        return accMap.values.mapNotNull { acc ->
            val side = if (acc.sideKey == "away") finalState.away else finalState.home
            val slot = side.findPlayer(acc.playerId) ?: return@mapNotNull null
            val teamModel = teams.find { it.id == side.teamId }
                ?: teams.find { t -> t.players.any { it.id == acc.playerId } }
            val bestPop = teamModel?.players?.find { it.id == acc.playerId }?.bestPopTimeSec ?: 0.0
            val attempts = acc.sbAllowed + acc.csRecorded
            val csPct = if (attempts > 0) "${((acc.csRecorded * 100.0) / attempts).roundToInt()}%" else "—"
            val framePct = if (acc.shadowOpps > 0) "${((acc.shadowStrikes * 100.0) / acc.shadowOpps).roundToInt()}%" else "—"

            GameCatcherScorecardRow(
                sideKey = acc.sideKey,
                teamShort = side.shortName,
                teamId = side.teamId,
                playerId = acc.playerId,
                number = slot.number,
                name = slot.name,
                inningsCaught = acc.innings,
                sbAllowed = acc.sbAllowed,
                csRecorded = acc.csRecorded,
                csPctText = csPct,
                passedBalls = acc.pbCount,
                wildPitchesHandled = acc.wpCount,
                shadowCalledStrikes = acc.shadowStrikes,
                shadowOpportunities = acc.shadowOpps,
                framingPctText = framePct,
                batteryPartners = acc.pitchers.toList(),
                bestPopTimeSec = bestPop,
            )
        }
    }

    /**
     * v14.0.0: 100% Real-Data Career Batter vs. Pitcher Head-to-Head Matchup History.
     * Scans all real scored plate appearances across [allGames] where [batter] faced [pitcher].
     * Returns "H2H: First Career Meeting" when 0 prior plate appearances exist.
     */
    fun computeCareerHeadToHeadMatchup(
        batter: LineupSlot?,
        pitcher: LineupSlot?,
        allGames: List<GameModel>,
    ): BatterPitcherH2HSummary {
        if (batter == null || pitcher == null) {
            return BatterPitcherH2HSummary(0, 0, 0, 0, 0, 0, 0, "", "H2H: —")
        }
        var pa = 0
        var ab = 0
        var hits = 0
        var xbh = 0
        var hr = 0
        var bb = 0
        var k = 0
        var lastResult = ""

        val bNameNorm = batter.name.trim().lowercase()
        val pNameNorm = pitcher.name.trim().lowercase()

        allGames.forEach { g ->
            val running = mutableListOf<GameEvent>()
            g.events.forEach { ev ->
                if (ev.type == "PLAY") {
                    val snap = deriveGameState(g.copy(events = running.toList()))
                    val cb = snap.currentBatter
                    val cp = snap.currentPitcher
                    val bMatch = cb != null && (cb.playerId == batter.playerId || cb.name.trim().lowercase() == bNameNorm)
                    val pMatch = cp != null && (cp.playerId == pitcher.playerId || cp.name.trim().lowercase() == pNameNorm)
                    if (bMatch && pMatch) {
                        pa += 1
                        val code = ev.code
                        when (code) {
                            "BB", "IBB", "HBP" -> bb += 1
                            "SAC", "SF", "CI" -> Unit
                            else -> {
                                ab += 1
                                if (code in setOf("1B", "BUNT1B", "2B", "3B", "HR")) {
                                    hits += 1
                                    if (code in setOf("2B", "3B", "HR")) xbh += 1
                                    if (code == "HR") hr += 1
                                }
                                if (code in setOf("K", "KC", "D3K")) k += 1
                            }
                        }
                        lastResult = ev.notation.ifBlank { code }
                    }
                }
                running.add(ev)
            }
        }

        if (pa == 0) {
            return BatterPitcherH2HSummary(
                pa = 0,
                ab = 0,
                hits = 0,
                xbh = 0,
                hr = 0,
                bb = 0,
                k = 0,
                lastResult = "",
                badgeText = "H2H: First Career Meeting",
            )
        }

        val avgPart = if (ab > 0) "$hits-for-$ab (${fmtRate(hits.toDouble(), ab.toDouble())})" else "0-for-0 ($pa PA)"
        val extras = buildList {
            if (hr > 0) add("$hr HR") else if (xbh > 0) add("$xbh XBH")
            if (bb > 0) add("$bb BB")
            if (k > 0) add("$k K")
            if (lastResult.isNotBlank()) add("Last: $lastResult")
        }.joinToString(" • ")

        val badge = if (extras.isNotBlank()) "H2H: $avgPart • $extras" else "H2H: $avgPart"
        return BatterPitcherH2HSummary(
            pa = pa,
            ab = ab,
            hits = hits,
            xbh = xbh,
            hr = hr,
            bb = bb,
            k = k,
            lastResult = lastResult,
            badgeText = badge,
        )
    }

    /**
     * v14.0.0: Real Play-by-Play Win-Probability Curve & Biggest Momentum Swing Analyzer.
     */
    fun buildWinProbGameGraph(game: GameModel): WinProbGameGraph {
        val pts = mutableListOf(
            WinProbPoint(
                stepIndex = 0,
                inningLabel = "▲1",
                playSummary = "First Pitch (50% / 50%)",
                homeWinProbPct = 50,
                swingDeltaPct = 0,
            )
        )
        var prevHomeWp = 50
        val running = mutableListOf<GameEvent>()
        var stepIdx = 0

        game.events.forEach { ev ->
            val beforeSnap = deriveGameState(game.copy(events = running.toList()))
            running.add(ev)
            if (ev.type == "PLAY" || ev.type == "RUNNER_EVENT") {
                val afterSnap = deriveGameState(game.copy(events = running.toList()))
                stepIdx += 1
                val curHomeWp = afterSnap.homeWinProbPct
                val delta = curHomeWp - prevHomeWp
                val innLbl = "${if (beforeSnap.half == "top") "▲" else "▼"}${beforeSnap.inning}"
                val desc = afterSnap.playLog.lastOrNull()?.summary ?: ev.code.ifBlank { ev.action }
                pts.add(
                    WinProbPoint(
                        stepIndex = stepIdx,
                        inningLabel = innLbl,
                        playSummary = desc,
                        homeWinProbPct = curHomeWp,
                        swingDeltaPct = delta,
                    )
                )
                prevHomeWp = curHomeWp
            }
        }

        val biggest = pts.drop(1).maxByOrNull { kotlin.math.abs(it.swingDeltaPct) }
        return WinProbGameGraph(
            awayShort = game.away.shortName,
            homeShort = game.home.shortName,
            points = pts,
            biggestSwing = biggest,
        )
    }

    // =========================================================================
    // v16.0.0: 100% REAL-DATA MULTI-SEASON CAREER PROGRESSION & PLATOON SPLITS,
    //          TRYOUT SNAKE-DRAFT BALANCER & COACH/UMPIRE EXPENSE LEDGER
    // =========================================================================

    /**
     * Computes 100% real-data `vs. RHP`, `vs. LHP`, `Home`, `Road`, `Last 5 Games`, and
     * `Season-by-Season` progression rows strictly from scored play-by-play events.
     * Untracked buckets (`0 PA`) display `"—"` rather than synthetic fallback averages.
     */
    fun buildPlayerSplitsAndProgression(
        player: PlayerModel,
        team: TeamModel,
        allGames: List<GameModel>,
    ): PlayerProgressionAndSplits {
        class SplitAcc(val label: String) {
            val gameIds = mutableSetOf<String>()
            var pa = 0
            var ab = 0
            var hits = 0
            var singles = 0
            var doubles = 0
            var triples = 0
            var hr = 0
            var rbi = 0
            var bb = 0
            var hbp = 0
            var sf = 0
            var k = 0
            var sb = 0

            fun recordPlay(gameId: String, ev: GameEvent) {
                gameIds.add(gameId)
                pa += 1
                val rbiOnPlay = ev.runnerMoves.count { it.scored && it.rbi } +
                    (if (ev.code == "HR") 1 else 0)
                rbi += rbiOnPlay

                when (ev.code) {
                    "BB", "IBB" -> bb += 1
                    "HBP" -> hbp += 1
                    "SF" -> sf += 1
                    "SAC", "CI" -> Unit
                    else -> {
                        ab += 1
                        when (ev.code) {
                            "1B", "BUNT1B" -> { hits += 1; singles += 1 }
                            "2B" -> { hits += 1; doubles += 1 }
                            "3B" -> { hits += 1; triples += 1 }
                            "HR" -> { hits += 1; hr += 1 }
                        }
                        if (ev.code in setOf("K", "KC", "D3K")) k += 1
                    }
                }
            }

            fun toLine(): PlayerSplitLine {
                if (pa == 0) {
                    return PlayerSplitLine(
                        label = label,
                        gp = gameIds.size,
                        sb = sb,
                        avg = "—",
                        obp = "—",
                        slg = "—",
                        ops = "—",
                    )
                }
                val tb = singles + 2 * doubles + 3 * triples + 4 * hr
                val obpDen = (ab + bb + hbp + sf).toDouble()
                val obpVal = if (obpDen > 0.0) (hits + bb + hbp) / obpDen else 0.0
                val slgVal = if (ab > 0) tb.toDouble() / ab else 0.0
                val avgText = if (ab > 0) fmtRate(hits.toDouble(), ab.toDouble()) else "—"
                val obpText = if (obpDen > 0.0) fmtRate((hits + bb + hbp).toDouble(), obpDen) else "—"
                val slgText = if (ab > 0) fmtRate(tb.toDouble(), ab.toDouble()) else "—"
                val opsText = if (obpDen > 0.0 || ab > 0) fmtRate(obpVal + slgVal, 1.0) else "—"
                return PlayerSplitLine(
                    label = label,
                    gp = gameIds.size,
                    pa = pa,
                    ab = ab,
                    hits = hits,
                    xbh = doubles + triples + hr,
                    hr = hr,
                    rbi = rbi,
                    bb = bb + hbp,
                    k = k,
                    sb = sb,
                    avg = avgText,
                    obp = obpText,
                    slg = slgText,
                    ops = opsText,
                )
            }
        }

        val vsRhp = SplitAcc("vs. RHP")
        val vsLhp = SplitAcc("vs. LHP")
        val homeAcc = SplitAcc("Home Games")
        val awayAcc = SplitAcc("Road Games")
        val last5Acc = SplitAcc("Last 5 Games")
        val seasonAccs = linkedMapOf<String, SplitAcc>()

        val teamGames = allGames
            .filter { it.away.teamId == team.id || it.home.teamId == team.id }
            .sortedWith(compareBy<GameModel> { it.date }.thenBy { it.updatedAt })

        // Identify the last 5 real games in which this player actually participated
        val appearedGameIds = teamGames.filter { g ->
            val st = deriveGameState(g)
            val side = if (g.away.teamId == team.id) st.away else st.home
            val bs = side.batterStats[player.id]
            (bs != null && (bs.pa > 0 || bs.sb > 0))
        }.takeLast(5).map { it.id }.toSet()

        val pNameNorm = player.name.trim().lowercase()

        teamGames.forEach { g ->
            val isHome = g.home.teamId == team.id
            val seasonKey = g.rules.seasonTag.trim().ifBlank {
                g.date.take(4).ifBlank { "Season" }
            }
            val seasonAcc = seasonAccs.getOrPut(seasonKey) { SplitAcc(seasonKey) }
            val venueAcc = if (isHome) homeAcc else awayAcc
            val inLast5 = g.id in appearedGameIds

            val running = mutableListOf<GameEvent>()
            g.events.forEach { ev ->
                val snap = deriveGameState(g.copy(events = running.toList()))
                val myIsOffense = (isHome && snap.offenseKey == "home") || (!isHome && snap.offenseKey == "away")
                if (myIsOffense && ev.type == "PLAY") {
                    val cb = snap.currentBatter
                    val isMe = cb != null && (cb.playerId == player.id || cb.name.trim().lowercase() == pNameNorm)
                    if (isMe) {
                        venueAcc.recordPlay(g.id, ev)
                        seasonAcc.recordPlay(g.id, ev)
                        if (inLast5) last5Acc.recordPlay(g.id, ev)

                        val pHand = snap.currentPitcher?.throwsHand?.trim()?.uppercase().orEmpty()
                        when (pHand) {
                            "L" -> vsLhp.recordPlay(g.id, ev)
                            "R" -> vsRhp.recordPlay(g.id, ev)
                        }
                    }
                } else if (myIsOffense && ev.type == "RUNNER_EVENT" && ev.action == "SB") {
                    ev.runnerMoves.filter { !it.out }.forEach { mv ->
                        val runnerOnBase = snap.bases[mv.from]
                        if (runnerOnBase?.playerId == player.id) {
                            venueAcc.gameIds.add(g.id)
                            venueAcc.sb += 1
                            seasonAcc.gameIds.add(g.id)
                            seasonAcc.sb += 1
                            if (inLast5) {
                                last5Acc.gameIds.add(g.id)
                                last5Acc.sb += 1
                            }
                        }
                    }
                }
                running.add(ev)
            }
        }

        val seasonRows = seasonAccs.values
            .map { it.toLine() }
            .filter { it.pa > 0 || it.sb > 0 }

        return PlayerProgressionAndSplits(
            vsRhp = vsRhp.toLine(),
            vsLhp = vsLhp.toLine(),
            homeSplit = homeAcc.toLine(),
            awaySplit = awayAcc.toLine(),
            last5GamesSplit = last5Acc.toLine(),
            seasonProgression = seasonRows,
        )
    }

    /**
     * Objective 0..100 Tryout Evaluation Score computed ONLY from real measured drills logged on the player.
     * If 0 drills have been recorded yet, returns `0.0` (never invents an artificial rating!).
     */
    fun computeTryoutCompositeScore(c: TryoutCandidateEntry): Double {
        val components = mutableListOf<Double>()

        if (c.fieldingTotal > 0) {
            components.add(((c.fieldingClean.toDouble() / c.fieldingTotal) * 100.0).coerceIn(0.0, 100.0))
        }
        if (c.hittingSwings > 0) {
            components.add(((c.hittingBarrels.toDouble() / c.hittingSwings) * 100.0).coerceIn(0.0, 100.0))
        }
        if (c.homeToFirstSec > 0.0) {
            // 3.8s = 100, 6.2s = 20
            val spd = ((6.4 - c.homeToFirstSec) / 2.6 * 85.0 + 15.0).coerceIn(10.0, 100.0)
            components.add(spd)
        } else if (c.sixtyYdSec > 0.0) {
            // 6.8s = 100, 10.2s = 20
            val spd60 = ((10.4 - c.sixtyYdSec) / 3.6 * 85.0 + 15.0).coerceIn(10.0, 100.0)
            components.add(spd60)
        }
        if (c.armVeloMph > 0) {
            // Normalized 35..80 mph window for youth/HS evaluations
            val arm = (((c.armVeloMph - 30).toDouble() / 48.0) * 85.0 + 15.0).coerceIn(10.0, 100.0)
            components.add(arm)
        }
        if (c.popTimeSec > 0.0) {
            // 1.95s = 100, 3.20s = 25
            val pop = ((3.35 - c.popTimeSec) / 1.40 * 80.0 + 20.0).coerceIn(10.0, 100.0)
            components.add(pop)
        }

        if (components.isEmpty()) return 0.0
        val avg = components.average()
        return (avg * 10.0).roundToInt() / 10.0
    }

    /**
     * Balanced Serpentine Snake-Draft Team Generator (`2..8` rec/league teams):
     * Distributes scarce Pitchers & Catchers fairly across teams while balancing real measured composite scores.
     */
    fun buildBalancedSnakeDraft(
        candidates: List<TryoutCandidateEntry>,
        teamCount: Int,
        customNames: List<String> = emptyList(),
    ): List<DraftedTeamBucket> {
        val k = teamCount.coerceIn(2, 8)
        val palette = listOf(
            "#0D6B4B", "#1E3A8A", "#991B1B", "#B45309",
            "#4338CA", "#0F766E", "#7C2D12", "#374151",
        )
        val defaultNames = listOf(
            "Team Emerald", "Team Navy", "Team Crimson", "Team Gold",
            "Team Royal", "Team Teal", "Team Copper", "Team Slate",
        )
        if (candidates.isEmpty()) {
            return (0 until k).map { idx ->
                DraftedTeamBucket(
                    teamIndex = idx,
                    teamName = customNames.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: defaultNames[idx],
                    colorHex = palette[idx % palette.size],
                    players = emptyList(),
                    avgCompositeScore = 0.0,
                    pitcherCount = 0,
                    catcherCount = 0,
                )
            }
        }

        val scoredPool = candidates
            .map { it to computeTryoutCompositeScore(it) }
            .sortedWith(
                compareByDescending<Pair<TryoutCandidateEntry, Double>> { it.second }
                    .thenBy { it.first.bibNumber.toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.first.name }
            )
            .toMutableList()

        val rosters = List(k) { mutableListOf<Pair<TryoutCandidateEntry, Double>>() }
        var round = 0

        while (scoredPool.isNotEmpty()) {
            val order = if (round % 2 == 0) (0 until k).toList() else (k - 1 downTo 0).toList()
            for (teamIdx in order) {
                if (scoredPool.isEmpty()) break
                val bucket = rosters[teamIdx]
                val hasPitcher = bucket.any { it.first.pitcherReady || it.first.primaryPos == "P" }
                val hasCatcher = bucket.any { it.first.catcherReady || it.first.primaryPos == "C" }

                val pickIdx = when {
                    !hasPitcher -> scoredPool.indexOfFirst { it.first.pitcherReady || it.first.primaryPos == "P" }.takeIf { it >= 0 } ?: 0
                    !hasCatcher -> scoredPool.indexOfFirst { it.first.catcherReady || it.first.primaryPos == "C" }.takeIf { it >= 0 } ?: 0
                    else -> 0
                }
                val chosen = scoredPool.removeAt(pickIdx)
                bucket.add(chosen)
            }
            round += 1
        }

        return rosters.mapIndexed { idx, bucket ->
            val measuredScores = bucket.map { it.second }.filter { it > 0.0 }
            val avg = if (measuredScores.isNotEmpty()) {
                ((measuredScores.average() * 10.0).roundToInt() / 10.0)
            } else 0.0
            DraftedTeamBucket(
                teamIndex = idx,
                teamName = customNames.getOrNull(idx)?.takeIf { it.isNotBlank() } ?: defaultNames[idx],
                colorHex = palette[idx % palette.size],
                players = bucket.map { it.first },
                avgCompositeScore = avg,
                pitcherCount = bucket.count { it.first.pitcherReady || it.first.primaryPos == "P" },
                catcherCount = bucket.count { it.first.catcherReady || it.first.primaryPos == "C" },
            )
        }
    }

    /**
     * Coach & Scorekeeper Umpire / Tournament Fee & Expense Ledger Summary (100% real logged receipts;
     * starts at 0 cents with 0 synthetic seed entries!).
     */
    fun summarizeTeamExpenses(
        entries: List<TeamExpenseEntry>,
        scoredGamesCount: Int,
        teamFilterId: String = "",
    ): TeamExpenseSummary {
        val scoped = if (teamFilterId.isBlank()) {
            entries
        } else {
            entries.filter { it.teamId == teamFilterId }
        }
        val total = scoped.sumOf { it.amountCents }
        val ump = scoped.filter { it.category == "Umpire Fee" }.sumOf { it.amountCents }
        val tourney = scoped.filter { it.category == "Tournament Entry" }.sumOf { it.amountCents }
        val gear = scoped.filter { it.category == "Game Balls & Gear" }.sumOf { it.amountCents }
        val cage = scoped.filter { it.category == "Cage / Field Rental" }.sumOf { it.amountCents }
        val other = (total - ump - tourney - gear - cage).coerceAtLeast(0L)
        val unreimbursed = scoped.filter { !it.reimbursed }.sumOf { it.amountCents }
        val perGame = if (scoredGamesCount > 0) total / scoredGamesCount else 0L
        return TeamExpenseSummary(
            totalCents = total,
            umpireCents = ump,
            tournamentCents = tourney,
            gearAndBallsCents = gear,
            cageAndFieldCents = cage,
            otherCents = other,
            unreimbursedCents = unreimbursed,
            costPerScoredGameCents = perGame,
        )
    }

    fun formatCentsUsd(cents: Long): String {
        val sign = if (cents < 0) "-" else ""
        val absCents = kotlin.math.abs(cents)
        return String.format(Locale.US, "%s$%d.%02d", sign, absCents / 100L, absCents % 100L)
    }

    // =========================================================================
    // v16.1.0: DEDICATED ORGANIZATION SECTION GROUPING
    // =========================================================================

    private val PRO_AFFILIATE_RANK = mapOf(
        "MLB" to 0,
        "AAA" to 1,
        "AA" to 2,
        "A+" to 3,
        "A" to 4,
    )

    fun resolveTeamOrganizationTitle(team: TeamModel): String {
        val isPro = team.mlbId > 0 || team.proLevel.isNotBlank()
        if (isPro) {
            return team.parentOrgName.trim().ifBlank { team.name.trim() }
        }
        val cleanDiv = team.division.trim()
        val hasCustomOrg = cleanDiv.isNotBlank() &&
            !cleanDiv.equals("Travel / League", ignoreCase = true) &&
            !cleanDiv.equals("Scanned Lineup", ignoreCase = true)
        return when {
            hasCustomOrg -> cleanDiv
            team.sport == "softball" -> "Fastpitch Softball Clubs"
            else -> "Youth & Local Baseball Clubs"
        }
    }

    /**
     * Separates saved clubs into clean, distinct Organization sections (e.g., `Philadelphia Phillies`,
     * `Pittsburgh Pirates`, `Frontier Rec`, `Youth & Local Baseball Clubs`, `Fastpitch Softball Clubs`),
     * ordering pro affiliates top-down (`MLB` -> `AAA` -> `AA` -> `A+` -> `A`) inside each organization.
     */
    fun groupTeamsByOrganization(
        teams: List<TeamModel>,
        favoriteMlbIds: Set<Int> = emptySet(),
    ): List<TeamOrganizationSection> {
        if (teams.isEmpty()) return emptyList()
        val grouped = teams.groupBy { resolveTeamOrganizationTitle(it) }

        return grouped.entries.map { (orgTitle, rawClubs) ->
            val isPro = rawClubs.any { it.mlbId > 0 || it.proLevel.isNotBlank() }
            val orderedClubs = if (isPro) {
                rawClubs.sortedWith(
                    compareBy<TeamModel> { PRO_AFFILIATE_RANK[it.proLevel.ifBlank { "MLB" }] ?: 9 }
                        .thenBy { it.name }
                )
            } else {
                rawClubs.sortedBy { it.name }
            }
            val anchor = orderedClubs.firstOrNull { it.proLevel == "MLB" } ?: orderedClubs.first()
            val starred = orderedClubs.any { it.mlbId > 0 && it.mlbId in favoriteMlbIds }
            val badge = if (isPro) {
                anchor.shortName.take(4).uppercase()
            } else {
                orgTitle.split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.take(2).uppercase() }
                    .take(3)
                    .ifBlank { anchor.shortName.take(3).uppercase() }
            }
            TeamOrganizationSection(
                orgKey = orgTitle.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_"),
                orgTitle = if (isPro && !orgTitle.endsWith("Organization", ignoreCase = true)) "$orgTitle Organization" else orgTitle,
                shortBadge = badge,
                colorHex = anchor.colorHex,
                isProOrg = isPro,
                isStarred = starred,
                teams = orderedClubs,
            )
        }.sortedWith(
            compareBy<TeamOrganizationSection> {
                when {
                    !it.isProOrg -> 0
                    it.isStarred -> 1
                    else -> 2
                }
            }.thenBy { it.orgTitle }
        )
    }

    // =========================================================================
    // v17.0.0: AUTOMATIC INDIVIDUAL DEFENSIVE STATS (PO, A, E, DP, TC, FPCT)
    //          & NUMBERED PITCH-BY-PITCH AT-BAT SEQUENCE EXTRACTOR
    // =========================================================================

    private val POS_CODE_BY_NUMBER = mapOf(
        1 to "P",
        2 to "C",
        3 to "1B",
        4 to "2B",
        5 to "3B",
        6 to "SS",
        7 to "LF",
        8 to "CF",
        9 to "RF",
        10 to "SF",
    )

    private class FielderAcc(
        val playerId: String,
        val number: String,
        val name: String,
        val primaryPos: String,
        var po: Int = 0,
        var assists: Int = 0,
        var errors: Int = 0,
        var doublePlays: Int = 0,
    ) {
        fun toRow(): FielderDefensiveRow {
            val tc = po + assists + errors
            val fpct = if (tc > 0) fmtRate((po + assists).toDouble(), tc.toDouble()) else "—"
            return FielderDefensiveRow(
                playerId = playerId,
                number = number,
                name = name,
                primaryPos = primaryPos,
                po = po,
                assists = assists,
                errors = errors,
                doublePlays = doublePlays,
                totalChances = tc,
                fpct = fpct,
            )
        }
    }

    private fun resolveFielderForZone(defMap: Map<String, String>, rawZoneOrPos: String): String? {
        return when (val z = rawZoneOrPos.trim().uppercase()) {
            "P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF", "SF" -> defMap[z]
            "LCF" -> defMap["CF"] ?: defMap["LF"]
            "RCF" -> defMap["CF"] ?: defMap["RF"]
            else -> z.toIntOrNull()?.let { POS_CODE_BY_NUMBER[it] }?.let { defMap[it] }
        }
    }

    private fun applyDefensiveCreditsForEvent(
        ev: GameEvent,
        defMap: Map<String, String>,
        getAcc: (String) -> FielderAcc?,
    ) {
        fun accByDigit(d: Int): FielderAcc? =
            POS_CODE_BY_NUMBER[d]?.let { defMap[it] }?.let(getAcc)

        fun accByPos(pos: String): FielderAcc? =
            resolveFielderForZone(defMap, pos)?.let(getAcc)

        if (ev.type == "PLAY") {
            val note = ev.notation.trim().uppercase()
            val loc = ev.location.trim().uppercase()
            val outsOnPlay = (if (ev.batterOut) 1 else 0) + ev.runnerMoves.count { it.out }

            // 1. Fielding / Throwing Errors (e.g., "E5", "E6T", "6-3 E3", or ROE with location)
            val errDigits = Regex("""E(10|[1-9])""").findAll(note)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toList()
            if (errDigits.isNotEmpty()) {
                errDigits.forEach { d -> accByDigit(d)?.let { it.errors += 1 } }
            } else if (ev.code == "ROE" && loc.isNotBlank()) {
                accByPos(loc)?.let { it.errors += 1 }
            }

            // 2. Hyphenated Assist -> Putout Chains (e.g., "6-3", "4-6-3", "5-4-3", "3-6-3", "1-2-3")
            val chainMatch = Regex("""\b(10|[1-9])(?:\s*-\s*(10|[1-9]))+\b""").find(note)
            if (chainMatch != null) {
                val chain = chainMatch.value.split("-")
                    .mapNotNull { it.trim().toIntOrNull() }
                if (chain.size >= 2) {
                    if (outsOnPlay >= 2 || ev.code == "DP") {
                        chain.distinct().forEach { d -> accByDigit(d)?.let { it.doublePlays += 1 } }
                        // Under Official Baseball Rule 9.10, each thrower in the DP chain gets an assist (at most 1 per play),
                        // and both the pivot out and final out receivers get putouts!
                        val throwers = mutableSetOf<Int>()
                        for (i in 0 until chain.size - 1) {
                            if (chain[i] != chain[i + 1]) throwers.add(chain[i])
                        }
                        throwers.forEach { d -> accByDigit(d)?.let { it.assists += 1 } }
                        if (chain.size >= 3) {
                            accByDigit(chain[chain.size - 2])?.let { it.po += 1 }
                        }
                        if (chain.last() !in errDigits) {
                            accByDigit(chain.last())?.let { it.po += 1 }
                        }
                    } else if (outsOnPlay >= 1) {
                        chain.dropLast(1).distinct().forEach { d -> accByDigit(d)?.let { it.assists += 1 } }
                        if (chain.last() !in errDigits) {
                            accByDigit(chain.last())?.let { it.po += 1 }
                        }
                    } else if (errDigits.isNotEmpty()) {
                        // Throw pulled receiver off bag (e.g. "6-3 E3"): thrower gets assist only if receiver dropped it (conservative: no unearned PO)
                        chain.dropLast(1).distinct().filterNot { it in errDigits }.forEach { d ->
                            accByDigit(d)?.let { it.assists += 1 }
                        }
                    }
                    return
                }
            }

            // 3. Unassisted Putouts (e.g., "3U", "6U", "4U")
            val unassisted = Regex("""\b(10|[1-9])U\b""").find(note)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (unassisted != null && outsOnPlay >= 1) {
                accByDigit(unassisted)?.let { it.po += 1 }
                if (outsOnPlay >= 2 || ev.code == "DP") {
                    accByDigit(unassisted)?.let { it.doublePlays += 1; it.po += 1 }
                }
                return
            }

            // 4. Flyouts, Lineouts, Popouts, Infield Flies, Sac Flies & Strikeouts
            if (ev.batterOut) {
                val flyDigit = Regex("""\b(?:F|FF|L|P|FO|LO|PO|IFF|SF)\s*-?\s*(10|[1-9])\b""")
                    .find(note)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.toIntOrNull()
                when {
                    flyDigit != null -> accByDigit(flyDigit)?.let { it.po += 1 }
                    ev.code in setOf("FO", "LO", "PO", "IFF", "SF") && loc.isNotBlank() ->
                        accByPos(loc)?.let { it.po += 1 }
                    ev.code in setOf("GO", "SAC") && loc.isNotBlank() -> {
                        if (loc == "1B") {
                            accByPos("1B")?.let { it.po += 1 }
                        } else {
                            accByPos(loc)?.let { it.assists += 1 }
                            accByPos("1B")?.let { it.po += 1 }
                        }
                    }
                    ev.code in setOf("K", "KC") || (ev.code == "D3K" && ev.batterOut) ->
                        accByPos("C")?.let { it.po += 1 }
                }
            }
        } else if (ev.type == "RUNNER_EVENT") {
            val outMove = ev.runnerMoves.firstOrNull { it.out } ?: return
            val chainMatch = Regex("""\b(10|[1-9])(?:\s*-\s*(10|[1-9]))+\b""").find(ev.note.uppercase())
            if (chainMatch != null) {
                val chain = chainMatch.value.split("-").mapNotNull { it.trim().toIntOrNull() }
                chain.dropLast(1).distinct().forEach { d -> accByDigit(d)?.let { it.assists += 1 } }
                accByDigit(chain.last())?.let { it.po += 1 }
            } else if (ev.action == "CS") {
                accByPos("C")?.let { it.assists += 1 }
                val tagPos = when (outMove.to) {
                    2 -> if (defMap.containsKey("SS")) "SS" else "2B"
                    3 -> "3B"
                    4 -> "C"
                    else -> "1B"
                }
                accByPos(tagPos)?.let { it.po += 1 }
            } else if (ev.action == "PO") {
                accByPos("P")?.let { it.assists += 1 }
                val bagPos = when (outMove.from) {
                    2 -> if (defMap.containsKey("SS")) "SS" else "2B"
                    3 -> "3B"
                    else -> "1B"
                }
                accByPos(bagPos)?.let { it.po += 1 }
            }
        }
    }

    /**
     * Builds single-game individual defensive stats (`PO`, `A`, `E`, `DP`, `TC`, `FPCT`) for [sideKey] (`"away"` or `"home"`).
     */
    fun buildGameDefensiveStats(
        game: GameModel,
        sideKey: String,
    ): List<FielderDefensiveRow> {
        val stFinal = deriveGameState(game)
        val side = if (sideKey == "away") stFinal.away else stFinal.home
        val map = linkedMapOf<String, FielderAcc>()
        (side.lineup + side.roster).distinctBy { it.playerId }.forEach { sl ->
            map[sl.playerId] = FielderAcc(
                playerId = sl.playerId,
                number = sl.number,
                name = sl.name,
                primaryPos = sl.startPos.takeIf { it.isNotBlank() && it != "BN" } ?: sl.primaryPos.ifBlank { "UTIL" },
            )
        }

        val running = mutableListOf<GameEvent>()
        game.events.forEach { ev ->
            val snap = deriveGameState(game.copy(events = running.toList()))
            if (snap.defenseKey == sideKey && (ev.type == "PLAY" || ev.type == "RUNNER_EVENT")) {
                applyDefensiveCreditsForEvent(ev, snap.defense.defense) { pid ->
                    map.getOrPut(pid) {
                        val pl = side.findPlayer(pid)
                        FielderAcc(pid, pl?.number ?: "?", pl?.name ?: "Fielder", pl?.primaryPos ?: "UTIL")
                    }
                }
            }
            running.add(ev)
        }

        return map.values
            .map { it.toRow() }
            .filter { it.totalChances > 0 || it.doublePlays > 0 }
            .sortedWith(compareByDescending<FielderDefensiveRow> { it.totalChances }.thenBy { it.number })
    }

    /**
     * Aggregates season-wide individual defensive stats (`PO`, `A`, `E`, `DP`, `TC`, `FPCT`) across [allGames].
     */
    fun aggregateTeamDefensiveStats(
        team: TeamModel,
        allGames: List<GameModel>,
    ): List<FielderDefensiveRow> {
        val map = linkedMapOf<String, FielderAcc>()
        team.players.forEach { pl ->
            map[pl.id] = FielderAcc(pl.id, pl.number, pl.name, pl.primaryPos.ifBlank { "UTIL" })
        }

        allGames.forEach { g ->
            val mySideKey = when {
                g.away.teamId == team.id -> "away"
                g.home.teamId == team.id -> "home"
                else -> return@forEach
            }
            val running = mutableListOf<GameEvent>()
            g.events.forEach { ev ->
                val snap = deriveGameState(g.copy(events = running.toList()))
                if (snap.defenseKey == mySideKey && (ev.type == "PLAY" || ev.type == "RUNNER_EVENT")) {
                    applyDefensiveCreditsForEvent(ev, snap.defense.defense) { pid ->
                        map.getOrPut(pid) {
                            val sl = snap.defense.findPlayer(pid)
                            FielderAcc(pid, sl?.number ?: "?", sl?.name ?: "Fielder", sl?.primaryPos ?: "UTIL")
                        }
                    }
                }
                running.add(ev)
            }
        }

        return map.values
            .map { it.toRow() }
            .sortedWith(compareByDescending<FielderDefensiveRow> { it.totalChances }.thenBy { it.number })
    }

    /**
     * v17.0.0: Extracts the exact numbered pitch-by-pitch story (`① -> ② -> ③ -> ④`) for a completed
     * plate appearance at [playEvIndex] in `game.events`.
     */
    fun extractAtBatSequenceForPlay(
        game: GameModel,
        playEvIndex: Int,
    ): CompletedAtBatSequence? {
        if (playEvIndex !in game.events.indices) return null
        val terminalEv = game.events[playEvIndex]
        if (terminalEv.type !in setOf("PLAY", "PITCH")) return null

        val snapAtEnd = deriveGameState(game.copy(events = game.events.subList(0, playEvIndex)))
        val targetBatter = snapAtEnd.currentBatter ?: return null
        val targetPitcher = snapAtEnd.currentPitcher
        val targetHalf = snapAtEnd.half
        val targetInning = snapAtEnd.inning

        // Walk backward to collect all PITCH events belonging to this exact plate appearance
        var startIdx = playEvIndex
        while (startIdx > 0) {
            val prevEv = game.events[startIdx - 1]
            if (prevEv.type in setOf("PLAY", "END_HALF", "END_GAME")) break
            if (prevEv.type == "PITCH") {
                val snapBeforePrev = deriveGameState(game.copy(events = game.events.subList(0, startIdx - 1)))
                if (snapBeforePrev.currentBatter?.playerId != targetBatter.playerId ||
                    snapBeforePrev.inning != targetInning ||
                    snapBeforePrev.half != targetHalf
                ) {
                    break
                }
            }
            startIdx -= 1
        }

        val steps = mutableListOf<AtBatPitchStep>()
        var pitchCounter = 0

        for (idx in startIdx..playEvIndex) {
            val ev = game.events[idx]
            val snapBefore = deriveGameState(game.copy(events = game.events.subList(0, idx)))
            val countStr = "${snapBefore.balls}-${snapBefore.strikes}"

            if (ev.type == "PITCH") {
                pitchCounter += 1
                val (lbl, colType) = when (ev.call) {
                    "BALL" -> (if (snapBefore.balls >= 3) "Ball 4 (Walk)" else "Ball") to "ball"
                    "CALLED_STRIKE" -> (if (snapBefore.strikes >= 2) "Called Strike 3 (ꓘ)" else "Called Strike") to "strike"
                    "SWINGING_STRIKE" -> (if (snapBefore.strikes >= 2) "Swinging Strike 3 (K)" else "Swinging Strike") to "strike"
                    "FOUL_BUNT" -> "Foul Bunt" to "foul"
                    else -> "Foul Ball" to "foul"
                }
                steps.add(
                    AtBatPitchStep(
                        pitchNum = pitchCounter,
                        countBefore = countStr,
                        callLabel = lbl,
                        pitchType = ev.pitchType,
                        velocityMph = ev.velocityMph,
                        pitchZone = ev.pitchZone,
                        outcomeColorType = colType,
                    )
                )
            } else if (ev.type == "PLAY") {
                if (ev.code == "IBB" && snapAtEnd.rules.autoIBBZeroPitches) continue
                pitchCounter += 1
                val isHit = ev.code in setOf("1B", "BUNT1B", "2B", "3B", "HR")
                val colType = when {
                    isHit -> "hit"
                    ev.code in setOf("BB", "IBB", "HBP", "CI") -> "ball"
                    else -> "out"
                }
                val playDesc = buildString {
                    append("In Play: ${ev.notation.ifBlank { ev.code }}")
                    if (ev.location.isNotBlank()) append(" (${ev.location})")
                }
                steps.add(
                    AtBatPitchStep(
                        pitchNum = pitchCounter,
                        countBefore = countStr,
                        callLabel = playDesc,
                        pitchType = ev.pitchType,
                        velocityMph = ev.velocityMph,
                        pitchZone = ev.pitchZone,
                        outcomeColorType = colType,
                    )
                )
            }
        }

        val snapAfter = deriveGameState(game.copy(events = game.events.subList(0, playEvIndex + 1)))
        val summaryLine = snapAfter.playLog.lastOrNull { it.evIndex == playEvIndex }?.summary
            ?: terminalEv.notation.ifBlank { terminalEv.code.ifBlank { terminalEv.call } }

        return CompletedAtBatSequence(
            playEvIndex = playEvIndex,
            inningHalfLabel = "${if (targetHalf == "top") "▲ Top" else "▼ Bot"} $targetInning",
            awayShort = game.away.shortName,
            homeShort = game.home.shortName,
            batterNumber = targetBatter.number,
            batterName = targetBatter.name,
            batterHand = targetBatter.bats,
            pitcherNumber = targetPitcher?.number.orEmpty(),
            pitcherName = targetPitcher?.name ?: "Opposing Pitcher",
            pitcherHand = targetPitcher?.throwsHand ?: "R",
            resultCode = terminalEv.code.ifBlank { terminalEv.call },
            resultNotation = terminalEv.notation.ifBlank { terminalEv.code.ifBlank { terminalEv.call } },
            resultSummary = summaryLine,
            steps = steps,
        )
    }

    // =========================================================================
    // v18.0.0 (WAVE 1): NON-DESTRUCTIVE PLAY EDITOR, TIME-LIMIT & MERCY WATCH,
    //                   PLATE UMPIRE STRIKE-ZONE CONSISTENCY, & SUSPENDED GAME
    // =========================================================================

    private val ON_BASE_CODES_TO_BASE = mapOf(
        "1B" to 1,
        "BUNT1B" to 1,
        "2B" to 2,
        "3B" to 3,
        "HR" to 4,
        "ROE" to 1,
        "FC" to 1,
        "BB" to 1,
        "IBB" to 1,
        "HBP" to 1,
        "CI" to 1,
    )

    private val BATTER_OUT_PLAY_CODES = setOf(
        "GO", "FO", "LO", "PO", "IFF", "K", "KC", "D3K", "SF", "SAC", "DP",
    )

    /**
     * Non-destructively edits an earlier `PLAY` (or `RUNNER_EVENT`) at [evIndex] in [game]
     * without undoing or losing any subsequent plays!
     */
    fun applyNonDestructivePlayEdit(
        game: GameModel,
        evIndex: Int,
        newCode: String? = null,
        newNotation: String? = null,
        newLocation: String? = null,
        newNote: String? = null,
        awardRbiOnScoredRuns: Boolean? = null,
        newContactQuality: String? = null,
        newShortGameStyle: String? = null,
        newHomeToFirstSec: Double? = null,
    ): GameModel {
        if (evIndex !in game.events.indices) return game
        val oldEv = game.events[evIndex]
        if (oldEv.type !in setOf("PLAY", "RUNNER_EVENT")) return game

        val updatedEv = if (oldEv.type == "PLAY") {
            val targetCode = newCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() } ?: oldEv.code
            val newBatterOut = when {
                targetCode in BATTER_OUT_PLAY_CODES -> true
                targetCode in ON_BASE_CODES_TO_BASE -> false
                else -> oldEv.batterOut
            }
            val newBatterTo = when {
                targetCode in BATTER_OUT_PLAY_CODES -> 0
                targetCode == "HR" -> 4
                targetCode == "3B" -> 3
                targetCode == "2B" -> 2
                targetCode in ON_BASE_CODES_TO_BASE -> if (oldEv.batterTo in 1..3 && targetCode == oldEv.code) oldEv.batterTo else 1
                else -> oldEv.batterTo
            }
            val resolvedLoc = (newLocation ?: oldEv.location).trim().uppercase()
            val resolvedNotation = newNotation?.trim()?.ifBlank {
                defaultNotationForEditedPlay(targetCode, resolvedLoc)
            } ?: if (targetCode != oldEv.code && (oldEv.notation.isBlank() || oldEv.notation.equals(oldEv.code, ignoreCase = true))) {
                defaultNotationForEditedPlay(targetCode, resolvedLoc)
            } else {
                oldEv.notation
            }
            val coords = if (resolvedLoc.isNotBlank() && resolvedLoc != oldEv.location) {
                defaultSprayCoordsForZone(resolvedLoc, targetCode in setOf("2B", "3B", "HR"))
            } else {
                null
            }
            val effectiveRbiFlag = awardRbiOnScoredRuns ?: when {
                targetCode in setOf("ROE", "DP") -> false
                targetCode != oldEv.code && targetCode in setOf("1B", "BUNT1B", "2B", "3B", "HR", "BB", "IBB", "HBP", "SF", "SAC", "GO", "FC") -> true
                else -> null
            }
            val adjustedMoves = if (effectiveRbiFlag != null) {
                oldEv.runnerMoves.map { mv ->
                    if (mv.scored) mv.copy(rbi = effectiveRbiFlag) else mv
                }
            } else {
                oldEv.runnerMoves
            }

            oldEv.copy(
                code = targetCode,
                notation = resolvedNotation,
                location = resolvedLoc,
                batterOut = newBatterOut,
                batterTo = newBatterTo,
                runnerMoves = adjustedMoves,
                sprayX = coords?.first ?: oldEv.sprayX,
                sprayY = coords?.second ?: oldEv.sprayY,
                contactQuality = newContactQuality ?: oldEv.contactQuality,
                shortGameStyle = newShortGameStyle ?: oldEv.shortGameStyle,
                homeToFirstSec = newHomeToFirstSec ?: oldEv.homeToFirstSec,
                note = newNote?.trim() ?: oldEv.note,
            )
        } else {
            val targetAct = newCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() } ?: oldEv.action
            oldEv.copy(
                action = targetAct,
                note = newNote?.trim() ?: newNotation?.trim() ?: oldEv.note,
            )
        }

        val nextEvents = game.events.toMutableList().apply { set(evIndex, updatedEv) }
        val candidate = game.copy(
            events = nextEvents,
            updatedAt = System.currentTimeMillis(),
        )
        val rederived = deriveGameState(candidate)
        return if (rederived.isOver) {
            candidate.copy(status = "final")
        } else if (candidate.status == "final" && candidate.events.none { it.type == "END_GAME" }) {
            candidate.copy(status = "live")
        } else {
            candidate
        }
    }

    private fun defaultNotationForEditedPlay(code: String, loc: String): String = when (code) {
        "ROE" -> when (loc) {
            "P" -> "E1"
            "C" -> "E2"
            "1B" -> "E3"
            "2B" -> "E4"
            "3B" -> "E5"
            "SS" -> "E6"
            "LF" -> "E7"
            "CF", "LCF", "RCF" -> "E8"
            "RF" -> "E9"
            else -> "E6"
        }
        "GO" -> when (loc) {
            "P" -> "1-3"
            "C" -> "2-3"
            "1B" -> "3U"
            "2B" -> "4-3"
            "3B" -> "5-3"
            "SS" -> "6-3"
            else -> "6-3"
        }
        "FO" -> when (loc) {
            "LF" -> "F7"
            "RF" -> "F9"
            else -> "F8"
        }
        "LO" -> when (loc) {
            "3B" -> "L5"
            "2B" -> "L4"
            "1B" -> "L3"
            else -> "L6"
        }
        "KC" -> "ꓘ"
        else -> code
    }

    /**
     * Evaluates live Tournament Time-Limit ("No New Inning" / "Drop-Dead") AND Mercy Run-Rule
     * clinch / survival math in real time for `LiveScoringScreen`.
     */
    fun evaluateTimeLimitAndMercyStatus(
        game: GameModel,
        st: DerivedGameState,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TimeLimitAndMercyStatus {
        if (st.isOver) return TimeLimitAndMercyStatus()

        val rules = st.rules
        var hasTimeAlert = false
        var timeBadge = ""
        var nniReached = false
        var dropReached = false
        var elapsedMin = 0
        var remNni: Int? = null

        if (st.firstPitchEpochMs > 0L && (rules.noNewInningMin > 0 || rules.dropDeadMin > 0)) {
            val elapsedMs = (nowEpochMs - st.firstPitchEpochMs).coerceAtLeast(0L)
            elapsedMin = (elapsedMs / 60_000L).toInt()

            if (rules.dropDeadMin > 0) {
                val remDrop = rules.dropDeadMin - elapsedMin
                if (remDrop <= 0) {
                    dropReached = true
                    hasTimeAlert = true
                    timeBadge = "🚨 DROP-DEAD ${rules.dropDeadMin}m LIMIT REACHED (${elapsedMin}m elapsed)"
                } else if (remDrop <= 15 && rules.noNewInningMin <= 0) {
                    hasTimeAlert = true
                    timeBadge = "⏱ ${remDrop}m left until ${rules.dropDeadMin}m Drop-Dead limit"
                }
            }

            if (!dropReached && rules.noNewInningMin > 0) {
                val rem = rules.noNewInningMin - elapsedMin
                remNni = rem
                when {
                    rem <= 0 -> {
                        nniReached = true
                        hasTimeAlert = true
                        timeBadge = "🚨 NO NEW INNING CUTOFF REACHED (${elapsedMin}m / ${rules.noNewInningMin}m) — Final Regulation Inning"
                    }
                    rem <= 20 -> {
                        hasTimeAlert = true
                        timeBadge = "⏱ ${rem}m until ${rules.noNewInningMin}m No-New-Inning cutoff (${elapsedMin}m elapsed)"
                    }
                }
            }
        }

        var hasMercy = false
        var mercyText = ""
        var neededToExtend = 0
        var neededForWalkOff = 0

        if (rules.mercyRules.isNotEmpty()) {
            val activeRule = rules.mercyRules
                .filter { st.inning >= it.inning }
                .minByOrNull { it.diff }

            if (activeRule != null) {
                val margin = st.home.runs - st.away.runs
                if (st.half == "top") {
                    if (margin >= activeRule.diff) {
                        neededToExtend = (margin - activeRule.diff) + 1
                        hasMercy = true
                        val outsLeft = (3 - st.outs).coerceAtLeast(1)
                        mercyText = "🔥 Mercy Survival: ${st.away.shortName} needs $neededToExtend ${if (neededToExtend == 1) "run" else "runs"} before $outsLeft ${if (outsLeft == 1) "out" else "outs"} to avoid ${activeRule.diff}-run rule"
                    }
                } else {
                    when {
                        -margin >= activeRule.diff -> {
                            neededToExtend = (-margin - activeRule.diff) + 1
                            hasMercy = true
                            val outsLeft = (3 - st.outs).coerceAtLeast(1)
                            mercyText = "🔥 Mercy Survival: ${st.home.shortName} needs $neededToExtend ${if (neededToExtend == 1) "run" else "runs"} before $outsLeft ${if (outsLeft == 1) "out" else "outs"} to extend past ${activeRule.diff}-run rule"
                        }
                        margin in (activeRule.diff - 2) until activeRule.diff -> {
                            neededForWalkOff = activeRule.diff - margin
                            hasMercy = true
                            mercyText = "⚡ Walk-Off Mercy Watch: ${st.home.shortName} needs $neededForWalkOff ${if (neededForWalkOff == 1) "run" else "runs"} for ${activeRule.diff}-run mercy rule"
                        }
                    }
                }
            }
        }

        return TimeLimitAndMercyStatus(
            hasActiveTimeAlert = hasTimeAlert,
            timeBadgeText = timeBadge,
            isNoNewInningReached = nniReached,
            isDropDeadReached = dropReached,
            elapsedMin = elapsedMin,
            remainingNoNewInningMin = remNni,
            hasMercyWatch = hasMercy,
            mercyHeadline = mercyText,
            runsNeededToExtend = neededToExtend,
            runsNeededForWalkOffMercy = neededForWalkOff,
        )
    }

    /**
     * Builds the 100% real-data Plate Umpire Strike-Zone Consistency & "Expanded Corner" Report.
     * Evaluates ONLY taken pitches (`BALL` and `CALLED_STRIKE`) where `pitchZone in 1..13`,
     * never inventing or estimating coordinates for swings, fouls, or un-zoned (`pitchZone == 0`) pitches!
     */
    fun buildUmpireZoneConsistencyReport(
        game: GameModel,
    ): UmpireZoneConsistencyReport {
        val zoneLabels = mapOf(
            1 to "Up-Left (1)",
            2 to "Up-Mid (2)",
            3 to "Up-Right (3)",
            4 to "Mid-Left (4)",
            5 to "Heart (5)",
            6 to "Mid-Right (6)",
            7 to "Low-Left (7)",
            8 to "Low-Mid (8)",
            9 to "Low-Right (9)",
            10 to "High Chase",
            11 to "Low Dirt",
            12 to "Inside Edge",
            13 to "Outside Edge",
        )
        val strikeCounts = IntArray(14)
        val ballCounts = IntArray(14)
        var awayExpandedAgainst = 0
        var homeExpandedAgainst = 0
        var absTotal = 0
        var absOverturns = 0

        val running = mutableListOf<GameEvent>()
        game.events.forEach { ev ->
            if (ev.type == "PITCH" && ev.pitchZone in 1..13 && ev.call in setOf("BALL", "CALLED_STRIKE")) {
                val snap = deriveGameState(game.copy(events = running.toList()))
                if (ev.call == "CALLED_STRIKE") {
                    strikeCounts[ev.pitchZone] += 1
                    if (ev.pitchZone in 10..13) {
                        if (snap.offenseKey == "away") awayExpandedAgainst += 1 else homeExpandedAgainst += 1
                    }
                } else {
                    ballCounts[ev.pitchZone] += 1
                }
            } else if (ev.type == "PRO_EVENT" && ev.action == "ABS_CHALLENGE") {
                absTotal += 1
                if (ev.overturned) absOverturns += 1
            }
            running.add(ev)
        }

        val cells = (1..13).map { z ->
            UmpireZoneCellStat(
                zoneId = z,
                zoneLabel = zoneLabels.getValue(z),
                isRulebookStrikeZone = z in 1..9,
                calledStrikes = strikeCounts[z],
                calledBalls = ballCounts[z],
            )
        }

        val inZoneStrikes = (1..9).sumOf { strikeCounts[it] }
        val inZoneBalls = (1..9).sumOf { ballCounts[it] }
        val inZoneTotal = inZoneStrikes + inZoneBalls

        val shadowStrikes = (10..13).sumOf { strikeCounts[it] }
        val shadowBalls = (10..13).sumOf { ballCounts[it] }
        val shadowTotal = shadowStrikes + shadowBalls

        val totalCharted = inZoneTotal + shadowTotal
        val inZoneAccTxt = if (inZoneTotal > 0) "${((inZoneStrikes * 100.0) / inZoneTotal).roundToInt()}%" else "—"
        val shadowDiscTxt = if (shadowTotal > 0) "${((shadowBalls * 100.0) / shadowTotal).roundToInt()}%" else "—"

        val topExpandedZone = (10..13).maxByOrNull { strikeCounts[it] }?.takeIf { strikeCounts[it] > 0 }
        val headline = when {
            totalCharted == 0 ->
                "0 zone-charted taken pitches yet — tap a 1–9 box or High/Low/In/Out chase pill before Ball or Called Strike to map this umpire's live zone."
            topExpandedZone != null && strikeCounts[topExpandedZone] >= 2 ->
                "Expanded ${zoneLabels.getValue(topExpandedZone)} (${strikeCounts[topExpandedZone]} called strikes off the plate — protect with 2 strikes!)"
            inZoneBalls >= 2 && shadowStrikes == 0 ->
                "Tight Zone ($inZoneBalls pitches inside Zones 1–9 called Balls — hitters can wait for middle-in)"
            shadowStrikes == 1 ->
                "Mostly True Zone (1 borderline call on ${zoneLabels.getValue(topExpandedZone ?: 13)})"
            else ->
                "True Rulebook Strike Zone ($inZoneAccTxt in-box strikes, 0 expanded chase calls)"
        }

        return UmpireZoneConsistencyReport(
            totalChartedCalledPitches = totalCharted,
            inZoneCalledStrikes = inZoneStrikes,
            inZoneCalledBalls = inZoneBalls,
            inZoneAccuracyPctText = inZoneAccTxt,
            shadowExpandedStrikes = shadowStrikes,
            shadowCalledBalls = shadowBalls,
            shadowDisciplinePctText = shadowDiscTxt,
            awayExpandedStrikesAgainst = awayExpandedAgainst,
            homeExpandedStrikesAgainst = homeExpandedAgainst,
            absChallengesTotal = absTotal,
            absOverturns = absOverturns,
            headlineTendency = headline,
            zoneCells = cells,
        )
    }

    /**
     * Captures a rulebook-complete Suspended-Game Bookmark (`OBR 7.02` / Little League Reg X)
     * so when a storm or darkness halts play, every runner, count, batter index, and Pitch Smart pitch count is preserved verbatim.
     */
    fun buildSuspendedGameBookmark(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
        nowEpochMs: Long = System.currentTimeMillis(),
    ): SuspendedGameBookmark {
        val stampFmt = java.text.SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.US)
        val capturedAt = stampFmt.format(java.util.Date(nowEpochMs))
        val innLabel = if (st.isOver) "Final" else "${if (st.half == "top") "▲ Top" else "▼ Bottom"} ${st.inning}"
        val countOuts = "${st.balls} Balls • ${st.strikes} Strikes • ${st.outs} ${if (st.outs == 1) "Out" else "Outs"}"

        val runnerParts = listOf(1 to "1B", 2 to "2B", 3 to "3B").mapNotNull { (b, lbl) ->
            st.bases[b]?.let { r ->
                val pl = st.offense.findPlayer(r.playerId)
                "$lbl: #${pl?.number ?: "?"} ${pl?.name ?: "Runner"}"
            }
        }
        val runnersText = if (runnerParts.isEmpty()) "Bases Empty" else runnerParts.joinToString("  •  ")

        val currBatter = st.currentBatter?.let { "#${it.number} ${it.name} (${st.offense.shortName})" } ?: "—"
        val nextAway = st.away.lineup.getOrNull(st.away.batterIdx % st.away.lineup.size.coerceAtLeast(1))
            ?.let { "Slot #${(st.away.batterIdx % st.away.lineup.size) + 1}: #${it.number} ${it.name}" } ?: "—"
        val nextHome = st.home.lineup.getOrNull(st.home.batterIdx % st.home.lineup.size.coerceAtLeast(1))
            ?.let { "Slot #${(st.home.batterIdx % st.home.lineup.size) + 1}: #${it.number} ${it.name}" } ?: "—"

        val pitcherLines = buildList {
            listOf(st.away, st.home).forEach { side ->
                side.pitcherOrder.mapNotNull { side.pitcherStats[it] }.forEach { ps ->
                    val activeTag = if (side.defense["P"] == ps.playerId) " [ON MOUND]" else ""
                    add("${side.shortName} #${ps.number} ${ps.name}$activeTag: ${formatIp(ps.outsRecorded)} IP • ${ps.pitches} Pitches (${ps.strikes}S) • ${ps.k}K / ${ps.bb}BB")
                }
            }
        }

        val elapsedLabel = if (st.firstPitchEpochMs > 0L) {
            val mins = ((nowEpochMs - st.firstPitchEpochMs).coerceAtLeast(0L) / 60_000L).toInt()
            "${mins / 60}h ${mins % 60}m elapsed since First Pitch"
        } else {
            "First-pitch clock not stamped"
        }

        val officialText = buildString {
            appendLine("🔖 OFFICIAL SUSPENDED-GAME RECORD (OBR 7.02)")
            appendLine("Captured: $capturedAt")
            appendLine("Matchup: ${st.away.name} ${st.away.runs} @ ${st.home.name} ${st.home.runs} (${game.date} • ${game.location.ifBlank { "Ballpark" }})")
            appendLine("R/H/E: ${st.away.shortName} ${st.away.runs}-${st.away.hits}-${st.away.errors}  |  ${st.home.shortName} ${st.home.runs}-${st.home.hits}-${st.home.errors}")
            appendLine("Situation: $innLabel  •  $countOuts")
            appendLine("Base Runners: $runnersText")
            appendLine("At Bat: $currBatter")
            appendLine("Due Up (${st.away.shortName}): $nextAway")
            appendLine("Due Up (${st.home.shortName}): $nextHome")
            appendLine("Game Clock: $elapsedLabel")
            if (pitcherLines.isNotEmpty()) {
                appendLine("Official Pitch Counts:")
                pitcherLines.forEach { appendLine("  • $it") }
            }
        }.trim()

        return SuspendedGameBookmark(
            gameId = game.id,
            capturedAtLabel = capturedAt,
            dateIso = game.date,
            location = game.location,
            awayName = st.away.name,
            homeName = st.home.name,
            awayRuns = st.away.runs,
            homeRuns = st.home.runs,
            inningHalfLabel = innLabel,
            countAndOutsLabel = countOuts,
            runnersSummary = runnersText,
            currentBatterLabel = currBatter,
            nextDueAwayLabel = nextAway,
            nextDueHomeLabel = nextHome,
            pitchingLedgerLines = pitcherLines,
            elapsedClockLabel = elapsedLabel,
            shareableOfficialText = officialText,
        )
    }

    // =========================================================================
    // v19.0.0 (WAVE 2): 1-PAGE OPPONENT REMATCH SCOUTING CARD, OBR 6.03(b) &
    //                   RE-ENTRY GUARDRAILS, COURTESY RUNNER ELIGIBILITY, AND
    //                   INTERACTIVE DEFENSIVE SHIFT & OUTFIELD DEPTH ENGINE
    // =========================================================================

    /**
     * Builds a 1-Page Dugout Rematch Scouting Card for [opponentTeam] strictly from 100% real
     * prior games in [allGames]. Players with 0 prior PAs render honest `"—"` across all rate columns!
     */
    fun buildOpponentRematchScoutingCard(
        opponentTeam: TeamModel,
        allGames: List<GameModel>,
    ): OpponentRematchScoutingCard {
        val relevantGames = allGames.filter { g ->
            g.away.teamId == opponentTeam.id ||
                g.home.teamId == opponentTeam.id ||
                g.away.name.equals(opponentTeam.name, ignoreCase = true) ||
                g.home.name.equals(opponentTeam.name, ignoreCase = true)
        }

        class RematchAcc(
            val player: PlayerModel,
            var pa: Int = 0,
            var ab: Int = 0,
            var hits: Int = 0,
            var k: Int = 0,
            var twoStrikePas: Int = 0,
            var firstPitchTrackedPas: Int = 0,
            var firstPitchSwings: Int = 0,
            var leftBalls: Int = 0,
            var centerBalls: Int = 0,
            var rightBalls: Int = 0,
            var sb: Int = 0,
            var cs: Int = 0,
            var timesOn1BOr2B: Int = 0,
        )

        val accByPid = linkedMapOf<String, RematchAcc>()
        opponentTeam.players.forEach { pl ->
            accByPid[pl.id] = RematchAcc(pl)
        }

        fun findAcc(slot: LineupSlot?): RematchAcc? {
            if (slot == null) return null
            accByPid[slot.playerId]?.let { return it }
            return accByPid.values.firstOrNull {
                it.player.name.equals(slot.name.trim(), ignoreCase = true) ||
                    (it.player.number == slot.number && slot.number.isNotBlank())
            }
        }

        var totalTeamPa = 0

        relevantGames.forEach { g ->
            val oppSideKey = when {
                g.away.teamId == opponentTeam.id || g.away.name.equals(opponentTeam.name, ignoreCase = true) -> "away"
                else -> "home"
            }
            val running = mutableListOf<GameEvent>()
            var activePaBatterId = ""
            var sawZeroZeroPitch = false
            var swungOnZeroZero = false
            var reachedTwoStrikesInPa = false

            g.events.forEach { ev ->
                val snap = deriveGameState(g.copy(events = running.toList()))
                if (snap.offenseKey == oppSideKey) {
                    val cb = snap.currentBatter
                    if (cb != null && cb.playerId != activePaBatterId) {
                        activePaBatterId = cb.playerId
                        sawZeroZeroPitch = false
                        swungOnZeroZero = false
                        reachedTwoStrikesInPa = false
                    }
                    if (snap.strikes >= 2) reachedTwoStrikesInPa = true

                    if (ev.type == "PITCH") {
                        if (snap.balls == 0 && snap.strikes == 0 && !sawZeroZeroPitch) {
                            sawZeroZeroPitch = true
                            if (ev.call in setOf("SWINGING_STRIKE", "FOUL", "FOUL_BUNT")) {
                                swungOnZeroZero = true
                            }
                        }
                        // Check if this pitch itself completes a walk or strikeout
                        val snapNext = deriveGameState(g.copy(events = running + ev))
                        val paCompletedByPitch = snapNext.offenseKey != oppSideKey ||
                            snapNext.currentBatter?.playerId != cb?.playerId ||
                            (snapNext.balls == 0 && snapNext.strikes == 0 && (snap.balls == 3 || snap.strikes == 2))
                        if (paCompletedByPitch) {
                            findAcc(cb)?.let { acc ->
                                acc.pa += 1
                                totalTeamPa += 1
                                if (sawZeroZeroPitch) {
                                    acc.firstPitchTrackedPas += 1
                                    if (swungOnZeroZero) acc.firstPitchSwings += 1
                                }
                                if (ev.call in setOf("CALLED_STRIKE", "SWINGING_STRIKE") && snap.strikes == 2) {
                                    acc.ab += 1
                                    acc.k += 1
                                    acc.twoStrikePas += 1
                                } else if (ev.call == "BALL" && snap.balls == 3) {
                                    acc.timesOn1BOr2B += 1
                                    if (reachedTwoStrikesInPa) acc.twoStrikePas += 1
                                }
                            }
                            activePaBatterId = ""
                        }
                    } else if (ev.type == "PLAY") {
                        if (snap.balls == 0 && snap.strikes == 0 && !sawZeroZeroPitch && !ev.fromQuickMode) {
                            sawZeroZeroPitch = true
                            if (ev.code !in setOf("BB", "IBB", "HBP", "CI")) {
                                swungOnZeroZero = true
                            }
                        }
                        findAcc(cb)?.let { acc ->
                            acc.pa += 1
                            totalTeamPa += 1
                            if (sawZeroZeroPitch) {
                                acc.firstPitchTrackedPas += 1
                                if (swungOnZeroZero) acc.firstPitchSwings += 1
                            }
                            val isNonAb = ev.code in setOf("BB", "IBB", "HBP", "SAC", "SF", "CI")
                            if (!isNonAb) acc.ab += 1
                            if (ev.code in setOf("1B", "BUNT1B", "2B", "3B", "HR")) acc.hits += 1
                            if (ev.code in setOf("K", "KC", "D3K")) {
                                acc.k += 1
                                acc.twoStrikePas += 1
                            } else if (reachedTwoStrikesInPa) {
                                acc.twoStrikePas += 1
                            }
                            if (ev.batterTo in 1..2 && !ev.batterOut) {
                                acc.timesOn1BOr2B += 1
                            }

                            // Charted spray direction (only when sprayX or location was actually recorded!)
                            val sx = ev.sprayX ?: if (ev.location.isNotBlank()) {
                                defaultSprayCoordsForZone(ev.location, ev.code in setOf("2B", "3B", "HR"))?.first
                            } else null
                            if (sx != null && ev.code !in setOf("BB", "IBB", "HBP", "K", "KC", "D3K", "CI")) {
                                when {
                                    sx < 0.42f -> acc.leftBalls += 1
                                    sx > 0.58f -> acc.rightBalls += 1
                                    else -> acc.centerBalls += 1
                                }
                            }
                        }
                        activePaBatterId = ""
                    } else if (ev.type == "RUNNER_EVENT" && ev.action in setOf("SB", "CS")) {
                        ev.runnerMoves.forEach { mv ->
                            val occ = snap.bases[mv.from]
                            val rSlot = snap.offense.findPlayer(occ?.playerId)
                            findAcc(rSlot)?.let { acc ->
                                if (ev.action == "SB" && !mv.out) acc.sb += 1 else if (mv.out) acc.cs += 1
                            }
                        }
                    }
                }
                running.add(ev)
            }
        }

        val rows = accByPid.values.map { acc ->
            val pl = acc.player
            val avgTxt = if (acc.ab > 0) fmtRate(acc.hits.toDouble(), acc.ab.toDouble()) else "—"
            val bip = acc.leftBalls + acc.centerBalls + acc.rightBalls
            val isLefty = pl.bats.trim().uppercase() == "L"
            val pullCnt = if (isLefty) acc.rightBalls else acc.leftBalls
            val oppoCnt = if (isLefty) acc.leftBalls else acc.rightBalls
            val pullPct = if (bip > 0) ((pullCnt * 100.0) / bip).roundToInt() else 0
            val ctrPct = if (bip > 0) ((acc.centerBalls * 100.0) / bip).roundToInt() else 0
            val oppoPct = if (bip > 0) (100 - pullPct - ctrPct).coerceAtLeast(0) else 0

            val sprayLbl = when {
                bip == 0 -> "—"
                pullPct >= 55 -> if (isLefty) "Pull RF ($pullPct%)" else "Pull LF ($pullPct%)"
                oppoPct >= 50 -> if (isLefty) "Oppo LF ($oppoPct%)" else "Oppo RF ($oppoPct%)"
                ctrPct >= 50 -> "Middle ($ctrPct%)"
                else -> "All Fields"
            }

            val fpSwingTxt = if (acc.firstPitchTrackedPas > 0) {
                "${((acc.firstPitchSwings * 100.0) / acc.firstPitchTrackedPas).roundToInt()}%"
            } else "—"

            val twoKWhiffTxt = if (acc.twoStrikePas > 0) {
                "${((acc.k * 100.0) / acc.twoStrikePas).roundToInt()}%"
            } else "—"

            val stealTxt = when {
                acc.sb + acc.cs > 0 -> "${acc.sb}/${acc.sb + acc.cs} SB"
                acc.pa > 0 && acc.timesOn1BOr2B > 0 -> "0 Att"
                else -> "—"
            }

            val planCue = when {
                acc.pa == 0 -> "No prior at-bats recorded"
                acc.sb >= 2 && sprayLbl.startsWith("Pull") -> "$sprayLbl • High Steal Threat ($stealTxt)"
                acc.sb >= 2 -> "Hold Close on 1B ($stealTxt)"
                acc.firstPitchTrackedPas >= 2 && (acc.firstPitchSwings * 100) / acc.firstPitchTrackedPas >= 65 ->
                    "1st-Pitch Ambush ($fpSwingTxt) — Start Chase Edge"
                acc.twoStrikePas >= 2 && acc.k == 0 -> "Tough 2-Strike Contact • $sprayLbl"
                sprayLbl != "—" -> "Align: $sprayLbl"
                else -> "${acc.hits}-for-${acc.ab} in ${acc.pa} PA"
            }

            OpponentBatterRematchRow(
                playerId = pl.id,
                number = pl.number,
                name = pl.name,
                bats = pl.bats,
                primaryPos = pl.primaryPos.ifBlank { "UTIL" },
                pa = acc.pa,
                ab = acc.ab,
                hits = acc.hits,
                avgText = avgTxt,
                pullPct = pullPct,
                centerPct = ctrPct,
                oppoPct = oppoPct,
                sprayDirectionLabel = sprayLbl,
                firstPitchSwingPctText = fpSwingTxt,
                twoStrikeWhiffPctText = twoKWhiffTxt,
                stealGreenLightText = stealTxt,
                dugoutPlanNote = planCue,
            )
        }

        return OpponentRematchScoutingCard(
            teamId = opponentTeam.id,
            teamName = opponentTeam.name,
            shortName = opponentTeam.shortName,
            colorHex = opponentTeam.colorHex,
            priorGamesAnalysed = relevantGames.size,
            totalTrackedPa = totalTeamPa,
            rows = rows,
        )
    }

    /**
     * Evaluates Official Baseball / NFHS / Little League / Fastpitch DP-FLEX lineup substitution legality
     * so coaches get an instant rulebook warning before committing an illegal re-entry!
     */
    fun evaluateLineupSubLegality(
        game: GameModel,
        st: DerivedGameState,
        sideKey: String,
        slotIdx: Int,
        candidatePlayerId: String,
    ): LineupSubLegalityCheck {
        val side = if (sideKey == "away") st.away else st.home
        val setup = if (sideKey == "away") game.away else game.home
        val inActiveLineupIdx = side.lineup.indexOfFirst { it.playerId == candidatePlayerId }
        if (inActiveLineupIdx >= 0 && inActiveLineupIdx != slotIdx) {
            return LineupSubLegalityCheck(
                isAllowed = false,
                hasRulebookWarning = true,
                badgeText = "IN LINEUP (#${inActiveLineupIdx + 1})",
                warningExplanation = "Player is already active in batting order slot #${inActiveLineupIdx + 1}.",
            )
        }

        val origStarterSlot = setup.lineup.indexOfFirst { it.playerId == candidatePlayerId }
        val enteredAsSubBefore = game.events.any { ev ->
            (ev.type == "LINEUP_SUB" && ev.side == sideKey && ev.subPlayer?.playerId == candidatePlayerId) ||
                (ev.type == "RUNNER_EVENT" && ev.action == "PINCH_RUNNER" && ev.replacementPlayerId == candidatePlayerId)
        }
        val wasRemovedFromLineup = candidatePlayerId in side.burnedIds ||
            (inActiveLineupIdx < 0 && (origStarterSlot >= 0 || enteredAsSubBefore))

        if (wasRemovedFromLineup && !st.rules.allowReEntry) {
            return LineupSubLegalityCheck(
                isAllowed = false,
                hasRulebookWarning = true,
                badgeText = "ILLEGAL RE-ENTRY",
                warningExplanation = "Rulebook Block: Re-entry is disabled for this ruleset (MLB/MiLB/OBR) and this player was already removed.",
            )
        }

        if (wasRemovedFromLineup && st.rules.allowReEntry && st.rules.lineupMode != "continuous") {
            if (origStarterSlot < 0) {
                return LineupSubLegalityCheck(
                    isAllowed = true,
                    hasRulebookWarning = true,
                    badgeText = "⚠ SUB RE-ENTRY",
                    warningExplanation = "NFHS / Youth Re-Entry Warning: Only original starters may re-enter after being removed; non-starters burn once.",
                )
            } else if (origStarterSlot != slotIdx) {
                return LineupSubLegalityCheck(
                    isAllowed = true,
                    hasRulebookWarning = true,
                    badgeText = "⚠ ORIG SLOT #${origStarterSlot + 1}",
                    warningExplanation = "Re-Entry Slot Rule: Returning starter must re-enter into their original batting order slot (#${origStarterSlot + 1}), not slot #${slotIdx + 1}.",
                )
            } else {
                return LineupSubLegalityCheck(
                    isAllowed = true,
                    hasRulebookWarning = false,
                    badgeText = "✓ STARTER RE-ENTRY",
                    warningExplanation = "Legal starter re-entry into original batting slot #${origStarterSlot + 1}.",
                )
            }
        }

        if (st.rules.lineupMode == "dpflex") {
            val candSlot = side.roster.find { it.playerId == candidatePlayerId }
            if (candSlot?.isFlexOnly == true) {
                return LineupSubLegalityCheck(
                    isAllowed = true,
                    hasRulebookWarning = false,
                    badgeText = "FLEX → DP SLOT",
                    warningExplanation = "Fastpitch DP/FLEX: Putting the FLEX into the DP's batting slot compresses the active lineup from 10 to 9 until the DP re-enters.",
                )
            }
        }

        return LineupSubLegalityCheck(
            isAllowed = true,
            hasRulebookWarning = false,
            badgeText = "✓ LEGAL SUB",
            warningExplanation = "",
        )
    }

    /**
     * Exact OBR 6.03(b) / Little League 6.07 / NFHS 7-1-2 Batting-Out-of-Order (BOO) Appeal Resolver!
     */
    fun resolveBattingOutOfOrderAppeal(
        st: DerivedGameState,
        improperSlotIdx: Int,
        timing: String, // "DURING_AB" | "APPEALED_BEFORE_NEXT_PITCH" | "AFTER_NEXT_PITCH"
    ): BattingOutOfOrderResolution {
        val lineup = st.offense.lineup
        val size = lineup.size.coerceAtLeast(1)
        val properIdx = st.offense.batterIdx % size
        val impIdx = improperSlotIdx.coerceIn(0, size - 1)
        val properPl = lineup.getOrNull(properIdx)
        val impPl = lineup.getOrNull(impIdx)

        val properLbl = properPl?.let { "Slot #${properIdx + 1} (#${it.number} ${it.name})" } ?: "Slot #${properIdx + 1}"
        val impLbl = impPl?.let { "Slot #${impIdx + 1} (#${it.number} ${it.name})" } ?: "Slot #${impIdx + 1}"

        return when (timing) {
            "DURING_AB" -> {
                BattingOutOfOrderResolution(
                    properSlotIdx = properIdx,
                    properBatterLabel = properLbl,
                    improperSlotIdx = impIdx,
                    improperBatterLabel = impLbl,
                    timing = timing,
                    recordProperBatterOut = false,
                    nextProperSlotIdx = properIdx,
                    nextProperBatterLabel = properLbl,
                    rulingHeadline = "NO OUT — Proper Batter Takes Over ${st.balls}-${st.strikes} Count",
                    rulingExplanation = "OBR 6.03(b)(1): Discovered mid-at-bat! $properLbl steps into the box immediately and assumes the existing ${st.balls}-${st.strikes} count. Any stolen base or wild pitch advance during the improper AB stays legal.",
                )
            }
            "AFTER_NEXT_PITCH" -> {
                val legalizedNextIdx = (impIdx + 1) % size
                val nextPl = lineup.getOrNull(legalizedNextIdx)
                val nextLbl = nextPl?.let { "Slot #${legalizedNextIdx + 1} (#${it.number} ${it.name})" } ?: "Slot #${legalizedNextIdx + 1}"
                BattingOutOfOrderResolution(
                    properSlotIdx = properIdx,
                    properBatterLabel = properLbl,
                    improperSlotIdx = impIdx,
                    improperBatterLabel = impLbl,
                    timing = timing,
                    recordProperBatterOut = false,
                    nextProperSlotIdx = legalizedNextIdx,
                    nextProperBatterLabel = nextLbl,
                    rulingHeadline = "APPEAL TOO LATE — Improper Batter Legalized!",
                    rulingExplanation = "OBR 6.03(b)(3): Once a pitch or play has been made after the improper AB, $impLbl's turn at bat becomes completely legal! The batting order now continues with $nextLbl.",
                )
            }
            else -> { // APPEALED_BEFORE_NEXT_PITCH
                val nextAfterProperIdx = (properIdx + 1) % size
                val nextPl = lineup.getOrNull(nextAfterProperIdx)
                val nextLbl = nextPl?.let { "Slot #${nextAfterProperIdx + 1} (#${it.number} ${it.name})" } ?: "Slot #${nextAfterProperIdx + 1}"
                BattingOutOfOrderResolution(
                    properSlotIdx = properIdx,
                    properBatterLabel = properLbl,
                    improperSlotIdx = impIdx,
                    improperBatterLabel = impLbl,
                    timing = "APPEALED_BEFORE_NEXT_PITCH",
                    recordProperBatterOut = true,
                    nextProperSlotIdx = nextAfterProperIdx,
                    nextProperBatterLabel = nextLbl,
                    rulingHeadline = "PROPER BATTER OUT ($properLbl) • Next Up: $nextLbl",
                    rulingExplanation = "OBR 6.03(b)(2) / LL 6.07: Defense appealed after $impLbl finished batting but BEFORE the next pitch. The PROPER batter ($properLbl) is declared OUT, all advances caused by $impLbl's batted ball/walk are nullified, and the batter immediately following the PROPER batter ($nextLbl) bats next!",
                )
            }
        }
    }

    /**
     * Evaluates Courtesy Runner (`CR` for Pitcher/Catcher) & Pinch Runner (`PR`) eligibility
     * for the runner currently occupying [baseNum], identifying the Last Batted Out (for Continuous lineups)
     * and Unused Bench Subs (for NFHS / Standard 9 / DP-FLEX lineups).
     */
    fun buildRunnerReplacementOptions(
        game: GameModel,
        st: DerivedGameState,
        baseNum: Int,
    ): RunnerReplacementGuidance {
        val occ = st.bases[baseNum]
        val runner = occ?.let { st.offense.findPlayer(it.playerId) }
        val offenseDef = st.offense.defense
        val runnerRole = when (occ?.playerId) {
            offenseDef["P"] -> "P"
            offenseDef["C"] -> "C"
            else -> ""
        }
        val isBattery = runnerRole in setOf("P", "C") && st.rules.courtesyRunner && !st.rules.proRules

        val activeOnBases = st.bases.values.mapNotNull { it?.playerId }.toSet()
        val activeBatteryIds = setOfNotNull(offenseDef["P"], offenseDef["C"])
        val activeLineupIds = st.offense.lineup.map { it.playerId }.toSet()

        // Walk backward through game.events to find the Offense's Last Recorded Out AND any prior CR usage!
        var lastOutPid: String? = null
        val crUsedForRoles = mutableMapOf<String, MutableSet<String>>() // repPid -> setOf("P", "C")
        val running = mutableListOf<GameEvent>()
        game.events.forEach { ev ->
            val snap = deriveGameState(game.copy(events = running.toList()))
            if (snap.offenseKey == st.offenseKey) {
                if (ev.type == "PLAY") {
                    if (ev.batterOut) {
                        lastOutPid = snap.currentBatter?.playerId ?: lastOutPid
                    }
                    ev.runnerMoves.filter { it.out }.forEach { mv ->
                        lastOutPid = snap.bases[mv.from]?.playerId ?: lastOutPid
                    }
                } else if (ev.type == "PITCH" && ev.call in setOf("CALLED_STRIKE", "SWINGING_STRIKE") && snap.strikes == 2) {
                    lastOutPid = snap.currentBatter?.playerId ?: lastOutPid
                } else if (ev.type == "RUNNER_EVENT") {
                    ev.runnerMoves.filter { it.out }.forEach { mv ->
                        lastOutPid = snap.bases[mv.from]?.playerId ?: lastOutPid
                    }
                    if (ev.action == "COURTESY_RUNNER" && ev.replacementPlayerId.isNotBlank()) {
                        val origRunnerPid = snap.bases[ev.base]?.playerId
                        val origRole = when (origRunnerPid) {
                            snap.offense.defense["P"] -> "P"
                            snap.offense.defense["C"] -> "C"
                            else -> "CR"
                        }
                        crUsedForRoles.getOrPut(ev.replacementPlayerId) { mutableSetOf() }.add(origRole)
                    }
                }
            }
            running.add(ev)
        }

        val isContinuous = st.rules.lineupMode == "continuous"
        val origOffenseStarterIds = (if (st.offenseKey == "away") game.away else game.home).lineup.map { it.playerId }.toSet()
        val enteredLineupIds = game.events.mapNotNull { ev ->
            when {
                ev.type == "LINEUP_SUB" && ev.side == st.offenseKey -> ev.subPlayer?.playerId
                ev.type == "RUNNER_EVENT" && ev.action == "PINCH_RUNNER" -> ev.replacementPlayerId.ifBlank { null }
                else -> null
            }
        }.toSet()
        val candidates = st.offense.roster
            .filter { p -> p.playerId != occ?.playerId && p.playerId !in activeOnBases }
            .map { p ->
                val isOtherBattery = p.playerId in activeBatteryIds
                val priorCrRoles = crUsedForRoles[p.playerId].orEmpty()
                val ranForOtherBattery = (runnerRole == "P" && "C" in priorCrRoles) || (runnerRole == "C" && "P" in priorCrRoles)
                val unusedBenchSub = p.playerId !in activeLineupIds &&
                    p.playerId !in st.offense.burnedIds &&
                    p.playerId !in origOffenseStarterIds &&
                    p.playerId !in enteredLineupIds
                val isLastOut = p.playerId == lastOutPid

                val (crOk, isRec, crBadge) = when {
                    !isBattery -> Triple(false, false, "")
                    isOtherBattery -> Triple(false, false, "Active P/C")
                    ranForOtherBattery -> Triple(false, false, "Used CR for ${if (runnerRole == "P") "C" else "P"}")
                    isContinuous && isLastOut -> Triple(true, true, "★ LAST OUT (Rulebook CR)")
                    isContinuous -> Triple(true, false, "Roster CR")
                    unusedBenchSub -> Triple(true, true, "★ UNUSED SUB (NFHS/Travel CR)")
                    p.playerId !in activeLineupIds && st.rules.allowReEntry -> Triple(true, false, "Bench CR")
                    else -> Triple(false, false, "In Lineup")
                }

                val prOk = p.playerId !in activeLineupIds && (st.rules.allowReEntry || p.playerId !in st.offense.burnedIds)

                RunnerReplacementCandidate(
                    player = p,
                    crEligible = crOk,
                    isRecommendedCr = isRec,
                    crBadgeText = crBadge,
                    prEligible = prOk,
                )
            }
            .sortedWith(
                compareByDescending<RunnerReplacementCandidate> { it.isRecommendedCr }
                    .thenByDescending { it.crEligible }
                    .thenByDescending { it.prEligible }
                    .thenBy { it.player.number.toIntOrNull() ?: 99 }
            )

        val banner = when {
            !isBattery -> "Standard Baserunner — select Pinch Runner to substitute batting slot."
            isContinuous -> {
                val twoOutNote = if (st.outs == 2) "2 Outs Active ✓" else "${st.outs} Outs (Note: LL Rule 7.14 requires 2 outs for CR; USSSA allows anytime)"
                "Courtesy Runner Eligible ($runnerRole on ${baseNum}B • $twoOutNote) — Continuous Order uses Last Batted Out!"
            }
            else -> "Courtesy Runner Eligible ($runnerRole on ${baseNum}B) — NFHS / Travel uses Unused Bench Sub without burning starter!"
        }

        return RunnerReplacementGuidance(
            runnerOnBase = runner,
            runnerDefensiveRole = runnerRole,
            isBatteryCourtesyEligible = isBattery,
            ruleSummaryBanner = banner,
            candidates = candidates.filter { it.crEligible || it.prEligible },
        )
    }

    /**
     * Builds an Interactive Defensive Shift & Outfield Depth Card combining live game state (`outs`, `inning`,
     * `bases`, `scoreDiff`) with the current batter's 100% real historical spray chart (`0` invented dots!).
     */
    fun buildDefensivePositioningCard(
        st: DerivedGameState,
        allGames: List<GameModel>,
    ): DefensivePositioningCard {
        val cb = st.currentBatter
        val spray = if (cb != null) collectBatterSprayTendency(cb.playerId, allGames) else {
            SprayTendencySummary(emptyList(), 0, 0, 0, "No charted balls in play yet")
        }
        val hasRealSpray = spray.points.isNotEmpty()
        val r1 = st.bases[1] != null
        val r2 = st.bases[2] != null
        val r3 = st.bases[3] != null
        val isLateInning = st.inning >= (st.regInnings - 1).coerceAtLeast(3)
        val defLead = if (st.defenseKey == "home") st.home.runs - st.away.runs else st.away.runs - st.home.runs

        // Standard baseline normalized coordinates matching FieldOps & FieldCast diamond
        val coords = mutableMapOf(
            "P" to (0.50f to 0.62f),
            "C" to (0.50f to 0.85f),
            "1B" to (0.71f to 0.56f),
            "2B" to (0.59f to 0.41f),
            "SS" to (0.41f to 0.41f),
            "3B" to (0.29f to 0.56f),
            "LF" to (0.23f to 0.25f),
            "CF" to (0.50f to 0.17f),
            "RF" to (0.77f to 0.25f),
        )

        // 1. Situational Infield Alignment
        val infieldAlign: String
        val infieldReason: String
        when {
            r3 && st.outs < 2 && defLead in 0..1 && isLateInning -> {
                infieldAlign = "INFIELD IN (Cut Winning/Tying Run at Plate)"
                infieldReason = "Winning/tying run on 3B with < 2 outs late — draw IF onto grass edge to cut R3 at Home."
                coords["3B"] = 0.34f to 0.62f
                coords["SS"] = 0.44f to 0.49f
                coords["2B"] = 0.56f to 0.49f
                coords["1B"] = 0.66f to 0.62f
            }
            r1 && !r3 && st.outs < 2 -> {
                infieldAlign = "DOUBLE-PLAY DEPTH (Pinch Middle)"
                infieldReason = "Force at 2B with < 2 outs — pinch SS & 2B 2 steps toward bag for quick 6-4-3 / 4-6-3 turn; 1B holds R1."
                coords["1B"] = 0.70f to 0.58f
                coords["2B"] = 0.55f to 0.39f
                coords["SS"] = 0.45f to 0.39f
            }
            (r1 || r2) && st.outs == 0 && defLead in -1..1 && st.strikes < 2 -> {
                infieldAlign = "CORNERS IN / BUNT ALERT"
                infieldReason = "0 outs in a 1-run/tie game with < 2 strikes — 3B & 1B creep in for sac bunt; 2B ready to cover 1B."
                coords["3B"] = 0.33f to 0.64f
                coords["1B"] = 0.67f to 0.64f
                coords["2B"] = 0.63f to 0.45f
            }
            hasRealSpray && spray.pullLeftPct >= 58 -> {
                infieldAlign = "SHADE LEFT SIDE (${spray.pullLeftPct}% Left Spray)"
                infieldReason = "Real spray history shows ${spray.pullLeftPct}% of balls in play to the left side — shade 3B line & SS into 5.5 hole."
                coords["3B"] = 0.27f to 0.55f
                coords["SS"] = 0.37f to 0.42f
                coords["2B"] = 0.53f to 0.40f
            }
            hasRealSpray && spray.rightPct >= 58 -> {
                infieldAlign = "SHADE RIGHT SIDE (${spray.rightPct}% Right Spray)"
                infieldReason = "Real spray history shows ${spray.rightPct}% to the right side — shade 2B into 3-4 hole & SS near 2B."
                coords["SS"] = 0.47f to 0.40f
                coords["2B"] = 0.63f to 0.42f
                coords["1B"] = 0.73f to 0.55f
            }
            else -> {
                infieldAlign = "STANDARD HONEST INFIELD"
                infieldReason = if (hasRealSpray) {
                    "Balanced real spray (${spray.pullLeftPct}% L / ${spray.centerPct}% C / ${spray.rightPct}% R) — play honest depth."
                } else {
                    "No prior spray data on batter — play honest standard infield depth."
                }
            }
        }

        // 2. Situational Outfield Depth
        val outfieldAlign: String
        when {
            isLateInning && defLead in 1..2 && st.outs == 2 && !r2 && !r3 -> {
                outfieldAlign = "NO-DOUBLES DEEP & GUARD FOUL LINES"
                coords["LF"] = 0.18f to 0.19f
                coords["CF"] = 0.50f to 0.12f
                coords["RF"] = 0.82f to 0.19f
            }
            (r2 || r3) && st.outs < 2 && defLead == 0 && st.inning >= st.regInnings -> {
                outfieldAlign = "SHALLOW DO-OR-DIE THROW HOME"
                coords["LF"] = 0.25f to 0.31f
                coords["CF"] = 0.50f to 0.24f
                coords["RF"] = 0.75f to 0.31f
            }
            hasRealSpray && spray.pullLeftPct >= 58 -> {
                outfieldAlign = "SHADE LCF & LF LINE"
                coords["LF"] = 0.19f to 0.23f
                coords["CF"] = 0.43f to 0.17f
                coords["RF"] = 0.73f to 0.26f
            }
            hasRealSpray && spray.rightPct >= 58 -> {
                outfieldAlign = "SHADE RCF & RF LINE"
                coords["LF"] = 0.27f to 0.26f
                coords["CF"] = 0.57f to 0.17f
                coords["RF"] = 0.81f to 0.23f
            }
            else -> {
                outfieldAlign = "STANDARD OUTFIELD DEPTH"
            }
        }

        val basesLbl = listOfNotNull(
            if (r1) "1B" else null,
            if (r2) "2B" else null,
            if (r3) "3B" else null,
        ).joinToString(", ").ifBlank { "Bases Empty" }

        return DefensivePositioningCard(
            batterLabel = cb?.let { "#${it.number} ${it.name}" } ?: "Current Batter",
            batterHand = cb?.bats ?: "R",
            situationLabel = "${if (st.half == "top") "▲" else "▼"}${st.inning} • ${st.outs} Outs • $basesLbl • Count ${st.balls}-${st.strikes}",
            infieldAlignment = infieldAlign,
            outfieldAlignment = outfieldAlign,
            coachingRationale = infieldReason,
            hasRealSprayHistory = hasRealSpray,
            spraySummaryText = spray.shadeAdvice,
            defenderNormalizedCoords = coords,
            historicalSprayPoints = spray.points,
        )
    }

    // =========================================================================
    // v21.0.0 (WAVE 4): HIGHLIGHT CLIP TRIMMING, DUAL-VIDEO MECHANICS SYNC MATH,
    //                   FINAL SCORE & TOP PERFORMERS POSTER, TRADING CARD DATA,
    //                   AND SPOKEN RADIO BOX-SCORE RECAP SCRIPT
    // =========================================================================

    /**
     * Computes a clean `[startMs .. endMs]` trim window around a user's `★ Mark Highlight` tap
     * (default: 10 seconds before tap through 4 seconds after tap, clamped safely to `[0 .. totalDurationMs]`).
     */
    fun computeHighlightClipWindow(
        markElapsedMs: Long,
        totalDurationMs: Long = 0L,
        preRollMs: Long = 10_000L,
        postRollMs: Long = 4_000L,
    ): Pair<Long, Long> {
        val safeMark = markElapsedMs.coerceAtLeast(0L)
        val rawStart = (safeMark - preRollMs.coerceAtLeast(1_000L)).coerceAtLeast(0L)
        var rawEnd = safeMark + postRollMs.coerceAtLeast(1_000L)
        if (totalDurationMs > 0L) {
            rawEnd = rawEnd.coerceAtMost(totalDurationMs)
        }
        if (rawEnd <= rawStart + 1_000L) {
            rawEnd = if (totalDurationMs > 0L) totalDurationMs.coerceAtLeast(rawStart + 1_000L) else rawStart + 4_000L
        }
        return rawStart to rawEnd
    }

    /**
     * Pure deterministic phase-lock calculator for Dual-Video Split-Screen Mechanics Sync (`Baseline vs. Today`).
     * Aligns Clip B's playhead so `anchorBMs` (Today's foot plant / contact) matches `anchorAMs` (Baseline's foot plant / contact)
     * frame-for-frame!
     */
    fun computeSyncedClipBPositionMs(
        posAMs: Int,
        anchorAMs: Int,
        anchorBMs: Int,
        durationBMs: Int,
    ): Int {
        val deltaFromSync = posAMs - anchorAMs
        val maxB = durationBMs.coerceAtLeast(100)
        return (anchorBMs + deltaFromSync).coerceIn(0, maxB)
    }

    /**
     * Captures the exact live broadcast scorebug state when `★ Mark Highlight` is tapped in the CameraX viewfinder.
     */
    fun buildHighlightBookmarkFromState(
        gameId: String,
        st: DerivedGameState,
        videoUri: String,
        markElapsedMs: Long,
        customNote: String = "",
    ): HighlightBookmarkEntry {
        val (startMs, endMs) = computeHighlightClipWindow(markElapsedMs)
        val innLbl = if (st.isOver) "FINAL" else "${if (st.half == "top") "▲" else "▼"} ${st.inning}"
        val cntLbl = "${st.balls}-${st.strikes} • ${st.outs} OUT"
        val batTxt = st.currentBatter?.let { "AB: #${it.number} ${it.name.substringAfterLast(' ')}" }.orEmpty()
        val pitTxt = st.currentPitcher?.let { "P: #${it.number} ${it.name.substringAfterLast(' ')} (${st.currentPitcherStats?.pitches ?: 0}P)" }.orEmpty()
        val ticker = listOf(batTxt, pitTxt).filter { it.isNotBlank() }.joinToString("  •  ")
        val defaultTitle = customNote.ifBlank {
            val who = st.currentBatter?.let { "#${it.number} ${it.name}" } ?: "${st.away.shortName}@${st.home.shortName}"
            "$innLbl • $who (${st.away.shortName} ${st.away.runs}-${st.home.runs} ${st.home.shortName})"
        }
        return HighlightBookmarkEntry(
            id = "hl_${System.currentTimeMillis()}_${(markElapsedMs % 1000L)}",
            gameId = gameId,
            videoUri = videoUri,
            startMs = startMs,
            endMs = endMs,
            label = defaultTitle,
            awayShort = st.away.shortName,
            awayColorHex = st.away.colorHex,
            awayRuns = st.away.runs,
            homeShort = st.home.shortName,
            homeColorHex = st.home.colorHex,
            homeRuns = st.home.runs,
            inningLabel = innLbl,
            countOutsLabel = cntLbl,
            b1 = st.bases[1] != null,
            b2 = st.bases[2] != null,
            b3 = st.bases[3] != null,
            batterPitcherTicker = ticker,
        )
    }

    /**
     * Builds the 100% real-data model for the `1080x1350` Broadcast Post-Game "Final Score & Top Performers"
     * Social Poster (`"—"` when pitching decision or untracked innings don't exist — zero invented stats!).
     */
    fun buildFinalScorePosterSummary(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
        awayTeam: TeamModel? = null,
        homeTeam: TeamModel? = null,
    ): FinalScorePosterSummary {
        val statusBanner = if (st.isOver) {
            st.endReason.ifBlank { "FINAL SCORE" }.uppercase()
        } else {
            "LIVE • ${if (st.half == "top") "TOP" else "BOT"} ${st.inning}"
        }
        val dateVenue = listOf(game.date, game.location).filter { it.isNotBlank() }.joinToString("  •  ")

        val maxInn = max(st.regInnings, st.maxInning).coerceIn(1, 12)
        val innNums = (1..maxInn).toList()
        val awayInns = innNums.map { i ->
            st.away.inningRuns[i]?.toString() ?: if (i < st.inning || st.isOver) "0" else "—"
        }
        val homeInns = innNums.map { i ->
            if (st.isOver && i == maxInn && st.half == "bottom" && st.home.runs > st.away.runs && st.home.inningRuns[i] == null) {
                "X"
            } else {
                st.home.inningRuns[i]?.toString() ?: if (i < st.inning || (st.isOver && st.home.runs <= st.away.runs)) "0" else "—"
            }
        }

        // Resolve real photo URIs from saved TeamModels when available
        val photoLookup = buildMap {
            awayTeam?.players?.forEach { if (it.photoUri.isNotBlank()) put(it.id, it.photoUri) }
            homeTeam?.players?.forEach { if (it.photoUri.isNotBlank()) put(it.id, it.photoUri) }
        }

        // Real Winning / Losing / Top Pitching Decision Line (never invents decisions on 0-0 / unscored games!)
        val awayWon = st.away.runs > st.home.runs
        val homeWon = st.home.runs > st.away.runs
        val winSide = when {
            awayWon -> st.away
            homeWon -> st.home
            else -> null
        }
        val loseSide = when {
            awayWon -> st.home
            homeWon -> st.away
            else -> null
        }
        val winPitcher = winSide?.pitcherOrder
            ?.mapNotNull { winSide.pitcherStats[it] }
            ?.filter { it.outsRecorded > 0 }
            ?.maxByOrNull { it.outsRecorded * 3 + it.k }
        val losePitcher = loseSide?.pitcherOrder
            ?.mapNotNull { loseSide.pitcherStats[it] }
            ?.filter { it.outsRecorded > 0 }
            ?.maxByOrNull { it.r * 3 + it.outsRecorded }

        val decisionLine = when {
            winPitcher != null && losePitcher != null && st.isOver ->
                "W: #${winPitcher.number} ${winPitcher.name} (${formatIp(winPitcher.outsRecorded)} IP, ${winPitcher.k} K)  •  L: #${losePitcher.number} ${losePitcher.name}"
            winPitcher != null ->
                "TOP ARM (${winSide.shortName}): #${winPitcher.number} ${winPitcher.name} — ${formatIp(winPitcher.outsRecorded)} IP, ${winPitcher.k} K, ${winPitcher.er} ER"
            else -> "—"
        }

        // Top 3 Real Performers across both batting and pitching (strictly real non-zero production!)
        val candidates = mutableListOf<FinalScorePerformerRow>()
        listOf(st.away, st.home).forEach { side ->
            side.batterStats.values.forEach { b ->
                val score = b.hr * 12 + b.triples * 8 + b.doubles * 6 + b.h * 5 + b.rbi * 4 + b.r * 2 + b.sb * 2 + b.bb
                if (b.h > 0 || b.rbi > 0 || b.r > 0 || b.sb > 0) {
                    val bits = buildList {
                        add("${b.h}-for-${b.ab}")
                        if (b.hr > 0) add("${b.hr} HR")
                        if (b.triples > 0) add("${b.triples} 3B")
                        if (b.doubles > 0) add("${b.doubles} 2B")
                        if (b.rbi > 0) add("${b.rbi} RBI")
                        if (b.r > 0) add("${b.r} R")
                        if (b.sb > 0) add("${b.sb} SB")
                    }
                    candidates.add(
                        FinalScorePerformerRow(
                            playerId = b.playerId,
                            number = b.number,
                            name = b.name,
                            teamShort = side.shortName,
                            colorHex = side.colorHex,
                            photoUri = photoLookup[b.playerId].orEmpty(),
                            roleBadge = "${side.shortName} BAT",
                            statLine = bits.joinToString(" • "),
                            impactScore = score,
                        )
                    )
                }
            }
            side.pitcherOrder.mapNotNull { side.pitcherStats[it] }.forEach { p ->
                if (p.outsRecorded >= 3 || p.k >= 2) {
                    val score = p.outsRecorded * 3 + p.k * 3 - p.er * 4
                    val bits = buildList {
                        add("${formatIp(p.outsRecorded)} IP")
                        add("${p.k} K")
                        add("${p.er} ER")
                        add("${p.h} H")
                        if (p.pitches > 0) add("${p.pitches} P")
                    }
                    candidates.add(
                        FinalScorePerformerRow(
                            playerId = p.playerId,
                            number = p.number,
                            name = p.name,
                            teamShort = side.shortName,
                            colorHex = side.colorHex,
                            photoUri = photoLookup[p.playerId].orEmpty(),
                            roleBadge = "${side.shortName} ARM",
                            statLine = bits.joinToString(" • "),
                            impactScore = score,
                        )
                    )
                }
            }
        }

        val top3 = candidates
            .sortedByDescending { it.impactScore }
            .distinctBy { it.playerId }
            .take(3)

        return FinalScorePosterSummary(
            statusBanner = statusBanner,
            dateAndVenue = dateVenue,
            awayName = st.away.name,
            awayShort = st.away.shortName,
            awayColorHex = st.away.colorHex,
            awayRuns = st.away.runs,
            awayHits = st.away.hits,
            awayErrors = st.away.errors,
            homeName = st.home.name,
            homeShort = st.home.shortName,
            homeColorHex = st.home.colorHex,
            homeRuns = st.home.runs,
            homeHits = st.home.hits,
            homeErrors = st.home.errors,
            inningNumbers = innNums,
            awayInningRuns = awayInns,
            homeInningRuns = homeInns,
            pitchingDecisionLine = decisionLine,
            topPerformers = top3,
        )
    }

    /**
     * Builds verified front-and-back Youth Baseball/Softball Trading Card data strictly from real scored games.
     * Shows honest `"—"` for any stat category with `0` chances / `0` AB / `0` IP — zero artificial numbers!
     */
    fun buildTradingCardData(
        player: PlayerModel,
        team: TeamModel,
        allGames: List<GameModel>,
    ): TradingCardData {
        val summary = aggregateTeamSeasonStats(team, allGames)
        val bRow = summary.battingRows.find { it.playerId == player.id }
        val pRow = summary.pitchingRows.find { it.playerId == player.id }
        val dRow = summary.defensiveRows.find { it.playerId == player.id }
        val spray = collectBatterSprayTendency(player.id, allGames)

        val hasBat = bRow != null && bRow.pa > 0
        val hasAb = bRow != null && bRow.ab > 0
        val hasPit = pRow != null && pRow.app > 0 && pRow.ip != "0.0"
        val hasDef = dRow != null && dRow.totalChances > 0

        return TradingCardData(
            playerId = player.id,
            number = player.number,
            name = player.name,
            teamName = team.name,
            teamShort = team.shortName,
            divisionLabel = team.division.ifBlank { team.sport.uppercase() },
            colorHex = team.colorHex,
            posBadge = listOf(player.primaryPos, player.secondaryPos).filter { it.isNotBlank() }.joinToString("/").ifBlank { "UTIL" },
            batsThrows = "B/T: ${player.bats}/${player.throwsHand}",
            ageLabel = if (player.age > 0) "Age ${player.age}" else "—",
            photoUri = player.photoUri,
            gpText = if (hasBat || hasPit) "${max(bRow?.gp ?: 0, pRow?.app ?: 0)}" else "—",
            avgText = if (hasAb) bRow!!.avg else "—",
            obpText = if (hasBat) bRow!!.obp else "—",
            slgText = if (hasAb) bRow!!.slg else "—",
            opsText = if (hasBat) bRow!!.ops else "—",
            hitsText = if (hasBat) "${bRow!!.h}" else "—",
            hrText = if (hasBat) "${bRow!!.hr}" else "—",
            rbiText = if (hasBat) "${bRow!!.rbi}" else "—",
            sbText = if (hasBat) "${bRow!!.sb}" else "—",
            fpctText = if (hasDef) dRow!!.fpct else "—",
            ipText = if (hasPit) pRow!!.ip else "—",
            eraText = if (hasPit) pRow!!.era else "—",
            pitchKText = if (hasPit) "${pRow!!.k}" else "—",
            characterMotto = "Hustle • Sportsmanship • Team First",
            sprayPoints = spray.points,
        )
    }

    /**
     * Builds a ~45-second Spoken Post-Game Radio Box-Score Recap script narrated directly from the real play log,
     * final line score, and biggest win-probability swing (`0` invented stats!).
     */
    fun buildSpokenRadioRecapScript(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
    ): SpokenRadioRecap {
        val venuePhrase = if (game.location.isNotBlank()) " from ${game.location}" else " from the ballpark"
        if (st.playLog.isEmpty()) {
            val preScript = "Welcome to Diamond Scorekeeper Radio$venuePhrase! ${st.away.name} and ${st.home.name} are lined up and ready for first pitch on ${game.date}. Score remain zero to zero as we await live play-by-play action."
            return SpokenRadioRecap(
                headline = "${st.away.shortName} vs ${st.home.shortName} Pre-Game Broadcast",
                estimatedDurationSec = 15,
                segments = listOf(preScript),
                fullScript = preScript,
            )
        }

        val poster = buildFinalScorePosterSummary(game, st)
        val wpGraph = buildWinProbGameGraph(game)
        val segments = mutableListOf<String>()

        // 1. Broadcast Intro & Scoreboard Lead
        val lead = when {
            st.isOver && st.away.runs > st.home.runs ->
                "Welcome inside the Diamond Scorekeeper broadcast booth$venuePhrase! That's a final on ${game.date}: ${st.away.name} defeat ${st.home.name}, ${st.away.runs} to ${st.home.runs}."
            st.isOver && st.home.runs > st.away.runs ->
                "Welcome inside the Diamond Scorekeeper broadcast booth$venuePhrase! That's a final on ${game.date}: ${st.home.name} top ${st.away.name}, ${st.home.runs} to ${st.away.runs}."
            st.isOver ->
                "Welcome inside the Diamond Scorekeeper broadcast booth$venuePhrase! After full play on ${game.date}, ${st.away.name} and ${st.home.name} finish deadlocked at ${st.away.runs} apiece."
            else ->
                "Live update from the Diamond Scorekeeper broadcast booth$venuePhrase! In the ${if (st.half == "top") "top" else "bottom"} of inning ${st.inning}, ${st.away.name} have ${st.away.runs} and ${st.home.name} have ${st.home.runs}."
        }
        segments.add(lead)

        // 2. Official R-H-E Line Score
        segments.add(
            "Checking the official line score: ${st.away.name} tallied ${st.away.runs} ${if (st.away.runs == 1) "run" else "runs"} on ${st.away.hits} ${if (st.away.hits == 1) "hit" else "hits"} with ${st.away.errors} ${if (st.away.errors == 1) "error" else "errors"}, while ${st.home.name} posted ${st.home.runs} ${if (st.home.runs == 1) "run" else "runs"} on ${st.home.hits} ${if (st.home.hits == 1) "hit" else "hits"} and ${st.home.errors} ${if (st.home.errors == 1) "error" else "errors"}."
        )

        // 3. Biggest Win-Probability Turning Point
        wpGraph.biggestSwing?.takeIf { abs(it.swingDeltaPct) >= 5 }?.let { sw ->
            val cleanPlay = sw.playSummary.replace("#", "number ").replace("▲", "Top ").replace("▼", "Bottom ")
            segments.add(
                "The biggest turning point came in ${sw.inningLabel.replace("▲", "the top of ").replace("▼", "the bottom of ")}, shifting win expectancy by ${abs(sw.swingDeltaPct)} percent on ${cleanPlay}."
            )
        }

        // 4. Real Top Performers & Pitching Decision
        if (poster.topPerformers.isNotEmpty()) {
            val starsSpoken = poster.topPerformers.joinToString("; ") { p ->
                "number ${p.number} ${p.name} for ${p.teamShort} with ${p.statLine.replace("•", ",")}"
            }
            segments.add("Leading today's top performers: $starsSpoken.")
        }
        if (poster.pitchingDecisionLine != "—") {
            val cleanPit = poster.pitchingDecisionLine
                .replace("W:", "On the mound, the win goes to")
                .replace("L:", "while the loss goes to")
                .replace("#", "number ")
                .replace("•", ",")
            segments.add("$cleanPit.")
        }

        segments.add("Thanks for tuning in to Diamond Scorekeeper Radio — great hustle and sportsmanship on both sides!")
        val full = segments.joinToString(" ")
        val wordCount = full.split(Regex("\\s+")).size
        val estSec = ((wordCount * 60) / 145).coerceIn(18, 65)

        return SpokenRadioRecap(
            headline = "${st.away.shortName} ${st.away.runs} — ${st.home.shortName} ${st.home.runs} Radio Recap",
            estimatedDurationSec = estSec,
            segments = segments,
            fullScript = full,
        )
    }

    // =========================================================================
    // v23.0.0 WAVE 6: PITCH TUNNEL MATRIX, BULLPEN COMMAND & MULTI-TEAM ARM LOAD
    // =========================================================================

    /**
     * Computes real 2-pitch sequence effectiveness (`4SFB → CH`, `CB → 4SFB`, etc.) across scored games.
     * Never fabricates pitch-pair rows when pitch types aren't charted.
     */
    fun computePitchTunnelMatrix(
        pitcherId: String?,
        games: List<GameModel>,
    ): List<PitchTunnelPairRow> {
        class PairAcc(
            val first: String,
            val second: String,
            var total: Int = 0,
            var whiffs: Int = 0,
            var csw: Int = 0,
            var bip: Int = 0,
            var weakOrOut: Int = 0,
        )

        val accMap = linkedMapOf<String, PairAcc>()

        games.forEach { g ->
            var activeOffSide = "away"
            var prevTypeInPa = ""
            var prefix = emptyList<GameEvent>()
            g.events.forEach { ev ->
                val snap = deriveGameState(g.copy(events = prefix))
                val curPid = snap.defense.defense["P"].orEmpty()
                if (snap.offenseKey != activeOffSide) {
                    activeOffSide = snap.offenseKey
                    prevTypeInPa = ""
                }
                val matchesPitcher = pitcherId.isNullOrBlank() || curPid == pitcherId
                when (ev.type) {
                    "PITCH" -> {
                        val curType = ev.pitchType.trim().uppercase()
                        if (matchesPitcher && prevTypeInPa.isNotBlank() && curType.isNotBlank()) {
                            val key = "$prevTypeInPa->$curType"
                            val acc = accMap.getOrPut(key) { PairAcc(prevTypeInPa, curType) }
                            acc.total += 1
                            if (ev.call == "SWINGING_STRIKE") {
                                acc.whiffs += 1
                                acc.csw += 1
                            } else if (ev.call == "CALLED_STRIKE") {
                                acc.csw += 1
                            }
                        }
                        prevTypeInPa = curType
                        val nextSnap = deriveGameState(g.copy(events = prefix + ev))
                        if (nextSnap.currentBatter?.playerId != snap.currentBatter?.playerId || nextSnap.offenseKey != snap.offenseKey) {
                            prevTypeInPa = ""
                        }
                    }
                    "PLAY" -> {
                        val curType = ev.pitchType.trim().uppercase()
                        if (matchesPitcher && prevTypeInPa.isNotBlank() && curType.isNotBlank()) {
                            val key = "$prevTypeInPa->$curType"
                            val acc = accMap.getOrPut(key) { PairAcc(prevTypeInPa, curType) }
                            acc.total += 1
                            when {
                                ev.code == "K" -> {
                                    acc.whiffs += 1
                                    acc.csw += 1
                                }
                                ev.code == "KC" -> {
                                    acc.csw += 1
                                }
                                ev.code !in setOf("BB", "IBB", "HBP", "CI") -> {
                                    acc.bip += 1
                                    if (ev.batterOut || ev.contactQuality.equals("SOFT", ignoreCase = true)) {
                                        acc.weakOrOut += 1
                                    }
                                }
                            }
                        }
                        prevTypeInPa = ""
                    }
                    "END_HALF", "DEF_SUB", "LINEUP_SUB", "MANUAL_OVERRIDE" -> {
                        prevTypeInPa = ""
                    }
                }
                prefix = prefix + ev
            }
        }

        return accMap.values
            .filter { it.total > 0 }
            .sortedWith(compareByDescending<PairAcc> { it.total }.thenByDescending { it.csw })
            .map { a ->
                PitchTunnelPairRow(
                    sequenceLabel = "${a.first} → ${a.second}",
                    firstPitchType = a.first,
                    secondPitchType = a.second,
                    sampleCount = a.total,
                    whiffs = a.whiffs,
                    cswCount = a.csw,
                    bipCount = a.bip,
                    weakOrOutBipCount = a.weakOrOut,
                    whiffPctText = "${((a.whiffs * 100.0) / a.total).roundToInt()}%",
                    cswPctText = "${((a.csw * 100.0) / a.total).roundToInt()}%",
                    weakOutPctText = if (a.bip > 0) "${((a.weakOrOut * 100.0) / a.bip).roundToInt()}%" else "—",
                )
            }
    }

    /**
     * Aggregates real Target-Spot Bullpen Command Accuracy across recorded bullpen sessions (`"—"` when 0 target attempts).
     */
    fun aggregateSeasonBullpenCommand(
        pitcherId: String,
        bullpenLogs: List<BullpenSessionLog>,
    ): BullpenCommandSummary {
        val matching = if (pitcherId.isBlank()) bullpenLogs else bullpenLogs.filter { it.pitcherId == pitcherId }
        val totP = matching.sumOf { it.pitches }
        val att = matching.sumOf { it.targetAttempts }
        val hits = matching.sumOf { it.targetHits }
        val pctTxt = if (att > 0) "${((hits * 100.0) / att).roundToInt()}%" else "—"
        val latestNote = matching.firstOrNull { it.spotBreakdownSummary.isNotBlank() }?.spotBreakdownSummary.orEmpty()
        return BullpenCommandSummary(
            sessionsCount = matching.size,
            totalPitches = totP,
            targetAttempts = att,
            targetHits = hits,
            commandAccuracyPctText = pctTxt,
            latestSpotNote = latestNote,
        )
    }

    fun recommendedSevenDayPitchCap(age: Int, config: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES): Int {
        val dailyMax = config.ageMaxes.find { age in it.minAge..it.maxAge }?.maxPitches ?: 85
        return when {
            age <= 8 -> max(dailyMax, 75)
            age <= 10 -> max(dailyMax, 105)
            age <= 12 -> max(dailyMax, 120)
            age <= 14 -> max(dailyMax, 135)
            age <= 16 -> max(dailyMax, 145)
            else -> max(dailyMax, 160)
        }
    }

    /**
     * v23.0.0 Wave 6: Multi-Team Combined 7-Day Arm-Load Safety Monitor (`Rec + Travel + School`).
     * Links the same pitcher across multiple saved clubs on Chad's phone (automatically by normalized name
     * AND via explicit manual cross-team link groups) so combined weekend travel + weekday Little League
     * pitch totals trigger unified Pitch Smart rest and 7-day overload alerts.
     */
    fun buildCombinedSevenDayArmLoadBoard(
        teams: List<TeamModel>,
        games: List<GameModel>,
        bullpenLogs: List<BullpenSessionLog> = emptyList(),
        manualLinkGroups: List<Set<String>> = emptyList(),
        config: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
        todayStr: String = todayIso(),
    ): List<CombinedArmLoadRow> {
        val todayDate = runCatching { LocalDate.parse(todayStr) }.getOrElse { LocalDate.now() }
        val cutoffStr = todayDate.minusDays(6).toString() // 7-day rolling window [today-6 .. today]

        data class RosterRef(
            val team: TeamModel,
            val player: PlayerModel,
        )

        val localTeams = teams.filter { it.mlbId == 0 && it.proLevel.isBlank() }
        val allRefs = localTeams.flatMap { tm -> tm.players.map { pl -> RosterRef(tm, pl) } }
        val refByPlayerId = allRefs.associateBy { it.player.id }

        // Union-Find over playerIds so manual link groups + identical normalized full names merge cleanly
        val parent = mutableMapOf<String, String>()
        fun find(x: String): String {
            val p = parent[x] ?: return x.also { parent[x] = x }
            if (p == x) return x
            val root = find(p)
            parent[x] = root
            return root
        }
        fun union(a: String, b: String) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[rb] = ra
        }

        allRefs.forEach { find(it.player.id) }

        // 1. Auto-link identical normalized full names across distinct local clubs (when name has >= 3 chars)
        allRefs.groupBy { it.player.name.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ") }
            .forEach { (normName, list) ->
                if (normName.length >= 3 && list.map { it.team.id }.distinct().size >= 2) {
                    val firstId = list.first().player.id
                    list.drop(1).forEach { union(firstId, it.player.id) }
                }
            }

        // 2. Apply explicit manual cross-team athlete link groups
        manualLinkGroups.forEach { grp ->
            val valid = grp.filter { it.isNotBlank() }
            if (valid.size >= 2) {
                val anchor = valid.first()
                find(anchor)
                valid.drop(1).forEach { id ->
                    find(id)
                    union(anchor, id)
                }
            }
        }

        // Collect all game pitching outings across all games
        data class OutingRec(
            val playerId: String,
            val number: String,
            val name: String,
            val age: Int,
            val teamName: String,
            val teamShort: String,
            val date: String,
            val actualPitches: Int,
            val officialPitches: Int,
        )

        val outings = mutableListOf<OutingRec>()
        games.sortedBy { it.date }.forEach { g ->
            if (g.sport != "baseball" && !g.rules.trackPitchLimits) return@forEach
            val st = deriveGameState(g)
            listOf(st.away, st.home).forEach { side ->
                side.pitcherOrder.forEach { pid ->
                    val ps = side.pitcherStats[pid] ?: return@forEach
                    if (ps.pitches <= 0) return@forEach
                    find(pid)
                    val eff = ps.officialPitchOverride ?: ps.pitches
                    outings.add(
                        OutingRec(
                            playerId = pid,
                            number = ps.number,
                            name = ps.name,
                            age = ps.age,
                            teamName = side.name,
                            teamShort = side.shortName,
                            date = g.date,
                            actualPitches = ps.pitches,
                            officialPitches = eff,
                        )
                    )
                }
            }
        }

        bullpenLogs.forEach { find(it.pitcherId) }

        val groupedIds = parent.keys.groupBy { find(it) }
        val rows = mutableListOf<CombinedArmLoadRow>()

        groupedIds.forEach { (rootKey, memberIds) ->
            val idSet = memberIds.toSet()
            val memberRefs = memberIds.mapNotNull { refByPlayerId[it] }
            val memberOutings = outings.filter { it.playerId in idSet }
            val memberBullpens7d = bullpenLogs.filter { it.pitcherId in idSet && it.date in cutoffStr..todayStr }

            val game7dOutings = memberOutings.filter { it.date in cutoffStr..todayStr }
            val gamePitches7d = game7dOutings.sumOf { it.actualPitches }
            val bullpenPitches7d = memberBullpens7d.sumOf { it.pitches }
            val combined7d = gamePitches7d + bullpenPitches7d

            val distinctClubs = (memberRefs.map { it.team.name } + memberOutings.map { it.teamName }).distinct()
            val distinctShorts = (memberRefs.map { it.team.shortName } + memberOutings.map { it.teamShort }).distinct()
            val isMultiClub = distinctClubs.size >= 2 || idSet.size >= 2

            // Only emit row if the athlete has pitched in a game, logged a 7d bullpen, or is explicitly multi-team linked
            if (memberOutings.isEmpty() && bullpenPitches7d == 0 && !isMultiClub) return@forEach

            val primaryRef = memberRefs.firstOrNull()
            val latestOuting = memberOutings.maxWithOrNull(compareBy<OutingRec> { it.date }.thenBy { it.actualPitches })
            val displayName = primaryRef?.player?.name ?: latestOuting?.name ?: memberBullpens7d.firstOrNull()?.pitcherName ?: "Pitcher"
            val age = primaryRef?.player?.age ?: latestOuting?.age ?: 11
            val sevenDayCap = recommendedSevenDayPitchCap(age, config)

            // Evaluate strictest rest return date across ALL outings + consecutive-day Pitch Smart rule!
            var strictestEligible = todayStr
            var latestRestDays = 0
            memberOutings.forEach { out ->
                val status = computePitchStatus(out.actualPitches, age, config, out.officialPitches)
                val elig = calculateEligibleReturnDate(out.date, status.restDays)
                if (elig > strictestEligible) {
                    strictestEligible = elig
                }
                if (out === latestOuting) {
                    latestRestDays = status.restDays
                }
            }

            // Consecutive-day Pitch Smart guardrail across multi-team outings (2 straight days pitched -> minimum 1 day rest!)
            val distinctRecentGameDates = game7dOutings.map { it.date }.distinct().sorted()
            var consecutiveDaysViolation = false
            if (distinctRecentGameDates.size >= 2) {
                val lastTwo = distinctRecentGameDates.takeLast(2)
                val d1 = runCatching { LocalDate.parse(lastTwo[0]) }.getOrNull()
                val d2 = runCatching { LocalDate.parse(lastTwo[1]) }.getOrNull()
                if (d1 != null && d2 != null && d1.plusDays(1) == d2) {
                    val minReturnAfterBackToBack = d2.plusDays(2).toString() // Must rest at least 1 full calendar day after 2 consecutive days
                    if (minReturnAfterBackToBack > strictestEligible) {
                        strictestEligible = minReturnAfterBackToBack
                        latestRestDays = max(latestRestDays, 1)
                        consecutiveDaysViolation = true
                    }
                }
            }

            val eligibleToday = todayStr >= strictestEligible
            val perClub7dParts = buildList {
                game7dOutings.groupBy { it.teamShort }.forEach { (sh, list) ->
                    add("$sh ${list.sumOf { it.actualPitches }}P")
                }
                if (bullpenPitches7d > 0) add("BP ${bullpenPitches7d}P")
            }
            val breakdownTxt = if (perClub7dParts.isNotEmpty()) {
                perClub7dParts.joinToString(" + ") + " = ${combined7d}P (7d)"
            } else {
                "0P in last 7 days (${distinctShorts.joinToString(" + ")})"
            }

            val alertLevel = when {
                !eligibleToday || combined7d >= sevenDayCap -> "danger"
                combined7d >= (sevenDayCap * 0.80).roundToInt() -> "warn"
                else -> "ok"
            }

            val statusHeadline = when {
                consecutiveDaysViolation && !eligibleToday ->
                    "2 Straight Days Across Clubs — Mandatory Rest Until $strictestEligible"
                !eligibleToday ->
                    "Resting Across All Clubs Until $strictestEligible (${latestOuting?.actualPitches ?: 0}P on ${latestOuting?.date.orEmpty()})"
                combined7d >= sevenDayCap ->
                    "7-Day Combined Workload Cap Reached (${combined7d}P / ${sevenDayCap}P)"
                combined7d >= (sevenDayCap * 0.80).roundToInt() ->
                    "High 7-Day Combined Load (${combined7d}P / ${sevenDayCap}P) — Monitor Closely"
                isMultiClub ->
                    "Multi-Team Arm Available (${combined7d}P / ${sevenDayCap}P 7-day load)"
                else ->
                    "Available Today (${combined7d}P / ${sevenDayCap}P 7-day load)"
            }

            rows.add(
                CombinedArmLoadRow(
                    athleteKey = rootKey,
                    athleteName = displayName,
                    age = age,
                    primaryPhotoUri = primaryRef?.player?.photoUri.orEmpty(),
                    primaryNumber = primaryRef?.player?.number ?: latestOuting?.number ?: "",
                    primaryColorHex = primaryRef?.team?.colorHex ?: "#183829",
                    linkedClubNames = distinctClubs,
                    linkedClubShorts = distinctShorts,
                    linkedPlayerIds = idSet,
                    isMultiTeamLinked = isMultiClub,
                    gamePitches7d = gamePitches7d,
                    bullpenPitches7d = bullpenPitches7d,
                    combinedPitches7d = combined7d,
                    sevenDayCap = sevenDayCap,
                    latestGameDate = latestOuting?.date.orEmpty(),
                    latestGamePitches = latestOuting?.actualPitches ?: 0,
                    requiredRestDays = latestRestDays,
                    eligibleReturnDate = strictestEligible,
                    isEligibleToday = eligibleToday,
                    alertLevel = alertLevel,
                    statusHeadline = statusHeadline,
                    clubBreakdownText = breakdownTxt,
                )
            )
        }

        return rows.sortedWith(
            compareByDescending<CombinedArmLoadRow> { it.alertLevel == "danger" }
                .thenByDescending { it.isMultiTeamLinked }
                .thenByDescending { it.combinedPitches7d }
        )
    }

    // =========================================================================
    // v24.0.0 WAVE 7: 10-SLOT FASTPITCH DP / FLEX LINKAGE INSPECTOR
    // =========================================================================

    fun inspectDpFlexLinkage(
        game: GameModel,
        st: DerivedGameState,
        sideKey: String,
    ): DpFlexLinkageStatus {
        val isDpFlex = st.rules.lineupMode == "dpflex"
        val origSetup = if (sideKey == "away") game.away else game.home
        val liveSide = if (sideKey == "away") st.away else st.home
        val dpIdx = origSetup.lineup.indexOfFirst { !it.isFlexOnly && it.startPos == "DP" }
            .takeIf { it >= 0 }
            ?: liveSide.lineup.indexOfFirst { !it.isFlexOnly && it.startPos == "DP" }
        val flexIdx = origSetup.lineup.indexOfFirst { it.isFlexOnly }
            .takeIf { it >= 0 }
            ?: liveSide.lineup.indexOfFirst { it.isFlexOnly }

        if (!isDpFlex || dpIdx < 0 || flexIdx < 0) {
            return DpFlexLinkageStatus(
                isDpFlexGame = false,
                activeCountBadge = "${liveSide.lineup.count { !it.isFlexOnly }} ACTIVE",
                isCompressedToNine = false,
                compressionMode = "NONE",
                dpSlotIdx = dpIdx,
                flexSlotIdx = flexIdx,
                originalDp = null,
                originalFlex = null,
                activeDpSlotPlayer = null,
                flexDefensivePos = "",
                canFlexBatForDp = false,
                canDpDefendForFlex = false,
                canRestoreTenSlot = false,
                ruleSummaryNote = "DP/FLEX linkage applies when Lineup Mode is set to 10-Slot DP/FLEX.",
            )
        }

        val origDp = origSetup.lineup.getOrNull(dpIdx)
        val origFlex = origSetup.lineup.getOrNull(flexIdx)
        val curDpSlotPl = liveSide.lineup.getOrNull(dpIdx)
        val curFlexSlotPl = liveSide.lineup.getOrNull(flexIdx)

        val flexPos = liveSide.defense.entries.firstOrNull { it.value == origFlex?.playerId }?.key
            ?: origSetup.defense.entries.firstOrNull { it.value == origFlex?.playerId }?.key
            ?: origFlex?.startPos?.takeIf { it.isNotBlank() && !it.startsWith("FLEX") }
            ?: "P"

        val flexBattingInDpSlot = origFlex != null && curDpSlotPl?.playerId == origFlex.playerId
        val dpDefendingForFlex = origDp != null && origFlex != null &&
            !flexBattingInDpSlot &&
            liveSide.defense.values.contains(origDp.playerId) &&
            (!liveSide.defense.values.contains(origFlex.playerId) || curFlexSlotPl?.startPos == "FLEX-OUT")
        val dpOnDefenseTenActive = origDp != null && origFlex != null &&
            liveSide.defense.values.contains(origDp.playerId) &&
            liveSide.defense.values.contains(origFlex.playerId)

        val mode = when {
            flexBattingInDpSlot -> "FLEX_BATS_FOR_DP"
            dpDefendingForFlex -> "DP_DEFENDS_FOR_FLEX"
            dpOnDefenseTenActive -> "DP_ON_DEFENSE_10"
            else -> "FULL_10"
        }
        val compressed = mode == "FLEX_BATS_FOR_DP" || mode == "DP_DEFENDS_FOR_FLEX"
        val badge = when (mode) {
            "FLEX_BATS_FOR_DP" -> "9 COMPRESSED (FLEX BATS FOR DP)"
            "DP_DEFENDS_FOR_FLEX" -> "9 COMPRESSED (DP DEFENDS FOR FLEX)"
            "DP_ON_DEFENSE_10" -> "10 ACTIVE (DP ON DEFENSE + FLEX)"
            else -> "10 ACTIVE (9 BAT + FLEX)"
        }
        val allowRestore = compressed && st.rules.allowReEntry &&
            origDp != null && origFlex != null &&
            origDp.playerId !in liveSide.burnedIds && origFlex.playerId !in liveSide.burnedIds

        val note = when (mode) {
            "FLEX_BATS_FOR_DP" ->
                "Lineup compressed 10→9: FLEX #${origFlex?.number} ${origFlex?.name} is batting in Slot #${dpIdx + 1}. Starter DP #${origDp?.number} ${origDp?.name} has left the game${if (allowRestore) " (eligible to re-enter & restore 10-slot)" else ""}."
            "DP_DEFENDS_FOR_FLEX" ->
                "Lineup compressed 10→9: DP #${origDp?.number} ${origDp?.name} is playing $flexPos for FLEX #${origFlex?.number} ${origFlex?.name}, who has left the game${if (allowRestore) " (eligible to re-enter & restore 10-slot)" else ""}."
            "DP_ON_DEFENSE_10" ->
                "10 players active: DP #${origDp?.number} ${origDp?.name} is playing defense for another batter (ODP) while FLEX #${origFlex?.number} ${origFlex?.name} remains on defense ($flexPos)."
            else ->
                "10 players active: Slot #${dpIdx + 1} DP (#${origDp?.number} ${origDp?.name}) bats only; Slot #10 FLEX (#${origFlex?.number} ${origFlex?.name}) defends at $flexPos."
        }

        return DpFlexLinkageStatus(
            isDpFlexGame = true,
            activeCountBadge = badge,
            isCompressedToNine = compressed,
            compressionMode = mode,
            dpSlotIdx = dpIdx,
            flexSlotIdx = flexIdx,
            originalDp = origDp,
            originalFlex = origFlex,
            activeDpSlotPlayer = curDpSlotPl,
            flexDefensivePos = flexPos,
            canFlexBatForDp = !compressed,
            canDpDefendForFlex = !compressed,
            canRestoreTenSlot = allowRestore,
            ruleSummaryNote = note,
        )
    }

    // =========================================================================
    // v25.0.0 WAVE 8: OFFLINE DIVISION STANDINGS LEDGER, NEWSPAPER BOX SCORE,
    //                 OBR 7.04 PROTEST RECORD, BOOTH PA CUE CARDS & BOOK AUDIT
    // =========================================================================

    fun buildLocalDivisionStandings(
        scoredGames: List<GameModel>,
        reportedResults: List<LocalDivisionGameResult>,
        divisionFilter: String = "",
        teams: List<TeamModel> = emptyList(),
    ): List<DivisionStandingLedgerRow> {
        val cleanFilter = divisionFilter.trim()
        val teamById = teams.associateBy { it.id }
        val teamByNameNorm = teams.associateBy { it.name.trim().lowercase(Locale.US) }

        data class MatchResult(
            val awayKey: String,
            val awayDisplay: String,
            val awayShort: String,
            val awayColor: String,
            val awayRuns: Int,
            val homeKey: String,
            val homeDisplay: String,
            val homeShort: String,
            val homeColor: String,
            val homeRuns: Int,
        )

        fun normTeamKey(name: String): String = name.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        fun makeShort(name: String): String =
            name.trim().split(Regex("\\s+")).lastOrNull()?.filter(Char::isLetterOrDigit)?.take(4)?.uppercase(Locale.US)?.ifBlank { "CLB" } ?: "CLB"

        val matches = mutableListOf<MatchResult>()

        // 1. Real completed play-by-play / imported GameModels
        scoredGames.forEach { g ->
            val st = deriveGameState(g)
            if (!st.isOver && g.status != "final") return@forEach
            val awayTm = teamById[g.away.teamId]
            val homeTm = teamById[g.home.teamId]
            val gameDivCandidates = listOfNotNull(
                g.rules.seasonTag.trim().takeIf { it.isNotBlank() },
                awayTm?.division?.trim()?.takeIf { it.isNotBlank() },
                homeTm?.division?.trim()?.takeIf { it.isNotBlank() },
            )
            if (cleanFilter.isNotBlank() && gameDivCandidates.none { it.equals(cleanFilter, ignoreCase = true) }) {
                return@forEach
            }
            // Skip MLB/MiLB pro games when viewing local youth/amateur division standings unless explicitly filtered
            val isPro = g.mlbGamePk > 0L || (awayTm?.mlbId ?: 0) > 0 || (homeTm?.mlbId ?: 0) > 0
            if (isPro && cleanFilter.isBlank()) return@forEach

            matches.add(
                MatchResult(
                    awayKey = normTeamKey(st.away.name),
                    awayDisplay = st.away.name.trim(),
                    awayShort = st.away.shortName.ifBlank { makeShort(st.away.name) },
                    awayColor = st.away.colorHex,
                    awayRuns = st.away.runs,
                    homeKey = normTeamKey(st.home.name),
                    homeDisplay = st.home.name.trim(),
                    homeShort = st.home.shortName.ifBlank { makeShort(st.home.name) },
                    homeColor = st.home.colorHex,
                    homeRuns = st.home.runs,
                )
            )
        }

        // 2. Offline commissioner / division score ledger entries (other clubs in the division!)
        reportedResults.forEach { r ->
            if (r.awayTeamName.isBlank() || r.homeTeamName.isBlank()) return@forEach
            if (cleanFilter.isNotBlank() && !r.divisionName.trim().equals(cleanFilter, ignoreCase = true)) {
                return@forEach
            }
            val aKey = normTeamKey(r.awayTeamName)
            val hKey = normTeamKey(r.homeTeamName)
            val aSaved = teamByNameNorm[aKey]
            val hSaved = teamByNameNorm[hKey]
            matches.add(
                MatchResult(
                    awayKey = aKey,
                    awayDisplay = aSaved?.name ?: r.awayTeamName.trim(),
                    awayShort = aSaved?.shortName ?: makeShort(r.awayTeamName),
                    awayColor = aSaved?.colorHex ?: "#183829",
                    awayRuns = max(0, r.awayRuns),
                    homeKey = hKey,
                    homeDisplay = hSaved?.name ?: r.homeTeamName.trim(),
                    homeShort = hSaved?.shortName ?: makeShort(r.homeTeamName),
                    homeColor = hSaved?.colorHex ?: "#1E3A5F",
                    homeRuns = max(0, r.homeRuns),
                )
            )
        }

        if (matches.isEmpty()) return emptyList()

        class Acc(
            val key: String,
            val name: String,
            val shortName: String,
            val colorHex: String,
            var w: Int = 0,
            var l: Int = 0,
            var t: Int = 0,
            var rs: Int = 0,
            var ra: Int = 0,
            val h2hWinsAgainst: MutableMap<String, Int> = mutableMapOf(),
            val h2hLossesAgainst: MutableMap<String, Int> = mutableMapOf(),
        )

        val map = linkedMapOf<String, Acc>()
        matches.forEach { m ->
            val a = map.getOrPut(m.awayKey) { Acc(m.awayKey, m.awayDisplay, m.awayShort, m.awayColor) }
            val h = map.getOrPut(m.homeKey) { Acc(m.homeKey, m.homeDisplay, m.homeShort, m.homeColor) }
            a.rs += m.awayRuns; a.ra += m.homeRuns
            h.rs += m.homeRuns; h.ra += m.awayRuns
            when {
                m.awayRuns > m.homeRuns -> {
                    a.w++; h.l++
                    a.h2hWinsAgainst[m.homeKey] = (a.h2hWinsAgainst[m.homeKey] ?: 0) + 1
                    h.h2hLossesAgainst[m.awayKey] = (h.h2hLossesAgainst[m.awayKey] ?: 0) + 1
                }
                m.homeRuns > m.awayRuns -> {
                    h.w++; a.l++
                    h.h2hWinsAgainst[m.awayKey] = (h.h2hWinsAgainst[m.awayKey] ?: 0) + 1
                    a.h2hLossesAgainst[m.homeKey] = (a.h2hLossesAgainst[m.homeKey] ?: 0) + 1
                }
                else -> {
                    a.t++; h.t++
                }
            }
        }

        fun winPct(acc: Acc): Double {
            val gp = acc.w + acc.l + acc.t
            return if (gp > 0) (acc.w + 0.5 * acc.t) / gp.toDouble() else 0.0
        }

        val sorted = map.values.sortedWith { x, y ->
            val px = winPct(x)
            val py = winPct(y)
            if (abs(px - py) > 1e-6) {
                py.compareTo(px)
            } else {
                // Direct head-to-head tiebreaker when two clubs have identical Win %
                val xOverY = x.h2hWinsAgainst[y.key] ?: 0
                val yOverX = y.h2hWinsAgainst[x.key] ?: 0
                when {
                    xOverY != yOverX -> yOverX.compareTo(xOverY)
                    x.ra != y.ra -> x.ra.compareTo(y.ra) // Fewest runs allowed
                    (x.rs - x.ra) != (y.rs - y.ra) -> (y.rs - y.ra).compareTo(x.rs - x.ra)
                    else -> y.rs.compareTo(x.rs)
                }
            }
        }

        val leader = sorted.first()
        return sorted.mapIndexed { idx, acc ->
            val gp = acc.w + acc.l + acc.t
            val pct = winPct(acc)
            val pctTxt = if (gp > 0) fmtRate(acc.w + 0.5 * acc.t, gp.toDouble()) else "—"
            val gbHalfSteps = (leader.w - acc.w) + (acc.l - leader.l)
            val gbTxt = when {
                idx == 0 || gbHalfSteps <= 0 -> "—"
                gbHalfSteps % 2 == 0 -> "${gbHalfSteps / 2}.0"
                else -> "${gbHalfSteps / 2}.5"
            }
            val h2hParts = acc.h2hWinsAgainst.keys.union(acc.h2hLossesAgainst.keys).mapNotNull { oppKey ->
                val oppShort = map[oppKey]?.shortName ?: return@mapNotNull null
                val hw = acc.h2hWinsAgainst[oppKey] ?: 0
                val hl = acc.h2hLossesAgainst[oppKey] ?: 0
                if (hw + hl > 0) "vs $oppShort $hw-$hl" else null
            }
            DivisionStandingLedgerRow(
                rank = idx + 1,
                teamName = acc.name,
                shortName = acc.shortName,
                colorHex = acc.colorHex,
                wins = acc.w,
                losses = acc.l,
                ties = acc.t,
                gamesPlayed = gp,
                winPctVal = pct,
                winPctText = pctTxt,
                gamesBackText = gbTxt,
                runsScored = acc.rs,
                runsAllowed = acc.ra,
                runDiff = acc.rs - acc.ra,
                h2hSummaryText = h2hParts.joinToString(" • ").ifBlank { "—" },
            )
        }
    }

    /**
     * Formats an authentic classic sports-page Newspaper Box Score (`AB R H BI`, line score,
     * extra-base hits, stolen bases, fielding errors/DPs, pitching `IP H R ER BB SO P-S`, and umpires).
     */
    fun formatClassicNewspaperBoxScore(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
    ): String = buildString {
        val statusTag = if (st.isOver) st.endReason.ifBlank { "FINAL" }.uppercase(Locale.US) else "LIVE (${if (st.half == "top") "TOP" else "BOT"} ${st.inning})"
        appendLine("${st.away.name.uppercase(Locale.US)} AT ${st.home.name.uppercase(Locale.US)} — $statusTag")
        val meta = listOfNotNull(
            game.date.takeIf { it.isNotBlank() },
            game.location.takeIf { it.isNotBlank() },
            game.rules.weatherSummary.takeIf { it.isNotBlank() },
        ).joinToString(" • ")
        if (meta.isNotBlank()) appendLine(meta)
        appendLine()

        // Inning-by-inning line score
        val maxInn = st.maxInning
        val hdrInn = (1..maxInn).joinToString(" ") { String.format(Locale.US, "%2d", it) }
        appendLine(String.format(Locale.US, "%-14s %s   R  H  E", "CLUB", hdrInn))
        listOf("away" to st.away, "home" to st.home).forEach { (sideKey, side) ->
            val innCells = (1..maxInn).joinToString(" ") { inn ->
                val playedBottom = !(sideKey == "home" && st.isOver && inn == maxInn && !side.inningRuns.containsKey(inn) && st.home.runs > st.away.runs)
                val cell = if (!playedBottom) "x" else (side.inningRuns[inn]?.toString() ?: if (inn <= st.inning) "0" else "-")
                String.format(Locale.US, "%2s", cell)
            }
            appendLine(
                String.format(
                    Locale.US,
                    "%-14s %s  %2d %2d %2d",
                    side.shortName.take(14),
                    innCells,
                    side.runs,
                    side.hits,
                    side.errors,
                )
            )
        }
        appendLine()

        // Batting tables for Visitor & Home
        listOf(st.away, st.home).forEach { side ->
            appendLine(String.format(Locale.US, "%-22s AB  R  H BI BB SO", side.name.take(22).uppercase(Locale.US)))
            var totAb = 0; var totR = 0; var totH = 0; var totBi = 0; var totBb = 0; var totSo = 0
            side.lineup.filter { !it.isFlexOnly || (side.batterStats[it.playerId]?.pa ?: 0) > 0 }.forEach { slot ->
                val b = side.batterStats[slot.playerId]
                val ab = b?.ab ?: 0; val r = b?.r ?: 0; val h = b?.h ?: 0
                val bi = b?.rbi ?: 0; val bb = b?.bb ?: 0; val so = b?.k ?: 0
                totAb += ab; totR += r; totH += h; totBi += bi; totBb += bb; totSo += so
                val pos = slot.startPos.ifBlank { slot.primaryPos }.lowercase(Locale.US)
                val label = "${slot.name.substringAfterLast(' ')} $pos".trim().take(22)
                appendLine(String.format(Locale.US, "%-22s %2d %2d %2d %2d %2d %2d", label, ab, r, h, bi, bb, so))
            }
            appendLine(String.format(Locale.US, "%-22s %2d %2d %2d %2d %2d %2d", "TOTALS", totAb, totR, totH, totBi, totBb, totSo))
            appendLine()
        }

        // Extra-base hits, RBI, SB Summary Notes
        val allBatters = (st.away.batterStats.values + st.home.batterStats.values)
        fun formatStatNote(title: String, countSelector: (BatterStats) -> Int): String? {
            val entries = allBatters.mapNotNull { b ->
                val c = countSelector(b)
                if (c <= 0) null else if (c == 1) b.name.substringAfterLast(' ') else "${b.name.substringAfterLast(' ')} $c"
            }
            return if (entries.isNotEmpty()) "$title: ${entries.joinToString(", ")}." else null
        }
        listOfNotNull(
            formatStatNote("2B") { it.doubles },
            formatStatNote("3B") { it.triples },
            formatStatNote("HR") { it.hr },
            formatStatNote("RBI") { it.rbi },
            formatStatNote("SB") { it.sb },
            formatStatNote("CS") { it.cs },
            formatStatNote("HBP") { it.hbp },
        ).forEach { appendLine(it) }
        appendLine()

        // Pitching lines
        listOf(st.away, st.home).forEach { side ->
            val pitchers = side.pitcherOrder.mapNotNull { side.pitcherStats[it] }
            if (pitchers.isNotEmpty()) {
                appendLine(String.format(Locale.US, "%-20s   IP  H  R ER BB SO  P-S", "${side.shortName} PITCHING"))
                pitchers.forEach { p ->
                    appendLine(
                        String.format(
                            Locale.US,
                            "%-20s %4s %2d %2d %2d %2d %2d %d-%d",
                            p.name.take(20),
                            formatIp(p.outsRecorded),
                            p.h,
                            p.r,
                            p.er,
                            p.bb,
                            p.k,
                            p.pitches,
                            p.strikes,
                        )
                    )
                }
                appendLine()
            }
        }

        if (game.rules.plateUmpire.isNotBlank() || game.rules.baseUmpires.isNotBlank()) {
            val umpParts = buildList {
                if (game.rules.plateUmpire.isNotBlank()) add("HP — ${game.rules.plateUmpire}")
                if (game.rules.baseUmpires.isNotBlank()) add("Bases — ${game.rules.baseUmpires}")
            }
            appendLine("Umpires: ${umpParts.joinToString("; ")}.")
        }
    }.trim()

    fun buildOfficialProtestSnapshotText(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
        protestingSideKey: String,
        reasonNote: String,
    ): String {
        val protestingClub = if (protestingSideKey == "away") st.away.name else st.home.name
        val halfLbl = if (st.half == "top") "Top" else "Bottom"
        val runners = listOf(1 to "1B", 2 to "2B", 3 to "3B").mapNotNull { (b, lbl) ->
            st.bases[b]?.let { occ ->
                val pl = st.offense.findPlayer(occ.playerId)
                "$lbl: #${pl?.number ?: "?"} ${pl?.name ?: "Runner"}"
            }
        }.joinToString(" • ").ifBlank { "Bases Empty" }
        val umpLine = buildList {
            if (game.rules.plateUmpire.isNotBlank()) add("Plate: ${game.rules.plateUmpire}")
            if (game.rules.baseUmpires.isNotBlank()) add("Bases: ${game.rules.baseUmpires}")
        }.joinToString(" | ").ifBlank { "Crew not listed" }

        return buildString {
            appendLine("⚑ OFFICIAL PROTEST RECORD (OBR 7.04 / LL 4.19 / NFHS)")
            appendLine("Matchup: ${st.away.name} ${st.away.runs} @ ${st.home.name} ${st.home.runs} (${game.date} • ${game.location.ifBlank { "Ballpark" }})")
            appendLine("Protesting Club: $protestingClub")
            appendLine("Exact Situation: $halfLbl ${st.inning} • Count ${st.balls}-${st.strikes} • ${st.outs} ${if (st.outs == 1) "Out" else "Outs"}")
            appendLine("Base Runners: $runners")
            appendLine("At Bat: ${st.currentBatter?.let { "#${it.number} ${it.name}" } ?: "—"}")
            appendLine("Pitcher: ${st.currentPitcher?.let { "#${it.number} ${it.name}" } ?: "—"} (${st.currentPitcherStats?.pitches ?: 0} Pitches)")
            appendLine("Umpire Crew: $umpLine")
            appendLine("Rule / Ruling Protested: ${reasonNote.trim().ifBlank { "Rule interpretation protested prior to next pitch." }}")
        }.trim()
    }

    /**
     * Press-Box PA Script & Between-Inning Announcement Cue Cards written in an authentic,
     * grounded ballpark announcer voice aligned with the Scout Oath & Scout Law.
     */
    fun buildPressBoxPaCueCards(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
    ): List<PressBoxPaCueCard> {
        val venue = game.location.ifBlank { "the ballpark" }
        val dueUp123 = if (st.offense.lineup.isNotEmpty()) {
            val activeOrder = st.offense.lineup.filter { !it.isFlexOnly }
            val startIdx = activeOrder.indexOfFirst { it.playerId == st.currentBatter?.playerId }.coerceAtLeast(0)
            (0 until min(3, activeOrder.size)).map { offset ->
                val sl = activeOrder[(startIdx + offset) % activeOrder.size]
                "number ${sl.number} ${sl.name}"
            }.joinToString(", ")
        } else "top of the order"

        val umpWelcome = if (game.rules.plateUmpire.isNotBlank()) {
            "Today's game officials are led behind the plate by ${game.rules.plateUmpire}${if (game.rules.baseUmpires.isNotBlank()) ", joined on the bases by ${game.rules.baseUmpires}" else ""}."
        } else {
            "Please join us in thanking today's umpires, volunteer coaches, and scorekeepers."
        }

        val halfWord = if (st.half == "top") "top" else "bottom"
        val leaderLine = when {
            st.away.runs > st.home.runs -> "${st.away.name} leads ${st.home.name}, ${st.away.runs} to ${st.home.runs}."
            st.home.runs > st.away.runs -> "${st.home.name} leads ${st.away.name}, ${st.home.runs} to ${st.away.runs}."
            else -> "We are tied up at ${st.away.runs} apiece between ${st.away.name} and ${st.home.name}."
        }

        return listOf(
            PressBoxPaCueCard(
                id = "pregame_sportsmanship",
                category = "PRE-GAME",
                title = "Welcome & Sportsmanship Pledge",
                spokenScript = "Good day fans, and welcome to $venue for today's matchup between ${st.away.name} and ${st.home.name}! $umpWelcome Before we play ball, a quick reminder that youth sports are built on character, trust, and respect. Let's cheer hard for every great play on both sides, let the coaches coach, let the umpires officiate, and let these athletes play the game they love.",
            ),
            PressBoxPaCueCard(
                id = "due_up_123",
                category = "DUE UP",
                title = "Due Up 1-2-3 (${st.offense.shortName})",
                spokenScript = "Coming to bat in the $halfWord of inning ${st.inning} for ${st.offense.name}: due up are $dueUp123!",
            ),
            PressBoxPaCueCard(
                id = "between_innings_score",
                category = "SCOREBOARD",
                title = "Between-Innings Score & Line Check",
                spokenScript = "Heading to the $halfWord of inning ${st.inning}, $leaderLine ${st.away.shortName} has ${st.away.runs} runs on ${st.away.hits} hits, and ${st.home.shortName} has ${st.home.runs} runs on ${st.home.hits} hits.",
            ),
            PressBoxPaCueCard(
                id = "foul_ball_cleanup",
                category = "BALLPARK",
                title = "Foul Balls & Bleacher Cleanup Reminder",
                spokenScript = "Fans, a friendly ballpark reminder: please watch out for foul balls leaving play, and return any game balls to the press box or dugouts. Before you head out today, we appreciate everyone pitching in to leave our bleachers and dugouts cleaner than we found them!",
            ),
            PressBoxPaCueCard(
                id = "postgame_closing",
                category = "POST-GAME",
                title = "Final Score & Safe Travels",
                spokenScript = "That's your ballgame here at $venue! Final score: ${st.away.name} ${st.away.runs}, ${st.home.name} ${st.home.runs}. Great hustle and sportsmanship by both clubs today — thank you for coming out, and have a safe drive home!",
            ),
        )
    }

    /**
     * 5-Second Scorebook Discrepancy Checker (`Home Book vs. Visitor Book`):
     * Evaluates official Box-Score Proof (`PA == R + Outs + Total LOB + Active Runners On Base`)
     * for both clubs and builds an inning-by-inning `R / H / Outs / LOB` reconciliation ledger!
     */
    fun buildScorebookDiscrepancyAudit(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
    ): ScorebookAuditReport {
        val inningRows = mutableListOf<ScorebookInningAuditRow>()
        var awayTotalLob = 0
        var homeTotalLob = 0
        var awayHalfOutsSum = 0
        var homeHalfOutsSum = 0

        // Walk chronologically through game.events to capture exact LOB & outs at the end of each half-inning
        val liveReplayGame = game.copy(status = "live")
        val running = mutableListOf<GameEvent>()
        var curInn = 1
        var curHalf = "top"
        var halfStartRuns = 0
        var halfStartHits = 0
        var lastOutDesc = "—"

        game.events.forEach { ev ->
            val before = deriveGameState(liveReplayGame.copy(events = running.toList()))
            running.add(ev)
            val after = deriveGameState(liveReplayGame.copy(events = running.toList()))

            if (after.outs > before.outs && after.inning == before.inning && after.half == before.half) {
                lastOutDesc = after.playLog.lastOrNull()?.summary ?: "Out recorded"
            }

            val halfFlipped = after.inning != before.inning || after.half != before.half || (!before.isOver && after.isOver)
            if (halfFlipped) {
                val sideBefore = if (before.half == "top") before.away else before.home
                val sideAfter = if (before.half == "top") after.away else after.home
                // Compute how many outs & LOB existed right when this half-inning concluded
                val outsInHalf = when {
                    ev.type in setOf("END_HALF", "END_GAME") || (ev.type == "BOOTH_ADJUST" && ev.target == "NEXT_HALF") -> before.outs
                    else -> min(3, max(before.outs, if (after.isOver && after.inning == before.inning && after.half == before.half) after.outs else 3))
                }
                // Reconstruct runners left on base at the exact moment the 3rd out / run-cap / walk-off occurred!
                val lobInHalf = when {
                    ev.type in setOf("END_HALF", "END_GAME") || (ev.type == "BOOTH_ADJUST" && ev.target == "NEXT_HALF") ->
                        before.bases.values.count { it != null }
                    after.isOver && after.inning == before.inning && after.half == before.half ->
                        after.bases.values.count { it != null }
                    ev.type == "PLAY" -> {
                        // Count runners from `before.bases` + batter who ended on 1B..3B without scoring or being put out
                        val movedMap = ev.runnerMoves.associateBy { it.from }
                        var rem = 0
                        for (b in 1..3) {
                            val occ = before.bases[b] ?: continue
                            val mv = movedMap[b]
                            if (mv == null || (!mv.out && !mv.scored && mv.to in 1..3)) rem++
                        }
                        if (!ev.batterOut && ev.batterTo in 1..3) rem++
                        rem
                    }
                    ev.type == "RUNNER_EVENT" -> {
                        val movedMap = ev.runnerMoves.associateBy { it.from }
                        var rem = 0
                        for (b in 1..3) {
                            val occ = before.bases[b] ?: continue
                            val mv = movedMap[b]
                            if (mv == null || (!mv.out && !mv.scored && mv.to in 1..3)) rem++
                        }
                        rem
                    }
                    else -> before.bases.values.count { it != null }
                }

                val halfRunsScored = (sideAfter.inningRuns[before.inning] ?: 0)
                val halfHits = max(0, sideAfter.hits - halfStartHits)
                if (before.half == "top") {
                    awayTotalLob += lobInHalf
                    awayHalfOutsSum += outsInHalf
                } else {
                    homeTotalLob += lobInHalf
                    homeHalfOutsSum += outsInHalf
                }
                val finalOutNote = if (after.playLog.size > before.playLog.size && outsInHalf > before.outs) {
                    after.playLog.last().summary
                } else lastOutDesc

                val emptyEndGameMarker = ev.type == "END_GAME" && outsInHalf == 0 && halfRunsScored == 0 && halfHits == 0 && lobInHalf == 0
                if (!emptyEndGameMarker) {
                    inningRows.add(
                        ScorebookInningAuditRow(
                            inning = before.inning,
                            half = before.half,
                            halfLabel = "${if (before.half == "top") "▲ Top" else "▼ Bot"} ${before.inning}",
                            teamShort = sideBefore.shortName,
                            runs = halfRunsScored,
                            hits = halfHits,
                            outsRecorded = outsInHalf,
                            leftOnBase = lobInHalf,
                            lastOutSummary = finalOutNote,
                        )
                    )
                }

                curInn = after.inning
                curHalf = after.half
                val nextOff = if (after.half == "top") after.away else after.home
                halfStartRuns = nextOff.runs
                halfStartHits = nextOff.hits
                lastOutDesc = "—"
            }
        }

        // Also include the currently active in-progress half-inning if game is still live
        val activeOnBaseAway = if (!st.isOver && st.half == "top") st.bases.values.count { it != null } else 0
        val activeOnBaseHome = if (!st.isOver && st.half == "bottom") st.bases.values.count { it != null } else 0
        val liveOutsAway = if (!st.isOver && st.half == "top") st.outs else 0
        val liveOutsHome = if (!st.isOver && st.half == "bottom") st.outs else 0

        fun buildProof(
            side: SideDerivedState,
            completedOuts: Int,
            liveOuts: Int,
            totalLob: Int,
            activeOnBase: Int,
        ): ScorebookSideProof {
            val totalPa = side.batterStats.values.sumOf { it.pa }
            val totalOuts = completedOuts + liveOuts
            val expectedSum = side.runs + totalOuts + totalLob + activeOnBase
            val balanced = totalPa == expectedSum
            val nextSlotIdx = if (side.lineup.isNotEmpty()) side.batterIdx % side.lineup.size else 0
            val nextSlotPl = side.lineup.getOrNull(nextSlotIdx)
            val nextLbl = nextSlotPl?.let { "Slot #${nextSlotIdx + 1}: #${it.number} ${it.name}" } ?: "—"
            val activeNote = if (activeOnBase > 0) " + $activeOnBase On Base" else ""
            return ScorebookSideProof(
                teamName = side.name,
                teamShort = side.shortName,
                plateAppearances = totalPa,
                runsScored = side.runs,
                outsRecorded = totalOuts,
                totalLeftOnBase = totalLob,
                activeOnBase = activeOnBase,
                expectedPaSum = expectedSum,
                isBalanced = balanced,
                properNextSlotNumber = nextSlotIdx + 1,
                properNextBatterLabel = nextLbl,
                proofEquationText = "$totalPa PA = ${side.runs} R + $totalOuts Outs + $totalLob LOB$activeNote" +
                    if (balanced) " (✓ BALANCED)" else " (Δ ${totalPa - expectedSum} — check manual overrides / ITB ghost runners)",
            )
        }

        val awayProof = buildProof(st.away, awayHalfOutsSum, liveOutsAway, awayTotalLob, activeOnBaseAway)
        val homeProof = buildProof(st.home, homeHalfOutsSum, liveOutsHome, homeTotalLob, activeOnBaseHome)
        val protests = st.playLog.filter { it.playCode == "PROTEST" }.map { it.summary }

        val shareText = buildString {
            appendLine("📋 OFFICIAL SCOREBOOK RECONCILIATION (${st.away.shortName} ${st.away.runs} @ ${st.home.shortName} ${st.home.runs})")
            appendLine("${st.away.shortName}: ${awayProof.proofEquationText} • Due Up: ${awayProof.properNextBatterLabel}")
            appendLine("${st.home.shortName}: ${homeProof.proofEquationText} • Due Up: ${homeProof.properNextBatterLabel}")
            if (inningRows.isNotEmpty()) {
                appendLine("Half-Inning Ledger:")
                inningRows.forEach { r ->
                    appendLine("  ${r.halfLabel} (${r.teamShort}): ${r.runs}R, ${r.hits}H, ${r.outsRecorded} Outs, ${r.leftOnBase} LOB")
                }
            }
        }.trim()

        return ScorebookAuditReport(
            awayProof = awayProof,
            homeProof = homeProof,
            inningRows = inningRows,
            protestMarkers = protests,
            shareableSummaryText = shareText,
        )
    }

    // =========================================================================
    // v26.0.0 WAVE 9: PROTECTED-DAY 60/90-MIN PRACTICE TEMPLATES, VOLUNTEER
    //                 DUTY ROSTER FORMATTER (ZERO CALENDAR WRITES) & GEAR AUDIT
    // =========================================================================

    fun buildPresetPracticeScript(
        templateCode: String, // "60_INFIELD_CUTOFFS" | "90_FOUR_STATION" | "60_FASTPITCH_SHORT"
        proposedDateIso: String = todayIso(),
    ): PracticePlanScript {
        val safeOpenDate = nextOpenPracticeDate(proposedDateIso)
        val ts = System.currentTimeMillis()
        return when (templateCode) {
            "90_FOUR_STATION" -> PracticePlanScript(
                id = "prac_${ts}_90",
                title = "90-Min 4-Station Rotation (IF • Cutoffs • Cage • Situational)",
                date = safeOpenDate,
                blocks = listOf(
                    PracticeStationBlock("blk_${ts}_1", "Dynamic Warmup & Arm-Care Progression", 12, "Hip mobility, 4-seam chest-high catch, long toss"),
                    PracticeStationBlock("blk_${ts}_2", "Station 1: Infield Footwork & 1B Feeds", 16, "Pre-pitch hop, glove out front, P covering 1B"),
                    PracticeStationBlock("blk_${ts}_3", "Station 2: Outfield Drops & Tandem Relays", 16, "First step drop, hit lead cutoff chest-high"),
                    PracticeStationBlock("blk_${ts}_4", "Station 3: Cage BP & 2-Strike Approach", 16, "Middle-away line drives & situational runner-on-3B"),
                    PracticeStationBlock("blk_${ts}_5", "Station 4: Battery Bullpen & Pop-Time Reps", 15, "Target-spot fastballs & quick catcher footwork to 2B"),
                    PracticeStationBlock("blk_${ts}_6", "Team Cutoffs, Bunt Wheel & Base-Running Splits", 15, "Live 9-position communication & Home-to-1B / 1B-to-3B sprints"),
                ),
            )
            "60_FASTPITCH_SHORT" -> PracticePlanScript(
                id = "prac_${ts}_fp60",
                title = "60-Min Fastpitch Slap, Bunt & Circle Defense",
                date = safeOpenDate,
                blocks = listOf(
                    PracticeStationBlock("blk_${ts}_1", "Dynamic Warmup & Overhand Throwing", 10, "Quick release & 60-ft accuracy"),
                    PracticeStationBlock("blk_${ts}_2", "Corners Crash: Bounce Slap, Drag & Bunt Wheel", 18, "1B/3B read hands, 2B covers 1B, SS covers 2B/3B"),
                    PracticeStationBlock("blk_${ts}_3", "Circle Pitching Spots & Look-Back Drill", 18, "Rise/Drop/Change spots + controlling runner leads"),
                    PracticeStationBlock("blk_${ts}_4", "Home-to-1B Beat-Time & First-to-Third Reads", 14, "Aggressive turns & dirt-ball reads"),
                ),
            )
            else -> PracticePlanScript(
                id = "prac_${ts}_60",
                title = "60-Min Game-Prep Infield, Cutoffs & Situational",
                date = safeOpenDate,
                blocks = listOf(
                    PracticeStationBlock("blk_${ts}_1", "Dynamic Warmup & Throwing Progression", 10, "Active feet & chest-high targets"),
                    PracticeStationBlock("blk_${ts}_2", "Infield / Outfield 2-Station Split", 18, "Grounder footwork + OF gap angles"),
                    PracticeStationBlock("blk_${ts}_3", "9-Position Cutoffs, Relays & 1st-and-3rd Defense", 18, "Every player moving & backing up a base on every ball"),
                    PracticeStationBlock("blk_${ts}_4", "Live 2-Strike Situational & Base-Running Reads", 14, "Move runners & sprint through 1B"),
                ),
            )
        }
    }

    /**
     * Formats a plain-English Gameday Dugout & Press-Box Volunteer Duty Roster message
     * in Chad's grounded first-person coach voice for BAND / SMS (strictly ZERO calendar writes!).
     */
    fun formatVolunteerDutyRosterMessage(roster: GamedayVolunteerRoster): String = buildString {
        appendLine("⚾ ${roster.teamName.uppercase(Locale.US)} — GAMEDAY VOLUNTEER CREW")
        appendLine("Date: ${roster.gameDate}${if (roster.opponentAndVenue.isNotBlank()) " • ${roster.opponentAndVenue}" else ""}")
        appendLine()
        appendLine("Hey families — here's our dugout and press-box crew lineup so everything runs smooth at the field:")
        val filled = GamedayVolunteerRoster.STANDARD_ROLES.mapNotNull { role ->
            roster.assignments[role]?.trim()?.takeIf { it.isNotBlank() }?.let { role to it }
        } + roster.assignments.entries
            .filter { it.key !in GamedayVolunteerRoster.STANDARD_ROLES && it.value.isNotBlank() }
            .map { it.key to it.value.trim() }

        if (filled.isEmpty()) {
            appendLine("• Open volunteer spots — reply in the thread if you can grab Pitch Count, Scoreboard, or Dugout Gate!")
        } else {
            filled.forEach { (role, volunteer) ->
                appendLine("• $role: $volunteer")
            }
        }
        if (roster.notes.isNotBlank()) {
            appendLine()
            appendLine("Notes: ${roster.notes.trim()}")
        }
        appendLine()
        append("Appreciate everyone pitching in for the kids — let's have a great game!")
    }

    fun summarizeEquipmentInventory(
        items: List<EquipmentCheckoutItem>,
        teamIdFilter: String = "",
    ): EquipmentInventorySummary {
        val scoped = if (teamIdFilter.isBlank()) items else items.filter { it.teamId == teamIdFilter }
        val returned = scoped.count { it.isReturned }
        return EquipmentInventorySummary(
            totalItems = scoped.size,
            checkedOutActiveCount = scoped.size - returned,
            returnedCount = returned,
        )
    }

    // =========================================================================
    // v27.0.0 WAVE 10: MULTI-YEAR FAMILY & CLUB TROPHY ROOM / MILESTONE VAULT
    //                  (100% REAL SCORED GAMES — ZERO ARTIFICIAL BADGES)
    // =========================================================================

    private val SCORER_GAME_THRESHOLDS = listOf(1, 10, 25, 50, 100, 250, 500)
    private val CLUB_WIN_THRESHOLDS = listOf(1, 10, 25, 50, 100)
    private val HIT_THRESHOLDS = listOf(1, 10, 25, 50, 100, 150, 200)
    private val RBI_THRESHOLDS = listOf(1, 10, 25, 50, 100)
    private val HR_THRESHOLDS = listOf(1, 5, 10, 25)
    private val SB_THRESHOLDS = listOf(1, 10, 25, 50)
    private val STRIKEOUT_THRESHOLDS = listOf(1, 10, 25, 50, 100, 150, 200)
    private val CATCHER_CS_THRESHOLDS = listOf(1, 5, 10, 25)

    private fun ordinalLabel(n: Int): String {
        val mod100 = n % 100
        if (mod100 in 11..13) return "${n}th"
        return when (n % 10) {
            1 -> "${n}st"
            2 -> "${n}nd"
            3 -> "${n}rd"
            else -> "${n}th"
        }
    }

    fun buildCareerTrophyVault(
        games: List<GameModel>,
        teams: List<TeamModel> = emptyList(),
        crossTeamLinks: List<Set<String>> = emptyList(),
    ): TrophyVaultSummary {
        // Strictly ignore games with zero recorded events unless finalized with real runs/plays
        val realGames = games
            .filter { it.events.isNotEmpty() || it.status == "final" }
            .sortedWith(compareBy<GameModel> { it.date }.thenBy { it.updatedAt }.thenBy { it.id })

        if (realGames.isEmpty()) {
            return TrophyVaultSummary(
                totalScoredGames = 0,
                seasonsCovered = emptyList(),
                totalCareerHitsLogged = 0,
                totalCareerStrikeoutsLogged = 0,
                plaques = emptyList(),
            )
        }

        val teamColorById = teams.associate { it.id to it.colorHex }
        val linkGroupByPlayerId = mutableMapOf<String, String>()
        crossTeamLinks.forEachIndexed { idx, grp ->
            val key = "lnk_$idx"
            grp.forEach { pid -> linkGroupByPlayerId[pid] = key }
        }

        fun resolveAthleteKey(playerId: String, rawName: String): String {
            linkGroupByPlayerId[playerId]?.let { return it }
            val normName = rawName.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
            return if (normName.isNotBlank() && normName != "player") "nm:$normName" else "id:$playerId"
        }

        class AthleteAcc(
            val key: String,
            var displayName: String,
            var latestTeamName: String,
            var latestColorHex: String,
            val playerIds: MutableSet<String> = linkedSetOf(),
            var hits: Int = 0,
            var xbh: Int = 0,
            var hr: Int = 0,
            var rbi: Int = 0,
            var sb: Int = 0,
            var pitchingK: Int = 0,
            var catcherCs: Int = 0,
        )

        class ClubAcc(
            val key: String,
            var displayName: String,
            var colorHex: String,
            var wins: Int = 0,
            var shutouts: Int = 0,
        )

        val athletes = linkedMapOf<String, AthleteAcc>()
        val clubs = linkedMapOf<String, ClubAcc>()
        val plaques = mutableListOf<CareerMilestonePlaque>()
        val seasons = linkedSetOf<String>()
        var totalHitsAll = 0
        var totalStrikeoutsAll = 0

        fun emitCrossedThresholds(
            before: Int,
            after: Int,
            thresholds: List<Int>,
            onCross: (Int) -> Unit,
        ) {
            if (after <= before) return
            for (t in thresholds) {
                if (t in (before + 1)..after) {
                    onCross(t)
                }
            }
        }

        realGames.forEachIndexed { idx, game ->
            val gameNumber = idx + 1
            val st = deriveGameState(game)
            val seasonLabel = game.rules.seasonTag.trim().ifBlank {
                game.date.take(4).ifBlank { "Career" }
            }
            seasons.add(seasonLabel)

            val matchup = "${st.away.name} ${st.away.runs}, ${st.home.name} ${st.home.runs}"
            val awayColor = game.away.teamId?.let { teamColorById[it] } ?: st.away.colorHex
            val homeColor = game.home.teamId?.let { teamColorById[it] } ?: st.home.colorHex

            // 1. Scorekeeper Game Count Milestones
            if (gameNumber in SCORER_GAME_THRESHOLDS) {
                plaques.add(
                    CareerMilestonePlaque(
                        id = "ms_game_$gameNumber",
                        category = "SCORER",
                        milestoneNumber = gameNumber,
                        title = "${ordinalLabel(gameNumber)} Game Scored",
                        holderName = "Scorebook Vault",
                        teamName = if (game.location.isNotBlank()) game.location else seasonLabel,
                        teamColorHex = "#183829",
                        achievedDate = game.date,
                        gameId = game.id,
                        seasonTag = seasonLabel,
                        matchupSummary = matchup,
                        detailNote = "Official game #$gameNumber logged in Diamond Scorekeeper ($matchup).",
                    )
                )
            }

            // 2. Club Win & Shutout Milestones (only on finalized games with a winner)
            if ((st.isOver || game.status == "final") && st.away.runs != st.home.runs) {
                val winSide = if (st.away.runs > st.home.runs) st.away else st.home
                val loseSide = if (winSide === st.away) st.home else st.away
                val winColor = if (winSide === st.away) awayColor else homeColor
                val clubKey = (winSide.teamId?.takeIf { it.isNotBlank() } ?: winSide.name.trim().lowercase(Locale.US))
                val clubAcc = clubs.getOrPut(clubKey) {
                    ClubAcc(clubKey, winSide.name, winColor)
                }
                clubAcc.displayName = winSide.name
                clubAcc.colorHex = winColor
                val prevWins = clubAcc.wins
                clubAcc.wins += 1
                emitCrossedThresholds(prevWins, clubAcc.wins, CLUB_WIN_THRESHOLDS) { m ->
                    plaques.add(
                        CareerMilestonePlaque(
                            id = "ms_clubwin_${clubKey}_$m",
                            category = "CLUB",
                            milestoneNumber = m,
                            title = "${ordinalLabel(m)} Club Win",
                            holderName = winSide.name,
                            teamName = winSide.name,
                            teamColorHex = winColor,
                            achievedDate = game.date,
                            gameId = game.id,
                            seasonTag = seasonLabel,
                            matchupSummary = matchup,
                            detailNote = "${winSide.name} defeated ${loseSide.name} (${winSide.runs}-${loseSide.runs}).",
                        )
                    )
                }
                if (loseSide.runs == 0) {
                    val prevSo = clubAcc.shutouts
                    clubAcc.shutouts += 1
                    if (prevSo == 0 && clubAcc.shutouts == 1) {
                        plaques.add(
                            CareerMilestonePlaque(
                                id = "ms_clubsho_$clubKey",
                                category = "CLUB",
                                milestoneNumber = 1,
                                title = "1st Team Shutout",
                                holderName = winSide.name,
                                teamName = winSide.name,
                                teamColorHex = winColor,
                                achievedDate = game.date,
                                gameId = game.id,
                                seasonTag = seasonLabel,
                                matchupSummary = matchup,
                                detailNote = "Blanked ${loseSide.name} ${winSide.runs}-0.",
                            )
                        )
                    }
                }
            }

            // 3. Athlete Hitting, Baserunning & Pitching Milestones
            listOf(Triple("away", st.away, awayColor), Triple("home", st.home, homeColor)).forEach { (_, side, sideColor) ->
                side.batterStats.values.forEach { bs ->
                    if (bs.pa > 0 || bs.r > 0 || bs.sb > 0) {
                        val aKey = resolveAthleteKey(bs.playerId, bs.name)
                        val acc = athletes.getOrPut(aKey) {
                            AthleteAcc(aKey, bs.name, side.name, sideColor)
                        }
                        acc.displayName = bs.name
                        acc.latestTeamName = side.name
                        acc.latestColorHex = sideColor
                        acc.playerIds.add(bs.playerId)

                        val gameLine = "${bs.h}-${bs.ab}${if (bs.hr > 0) ", ${bs.hr} HR" else ""}${if (bs.rbi > 0) ", ${bs.rbi} RBI" else ""}"

                        val prevHits = acc.hits
                        acc.hits += bs.h
                        totalHitsAll += bs.h
                        emitCrossedThresholds(prevHits, acc.hits, HIT_THRESHOLDS) { m ->
                            plaques.add(
                                CareerMilestonePlaque(
                                    id = "ms_hit_${aKey}_$m",
                                    category = "HITTING",
                                    milestoneNumber = m,
                                    title = "${ordinalLabel(m)} Career Hit",
                                    holderName = acc.displayName,
                                    holderPlayerIds = acc.playerIds.toSet(),
                                    teamName = side.name,
                                    teamColorHex = sideColor,
                                    achievedDate = game.date,
                                    gameId = game.id,
                                    seasonTag = seasonLabel,
                                    matchupSummary = matchup,
                                    detailNote = "${acc.displayName} went $gameLine ($matchup).",
                                )
                            )
                        }

                        val gameXbh = bs.doubles + bs.triples + bs.hr
                        val prevXbh = acc.xbh
                        acc.xbh += gameXbh
                        if (prevXbh == 0 && acc.xbh >= 1) {
                            plaques.add(
                                CareerMilestonePlaque(
                                    id = "ms_xbh1_$aKey",
                                    category = "HITTING",
                                    milestoneNumber = 1,
                                    title = "1st Career Extra-Base Hit",
                                    holderName = acc.displayName,
                                    holderPlayerIds = acc.playerIds.toSet(),
                                    teamName = side.name,
                                    teamColorHex = sideColor,
                                    achievedDate = game.date,
                                    gameId = game.id,
                                    seasonTag = seasonLabel,
                                    matchupSummary = matchup,
                                    detailNote = "${acc.displayName} logged an extra-base hit ($gameLine).",
                                )
                            )
                        }

                        val prevHr = acc.hr
                        acc.hr += bs.hr
                        emitCrossedThresholds(prevHr, acc.hr, HR_THRESHOLDS) { m ->
                            plaques.add(
                                CareerMilestonePlaque(
                                    id = "ms_hr_${aKey}_$m",
                                    category = "HITTING",
                                    milestoneNumber = m,
                                    title = "${ordinalLabel(m)} Career Home Run",
                                    holderName = acc.displayName,
                                    holderPlayerIds = acc.playerIds.toSet(),
                                    teamName = side.name,
                                    teamColorHex = sideColor,
                                    achievedDate = game.date,
                                    gameId = game.id,
                                    seasonTag = seasonLabel,
                                    matchupSummary = matchup,
                                    detailNote = "${acc.displayName} homered ($gameLine).",
                                )
                            )
                        }

                        val prevRbi = acc.rbi
                        acc.rbi += bs.rbi
                        emitCrossedThresholds(prevRbi, acc.rbi, RBI_THRESHOLDS) { m ->
                            plaques.add(
                                CareerMilestonePlaque(
                                    id = "ms_rbi_${aKey}_$m",
                                    category = "HITTING",
                                    milestoneNumber = m,
                                    title = "${ordinalLabel(m)} Career RBI",
                                    holderName = acc.displayName,
                                    holderPlayerIds = acc.playerIds.toSet(),
                                    teamName = side.name,
                                    teamColorHex = sideColor,
                                    achievedDate = game.date,
                                    gameId = game.id,
                                    seasonTag = seasonLabel,
                                    matchupSummary = matchup,
                                    detailNote = "${acc.displayName} drove in ${bs.rbi} RBI ($matchup).",
                                )
                            )
                        }

                        val prevSb = acc.sb
                        acc.sb += bs.sb
                        emitCrossedThresholds(prevSb, acc.sb, SB_THRESHOLDS) { m ->
                            plaques.add(
                                CareerMilestonePlaque(
                                    id = "ms_sb_${aKey}_$m",
                                    category = "SPEED_DEFENSE",
                                    milestoneNumber = m,
                                    title = "${ordinalLabel(m)} Stolen Base",
                                    holderName = acc.displayName,
                                    holderPlayerIds = acc.playerIds.toSet(),
                                    teamName = side.name,
                                    teamColorHex = sideColor,
                                    achievedDate = game.date,
                                    gameId = game.id,
                                    seasonTag = seasonLabel,
                                    matchupSummary = matchup,
                                    detailNote = "${acc.displayName} swiped ${bs.sb} SB ($matchup).",
                                )
                            )
                        }
                    }
                }

                side.pitcherStats.values.forEach { ps ->
                    if (ps.pitches > 0 || ps.outsRecorded > 0 || ps.k > 0) {
                        val aKey = resolveAthleteKey(ps.playerId, ps.name)
                        val acc = athletes.getOrPut(aKey) {
                            AthleteAcc(aKey, ps.name, side.name, sideColor)
                        }
                        acc.displayName = ps.name
                        acc.latestTeamName = side.name
                        acc.latestColorHex = sideColor
                        acc.playerIds.add(ps.playerId)

                        val prevK = acc.pitchingK
                        acc.pitchingK += ps.k
                        totalStrikeoutsAll += ps.k
                        emitCrossedThresholds(prevK, acc.pitchingK, STRIKEOUT_THRESHOLDS) { m ->
                            plaques.add(
                                CareerMilestonePlaque(
                                    id = "ms_k_${aKey}_$m",
                                    category = "PITCHING",
                                    milestoneNumber = m,
                                    title = "${ordinalLabel(m)} Pitching Strikeout",
                                    holderName = acc.displayName,
                                    holderPlayerIds = acc.playerIds.toSet(),
                                    teamName = side.name,
                                    teamColorHex = sideColor,
                                    achievedDate = game.date,
                                    gameId = game.id,
                                    seasonTag = seasonLabel,
                                    matchupSummary = matchup,
                                    detailNote = "${acc.displayName} fanned ${ps.k} batters over ${formatIp(ps.outsRecorded)} IP ($matchup).",
                                )
                            )
                        }
                    }
                }
            }

            // 4. Catcher Caught-Stealing Milestones
            buildGameCatcherScorecard(game, teams).forEach { csRow ->
                if (csRow.csRecorded > 0) {
                    val cColor = csRow.teamId?.let { teamColorById[it] } ?: "#183829"
                    val aKey = resolveAthleteKey(csRow.playerId, csRow.name)
                    val acc = athletes.getOrPut(aKey) {
                        AthleteAcc(aKey, csRow.name, csRow.teamShort, cColor)
                    }
                    acc.playerIds.add(csRow.playerId)
                    val prevCs = acc.catcherCs
                    acc.catcherCs += csRow.csRecorded
                    emitCrossedThresholds(prevCs, acc.catcherCs, CATCHER_CS_THRESHOLDS) { m ->
                        plaques.add(
                            CareerMilestonePlaque(
                                id = "ms_cs_${aKey}_$m",
                                category = "SPEED_DEFENSE",
                                milestoneNumber = m,
                                title = "${ordinalLabel(m)} Runner Caught Stealing",
                                holderName = acc.displayName,
                                holderPlayerIds = acc.playerIds.toSet(),
                                teamName = csRow.teamShort,
                                teamColorHex = cColor,
                                achievedDate = game.date,
                                gameId = game.id,
                                seasonTag = seasonLabel,
                                matchupSummary = matchup,
                                detailNote = "${acc.displayName} threw out ${csRow.csRecorded} base stealer(s) behind the plate.",
                            )
                        )
                    }
                }
            }
        }

        // Order newest first for Trophy Room browsing while keeping higher milestones prominent on same date
        val orderedPlaques = plaques.sortedWith(
            compareByDescending<CareerMilestonePlaque> { it.achievedDate }
                .thenByDescending { it.milestoneNumber }
                .thenBy { it.holderName }
        )

        return TrophyVaultSummary(
            totalScoredGames = realGames.size,
            seasonsCovered = seasons.toList(),
            totalCareerHitsLogged = totalHitsAll,
            totalCareerStrikeoutsLogged = totalStrikeoutsAll,
            plaques = orderedPlaques,
        )
    }

    fun formatTrophyVaultKeepsakeText(
        vault: TrophyVaultSummary,
        holderFilter: String = "",
    ): String {
        val list = if (holderFilter.isBlank()) {
            vault.plaques
        } else {
            vault.plaques.filter {
                it.holderName.contains(holderFilter, ignoreCase = true) ||
                    it.teamName.contains(holderFilter, ignoreCase = true)
            }
        }
        return buildString {
            appendLine("🏆 DIAMOND SCOREKEEPER — VERIFIED TROPHY & MILESTONE VAULT")
            appendLine("Games Scored: ${vault.totalScoredGames} • Seasons: ${vault.seasonsCovered.joinToString(", ").ifBlank { "—" }}")
            appendLine("Verified Hits Logged: ${vault.totalCareerHitsLogged} • Strikeouts Logged: ${vault.totalCareerStrikeoutsLogged}")
            appendLine()
            if (list.isEmpty()) {
                appendLine("No milestones recorded yet for this filter.")
            } else {
                list.forEach { p ->
                    appendLine("• [${p.achievedDate}] ${p.holderName} — ${p.title}: ${p.detailNote}")
                }
            }
        }.trim()
    }

    // =========================================================================
    // v27.0.0 WAVE 10: HISTORICAL MLB CLASSIC GAME INTERACTIVE REPLAYER CATALOG
    // =========================================================================

    val CLASSIC_MLB_REPLAY_CATALOG: List<ClassicMlbReplayGame> = listOf(
        ClassicMlbReplayGame(
            id = "classic_2008_ws_g5_phi",
            dateIso = "2008-10-29",
            badge = "2008 WS CLINCHER",
            title = "Phillies Win 2008 World Series (Game 5 vs. Rays)",
            venue = "Citizens Bank Park • Philadelphia, PA",
            awayAbbr = "TB",
            awayName = "Tampa Bay Rays",
            awayColorHex = "#092C5C",
            homeAbbr = "PHI",
            homeName = "Philadelphia Phillies",
            homeColorHex = "#E81828",
            steps = listOf(
                ClassicMlbReplayStep(1, 1, "bottom", 0, 0, 0, 2, 2, 0, 2, true, true, false, "Shane Victorino", "Scott Kazmir", "1B", 0.30f, 0.44f, "Victorino 2-Run Single!", "With the bases loaded in a drenched 1st inning, Shane Victorino lines a 2-run single to left for a 2-0 Phillies lead."),
                ClassicMlbReplayStep(2, 4, "top", 1, 4, 0, 2, 3, 0, 1, false, false, false, "Carlos Pena", "Cole Hamels", "HR", 0.84f, 0.12f, "Carlos Pena Solo HR", "Carlos Pena drives a solo home run to right off World Series MVP Cole Hamels to trim the lead to 2-1."),
                ClassicMlbReplayStep(3, 6, "top", 2, 6, 0, 2, 4, 0, 1, false, false, false, "Evan Longoria", "Cole Hamels", "1B", 0.50f, 0.45f, "Rays Tie Game 5 in the Rain", "B.J. Upton scores on a soaked infield just before MLB suspends Game 5 in the 6th inning tied 2-2."),
                ClassicMlbReplayStep(4, 6, "bottom", 2, 6, 0, 3, 6, 0, 2, true, false, false, "Jayson Werth", "Grant Balfour", "1B", 0.48f, 0.40f, "Resume Night: Werth Go-Ahead Single!", "Moments after Game 5 resumes two nights later, pinch-hitter Geoff Jenkins doubles and Jayson Werth singles him home for a 3-2 lead!"),
                ClassicMlbReplayStep(5, 7, "top", 3, 7, 0, 3, 6, 0, 0, false, false, false, "Rocco Baldelli", "Ryan Madson", "HR", 0.22f, 0.14f, "Baldelli Ties It 3-3", "Rocco Baldelli homers to left-center in the top of the 7th to knot the championship clincher at 3-3."),
                ClassicMlbReplayStep(6, 7, "bottom", 3, 7, 0, 4, 8, 0, 2, true, false, false, "Pedro Feliz", "Chad Bradford", "1B", 0.52f, 0.43f, "Burrell Double & Feliz Go-Ahead RBI!", "Pat Burrell drills a leadoff double off the CF wall, Eric Bruntlett pinch-runs, and Pedro Feliz plates the winning run up the middle — 4-3 Phillies!"),
                ClassicMlbReplayStep(7, 9, "top", 3, 8, 0, 4, 8, 0, 2, false, true, false, " Dioner Navarro", "Brad Lidge", "K", 0.50f, 0.84f, "Carlos Ruiz Nabs Bartlett / 2 Outs!", "After Chase Utley's fake-to-1B spin throw helps nail pinch-runner Fernando Perez at 2nd, Brad Lidge brings South Philly one strike away."),
                ClassicMlbReplayStep(8, 9, "top", 3, 8, 0, 4, 8, 0, 3, false, true, false, "Eric Hinske", "Brad Lidge", "K", 0.50f, 0.86f, "0-2 Slider! THE PHILLIES ARE WORLD CHAMPIONS!", "Brad Lidge buries his 48-for-48 signature slider as Eric Hinske swings through strike three and Carlos Ruiz sprints to the mound!"),
            ),
        ),
        ClassicMlbReplayGame(
            id = "classic_2010_nlds_halladay",
            dateIso = "2010-10-06",
            badge = "HALLADAY NO-NO",
            title = "Roy Halladay Postseason No-Hitter (2010 NLDS Game 1)",
            venue = "Citizens Bank Park • Philadelphia, PA",
            awayAbbr = "CIN",
            awayName = "Cincinnati Reds",
            awayColorHex = "#C6011F",
            homeAbbr = "PHI",
            homeName = "Philadelphia Phillies",
            homeColorHex = "#E81828",
            steps = listOf(
                ClassicMlbReplayStep(1, 1, "top", 0, 0, 0, 0, 0, 0, 3, false, false, false, "Joey Votto", "Roy Halladay", "K", 0.50f, 0.85f, "Doc Sets the Tone — 1-2-3 First", "In his first career postseason start after 12 MLB seasons, Roy Halladay carves through Phillips, Cabrera, and NL MVP Joey Votto."),
                ClassicMlbReplayStep(2, 1, "bottom", 0, 0, 0, 1, 2, 0, 1, false, true, false, "Chase Utley", "Edinson Volquez", "2B", 0.72f, 0.34f, "Phillies Jump Ahead 1-0", "Shane Victorino doubles and scores in the bottom of the 1st to give Halladay all the support he will ever need."),
                ClassicMlbReplayStep(3, 2, "bottom", 0, 0, 0, 4, 5, 0, 2, true, false, false, "Roy Halladay", "Edinson Volquez", "1B", 0.74f, 0.44f, "Halladay Helps Himself with RBI Single!", "Doc laces a clean RBI single into right field during a 3-run 2nd inning, pushing the Phillies ahead 4-0!"),
                ClassicMlbReplayStep(4, 5, "top", 0, 0, 0, 4, 5, 0, 2, true, false, false, "Jay Bruce", "Roy Halladay", "BB", 0.50f, 0.82f, "Lone Baserunner on Full-Count Walk", "On a razor-close 3-2 cutter to Jay Bruce with two outs in the 5th, Cincinnati gets its only baserunner of the afternoon."),
                ClassicMlbReplayStep(5, 8, "top", 0, 0, 0, 4, 5, 0, 3, false, false, false, "Ramon Hernandez", "Roy Halladay", "FO", 0.55f, 0.38f, "24 Down, 3 to Go!", "Halladay retires his 10th straight batter after the 5th-inning walk — 79 strikes in 104 pitches entering the 9th."),
                ClassicMlbReplayStep(6, 9, "top", 0, 0, 0, 4, 5, 0, 3, false, false, false, "Brandon Phillips", "Roy Halladay", "GO", 0.51f, 0.77f, "Ruiz Barehands the Tapper — POSTSEASON NO-HITTER!", "Brandon Phillips dribbles a slow roller in front of the plate; Carlos Ruiz barehands it off his mask and fires to Ryan Howard for just the 2nd postseason no-hitter in MLB history!"),
            ),
        ),
        ClassicMlbReplayGame(
            id = "classic_2022_nlcs_harper",
            dateIso = "2022-10-23",
            badge = "BEDLAM AT BANK",
            title = "Bryce Harper 'Swing of His Life' (2022 NLCS Game 5)",
            venue = "Citizens Bank Park • Philadelphia, PA",
            awayAbbr = "SD",
            awayName = "San Diego Padres",
            awayColorHex = "#2F241D",
            homeAbbr = "PHI",
            homeName = "Philadelphia Phillies",
            homeColorHex = "#E81828",
            steps = listOf(
                ClassicMlbReplayStep(1, 3, "bottom", 0, 1, 0, 2, 3, 0, 1, false, false, false, "Rhys Hoskins", "Yu Darvish", "HR", 0.18f, 0.11f, "Rhys Hoskins 2-Run Blast!", "Rhys Hoskins launches a towering 2-run home run into the left-field seats off Yu Darvish for a 2-0 Phillies lead."),
                ClassicMlbReplayStep(2, 4, "top", 1, 2, 0, 2, 3, 0, 1, false, false, false, "Juan Soto", "Zack Wheeler", "HR", 0.62f, 0.10f, "Juan Soto Solo Homer", "Juan Soto answers with a solo shot to right-center off a dominant Zack Wheeler (6 IP, 8 K) to make it 2-1."),
                ClassicMlbReplayStep(3, 7, "top", 3, 5, 0, 2, 4, 0, 2, false, true, false, "Josh Bell", "Seranthony Dominguez", "2B", 0.78f, 0.35f, "Padres Rally Ahead 3-2 in Rain", "Josh Bell's RBI double and a wild pitch push San Diego in front 3-2 in the top of the 7th."),
                ClassicMlbReplayStep(4, 8, "bottom", 3, 5, 0, 2, 5, 0, 0, true, false, false, "J.T. Realmuto", "Robert Suarez", "1B", 0.28f, 0.46f, "J.T. Realmuto Leadoff Single!", "Leading off the bottom of the 8th against 99-mph flamethrower Robert Suarez, Realmuto pulls a single into left."),
                ClassicMlbReplayStep(5, 8, "bottom", 3, 5, 0, 4, 6, 0, 0, false, false, false, "Bryce Harper", "Robert Suarez", "HR", 0.19f, 0.11f, "BEDLAM AT THE BANK! HARPER 2-RUN HR!", "On a 2-2 98.9-mph fastball, Bryce Harper drives an opposite-field 2-run laser into the left-field bleachers to put Philadelphia up 4-3!"),
                ClassicMlbReplayStep(6, 9, "top", 3, 5, 0, 4, 6, 0, 3, false, true, true, "Austin Nola", "Ranger Suarez", "FO", 0.80f, 0.38f, "Castellanos Makes the Catch — NL CHAMPIONS!", "Ranger Suarez enters on short rest and gets Austin Nola to fly out to Nick Castellanos in right to clinch the 2022 NL Pennant!"),
            ),
        ),
        ClassicMlbReplayGame(
            id = "classic_1960_ws_mazeroski",
            dateIso = "1960-10-13",
            badge = "MAZEROSKI HR",
            title = "Bill Mazeroski Game 7 Walk-Off HR (1960 World Series)",
            venue = "Forbes Field • Pittsburgh, PA",
            awayAbbr = "NYY",
            awayName = "New York Yankees",
            awayColorHex = "#0C2340",
            homeAbbr = "PIT",
            homeName = "Pittsburgh Pirates",
            homeColorHex = "#FDB827",
            steps = listOf(
                ClassicMlbReplayStep(1, 1, "bottom", 0, 0, 0, 2, 1, 0, 2, false, false, false, "Rocky Nelson", "Bob Turley", "HR", 0.84f, 0.12f, "Rocky Nelson 2-Run HR!", "Pirates first baseman Rocky Nelson stakes Pittsburgh to an early 2-0 lead at Forbes Field."),
                ClassicMlbReplayStep(2, 6, "top", 5, 8, 0, 4, 6, 0, 1, false, false, false, "Yogi Berra", "Vern Law", "HR", 0.86f, 0.11f, "Yogi Berra 3-Run Blast — 5-4 Yankees", "Yogi Berra pulls a 3-run homer down the right-field line to swing the lead to New York, 5-4."),
                ClassicMlbReplayStep(3, 8, "bottom", 7, 11, 0, 9, 10, 0, 2, false, false, false, "Hal Smith", "Jim Coates", "HR", 0.17f, 0.11f, "Hal Smith Dramatic 3-Run HR — 9-7 Pirates!", "After Bill Virdon's bad-hop grounder andRoberto Clemente's infield RBI single, catcher Hal Smith crushes a 3-run homer over the left-field wall for a 9-7 Pirates lead!"),
                ClassicMlbReplayStep(4, 9, "top", 9, 13, 0, 9, 10, 0, 3, true, false, false, "Gil McDougald", "Harvey Haddix", "GO", 0.45f, 0.65f, "Mantle Daring Slide Ties Game 7 at 9-9", "Mickey Mantle singles in one run and famously dives back into 1st under Rocky Nelson's tag so Gil McDougald can score the tying run — 9-9 heading to the bottom of the 9th!"),
                ClassicMlbReplayStep(5, 9, "bottom", 9, 13, 0, 10, 11, 0, 0, false, false, false, "Bill Mazeroski", "Ralph Terry", "HR", 0.18f, 0.09f, "OVER THE 406-FT IVY WALL! PIRATES WIN GAME 7!", "At 3:36 PM on a 1-0 slider from Ralph Terry, Bill Mazeroski launches the only Game 7 walk-off home run in World Series history over Yogi Berra and the Forbes Field brick wall!"),
            ),
        ),
        ClassicMlbReplayGame(
            id = "classic_1979_ws_stargell",
            dateIso = "1979-10-17",
            badge = "WE ARE FAMILY",
            title = "Willie Stargell & Pirates Win 1979 World Series Game 7",
            venue = "Memorial Stadium • Baltimore, MD",
            awayAbbr = "PIT",
            awayName = "Pittsburgh Pirates",
            awayColorHex = "#FDB827",
            homeAbbr = "BAL",
            homeName = "Baltimore Orioles",
            homeColorHex = "#DF4601",
            steps = listOf(
                ClassicMlbReplayStep(1, 3, "bottom", 0, 2, 0, 1, 2, 0, 1, false, false, false, "Rich Dauer", "Jim Bibby", "HR", 0.21f, 0.13f, "Rich Dauer Solo HR — 1-0 Orioles", "Baltimore strikes first in Game 7 as Rich Dauer homers to left off Pirates starter Jim Bibby."),
                ClassicMlbReplayStep(2, 6, "top", 2, 5, 0, 1, 3, 0, 1, false, false, false, "Willie Stargell", "Scott McGregor", "HR", 0.83f, 0.10f, "'POPS' STARGELL 2-RUN GO-AHEAD BLAST!", "With Bill Robinson aboard in the 6th, 39-year-old captain Willie Stargell muscles a 2-run home run over the right-field fence to put the 'We Are Family' Pirates on top 2-1!"),
                ClassicMlbReplayStep(3, 8, "bottom", 2, 6, 0, 1, 4, 0, 3, true, true, true, "Terry Crowley", "Kent Tekulve", "GO", 0.56f, 0.63f, "Tekulve Escapes Bases-Loaded Jam!", "Submariner Kent Tekulve induces an inning-ending groundout with the bases loaded in the bottom of the 8th to preserve the 1-run lead."),
                ClassicMlbReplayStep(4, 9, "top", 4, 10, 0, 1, 4, 0, 2, true, true, false, "Omar Moreno", "Tippy Martinez", "1B", 0.50f, 0.42f, "Pirates Tack On 2 Insurance Runs — 4-1!", "Phil Garner doubles, Bill Robinson is hit by a pitch, and Omar Moreno's RBI knock pushes Pittsburgh's Game 7 cushion to 4-1."),
                ClassicMlbReplayStep(5, 9, "bottom", 4, 10, 0, 1, 4, 0, 3, false, false, false, "Pat Kelly", "Kent Tekulve", "FO", 0.50f, 0.34f, "Omar Moreno Squeezes Final Out — 3-1 Comeback Complete!", "Kent Tekulve gets Pat Kelly to fly to Omar Moreno in center field as Pittsburgh completes its comeback from a 3-games-to-1 deficit!"),
            ),
        ),
        ClassicMlbReplayGame(
            id = "classic_1971_ws_clemente",
            dateIso = "1971-10-17",
            badge = "CLEMENTE '71",
            title = "Roberto Clemente & Steve Blass Win 1971 World Series Game 7",
            venue = "Memorial Stadium • Baltimore, MD",
            awayAbbr = "PIT",
            awayName = "Pittsburgh Pirates",
            awayColorHex = "#FDB827",
            homeAbbr = "BAL",
            homeName = "Baltimore Orioles",
            homeColorHex = "#DF4601",
            steps = listOf(
                ClassicMlbReplayStep(1, 3, "top", 0, 0, 0, 0, 1, 0, 3, false, false, false, "Richie Hebner", "Mike Cuellar", "K", 0.50f, 0.85f, "Cuellar & Blass Lock Into Pitchers' Duel", "Orioles lefty Mike Cuellar retires the first 11 Pirates in order while Steve Blass matches zeroes."),
                ClassicMlbReplayStep(2, 4, "top", 1, 1, 0, 0, 1, 0, 2, false, false, false, "Roberto Clemente", "Mike Cuellar", "HR", 0.48f, 0.09f, "ROBERTO CLEMENTE SOLO HR — 14th Straight WS Game w/ Hit!", "Roberto Clemente breaks up Cuellar's perfect stretch with a majestic solo home run over center field — hitting safely in all 14 career World Series games (.414 in 1971)!"),
                ClassicMlbReplayStep(3, 8, "top", 2, 5, 0, 0, 2, 0, 1, false, true, false, "Jose Pagan", "Mike Cuellar", "2B", 0.24f, 0.33f, "Stargell Hustle & Jose Pagan RBI Double!", "Willie Stargell singles and rumbles all the way around from first on Jose Pagan's double into the left-field corner for a 2-0 Pirates lead!"),
                ClassicMlbReplayStep(4, 8, "bottom", 2, 5, 0, 1, 4, 0, 3, false, true, false, "Don Buford", "Steve Blass", "GO", 0.62f, 0.64f, "Blass Limits Orioles Rally to One Run", "Baltimore scratches across a run to cut it to 2-1, but Steve Blass strands the tying run at second base."),
                ClassicMlbReplayStep(5, 9, "bottom", 2, 6, 0, 1, 4, 0, 3, false, false, false, "Merv Rettenmund", "Steve Blass", "GO", 0.42f, 0.64f, "Jackie Hernandez to Bob Robertson — PIRATES ARE CHAMPIONS!", "Merv Rettenmund bounces out to shortstop Jackie Hernandez as Steve Blass completes his 4-hit Game 7 masterpiece and Roberto Clemente is named World Series MVP!"),
            ),
        ),
    )

    fun findClassicMlbReplay(queryOrDateIso: String): ClassicMlbReplayGame? {
        val clean = queryOrDateIso.trim()
        if (clean.isEmpty()) return null
        return CLASSIC_MLB_REPLAY_CATALOG.firstOrNull {
            it.id.equals(clean, ignoreCase = true) ||
                it.dateIso == clean ||
                it.badge.equals(clean, ignoreCase = true)
        }
    }

    // =========================================================================
    // v27.1.0 PHASE II WAVE 1: DOUBLEHEADER GAME 2 INSTANT FLIP, RE24 MATRIX,
    //                         LL REG IV(i) MANDATORY-PLAY & DEFENSIVE SHIFT AUDIT
    // =========================================================================

    val DEFENSIVE_ALIGNMENT_OPTIONS: List<Pair<String, String>> = listOf(
        "STANDARD" to "Standard",
        "INFIELD_IN" to "Infield In",
        "DP_DEPTH" to "DP Depth",
        "CORNERS_IN" to "Corners In",
        "NO_DOUBLES" to "No Doubles",
        "SHIFT_PULL" to "Pull Shade",
    )

    /**
     * 1-Tap Doubleheader "Game 2 Instant Flip":
     * - Optionally swaps Home & Visitor from Game 1.
     * - Evaluates real Game 1 pitch counts against [pitchRules] rest tiers (any pitcher exceeding
     *   the 0-day-rest threshold — typically `>20` pitches under Little League / Pitch Smart — is
     *   flagged ineligible for the Game 2 mound and automatically rotated off `P` onto an eligible
     *   fresh arm so no exhausted arm starts Game 2 by mistake!).
     * - Optionally rotates continuous batting orders to begin right where Game 1's last batter left off.
     */
    fun buildDoubleheaderGame2Model(
        game1: GameModel,
        pitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
        swapHomeAway: Boolean = true,
        rotateContinuousOrder: Boolean = true,
        dateOverride: String = game1.date,
    ): Pair<GameModel, DoubleheaderCarryoverSummary> {
        val st1 = deriveGameState(game1)
        val zeroDayMax = pitchRules.restTiers
            .filter { it.restDays == 0 }
            .maxOfOrNull { it.max }
            ?: 20

        val armRows = mutableListOf<DoubleheaderArmCarryoverRow>()

        fun prepareSideForGame2(
            origSetup: GameSideSetup,
            derivedSide: SideDerivedState,
            newRoleLabel: String,
        ): Pair<GameSideSetup, String> {
            val lockedOutIds = mutableSetOf<String>()
            derivedSide.pitcherStats.values
                .filter { it.pitches > 0 }
                .forEach { ps ->
                    val effPitches = ps.officialPitchOverride ?: ps.pitches
                    val tierRest = pitchRules.restTiers
                        .firstOrNull { effPitches in it.min..it.max }
                        ?.restDays
                        ?: if (effPitches > zeroDayMax) 4 else 0
                    // Under Little League Reg VI(b)/(d), pitching in >1 game in a day is restricted
                    // (or requires <= zeroDayMax threshold in travel/Pitch Smart doubleheaders).
                    val eligibleGame2 = !game1.rules.trackPitchLimits || (effPitches <= zeroDayMax && tierRest == 0)
                    if (!eligibleGame2) lockedOutIds.add(ps.playerId)
                    val note = if (eligibleGame2) {
                        "Eligible ($effPitches P ≤ ${zeroDayMax}P 0-day cap)"
                    } else {
                        "LOCKED OUT for Game 2 ($effPitches P • ${tierRest}d rest req)"
                    }
                    armRows.add(
                        DoubleheaderArmCarryoverRow(
                            sideLabel = "${derivedSide.shortName} ($newRoleLabel)",
                            playerId = ps.playerId,
                            number = ps.number,
                            name = ps.name,
                            game1Pitches = effPitches,
                            restDaysRequired = tierRest,
                            eligibleForGame2Mound = eligibleGame2,
                            statusNote = note,
                        )
                    )
                }

            val baseLineup = origSetup.lineup.ifEmpty { derivedSide.lineup }
            val rotatedLineup = if (
                rotateContinuousOrder &&
                game1.rules.lineupMode == "continuous" &&
                baseLineup.size > 1
            ) {
                val pivot = derivedSide.batterIdx.coerceIn(0, baseLineup.lastIndex)
                if (pivot == 0) baseLineup else baseLineup.drop(pivot) + baseLineup.take(pivot)
            } else {
                baseLineup
            }

            val nextDef = origSetup.defense.toMutableMap()
            val curStarterId = nextDef["P"].orEmpty()
            val pitchedAnyInG1 = derivedSide.pitcherStats.values.filter { it.pitches > 0 }.map { it.playerId }.toSet()

            // Pick a fresh arm for Game 2 if the Game 1 starter is locked out OR threw pitches in Game 1!
            if (curStarterId.isBlank() || curStarterId in lockedOutIds || curStarterId in pitchedAnyInG1) {
                val pool = origSetup.roster.ifEmpty { rotatedLineup }
                val freshArm = pool.firstOrNull { it.playerId !in lockedOutIds && it.playerId !in pitchedAnyInG1 && it.primaryPos == "P" }
                    ?: pool.firstOrNull { it.playerId !in lockedOutIds && it.playerId !in pitchedAnyInG1 }
                    ?: pool.firstOrNull { it.playerId !in lockedOutIds }
                if (freshArm != null && freshArm.playerId != curStarterId) {
                    // Swap positions cleanly so no fielder disappears from the 9 defensive spots
                    val prevPosOfFresh = nextDef.entries.firstOrNull { it.value == freshArm.playerId }?.key
                    nextDef["P"] = freshArm.playerId
                    if (prevPosOfFresh != null && curStarterId.isNotBlank()) {
                        nextDef[prevPosOfFresh] = curStarterId
                    }
                }
            }

            val nextStarterId = nextDef["P"].orEmpty()
            val nextStarterSlot = (origSetup.roster + rotatedLineup).firstOrNull { it.playerId == nextStarterId }
            val nextStarterLabel = nextStarterSlot?.let { "#${it.number} ${it.name}" } ?: "TBD"

            val syncedLineup = rotatedLineup.map { slot ->
                if (slot.isFlexOnly) slot
                else {
                    val assignedPos = nextDef.entries.firstOrNull { it.value == slot.playerId }?.key
                    if (assignedPos != null) slot.copy(startPos = assignedPos) else slot
                }
            }

            return origSetup.copy(
                lineup = syncedLineup,
                defense = nextDef,
            ) to nextStarterLabel
        }

        val rawNewAwayOrig = if (swapHomeAway) game1.home else game1.away
        val rawNewAwayDerived = if (swapHomeAway) st1.home else st1.away
        val rawNewHomeOrig = if (swapHomeAway) game1.away else game1.home
        val rawNewHomeDerived = if (swapHomeAway) st1.away else st1.home

        val (newAwaySetup, awayStarterLbl) = prepareSideForGame2(rawNewAwayOrig, rawNewAwayDerived, "Away")
        val (newHomeSetup, homeStarterLbl) = prepareSideForGame2(rawNewHomeOrig, rawNewHomeDerived, "Home")

        val baseLoc = game1.location.replace(Regex("\\s*\\(Game\\s*\\d+\\)\\s*$", RegexOption.IGNORE_CASE), "").trim()
        val g2Location = if (baseLoc.isNotBlank()) "$baseLoc (Game 2)" else "Doubleheader Game 2"

        val game2 = GameModel(
            id = "gm_dh2_${System.currentTimeMillis()}",
            sport = game1.sport,
            presetId = game1.presetId,
            rules = game1.rules,
            date = dateOverride.ifBlank { todayIso() },
            location = g2Location,
            status = "live",
            away = newAwaySetup,
            home = newHomeSetup,
            events = emptyList(),
            redoStack = emptyList(),
            updatedAt = System.currentTimeMillis(),
        )

        val summary = DoubleheaderCarryoverSummary(
            game1ScoreHeadline = "Game 1: ${st1.away.shortName} ${st1.away.runs} — ${st1.home.shortName} ${st1.home.runs}",
            swappedHomeAway = swapHomeAway,
            rotatedContinuousOrder = rotateContinuousOrder && game1.rules.lineupMode == "continuous",
            awayNextStarterName = "${newAwaySetup.shortName}: $awayStarterLbl",
            homeNextStarterName = "${newHomeSetup.shortName}: $homeStarterLbl",
            armRows = armRows,
        )
        return game2 to summary
    }

    // Empirical 24-Base-Out Run-Expectancy (`RE24`) & `P(Score >= 1)` Matrix:
    // Key = Pair(baseMask, outs), where baseMask = (if R1 1 else 0) + (if R2 2 else 0) + (if R3 4 else 0)
    private val RE24_TABLE: Map<Pair<Int, Int>, Pair<Double, Int>> = mapOf(
        // Bases Empty (0)
        (0 to 0) to (0.50 to 28), (0 to 1) to (0.27 to 16), (0 to 2) to (0.10 to 7),
        // R1 Only (1)
        (1 to 0) to (0.88 to 43), (1 to 1) to (0.52 to 27), (1 to 2) to (0.22 to 13),
        // R2 Only (2)
        (2 to 0) to (1.13 to 62), (2 to 1) to (0.68 to 40), (2 to 2) to (0.32 to 22),
        // R1 & R2 (3)
        (3 to 0) to (1.46 to 63), (3 to 1) to (0.91 to 43), (3 to 2) to (0.44 to 23),
        // R3 Only (4)
        (4 to 0) to (1.38 to 84), (4 to 1) to (0.96 to 66), (4 to 2) to (0.36 to 26),
        // R1 & R3 (5)
        (5 to 0) to (1.76 to 86), (5 to 1) to (1.15 to 64), (5 to 2) to (0.49 to 28),
        // R2 & R3 (6)
        (6 to 0) to (1.98 to 86), (6 to 1) to (1.38 to 68), (6 to 2) to (0.58 to 26),
        // Bases Loaded (7)
        (7 to 0) to (2.32 to 87), (7 to 1) to (1.55 to 66), (7 to 2) to (0.75 to 32),
    )

    /**
     * Computes real `RE24` Run Expectancy & `P(Score >= 1)` across Swing Away, Sac Bunt,
     * Steal / Hit-and-Run, and Squeeze/Infield-In adjustments — incorporating the active batter's
     * 100% real scored contact & strikeout history when available (`0` synthetic stats!).
     */
    fun computeRe24DecisionMatrix(
        st: DerivedGameState,
        allGames: List<GameModel> = emptyList(),
    ): Re24DecisionReport {
        val safeOuts = st.outs.coerceIn(0, 2)
        val r1 = st.bases[1] != null
        val r2 = st.bases[2] != null
        val r3 = st.bases[3] != null
        val mask = (if (r1) 1 else 0) + (if (r2) 2 else 0) + (if (r3) 4 else 0)

        val (baseRe, baseP1) = RE24_TABLE[mask to safeOuts] ?: (0.50 to 28)
        val runnersLabel = when (mask) {
            0 -> "Bases Empty"
            1 -> "Runner on 1B"
            2 -> "Runner on 2B"
            3 -> "Runners on 1B & 2B"
            4 -> "Runner on 3B"
            5 -> "Runners on 1B & 3B"
            6 -> "Runners on 2B & 3B"
            else -> "Bases Loaded"
        }

        // Gather real career plate appearances for current batter across allGames + current game
        val curBatter = st.currentBatter
        var realPa = 0
        var realAb = 0
        var realHits = 0
        var realK = 0
        var realSac = 0
        if (curBatter != null) {
            val bNorm = curBatter.name.trim().lowercase(Locale.US)
            allGames.forEach { g ->
                val gst = deriveGameState(g)
                listOf(gst.away, gst.home).forEach { side ->
                    side.batterStats.values.forEach { bs ->
                        if (bs.playerId == curBatter.playerId || bs.name.trim().lowercase(Locale.US) == bNorm) {
                            realPa += bs.pa
                            realAb += bs.ab
                            realHits += bs.h
                            realK += bs.k
                            realSac += bs.sac
                        }
                    }
                }
            }
            // Include active game if not yet in allGames
            if (realPa == 0) {
                st.offense.batterStats[curBatter.playerId]?.let { bs ->
                    realPa += bs.pa
                    realAb += bs.ab
                    realHits += bs.h
                    realK += bs.k
                    realSac += bs.sac
                }
            }
        }

        val batterContactPct = if (realAb > 0) (((realAb - realK) * 100.0) / realAb).roundToInt() else -1
        val batterSummary = if (curBatter == null) {
            "Batter: —"
        } else if (realPa == 0) {
            "#${curBatter.number} ${curBatter.name}: — (0 tracked PA — using baseline RE24)"
        } else {
            val avgTxt = if (realAb > 0) fmtRate(realHits.toDouble(), realAb.toDouble()) else "—"
            "#${curBatter.number} ${curBatter.name}: $realHits-for-$realAb ($avgTxt) • Contact ${if (batterContactPct >= 0) "$batterContactPct%" else "—"}${if (realSac > 0) " • $realSac SAC" else ""}"
        }

        // Slight empirical hitter adjustment when real sample >= 3 AB
        val hitterFactor = if (realAb >= 3) {
            val avg = realHits.toDouble() / realAb
            (0.85 + (avg - 0.260) * 0.9).coerceIn(0.72, 1.28)
        } else 1.0

        val swingRe = (baseRe * hitterFactor)
        val swingP1 = (baseP1 * hitterFactor).roundToInt().coerceIn(4, 96)

        val rows = mutableListOf<Re24TacticRow>()
        rows.add(
            Re24TacticRow(
                tacticCode = "SWING_AWAY",
                tacticTitle = "Swing Away",
                expectedRunsText = String.format(Locale.US, "%.2f R", swingRe),
                scoreOnePlusPct = swingP1,
                deltaRe24Text = if (kotlin.math.abs(swingRe - baseRe) < 0.01) "Baseline" else String.format(Locale.US, "%+.2f R", swingRe - baseRe),
                coachingNote = "Maximizes multi-run ceiling and keeps all 3 outs alive for a big inning.",
                isRecommendedForOneRun = false,
                isRecommendedForBigInning = false,
            )
        )

        // Option 2: Sacrifice Bunt (valid when outs < 2 and at least 1 runner on base)
        if (safeOuts < 2 && mask > 0) {
            val (postSuccessMask, runsOnSac) = when (mask) {
                1 -> 2 to 0 // R1 -> R2
                2 -> 4 to 0 // R2 -> R3
                3 -> 6 to 0 // R1 & R2 -> R2 & R3
                4 -> 0 to 1 // Safety/Suicide Squeeze scores R3!
                5 -> 2 to 1 // Squeeze scores R3, R1 -> R2
                6 -> 4 to 1 // Squeeze scores R3, R2 -> R3
                else -> 6 to 1 // Bases loaded squeeze scores R3, R1&R2 -> R2&R3
            }
            val (succReNext, succP1Next) = RE24_TABLE[postSuccessMask to (safeOuts + 1)] ?: (0.10 to 7)
            val buntSuccessRate = if (mask >= 4) 0.72 else 0.80 // Squeeze carries higher pop/tag risk
            val failRe = (RE24_TABLE[mask to (safeOuts + 1)]?.first ?: 0.25)
            val failP1 = (RE24_TABLE[mask to (safeOuts + 1)]?.second ?: 15)

            val buntExpectedRe = buntSuccessRate * (runsOnSac + succReNext) + (1.0 - buntSuccessRate) * failRe
            val buntScore1Pct = if (runsOnSac >= 1) {
                (buntSuccessRate * 100.0 + (1.0 - buntSuccessRate) * failP1).roundToInt().coerceIn(5, 95)
            } else {
                (buntSuccessRate * succP1Next + (1.0 - buntSuccessRate) * failP1).roundToInt().coerceIn(5, 95)
            }
            val isSqueeze = mask >= 4
            rows.add(
                Re24TacticRow(
                    tacticCode = if (isSqueeze) "SQUEEZE_BUNT" else "SAC_BUNT",
                    tacticTitle = if (isSqueeze) "Safety / Suicide Squeeze Bunt" else "Sacrifice Bunt",
                    expectedRunsText = String.format(Locale.US, "%.2f R", buntExpectedRe),
                    scoreOnePlusPct = buntScore1Pct,
                    deltaRe24Text = String.format(Locale.US, "%+.2f R", buntExpectedRe - swingRe),
                    coachingNote = if (isSqueeze) {
                        "High-leverage 1-run play with R3 and <2 outs — trades an out for immediate plate pressure."
                    } else {
                        "Trades 1 out to move runner(s) into scoring position; best in late 1-run games or low-contact spots."
                    },
                    isRecommendedForOneRun = false,
                    isRecommendedForBigInning = false,
                )
            )
        }

        // Option 3: Steal Open Base (valid when R1 with 2B open, or R2 with 3B open, and rules.allowSteals)
        if (st.rules.allowSteals && ((r1 && !r2) || (r2 && !r3))) {
            val (stealSuccMask, targetBagLbl, breakevenPct) = if (r1 && !r2) {
                val m = (mask - 1) + 2
                Triple(m, "Steal 2B", 72)
            } else {
                val m = (mask - 2) + 4
                Triple(m, "Steal 3B", 78)
            }
            val csMask = if (r1 && !r2) mask - 1 else mask - 2
            val (succRe, succP1) = RE24_TABLE[stealSuccMask to safeOuts] ?: (baseRe to baseP1)
            val (csRe, csP1) = if (safeOuts + 1 >= 3) (0.0 to 0) else (RE24_TABLE[csMask to (safeOuts + 1)] ?: (0.10 to 7))
            val assumedSbRate = if (st.sport == "softball" || !st.rules.proRules) 0.78 else 0.75
            val stealRe = assumedSbRate * succRe + (1.0 - assumedSbRate) * csRe
            val stealP1 = (assumedSbRate * succP1 + (1.0 - assumedSbRate) * csP1).roundToInt().coerceIn(4, 96)
            rows.add(
                Re24TacticRow(
                    tacticCode = "STEAL_BASE",
                    tacticTitle = "$targetBagLbl (Break-Even ${breakevenPct}%)",
                    expectedRunsText = String.format(Locale.US, "%.2f R", stealRe),
                    scoreOnePlusPct = stealP1,
                    deltaRe24Text = String.format(Locale.US, "%+.2f R", stealRe - swingRe),
                    coachingNote = "Advances into scoring position without burning a batter out whenever pitcher slide-step + pop time > 3.35s.",
                    isRecommendedForOneRun = false,
                    isRecommendedForBigInning = false,
                )
            )
        }

        // Determine best 1-run tactic (highest scoreOnePlusPct) and best big-inning tactic (highest expectedRuns)
        val bestOneIdx = rows.indices.maxByOrNull { rows[it].scoreOnePlusPct } ?: 0
        val bestBigIdx = rows.indices.maxByOrNull {
            rows[it].expectedRunsText.removeSuffix(" R").toDoubleOrNull() ?: 0.0
        } ?: 0

        val markedRows = rows.mapIndexed { idx, row ->
            row.copy(
                isRecommendedForOneRun = idx == bestOneIdx,
                isRecommendedForBigInning = idx == bestBigIdx,
            )
        }

        return Re24DecisionReport(
            baseOutLabel = "$runnersLabel • $safeOuts ${if (safeOuts == 1) "Out" else "Outs"}",
            baseRe24 = baseRe,
            baseScoreOnePlusPct = baseP1,
            batterSummaryNote = batterSummary,
            oneRunRecommendation = "Need 1 Run: ${markedRows[bestOneIdx].tacticTitle} (${markedRows[bestOneIdx].scoreOnePlusPct}% P≥1R)",
            bigInningRecommendation = "Big Inning: ${markedRows[bestBigIdx].tacticTitle} (${markedRows[bestBigIdx].expectedRunsText})",
            tactics = markedRows,
        )
    }

    /**
     * Little League Regulation IV(i) / Cal Ripken / Youth Continuous Mandatory-Play Guardrail:
     * Tracks exact real defensive outs played on the field (`6 outs` required) and real plate
     * appearances (`1 PA` required) for every rostered player on both teams!
     */
    fun computeMandatoryPlayCompliance(
        game: GameModel,
        st: DerivedGameState = deriveGameState(game),
        requiredDefOuts: Int = 6,
        requiredPa: Int = 1,
    ): MandatoryPlayComplianceReport {
        val awayDefOuts = mutableMapOf<String, Int>()
        val homeDefOuts = mutableMapOf<String, Int>()

        val running = mutableListOf<GameEvent>()
        var prevOuts = 0
        var prevHalf = "top"
        var prevInning = 1

        game.events.forEach { ev ->
            val before = deriveGameState(game.copy(events = running.toList()))
            running.add(ev)
            val after = deriveGameState(game.copy(events = running.toList()))

            // Calculate how many outs were recorded on this event while `before.defense` was on the field
            val outsRecordedOnEvent = when {
                ev.type == "END_HALF" || (ev.type == "BOOTH_ADJUST" && ev.target == "NEXT_HALF") -> 0
                after.inning != before.inning || after.half != before.half -> {
                    (3 - before.outs).coerceIn(0, 3)
                }
                after.outs > before.outs -> (after.outs - before.outs).coerceIn(0, 3)
                else -> 0
            }

            if (outsRecordedOnEvent > 0) {
                val targetMap = if (before.defenseKey == "away") awayDefOuts else homeDefOuts
                before.defense.defense.values.distinct().forEach { fielderId ->
                    if (fielderId.isNotBlank()) {
                        targetMap[fielderId] = (targetMap[fielderId] ?: 0) + outsRecordedOnEvent
                    }
                }
            }
            prevOuts = after.outs
            prevHalf = after.half
            prevInning = after.inning
        }

        fun buildPendingForSide(
            sideKey: String,
            side: SideDerivedState,
            defOutsMap: Map<String, Int>,
        ): List<MandatoryPlayPlayerRow> {
            val allRoster = (side.roster + side.lineup).distinctBy { it.playerId }
            return allRoster.mapNotNull { slot ->
                val outsPlayed = defOutsMap[slot.playerId] ?: 0
                val pa = side.batterStats[slot.playerId]?.pa ?: 0
                val needOuts = (requiredDefOuts - outsPlayed).coerceAtLeast(0)
                val needPa = if (slot.isFlexOnly) 0 else (requiredPa - pa).coerceAtLeast(0)
                if (needOuts > 0 || needPa > 0) {
                    MandatoryPlayPlayerRow(
                        sideKey = sideKey,
                        teamShort = side.shortName,
                        playerId = slot.playerId,
                        number = slot.number,
                        name = slot.name,
                        defensiveOutsPlayed = outsPlayed,
                        plateAppearances = pa,
                        defOutsNeeded = needOuts,
                        atBatsNeeded = needPa,
                    )
                } else null
            }
        }

        val awayPending = buildPendingForSide("away", st.away, awayDefOuts)
        val homePending = buildPendingForSide("home", st.home, homeDefOuts)
        val warningStartInning = max(1, st.regInnings - 2) // Inning 4 in a 6-inning LL game; Inning 5 in a 7-inning game
        val isYouthOrContinuous = !game.rules.proRules && (game.rules.lineupMode == "continuous" || game.rules.trackPitchLimits)
        val warningActive = isYouthOrContinuous && !st.isOver && st.inning >= warningStartInning &&
            (awayPending.isNotEmpty() || homePending.isNotEmpty())

        val totalPending = awayPending.size + homePending.size
        val headline = when {
            totalPending == 0 -> "All rostered players have met Mandatory Play ($requiredDefOuts Def Outs + $requiredPa PA)"
            warningActive -> "⚠ Reg IV(i) Mandatory Play: $totalPending player(s) still need ${requiredDefOuts} Def Outs / ${requiredPa} AB before game ends!"
            else -> "$totalPending player(s) still working toward $requiredDefOuts Def Outs + $requiredPa PA"
        }

        return MandatoryPlayComplianceReport(
            requiredDefOuts = requiredDefOuts,
            requiredPa = requiredPa,
            isWarningWindowActive = warningActive,
            awayPending = awayPending,
            homePending = homePending,
            headlineBanner = headline,
        )
    }

    /**
     * Evaluates real balls-in-play out conversion & hits allowed by tagged `defensiveAlignment`
     * (`STANDARD`, `INFIELD_IN`, `DP_DEPTH`, `CORNERS_IN`, `NO_DOUBLES`, `SHIFT_PULL`).
     * Returns `"—"` whenever `0` balls in play have been recorded under an alignment.
     */
    fun summarizeDefensiveAlignmentEffectiveness(
        games: List<GameModel>,
    ): List<DefensiveAlignmentEffectivenessRow> {
        class AlignAcc(val code: String, val label: String, var bip: Int = 0, var outs: Int = 0, var hits: Int = 0)

        val accByCode = linkedMapOf<String, AlignAcc>()
        DEFENSIVE_ALIGNMENT_OPTIONS.forEach { (code, lbl) ->
            accByCode[code] = AlignAcc(code, lbl)
        }

        val nonBipCodes = setOf("BB", "IBB", "HBP", "K", "KC", "D3K", "CI")
        games.forEach { g ->
            g.events.forEach { ev ->
                if (ev.type == "PLAY" && ev.defensiveAlignment.isNotBlank() && ev.code !in nonBipCodes) {
                    val acc = accByCode.getOrPut(ev.defensiveAlignment) {
                        AlignAcc(ev.defensiveAlignment, ev.defensiveAlignment)
                    }
                    acc.bip += 1
                    val isHit = ev.code in setOf("1B", "BUNT1B", "2B", "3B", "HR")
                    val outsOnPlay = (if (ev.batterOut) 1 else 0) + ev.runnerMoves.count { it.out }
                    if (isHit) acc.hits += 1
                    if (outsOnPlay > 0) acc.outs += 1
                }
            }
        }

        return accByCode.values.map { acc ->
            val pctTxt = if (acc.bip > 0) "${((acc.outs * 100.0) / acc.bip).roundToInt()}%" else "—"
            DefensiveAlignmentEffectivenessRow(
                alignmentCode = acc.code,
                alignmentLabel = acc.label,
                ballsInPlay = acc.bip,
                outsRecorded = acc.outs,
                hitsAllowed = acc.hits,
                outConversionPctText = pctTxt,
            )
        }
    }

    // =========================================================================
    // v27.2.0 PHASE II WAVE 2: HITTER APPROACH LAB, GRANULAR QAB BREAKDOWN,
    //                         COUNT-LEVERAGE SPLITS, TRAJECTORY & 9-ZONE GRIDS
    // =========================================================================

    val STRIKE_ZONE_9_LABELS: Map<Int, String> = mapOf(
        1 to "Up-L",
        2 to "Up-Mid",
        3 to "Up-R",
        4 to "Mid-L",
        5 to "Heart",
        6 to "Mid-R",
        7 to "Low-L",
        8 to "Low-Mid",
        9 to "Low-R",
    )

    private fun matchesTargetAthlete(slot: LineupSlot?, playerId: String, normName: String): Boolean {
        if (slot == null) return false
        if (playerId.isNotBlank() && slot.playerId == playerId) return true
        return normName.isNotBlank() && slot.name.trim().lowercase(Locale.US) == normName
    }

    /**
     * 1. Granular Quality At-Bat (`QAB`) Reason Breakdown (100% real scored PAs; `"—"` when `0 PA`).
     * Credits and explains every productive reason a young hitter helped the team win:
     * - Hard Contact (`1B/BUNT1B/2B/3B/HR`, `LO`, or tagged `BARREL`/`LINER`)
     * - 6+ Pitch Battle (wearing down opposing pitch count)
     * - Productive Runner-Advancing Out (`<2` outs before play and `>=1` runner advanced cleanly)
     * - Walk / Hit-By-Pitch (`BB`, `IBB`, `HBP`)
     * - Two-Out RBI Clutch Play (`2` outs before play and `>=1` RBI driven in)
     * - Sacrifice Bunt / Sac Fly (`SAC`, `SF`)
     */
    fun computeGranularQabBreakdown(
        player: PlayerModel,
        team: TeamModel? = null,
        allGames: List<GameModel>,
    ): GranularQabBreakdown {
        val normName = player.name.trim().lowercase(Locale.US)
        var totalPa = 0
        var totalQab = 0
        var hardCnt = 0
        var battle6Cnt = 0
        var runnerAdvOutCnt = 0
        var bbHbpCnt = 0
        var twoOutRbiCnt = 0
        var sacCnt = 0

        val scopedGames = if (team != null) {
            allGames.filter { it.away.teamId == team.id || it.home.teamId == team.id }
        } else allGames

        scopedGames.forEach { g ->
            val running = mutableListOf<GameEvent>()
            g.events.forEach { ev ->
                val before = deriveGameState(g.copy(events = running.toList()))
                running.add(ev)
                val after = deriveGameState(g.copy(events = running.toList()))

                val curBatter = before.currentBatter
                if (matchesTargetAthlete(curBatter, player.id, normName)) {
                    val beforePa = curBatter?.let { before.offense.batterStats[it.playerId]?.pa ?: 0 } ?: 0
                    val afterSide = if (before.offenseKey == "away") after.away else after.home
                    val afterBs = curBatter?.let { afterSide.batterStats[it.playerId] }
                    val afterPa = afterBs?.pa ?: beforePa

                    if (afterPa > beforePa) {
                        totalPa += 1
                        val preRbi = curBatter?.let { before.offense.batterStats[it.playerId]?.rbi ?: 0 } ?: 0
                        val postRbi = afterBs?.rbi ?: preRbi
                        val rbiEarned = (postRbi - preRbi).coerceAtLeast(0)

                        val pitchesInPa = if (ev.type == "PITCH") {
                            before.currentPaPitches.size + 1
                        } else {
                            val zeroIbb = ev.code == "IBB" && g.rules.autoIBBZeroPitches
                            before.currentPaPitches.size + (if (zeroIbb) 0 else ev.pitchesAdded)
                        }

                        val resolvedCode = when {
                            ev.type == "PLAY" -> ev.code
                            ev.type == "PITCH" && ev.call == "BALL" -> "BB"
                            ev.type == "PITCH" -> if (ev.call == "CALLED_STRIKE") "KC" else "K"
                            ev.type == "PRO_EVENT" && ev.action == "PITCH_CLOCK_VIOLATION" -> {
                                if (ev.violator == "pitcher") "BB" else "KC"
                            }
                            ev.type == "PRO_EVENT" && ev.action == "ILLEGAL_PITCH" -> "BB"
                            else -> ev.code
                        }

                        val isHit = resolvedCode in setOf("1B", "BUNT1B", "2B", "3B", "HR")
                        val isHard = isHit || resolvedCode == "LO" || ev.contactQuality in setOf("BARREL", "LINER")
                        val isBattle6 = pitchesInPa >= 6
                        val isWalkHbp = resolvedCode in setOf("BB", "IBB", "HBP")
                        val isSac = resolvedCode in setOf("SAC", "SF")
                        val isTwoOutRbi = before.outs == 2 && rbiEarned > 0
                        val advancedRunnerOnOut = ev.type == "PLAY" &&
                            !isHit &&
                            !isWalkHbp &&
                            before.outs < 2 &&
                            ev.runnerMoves.any { !it.out && (it.scored || it.to > it.from) }

                        if (isHard) hardCnt += 1
                        if (isBattle6) battle6Cnt += 1
                        if (isWalkHbp) bbHbpCnt += 1
                        if (isSac) sacCnt += 1
                        if (isTwoOutRbi) twoOutRbiCnt += 1
                        if (advancedRunnerOnOut) runnerAdvOutCnt += 1

                        if (isHard || isBattle6 || isWalkHbp || isSac || isTwoOutRbi || advancedRunnerOnOut) {
                            totalQab += 1
                        }
                    }
                }
            }
        }

        val pctTxt = if (totalPa > 0) "${((totalQab * 100.0) / totalPa).roundToInt()}%" else "—"
        val note = when {
            totalPa == 0 -> "No plate appearances logged yet — QAB reasons populate automatically from real scored games."
            totalQab == 0 -> "Keep hunting pitches in the heart of the zone — hard lineouts, 6-pitch battles, and moving runners all earn QABs!"
            else -> {
                val drivers = buildList {
                    if (hardCnt > 0) add("$hardCnt hard-hit/hit PA")
                    if (battle6Cnt > 0) add("$battle6Cnt deep 6+ pitch battle(s)")
                    if (bbHbpCnt > 0) add("$bbHbpCnt walk/HBP")
                    if (runnerAdvOutCnt > 0) add("$runnerAdvOutCnt team runner-advancing out(s)")
                    if (twoOutRbiCnt > 0) add("$twoOutRbiCnt clutch 2-out RBI")
                }.joinToString(", ")
                "Earned $totalQab Quality At-Bats ($pctTxt) powered by $drivers."
            }
        }

        return GranularQabBreakdown(
            totalPa = totalPa,
            totalQab = totalQab,
            qabPctText = pctTxt,
            hardContactCount = hardCnt,
            sixPlusPitchBattles = battle6Cnt,
            runnerAdvancedOuts = runnerAdvOutCnt,
            walksAndHbp = bbHbpCnt,
            twoOutRbiPlays = twoOutRbiCnt,
            sacBuntsAndFlies = sacCnt,
            encouragingSummaryNote = note,
        )
    }

    /**
     * 2. Count-Leverage Batting Splits (`First Pitch 0-0`, `Hitter Ahead`, `Even Count`,
     * `Pitcher Ahead`, and `All Two-Strike Finishes`). Untracked buckets render `"—"`.
     */
    fun computeCountLeverageSplits(
        player: PlayerModel,
        team: TeamModel? = null,
        allGames: List<GameModel>,
    ): List<CountLeverageSplitRow> {
        class CountAcc(
            val code: String,
            val label: String,
            var pa: Int = 0,
            var ab: Int = 0,
            var hits: Int = 0,
            var singles: Int = 0,
            var doubles: Int = 0,
            var triples: Int = 0,
            var hr: Int = 0,
            var bb: Int = 0,
            var hbp: Int = 0,
            var sf: Int = 0,
            var k: Int = 0,
        ) {
            fun record(resolvedCode: String) {
                pa += 1
                when (resolvedCode) {
                    "BB", "IBB" -> bb += 1
                    "HBP" -> hbp += 1
                    "SF" -> sf += 1
                    "SAC", "CI" -> Unit
                    else -> {
                        ab += 1
                        when (resolvedCode) {
                            "1B", "BUNT1B" -> { hits += 1; singles += 1 }
                            "2B" -> { hits += 1; doubles += 1 }
                            "3B" -> { hits += 1; triples += 1 }
                            "HR" -> { hits += 1; hr += 1 }
                        }
                        if (resolvedCode in setOf("K", "KC", "D3K")) k += 1
                    }
                }
            }

            fun toRow(): CountLeverageSplitRow {
                val tb = singles + 2 * doubles + 3 * triples + 4 * hr
                val obpDen = ab + bb + hbp + sf
                return CountLeverageSplitRow(
                    bucketCode = code,
                    bucketLabel = label,
                    pa = pa,
                    ab = ab,
                    hits = hits,
                    xbh = doubles + triples + hr,
                    bb = bb + hbp,
                    k = k,
                    avgText = if (ab > 0) fmtRate(hits.toDouble(), ab.toDouble()) else "—",
                    obpText = if (obpDen > 0) fmtRate((hits + bb + hbp).toDouble(), obpDen.toDouble()) else "—",
                    slgText = if (ab > 0) fmtRate(tb.toDouble(), ab.toDouble()) else "—",
                    kPctText = if (pa > 0) "${((k * 100.0) / pa).roundToInt()}%" else "—",
                )
            }
        }

        val firstPitch = CountAcc("FIRST_PITCH", "First Pitch (0-0)")
        val ahead = CountAcc("HITTER_AHEAD", "Hitter Ahead (1-0, 2-0, 3-0, 2-1, 3-1)")
        val even = CountAcc("EVEN", "Even Count (1-1, 2-2)")
        val behind = CountAcc("BEHIND", "Pitcher Ahead (0-1, 0-2, 1-2)")
        val allTwoStrike = CountAcc("TWO_STRIKE", "Two-Strike Finishes (*-2 & 3-2)")

        val normName = player.name.trim().lowercase(Locale.US)
        val scopedGames = if (team != null) {
            allGames.filter { it.away.teamId == team.id || it.home.teamId == team.id }
        } else allGames

        scopedGames.forEach { g ->
            val running = mutableListOf<GameEvent>()
            g.events.forEach { ev ->
                val before = deriveGameState(g.copy(events = running.toList()))
                running.add(ev)
                val after = deriveGameState(g.copy(events = running.toList()))

                val curBatter = before.currentBatter
                if (matchesTargetAthlete(curBatter, player.id, normName)) {
                    val beforePa = curBatter?.let { before.offense.batterStats[it.playerId]?.pa ?: 0 } ?: 0
                    val afterSide = if (before.offenseKey == "away") after.away else after.home
                    val afterPa = curBatter?.let { afterSide.batterStats[it.playerId]?.pa ?: beforePa } ?: beforePa

                    if (afterPa > beforePa) {
                        val b = before.balls
                        val s = before.strikes
                        val resolvedCode = when {
                            ev.type == "PLAY" -> ev.code
                            ev.type == "PITCH" && ev.call == "BALL" -> "BB"
                            ev.type == "PITCH" -> if (ev.call == "CALLED_STRIKE") "KC" else "K"
                            ev.type == "PRO_EVENT" && ev.action == "PITCH_CLOCK_VIOLATION" -> {
                                if (ev.violator == "pitcher") "BB" else "KC"
                            }
                            ev.type == "PRO_EVENT" && ev.action == "ILLEGAL_PITCH" -> "BB"
                            else -> ev.code
                        }

                        when {
                            b == 0 && s == 0 -> firstPitch.record(resolvedCode)
                            (s == 0 && b >= 1) || (s == 1 && b >= 2) || (b == 3 && s == 2) -> ahead.record(resolvedCode)
                            b == s -> even.record(resolvedCode)
                            else -> behind.record(resolvedCode)
                        }
                        if (s == 2) {
                            allTwoStrike.record(resolvedCode)
                        }
                    }
                }
            }
        }

        return listOf(
            firstPitch.toRow(),
            ahead.toRow(),
            even.toRow(),
            behind.toRow(),
            allTwoStrike.toRow(),
        )
    }

    /**
     * 3. Ground-Ball / Line-Drive / Fly-Ball (`GB / LD / FB / Pop-Up %`) & Directional Spray Profile
     * for either a Hitter (`asPitcher = false`) or Pitcher (`asPitcher = true`).
     * Returns `"—"` whenever `0` balls in play have been recorded.
     */
    fun computeBattedBallTrajectoryProfile(
        playerId: String,
        playerName: String = "",
        batsHand: String = "R",
        asPitcher: Boolean = false,
        allGames: List<GameModel>,
    ): BattedBallTrajectoryProfile {
        val normName = playerName.trim().lowercase(Locale.US)
        val nonBip = setOf("BB", "IBB", "HBP", "K", "KC", "D3K", "CI")
        var bip = 0
        var gb = 0
        var ld = 0
        var fb = 0
        var pop = 0
        var pullCnt = 0
        var centerCnt = 0
        var oppoCnt = 0

        allGames.forEach { g ->
            val running = mutableListOf<GameEvent>()
            g.events.forEach { ev ->
                if (ev.type == "PLAY" && ev.code !in nonBip) {
                    val snap = deriveGameState(g.copy(events = running.toList()))
                    val targetSlot = if (asPitcher) snap.currentPitcher else snap.currentBatter
                    if (matchesTargetAthlete(targetSlot, playerId, normName)) {
                        bip += 1
                        val code = ev.code
                        when {
                            code in setOf("PO", "IFF") -> pop += 1
                            code == "LO" || (ev.contactQuality in setOf("BARREL", "LINER") && code != "HR") -> ld += 1
                            code in setOf("GO", "DP", "FC", "BUNT1B", "SAC") || ev.shortGameStyle.isNotBlank() -> gb += 1
                            code in setOf("FO", "SF", "HR") -> fb += 1
                            code in setOf("2B", "3B") -> ld += 1
                            code == "1B" -> {
                                val sy = ev.sprayY ?: if (ev.location.isNotBlank()) {
                                    defaultSprayCoordsForZone(ev.location, false)?.second ?: 0.45f
                                } else 0.45f
                                if (sy >= 0.56f || ev.contactQuality == "SOFT") gb += 1 else ld += 1
                            }
                            else -> gb += 1 // ROE
                        }

                        val sx = ev.sprayX ?: if (ev.location.isNotBlank()) {
                            defaultSprayCoordsForZone(ev.location, code in setOf("2B", "3B", "HR"))?.first
                        } else null
                        if (sx != null) {
                            val hitterBats = snap.currentBatter?.bats?.uppercase(Locale.US) ?: batsHand.uppercase(Locale.US)
                            val batLeft = hitterBats == "L" || (hitterBats == "S" && (snap.currentPitcher?.throwsHand ?: "R") == "R")
                            when {
                                sx < 0.39f -> if (batLeft) oppoCnt += 1 else pullCnt += 1
                                sx > 0.61f -> if (batLeft) pullCnt += 1 else oppoCnt += 1
                                else -> centerCnt += 1
                            }
                        }
                    }
                }
                running.add(ev)
            }
        }

        if (bip == 0) {
            return BattedBallTrajectoryProfile(
                ballsInPlay = 0,
                groundBalls = 0,
                lineDrives = 0,
                flyBalls = 0,
                popUps = 0,
                gbPctText = "—",
                ldPctText = "—",
                fbPctText = "—",
                popUpPctText = "—",
                gbFbRatioText = "—",
                pullPctText = "—",
                centerPctText = "—",
                oppoPctText = "—",
                tendencyHeadline = "0 Balls in Play logged yet",
            )
        }

        fun pct(n: Int): String = "${((n * 100.0) / bip).roundToInt()}%"
        val airTotal = fb + pop
        val gbFbRatio = if (airTotal > 0) String.format(Locale.US, "%.2f", gb.toDouble() / airTotal.toDouble()) else "—"
        val dirTotal = pullCnt + centerCnt + oppoCnt
        val pullTxt = if (dirTotal > 0) "${((pullCnt * 100.0) / dirTotal).roundToInt()}%" else "—"
        val centTxt = if (dirTotal > 0) "${((centerCnt * 100.0) / dirTotal).roundToInt()}%" else "—"
        val oppoTxt = if (dirTotal > 0) "${((oppoCnt * 100.0) / dirTotal).roundToInt()}%" else "—"

        val headline = when {
            ((ld * 100) / bip) >= 35 -> "Line-Drive Gap Profile (${pct(ld)} LD)"
            gb > airTotal + 1 -> if (asPitcher) "Ground-Ball Sinker Profile (${pct(gb)} GB)" else "Ground-Ball / Speed Profile (${pct(gb)} GB)"
            airTotal > gb + 1 -> "Elevated Fly-Ball Profile (${pct(fb)} FB)"
            else -> "Balanced All-Fields Trajectory (${pct(gb)} GB / ${pct(ld)} LD / ${pct(fb)} FB)"
        }

        return BattedBallTrajectoryProfile(
            ballsInPlay = bip,
            groundBalls = gb,
            lineDrives = ld,
            flyBalls = fb,
            popUps = pop,
            gbPctText = pct(gb),
            ldPctText = pct(ld),
            fbPctText = pct(fb),
            popUpPctText = pct(pop),
            gbFbRatioText = gbFbRatio,
            pullPctText = pullTxt,
            centerPctText = centTxt,
            oppoPctText = oppoTxt,
            tendencyHeadline = headline,
        )
    }

    /**
     * 4. Local Scorebook 9-Zone + Chase-Zone Batter Damage Grid (100% real charted `pitchZone` 1..13,
     * zero synthetic fallback zones!). Supports:
     * - `"DAMAGE_SLG"`: Real SLG per zone (`1..9` & `10..13`), `"—"` when `0` zone AB.
     * - `"CONTACT_PCT"`: Real swing contact % (`(Swings - Whiffs) / Swings`) per zone.
     * - `"CAGE_9ZONE"`: Real 9-Zone Tee & Front-Toss Barrel/LD % from [cageLogs].
     */
    fun buildLocalScorebookZoneDamageGrid(
        player: PlayerModel,
        team: TeamModel? = null,
        allGames: List<GameModel>,
        cageLogs: List<CageHittingSessionLog> = emptyList(),
        metricMode: String = "DAMAGE_SLG",
    ): SavantZoneHeatmap {
        val normName = player.name.trim().lowercase(Locale.US)

        if (metricMode == "CAGE_9ZONE") {
            val myCage = cageLogs.filter {
                it.batterId == player.id || it.batterName.trim().lowercase(Locale.US) == normName
            }
            val swingsByZ = IntArray(10)
            val barrelsByZ = IntArray(10)
            var totalZonedSwings = 0
            myCage.forEach { log ->
                if (log.zoneSwings.isNotEmpty()) {
                    log.zoneSwings.forEach { (z, cnt) ->
                        if (z in 1..9) {
                            swingsByZ[z] += cnt
                            totalZonedSwings += cnt
                        }
                    }
                    log.zoneBarrels.forEach { (z, cnt) ->
                        if (z in 1..9) barrelsByZ[z] += cnt
                    }
                } else if (log.targetZone in 1..9 && log.totalSwings > 0) {
                    swingsByZ[log.targetZone] += log.totalSwings
                    barrelsByZ[log.targetZone] += log.lineDrivesBarrels
                    totalZonedSwings += log.totalSwings
                }
            }
            val core = (1..9).map { z ->
                val sw = swingsByZ[z]
                if (sw > 0) {
                    val pct = ((barrelsByZ[z] * 100.0) / sw).roundToInt().coerceIn(0, 100)
                    val heat = ((pct - 20f) / 60f).coerceIn(0.06f, 0.98f)
                    SavantZoneCell(z, heat, "$pct%", sw)
                } else {
                    SavantZoneCell(z, 0.50f, "—", 0)
                }
            }
            val shadow = listOf(11, 12, 13, 14).map { SavantZoneCell(it, 0.35f, "—", 0) }
            return SavantZoneHeatmap(
                title = "9-Zone Cage Tee & Front-Toss Barrel Grid",
                subtitle = if (totalZonedSwings > 0) "$totalZonedSwings zoned cage swings • Line-drive / barrel %"
                else "0 zoned cage swings logged yet — select a target zone in Practice Lab -> Cage",
                metricLabel = "CAGE LD %",
                coreZones = core,
                shadowZones = shadow,
            )
        }

        // Map ScoreEngine 10..13 chase quadrants -> SavantZoneHeatmap 11..14 shadow indices
        fun mapToSavantIdx(rawZ: Int): Int = when (rawZ) {
            in 1..9 -> rawZ
            10 -> 11
            11 -> 12
            12 -> 13
            13 -> 14
            else -> 0
        }

        val abByZ = IntArray(15)
        val tbByZ = IntArray(15)
        val swingsByZ = IntArray(15)
        val contactsByZ = IntArray(15)
        var trackedEvents = 0

        val scopedGames = if (team != null) {
            allGames.filter { it.away.teamId == team.id || it.home.teamId == team.id }
        } else allGames

        scopedGames.forEach { g ->
            val running = mutableListOf<GameEvent>()
            var lastPitchZoneInPa = 0
            g.events.forEach { ev ->
                val snap = deriveGameState(g.copy(events = running.toList()))
                if (snap.currentPaPitches.isEmpty()) lastPitchZoneInPa = 0

                if (matchesTargetAthlete(snap.currentBatter, player.id, normName)) {
                    if (ev.type == "PITCH") {
                        if (ev.pitchZone in 1..13) lastPitchZoneInPa = ev.pitchZone
                        val sz = mapToSavantIdx(ev.pitchZone)
                        if (sz > 0 && ev.call in setOf("SWINGING_STRIKE", "FOUL", "FOUL_BUNT")) {
                            swingsByZ[sz] += 1
                            trackedEvents += 1
                            if (ev.call != "SWINGING_STRIKE") {
                                contactsByZ[sz] += 1
                            }
                            // If this swinging strike was strike 3, also count the completed AB in that zone!
                            if (ev.call == "SWINGING_STRIKE" && snap.strikes == 2) {
                                abByZ[sz] += 1
                            }
                        } else if (sz > 0 && ev.call == "CALLED_STRIKE" && snap.strikes == 2) {
                            abByZ[sz] += 1
                            trackedEvents += 1
                        }
                    } else if (ev.type == "PLAY") {
                        val effectiveRawZ = if (ev.pitchZone in 1..13) ev.pitchZone else lastPitchZoneInPa
                        val sz = mapToSavantIdx(effectiveRawZ)
                        if (sz > 0 && ev.code !in setOf("BB", "IBB", "HBP", "CI")) {
                            trackedEvents += 1
                            if (ev.code != "KC") {
                                swingsByZ[sz] += 1
                                if (ev.code !in setOf("K", "D3K")) {
                                    contactsByZ[sz] += 1
                                }
                            }
                            if (ev.code !in setOf("SAC", "SF")) {
                                abByZ[sz] += 1
                                val tb = when (ev.code) {
                                    "1B", "BUNT1B" -> 1
                                    "2B" -> 2
                                    "3B" -> 3
                                    "HR" -> 4
                                    else -> 0
                                }
                                tbByZ[sz] += tb
                            }
                        }
                        lastPitchZoneInPa = 0
                    }
                }
                running.add(ev)
            }
        }

        return if (metricMode == "CONTACT_PCT") {
            fun buildContactCell(z: Int): SavantZoneCell {
                val sw = swingsByZ[z]
                if (sw <= 0) return SavantZoneCell(z, 0.50f, "—", 0)
                val pct = ((contactsByZ[z] * 100.0) / sw).roundToInt().coerceIn(0, 100)
                val heat = ((pct - 40f) / 55f).coerceIn(0.06f, 0.97f)
                return SavantZoneCell(z, heat, "$pct%", sw)
            }
            SavantZoneHeatmap(
                title = "9-Zone + Chase Swing Contact Grid",
                subtitle = if (trackedEvents > 0) "$trackedEvents real charted zone swings • Contact %"
                else "0 charted zone swings yet — tap Strike-Zone locations while scoring",
                metricLabel = "CONTACT %",
                coreZones = (1..9).map(::buildContactCell),
                shadowZones = listOf(11, 12, 13, 14).map(::buildContactCell),
            )
        } else {
            fun buildSlgCell(z: Int): SavantZoneCell {
                val ab = abByZ[z]
                if (ab <= 0) return SavantZoneCell(z, 0.50f, "—", 0)
                val slg = tbByZ[z].toDouble() / ab.toDouble()
                val heat = ((slg - 0.150) / 0.850).toFloat().coerceIn(0.06f, 0.98f)
                return SavantZoneCell(z, heat, fmtRate(tbByZ[z].toDouble(), ab.toDouble()), ab)
            }
            SavantZoneHeatmap(
                title = "9-Zone + Chase Batter Damage Grid (SLG)",
                subtitle = if (trackedEvents > 0) "Built 100% from real charted scorebook pitch zones (SLG per zone)"
                else "0 charted zone ABs yet — tap Strike-Zone locations while scoring",
                metricLabel = "ZONE SLG",
                coreZones = (1..9).map(::buildSlgCell),
                shadowZones = listOf(11, 12, 13, 14).map(::buildSlgCell),
            )
        }
    }

    /**
     * 5. Complete Hitter Approach Lab & Encouraging Mid-Season Coaching Report Builder.
     * Combines Granular QABs, Count-Leverage Splits, Batted-Ball Trajectory, 9-Zone + Chase
     * Plate Discipline (`Z-Swing %` & `Chase %`), and 2 grounded Scout-Law-aligned practice cues!
     */
    fun buildHitterApproachLabReport(
        player: PlayerModel,
        team: TeamModel,
        allGames: List<GameModel>,
        cageLogs: List<CageHittingSessionLog> = emptyList(),
    ): HitterApproachLabReport {
        val normName = player.name.trim().lowercase(Locale.US)
        val qab = computeGranularQabBreakdown(player, team, allGames)
        val countSplits = computeCountLeverageSplits(player, team, allGames)
        val trajectory = computeBattedBallTrajectoryProfile(
            playerId = player.id,
            playerName = player.name,
            batsHand = player.bats,
            asPitcher = false,
            allGames = allGames,
        )
        val damageGrid = buildLocalScorebookZoneDamageGrid(player, team, allGames, cageLogs, "DAMAGE_SLG")
        val contactGrid = buildLocalScorebookZoneDamageGrid(player, team, allGames, cageLogs, "CONTACT_PCT")
        val cageGrid = buildLocalScorebookZoneDamageGrid(player, team, allGames, cageLogs, "CAGE_9ZONE")

        // Real Plate-Discipline In-Zone Swing % (`1..9`) vs. Out-of-Zone Chase % (`10..13`)
        var inZonePitches = 0
        var inZoneSwings = 0
        var outZonePitches = 0
        var chaseSwings = 0

        allGames.filter { it.away.teamId == team.id || it.home.teamId == team.id }.forEach { g ->
            val running = mutableListOf<GameEvent>()
            g.events.forEach { ev ->
                val snap = deriveGameState(g.copy(events = running.toList()))
                if (matchesTargetAthlete(snap.currentBatter, player.id, normName)) {
                    if (ev.type == "PITCH" && ev.pitchZone in 1..13) {
                        val swung = ev.call in setOf("SWINGING_STRIKE", "FOUL", "FOUL_BUNT")
                        if (ev.pitchZone in 1..9) {
                            inZonePitches += 1
                            if (swung) inZoneSwings += 1
                        } else {
                            outZonePitches += 1
                            if (swung) chaseSwings += 1
                        }
                    } else if (ev.type == "PLAY" && ev.pitchZone in 1..13 && ev.code !in setOf("BB", "IBB", "HBP", "KC", "CI")) {
                        if (ev.pitchZone in 1..9) {
                            inZonePitches += 1
                            inZoneSwings += 1
                        } else {
                            outZonePitches += 1
                            chaseSwings += 1
                        }
                    }
                }
                running.add(ev)
            }
        }

        val zSwingTxt = if (inZonePitches > 0) "${((inZoneSwings * 100.0) / inZonePitches).roundToInt()}%" else "—"
        val chaseTxt = if (outZonePitches > 0) "${((chaseSwings * 100.0) / outZonePitches).roundToInt()}%" else "—"

        // Generate 2 encouraging, grounded coaching focus cues tailored strictly to real observed data
        val cues = mutableListOf<String>()
        if (qab.totalPa == 0) {
            cues.add("Game-Ready Mindset: Step in looking to drive a chest-to-thigh strike up the middle on time.")
            cues.add("9-Zone Cage Prep: Log a 15-swing Tee or Front-Toss round across Heart (Z5) and Mid-Away to build barrel feel.")
        } else {
            if (outZonePitches >= 3 && ((chaseSwings * 100) / outZonePitches) >= 38) {
                cues.add("Two-Strike Zone Discipline: Lay off borderline chase pitches (${chaseTxt} chase rate) until two strikes, then choke up a half-inch and battle.")
            } else if (inZonePitches >= 3 && ((inZoneSwings * 100) / inZonePitches) < 55) {
                cues.add("Hunt Your Fastball Early: Trust your eyes and stay aggressive on strikes in Zones 4–6 (${zSwingTxt} in-zone swing rate).")
            } else {
                val twoK = countSplits.firstOrNull { it.bucketCode == "TWO_STRIKE" }
                if (twoK != null && twoK.pa >= 2 && twoK.k >= (twoK.pa + 1) / 2) {
                    cues.add("Two-Strike Approach: Widen your base slightly at 2 strikes and think line drive back through the middle of the diamond.")
                } else {
                    cues.add("Count Leverage Strength: Keep attacking early strikes when ahead in the count — your disciplined plate approach sets the tone for the lineup.")
                }
            }

            val coldestCore = damageGrid.coreZones.filter { it.sampleCount > 0 }.minByOrNull { it.heat }
            if (coldestCore != null) {
                val zLbl = STRIKE_ZONE_9_LABELS[coldestCore.zone] ?: "Zone ${coldestCore.zone}"
                cues.add("Next Open-Day Cage Goal: Run 10 Tee + 10 Front-Toss reps on $zLbl (Zone ${coldestCore.zone}) driving firm line drives through the big part of the field.")
            } else if (trajectory.popUps > 0 && trajectory.ballsInPlay >= 3 && ((trajectory.popUps * 100) / trajectory.ballsInPlay) >= 25) {
                cues.add("Barrel Plane Cue: Focus on top-hand palm-up contact through the top half of the ball on high-tee reps to turn pop-ups into gap liners.")
            } else {
                cues.add("Base-path & Team Hustle: Keep sprinting hard through 1B on every ball in play — great teammates create pressure every at-bat.")
            }
        }

        return HitterApproachLabReport(
            player = player,
            teamName = team.name,
            teamShort = team.shortName,
            colorHex = team.colorHex,
            qab = qab,
            countSplits = countSplits,
            trajectory = trajectory,
            damageZoneGrid = damageGrid,
            contactZoneGrid = contactGrid,
            cageZoneGrid = cageGrid,
            totalInZoneSwings = inZoneSwings,
            totalInZonePitches = inZonePitches,
            inZoneSwingPctText = zSwingTxt,
            totalChaseSwings = chaseSwings,
            totalOutOfZonePitches = outZonePitches,
            chasePctText = chaseTxt,
            encouragingFocusCues = cues.take(2),
        )
    }

    // =========================================================================
    // v27.4.0 PHASE II WAVE 4: BLEACHER PRIVACY FORMATTING, 3-WINDOW FOREARM
    //                         WRISTBAND GENERATOR & ERROR EXTRA-PITCH ARM AUDIT
    // =========================================================================

    /**
     * Privacy-safe bleacher spotter formatter: returns `FirstName L.` (zero full last name,
     * zero middle name, zero sensitive PII) for Grandparent & Parent Bleacher Roster Cards.
     */
    fun formatBleacherSafePlayerName(fullName: String): String {
        val tokens = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return "Player"
        if (tokens.size == 1) return tokens[0]
        val first = tokens.first()
        val lastInitial = tokens.last().firstOrNull { it.isLetter() }?.uppercaseChar()
        return if (lastInitial != null) "$first $lastInitial." else first
    }

    /**
     * Generates a 3-Window Color-Coded Catcher & Dugout Forearm Wristband Insert Spec
     * (`Window 1: Pitch Calls`, `Window 2: Bunt & Infield Defense`, `Window 3: 1st & 3rd + Offense`)
     * sized strictly to standard physical 3-window athletic forearm wristbands:
     * - `"YOUTH"`: `3.25" x 2.00"` (`234 x 144` PDF points at 72 DPI)
     * - `"VARSITY"`: `4.75" x 2.75"` (`342 x 198` PDF points at 72 DPI)
     */
    fun buildForearmWristbandSpec(
        team: TeamModel,
        sizePreset: String = "YOUTH", // "YOUTH" | "VARSITY"
        seriesSeed: Int = 1,
    ): ForearmWristbandSheetSpec {
        val normSize = if (sizePreset.equals("VARSITY", ignoreCase = true)) "VARSITY" else "YOUTH"
        val (wPt, hPt) = if (normSize == "VARSITY") (342f to 198f) else (234f to 144f)
        val offset = ((seriesSeed.coerceAtLeast(1) - 1) * 17) % 70

        fun code(base: Int, step: Int): String = "%03d".format((base + offset + step * 11) % 900 + 100)

        // Window 1: 3-Column Pitch Calls (Green = Fastball, Gold = Change/Off-Speed, Crimson = Breaker/Chase)
        val pitchLocations = listOf("In / Jam", "Low-Away", "Middle-Down", "High Ladder", "0-2 Waste")
        val w1Rows = pitchLocations.mapIndexed { idx, loc ->
            listOf(
                WristbandCallEntry(code(101, idx), "GREEN", "FB $loc"),
                WristbandCallEntry(code(213, idx), "GOLD", "CH $loc"),
                WristbandCallEntry(code(327, idx), "CRIMSON", "BRK $loc"),
            )
        }
        val win1 = WristbandWindowCard(
            windowNumber = 1,
            windowTitle = "WINDOW 1 • PITCH CALLS (${team.shortName})",
            colHeaders = listOf("FASTBALL (GRN)", "CHANGE (GLD)", "BREAKER (RED)"),
            rows = w1Rows,
        )

        // Window 2: 3-Column Bunt Defense, Cutoffs & Situational Shifts
        val buntRows = listOf(
            listOf(
                WristbandCallEntry(code(402, 0), "GREEN", "Corners Crash"),
                WristbandCallEntry(code(440, 0), "GOLD", "Standard Depth"),
                WristbandCallEntry(code(478, 0), "CRIMSON", "Infield In Home"),
            ),
            listOf(
                WristbandCallEntry(code(402, 1), "GREEN", "Wheel Play 2B"),
                WristbandCallEntry(code(440, 1), "GOLD", "Double-Play Depth"),
                WristbandCallEntry(code(478, 1), "CRIMSON", "No-Doubles Deep"),
            ),
            listOf(
                WristbandCallEntry(code(402, 2), "GREEN", "1B Charge / P Cover"),
                WristbandCallEntry(code(440, 2), "GOLD", "Corners In / MI Back"),
                WristbandCallEntry(code(478, 2), "CRIMSON", "Pickoff 1B Best"),
            ),
            listOf(
                WristbandCallEntry(code(402, 3), "GREEN", "Get 1 Sure Out 1B"),
                WristbandCallEntry(code(440, 3), "GOLD", "Guard Foul Lines"),
                WristbandCallEntry(code(478, 3), "CRIMSON", "Daylight Pick 2B"),
            ),
        )
        val win2 = WristbandWindowCard(
            windowNumber = 2,
            windowTitle = "WINDOW 2 • BUNT & FIELD DEFENSE",
            colHeaders = listOf("BUNT COVERAGE", "ALIGNMENT", "PRESSURE / PICK"),
            rows = buntRows,
        )

        // Window 3: 3-Column 1st & 3rd Defense + Offensive Basepath Plays
        val firstThirdRows = listOf(
            listOf(
                WristbandCallEntry(code(505, 0), "GREEN", "Throw Thru 2B"),
                WristbandCallEntry(code(543, 0), "GOLD", "Green-Light Steal"),
                WristbandCallEntry(code(581, 0), "CRIMSON", "Take All the Way"),
            ),
            listOf(
                WristbandCallEntry(code(505, 1), "GREEN", "SS Cut / Check R3"),
                WristbandCallEntry(code(543, 1), "GOLD", "Delayed Steal"),
                WristbandCallEntry(code(581, 1), "CRIMSON", "Sac Bunt Move Up"),
            ),
            listOf(
                WristbandCallEntry(code(505, 2), "GREEN", "Fake 2B → Snap 3B"),
                WristbandCallEntry(code(543, 2), "GOLD", "Hit & Run Ground"),
                WristbandCallEntry(code(581, 2), "CRIMSON", "Fake Bunt / Slash"),
            ),
            listOf(
                WristbandCallEntry(code(505, 3), "GREEN", "Pitcher Cut Home"),
                WristbandCallEntry(code(543, 3), "GOLD", "Safety Squeeze"),
                WristbandCallEntry(code(581, 3), "CRIMSON", "Tag Up Hard on Fly"),
            ),
        )
        val win3 = WristbandWindowCard(
            windowNumber = 3,
            windowTitle = "WINDOW 3 • 1ST & 3RD + OFFENSE",
            colHeaders = listOf("1ST & 3RD DEF", "RUN GAME", "BAT / BUNT"),
            rows = firstThirdRows,
        )

        return ForearmWristbandSheetSpec(
            teamName = team.name,
            teamShort = team.shortName,
            sizePreset = normSize,
            widthPoints = wPt,
            heightPoints = hPt,
            seriesSeed = seriesSeed.coerceAtLeast(1),
            windows = listOf(win1, win2, win3),
        )
    }

    /**
     * Unearned-Run & "Extra Pitches Cost by Errors" Arm-Protection Audit:
     * Replays every half-inning of [game] tracking `cleanTheoreticalOuts` (`actualOuts` + defensive
     * errors `ROE`, `CI`, and uncaught third strikes `D3K` where the batter reached safely, plus
     * error-saved runner outs). Once `cleanTheoreticalOuts >= 3` while `actualOuts < 3`, every
     * subsequent pitch thrown in that half-inning is credited as `extraPitchesAfterErrors` so
     * coaches see the true arm load defensive miscues placed on a young pitcher!
     */
    fun computeErrorExtraPitchesAudit(game: GameModel): GameErrorArmAuditReport {
        val finalState = deriveGameState(game)
        val extraPitchesByPitcher = mutableMapOf<String, Int>()
        val extendedInningsByPitcher = mutableMapOf<String, MutableSet<String>>()
        val unearnedRunsAfter3OutsByPitcher = mutableMapOf<String, Int>()

        var currentHalfTag = ""
        var extraOutsFromErrorsInHalf = 0

        val running = mutableListOf<GameEvent>()
        game.events.forEach { ev ->
            val before = deriveGameState(game.copy(events = running.toList()))
            val halfTag = "${before.inning}_${before.half}"
            if (halfTag != currentHalfTag) {
                currentHalfTag = halfTag
                extraOutsFromErrorsInHalf = 0
            }

            val pitcherId = before.currentPitcher?.playerId.orEmpty()
            val cleanOutsBeforeThisEvent = before.outs + extraOutsFromErrorsInHalf
            val inErrorExtendedWindow = cleanOutsBeforeThisEvent >= 3 && before.outs < 3 && !before.isOver

            val pitchesOnThisEvent = when (ev.type) {
                "PITCH" -> 1
                "PLAY" -> {
                    val zeroIbb = ev.code == "IBB" && game.rules.autoIBBZeroPitches
                    if (zeroIbb) 0 else ev.pitchesAdded.coerceAtLeast(0)
                }
                else -> 0
            }

            running.add(ev)
            val after = deriveGameState(game.copy(events = running.toList()))

            if (inErrorExtendedWindow && pitcherId.isNotBlank() && pitchesOnThisEvent > 0) {
                extraPitchesByPitcher[pitcherId] = (extraPitchesByPitcher[pitcherId] ?: 0) + pitchesOnThisEvent
                extendedInningsByPitcher.getOrPut(pitcherId) { mutableSetOf() }.add(halfTag)
            }

            // Did this play score runs after 3 clean outs should have already retired the side?
            val preOffRuns = if (before.offenseKey == "away") before.away.runs else before.home.runs
            val postOffRuns = if (before.offenseKey == "away") after.away.runs else after.home.runs
            val runsScoredOnEvent = (postOffRuns - preOffRuns).coerceAtLeast(0)

            // Check if this event ITSELF was a defensive error / dropped 3rd strike that cost an out
            val missedOutOnEvent = ev.type == "PLAY" &&
                !ev.batterOut &&
                ev.code in setOf("ROE", "D3K", "CI")
            if (missedOutOnEvent) {
                extraOutsFromErrorsInHalf += 1
            }

            val cleanOutsIncludingThisPlay = before.outs + extraOutsFromErrorsInHalf
            if (runsScoredOnEvent > 0 && cleanOutsIncludingThisPlay >= 3 && pitcherId.isNotBlank()) {
                unearnedRunsAfter3OutsByPitcher[pitcherId] =
                    (unearnedRunsAfter3OutsByPitcher[pitcherId] ?: 0) + runsScoredOnEvent
                extendedInningsByPitcher.getOrPut(pitcherId) { mutableSetOf() }.add(halfTag)
            }
        }

        fun buildSideRows(sideKey: String, side: SideDerivedState): List<PitcherErrorExtraPitchRow> {
            return side.pitcherOrder.mapNotNull { pid ->
                val ps = side.pitcherStats[pid] ?: return@mapNotNull null
                val extraP = extraPitchesByPitcher[pid] ?: 0
                val extInns = extendedInningsByPitcher[pid]?.size ?: 0
                val after3Uer = unearnedRunsAfter3OutsByPitcher[pid] ?: 0
                val totalUer = maxOf((ps.r - ps.er).coerceAtLeast(0), after3Uer)
                val adjustedEr = (ps.r - totalUer).coerceAtLeast(0)
                val cleanBase = (ps.pitches - extraP).coerceAtLeast(0)
                val note = when {
                    extraP >= 15 -> "High error tax (+${extraP}P after 3rd clean out) — pull one tier early to protect arm."
                    extraP > 0 -> "+${extraP} extra ${if (extraP == 1) "pitch" else "pitches"} thrown after defensive miscues extended $extInns ${if (extInns == 1) "inning" else "innings"}."
                    else -> "0 extra pitches cost by errors — clean defensive support."
                }
                PitcherErrorExtraPitchRow(
                    sideKey = sideKey,
                    teamShort = side.shortName,
                    pitcherId = pid,
                    pitcherNumber = ps.number,
                    pitcherName = ps.name,
                    officialPitches = ps.pitches,
                    extraPitchesAfterErrors = extraP,
                    cleanBaselinePitches = cleanBase,
                    errorExtendedInnings = extInns,
                    totalRuns = ps.r,
                    earnedRuns = adjustedEr,
                    unearnedRuns = totalUer,
                    unearnedRunsAfterThirdCleanOut = after3Uer,
                    armProtectionNote = note,
                )
            }
        }

        val awayRows = buildSideRows("away", finalState.away)
        val homeRows = buildSideRows("home", finalState.home)
        val allRows = awayRows + homeRows
        val totExtra = allRows.sumOf { it.extraPitchesAfterErrors }
        val totUer = allRows.sumOf { it.unearnedRuns }
        val headline = if (totExtra > 0) {
            "$totExtra extra ${if (totExtra == 1) "pitch" else "pitches"} & $totUer unearned ${if (totUer == 1) "run" else "runs"} caused by extended error innings"
        } else {
            "0 extra pitches caused by 2-out errors or dropped 3rd strikes"
        }

        return GameErrorArmAuditReport(
            awayRows = awayRows,
            homeRows = homeRows,
            totalExtraPitchesInGame = totExtra,
            totalUnearnedRunsInGame = totUer,
            headlineSummary = headline,
        )
    }

    // =========================================================================
    // v28.0.0 MAJOR WAVE 5:
    // 1. SUB-10MS UNIVERSAL QUICK-JUMP SEARCH (`⌘` SPOTLIGHT + ROLE PROFILES)
    // 2. UNTETHERED PIXEL WATCH 4 OFFLINE FULL-GAME EVENT BATCH AUTO-MERGER
    // 3. NO-CAMERA ANIMATED "30-SECOND GAME STORY" STORYBOARD ENGINE
    // 4. ANDROID AUTO HANDS-FREE GAMEDAY AUDIO BRIEFING CATALOG BUILDER
    // =========================================================================

    private val QUICK_JUMP_TOOLS: List<QuickJumpResultItem> = listOf(
        QuickJumpResultItem(
            id = "tool_live_pad",
            category = "TOOL",
            title = "Live Pitch & Diamond Scorepad",
            subtitle = "Score pitches, spray locations, base runners & Pitch Smart alerts",
            actionKey = "OPEN_TAB:LIVE",
            roleTags = setOf(WorkspaceRoleProfile.PARENT_SCORER, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.BROADCAST_BOOTH),
        ),
        QuickJumpResultItem(
            id = "tool_pressbox_3pane",
            category = "TOOL",
            title = "3-Pane Press-Box Master Desk (Tablet / Landscape)",
            subtitle = "Lineups & Bullpen + Interactive Diamond Pad + Live Paper Scorebook Grid side-by-side",
            actionKey = "TOGGLE_PRESSBOX",
            roleTags = setOf(WorkspaceRoleProfile.BROADCAST_BOOTH, WorkspaceRoleProfile.TOURNEY_DIRECTOR, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH),
        ),
        QuickJumpResultItem(
            id = "tool_clicker",
            category = "TOOL",
            title = "Sunlight Backstop Umpire Clicker",
            subtitle = "1000-nit eyes-free B-S-O & pitch counter paired with Pixel Watch 4",
            actionKey = "SCORING_MODE:clicker",
            roleTags = setOf(WorkspaceRoleProfile.UMPIRE_CREW, WorkspaceRoleProfile.PARENT_SCORER),
        ),
        QuickJumpResultItem(
            id = "tool_animated_story_mp4",
            category = "TOOL",
            title = "Animated 30-Second Game Story Video (.MP4)",
            subtitle = "No-camera ESPN-style animated line score, win-prob curve, spray arcs & MVP video",
            actionKey = "OPEN_TAB:SCOREBOOK",
            roleTags = setOf(WorkspaceRoleProfile.PARENT_SCORER, WorkspaceRoleProfile.BROADCAST_BOOTH, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH),
        ),
        QuickJumpResultItem(
            id = "tool_stadium_tv_cam2",
            category = "TOOL",
            title = "Local Wi-Fi Stadium TV & 2-Camera Hotspot Switcher (:8088)",
            subtitle = "Serve 1080p TV Scoreboard & pair a Backstop Angle camera phone offline over hotspot",
            actionKey = "TOGGLE_STADIUM_TV",
            roleTags = setOf(WorkspaceRoleProfile.BROADCAST_BOOTH, WorkspaceRoleProfile.TOURNEY_DIRECTOR),
        ),
        QuickJumpResultItem(
            id = "tool_android_auto_audio",
            category = "TOOL",
            title = "Android Auto Drive-Home Gameday Audio Hub",
            subtitle = "Spoken youth box-score radio recaps, Phillies/Pirates scores & Pitch Smart rest briefing",
            actionKey = "OPEN_AUTO_AUDIO",
            roleTags = setOf(WorkspaceRoleProfile.PARENT_SCORER, WorkspaceRoleProfile.PRO_FAN, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH),
        ),
        QuickJumpResultItem(
            id = "tool_new_game",
            category = "TOOL",
            title = "Start New Baseball or Fastpitch Game",
            subtitle = "Little League, Cal Ripken, USSSA, NFHS, NCAA, USA Softball, MiLB & MLB presets",
            actionKey = "OPEN_TAB:NEW_GAME",
            roleTags = setOf(WorkspaceRoleProfile.PARENT_SCORER, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.TOURNEY_DIRECTOR),
        ),
        QuickJumpResultItem(
            id = "tool_clubhouse",
            category = "TOOL",
            title = "Clubhouse, Hitter Lab, Wristbands & Private CCMA First-Aid",
            subtitle = "Rosters, 9-Zone Cage Lab, 3-Window Forearm Wristbands PDF & First-Aid Vault",
            actionKey = "OPEN_TAB:TEAMS",
            roleTags = setOf(WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.PARENT_SCORER),
        ),
        QuickJumpResultItem(
            id = "tool_keystone_pro_hub",
            category = "TOOL",
            title = "Keystone State Pro Baseball Hub & 2×2 Quad-Box",
            subtitle = "Phillies, Pirates, IronPigs, Curve, Fightin Phils, Senators, SeaWolves & 38 ballpark walls",
            actionKey = "OPEN_TAB:PRO_HUB",
            roleTags = setOf(WorkspaceRoleProfile.PRO_FAN),
        ),
        QuickJumpResultItem(
            id = "tool_encrypted_vault",
            category = "TOOL",
            title = "AES-256-GCM Encrypted Vault & <50 KB Delta Backup",
            subtitle = "Passphrase-protected .dskbackup & instant post-game .dskdelta snapshots",
            actionKey = "OPEN_VAULT",
            roleTags = setOf(WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.TOURNEY_DIRECTOR),
        ),
        QuickJumpResultItem(
            id = "tool_wave6_tourney_complex",
            category = "TOOL",
            title = "Tournament Multi-Field Complex, Clinch Math & Pitch Affidavit PDF",
            subtitle = "Fields 1–6 prep board, LL/USSSA/PGF tiebreaker switcher, umpire grid & signed affidavit .PDF",
            actionKey = "OPEN_EPOCH2:tourney",
            roleTags = setOf(WorkspaceRoleProfile.TOURNEY_DIRECTOR, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH),
        ),
        QuickJumpResultItem(
            id = "tool_wave7_recruiting_records",
            category = "TOOL",
            title = "Showcase Recruiting Dossier PDF, Combine Curves & Club Record Book",
            subtitle = "1-page verified recruiting sheet + QR, all-time records, hitting streaks & 2-strike toughness",
            actionKey = "OPEN_EPOCH2:recruiting",
            roleTags = setOf(WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.PARENT_SCORER),
        ),
        QuickJumpResultItem(
            id = "tool_wave8_rules_academy",
            category = "TOOL",
            title = "50-Scenario Rules Quiz, Cutoff Drag Chalkboard & 3B Sign Academy",
            subtitle = "OBR/LL/NFHS/USA citations, stolen-base battery attribution, sign flashcards & Dugout IQ .PDF",
            actionKey = "OPEN_EPOCH2:academy",
            roleTags = setOf(WorkspaceRoleProfile.UMPIRE_CREW, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH),
        ),
        QuickJumpResultItem(
            id = "tool_wave9_armchair_map",
            category = "TOOL",
            title = "Pro Armchair GM, 3-Day Bullpen Matrix & Scratch-Off PA/US Stadium Map",
            subtitle = "Phillies/Pirates 26-man & AAA sandbox, D-1..D-3 bullpen load, 38-park map & Morning Coffee",
            actionKey = "OPEN_WAVE9:armchair",
            roleTags = setOf(WorkspaceRoleProfile.PRO_FAN),
        ),
        QuickJumpResultItem(
            id = "tool_wave10_v29_studio",
            category = "TOOL",
            title = "v29 Studio: Dugout Voice Q&A, Zero-Router P2P Mesh, BICYFL Bridge & 25-Yr HTML",
            subtitle = "Hands-free dugout Q&A, AES-256 P2P sync, :8088/obs overlay, Paper OCR & 1,000-game SHA-256 audit",
            actionKey = "OPEN_WAVE10:voice",
            roleTags = setOf(WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.BROADCAST_BOOTH, WorkspaceRoleProfile.TOURNEY_DIRECTOR),
        ),
        QuickJumpResultItem(
            id = "tool_waves11_14_fastpitch",
            category = "TOOL",
            title = "Fastpitch Championship Suite: DP/FLEX, Slap Triangle, Windmill Spin & Showcase",
            subtitle = "DP/FLEX wizard, 5-zone slap heat triangle, 35'/40'/43' equiv MPH, Fence Banner PDF & Drop-Dead revert",
            actionKey = "OPEN_FASTPITCH:dpflex",
            roleTags = setOf(WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.TOURNEY_DIRECTOR, WorkspaceRoleProfile.UMPIRE_CREW),
        ),
    )

    private val QUICK_JUMP_RULES: List<QuickJumpResultItem> = listOf(
        QuickJumpResultItem(
            id = "rule_booo",
            category = "RULE",
            title = "OBR 6.03(b) / LL 6.07 — Batting Out of Order",
            subtitle = "Appealed before next pitch = proper batter out; after pitch = improper batter legalized",
            actionKey = "OPEN_RULEBOOK",
            roleTags = setOf(WorkspaceRoleProfile.UMPIRE_CREW, WorkspaceRoleProfile.TOURNEY_DIRECTOR, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH),
        ),
        QuickJumpResultItem(
            id = "rule_iff",
            category = "RULE",
            title = "OBR Definition / LL 2.00 — Infield Fly Rule",
            subtitle = "R1 & R2 (or bases loaded) with <2 outs on fair fly ball catchable by infielder with ordinary effort",
            actionKey = "OPEN_RULEBOOK",
            roleTags = setOf(WorkspaceRoleProfile.UMPIRE_CREW, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH),
        ),
        QuickJumpResultItem(
            id = "rule_d3k",
            category = "RULE",
            title = "OBR 5.05(a)(2) / LL 6.05(b) — Uncaught Third Strike (D3K)",
            subtitle = "Batter may run if 1B is unoccupied, or with 2 outs regardless of 1B occupancy (Majors+)",
            actionKey = "OPEN_RULEBOOK",
            roleTags = setOf(WorkspaceRoleProfile.UMPIRE_CREW, WorkspaceRoleProfile.PARENT_SCORER),
        ),
        QuickJumpResultItem(
            id = "rule_reg_vi",
            category = "RULE",
            title = "Little League Reg VI & MLB Pitch Smart — Rest & Catcher Thresholds",
            subtitle = "Mandatory rest days, Finish-Batter threshold lock & 41+ pitches catcher restriction",
            actionKey = "OPEN_RULEBOOK",
            roleTags = setOf(WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.TOURNEY_DIRECTOR, WorkspaceRoleProfile.UMPIRE_CREW),
        ),
        QuickJumpResultItem(
            id = "rule_reg_iv_i",
            category = "RULE",
            title = "Little League Reg IV(i) — Mandatory Play (6 Defensive Outs + 1 AB)",
            subtitle = "Every rostered athlete must complete 6 defensive outs and 1 plate appearance",
            actionKey = "OPEN_RULEBOOK",
            roleTags = setOf(WorkspaceRoleProfile.YOUTH_TRAVEL_COACH, WorkspaceRoleProfile.TOURNEY_DIRECTOR),
        ),
        QuickJumpResultItem(
            id = "rule_dp_flex",
            category = "RULE",
            title = "NFHS / USA Softball / NCAA — Fastpitch DP/FLEX & Look-Back Circle Rule",
            subtitle = "10-player lineup linking DP offense with FLEX defense + 8-ft pitcher circle look-back rule",
            actionKey = "OPEN_RULEBOOK",
            roleTags = setOf(WorkspaceRoleProfile.UMPIRE_CREW, WorkspaceRoleProfile.YOUTH_TRAVEL_COACH),
        ),
    )

    /**
     * Sub-10ms Pure Offline Universal Quick-Jump Spotlight Search (`⌘`).
     * Searches tools, clubs, individual athletes, scored games, rulebook rules, Ballpark Passport
     * visits, and Frontier District Merit Badge records — boosted/filtered by [roleProfile].
     */
    fun searchUniversalQuickJump(
        query: String,
        teams: List<TeamModel>,
        games: List<GameModel>,
        passportVisits: List<BallparkPassportVisit> = emptyList(),
        meritRecords: List<MeritBadgeWorkbookRecord> = emptyList(),
        roleProfile: String = WorkspaceRoleProfile.ALL_TOOLS,
        limit: Int = 30,
    ): List<QuickJumpResultItem> {
        val normRole = WorkspaceRoleProfile.normalize(roleProfile)
        val q = query.trim().lowercase()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }

        fun matchesTokens(haystack: String): Boolean {
            if (tokens.isEmpty()) return true
            val low = haystack.lowercase()
            return tokens.all { low.contains(it) }
        }

        val results = ArrayList<Pair<Int, QuickJumpResultItem>>(64)

        // 1. Tools (always prioritized at top when empty query or matching)
        QUICK_JUMP_TOOLS.forEach { item ->
            val roleMatch = normRole == WorkspaceRoleProfile.ALL_TOOLS || normRole in item.roleTags
            if (tokens.isEmpty()) {
                if (roleMatch) results.add((if (normRole in item.roleTags) 100 else 80) to item)
            } else if (matchesTokens("${item.title} ${item.subtitle}")) {
                results.add((if (roleMatch) 95 else 75) to item)
            }
        }

        // 2. Scored Games
        games.sortedByDescending { it.date }.forEach { g ->
            val hay = "${g.away.name} ${g.away.shortName} ${g.home.name} ${g.home.shortName} ${g.date} ${g.location} ${g.rules.seasonTag}"
            if (tokens.isNotEmpty() && matchesTokens(hay) || (tokens.isEmpty() && results.size < limit)) {
                val st = deriveGameState(g)
                val scoreTxt = "${st.away.shortName} ${st.away.runs} - ${st.home.runs} ${st.home.shortName} (${if (st.isOver) "FINAL" else "▲▼${st.inning}"})"
                val prio = if (tokens.isEmpty()) 65 else 92
                results.add(
                    prio to QuickJumpResultItem(
                        id = "game_${g.id}",
                        category = "GAME",
                        title = "${g.away.name} @ ${g.home.name}",
                        subtitle = "$scoreTxt • ${g.date} • ${g.location.ifBlank { "Ballpark" }}",
                        actionKey = if (st.isOver) "OPEN_SCOREBOOK:${g.id}" else "OPEN_LIVE:${g.id}",
                        targetId = g.id,
                    )
                )
            }
        }

        // 3. Clubs & Athletes
        teams.forEach { tm ->
            val clubHay = "${tm.name} ${tm.shortName} ${tm.division} ${tm.proLevel} ${tm.sport}"
            if (tokens.isNotEmpty() && matchesTokens(clubHay)) {
                results.add(
                    88 to QuickJumpResultItem(
                        id = "club_${tm.id}",
                        category = "CLUB",
                        title = "${tm.name} (${tm.shortName})",
                        subtitle = "${tm.players.size} Players • ${tm.division.ifBlank { tm.sport.replaceFirstChar { it.uppercase() } }}",
                        actionKey = "OPEN_TAB:TEAMS",
                        targetId = tm.id,
                    )
                )
            }
            if (tokens.isNotEmpty()) {
                tm.players.forEach { pl ->
                    val plHay = "#${pl.number} ${pl.number} ${pl.name} ${pl.primaryPos} ${pl.secondaryPos} ${tm.shortName} ${tm.name}"
                    if (matchesTokens(plHay)) {
                        results.add(
                            86 to QuickJumpResultItem(
                                id = "ath_${tm.id}_${pl.id}",
                                category = "ATHLETE",
                                title = "#${pl.number} ${pl.name}",
                                subtitle = "${tm.name} (${tm.shortName}) • ${pl.primaryPos} • B/T ${pl.bats}/${pl.throwsHand}",
                                actionKey = "OPEN_TAB:TEAMS",
                                targetId = tm.id,
                            )
                        )
                    }
                }
            }
        }

        // 4. Official Rulebook Citations
        QUICK_JUMP_RULES.forEach { rule ->
            val roleMatch = normRole == WorkspaceRoleProfile.UMPIRE_CREW || normRole == WorkspaceRoleProfile.TOURNEY_DIRECTOR
            if ((tokens.isEmpty() && roleMatch) || (tokens.isNotEmpty() && matchesTokens("${rule.title} ${rule.subtitle}"))) {
                results.add((if (roleMatch) 89 else 78) to rule)
            }
        }

        // 5. Ballpark Passport Stamps & Frontier District Merit Badges
        if (tokens.isNotEmpty()) {
            passportVisits.forEach { v ->
                val vHay = "${v.ballparkName} ${v.clubName} ${v.cityState} ${v.visitedDate} ${v.matchupAndScore} passport"
                if (matchesTokens(vHay)) {
                    results.add(
                        82 to QuickJumpResultItem(
                            id = "pass_${v.venueId}",
                            category = "PASSPORT",
                            title = "🏟 ${v.ballparkName} (${v.clubName})",
                            subtitle = "${v.visitedDate} • ${v.matchupAndScore.ifBlank { v.cityState }}",
                            actionKey = "OPEN_TAB:PRO_HUB",
                            targetId = v.venueId,
                        )
                    )
                }
            }
            meritRecords.forEach { mb ->
                val mHay = "${mb.scoutName} ${mb.badgeType} ${mb.unitLabel} ${mb.counselorNotes} merit badge scout frontier"
                if (matchesTokens(mHay)) {
                    results.add(
                        81 to QuickJumpResultItem(
                            id = "merit_${mb.id}",
                            category = "MERIT",
                            title = "⚜ ${mb.badgeType} Merit Badge — ${mb.scoutName}",
                            subtitle = "Frontier District • ${mb.unitLabel.ifBlank { "Unit" }}",
                            actionKey = "OPEN_TAB:TEAMS",
                            targetId = mb.id,
                        )
                    )
                }
            }
        }

        return results
            .sortedByDescending { it.first }
            .map { it.second }
            .distinctBy { it.id }
            .take(limit.coerceAtLeast(1))
    }

    /**
     * Untethered Standalone Pixel Watch 4 Full-Game Offline Queue Merger:
     * Replays an ordered batch of events scored locally on Pixel Watch 4 while the Pixel 10 Pro XL
     * was left in the gear bag (out of Bluetooth range), deduplicating by unique `watchEventId`,
     * collapsing local `UNDO` actions prior to commit, creating a clean live game if none existed,
     * and enforcing Little League `Reg VI(c)` auto pitch-threshold locks!
     *
     * Returns `(updatedGame, mergedEventsCount)`.
     */
    fun mergeStandaloneWatchEventsIntoGame(
        baseGame: GameModel?,
        watchBatchJson: JSONObject,
        pitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
        autoLockPitchThresholds: Boolean = true,
    ): Pair<GameModel, Int> {
        val awayShort = watchBatchJson.optString("awayShort", "VIS").ifBlank { "VIS" }
        val homeShort = watchBatchJson.optString("homeShort", "HOME").ifBlank { "HOME" }
        val game = baseGame ?: run {
            val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
            fun buildQuickWatchSide(shortCode: String, fullLabel: String): GameSideSetup {
                val slots = (1..9).map { idx ->
                    val pos = listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF")[idx - 1]
                    LineupSlot(
                        playerId = "${shortCode}_w$idx",
                        number = idx.toString(),
                        name = "$shortCode Batter $idx",
                        age = 12,
                        startPos = pos,
                        primaryPos = pos,
                    )
                }
                val defMap = slots.associate { it.startPos to it.playerId }
                return GameSideSetup(
                    name = fullLabel,
                    shortName = shortCode,
                    colorHex = if (shortCode == awayShort) "#1E3A8A" else "#183829",
                    roster = slots,
                    lineup = slots,
                    defense = defMap,
                )
            }
            GameModel(
                id = "gm_watch_${System.currentTimeMillis()}",
                sport = "baseball",
                presetId = "bb-ll-majors",
                rules = rules,
                date = todayIso(),
                location = "Scored Untethered on Pixel Watch 4",
                away = buildQuickWatchSide(awayShort, if (awayShort == "VIS") "Visitors" else awayShort),
                home = buildQuickWatchSide(homeShort, if (homeShort == "HOME") "Home" else homeShort),
            )
        }

        val existingWatchTags = game.events
            .mapNotNull { ev ->
                val n = ev.note
                if (n.contains("[wid:")) n.substringAfter("[wid:").substringBefore("]").takeIf { it.isNotBlank() } else null
            }
            .toMutableSet()

        val rawArr = watchBatchJson.optJSONArray("events") ?: JSONArray()
        // 1. Pre-collapse UNDO commands inside the offline watch batch before applying to the scorebook!
        val normalizedBatch = mutableListOf<JSONObject>()
        for (i in 0 until rawArr.length()) {
            val item = rawArr.optJSONObject(i) ?: continue
            val cmd = item.optString("cmd", "")
            val wid = item.optString("id", "").trim()
            if (wid.isNotBlank() && wid in existingWatchTags) continue
            if (cmd == "UNDO") {
                if (normalizedBatch.isNotEmpty()) {
                    normalizedBatch.removeAt(normalizedBatch.lastIndex)
                }
            } else {
                normalizedBatch.add(item)
            }
        }

        var working = game
        var appliedCount = 0

        normalizedBatch.forEach { item ->
            val wid = item.optString("id", "w_${System.nanoTime()}").trim()
            if (wid in existingWatchTags) return@forEach
            val cmd = item.optString("cmd", "")
            val argVal = item.optString("val", "")
            val delta = item.optInt("delta", 1)
            val prevDerived = deriveGameState(working)
            val widTag = "[wid:$wid]"

            val newEv: GameEvent? = when (cmd) {
                "PITCH" -> GameEvent(
                    type = "PITCH",
                    call = argVal.ifBlank { "BALL" },
                    note = widTag,
                )
                "QUICK_PLAY" -> {
                    val code = argVal.ifBlank { "1B" }
                    buildAutoPlayEvent(code, prevDerived, fromQuickMode = false).copy(note = widTag)
                }
                "STEAL_LEAD" -> {
                    val leadBase = listOf(3, 2, 1).firstOrNull { prevDerived.bases[it] != null }
                    if (leadBase != null) {
                        val nextBase = (leadBase + 1).coerceAtMost(4)
                        GameEvent(
                            type = "RUNNER_EVENT",
                            action = "SB",
                            runnerMoves = listOf(RunnerMove(leadBase, nextBase, scored = nextBase == 4)),
                            note = widTag,
                        )
                    } else null
                }
                "ADVANCE_RUNNERS" -> {
                    val moves = listOf(3, 2, 1).mapNotNull { b ->
                        if (prevDerived.bases[b] != null) {
                            val dest = (b + 1).coerceAtMost(4)
                            RunnerMove(b, dest, scored = dest == 4)
                        } else null
                    }
                    if (moves.isNotEmpty()) {
                        GameEvent(
                            type = "RUNNER_EVENT",
                            action = "WP",
                            runnerMoves = moves,
                            note = widTag,
                        )
                    } else null
                }
                "PITCHER_SUB" -> {
                    val defSide = if (prevDerived.defenseKey == "away") working.away else working.home
                    val curPid = prevDerived.currentPitcher?.playerId
                    val nextArm = defSide.roster.firstOrNull { it.playerId != curPid && it.playerId !in prevDerived.defense.pitcherOrder }
                        ?: defSide.roster.firstOrNull { it.playerId != curPid }
                    if (nextArm != null) {
                        val nextDefMap = prevDerived.defense.defense.toMutableMap().apply {
                            put("P", nextArm.playerId)
                        }
                        GameEvent(
                            type = "DEF_SUB",
                            side = prevDerived.defenseKey,
                            defenseMap = nextDefMap,
                            note = widTag,
                        )
                    } else null
                }
                "BOOTH" -> GameEvent(
                    type = "BOOTH_ADJUST",
                    target = argVal.ifBlank { "AWAY_RUN" },
                    delta = delta,
                    note = widTag,
                )
                "END_HALF" -> GameEvent(type = "END_HALF", note = widTag)
                "FIRST_PITCH" -> GameEvent(
                    type = "FIRST_PITCH_STAMP",
                    epochMs = item.optLong("ts", System.currentTimeMillis()),
                    note = widTag,
                )
                else -> null
            }

            if (newEv != null) {
                existingWatchTags.add(wid)
                val mutEvents = (working.events + newEv).toMutableList()
                var cand = working.copy(
                    events = mutEvents,
                    redoStack = emptyList(),
                    updatedAt = System.currentTimeMillis(),
                )
                var nextDer = deriveGameState(cand)
                if (autoLockPitchThresholds && newEv.type in setOf("PITCH", "PLAY")) {
                    detectAutoPitchThresholdLock(prevDerived, nextDer, pitchRules)?.let { (pid, tierMax) ->
                        mutEvents.add(GameEvent(type = "FINISH_BATTER_LOCK", pitcherId = pid, lockedCount = tierMax))
                        cand = cand.copy(events = mutEvents.toList())
                        nextDer = deriveGameState(cand)
                    }
                }
                working = if (nextDer.isOver && cand.status != "final") cand.copy(status = "final") else cand
                appliedCount += 1
            }
        }

        return working to appliedCount
    }

    /**
     * Pure 100%-Real-Data Storyboard Engine for the No-Camera Animated "30-Second Game Story" `.MP4` Exporter.
     * Extracts real inning line scores, win-probability curve, real charted hit spray arcs, MVP stat line,
     * and Pitch Smart / Error Extra-Pitch arm-care summary without ever fabricating fallback plays.
     */
    fun buildAnimatedGameStorySpec(game: GameModel): AnimatedGameStorySpec {
        val st = deriveGameState(game)
        val totalCols = max(st.maxInning, st.regInnings).coerceAtLeast(1)
        val inningNums = (1..totalCols).toList()
        val awayCells = inningNums.map { inn ->
            when {
                st.away.inningRuns.containsKey(inn) -> st.away.inningRuns[inn].toString()
                inn < st.inning || st.isOver -> "0"
                else -> "·"
            }
        }
        val homeCells = inningNums.map { inn ->
            when {
                st.home.inningRuns.containsKey(inn) -> st.home.inningRuns[inn].toString()
                inn < st.inning || (st.isOver && st.home.inningRuns.containsKey(inn)) -> "0"
                st.isOver -> "×"
                else -> "·"
            }
        }

        val wpGraph = buildWinProbGameGraph(game)
        val wpPoints = wpGraph.points.map { it.homeWinProbPct }.ifEmpty { listOf(50, st.homeWinProbPct) }
        val momentumText = wpGraph.biggestSwing?.let { sw ->
            "${sw.inningLabel}: ${sw.playSummary} (${if (sw.swingDeltaPct >= 0) "+" else ""}${sw.swingDeltaPct}% Win Prob)"
        } ?: "Steady pitch-by-pitch battle from first pitch"

        // Extract real base-hit spray arcs from play-by-play events
        val hitCodes = setOf("1B", "BUNT1B", "2B", "3B", "HR")
        val arcs = mutableListOf<AnimatedStorySprayArc>()
        val running = mutableListOf<GameEvent>()
        game.events.forEach { ev ->
            val before = deriveGameState(game.copy(events = running.toList()))
            running.add(ev)
            if (ev.type == "PLAY" && ev.code in hitCodes) {
                val after = deriveGameState(game.copy(events = running.toList()))
                val batter = before.currentBatter
                val batterLbl = batter?.let { "#${it.number} ${it.name.substringAfterLast(' ')}" } ?: before.offense.shortName
                val innLbl = "${if (before.half == "top") "▲" else "▼"}${before.inning}"
                val fallbackCoords = if (ev.location.isNotBlank()) {
                    defaultSprayCoordsForZone(ev.location, ev.code in setOf("2B", "3B", "HR"))
                } else null
                val rawX = ev.sprayX ?: fallbackCoords?.first ?: when (ev.code) {
                    "HR" -> 0.52f
                    "3B" -> 0.72f
                    "2B" -> 0.34f
                    else -> 0.48f
                }
                val rawY = ev.sprayY ?: fallbackCoords?.second ?: when (ev.code) {
                    "HR" -> 0.14f
                    "3B" -> 0.24f
                    "2B" -> 0.29f
                    else -> 0.46f
                }
                arcs.add(
                    AnimatedStorySprayArc(
                        inningLabel = innLbl,
                        batterLabel = batterLbl,
                        playCode = if (ev.code == "BUNT1B") "1B" else ev.code,
                        summary = after.playLog.lastOrNull()?.summary ?: "$batterLbl ${ev.code}",
                        endNormX = rawX.coerceIn(0.10f, 0.90f),
                        endNormY = rawY.coerceIn(0.08f, 0.78f),
                        isHomeRun = ev.code == "HR",
                    )
                )
            }
        }

        // Select Game MVP strictly from real batting + pitching contributions
        data class MvpCand(val name: String, val teamShort: String, val line: String, val score: Double)
        val candidates = mutableListOf<MvpCand>()
        listOf(st.away, st.home).forEach { side ->
            side.batterStats.values.filter { it.pa > 0 }.forEach { b ->
                val pts = b.h * 2.2 + b.doubles * 1.0 + b.triples * 1.8 + b.hr * 3.5 + b.rbi * 1.8 + b.r * 1.1 + b.bb * 0.8 + b.sb * 0.9
                val extras = buildList {
                    if (b.hr > 0) add("${b.hr} HR")
                    if (b.rbi > 0) add("${b.rbi} RBI")
                    if (b.r > 0) add("${b.r} R")
                    if (b.sb > 0) add("${b.sb} SB")
                }.joinToString(" • ")
                val line = "${b.h}-for-${b.ab}" + if (extras.isNotBlank()) " • $extras" else ""
                candidates.add(MvpCand("#${b.number} ${b.name}", side.shortName, line, pts))
            }
            side.pitcherStats.values.filter { it.pitches > 0 || it.outsRecorded > 0 }.forEach { p ->
                val ipTxt = "${p.outsRecorded / 3}.${p.outsRecorded % 3} IP"
                val pts = p.outsRecorded * 1.15 + p.k * 1.35 - p.er * 1.8
                val line = "$ipTxt • ${p.k} K • ${p.er} ER (${p.pitches}P)"
                candidates.add(MvpCand("#${p.number} ${p.name}", side.shortName, line, pts))
            }
        }
        val topMvp = candidates.maxByOrNull { it.score }
        val mvpHead = topMvp?.let { "★ GAME MVP: ${it.name} (${it.teamShort})" } ?: "★ TEAM EFFORT SHOWCASE"
        val mvpLine = topMvp?.line ?: "0 plate appearances recorded yet"

        val armAudit = computeErrorExtraPitchesAudit(game)
        val statusBadge = if (st.isOver) st.endReason.ifBlank { "FINAL" }.uppercase() else "${if (st.half == "top") "TOP" else "BOT"} ${st.inning}"

        return AnimatedGameStorySpec(
            gameId = game.id,
            headlineScore = "${st.away.shortName} ${st.away.runs}  —  ${st.home.runs} ${st.home.shortName}",
            subHeadline = "$statusBadge  •  ${game.date}  •  ${game.location.ifBlank { "Ballpark" }}",
            awayShort = st.away.shortName,
            awayName = st.away.name,
            awayColorHex = st.away.colorHex,
            awayRuns = st.away.runs,
            awayHits = st.away.hits,
            awayErrors = st.away.errors,
            homeShort = st.home.shortName,
            homeName = st.home.name,
            homeColorHex = st.home.colorHex,
            homeRuns = st.home.runs,
            homeHits = st.home.hits,
            homeErrors = st.home.errors,
            inningNumbers = inningNums,
            awayInningRuns = awayCells,
            homeInningRuns = homeCells,
            winProbCurveHomePct = wpPoints,
            biggestMomentumCallout = momentumText,
            sprayArcs = arcs.takeLast(10),
            mvpHeadline = mvpHead,
            mvpStatLine = mvpLine,
            armCareHeadline = armAudit.headlineSummary,
        )
    }

    /**
     * Pure 100%-Real-Data Spoken Briefing Builder for Android Auto (`DiamondAutoAudioService`)
     * and the Drive-Home Audio Preview Sheet.
     */
    fun buildAutoAudioBriefingCatalog(
        games: List<GameModel>,
        pitchRules: PitchRulesConfig,
        proGames: List<com.chadgeist.diamondscorekeeper.network.ScheduledProGame> = emptyList(),
        favoriteMlbIds: Set<Int> = setOf(143, 134),
        todayDateIso: String = todayIso(),
    ): List<AutoAudioBriefingTrack> {
        val tracks = mutableListOf<AutoAudioBriefingTrack>()

        // 1. Youth & Local Scored Game Box-Score Radio Recaps
        val sortedGames = games.sortedWith(compareByDescending<GameModel> { it.date }.thenByDescending { it.updatedAt }).take(8)
        if (sortedGames.isEmpty()) {
            tracks.add(
                AutoAudioBriefingTrack(
                    mediaId = "youth_empty",
                    folderId = "folder_youth_recaps",
                    title = "No Local Games Scored Yet",
                    subtitle = "Score a baseball or fastpitch game to hear drive-home box-score recaps",
                    spokenScript = "Diamond Scorekeeper has no local games scored yet. Start a game on your Pixel 10 Pro XL or Pixel Watch 4, and your full spoken radio box score recap will appear right here on Android Auto.",
                    durationEstimateSec = 14,
                )
            )
        } else {
            sortedGames.forEach { g ->
                val st = deriveGameState(g)
                val story = buildAnimatedGameStorySpec(g)
                val statusWord = if (st.isOver) "Final score" else "Live in inning ${st.inning}"
                val script = buildString {
                    append("Diamond Scorekeeper Drive-Home Box Score Recap for ${g.date} at ${g.location.ifBlank { "the ballpark" }}. ")
                    append("$statusWord: ${st.away.name} ${st.away.runs} runs on ${st.away.hits} hits and ${st.away.errors} errors. ")
                    append("${st.home.name} ${st.home.runs} runs on ${st.home.hits} hits and ${st.home.errors} errors. ")
                    if (story.mvpStatLine != "0 plate appearances recorded yet") {
                        append("${story.mvpHeadline.removePrefix("★ ")}, posting ${story.mvpStatLine}. ")
                    }
                    append("Key momentum note: ${story.biggestMomentumCallout}. ")
                    append("Arm care audit: ${story.armCareHeadline}.")
                }
                tracks.add(
                    AutoAudioBriefingTrack(
                        mediaId = "youth_game_${g.id}",
                        folderId = "folder_youth_recaps",
                        title = "${st.away.shortName} ${st.away.runs}, ${st.home.shortName} ${st.home.runs} (${g.date})",
                        subtitle = "${if (st.isOver) "Final" else "Live"} • ${story.mvpHeadline.removePrefix("★ ")}",
                        spokenScript = script,
                        durationEstimateSec = 28,
                    )
                )
            }
        }

        // 2. Keystone PA & Starred Phillies / Pirates Pro Baseball Briefing
        val starredPro = proGames.filter {
            it.awayMlbId in favoriteMlbIds || it.homeMlbId in favoriteMlbIds ||
                it.awayMlbId in setOf(143, 134, 1410, 452, 522, 531, 547, 106) ||
                it.homeMlbId in setOf(143, 134, 1410, 452, 522, 531, 547, 106)
        }
        val proListToRead = starredPro.ifEmpty { proGames.take(6) }
        if (proListToRead.isEmpty()) {
            tracks.add(
                AutoAudioBriefingTrack(
                    mediaId = "pro_slate_offline",
                    folderId = "folder_pro_briefings",
                    title = "Keystone PA Phillies & Pirates Briefing",
                    subtitle = "Open Pro Hub once on Wi-Fi/5G to cache today's MLB & PA MiLB scores",
                    spokenScript = "Keystone State Pro Baseball Briefing. No live M L B or Pennsylvania minor league slate is cached for $todayDateIso yet. Tap Pro Hub when online to cache Phillies, Pirates, IronPigs, Curve, Fightin Phils, Senators, and SeaWolves scores.",
                    durationEstimateSec = 16,
                )
            )
        } else {
            val proScript = buildString {
                append("Keystone State and Starred Pro Baseball Briefing for $todayDateIso. ")
                proListToRead.take(8).forEach { pg ->
                    when {
                        pg.isFinal -> append("Final: ${pg.awayName} ${pg.awayScore}, ${pg.homeName} ${pg.homeScore}. ")
                        pg.isLive -> append("Live in inning ${pg.currentInning}: ${pg.awayName} ${pg.awayScore}, ${pg.homeName} ${pg.homeScore}. ")
                        else -> append("Scheduled at ${pg.startTimeLocal.ifBlank { pg.statusText }}: ${pg.awayName} at ${pg.homeName}. ")
                    }
                }
            }
            tracks.add(
                AutoAudioBriefingTrack(
                    mediaId = "pro_keystone_daily",
                    folderId = "folder_pro_briefings",
                    title = "Phillies, Pirates & PA MiLB Scoreboard (${proListToRead.size} Games)",
                    subtitle = proListToRead.take(3).joinToString(" • ") { "${it.awayAbbr} ${it.awayScore}-${it.homeScore} ${it.homeAbbr}" },
                    spokenScript = proScript,
                    durationEstimateSec = 26,
                )
            )
        }

        // 3. Pitch Smart Arm-Rest & Protected-Day-Safe Next Open Practice Window
        val restRows = buildPitcherRestBoard(games, pitchRules)
        val nextOpenIso = nextOpenPracticeDate(todayDateIso)
        val armScript = buildString {
            append("Pitch Smart Arm Availability and Open Practice Briefing. ")
            append("Respecting your protected Wednesdays, Thursdays, Fridays, and Sundays, your next open practice or bullpen date is $nextOpenIso. ")
            if (restRows.isEmpty()) {
                append("No pitching workloads are currently on active mandatory rest.")
            } else {
                restRows.take(6).forEach { row ->
                    if (row.restDays > 0) {
                        append("${row.name} threw ${row.actualPitches} pitches on ${row.gameDate}, requiring ${row.restDays} calendar rest days, eligible on ${row.eligibleDate}. ")
                    } else {
                        append("${row.name} threw ${row.actualPitches} pitches with zero mandatory rest days and is eligible. ")
                    }
                }
            }
        }
        tracks.add(
            AutoAudioBriefingTrack(
                mediaId = "arm_care_briefing",
                folderId = "folder_arm_care",
                title = "Pitch Smart Rest & Next Open Practice ($nextOpenIso)",
                subtitle = "${restRows.size} Pitchers Tracked • Protected Wed/Thu/Fri/Sun Respected",
                spokenScript = armScript,
                durationEstimateSec = 22,
            )
        )

        return tracks
    }
}
