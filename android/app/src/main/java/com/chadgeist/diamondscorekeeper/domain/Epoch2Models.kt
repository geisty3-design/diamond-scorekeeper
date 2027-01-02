package com.chadgeist.diamondscorekeeper.domain

import org.json.JSONObject

// =============================================================================
// EPOCH 2 (WAVES 6–10 • v28.1.0 → v29.0.0) & EPOCH 3 (WAVES 11–14 • v29.1.0 → v29.4.0)
// DEDICATED DOMAIN MODELS
// =============================================================================

object GoverningTiebreakerFormula {
    const val LITTLE_LEAGUE = "LITTLE_LEAGUE" // Win% -> H2H -> Runs Allowed Ratio (RA per 6 def innings)
    const val USSSA = "USSSA"                 // Win% -> H2H -> Avg Runs Allowed -> Avg Run Diff (±8 cap)
    const val CAL_RIPKEN = "CAL_RIPKEN"       // Win% -> H2H -> Least Total Runs Allowed -> Run Diff (±10 cap)
    const val PGF_FASTPITCH = "PGF_FASTPITCH" // Pool Points (W=2, T=1) -> H2H -> Runs Allowed -> Run Diff (±7 cap)
    const val LEGION = "LEGION"               // Win% -> H2H -> Fewest Runs Allowed -> Most Runs Scored

    val ALL_FORMULAS: List<Pair<String, String>> = listOf(
        LITTLE_LEAGUE to "Little League (Win% → H2H → RA per 6 Def Inn)",
        USSSA to "USSSA Travel (Win% → H2H → Avg RA → ±8 Diff)",
        CAL_RIPKEN to "Cal Ripken / Babe Ruth (Win% → H2H → RA → ±10 Diff)",
        PGF_FASTPITCH to "PGF / Alliance Fastpitch (Pts → H2H → RA → ±7 Diff)",
        LEGION to "American Legion (Win% → H2H → RA → Runs Scored)",
    )

    fun normalize(raw: String?): String = when (raw?.trim()?.uppercase()) {
        USSSA -> USSSA
        CAL_RIPKEN -> CAL_RIPKEN
        PGF_FASTPITCH -> PGF_FASTPITCH
        LEGION -> LEGION
        else -> LITTLE_LEAGUE
    }
}

data class GoverningStandingAuditRow(
    val seedNumber: Int,
    val teamName: String,
    val shortName: String,
    val wins: Int,
    val losses: Int,
    val ties: Int,
    val poolPoints: Int,
    val winPct: Double,
    val runsScored: Int,
    val runsAllowed: Int,
    val defensiveOutsRecorded: Int,
    val raPerSixInnings: Double,
    val cappedRunDiff: Int,
    val formulaUsed: String,
    val tiebreakerAuditNote: String,
)

data class PoolClinchScenarioReport(
    val teamShort: String,
    val currentSeed: Int,
    val currentRecord: String,
    val formulaLabel: String,
    val clinchFirstSeedHeadline: String,
    val wildCardSafetyHeadline: String,
    val bulletScenarios: List<String>,
)

data class TournamentFieldSlotState(
    val fieldNumber: Int, // 1..6
    val fieldLabel: String,
    val activeMatchup: String = "",
    val scoreAndInning: String = "",
    val timeLimitRemainingMin: Int = -1, // -1 = untimed
    val lightningHoldActive: Boolean = false,
    val dragged: Boolean = false,
    val chalked: Boolean = false,
    val watered: Boolean = false,
    val nextGameTime: String = "",
) {
    val isFieldTurnaroundReady: Boolean
        get() = dragged && chalked && !lightningHoldActive

    fun toJson(): JSONObject = JSONObject().apply {
        put("fieldNumber", fieldNumber)
        put("fieldLabel", fieldLabel)
        put("activeMatchup", activeMatchup)
        put("scoreAndInning", scoreAndInning)
        put("timeLimitRemainingMin", timeLimitRemainingMin)
        put("lightningHoldActive", lightningHoldActive)
        put("dragged", dragged)
        put("chalked", chalked)
        put("watered", watered)
        put("nextGameTime", nextGameTime)
    }

    companion object {
        fun defaultSixFields(): List<TournamentFieldSlotState> = (1..6).map { num ->
            TournamentFieldSlotState(
                fieldNumber = num,
                fieldLabel = "Field $num",
            )
        }

        fun fromJson(o: JSONObject): TournamentFieldSlotState = TournamentFieldSlotState(
            fieldNumber = o.optInt("fieldNumber", 1).coerceIn(1, 12),
            fieldLabel = o.optString("fieldLabel", "Field 1"),
            activeMatchup = o.optString("activeMatchup", ""),
            scoreAndInning = o.optString("scoreAndInning", ""),
            timeLimitRemainingMin = o.optInt("timeLimitRemainingMin", -1),
            lightningHoldActive = o.optBoolean("lightningHoldActive", false),
            dragged = o.optBoolean("dragged", false),
            chalked = o.optBoolean("chalked", false),
            watered = o.optBoolean("watered", false),
            nextGameTime = o.optString("nextGameTime", ""),
        )
    }
}

