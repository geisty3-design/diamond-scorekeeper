package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * v25.0.0 Wave 8: Verified All-Star & Post-Season Award Nomination Packet (.PDF).
 * Generates official verified nomination sheets built 100% from real scored games
 * ("—" wherever a metric has 0 denominator or wasn't tracked — zero synthetic fallbacks!).
 */
object AllStarNominationExporter {

    private const val PAGE_W = 612 // Portrait US Letter 8.5" x 11" (72 dpi)
    private const val PAGE_H = 792

    fun generateAndShareNominationPacketPdf(
        context: Context,
        team: TeamModel,
        allGames: List<GameModel>,
    ): Result<File> = runCatching {
        val summary = ScoreEngine.aggregateTeamSeasonStats(team, allGames)
        val batById = summary.battingRows.associateBy { it.playerId }
        val pitchById = summary.pitchingRows.associateBy { it.playerId }
        val defById = summary.defensiveRows.associateBy { it.playerId }
        val catchById = summary.catcherRows.associateBy { it.playerId }
        val fpById = summary.fairPlayRows.associateBy { it.playerId }

        val players = team.players
        val chunks = if (players.isEmpty()) listOf(emptyList()) else players.chunked(3)
        val totalPages = max(1, chunks.size)

        val doc = PdfDocument()
        val emerald = Color.rgb(11, 38, 27)
        val gold = Color.rgb(217, 158, 43)
        val slate900 = Color.rgb(15, 23, 42)
        val slate600 = Color.rgb(71, 85, 105)
        val cardFill = Color.rgb(248, 250, 252)
        val cardBorder = Color.rgb(203, 213, 225)

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        val hdrTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 18f
        }
        val hdrMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 10f
        }
        val playerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 14f
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emerald
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate600
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 8.5f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate900
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 10.5f
        }

        chunks.forEachIndexed { pageIdx, pagePlayers ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageIdx + 1).create())
            val c = page.canvas
            c.drawColor(Color.WHITE)

            // Header Banner
            c.drawRoundRect(
                RectF(24f, 20f, PAGE_W - 24f, 94f),
                12f,
                12f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emerald },
            )
            c.drawText("VERIFIED ALL-STAR & POST-SEASON NOMINATION PACKET", 38f, 39f, eyePaint)
            c.drawText("${team.name} (${team.division.ifBlank { team.sport.uppercase() }})", 38f, 62f, hdrTitlePaint)
            c.drawText(
                "Verified Club Record: ${summary.record} (${summary.gamesCount} Scored Games • RF ${summary.runsFor} / RA ${summary.runsAgainst})  •  Page ${pageIdx + 1} of $totalPages",
                38f,
                80f,
                hdrMetaPaint,
            )

            if (pagePlayers.isEmpty()) {
                c.drawText(
                    "Add players to ${team.name} and score games to populate verified All-Star nomination cards.",
                    38f,
                    140f,
                    valPaint,
                )
            } else {
                var topY = 108f
                pagePlayers.forEach { pl ->
                    val b = batById[pl.id]
                    val p = pitchById[pl.id]
                    val d = defById[pl.id]
                    val ca = catchById[pl.id]
                    val fp = fpById[pl.id]

                    val cardRect = RectF(24f, topY, PAGE_W - 24f, topY + 198f)
                    c.drawRoundRect(cardRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardFill })
                    c.drawRoundRect(
                        cardRect,
                        10f,
                        10f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = cardBorder
                            style = Paint.Style.STROKE
                            strokeWidth = 1.2f
                        },
                    )

                    val posLine = "${pl.primaryPos}${if (pl.secondaryPos.isNotBlank()) "/${pl.secondaryPos}" else ""} • Bats ${pl.bats} / Throws ${pl.throwsHand} • Age ${pl.age}"
                    c.drawText("#${pl.number} ${pl.name}", 38f, topY + 24f, playerTitlePaint)
                    c.drawText(posLine, 38f, topY + 39f, badgePaint)

                    // Row 1: Batting Slash & Production (Honest "—" when 0 PA!)
                    val hasPa = (b?.pa ?: 0) > 0
                    val batCols = listOf(
                        "GP / PA" to "${b?.gp ?: 0} / ${b?.pa ?: 0}",
                        "AB / H" to "${b?.ab ?: 0} / ${b?.h ?: 0}",
                        "2B/3B/HR" to "${b?.doubles ?: 0}/${b?.triples ?: 0}/${b?.hr ?: 0}",
                        "R / RBI / SB" to "${b?.r ?: 0} / ${b?.rbi ?: 0} / ${b?.sb ?: 0}",
                        "AVG / OBP" to if (hasPa && (b?.ab ?: 0) > 0) "${b?.avg} / ${b?.obp}" else if (hasPa) "— / ${b?.obp}" else "— / —",
                        "SLG / OPS" to if ((b?.ab ?: 0) > 0) "${b?.slg} / ${b?.ops}" else "— / —",
                    )
                    val colW = (PAGE_W - 76f) / batCols.size
                    batCols.forEachIndexed { cIdx, (k, v) ->
                        val cx = 38f + cIdx * colW
                        c.drawText(k, cx, topY + 62f, lblPaint)
                        c.drawText(v, cx, topY + 76f, valPaint)
                    }

                    // Row 2: Contact Quality, Clutch & Fielding Verification
                    val row2Cols = listOf(
                        "QAB% / wOBA" to if (hasPa) "${b?.qabPct ?: "—"} / ${b?.woba ?: "—"}" else "— / —",
                        "BABIP / HARD%" to "${b?.babip ?: "—"} / ${b?.hardHitPct ?: "—"}",
                        "RISP AVG" to (b?.rispAvg ?: "—"),
                        "FIELD TC (PO-A-E)" to if ((d?.totalChances ?: 0) > 0) "${d!!.totalChances} (${d.po}-${d.assists}-${d.errors})" else "0 (—)",
                        "FIELD FPCT" to if ((d?.totalChances ?: 0) > 0) d!!.fpct else "—",
                        "CATCH CS%" to (ca?.csPct ?: "—"),
                    )
                    row2Cols.forEachIndexed { cIdx, (k, v) ->
                        val cx = 38f + cIdx * colW
                        c.drawText(k, cx, topY + 102f, lblPaint)
                        c.drawText(v, cx, topY + 116f, valPaint)
                    }

                    // Row 3: Pitching Verification & Fair-Play Innings
                    val pitchLine = if (p != null && (p.pitches > 0 || p.ip != "0.0")) {
                        "Pitching: ${p.app} APP • ${p.ip} IP • ${p.k} K / ${p.bb} BB • ${p.era} ERA • ${p.whip} WHIP • ${p.strikePct} Strikes${if (p.maxMph > 0) " • ${p.maxMph} MPH" else ""}"
                    } else {
                        "Pitching: — (0 game pitching appearances recorded)"
                    }
                    c.drawText(pitchLine, 38f, topY + 144f, badgePaint)

                    val fpLine = if (fp != null && (fp.infieldInnings + fp.outfieldInnings + fp.benchInnings) > 0) {
                        "Defensive Innings Logged: Infield ${fp.infieldInnings} • Outfield ${fp.outfieldInnings} • Bench ${fp.benchInnings} (${fp.breakdown})"
                    } else {
                        "Defensive Innings Logged: —"
                    }
                    c.drawText(fpLine, 38f, topY + 162f, lblPaint)

                    val splitLine = buildList {
                        if (pl.bestHomeToFirstSec > 0.0) add(String.format(java.util.Locale.US, "Best H→1B: %.2fs", pl.bestHomeToFirstSec))
                        if (pl.bestPopTimeSec > 0.0) add(String.format(java.util.Locale.US, "Best Pop-Time: %.2fs", pl.bestPopTimeSec))
                        if (pl.bestSixtyYdSec > 0.0) add(String.format(java.util.Locale.US, "Best 60-Yd: %.2fs", pl.bestSixtyYdSec))
                    }.joinToString("  •  ").ifBlank { "Verified 100% from official Diamond Scorekeeper play-by-play logs" }
                    c.drawText(splitLine, 38f, topY + 180f, lblPaint)

                    topY += 210f
                }
            }

            // Official Scorekeeper Signature Footer
            c.drawLine(
                24f,
                PAGE_H - 46f,
                PAGE_W - 24f,
                PAGE_H - 46f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBorder; strokeWidth = 1f },
            )
            c.drawText(
                "Official Scorebook Attestation — Generated ${ScoreEngine.todayIso()} • 100% Real Scored Games (Zero Estimated Stats)   |   Coach / Scorer Signature: ______________________",
                24f,
                PAGE_H - 28f,
                lblPaint,
            )

            doc.finishPage(page)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeTeam = team.shortName.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "Club" }
        val outFile = File(dir, "AllStarNomination_${safeTeam}_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        outFile
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${team.name} — Verified All-Star Nomination Packet (.PDF)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share Verified All-Star Nomination Packet (.PDF)")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
