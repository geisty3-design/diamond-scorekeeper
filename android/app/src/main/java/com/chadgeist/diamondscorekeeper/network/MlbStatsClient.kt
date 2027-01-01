package com.chadgeist.diamondscorekeeper.network

import com.chadgeist.diamondscorekeeper.domain.ClassicMlbReplayGame
import com.chadgeist.diamondscorekeeper.domain.ClassicMlbReplayStep
import com.chadgeist.diamondscorekeeper.domain.PaPitchDot
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.SavantZoneCell
import com.chadgeist.diamondscorekeeper.domain.SavantZoneHeatmap
import com.chadgeist.diamondscorekeeper.domain.StarredProspectWatchEntry
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

data class MlbDirectoryClub(
    val mlbId: Int,
    val sportId: Int,
    val levelCode: String, // "MLB" | "AAA" | "AA" | "A+" | "A"
    val name: String,
    val abbreviation: String,
    val divisionName: String,
    val parentOrgId: Int,
    val parentOrgName: String,
    val colorHex: String,
)

data class MlbDirectoryOrgSection(
    val parentOrgId: Int,
    val orgName: String,
    val orgAbbr: String,
    val divisionName: String,
    val colorHex: String,
    val isStarred: Boolean,
    val clubs: List<MlbDirectoryClub>,
)

data class ScheduledProLineupEntry(
    val mlbPersonId: Int,
    val fullName: String,
    val jerseyNumber: String,
    val posCode: String,
)

data class ScheduledProGame(
    val gamePk: Long,
    val dateIso: String,
    val sportId: Int,
    val levelCode: String,
    val gameType: String, // "R", "S", "F", "D", "L", "W"
    val scheduledInnings: Int,
    val statusText: String,
    val venueName: String,
    val awayMlbId: Int,
    val awayName: String,
    val awayAbbr: String,
    val awayProbablePitcherMlbId: Int,
    val awayProbablePitcherName: String,
    val awayPostedLineup: List<ScheduledProLineupEntry>,
    val homeMlbId: Int,
    val homeName: String,
    val homeAbbr: String,
    val homeProbablePitcherMlbId: Int,
    val homeProbablePitcherName: String,
    val homePostedLineup: List<ScheduledProLineupEntry>,
    // v10.0.0 ESPN-Killer Live Scoreboard & Broadcast Telemetry
    val abstractState: String = "Preview", // "Live" | "Final" | "Preview"
    val startTimeLocal: String = "",
    val awayScore: Int = 0,
    val homeScore: Int = 0,
    val awayHits: Int = 0,
    val homeHits: Int = 0,
    val awayErrors: Int = 0,
    val homeErrors: Int = 0,
    val awayRecord: String = "",
    val homeRecord: String = "",
    val awayColorHex: String = "#1E3A8A",
    val homeColorHex: String = "#183829",
    val currentInning: Int = 0,
    val inningHalf: String = "", // "Top" | "Bot" | "Mid" | "End"
    val balls: Int = 0,
    val strikes: Int = 0,
    val outs: Int = 0,
    val onFirst: Boolean = false,
    val onSecond: Boolean = false,
    val onThird: Boolean = false,
    val tvBroadcast: String = "",
    val decisionSummary: String = "",
    // v17.0.0: Official MLB/MiLB First-Pitch Weather & Wind-Carry Telemetry
    val weatherTempF: String = "",
    val weatherCondition: String = "",
    val weatherWind: String = "",
) {
    val isWindBlowingOutStrong: Boolean
        get() = weatherWind.contains("Out To", ignoreCase = true) &&
            (Regex("\\d+").find(weatherWind)?.value?.toIntOrNull() ?: 0) >= 10

    val weatherAndWindBadge: String
        get() {
            if (weatherTempF.isBlank() && weatherCondition.isBlank() && weatherWind.isBlank()) return ""
            val isIndoor = weatherCondition.contains("Dome", ignoreCase = true) ||
                weatherCondition.contains("Roof Closed", ignoreCase = true)
            if (isIndoor) {
                return if (weatherTempF.isNotBlank()) "🏟 $weatherCondition (${weatherTempF}°F)" else "🏟 $weatherCondition"
            }
            val bits = buildList {
                if (weatherTempF.isNotBlank()) add("${weatherTempF}°F")
                if (weatherCondition.isNotBlank()) add(weatherCondition)
                if (weatherWind.isNotBlank() && !weatherWind.contains("0 mph", ignoreCase = true)) {
                    val launch = if (isWindBlowingOutStrong) " 🚀" else ""
                    add("💨 $weatherWind$launch")
                }
            }
            return bits.joinToString(" • ")
        }

    val isLive: Boolean
        get() = abstractState.equals("Live", ignoreCase = true) ||
            statusText.contains("In Progress", ignoreCase = true)

    val isFinal: Boolean
        get() = abstractState.equals("Final", ignoreCase = true) ||
            statusText.contains("Final", ignoreCase = true) ||
            statusText.contains("Game Over", ignoreCase = true)

    fun recommendedPresetId(): String = when {
        sportId == 1 && gameType in setOf("F", "D", "L", "W") -> "mlb-postseason"
        sportId == 1 -> "mlb-regular"
        scheduledInnings == 7 -> "milb-7inn-dh"
        else -> "milb-9inn"
    }
}

data class ProInningScore(
    val num: Int,
    val awayRuns: String,
    val homeRuns: String,
)

data class ProBoxBatterRow(
    val mlbPersonId: Int,
    val name: String,
    val jerseyNumber: String,
    val pos: String,
    val ab: Int,
    val r: Int,
    val h: Int,
    val rbi: Int,
    val bb: Int,
    val so: Int,
    val avg: String,
    val ops: String,
)

data class ProBoxPitcherRow(
    val mlbPersonId: Int,
    val name: String,
    val jerseyNumber: String,
    val note: String,
    val ip: String,
    val h: Int,
    val r: Int,
    val er: Int,
    val bb: Int,
    val so: Int,
    val pitches: Int,
    val strikes: Int,
    val era: String,
)

data class ProScoringPlayRow(
    val inningLabel: String,
    val scoreAfter: String,
    val batterMlbId: Int,
    val batterName: String,
    val description: String,
    val statcastTag: String, // e.g. "108.4 mph EV • 29° LA • 422 ft"
    val isHomeRun: Boolean,
)

data class ProLiveMatchup(
    val batterMlbId: Int,
    val batterName: String,
    val batterNumber: String,
    val pitcherMlbId: Int,
    val pitcherName: String,
    val pitcherNumber: String,
    val balls: Int,
    val strikes: Int,
    val outs: Int,
    val onFirst: Boolean,
    val onSecond: Boolean,
    val onThird: Boolean,
    val lastPitchSummary: String,
    val lastHitStatcast: String,
    val pitchDots: List<PaPitchDot>,
)

data class ProVideoHighlight(
    val id: String,
    val headline: String,
    val blurb: String,
    val duration: String,
    val mp4Url: String,
    val thumbnailUrl: String,
    val isCondensedOrRecap: Boolean = false,
)

data class ProFarmStandoutPlayer(
    val mlbPersonId: Int,
    val fullName: String,
    val pos: String,
    val levelCode: String,
    val affiliateName: String,
    val affiliateAbbr: String,
    val colorHex: String,
    val statLine: String,
    val impactScore: Double,
    val category: String = "HITTING", // "HITTING" | "PITCHING"
    val primaryMetricLabel: String = "",
)

data class ProOrgUnifiedLeaders(
    val orgId: Int,
    val orgName: String,
    val seasonYear: Int,
    val battingLeaders: List<ProFarmStandoutPlayer>,
    val pitchingLeaders: List<ProFarmStandoutPlayer>,
    val byLevel: Map<String, List<ProFarmStandoutPlayer>>,
)

data class ProWinProbLeverageSnapshot(
    val hasLiveWinProb: Boolean,
    val awayWinProbPct: Int,
    val homeWinProbPct: Int,
    val leverageIndex: Double,
    val isHighLeverage: Boolean,
    val leverageBadge: String,
    val situationNote: String,
)

data class ProStatcastBattedBallRow(
    val inningLabel: String,
    val batterMlbId: Int,
    val batterName: String,
    val teamAbbr: String,
    val pitchType: String,
    val resultLabel: String,
    val exitVeloMph: Double,
    val launchAngleDeg: Double?,
    val distanceFt: Int,
    val trajectory: String,
    val isBarrel: Boolean,
) {
    val exitVeloText: String
        get() = if (exitVeloMph > 0.0) String.format("%.1f mph", exitVeloMph) else "—"

    val launchAngleText: String
        get() = launchAngleDeg?.let { String.format("%.0f°", it) } ?: "—"

    val distanceText: String
        get() = if (distanceFt > 0) "$distanceFt ft" else "—"
}

data class ProStatcastPitchArsenalRow(
    val pitcherMlbId: Int,
    val pitcherName: String,
    val teamAbbr: String,
    val pitchTypeCode: String,
    val pitchTypeName: String,
    val count: Int,
    val avgMphText: String,
    val maxMphText: String,
    val avgSpinRpmText: String,
    val avgExtensionFtText: String,
    val ivbInchesText: String,
    val whiffPctText: String,
)

data class ProRosterStatusPlayer(
    val mlbPersonId: Int,
    val fullName: String,
    val jerseyNumber: String,
    val pos: String,
    val batsThrows: String,
    val statusCode: String,
    val statusBadge: String,
    val bucket: String, // "ACTIVE" | "IL" | "RESERVE_40"
    val statusDetail: String,
)

data class ProClubRosterStatusReport(
    val mlbTeamId: Int,
    val teamName: String,
    val teamAbbr: String,
    val levelCode: String,
    val colorHex: String,
    val activePlayers: List<ProRosterStatusPlayer>,
    val injuredListPlayers: List<ProRosterStatusPlayer>,
    val fortyManReservePlayers: List<ProRosterStatusPlayer>,
)

data class ProPitcherRecentOuting(
    val dateIso: String,
    val opponentLabel: String,
    val decisionBadge: String,
    val ip: String,
    val hits: Int,
    val er: Int,
    val bb: Int,
    val so: Int,
    val pitchesText: String,
)

data class ProProbablePitcherCard(
    val mlbPersonId: Int,
    val fullName: String,
    val jerseyNumber: String,
    val throwsHand: String,
    val teamAbbr: String,
    val teamName: String,
    val colorHex: String,
    val seasonLabel: String,
    val recordText: String,
    val eraText: String,
    val whipText: String,
    val ipText: String,
    val kBbRatioText: String,
    val recentStarts: List<ProPitcherRecentOuting>,
)

data class ProProbableMatchupPreview(
    val gamePk: Long,
    val matchupHeadline: String,
    val venueAndTime: String,
    val awayPitcher: ProProbablePitcherCard,
    val homePitcher: ProProbablePitcherCard,
)

data class ProUmpireAccuracyReport(
    val plateUmpireName: String,
    val totalCalledPitches: Int,
    val correctCalls: Int,
    val accuracyPctText: String,
    val outsideCalledStrikes: Int,
    val insideCalledBalls: Int,
    val missedExamples: List<String>,
)

data class ProGameCenterDetail(
    val gamePk: Long,
    val statusLabel: String,
    val isLive: Boolean,
    val isFinal: Boolean,
    val venue: String,
    val weatherLine: String,
    val awayMlbId: Int,
    val awayName: String,
    val awayAbbr: String,
    val awayColorHex: String,
    val awayRuns: Int,
    val awayHits: Int,
    val awayErrors: Int,
    val homeMlbId: Int,
    val homeName: String,
    val homeAbbr: String,
    val homeColorHex: String,
    val homeRuns: Int,
    val homeHits: Int,
    val homeErrors: Int,
    val innings: List<ProInningScore>,
    val liveMatchup: ProLiveMatchup?,
    val scoringPlays: List<ProScoringPlayRow>,
    val awayBatters: List<ProBoxBatterRow>,
    val homeBatters: List<ProBoxBatterRow>,
    val awayPitchers: List<ProBoxPitcherRow>,
    val homePitchers: List<ProBoxPitcherRow>,
    val highlights: List<ProVideoHighlight> = emptyList(),
    val gameZoneHeatmap: SavantZoneHeatmap? = null,
    val umpireReport: ProUmpireAccuracyReport? = null,
    // v20.0.0 Wave 3: Full Statcast Batted-Ball & Pitch Arsenal Physics + Live Win-Prob/Leverage
    val statcastBattedBalls: List<ProStatcastBattedBallRow> = emptyList(),
    val statcastPitchArsenals: List<ProStatcastPitchArsenalRow> = emptyList(),
    val winProbSnapshot: ProWinProbLeverageSnapshot? = null,
    // v27.3.0 Phase II Wave 3: Official Date Stamp & Offline Forever Box-Score Pinning
    val dateIso: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("gamePk", gamePk)
        put("dateIso", dateIso)
        put("statusLabel", statusLabel)
        put("isLive", isLive)
        put("isFinal", isFinal)
        put("venue", venue)
        put("weatherLine", weatherLine)
        put("awayMlbId", awayMlbId)
        put("awayName", awayName)
        put("awayAbbr", awayAbbr)
        put("awayColorHex", awayColorHex)
        put("awayRuns", awayRuns)
        put("awayHits", awayHits)
        put("awayErrors", awayErrors)
        put("homeMlbId", homeMlbId)
        put("homeName", homeName)
        put("homeAbbr", homeAbbr)
        put("homeColorHex", homeColorHex)
        put("homeRuns", homeRuns)
        put("homeHits", homeHits)
        put("homeErrors", homeErrors)
        put("innings", JSONArray().apply {
            innings.forEach { inn ->
                put(JSONObject().apply {
                    put("num", inn.num)
                    put("awayRuns", inn.awayRuns)
                    put("homeRuns", inn.homeRuns)
                })
            }
        })
        put("scoringPlays", JSONArray().apply {
            scoringPlays.forEach { sp ->
                put(JSONObject().apply {
                    put("inningLabel", sp.inningLabel)
                    put("scoreAfter", sp.scoreAfter)
                    put("batterMlbId", sp.batterMlbId)
                    put("batterName", sp.batterName)
                    put("description", sp.description)
                    put("statcastTag", sp.statcastTag)
                    put("isHomeRun", sp.isHomeRun)
                })
            }
        })
        fun encodeBatters(list: List<ProBoxBatterRow>) = JSONArray().apply {
            list.forEach { b ->
                put(JSONObject().apply {
                    put("mlbPersonId", b.mlbPersonId)
                    put("name", b.name)
                    put("jerseyNumber", b.jerseyNumber)
                    put("pos", b.pos)
                    put("ab", b.ab)
                    put("r", b.r)
                    put("h", b.h)
                    put("rbi", b.rbi)
                    put("bb", b.bb)
                    put("so", b.so)
                    put("avg", b.avg)
                    put("ops", b.ops)
                })
            }
        }
        fun encodePitchers(list: List<ProBoxPitcherRow>) = JSONArray().apply {
            list.forEach { p ->
                put(JSONObject().apply {
                    put("mlbPersonId", p.mlbPersonId)
                    put("name", p.name)
                    put("jerseyNumber", p.jerseyNumber)
                    put("note", p.note)
                    put("ip", p.ip)
                    put("h", p.h)
                    put("r", p.r)
                    put("er", p.er)
                    put("bb", p.bb)
                    put("so", p.so)
                    put("pitches", p.pitches)
                    put("strikes", p.strikes)
                    put("era", p.era)
                })
            }
        }
        put("awayBatters", encodeBatters(awayBatters))
        put("homeBatters", encodeBatters(homeBatters))
        put("awayPitchers", encodePitchers(awayPitchers))
        put("homePitchers", encodePitchers(homePitchers))
        put("statcastBattedBalls", JSONArray().apply {
            statcastBattedBalls.forEach { bb ->
                put(JSONObject().apply {
                    put("inningLabel", bb.inningLabel)
                    put("batterMlbId", bb.batterMlbId)
                    put("batterName", bb.batterName)
                    put("teamAbbr", bb.teamAbbr)
                    put("pitchType", bb.pitchType)
                    put("resultLabel", bb.resultLabel)
                    put("exitVeloMph", bb.exitVeloMph)
                    if (bb.launchAngleDeg != null) put("launchAngleDeg", bb.launchAngleDeg)
                    put("distanceFt", bb.distanceFt)
                    put("trajectory", bb.trajectory)
                    put("isBarrel", bb.isBarrel)
                })
            }
        })
        put("statcastPitchArsenals", JSONArray().apply {
            statcastPitchArsenals.forEach { ar ->
                put(JSONObject().apply {
                    put("pitcherMlbId", ar.pitcherMlbId)
                    put("pitcherName", ar.pitcherName)
                    put("teamAbbr", ar.teamAbbr)
                    put("pitchTypeCode", ar.pitchTypeCode)
                    put("pitchTypeName", ar.pitchTypeName)
                    put("count", ar.count)
                    put("avgMphText", ar.avgMphText)
                    put("maxMphText", ar.maxMphText)
                    put("avgSpinRpmText", ar.avgSpinRpmText)
                    put("avgExtensionFtText", ar.avgExtensionFtText)
                    put("ivbInchesText", ar.ivbInchesText)
                    put("whiffPctText", ar.whiffPctText)
                })
            }
        })
        umpireReport?.let { ump ->
            put("umpireReport", JSONObject().apply {
                put("plateUmpireName", ump.plateUmpireName)
                put("totalCalledPitches", ump.totalCalledPitches)
                put("correctCalls", ump.correctCalls)
                put("accuracyPctText", ump.accuracyPctText)
                put("outsideCalledStrikes", ump.outsideCalledStrikes)
                put("insideCalledBalls", ump.insideCalledBalls)
                put("missedExamples", JSONArray().apply { ump.missedExamples.forEach { put(it) } })
            })
        }
    }

    companion object {
        fun fromJson(o: JSONObject): ProGameCenterDetail {
            fun decodeBatters(arr: JSONArray?): List<ProBoxBatterRow> {
                if (arr == null) return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    val b = arr.optJSONObject(i) ?: return@mapNotNull null
                    ProBoxBatterRow(
                        mlbPersonId = b.optInt("mlbPersonId", 0),
                        name = b.optString("name", ""),
                        jerseyNumber = b.optString("jerseyNumber", ""),
                        pos = b.optString("pos", ""),
                        ab = b.optInt("ab", 0),
                        r = b.optInt("r", 0),
                        h = b.optInt("h", 0),
                        rbi = b.optInt("rbi", 0),
                        bb = b.optInt("bb", 0),
                        so = b.optInt("so", 0),
                        avg = b.optString("avg", ".000"),
                        ops = b.optString("ops", ".000"),
                    )
                }
            }
            fun decodePitchers(arr: JSONArray?): List<ProBoxPitcherRow> {
                if (arr == null) return emptyList()
                return (0 until arr.length()).mapNotNull { i ->
                    val p = arr.optJSONObject(i) ?: return@mapNotNull null
                    ProBoxPitcherRow(
                        mlbPersonId = p.optInt("mlbPersonId", 0),
                        name = p.optString("name", ""),
                        jerseyNumber = p.optString("jerseyNumber", ""),
                        note = p.optString("note", ""),
                        ip = p.optString("ip", "0.0"),
                        h = p.optInt("h", 0),
                        r = p.optInt("r", 0),
                        er = p.optInt("er", 0),
                        bb = p.optInt("bb", 0),
                        so = p.optInt("so", 0),
                        pitches = p.optInt("pitches", 0),
                        strikes = p.optInt("strikes", 0),
                        era = p.optString("era", "0.00"),
                    )
                }
            }
            val innArr = o.optJSONArray("innings") ?: JSONArray()
            val innings = (0 until innArr.length()).mapNotNull { i ->
                val io = innArr.optJSONObject(i) ?: return@mapNotNull null
                ProInningScore(io.optInt("num", i + 1), io.optString("awayRuns", "·"), io.optString("homeRuns", "·"))
            }
            val spArr = o.optJSONArray("scoringPlays") ?: JSONArray()
            val scoringPlays = (0 until spArr.length()).mapNotNull { i ->
                val sp = spArr.optJSONObject(i) ?: return@mapNotNull null
                ProScoringPlayRow(
                    inningLabel = sp.optString("inningLabel", ""),
                    scoreAfter = sp.optString("scoreAfter", ""),
                    batterMlbId = sp.optInt("batterMlbId", 0),
                    batterName = sp.optString("batterName", ""),
                    description = sp.optString("description", ""),
                    statcastTag = sp.optString("statcastTag", ""),
                    isHomeRun = sp.optBoolean("isHomeRun", false),
                )
            }
            val bbArr = o.optJSONArray("statcastBattedBalls") ?: JSONArray()
            val statcastBalls = (0 until bbArr.length()).mapNotNull { i ->
                val bb = bbArr.optJSONObject(i) ?: return@mapNotNull null
                ProStatcastBattedBallRow(
                    inningLabel = bb.optString("inningLabel", ""),
                    batterMlbId = bb.optInt("batterMlbId", 0),
                    batterName = bb.optString("batterName", ""),
                    teamAbbr = bb.optString("teamAbbr", ""),
                    pitchType = bb.optString("pitchType", "—"),
                    resultLabel = bb.optString("resultLabel", ""),
                    exitVeloMph = bb.optDouble("exitVeloMph", 0.0),
                    launchAngleDeg = if (bb.has("launchAngleDeg")) bb.optDouble("launchAngleDeg") else null,
                    distanceFt = bb.optInt("distanceFt", 0),
                    trajectory = bb.optString("trajectory", ""),
                    isBarrel = bb.optBoolean("isBarrel", false),
                )
            }
            val arArr = o.optJSONArray("statcastPitchArsenals") ?: JSONArray()
            val statcastArsenals = (0 until arArr.length()).mapNotNull { i ->
                val ar = arArr.optJSONObject(i) ?: return@mapNotNull null
                ProStatcastPitchArsenalRow(
                    pitcherMlbId = ar.optInt("pitcherMlbId", 0),
                    pitcherName = ar.optString("pitcherName", ""),
                    teamAbbr = ar.optString("teamAbbr", ""),
                    pitchTypeCode = ar.optString("pitchTypeCode", ""),
                    pitchTypeName = ar.optString("pitchTypeName", ""),
                    count = ar.optInt("count", 0),
                    avgMphText = ar.optString("avgMphText", "—"),
                    maxMphText = ar.optString("maxMphText", "—"),
                    avgSpinRpmText = ar.optString("avgSpinRpmText", "—"),
                    avgExtensionFtText = ar.optString("avgExtensionFtText", "—"),
                    ivbInchesText = ar.optString("ivbInchesText", "—"),
                    whiffPctText = ar.optString("whiffPctText", "—"),
                )
            }
            val umpReport = o.optJSONObject("umpireReport")?.let { u ->
                val exArr = u.optJSONArray("missedExamples") ?: JSONArray()
                ProUmpireAccuracyReport(
                    plateUmpireName = u.optString("plateUmpireName", ""),
                    totalCalledPitches = u.optInt("totalCalledPitches", 0),
                    correctCalls = u.optInt("correctCalls", 0),
                    accuracyPctText = u.optString("accuracyPctText", "—"),
                    outsideCalledStrikes = u.optInt("outsideCalledStrikes", 0),
                    insideCalledBalls = u.optInt("insideCalledBalls", 0),
                    missedExamples = (0 until exArr.length()).mapNotNull { idx -> exArr.optString(idx).takeIf { it.isNotBlank() } },
                )
            }
            return ProGameCenterDetail(
                gamePk = o.optLong("gamePk", 0L),
                dateIso = o.optString("dateIso", ""),
                statusLabel = o.optString("statusLabel", "Final (Offline Vault)"),
                isLive = o.optBoolean("isLive", false),
                isFinal = o.optBoolean("isFinal", true),
                venue = o.optString("venue", ""),
                weatherLine = o.optString("weatherLine", ""),
                awayMlbId = o.optInt("awayMlbId", 0),
                awayName = o.optString("awayName", ""),
                awayAbbr = o.optString("awayAbbr", ""),
                awayColorHex = o.optString("awayColorHex", "#1E3A8A"),
                awayRuns = o.optInt("awayRuns", 0),
                awayHits = o.optInt("awayHits", 0),
                awayErrors = o.optInt("awayErrors", 0),
                homeMlbId = o.optInt("homeMlbId", 0),
                homeName = o.optString("homeName", ""),
                homeAbbr = o.optString("homeAbbr", ""),
                homeColorHex = o.optString("homeColorHex", "#183829"),
                homeRuns = o.optInt("homeRuns", 0),
                homeHits = o.optInt("homeHits", 0),
                homeErrors = o.optInt("homeErrors", 0),
                innings = innings,
                liveMatchup = null,
                scoringPlays = scoringPlays,
                awayBatters = decodeBatters(o.optJSONArray("awayBatters")),
                homeBatters = decodeBatters(o.optJSONArray("homeBatters")),
                awayPitchers = decodePitchers(o.optJSONArray("awayPitchers")),
                homePitchers = decodePitchers(o.optJSONArray("homePitchers")),
                umpireReport = umpReport,
                statcastBattedBalls = statcastBalls,
                statcastPitchArsenals = statcastArsenals,
            )
        }
    }
}

