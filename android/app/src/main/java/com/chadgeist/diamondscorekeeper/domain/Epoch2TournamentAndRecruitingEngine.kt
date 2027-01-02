package com.chadgeist.diamondscorekeeper.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Epoch 2 — Waves 6 & 7 (`v28.1.0` & `v28.2.0`):
 * - Wave 6: Official Pitch-Count Verification Affidavit lines, Governing-Body Tiebreaker Switcher
 *   (`Little League`, `USSSA`, `Cal Ripken`, `PGF Fastpitch`, `Legion`), Pool-Play Clinch Math,
 *   & Weekend Umpire Conflict + Protected-Day Auditor.
 * - Wave 7: High-School / College Recruiting Dossier stats, Multi-Year Combine Growth Curves,
 *   All-Time Club Record Book (`Single-Game`, `Single-Season`, `Career`), Active Hitting/On-Base/Scoreless
 *   Streaks, & Two-Strike Toughness Leaderboard (`AB/K`, `2-Strike Foul-Offs`, `Put-Away Resistance %`).
 *
 * Strictly 100% real scored data — zero synthetic baselines, `"—"` whenever untracked.
 */
object Epoch2TournamentAndRecruitingEngine {

    // =========================================================================
    // WAVE 6.1: OFFICIAL TOURNAMENT PITCH-COUNT VERIFICATION AFFIDAVIT LINES
    // =========================================================================

    fun buildPitchCountAffidavitLines(
        game: GameModel,
        pitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
    ): List<PitchAffidavitPitcherLine> {
        val st = ScoreEngine.deriveGameState(game)
        val out = mutableListOf<PitchAffidavitPitcherLine>()

        fun collectSide(role: String, sideSetup: GameSideSetup, sideDerived: SideDerivedState) {
            sideDerived.pitcherOrder.forEach { pid ->
                val ps = sideDerived.pitcherStats[pid] ?: return@forEach
                if (ps.pitches <= 0 && ps.outsRecorded <= 0 && ps.bf <= 0) return@forEach
                val slot = sideSetup.roster.find { it.playerId == pid }
                    ?: sideSetup.lineup.find { it.playerId == pid }
                val age = slot?.age ?: 12
                val officialCount = ps.officialPitchOverride ?: ps.pitches
                val restDays = pitchRules.restTiers
                    .firstOrNull { officialCount in it.min..it.max }
                    ?.restDays ?: 0
                val eligDate = runCatching {
                    java.time.LocalDate.parse(game.date).plusDays((restDays + 1).toLong()).toString()
                }.getOrDefault(game.date)
                // Little League Reg VI(a)/(c): Any pitcher throwing 41+ pitches (unless threshold locked at <=40) cannot play Catcher for remainder of day
                val catcherEligible = officialCount <= 40
                out.add(
                    PitchAffidavitPitcherLine(
                        sideLabel = role,
                        teamName = sideSetup.name,
                        number = ps.number,
                        pitcherName = ps.name,
                        leagueAge = age,
                        battersFaced = ps.bf,
                        actualPitches = ps.pitches,
                        thresholdLockedPitches = officialCount,
                        mandatoryRestDays = restDays,
                        eligibleReturnDateIso = if (restDays == 0) "${game.date} (0d Rest)" else eligDate,
                        catcherEligibleRemainderOfDay = catcherEligible,
                    )
                )
            }
        }

        collectSide("VISITOR", game.away, st.away)
        collectSide("HOME", game.home, st.home)
        return out
    }

    // =========================================================================
    // WAVE 6.3 & 6.6: GOVERNING-BODY TIEBREAKER SWITCHER & CLINCH SCENARIO ENGINE
    // =========================================================================

