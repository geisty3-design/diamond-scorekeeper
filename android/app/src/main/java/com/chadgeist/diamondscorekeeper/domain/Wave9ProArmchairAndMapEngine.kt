package com.chadgeist.diamondscorekeeper.domain

import com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.PinnedOfflineProBoxScore
import com.chadgeist.diamondscorekeeper.network.ProClubRosterStatusReport
import com.chadgeist.diamondscorekeeper.network.ProFarmStandoutPlayer
import com.chadgeist.diamondscorekeeper.network.ProGameCenterDetail
import com.chadgeist.diamondscorekeeper.network.ProProspectWatchLiveLine
import com.chadgeist.diamondscorekeeper.network.ProStatcastBattedBallRow
import com.chadgeist.diamondscorekeeper.network.ProStatcastPitchArsenalRow
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.Locale

// =============================================================================
// v28.4.0 WAVE 9: PRO HUB "ARMCHAIR GM" SANDBOX, 3-DAY BULLPEN FATIGUE MATRIX,
//                VECTOR US & PENNSYLVANIA BALLPARK MAP, STATCAST LEADERBOARD,
//                HISTORICAL RIVALRY / POSTSEASON SERIES & MORNING BRIEFING
// =============================================================================

data class ArmchairGmPlayerSlot(
    val mlbPersonId: Int,
    val jerseyNumber: String,
    val fullName: String,
    val pos: String,
    val bats: String, // "L" | "R" | "S"
    val levelBadge: String, // "MLB" | "40-MAN" | "AAA" | "AA"
    val opsOrMetricText: String = "—",
)

data class ArmchairGmSandboxEvaluation(
    val orgMlbId: Int,
    val clubName: String,
    val clubAbbr: String,
    val lineup9: List<ArmchairGmPlayerSlot>,
    val benchAndReservePool: List<ArmchairGmPlayerSlot>,
    val leftHandedCount: Int,
    val rightHandedCount: Int,
    val switchHitterCount: Int,
    val platoonAlternationPct: Int,
    val platoonBalanceHeadline: String,
    val trackedOpsAverageText: String, // "—" if no OPS values loaded
    val shareableLineupCard: String,
)

data class ProReliever3DayFatigueRow(
    val mlbPersonId: Int,
    val fullName: String,
    val jerseyNumber: String,
    val teamAbbr: String,
    val pitchesDayMinus1: Int,
    val pitchesDayMinus2: Int,
    val pitchesDayMinus3: Int,
    val appearances3d: Int,
    val totalPitches3d: Int,
    val availabilityCode: String, // "FRESH" | "AVAILABLE" | "CAUTION" | "REST_NEEDED"
    val availabilityBadge: String,
    val detailNote: String,
)

data class BallparkMapPin(
    val venueId: String,
    val homeMlbId: Int,
    val ballparkName: String,
    val clubName: String,
    val cityState: String,
    val levelBadge: String, // "MLB" | "AAA" | "AA" | "IND/LLWS"
    val dimensionsText: String,
    val signatureWallNote: String,
    val latDeg: Double,
    val lonDeg: Double,
    val usNormX: Float,
    val usNormY: Float,
    val isKeystonePa: Boolean,
    val paNormX: Float,
    val paNormY: Float,
    val isVisited: Boolean,
    val visitedDate: String = "",
)

data class StatcastFastPitchHighlight(
    val pitcherName: String,
    val teamAbbr: String,
    val pitchTypeName: String,
    val maxMphVal: Double,
    val maxMphText: String,
    val avgSpinRpmText: String,
    val whiffPctText: String,
)

data class StatcastDailyPhysicsLeaderboard(
    val gamesSampledCount: Int,
    val longestHomeRuns: List<ProStatcastBattedBallRow>,
    val barrels110Plus: List<ProStatcastBattedBallRow>,
    val fastestPitches100Plus: List<StatcastFastPitchHighlight>,
    val emptyStateNote: String,
)

data class HistoricalPostseasonSeriesEntry(
    val id: String,
    val year: Int,
    val roundBadge: String, // "World Series" | "NLCS" | "ALCS" | "NLDS" | "Keystone Rivalry"
    val winnerClub: String,
    val loserClub: String,
    val seriesResult: String,
    val heroOrMvp: String,
    val iconicMomentNote: String,
    val isKeystonePaFeatured: Boolean,
)

data class MorningCoffeeBriefingCard(
    val dateIso: String,
    val headline: String,
    val completedFinalsLines: List<String>,
    val liveActionLines: List<String>,
    val todayProbableLines: List<String>,
    val farmWatchLines: List<String>,
    val ballparkPassportSummary: String,
    val shareableDigestText: String,
)

object Wave9ProArmchairAndMapEngine {

    private val PITCHER_POS_SET = setOf("P", "SP", "RP", "CL", "RHP", "LHP")

