package com.chadgeist.diamondscorekeeper.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.PitcherRestRow
import com.chadgeist.diamondscorekeeper.domain.ScheduledTeamEvent
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub
import com.chadgeist.diamondscorekeeper.network.MlbStatsClient
import com.chadgeist.diamondscorekeeper.network.ScheduledProGame
import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

data class CommandCenterLiveBridgePacket(
    val activeGameId: String,
    val activeGameHeadline: String,
    val nextOpenPracticeDateIso: String,
    val nextPracticeOrEventLine: String,
    val pitchSmartAlerts: List<PitcherRestRow>,
    val starredProSlateLines: List<String>,
    val deepLinkBackToDiamond: String,
    val commandCenterDeepLinkUri: String,
    val webCommandCenterUrl: String,
    val plainTextSummary: String,
    val jsonPayload: String,
)

/**
 * v27.0.0 Wave 10: Geist Command Center Live Gameday & Pitch-Smart Status Bridge.
 * Surfaces active game score, next Protected-Day-safe open practice date (never Wed/Thu/Fri/Sun),
 * Pitch Smart arm rest eligibility, and starred Phillies/Pirates/MiLB scores straight into
 * Geist Command Center (`com.geist.commandcenter`) via broadcast, deep-link URI, or clipboard/share.
 */
object CommandCenterBridge {

    const val COMMAND_CENTER_PKG = "com.geist.commandcenter"
    const val ACTION_DIAMOND_STATUS_BRIDGE = "com.geist.commandcenter.ACTION_DIAMOND_STATUS_BRIDGE"
    private const val WEB_COMMAND_CENTER_BASE = "https://geisty3-design.github.io/geist-command-center/"

    private fun encodeUrlSafeBase64(raw: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray(Charsets.UTF_8))