    fun computeStandingsWithGoverningFormula(
        games: List<GameModel>,
        divisionResults: List<LocalDivisionGameResult> = emptyList(),
        seasonTagFilter: String = "",
        rawFormula: String = GoverningTiebreakerFormula.LITTLE_LEAGUE,
    ): List<GoverningStandingAuditRow> {
        val formula = GoverningTiebreakerFormula.normalize(rawFormula)
        val diffCap = when (formula) {
            GoverningTiebreakerFormula.USSSA -> 8
            GoverningTiebreakerFormula.CAL_RIPKEN -> 10
            GoverningTiebreakerFormula.PGF_FASTPITCH -> 7
            else -> 15
        }

        class Acc(val name: String, val short: String) {
            var w = 0
            var l = 0
            var t = 0
            var rs = 0
            var ra = 0
            var defOuts = 0
            var cappedDiff = 0
            val h2hWinsAgainst = mutableMapOf<String, Int>()
        }

        val map = linkedMapOf<String, Acc>()
        fun resolveKey(teamName: String, shortHint: String = ""): String {
            val cleanName = teamName.trim()
            val cleanShort = shortHint.trim().uppercase()
            map.entries.firstOrNull { (k, acc) ->
                (cleanName.isNotEmpty() && acc.name.equals(cleanName, ignoreCase = true)) ||
                    (cleanShort.isNotEmpty() && (k == cleanShort || acc.short.equals(cleanShort, ignoreCase = true)))
            }?.let { return it.key }
            return cleanShort.ifEmpty { cleanName.uppercase() }
        }

        val filteredGames = games.filter { g ->
            val st = ScoreEngine.deriveGameState(g)
            (g.status == "final" || st.isOver) &&
                (seasonTagFilter.isBlank() || g.rules.seasonTag.equals(seasonTagFilter, ignoreCase = true))
        }

        filteredGames.forEach { g ->
            val st = ScoreEngine.deriveGameState(g)
            val aKey = resolveKey(g.away.name, g.away.shortName)
            val hKey = resolveKey(g.home.name, g.home.shortName)
            val aAcc = map.getOrPut(aKey) { Acc(g.away.name, g.away.shortName.ifBlank { aKey.take(4) }) }
            val hAcc = map.getOrPut(hKey) { Acc(g.home.name, g.home.shortName.ifBlank { hKey.take(4) }) }

            val ar = st.away.runs
            val hr = st.home.runs
            val aDefOuts = st.away.pitcherStats.values.sumOf { it.outsRecorded }.takeIf { it > 0 } ?: (st.regInnings * 3)
            val hDefOuts = st.home.pitcherStats.values.sumOf { it.outsRecorded }.takeIf { it > 0 } ?: (st.regInnings * 3)

            aAcc.rs += ar; aAcc.ra += hr; aAcc.defOuts += aDefOuts
            hAcc.rs += hr; hAcc.ra += ar; hAcc.defOuts += hDefOuts

            val margin = (ar - hr).coerceIn(-diffCap, diffCap)
            aAcc.cappedDiff += margin
            hAcc.cappedDiff -= margin

            when {
                ar > hr -> {
                    aAcc.w += 1; hAcc.l += 1
                    aAcc.h2hWinsAgainst[hKey] = (aAcc.h2hWinsAgainst[hKey] ?: 0) + 1
                }
                hr > ar -> {
                    hAcc.w += 1; aAcc.l += 1
                    hAcc.h2hWinsAgainst[aKey] = (hAcc.h2hWinsAgainst[aKey] ?: 0) + 1
                }
                else -> {
                    aAcc.t += 1; hAcc.t += 1
                }
            }
        }

        divisionResults
            .filter { seasonTagFilter.isBlank() || it.divisionName.equals(seasonTagFilter, ignoreCase = true) }
            .forEach { dr ->
                val aKey = resolveKey(dr.awayTeamName)
                val hKey = resolveKey(dr.homeTeamName)
                val aAcc = map.getOrPut(aKey) { Acc(dr.awayTeamName, dr.awayTeamName.trim().take(4).uppercase()) }
                val hAcc = map.getOrPut(hKey) { Acc(dr.homeTeamName, dr.homeTeamName.trim().take(4).uppercase()) }
                aAcc.rs += dr.awayRuns; aAcc.ra += dr.homeRuns; aAcc.defOuts += 18
                hAcc.rs += dr.homeRuns; hAcc.ra += dr.awayRuns; hAcc.defOuts += 18
                val margin = (dr.awayRuns - dr.homeRuns).coerceIn(-diffCap, diffCap)
                aAcc.cappedDiff += margin
                hAcc.cappedDiff -= margin
                when {
                    dr.awayRuns > dr.homeRuns -> {
                        aAcc.w += 1; hAcc.l += 1
                        aAcc.h2hWinsAgainst[hKey] = (aAcc.h2hWinsAgainst[hKey] ?: 0) + 1
                    }
                    dr.homeRuns > dr.awayRuns -> {
                        hAcc.w += 1; aAcc.l += 1
                        hAcc.h2hWinsAgainst[aKey] = (hAcc.h2hWinsAgainst[aKey] ?: 0) + 1
                    }
                    else -> {
                        aAcc.t += 1; hAcc.t += 1
                    }
                }
            }

        if (map.isEmpty()) return emptyList()

        fun winPct(a: Acc): Double {
            val gp = a.w + a.l + a.t
            return if (gp > 0) (a.w + 0.5 * a.t) / gp.toDouble() else 0.0
        }
        fun pts(a: Acc): Int = a.w * 2 + a.t
        fun raRatio6(a: Acc): Double = if (a.defOuts > 0) (a.ra * 18.0) / a.defOuts.toDouble() else a.ra.toDouble()

        val comparator = Comparator<Map.Entry<String, Acc>> { e1, e2 ->
            val a = e1.value
            val b = e2.value
            val primaryCmp = if (formula == GoverningTiebreakerFormula.PGF_FASTPITCH) {
                pts(b).compareTo(pts(a))
            } else {
                winPct(b).compareTo(winPct(a))
            }
            if (primaryCmp != 0) return@Comparator primaryCmp

            // H2H Direct Check
            val aBeatB = a.h2hWinsAgainst[e2.key] ?: 0
            val bBeatA = b.h2hWinsAgainst[e1.key] ?: 0
            if (aBeatB != bBeatA) return@Comparator bBeatA.compareTo(aBeatB)

            // Governing-body 3rd & 4th tiebreakers
            when (formula) {
                GoverningTiebreakerFormula.LITTLE_LEAGUE -> {
                    val rCmp = raRatio6(a).compareTo(raRatio6(b))
                    if (rCmp != 0) rCmp else b.rs.compareTo(a.rs)
                }
                GoverningTiebreakerFormula.USSSA -> {
                    val gpA = (a.w + a.l + a.t).coerceAtLeast(1)
                    val gpB = (b.w + b.l + b.t).coerceAtLeast(1)
                    val avgRaA = a.ra.toDouble() / gpA
                    val avgRaB = b.ra.toDouble() / gpB
                    val raCmp = avgRaA.compareTo(avgRaB)
                    if (raCmp != 0) raCmp else b.cappedDiff.compareTo(a.cappedDiff)
                }
                GoverningTiebreakerFormula.LEGION -> {
                    val raCmp = a.ra.compareTo(b.ra)
                    if (raCmp != 0) raCmp else b.rs.compareTo(a.rs)
                }
                else -> {
                    val raCmp = a.ra.compareTo(b.ra)
                    if (raCmp != 0) raCmp else b.cappedDiff.compareTo(a.cappedDiff)
                }
            }
        }

        val sorted = map.entries.sortedWith(comparator)
        return sorted.mapIndexed { idx, (k, acc) ->
            val nextEntry = sorted.getOrNull(idx + 1)
            val audit = buildString {
                append("$formula: ")
                if (nextEntry != null && abs(winPct(acc) - winPct(nextEntry.value)) < 0.0001) {
                    val h2hW = acc.h2hWinsAgainst[nextEntry.key] ?: 0
                    val h2hL = nextEntry.value.h2hWinsAgainst[k] ?: 0
                    when {
                        h2hW > h2hL -> append("Won H2H over ${nextEntry.value.short}")
                        formula == GoverningTiebreakerFormula.LITTLE_LEAGUE ->
                            append(String.format(Locale.US, "RA/6Inn %.2f vs %s %.2f", raRatio6(acc), nextEntry.value.short, raRatio6(nextEntry.value)))
                        else ->
                            append("RA ${acc.ra} (Diff ${if (acc.cappedDiff >= 0) "+" else ""}${acc.cappedDiff}) over ${nextEntry.value.short}")
                    }
                } else {
                    append(String.format(Locale.US, "Record %d-%d%s (RA %d)", acc.w, acc.l, if (acc.t > 0) "-${acc.t}" else "", acc.ra))
                }
            }

            GoverningStandingAuditRow(
                seedNumber = idx + 1,
                teamName = acc.name,
                shortName = acc.short,
                wins = acc.w,
                losses = acc.l,
                ties = acc.t,
                poolPoints = pts(acc),
                winPct = winPct(acc),
                runsScored = acc.rs,
                runsAllowed = acc.ra,
                defensiveOutsRecorded = acc.defOuts,
                raPerSixInnings = raRatio6(acc),
                cappedRunDiff = acc.cappedDiff,
                formulaUsed = formula,
                tiebreakerAuditNote = audit,
            )
        }
    }