    /**
     * 9.1 Builds an isolated Pro Hub "Armchair GM" 26-Man & AAA Call-Up Lineup Sandbox
     * (never writes or pollutes youth Clubhouse rosters).
     */
    fun buildInitialArmchairPool(
        orgMlbId: Int,
        rosterReport: ProClubRosterStatusReport?,
        farmStandouts: List<ProFarmStandoutPlayer>,
        syncedProTeam: TeamModel? = null,
    ): Pair<List<ArmchairGmPlayerSlot>, List<ArmchairGmPlayerSlot>> {
        val candidates = mutableListOf<ArmchairGmPlayerSlot>()

        if (rosterReport != null && rosterReport.mlbTeamId == orgMlbId) {
            rosterReport.activePlayers
                .filter { it.pos.uppercase() !in PITCHER_POS_SET }
                .forEach { p ->
                    val bats = p.batsThrows.substringBefore("/").trim().uppercase().takeIf { it in setOf("L", "R", "S") } ?: "R"
                    candidates.add(
                        ArmchairGmPlayerSlot(
                            mlbPersonId = p.mlbPersonId,
                            jerseyNumber = p.jerseyNumber.ifBlank { "—" },
                            fullName = p.fullName,
                            pos = p.pos.ifBlank { "UTIL" },
                            bats = bats,
                            levelBadge = "MLB",
                            opsOrMetricText = "Active 26",
                        )
                    )
                }
            rosterReport.fortyManReservePlayers
                .filter { it.pos.uppercase() !in PITCHER_POS_SET }
                .forEach { p ->
                    val bats = p.batsThrows.substringBefore("/").trim().uppercase().takeIf { it in setOf("L", "R", "S") } ?: "R"
                    candidates.add(
                        ArmchairGmPlayerSlot(
                            mlbPersonId = p.mlbPersonId,
                            jerseyNumber = p.jerseyNumber.ifBlank { "—" },
                            fullName = p.fullName,
                            pos = p.pos.ifBlank { "UTIL" },
                            bats = bats,
                            levelBadge = "40-MAN",
                            opsOrMetricText = "40-Man Option",
                        )
                    )
                }
        } else if (syncedProTeam != null) {
            syncedProTeam.players
                .filter { it.primaryPos.uppercase() !in PITCHER_POS_SET }
                .forEachIndexed { idx, pl ->
                    candidates.add(
                        ArmchairGmPlayerSlot(
                            mlbPersonId = pl.id.filter(Char::isDigit).take(7).toIntOrNull() ?: (9000 + idx),
                            jerseyNumber = pl.number.ifBlank { "—" },
                            fullName = pl.name,
                            pos = pl.primaryPos.ifBlank { "UTIL" },
                            bats = pl.bats.uppercase().takeIf { it in setOf("L", "R", "S") } ?: "R",
                            levelBadge = "MLB",
                            opsOrMetricText = "Synced Club",
                        )
                    )
                }
        }

        // Append real farm hitting standouts (AAA IronPigs / AA Fightin Phils / AA Curve etc.) for 1-tap call-ups
        farmStandouts
            .filter { it.category.equals("HITTING", ignoreCase = true) && it.pos.uppercase() !in PITCHER_POS_SET }
            .forEach { fp ->
                if (candidates.none { it.mlbPersonId == fp.mlbPersonId || it.fullName.equals(fp.fullName, ignoreCase = true) }) {
                    val opsExtract = Regex("OPS\\s*([0-9]\\.[0-9]{3}|\\.[0-9]{3})").find(fp.statLine)?.groupValues?.getOrNull(1)
                        ?: fp.primaryMetricLabel.ifBlank { fp.statLine.take(18) }
                    candidates.add(
                        ArmchairGmPlayerSlot(
                            mlbPersonId = fp.mlbPersonId,
                            jerseyNumber = fp.affiliateAbbr,
                            fullName = fp.fullName,
                            pos = fp.pos.ifBlank { "OF" },
                            bats = "R",
                            levelBadge = fp.levelCode.ifBlank { "AAA" },
                            opsOrMetricText = opsExtract.ifBlank { "—" },
                        )
                    )
                }
            }

        val distinct = candidates.distinctBy { "${it.mlbPersonId}_${it.fullName.lowercase()}" }
        val lineup9 = distinct.take(9)
        val bench = distinct.drop(9)
        return lineup9 to bench
    }

    fun autoAlternatePlatoonOrder(slots: List<ArmchairGmPlayerSlot>): List<ArmchairGmPlayerSlot> {
        if (slots.size <= 2) return slots
        val lefties = ArrayDeque(slots.filter { it.bats == "L" })
        val righties = ArrayDeque(slots.filter { it.bats == "R" })
        val switches = ArrayDeque(slots.filter { it.bats !in setOf("L", "R") })
        val ordered = mutableListOf<ArmchairGmPlayerSlot>()
        var preferLeft = lefties.size >= righties.size

        while (lefties.isNotEmpty() || righties.isNotEmpty() || switches.isNotEmpty()) {
            val next = if (preferLeft) {
                lefties.removeFirstOrNull() ?: switches.removeFirstOrNull() ?: righties.removeFirstOrNull()
            } else {
                righties.removeFirstOrNull() ?: switches.removeFirstOrNull() ?: lefties.removeFirstOrNull()
            }
            if (next != null) ordered.add(next)
            preferLeft = !preferLeft
        }
        return ordered
    }

