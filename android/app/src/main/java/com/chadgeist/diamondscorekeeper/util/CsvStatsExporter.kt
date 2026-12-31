package com.chadgeist.diamondscorekeeper.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import java.io.File

object CsvStatsExporter {

    private fun escDelim(v: String, sep: String): String {
        if (sep == "\t") {
            return v.replace("\t", " ").replace("\n", " ")
        }
        return if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            "\"${v.replace("\"", "\"\"")}\""
        } else v
    }

    fun buildTeamSeasonDelimitedText(
        team: TeamModel,
        allGames: List<GameModel>,
        sep: String = ",",
    ): String {
        val summary = ScoreEngine.aggregateTeamSeasonStats(team, allGames)
        fun e(s: String) = escDelim(s, sep)
        val sb = StringBuilder()
        sb.appendLine(listOf("Team", e(team.name), "Division", e(team.division.ifBlank { team.sport }), "Record", summary.record, "Games", "${summary.gamesCount}", "RF", "${summary.runsFor}", "RA", "${summary.runsAgainst}").joinToString(sep))
        sb.appendLine()
        sb.appendLine("SEASON BATTING")
        sb.appendLine(listOf("Number", "Player", "GP", "PA", "AB", "R", "H", "2B", "3B", "HR", "RBI", "BB", "K", "SB", "QAB", "QAB%", "AVG", "OBP", "SLG", "OPS", "wOBA", "BABIP", "HARD%", "LD%", "RISP", "SLAP/BUNT", "H->1B").joinToString(sep))
        summary.battingRows.forEach { b ->
            sb.appendLine(
                listOf(
                    b.number, e(b.name), "${b.gp}", "${b.pa}", "${b.ab}", "${b.r}", "${b.h}",
                    "${b.doubles}", "${b.triples}", "${b.hr}", "${b.rbi}", "${b.bb}", "${b.k}",
                    "${b.sb}", "${b.qab}", b.qabPct, b.avg, b.obp, b.slg, b.ops,
                    b.woba, b.babip, b.hardHitPct, b.lineDrivePct, b.rispAvg, b.shortGameSummary, b.avgHomeToFirstText,
                ).joinToString(sep)
            )
        }
        sb.appendLine()
        sb.appendLine("SEASON PITCHING (ERA/${summary.eraBaseInnings} Inn)")
        sb.appendLine(listOf("Number", "Pitcher", "APP", "IP", "Pitches", "Strike%", "FPS%", "MaxMPH", "H", "R", "ER", "BB", "K", "HR", "ERA", "WHIP", "FIP", "BABIP", "HARD%", "SOFT%").joinToString(sep))
        summary.pitchingRows.forEach { p ->
            sb.appendLine(
                listOf(
                    p.number, e(p.name), "${p.app}", p.ip, "${p.pitches}", p.strikePct,
                    p.fpsPct, "${p.maxMph}", "${p.h}", "${p.r}", "${p.er}", "${p.bb}", "${p.k}",
                    "${p.hr}", p.era, p.whip, p.fip, p.babipAgainst, p.hardHitAgainstPct, p.softContactPct,
                ).joinToString(sep)
            )
        }
        if (summary.defensiveRows.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("INDIVIDUAL FIELDING")
            sb.appendLine(listOf("Number", "Player", "Pos", "TC", "PO", "A", "E", "DP", "FPCT").joinToString(sep))
            summary.defensiveRows.forEach { d ->
                sb.appendLine(
                    listOf(
                        d.number, e(d.name), d.primaryPos, "${d.totalChances}", "${d.po}",
                        "${d.assists}", "${d.errors}", "${d.doublePlays}", d.fpct,
                    ).joinToString(sep)
                )
            }
        }
        if (summary.catcherRows.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("CATCHER BATTERY COMMAND")
            sb.appendLine(listOf("Number", "Catcher", "INN", "CS", "SB", "CS%", "PB", "PB-Free%", "Frame%").joinToString(sep))
            summary.catcherRows.forEach { c ->
                sb.appendLine(
                    listOf(
                        c.number, e(c.name), "${c.inningsCaught}", "${c.csRecorded}",
                        "${c.sbAllowed}", c.csPct, "${c.passedBalls}", c.pbFreePct, c.framingPct,
                    ).joinToString(sep)
                )
            }
        }
        sb.appendLine()
        sb.appendLine("FAIR-PLAY DEFENSIVE INNINGS")
        sb.appendLine(listOf("Number", "Player", "InfieldInn", "OutfieldInn", "BenchInn", "Positions").joinToString(sep))
        summary.fairPlayRows.forEach { fp ->
            sb.appendLine(
                listOf(
                    fp.number, e(fp.name), "${fp.infieldInnings}", "${fp.outfieldInnings}",
                    "${fp.benchInnings}", e(fp.breakdown),
                ).joinToString(sep)
            )
        }
        return sb.toString()
    }

    fun exportAndShareTeamSeasonCsv(
        context: Context,
        team: TeamModel,
        allGames: List<GameModel>,
    ): Result<File> = exportAndShareTeamSeasonFile(context, team, allGames, sep = ",", ext = "csv", mime = "text/csv")

    fun exportAndShareTeamSeasonTsv(
        context: Context,
        team: TeamModel,
        allGames: List<GameModel>,
    ): Result<File> = exportAndShareTeamSeasonFile(context, team, allGames, sep = "\t", ext = "tsv", mime = "text/tab-separated-values")

    private fun exportAndShareTeamSeasonFile(
        context: Context,
        team: TeamModel,
        allGames: List<GameModel>,
        sep: String,
        ext: String,
        mime: String,
    ): Result<File> = runCatching {
        val content = buildTeamSeasonDelimitedText(team, allGames, sep)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTeam = team.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Club" }
        val outFile = File(dir, "SeasonStats_${safeTeam}_${ScoreEngine.todayIso()}.$ext")
        outFile.writeText(content, Charsets.UTF_8)
        outFile
    }.onSuccess { file ->
        shareDelimitedFile(context, file, "${team.name} Season Stats (${ext.uppercase()})", mime)
    }

    fun buildGameBoxDelimitedText(
        game: GameModel,
        sep: String = ",",
    ): String {
        val st = ScoreEngine.deriveGameState(game)
        fun e(s: String) = escDelim(s, sep)
        val sb = StringBuilder()
        sb.appendLine(listOf("Matchup", e("${st.away.name} at ${st.home.name}"), "Date", game.date, "Ballpark", e(game.location)).joinToString(sep))
        sb.appendLine(listOf("Score", "${st.away.shortName} ${st.away.runs} (${st.away.hits}H ${st.away.errors}E)", "${st.home.shortName} ${st.home.runs} (${st.home.hits}H ${st.home.errors}E)").joinToString(sep))
        if (game.rules.plateUmpire.isNotBlank() || game.rules.baseUmpires.isNotBlank()) {
            sb.appendLine(listOf("PlateUmpire", e(game.rules.plateUmpire), "BaseUmpires", e(game.rules.baseUmpires)).joinToString(sep))
        }
        sb.appendLine()

        listOf(Triple("VISITOR", "away", st.away), Triple("HOME", "home", st.home)).forEach { (role, sideKey, side) ->
            sb.appendLine("$role BATTING — ${e(side.name)}")
            sb.appendLine(listOf("Order", "Number", "Player", "Pos", "PA", "AB", "R", "H", "2B", "3B", "HR", "RBI", "BB", "K", "SB", "QAB").joinToString(sep))
            side.lineup.forEachIndexed { idx, slot ->
                val b = side.batterStats[slot.playerId]
                sb.appendLine(
                    listOf(
                        "${idx + 1}", slot.number, e(slot.name), slot.startPos.ifBlank { slot.primaryPos },
                        "${b?.pa ?: 0}", "${b?.ab ?: 0}", "${b?.r ?: 0}", "${b?.h ?: 0}",
                        "${b?.doubles ?: 0}", "${b?.triples ?: 0}", "${b?.hr ?: 0}",
                        "${b?.rbi ?: 0}", "${b?.bb ?: 0}", "${b?.k ?: 0}", "${b?.sb ?: 0}", "${b?.qab ?: 0}",
                    ).joinToString(sep)
                )
            }
            sb.appendLine()
            val pitchers = side.pitcherOrder.mapNotNull { side.pitcherStats[it] }
            if (pitchers.isNotEmpty()) {
                sb.appendLine("$role PITCHING — ${e(side.name)}")
                sb.appendLine(listOf("Number", "Pitcher", "IP", "BF", "Pitches", "Strikes", "FPS", "MaxMPH", "H", "R", "ER", "BB", "K", "HR").joinToString(sep))
                pitchers.forEach { p ->
                    sb.appendLine(
                        listOf(
                            p.number, e(p.name), ScoreEngine.formatIp(p.outsRecorded), "${p.bf}",
                            "${p.pitches}", "${p.strikes}", "${p.firstPitchStrikes}", "${p.maxVelocityMph}",
                            "${p.h}", "${p.r}", "${p.er}", "${p.bb}", "${p.k}", "${p.hr}",
                        ).joinToString(sep)
                    )
                }
                sb.appendLine()
            }
            val defRows = ScoreEngine.buildGameDefensiveStats(game, sideKey)
            if (defRows.isNotEmpty()) {
                sb.appendLine("$role FIELDING — ${e(side.name)}")
                sb.appendLine(listOf("Number", "Fielder", "Pos", "TC", "PO", "A", "E", "DP", "FPCT").joinToString(sep))
                defRows.forEach { d ->
                    sb.appendLine(
                        listOf(
                            d.number, e(d.name), d.primaryPos, "${d.totalChances}", "${d.po}",
                            "${d.assists}", "${d.errors}", "${d.doublePlays}", d.fpct,
                        ).joinToString(sep)
                    )
                }
                sb.appendLine()
            }
        }
        return sb.toString()
    }

    fun exportAndShareGameBoxCsv(
        context: Context,
        game: GameModel,
    ): Result<File> = exportAndShareGameBoxFile(context, game, sep = ",", ext = "csv", mime = "text/csv")

    fun exportAndShareGameBoxTsv(
        context: Context,
        game: GameModel,
    ): Result<File> = exportAndShareGameBoxFile(context, game, sep = "\t", ext = "tsv", mime = "text/tab-separated-values")

    private fun exportAndShareGameBoxFile(
        context: Context,
        game: GameModel,
        sep: String,
        ext: String,
        mime: String,
    ): Result<File> = runCatching {
        val st = ScoreEngine.deriveGameState(game)
        val content = buildGameBoxDelimitedText(game, sep)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeAway = st.away.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Away" }
        val safeHome = st.home.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Home" }
        val outFile = File(dir, "BoxScore_${game.date}_${safeAway}_at_${safeHome}.$ext")
        outFile.writeText(content, Charsets.UTF_8)
        outFile
    }.onSuccess { file ->
        shareDelimitedFile(context, file, "Game Box Score (${ext.uppercase()})", mime)
    }

    fun copyAndShareNewspaperBoxScore(
        context: Context,
        game: GameModel,
        copyOnly: Boolean = false,
    ): String {
        val boxText = ScoreEngine.formatClassicNewspaperBoxScore(game)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Newspaper Box Score", boxText))
        if (!copyOnly) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Official Newspaper Box Score")
                putExtra(Intent.EXTRA_TEXT, boxText)
            }
            context.startActivity(
                Intent.createChooser(send, "Share Classic Newspaper Box Score")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        return boxText
    }

    private fun shareDelimitedFile(context: Context, file: File, subject: String, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Export to Google Sheets / Excel / League Portal")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