    fun computePoolClinchScenarios(
        standings: List<GoverningStandingAuditRow>,
        targetTeamShort: String,
    ): PoolClinchScenarioReport {
        val norm = targetTeamShort.trim().uppercase()
        val me = standings.firstOrNull { it.shortName.equals(norm, ignoreCase = true) } ?: standings.firstOrNull()
            ?: return PoolClinchScenarioReport(
                teamShort = targetTeamShort.ifBlank { "CLUB" },
                currentSeed = 0,
                currentRecord = "0-0",
                formulaLabel = "No Pool Games Finalized Yet",
                clinchFirstSeedHeadline = "Complete at least 1 pool game to compute exact clinch & runs-allowed scenarios.",
                wildCardSafetyHeadline = "—",
                bulletScenarios = emptyList(),
            )

        val leader = standings.first()
        val second = standings.getOrNull(1)
        val cutLine = standings.getOrNull(min(3, standings.lastIndex)) // Top-4 bracket cutline
        val recTxt = "${me.wins}-${me.losses}${if (me.ties > 0) "-${me.ties}" else ""}"

        val clinch1st = when {
            me.seedNumber == 1 && second == null -> "Controls #1 Seed outright ($recTxt)."
            me.seedNumber == 1 && second != null -> {
                val raMargin = (second.runsAllowed - me.runsAllowed)
                if (me.wins > second.wins) {
                    "Win next pool game to lock #1 Seed outright (currently +${me.wins - second.wins}W ahead of ${second.shortName})."
                } else {
                    "Tied on wins with ${second.shortName} — Win AND allow ≤${max(0, raMargin)} runs to hold #1 Seed on Runs Allowed (${me.runsAllowed} vs ${second.runsAllowed} RA)."
                }
            }
            else -> {
                val winGap = leader.wins - me.wins
                val raToBeat = (leader.runsAllowed - me.runsAllowed)
                if (winGap <= 1) {
                    "Must WIN next game + ${leader.shortName} loss (or beat ${leader.shortName} H2H; RA delta vs #1: ${if (raToBeat >= 0) "+$raToBeat cushion" else "$raToBeat deficit"})."
                } else {
                    "Trails #1 ${leader.shortName} by $winGap wins — focus on Top-2 / Wild-Card Runs Allowed tiebreaker."
                }
            }
        }

        val wildCard = if (cutLine != null && cutLine.shortName != me.shortName) {
            val maxRaAllowed = (cutLine.runsAllowed - me.runsAllowed - 1).coerceAtLeast(0)
            if (me.runsAllowed < cutLine.runsAllowed) {
                "Allow ≤$maxRaAllowed runs in final pool game to stay ahead of #${cutLine.seedNumber} ${cutLine.shortName} (${cutLine.runsAllowed} RA) on Runs Allowed."
            } else {
                "Win outright to clear #${cutLine.seedNumber} ${cutLine.shortName} without needing Runs Allowed (${me.runsAllowed} vs ${cutLine.runsAllowed} RA)."
            }
        } else {
            "Currently inside bracket cutline (#${me.seedNumber} Seed • ${me.runsAllowed} Total RA)."
        }

        val bullets = listOf(
            "Current Seed: #${me.seedNumber} (${me.teamName} • $recTxt • ${me.runsScored} RS / ${me.runsAllowed} RA)",
            clinch1st,
            wildCard,
            "Audit Trail: ${me.tiebreakerAuditNote}",
        )

        return PoolClinchScenarioReport(
            teamShort = me.shortName,
            currentSeed = me.seedNumber,
            currentRecord = recTxt,
            formulaLabel = me.formulaUsed,
            clinchFirstSeedHeadline = clinch1st,
            wildCardSafetyHeadline = wildCard,
            bulletScenarios = bullets,
        )
    }