    fun evaluateArmchairLineup(
        orgMlbId: Int,
        clubName: String,
        clubAbbr: String,
        lineup9: List<ArmchairGmPlayerSlot>,
        benchPool: List<ArmchairGmPlayerSlot>,
    ): ArmchairGmSandboxEvaluation {
        val lCount = lineup9.count { it.bats == "L" }
        val rCount = lineup9.count { it.bats == "R" }
        val sCount = lineup9.count { it.bats == "S" }

        var alternations = 0
        val pairs = (lineup9.size - 1).coerceAtLeast(0)
        for (i in 0 until pairs) {
            val a = lineup9[i].bats
            val b = lineup9[i + 1].bats
            if (a == "S" || b == "S" || a != b) {
                alternations += 1
            }
        }
        val altPct = if (pairs > 0) ((alternations * 100) / pairs) else 0
        val balanceHeadline = when {
            lineup9.isEmpty() -> "Tap 'Sync 26-Man & Farm' to load live roster into Armchair GM Sandbox"
            altPct >= 75 -> "Elite 3-Batter-Minimum Protection ($altPct% L/R/S Alternation)"
            altPct >= 50 -> "Balanced Platoon Zig-Zag ($altPct% L/R/S Alternation)"
            else -> "Same-Handed Pocket Alert ($altPct% Alternation — vulnerable to specialist reliever)"
        }

        val parsedOps = lineup9.mapNotNull { slot ->
            Regex("([01]?\\.[0-9]{3})").find(slot.opsOrMetricText)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        }
        val avgOpsText = if (parsedOps.isNotEmpty()) {
            String.format(Locale.US, "%.3f", parsedOps.average())
        } else {
            "—"
        }

        val cardText = buildString {
            appendLine("⚾ ARMCHAIR GM SANDBOX — ${clubName.uppercase()} ($clubAbbr)")
            appendLine("Platoon Mix: ${lCount}L / ${rCount}R / ${sCount}S • Alternation: $altPct%")
            lineup9.forEachIndexed { idx, p ->
                appendLine("${idx + 1}. ${p.fullName} (${p.bats}) — ${p.pos} [${p.levelBadge}]")
            }
        }.trim()

        return ArmchairGmSandboxEvaluation(
            orgMlbId = orgMlbId,
            clubName = clubName,
            clubAbbr = clubAbbr,
            lineup9 = lineup9,
            benchAndReservePool = benchPool,
            leftHandedCount = lCount,
            rightHandedCount = rCount,
            switchHitterCount = sCount,
            platoonAlternationPct = altPct,
            platoonBalanceHeadline = balanceHeadline,
            trackedOpsAverageText = avgOpsText,
            shareableLineupCard = cardText,
        )
    }

    /**
     * 9.2 Computes the Pro Bullpen "Last 3 Days Pitched" (`D-1 / D-2 / D-3`) Fatigue & Availability Matrix
     * strictly from real completed game pitcher lines + optional active bullpen roster.
     */
    fun buildBullpenThreeDayFatigueMatrix(
        teamMlbId: Int,
        teamAbbr: String,
        dayMinus1Pitchers: Map<Int, Triple<String, String, Int>>, // personId -> (name, jersey, pitches)
        dayMinus2Pitchers: Map<Int, Triple<String, String, Int>>,
        dayMinus3Pitchers: Map<Int, Triple<String, String, Int>>,
        rosterReport: ProClubRosterStatusReport? = null,
    ): List<ProReliever3DayFatigueRow> {
        val allIds = linkedSetOf<Int>()
        rosterReport?.takeIf { it.mlbTeamId == teamMlbId }?.activePlayers
            ?.filter { it.pos.uppercase() in PITCHER_POS_SET }
            ?.forEach { allIds.add(it.mlbPersonId) }
        allIds.addAll(dayMinus1Pitchers.keys)
        allIds.addAll(dayMinus2Pitchers.keys)
        allIds.addAll(dayMinus3Pitchers.keys)

        val rosterMap = rosterReport?.activePlayers?.associateBy { it.mlbPersonId }.orEmpty()

        return allIds.map { pid ->
            val rInfo = rosterMap[pid]
            val d1 = dayMinus1Pitchers[pid]
            val d2 = dayMinus2Pitchers[pid]
            val d3 = dayMinus3Pitchers[pid]
            val name = rInfo?.fullName ?: d1?.first ?: d2?.first ?: d3?.first ?: "Pitcher #$pid"
            val jersey = rInfo?.jerseyNumber?.ifBlank { null }
                ?: d1?.second?.ifBlank { null }
                ?: d2?.second?.ifBlank { null }
                ?: d3?.second?.ifBlank { "—" }
                ?: "—"

            val p1 = d1?.third ?: 0
            val p2 = d2?.third ?: 0
            val p3 = d3?.third ?: 0
            val apps = listOf(d1 != null, d2 != null, d3 != null).count { it }
            val total3d = p1 + p2 + p3
            val backToBack = d1 != null && d2 != null

            val (code, badge, note) = when {
                apps == 3 || backToBack || p1 >= 30 || total3d >= 45 -> Triple(
                    "REST_NEEDED",
                    "🔴 Rest Needed",
                    when {
                        apps == 3 -> "Worked 3 straight days ($total3d pitches)"
                        backToBack -> "Back-to-back D-1 ($p1 P) & D-2 ($p2 P)"
                        p1 >= 30 -> "High yesterday workload ($p1 pitches D-1)"
                        else -> "$total3d total pitches over last 3 days"
                    },
                )
                d1 != null || apps == 2 || p2 >= 28 -> Triple(
                    "CAUTION",
                    "🟡 Warm Caution",
                    if (d1 != null) "Pitched yesterday ($p1 P); monitor back-to-back" else "Worked 2 of last 3 days ($total3d P)",
                )
                apps == 0 -> Triple(
                    "FRESH",
                    "🟢 Fresh (0 P)",
                    "0 appearances in last 3 days — full bullpen availability",
                )
                else -> Triple(
                    "AVAILABLE",
                    "🟢 Available",
                    "Rested yesterday ($total3d P across last 3 days)",
                )
            }

            ProReliever3DayFatigueRow(
                mlbPersonId = pid,
                fullName = name,
                jerseyNumber = jersey,
                teamAbbr = teamAbbr,
                pitchesDayMinus1 = p1,
                pitchesDayMinus2 = p2,
                pitchesDayMinus3 = p3,
                appearances3d = apps,
                totalPitches3d = total3d,
                availabilityCode = code,
                availabilityBadge = badge,
                detailNote = note,
            )
        }.sortedWith(
            compareByDescending<ProReliever3DayFatigueRow> { it.totalPitches3d }
                .thenBy { it.fullName }
        )
    }

