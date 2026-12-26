package com.chadgeist.diamondscorekeeper.network

import com.chadgeist.diamondscorekeeper.domain.PaPitchDot
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.SavantZoneCell
import com.chadgeist.diamondscorekeeper.domain.SavantZoneHeatmap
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
)

data class ProDivisionStandings(
    val divisionName: String,
    val leagueCode: String, // "NL" | "AL"
    val teams: List<ProStandingTeamRow>,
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
            awayRuns = lsAway?.optInt("runs", 0) ?: 0,
            awayHits = lsAway?.optInt("hits", 0) ?: 0,
            awayErrors = lsAway?.optInt("errors", 0) ?: 0,
            homeMlbId = homeId,
            homeName = homeGd?.optString("name", "Home").orEmpty(),
            homeAbbr = homeAbbr,
            homeColorHex = homeCol,
            homeRuns = lsHome?.optInt("runs", 0) ?: 0,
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
     * Live MLB Division & Wild Card Standings (auto-falls back to prior completed season in winter/pre-Opening Day).
     */
    fun fetchMlbStandings(requestedYear: Int = LocalDate.now().year): Result<List<ProDivisionStandings>> = runCatching {
        var resolvedYear = requestedYear
        var json = getJson("$BASE_URL/standings?leagueId=103,104&season=$requestedYear&standingsTypes=regularSeason&hydrate=team,division")
        var records = json.optJSONArray("records") ?: JSONArray()
        if (records.length() == 0) {
            resolvedYear = requestedYear - 1
            json = getJson("$BASE_URL/standings?leagueId=103,104&season=$resolvedYear&standingsTypes=regularSeason&hydrate=team,division")
            records = json.optJSONArray("records") ?: JSONArray()
        }

        val divisions = mutableListOf<ProDivisionStandings>()
        for (i in 0 until records.length()) {
            val rec = records.optJSONObject(i) ?: continue
            val divObj = rec.optJSONObject("division")
            val rawDivName = divObj?.optString("nameShort")
                ?: divObj?.optString("name", "Division")
                ?: "Division"
            val divName = if (resolvedYear != requestedYear) "$rawDivName ($resolvedYear Final)" else rawDivName
            val lgId = rec.optJSONObject("league")?.optInt("id", 104) ?: 104
            val lgCode = if (lgId == 103) "AL" else "NL"
            val trArr = rec.optJSONArray("teamRecords") ?: JSONArray()
            val rows = mutableListOf<ProStandingTeamRow>()

            for (tIdx in 0 until trArr.length()) {
                val tr = trArr.optJSONObject(tIdx) ?: continue
                val tm = tr.optJSONObject("team") ?: continue
                val mlbId = tm.optInt("id", 0)
                val splitArr = tr.optJSONObject("records")?.optJSONArray("splitRecords") ?: JSONArray()
                var l10 = "—"
                for (s in 0 until splitArr.length()) {
                    val sp = splitArr.optJSONObject(s) ?: continue
                    if (sp.optString("type") == "lastTen") {
                        l10 = "${sp.optInt("wins", 0)}-${sp.optInt("losses", 0)}"
                        break
                    }
                }
                rows.add(
                    ProStandingTeamRow(
                        mlbId = mlbId,
                        teamName = tm.optString("name", "Club"),
                        abbr = tm.optString("abbreviation", tm.optString("name", "CLB").take(3).uppercase()),
                        colorHex = colorForTeamId(mlbId),
                        wins = tr.optInt("wins", 0),
                        losses = tr.optInt("losses", 0),
                        pct = tr.optString("winningPercentage", ".000"),
                        gb = tr.optString("gamesBack", "-"),
                        wcGb = tr.optString("wildCardGamesBack", "-"),
                        streak = tr.optJSONObject("streak")?.optString("streakCode", "—") ?: "—",
                        last10 = l10,
                        runDiff = tr.optInt("runDifferential", 0),
                    )
                )
            }
            if (rows.isNotEmpty()) {
                divisions.add(ProDivisionStandings(divName, lgCode, rows))
            }
        }
        divisions.sortedWith(compareBy<ProDivisionStandings> { if (it.leagueCode == "NL") 0 else 1 }.thenBy { it.divisionName })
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
}