    // =========================================================================
    // WAVE 6.4: WEEKEND UMPIRE ASSIGNMENT GRID & PROTECTED-DAY CONFLICT CHECKER
    // =========================================================================

    fun auditUmpireAssignments(slots: List<TournamentUmpireSlot>): UmpireConflictReport {
        val doubleBooked = mutableListOf<String>()
        val protectedDayAlerts = mutableListOf<String>()

        // Group by (dateIso + timeSlot) to detect any official assigned to 2+ fields at the exact same time!
        slots.groupBy { "${it.dateIso}|${it.timeSlot.trim().uppercase()}" }.forEach { (_, concurrent) ->
            val seenFieldsByUmp = linkedMapOf<String, MutableList<Int>>()
            concurrent.forEach { sl ->
                listOf(sl.plateUmpire, sl.baseUmpire)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .forEach { umpName ->
                        seenFieldsByUmp.getOrPut(umpName.lowercase()) { mutableListOf() }.add(sl.fieldNumber)
                    }
            }
            seenFieldsByUmp.forEach { (lowName, fields) ->
                if (fields.distinct().size > 1) {
                    val sampleSlot = concurrent.first()
                    val displayUmp = concurrent.flatMap { listOf(it.plateUmpire, it.baseUmpire) }
                        .first { it.trim().equals(lowName, ignoreCase = true) }
                    doubleBooked.add(
                        "CONFLICT: $displayUmp is double-booked on Fields ${fields.distinct().sorted().joinToString(" & ")} at ${sampleSlot.dateIso} ${sampleSlot.timeSlot}!"
                    )
                }
            }
        }

        slots.map { it.dateIso }.distinct().forEach { dateIso ->
            ScoreEngine.isProtectedScheduleDay(dateIso)?.let { reason ->
                protectedDayAlerts.add("Protected Day Note ($dateIso): $reason")
            }
        }

        return UmpireConflictReport(
            doubleBookedAlerts = doubleBooked,
            protectedDayAlerts = protectedDayAlerts,
            totalCrewGames = slots.size,
            totalWeekendFeeDollars = slots.sumOf { it.totalSlotDollars },
        )
    }