    fun buildLiveStatusBridge(
        games: List<GameModel>,
        pitchRules: PitchRulesConfig,
        activeGame: GameModel? = games.firstOrNull { it.status != "final" } ?: games.firstOrNull(),
        scheduledTeamEvents: List<ScheduledTeamEvent> = emptyList(),
        scheduledProGames: List<ScheduledProGame> = emptyList(),
        favoriteMlbIds: Set<Int> = MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS,
        mlbDirectory: List<MlbDirectoryClub> = emptyList(),
        bicyflCrossoverEntries: List<MultiSportArmCrossoverEntry> = emptyList(),
        bullpenLogs: List<com.chadgeist.diamondscorekeeper.domain.BullpenSessionLog> = emptyList(),
        referenceDateIso: String = ScoreEngine.todayIso(),
        seasonFilter: String = "",
    ): CommandCenterLiveBridgePacket {
        val scopedGames = if (seasonFilter.isBlank()) games else games.filter {
            it.rules.seasonTag.equals(seasonFilter, ignoreCase = true)
        }
        val standings = ScoreEngine.buildTournamentStandings(games, seasonFilter)
        val restRows = ScoreEngine.buildPitcherRestBoard(games, pitchRules)

        // 1. Active / Latest Game Live Scoreboard Headline
        val resolvedGame = activeGame ?: scopedGames.firstOrNull()
        val derived = resolvedGame?.let { ScoreEngine.deriveGameState(it) }
        val activeHeadline = if (resolvedGame != null && derived != null) {
            if (derived.isOver || resolvedGame.status == "final") {
                "FINAL: ${derived.away.shortName} ${derived.away.runs} — ${derived.home.shortName} ${derived.home.runs} (${resolvedGame.date})"
            } else {
                val halfArrow = if (derived.half == "top") "▲" else "▼"
                "LIVE: ${derived.away.shortName} ${derived.away.runs} — ${derived.home.shortName} ${derived.home.runs} ($halfArrow${derived.inning} • ${derived.balls}-${derived.strikes} • ${derived.outs} Out)"
            }
        } else {
            "No games scored yet"
        }

        val returnDeepLink = if (resolvedGame != null && derived != null && !derived.isOver && resolvedGame.status != "final") {
            "diamond://live?gameId=${resolvedGame.id}"
        } else {
            "diamond://games"
        }

        // 2. Protected-Day-Safe Next Open Practice Window (Never Wed/Thu/Fri/Sun!)
        val nextOpenPracticeIso = ScoreEngine.nextOpenPracticeDate(referenceDateIso)
        val upcomingValidTeamEvent = scheduledTeamEvents
            .filter { it.date >= referenceDateIso && ScoreEngine.isProtectedScheduleDay(it.date) == null }
            .sortedWith(compareBy<ScheduledTeamEvent> { it.date }.thenBy { it.timeLabel })
            .firstOrNull()
        val nextPracticeLine = if (upcomingValidTeamEvent != null) {
            val evLabel = upcomingValidTeamEvent.title.ifBlank { upcomingValidTeamEvent.opponentName.ifBlank { "Scheduled Event" } }
            "${upcomingValidTeamEvent.date}${if (upcomingValidTeamEvent.timeLabel.isNotBlank()) " ${upcomingValidTeamEvent.timeLabel}" else ""} • ${upcomingValidTeamEvent.kind.uppercase()}: $evLabel"
        } else {
            "Next Open Practice Window: $nextOpenPracticeIso (Mon/Tue/Sat — Protected Days Clear)"
        }

        // 3. Starred Phillies / Pirates / MiLB Affiliates Slate Snapshot
        val clubById = mlbDirectory.associateBy { it.mlbId }
        val starredRootOrgs = favoriteMlbIds.map { id ->
            val club = clubById[id]
            if (club != null && club.levelCode != "MLB" && club.parentOrgId > 0) club.parentOrgId else id
        }.toSet()

        val starredProLines = scheduledProGames.filter { g ->
            val awayOrg = clubById[g.awayMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.awayMlbId
            val homeOrg = clubById[g.homeMlbId]?.let { if (it.levelCode == "MLB" || it.parentOrgId <= 0) it.mlbId else it.parentOrgId } ?: g.homeMlbId
            g.awayMlbId in favoriteMlbIds || g.homeMlbId in favoriteMlbIds ||
                awayOrg in starredRootOrgs || homeOrg in starredRootOrgs
        }.take(6).map { g ->
            val scorePart = if (g.isLive || g.isFinal) {
                "${g.awayAbbr} ${g.awayScore} @ ${g.homeAbbr} ${g.homeScore} (${g.statusText})"
            } else {
                "${g.awayAbbr} @ ${g.homeAbbr} (${g.statusText})"
            }
            "[${g.levelCode}] $scorePart"
        }

        val bicyflReports = bicyflCrossoverEntries.map { entry ->
            MajorWave10Systems.evaluateMultiSportArmCrossover(entry, scopedGames, bullpenLogs)
        }

        val jsonObj = JSONObject().apply {
            put("source", "com.chadgeist.diamondscorekeeper")
            put("bridgeSchema", 29)
            put("syncedAt", System.currentTimeMillis())
            put("seasonTag", seasonFilter)
            put("gamesCount", scopedGames.size)
            put("activeGameId", resolvedGame?.id.orEmpty())
            put("activeGameHeadline", activeHeadline)
            put("returnDeepLink", returnDeepLink)
            put("nextOpenPracticeDate", nextOpenPracticeIso)
            put("nextPracticeOrEventLine", nextPracticeLine)
            put(
                "bicyflArmCrossover",
                JSONArray().apply {
                    bicyflReports.forEach { rep ->
                        put(
                            JSONObject().apply {
                                put("athleteName", rep.entry.athleteName)
                                put("footballRole", rep.entry.footballRole)
                                put("playsBicyfl", rep.entry.playsFallBicyflFootball)
                                put("baseballPitches", rep.totalTrackedBaseballPitches)
                                put("noThrowWeeks", rep.recommendedNoThrowWeeks)
                                put("safeRampUpDate", rep.safeRampUpOpenDateIso)
                                put("alertLevel", rep.alertLevel)
                            }
                        )
                    }
                }
            )
            if (resolvedGame != null && derived != null) {
                put(
                    "activeGame",
                    JSONObject().apply {
                        put("id", resolvedGame.id)
                        put("date", resolvedGame.date)
                        put("location", resolvedGame.location)
                        put("isOver", derived.isOver || resolvedGame.status == "final")
                        put("inning", derived.inning)
                        put("half", derived.half)
                        put("balls", derived.balls)
                        put("strikes", derived.strikes)
                        put("outs", derived.outs)
                        put("awayShort", derived.away.shortName)
                        put("awayName", derived.away.name)
                        put("awayRuns", derived.away.runs)
                        put("awayHits", derived.away.hits)
                        put("awayErrors", derived.away.errors)
                        put("homeShort", derived.home.shortName)
                        put("homeName", derived.home.name)
                        put("homeRuns", derived.home.runs)
                        put("homeHits", derived.home.hits)
                        put("homeErrors", derived.home.errors)
                    }
                )
            }
            put(
                "starredProSlate",
                JSONArray().apply { starredProLines.forEach { put(it) } }
            )
            put(
                "standings",
                JSONArray().apply {
                    standings.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("team", s.teamName)
                                put("short", s.shortName)
                                put("w", s.wins)
                                put("l", s.losses)
                                put("t", s.ties)
                                put("rf", s.runsFor)
                                put("ra", s.runsAgainst)
                                put("diff", s.runDiff)
                            }
                        )
                    }
                }
            )
            put(
                "pitcherRest",
                JSONArray().apply {
                    restRows.forEach { r ->
                        put(
                            JSONObject().apply {
                                put("name", r.name)
                                put("number", r.number)
                                put("team", r.teamName)
                                put("pitches", r.actualPitches)
                                put("eligibleDate", r.eligibleDate)
                                put("available", r.isEligibleToday)
                            }
                        )
                    }
                }
            )
        }
        val jsonPayload = jsonObj.toString()

        // Compact envelope for URI deep-linking so URLs stay crisp and lightweight
        val compactBridgeJson = JSONObject().apply {
            put("src", "diamond")
            put("ver", "27.0.0")
            put("game", activeHeadline)
            put("prac", nextOpenPracticeIso)
            put("next", nextPracticeLine)
            put("ret", returnDeepLink)
            put("pro", JSONArray().apply { starredProLines.take(4).forEach { put(it) } })
            put(
                "arms",
                JSONArray().apply {
                    restRows.take(5).forEach { r ->
                        put("#${r.number} ${r.name}: ${r.actualPitches}P (${if (r.isEligibleToday) "OK" else r.eligibleDate})")
                    }
                }
            )
        }.toString()
        val b64 = encodeUrlSafeBase64(compactBridgeJson)
        val deepLinkUri = "geistcc://diamond-sync?payload=$b64"
        val webUrl = "${WEB_COMMAND_CENTER_BASE}#diamond-sync=$b64"

        val textSummary = buildString {
            appendLine("⚾ DIAMOND SCOREKEEPER -> GEIST COMMAND CENTER BRIDGE")
            appendLine(activeHeadline)
            appendLine("📅 $nextPracticeLine")
            if (seasonFilter.isNotBlank()) appendLine("Season / Tourney: $seasonFilter")
            appendLine("Games Tracked: ${scopedGames.size}")
            if (starredProLines.isNotEmpty()) {
                appendLine()
                appendLine("★ Starred Phillies / Pirates & Affiliates:")
                starredProLines.forEach { appendLine("• $it") }
            }
            if (standings.isNotEmpty()) {
                appendLine()
                appendLine("Standings:")
                standings.take(8).forEachIndexed { idx, row ->
                    val diffTxt = if (row.runDiff >= 0) "+${row.runDiff}" else "${row.runDiff}"
                    appendLine("${idx + 1}. ${row.teamName} (${row.wins}-${row.losses}${if (row.ties > 0) "-${row.ties}" else ""}) • RF ${row.runsFor} / RA ${row.runsAgainst} ($diffTxt)")
                }
            }
            if (restRows.isNotEmpty()) {
                appendLine()
                appendLine("Pitch Smart Rest Watch:")
                restRows.take(6).forEach { r ->
                    val status = if (r.isEligibleToday) "AVAILABLE" else "Eligible ${r.eligibleDate}"
                    appendLine("• #${r.number} ${r.name} (${r.teamName}): ${r.actualPitches}P -> $status")
                }
            }
        }.trim()

        return CommandCenterLiveBridgePacket(
            activeGameId = resolvedGame?.id.orEmpty(),
            activeGameHeadline = activeHeadline,
            nextOpenPracticeDateIso = nextOpenPracticeIso,
            nextPracticeOrEventLine = nextPracticeLine,
            pitchSmartAlerts = restRows,
            starredProSlateLines = starredProLines,
            deepLinkBackToDiamond = returnDeepLink,
            commandCenterDeepLinkUri = deepLinkUri,
            webCommandCenterUrl = webUrl,
            plainTextSummary = textSummary,
            jsonPayload = jsonPayload,
        )
    }

    fun buildCommandCenterDigest(
        games: List<GameModel>,
        pitchRules: PitchRulesConfig,
        seasonFilter: String = "",
    ): Pair<String, String> {
        val pkt = buildLiveStatusBridge(
            games = games,
            pitchRules = pitchRules,
            seasonFilter = seasonFilter,
        )
        return pkt.plainTextSummary to pkt.jsonPayload
    }

    /**
     * Silent background broadcast to Geist Command Center (`com.geist.commandcenter`) on the same Pixel.
     */
    fun broadcastSilentStatusToCommandCenter(
        context: Context,
        packet: CommandCenterLiveBridgePacket,
    ) {
        runCatching {
            val bcast = Intent(ACTION_DIAMOND_STATUS_BRIDGE).apply {
                `package` = COMMAND_CENTER_PKG
                putExtra("diamond_json_payload", packet.jsonPayload)
                putExtra("diamond_active_headline", packet.activeGameHeadline)
                putExtra("diamond_next_open_practice", packet.nextOpenPracticeDateIso)
                putExtra("diamond_return_deeplink", packet.deepLinkBackToDiamond)
            }
            context.sendBroadcast(bcast)
        }
    }

    fun syncToGeistCommandCenter(
        context: Context,
        games: List<GameModel>,
        pitchRules: PitchRulesConfig,
        activeGame: GameModel? = null,
        scheduledTeamEvents: List<ScheduledTeamEvent> = emptyList(),
        scheduledProGames: List<ScheduledProGame> = emptyList(),
        favoriteMlbIds: Set<Int> = MlbStatsClient.DEFAULT_FAVORITE_CLUB_IDS,
        mlbDirectory: List<MlbDirectoryClub> = emptyList(),
        bicyflCrossoverEntries: List<MultiSportArmCrossoverEntry> = emptyList(),
        bullpenLogs: List<com.chadgeist.diamondscorekeeper.domain.BullpenSessionLog> = emptyList(),
        seasonFilter: String = "",
        onToast: (String) -> Unit,
    ) {
        val pkt = buildLiveStatusBridge(
            games = games,
            pitchRules = pitchRules,
            activeGame = activeGame,
            scheduledTeamEvents = scheduledTeamEvents,
            scheduledProGames = scheduledProGames,
            favoriteMlbIds = favoriteMlbIds,
            mlbDirectory = mlbDirectory,
            bicyflCrossoverEntries = bicyflCrossoverEntries,
            bullpenLogs = bullpenLogs,
            seasonFilter = seasonFilter,
        )
        broadcastSilentStatusToCommandCenter(context, pkt)

        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Diamond Scorekeeper Sync", pkt.plainTextSummary))

        val pm = context.packageManager

        // 1. Try direct Geist Command Center deep-link URI (`geistcc://diamond-sync?payload=...`)
        val deepLinkIntent = Intent(Intent.ACTION_VIEW, Uri.parse(pkt.commandCenterDeepLinkUri)).apply {
            `package` = COMMAND_CENTER_PKG
            putExtra("diamond_summary", pkt.plainTextSummary)
            putExtra("diamond_json_payload", pkt.jsonPayload)
            putExtra("diamond_return_deeplink", pkt.deepLinkBackToDiamond)
        }
        if (deepLinkIntent.resolveActivity(pm) != null) {
            context.startActivity(deepLinkIntent)
            onToast("Beamed live gameday, practice & Phillies/Pirates bridge to Geist Command Center!")
            return
        }

        // 2. Try explicit ACTION_SEND to Geist Command Center
        val directSend = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            `package` = COMMAND_CENTER_PKG
            putExtra(Intent.EXTRA_SUBJECT, "Diamond Scorekeeper Ops Digest")
            putExtra(Intent.EXTRA_TEXT, pkt.plainTextSummary)
            putExtra("diamond_json_payload", pkt.jsonPayload)
            putExtra("diamond_return_deeplink", pkt.deepLinkBackToDiamond)
        }
        if (directSend.resolveActivity(pm) != null) {
            context.startActivity(directSend)
            onToast("Beamed live status bridge to Geist Command Center!")
            return
        }

        // 3. Try native launcher intent for Geist Command Center
        val launch = pm.getLaunchIntentForPackage(COMMAND_CENTER_PKG)?.apply {
            putExtra("diamond_summary", pkt.plainTextSummary)
            putExtra("diamond_json_payload", pkt.jsonPayload)
            putExtra("diamond_return_deeplink", pkt.deepLinkBackToDiamond)
        }
        if (launch != null) {
            context.startActivity(launch)
            onToast("Copied live bridge & opened Geist Command Center!")
        } else {
            // 4. Open Geist Command Center Web HQ with live `#diamond-sync=` hash bridge
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(pkt.webCommandCenterUrl))
            if (webIntent.resolveActivity(pm) != null) {
                context.startActivity(webIntent)
                onToast("Opened Geist Command Center Web HQ with live Diamond bridge!")
            } else {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, pkt.plainTextSummary)
                    },
                    "Sync Diamond Bridge to Command Center",
                )
                context.startActivity(chooser)
            }
        }
    }
}