data class PinnedOfflineProBoxScore(
    val gamePk: Long,
    val dateIso: String,
    val venueName: String,
    val awayAbbr: String,
    val homeAbbr: String,
    val headlineScore: String,
    val pinnedAtIso: String,
    val detail: ProGameCenterDetail,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("gamePk", gamePk)
        put("dateIso", dateIso)
        put("venueName", venueName)
        put("awayAbbr", awayAbbr)
        put("homeAbbr", homeAbbr)
        put("headlineScore", headlineScore)
        put("pinnedAtIso", pinnedAtIso)
        put("detail", detail.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject): PinnedOfflineProBoxScore? {
            val detObj = o.optJSONObject("detail") ?: return null
            val det = ProGameCenterDetail.fromJson(detObj)
            if (det.gamePk <= 0L) return null
            return PinnedOfflineProBoxScore(
                gamePk = o.optLong("gamePk", det.gamePk),
                dateIso = o.optString("dateIso", det.dateIso),
                venueName = o.optString("venueName", det.venue),
                awayAbbr = o.optString("awayAbbr", det.awayAbbr),
                homeAbbr = o.optString("homeAbbr", det.homeAbbr),
                headlineScore = o.optString("headlineScore", "${det.awayAbbr} ${det.awayRuns}, ${det.homeAbbr} ${det.homeRuns}"),
                pinnedAtIso = o.optString("pinnedAtIso", ""),
                detail = det,
            )
        }
    }
}

data class ProProspectWatchLiveLine(
    val entry: StarredProspectWatchEntry,
    val currentLevelCode: String,
    val currentTeamAbbr: String,
    val isCalledUpToMlb: Boolean,
    val latestGameDate: String,
    val latestGameLine: String,
    val playedOnTargetDate: Boolean,
    val seasonLine: String,
)

data class ProPostseasonSeriesNode(
    val seriesId: String,
    val roundCode: String, // "WC" | "DS" | "CS" | "WS"
    val roundTitle: String,
    val leagueCode: String, // "AL" | "NL" | "MLB"
    val bestOf: Int,
    val topMlbId: Int,
    val topAbbr: String,
    val topName: String,
    val topColorHex: String,
    val topWins: Int,
    val bottomMlbId: Int,
    val bottomAbbr: String,
    val bottomName: String,
    val bottomColorHex: String,
    val bottomWins: Int,
    val statusBadge: String,
    val winnerMlbId: Int = 0,
    val latestGamePk: Long = 0L,
)

data class ProPostseasonBracket(
    val seasonYear: Int,
    val isLivePostseason: Boolean,
    val seriesList: List<ProPostseasonSeriesNode>,
)

data class ProStandingTeamRow(
    val mlbId: Int,
    val teamName: String,
    val abbr: String,
    val colorHex: String,
    val wins: Int,
    val losses: Int,
    val pct: String,
    val gb: String,
    val wcGb: String,
    val streak: String,
    val last10: String,
    val runDiff: Int,
    val magicNumber: String = "—",
    val wcElimNumber: String = "—",
    val clinchBadge: String = "",
)

data class ProDivisionStandings(
    val divisionName: String,
    val leagueCode: String, // "NL" | "AL" | "IL" | "PCL" | "EL" | "SL" | "TL" | "SAL" | "MWL" | "NWL" | "FSL" | "CAR" | "CAL"
    val teams: List<ProStandingTeamRow>,
    val levelCode: String = "MLB", // "MLB" | "AAA" | "AA" | "A+"
    val leagueName: String = "",
)

data class ProStatLeaderEntry(
    val rank: Int,
    val mlbPersonId: Int,
    val playerName: String,
    val teamMlbId: Int,
    val teamAbbr: String,
    val colorHex: String,
    val value: String,
)

data class ProStatLeaderCategory(
    val code: String,
    val title: String,
    val leaders: List<ProStatLeaderEntry>,
)

data class ProTransactionItem(
    val id: String,
    val date: String,
    val teamMlbId: Int,
    val teamName: String,
    val colorHex: String,
    val personMlbId: Int,
    val personName: String,
    val typeDesc: String,
    val description: String,
    val hotStoveCategory: String = "ROSTER", // "SIGNING" | "TRADE" | "ROSTER_40" | "OTHER"
)

data class MlbSpringCountdown(
    val targetSeasonYear: Int,
    val isOffseason: Boolean,
    val daysToPitchersAndCatchers: Long,
    val pitchersAndCatchersDate: String,
    val daysToSpringGames: Long,
    val springOpenerDate: String,
    val daysToOpeningDay: Long,
    val openingDayDate: String,
)

data class ProPlayerProfileDetail(
    val mlbPersonId: Int,
    val fullName: String,
    val jerseyNumber: String,
    val pos: String,
    val batsThrows: String,
    val age: Int,
    val heightWeight: String,
    val teamName: String,
    val colorHex: String,
    val draftOrDebut: String,
    val seasonHittingSummary: String,
    val careerHittingSummary: String,
    val seasonPitchingSummary: String,
    val careerPitchingSummary: String,
    val zoneHeatmap: SavantZoneHeatmap? = null,
)

object MlbStatsClient {

    private const val BASE_URL = "https://statsapi.mlb.com/api/v1"

    // Default Starred Clubs: Phillies (143), Pirates (134), Lehigh Valley IronPigs (1410), Altoona Curve (452)
    val DEFAULT_FAVORITE_CLUB_IDS = setOf(143, 134, 1410, 452)

    private val LEVEL_BY_SPORT_ID = mapOf(
        1 to "MLB",
        11 to "AAA",
        12 to "AA",
        13 to "A+",
        14 to "A",
    )

    private val COLOR_BY_MLB_ID: Map<Int, String> by lazy {
        Presets.OFFLINE_MLB_30.associate { it.mlbId to it.colorHex }
    }

