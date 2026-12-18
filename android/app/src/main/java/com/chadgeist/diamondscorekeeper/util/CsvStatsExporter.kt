package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import java.io.File

object CsvStatsExporter {

    private fun esc(v: String): String {
        return if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
            "\"${v.replace("\"", "\"\"")}\""
        } else v
    }

    fun exportAndShareTeamSeasonCsv(
        context: Context,
        team: TeamModel,
        allGames: List<GameModel>,
    ): Result<File> = runCatching {
        val summary = ScoreEngine.aggregateTeamSeasonStats(team, allGames)
        val sb = StringBuilder()
        sb.appendLine("Team,${esc(team.name)},Record,${summary.record},Games,${summary.gamesCount},RF,${summary.runsFor},RA,${summary.runsAgainst}")
        sb.appendLine()
        sb.appendLine("SEASON BATTING")
        sb.appendLine("Number,Player,GP,PA,AB,R,H,2B,3B,HR,RBI,BB,K,SB,QAB,QAB%,AVG,OBP,SLG,OPS")
        summary.battingRows.forEach { b ->
            sb.appendLine(
                listOf(
                    b.number, esc(b.name), "${b.gp}", "${b.pa}", "${b.ab}", "${b.r}", "${b.h}",
                    "${b.doubles}", "${b.triples}", "${b.hr}", "${b.rbi}", "${b.bb}", "${b.k}",
                    "${b.sb}", "${b.qab}", b.qabPct, b.avg, b.obp, b.slg, b.ops,
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("SEASON PITCHING (ERA/${summary.eraBaseInnings} Inn)")
        sb.appendLine("Number,Pitcher,APP,IP,Pitches,Strike%,FPS%,MaxMPH,H,R,ER,BB,K,ERA,WHIP")
        summary.pitchingRows.forEach { p ->
            sb.appendLine(
                listOf(
                    p.number, esc(p.name), "${p.app}", p.ip, "${p.pitches}", p.strikePct,
                    p.fpsPct, "${p.maxMph}", "${p.h}", "${p.r}", "${p.er}", "${p.bb}", "${p.k}",
                    p.era, p.whip,
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("FAIR-PLAY DEFENSIVE INNINGS")
        sb.appendLine("Number,Player,InfieldInn,OutfieldInn,BenchInn,Positions")
        summary.fairPlayRows.forEach { fp ->
            sb.appendLine(
                listOf(
                    fp.number, esc(fp.name), "${fp.infieldInnings}", "${fp.outfieldInnings}",
                    "${fp.benchInnings}", esc(fp.breakdown),
                ).joinToString(",")
            )
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTeam = team.shortName.replace(Regex("[^A-Za-z0-9]"), "")
        val outFile = File(dir, "SeasonStats_${safeTeam}_${ScoreEngine.todayIso()}.csv")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        outFile
    }.onSuccess { file ->
        shareCsvFile(context, file, "${team.name} Season Stats CSV")
    }

    fun exportAndShareGameBoxCsv(
        context: Context,
        game: GameModel,
    ): Result<File> = runCatching {
        val st = ScoreEngine.deriveGameState(game)
        val sb = StringBuilder()
        sb.appendLine("Matchup,${esc(st.away.name)} at ${esc(st.home.name)},Date,${game.date},Ballpark,${esc(game.location)}")
        sb.appendLine("Final/Live Score,${st.away.shortName} ${st.away.runs} (${st.away.hits}H ${st.away.errors}E),${st.home.shortName} ${st.home.runs} (${st.home.hits}H ${st.home.errors}E)")
        sb.appendLine()

        listOf("VISITOR" to st.away, "HOME" to st.home).forEach { (role, side) ->
            sb.appendLine("$role BATTING — ${esc(side.name)}")
            sb.appendLine("Order,Number,Player,Pos,PA,AB,R,H,2B,3B,HR,RBI,BB,K,SB,QAB")
            side.lineup.forEachIndexed { idx, slot ->
                val b = side.batterStats[slot.playerId]
                sb.appendLine(
                    listOf(
                        "${idx + 1}", slot.number, esc(slot.name), slot.startPos.ifBlank { slot.primaryPos },
                        "${b?.pa ?: 0}", "${b?.ab ?: 0}", "${b?.r ?: 0}", "${b?.h ?: 0}",
                        "${b?.doubles ?: 0}", "${b?.triples ?: 0}", "${b?.hr ?: 0}",
                        "${b?.rbi ?: 0}", "${b?.bb ?: 0}", "${b?.k ?: 0}", "${b?.sb ?: 0}", "${b?.qab ?: 0}",
                    ).joinToString(",")
                )
            }
            sb.appendLine()
            val pitchers = side.pitcherOrder.mapNotNull { side.pitcherStats[it] }
            if (pitchers.isNotEmpty()) {
                sb.appendLine("$role PITCHING — ${esc(side.name)}")
                sb.appendLine("Number,Pitcher,IP,BF,Pitches,Strikes,FPS,MaxMPH,H,R,ER,BB,K,HR")
                pitchers.forEach { p ->
                    sb.appendLine(
                        listOf(
                            p.number, esc(p.name), ScoreEngine.formatIp(p.outsRecorded), "${p.bf}",
                            "${p.pitches}", "${p.strikes}", "${p.firstPitchStrikes}", "${p.maxVelocityMph}",
                            "${p.h}", "${p.r}", "${p.er}", "${p.bb}", "${p.k}", "${p.hr}",
                        ).joinToString(",")
                    )
                }
                sb.appendLine()
            }
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeAway = st.away.shortName.replace(Regex("[^A-Za-z0-9]"), "")
        val safeHome = st.home.shortName.replace(Regex("[^A-Za-z0-9]"), "")
        val outFile = File(dir, "BoxScore_${game.date}_${safeAway}_at_${safeHome}.csv")
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        outFile
    }.onSuccess { file ->
        shareCsvFile(context, file, "Game Box Score CSV")
    }

    private fun shareCsvFile(context: Context, file: File, subject: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Export CSV to Google Sheets / Excel")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