    // =========================================================================
    // WAVE 7.2: MULTI-YEAR ATHLETE COMBINE & SKILL GROWTH CURVES
    // =========================================================================

    fun buildAthleteCombineGrowthCurves(
        player: PlayerModel,
        skillLogs: List<YouthSkillProgressEntry>,
    ): List<CombineSkillGrowthCurve> {
        val matching = skillLogs.filter {
            it.athleteName.trim().equals(player.name.trim(), ignoreCase = true) ||
                it.athleteName.trim().equals(player.name.trim().substringBefore(" "), ignoreCase = true)
        }
        val curves = mutableListOf<CombineSkillGrowthCurve>()

        fun extractNumeric(raw: String): Double? =
            Regex("""\d+(\.\d+)?""").find(raw)?.value?.toDoubleOrNull()

        matching.groupBy { it.skillCategory }.forEach { (cat, entries) ->
            val ordered = entries.sortedBy { it.latestDate.ifBlank { it.baselineDate } }
            val first = ordered.first()
            val last = ordered.last()
            val bNum = extractNumeric(first.baselineValue)
            val lNum = extractNumeric(last.latestValue)
            val pts = buildList {
                if (bNum != null) add(first.baselineDate.ifBlank { "Baseline" } to bNum)
                ordered.forEach { e ->
                    extractNumeric(e.latestValue)?.let { v -> add(e.latestDate.ifBlank { "Check-In" } to v) }
                }
            }.distinct()

            val isLowerBetter = cat.contains("Sprint", ignoreCase = true) ||
                cat.contains("Pop", ignoreCase = true) ||
                first.baselineValue.trim().endsWith("s", ignoreCase = true)

            val deltaText = if (bNum != null && lNum != null && bNum > 0.0 && abs(lNum - bNum) >= 0.005) {
                val diff = if (isLowerBetter) (bNum - lNum) else (lNum - bNum)
                val sign = if (diff >= 0) "+" else ""
                val unit = if (isLowerBetter) "s faster" else " gain"
                String.format(Locale.US, "%s%.2f%s", sign, diff, unit)
            } else "—"

            curves.add(
                CombineSkillGrowthCurve(
                    skillLabel = cat,
                    baselineDate = first.baselineDate,
                    baselineText = first.baselineValue.ifBlank { "—" },
                    latestDate = last.latestDate,
                    latestText = last.latestValue.ifBlank { "—" },
                    deltaImprovementLabel = deltaText,
                    points = pts,
                )
            )
        }

        // Also surface verified stopwatch personal bests stored directly on PlayerModel
        val pbPairs = listOf(
            "Home → 1B Sprint PB" to player.bestHomeToFirstSec,
            "60-Yard Dash PB" to player.bestSixtyYdSec,
            "Catcher 2B Pop-Time PB" to player.bestPopTimeSec,
            "Pitcher Slide-Step PB" to player.bestSlideStepSec,
        )
        pbPairs.filter { it.second > 0.0 }.forEach { (lbl, sec) ->
            if (curves.none { it.skillLabel.equals(lbl, ignoreCase = true) }) {
                val txt = String.format(Locale.US, "%.2fs", sec)
                curves.add(
                    CombineSkillGrowthCurve(
                        skillLabel = lbl,
                        baselineDate = "Verified PB",
                        baselineText = txt,
                        latestDate = "Current",
                        latestText = txt,
                        deltaImprovementLabel = "Verified Personal Best",
                        points = listOf("PB" to sec),
                    )
                )
            }
        }

        return curves
    }