    /**
     * Fetches the real 3-day (`D-1`, `D-2`, `D-3`) pitching boxscore appearances for an MLB/MiLB club
     * directly from the official `statsapi.mlb.com` schedule+boxscore endpoint.
     */
    fun fetchClubThreeDayBullpenMatrixFromMlbApi(
        mlbTeamId: Int,
        teamAbbr: String,
        referenceDateIso: String = ScoreEngine.todayIso(),
        rosterReport: ProClubRosterStatusReport? = null,
    ): List<ProReliever3DayFatigueRow> {
        val refDate = runCatching { LocalDate.parse(referenceDateIso) }.getOrElse { LocalDate.now() }
        val d1Iso = refDate.minusDays(1).toString()
        val d2Iso = refDate.minusDays(2).toString()
        val d3Iso = refDate.minusDays(3).toString()

        val d1Map = linkedMapOf<Int, Triple<String, String, Int>>()
        val d2Map = linkedMapOf<Int, Triple<String, String, Int>>()
        val d3Map = linkedMapOf<Int, Triple<String, String, Int>>()

        runCatching {
            val urlStr =
                "https://statsapi.mlb.com/api/v1/schedule?sportId=1,11,12,13,14&teamId=$mlbTeamId&startDate=$d3Iso&endDate=$d1Iso&hydrate=boxscore"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 9000
                readTimeout = 9000
                requestMethod = "GET"
            }
            val raw = BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
            val root = JSONObject(raw)
            val datesArr = root.optJSONArray("dates")
            if (datesArr != null) {
                for (di in 0 until datesArr.length()) {
                    val dObj = datesArr.optJSONObject(di) ?: continue
                    val dateStr = dObj.optString("date", "")
                    val targetBucket = when (dateStr) {
                        d1Iso -> d1Map
                        d2Iso -> d2Map
                        d3Iso -> d3Map
                        else -> null
                    } ?: continue

                    val gamesArr = dObj.optJSONArray("games") ?: continue
                    for (gi in 0 until gamesArr.length()) {
                        val gObj = gamesArr.optJSONObject(gi) ?: continue
                        val boxTeams = gObj.optJSONObject("boxscore")?.optJSONObject("teams") ?: continue
                        val awayTeamObj = boxTeams.optJSONObject("away")
                        val homeTeamObj = boxTeams.optJSONObject("home")
                        val mySideObj = when {
                            awayTeamObj?.optJSONObject("team")?.optInt("id") == mlbTeamId -> awayTeamObj
                            homeTeamObj?.optJSONObject("team")?.optInt("id") == mlbTeamId -> homeTeamObj
                            else -> null
                        } ?: continue

                        val pitchersOrder = mySideObj.optJSONArray("pitchers") ?: continue
                        val playersDict = mySideObj.optJSONObject("players") ?: continue
                        // Skip index 0 if >1 pitcher and starter threw >= 4.0 IP so bullpen focus stays sharp,
                        // or include relievers + short-outing arms (index >= 1, or all arms with pitches > 0)
                        for (pi in 0 until pitchersOrder.length()) {
                            val pid = pitchersOrder.optInt(pi, 0)
                            if (pid <= 0) continue
                            val pNode = playersDict.optJSONObject("ID$pid") ?: continue
                            val fullName = pNode.optJSONObject("person")?.optString("fullName", "Pitcher").orEmpty()
                            val jersey = pNode.optString("jerseyNumber", "")
                            val pStats = pNode.optJSONObject("stats")?.optJSONObject("pitching") ?: continue
                            val ipStr = pStats.optString("inningsPitched", "0.0")
                            val pitches = pStats.optInt("numberOfPitches", pStats.optInt("pitchesThrown", 0))
                            // Include all relievers (pi >= 1) plus any opener/short starter (< 4.0 IP)
                            val fullInn = ipStr.substringBefore(".").toIntOrNull() ?: 0
                            if (pi >= 1 || fullInn < 4) {
                                val prev = targetBucket[pid]?.third ?: 0
                                targetBucket[pid] = Triple(fullName, jersey, prev + pitches)
                            }
                        }
                    }
                }
            }
        }

