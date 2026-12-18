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

object MlbStatsClient {

    private const val BASE_URL = "https://statsapi.mlb.com/api/v1"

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
            setRequestProperty("User-Agent", "DiamondScorekeeper-Android/5.0.0")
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
            val normPos = when (rawPos) {
                "RHS", "LHS", "RHR", "LHR", "SP", "RP", "CP", "P" -> "P"
                "TWP" -> "DH"
                "OF" -> "CF"
                "IF" -> "2B"
                "UTL" -> "LF"
                else -> rawPos
            }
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

        // Order everyday position players first so default lineup slots 1-9 are ready to play, followed by pitchers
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
}