data class TournamentUmpireSlot(
    val id: String,
    val dateIso: String,
    val timeSlot: String, // e.g., "09:00 AM"
    val fieldNumber: Int,
    val plateUmpire: String,
    val baseUmpire: String = "",
    val feePerUmpireDollars: Int = 65,
    val pushedToLedger: Boolean = false,
) {
    val totalSlotDollars: Int
        get() = feePerUmpireDollars * listOf(plateUmpire, baseUmpire).count { it.isNotBlank() }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("dateIso", dateIso)
        put("timeSlot", timeSlot)
        put("fieldNumber", fieldNumber)
        put("plateUmpire", plateUmpire)
        put("baseUmpire", baseUmpire)
        put("feePerUmpireDollars", feePerUmpireDollars)
        put("pushedToLedger", pushedToLedger)
    }

    companion object {
        fun fromJson(o: JSONObject): TournamentUmpireSlot = TournamentUmpireSlot(
            id = o.optString("id", "ump_${System.nanoTime()}"),
            dateIso = o.optString("dateIso", ""),
            timeSlot = o.optString("timeSlot", "09:00 AM"),
            fieldNumber = o.optInt("fieldNumber", 1),
            plateUmpire = o.optString("plateUmpire", ""),
            baseUmpire = o.optString("baseUmpire", ""),
            feePerUmpireDollars = o.optInt("feePerUmpireDollars", 65),
            pushedToLedger = o.optBoolean("pushedToLedger", false),
        )
    }
}

data class UmpireConflictReport(
    val doubleBookedAlerts: List<String>,
    val protectedDayAlerts: List<String>,
    val totalCrewGames: Int,
    val totalWeekendFeeDollars: Int,
)

data class PitchAffidavitPitcherLine(
    val sideLabel: String,
    val teamName: String,
    val number: String,
    val pitcherName: String,
    val leagueAge: Int,
    val battersFaced: Int,
    val actualPitches: Int,
    val thresholdLockedPitches: Int,
    val mandatoryRestDays: Int,
    val eligibleReturnDateIso: String,
    val catcherEligibleRemainderOfDay: Boolean,
)

// ---- Wave 7: Recruiting Profile, Combine Growth Curves, Record Book, Streaks & 2-Strike Toughness ----

data class AthleteRecruitingDossierMeta(
    val playerId: String,
    val gradYear: String = "",
    val schoolAndTown: String = "",
    val gpaAndHonors: String = "",
    val highlightVideoUrl: String = "",
    val coachFirstPersonEndorsement: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("playerId", playerId)
        put("gradYear", gradYear)
        put("schoolAndTown", schoolAndTown)
        put("gpaAndHonors", gpaAndHonors)
        put("highlightVideoUrl", highlightVideoUrl)
        put("coachFirstPersonEndorsement", coachFirstPersonEndorsement)
    }

    companion object {
        fun fromJson(o: JSONObject): AthleteRecruitingDossierMeta = AthleteRecruitingDossierMeta(
            playerId = o.optString("playerId", ""),
            gradYear = o.optString("gradYear", ""),
            schoolAndTown = o.optString("schoolAndTown", ""),
            gpaAndHonors = o.optString("gpaAndHonors", ""),
            highlightVideoUrl = o.optString("highlightVideoUrl", ""),
            coachFirstPersonEndorsement = o.optString("coachFirstPersonEndorsement", ""),
        )
    }
}

data class CombineSkillGrowthCurve(
    val skillLabel: String,
    val baselineDate: String,
    val baselineText: String,
    val latestDate: String,
    val latestText: String,
    val deltaImprovementLabel: String, // "—" if only 0-1 sample
    val points: List<Pair<String, Double>>,
)

data class ClubRecordPlaqueEntry(
    val category: String, // "SINGLE-GAME" | "SINGLE-SEASON" | "CAREER"
    val recordTitle: String,
    val holderLabel: String,
    val valueText: String,
    val contextDateOrSeason: String,
)

data class ActiveAthleteStreakBadge(
    val playerId: String,
    val playerNumber: String,
    val playerName: String,
    val streakType: String, // "HITTING" | "ON_BASE" | "SCORELESS_IP"
    val badgeLabel: String, // e.g., "6-Game Hitting Streak" | "8.2 Scoreless IP"
    val numericLength: Double,
)

data class TwoStrikeToughnessRow(
    val playerId: String,
    val number: String,
    val name: String,
    val totalAb: Int,
    val strikeouts: Int,
    val abPerStrikeoutText: String, // "—" when 0 AB, "0 K (N AB)" when 0 K
    val twoStrikePitchesSeen: Int,
    val twoStrikeFoulSpoils: Int,
    val twoStrikeInPlayOrWalks: Int,
    val twoStrikePas: Int,
    val putAwayResistancePctText: String, // % of 2-strike PAs not ending in K!
)