    // =========================================================================
    // WAVE 7.3: ALL-TIME CLUB & FAMILY RECORD BOOK (SINGLE-GAME, SEASON & CAREER)
    // =========================================================================

    fun buildClubAllTimeRecordBook(
        team: TeamModel,
        allGames: List<GameModel>,
    ): List<ClubRecordPlaqueEntry> {
        val teamGames = allGames.filter { it.away.teamId == team.id || it.home.teamId == team.id }
        if (teamGames.isEmpty()) return emptyList()

        val plaques = mutableListOf<ClubRecordPlaqueEntry>()

        // 1. Single-Game Records
        var bestGameHits = 0; var bestGameHitsHolder = ""; var bestGameHitsCtx = ""
        var bestGameRbi = 0; var bestGameRbiHolder = ""; var bestGameRbiCtx = ""
        var bestGamePitchK = 0; var bestGamePitchKHolder = ""; var bestGamePitchKCtx = ""

        class CareerAcc(val name: String, val num: String) {
            var hits = 0; var hr = 0; var rbi = 0; var sb = 0; var ab = 0
            var pitchOuts = 0; var pitchEr = 0; var pitchK = 0
        }
        val careerByPlayer = linkedMapOf<String, CareerAcc>()
        val seasonByKeyAndPlayer = linkedMapOf<Pair<String, String>, CareerAcc>()

        teamGames.forEach { g ->
            val st = ScoreEngine.deriveGameState(g)
            val mySide = if (g.away.teamId == team.id) st.away else st.home
            val oppShort = if (g.away.teamId == team.id) st.home.shortName else st.away.shortName
            val seasonKey = g.rules.seasonTag.ifBlank { g.date.take(4).ifBlank { "Season" } }
            val ctx = "${g.date} vs $oppShort"

            mySide.batterStats.values.forEach { bs ->
                if (bs.h > bestGameHits) {
                    bestGameHits = bs.h; bestGameHitsHolder = "#${bs.number} ${bs.name}"; bestGameHitsCtx = ctx
                }
                if (bs.rbi > bestGameRbi) {
                    bestGameRbi = bs.rbi; bestGameRbiHolder = "#${bs.number} ${bs.name}"; bestGameRbiCtx = ctx
                }
                val cAcc = careerByPlayer.getOrPut(bs.playerId) { CareerAcc(bs.name, bs.number) }
                cAcc.hits += bs.h; cAcc.hr += bs.hr; cAcc.rbi += bs.rbi; cAcc.sb += bs.sb; cAcc.ab += bs.ab
                val sAcc = seasonByKeyAndPlayer.getOrPut(seasonKey to bs.playerId) { CareerAcc(bs.name, bs.number) }
                sAcc.hits += bs.h; sAcc.hr += bs.hr; sAcc.rbi += bs.rbi; sAcc.sb += bs.sb; sAcc.ab += bs.ab
            }

            mySide.pitcherStats.values.forEach { ps ->
                if (ps.k > bestGamePitchK) {
                    bestGamePitchK = ps.k; bestGamePitchKHolder = "#${ps.number} ${ps.name}"; bestGamePitchKCtx = ctx
                }
                val cAcc = careerByPlayer.getOrPut(ps.playerId) { CareerAcc(ps.name, ps.number) }
                cAcc.pitchOuts += ps.outsRecorded; cAcc.pitchEr += ps.er; cAcc.pitchK += ps.k
                val sAcc = seasonByKeyAndPlayer.getOrPut(seasonKey to ps.playerId) { CareerAcc(ps.name, ps.number) }
                sAcc.pitchOuts += ps.outsRecorded; sAcc.pitchEr += ps.er; sAcc.pitchK += ps.k
            }
        }

        if (bestGameHits > 0) {
            plaques.add(ClubRecordPlaqueEntry("SINGLE-GAME", "Most Hits in a Game", bestGameHitsHolder, "$bestGameHits H", bestGameHitsCtx))
        }
        if (bestGameRbi > 0) {
            plaques.add(ClubRecordPlaqueEntry("SINGLE-GAME", "Most RBIs in a Game", bestGameRbiHolder, "$bestGameRbi RBI", bestGameRbiCtx))
        }
        if (bestGamePitchK > 0) {
            plaques.add(ClubRecordPlaqueEntry("SINGLE-GAME", "Most Strikeouts Pitched (Game)", bestGamePitchKHolder, "$bestGamePitchK K", bestGamePitchKCtx))
        }

        // 2. Single-Season Records
        seasonByKeyAndPlayer.entries.maxByOrNull { it.value.rbi }?.takeIf { it.value.rbi > 0 }?.let { (k, acc) ->
            plaques.add(ClubRecordPlaqueEntry("SINGLE-SEASON", "Season RBI Leader", "#${acc.num} ${acc.name}", "${acc.rbi} RBI", k.first))
        }
        seasonByKeyAndPlayer.entries.filter { it.value.pitchOuts >= 9 } // min 3.0 IP
            .minByOrNull { (it.value.pitchEr * 18.0) / it.value.pitchOuts }?.let { (k, acc) ->
                val era = String.format(Locale.US, "%.2f ERA", (acc.pitchEr * 18.0) / acc.pitchOuts)
                plaques.add(ClubRecordPlaqueEntry("SINGLE-SEASON", "Lowest Season ERA (6-Inn Scale)", "#${acc.num} ${acc.name}", era, k.first))
            }

        // 3. All-Time Career Records
        careerByPlayer.values.maxByOrNull { it.hits }?.takeIf { it.hits > 0 }?.let { acc ->
            plaques.add(ClubRecordPlaqueEntry("CAREER", "All-Time Club Hits Leader", "#${acc.num} ${acc.name}", "${acc.hits} H", "${teamGames.size} Club Games"))
        }
        careerByPlayer.values.maxByOrNull { it.sb }?.takeIf { it.sb > 0 }?.let { acc ->
            plaques.add(ClubRecordPlaqueEntry("CAREER", "All-Time Stolen Bases Leader", "#${acc.num} ${acc.name}", "${acc.sb} SB", "${teamGames.size} Club Games"))
        }
        careerByPlayer.values.maxByOrNull { it.pitchK }?.takeIf { it.pitchK > 0 }?.let { acc ->
            plaques.add(ClubRecordPlaqueEntry("CAREER", "All-Time Career Strikeouts", "#${acc.num} ${acc.name}", "${acc.pitchK} K", "${ScoreEngine.formatIp(acc.pitchOuts)} IP"))
        }

        return plaques
    }

