package com.chadgeist.diamondscorekeeper.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import org.json.JSONArray
import org.json.JSONObject

/**
 * Deep-Sync Bridge between Diamond Scorekeeper and Geist Command Center (`com.geist.commandcenter`).
 */
object CommandCenterBridge {

    private const val COMMAND_CENTER_PKG = "com.geist.commandcenter"

    fun buildCommandCenterDigest(
        games: List<GameModel>,
        pitchRules: PitchRulesConfig,
        seasonFilter: String = "",
    ): Pair<String, String> {
        val scoped = if (seasonFilter.isBlank()) games else games.filter {
            it.rules.seasonTag.equals(seasonFilter, ignoreCase = true)
        }
        val standings = ScoreEngine.buildTournamentStandings(games, seasonFilter)
        val restRows = ScoreEngine.buildPitcherRestBoard(games, pitchRules)

        val textSummary = buildString {
            appendLine("⚾ DIAMOND SCOREKEEPER -> GEIST COMMAND CENTER SYNC")
            if (seasonFilter.isNotBlank()) appendLine("Season / Tourney: $seasonFilter")
            appendLine("Games Tracked: ${scoped.size}")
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

        val jsonPayload = JSONObject().apply {
            put("source", "com.chadgeist.diamondscorekeeper")
            put("syncedAt", System.currentTimeMillis())
            put("seasonTag", seasonFilter)
            put("gamesCount", scoped.size)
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
        }.toString()

        return textSummary to jsonPayload
    }

    fun syncToGeistCommandCenter(
        context: Context,
        games: List<GameModel>,
        pitchRules: PitchRulesConfig,
        seasonFilter: String = "",
        onToast: (String) -> Unit,
    ) {
        val (summaryText, jsonPayload) = buildCommandCenterDigest(games, pitchRules, seasonFilter)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Diamond Scorekeeper Sync", summaryText))

        val directSend = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            `package` = COMMAND_CENTER_PKG
            putExtra(Intent.EXTRA_SUBJECT, "Diamond Scorekeeper Ops Digest")
            putExtra(Intent.EXTRA_TEXT, summaryText)
            putExtra("diamond_json_payload", jsonPayload)
        }
        val pm = context.packageManager
        if (directSend.resolveActivity(pm) != null) {
            context.startActivity(directSend)
            onToast("Beamed standings & pitcher rest to Geist Command Center!")
            return
        }

        val launch = pm.getLaunchIntentForPackage(COMMAND_CENTER_PKG)?.apply {
            putExtra("diamond_summary", summaryText)
            putExtra("diamond_json_payload", jsonPayload)
        }
        if (launch != null) {
            context.startActivity(launch)
            onToast("Copied digest & opened Geist Command Center!")
        } else {
            val chooser = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, summaryText)
                },
                "Sync Diamond Digest to Command Center",
            )
            context.startActivity(chooser)
        }
    }
}
