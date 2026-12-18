package com.chadgeist.diamondscorekeeper.network

import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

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
) {
    fun recommendedPresetId(): String = when {
        sportId == 1 && gameType in setOf("F", "D", "L", "W") -> "mlb-postseason"
        sportId == 1 -> "mlb-regular"
        scheduledInnings == 7 -> "milb-7inn-dh"
        else -> "milb-9inn"
    }
}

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
        val url = "$BASE_URL/schedule?sportIds=1,11,12,13,14&date=$dateIso&hydrate=team,probablePitcher,lineups,venue"
        val json = getJson(url)
        val datesArr = json.optJSONArray("dates") ?: JSONArray()
        val gamesList = mutableListOf<ScheduledProGame>()

        for (d in 0 until datesArr.length()) {
            val dateObj = datesArr.optJSONObject(d) ?: continue
            val gArr = dateObj.optJSONArray("games") ?: continue
            for (gIdx in 0 until gArr.length()) {
                val g = gArr.optJSONObject(gIdx) ?: continue
                val gamePk = g.optLong("gamePk", 0L)
                val gameType = g.optString("gameType", "R")
                val schedInn = g.optInt("scheduledInnings", 9).coerceAtLeast(7)
                val statusTxt = g.optJSONObject("status")?.optString("detailedState", "Scheduled") ?: "Scheduled"
                val venue = g.optJSONObject("venue")?.optString("name", "") ?: ""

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

                val awayProb = awaySide.optJSONObject("probablePitcher")
                val homeProb = homeSide.optJSONObject("probablePitcher")

                val lineupsObj = g.optJSONObject("lineups")
                val awayPosted = parsePostedLineup(lineupsObj?.optJSONArray("awayPlayers"))
                val homePosted = parsePostedLineup(lineupsObj?.optJSONArray("homePlayers"))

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
}