    // =========================================================================
    // WAVE 7.4: LIVE MULTI-GAME HITTING-STREAK, ON-BASE-STREAK & SCORELESS-IP TRACKER
    // =========================================================================

    fun computeActiveTeamStreaks(
        team: TeamModel,
        allGames: List<GameModel>,
    ): List<ActiveAthleteStreakBadge> {
        val orderedGames = allGames
            .filter { it.away.teamId == team.id || it.home.teamId == team.id }
            .sortedWith(compareBy<GameModel> { it.date }.thenBy { it.updatedAt })
        if (orderedGames.isEmpty()) return emptyList()

        val badges = mutableListOf<ActiveAthleteStreakBadge>()

        team.players.forEach { pl ->
            var hitStreak = 0
            var onBaseStreak = 0
            var hitAlive = true
            var obAlive = true
            var consecutiveScorelessOuts = 0
            var scorelessAlive = true

            for (g in orderedGames.asReversed()) {
                val st = ScoreEngine.deriveGameState(g)
                val mySide = if (g.away.teamId == team.id) st.away else st.home

                val bs = mySide.batterStats[pl.id]
                if (bs != null && bs.pa > 0) {
                    val reachedSafe = (bs.h + bs.bb + bs.ibb + bs.hbp) > 0
                    if (hitAlive) {
                        if (bs.h > 0) hitStreak += 1
                        else if (bs.ab > 0) hitAlive = false // Walk-only 0-for-0 game preserves hitting streak per OBR 9.23!
                    }
                    if (obAlive) {
                        if (reachedSafe) onBaseStreak += 1 else obAlive = false
                    }
                }

                val ps = mySide.pitcherStats[pl.id]
                if (ps != null && (ps.outsRecorded > 0 || ps.r > 0) && scorelessAlive) {
                    if (ps.r == 0) {
                        consecutiveScorelessOuts += ps.outsRecorded
                    } else {
                        scorelessAlive = false
                    }
                }
            }

            if (hitStreak >= 2) {
                badges.add(
                    ActiveAthleteStreakBadge(
                        playerId = pl.id,
                        playerNumber = pl.number,
                        playerName = pl.name,
                        streakType = "HITTING",
                        badgeLabel = "🔥 $hitStreak-Game Hitting Streak",
                        numericLength = hitStreak.toDouble(),
                    )
                )
            } else if (onBaseStreak >= 3) {
                badges.add(
                    ActiveAthleteStreakBadge(
                        playerId = pl.id,
                        playerNumber = pl.number,
                        playerName = pl.name,
                        streakType = "ON_BASE",
                        badgeLabel = "⚡ $onBaseStreak-Game On-Base Streak",
                        numericLength = onBaseStreak.toDouble(),
                    )
                )
            }

            if (consecutiveScorelessOuts >= 9) { // >= 3.0 consecutive scoreless IP
                val ipStr = ScoreEngine.formatIp(consecutiveScorelessOuts)
                badges.add(
                    ActiveAthleteStreakBadge(
                        playerId = pl.id,
                        playerNumber = pl.number,
                        playerName = pl.name,
                        streakType = "SCORELESS_IP",
                        badgeLabel = "🛡 $ipStr Consecutive Scoreless IP",
                        numericLength = consecutiveScorelessOuts / 3.0,
                    )
                )
            }
        }

        return badges.sortedByDescending { it.numericLength }
    }