        return buildBullpenThreeDayFatigueMatrix(
            teamMlbId = mlbTeamId,
            teamAbbr = teamAbbr,
            dayMinus1Pitchers = d1Map,
            dayMinus2Pitchers = d2Map,
            dayMinus3Pitchers = d3Map,
            rosterReport = rosterReport,
        )
    }

    // Verified Geographic Coordinates (Lat °N, Lon °W negative) for all 30 MLB + 8 PA MiLB/LLWS Ballparks
    private val BALLPARK_GEO_COORDS: Map<String, Pair<Double, Double>> = mapOf(
        // Keystone State PA MLB, MiLB & Williamsport Parks (10 Total PA Pins!)
        "mlb_phi" to (39.9061 to -75.1665),  // Citizens Bank Park — Philadelphia, PA
        "mlb_pit" to (40.4469 to -80.0057),  // PNC Park — Pittsburgh, PA
        "milb_lhv" to (40.6258 to -75.4525), // Coca-Cola Park — Allentown, PA
        "milb_alt" to (40.4718 to -78.3935), // PeoplesNatural Gas Field — Altoona, PA
        "milb_rea" to (40.3652 to -75.9336), // FirstEnergy Stadium — Reading, PA
        "milb_hbg" to (40.2564 to -76.8897), // FNB Field — Harrisburg, PA (City Island)
        "milb_swb" to (41.3601 to -75.6841), // PNC Field — Moosic / Scranton, PA
        "milb_eri" to (42.1257 to -80.0817), // UPMC Park — Erie, PA
        "milb_lan" to (40.0472 to -76.3119), // Penn Medicine Park — Lancaster, PA
        "ll_wms" to (41.2289 to -76.9806),   // Howard J. Lamade Stadium — South Williamsport, PA
        // Remaining 28 MLB Ballparks
        "mlb_az" to (33.4453 to -112.0667),
        "mlb_atl" to (33.8908 to -84.4678),
        "mlb_bal" to (39.2838 to -76.6217),
        "mlb_bos" to (42.3467 to -71.0972),
        "mlb_chc" to (41.9484 to -87.6553),
        "mlb_cws" to (41.8299 to -87.6338),
        "mlb_cin" to (39.0974 to -84.5071),
        "mlb_cle" to (41.4962 to -81.6852),
        "mlb_col" to (39.7559 to -104.9942),
        "mlb_det" to (42.3390 to -83.0485),
        "mlb_hou" to (29.7573 to -95.3555),
        "mlb_kc" to (39.0517 to -94.4803),
        "mlb_laa" to (33.8003 to -117.8827),
        "mlb_lad" to (34.0739 to -118.2400),
        "mlb_mia" to (25.7781 to -80.2197),
        "mlb_mil" to (43.0280 to -87.9712),
        "mlb_min" to (44.9817 to -93.2776),
        "mlb_nym" to (40.7571 to -73.8458),
        "mlb_nyy" to (40.8296 to -73.9262),
        "mlb_ath" to (38.5804 to -121.5138),
        "mlb_sd" to (32.7076 to -117.1570),
        "mlb_sf" to (37.7786 to -122.3893),
        "mlb_sea" to (47.5914 to -122.3325),
        "mlb_stl" to (38.6226 to -90.1928),
        "mlb_tb" to (27.7682 to -82.6534),
        "mlb_tex" to (32.7473 to -97.0845),
        "mlb_tor" to (43.6414 to -79.3894),
        "mlb_wsh" to (38.8730 to -77.0074),
    )

    /**
     * 9.3 Projects all 38 US & Keystone Pennsylvania Ballparks onto normalized `(0f..1f)` US & PA maps
     * and lights up every stadium Chad & family have stamped in `ballparkPassportVisits`.
     */
    fun buildScratchOffBallparkMapPins(
        visits: List<BallparkPassportVisit>,
    ): List<BallparkMapPin> {
        // US bounding box: Lon -125.0 to -69.5, Lat 24.8 to 49.2
        val usMinLon = -125.0
        val usMaxLon = -69.5
        val usMinLat = 24.8
        val usMaxLat = 49.2

        // Pennsylvania bounding box: Lon -80.52 to -74.69, Lat 39.72 to 42.27
        val paMinLon = -80.55
        val paMaxLon = -74.65
        val paMinLat = 39.70
        val paMaxLat = 42.30

        return BallparkDimensionsCatalog.ALL_BALLPARK_DIMENSIONS.map { dim ->
            val (lat, lon) = BALLPARK_GEO_COORDS[dim.venueId] ?: (39.90 to -75.16)
            val usX = (((lon - usMinLon) / (usMaxLon - usMinLon)) * 0.88 + 0.06).toFloat().coerceIn(0.04f, 0.96f)
            val usY = ((1.0 - (lat - usMinLat) / (usMaxLat - usMinLat)) * 0.84 + 0.08).toFloat().coerceIn(0.05f, 0.95f)

            val isPa = dim.cityState.endsWith(", PA", ignoreCase = true)
            val paX = if (isPa) {
                (((lon - paMinLon) / (paMaxLon - paMinLon)) * 0.84 + 0.08).toFloat().coerceIn(0.06f, 0.94f)
            } else 0.5f
            val paY = if (isPa) {
                ((1.0 - (lat - paMinLat) / (paMaxLat - paMinLat)) * 0.78 + 0.11).toFloat().coerceIn(0.08f, 0.92f)
            } else 0.5f

            val matchedVisit = visits.firstOrNull { v ->
                v.venueId.equals(dim.venueId, ignoreCase = true) ||
                    v.ballparkName.equals(dim.ballparkName, ignoreCase = true) ||
                    v.ballparkName.contains(dim.ballparkName, ignoreCase = true) ||
                    dim.ballparkName.contains(v.ballparkName, ignoreCase = true)
            }

            val levelBadge = when {
                dim.venueId.startsWith("mlb_") -> "MLB"
                dim.clubName.contains("(AAA)") -> "AAA"
                dim.clubName.contains("(AA)") -> "AA"
                dim.venueId == "ll_wms" -> "LLWS"
                else -> "PA PRO"
            }

            BallparkMapPin(
                venueId = dim.venueId,
                homeMlbId = dim.homeMlbId,
                ballparkName = dim.ballparkName,
                clubName = dim.clubName,
                cityState = dim.cityState,
                levelBadge = levelBadge,
                dimensionsText = dim.dimensionsStripText,
                signatureWallNote = dim.signatureWallNote,
                latDeg = lat,
                lonDeg = lon,
                usNormX = usX,
                usNormY = usY,
                isKeystonePa = isPa,
                paNormX = paX,
                paNormY = paY,
                isVisited = matchedVisit != null,
                visitedDate = matchedVisit?.visitedDate.orEmpty(),
            )
        }
    }

    /**
     * 9.4 Aggregates Daily MLB Statcast Physics Leaderboard (`Longest HRs`, `110+ mph Barrels`, `100+ mph Heat`)
     * strictly from real loaded `ProGameCenterDetail` feeds — never inventing synthetic numbers!
     */
    fun buildStatcastDailyPhysicsLeaderboard(
        loadedDetails: Collection<ProGameCenterDetail>,
        pinnedBoxes: List<PinnedOfflineProBoxScore> = emptyList(),
    ): StatcastDailyPhysicsLeaderboard {
        val uniqueGames = linkedMapOf<Long, ProGameCenterDetail>()
        loadedDetails.forEach { uniqueGames[it.gamePk] = it }
        pinnedBoxes.forEach { pb -> uniqueGames.putIfAbsent(pb.detail.gamePk, pb.detail) }

        if (uniqueGames.isEmpty()) {
            return StatcastDailyPhysicsLeaderboard(
                gamesSampledCount = 0,
                longestHomeRuns = emptyList(),
                barrels110Plus = emptyList(),
                fastestPitches100Plus = emptyList(),
                emptyStateNote = "— (Tap 'Scan Today's Live/Final Statcast Feeds' or open any MLB Game Center to populate real Statcast physics)",
            )
        }

        val allBatted = uniqueGames.values.flatMap { it.statcastBattedBalls }
        val longestHrs = allBatted
            .filter { it.resultLabel.contains("Home Run", ignoreCase = true) || it.resultLabel.equals("HR", ignoreCase = true) }
            .filter { it.distanceFt > 0 }
            .sortedWith(compareByDescending<ProStatcastBattedBallRow> { it.distanceFt }.thenByDescending { it.exitVeloMph })
            .take(10)

        val barrels110 = allBatted
            .filter { it.exitVeloMph >= 110.0 || (it.isBarrel && it.exitVeloMph >= 105.0) }
            .sortedByDescending { it.exitVeloMph }
            .take(10)

        val fastestPitches = uniqueGames.values
            .flatMap { it.statcastPitchArsenals }
            .mapNotNull { row ->
                val maxVal = row.maxMphText.replace("mph", "", ignoreCase = true).trim().toDoubleOrNull() ?: return@mapNotNull null
                if (maxVal < 98.0) return@mapNotNull null
                StatcastFastPitchHighlight(
                    pitcherName = row.pitcherName,
                    teamAbbr = row.teamAbbr,
                    pitchTypeName = row.pitchTypeName.ifBlank { row.pitchTypeCode },
                    maxMphVal = maxVal,
                    maxMphText = String.format(Locale.US, "%.1f mph", maxVal),
                    avgSpinRpmText = row.avgSpinRpmText,
                    whiffPctText = row.whiffPctText,
                )
            }
            .sortedByDescending { it.maxMphVal }
            .take(10)

        return StatcastDailyPhysicsLeaderboard(
            gamesSampledCount = uniqueGames.size,
            longestHomeRuns = longestHrs,
            barrels110Plus = barrels110,
            fastestPitches100Plus = fastestPitches,
            emptyStateNote = if (longestHrs.isEmpty() && barrels110.isEmpty() && fastestPitches.isEmpty()) {
                "— (No Statcast tracked balls in play yet in the ${uniqueGames.size} sampled game feed(s))"
            } else "",
        )
    }

    /**
     * 9.5 Authentic Historical MLB Postseason & Keystone State Rivalry Series Archive (`1903–Present`).
     */
    val HISTORICAL_POSTSEASON_AND_RIVALRY_SERIES: List<HistoricalPostseasonSeriesEntry> = listOf(
        HistoricalPostseasonSeriesEntry(
            id = "ws_1903",
            year = 1903,
            roundBadge = "World Series",
            winnerClub = "Boston Americans",
            loserClub = "Pittsburgh Pirates",
            seriesResult = "BOS 5–3 (Best-of-9)",
            heroOrMvp = "Cy Young & Honus Wagner",
            iconicMomentNote = "First modern MLB World Series; Honus Wagner's Pirates took a 3–1 lead before Cy Young rallied Boston.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_1909",
            year = 1909,
            roundBadge = "World Series",
            winnerClub = "Pittsburgh Pirates",
            loserClub = "Detroit Tigers",
            seriesResult = "PIT 4–3",
            heroOrMvp = "Honus Wagner & Babe Adams (3 CG Wins)",
            iconicMomentNote = "Honus Wagner (.333, 6 RBI, 6 SB) outdueled Ty Cobb in the first World Series to go a full 7 games.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_1925",
            year = 1925,
            roundBadge = "World Series",
            winnerClub = "Pittsburgh Pirates",
            loserClub = "Washington Senators",
            seriesResult = "PIT 4–3",
            heroOrMvp = "Kiki Cuyler",
            iconicMomentNote = "First team in MLB history to rally from a 3–1 World Series deficit, capped by Cuyler's 8th-inning Game 7 double off Walter Johnson in the rain.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_1960",
            year = 1960,
            roundBadge = "World Series",
            winnerClub = "Pittsburgh Pirates",
            loserClub = "New York Yankees",
            seriesResult = "PIT 4–3",
            heroOrMvp = "Bill Mazeroski",
            iconicMomentNote = "Bottom of the 9th, Game 7 at Forbes Field (9–9): Bill Mazeroski launched the only Game 7 walk-off HR in World Series history.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_1971",
            year = 1971,
            roundBadge = "World Series",
            winnerClub = "Pittsburgh Pirates",
            loserClub = "Baltimore Orioles",
            seriesResult = "PIT 4–3",
            heroOrMvp = "Roberto Clemente (.414 AVG, WS MVP)",
            iconicMomentNote = "Roberto Clemente hit safely in all 7 games and crushed a Game 7 solo homer as Pittsburgh topped 101-win Baltimore.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "nl_east_keystone_70s",
            year = 1974,
            roundBadge = "Keystone Rivalry",
            winnerClub = "Pittsburgh Pirates & Philadelphia Phillies",
            loserClub = "NL East Cross-State Rivalry (1969–1993)",
            seriesResult = "11 Combined NL East Titles (1970–1983)",
            heroOrMvp = "Mike Schmidt & Willie Stargell",
            iconicMomentNote = "Between 1974 and 1980, either Pittsburgh or Philadelphia won the NL East every single season — peaking in golden-era Veterans Stadium vs. Three Rivers showdowns.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_1979",
            year = 1979,
            roundBadge = "World Series",
            winnerClub = "Pittsburgh Pirates",
            loserClub = "Baltimore Orioles",
            seriesResult = "PIT 4–3",
            heroOrMvp = "Willie Stargell (.400, 3 HR, WS MVP)",
            iconicMomentNote = "'We Are Family' Pirates rallied from 3–1 down on the road behind Pops Stargell's Game 7 two-run homer.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_1980",
            year = 1980,
            roundBadge = "World Series",
            winnerClub = "Philadelphia Phillies",
            loserClub = "Kansas City Royals",
            seriesResult = "PHI 4–2",
            heroOrMvp = "Mike Schmidt (2 HR, 7 RBI, WS MVP) & Tug McGraw",
            iconicMomentNote = "Tug McGraw fanned Willie Wilson at Veterans Stadium to clinch the first World Series championship in Phillies franchise history.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_1986",
            year = 1986,
            roundBadge = "World Series",
            winnerClub = "New York Mets",
            loserClub = "Boston Red Sox",
            seriesResult = "NYM 4–3",
            heroOrMvp = "Ray Knight",
            iconicMomentNote = "Two-out, nobody-on 10th-inning Game 6 rally at Shea Stadium capped by Mookie Wilson's grounder down first.",
            isKeystonePaFeatured = false,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_1993",
            year = 1993,
            roundBadge = "NLCS",
            winnerClub = "Philadelphia Phillies",
            loserClub = "Atlanta Braves",
            seriesResult = "PHI 4–2",
            heroOrMvp = "Curt Schilling (19 K, NLCS MVP) & Lenny Dykstra",
            iconicMomentNote = "Macho Row Phillies stunned 104-win Atlanta to capture the 1993 National League Pennant.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_2001",
            year = 2001,
            roundBadge = "World Series",
            winnerClub = "Arizona Diamondbacks",
            loserClub = "New York Yankees",
            seriesResult = "AZ 4–3",
            heroOrMvp = "Randy Johnson & Curt Schilling",
            iconicMomentNote = "Luis Gonzalez's bloop single off Mariano Rivera in the bottom of the 9th of Game 7.",
            isKeystonePaFeatured = false,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "alcs_2004",
            year = 2004,
            roundBadge = "ALCS",
            winnerClub = "Boston Red Sox",
            loserClub = "New York Yankees",
            seriesResult = "BOS 4–3",
            heroOrMvp = "David Ortiz",
            iconicMomentNote = "Only MLB team in history to rally from a 3–0 postseason series deficit, sparked by Dave Roberts' 9th-inning Game 4 steal.",
            isKeystonePaFeatured = false,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_2008",
            year = 2008,
            roundBadge = "World Series",
            winnerClub = "Philadelphia Phillies",
            loserClub = "Tampa Bay Rays",
            seriesResult = "PHI 4–1",
            heroOrMvp = "Cole Hamels (WS & NLCS MVP) & Brad Lidge (48-for-48 SV)",
            iconicMomentNote = "First suspended Game 5 in WS history resumed two nights later at Citizens Bank Park; Brad Lidge struck out Eric Hinske for Philadelphia's 2nd World Title.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "nlcs_2009",
            year = 2009,
            roundBadge = "NLCS",
            winnerClub = "Philadelphia Phillies",
            loserClub = "Los Angeles Dodgers",
            seriesResult = "PHI 4–1",
            heroOrMvp = "Ryan Howard & Jimmy Rollins",
            iconicMomentNote = "Jimmy Rollins' two-out, two-run walk-off double in Game 4 powered back-to-back NL Pennants.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "nlwc_2013",
            year = 2013,
            roundBadge = "NL Wild Card",
            winnerClub = "Pittsburgh Pirates",
            loserClub = "Cincinnati Reds",
            seriesResult = "PIT 6–2",
            heroOrMvp = "Russell Martin (2 HR)",
            iconicMomentNote = "Blackout crowd at PNC Park chanted 'Cue-to!' as Russell Martin homered on the very next pitch.",
            isKeystonePaFeatured = true,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "ws_2016",
            year = 2016,
            roundBadge = "World Series",
            winnerClub = "Chicago Cubs",
            loserClub = "Cleveland Guardians",
            seriesResult = "CHC 4–3",
            heroOrMvp = "Ben Zobrist",
            iconicMomentNote = "10-inning Game 7 rain-delay thriller ended a 108-year championship drought (8–7).",
            isKeystonePaFeatured = false,
        ),
        HistoricalPostseasonSeriesEntry(
            id = "nlcs_2022",
            year = 2022,
            roundBadge = "NLCS",
            winnerClub = "Philadelphia Phillies",
            loserClub = "San Diego Padres",
            seriesResult = "PHI 4–1",
            heroOrMvp = "Bryce Harper (.400, 2 HR, NLCS MVP)",
            iconicMomentNote = "'The Swing of His Life' — Bryce Harper's 8th-inning two-run opposite-field HR at Citizens Bank Park clinched the 2022 NL Pennant; Zack Wheeler & Aaron Nola anchored the rotation.",
            isKeystonePaFeatured = true,
        ),
    )

    fun filterHistoricalSeries(
        query: String,
        keystoneOnly: Boolean,
    ): List<HistoricalPostseasonSeriesEntry> {
        val q = query.trim().lowercase()
        return HISTORICAL_POSTSEASON_AND_RIVALRY_SERIES
            .filter { !keystoneOnly || it.isKeystonePaFeatured }
            .filter { entry ->
                q.isBlank() ||
                    entry.year.toString().contains(q) ||
                    entry.winnerClub.lowercase().contains(q) ||
                    entry.loserClub.lowercase().contains(q) ||
                    entry.heroOrMvp.lowercase().contains(q) ||
                    entry.roundBadge.lowercase().contains(q) ||
                    entry.iconicMomentNote.lowercase().contains(q)
            }
            .sortedByDescending { it.year }
    }

    /**
     * 9.6 Builds the ad-free "Morning Coffee" Starred-Club Briefing Card for Phillies, Pirates & MiLB affiliates.
     */
    fun buildMorningCoffeeBriefing(
        dateIso: String,
        scheduledProGames: List<ScheduledProGame>,
        favoriteMlbIds: Set<Int>,
        mlbDirectory: List<MlbDirectoryClub>,
        farmStandouts: List<ProFarmStandoutPlayer>,
        prospectWatchLiveLines: List<ProProspectWatchLiveLine>,
        passportVisits: List<BallparkPassportVisit>,
    ): MorningCoffeeBriefingCard {
        val clubById = mlbDirectory.associateBy { it.mlbId }
        val starredRootOrgs = favoriteMlbIds.map { id ->
            val club = clubById[id]
            if (club != null && club.levelCode != "MLB" && club.parentOrgId > 0) club.parentOrgId else id
        }.toSet()

        val starredGames = scheduledProGames.filter { g ->
            val awayOrg = clubById[g.awayMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.awayMlbId
            val homeOrg = clubById[g.homeMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.homeMlbId
            g.awayMlbId in favoriteMlbIds || g.homeMlbId in favoriteMlbIds ||
                awayOrg in starredRootOrgs || homeOrg in starredRootOrgs
        }

        val finals = starredGames.filter { it.isFinal }.map { g ->
            "[${g.levelCode}] ${g.awayAbbr} ${g.awayScore}, ${g.homeAbbr} ${g.homeScore} (Final${if (g.decisionSummary.isNotBlank()) " • ${g.decisionSummary}" else ""})"
        }
        val live = starredGames.filter { it.isLive }.map { g ->
            "[${g.levelCode}] ${g.awayAbbr} ${g.awayScore} @ ${g.homeAbbr} ${g.homeScore} (${g.statusText})"
        }
        val previews = starredGames.filter { !it.isFinal && !it.isLive }.map { g ->
            val awaySp = g.awayProbablePitcherName.ifBlank { "TBD" }
            val homeSp = g.homeProbablePitcherName.ifBlank { "TBD" }
            "[${g.levelCode}] ${g.awayAbbr} ($awaySp) @ ${g.homeAbbr} ($homeSp) • ${g.startTimeLocal.ifBlank { g.statusText }}"
        }

        val farmLines = buildList {
            prospectWatchLiveLines.take(4).forEach { pl ->
                add("★ ${pl.entry.fullName} (${pl.currentTeamAbbr} ${pl.currentLevelCode}): ${pl.latestGameLine}")
            }
            if (isEmpty()) {
                farmStandouts.take(4).forEach { fs ->
                    add("${fs.fullName} (${fs.affiliateAbbr} ${fs.levelCode}): ${fs.statLine}")
                }
            }
        }

        val pins = buildScratchOffBallparkMapPins(passportVisits)
        val mlbVisited = pins.count { it.levelBadge == "MLB" && it.isVisited }
        val paVisited = pins.count { it.isKeystonePa && it.isVisited }
        val paTotal = pins.count { it.isKeystonePa }
        val passportLine = "Ballpark Map: $mlbVisited/30 MLB • $paVisited/$paTotal Keystone PA Stadiums Scratched Off"

        val headline = when {
            live.isNotEmpty() -> "${live.size} Starred Game(s) Live Now • ${finals.size} Final"
            finals.isNotEmpty() || previews.isNotEmpty() -> "${finals.size} Starred Final(s) • ${previews.size} Matchup(s) on Deck ($dateIso)"
            else -> "Starred Phillies, Pirates & Affiliates Morning Briefing ($dateIso)"
        }

        val digest = buildString {
            appendLine("☕ MORNING COFFEE BRIEFING — $dateIso")
            appendLine(headline)
            if (finals.isNotEmpty()) {
                appendLine()
                appendLine("Finals:")
                finals.forEach { appendLine("• $it") }
            }
            if (live.isNotEmpty()) {
                appendLine()
                appendLine("Live Action:")
                live.forEach { appendLine("• $it") }
            }
            if (previews.isNotEmpty()) {
                appendLine()
                appendLine("On Deck & Probable Pitchers:")
                previews.forEach { appendLine("• $it") }
            }
            if (farmLines.isNotEmpty()) {
                appendLine()
                appendLine("Farm System Standouts:")
                farmLines.forEach { appendLine("• $it") }
            }
            appendLine()
            appendLine("🏟 $passportLine")
        }.trim()

        return MorningCoffeeBriefingCard(
            dateIso = dateIso,
            headline = headline,
            completedFinalsLines = finals,
            liveActionLines = live,
            todayProbableLines = previews,
            farmWatchLines = farmLines,
            ballparkPassportSummary = passportLine,
            shareableDigestText = digest,
        )
    }
}