    private fun getJson(urlStr: String): JSONObject {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "DiamondScorekeeper-Android/5.2.0")
        }
        try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("MLB Stats API returned HTTP ${conn.responseCode}")
            }
            val text = BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            return JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    fun offlineMlbDirectory(): List<MlbDirectoryClub> =
        Presets.OFFLINE_MLB_30.map { c ->
            MlbDirectoryClub(
                mlbId = c.mlbId,
                sportId = 1,
                levelCode = "MLB",
                name = c.name,
                abbreviation = c.abbr,
                divisionName = c.div,
                parentOrgId = c.mlbId,
                parentOrgName = c.name,
                colorHex = c.colorHex,
            )
        }

    fun fetchClubDirectory(): Result<List<MlbDirectoryClub>> = runCatching {
        val json = getJson("$BASE_URL/teams?sportIds=1,11,12,13,14&activeStatus=Y")
        val arr = json.optJSONArray("teams") ?: JSONArray()
        val rawClubs = mutableListOf<MlbDirectoryClub>()
        val mlbNames = mutableMapOf<Int, String>()

        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val id = t.optInt("id", 0)
            val sportId = t.optJSONObject("sport")?.optInt("id", 1) ?: 1
            if (sportId == 1 && id > 0) {
                mlbNames[id] = t.optString("name", "MLB Club")
            }
        }

        for (i in 0 until arr.length()) {
            val t = arr.optJSONObject(i) ?: continue
            val id = t.optInt("id", 0)
            if (id <= 0) continue
            val sportId = t.optJSONObject("sport")?.optInt("id", 1) ?: 1
            val lvl = LEVEL_BY_SPORT_ID[sportId] ?: "MiLB"
            val name = t.optString("name", "Club")
            val abbr = t.optString("abbreviation", name.take(3).uppercase())
            val div = t.optJSONObject("division")?.optString("nameShort")
                ?: t.optJSONObject("league")?.optString("name")
                ?: lvl
            val parentId = if (sportId == 1) id else t.optInt("parentOrgId", 0)
            val parentName = if (sportId == 1) name else (t.optString("parentOrgName").ifBlank { mlbNames[parentId] ?: "Affiliate" })
            val color = COLOR_BY_MLB_ID[if (sportId == 1) id else parentId] ?: "#183829"

            rawClubs.add(
                MlbDirectoryClub(
                    mlbId = id,
                    sportId = sportId,
                    levelCode = lvl,
                    name = name,
                    abbreviation = abbr,
                    divisionName = div,
                    parentOrgId = parentId,
                    parentOrgName = parentName,
                    colorHex = color,
                )
            )
        }

        rawClubs.sortedWith(
            compareBy<MlbDirectoryClub> {
                when (it.levelCode) {
                    "MLB" -> 0
                    "AAA" -> 1
                    "AA" -> 2
                    "A+" -> 3
                    else -> 4
                }
            }.thenBy { it.name }
        )
    }

    fun fetchTeamRoster(
        club: MlbDirectoryClub,
        rosterType: String = "active", // "active" | "40Man" | "fullRoster"
    ): Result<TeamModel> = runCatching {
        var json = getJson("$BASE_URL/teams/${club.mlbId}/roster?rosterType=$rosterType&hydrate=person")
        var rosterArr = json.optJSONArray("roster") ?: JSONArray()
        if (rosterArr.length() < 9 && rosterType != "fullRoster") {
            json = getJson("$BASE_URL/teams/${club.mlbId}/roster?rosterType=fullRoster&hydrate=person")
            rosterArr = json.optJSONArray("roster") ?: JSONArray()
        }

        val players = mutableListOf<PlayerModel>()
        for (i in 0 until rosterArr.length()) {
            val row = rosterArr.optJSONObject(i) ?: continue
            val person = row.optJSONObject("person") ?: continue
            val pid = person.optInt("id", 0)
            val fullName = person.optString("fullName", "Player")
            val jersey = row.optString("jerseyNumber").ifBlank { person.optString("primaryNumber", "0") }
            val age = person.optInt("currentAge", 25)
            val bats = person.optJSONObject("batSide")?.optString("code", "R") ?: "R"
            val throwsHand = person.optJSONObject("pitchHand")?.optString("code", "R") ?: "R"
            val rawPos = row.optJSONObject("position")?.optString("abbreviation", "")
                ?: person.optJSONObject("primaryPosition")?.optString("abbreviation", "OF")
                ?: "OF"

            val isTwoWay = rawPos == "TWP"
            val normPos = normalizePosCode(rawPos)
            val secPos = if (isTwoWay) "P" else ""

            players.add(
                PlayerModel(
                    id = "mlb_pl_${pid.takeIf { it > 0 } ?: "${club.mlbId}_$i"}",
                    number = jersey.ifBlank { "0" },
                    name = fullName,
                    age = age,
                    bats = bats,
                    throwsHand = throwsHand,
                    primaryPos = normPos,
                    secondaryPos = secPos,
                    isTwoWay = isTwoWay,
                )
            )
        }

        val ordered = players.sortedWith(
            compareBy<PlayerModel> { if (it.primaryPos == "P" && !it.isTwoWay) 1 else 0 }
                .thenBy { it.number.toIntOrNull() ?: 99 }
        )

        val divLabel = if (club.levelCode == "MLB") {
            "MLB • ${club.divisionName}"
        } else {
            "${club.levelCode} • ${club.parentOrgName}"
        }

        TeamModel(
            id = "mlb_${club.mlbId}",
            mlbId = club.mlbId,
            sportId = club.sportId,
            proLevel = club.levelCode,
            parentOrgName = club.parentOrgName,
            name = club.name,
            shortName = club.abbreviation,
            sport = "baseball",
            division = divLabel,
            colorHex = club.colorHex,
            players = ordered,
        )
    }

    /**
     * Fetches live MLB & MiLB games for [dateIso] (YYYY-MM-DD), hydrated with
     * probable starting pitchers, official posted starting lineups, and ballpark venue.
     */
    fun fetchScheduleForDate(
        dateIso: String,
        favoriteIds: Set<Int> = DEFAULT_FAVORITE_CLUB_IDS,
    ): Result<List<ScheduledProGame>> = runCatching {
        val url = "$BASE_URL/schedule?sportIds=1,11,12,13,14&date=$dateIso&hydrate=team,probablePitcher,lineups,venue,linescore,broadcasts,decisions,weather"
        val json = getJson(url)
        val datesArr = json.optJSONArray("dates") ?: JSONArray()
        val gamesList = mutableListOf<ScheduledProGame>()
        val timeFmt = DateTimeFormatter.ofPattern("h:mm a").withZone(ZoneId.systemDefault())

        for (d in 0 until datesArr.length()) {
            val dateObj = datesArr.optJSONObject(d) ?: continue
            val gArr = dateObj.optJSONArray("games") ?: continue
            for (gIdx in 0 until gArr.length()) {
                val g = gArr.optJSONObject(gIdx) ?: continue
                val gamePk = g.optLong("gamePk", 0L)
                val gameType = g.optString("gameType", "R")
                val schedInn = g.optInt("scheduledInnings", 9).coerceAtLeast(7)
                val statusObj = g.optJSONObject("status")
                val statusTxt = statusObj?.optString("detailedState", "Scheduled") ?: "Scheduled"
                val abstractSt = statusObj?.optString("abstractGameState", "Preview") ?: "Preview"
                val venue = g.optJSONObject("venue")?.optString("name", "") ?: ""
                val startLocal = runCatching {
                    val rawIso = g.optString("gameDate", "")
                    if (rawIso.isNotBlank()) timeFmt.format(Instant.parse(rawIso)) else ""
                }.getOrDefault("")

                val teamsObj = g.optJSONObject("teams") ?: continue
                val awaySide = teamsObj.optJSONObject("away") ?: continue
                val homeSide = teamsObj.optJSONObject("home") ?: continue
                val awayTeam = awaySide.optJSONObject("team") ?: continue
                val homeTeam = homeSide.optJSONObject("team") ?: continue

                val sportId = awayTeam.optJSONObject("sport")?.optInt("id", 1)
                    ?: homeTeam.optJSONObject("sport")?.optInt("id", 1)
                    ?: 1
                val levelCode = LEVEL_BY_SPORT_ID[sportId] ?: "MLB"

                val awayId = awayTeam.optInt("id", 0)
                val homeId = homeTeam.optInt("id", 0)
                if (awayId <= 0 || homeId <= 0) continue

                val awayParent = if (sportId == 1) awayId else awayTeam.optInt("parentOrgId", awayId)
                val homeParent = if (sportId == 1) homeId else homeTeam.optInt("parentOrgId", homeId)
                val awayCol = COLOR_BY_MLB_ID[awayParent] ?: "#1E3A8A"
                val homeCol = COLOR_BY_MLB_ID[homeParent] ?: "#183829"

                val awayRecObj = awaySide.optJSONObject("leagueRecord")
                val homeRecObj = homeSide.optJSONObject("leagueRecord")
                val awayRec = awayRecObj?.let { "${it.optInt("wins", 0)}-${it.optInt("losses", 0)}" }.orEmpty()
                val homeRec = homeRecObj?.let { "${it.optInt("wins", 0)}-${it.optInt("losses", 0)}" }.orEmpty()

                val linescore = g.optJSONObject("linescore")
                val lsTeams = linescore?.optJSONObject("teams")
                val lsAway = lsTeams?.optJSONObject("away")
                val lsHome = lsTeams?.optJSONObject("home")
                val awayScore = lsAway?.optInt("runs", awaySide.optInt("score", 0)) ?: awaySide.optInt("score", 0)
                val homeScore = lsHome?.optInt("runs", homeSide.optInt("score", 0)) ?: homeSide.optInt("score", 0)
                val awayHits = lsAway?.optInt("hits", 0) ?: 0
                val homeHits = lsHome?.optInt("hits", 0) ?: 0
                val awayErr = lsAway?.optInt("errors", 0) ?: 0
                val homeErr = lsHome?.optInt("errors", 0) ?: 0
                val curInn = linescore?.optInt("currentInning", 0) ?: 0
                val rawState = linescore?.optString("inningState", "").orEmpty() // "Top", "Middle", "Bottom", "End"
                val halfShort = when (rawState) {
                    "Top" -> "Top"
                    "Bottom" -> "Bot"
                    "Middle" -> "Mid"
                    "End" -> "End"
                    else -> if (linescore?.optBoolean("isTopInning", true) == true) "Top" else "Bot"
                }
                val offenseLs = linescore?.optJSONObject("offense")

                val bArr = g.optJSONArray("broadcasts")
                var tvName = ""
                if (bArr != null) {
                    for (bIdx in 0 until bArr.length()) {
                        val b = bArr.optJSONObject(bIdx) ?: continue
                        if (b.optString("type").equals("TV", ignoreCase = true)) {
                            tvName = b.optString("callSign").ifBlank { b.optString("name") }
                            if (tvName.isNotBlank()) break
                        }
                    }
                }

                val decObj = g.optJSONObject("decisions")
                val decLine = buildList {
                    decObj?.optJSONObject("winner")?.optString("fullName")?.takeIf { it.isNotBlank() }?.let {
                        add("W: ${it.substringAfterLast(' ')}")
                    }
                    decObj?.optJSONObject("loser")?.optString("fullName")?.takeIf { it.isNotBlank() }?.let {
                        add("L: ${it.substringAfterLast(' ')}")
                    }
                    decObj?.optJSONObject("save")?.optString("fullName")?.takeIf { it.isNotBlank() }?.let {
                        add("SV: ${it.substringAfterLast(' ')}")
                    }
                }.joinToString(" • ")

                val awayProb = awaySide.optJSONObject("probablePitcher")
                val homeProb = homeSide.optJSONObject("probablePitcher")

                val lineupsObj = g.optJSONObject("lineups")
                val awayPosted = parsePostedLineup(lineupsObj?.optJSONArray("awayPlayers"))
                val homePosted = parsePostedLineup(lineupsObj?.optJSONArray("homePlayers"))

                val weatherObj = g.optJSONObject("weather")
                val wTemp = weatherObj?.optString("temp", "").orEmpty().trim()
                val wCond = weatherObj?.optString("condition", "").orEmpty().trim()
                val wWind = weatherObj?.optString("wind", "").orEmpty().trim()

                gamesList.add(
                    ScheduledProGame(
                        gamePk = gamePk,
                        dateIso = dateIso,
                        sportId = sportId,
                        levelCode = levelCode,
                        gameType = gameType,
                        scheduledInnings = schedInn,
                        statusText = statusTxt,
                        venueName = venue,
                        awayMlbId = awayId,
                        awayName = awayTeam.optString("name", "Visitor"),
                        awayAbbr = awayTeam.optString("abbreviation", awayTeam.optString("name", "VIS").take(3).uppercase()),
                        awayProbablePitcherMlbId = awayProb?.optInt("id", 0) ?: 0,
                        awayProbablePitcherName = awayProb?.optString("fullName", "") ?: "",
                        awayPostedLineup = awayPosted,
                        homeMlbId = homeId,
                        homeName = homeTeam.optString("name", "Home"),
                        homeAbbr = homeTeam.optString("abbreviation", homeTeam.optString("name", "HOM").take(3).uppercase()),
                        homeProbablePitcherMlbId = homeProb?.optInt("id", 0) ?: 0,
                        homeProbablePitcherName = homeProb?.optString("fullName", "") ?: "",
                        homePostedLineup = homePosted,
                        abstractState = abstractSt,
                        startTimeLocal = startLocal,
                        awayScore = awayScore,
                        homeScore = homeScore,
                        awayHits = awayHits,
                        homeHits = homeHits,
                        awayErrors = awayErr,
                        homeErrors = homeErr,
                        awayRecord = awayRec,
                        homeRecord = homeRec,
                        awayColorHex = awayCol,
                        homeColorHex = homeCol,
                        currentInning = curInn,
                        inningHalf = halfShort,
                        balls = linescore?.optInt("balls", 0) ?: 0,
                        strikes = linescore?.optInt("strikes", 0) ?: 0,
                        outs = linescore?.optInt("outs", 0) ?: 0,
                        onFirst = offenseLs?.has("first") == true,
                        onSecond = offenseLs?.has("second") == true,
                        onThird = offenseLs?.has("third") == true,
                        tvBroadcast = tvName,
                        decisionSummary = decLine,
                        weatherTempF = wTemp,
                        weatherCondition = wCond,
                        weatherWind = wWind,
                    )
                )
            }
        }

        // Prioritize Starred Favorite clubs first, then MLB before MiLB
        gamesList.sortedWith(
            compareBy<ScheduledProGame> {
                if (it.awayMlbId in favoriteIds || it.homeMlbId in favoriteIds) 0 else 1
            }.thenBy {
                when (it.levelCode) {
                    "MLB" -> 0
                    "AAA" -> 1
                    "AA" -> 2
                    "A+" -> 3
                    else -> 4
                }
            }.thenBy { it.awayName }
        )
    }

    private fun parsePostedLineup(arr: JSONArray?): List<ScheduledProLineupEntry> {
        if (arr == null) return emptyList()
        val list = mutableListOf<ScheduledProLineupEntry>()
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            val pid = p.optInt("id", 0)
            if (pid <= 0) continue
            val name = p.optString("fullName", "Player")
            val num = p.optString("primaryNumber", "")
            val pos = p.optJSONObject("primaryPosition")?.optString("abbreviation", "DH") ?: "DH"
            list.add(
                ScheduledProLineupEntry(
                    mlbPersonId = pid,
                    fullName = name,
                    jerseyNumber = num,
                    posCode = normalizePosCode(pos),
                )
            )
        }
        return list
    }

    private fun normalizePosCode(rawPos: String): String = when (rawPos) {
        "RHS", "LHS", "RHR", "LHR", "SP", "RP", "CP", "P" -> "P"
        "TWP" -> "DH"
        "OF" -> "CF"
        "IF" -> "2B"
        "UTL" -> "LF"
        else -> rawPos
    }

    /**
     * Live MLB & MiLB Play-by-Play "Catch-Up" Feed Sync:
     * Pulls `api/v1.1/game/{gamePk}/feed/live` and converts every completed official plate appearance
     * (including pitch counts, pitch types, MPH velocity, and Statcast spray coordinates!) into
     * native Diamond Scorekeeper [com.chadgeist.diamondscorekeeper.domain.GameEvent]s.
     */
    fun fetchLivePlayByPlayEvents(
        gamePk: Long,
        templateGame: com.chadgeist.diamondscorekeeper.domain.GameModel,
    ): Result<List<com.chadgeist.diamondscorekeeper.domain.GameEvent>> = runCatching {
        require(gamePk > 0L) { "This game is not linked to a live MLB/MiLB gamePk." }
        val json = getJson("https://statsapi.mlb.com/api/v1.1/game/$gamePk/feed/live")
        val allPlays = json.optJSONObject("liveData")
            ?.optJSONObject("plays")
            ?.optJSONArray("allPlays")
            ?: JSONArray()

        val builtEvents = mutableListOf<com.chadgeist.diamondscorekeeper.domain.GameEvent>()
        var runningGame = templateGame.copy(events = emptyList(), redoStack = emptyList())

        for (i in 0 until allPlays.length()) {
            val play = allPlays.optJSONObject(i) ?: continue
            val about = play.optJSONObject("about") ?: continue
            if (!about.optBoolean("isComplete", false)) continue

            val resultObj = play.optJSONObject("result") ?: continue
            val eventType = resultObj.optString("eventType", "")
            if (eventType.isBlank()) continue

            val st = com.chadgeist.diamondscorekeeper.domain.ScoreEngine.deriveGameState(runningGame)
            val isTop = about.optBoolean("isTopInning", true)
            val targetHalf = if (isTop) "top" else "bottom"
            val targetInning = about.optInt("inning", st.inning).coerceAtLeast(1)

            // Sync inning/half alignment if an unusual pickoff/interference ended a half early
            var safety = 0
            while ((com.chadgeist.diamondscorekeeper.domain.ScoreEngine.deriveGameState(runningGame).let { it.inning < targetInning || (it.inning == targetInning && it.half != targetHalf) }) && safety < 6) {
                val endHalf = com.chadgeist.diamondscorekeeper.domain.GameEvent(type = "END_HALF")
                builtEvents.add(endHalf)
                runningGame = runningGame.copy(events = builtEvents.toList())
                safety++
            }

            val curSt = com.chadgeist.diamondscorekeeper.domain.ScoreEngine.deriveGameState(runningGame)

            // Check if defense changed pitchers in the live MLB feed
            val matchup = play.optJSONObject("matchup")
            val pitcherObj = matchup?.optJSONObject("pitcher")
            val mlbPitcherId = pitcherObj?.optInt("id", 0) ?: 0
            if (mlbPitcherId > 0) {
                val expectedPid = "mlb_pl_$mlbPitcherId"
                if (curSt.defense.defense["P"] != expectedPid && curSt.defense.roster.any { it.playerId == expectedPid }) {
                    val nextDef = curSt.defense.defense.toMutableMap().apply { put("P", expectedPid) }
                    val pName = pitcherObj?.optString("fullName", "Reliever") ?: "Reliever"
                    val subEv = com.chadgeist.diamondscorekeeper.domain.GameEvent(
                        type = "DEF_SUB",
                        side = curSt.defenseKey,
                        defenseMap = nextDef,
                        note = "MLB Live Feed: $pName",
                    )
                    builtEvents.add(subEv)
                    runningGame = runningGame.copy(events = builtEvents.toList())
                }
            }

            val mappedCode = when (eventType) {
                "single" -> "1B"
                "double" -> "2B"
                "triple" -> "3B"
                "home_run" -> "HR"
                "walk" -> "BB"
                "intent_walk" -> "IBB"
                "hit_by_pitch" -> "HBP"
                "catcher_interf" -> "CI"
                "strikeout", "strikeout_double_play" -> "K"
                "grounded_into_double_play", "double_play", "triple_play" -> "DP"
                "sac_fly", "sac_fly_double_play" -> "SF"
                "sac_bunt", "sac_bunt_double_play" -> "SAC"
                "field_error" -> "ROE"
                "fielders_choice", "fielders_choice_out", "force_out" -> "FC"
                "field_out" -> {
                    val desc = resultObj.optString("description", "").lowercase()
                    when {
                        desc.contains("flies out") || desc.contains("fly") -> "FO"
                        desc.contains("lines out") || desc.contains("line") -> "LO"
                        desc.contains("pops out") || desc.contains("pop") -> "PO"
                        else -> "GO"
                    }
                }
                else -> continue
            }

            // Extract pitch count, last pitch type & velocity, and Statcast spray coordinates
            val playEvents = play.optJSONArray("playEvents") ?: JSONArray()
            var totalPitches = 0
            var totalStrikes = 0
            var lastPitchType = ""
            var lastMph = 0
            var sprayX: Float? = null
            var sprayY: Float? = null

            for (peIdx in 0 until playEvents.length()) {
                val pe = playEvents.optJSONObject(peIdx) ?: continue
                if (pe.optBoolean("isPitch", false)) {
                    totalPitches++
                    val isBall = pe.optJSONObject("details")?.optBoolean("isBall", false) ?: false
                    if (!isBall) totalStrikes++
                    val pt = pe.optJSONObject("details")?.optJSONObject("type")?.optString("code", "").orEmpty()
                    if (pt.isNotBlank()) lastPitchType = pt
                    val spd = pe.optJSONObject("pitchData")?.optDouble("startSpeed", 0.0) ?: 0.0
                    if (spd > 30.0) lastMph = spd.toInt()
                }
                val coords = pe.optJSONObject("hitData")?.optJSONObject("coordinates")
                if (coords != null && coords.has("coordX") && coords.has("coordY")) {
                    // MLB Gameday SVG grid is 250x250 with Home Plate near (125, 205)
                    val cx = coords.optDouble("coordX", 125.0).toFloat()
                    val cy = coords.optDouble("coordY", 125.0).toFloat()
                    sprayX = (cx / 250f).coerceIn(0.06f, 0.94f)
                    sprayY = (cy / 240f).coerceIn(0.06f, 0.90f)
                }
            }

            val latestSt = com.chadgeist.diamondscorekeeper.domain.ScoreEngine.deriveGameState(runningGame)
            val defaults = com.chadgeist.diamondscorekeeper.domain.ScoreEngine.getSmartRunnerDefaults(mappedCode, latestSt.bases, latestSt.outs)
            val zone = if (sprayX != null && sprayY != null) {
                com.chadgeist.diamondscorekeeper.domain.ScoreEngine.zoneFromSprayCoords(sprayX, sprayY)
            } else ""
            val notation = com.chadgeist.diamondscorekeeper.domain.Presets.NOTATION_PRESETS[mappedCode]?.firstOrNull() ?: mappedCode

            val playEv = com.chadgeist.diamondscorekeeper.domain.GameEvent(
                type = "PLAY",
                code = mappedCode,
                notation = notation,
                location = zone,
                fromQuickMode = true,
                pitchesAdded = totalPitches.coerceAtLeast(if (mappedCode == "IBB") 0 else 1),
                strikesAdded = totalStrikes.coerceAtMost(totalPitches),
                batterTo = defaults.batterTo,
                batterOut = defaults.batterOut,
                runnerMoves = defaults.moves,
                sprayX = sprayX,
                sprayY = sprayY,
                pitchType = lastPitchType,
                velocityMph = lastMph,
            )
            builtEvents.add(playEv)
            runningGame = runningGame.copy(events = builtEvents.toList())
        }

        builtEvents
    }

    // =========================================================================
    // v10.0.0 ESPN-KILLER PRO BASEBALL HUB ENDPOINTS
    // =========================================================================

    fun colorForTeamId(mlbId: Int, parentOrgId: Int = mlbId): String =
        COLOR_BY_MLB_ID[mlbId] ?: COLOR_BY_MLB_ID[parentOrgId] ?: "#183829"

    /**
     * Full ESPN/MLB Gameday Live Game Center Detail (Line Score + Live Statcast At-Bat + Box Score + Scoring Plays).
     */
    fun fetchProGameCenter(gamePk: Long): Result<ProGameCenterDetail> = runCatching {
        val json = getJson("https://statsapi.mlb.com/api/v1.1/game/$gamePk/feed/live")
        val gameData = json.optJSONObject("gameData") ?: JSONObject()
        val liveData = json.optJSONObject("liveData") ?: JSONObject()

        val statusObj = gameData.optJSONObject("status")
        val abstractSt = statusObj?.optString("abstractGameState", "Preview") ?: "Preview"
        val detailedSt = statusObj?.optString("detailedState", "Scheduled") ?: "Scheduled"
        val isLive = abstractSt.equals("Live", ignoreCase = true)
        val isFinal = abstractSt.equals("Final", ignoreCase = true)

        val teamsGd = gameData.optJSONObject("teams")
        val awayGd = teamsGd?.optJSONObject("away")
        val homeGd = teamsGd?.optJSONObject("home")
        val awayId = awayGd?.optInt("id", 0) ?: 0
        val homeId = homeGd?.optInt("id", 0) ?: 0
        val awayParent = awayGd?.optInt("parentOrgId", awayId)?.takeIf { it > 0 } ?: awayId
        val homeParent = homeGd?.optInt("parentOrgId", homeId)?.takeIf { it > 0 } ?: homeId
        val awayCol = colorForTeamId(awayId, awayParent)
        val homeCol = colorForTeamId(homeId, homeParent)

        val venue = gameData.optJSONObject("venue")?.optString("name", "").orEmpty()
        val wxObj = gameData.optJSONObject("weather")
        val weatherLine = buildList {
            wxObj?.optString("temp")?.takeIf { it.isNotBlank() }?.let { add("${it}°F") }
            wxObj?.optString("condition")?.takeIf { it.isNotBlank() }?.let { add(it) }
            wxObj?.optString("wind")?.takeIf { it.isNotBlank() }?.let { add("Wind $it") }
        }.joinToString(" • ")

        val linescore = liveData.optJSONObject("linescore")
        val lsTeams = linescore?.optJSONObject("teams")
        val lsAway = lsTeams?.optJSONObject("away")
        val lsHome = lsTeams?.optJSONObject("home")
        val innArr = linescore?.optJSONArray("innings") ?: JSONArray()
        val innings = (0 until innArr.length()).mapNotNull { idx ->
            val io = innArr.optJSONObject(idx) ?: return@mapNotNull null
            val num = io.optInt("num", idx + 1)
            val aR = if (io.optJSONObject("away")?.has("runs") == true) io.optJSONObject("away")!!.optInt("runs").toString() else "·"
            val hR = if (io.optJSONObject("home")?.has("runs") == true) io.optJSONObject("home")!!.optInt("runs").toString() else "·"
            ProInningScore(num, aR, hR)
        }

        val curInn = linescore?.optInt("currentInning", 0) ?: 0
        val innState = linescore?.optString("inningState", "").orEmpty()
        val statusLabel = when {
            isLive && curInn > 0 -> "$innState $curInn"
            else -> detailedSt
        }

        // Current Live At-Bat + Statcast pitch/hit telemetry
        val playsObj = liveData.optJSONObject("plays")
        val curPlay = playsObj?.optJSONObject("currentPlay")
        val liveMatchup = curPlay?.let { cp ->
            val m = cp.optJSONObject("matchup")
            val bat = m?.optJSONObject("batter")
            val pit = m?.optJSONObject("pitcher")
            val cnt = cp.optJSONObject("count")
            val offLs = linescore?.optJSONObject("offense")
            val peArr = cp.optJSONArray("playEvents") ?: JSONArray()

            val dots = mutableListOf<PaPitchDot>()
            var lastPitchTxt = ""
            var lastHitTxt = ""
            for (i in 0 until peArr.length()) {
                val pe = peArr.optJSONObject(i) ?: continue
                if (pe.optBoolean("isPitch", false)) {
                    val det = pe.optJSONObject("details")
                    val pData = pe.optJSONObject("pitchData")
                    val isBall = det?.optBoolean("isBall", false) ?: false
                    val desc = det?.optString("description", "").orEmpty()
                    val call = when {
                        isBall -> "BALL"
                        desc.contains("Foul", ignoreCase = true) -> "FOUL"
                        desc.contains("Swinging", ignoreCase = true) -> "SWINGING_STRIKE"
                        else -> "CALLED_STRIKE"
                    }
                    val typeDesc = det?.optJSONObject("type")?.optString("description", "").orEmpty()
                    val typeCode = det?.optJSONObject("type")?.optString("code", "").orEmpty()
                    val mph = pData?.optDouble("startSpeed", 0.0) ?: 0.0
                    val spin = pData?.optJSONObject("breaks")?.optInt("spinRate", 0) ?: 0
                    val zone = pData?.optInt("zone", 0) ?: 0
                    val mappedZone = when (zone) {
                        in 1..9 -> zone
                        11, 12 -> 10
                        13, 14 -> 11
                        else -> 0
                    }
                    dots.add(
                        PaPitchDot(
                            seqNum = dots.size + 1,
                            call = call,
                            zone = mappedZone,
                            pitchType = typeCode,
                            velocityMph = mph.roundToInt(),
                        )
                    )
                    if (mph > 0.0) {
                        lastPitchTxt = buildString {
                            append(String.format("%.1f mph %s", mph, typeDesc.ifBlank { typeCode }))
                            if (spin > 0) append(" • $spin RPM")
                            if (desc.isNotBlank()) append(" ($desc)")
                        }
                    }
                }
                val hData = pe.optJSONObject("hitData")
                if (hData != null && hData.has("launchSpeed")) {
                    val ev = hData.optDouble("launchSpeed", 0.0)
                    val la = hData.optDouble("launchAngle", 0.0)
                    val dist = hData.optDouble("totalDistance", 0.0)
                    if (ev > 0.0) {
                        lastHitTxt = buildString {
                            append(String.format("Statcast: %.1f mph EV • %.0f° LA", ev, la))
                            if (dist > 0.0) append(String.format(" • %.0f ft", dist))
                        }
                    }
                }
            }

            if (bat != null && pit != null) {
                ProLiveMatchup(
                    batterMlbId = bat.optInt("id", 0),
                    batterName = bat.optString("fullName", "Batter"),
                    batterNumber = "",
                    pitcherMlbId = pit.optInt("id", 0),
                    pitcherName = pit.optString("fullName", "Pitcher"),
                    pitcherNumber = "",
                    balls = cnt?.optInt("balls", linescore?.optInt("balls", 0) ?: 0) ?: 0,
                    strikes = cnt?.optInt("strikes", linescore?.optInt("strikes", 0) ?: 0) ?: 0,
                    outs = cnt?.optInt("outs", linescore?.optInt("outs", 0) ?: 0) ?: 0,
                    onFirst = offLs?.has("first") == true,
                    onSecond = offLs?.has("second") == true,
                    onThird = offLs?.has("third") == true,
                    lastPitchSummary = lastPitchTxt,
                    lastHitStatcast = lastHitTxt,
                    pitchDots = dots,
                )
            } else null
        }

        // Scoring Plays + Statcast EV/Distance
        val allPlays = playsObj?.optJSONArray("allPlays") ?: JSONArray()
        val scoringIdxArr = playsObj?.optJSONArray("scoringPlays") ?: JSONArray()
        val awayAbbr = awayGd?.optString("abbreviation", "AWY").orEmpty()
        val homeAbbr = homeGd?.optString("abbreviation", "HOM").orEmpty()
        val scoringPlays = mutableListOf<ProScoringPlayRow>()
        for (s in 0 until scoringIdxArr.length()) {
            val pIdx = scoringIdxArr.optInt(s, -1)
            val pl = allPlays.optJSONObject(pIdx) ?: continue
            val ab = pl.optJSONObject("about")
            val res = pl.optJSONObject("result")
            val bat = pl.optJSONObject("matchup")?.optJSONObject("batter")
            val halfArrow = if (ab?.optBoolean("isTopInning", true) == true) "▲ Top" else "▼ Bot"
            val innNum = ab?.optInt("inning", 1) ?: 1
            val aSc = res?.optInt("awayScore", 0) ?: 0
            val hSc = res?.optInt("homeScore", 0) ?: 0
            val evType = res?.optString("eventType", "").orEmpty()
            var statcastTag = ""
            val peArr = pl.optJSONArray("playEvents") ?: JSONArray()
            for (k in 0 until peArr.length()) {
                val hd = peArr.optJSONObject(k)?.optJSONObject("hitData") ?: continue
                val ev = hd.optDouble("launchSpeed", 0.0)
                val dist = hd.optDouble("totalDistance", 0.0)
                val la = hd.optDouble("launchAngle", 0.0)
                if (ev > 0.0) {
                    statcastTag = buildString {
                        append(String.format("%.1f mph EV", ev))
                        if (la != 0.0) append(String.format(" • %.0f° LA", la))
                        if (dist > 0.0) append(String.format(" • %.0f ft", dist))
                    }
                }
            }
            scoringPlays.add(
                ProScoringPlayRow(
                    inningLabel = "$halfArrow $innNum",
                    scoreAfter = "$awayAbbr $aSc, $homeAbbr $hSc",
                    batterMlbId = bat?.optInt("id", 0) ?: 0,
                    batterName = bat?.optString("fullName", "").orEmpty(),
                    description = res?.optString("description", "").orEmpty(),
                    statcastTag = statcastTag,
                    isHomeRun = evType == "home_run",
                )
            )
        }

        // Boxscore Batters & Pitchers
        val boxObj = liveData.optJSONObject("boxscore")
        val boxTeams = boxObj?.optJSONObject("teams")
        val (awayBatters, awayPitchers) = parseBoxSide(boxTeams?.optJSONObject("away"))
        val (homeBatters, homePitchers) = parseBoxSide(boxTeams?.optJSONObject("home"))
        val highlights = fetchProGameHighlights(gamePk)
        val gameHeatmap = buildGameSavantZoneHeatmap(allPlays)
        val umpireReport = buildPlateUmpireAccuracyReport(boxObj?.optJSONArray("officials"), allPlays)
        val (statcastBalls, statcastArsenals) = parseStatcastPhysicsFromAllPlays(allPlays, awayAbbr, homeAbbr)

        val offLsNow = linescore?.optJSONObject("offense")
        val awayRunsVal = lsAway?.optInt("runs", 0) ?: 0
        val homeRunsVal = lsHome?.optInt("runs", 0) ?: 0
        val schedInnVal = linescore?.optInt("scheduledInnings", 9)?.coerceAtLeast(7) ?: 9
        val halfShortNow = when (innState) {
            "Top" -> "Top"
            "Bottom" -> "Bot"
            "Middle" -> "Mid"
            "End" -> "End"
            else -> if (linescore?.optBoolean("isTopInning", true) == true) "Top" else "Bot"
        }
        val synthGameForWp = ScheduledProGame(
            gamePk = gamePk,
            dateIso = "",
            sportId = awayGd?.optJSONObject("sport")?.optInt("id", 1) ?: 1,
            levelCode = LEVEL_BY_SPORT_ID[awayGd?.optJSONObject("sport")?.optInt("id", 1) ?: 1] ?: "MLB",
            gameType = gameData.optJSONObject("game")?.optString("type", "R") ?: "R",
            scheduledInnings = schedInnVal,
            statusText = detailedSt,
            venueName = venue,
            awayMlbId = awayId,
            awayName = awayGd?.optString("name", "Visitor").orEmpty(),
            awayAbbr = awayAbbr,
            awayProbablePitcherMlbId = 0,
            awayProbablePitcherName = "",
            awayPostedLineup = emptyList(),
            homeMlbId = homeId,
            homeName = homeGd?.optString("name", "Home").orEmpty(),
            homeAbbr = homeAbbr,
            homeProbablePitcherMlbId = 0,
            homeProbablePitcherName = "",
            homePostedLineup = emptyList(),
            abstractState = abstractSt,
            awayScore = awayRunsVal,
            homeScore = homeRunsVal,
            awayColorHex = awayCol,
            homeColorHex = homeCol,
            currentInning = curInn,
            inningHalf = halfShortNow,
            balls = liveMatchup?.balls ?: (linescore?.optInt("balls", 0) ?: 0),
            strikes = liveMatchup?.strikes ?: (linescore?.optInt("strikes", 0) ?: 0),
            outs = liveMatchup?.outs ?: (linescore?.optInt("outs", 0) ?: 0),
            onFirst = offLsNow?.has("first") == true,
            onSecond = offLsNow?.has("second") == true,
            onThird = offLsNow?.has("third") == true,
        )
        val winProbSnap = computeProGameWinProbAndLeverage(synthGameForWp)

        val officialDateIso = gameData.optJSONObject("datetime")?.optString("officialDate", "").orEmpty()

        ProGameCenterDetail(
            gamePk = gamePk,
            statusLabel = statusLabel,
            isLive = isLive,
            isFinal = isFinal,
            venue = venue,
            weatherLine = weatherLine,
            awayMlbId = awayId,
            awayName = awayGd?.optString("name", "Visitor").orEmpty(),
            awayAbbr = awayAbbr,
            awayColorHex = awayCol,
            awayRuns = awayRunsVal,
            awayHits = lsAway?.optInt("hits", 0) ?: 0,
            awayErrors = lsAway?.optInt("errors", 0) ?: 0,
            homeMlbId = homeId,
            homeName = homeGd?.optString("name", "Home").orEmpty(),
            homeAbbr = homeAbbr,
            homeColorHex = homeCol,
            homeRuns = homeRunsVal,
            homeHits = lsHome?.optInt("hits", 0) ?: 0,
            homeErrors = lsHome?.optInt("errors", 0) ?: 0,
            innings = innings,
            liveMatchup = liveMatchup,
            scoringPlays = scoringPlays.asReversed(),
            awayBatters = awayBatters,
            homeBatters = homeBatters,
            awayPitchers = awayPitchers,
            homePitchers = homePitchers,
            highlights = highlights,
            gameZoneHeatmap = gameHeatmap,
            umpireReport = umpireReport,
            statcastBattedBalls = statcastBalls,
            statcastPitchArsenals = statcastArsenals,
            winProbSnapshot = winProbSnap,
            dateIso = officialDateIso,
        )
    }

    /**
     * v12.0.0: Audits 100% real Statcast Hawk-Eye called pitches (`Called Strike` vs `Ball`)
     * against the official 1..9 rulebook strike zone. Returns `null` if no Statcast zone tracking exists.
     */
    private fun buildPlateUmpireAccuracyReport(
        officialsArr: JSONArray?,
        allPlays: JSONArray,
    ): ProUmpireAccuracyReport? {
        var plateUmp = "Home Plate Umpire"
        if (officialsArr != null) {
            for (i in 0 until officialsArr.length()) {
                val off = officialsArr.optJSONObject(i) ?: continue
                if (off.optString("officialType").equals("Home Plate", ignoreCase = true)) {
                    val nm = off.optJSONObject("official")?.optString("fullName", "").orEmpty()
                    if (nm.isNotBlank()) plateUmp = nm
                    break
                }
            }
        }

        var totalCalled = 0
        var correct = 0
        var outsideCalledStrikes = 0
        var insideCalledBalls = 0
        val missedExamples = mutableListOf<String>()

        for (pIdx in 0 until allPlays.length()) {
            val pl = allPlays.optJSONObject(pIdx) ?: continue
            val ab = pl.optJSONObject("about")
            val inn = ab?.optInt("inning", 1) ?: 1
            val halfLbl = if (ab?.optBoolean("isTopInning", true) == true) "▲T$inn" else "▼B$inn"
            val batterName = pl.optJSONObject("matchup")?.optJSONObject("batter")?.optString("fullName", "").orEmpty()
            val peArr = pl.optJSONArray("playEvents") ?: continue

            for (k in 0 until peArr.length()) {
                val pe = peArr.optJSONObject(k) ?: continue
                if (!pe.optBoolean("isPitch", false)) continue
                val det = pe.optJSONObject("details") ?: continue
                val callCode = det.optString("code", "")
                val desc = det.optString("description", "")
                val isCalledStrike = callCode == "C" || desc.equals("Called Strike", ignoreCase = true)
                val isCalledBall = det.optBoolean("isBall", false) && !desc.contains("Intent", ignoreCase = true) && !desc.contains("Hit By", ignoreCase = true)
                if (!isCalledStrike && !isCalledBall) continue

                val pData = pe.optJSONObject("pitchData") ?: continue
                val zone = pData.optInt("zone", 0)
                if (zone !in 1..14 || zone == 10) continue

                val trueStrike = zone in 1..9
                totalCalled++
                if (isCalledStrike && trueStrike) {
                    correct++
                } else if (isCalledBall && !trueStrike) {
                    correct++
                } else if (isCalledStrike && !trueStrike) {
                    outsideCalledStrikes++
                    val mph = pData.optDouble("startSpeed", 0.0)
                    val pType = det.optJSONObject("type")?.optString("description", "Pitch").orEmpty()
                    val mphTag = if (mph > 0) String.format("%.1f mph ", mph) else ""
                    missedExamples.add("$halfLbl ($batterName): $mphTag$pType called STRIKE outside zone (Z$zone)")
                } else if (isCalledBall && trueStrike) {
                    insideCalledBalls++
                    val mph = pData.optDouble("startSpeed", 0.0)
                    val pType = det.optJSONObject("type")?.optString("description", "Pitch").orEmpty()
                    val mphTag = if (mph > 0) String.format("%.1f mph ", mph) else ""
                    missedExamples.add("$halfLbl ($batterName): $mphTag$pType called BALL inside zone (Z$zone)")
                }
            }
        }

        if (totalCalled == 0) return null
        val pct = String.format("%.1f%%", (correct.toDouble() * 100.0) / totalCalled.toDouble())
        return ProUmpireAccuracyReport(
            plateUmpireName = plateUmp,
            totalCalledPitches = totalCalled,
            correctCalls = correct,
            accuracyPctText = pct,
            outsideCalledStrikes = outsideCalledStrikes,
            insideCalledBalls = insideCalledBalls,
            missedExamples = missedExamples.takeLast(5).asReversed(),
        )
    }

    private fun parseBoxSide(sideObj: JSONObject?): Pair<List<ProBoxBatterRow>, List<ProBoxPitcherRow>> {
        if (sideObj == null) return emptyList<ProBoxBatterRow>() to emptyList()
        val playersObj = sideObj.optJSONObject("players") ?: JSONObject()

        val batters = mutableListOf<ProBoxBatterRow>()
        val batIds = sideObj.optJSONArray("batters") ?: JSONArray()
        for (i in 0 until batIds.length()) {
            val pid = batIds.optInt(i, 0)
            val pObj = playersObj.optJSONObject("ID$pid") ?: continue
            val batStats = pObj.optJSONObject("stats")?.optJSONObject("batting") ?: continue
            val seasonBat = pObj.optJSONObject("seasonStats")?.optJSONObject("batting")
            val hasPa = batStats.optInt("plateAppearances", 0) > 0 || batStats.optInt("atBats", 0) > 0 || pObj.optInt("battingOrder", 0) > 0
            if (!hasPa) continue
            batters.add(
                ProBoxBatterRow(
                    mlbPersonId = pid,
                    name = pObj.optJSONObject("person")?.optString("fullName", "Batter").orEmpty(),
                    jerseyNumber = pObj.optString("jerseyNumber", ""),
                    pos = pObj.optJSONObject("position")?.optString("abbreviation", "").orEmpty(),
                    ab = batStats.optInt("atBats", 0),
                    r = batStats.optInt("runs", 0),
                    h = batStats.optInt("hits", 0),
                    rbi = batStats.optInt("rbi", 0),
                    bb = batStats.optInt("baseOnBalls", 0),
                    so = batStats.optInt("strikeOuts", 0),
                    avg = seasonBat?.optString("avg", ".000") ?: ".000",
                    ops = seasonBat?.optString("ops", ".000") ?: ".000",
                )
            )
        }

        val pitchers = mutableListOf<ProBoxPitcherRow>()
        val pitIds = sideObj.optJSONArray("pitchers") ?: JSONArray()
        for (i in 0 until pitIds.length()) {
            val pid = pitIds.optInt(i, 0)
            val pObj = playersObj.optJSONObject("ID$pid") ?: continue
            val pitStats = pObj.optJSONObject("stats")?.optJSONObject("pitching") ?: continue
            val seasonPit = pObj.optJSONObject("seasonStats")?.optJSONObject("pitching")
            pitchers.add(
                ProBoxPitcherRow(
                    mlbPersonId = pid,
                    name = pObj.optJSONObject("person")?.optString("fullName", "Pitcher").orEmpty(),
                    jerseyNumber = pObj.optString("jerseyNumber", ""),
                    note = pitStats.optString("note", ""),
                    ip = pitStats.optString("inningsPitched", "0.0"),
                    h = pitStats.optInt("hits", 0),
                    r = pitStats.optInt("runs", 0),
                    er = pitStats.optInt("earnedRuns", 0),
                    bb = pitStats.optInt("baseOnBalls", 0),
                    so = pitStats.optInt("strikeOuts", 0),
                    pitches = pitStats.optInt("numberOfPitches", 0),
                    strikes = pitStats.optInt("strikes", 0),
                    era = seasonPit?.optString("era", "0.00") ?: "0.00",
                )
            )
        }
        return batters to pitchers
    }

    /**
     * Pure deterministic Division Magic Number / Elimination Number calculator (100% real W-L math;
     * returns honest `"—"` when 0-0 pre-season).
     */
    fun computeMagicNumberLabel(
        totalSeasonGames: Int,
        teamWins: Int,
        teamLosses: Int,
        leaderWins: Int,
        secondPlaceLosses: Int,
        isFirstPlace: Boolean,
        apiMagicNumber: String = "",
        apiElimNumber: String = "",
        clinchedDivision: Boolean = false,
        clinchIndicator: String = "",
    ): String {
        if (teamWins == 0 && teamLosses == 0 && leaderWins == 0) return "—"
        if (clinchedDivision || clinchIndicator.lowercase() in setOf("y", "z")) return "CLINCHED"
        val cleanApiMagic = apiMagicNumber.trim()
        val cleanApiElim = apiElimNumber.trim()
        if (isFirstPlace) {
            if (cleanApiMagic.isNotEmpty() && cleanApiMagic != "-") {
                return if (cleanApiMagic == "0") "CLINCHED" else "M$cleanApiMagic"
            }
            val computed = totalSeasonGames + 1 - teamWins - secondPlaceLosses
            return when {
                computed <= 0 -> "CLINCHED"
                teamWins + teamLosses >= totalSeasonGames -> "—"
                else -> "M$computed"
            }
        } else {
            if (cleanApiElim.equals("E", ignoreCase = true)) return "ELIM"
            if (cleanApiElim.isNotEmpty() && cleanApiElim != "-") {
                val n = cleanApiElim.toIntOrNull()
                if (n != null) return if (n <= 0) "ELIM" else "E$n"
            }
            val elim = totalSeasonGames + 1 - leaderWins - teamLosses
            return when {
                elim <= 0 -> "ELIM"
                teamWins + teamLosses >= totalSeasonGames -> "—"
                else -> "E$elim"
            }
        }
    }

    fun parseStandingsRecordsJson(
        json: JSONObject,
        levelCode: String,
        seasonGamesCap: Int,
        yearSuffix: String = "",
        parentColorByClub: Map<Int, String> = emptyMap(),
    ): List<ProDivisionStandings> {
        val records = json.optJSONArray("records") ?: JSONArray()
        val divisions = mutableListOf<ProDivisionStandings>()

        val leagueInfoById = mapOf(
            103 to ("AL" to "American League"),
            104 to ("NL" to "National League"),
            117 to ("IL" to "International League (AAA)"),
            112 to ("PCL" to "Pacific Coast League (AAA)"),
            113 to ("EL" to "Eastern League (AA)"),
            111 to ("SL" to "Southern League (AA)"),
            109 to ("TL" to "Texas League (AA)"),
            116 to ("SAL" to "South Atlantic League (A+)"),
            118 to ("MWL" to "Midwest League (A+)"),
            126 to ("NWL" to "Northwest League (A+)"),
            123 to ("FSL" to "Florida State League (A)"),
            122 to ("CAR" to "Carolina League (A)"),
            110 to ("CAL" to "California League (A)"),
        )

        for (i in 0 until records.length()) {
            val rec = records.optJSONObject(i) ?: continue
            val lgId = rec.optJSONObject("league")?.optInt("id", 104) ?: 104
            val (lgCode, lgFull) = leagueInfoById[lgId]
                ?: ((rec.optJSONObject("league")?.optString("abbreviation", levelCode) ?: levelCode) to
                    (rec.optJSONObject("league")?.optString("name", levelCode) ?: levelCode))

            val divObj = rec.optJSONObject("division")
            val rawDivName = divObj?.optString("nameShort")?.takeIf { it.isNotBlank() }
                ?: divObj?.optString("name")?.takeIf { it.isNotBlank() }
                ?: lgFull
            val divName = if (yearSuffix.isNotBlank()) "$rawDivName ($yearSuffix)" else rawDivName

            val trArr = rec.optJSONArray("teamRecords") ?: JSONArray()
            if (trArr.length() == 0) continue

            val firstTr = trArr.optJSONObject(0)
            val leaderWins = firstTr?.optInt("wins", 0) ?: 0
            val secondTr = if (trArr.length() > 1) trArr.optJSONObject(1) else firstTr
            val secondLosses = secondTr?.optInt("losses", 0) ?: 0

            val rows = mutableListOf<ProStandingTeamRow>()
            for (tIdx in 0 until trArr.length()) {
                val tr = trArr.optJSONObject(tIdx) ?: continue
                val tm = tr.optJSONObject("team") ?: continue
                val mlbId = tm.optInt("id", 0)
                val parentId = tm.optInt("parentOrgId", mlbId).takeIf { it > 0 } ?: mlbId
                val hex = parentColorByClub[mlbId] ?: colorForTeamId(mlbId, parentId)

                val splitArr = tr.optJSONObject("records")?.optJSONArray("splitRecords") ?: JSONArray()
                var l10 = "—"
                for (s in 0 until splitArr.length()) {
                    val sp = splitArr.optJSONObject(s) ?: continue
                    if (sp.optString("type") == "lastTen") {
                        l10 = "${sp.optInt("wins", 0)}-${sp.optInt("losses", 0)}"
                        break
                    }
                }

                val wins = tr.optInt("wins", 0)
                val losses = tr.optInt("losses", 0)
                val clinchInd = tr.optString("clinchIndicator", "").trim()
                val divChamp = tr.optBoolean("divisionChamp", false)
                val clinched = tr.optBoolean("clinched", false)
                val clinchBadge = when (clinchInd.lowercase()) {
                    "z" -> "z-BEST"
                    "y" -> "y-DIV"
                    "w" -> "w-WC"
                    "x" -> "x-PO"
                    else -> if (divChamp) "DIV" else if (clinched) "PO" else ""
                }
                val magicLbl = computeMagicNumberLabel(
                    totalSeasonGames = seasonGamesCap,
                    teamWins = wins,
                    teamLosses = losses,
                    leaderWins = leaderWins,
                    secondPlaceLosses = secondLosses,
                    isFirstPlace = tIdx == 0,
                    apiMagicNumber = tr.optString("magicNumber", ""),
                    apiElimNumber = tr.optString("eliminationNumber", ""),
                    clinchedDivision = divChamp,
                    clinchIndicator = clinchInd,
                )
                val rawWcElim = tr.optString("wildCardEliminationNumber", "").trim()
                val wcElimLbl = when {
                    wins == 0 && losses == 0 -> "—"
                    clinchInd.lowercase() in setOf("w", "x", "y", "z") || clinched -> "IN"
                    rawWcElim.equals("E", ignoreCase = true) -> "ELIM"
                    rawWcElim.isNotEmpty() && rawWcElim != "-" -> "E$rawWcElim"
                    else -> "—"
                }

                rows.add(
                    ProStandingTeamRow(
                        mlbId = mlbId,
                        teamName = tm.optString("name", "Club"),
                        abbr = tm.optString("abbreviation", tm.optString("name", "CLB").take(3).uppercase()),
                        colorHex = hex,
                        wins = wins,
                        losses = losses,
                        pct = tr.optString("winningPercentage", ".000"),
                        gb = tr.optString("gamesBack", "-"),
                        wcGb = tr.optString("wildCardGamesBack", "-"),
                        streak = tr.optJSONObject("streak")?.optString("streakCode", "—") ?: "—",
                        last10 = l10,
                        runDiff = tr.optInt("runDifferential", 0),
                        magicNumber = magicLbl,
                        wcElimNumber = wcElimLbl,
                        clinchBadge = clinchBadge,
                    )
                )
            }
            if (rows.isNotEmpty()) {
                divisions.add(
                    ProDivisionStandings(
                        divisionName = divName,
                        leagueCode = lgCode,
                        teams = rows,
                        levelCode = levelCode,
                        leagueName = lgFull,
                    )
                )
            }
        }
        return divisions
    }

    /**
     * Live MLB Division & Wild Card Standings with Magic Numbers (auto-falls back to prior completed season in winter).
     */
    fun fetchMlbStandings(requestedYear: Int = LocalDate.now().year): Result<List<ProDivisionStandings>> = runCatching {
        var resolvedYear = requestedYear
        var json = getJson("$BASE_URL/standings?leagueId=103,104&season=$requestedYear&standingsTypes=regularSeason&hydrate=team,division,league")
        var records = json.optJSONArray("records") ?: JSONArray()
        if (records.length() == 0) {
            resolvedYear = requestedYear - 1
            json = getJson("$BASE_URL/standings?leagueId=103,104&season=$resolvedYear&standingsTypes=regularSeason&hydrate=team,division,league")
        }
        val suffix = if (resolvedYear != requestedYear) "$resolvedYear Final" else ""
        parseStandingsRecordsJson(
            json = json,
            levelCode = "MLB",
            seasonGamesCap = 162,
            yearSuffix = suffix,
        ).sortedWith(compareBy<ProDivisionStandings> { if (it.leagueCode == "NL") 0 else 1 }.thenBy { it.divisionName })
    }

    /**
     * v20.0.0 Wave 3: Live MiLB League & Division Standings (`AAA` International / PCL,
     * `AA` Eastern / Southern / Texas, `A+` South Atlantic / Midwest / Northwest / FSL / Carolina / Cal).
     */
    fun fetchMiLbStandings(
        levelCode: String, // "AAA" | "AA" | "A+"
        directory: List<MlbDirectoryClub> = emptyList(),
        requestedYear: Int = LocalDate.now().year,
    ): Result<List<ProDivisionStandings>> = runCatching {
        val (leagueIds, gamesCap) = when (levelCode) {
            "AAA" -> "117,112" to 150
            "AA" -> "113,111,109" to 138
            else -> "116,118,126,123,122,110" to 132
        }
        var resolvedYear = requestedYear
        var json = getJson("$BASE_URL/standings?leagueId=$leagueIds&season=$requestedYear&standingsTypes=regularSeason&hydrate=team,division,league")
        val records = json.optJSONArray("records") ?: JSONArray()
        if (records.length() == 0) {
            resolvedYear = requestedYear - 1
            json = getJson("$BASE_URL/standings?leagueId=$leagueIds&season=$resolvedYear&standingsTypes=regularSeason&hydrate=team,division,league")
        }
        val suffix = if (resolvedYear != requestedYear) "$resolvedYear Final" else ""
        val colorMap = directory.associate { it.mlbId to it.colorHex }
        parseStandingsRecordsJson(
            json = json,
            levelCode = levelCode,
            seasonGamesCap = gamesCap,
            yearSuffix = suffix,
            parentColorByClub = colorMap,
        ).sortedBy { it.divisionName }
    }

    /**
     * Photographic MLB League Stat Leaders (HR, AVG, OPS, RBI, SB, ERA, SO, SV).
     */
    fun fetchMlbStatLeaders(requestedYear: Int = LocalDate.now().year): Result<List<ProStatLeaderCategory>> = runCatching {
        val cats = "homeRuns,battingAverage,onBasePlusSlugging,runsBattedIn,stolenBases,earnedRunAverage,strikeouts,saves"
        var resolvedYear = requestedYear
        var json = getJson("$BASE_URL/stats/leaders?leaderCategories=$cats&season=$requestedYear&sportId=1&limit=8&hydrate=person,team")
        var lArr = json.optJSONArray("leagueLeaders") ?: JSONArray()
        val hasAnyLeaders = (0 until lArr.length()).any {
            (lArr.optJSONObject(it)?.optJSONArray("leaders")?.length() ?: 0) > 0
        }
        if (!hasAnyLeaders) {
            resolvedYear = requestedYear - 1
            json = getJson("$BASE_URL/stats/leaders?leaderCategories=$cats&season=$resolvedYear&sportId=1&limit=8&hydrate=person,team")
            lArr = json.optJSONArray("leagueLeaders") ?: JSONArray()
        }
        val yearSuffix = if (resolvedYear != requestedYear) " ($resolvedYear)" else ""

        val titleMap = mapOf(
            "homeRuns" to "Home Runs (HR)$yearSuffix",
            "battingAverage" to "Batting Avg (AVG)$yearSuffix",
            "onBasePlusSlugging" to "OPS$yearSuffix",
            "runsBattedIn" to "Runs Batted In (RBI)$yearSuffix",
            "stolenBases" to "Stolen Bases (SB)$yearSuffix",
            "earnedRunAverage" to "ERA$yearSuffix",
            "strikeouts" to "Pitching Strikeouts (K)$yearSuffix",
            "saves" to "Saves (SV)$yearSuffix",
        )

        val out = mutableListOf<ProStatLeaderCategory>()
        val seenCodes = mutableSetOf<String>()
        for (i in 0 until lArr.length()) {
            val catObj = lArr.optJSONObject(i) ?: continue
            val code = catObj.optString("leaderCategory", "")
            val statGroup = catObj.optString("statGroup", "")
            if (code == "strikeouts" && statGroup.equals("hitting", ignoreCase = true)) continue
            if (!seenCodes.add("$code-$statGroup")) continue

            val itemsArr = catObj.optJSONArray("leaders") ?: continue
            val entries = mutableListOf<ProStatLeaderEntry>()
            for (k in 0 until itemsArr.length()) {
                val row = itemsArr.optJSONObject(k) ?: continue
                val person = row.optJSONObject("person") ?: continue
                val tm = row.optJSONObject("team")
                val tmId = tm?.optInt("id", 0) ?: 0
                entries.add(
                    ProStatLeaderEntry(
                        rank = row.optInt("rank", k + 1),
                        mlbPersonId = person.optInt("id", 0),
                        playerName = person.optString("fullName", "Player"),
                        teamMlbId = tmId,
                        teamAbbr = tm?.optString("abbreviation", "").orEmpty(),
                        colorHex = colorForTeamId(tmId),
                        value = row.optString("value", "—"),
                    )
                )
            }
            if (entries.isNotEmpty()) {
                out.add(ProStatLeaderCategory(code, titleMap[code] ?: code.uppercase(), entries))
            }
        }
        out
    }

    /**
     * Deterministic MLB Offseason & Spring Training Countdown (100% calendar math, zero synthetic stats).
     */
    fun computeSpringTrainingCountdown(today: LocalDate = LocalDate.now()): MlbSpringCountdown {
        val m = today.monthValue
        val isOff = m == 11 || m == 12 || m == 1 || m == 2 || (m == 3 && today.dayOfMonth < 25)
        val targetYear = if (m >= 11) today.year + 1 else today.year
        val pcDate = LocalDate.of(targetYear, 2, 12)
        val springGamesDate = LocalDate.of(targetYear, 2, 20)
        val openingDay = LocalDate.of(targetYear, 3, 25)
        return MlbSpringCountdown(
            targetSeasonYear = targetYear,
            isOffseason = isOff,
            daysToPitchersAndCatchers = java.time.temporal.ChronoUnit.DAYS.between(today, pcDate).coerceAtLeast(0L),
            pitchersAndCatchersDate = pcDate.toString(),
            daysToSpringGames = java.time.temporal.ChronoUnit.DAYS.between(today, springGamesDate).coerceAtLeast(0L),
            springOpenerDate = springGamesDate.toString(),
            daysToOpeningDay = java.time.temporal.ChronoUnit.DAYS.between(today, openingDay).coerceAtLeast(0L),
            openingDayDate = openingDay.toString(),
        )
    }

    fun classifyHotStoveMove(typeDesc: String, description: String): String {
        val hay = "${typeDesc.lowercase()} ${description.lowercase()}"
        return when {
            hay.contains("trade") || hay.contains("traded") -> "TRADE"
            hay.contains("free agent") || hay.contains("signed") -> "SIGNING"
            hay.contains("claimed") || hay.contains("designated") || hay.contains("selected") ||
                hay.contains("waiver") || hay.contains("rule 5") || hay.contains("optioned") || hay.contains("recalled") -> "ROSTER_40"
            else -> "OTHER"
        }
    }

    /**
     * Live MLB & MiLB Roster Transactions & Offseason Hot-Stove Wire (Trades, Free-Agent Signings, 40-Man & Rule 5 Moves).
     */
    fun fetchRecentTransactions(daysBack: Int = 35): Result<List<ProTransactionItem>> = runCatching {
        val end = LocalDate.now()
        val start = end.minusDays(daysBack.toLong().coerceIn(7L, 60L))
        val json = getJson("$BASE_URL/transactions?startDate=$start&endDate=$end")
        val arr = json.optJSONArray("transactions") ?: JSONArray()
        val items = mutableListOf<ProTransactionItem>()

        for (i in arr.length() - 1 downTo 0) {
            val tr = arr.optJSONObject(i) ?: continue
            val desc = tr.optString("description", "").trim()
            if (desc.isBlank()) continue
            val toTeam = tr.optJSONObject("toTeam") ?: tr.optJSONObject("fromTeam")
            val tmId = toTeam?.optInt("id", 0) ?: 0
            val tmName = toTeam?.optString("name", "MLB").orEmpty()
            val person = tr.optJSONObject("person")
            val tDesc = tr.optString("typeDesc", "Roster Move")
            items.add(
                ProTransactionItem(
                    id = tr.optInt("id", i).toString(),
                    date = tr.optString("date", end.toString()).take(10),
                    teamMlbId = tmId,
                    teamName = tmName,
                    colorHex = colorForTeamId(tmId),
                    personMlbId = person?.optInt("id", 0) ?: 0,
                    personName = person?.optString("fullName", "").orEmpty(),
                    typeDesc = tDesc,
                    description = desc,
                    hotStoveCategory = classifyHotStoveMove(tDesc, desc),
                )
            )
            if (items.size >= 180) break
        }
        items
    }

    /**
     * Deep Live MLB/MiLB Player Season & Career Split Profile + Savant 9-Zone & Shadow Hot/Cold Heatmap.
     */
    fun fetchProPlayerProfile(mlbPersonId: Int): Result<ProPlayerProfileDetail> = runCatching {
        val url = "$BASE_URL/people/$mlbPersonId?hydrate=currentTeam,stats(group=%5Bhitting,pitching%5D,type=%5ByearByYear,career,hotColdZones%5D)"
        val json = getJson(url)
        val p = json.optJSONArray("people")?.optJSONObject(0)
            ?: throw IllegalStateException("Player not found")
        val tm = p.optJSONObject("currentTeam")
        val tmId = tm?.optInt("id", 0) ?: 0
        val parentId = tm?.optInt("parentOrgId", tmId)?.takeIf { it > 0 } ?: tmId
        val posAbbr = p.optJSONObject("primaryPosition")?.optString("abbreviation", "").orEmpty()

        var seasonHit = ""
        var careerHit = ""
        var seasonPit = ""
        var careerPit = ""
        val apiZoneMap = mutableMapOf<Int, Pair<Float, String>>()

        val statsArr = p.optJSONArray("stats") ?: JSONArray()
        for (i in 0 until statsArr.length()) {
            val st = statsArr.optJSONObject(i) ?: continue
            val grp = st.optJSONObject("group")?.optString("displayName", "").orEmpty()
            val typ = st.optJSONObject("type")?.optString("displayName", "").orEmpty()
            val splits = st.optJSONArray("splits") ?: continue
            if (splits.length() == 0) continue

            if (typ.contains("hotColdZones", ignoreCase = true)) {
                for (s in 0 until splits.length()) {
                    val spStat = splits.optJSONObject(s)?.optJSONObject("stat") ?: continue
                    val zArr = spStat.optJSONArray("zones") ?: continue
                    for (zIdx in 0 until zArr.length()) {
                        val zo = zArr.optJSONObject(zIdx) ?: continue
                        val zCode = zo.optString("zone", "").removePrefix("0").toIntOrNull() ?: continue
                        val rawVal = zo.optString("value", "").trim()
                        val num = rawVal.toDoubleOrNull() ?: ("0$rawVal").toDoubleOrNull() ?: continue
                        val heat = ((num - 0.160) / 0.240).toFloat().coerceIn(0.04f, 0.98f)
                        apiZoneMap[zCode] = heat to rawVal
                    }
                }
                continue
            }

            val lastSplit = splits.optJSONObject(splits.length() - 1) ?: continue
            val sObj = lastSplit.optJSONObject("stat") ?: continue
            val seasonLbl = lastSplit.optString("season", "")

            if (grp.equals("hitting", ignoreCase = true)) {
                val avgStr = sObj.optString("avg", ".000")
                val line = "$avgStr AVG • ${sObj.optString("ops", ".000")} OPS • ${sObj.optInt("homeRuns", 0)} HR • ${sObj.optInt("rbi", 0)} RBI • ${sObj.optInt("stolenBases", 0)} SB"
                if (typ.equals("yearByYear", ignoreCase = true)) seasonHit = "$seasonLbl: $line" else careerHit = "Career: $line"
            } else if (grp.equals("pitching", ignoreCase = true)) {
                val line = "${sObj.optInt("wins", 0)}-${sObj.optInt("losses", 0)} • ${sObj.optString("era", "0.00")} ERA • ${sObj.optString("inningsPitched", "0.0")} IP • ${sObj.optInt("strikeOuts", 0)} K • ${sObj.optString("whip", "0.00")} WHIP"
                if (typ.equals("yearByYear", ignoreCase = true)) seasonPit = "$seasonLbl: $line" else careerPit = "Career: $line"
            }
        }

        val heatmap = buildPlayerSavantHeatmap(apiZoneMap = apiZoneMap)

        ProPlayerProfileDetail(
            mlbPersonId = mlbPersonId,
            fullName = p.optString("fullName", "Player"),
            jerseyNumber = p.optString("primaryNumber", ""),
            pos = posAbbr,
            batsThrows = "B/T: ${p.optJSONObject("batSide")?.optString("code", "R")}/${p.optJSONObject("pitchHand")?.optString("code", "R")}",
            age = p.optInt("currentAge", 0),
            heightWeight = "${p.optString("height", "")} • ${p.optInt("weight", 0)} lbs",
            teamName = tm?.optString("name", "MLB Organization").orEmpty(),
            colorHex = colorForTeamId(tmId, parentId),
            draftOrDebut = p.optString("mlbDebutDate", "").takeIf { it.isNotBlank() }?.let { "MLB Debut: $it" } ?: "Prospect / MiLB",
            seasonHittingSummary = seasonHit,
            careerHittingSummary = careerHit,
            seasonPitchingSummary = seasonPit,
            careerPitchingSummary = careerPit,
            zoneHeatmap = heatmap,
        )
    }

    /**
     * v11.0.0: Ad-Free MLB HD Highlight Videos & Condensed Game Theater Feed.
     * Pulls official `.mp4` streams & 16:9 poster thumbnails from `/game/{gamePk}/content` with zero pre-roll ads.
     */
    fun fetchProGameHighlights(gamePk: Long): List<ProVideoHighlight> = runCatching {
        val json = getJson("$BASE_URL/game/$gamePk/content")
        val results = mutableListOf<ProVideoHighlight>()
        val seenUrls = mutableSetOf<String>()

        fun parseHighlightItems(itemsArr: JSONArray?, forceRecapFlag: Boolean = false) {
            if (itemsArr == null) return
            for (i in 0 until itemsArr.length()) {
                val item = itemsArr.optJSONObject(i) ?: continue
                val headline = item.optString("headline", item.optString("title", "")).trim()
                if (headline.isBlank()) continue
                val blurb = item.optString("blurb", item.optString("description", "")).trim()
                val duration = item.optString("duration", "").removePrefix("00:")

                val pbs = item.optJSONArray("playbacks") ?: continue
                var bestMp4 = ""
                var fallbackMp4 = ""
                for (k in 0 until pbs.length()) {
                    val pb = pbs.optJSONObject(k) ?: continue
                    val u = pb.optString("url", "").trim()
                    val nm = pb.optString("name", "")
                    if (u.endsWith(".mp4", ignoreCase = true) && u.startsWith("https://")) {
                        if (nm.contains("mp4Avc", ignoreCase = true) || nm.contains("1280X720", ignoreCase = true) || nm.contains("highBit", ignoreCase = true)) {
                            bestMp4 = u
                            break
                        } else if (fallbackMp4.isBlank()) {
                            fallbackMp4 = u
                        }
                    }
                }
                val mp4 = bestMp4.ifBlank { fallbackMp4 }
                if (mp4.isBlank() || !seenUrls.add(mp4)) continue

                var thumb = ""
                val cuts = item.optJSONObject("image")?.optJSONArray("cuts")
                if (cuts != null) {
                    for (c in 0 until cuts.length()) {
                        val co = cuts.optJSONObject(c) ?: continue
                        val src = co.optString("src", "").trim()
                        val w = co.optInt("width", 0)
                        if (src.startsWith("https://")) {
                            thumb = src
                            if (w in 480..1280) break
                        }
                    }
                }
                val isRecap = forceRecapFlag ||
                    headline.contains("Condensed", ignoreCase = true) ||
                    headline.contains("Recap", ignoreCase = true) ||
                    headline.contains("Highlights", ignoreCase = true)

                results.add(
                    ProVideoHighlight(
                        id = item.optString("id", "hl_$i"),
                        headline = headline,
                        blurb = blurb,
                        duration = duration,
                        mp4Url = mp4,
                        thumbnailUrl = thumb,
                        isCondensedOrRecap = isRecap,
                    )
                )
            }
        }

        // 1. Condensed Games & Extended Recaps first
        val epgAlt = json.optJSONObject("media")?.optJSONArray("epgAlternate")
        if (epgAlt != null) {
            for (e in 0 until epgAlt.length()) {
                val grp = epgAlt.optJSONObject(e) ?: continue
                parseHighlightItems(grp.optJSONArray("items"), forceRecapFlag = true)
            }
        }

        // 2. Individual In-Game Statcast Play Highlights
        val hlNode = json.optJSONObject("highlights")?.optJSONObject("highlights")
            ?: json.optJSONObject("highlights")?.optJSONObject("live")
        parseHighlightItems(hlNode?.optJSONArray("items"), forceRecapFlag = false)

        results.take(18)
    }.getOrDefault(emptyList())

    /**
     * v11.0.0: Builds a Savant 9-Zone + 4-Shadow Strike/Command Heatmap from live Statcast pitches in a game.
     */
    private fun buildGameSavantZoneHeatmap(allPlays: JSONArray): SavantZoneHeatmap? {
        val totalByZone = IntArray(15)
        val strikeOrDamageByZone = IntArray(15)
        var totalTracked = 0

        for (i in 0 until allPlays.length()) {
            val pl = allPlays.optJSONObject(i) ?: continue
            val peArr = pl.optJSONArray("playEvents") ?: continue
            for (k in 0 until peArr.length()) {
                val pe = peArr.optJSONObject(k) ?: continue
                if (!pe.optBoolean("isPitch", false)) continue
                val z = pe.optJSONObject("pitchData")?.optInt("zone", 0) ?: 0
                if (z !in 1..14 || z == 10) continue
                val det = pe.optJSONObject("details")
                val isStrike = det?.optBoolean("isStrike", false) == true || det?.optBoolean("isInPlay", false) == true
                totalByZone[z]++
                if (isStrike) strikeOrDamageByZone[z]++
                totalTracked++
            }
        }
        if (totalTracked < 6) return null

        val core = (1..9).map { z ->
            val tot = totalByZone[z]
            val rate = if (tot > 0) strikeOrDamageByZone[z].toFloat() / tot.toFloat() else 0.5f
            SavantZoneCell(
                zone = z,
                heat = rate.coerceIn(0.05f, 0.96f),
                valueLabel = if (tot > 0) "${(rate * 100).roundToInt()}%" else "—",
                sampleCount = tot,
            )
        }
        val shadow = listOf(11, 12, 13, 14).map { z ->
            val tot = totalByZone[z]
            val chaseRate = if (tot > 0) strikeOrDamageByZone[z].toFloat() / tot.toFloat() else 0.22f
            SavantZoneCell(
                zone = z,
                heat = (chaseRate * 1.35f).coerceIn(0.05f, 0.95f),
                valueLabel = if (tot > 0) "${(chaseRate * 100).roundToInt()}%" else "0%",
                sampleCount = tot,
            )
        }
        return SavantZoneHeatmap(
            title = "Statcast 9-Zone + Shadow Strike Map",
            subtitle = "$totalTracked tracked pitches • Core strike % & outer chase %",
            metricLabel = "STRIKE / CHASE %",
            coreZones = core,
            shadowZones = shadow,
        )
    }

    /**
     * Returns an official MLB Savant 9-Zone + Shadow Heatmap ONLY when the official MLB Stats API
     * returns real `hotColdZones` splits — zero synthetic or estimated numbers.
     */
    private fun buildPlayerSavantHeatmap(
        apiZoneMap: Map<Int, Pair<Float, String>>,
    ): SavantZoneHeatmap? {
        if (apiZoneMap.isEmpty()) return null
        val core = (1..9).map { z ->
            val pair = apiZoneMap[z]
            SavantZoneCell(z, pair?.first ?: 0.50f, pair?.second ?: "—", if (pair != null) 1 else 0)
        }
        val shadow = listOf(11, 12, 13, 14).map { z ->
            val pair = apiZoneMap[z]
            SavantZoneCell(z, pair?.first ?: 0.50f, pair?.second ?: "—", if (pair != null) 1 else 0)
        }
        return SavantZoneHeatmap(
            title = "Official MLB 9-Zone + Shadow Heatmap",
            subtitle = "100% official MLB Stats API hot/cold zone splits",
            metricLabel = "MLB ZONE",
            coreZones = core,
            shadowZones = shadow,
        )
    }

    /**
     * v11.0.0: MLB Organization Farm-System Radar (`AAA -> AA -> A+ -> A` Prospect Call-Up Watch).
     * Pulls hydrated active roster stats from top affiliates so fans see who is raking down on the farm.
     */
    fun fetchFarmSystemStandouts(affiliates: List<MlbDirectoryClub>): Result<List<ProFarmStandoutPlayer>> = runCatching {
        val targetClubs = affiliates
            .filter { it.levelCode in listOf("AAA", "AA", "A+", "A") }
            .sortedBy {
                when (it.levelCode) {
                    "AAA" -> 0
                    "AA" -> 1
                    "A+" -> 2
                    else -> 3
                }
            }
            .take(4)

        val standouts = mutableListOf<ProFarmStandoutPlayer>()
        val year = LocalDate.now().year

        for (club in targetClubs) {
            val rosterJson = runCatching {
                getJson("$BASE_URL/teams/${club.mlbId}/roster?rosterType=active&hydrate=person(stats(type=season,season=$year))")
            }.getOrNull() ?: continue

            var rosterArr = rosterJson.optJSONArray("roster") ?: JSONArray()
            val hasSeasonStats = (0 until rosterArr.length()).any { idx ->
                (rosterArr.optJSONObject(idx)?.optJSONObject("person")?.optJSONArray("stats")?.length() ?: 0) > 0
            }
            if (!hasSeasonStats) {
                val prevJson = runCatching {
                    getJson("$BASE_URL/teams/${club.mlbId}/roster?rosterType=active&hydrate=person(stats(type=season,season=${year - 1}))")
                }.getOrNull()
                if (prevJson != null) {
                    rosterArr = prevJson.optJSONArray("roster") ?: rosterArr
                }
            }

            val clubPlayers = mutableListOf<ProFarmStandoutPlayer>()
            for (i in 0 until rosterArr.length()) {
                val entry = rosterArr.optJSONObject(i) ?: continue
                val person = entry.optJSONObject("person") ?: continue
                val pid = person.optInt("id", 0)
                val fullName = person.optString("fullName", "Prospect")
                val pos = entry.optJSONObject("position")?.optString("abbreviation", "").orEmpty()
                val statsArr = person.optJSONArray("stats") ?: JSONArray()

                var statLine = ""
                var impact = 0.0
                for (s in 0 until statsArr.length()) {
                    val stObj = statsArr.optJSONObject(s) ?: continue
                    val grp = stObj.optJSONObject("group")?.optString("displayName", "").orEmpty()
                    val sp = stObj.optJSONArray("splits")?.optJSONObject(0)?.optJSONObject("stat") ?: continue
                    if (grp.equals("hitting", ignoreCase = true) && sp.optInt("atBats", 0) >= 20) {
                        val opsStr = sp.optString("ops", ".700")
                        val opsVal = opsStr.toDoubleOrNull() ?: ("0$opsStr").toDoubleOrNull() ?: 0.700
                        val hr = sp.optInt("homeRuns", 0)
                        val sb = sp.optInt("stolenBases", 0)
                        statLine = "${sp.optString("avg", ".000")} AVG • $opsStr OPS • $hr HR • $sb SB"
                        impact = opsVal * 100.0 + hr * 1.8 + sb * 0.7
                        break
                    } else if (grp.equals("pitching", ignoreCase = true)) {
                        val ipStr = sp.optString("inningsPitched", "0.0")
                        val ipVal = ipStr.toDoubleOrNull() ?: 0.0
                        if (ipVal >= 10.0) {
                            val eraStr = sp.optString("era", "3.90")
                            val eraVal = eraStr.toDoubleOrNull() ?: 4.50
                            val so = sp.optInt("strikeOuts", 0)
                            statLine = "$eraStr ERA • $so K • $ipStr IP • ${sp.optString("whip", "1.20")} WHIP"
                            impact = (105.0 - eraVal * 11.0).coerceAtLeast(35.0) + so * 0.45
                            break
                        }
                    }
                }
                if (statLine.isNotBlank()) {
                    clubPlayers.add(
                        ProFarmStandoutPlayer(
                            mlbPersonId = pid,
                            fullName = fullName,
                            pos = pos,
                            levelCode = club.levelCode,
                            affiliateName = club.name,
                            affiliateAbbr = club.abbreviation,
                            colorHex = club.colorHex,
                            statLine = statLine,
                            impactScore = impact,
                        )
                    )
                }
            }
            standouts.addAll(clubPlayers.sortedByDescending { it.impactScore }.take(3))
        }
        standouts.sortedByDescending { it.impactScore }.take(12)
    }

    private val LEVEL_ORDER = mapOf(
        "MLB" to 0,
        "AAA" to 1,
        "AA" to 2,
        "A+" to 3,
        "A" to 4,
    )

    /**
     * v16.1.0: Groups all 150 MLB & MiLB clubs into their 30 distinct MLB Parent Organizations
     * (`MLB -> AAA -> AA -> A+ -> A`), floating starred organizations (e.g. Phillies, Pirates) to the top.
     */
    fun groupDirectoryByOrganization(
        clubs: List<MlbDirectoryClub>,
        favoriteMlbIds: Set<Int>,
        fullDirectory: List<MlbDirectoryClub> = clubs,
    ): List<MlbDirectoryOrgSection> {
        if (clubs.isEmpty()) return emptyList()
        val parentLookup = fullDirectory
            .filter { it.levelCode == "MLB" }
            .associateBy { it.mlbId }

        val byOrg = clubs.groupBy { c ->
            if (c.levelCode == "MLB" || c.parentOrgId <= 0) c.mlbId else c.parentOrgId
        }

        return byOrg.entries.map { (orgId, orgClubs) ->
            val parent = parentLookup[orgId]
                ?: orgClubs.firstOrNull { it.levelCode == "MLB" }
                ?: orgClubs.first()
            val ordered = orgClubs.sortedWith(
                compareBy<MlbDirectoryClub> { LEVEL_ORDER[it.levelCode] ?: 9 }
                    .thenBy { it.name }
            )
            val orgName = if (parent.levelCode == "MLB") {
                parent.name
            } else {
                parent.parentOrgName.ifBlank { parent.name }
            }
            val starred = orgId in favoriteMlbIds || ordered.any { it.mlbId in favoriteMlbIds }
            MlbDirectoryOrgSection(
                parentOrgId = orgId,
                orgName = orgName,
                orgAbbr = parent.abbreviation.take(4),
                divisionName = parent.divisionName,
                colorHex = parent.colorHex,
                isStarred = starred,
                clubs = ordered,
            )
        }.sortedWith(
            compareByDescending<MlbDirectoryOrgSection> { it.isStarred }
                .thenBy { it.orgName }
        )
    }

    data class ProGameSectionGroup(
        val sectionKey: String,
        val title: String,
        val badge: String,
        val colorHex: String,
        val isStarredOrg: Boolean,
        val games: List<ScheduledProGame>,
    )

    /**
     * v16.1.0: Separates a live/scheduled MLB + MiLB slate into clean, dedicated sections so each
     * starred organization (e.g. Philadelphia Phillies Org, Pittsburgh Pirates Org) or all 30 MLB
     * organizations get their own uncluttered box instead of a 75-game flat wall.
     */
    fun groupScheduledGamesIntoSections(
        games: List<ScheduledProGame>,
        directory: List<MlbDirectoryClub>,
        favoriteMlbIds: Set<Int>,
        groupAllByOrg: Boolean = false,
    ): List<ProGameSectionGroup> {
        if (games.isEmpty()) return emptyList()
        val clubMap = directory.associateBy { it.mlbId }
        val mlbParents = directory.filter { it.levelCode == "MLB" }.associateBy { it.mlbId }

        fun parentOrgForClubId(mlbId: Int, fallbackName: String, fallbackAbbr: String, fallbackHex: String): MlbDirectoryClub {
            val club = clubMap[mlbId]
            if (club != null) {
                val pId = if (club.levelCode == "MLB" || club.parentOrgId <= 0) club.mlbId else club.parentOrgId
                mlbParents[pId]?.let { return it }
                return club
            }
            return MlbDirectoryClub(
                mlbId = mlbId,
                sportId = 1,
                levelCode = "MLB",
                name = fallbackName,
                abbreviation = fallbackAbbr,
                divisionName = "",
                parentOrgId = mlbId,
                parentOrgName = fallbackName,
                colorHex = fallbackHex,
            )
        }

        val starredOrgIds = favoriteMlbIds.map { favId ->
            val c = clubMap[favId]
            if (c != null && c.levelCode != "MLB" && c.parentOrgId > 0) c.parentOrgId else favId
        }.toSet()

        if (groupAllByOrg) {
            val buckets = linkedMapOf<Int, MutableList<ScheduledProGame>>()
            val meta = mutableMapOf<Int, MlbDirectoryClub>()
            games.forEach { g ->
                val awayOrg = parentOrgForClubId(g.awayMlbId, g.awayName, g.awayAbbr, g.awayColorHex)
                val homeOrg = parentOrgForClubId(g.homeMlbId, g.homeName, g.homeAbbr, g.homeColorHex)
                val chosenOrg = when {
                    homeOrg.mlbId in starredOrgIds -> homeOrg
                    awayOrg.mlbId in starredOrgIds -> awayOrg
                    else -> homeOrg
                }
                meta[chosenOrg.mlbId] = chosenOrg
                buckets.getOrPut(chosenOrg.mlbId) { mutableListOf() }.add(g)
            }
            return buckets.entries.map { (orgId, list) ->
                val org = meta[orgId]!!
                val isStar = orgId in starredOrgIds
                ProGameSectionGroup(
                    sectionKey = "org_$orgId",
                    title = "${if (isStar) "★ " else ""}${org.name} Organization",
                    badge = org.abbreviation,
                    colorHex = org.colorHex,
                    isStarredOrg = isStar,
                    games = list.sortedBy { LEVEL_ORDER[it.levelCode] ?: 9 },
                )
            }.sortedWith(
                compareByDescending<ProGameSectionGroup> { it.isStarredOrg }
                    .thenBy { it.title.removePrefix("★ ") }
            )
        }

        // Default clean mode:
        // 1) Each Starred Organization gets its OWN separate section at the top (e.g. Phillies Org, Pirates Org)
        // 2) Remaining unstarred games are separated cleanly by Level (MLB, Triple-A, Double-A, High-A / Single-A)
        val result = mutableListOf<ProGameSectionGroup>()
        val claimedGamePks = mutableSetOf<Long>()

        val starredOrgsOrdered = starredOrgIds
            .mapNotNull { mlbParents[it] ?: clubMap[it] }
            .distinctBy { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId }
            .sortedBy { it.name }

        starredOrgsOrdered.forEach { org ->
            val rootOrgId = if (org.levelCode == "MLB" || org.parentOrgId <= 0) org.mlbId else org.parentOrgId
            val orgGames = games.filter { g ->
                g.gamePk !in claimedGamePks && (
                    g.awayMlbId == rootOrgId || g.homeMlbId == rootOrgId ||
                        clubMap[g.awayMlbId]?.parentOrgId == rootOrgId ||
                        clubMap[g.homeMlbId]?.parentOrgId == rootOrgId ||
                        g.awayMlbId in favoriteMlbIds && parentOrgForClubId(g.awayMlbId, g.awayName, g.awayAbbr, g.awayColorHex).mlbId == rootOrgId ||
                        g.homeMlbId in favoriteMlbIds && parentOrgForClubId(g.homeMlbId, g.homeName, g.homeAbbr, g.homeColorHex).mlbId == rootOrgId
                    )
            }.sortedBy { LEVEL_ORDER[it.levelCode] ?: 9 }

            if (orgGames.isNotEmpty()) {
                orgGames.forEach { claimedGamePks.add(it.gamePk) }
                val cleanOrgName = if (org.levelCode == "MLB") org.name else org.parentOrgName.ifBlank { org.name }
                result.add(
                    ProGameSectionGroup(
                        sectionKey = "star_org_$rootOrgId",
                        title = "★ $cleanOrgName Organization",
                        badge = org.abbreviation,
                        colorHex = org.colorHex,
                        isStarredOrg = true,
                        games = orgGames,
                    )
                )
            }
        }

        val remaining = games.filterNot { it.gamePk in claimedGamePks }
        val levelSpecs = listOf(
            Triple("MLB", "Major League Baseball (MLB)", "#0D3B66"),
            Triple("AAA", "Triple-A Affiliates (AAA)", "#183829"),
            Triple("AA", "Double-A Affiliates (AA)", "#4A2C11"),
            Triple("A+", "High-A & Single-A Affiliates", "#374151"),
        )
        levelSpecs.forEach { (code, label, hex) ->
            val lvlGames = remaining.filter {
                if (code == "A+") it.levelCode == "A+" || it.levelCode == "A" else it.levelCode == code
            }
            if (lvlGames.isNotEmpty()) {
                result.add(
                    ProGameSectionGroup(
                        sectionKey = "lvl_$code",
                        title = label,
                        badge = code,
                        colorHex = hex,
                        isStarredOrg = false,
                        games = lvlGames,
                    )
                )
            }
        }
        return result
    }

    // =========================================================================
    // v20.0.0 WAVE 3: WIN-PROB & LEVERAGE INDEX, FULL STATCAST PHYSICS TABLE,
    // UNIFIED 5-LEVEL ORG LEADERS, 26/40-MAN & IL STATUS, AND PROBABLE PITCHERS
    // =========================================================================

    /**
     * Real-time situational Win-Probability & Leverage Index (`LI`) for Pro Hub games.
     * Never invents pre-game betting odds — returns `hasLiveWinProb = false` ("—") before first pitch!
     */
    fun computeProGameWinProbAndLeverage(game: ScheduledProGame): ProWinProbLeverageSnapshot {
        if (!game.isLive && !game.isFinal) {
            return ProWinProbLeverageSnapshot(
                hasLiveWinProb = false,
                awayWinProbPct = 50,
                homeWinProbPct = 50,
                leverageIndex = 0.0,
                isHighLeverage = false,
                leverageBadge = "",
                situationNote = "—",
            )
        }
        if (game.isFinal) {
            val homeWon = game.homeScore > game.awayScore
            val awayWon = game.awayScore > game.homeScore
            val awayPct = when {
                awayWon -> 100
                homeWon -> 0
                else -> 50
            }
            return ProWinProbLeverageSnapshot(
                hasLiveWinProb = true,
                awayWinProbPct = awayPct,
                homeWinProbPct = 100 - awayPct,
                leverageIndex = 0.0,
                isHighLeverage = false,
                leverageBadge = "",
                situationNote = "Final (${game.awayAbbr} ${game.awayScore}, ${game.homeAbbr} ${game.homeScore})",
            )
        }

        val regInn = game.scheduledInnings.coerceAtLeast(7)
        val curInn = game.currentInning.coerceAtLeast(1)
        val isBot = game.inningHalf.equals("Bot", ignoreCase = true) || game.inningHalf.equals("End", ignoreCase = true)
        val isMidOrEnd = game.inningHalf.equals("Mid", ignoreCase = true) || game.inningHalf.equals("End", ignoreCase = true)
        val halfKey = if (isBot) "bottom" else "top"
        val outsClamped = if (isMidOrEnd) 0 else game.outs.coerceIn(0, 2)

        val occStub = com.chadgeist.diamondscorekeeper.domain.BaseOccupant("r", 0, null, true)
        val baseMap = mapOf(
            1 to if (!isMidOrEnd && game.onFirst) occStub else null,
            2 to if (!isMidOrEnd && game.onSecond) occStub else null,
            3 to if (!isMidOrEnd && game.onThird) occStub else null,
        )

        val (awayWp, homeWp, _) = com.chadgeist.diamondscorekeeper.domain.ScoreEngine.computeWinProbAndLeverage(
            regInnings = regInn,
            inning = curInn,
            half = halfKey,
            outs = outsClamped,
            bases = baseMap,
            awayRuns = game.awayScore,
            homeRuns = game.homeScore,
            isOver = false,
        )

        if (isMidOrEnd) {
            return ProWinProbLeverageSnapshot(
                hasLiveWinProb = true,
                awayWinProbPct = awayWp,
                homeWinProbPct = homeWp,
                leverageIndex = 1.0,
                isHighLeverage = false,
                leverageBadge = "",
                situationNote = "${game.inningHalf} $curInn • ${game.awayAbbr} $awayWp% / ${game.homeAbbr} $homeWp%",
            )
        }

        val runnerCount = listOf(game.onFirst, game.onSecond, game.onThird).count { it }
        val risp = game.onSecond || game.onThird
        val runDiff = kotlin.math.abs(game.homeScore - game.awayScore)

        val innProgress = curInn.toDouble() / regInn.toDouble()
        val inningPressure = when {
            curInn > regInn -> 2.45
            innProgress >= 0.99 -> 2.15
            innProgress >= 0.85 -> 1.72
            innProgress >= 0.72 -> 1.38
            else -> 0.88 + 0.35 * innProgress
        }

        val baseOutPressure = 0.80 +
            (if (game.onFirst) 0.35 else 0.0) +
            (if (game.onSecond) 0.68 else 0.0) +
            (if (game.onThird) 0.88 else 0.0) +
            (if (outsClamped == 2 && risp) 0.22 else 0.0) +
            (if (game.balls == 3 && game.strikes == 2) 0.18 else 0.0)

        val marginOverThreat = (runDiff - (runnerCount + 1)).coerceAtLeast(0)
        val closenessFactor = kotlin.math.exp(-0.62 * marginOverThreat.toDouble()) *
            (if (runDiff <= 1) 1.18 else if (runDiff == 2) 0.96 else 0.78)

        val rawLi = (inningPressure * baseOutPressure * closenessFactor).coerceIn(0.15, 5.20)
        val roundedLi = (rawLi * 100.0).roundToInt() / 100.0
        val highLev = roundedLi >= 1.85 || (curInn >= regInn - 1 && risp && runDiff <= 2)

        val badge = when {
            highLev -> String.format("🔥 HIGH LEVERAGE (%.1fx LI)", roundedLi.coerceAtLeast(1.9))
            roundedLi >= 1.40 -> String.format("⚡ CLUTCH SPOT (%.1fx LI)", roundedLi)
            else -> ""
        }
        val sitNote = when {
            highLev && risp -> "Tying/go-ahead threat in scoring position (${String.format("%.2f", roundedLi)} LI)"
            highLev -> "High-leverage late-inning matchup (${String.format("%.2f", roundedLi)} LI)"
            else -> "${game.awayAbbr} $awayWp% • ${game.homeAbbr} $homeWp% (${String.format("%.2f", roundedLi)} LI)"
        }

        return ProWinProbLeverageSnapshot(
            hasLiveWinProb = true,
            awayWinProbPct = awayWp,
            homeWinProbPct = homeWp,
            leverageIndex = roundedLi,
            isHighLeverage = highLev,
            leverageBadge = badge,
            situationNote = sitNote,
        )
    }

    /**
     * Official MLB Statcast Barrel Zone criteria:
     * Requires Exit Velocity >= 98.0 mph and Launch Angle inside the expanding sweet-spot cone
     * (`26°..30°` at 98 mph, widening to `8°..50°` at 116+ mph).
     */
    fun isStatcastBarrel(exitVeloMph: Double, launchAngleDeg: Double?): Boolean {
        val la = launchAngleDeg ?: return false
        if (exitVeloMph < 98.0) return false
        val over98 = (exitVeloMph - 98.0).coerceAtMost(18.0)
        val minLa = (26.0 - over98 * (18.0 / 18.0)).coerceAtLeast(8.0)
        val maxLa = (30.0 + over98 * (20.0 / 18.0)).coerceAtMost(50.0)
        return la in minLa..maxLa
    }

    /**
     * Extracts 100% real Statcast Batted-Ball Physics (`EV`, `LA`, `Dist`, `Trajectory`, `Barrel`)
     * AND Per-Pitcher Pitch Arsenal Physics (`Avg/Max MPH`, `Spin RPM`, `Extension ft`, `IVB in`, `Whiff%`)
     * directly from `liveData.plays.allPlays`. Any metric missing at untracked MiLB venues renders `"—"`.
     */
    fun parseStatcastPhysicsFromAllPlays(
        allPlays: JSONArray,
        awayAbbr: String,
        homeAbbr: String,
    ): Pair<List<ProStatcastBattedBallRow>, List<ProStatcastPitchArsenalRow>> {
        val battedBalls = mutableListOf<ProStatcastBattedBallRow>()

        data class PitchBucket(
            val pitcherId: Int,
            val pitcherName: String,
            val teamAbbr: String,
            val typeCode: String,
            val typeName: String,
            var count: Int = 0,
            val speeds: MutableList<Double> = mutableListOf(),
            val spins: MutableList<Int> = mutableListOf(),
            val extensions: MutableList<Double> = mutableListOf(),
            val ivbs: MutableList<Double> = mutableListOf(),
            var swings: Int = 0,
            var whiffs: Int = 0,
        )

        val arsenals = linkedMapOf<String, PitchBucket>()

        for (pIdx in 0 until allPlays.length()) {
            val pl = allPlays.optJSONObject(pIdx) ?: continue
            val ab = pl.optJSONObject("about")
            val isTop = ab?.optBoolean("isTopInning", true) ?: true
            val inn = ab?.optInt("inning", 1) ?: 1
            val innLbl = "${if (isTop) "▲T" else "▼B"}$inn"
            val batTeamAbbr = if (isTop) awayAbbr else homeAbbr
            val pitTeamAbbr = if (isTop) homeAbbr else awayAbbr

            val matchup = pl.optJSONObject("matchup")
            val batter = matchup?.optJSONObject("batter")
            val pitcher = matchup?.optJSONObject("pitcher")
            val batId = batter?.optInt("id", 0) ?: 0
            val batName = batter?.optString("fullName", "Batter").orEmpty()
            val pitId = pitcher?.optInt("id", 0) ?: 0
            val pitName = pitcher?.optString("fullName", "Pitcher").orEmpty()

            val res = pl.optJSONObject("result")
            val eventLabel = res?.optString("event", "").orEmpty()

            val peArr = pl.optJSONArray("playEvents") ?: continue
            var lastPitchCodeInPa = ""

            for (k in 0 until peArr.length()) {
                val pe = peArr.optJSONObject(k) ?: continue
                val det = pe.optJSONObject("details")
                if (pe.optBoolean("isPitch", false)) {
                    val tObj = det?.optJSONObject("type")
                    val code = tObj?.optString("code", "").orEmpty().ifBlank { "PITCH" }
                    val tName = tObj?.optString("description", "").orEmpty().ifBlank { code }
                    lastPitchCodeInPa = code

                    val pData = pe.optJSONObject("pitchData")
                    val spd = pData?.optDouble("startSpeed", 0.0) ?: 0.0
                    val ext = pData?.optDouble("extension", 0.0) ?: 0.0
                    val brk = pData?.optJSONObject("breaks")
                    val spin = brk?.optInt("spinRate", 0) ?: 0
                    val hasIvb = brk?.has("breakVerticalInduced") == true
                    val ivb = if (hasIvb) brk!!.optDouble("breakVerticalInduced", 0.0) else Double.NaN

                    val callDesc = det?.optString("description", "").orEmpty()
                    val isInPlay = det?.optBoolean("isInPlay", false) == true
                    val isWhiff = callDesc.contains("Swinging Strike", ignoreCase = true) ||
                        callDesc.contains("Missed Bunt", ignoreCase = true) ||
                        callDesc.contains("Foul Tip", ignoreCase = true)
                    val isSwing = isInPlay || isWhiff || callDesc.contains("Foul", ignoreCase = true)

                    if (pitId > 0 && code != "PITCH") {
                        val bKey = "${pitId}_$code"
                        val bucket = arsenals.getOrPut(bKey) {
                            PitchBucket(pitId, pitName, pitTeamAbbr, code, tName)
                        }
                        bucket.count++
                        if (spd > 30.0) bucket.speeds.add(spd)
                        if (spin > 100) bucket.spins.add(spin)
                        if (ext > 1.0) bucket.extensions.add(ext)
                        if (!ivb.isNaN()) bucket.ivbs.add(ivb)
                        if (isSwing) bucket.swings++
                        if (isWhiff) bucket.whiffs++
                    }
                }

                val hData = pe.optJSONObject("hitData")
                if (hData != null && (hData.has("launchSpeed") || hData.has("totalDistance") || hData.has("trajectory"))) {
                    val ev = if (hData.has("launchSpeed")) hData.optDouble("launchSpeed", 0.0) else 0.0
                    val la = if (hData.has("launchAngle")) hData.optDouble("launchAngle", Double.NaN).takeIf { !it.isNaN() } else null
                    val dist = if (hData.has("totalDistance")) hData.optDouble("totalDistance", 0.0).roundToInt() else 0
                    val traj = hData.optString("trajectory", "").trim().ifBlank { "—" }
                    if (ev > 0.0 || dist > 0 || traj != "—") {
                        battedBalls.add(
                            ProStatcastBattedBallRow(
                                inningLabel = innLbl,
                                batterMlbId = batId,
                                batterName = batName,
                                teamAbbr = batTeamAbbr,
                                pitchType = lastPitchCodeInPa.ifBlank { "—" },
                                resultLabel = eventLabel.ifBlank { "In Play" },
                                exitVeloMph = ev,
                                launchAngleDeg = la,
                                distanceFt = dist,
                                trajectory = traj.replace('_', ' '),
                                isBarrel = isStatcastBarrel(ev, la),
                            )
                        )
                    }
                }
            }
        }

        val sortedBalls = battedBalls.sortedWith(
            compareByDescending<ProStatcastBattedBallRow> { it.exitVeloMph }
                .thenByDescending { it.distanceFt }
        )

        val arsenalRows = arsenals.values
            .sortedWith(compareBy<PitchBucket> { it.teamAbbr }.thenBy { it.pitcherName }.thenByDescending { it.count })
            .map { b ->
                val avgMph = if (b.speeds.isNotEmpty()) String.format("%.1f", b.speeds.average()) else "—"
                val maxMph = if (b.speeds.isNotEmpty()) String.format("%.1f", b.speeds.maxOrNull() ?: 0.0) else "—"
                val avgSpin = if (b.spins.isNotEmpty()) "${b.spins.average().roundToInt()}" else "—"
                val avgExt = if (b.extensions.isNotEmpty()) String.format("%.1f ft", b.extensions.average()) else "—"
                val avgIvb = if (b.ivbs.isNotEmpty()) String.format("%.1f\"", b.ivbs.average()) else "—"
                val whiffTxt = if (b.swings > 0) "${((b.whiffs * 100.0) / b.swings).roundToInt()}%" else "—"
                ProStatcastPitchArsenalRow(
                    pitcherMlbId = b.pitcherId,
                    pitcherName = b.pitcherName,
                    teamAbbr = b.teamAbbr,
                    pitchTypeCode = b.typeCode,
                    pitchTypeName = b.typeName,
                    count = b.count,
                    avgMphText = avgMph,
                    maxMphText = maxMph,
                    avgSpinRpmText = avgSpin,
                    avgExtensionFtText = avgExt,
                    ivbInchesText = avgIvb,
                    whiffPctText = whiffTxt,
                )
            }

        return sortedBalls to arsenalRows
    }

    /**
     * v20.0.0 Wave 3: Unified 5-Level Organization System Leaders (`MLB -> AAA -> AA -> A+ -> A`).
     * Pulls real official season batting & pitching leaders across all 5 levels of an MLB parent org.
     */
    fun fetchUnifiedOrgSystemLeaders(
        orgClubs: List<MlbDirectoryClub>,
        requestedYear: Int = LocalDate.now().year,
    ): Result<ProOrgUnifiedLeaders> = runCatching {
        val orderedClubs = orgClubs
            .filter { it.levelCode in listOf("MLB", "AAA", "AA", "A+", "A") }
            .sortedBy { LEVEL_ORDER[it.levelCode] ?: 9 }
            .distinctBy { it.mlbId }

        val parentClub = orderedClubs.firstOrNull { it.levelCode == "MLB" } ?: orderedClubs.firstOrNull()
        val orgId = parentClub?.let { if (it.levelCode == "MLB") it.mlbId else it.parentOrgId } ?: 0
        val orgName = parentClub?.let { if (it.levelCode == "MLB") it.name else it.parentOrgName.ifBlank { it.name } } ?: "Organization"

        val hitters = mutableListOf<ProFarmStandoutPlayer>()
        val pitchers = mutableListOf<ProFarmStandoutPlayer>()
        val byLevelMap = linkedMapOf<String, MutableList<ProFarmStandoutPlayer>>()
        var resolvedSeason = requestedYear

        for (club in orderedClubs) {
            var clubSeason = requestedYear
            var rosterJson = runCatching {
                getJson("$BASE_URL/teams/${club.mlbId}/roster?rosterType=active&hydrate=person(stats(type=season,season=$requestedYear))")
            }.getOrNull() ?: continue

            var rosterArr = rosterJson.optJSONArray("roster") ?: JSONArray()
            val hasAnyStats = (0 until rosterArr.length()).any { idx ->
                (rosterArr.optJSONObject(idx)?.optJSONObject("person")?.optJSONArray("stats")?.length() ?: 0) > 0
            }
            if (!hasAnyStats) {
                clubSeason = requestedYear - 1
                val prevJson = runCatching {
                    getJson("$BASE_URL/teams/${club.mlbId}/roster?rosterType=active&hydrate=person(stats(type=season,season=$clubSeason))")
                }.getOrNull()
                if (prevJson != null) {
                    rosterJson = prevJson
                    rosterArr = rosterJson.optJSONArray("roster") ?: rosterArr
                }
            }
            resolvedSeason = clubSeason

            val clubHitters = mutableListOf<ProFarmStandoutPlayer>()
            val clubPitchers = mutableListOf<ProFarmStandoutPlayer>()

            for (i in 0 until rosterArr.length()) {
                val entry = rosterArr.optJSONObject(i) ?: continue
                val person = entry.optJSONObject("person") ?: continue
                val pid = person.optInt("id", 0)
                val fullName = person.optString("fullName", "Player")
                val pos = entry.optJSONObject("position")?.optString("abbreviation", "").orEmpty()
                val statsArr = person.optJSONArray("stats") ?: JSONArray()

                for (s in 0 until statsArr.length()) {
                    val stObj = statsArr.optJSONObject(s) ?: continue
                    val grp = stObj.optJSONObject("group")?.optString("displayName", "").orEmpty()
                    val sp = stObj.optJSONArray("splits")?.optJSONObject(0)?.optJSONObject("stat") ?: continue

                    if (grp.equals("hitting", ignoreCase = true) && sp.optInt("atBats", 0) >= 15) {
                        val opsStr = sp.optString("ops", ".000")
                        val opsVal = opsStr.toDoubleOrNull() ?: ("0$opsStr").toDoubleOrNull() ?: 0.0
                        val hr = sp.optInt("homeRuns", 0)
                        val rbi = sp.optInt("rbi", 0)
                        val sb = sp.optInt("stolenBases", 0)
                        val avgStr = sp.optString("avg", ".000")
                        val line = "$avgStr AVG • $opsStr OPS • $hr HR • $rbi RBI • $sb SB"
                        val impact = opsVal * 100.0 + hr * 1.6 + sb * 0.6
                        clubHitters.add(
                            ProFarmStandoutPlayer(
                                mlbPersonId = pid,
                                fullName = fullName,
                                pos = pos,
                                levelCode = club.levelCode,
                                affiliateName = club.name,
                                affiliateAbbr = club.abbreviation,
                                colorHex = club.colorHex,
                                statLine = line,
                                impactScore = impact,
                                category = "HITTING",
                                primaryMetricLabel = "$opsStr OPS",
                            )
                        )
                    } else if (grp.equals("pitching", ignoreCase = true)) {
                        val ipStr = sp.optString("inningsPitched", "0.0")
                        val ipVal = ipStr.toDoubleOrNull() ?: 0.0
                        if (ipVal >= 8.0) {
                            val eraStr = sp.optString("era", "0.00")
                            val eraVal = eraStr.toDoubleOrNull() ?: 9.99
                            val whipStr = sp.optString("whip", "0.00")
                            val so = sp.optInt("strikeOuts", 0)
                            val sv = sp.optInt("saves", 0)
                            val svBit = if (sv > 0) " • $sv SV" else ""
                            val line = "$eraStr ERA • $whipStr WHIP • $so K • $ipStr IP$svBit"
                            val impact = (108.0 - eraVal * 11.5).coerceAtLeast(25.0) + so * 0.42 + sv * 0.8
                            clubPitchers.add(
                                ProFarmStandoutPlayer(
                                    mlbPersonId = pid,
                                    fullName = fullName,
                                    pos = pos.ifBlank { "P" },
                                    levelCode = club.levelCode,
                                    affiliateName = club.name,
                                    affiliateAbbr = club.abbreviation,
                                    colorHex = club.colorHex,
                                    statLine = line,
                                    impactScore = impact,
                                    category = "PITCHING",
                                    primaryMetricLabel = "$eraStr ERA",
                                )
                            )
                        }
                    }
                }
            }

            val topH = clubHitters.sortedByDescending { it.impactScore }.take(4)
            val topP = clubPitchers.sortedByDescending { it.impactScore }.take(4)
            hitters.addAll(topH)
            pitchers.addAll(topP)
            val lvlBucket = byLevelMap.getOrPut(club.levelCode) { mutableListOf() }
            lvlBucket.addAll(topH.take(3))
            lvlBucket.addAll(topP.take(3))
        }

        ProOrgUnifiedLeaders(
            orgId = orgId,
            orgName = orgName,
            seasonYear = resolvedSeason,
            battingLeaders = hitters.sortedByDescending { it.impactScore }.take(15),
            pitchingLeaders = pitchers.sortedByDescending { it.impactScore }.take(15),
            byLevel = byLevelMap,
        )
    }

    /**
     * v20.0.0 Wave 3: Pure parser categorizing official MLB/MiLB roster JSON into
     * Active 26-Man/Active Roster, Injured List (`7-Day` / `10-Day` / `15-Day` / `60-Day IL`),
     * and 40-Man Optioned / Reserve players.
     */
    fun parseClubRosterStatusJson(
        json: JSONObject,
        mlbTeamId: Int,
        teamName: String,
        teamAbbr: String,
        levelCode: String,
        colorHex: String,
    ): ProClubRosterStatusReport {
        val arr = json.optJSONArray("roster") ?: JSONArray()
        val seenIds = mutableSetOf<Int>()
        val active = mutableListOf<ProRosterStatusPlayer>()
        val injured = mutableListOf<ProRosterStatusPlayer>()
        val reserve = mutableListOf<ProRosterStatusPlayer>()

        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val person = row.optJSONObject("person") ?: continue
            val pid = person.optInt("id", 0)
            if (pid <= 0 || !seenIds.add(pid)) continue

            val fullName = person.optString("fullName", "Player")
            val jersey = row.optString("jerseyNumber").ifBlank { person.optString("primaryNumber", "") }
            val pos = row.optJSONObject("position")?.optString("abbreviation", "")
                ?.ifBlank { person.optJSONObject("primaryPosition")?.optString("abbreviation", "") }
                .orEmpty()
            val bSide = person.optJSONObject("batSide")?.optString("code", "R") ?: "R"
            val pHand = person.optJSONObject("pitchHand")?.optString("code", "R") ?: "R"

            val stObj = row.optJSONObject("status")
            val stCode = stObj?.optString("code", "A")?.uppercase().orEmpty().ifBlank { "A" }
            val stDesc = stObj?.optString("description", "Active").orEmpty().ifBlank { "Active" }

            val (bucket, badge) = when {
                stCode == "D60" || stDesc.contains("60-Day", ignoreCase = true) || stDesc.contains("60-day", ignoreCase = true) ->
                    "IL" to "60-DAY IL"
                stCode == "D15" || stDesc.contains("15-Day", ignoreCase = true) || stDesc.contains("15-day", ignoreCase = true) ->
                    "IL" to "15-DAY IL"
                stCode == "D10" || stDesc.contains("10-Day", ignoreCase = true) || stDesc.contains("10-day", ignoreCase = true) ->
                    "IL" to "10-DAY IL"
                stCode == "D7" || stDesc.contains("7-Day", ignoreCase = true) || stDesc.contains("7-day", ignoreCase = true) ->
                    "IL" to "7-DAY IL"
                stCode.startsWith("D") || stDesc.contains("Injured", ignoreCase = true) || stDesc.contains("Concussion", ignoreCase = true) ->
                    "IL" to "INJURED LIST"
                stCode == "A" || stDesc.equals("Active", ignoreCase = true) ->
                    "ACTIVE" to if (levelCode == "MLB") "26-MAN ACTIVE" else "ACTIVE"
                else ->
                    "RESERVE_40" to stDesc.uppercase().take(18)
            }

            val item = ProRosterStatusPlayer(
                mlbPersonId = pid,
                fullName = fullName,
                jerseyNumber = jersey,
                pos = pos,
                batsThrows = "$bSide/$pHand",
                statusCode = stCode,
                statusBadge = badge,
                bucket = bucket,
                statusDetail = stDesc,
            )
            when (bucket) {
                "ACTIVE" -> active.add(item)
                "IL" -> injured.add(item)
                else -> reserve.add(item)
            }
        }

        val ilOrder = mapOf("10-DAY IL" to 0, "15-DAY IL" to 1, "7-DAY IL" to 2, "60-DAY IL" to 3)
        return ProClubRosterStatusReport(
            mlbTeamId = mlbTeamId,
            teamName = teamName,
            teamAbbr = teamAbbr,
            levelCode = levelCode,
            colorHex = colorHex,
            activePlayers = active.sortedWith(compareBy<ProRosterStatusPlayer> { if (it.pos == "P") 1 else 0 }.thenBy { it.jerseyNumber.toIntOrNull() ?: 99 }),
            injuredListPlayers = injured.sortedWith(compareBy<ProRosterStatusPlayer> { ilOrder[it.statusBadge] ?: 9 }.thenBy { it.fullName }),
            fortyManReservePlayers = reserve.sortedBy { it.fullName },
        )
    }

    /**
     * Fetches real Active 26-Man, 40-Man Reserve, and `10-Day / 15-Day / 60-Day IL` breakdown for any MLB or MiLB club.
     */
    fun fetchClubRosterStatus(club: MlbDirectoryClub): Result<ProClubRosterStatusReport> = runCatching {
        val rosterType = if (club.levelCode == "MLB") "fullRoster" else "fullRoster"
        val fullJson = getJson("$BASE_URL/teams/${club.mlbId}/roster?rosterType=$rosterType&hydrate=person")
        val mergedArr = JSONArray()
        val fullArr = fullJson.optJSONArray("roster") ?: JSONArray()
        for (i in 0 until fullArr.length()) {
            fullArr.optJSONObject(i)?.let { mergedArr.put(it) }
        }
        if (club.levelCode == "MLB") {
            runCatching {
                val fortyJson = getJson("$BASE_URL/teams/${club.mlbId}/roster?rosterType=40Man&hydrate=person")
                val fortyArr = fortyJson.optJSONArray("roster") ?: JSONArray()
                for (i in 0 until fortyArr.length()) {
                    fortyArr.optJSONObject(i)?.let { mergedArr.put(it) }
                }
            }
        }
        val wrapper = JSONObject().put("roster", mergedArr)
        parseClubRosterStatusJson(
            json = wrapper,
            mlbTeamId = club.mlbId,
            teamName = club.name,
            teamAbbr = club.abbreviation,
            levelCode = club.levelCode,
            colorHex = club.colorHex,
        )
    }

    /**
     * v20.0.0 Wave 3: Pure parser building a Probable Pitcher's real season `ERA / WHIP / K-BB` card
     * and Recent 3-Outing Game Log (`"—"` when TBD or 0 outings, zero invented numbers!).
     */
    fun parseProbablePitcherPersonJson(
        personObj: JSONObject?,
        mlbPersonId: Int,
        fallbackName: String,
        teamAbbr: String,
        teamName: String,
        colorHex: String,
        seasonYear: Int,
    ): ProProbablePitcherCard {
        if (personObj == null || mlbPersonId <= 0) {
            return ProProbablePitcherCard(
                mlbPersonId = mlbPersonId,
                fullName = fallbackName.ifBlank { "TBD" },
                jerseyNumber = "",
                throwsHand = "—",
                teamAbbr = teamAbbr,
                teamName = teamName,
                colorHex = colorHex,
                seasonLabel = if (fallbackName.isBlank()) "TBD" else "$seasonYear Season",
                recordText = "—",
                eraText = "—",
                whipText = "—",
                ipText = "—",
                kBbRatioText = "—",
                recentStarts = emptyList(),
            )
        }

        val fullName = personObj.optString("fullName", fallbackName.ifBlank { "TBD" })
        val jersey = personObj.optString("primaryNumber", "")
        val handCode = personObj.optJSONObject("pitchHand")?.optString("code", "").orEmpty()
        val handLbl = when (handCode.uppercase()) {
            "L" -> "LHP"
            "R" -> "RHP"
            "S" -> "SHP"
            else -> "—"
        }

        var recTxt = "—"
        var eraTxt = "—"
        var whipTxt = "—"
        var ipTxt = "—"
        var kBbTxt = "—"
        val recentOutings = mutableListOf<ProPitcherRecentOuting>()

        val statsArr = personObj.optJSONArray("stats") ?: JSONArray()
        for (i in 0 until statsArr.length()) {
            val st = statsArr.optJSONObject(i) ?: continue
            val typ = st.optJSONObject("type")?.optString("displayName", "").orEmpty()
            val splits = st.optJSONArray("splits") ?: continue
            if (splits.length() == 0) continue

            if (typ.equals("season", ignoreCase = true)) {
                val sp = splits.optJSONObject(splits.length() - 1)?.optJSONObject("stat") ?: continue
                val ip = sp.optString("inningsPitched", "0.0")
                if ((ip.toDoubleOrNull() ?: 0.0) > 0.0 || sp.optInt("gamesPlayed", 0) > 0) {
                    recTxt = "${sp.optInt("wins", 0)}-${sp.optInt("losses", 0)}"
                    eraTxt = sp.optString("era", "—")
                    whipTxt = sp.optString("whip", "—")
                    ipTxt = "$ip IP"
                    val k = sp.optInt("strikeOuts", 0)
                    val bb = sp.optInt("baseOnBalls", 0)
                    val ratio = if (bb > 0) String.format("%.2f", k.toDouble() / bb.toDouble()) else if (k > 0) "∞" else "—"
                    kBbTxt = "$k K / $bb BB ($ratio)"
                }
            } else if (typ.equals("gameLog", ignoreCase = true)) {
                val total = splits.length()
                val startIdx = (total - 3).coerceAtLeast(0)
                for (gIdx in total - 1 downTo startIdx) {
                    val row = splits.optJSONObject(gIdx) ?: continue
                    val gs = row.optJSONObject("stat") ?: continue
                    val oppObj = row.optJSONObject("opponent")
                    val oppAbbr = oppObj?.optString("abbreviation", "").orEmpty()
                        .ifBlank { oppObj?.optString("name", "OPP")?.take(3)?.uppercase().orEmpty() }
                    val isHome = row.optBoolean("isHome", true)
                    val oppLbl = "${if (isHome) "vs" else "@"} $oppAbbr"
                    val dec = when {
                        row.optBoolean("isWin", false) || gs.optInt("wins", 0) > 0 -> "W"
                        row.optBoolean("isLoss", false) || gs.optInt("losses", 0) > 0 -> "L"
                        gs.optInt("saves", 0) > 0 -> "SV"
                        else -> "ND"
                    }
                    val pCnt = gs.optInt("numberOfPitches", 0)
                    recentOutings.add(
                        ProPitcherRecentOuting(
                            dateIso = row.optString("date", ""),
                            opponentLabel = oppLbl,
                            decisionBadge = dec,
                            ip = gs.optString("inningsPitched", "0.0"),
                            hits = gs.optInt("hits", 0),
                            er = gs.optInt("earnedRuns", 0),
                            bb = gs.optInt("baseOnBalls", 0),
                            so = gs.optInt("strikeOuts", 0),
                            pitchesText = if (pCnt > 0) "${pCnt}P" else "—",
                        )
                    )
                }
            }
        }

        return ProProbablePitcherCard(
            mlbPersonId = mlbPersonId,
            fullName = fullName,
            jerseyNumber = jersey,
            throwsHand = handLbl,
            teamAbbr = teamAbbr,
            teamName = teamName,
            colorHex = colorHex,
            seasonLabel = "$seasonYear Season",
            recordText = recTxt,
            eraText = eraTxt,
            whipText = whipTxt,
            ipText = ipTxt,
            kBbRatioText = kBbTxt,
            recentStarts = recentOutings,
        )
    }

    private fun fetchSingleProbablePitcherCard(
        mlbPersonId: Int,
        fallbackName: String,
        teamAbbr: String,
        teamName: String,
        colorHex: String,
        targetYear: Int,
    ): ProProbablePitcherCard {
        if (mlbPersonId <= 0) {
            return parseProbablePitcherPersonJson(null, 0, fallbackName, teamAbbr, teamName, colorHex, targetYear)
        }
        var chosenYear = targetYear
        var pObj = runCatching {
            val j = getJson("$BASE_URL/people/$mlbPersonId?hydrate=stats(group=%5Bpitching%5D,type=%5Bseason,gameLog%5D,season=$targetYear),opponent")
            j.optJSONArray("people")?.optJSONObject(0)
        }.getOrNull()

        val hasSeasonSplits = (pObj?.optJSONArray("stats")?.length() ?: 0) > 0 &&
            (0 until (pObj?.optJSONArray("stats")?.length() ?: 0)).any { idx ->
                (pObj?.optJSONArray("stats")?.optJSONObject(idx)?.optJSONArray("splits")?.length() ?: 0) > 0
            }

        if (!hasSeasonSplits) {
            val prevYear = targetYear - 1
            val prevObj = runCatching {
                val j = getJson("$BASE_URL/people/$mlbPersonId?hydrate=stats(group=%5Bpitching%5D,type=%5Bseason,gameLog%5D,season=$prevYear),opponent")
                j.optJSONArray("people")?.optJSONObject(0)
            }.getOrNull()
            if (prevObj != null) {
                pObj = prevObj
                chosenYear = prevYear
            }
        }
        return parseProbablePitcherPersonJson(pObj, mlbPersonId, fallbackName, teamAbbr, teamName, colorHex, chosenYear)
    }

    /**
     * Fetches both probable starting pitchers' real season `ERA / WHIP / K-BB` and last 3 outings for any scheduled game.
     */
    fun fetchProbablePitcherMatchup(game: ScheduledProGame): Result<ProProbableMatchupPreview> = runCatching {
        val gameYear = game.dateIso.take(4).toIntOrNull() ?: LocalDate.now().year
        val awayCard = fetchSingleProbablePitcherCard(
            mlbPersonId = game.awayProbablePitcherMlbId,
            fallbackName = game.awayProbablePitcherName,
            teamAbbr = game.awayAbbr,
            teamName = game.awayName,
            colorHex = game.awayColorHex,
            targetYear = gameYear,
        )
        val homeCard = fetchSingleProbablePitcherCard(
            mlbPersonId = game.homeProbablePitcherMlbId,
            fallbackName = game.homeProbablePitcherName,
            teamAbbr = game.homeAbbr,
            teamName = game.homeName,
            colorHex = game.homeColorHex,
            targetYear = gameYear,
        )
        val venueLine = listOf(game.dateIso, game.startTimeLocal, game.venueName).filter { it.isNotBlank() }.joinToString(" • ")
        ProProbableMatchupPreview(
            gamePk = game.gamePk,
            matchupHeadline = "${game.awayAbbr} @ ${game.homeAbbr} Probable Starters",
            venueAndTime = venueLine,
            awayPitcher = awayCard,
            homePitcher = homeCard,
        )
    }

    /**
     * v27.0.0 Wave 10: Fetches official MLB Stats API play-by-play for ANY historical or live `gamePk`
     * (1901 – Present) and converts every completed plate appearance into an interactive diamond-canvas
     * `ClassicMlbReplayGame` sequence!
     */
    fun fetchHistoricalGameReplay(gamePk: Long): Result<ClassicMlbReplayGame> = runCatching {
        require(gamePk > 0L) { "Invalid MLB gamePk." }
        val feed = getJson("https://statsapi.mlb.com/api/v1.1/game/$gamePk/feed/live")
        val gameData = feed.optJSONObject("gameData") ?: JSONObject()
        val teamsObj = gameData.optJSONObject("teams") ?: JSONObject()
        val awayTm = teamsObj.optJSONObject("away") ?: JSONObject()
        val homeTm = teamsObj.optJSONObject("home") ?: JSONObject()
        val awayId = awayTm.optInt("id", 0)
        val homeId = homeTm.optInt("id", 0)
        val awayAbbr = awayTm.optString("abbreviation", "AWY")
        val homeAbbr = homeTm.optString("abbreviation", "HOM")
        val awayName = awayTm.optString("name", awayAbbr)
        val homeName = homeTm.optString("name", homeAbbr)
        val awayColor = COLOR_BY_MLB_ID[awayId] ?: "#1E3A8A"
        val homeColor = COLOR_BY_MLB_ID[homeId] ?: "#183829"
        val dateIso = gameData.optJSONObject("datetime")?.optString("officialDate", "")
            ?.ifBlank { LocalDate.now().toString() } ?: LocalDate.now().toString()
        val venueName = gameData.optJSONObject("venue")?.optString("name", "MLB Ballpark").orEmpty()

        val allPlays = feed.optJSONObject("liveData")
            ?.optJSONObject("plays")
            ?.optJSONArray("allPlays")
            ?: JSONArray()

        var runAwayHits = 0
        var runHomeHits = 0
        val awayErrBase = feed.optJSONObject("liveData")?.optJSONObject("linescore")?.optJSONObject("teams")?.optJSONObject("away")?.optInt("errors", 0) ?: 0
        val homeErrBase = feed.optJSONObject("liveData")?.optJSONObject("linescore")?.optJSONObject("teams")?.optJSONObject("home")?.optInt("errors", 0) ?: 0

        val steps = mutableListOf<ClassicMlbReplayStep>()
        for (i in 0 until allPlays.length()) {
            val play = allPlays.optJSONObject(i) ?: continue
            val about = play.optJSONObject("about") ?: continue
            if (!about.optBoolean("isComplete", true)) continue
            val result = play.optJSONObject("result") ?: continue
            val desc = result.optString("description", "").trim()
            if (desc.isBlank()) continue
            val eventType = result.optString("eventType", "").lowercase()
            val eventLabel = result.optString("event", "Play")
            val isTop = about.optBoolean("isTopInning", true)
            val inning = about.optInt("inning", 1)

            val code = when {
                eventType == "home_run" -> "HR"
                eventType == "triple" -> "3B"
                eventType == "double" -> "2B"
                eventType == "single" -> "1B"
                eventType.startsWith("strikeout") -> "K"
                eventType in setOf("walk", "intent_walk", "hit_by_pitch") -> "BB"
                eventType.contains("double_play") -> "DP"
                eventType.contains("fly") || eventType.contains("lineout") || eventType.contains("pop") -> "FO"
                else -> "GO"
            }
            if (code in setOf("1B", "2B", "3B", "HR")) {
                if (isTop) runAwayHits += 1 else runHomeHits += 1
            }

            // Map MLB Statcast hitData coordinates (coordX 0..250, coordY 0..250) to normalized 0..1 diamond canvas
            val hitCoords = play.optJSONArray("playEvents")?.let { evArr ->
                var found: JSONObject? = null
                for (k in evArr.length() - 1 downTo 0) {
                    val hd = evArr.optJSONObject(k)?.optJSONObject("hitData")?.optJSONObject("coordinates")
                    if (hd != null && hd.has("coordX") && hd.has("coordY")) {
                        found = hd
                        break
                    }
                }
                found
            }
            val sx = hitCoords?.optDouble("coordX", 125.0)?.let { (it / 250.0).coerceIn(0.10, 0.90).toFloat() }
                ?: when (code) {
                    "HR" -> 0.50f
                    "K", "BB" -> 0.50f
                    else -> 0.48f
                }
            val sy = hitCoords?.optDouble("coordY", 110.0)?.let { (it / 250.0).coerceIn(0.08, 0.88).toFloat() }
                ?: when (code) {
                    "HR" -> 0.11f
                    "2B", "3B" -> 0.30f
                    "1B" -> 0.44f
                    "FO" -> 0.36f
                    "K", "BB" -> 0.85f
                    else -> 0.63f
                }

            val matchup = play.optJSONObject("matchup")
            val batterName = matchup?.optJSONObject("batter")?.optString("fullName", "Batter").orEmpty()
            val pitcherName = matchup?.optJSONObject("pitcher")?.optString("fullName", "Pitcher").orEmpty()
            val countObj = play.optJSONObject("count")
            val outsAfter = countObj?.optInt("outs", 0) ?: 0
            val postOn1B = matchup?.has("postOnFirst") == true
            val postOn2B = matchup?.has("postOnSecond") == true
            val postOn3B = matchup?.has("postOnThird") == true

            steps.add(
                ClassicMlbReplayStep(
                    stepNum = steps.size + 1,
                    inning = inning,
                    half = if (isTop) "top" else "bottom",
                    awayRuns = result.optInt("awayScore", 0),
                    awayHits = runAwayHits,
                    awayErrors = awayErrBase,
                    homeRuns = result.optInt("homeScore", 0),
                    homeHits = runHomeHits,
                    homeErrors = homeErrBase,
                    outsAfter = outsAfter,
                    b1 = postOn1B,
                    b2 = postOn2B,
                    b3 = postOn3B,
                    batterName = batterName,
                    pitcherName = pitcherName,
                    playCode = code,
                    sprayX = sx,
                    sprayY = sy,
                    headlineCall = "${if (isTop) "▲" else "▼"}$inning • $eventLabel",
                    playDescription = desc,
                )
            )
        }
        require(steps.isNotEmpty()) { "No play-by-play steps available for MLB gamePk $gamePk." }

        ClassicMlbReplayGame(
            id = "mlb_pk_$gamePk",
            dateIso = dateIso,
            badge = "MLB TIME MACHINE",
            title = "$awayName at $homeName ($dateIso)",
            venue = venueName,
            awayAbbr = awayAbbr,
            awayName = awayName,
            awayColorHex = awayColor,
            homeAbbr = homeAbbr,
            homeName = homeName,
            homeColorHex = homeColor,
            steps = steps,
        )
    }

    // =========================================================================
    // v27.3.0 PHASE II WAVE 3: KEYSTONE STATE BASEBALL FILTER, PROSPECT CALL-UP
    //                         WATCHLIST, MLB POSTSEASON BRACKET & AWARD RACES
    // =========================================================================

    val KEYSTONE_STATE_CLUB_IDS = setOf(143, 134, 1410, 531, 452, 527, 547, 522, 106)

    private val KEYSTONE_NAME_KEYWORDS = listOf(
        "philadelphia phillies",
        "pittsburgh pirates",
        "lehigh valley",
        "ironpigs",
        "scranton",
        "railriders",
        "altoona",
        "fightin phils",
        "reading fightin",
        "harrisburg",
        "erie seawolves",
    )

    private val KEYSTONE_EXACT_ABBRS = setOf("PHI", "PIT", "LHV", "SWB", "ALT", "REA", "HBG", "ERI")

    fun isKeystoneStateProClub(
        mlbId: Int,
        clubName: String = "",
        abbr: String = "",
    ): Boolean {
        if (mlbId in KEYSTONE_STATE_CLUB_IDS) return true
        if (abbr.trim().uppercase() in KEYSTONE_EXACT_ABBRS) return true
        val low = clubName.trim().lowercase()
        if (low.isNotEmpty() && KEYSTONE_NAME_KEYWORDS.any { low.contains(it) }) return true
        return false
    }

    fun isKeystoneStateProGame(game: ScheduledProGame): Boolean =
        isKeystoneStateProClub(game.awayMlbId, game.awayName, game.awayAbbr) ||
            isKeystoneStateProClub(game.homeMlbId, game.homeName, game.homeAbbr)

    fun groupKeystoneStateGames(games: List<ScheduledProGame>): List<ProGameSectionGroup> {
        val paGames = games.filter { isKeystoneStateProGame(it) }
        if (paGames.isEmpty()) return emptyList()

        val mlbBucket = paGames.filter { it.levelCode == "MLB" }
        val aaaBucket = paGames.filter { it.levelCode == "AAA" }
        val aaOtherBucket = paGames.filter { it.levelCode !in setOf("MLB", "AAA") }

        return buildList {
            if (mlbBucket.isNotEmpty()) {
                add(
                    ProGameSectionGroup(
                        sectionKey = "pa_mlb",
                        title = "Keystone MLB — Phillies & Pirates",
                        badge = "PA",
                        colorHex = "#E81828",
                        isStarredOrg = true,
                        games = mlbBucket,
                    )
                )
            }
            if (aaaBucket.isNotEmpty()) {
                add(
                    ProGameSectionGroup(
                        sectionKey = "pa_aaa",
                        title = "PA Triple-A — IronPigs & RailRiders",
                        badge = "AAA",
                        colorHex = "#003087",
                        isStarredOrg = true,
                        games = aaaBucket,
                    )
                )
            }
            if (aaOtherBucket.isNotEmpty()) {
                add(
                    ProGameSectionGroup(
                        sectionKey = "pa_aa",
                        title = "PA Double-A — Curve, Fightin Phils, Senators & SeaWolves",
                        badge = "AA",
                        colorHex = "#27251F",
                        isStarredOrg = true,
                        games = aaOtherBucket,
                    )
                )
            }
        }
    }

    fun parseProspectDailyWatchJson(
        personObj: JSONObject?,
        entry: StarredProspectWatchEntry,
        targetDateIso: String,
    ): ProProspectWatchLiveLine {
        if (personObj == null) {
            return ProProspectWatchLiveLine(
                entry = entry,
                currentLevelCode = entry.levelCode,
                currentTeamAbbr = entry.affiliateAbbr,
                isCalledUpToMlb = false,
                latestGameDate = "",
                latestGameLine = "—",
                playedOnTargetDate = false,
                seasonLine = "—",
            )
        }
        val curTeam = personObj.optJSONObject("currentTeam")
        val sportId = curTeam?.optJSONObject("sport")?.optInt("id", 0) ?: 0
        val curLvl = LEVEL_BY_SPORT_ID[sportId] ?: entry.levelCode
        val curAbbr = curTeam?.optString("abbreviation", "").orEmpty().ifBlank { entry.affiliateAbbr }
        val calledUp = curLvl == "MLB" && entry.levelCode != "MLB"

        var seasonTxt = "—"
        var latestDate = ""
        var latestLine = "—"

        val statsArr = personObj.optJSONArray("stats") ?: JSONArray()
        for (i in 0 until statsArr.length()) {
            val st = statsArr.optJSONObject(i) ?: continue
            val grp = st.optJSONObject("group")?.optString("displayName", "").orEmpty()
            val typ = st.optJSONObject("type")?.optString("displayName", "").orEmpty()
            val splits = st.optJSONArray("splits") ?: continue
            if (splits.length() == 0) continue

            if (typ.equals("season", ignoreCase = true)) {
                val sp = splits.optJSONObject(splits.length() - 1)?.optJSONObject("stat") ?: continue
                if (grp.equals("hitting", ignoreCase = true) && sp.optInt("atBats", 0) > 0) {
                    seasonTxt = "${sp.optString("avg", ".000")} AVG • ${sp.optString("ops", ".000")} OPS • ${sp.optInt("homeRuns", 0)} HR • ${sp.optInt("rbi", 0)} RBI"
                } else if (grp.equals("pitching", ignoreCase = true) && seasonTxt == "—" && sp.optInt("gamesPlayed", 0) > 0) {
                    seasonTxt = "${sp.optString("era", "0.00")} ERA • ${sp.optInt("strikeOuts", 0)} K • ${sp.optString("inningsPitched", "0.0")} IP"
                }
            } else if (typ.equals("gameLog", ignoreCase = true)) {
                var bestRow: JSONObject? = null
                for (k in splits.length() - 1 downTo 0) {
                    val cand = splits.optJSONObject(k) ?: continue
                    if (cand.optString("date", "") == targetDateIso) {
                        bestRow = cand
                        break
                    }
                    if (bestRow == null) bestRow = cand
                }
                val row = bestRow ?: continue
                val rowDate = row.optString("date", "")
                val gs = row.optJSONObject("stat") ?: continue
                val oppAbbr = row.optJSONObject("opponent")?.optString("abbreviation", "OPP").orEmpty().ifBlank { "OPP" }
                val vsAt = if (row.optBoolean("isHome", true)) "vs $oppAbbr" else "@ $oppAbbr"
                if (grp.equals("hitting", ignoreCase = true) && (gs.optInt("plateAppearances", 0) > 0 || gs.optInt("atBats", 0) > 0)) {
                    val extras = buildList {
                        val hr = gs.optInt("homeRuns", 0)
                        val dbl = gs.optInt("doubles", 0)
                        val rbi = gs.optInt("rbi", 0)
                        val bb = gs.optInt("baseOnBalls", 0)
                        val sb = gs.optInt("stolenBases", 0)
                        if (hr > 0) add("${hr}HR")
                        if (dbl > 0) add("${dbl} 2B")
                        if (rbi > 0) add("${rbi}RBI")
                        if (bb > 0) add("${bb}BB")
                        if (sb > 0) add("${sb}SB")
                    }.joinToString(", ")
                    val suffix = if (extras.isNotBlank()) " ($extras)" else ""
                    latestDate = rowDate
                    latestLine = "${gs.optInt("hits", 0)}-for-${gs.optInt("atBats", 0)}$suffix $vsAt"
                } else if (grp.equals("pitching", ignoreCase = true) && latestLine == "—") {
                    latestDate = rowDate
                    latestLine = "${gs.optString("inningsPitched", "0.0")} IP, ${gs.optInt("hits", 0)}H, ${gs.optInt("earnedRuns", 0)}ER, ${gs.optInt("strikeOuts", 0)}K $vsAt"
                }
            }
        }

        return ProProspectWatchLiveLine(
            entry = entry,
            currentLevelCode = curLvl,
            currentTeamAbbr = curAbbr,
            isCalledUpToMlb = calledUp,
            latestGameDate = latestDate,
            latestGameLine = latestLine,
            playedOnTargetDate = latestDate.isNotBlank() && latestDate == targetDateIso,
            seasonLine = seasonTxt,
        )
    }

    fun fetchStarredProspectWatchlistLines(
        watchlist: List<StarredProspectWatchEntry>,
        targetDateIso: String,
    ): Result<List<ProProspectWatchLiveLine>> = runCatching {
        if (watchlist.isEmpty()) return@runCatching emptyList()
        val year = targetDateIso.take(4).toIntOrNull() ?: LocalDate.now().year
        val rows = watchlist.map { entry ->
            var pObj = runCatching {
                getJson("$BASE_URL/people/${entry.mlbPersonId}?hydrate=currentTeam,stats(group=%5Bhitting,pitching%5D,type=%5Bseason,gameLog%5D,season=$year),opponent")
                    .optJSONArray("people")?.optJSONObject(0)
            }.getOrNull()
            val hasSplits = (0 until (pObj?.optJSONArray("stats")?.length() ?: 0)).any { idx ->
                (pObj?.optJSONArray("stats")?.optJSONObject(idx)?.optJSONArray("splits")?.length() ?: 0) > 0
            }
            if (!hasSplits) {
                val prev = runCatching {
                    getJson("$BASE_URL/people/${entry.mlbPersonId}?hydrate=currentTeam,stats(group=%5Bhitting,pitching%5D,type=%5Bseason,gameLog%5D,season=${year - 1}),opponent")
                        .optJSONArray("people")?.optJSONObject(0)
                }.getOrNull()
                if (prev != null) pObj = prev
            }
            parseProspectDailyWatchJson(pObj, entry, targetDateIso)
        }
        rows.sortedWith(
            compareByDescending<ProProspectWatchLiveLine> { it.isCalledUpToMlb }
                .thenByDescending { it.playedOnTargetDate }
                .thenByDescending { it.latestGameDate }
                .thenBy { it.entry.fullName }
        )
    }

    fun parsePostseasonSeriesJson(
        json: JSONObject,
        seasonYear: Int,
        isLivePostseason: Boolean,
    ): ProPostseasonBracket {
        val seriesArr = json.optJSONArray("series") ?: JSONArray()
        val nodes = mutableListOf<ProPostseasonSeriesNode>()

        for (i in 0 until seriesArr.length()) {
            val sObj = seriesArr.optJSONObject(i) ?: continue
            val sMeta = sObj.optJSONObject("series") ?: sObj
            val sId = sMeta.optString("id", "ser_$i")
            val gameType = sMeta.optString("gameType", "").uppercase()
            val gamesArr = sObj.optJSONArray("games") ?: JSONArray()
            if (gamesArr.length() == 0) continue

            val firstGame = gamesArr.optJSONObject(0) ?: continue
            val gType = gameType.ifBlank { firstGame.optString("gameType", "F").uppercase() }
            val roundCode = when (gType) {
                "F", "C" -> "WC"
                "D" -> "DS"
                "L" -> "CS"
                "W" -> "WS"
                else -> "PS"
            }
            val descRaw = firstGame.optString("seriesDescription", "").ifBlank {
                when (roundCode) {
                    "WC" -> "Wild Card Series"
                    "DS" -> "Division Series"
                    "CS" -> "Championship Series"
                    "WS" -> "World Series"
                    else -> "Postseason Series"
                }
            }
            val leagueCode = when {
                roundCode == "WS" -> "MLB"
                sId.startsWith("AL", ignoreCase = true) || descRaw.contains("AL ", ignoreCase = true) || descRaw.contains("American", ignoreCase = true) -> "AL"
                sId.startsWith("NL", ignoreCase = true) || descRaw.contains("NL ", ignoreCase = true) || descRaw.contains("National", ignoreCase = true) -> "NL"
                else -> {
                    val lgId = firstGame.optJSONObject("teams")?.optJSONObject("home")?.optJSONObject("team")?.optJSONObject("league")?.optInt("id", 0) ?: 0
                    if (lgId == 103) "AL" else if (lgId == 104) "NL" else "MLB"
                }
            }
            val bestOf = firstGame.optInt("gamesInSeries", when (roundCode) {
                "WC" -> 3
                "DS" -> 5
                else -> 7
            }).coerceAtLeast(1)
            val winsToClinch = (bestOf / 2) + 1

            var teamAId = 0
            var teamAName = "TBD"
            var teamAAbbr = "TBD"
            var teamBId = 0
            var teamBName = "TBD"
            var teamBAbbr = "TBD"
            var winsA = 0
            var winsB = 0
            var latestPk = 0L
            var anyLive = false

            for (gIdx in 0 until gamesArr.length()) {
                val g = gamesArr.optJSONObject(gIdx) ?: continue
                val tms = g.optJSONObject("teams") ?: continue
                val awSide = tms.optJSONObject("away") ?: continue
                val hmSide = tms.optJSONObject("home") ?: continue
                val awTm = awSide.optJSONObject("team") ?: continue
                val hmTm = hmSide.optJSONObject("team") ?: continue
                val awId = awTm.optInt("id", 0)
                val hmId = hmTm.optInt("id", 0)
                if (teamAId == 0 && awId > 0) {
                    teamAId = awId
                    teamAName = awTm.optString("name", "Club")
                    teamAAbbr = awTm.optString("abbreviation", teamAName.take(3).uppercase())
                }
                if (teamBId == 0 && hmId > 0 && hmId != teamAId) {
                    teamBId = hmId
                    teamBName = hmTm.optString("name", "Club")
                    teamBAbbr = hmTm.optString("abbreviation", teamBName.take(3).uppercase())
                } else if (teamBId == 0 && awId > 0 && awId != teamAId) {
                    teamBId = awId
                    teamBName = awTm.optString("name", "Club")
                    teamBAbbr = awTm.optString("abbreviation", teamBName.take(3).uppercase())
                }

                val st = g.optJSONObject("status")?.optString("abstractGameState", "Preview").orEmpty()
                val pk = g.optLong("gamePk", 0L)
                if (st.equals("Live", ignoreCase = true)) {
                    anyLive = true
                    if (pk > 0L) latestPk = pk
                } else if (st.equals("Final", ignoreCase = true)) {
                    if (pk > 0L) latestPk = pk
                    val awWin = awSide.optBoolean("isWinner", awSide.optInt("score", 0) > hmSide.optInt("score", 0))
                    val winId = if (awWin) awId else hmId
                    if (winId == teamAId) winsA += 1 else if (winId == teamBId) winsB += 1
                } else if (latestPk == 0L && pk > 0L) {
                    latestPk = pk
                }
            }

            if (teamAId == 0 && teamBId == 0) continue

            val winnerId = when {
                winsA >= winsToClinch -> teamAId
                winsB >= winsToClinch -> teamBId
                else -> 0
            }
            val statusBadge = when {
                winnerId == teamAId -> "$teamAAbbr WINS $winsA-$winsB"
                winnerId == teamBId -> "$teamBAbbr WINS $winsB-$winsA"
                anyLive -> "● LIVE SERIES ($winsA-$winsB)"
                winsA > 0 || winsB > 0 -> {
                    when {
                        winsA > winsB -> "$teamAAbbr LEADS $winsA-$winsB"
                        winsB > winsA -> "$teamBAbbr LEADS $winsB-$winsA"
                        else -> "TIED $winsA-$winsB"
                    }
                }
                else -> "BEST OF $bestOf"
            }

            nodes.add(
                ProPostseasonSeriesNode(
                    seriesId = sId,
                    roundCode = roundCode,
                    roundTitle = if (leagueCode in setOf("AL", "NL") && !descRaw.startsWith(leagueCode)) "$leagueCode $descRaw" else descRaw,
                    leagueCode = leagueCode,
                    bestOf = bestOf,
                    topMlbId = teamAId,
                    topAbbr = teamAAbbr,
                    topName = teamAName,
                    topColorHex = colorForTeamId(teamAId),
                    topWins = winsA,
                    bottomMlbId = teamBId,
                    bottomAbbr = teamBAbbr,
                    bottomName = teamBName,
                    bottomColorHex = colorForTeamId(teamBId),
                    bottomWins = winsB,
                    statusBadge = statusBadge,
                    winnerMlbId = winnerId,
                    latestGamePk = latestPk,
                )
            )
        }

        val roundOrder = mapOf("WS" to 0, "CS" to 1, "DS" to 2, "WC" to 3)
        val sorted = nodes.sortedWith(
            compareBy<ProPostseasonSeriesNode> { roundOrder[it.roundCode] ?: 9 }
                .thenBy { if (it.leagueCode == "NL") 0 else 1 }
                .thenBy { it.seriesId }
        )
        return ProPostseasonBracket(
            seasonYear = seasonYear,
            isLivePostseason = isLivePostseason,
            seriesList = sorted,
        )
    }

    fun fetchMlbPostseasonBracket(requestedYear: Int = LocalDate.now().year): Result<ProPostseasonBracket> = runCatching {
        var resolvedYear = requestedYear
        var json = runCatching {
            getJson("$BASE_URL/schedule/postseason/series?season=$requestedYear&hydrate=team,linescore")
        }.getOrNull() ?: JSONObject()
        var parsed = parsePostseasonSeriesJson(json, resolvedYear, isLivePostseason = true)
        if (parsed.seriesList.isEmpty()) {
            resolvedYear = requestedYear - 1
            json = getJson("$BASE_URL/schedule/postseason/series?season=$resolvedYear&hydrate=team,linescore")
            parsed = parsePostseasonSeriesJson(json, resolvedYear, isLivePostseason = false)
        }
        parsed
    }

    fun parseAwardRaceStatsJson(
        json: JSONObject,
        categoryCode: String,
        categoryTitle: String,
        isPitching: Boolean,
    ): ProStatLeaderCategory {
        val splits = json.optJSONArray("stats")
            ?.optJSONObject(0)
            ?.optJSONArray("splits")
            ?: JSONArray()
        val entries = mutableListOf<ProStatLeaderEntry>()
        for (i in 0 until splits.length()) {
            val row = splits.optJSONObject(i) ?: continue
            val person = row.optJSONObject("player") ?: row.optJSONObject("person") ?: continue
            val tm = row.optJSONObject("team")
            val st = row.optJSONObject("stat") ?: continue
            val tmId = tm?.optInt("id", 0) ?: 0
            val tmAbbr = tm?.optString("abbreviation", "").orEmpty()
                .ifBlank { Presets.OFFLINE_MLB_30.find { it.mlbId == tmId }?.abbr.orEmpty() }
            val valSummary = if (isPitching) {
                "${st.optString("era", "—")} ERA • ${st.optInt("strikeOuts", 0)} K"
            } else {
                "${st.optString("ops", "—")} OPS • ${st.optInt("homeRuns", 0)} HR"
            }
            entries.add(
                ProStatLeaderEntry(
                    rank = row.optInt("rank", i + 1),
                    mlbPersonId = person.optInt("id", 0),
                    playerName = person.optString("fullName", "Player"),
                    teamMlbId = tmId,
                    teamAbbr = tmAbbr,
                    colorHex = colorForTeamId(tmId),
                    value = valSummary,
                )
            )
            if (entries.size >= 8) break
        }
        return ProStatLeaderCategory(
            code = categoryCode,
            title = categoryTitle,
            leaders = entries,
        )
    }

    fun fetchMlbAwardRaceLeaderboards(requestedYear: Int = LocalDate.now().year): Result<List<ProStatLeaderCategory>> = runCatching {
        val specs = listOf(
            Triple("mvp_nl", "NL MVP Race", "$BASE_URL/stats?stats=season&group=hitting&leagueId=104&playerPool=QUALIFIED&sortStat=onBasePlusSlugging&order=desc&limit=8") to false,
            Triple("mvp_al", "AL MVP Race", "$BASE_URL/stats?stats=season&group=hitting&leagueId=103&playerPool=QUALIFIED&sortStat=onBasePlusSlugging&order=desc&limit=8") to false,
            Triple("cy_nl", "NL Cy Young Race", "$BASE_URL/stats?stats=season&group=pitching&leagueId=104&playerPool=QUALIFIED&sortStat=earnedRunAverage&order=asc&limit=8") to true,
            Triple("cy_al", "AL Cy Young Race", "$BASE_URL/stats?stats=season&group=pitching&leagueId=103&playerPool=QUALIFIED&sortStat=earnedRunAverage&order=asc&limit=8") to true,
        )
        var resolvedYear = requestedYear
        val firstTest = runCatching { getJson("${specs[0].first.third}&season=$requestedYear") }.getOrNull()
        val hasCurrent = (firstTest?.optJSONArray("stats")?.optJSONObject(0)?.optJSONArray("splits")?.length() ?: 0) > 0
        if (!hasCurrent) resolvedYear = requestedYear - 1
        val yrTag = if (resolvedYear != requestedYear) " ($resolvedYear)" else ""

        specs.mapNotNull { (meta, isPitch) ->
            val (code, baseTitle, baseUrl) = meta
            val j = runCatching { getJson("$baseUrl&season=$resolvedYear") }.getOrNull() ?: return@mapNotNull null
            parseAwardRaceStatsJson(j, code, "$baseTitle$yrTag", isPitch).takeIf { it.leaders.isNotEmpty() }
        }
    }
}