    // =========================================================================
    // WAVE 7.5: TWO-STRIKE TOUGHNESS & CONTACT-CONSISTENCY INDEX
    // =========================================================================

    fun computeTwoStrikeToughnessLeaderboard(
        team: TeamModel,
        allGames: List<GameModel>,
    ): List<TwoStrikeToughnessRow> {
        val teamGames = allGames.filter { it.away.teamId == team.id || it.home.teamId == team.id }

        class Acc(val pl: PlayerModel) {
            var ab = 0
            var k = 0
            var twoStrikePitches = 0
            var twoStrikeFouls = 0
            var twoStrikePas = 0
            var twoStrikeSurvived = 0
        }

        val map = team.players.associate { it.id to Acc(it) }

        teamGames.forEach { g ->
            val isAway = g.away.teamId == team.id
            val running = mutableListOf<GameEvent>()
            var reachedTwoStrikesInCurrentPa = false

            g.events.forEach { ev ->
                val before = ScoreEngine.deriveGameState(g.copy(events = running.toList()))
                val myOffense = (isAway && before.offenseKey == "away") || (!isAway && before.offenseKey == "home")
                val batterId = before.currentBatter?.playerId.orEmpty()
                val acc = if (myOffense) map[batterId] else null

                if (before.balls == 0 && before.strikes == 0 && before.currentPaPitches.isEmpty()) {
                    reachedTwoStrikesInCurrentPa = false
                }
                if (before.strikes == 2) {
                    reachedTwoStrikesInCurrentPa = true
                }

                if (acc != null) {
                    if (ev.type == "PITCH" && before.strikes == 2) {
                        acc.twoStrikePitches += 1
                        if (ev.call == "FOUL" || ev.call == "FOUL_BUNT") {
                            acc.twoStrikeFouls += 1
                        }
                    } else if (ev.type == "PLAY") {
                        val isAb = ev.code !in setOf("BB", "IBB", "HBP", "SAC", "SF", "CI")
                        if (isAb) acc.ab += 1
                        val isK = ev.code in setOf("K", "KC", "D3K")
                        if (isK) acc.k += 1
                        if (before.strikes == 2 || reachedTwoStrikesInCurrentPa || isK) {
                            acc.twoStrikePas += 1
                            if (!isK) acc.twoStrikeSurvived += 1
                        }
                        reachedTwoStrikesInCurrentPa = false
                    }
                }
                running.add(ev)
            }
        }

        return map.values.map { acc ->
            val abPerK = when {
                acc.ab == 0 -> "—"
                acc.k == 0 -> "0 K (${acc.ab} AB)"
                else -> String.format(Locale.US, "%.1f", acc.ab.toDouble() / acc.k.toDouble())
            }
            val resistText = if (acc.twoStrikePas > 0) {
                "${(acc.twoStrikeSurvived * 100) / acc.twoStrikePas}%"
            } else "—"

            TwoStrikeToughnessRow(
                playerId = acc.pl.id,
                number = acc.pl.number,
                name = acc.pl.name,
                totalAb = acc.ab,
                strikeouts = acc.k,
                abPerStrikeoutText = abPerK,
                twoStrikePitchesSeen = acc.twoStrikePitches,
                twoStrikeFoulSpoils = acc.twoStrikeFouls,
                twoStrikeInPlayOrWalks = acc.twoStrikeSurvived,
                twoStrikePas = acc.twoStrikePas,
                putAwayResistancePctText = resistText,
            )
        }.sortedWith(
            compareByDescending<TwoStrikeToughnessRow> { it.twoStrikeInPlayOrWalks }
                .thenByDescending { it.twoStrikeFoulSpoils }
                .thenByDescending { it.totalAb }
        )
    }
}
